package dev.tezvizard.remote

import com.google.protobuf.CodedInputStream
import com.google.protobuf.CodedOutputStream
import com.google.protobuf.WireFormat
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.ProtocolException

private const val MAX_FRAME = 64 * 1024

internal class RemoteWire(input: InputStream, output: OutputStream) {
    private val source = DataInputStream(input)
    private val sink = CodedOutputStream.newInstance(output)
    private val outputStream = output

    fun read(): RemoteFields {
        val length = CodedInputStream.readRawVarint32(source.readUnsignedByte(), source)
        if (length !in 1..MAX_FRAME) throw ProtocolException("Invalid Android TV frame size.")
        return RemoteFields(ByteArray(length).also(source::readFully))
    }

    @Synchronized
    fun send(payload: ByteArray) {
        sink.writeUInt32NoTag(payload.size)
        sink.writeRawBytes(payload)
        sink.flush()
        outputStream.flush()
    }
}

internal class RemoteFields(payload: ByteArray) {
    private val numbers = mutableMapOf<Int, Int>()
    private val messages = mutableMapOf<Int, ByteArray>()

    init {
        val source = CodedInputStream.newInstance(payload)
        while (!source.isAtEnd) {
            val tag = source.readTag()
            val field = WireFormat.getTagFieldNumber(tag)
            when (WireFormat.getTagWireType(tag)) {
                WireFormat.WIRETYPE_VARINT -> numbers[field] = source.readUInt32()
                WireFormat.WIRETYPE_LENGTH_DELIMITED -> messages[field] = source.readByteArray()
                else -> if (!source.skipField(tag)) throw ProtocolException("Invalid Android TV message.")
            }
        }
    }

    fun number(field: Int): Int = numbers[field] ?: 0
    fun message(field: Int): RemoteFields? = messages[field]?.let(::RemoteFields)
    fun hasMessage(field: Int): Boolean = field in messages
}

internal fun encodeRemote(write: CodedOutputStream.() -> Unit): ByteArray {
    val buffer = ByteArrayOutputStream()
    CodedOutputStream.newInstance(buffer).apply {
        write()
        flush()
    }
    return buffer.toByteArray()
}
