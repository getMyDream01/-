package com.king.novels

import com.king.novels.mobi.MobiExtract

/**
 * epub 一章正文 HTML → 富文本段（图片段 + 段内粗/斜/链接区间 + 段级对齐/标题/引用）。
 * 安卓端用 Jsoup 遍历 DOM 产出；纯文本兜底链路不调用。
 */
expect fun parseEpubParas(
    html: String,
    baseDir: String,
    cssSheets: List<Pair<String, String>>
): List<RichPara>

/** 两参重载：无样式表时的兜底，正文解析链路仍可按旧签名调用。 */
fun parseEpubParas(html: String, baseDir: String): List<RichPara> =
    parseEpubParas(html, baseDir, emptyList())

/**
 * epub 一章正文 HTML → 富文本补充：正文插图清单 + 批注组（段评楼层/批注图）。
 * 安卓端用 Jsoup 遍历 DOM 产出；解析失败返回空 [ChapterRich] 由渲染层兜底。
 */
expect fun parseEpubRich(html: String, baseDir: String): ChapterRich

/**
 * 本机解析各种电子书：txt / md / epub / mobi / azw3 / docx / fb2 / html / rtf。
 * 全部在手机本地做，不需要电脑上的服务。
 */
object BookParser {

    class Parsed(
        val title: String,
        val kind: String,
        val chapters: List<StoredChapter>,
        val coverBytes: ByteArray?
    )

    /** 目录条目：标题 + 留盘原文件里的定位（epub 相对路径，可带 #锚点）；纯文本章带字符偏移 start/len。
     *  level 从 1 起（NCX/nav 嵌套深度）；isGroup=true 表示有子项的顶级分组标题（不对应正文章）。 */
    class TocEntry(
        val title: String,
        val href: String,
        val start: Int = 0,
        val len: Int = 0,
        val level: Int = 0,
        val isGroup: Boolean = false
    )

    /** 只解析目录与封面的结果：不出正文，正文按需再解 */
    class TocDoc(
        val title: String,
        val kind: String,
        val entries: List<TocEntry>,
        val cover: ByteArray?
    )

    val EXTS = setOf(
        "txt", "text", "md", "markdown", "epub",
        "mobi", "azw", "azw3", "prc", "pdb",
        "fb2", "html", "htm", "xhtml", "docx", "rtf",
        "pdf", "cbz"
    )

    fun canParse(fileName: String): Boolean =
        fileName.substringAfterLast('.', "").lowercase() in EXTS ||
            fileName.substringAfterLast('.', "").isEmpty()

    /**
     * 解码：先看原始字节本身是不是干净的 UTF-8（是就直接用，不会再被单字节编码解坏）；
     * 不是才交给平台自带解码，最后再统一纠一次 mojibake。
     */
    private fun decodeAny(bytes: ByteArray, forced: String? = null): String {
        // 用户指定了编码（换编码重读）：先按它解，解不出再退回自动判断
        if (forced != null) {
            val t = decodeTextWith(bytes, forced)
            if (!t.isNullOrBlank()) return repairStored(fixMojibake(t))
        }
        val direct = utf8Strict(bytes, bytes.size)
        val base = direct ?: decodeBookText(bytes)
        // 整段纠一次；还有零散的行是乱码，就再按行纠（混着正常中文的书只能这么救）
        return repairStored(fixMojibake(base))
    }

    /** 归一化纯文本：与切章偏移基准一致（换行统一、去 BOM），纯文本按偏移截取时须先用它处理 */
    fun normalizePlain(raw: String): String =
        raw.replace("\r\n", "\n").replace('\r', '\n').removePrefix("\uFEFF")

    /** 解码并归一化纯文本，供按章偏移截取使用 */
    fun decodePlain(bytes: ByteArray): String = normalizePlain(decodeAny(bytes))

    fun parse(fileName: String, bytes: ByteArray, forcedCharset: String? = null): Parsed? {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        val doc = when (ext) {
            "", "txt", "text", "md", "markdown" -> fromText(fileName, decodeAny(bytes, forcedCharset), ext.ifBlank { "txt" })
            "epub" -> fromEpub(fileName, bytes)
            "mobi", "azw", "azw3", "prc", "pdb" -> fromMobi(fileName, bytes)
            "docx" -> fromDocx(fileName, bytes)
            "html", "htm", "xhtml", "fb2" -> fromMarkup(fileName, decodeAny(bytes, forcedCharset), ext)
            "rtf" -> fromRtf(fileName, decodeAny(bytes, forcedCharset))
            else -> null
        } ?: return null
        if (doc.chapters.isEmpty()) return null
        // 存储前再逐章过一遍乱码纠偏：一本里混着正常中文和乱码时，整段纠会整段放弃
        var fixed = 0
        val clean = doc.chapters.map { c ->
            val t = repairStored(c.title)
            val b = repairStored(c.body)
            if (t !== c.title || b !== c.body) fixed++
            if (t === c.title && b === c.body) c else StoredChapter(t, b, isVolume = c.isVolume)
        }
        if (fixed > 0) AppLog.i("decode", "${doc.title} 逐章纠回 $fixed 章乱码")
        return if (fixed > 0) Parsed(doc.title, doc.kind, clean, doc.coverBytes) else doc
    }

    // ── 纯文本 ──

    private fun fromText(fileName: String, text0: String, kind: String): Parsed? {
        val text = text0.trim()
        if (text.isBlank()) return null
        var chapters = splitChapters(text)
        // 一整本没分段：按 3000 字上下切
        if (chapters.size <= 1 && text.length > 12000) chapters = chunk(text, 3000)
        return Parsed(titleOf(fileName, text), kind, chapters, null)
    }

    private fun titleOf(fileName: String, text: String): String {
        val first = text.split('\n').map { it.trim() }.firstOrNull { it.isNotEmpty() }
        val looksTitle = first != null && first.length in 2..28 &&
            !first.startsWith("第") && !first.contains("章节")
        return if (looksTitle) first!! else cleanTitle(fileName.substringBeforeLast('.', fileName))
    }

    private fun chunk(text: String, size: Int): List<StoredChapter> {
        val out = ArrayList<StoredChapter>()
        var i = 0
        var n = 0
        while (i < text.length) {
            var end = (i + size).coerceAtMost(text.length)
            if (end < text.length) {
                val nl = text.lastIndexOf('\n', end)
                if (nl > i + size / 3) end = nl
            }
            val body = text.substring(i, end).trim()
            if (body.isNotEmpty()) out.add(StoredChapter("第${n + 1}节", body))
            n++
            i = maxOf(end, i + 1)
        }
        return out
    }

