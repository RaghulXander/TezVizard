package dev.tezvizard.remote

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.view.KeyEvent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import java.io.Closeable
import java.io.IOException
import java.math.BigInteger
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ProtocolException
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.Principal
import java.security.PrivateKey
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey
import java.util.Date
import java.util.concurrent.atomic.AtomicReference
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.X509ExtendedKeyManager
import javax.net.ssl.X509TrustManager
import javax.security.auth.x500.X500Principal

private const val KEY_ALIAS = "tezvizard_remote_client_v2"
private const val PAIRING_PORT = 6467
private const val REMOTE_PORT = 6466
private const val REMOTE_KEYS = 1 shl 1
private const val REMOTE_APP_LINK = 1 shl 9
private const val REMOTE_VOICE = 1 shl 3
private const val REMOTE_FEATURES = 1 or REMOTE_KEYS or REMOTE_VOICE or (1 shl 5) or (1 shl 6) or REMOTE_APP_LINK

internal fun localTvAddress(value: String): InetAddress? {
    val parts = value.trim().split('.')
    if (parts.size != 4) return null
    val octets = parts.map { part ->
        if (part.isEmpty() || part.any { it !in '0'..'9' }) return null
        part.toIntOrNull()?.takeIf { it in 0..255 } ?: return null
    }
    return InetAddress.getByAddress(octets.map(Int::toByte).toByteArray())
        .takeIf { it.isSiteLocalAddress || it.isLinkLocalAddress }
}

internal class TvRemote : Closeable {
    private var socket: SSLSocket? = null

    // A new transport belongs to a new panel session. Closing it is terminal.
    private var closed = false

    fun pair(host: InetAddress): Pairing {
        val identity = RemoteIdentity.load()
        val connected = connect(host, PAIRING_PORT, identity, null)
        val wire = RemoteWire(connected.inputStream, connected.outputStream)
        return try {
            wire.send(pairingFrame(10, encodeRemote {
                writeString(1, "atvremote")
                writeString(2, "TezVizard")
            }))
            expectPairing(wire, 11)
            val encoding = encodeRemote {
                writeUInt32(1, 3)
                writeUInt32(2, 6)
            }
            wire.send(pairingFrame(20, encodeRemote {
                writeByteArray(1, encoding)
                writeUInt32(3, 1)
            }))
            expectPairing(wire, 20)
            wire.send(pairingFrame(30, encodeRemote {
                writeByteArray(1, encoding)
                writeUInt32(2, 1)
            }))
            expectPairing(wire, 31)
            Pairing(wire, identity.cert, connected.session.peerCertificates.first() as X509Certificate)
        } catch (error: Exception) {
            close()
            throw error
        }
    }

    fun open(host: InetAddress, fingerprint: String): Controls {
        val connected = connect(host, REMOTE_PORT, RemoteIdentity.load(), fingerprint)
        connected.keepAlive = true
        return Controls(RemoteWire(connected.inputStream, connected.outputStream)) {
            connected.soTimeout = 0
        }
    }

    private fun connect(host: InetAddress, port: Int, identity: RemoteIdentity, pin: String?): SSLSocket {
        val trust = object : X509TrustManager {
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
            override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) {
                throw CertificateException("Client certificates are not accepted from the TV.")
            }
            override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {
                val certificate = chain.firstOrNull() ?: throw CertificateException("TV certificate is missing.")
                if (certificate.publicKey !is RSAPublicKey) throw CertificateException("Unsupported TV certificate.")
                if (pin != null && !MessageDigest.isEqual(
                        pin.toByteArray(Charsets.US_ASCII),
                        tvFingerprint(certificate).toByteArray(Charsets.US_ASCII),
                    )
                ) {
                    throw CertificateException("TV identity changed. Pair again.")
                }
                // Only an explicit PIN session can reach this branch without a saved pin.
            }
        }
        val context = SSLContext.getInstance("TLS").apply {
            init(arrayOf(identity.keyManager()), arrayOf(trust), null)
        }
        val next = context.socketFactory.createSocket() as SSLSocket
        synchronized(this) {
            if (closed) {
                next.close()
                throw IOException("Remote was closed.")
            }
            socket = next
        }
        return try {
            next.tcpNoDelay = true
            next.enabledProtocols = next.supportedProtocols.filter { it == "TLSv1.2" || it == "TLSv1.3" }.toTypedArray()
            next.connect(InetSocketAddress(host, port), 5000)
            next.soTimeout = 15_000
            next.startHandshake()
            next
        } catch (error: Exception) {
            close()
            throw error
        }
    }

    override fun close() {
        val previous = synchronized(this) {
            closed = true
            socket.also { socket = null }
        }
        runCatching { previous?.close() }
    }
}

