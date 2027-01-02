package com.king.novels

import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

/**
 * epub 正文富文本段解析（安卓端，Jsoup 遍历 DOM）。
 * 口径对照范例 Legado：块级切段、内联标签累积粗/斜/链接区间、独立图片段；
 * 只覆盖当前需要的语义（粗/斜/链接/对齐/标题/引用），不全量复刻 CSS。
 */

/** 段内联样式上下文：随 DOM 递归下传、回溯。 */
private data class InlineCtx(
    val bold: Boolean = false,
    val italic: Boolean = false,
    val link: String? = null,
    /** 段评/脚注锚点标记：命中 `doc-noteref` 链接时记录去掉 `#` 的目标 id，用于正文上标跳转。 */
    val noteHref: String? = null,
)

/** 段级上下文：对齐 / 标题 / 引用。 */
private data class BlockCtx(
    val align: ParaAlign = ParaAlign.START,
    val heading: Boolean = false,
    val quote: Boolean = false,
)

/** 一个段的累积缓冲：文本、段内 run 区间、图片段。 */
private class SegBuilder(val ctx: BlockCtx) {
    val sb = StringBuilder()
    val runs = mutableListOf<RichRun>()
    val images = mutableListOf<RichImage>()

    fun appendText(text: String, inline: InlineCtx) {
        if (text.isEmpty()) return
        val start = sb.length
        sb.append(text)
        if (inline.bold || inline.italic || inline.link != null || inline.noteHref != null) {
            runs += RichRun(
                start, sb.length, inline.bold, inline.italic,
                inline.noteHref ?: inline.link, sup = inline.noteHref != null,
            )
        }
    }

    /** 段评锚点图标（noteref 内只有角标图、无文本）：补一个上标序号字符，挂锚点跳转。 */
    fun appendSupMarker(inline: InlineCtx) {
        val noteId = inline.noteHref ?: return
        val order = noteId.substringAfterLast('-').takeIf { it.isNotEmpty() } ?: "※"
        val start = sb.length
        sb.append(order)
        runs += RichRun(start, sb.length, false, false, noteId, sup = true)
    }
}

/** 产生独立段落的块标签。 */
private val blockTags = setOf(
    "p", "h1", "h2", "h3", "h4", "h5", "h6", "blockquote",
    "li", "center", "figcaption", "dd", "dt", "pre", "tr",
)

/** 只下传上下文、不单独成段的包裹容器。 */
private val containerTags = setOf(
    "div", "section", "article", "header", "footer", "ul", "ol",
    "figure", "dl", "table", "aside", "nav", "body",
)

actual fun parseEpubParas(
    html: String,
    baseDir: String,
    cssSheets: List<Pair<String, String>>
): List<RichPara> {
    val body = Jsoup.parse(html, "").body()
    body.select("script,style,head,title,aside,nav,noscript,rp,rt").remove()

    val styles = ReaderBookStyles(EpubCssIndex.parse(cssSheets), baseDir)
    val out = mutableListOf<RichPara>()
    val rootSeg = SegBuilder(BlockCtx())
    walkChildren(body, InlineCtx(), BlockCtx(), rootSeg, out, baseDir, styles)
    flushSeg(rootSeg, out)
    return out
}

private fun walkChildren(
    node: Node,
    inline: InlineCtx,
    blockCtx: BlockCtx,
    seg: SegBuilder,
    out: MutableList<RichPara>,
    baseDir: String,
    styles: ReaderBookStyles,
) {
    for (child in node.childNodes()) {
        walkNode(child, inline, blockCtx, seg, out, baseDir, styles)
    }
}

private fun walkNode(
    node: Node,
    inline: InlineCtx,
    blockCtx: BlockCtx,
    seg: SegBuilder,
    out: MutableList<RichPara>,
    baseDir: String,
    styles: ReaderBookStyles,
) {
    if (node is TextNode) {
        val plain = node.wholeText.replace(Regex("\\s+"), " ")
        seg.appendText(plain, inline)
        return
    }
    if (node !is Element) return

    val tag = node.normalName()
    when {
        tag in setOf("script", "style", "head", "title", "aside", "nav", "noscript", "rp", "rt") -> return
        tag == "br" -> seg.appendText(" ", inline)
        tag == "img" || tag == "image" -> {
            if (inline.noteHref != null) {
                seg.appendSupMarker(inline)
                return
            }
            val cls = node.attr("class")
            val rel = resolveImgRel(node, baseDir)
            if (rel != null && !isMarkIcon(cls, rel)) {
                seg.images += RichImage(rel, BookParser.unescape(node.attr("alt")))
            }
        }
        tag in blockTags -> {
            // 块级段：先收尾当前游离段，再开子段独立成段
            flushSeg(seg, out)
            val childCtx = descendBlock(node, tag, blockCtx, styles)
            val childSeg = SegBuilder(childCtx)
            walkChildren(node, InlineCtx(), childCtx, childSeg, out, baseDir, styles)
            flushSeg(childSeg, out)
        }
        tag in containerTags -> {
            val childCtx = descendBlock(node, tag, blockCtx, styles)
            walkChildren(node, inline, childCtx, seg, out, baseDir, styles)
        }
        else -> {
            val childInline = descendInline(node, tag, inline, styles)
            walkChildren(node, childInline, blockCtx, seg, out, baseDir, styles)
        }
    }
}