    private fun fromMarkup(fileName: String, raw: String, kind: String): Parsed? {
        val title = when (kind) {
            "fb2" -> Regex("<book-title>([^<]+)</book-title>").find(raw)?.groupValues?.get(1)?.trim()
            else -> Regex("(?is)<title>([^<]{1,40})</title>").find(raw)?.groupValues?.get(1)?.trim()
        }?.takeIf { it.isNotBlank() } ?: cleanTitle(fileName.substringBeforeLast('.', fileName))
        val text = plainText(raw)
        if (text.isBlank()) return null
        var chapters = splitByHeadings(raw) ?: splitChapters(text)
        // 只有真的一章都没切出来才按字数硬切；已经切出带名回目就别把书名丢进「第N节」
        if (chapters.size <= 1 && text.length > 12000) chapters = chunk(text, 3000)
        return Parsed(title, kind, chapters, null)
    }

    /** 有 <h1>/<h2>/<h3> 的书按标题切章（散文集、合集这类没有「第X章」的书只能这么切）；标题太少就返回 null */
    private fun splitByHeadings(html: String): List<StoredChapter>? {
        val re = Regex("(?is)<h[1-3][^>]*>(.*?)</h[1-3]>")
        val hits = re.findAll(html).toList()
        if (hits.size < 3) return null
        val out = ArrayList<StoredChapter>(hits.size + 1)
        val pre = html.substring(0, hits.first().range.first)
        if (pre.length > 400) {
            val head = plainText(pre).trim()
            if (head.length > 40) out.add(StoredChapter("卷首", head))
        }
        for ((k, m) in hits.withIndex()) {
            val title = plainText(m.groupValues[1]).replace('\n', ' ').trim().take(48)
            val from = m.range.last + 1
            val to = if (k + 1 < hits.size) hits[k + 1].range.first else html.length
            if (to <= from) continue
            val body = plainText(html.substring(from, to)).trim()
            if (body.isEmpty() && title.isEmpty()) continue
            out.add(StoredChapter(title.ifEmpty { "第${out.size + 1}节" }, body))
        }
        if (out.size < 3) return null
        return out
    }

    private fun fromRtf(fileName: String, raw: String): Parsed? {
        var t = raw
            .replace(Regex("\\\\'[0-9a-fA-F]{2}"), "?")
            .replace(Regex("\\\\par\\b"), "\n")
            .replace(Regex("\\\\line\\b"), "\n")
            .replace(Regex("\\\\tab\\b"), "\t")
            .replace(Regex("\\\\u-?[0-9]{1,6} ?"), " ")
            .replace(Regex("\\\\[a-zA-Z]+-?[0-9]* ?"), "")
            .replace(Regex("[{}]"), "")
        t = plainText(t)
        if (t.isBlank()) return null
        var chapters = splitChapters(t)
        if (chapters.size <= 1 && t.length > 12000) chapters = chunk(t, 3000)
        return Parsed(cleanTitle(fileName.substringBeforeLast('.', fileName)), "rtf", chapters, null)
    }

    // ── EPUB ──

    /** 懒加载：只解析 epub 目录（标题 + 条目 href）与封面，不解析正文。正文由 [epubChapterText] 按需取。 */
    fun parseTocEpub(fileName: String, bytes: ByteArray): TocDoc? {
        val zip = unzipBytes(bytes) ?: return null
        fun entry(path: String): ByteArray? =
            zip[path] ?: zip.entries.firstOrNull { it.key.replace('\\', '/').endsWith("/" + path) }?.value
                ?: zip.entries.firstOrNull { it.key.endsWith(path) }?.value

        val container = entry("META-INF/container.xml")?.let { decodeBookText(it) } ?: return null
        val rootPath = Regex("full-path=\"([^\"]+)\"").find(container)?.groupValues?.get(1)
            ?: Regex("full-path='([^']+)'").find(container)?.groupValues?.get(1)
            ?: return null
        val opf = entry(rootPath)?.let { decodeBookText(it) } ?: return null
        val baseDir = if (rootPath.contains('/')) rootPath.substringBeforeLast('/') + "/" else ""

        val title = Regex("(?is)<dc:title[^>]*>([^<]*)</dc:title>").find(opf)?.groupValues?.get(1)?.trim()
            ?.takeIf { it.isNotBlank() } ?: cleanTitle(fileName.substringBeforeLast('.', fileName))

        val items = HashMap<String, Triple<String, String, String>>()
        Regex("<item\\s[^>]*>").findAll(opf).forEach { m ->
            val s = m.value
            val id = attr(s, "id")
            val href = attr(s, "href")
            if (id != null && href != null) items[id] = Triple(href, attr(s, "media-type").orEmpty(), attr(s, "properties").orEmpty())
        }
        val order = Regex("<itemref\\s[^>]*>").findAll(opf).mapNotNull { attr(it.value, "idref") }.toList()

        // 目录优先 NCX（EPUB2），其次 nav Document（EPUB3）；都解析不出再按 spine 平铺兜底。
        val ncxPath = items.values.firstOrNull { it.second == "application/x-dtbncx+xml" }?.first
            ?: items.values.firstOrNull { it.first.endsWith(".ncx", true) }?.first
        var ncxEntries: List<TocEntry> = emptyList()
        if (ncxPath != null) {
            val ncx = entry(baseDir + ncxPath)?.let { decodeBookText(it) }
            if (ncx != null) ncxEntries = parseNcxToc(ncx)
        }
        val navHref = items.entries.firstOrNull { it.value.third.contains("nav") }?.value?.first
        var navEntries: List<TocEntry> = emptyList()
        if (navHref != null) {
            val nav = entry(baseDir + navHref)?.let { decodeBookText(it) }
            if (nav != null) navEntries = parseNavToc(nav)
        }
        val tocEntries = ncxEntries.ifEmpty { navEntries }

        val entries = ArrayList<TocEntry>()
        var coverAdded = false
        val byToc = tocEntries.associateBy { it.href.substringBefore('#') }
        order.forEach { id ->
            val it = items[id] ?: return@forEach
            if (isCoverResource(it.first)) {
                if (!coverAdded) {
                    entries.add(TocEntry("封面", COVER_CHAPTER_MARK))
                    coverAdded = true
                }
                return@forEach
            }
            val key = it.first.substringBefore('#')
            val toc = byToc[key]
            if (toc != null) {
                entries += toc
            } else {
                val raw = entry(baseDir + it.first) ?: return@forEach
                val t = Regex("(?is)<h[1-3][^>]*>([^<]{1,60})</h[1-3]>").find(decodeBookText(raw))?.groupValues?.get(1)?.trim()
                    ?: "第${entries.size + 1}节"
                entries.add(TocEntry(t, it.first))
            }
        }
        if (entries.isEmpty()) return null

        var cover: ByteArray? = null
        val coverId = Regex("name=\"cover\"\\s+content=\"([^\"]+)\"").find(opf)?.groupValues?.get(1)
            ?: Regex("content=\"([^\"]+)\"\\s+name=\"cover\"").find(opf)?.groupValues?.get(1)
        val coverItem = items.entries.firstOrNull { it.value.third.contains("cover-image") }
            ?: items.entries.firstOrNull { it.key == coverId }
            ?: items.entries.firstOrNull { it.value.second.startsWith("image/") && it.value.first.contains("cover", true) }
        if (coverItem != null) cover = entry(baseDir + coverItem.value.first)
        if (cover == null) {
            val firstImg = Regex("<img[^>]+src=\"([^\"]+)\"").find(opf)?.groupValues?.get(1)
            if (firstImg != null) cover = entry(baseDir + firstImg)
        }
        return TocDoc(title, "epub", entries, cover)
    }