internal class Pairing(
    private val wire: RemoteWire,
    private val clientCert: X509Certificate,
    private val tvCert: X509Certificate,
) {
    fun verify(pin: String): String {
        val secret = pairingSecret(clientCert.publicKey as RSAPublicKey, tvCert.publicKey as RSAPublicKey, pin)
        wire.send(pairingFrame(40, encodeRemote { writeByteArray(1, secret) }))
        expectPairing(wire, 41)
        return tvFingerprint(tvCert)
    }
}

internal class BadPairingCode : IOException("The code doesn’t match. Check the six characters shown on the TV.")

internal fun pairingSecret(client: RSAPublicKey, tv: RSAPublicKey, pin: String): ByteArray {
    if (!pin.matches(Regex("[0-9a-fA-F]{6}"))) throw BadPairingCode()
    val digest = MessageDigest.getInstance("SHA-256")
    for (key in listOf(client, tv)) {
        digest.update(key.modulus.unsigned())
        digest.update(key.publicExponent.unsigned())
    }
    digest.update(byteArrayOf(pin.substring(2, 4).toInt(16).toByte(), pin.substring(4, 6).toInt(16).toByte()))
    return digest.digest().also {
        if (it[0] != pin.substring(0, 2).toInt(16).toByte()) throw BadPairingCode()
    }
}

private fun BigInteger.unsigned(): ByteArray =
    toByteArray().let { if (it.size > 1 && it[0] == 0.toByte()) it.copyOfRange(1, it.size) else it }

private fun pairingFrame(field: Int, body: ByteArray): ByteArray = encodeRemote {
    writeUInt32(1, 2)
    writeUInt32(2, 200)
    writeByteArray(field, body)
}

private fun expectPairing(wire: RemoteWire, field: Int) {
    val response = wire.read()
    if (response.number(2) == 402) {
        throw ProtocolException("The TV rejected the code. Pair again to get a fresh code.")
    }
    if (response.number(2) != 200 || !response.hasMessage(field)) {
        throw ProtocolException("The TV refused Android TV Remote pairing.")
    }
}

private fun tvFingerprint(cert: X509Certificate): String = Base64.encodeToString(
    MessageDigest.getInstance("SHA-256").digest(cert.publicKey.encoded),
    Base64.NO_WRAP,
)

internal data class TvVolume(val level: Int, val maximum: Int, val muted: Boolean)

internal class Controls(private val wire: RemoteWire, private val startIdleSession: () -> Unit) {
    private var features = 0
    val supportsShortcuts: Boolean get() = features and REMOTE_APP_LINK != 0
    val supportsVoice: Boolean get() = features and REMOTE_VOICE != 0
    private val voiceRequest = AtomicReference<CompletableDeferred<Int>?>(null)

