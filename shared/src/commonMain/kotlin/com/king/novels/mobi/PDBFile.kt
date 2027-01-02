package com.king.novels.mobi

import com.king.novels.mobi.utils.readString
import com.king.novels.mobi.utils.readUInt16
import java.io.RandomAccessFile
import java.nio.ByteBuffer

/**
 * PDB(mobi/azw3) 记录表。两种后端：
 * - [open]：随机访问句柄，按 record 偏移 seek 按需读单条，不把整文件常驻内存；
 * - [wrap]：内存字节（导入期一次性全量解析沿用）。
 */
class PDBFile private constructor(
    private val raf: RandomAccessFile?,
    private val data: ByteArray?,
) {
    private val offsets: IntArray
    val name: String
    val type: String
    val creator: String
    val recordCount: Int

    init {
        val head = readBytes(0, minOf(79, fileSize().toInt()))
        val header = ByteBuffer.wrap(head)
        name = header.readString(0, minOf(32, head.size))
        type = header.readString(60, 4)
        creator = header.readString(64, 4)
        recordCount = header.readUInt16(76)

        offsets = IntArray(recordCount) { i ->
            val p = 78 + i * 8
            val buf = readBytes(p, 4)
            if (buf.size < 4) fileSize().toInt() else be32(buf)
        }
    }

    private fun fileSize(): Long = raf?.length() ?: data!!.size.toLong()

    private fun readBytes(offset: Int, len: Int): ByteArray {
        if (len <= 0) return ByteArray(0)
        raf?.let {
            it.seek(offset.toLong())
            val buf = ByteArray(len)
            var read = 0
            while (read < len) {
                val n = it.read(buf, read, len - read)
                if (n < 0) break
                read += n
            }
            return if (read == len) buf else buf.copyOf(read)
        }
        val d = data!!
        val end = (offset + len).coerceAtMost(d.size)
        return d.copyOfRange(offset, end)
    }

    fun getRecordData(index: Int): ByteBuffer {
        if (index < 0 || index >= recordCount) {
            throw IndexOutOfBoundsException("Record index out of bounds")
        }
        val start = offsets[index]
        val end = offsets.getOrElse(index + 1) { fileSize().toInt() }
        val len = (end - start).coerceAtLeast(0)
        return ByteBuffer.wrap(readBytes(start, len))
    }

    fun close() {
        raf?.close()
    }

    private fun be32(b: ByteArray): Int =
        ((b[0].toInt() and 0xFF) shl 24) or ((b[1].toInt() and 0xFF) shl 16) or
            ((b[2].toInt() and 0xFF) shl 8) or (b[3].toInt() and 0xFF)

    companion object {
        fun wrap(bytes: ByteArray) = PDBFile(null, bytes)
        fun open(raf: RandomAccessFile) = PDBFile(raf, null)
    }
}
