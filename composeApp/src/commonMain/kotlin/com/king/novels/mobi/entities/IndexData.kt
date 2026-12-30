package com.king.novels.mobi.entities

data class IndexData(
    val table: List<IndexEntry>,
    val cncx: Map<Int, String>
)