/** 收尾一段：trim 后把段内 run 偏移平移首段缩进，产出文本段 + 图片段。 */
private fun flushSeg(seg: SegBuilder, out: MutableList<RichPara>) {
    val raw = seg.sb.toString()
    val text = raw.trim()
    if (text.isNotEmpty()) {
        val lead = raw.length - raw.trimStart().length
        val runs = seg.runs.mapNotNull { r ->
            val s = (r.start - lead).coerceAtLeast(0)
            val e = (r.end - lead).coerceAtMost(text.length)
            if (e <= s) null else RichRun(s, e, r.bold, r.italic, r.link, r.sup)
        }
        out += RichPara.TextPara(
            text,
            ParaStyle(align = seg.ctx.align, bold = seg.ctx.heading, quote = seg.ctx.quote),
            runs,
        )
    }
    seg.images.forEach { out += RichPara.ImagePara(it) }
}

private fun descendBlock(el: Element, tag: String, parent: BlockCtx, styles: ReaderBookStyles): BlockCtx {
    val cssAlign = styles[el, "text-align"]?.let(::mapCssAlign)
    val align = cssAlign ?: parseAlign(el) ?: parent.align
    var heading = parent.heading
    var quote = parent.quote
    when (tag) {
        "blockquote" -> quote = true
        "center" -> return BlockCtx(ParaAlign.CENTER, heading, quote)
        "h1", "h2", "h3", "h4", "h5", "h6" -> {
            heading = true
            return BlockCtx(ParaAlign.CENTER, heading, quote)
        }
    }
    return BlockCtx(align, heading, quote)
}

/** CSS text-align 取值 → 段对齐；未识别回落 START。 */
private fun mapCssAlign(value: String): ParaAlign? = when (value) {
    "center" -> ParaAlign.CENTER
    "right", "end" -> ParaAlign.END
    "justify", "left", "start" -> ParaAlign.START
    else -> null
}

private fun parseAlign(el: Element): ParaAlign? {
    val style = el.attr("style").lowercase()
    Regex("text-align\\s*:\\s*([a-z]+)").find(style)?.groupValues?.get(1)?.let {
        when (it) {
            "center" -> return ParaAlign.CENTER
            "right", "end" -> return ParaAlign.END
            "justify" -> return ParaAlign.START
        }
    }
    return when (el.attr("align").lowercase()) {
        "center" -> ParaAlign.CENTER
        "right", "end" -> ParaAlign.END
        else -> null
    }
}

private fun descendInline(el: Element, tag: String, parent: InlineCtx, styles: ReaderBookStyles): InlineCtx {
    var out = parent
    when (tag) {
        "b", "strong" -> out = out.copy(bold = true)
        "i", "em", "cite", "dfn" -> out = out.copy(italic = true)
        "a" -> {
            val href = el.attr("href").takeIf { it.isNotEmpty() }
            val filepos = el.attr("filepos").takeIf { it.isNotEmpty() }
            val target = href ?: filepos?.let { "filepos:${it.trimStart('0').ifEmpty { "0" }}" }
            val isNote = el.attr("role").equals("doc-noteref", true) ||
                el.attr("epub:type").equals("noteref", true)
            val noteHref = if (isNote) href?.removePrefix("#") else null
            if (target != null) out = out.copy(link = target, noteHref = noteHref)
        }
    }
    // 样式表 + 内联 style 由 ReaderBookStyles 合并给出最终值；标签命中只作初始上下文。
    styles[el, "font-weight"]?.let { v ->
        val bold = when {
            v.equals("bold", true) || (v.toIntOrNull() ?: 400) >= 600 -> true
            v.equals("normal", true) || v.equals("initial", true) || v.toIntOrNull() != null -> false
            else -> out.bold
        }
        out = out.copy(bold = bold)
    }
    styles[el, "font-style"]?.let { v ->
        val italic = when {
            v.equals("italic", true) || v.equals("oblique", true) -> true
            v.equals("normal", true) || v.equals("initial", true) -> false
            else -> out.italic
        }
        out = out.copy(italic = italic)
    }
    return out
}

