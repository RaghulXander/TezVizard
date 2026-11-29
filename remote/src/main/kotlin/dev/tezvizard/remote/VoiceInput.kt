package dev.tezvizard.remote

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.SystemClock
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

@SuppressLint("MissingPermission") // The UI requests microphone permission before starting.
internal suspend fun speakToTv(connection: Controls, onListening: suspend () -> Unit): String? {
    val rate = 16_000
    val channel = AudioFormat.CHANNEL_IN_MONO
    val encoding = AudioFormat.ENCODING_PCM_16BIT
    val minimum = AudioRecord.getMinBufferSize(rate, channel, encoding)
    if (minimum <= 0) return "Microphone unavailable"
    val chunk = ByteArray(8_192)
    val microphone = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, rate, channel,
        encoding, maxOf(minimum, chunk.size * 2))
    try {
        if (microphone.state != AudioRecord.STATE_INITIALIZED) return "Microphone unavailable"
        val session = connection.beginVoice() ?: return "TV voice unavailable"
        try {
            currentCoroutineContext().ensureActive()
            microphone.startRecording()
            onListening()
            val until = SystemClock.elapsedRealtime() + 10_000L
            while (SystemClock.elapsedRealtime() < until) {
                currentCoroutineContext().ensureActive()
                val size = microphone.read(chunk, 0, chunk.size, AudioRecord.READ_BLOCKING)
                currentCoroutineContext().ensureActive()
                if (size <= 0) return "Microphone unavailable"
                if (size < chunk.size) chunk.fill(0, size)
                connection.voiceChunk(session, chunk)
            }
        } finally {
            runCatching { connection.endVoice(session) }
        }
    } finally {
        microphone.release()
    }
    return null
}
