package com.king.novels.mobi.decompress

/**
 * CDIC 字典条目：解压后可缓存复用。`decompressed` 标记条目 data 是否已被二次解压展开。
 * 移植自范例 legado `CDICData.kt`。
 */
class CDICEntry(
    var data: ByteArray,
    var decompressed: Boolean
)
