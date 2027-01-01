package com.king.novels.mobi.decompress

class Lz77Decompressor(private val textRecordSize: Int) : Decompressor {

    override fun decompress(data: ByteArray): ByteArray {
        var out = ByteArray(maxOf(textRecordSize, data.size * 3, 4096))
        var o = 0

        fun ensure(need: Int) {
            if (o + need > out.size) {
                var n = out.size * 2
                while (n < o + need) n *= 2
                out = out.copyOf(n)
            }
        }

        var i = 0
        while (i < data.size) {
            var c = data[i++].toInt() and 0x00FF
            if (c in 0x01..0x08) {
                ensure(c)
                var j = 0
                while (j < c && i + j < data.size) {
                    out[o++] = data[i + j]
                    j++
                }
                i += c
            } else if (c <= 0x7f) {
                ensure(1)
                out[o++] = c.toByte()
            } else if (c >= 0xC0) {
                ensure(2)
                out[o++] = ' '.code.toByte()
                out[o++] = (c xor 0x80).toByte()
            } else {
                if (i < data.size) {
                    c = c shl 8 or (data[i++].toInt() and 0xFF)
                    val length = (c and 0x0007) + 3
                    val location = (c shr 3) and 0x7FF

                    if (location in 1..o) {
                        ensure(length)
                        for (j in 0 until length) {
                            val idx = o - location
                            out[o++] = out[idx]
                        }
                    }
                }
            }
        }

        return out.copyOfRange(0, o)
    }

}
