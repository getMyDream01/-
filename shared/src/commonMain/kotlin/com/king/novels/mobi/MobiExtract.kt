package com.king.novels.mobi

import com.king.novels.mobi.entities.TOC

/**
 * 把范例 mobi 骨架解析出的内嵌目录（NCX/TOC）转成「标题 + 原始 HTML」章节列表。
 * 正文区间对齐范例 MobiFile.getContentKF8/KF6：按目录节点 href 定位 section，
 * 一路拼到下一个目录节点或下一条被目录指向的 section 为止。
 */
object MobiExtract {

    data class Out(
        val title: String,
        val author: String,
        val chapters: List<Pair<String, String>>,
        val cover: ByteArray?
    )

    fun extract(bytes: ByteArray): Out? = runCatching {
        val book = MobiReader().readMobi(bytes)
        val toc = book.toc ?: return null
        val chapters = ArrayList<Pair<String, String>>()

        // 前言：第一个 section 没有被任何目录节点指向，归卷首
        prependFront(book, chapters)

        val flat = ArrayList<TOC>()
        fun walk(items: List<TOC>) {
            items.forEach { t -> flat.add(t); t.subitems?.let(::walk) }
        }
        walk(toc)

        flat.forEachIndexed { i, t ->
            val nextHref = flat.getOrNull(i + 1)?.href ?: ""
            val html = sectionHtml(book, t.href, nextHref, t.subitems != null) ?: ""
            val label = t.label.trim().ifBlank { "第${i + 1}节" }
            chapters.add(label to html)
        }

        val meta = book.metadata
        Out(meta.title, meta.author.firstOrNull().orEmpty(), chapters, book.getCover())
    }.getOrNull()

    private fun prependFront(book: MobiBook, out: ArrayList<Pair<String, String>>) {
        val sectionIdMap = when (book) {
            is KF8Book -> book.sectionIdMap
            is KF6Book -> book.sectionIdMap
            else -> return
        }
        if (sectionIdMap[0] != null) return
        val html = when (book) {
            is KF8Book -> book.sections.firstOrNull { it.href.isNotEmpty() }
                ?.let { book.getSectionText(it) }
            is KF6Book -> book.sections.firstOrNull()?.let { book.getSectionText(it) }
            else -> null
        }
        if (!html.isNullOrBlank()) out.add("卷首" to html)
    }

    private fun sectionHtml(book: MobiBook, href: String, nextHref: String, isVolume: Boolean): String? {
        if (book is KF8Book) return kf8(book, href, nextHref, isVolume)
        if (book is KF6Book) return kf6(book, href, nextHref, isVolume)
        return null
    }

    private fun kf8(b: KF8Book, href: String, nextHref: String, isVolume: Boolean): String? {
        // 卷节点只留标题，正文由子节点承接，避免重复压一章
        if (isVolume) return ""
        var section = b.getSectionByHref(href) ?: return ""
        val nextPos = b.parsePosURI(nextHref)
        val sb = StringBuilder()
        sb.append(b.getTextByHref(href, nextHref))
        while (true) {
            if (nextPos != null && section.frags.any { it.index == nextPos.fid }) break
            section = section.next ?: break
            if (!section.linear) continue
            if (section.href == nextHref) break
            if (b.sectionIdMap[section.index] != null) break
            sb.append(b.getSectionText(section))
        }
        return sb.toString()
    }

    private fun kf6(b: KF6Book, href: String, nextHref: String, isVolume: Boolean): String? {
        if (isVolume) return ""
        var section = b.getSectionByHref(href) ?: return ""
        val sb = StringBuilder()
        sb.append(b.getSectionText(section))
        while (true) {
            section = section.next ?: break
            if (section.href == nextHref) break
            if (b.sectionIdMap[section.index] != null) break
            sb.append(b.getSectionText(section))
        }
        return sb.toString()
    }
}
