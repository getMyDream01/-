package com.king.novels.mobi

import com.king.novels.mobi.utils.readString
import com.king.novels.mobi.utils.readUInt16
import com.king.novels.mobi.utils.readUInt32
import java.nio.ByteBuffer

class PDBFile(private val data: ByteArray) {
    private val offsets: IntArray
    val name: String
    val type: String
    val creator: String
    val recordCount: Int

    init {
        val header = ByteBuffer.wrap(data.copyOfRange(0, minOf(79, data.size)))
        name = header.readString(0, minOf(32, data.size))
        type = header.readString(60, 4)
        creator = header.readString(64, 4)
        recordCount = header.readUInt16(76)

        offsets = IntArray(recordCount) { i ->
            val p = 78 + i * 8
            if (p + 4 <= data.size) data.be32(p) else data.size
        }
    }

    fun getRecordData(index: Int): ByteBuffer {
        if (index < 0 || index >= recordCount) {
            throw IndexOutOfBoundsException("Record index out of bounds")
        }
        val start = offsets[index]
        val end = offsets.getOrElse(index + 1) { data.size }
        val len = (end - start).coerceAtLeast(0)
        return ByteBuffer.wrap(data.copyOfRange(start, start + len))
    }

    fun close() {
        // no-op: backed by in-memory ByteArray
    }

    private fun ByteArray.be32(p: Int): Int =
        ((this[p].toInt() and 0xFF) shl 24) or ((this[p + 1].toInt() and 0xFF) shl 16) or
            ((this[p + 2].toInt() and 0xFF) shl 8) or (this[p + 3].toInt() and 0xFF)
}
