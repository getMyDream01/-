package com.king.novels.mobi

import com.king.novels.mobi.entities.KF6Section
import com.king.novels.mobi.entities.MobiEntryHeaders
import com.king.novels.mobi.entities.NCX
import com.king.novels.mobi.entities.TOC


/**
 * Kindle Format 6 Book
 */
class KF6Book(
    pdbFile: PDBFile,
    headers: MobiEntryHeaders,
    kf8BoundaryOffset: Int,
    resourceStart: Int
) : MobiBook(pdbFile, headers, kf8BoundaryOffset, resourceStart) {

    lateinit var sections: List<KF6Section>
    lateinit var fullText: String
    lateinit var sectionIdMap: LinkedHashMap<Int, ArrayList<TOC>>

    init {
        processSections()
        processNCX()
        processSectionsMap()
    }

    override fun getResourceByHref(href: String): ByteArray? {
        val recindex = href.substringAfter("recindex:").toIntOrNull() ?: return null
        return resourceBytes(recindex - 1)
    }

    fun getSectionText(section: KF6Section): String {
        val start = section.start.coerceIn(0, fullText.length)
        val end = section.end.coerceIn(start, fullText.length)
        return fullText.substring(start, end)
    }

    fun getSectionByHref(href: String): KF6Section? {
        val index = getIndexByHref(href)
        return sections.getOrNull(index)
    }

    private fun processSectionsMap() {
        sectionIdMap = linkedMapOf()
        if (toc == null) {
            return
        }
        fun fmap(item: TOC) {
            val index = getIndexByHref(item.href)
            if (index == -1) return
            val array = sectionIdMap.getOrPut(index) { arrayListOf() }
            array.add(item)
            item.subitems?.forEach(::fmap)
        }
        toc!!.forEach(::fmap)
    }

    private fun getIndexByHref(href: String): Int {
        val filepos = href.substringAfter("filepos:").toIntOrNull() ?: return -1
        return sections.indexOfFirst { it.end > filepos }
    }

    private fun processNCX() {
        val ncx = runCatching { getNCX() }.getOrNull()
        // 内嵌 NCX 条目可能被 level 过滤光、offset 缺失，或整本只挂一条整书节点（不可靠）：
        // 条目过少时回退用已按 pagebreak / 章节标题切好的 sections 兜底成目录，标题在抽取层从段内提取。
        if (ncx.isNullOrEmpty() || ncx.size <= 1) {
            toc = sections.map { TOC("", it.href, null) }
            return
        }
        fun fmap(item: NCX): TOC {
            val filepos = item.offset
            val href = if (filepos != null) "filepos:${filepos.toString().padStart(10, '0')}" else ""
            return TOC(item.label, href, item.children?.map(::fmap))
        }
        toc = ncx.map(::fmap)
    }

    private fun processSections() {
        // 对齐 Lumi MobiRawml：整书只做一遍标签线性扫描（原生 indexOf），不在 10M 文本上跑整书正则回溯。
        // 三类切点合并去重：pagebreak、h1-h6、裸 <p>第X章/卷/回</p>；裸段标题的正则只在单个小段上匹配。
        val raw = decompressedText()
        val text = String(raw, charset)
        fullText = text
        val size = text.length

        val cuts = scanCuts(text)

        val ranges = ArrayList<Pair<Int, Int>>()
        if (cuts.size > 1) {
            var start = 0
            for (c in cuts.drop(1)) {
                if (c > start) ranges += start to c
                start = c
            }
            if (start < size) ranges += start to size
        } else {
            ranges += 0 to size
        }

        this.sections = ranges.mapIndexed { i, (s, e) ->
            KF6Section(i, s, e, e - s, "filepos:${s.toString().padStart(10, '0')}")
        }.also { list ->
            list.forEachIndexed { i, sec -> sec.next = list.getOrNull(i + 1) }
        }
    }

    /**
     * 一遍线性扫描正文标签：记录 pagebreak、h1-h6、裸段章节标题的起点。
     * 标签名解析后，`<p>` 段切出小段再用 [titleSegmentRegex] 判断是否为章节标题。
     */
    private fun scanCuts(text: String): List<Int> {
        val n = text.length
        val cuts = ArrayList<Int>()
        var i = 0
        while (i < n) {
            val lt = text.indexOf('<', i)
            if (lt < 0) break
            var j = lt + 1
            while (j < n && text[j] <= ' ') j++
            val nameStart = j
            while (j < n) {
                val c = text[j]
                if (c == ' ' || c == '/' || c == '>' || c == '\t' || c == '\n' || c == '\r') break
                j++
            }
            val name = text.substring(nameStart, j).lowercase()
            when {
                name == "pagebreak" || name == "mbp:pagebreak" -> cuts += lt
                name.length == 2 && name[0] == 'h' && name[1] in '1'..'6' -> cuts += lt
                name == "p" -> {
                    val openEnd = text.indexOf('>', j)
                    if (openEnd < 0) break
                    val close = text.indexOf("</p>", openEnd, ignoreCase = true)
                    val segEnd = if (close < 0) n else close
                    if (isTitleSegment(text.substring(openEnd + 1, segEnd))) cuts += lt
                    i = segEnd
                    continue
                }
            }
            i = j
        }
        return cuts.distinct().sorted()
    }

    private fun isTitleSegment(seg: String): Boolean {
        val t = seg.trim()
        return titleSegmentRegex.matchEntire(t) != null
    }

    companion object {
        /** 段内章节标题：第 + 数字/中文数字 + 章/回/卷，后接少量正文；只在单个 <p> 小段上匹配。 */
        private val titleSegmentRegex = Regex("^第[0-9一二三四五六七八九十百千零]+[章回卷][^<]{0,28}$")
    }

}
