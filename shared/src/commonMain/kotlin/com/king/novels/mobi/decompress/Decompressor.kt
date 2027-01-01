package com.king.novels.mobi.decompress

interface Decompressor {

    fun decompress(data: ByteArray): ByteArray

}