    /** 懒加载：从留盘解压出的 epub zip 里按 href 取一章正文（纯文本）。 */
    fun epubChapterText(zip: Map<String, ByteArray>, href: String): String {
        val raw = epubRaw(zip, href) ?: return ""
        return plainText(decodeAny(raw))
    }

    /** 懒加载：从 epub zip 里取一章的富文本补充（正文插图 + 批注组）；纯文本兜底仍在 body。 */
    fun epubChapterRich(zip: Map<String, ByteArray>, href: String): ChapterRich {
        val raw = epubRaw(zip, href) ?: return ChapterRich()
        val html = decodeAny(raw)
        val baseDir = href.substringBefore('#').substringBeforeLast('/', "")
        return runCatching { parseEpubRich(html, baseDir) }.getOrDefault(ChapterRich())
    }

    /**
     * 懒加载：把一章 epub 正文按 HTML 段切成富文本段（文本段 / 图片段）。
     * 只保留常用语义：粗/斜/居中/引用缩进；复杂 CSS 样式不做全量复刻。
     * 纯文本兜底仍走 [epubChapterText]，这里只补充段模型与样式，解析失败返回空列表由渲染层兜底。
     */
    fun epubChapterParas(zip: Map<String, ByteArray>, href: String): List<RichPara> {
        val raw = epubRaw(zip, href) ?: return emptyList()
        val html = decodeAny(raw)
        val baseDir = href.substringBefore('#').substringBeforeLast('/', "")
        val cssSheets = extractStylesheets(html, baseDir, zip)
        return runCatching { parseEpubParas(html, baseDir, cssSheets) }.getOrDefault(emptyList())
    }

    /**
     * 抽章节依赖的样式表：`<link rel="stylesheet" href>` 从留盘 zip 取文本；章节内 `<style>` 文本
     * 作为文档内联规则排在链接样式表之后（对齐 Lumi EpubCssIndex.plus 的文档顺序口径）。
     * 返回 (样式表路径, CSS 文本)，取不到的条目跳过。
     */
    private fun extractStylesheets(
        html: String,
        baseDir: String,
        zip: Map<String, ByteArray>
    ): List<Pair<String, String>> {
        val sheets = ArrayList<Pair<String, String>>()
        val linkRegex = Regex(
            """<link\b[^>]*>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        linkRegex.findAll(html).forEach { tag ->
            val attrs = tag.value
            val rel = Regex("""rel\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE)
                .find(attrs)?.groupValues?.get(1)?.lowercase().orEmpty()
            if (!rel.contains("stylesheet")) return@forEach
            val href = Regex("""href\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(attrs)?.groupValues?.get(1) ?: return@forEach
            val relPath = normalizeRel(href, baseDir) ?: return@forEach
            val bytes = zip[relPath] ?: zip.entries.firstOrNull {
                it.key.replace('\\', '/').endsWith("/$relPath")
            }?.value ?: return@forEach
            val text = decodeBookText(bytes)
            if (text.isNotBlank()) sheets += relPath to text
        }
        Regex("""<style\b[^>]*>(.*?)</style>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        ).findAll(html).forEach { m ->
            val text = m.groupValues[1].trim()
            if (text.isNotBlank()) sheets += "$baseDir(inline)" to text
        }
        return sheets
    }

    /** NCX 层级目录：深度计数法递归 navPoint，level 从 1 起；有子项的顶级条目标记为分组标题。 */
    private fun parseNcxToc(xml: String, level: Int = 1, out: MutableList<TocEntry> = mutableListOf()): List<TocEntry> {
        var from = 0
        while (from < xml.length) {
            val open = xml.indexOf("<navPoint", from)
            if (open < 0) break
            val tagEnd = xml.indexOf('>', open)
            if (tagEnd < 0) break
            var depth = 1
            var pos = tagEnd + 1
            var matched = false
            while (pos < xml.length && depth > 0) {
                val nextOpen = xml.indexOf("<navPoint", pos)
                val nextClose = xml.indexOf("</navPoint>", pos)
                if (nextClose < 0) break
                if (nextOpen in 0 until nextClose) {
                    depth++
                    pos = xml.indexOf('>', nextOpen) + 1
                } else {
                    depth--
                    if (depth == 0) {
                        processNcxPoint(xml.substring(tagEnd + 1, nextClose), level, out)
                        from = nextClose + "</navPoint>".length
                        matched = true
                        break
                    }
                    pos = nextClose + "</navPoint>".length
                }
            }
            if (!matched) break
        }
        return out
    }

