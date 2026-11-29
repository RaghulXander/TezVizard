package dev.tezvizard.remote

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.math.BigInteger
import java.net.ProtocolException
import java.security.KeyFactory
import java.security.interfaces.RSAPublicKey
import java.security.spec.RSAPublicKeySpec

class RemoteWireTest {
    @Test
    fun negotiatesAndEncodesShortKeyPressOnlyAfterRemoteStart() {
        val output = ByteArrayOutputStream()
        val messages = ByteArrayOutputStream()
        val tv = RemoteWire(ByteArrayInputStream(byteArrayOf()), messages)
        tv.send(encodeRemote { writeByteArray(1, encodeRemote { writeInt32(1, 0x27f) }) })
        tv.send(encodeRemote { writeByteArray(2, byteArrayOf()) })
        tv.send(encodeRemote { writeByteArray(8, encodeRemote { writeInt32(1, 42) }) })
        tv.send(encodeRemote {
            writeByteArray(50, encodeRemote {
                writeInt32(6, 100)
                writeInt32(7, 27)
                writeBool(8, true)
            })
        })
        tv.send(encodeRemote { writeByteArray(40, byteArrayOf()) })
        val controls = Controls(RemoteWire(ByteArrayInputStream(messages.toByteArray()), output)) {}
        val volumes = mutableListOf<TvVolume>()
        assertThrows(EOFException::class.java) {
            controls.receive(onVolume = { volumes.add(it) }) {
                assertTrue(controls.supportsVoice)
                assertTrue(controls.supportsShortcuts)
                controls.key(23)
                controls.shortcut("youtube")
            }
        }
        assertEquals(listOf(TvVolume(27, 100, true)), volumes)

        val received = RemoteWire(ByteArrayInputStream(output.toByteArray()), ByteArrayOutputStream())
        assertEquals(0x26b, received.read().message(1)?.number(1))
        assertEquals(0x26b, received.read().message(2)?.number(1))
        assertEquals(42, received.read().message(9)?.number(1))
        val pressed = received.read().message(10)
        assertEquals(23, pressed?.number(1))
        assertEquals(3, pressed?.number(2))
        assertTrue(received.read().message(90)?.hasMessage(1) == true)
    }

    @Test
    fun rejectsOversizedFramesBeforeReadingTheirContents() {
        val lengthOfOneMiB = byteArrayOf(0x80.toByte(), 0x80.toByte(), 0x40)
        val wire = RemoteWire(ByteArrayInputStream(lengthOfOneMiB), ByteArrayOutputStream())
        assertThrows(ProtocolException::class.java) { wire.read() }
    }

    @Test
    fun pinBindsTheClientAndTvRsaKeys() {
        val factory = KeyFactory.getInstance("RSA")
        fun key(value: Int): RSAPublicKey = factory.generatePublic(
            RSAPublicKeySpec(BigInteger.ONE.shiftLeft(511).add(BigInteger.valueOf(value.toLong())), BigInteger.valueOf(65537)),
        ) as RSAPublicKey
        val secret = "2966da7b7cfc9e3af12fd518fc9b30e1f621e8cfbe10e4be9f14cf17edd79a14"
            .chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        assertArrayEquals(secret, pairingSecret(key(1), key(3), "29ABCD"))
        assertThrows(BadPairingCode::class.java) { pairingSecret(key(1), key(3), "00ABCD") }
        assertThrows(BadPairingCode::class.java) { pairingSecret(key(3), key(1), "29ABCD") }
    }

    @Test
    fun onlyAcceptsLocalNumericAddresses() {
        assertEquals("192.168.0.101", localTvAddress("192.168.0.101")?.hostAddress)
        assertNull(localTvAddress("192.168.0.101:5555"))
        assertNull(localTvAddress("8.8.8.8"))
        assertNull(localTvAddress("localhost"))
    }
}
