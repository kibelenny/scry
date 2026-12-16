package com.kibelenny.scry.atv

import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream

/**
 * Just enough of the protobuf wire format for the Android TV Remote messages: varints and
 * length-delimited fields. Fields must be written in field-number order, as protobuf does, so the
 * bytes match what the reference implementation sends.
 */
internal class ProtoWriter {
    private val out = ByteArrayOutputStream()

    fun uint(field: Int, value: Long): ProtoWriter = apply {
        if (value == 0L) return@apply // proto3 default; none of the proto2 fields we send are 0
        writeVarint(out, (field.toLong() shl 3) or 0)
        writeVarint(out, value)
    }

    fun uint(field: Int, value: Int) = uint(field, value.toLong())

    fun bytes(field: Int, value: ByteArray): ProtoWriter = apply {
        writeVarint(out, (field.toLong() shl 3) or 2)
        writeVarint(out, value.size.toLong())
        out.write(value)
    }

    fun string(field: Int, value: String) = bytes(field, value.toByteArray(Charsets.UTF_8))

    /** A sub-message; written even when empty, since presence is what the TV looks at. */
    fun message(field: Int, build: ProtoWriter.() -> Unit) = bytes(field, ProtoWriter().apply(build).toByteArray())

    fun toByteArray(): ByteArray = out.toByteArray()
}

/** A decoded message: varint fields as longs, length-delimited fields as raw bytes. Repeats are kept. */
internal class ProtoFields(data: ByteArray) {
    private val varints = HashMap<Int, MutableList<Long>>()
    private val blobs = HashMap<Int, MutableList<ByteArray>>()

    init {
        var pos = 0
        fun varint(): Long {
            var result = 0L
            var shift = 0
            while (true) {
                if (pos >= data.size) throw ProtocolException("Truncated varint")
                val b = data[pos++].toInt() and 0xff
                result = result or ((b and 0x7f).toLong() shl shift)
                if (b and 0x80 == 0) return result
                shift += 7
                if (shift > 63) throw ProtocolException("Varint too long")
            }
        }
        while (pos < data.size) {
            val key = varint()
            val field = (key ushr 3).toInt()
            when ((key and 7).toInt()) {
                0 -> varints.getOrPut(field) { mutableListOf() } += varint()
                1 -> pos += 8
                2 -> {
                    val len = varint().toInt()
                    if (len < 0 || pos + len > data.size) throw ProtocolException("Truncated field $field")
                    blobs.getOrPut(field) { mutableListOf() } += data.copyOfRange(pos, pos + len)
                    pos += len
                }
                5 -> pos += 4
                else -> throw ProtocolException("Unsupported wire type in field $field")
            }
        }
    }

    fun has(field: Int) = field in varints || field in blobs
    fun long(field: Int): Long = varints[field]?.last() ?: 0L
    fun int(field: Int): Int = long(field).toInt()
    fun bool(field: Int): Boolean = long(field) != 0L
    fun string(field: Int): String = blobs[field]?.last()?.toString(Charsets.UTF_8) ?: ""
    fun message(field: Int): ProtoFields? = blobs[field]?.last()?.let(::ProtoFields)
}

internal fun writeVarint(out: OutputStream, value: Long) {
    var v = value
    while (v and 0x7fL.inv() != 0L) {
        out.write(((v and 0x7f) or 0x80).toInt())
        v = v ushr 7
    }
    out.write(v.toInt())
}

/** Writes one message, prefixed by its length as a varint (the framing both ports use). */
internal fun OutputStream.writeFrame(message: ByteArray) {
    val buf = ByteArrayOutputStream(message.size + 5)
    writeVarint(buf, message.size.toLong())
    buf.write(message)
    write(buf.toByteArray())
    flush()
}

/** Reads one length-prefixed message; throws [EOFException] when the TV closes the connection. */
internal fun InputStream.readFrame(maxSize: Int = 1 shl 20): ByteArray {
    var len = 0L
    var shift = 0
    while (true) {
        val b = read()
        if (b < 0) throw EOFException("Connection closed by the TV")
        len = len or ((b and 0x7f).toLong() shl shift)
        if (b and 0x80 == 0) break
        shift += 7
        if (shift > 35) throw ProtocolException("Frame length too long")
    }
    if (len > maxSize) throw ProtocolException("Frame of $len bytes is too large")
    val data = ByteArray(len.toInt())
    var read = 0
    while (read < data.size) {
        val n = read(data, read, data.size - read)
        if (n < 0) throw EOFException("Connection closed by the TV")
        read += n
    }
    return data
}