    fun receive(onVolume: (TvVolume) -> Unit = {}, onReady: () -> Unit) {
        var ready = false
        while (true) {
            val incoming = wire.read()
            val configure = incoming.message(1)
            val ping = incoming.message(8)
            val voice = incoming.message(30)
            val volume = incoming.message(50)
            when {
                configure != null -> {
                    features = configure.number(1) and REMOTE_FEATURES
                    if (features and REMOTE_KEYS == 0) throw ProtocolException("The TV did not offer key controls.")
                    send(1, encodeRemote {
                        writeInt32(1, features)
                        writeByteArray(2, encodeRemote {
                            writeInt32(3, 1)
                            writeString(4, "1")
                            writeString(5, "atvremote")
                            writeString(6, "1.0.0")
                        })
                    })
                }
                incoming.hasMessage(2) -> send(2, encodeRemote { writeInt32(1, features) })
                ping != null -> send(9, encodeRemote { writeInt32(1, ping.number(1)) })
                voice != null -> voiceRequest.get()?.complete(voice.number(1))
                volume != null -> {
                    val maximum = volume.number(6)
                    val level = volume.number(7)
                    if (maximum > 0 && level in 0..maximum) onVolume(TvVolume(level, maximum, volume.number(8) != 0))
                }
                incoming.hasMessage(40) && !ready -> {
                    if (features and REMOTE_KEYS == 0) throw ProtocolException("The TV did not enable key controls.")
                    ready = true
                    startIdleSession()
                    onReady()
                }
            }
        }
    }

    fun key(code: Int) = send(10, encodeRemote {
        writeInt32(1, code)
        writeInt32(2, 3)
    })

    fun shortcut(name: String) {
        send(90, encodeRemote { writeString(1, "tezvizard://open/$name") })
    }

    suspend fun beginVoice(): Int? {
        val request = CompletableDeferred<Int>()
        if (!voiceRequest.compareAndSet(null, request)) return null
        return try {
            key(KeyEvent.KEYCODE_SEARCH)
            val id = withTimeoutOrNull(2_500) { request.await() } ?: return null
            send(30, encodeRemote { writeInt32(1, id) })
            id
        } finally {
            voiceRequest.compareAndSet(request, null)
        }
    }

    fun voiceChunk(id: Int, samples: ByteArray) = send(31, encodeRemote {
        writeInt32(1, id)
        writeByteArray(2, samples)
    })

    fun endVoice(id: Int) = send(32, encodeRemote { writeInt32(1, id) })

    private fun send(field: Int, payload: ByteArray) = wire.send(encodeRemote { writeByteArray(field, payload) })
}

private class RemoteIdentity(val cert: X509Certificate, private val key: PrivateKey) {
    fun keyManager() = object : X509ExtendedKeyManager() {
        override fun getClientAliases(keyType: String, issuers: Array<out Principal>?) =
            if (keyType == "RSA") arrayOf(KEY_ALIAS) else null

        override fun chooseClientAlias(
            keyTypes: Array<out String>, issuers: Array<out Principal>?, socket: java.net.Socket?,
        ) = KEY_ALIAS.takeIf { "RSA" in keyTypes }

        override fun getServerAliases(keyType: String, issuers: Array<out Principal>?) = null
        override fun chooseServerAlias(keyType: String, issuers: Array<out Principal>?, socket: java.net.Socket?) = null
        override fun getCertificateChain(alias: String) = arrayOf(cert).takeIf { alias == KEY_ALIAS }
        override fun getPrivateKey(alias: String) = key.takeIf { alias == KEY_ALIAS }
    }

    companion object {
        @Synchronized
        fun load(): RemoteIdentity {
            val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            if (!store.containsAlias(KEY_ALIAS)) {
                KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_RSA, "AndroidKeyStore").apply {
                    initialize(KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_SIGN)
                        .setKeySize(2048)
                        // Conscrypt can pass an already-encoded RSA signature block to the Keystore.
                        .setDigests(
                            KeyProperties.DIGEST_NONE, KeyProperties.DIGEST_SHA256,
                            KeyProperties.DIGEST_SHA384, KeyProperties.DIGEST_SHA512,
                        )
                        .setSignaturePaddings(KeyProperties.SIGNATURE_PADDING_RSA_PKCS1, KeyProperties.SIGNATURE_PADDING_RSA_PSS)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setCertificateSubject(X500Principal("CN=TezVizard"))
                        .setCertificateNotAfter(Date(System.currentTimeMillis() + 10L * 365 * 24 * 60 * 60 * 1000))
                        .build())
                    generateKeyPair()
                }
            }
            return RemoteIdentity(store.getCertificate(KEY_ALIAS) as X509Certificate,
                store.getKey(KEY_ALIAS, null) as PrivateKey)
        }
    }
}