    private fun processNcxPoint(block: String, level: Int, out: MutableList<TocEntry>) {
        val t = Regex("(?is)<text[^>]*>([^<]+)</text>").find(block)?.groupValues?.get(1)?.trim().orEmpty()
        val src = Regex("""<content\s+src="([^"]+)"""").find(block)?.groupValues?.get(1)
            ?: Regex("<content\\s+src='([^']+)'").find(block)?.groupValues?.get(1)
        if (t.isBlank() || src == null) return
        val hasChildren = block.contains("<navPoint")
        out += TocEntry(t, src, level = level, isGroup = hasChildren && level == 1)
        if (hasChildren) parseNcxToc(block, level + 1, out)
    }

    /** EPUB3 nav Document：递归 nav>ol>li 嵌套，level 从 1 起。 */
    private fun parseNavToc(navHtml: String): List<TocEntry> {
        val navRegex = Regex(
            """<nav[^>]*(?:epub:type="toc"|id="toc")[^>]*>(.*?)</nav>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        val navContent = navRegex.find(navHtml)?.groupValues?.get(1) ?: return emptyList()
        val out = mutableListOf<TocEntry>()
        parseNavOl(navContent, 1, out)
        return out
    }

    private fun parseNavOl(html: String, level: Int, out: MutableList<TocEntry>) {
        var from = 0
        while (from < html.length) {
            val open = html.indexOf("<li", from)
            if (open < 0) break
            val tagEnd = html.indexOf('>', open)
            if (tagEnd < 0) break
            var depth = 1
            var pos = tagEnd + 1
            var matched = false
            while (pos < html.length && depth > 0) {
                val nextOpen = html.indexOf("<li", pos)
                val nextClose = html.indexOf("</li>", pos)
                if (nextClose < 0) break
                if (nextOpen in 0 until nextClose) {
                    depth++
                    pos = html.indexOf('>', nextOpen) + 1
                } else {
                    depth--
                    if (depth == 0) {
                        processNavLi(html.substring(tagEnd + 1, nextClose), level, out)
                        from = nextClose + "</li>".length
                        matched = true
                        break
                    }
                    pos = nextClose + "</li>".length
                }
            }
            if (!matched) break
        }
    }

    private fun processNavLi(content: String, level: Int, out: MutableList<TocEntry>) {
        val aMatch = Regex("""<a[^>]*href="([^"]+)"[^>]*>([^<]+)</a>""", RegexOption.IGNORE_CASE)
            .find(content) ?: return
        val href = aMatch.groupValues[1]
        val title = aMatch.groupValues[2].trim()
        val hasChildren = content.contains("<ol")
        out += TocEntry(title, href, level = level, isGroup = hasChildren && level == 1)
        if (hasChildren) parseNavOl(content, level + 1, out)
    }

    private fun epubRaw(zip: Map<String, ByteArray>, href: String): ByteArray? {
        val key = href.substringBefore('#')
        return zip[key]
            ?: zip.entries.firstOrNull { it.key.replace('\\', '/').endsWith("/$key") }?.value
            ?: zip.entries.firstOrNull { it.key.endsWith(key) }?.value
    }

    /** 相对章目录解析图片/链接条目名；去 fragment/query、规范化 `..`/`.`，拒绝绝对路径与外链 scheme。 */
    internal fun normalizeRel(src: String, baseDir: String): String? {
        val clean = unescape(src).trim().substringBefore('#').substringBefore('?')
        if (clean.isBlank() || clean.startsWith("/") || schemeRegex.containsMatchIn(clean)) return null
        val combined = if (baseDir.isEmpty()) clean else "$baseDir/$clean"
        val segments = ArrayDeque<String>()
        for (seg in combined.replace('\\', '/').split('/')) {
            when (seg) {
                "", "." -> Unit
                ".." -> if (segments.isNotEmpty()) segments.removeLast()
                else -> segments.addLast(seg)
            }
        }
        return segments.joinToString("/").takeIf { it.isNotEmpty() }
    }

    private val schemeRegex = Regex("^[A-Za-z][A-Za-z0-9+.-]*:")

    /** 懒加载：只解析 mobi/azw3 内嵌目录骨架（标题 + 原始章节序号），正文翻开时从缓存 Out 按需取。 */
    fun parseTocMobi(fileName: String, bytes: ByteArray): TocDoc? {
        val out = MobiExtract.extract(bytes) ?: return null
        val entries = ArrayList<TocEntry>()
        out.chapters.forEachIndexed { i, (t, html) ->
            val isGroup = out.groups.getOrNull(i) ?: false
            val body = plainText(html)
            // 分组标题节点不对应独立正文，保留条目用于目录折叠/缩进；普通章空正文才跳过。
            if (!isGroup && (body.isBlank() || isTocScaffold(body))) return@forEachIndexed
            entries.add(
                TocEntry(
                    t.trim().take(48), "idx:$i",
                    level = out.levels.getOrNull(i) ?: 1,
                    isGroup = isGroup
                )
            )
        }
        if (entries.isEmpty()) return null
        val title = out.title.trim().takeIf { it.isNotBlank() }
            ?: cleanTitle(fileName.substringBeforeLast('.', fileName))
        return TocDoc(title, "mobi", entries, out.cover)
    }

    /**
     * 懒加载：文本类（txt/md/rtf/html/fb2/docx）目录解析。整本解析结果在阅读时按书缓存，
     * 导入只取标题 + 章节序号（前缀 txt:），不落 body.txt。
     */
    fun parseTocTextLike(fileName: String, bytes: ByteArray): TocDoc? {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        val plain = ext == "" || ext in setOf("txt", "text", "md", "markdown")
        if (plain) {
            val text = decodePlain(bytes)
            if (text.isBlank()) return null
            val offs = splitChaptersWithOff(text)
            if (offs.isEmpty()) return null
            val entries = offs.map { TocEntry(it.title, "txt:off", start = it.start, len = it.len) }
            return TocDoc(titleOf(fileName, text), ext.ifBlank { "txt" }, entries, null)
        }
        val parsed = parse(fileName, bytes) ?: return null
        val entries = parsed.chapters.mapIndexed { i, c -> TocEntry(c.title, "txt:$i") }
        if (entries.isEmpty()) return null
        return TocDoc(parsed.title, parsed.kind, entries, parsed.coverBytes)
    }

    /**
     * 只抽内嵌封面，不解正文。给导入前的扫描九宫格用；抽不到返回 null，界面回落默认封面样式。
     * txt/md/rtf 这类纯文本没有内嵌封面，pdf/cbz 是图片页本次不抽，直接返回 null。
     */
    fun extractCover(fileName: String, bytes: ByteArray): ByteArray? = runCatching {
        when (fileName.substringAfterLast('.', "").lowercase()) {
            "epub" -> parseTocEpub(fileName, bytes)?.cover
            "mobi", "azw", "azw3", "prc", "pdb" -> parseTocMobi(fileName, bytes)?.cover
            "docx", "fb2", "html", "htm", "xhtml" -> parseTocTextLike(fileName, bytes)?.cover
            else -> null
        }
    }.getOrNull()

    private fun fromEpub(fileName: String, bytes: ByteArray): Parsed? {
        val zip = unzipBytes(bytes) ?: return null
        fun entry(path: String): ByteArray? =
            zip[path] ?: zip.entries.firstOrNull { it.key.replace('\\', '/').endsWith("/" + path) }?.value
                ?: zip.entries.firstOrNull { it.key.endsWith(path) }?.value

        val container = entry("META-INF/container.xml")?.let { decodeBookText(it) } ?: return null
        val rootPath = Regex("full-path=\"([^\"]+)\"").find(container)?.groupValues?.get(1)
            ?: Regex("full-path='([^']+)'").find(container)?.groupValues?.get(1)
            ?: return null
        val opf = entry(rootPath)?.let { decodeBookText(it) } ?: return null
        val baseDir = if (rootPath.contains('/')) rootPath.substringBeforeLast('/') + "/" else ""

        val title = Regex("(?is)<dc:title[^>]*>([^<]*)</dc:title>").find(opf)?.groupValues?.get(1)?.trim()
            ?.takeIf { it.isNotBlank() } ?: cleanTitle(fileName.substringBeforeLast('.', fileName))

        // manifest：id → (href, mediaType, properties)
        val items = HashMap<String, Triple<String, String, String>>()
        Regex("<item\\s[^>]*>").findAll(opf).forEach { m ->
            val s = m.value
            val id = attr(s, "id")
            val href = attr(s, "href")
            if (id != null && href != null) {
                items[id] = Triple(href, attr(s, "media-type").orEmpty(), attr(s, "properties").orEmpty())
            }
        }

        // spine 顺序
        val order = Regex("<itemref\\s[^>]*>").findAll(opf).mapNotNull { attr(it.value, "idref") }.toList()

        // NCX 里的目录标题
        val ncxPath = items.values.firstOrNull { it.second == "application/x-dtbncx+xml" }?.first
            ?: items.values.firstOrNull { it.first.endsWith(".ncx", true) }?.first
        val ncxTitles = HashMap<String, String>()
        if (ncxPath != null) {
            val ncx = entry(baseDir + ncxPath)?.let { decodeBookText(it) }
            if (ncx != null) {
                Regex("(?is)<navPoint[^>]*>(.*?)</navPoint>").findAll(ncx).forEach { m ->
                    val block = m.groupValues[1]
                    val t = Regex("(?is)<text>([^<]*)</text>").find(block)?.groupValues?.get(1)?.trim().orEmpty()
                    val src = Regex("src=\"([^\"]+)\"").find(block)?.groupValues?.get(1)
                        ?: Regex("src='([^']+)'").find(block)?.groupValues?.get(1)
                    if (t.isNotBlank() && src != null) ncxTitles[src.substringBefore('#')] = t
                }
            }
        }

        val chapters = ArrayList<StoredChapter>()
        var coverAdded = false
        order.forEach { id ->
            val it = items[id] ?: return@forEach
            // 对齐范例 EpubFile：封面/扉页资源（titlepage.xhtml、cover.xhtml …）保留为一章，
            // 整页只放封面大图，书名/作者/分类那些字不进正文；同一本书只挂一个封面章
            if (isCoverResource(it.first)) {
                if (!coverAdded) {
                    chapters.add(StoredChapter("封面", COVER_CHAPTER_MARK))
                    coverAdded = true
                }
                return@forEach
            }
            val path = baseDir + it.first
            val raw = entry(path) ?: return@forEach
            val text = plainText(decodeAny(raw))
            if (text.isBlank()) return@forEach
            val key = it.first.substringBefore('#')
            val t = ncxTitles[key]
                ?: Regex("(?is)<h[1-3][^>]*>([^<]{1,60})</h[1-3]>").find(decodeBookText(raw))?.groupValues?.get(1)?.trim()
                ?: "第${chapters.size + 1}节"
            chapters.add(StoredChapter(t, text))
        }
        if (chapters.isEmpty()) return null

        // 封面
        var cover: ByteArray? = null
        val coverId = Regex("name=\"cover\"\\s+content=\"([^\"]+)\"").find(opf)?.groupValues?.get(1)
            ?: Regex("content=\"([^\"]+)\"\\s+name=\"cover\"").find(opf)?.groupValues?.get(1)
        val coverItem = items.entries.firstOrNull { it.value.third.contains("cover-image") }
            ?: items.entries.firstOrNull { it.key == coverId }
            ?: items.entries.firstOrNull { it.value.second.startsWith("image/") && it.value.first.contains("cover", true) }
        if (coverItem != null) cover = entry(baseDir + coverItem.value.first)
        if (cover == null) {
            // 正文里引用的第一张图，通常是封面
            val firstImg = Regex("<img[^>]+src=\"([^\"]+)\"").find(opf)?.groupValues?.get(1)
            if (firstImg != null) cover = entry(baseDir + firstImg)
        }
        return Parsed(title, "epub", chapters, cover)
    }

    /** epub 纯封面/扉页资源：href 命名带 titlepage 或 cover（对齐范例 EpubFile.getBody 的判定） */
    private fun isCoverResource(href: String): Boolean {
        val h = href.lowercase()
        return h.contains("titlepage") || h.contains("cover")
    }

    // ── DOCX ──

    private fun fromDocx(fileName: String, bytes: ByteArray): Parsed? {
        val zip = unzipBytes(bytes) ?: return null
        val body = zip["word/document.xml"] ?: return null
        var raw = decodeBookText(body)
        raw = raw.replace(Regex("</w:p>"), "\n\n")
            .replace(Regex("<w:br[^>]*/>"), "\n")
            .replace(Regex("<w:tab[^>]*/>"), "\t")
        val text = plainText(raw)
        if (text.isBlank()) return null
        val title = zip["docProps/core.xml"]?.let {
            Regex("<dc:title>([^<]*)</dc:title>").find(decodeBookText(it))?.groupValues?.get(1)?.trim()
        }?.takeIf { it.isNotBlank() } ?: cleanTitle(fileName.substringBeforeLast('.', fileName))
        var chapters = splitChapters(text)
        if (chapters.size <= 1 && text.length > 12000) chapters = chunk(text, 3000)
        return Parsed(title, "docx", chapters, null)
    }

    // ── MOBI / AZW ──

    private fun fromMobi(fileName: String, bytes: ByteArray): Parsed? {
        if (bytes.size < 128) return null

        // 优先：按内嵌目录骨架（KF8/KF6 内嵌 NCX）分章，目录条目不再混进卷首正文
        MobiExtract.extract(bytes)?.let { out ->
            val chapters = out.chapters.mapNotNull { (t, html) ->
                val body = plainText(html)
                if (body.isBlank() || isTocScaffold(body)) return@mapNotNull null
                StoredChapter(t.trim().take(48), body)
            }
            if (chapters.isNotEmpty()) {
                val title = out.title.trim().takeIf { it.isNotBlank() }
                    ?: cleanTitle(fileName.substringBeforeLast('.', fileName))
                return Parsed(
                    title,
                    fileName.substringAfterLast('.', "mobi").lowercase(),
                    chapters,
                    out.cover
                )
            }
        }

        val numRecords = be16(bytes, 76)
        if (numRecords <= 2 || numRecords > 200000) return null
        val off = IntArray(numRecords + 1)
        for (i in 0 until numRecords) off[i] = be32(bytes, 78 + i * 8)
        off[numRecords] = bytes.size
        for (i in 0 until numRecords) if (off[i] <= 0 || off[i] > bytes.size) return null
        if (off[0] >= off[1]) return null
        val r0 = bytes.copyOfRange(off[0], off[1])
        if (r0.size < 16) return null
        val compression = be16(r0, 0)
        val textLen = be32(r0, 4)
        var recCount = be16(r0, 8)
        if (recCount <= 0 || recCount >= numRecords) recCount = numRecords - 1

        var codePage = 1252
        var title: String? = null
        var coverOffset = -1
        var firstImage = -1
        if (r0.size >= 132 && String(r0, 16, 4, Charsets.US_ASCII) == "MOBI") {
            codePage = be32(r0, 28)
            firstImage = be32(r0, 16 + 0x6C).let { if (it in 1 until numRecords) it else -1 }
            val hlen = be32(r0, 20)
            val exth = 16 + hlen
            if (exth in 1 until r0.size - 4 && String(r0, exth, 4, Charsets.US_ASCII) == "EXTH") {
                val count = be32(r0, exth + 8)
                var p = exth + 12
                var k = 0
                while (k < count && p + 8 <= r0.size) {
                    val type = be32(r0, p)
                    val len = be32(r0, p + 4)
                    if (len < 8 || p + len > r0.size) break
                    if (type == 99) title = decodeMobiText(r0, p + 8, len - 8)
                    if (type == 201) coverOffset = be32(r0, p + 8)
                    p += len
                    k++
                }
            }
        }

        // 关键：正文是一条连续的字节流，被切成了一条条记录。
        // ① 每条记录末尾还挂着 MOBI 的 extra-data 尾巴（长度每条不同），不切掉就是脏字节；
        // ② 一个汉字三个字节，会被记录边界劈成两半。
        // 所以必须「每条记录先切成正好 record_size 字节 → 全部拼成一个大 ByteArray → 只解码一次」，
        // 以前是每条记录单独解码再拼字符串，几乎每条都从半截汉字开始，整条记录就被当成西文解成乱码。
        val rsize = be16(r0, 10)
        val chunks = ArrayList<ByteArray>(recCount)
        var total = 0
        var trimmed = 0
        for (i in 1..recCount) {
            if (off[i] >= off[i + 1]) continue
            val slice = bytes.copyOfRange(off[i], off[i + 1])
            var dec: ByteArray = when (compression) {
                1 -> slice
                2 -> palmDoc(slice)
                else -> return null
            }
            if (i < recCount && rsize > 0 && dec.size > rsize) {
                trimmed++
                dec = dec.copyOfRange(0, rsize)
            }
            if (dec.isEmpty()) continue
            chunks.add(dec)
            total += dec.size
        }
        if (total <= 0) return null
        var all = ByteArray(total)
        var pos = 0
        for (c in chunks) { c.copyInto(all, pos); pos += c.size }
        if (textLen in 1..all.size) all = all.copyOfRange(0, textLen)
        val html = decodeAny(all)
        AppLog.i("decode", "mobi 记录 ${chunks.size} 条 / 切尾 $trimmed 条 / 正文 ${all.size} 字节")

        val text = plainText(html)
        if (text.isBlank()) return null
        var chapters = splitByHeadings(html) ?: splitChapters(text)
        // 已经切出带名回目就别硬切成「第N节」：太长的章交给 fitChapters 按 6000 字续编（一）（二）
        if (chapters.size <= 1 && text.length > 12000) chapters = chunk(text, 3000)

        var cover: ByteArray? = null
        fun imageAt(rec: Int): ByteArray? {
            if (rec !in 1 until numRecords || off[rec] >= off[rec + 1]) return null
            val img = bytes.copyOfRange(off[rec], off[rec + 1])
            return if (isImage(img)) img else null
        }
        if (coverOffset >= 0) {
            // EXTH 的封面号是相对第一张图记录的；有些书 firstImage 没填（0）
            val base = if (firstImage > 0) firstImage else 1
            cover = imageAt(base + coverOffset)
        }
        if (cover == null) {
            // 兜底：正文记录之后的第一个图片记录，一般就是封面
            val from = maxOf(recCount + 1, 2)
            for (i in from until numRecords) {
                val im = imageAt(i)
                if (im != null) { cover = im; break }
            }
        }
        return Parsed(title?.trim()?.takeIf { it.isNotBlank() } ?: cleanTitle(fileName.substringBeforeLast('.', fileName)),
            fileName.substringAfterLast('.', "mobi").lowercase(), chapters, cover)
    }

    private fun decodeMobiText(b: ByteArray, p: Int, n: Int): String {
        if (n <= 0) return ""
        val slice = b.copyOfRange(p, p + n)
        return decodeBookText(slice)
    }

    private fun palmDoc(src: ByteArray): ByteArray {
        var buf = ByteArray((src.size * 3).coerceAtLeast(4096))
        var size = 0
        var i = 0
        while (i < src.size) {
            val c = src[i].toInt() and 0xFF
            when {
                c == 0 -> { if (size + 1 > buf.size) buf = buf.copyOf(maxOf(buf.size * 2, size + 1)); buf[size++] = 0; i++ }
                c <= 8 -> {
                    i++
                    var k = 0
                    while (k < c && i < src.size) {
                        if (size + 1 > buf.size) buf = buf.copyOf(maxOf(buf.size * 2, size + 1))
                        buf[size++] = src[i]
                        i++; k++
                    }
                }
                c <= 0x7F -> { if (size + 1 > buf.size) buf = buf.copyOf(maxOf(buf.size * 2, size + 1)); buf[size++] = c.toByte(); i++ }
                c <= 0xBF -> {
                    if (i + 1 >= src.size) break
                    val v = (c shl 8) or (src[i + 1].toInt() and 0xFF)
                    val dist = (v shr 3) and 0x7FF
                    val len = (v and 0x07) + 3
                    if (dist <= 0 || dist > size) { i += 2; continue }
                    if (size + len > buf.size) buf = buf.copyOf(maxOf(buf.size * 2, size + len))
                    for (k in 0 until len) {
                        val pos = size - dist
                        if (pos < 0) break
                        buf[size] = buf[pos]
                        size++
                    }
                    i += 2
                }
                else -> {
                    if (size + 2 > buf.size) buf = buf.copyOf(maxOf(buf.size * 2, size + 2))
                    buf[size++] = ' '.code.toByte()
                    buf[size++] = (c xor 0x80).toByte()
                    i++
                }
            }
        }
        return buf.copyOfRange(0, size)
    }

    // ── 编码纠偏 ──

    /**
     * 有的书是「UTF-8 正文被当成单字节西文编码解出来」的乱码（ä¸æ–‡ 那种，还夹着 ă/Ĉ/Ư 这类东欧、越南字符）。
     * 按几种常见单字节编码反向拼回字节，再用严格 UTF-8 解一次；汉字变多了就采用，最多试三轮。
     */
    fun fixMojibake(s: String): String {
        if (s.isEmpty()) return s
        var cur = s
        var best = cjkScore(s)
        var round = 0
        while (round < 3) {
            var next: Pair<String, Int>? = null
            for (t in TABLES) {
                val cand = unmojibake(cur, t) ?: continue
                val sc = cjkScore(cand)
                if (sc > best && (next == null || sc > next.second)) next = cand to sc
            }
            val pick = next ?: break
            cur = pick.first
            best = pick.second
            round++
        }
        return cur
    }

    /** 这一行像不像「UTF-8 被当成西文单字节解出来」的乱码 */
    private fun looksMojibakeLine(l: String): Boolean {
        if (l.length < 12) return false
        val cjk = cjkScore(l)
        if (cjk * 6 > l.length) return false      // 汉字够多，就当它正常
        var odd = 0
        for (c in l) {
            val v = c.code
            if (v in 0xC0..0x24F || v in 0x80..0xBF) odd++
        }
        return odd * 5 > l.length                 // 两成以上是拉丁扩展/怪符号，判乱码
    }

    /**
     * 已经躺在书库里的文字如果带乱码，按行单独纠一次。
     * 整本一起纠会被「本来就正常的那几段中文」卡住（反拼不出字节就整段放弃），
     * 按行纠就只动坏掉的行，正常行一个字不改。
     */
    fun repairStored(s: String): String {
        if (s.length < 12) return s
        var changed = 0
        val out = StringBuilder(s.length)
        var first = true
        for (ln in s.split('\n')) {
            if (!first) out.append('\n')
            first = false
            if (looksMojibakeLine(ln)) {
                val fixed = fixMojibake(ln)
                if (cjkScore(fixed) > cjkScore(ln) + 2) {
                    changed++
                    out.append(fixed)
                    continue
                }
            }
            out.append(ln)
        }
        if (changed == 0) return s
        AppLog.i("decode", "按行纠回 $changed 段乱码")
        return out.toString()
    }

    private fun cjkScore(s: String): Int {
        var n = 0
        for (c in s) {
            val v = c.code
            if (v in 0x4E00..0x9FFF || v in 0x3400..0x4DBF || v in 0x3000..0x303F ||
                v in 0xFF00..0xFFEF || v in 0x2018..0x201D
            ) n++
        }
        return n
    }

    /** 把已经被解坏的一段文字，按 table 反拼字节再严格解 UTF-8；解不出来就返回 null */
    private fun unmojibake(s: String, table: Array<Int?>): String? {
        val bytes = ByteArray(s.length)
        var n = 0
        var bad = false
        var ascii = 0
        for (c in s) {
            val v = c.code
            if (v < 0x80) { bytes[n++] = v.toByte(); ascii++; continue }
            // 表里存的是「字节 → 字符」，这里要反查：同一个字符可能在 0x80..0xFF 里对应的那一个
            var b = -1
            for (k in 0..127) if (table[k] == v) { b = 0x80 + k; break }
            if (b < 0) { bad = true; break }
            bytes[n++] = b.toByte()
        }
        if (bad || n == 0) return null
        if (ascii * 10 > n * 9) return null          // 几乎全是正常字符，不用折腾
        return utf8Strict(bytes, n)
    }

    private fun utf8Strict(b: ByteArray, len: Int): String? {
        val sb = StringBuilder(len)
        var i = 0
        while (i < len) {
            val c = b[i].toInt() and 0xFF
            when {
                c < 0x80 -> { sb.append(c.toChar()); i++ }
                c < 0xC2 -> return null
                c <= 0xDF -> {
                    if (i + 1 >= len) return null
                    val c1 = b[i + 1].toInt() and 0xFF
                    if (c1 !in 0x80..0xBF) return null
                    sb.append((((c and 0x1F) shl 6) or (c1 and 0x3F)).toChar())
                    i += 2
                }
                c <= 0xEF -> {
                    if (i + 2 >= len) return null
                    val c1 = b[i + 1].toInt() and 0xFF
                    val c2 = b[i + 2].toInt() and 0xFF
                    if (c1 !in 0x80..0xBF || c2 !in 0x80..0xBF) return null
                    val cp = ((c and 0x0F) shl 12) or ((c1 and 0x3F) shl 6) or (c2 and 0x3F)
                    if (cp in 0xD800..0xDFFF) return null
                    sb.append(cp.toChar())
                    i += 3
                }
                c <= 0xF4 -> {
                    if (i + 3 >= len) return null
                    val c1 = b[i + 1].toInt() and 0xFF
                    val c2 = b[i + 2].toInt() and 0xFF
                    val c3 = b[i + 3].toInt() and 0xFF
                    if (c1 !in 0x80..0xBF || c2 !in 0x80..0xBF || c3 !in 0x80..0xBF) return null
                    val cp = ((c and 0x07) shl 18) or ((c1 and 0x3F) shl 12) or ((c2 and 0x3F) shl 6) or (c3 and 0x3F)
                    if (cp > 0x10FFFF) return null
                    if (cp > 0xFFFF) {
                        val v = cp - 0x10000
                        sb.append((0xD800 + (v shr 10)).toChar())
                        sb.append((0xDC00 + (v and 0x3FF)).toChar())
                    } else sb.append(cp.toChar())
                    i += 4
                }
                else -> return null
            }
        }
        return sb.toString()
    }

    // 单字节编码 0x80..0xFF 对应的字符，用来把乱码反推回原始字节
    private val CP1252: Array<Int?> = intArrayOf(
        0x20AC, 0, 0x201A, 0x0192, 0x201E, 0x2026, 0x2020, 0x2021,
        0x02C6, 0x2030, 0x0160, 0x2039, 0x0152, 0, 0x017D, 0,
        0, 0x2018, 0x2019, 0x201C, 0x201D, 0x2022, 0x2013, 0x2014,
        0x02DC, 0x2122, 0x0161, 0x203A, 0x0153, 0, 0x017E, 0x0178
    ).let { arr ->
        // 0x80..0xFF 一共 128 个：前 32 个用上面的表；cp1252 里没定义的那几个字节，
        // Java 解出来是 U+0081 这类控制字符，所以补成控制字符才反查得回去
        Array<Int?>(128) { i -> if (i < 32) (arr[i].takeIf { it != 0 } ?: (0x80 + i)) else 0xA0 + i }
    }

    // Latin-1：0x80..0xFF 就是自身
    private val LATIN1: Array<Int?> = Array(128) { i -> 0x80 + i }

    private val TABLES: List<Array<Int?>> = listOf(CP1252, LATIN1)


    // 书内跳转链接（目录条目锚点）：filepos / kindle:pos / kindle:flow
    private val tocLinkRegex = Regex("filepos|kindle:pos|kindle:flow", RegexOption.IGNORE_CASE)

    /**
     * 剥掉内嵌目录导航块：只含书内跳转链接的 p/blockquote/div/li 整块移除，
     * sgc-toc 容器整块移除，裸目录锚点置空。目录条目是链接，正文标题是裸文本，
     * 所以按「是否带书内链接」区分，不会误伤正文里的回目标题。
     */
    private fun stripTocNav(s: String): String {
        var x = s
        x = Regex("(?is)<div[^>]*sgc-toc-title[^>]*>.*?</div>").replace(x, " ")
        x = Regex("(?is)<div[^>]*sgc-toc-level[^>]*>.*?</div>").replace(x, " ")
        for (tag in listOf("p", "blockquote", "div", "li")) {
            val pat = Regex("(?is)<$tag\\b[^>]*>(.*?)</$tag>")
            x = pat.replace(x) { m ->
                val inner = m.groupValues[1]
                if (tocLinkRegex.containsMatchIn(inner)) {
                    val txt = Regex("(?s)<[^>]+>").replace(inner, "").trim()
                    if (txt.isEmpty()) " " else m.groupValues[0]
                } else m.groupValues[0]
            }
        }
        x = Regex("(?is)<a\\s[^>]*(filepos|kindle:pos|kindle:flow)[^>]*>.*?</a>").replace(x, " ")
        return x
    }

    /** 整章剥掉目录链接后只剩「目录 / Contents / Table of Contents」标题，这种空架子章丢弃 */
    private fun isTocScaffold(body: String): Boolean {
        val t = body.replace(Regex("[\\s　:：.。]"), "")
        if (t.length > 20) return false
        return t == "目录" || t.equals("Contents", true) || t.equals("TableofContents", true)
    }

    fun plainText(s0: String): String {
        var s = stripTocNav(s0)
        s = s.replace(Regex("(?s)<head.*?</head>"), " ")
            .replace(Regex("(?is)<title>.*?</title>"), " ")
            .replace(Regex("(?s)<style.*?</style>"), " ")
            .replace(Regex("(?s)<script.*?</script>"), " ")
            .replace(Regex("(?s)<!--.*?-->"), "")
            // 超链接：外链留成「文字（网址）」，正文里看得见也能点开；书内跳转（#/相对路径）只留文字
            .replace(Regex("(?is)<a\\s[^>]*href\\s*=\\s*\"([^\"]+)\"[^>]*>(.*?)</a>")) { m ->
                val href = unescape(m.groupValues[1]).trim()
                val label = unescape(m.groupValues[2].replace(Regex("(?s)<[^>]+>"), "")).trim()
                when {
                    !href.startsWith("http", true) -> label
                    label.isEmpty() -> href
                    label == href -> href
                    else -> "$label（$href）"
                }
            }
            .replace(Regex("(?i)<a\\s[^>]*href\\s*=\\s*'([^']+)'[^>]*>(.*?)</a>")) { m ->
                val href = unescape(m.groupValues[1]).trim()
                val label = unescape(m.groupValues[2].replace(Regex("(?s)<[^>]+>"), "")).trim()
                when {
                    !href.startsWith("http", true) -> label
                    label.isEmpty() -> href
                    label == href -> href
                    else -> "$label（$href）"
                }
            }
            // 内置版式：分隔线当空行，引用块每行缩进两格
            .replace(Regex("(?i)<hr[^>]*>"), "\n\n")
            .replace(Regex("(?is)<blockquote[^>]*>(.*?)</blockquote>")) { m ->
                val body = m.groupValues[1].replace(Regex("(?s)<[^>]+>"), "").trim()
                "\n" + body.lines().joinToString("\n") { "　　" + it.trim() } + "\n"
            }
            .replace(Regex("(?i)<br\\s*/?>"), "\n")
            .replace(Regex("(?i)</(p|div|li|h[1-6]|tr|blockquote|section|title)>"), "\n\n")
            .replace(Regex("(?s)<[^>]+>"), "")
        s = unescape(s).replace("\r\n", "\n").replace('\r', '\n')
        // 目录锚点标题被剥成裸文本后，整行只剩「Table of Contents / Contents」的也一并去掉
        s = s.replace(Regex("(?im)^[ \t]*Table of Contents[ \t]*$", RegexOption.IGNORE_CASE), "")
            .replace(Regex("(?im)^[ \t]*Contents[ \t]*$", RegexOption.IGNORE_CASE), "")
        s = s.replace(Regex("[ \t\u00A0]+\n"), "\n")
            .replace(Regex("\n{3,}"), "\n\n")
        // 中文段落按书版缩进两格（英文段、短标题行不缩，避免齐头齐尾都一样）
        val paras = s.split("\n\n").map { p ->
            val t = p.trim()
            if (t.length >= 24 && !t.contains('\n') && isCjkMostly(t)) "　　$t" else t
        }
        return paras.filter { it.isNotEmpty() }.joinToString("\n\n").trim()
    }

    /** 判断这段是不是以汉字为主（英文小说段落不该跟着缩进） */
    private fun isCjkMostly(t: String): Boolean {
        var cjk = 0
        var other = 0
        for (ch in t) {
            val c = ch.code
            if (c in 0x4E00..0x9FFF || c in 0x3400..0x4DBF) cjk++
            else if (c in 0x41..0x7A) other++
        }
        return cjk > other
    }

    fun unescape(s: String): String {
        var t = s
            .replace("&nbsp;", " ")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&amp;", "&")
        t = Regex("&#x([0-9a-fA-F]{1,6});").replace(t) { m ->
            val v = m.groupValues[1].toIntOrNull(16) ?: 32
            runCatching { String(Character.toChars(v)) }.getOrDefault(" ")
        }
        return Regex("&#([0-9]{1,7});").replace(t) { m ->
            val v = m.groupValues[1].toIntOrNull() ?: 32
            runCatching { String(Character.toChars(v)) }.getOrDefault(" ")
        }
    }

    private fun attr(s: String, name: String): String? {
        val a = Regex(name + "=\"([^\"]*)\"").find(s)?.groupValues?.get(1)
        return a ?: Regex(name + "='([^']*)'").find(s)?.groupValues?.get(1)
    }

    private fun isImage(b: ByteArray): Boolean {
        if (b.size < 12) return false
        if (b[0] == 0xFF.toByte() && b[1] == 0xD8.toByte()) return true
        if (b[0] == 0x89.toByte() && b[1] == 0x50.toByte()) return true
        if (b[0] == 'G'.code.toByte() && b[1] == 'I'.code.toByte()) return true
        val head = String(b, 0, minOf(b.size, 16), Charsets.ISO_8859_1)
        return head.startsWith("RIFF") && head.contains("WEBP")
    }

    private fun be16(b: ByteArray, p: Int): Int {
        if (p + 1 >= b.size) return 0
        return ((b[p].toInt() and 0xFF) shl 8) or (b[p + 1].toInt() and 0xFF)
    }

    private fun be32(b: ByteArray, p: Int): Int {
        if (p + 3 >= b.size) return 0
        return ((b[p].toInt() and 0xFF) shl 24) or ((b[p + 1].toInt() and 0xFF) shl 16) or
            ((b[p + 2].toInt() and 0xFF) shl 8) or (b[p + 3].toInt() and 0xFF)
    }
}