/**
 * epub 一章富文本补充：正文插图 + 批注组（段评楼层 / 批注图）。
 * aside 为 `epub:type=footnote` 段评组；p.no-indent 给昵称·点赞，p.comment-text 给评论文字，
 * doc-backlink 回链跳过；aside 内 img 归批注图，正文 img 剔除 cm-icon / cm-*.svg 标记。
 */
actual fun parseEpubRich(html: String, baseDir: String): ChapterRich {
    val body = Jsoup.parse(html, "").body()

    val notes = mutableListOf<NoteGroup>()
    body.select("aside").forEach { aside ->
        val comments = parseNoteComments(aside, baseDir)
        if (comments.isNotEmpty()) {
            val id = BookParser.unescape(aside.attr("id"))
            val title = aside.select("h3").firstOrNull()?.text()?.trim().orEmpty()
            notes.add(NoteGroup(id, title, comments))
        }
    }

    val images = mutableListOf<RichImage>()
    body.select("img").forEach { im ->
        if (im.parents().any { it.normalName() == "aside" }) return@forEach
        val cls = im.attr("class")
        val src = im.attr("src")
        if (isMarkIcon(cls, src)) return@forEach
        BookParser.normalizeRel(src, baseDir)?.let { rel ->
            images.add(RichImage(rel, BookParser.unescape(im.attr("alt"))))
        }
    }

    return ChapterRich(images = images, notes = notes)
}

/** 段评计数角标图标（cm-icon / cm-*.svg）：段评走工具条面板，不计入正文与段内图片。 */
private fun isMarkIcon(cls: String, src: String): Boolean =
    cls.contains("cm-icon") || src.startsWith("images/cm-")

/**
 * 解析图片引用：mobi `recindex` 与 KF8 resource URI 原样保留为 rel；普通相对路径按章目录归一；
 * 外链 / data URI 本地取不到，返回 null 不立图片段。
 */
private fun resolveImgRel(node: Element, baseDir: String): String? {
    val recindex = node.attr("recindex").takeIf { it.isNotEmpty() }
    if (recindex != null) return "recindex:$recindex"
    val src = node.attr("src").ifBlank { node.attr("xlink:href") }.removePrefix("#")
    if (src.isEmpty()) return null
    if (src.startsWith("http://") || src.startsWith("https://") || src.startsWith("data:")) return null
    if (src.startsWith("kindle:") || src.startsWith("resource:")) return src
    return BookParser.normalizeRel(src, baseDir)
}

/** 解析一个 aside 内的楼层列表：no-indent 段给昵称/点赞，comment-text 段给评论文字与批注图。 */
private fun parseNoteComments(aside: Element, baseDir: String): List<NoteComment> {
    val out = mutableListOf<NoteComment>()
    var pendingUser = ""
    var pendingLikes = ""
    val pendingImages = mutableListOf<RichImage>()

    aside.select("p").forEach { p ->
        if (p.select("a[role=doc-backlink]").isNotEmpty()) return@forEach
        val cls = p.attr("class")
        val img = p.select("img").firstOrNull()?.let { im ->
            BookParser.normalizeRel(im.attr("src"), baseDir)?.let { rel ->
                RichImage(rel, BookParser.unescape(im.attr("alt")))
            }
        }
        val text = p.text().trim()
        when {
            cls.contains("comment-text") -> {
                if (pendingUser.isNotBlank() || text.isNotBlank()) {
                    val images = pendingImages.toList() + (img?.let { listOf(it) } ?: emptyList())
                    out.add(NoteComment(pendingUser, pendingLikes, text, images))
                }
                pendingUser = ""
                pendingLikes = ""
                pendingImages.clear()
            }
            else -> {
                // 纯附图段（含图、无昵称文字）：归属上一条楼层，不开新楼层
                if (img != null && text.isBlank() && pendingUser.isBlank()) {
                    out.lastOrNull()?.let { last ->
                        out[out.lastIndex] = last.copy(images = last.images + img)
                    }
                } else {
                    val parts = text.split("·")
                    pendingUser = parts.getOrNull(0)?.trim() ?: text
                    pendingLikes = parts.getOrNull(1)?.trim().orEmpty()
                    pendingImages.clear()
                    img?.let { pendingImages.add(it) }
                }
            }
        }
    }
    if (pendingUser.isNotBlank()) {
        out.add(NoteComment(pendingUser, pendingLikes, "", pendingImages.toList()))
    }
    return out
}
