package com.king.novels.mobi

import com.king.novels.AppLog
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
        /** 章节 (标题, 原始 rawml 片段)；清洗按需在 [cleanedHtml] 按章缓存，不在构建期全量预洗。 */
        val chapters: List<Pair<String, String>>,
        val cover: ByteArray?,
        /** 与 chapters 一一对应的目录节点 href（filepos/kindle:pos），供正文目录页锚点反查章节。 */
        val hrefs: List<String> = emptyList(),
        /** 内嵌资源（图片 record）取流入口；正文图按 recindex/resource URI 取字节。 */
        val book: MobiBook? = null,
        /** 与 chapters 一一对应的目录层级（从 1 起）。 */
        val levels: List<Int> = emptyList(),
        /** 与 chapters 一一对应：是否有子项的分组标题（不对应独立正文章）。 */
        val groups: List<Boolean> = emptyList()
    ) {
        private val cleanedCache = HashMap<Int, String>()

        /** 取某章清洗后的 HTML；未命中才清洗并缓存，对齐 Lumi fragmentCache 按需模型。 */
        fun cleanedHtml(index: Int): String {
            val raw = chapters.getOrNull(index)?.second ?: return ""
            cleanedCache[index]?.let { return it }
            val cleaned = cleanRawml(raw)
            cleanedCache[index] = cleaned
            return cleaned
        }
    }

    fun extract(bytes: ByteArray): Out? = runCatching {
        buildOut(MobiReader().readMobi(bytes))
    }.onFailure { AppLog.i("mobi", "extract 异常: ${it.javaClass.simpleName}: ${it.message}") }
        .getOrNull()

    /** 按需入口：随机访问句柄，阅读期不把整文件读进内存。 */
    fun extractSource(raf: java.io.RandomAccessFile): Out? = runCatching {
        buildOut(MobiReader().readMobi(raf))
    }.onFailure { AppLog.i("mobi", "extract 异常: ${it.javaClass.simpleName}: ${it.message}") }
        .getOrNull()

    private fun buildOut(book: MobiBook): Out? {
        val toc = book.toc
        if (toc == null) {
            AppLog.i("mobi", "extract 目录为空，章节无法切分")
            return null
        }
        val chapters = ArrayList<Pair<String, String>>()
        val levels = ArrayList<Int>()
        val groups = ArrayList<Boolean>()

        data class Flat(val toc: TOC, val level: Int, val isGroup: Boolean)
        val flat = ArrayList<Flat>()
        fun walk(items: List<TOC>, level: Int) {
            items.forEach { t ->
                val hasChildren = !t.subitems.isNullOrEmpty()
                flat.add(Flat(t, level, hasChildren))
                t.subitems?.let { walk(it, level + 1) }
            }
        }
        walk(toc, 1)

        // 兜底目录：节点 label 全空（NCX 不可靠，按 pagebreak section 切出），不再额外补卷首
        val fallback = flat.all { it.toc.label.isBlank() }
        if (!fallback) prependFront(book, chapters)

        flat.forEachIndexed { i, f ->
            val t = f.toc
            val nextHref = flat.getOrNull(i + 1)?.let { it.toc.href } ?: ""
            val raw = sectionRaw(book, t.href, nextHref, f.isGroup) ?: ""
            val label = t.label.trim().ifBlank { extractTitle(raw) ?: "第${i + 1}节" }
            chapters.add(label to raw)
            levels.add(f.level)
            groups.add(f.isGroup)
        }

        val meta = book.metadata
        if (chapters.isEmpty()) AppLog.i("mobi", "extract 解析出 0 章")
        val cover = book.getCover() ?: book.getFirstImageCover()
        return Out(
            meta.title, meta.author.firstOrNull().orEmpty(), chapters, cover,
            flat.map { it.toc.href }, book, levels, groups
        )
    }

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

    private fun sectionRaw(book: MobiBook, href: String, nextHref: String, isVolume: Boolean): String? {
        return when {
            book is KF8Book -> kf8(book, href, nextHref, isVolume)
            book is KF6Book -> kf6(book, href, nextHref, isVolume)
            else -> null
        }
    }

    /**
     * 对齐范例 MobiRawml.chapterFragment：去掉 head/guide/reference 骨架、pagebreak 标签。
     * 内部 filepos 锚点标签保留下来，由解析器识别为书内跳转链接，供目录页条目点击跳章。
     */
    private fun cleanRawml(html: String): String {
        val out = html
            .replace(Regex("(?is)<head\\b.*?</head>"), "")
            .replace(Regex("(?is)<guide\\b.*?</guide>"), "")
            .replace(Regex("(?is)<reference\\b[^>]*/?>"), "")
            .replace(Regex("(?is)<mbp:pagebreak\\s*/?>"), "")
            .replace(Regex("(?is)<\\s*(?:mbp:)?pagebreak[^>]*>"), "")
            // 对齐 Lumi MobiRawml：Mobipocket 扩展标签映射成标准 HTML 块/内联标签。
            .replace(Regex("(?i)</sent\\s*>"), "</span>")
            .replace(Regex("(?i)<sent(\\s[^>]*)?>")) { "<span${it.groupValues[1]}>" }
            .replace(Regex("(?i)</mbp:section\\s*>"), "</div>")
            .replace(Regex("(?i)<mbp:section(\\s[^>]*)?>")) { "<div${it.groupValues[1]}>" }
            .replace(Regex("(?is)</body>\\s*</html>\\s*$"), "")
        return out
    }

    private fun kf8(b: KF8Book, href: String, nextHref: String, isVolume: Boolean): String? {
        // 卷节点只留标题，正文由子节点承接，避免重复压一章
        if (isVolume) return ""
        var section = b.getSectionByHref(href) ?: return ""
        val nextPos = b.parsePosURI(nextHref)
        val sb = StringBuilder()
        sb.append(b.getTextByHref(href, nextHref))
        var guard = 0
        while (true) {
            if (nextPos != null && section.frags.any { it.index == nextPos.fid }) break
            section = section.next ?: break
            if (!section.linear) continue
            if (section.href == nextHref) break
            if (b.sectionIdMap[section.index] != null) break
            if (++guard > b.sections.size) break // 链表成环/数据损坏时兜底，避免死循环
            sb.append(b.getSectionText(section))
        }
        return sb.toString()
    }

    /** 从一段正文 HTML 提取章节标题：h1-h6 → 居中粗体段 → 首个加粗；取不到返回 null。 */
    private fun extractTitle(html: String): String? {
        if (html.isBlank()) return null
        Regex("(?is)<h[1-6][^>]*>(.*?)</h[1-6]>").find(html)?.groupValues?.getOrNull(1)
            ?.let { cleanTitleText(it) }?.let { if (it.isNotBlank()) return it }
        Regex("(?is)<p[^>]*align\\s*=\\s*\"center\"[^>]*>(.*?)</p>").find(html)?.groupValues?.getOrNull(1)
            ?.let { cleanTitleText(it) }?.let { if (it.isNotBlank()) return it }
        // 裸段章节标题：<p>第一章 相依为命</p>（无 h 标签、未居中），段首为第X章/卷/回
        Regex("(?is)<p[^>]*>\\s*(第[0-9一二三四五六七八九十百千零]+[章回卷][^<]*)</p>").find(html)?.groupValues?.getOrNull(1)
            ?.let { cleanTitleText(it) }?.let { if (it.isNotBlank()) return it }
        Regex("(?is)<b[^>]*>(.*?)</b>").find(html)?.groupValues?.getOrNull(1)
            ?.let { cleanTitleText(it) }?.let { if (it.isNotBlank()) return it }
        return null
    }

    private fun cleanTitleText(s: String): String {
        val t = Regex("<[^>]+>").replace(s, "")
            .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
            .replace("&quot;", "\"").replace("&nbsp;", " ")
        return t.replace(Regex("\\s+"), " ").trim().take(48)
    }

    private fun kf6(b: KF6Book, href: String, nextHref: String, isVolume: Boolean): String? {
        if (isVolume) return ""
        var section = b.getSectionByHref(href) ?: return ""
        val sb = StringBuilder()
        sb.append(b.getSectionText(section))
        var guard = 0
        while (true) {
            section = section.next ?: break
            if (section.href == nextHref) break
            if (b.sectionIdMap[section.index] != null) break
            if (++guard > b.sections.size) break // 链表成环/数据损坏时兜底，避免死循环
            sb.append(b.getSectionText(section))
        }
        return sb.toString()
    }
}
