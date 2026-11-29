package dev.tezvizard.launcher

import android.content.Context
import android.graphics.BitmapFactory
import android.util.AtomicFile
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.URI
import javax.net.ssl.HttpsURLConnection

private const val MAX_PHOTO_BYTES = 5 * 1024 * 1024

internal class WallpaperClient(address: String) {
    private val origin = URI(address.trim().trimEnd('/')).also {
        require(it.scheme == "https" && it.host != null && it.rawPath.isEmpty() &&
            it.rawUserInfo == null && it.rawQuery == null && it.rawFragment == null) {
            "Enter an HTTPS service address, for example https://photos.example.com."
        }
        require(!it.host.equals("photos.google.com", ignoreCase = true)) {
            "Enter your TezVizard wallpaper service address. Google Photos opens on your phone after you scan the QR code."
        }
    }

    data class Session(val id: String, val token: String, val authorizationUrl: String, val expiresInSeconds: Long)
    data class Status(val phase: String, val pollAfterMs: Long)

    fun start(): Session {
        val info = request("/v1/wallpapers", "POST", limit = 8192) { it.json() }
        val id = info.getString("id")
        val token = info.getString("token")
        val authorization = info.getString("authorizationUrl")
        if (!id.matches(Regex("[A-Za-z0-9_-]{43}")) || !token.matches(Regex("[A-Za-z0-9_-]{43}")) ||
            authorization != "${origin}/authorize/$id") {
            throw IOException("Unexpected wallpaper service response.")
        }
        return Session(id, token, authorization, info.getLong("expiresInSeconds").coerceIn(1, 600))
    }

    fun status(session: Session): Status {
        val info = request("/v1/wallpapers/${session.id}", token = session.token, limit = 8192) { it.json() }
        return Status(info.getString("phase"), info.getLong("pollAfterMs").coerceIn(1000, 15_000))
    }

    fun photo(session: Session): ByteArray =
        request("/v1/wallpapers/${session.id}/photo", token = session.token, limit = MAX_PHOTO_BYTES) { it }

    fun close(session: Session) {
        request("/v1/wallpapers/${session.id}", "DELETE", session.token, limit = 8192) { Unit }
    }

    private fun <T> request(
        path: String,
        method: String = "GET",
        token: String? = null,
        limit: Int,
        decode: (ByteArray) -> T,
    ): T {
        val connection = origin.resolve(path).toURL().openConnection() as HttpsURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 8000
            connection.readTimeout = 20_000
            connection.requestMethod = method
            if (token != null) connection.setRequestProperty("Authorization", "Bearer $token")
            val status = connection.responseCode
            if (status !in 200..299) {
                if (path == "/v1/wallpapers" && (status == 404 || status == 405)) {
                    throw IOException("This address doesn’t accept TezVizard wallpaper sessions. Check the service address and HTTPS routing.")
                }
                throw IOException("Wallpaper service returned HTTP $status.")
            }
            return decode(connection.inputStream.use { stream ->
                val bytes = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    val count = stream.read(buffer)
                    if (count == -1) break
                    if (bytes.size() + count > limit) throw IOException("Wallpaper response is too large.")
                    bytes.write(buffer, 0, count)
                }
                bytes.toByteArray()
            })
        } finally {
            connection.disconnect()
        }
    }

    private fun ByteArray.json() = JSONObject(toString(Charsets.UTF_8))
}

internal class WallpaperStore(context: Context) {
    private val file = AtomicFile(File(context.filesDir, "wallpaper-image"))

    fun read(): ImageBitmap? = try {
        file.openRead().use { BitmapFactory.decodeStream(it)?.asImageBitmap() }
    } catch (_: IOException) {
        null
    }

    fun replace(bytes: ByteArray) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth !in 1..1920 || bounds.outHeight !in 1..1920 ||
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.let { bitmap ->
                bitmap.recycle()
                true
            } != true) {
            throw IOException("The selected photo could not be used as wallpaper.")
        }
        val output = file.startWrite()
        try {
            output.write(bytes)
            file.finishWrite(output)
        } catch (error: IOException) {
            file.failWrite(output)
            throw error
        }
    }

    fun remove() = file.delete()
}
