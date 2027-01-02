package com.king.novels

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.magnifier
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.layout.ContentScale
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas as GfxCanvas
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

// ─────────────────────── 分页 ───────────────────────

data class RPage(
    val chapter: Int,
    val title: String,
    val pageNo: Int,      // 从 1 开始
    val pageTotal: Int,
    val lines: List<String>,
    val firstOfChapter: Boolean,
    // 每行相对版心顶的纵向偏移（像素）。段间有空白时行不再是等步长，绘制必须照这张表来；
    // 空表示老版式（等行距，直接 i * lineH）
    val offs: List<Float> = emptyList(),
    /** 与 lines 对齐：true 表示这一行是段落的最后一行（不拉伸） */
    val paraEnd: List<Boolean> = emptyList(),
    /** 这一页第一行在整章里的行号（划线按「章号 + 章内行号」记，换字号不跑偏） */
    val startLine: Int = 0,
    /** 这一页正文顶上还要让出的标题块（px）：只有印章标题的首页才有，其余页是 0 */
    val titleBlock: Float = 0f,
    /** 本页插图块（不参与文字选区/划线坐标反查） */
    val images: List<PageImage> = emptyList()
)

/** 分页正文里的一张插图块：rel 取流，top/height 相对版心顶（px），绘制层按真实比例 Fit 居中。 */
data class PageImage(
    val rel: String,
    val top: Float,
    val height: Float,
)

/** 排版流项：文本行 或 插图块。 */
private sealed interface FlowItem {
    data class Text(val line: String, val end: Boolean) : FlowItem
    data class Block(val rel: String, val height: Float) : FlowItem
}

/** 一页里所有尺寸都以 px 计，保证「每页固定行数、每行固定基线」 */
data class PageMetrics(
    val w: Int,
    val h: Int,
    val lineH: Float,
    val textW: Int,
    val linesPerPage: Int,
    /** 版心顶（不含本章首页的标题块，那块按页加 RPage.titleBlock） */
    val textTop: Float,
    val left: Float,
    val right: Float,
    /** 标题带的大致高度（只作参考值，真排版用实测的 titleBlockPx） */
    val titleBand: Float,
    val hdrY: Float,
    val ftrY: Float,
    val margin: Float,
    /** 版心底：页脚下边距 + 页脚本体 + 页脚上边距已经先让出来了 */
    val textBottom: Float = h.toFloat(),
    /** 页眉文字在版心左右各自再缩进多少 */
    val hdrInsetL: Float = 0f,
    val hdrInsetR: Float = 0f,
    val ftrInsetL: Float = 0f,
    val ftrInsetR: Float = 0f
)

/**
 * 版心尺寸。照参考项目的语义：四条边距都是**绝对值**，滑块写多少就是多少，
 * 不再额外叠一个隐藏的全局 margin（以前左右各多算 13~19dp，数值和纸面永远对不上）。
 * 页眉、页脚各自成一条带：上边距 + 本体 + 下边距，谁也不许改别人的位置。
 */
fun pageMetrics(s: ReaderSettings, size: IntSize, density: Density, insetTop: Float = 0f, insetBottom: Float = 0f): PageMetrics {
    fun dp(v: Float): Float = with(density) { v.dp.toPx() }
    val sideL = dp(s.padLeft)
    val sideR = dp(s.padRight)
    val topPad = dp(s.padTop) + insetTop
    val bottomPad = dp(s.padBottom) + insetBottom
    val hdrH = if (s.headerOn) dp(22f) else 0f
    val ftrH = if (s.footerOn) dp(24f) else 0f
    // 页眉带：页眉上边距 + 页眉本体 + 页眉下边距
    val hdrBand = if (s.headerOn) dp(s.hdrTop) + hdrH + dp(s.hdrBottom) else 0f
    // 页脚带：正文与页脚之间的空白（页脚上边距）+ 页脚本体 + 页脚下边距
    val ftrBand = if (s.footerOn) dp(s.ftrTop) + ftrH + dp(s.ftrBottom) else 0f
    val lineH = with(density) { (s.fontSize * s.lineHeight).sp.toPx() }
    val textTop = topPad + hdrBand
    val textBottom = size.height - bottomPad - ftrBand
    val lines = ((textBottom - textTop) / lineH).toInt().coerceAtLeast(3)
    // 标题带只占个大概值：真正的字高要量出来，见 titleBlockPx
    val titleBand = dp(s.titleGapTop) + dp(s.titleSp() * 1.32f) + dp(s.titleGap)
    return PageMetrics(
        w = size.width, h = size.height, lineH = lineH,
        textW = (size.width - sideL - sideR).toInt().coerceAtLeast(40),
        linesPerPage = lines, textTop = textTop,
        left = sideL, right = size.width - sideR,
        titleBand = titleBand,
        hdrY = topPad + dp(s.hdrTop),
        ftrY = size.height - bottomPad - dp(s.ftrBottom) - ftrH,
        margin = 0f,
        textBottom = textBottom,
        // 页眉/页脚的左右边距跟正文一样是**从纸边算的绝对值**（参考项目里 25 就是和正文对齐），
        // 画的时候仍然相对版心左右边画，所以这里换成「相对版心再缩进多少」。
        hdrInsetL = dp(s.hdrLeft) - sideL, hdrInsetR = dp(s.hdrRight) - sideR,
        ftrInsetL = dp(s.ftrLeft) - sideL, ftrInsetR = dp(s.ftrRight) - sideR
    )
}

/** 章标题的文字样式：字号跟着「标题字号」滑块长，字重跟滑块 */
fun titleStyleOf(s: ReaderSettings): TextStyle = TextStyle(
    fontSize = s.titleSp().sp,
    fontFamily = bodyStyle(s).fontFamily,
    color = titleInkOf(s.theme, s.titleColor),
    fontWeight = androidx.compose.ui.text.font.FontWeight(s.titleWeight.coerceIn(300, 900))
)

/**
 * 本章首页标题那一块占的高度（px）= 标题上边距 + 标题本体（按实际换行量出来的高）+ 标题下边距。
 * 只有印标题的那一页才算这块，其余页正文直接从版心顶开始——以前每页都白留一截，看着像上边距被放大。
 */
fun titleBlockPx(measurer: TextMeasurer, title: String, s: ReaderSettings, metrics: PageMetrics, density: Density): Float {
    if (s.titleAlign == "hide") return 0f
    val tr = measurer.measure(
        AnnotatedString(title), style = titleStyleOf(s),
        constraints = Constraints(maxWidth = metrics.textW)
    )
    return with(density) { (s.titleGapTop + s.titleGap).dp.toPx() } + tr.size.height
}

/**
 * 很多 txt 书的章节正文第一行就是章节名（切章时把标题行也切进了正文），
 * 阅读页又把 ch.title 单独排成大标题——同一行字就被印了两遍。
 * 这里把正文开头那条和标题等价的短行摘掉，只让标题出现一次。
 */
private fun dropLeadingTitle(body: String, title: String): String {
    fun norm(s: String) = s.replace(Regex("[\\s\\u3000]"), "")
        .replace(Regex("[《》〈〉\\[\\]【】\"'“”‘’()（）:：·—\\-]"), "")
    val t = norm(title)
    if (t.isEmpty()) return body
    val lines = body.split('\n')
    var i = 0
    while (i < lines.size && lines[i].isBlank()) i++
    if (i >= lines.size) return body
    val head = lines[i].trim()
    val h = norm(head)
    if (h.isEmpty()) return body
    // 「第 12 章」「正文卷 第一章」这类前缀/后缀让两边不完全相等，按包含关系认；
    // 但只有这一行短得像标题（不超过标题长度太多）时才算，正文首句绝不动
    val same = h == t || h.endsWith(t) || t.endsWith(h) || h.contains(t) || t.contains(h)
    if (!same) return body
    if (head.length > title.length + 14) return body
    return lines.drop(i + 1).joinToString("\n")
}

/** 分页与卷轴两条路都走这一个入口：正文开头若又写了一遍章节名，摘掉 */
fun dropChapterTitleLine(body: String, title: String, hant: Boolean): String =
    dropLeadingTitle(body, if (hant) Hant.toTrad(title) else title)

/** 富文本段模型（epub 解析）路径：首段 TextPara 文本等价章节标题时摘掉，口径对齐纯文本路径，避免顶部标题行与首段重复。 */
fun dropFirstTitlePara(paras: List<RichPara>, title: String, hant: Boolean): List<RichPara> {
    if (title.isBlank()) return paras
    val first = paras.firstOrNull() ?: return paras
    if (first !is RichPara.TextPara) return paras
    val tt = if (hant) Hant.toTrad(title) else title
    val head = first.text.trim()
    if (head.isBlank()) return paras
    val norm = { s: String ->
        s.replace(Regex("[\\s\\u3000]"), "")
            .replace(Regex("[《》〈〉\\[\\]【】\"'“”‘’()（）:：·—\\-]"), "")
    }
    val h = norm(head); val t = norm(tt)
    if (t.isEmpty()) return paras
    val same = h == t || h.endsWith(t) || t.endsWith(h) || h.contains(t) || t.contains(h)
    if (!same || head.length > tt.length + 14) return paras
    return paras.drop(1)
}

/** 按实测换行切行，再按固定行数装页 */
fun layoutChapter(
    measurer: TextMeasurer,
    ch: RChap,
    settings: ReaderSettings,
    metrics: PageMetrics,
    density: Density,
    layoutDirection: LayoutDirection,
    bookId: String
): List<RPage> {
    // 封面章：正文只是个标记，不参与排版；整页封面大图由 PagedReader 封面分支单独铺
    if (ch.isCoverChapter()) return emptyList()
    val style = bodyStyle(settings)
    // 繁体是显示层的转换：先换字再量宽，换行和分页才对得上
    val hantTitle = if (settings.hant) Hant.toTrad(ch.title) else ch.title
    val rawBody = if (settings.hant) Hant.toTrad(ch.body) else ch.body
    // 正文开头再写一遍章节名的，摘掉——标题只出现一次
    // 替换净化在这里过一道：广告语、乱码、错别字按「我的 → 规则」里启用的规则改掉（仅全局＋当前书）
    val body = Regu.purify(if (settings.sameTitleDrop) dropLeadingTitle(rawBody, hantTitle) else rawBody, bookId)
    val availH = (metrics.textBottom - metrics.textTop).coerceAtLeast(metrics.lineH * 3)
    val blockH = min(availH, with(density) { 320.dp.toPx() })
    fun wrap(p: String): List<Pair<String, Boolean>> {
        val r = measurer.measure(
            AnnotatedString(p), style = style,
            constraints = Constraints(maxWidth = metrics.textW),
            layoutDirection = layoutDirection
        )
        val out = ArrayList<Pair<String, Boolean>>(r.lineCount)
        for (i in 0 until r.lineCount) {
            val st = r.getLineStart(i)
            val en = r.getLineEnd(i, visibleEnd = true)
            if (en <= st) continue
            val line = p.substring(st, en).trimEnd()
            if (line.isNotBlank()) out += line to (i == r.lineCount - 1)
        }
        return out
    }
    val flow = mutableListOf<FlowItem>()
    if (ch.paras.isNotEmpty()) {
        dropFirstTitlePara(ch.paras, hantTitle, settings.hant).forEach { p ->
            when (p) {
                is RichPara.TextPara -> {
                    val lead = if (settings.indent && p.style.indent && !p.style.quote &&
                        p.style.align == ParaAlign.START
                    ) "　　" else ""
                    wrap(lead + p.text).forEach { flow += FlowItem.Text(it.first, it.second) }
                }
                is RichPara.ImagePara -> flow += FlowItem.Block(p.image.rel, blockH)
            }
        }
    } else {
        paragraphsOf(body, settings.indent).forEach { p ->
            wrap(p).forEach { flow += FlowItem.Text(it.first, it.second) }
        }
    }
    if (flow.isEmpty()) flow += FlowItem.Text("", true)
    // 中文分行：行首收尾标点挤回上一行（相邻文本行之间，挤不下就算了）
    if (settings.cnLineBreak) {
        val noLead = "。，、？！：；…—·」』）》”’"
        for (i in 1 until flow.size) {
            val cur = flow[i]
            val prev = flow[i - 1]
            if (cur is FlowItem.Text && prev is FlowItem.Text && cur.line.isNotEmpty() &&
                noLead.indexOf(cur.line[0]) >= 0
            ) {
                val merged = prev.line + cur.line[0]
                val m = measurer.measure(
                    AnnotatedString(merged), style = style,
                    constraints = Constraints(maxWidth = metrics.textW),
                    layoutDirection = layoutDirection
                )
                if (m.lineCount == 1) {
                    flow[i - 1] = FlowItem.Text(merged, prev.end)
                    flow[i] = FlowItem.Text(cur.line.substring(1), cur.end)
                }
            }
        }
    }
    // 印章标题（只有本章首页有）：按实际量出来的标题高度让出版心顶部，其余页不占这块
    val tb = titleBlockPx(measurer, hantTitle, settings, metrics, density)
    val availFirst = (availH - tb).coerceAtLeast(metrics.lineH * 2)
    val cssGap = if (settings.cssEnabled) parseCssSource(settings.cssSource).paraGap else null
    val gapPx = metrics.lineH * (cssGap ?: settings.paraGap)
    // 按高度装箱：段末行之后再往下加 gap；装不下就换页（换页时把段间距丢掉，页顶不空）
    val pageLines = mutableListOf<MutableList<String>>()
    val pageEnds = mutableListOf<MutableList<Boolean>>()
    val pageOffs = mutableListOf<MutableList<Float>>()
    val pageImages = mutableListOf<MutableList<PageImage>>()
    var curLines = mutableListOf<String>()
    var curEnds = mutableListOf<Boolean>()
    var curOffs = mutableListOf<Float>()
    var curImgs = mutableListOf<PageImage>()
    var used = 0f
    var pageIdx = 0
    fun commitPage() {
        pageLines += curLines; pageEnds += curEnds; pageOffs += curOffs; pageImages += curImgs
        curLines = mutableListOf(); curEnds = mutableListOf(); curOffs = mutableListOf(); curImgs = mutableListOf()
        used = 0f
        pageIdx++
    }
    for (item in flow) {
        val cap = if (pageIdx == 0) availFirst else availH
        when (item) {
            is FlowItem.Text -> {
                val needTop = if (curLines.isNotEmpty() && curEnds.lastOrNull() == true) gapPx else 0f
                val need = metrics.lineH + needTop
                if (used > 0f && used + need > cap + 0.5f) commitPage()
                val top = used
                curLines += item.line
                curEnds += item.end
                curOffs += top
                used = top + metrics.lineH
            }
            is FlowItem.Block -> {
                val needTop = if (curLines.isNotEmpty() && curEnds.lastOrNull() == true) gapPx else 0f
                val need = item.height + needTop
                if (used > 0f && used + need > cap + 0.5f) commitPage()
                val top = used
                curImgs += PageImage(item.rel, top, item.height)
                used = top + item.height
            }
        }
    }
    if (curLines.isNotEmpty() || curImgs.isNotEmpty()) commitPage()
    val total = pageLines.size.coerceAtLeast(1)
    // 每页第一行在章内的行号：往前累加，供划线查词换算
    val starts = IntArray(total)
    var accLine = 0
    for (pi in 0 until total) {
        starts[pi] = accLine
        accLine += pageLines.getOrElse(pi) { mutableListOf() }.size
    }
    return List(total) { pi ->
        val idx = pi.coerceAtMost(pageLines.lastIndex)
        RPage(
            startLine = starts[pi],
            chapter = ch.index, title = if (settings.hant) Hant.toTrad(ch.title) else ch.title, pageNo = pi + 1, pageTotal = total,
            lines = pageLines.getOrElse(idx) { mutableListOf() }.toList(),
            firstOfChapter = pi == 0,
            paraEnd = pageEnds.getOrElse(idx) { mutableListOf() }.toList(),
            offs = pageOffs.getOrElse(idx) { mutableListOf() }.toList(),
            titleBlock = if (pi == 0) tb else 0f,
            images = pageImages.getOrElse(idx) { mutableListOf() }.toList()
        )
    }
}

fun bodyStyle(s: ReaderSettings): TextStyle {
    // 自己导入的字体：路径记在 Prefs，解一次就缓存住，解不出来就退回衬线
    val customFont = if (s.fontFamily == "user") userFontOrNull() else null
    // 内置文楷：打进包里的 asset 字体，不用用户导入就能用
    val builtinFont = if (s.fontFamily == "kai") builtinKaiOrNull() else null
    // 自带 CSS：开着时把认得的排版属性覆盖到正文样式上
    val css = if (s.cssEnabled) parseCssSource(s.cssSource) else CssOverrides()
    val fontSize = (css.fontSize ?: s.fontSize).coerceIn(12f, 32f)
    val lineHeight = (css.lineHeight ?: s.lineHeight).coerceIn(1.2f, 3.2f)
    val letterSpacing = css.letterSpacing ?: s.letterGap
    val weightKey = css.fontWeight ?: s.fontWeight
    val align = when (css.textAlign) {
        "center" -> TextAlign.Center
        "right" -> TextAlign.End
        "justify" -> TextAlign.Justify
        "left", "start" -> TextAlign.Start
        else -> if (s.justify) TextAlign.Justify else TextAlign.Start
    }
    val cssColor = css.color?.let { cssColorOf(it) }
    return TextStyle(
    fontSize = fontSize.sp,
    lineHeight = (fontSize * lineHeight).sp,
    fontFamily = when (s.fontFamily) {
        "sans" -> FontFamily.SansSerif
        "mono" -> FontFamily.Monospace
        "user" -> customFont ?: FontFamily.Serif
        "kai" -> builtinFont ?: FontFamily.Serif
        else -> FontFamily.Serif
    },
    fontWeight = when (weightKey) {
        "light" -> androidx.compose.ui.text.font.FontWeight.Light
        "bold" -> androidx.compose.ui.text.font.FontWeight.Medium
        else -> androidx.compose.ui.text.font.FontWeight.Normal
    },
    // 字距附加量：0 是字体自然字距，正负都行（负值排得更紧）
    letterSpacing = letterSpacing.sp,
    color = cssColor ?: bodyInkOf(s.theme, s.bodyColor),
    // 斜体：只改字形，不改行高，排版仍按直立体量宽
    fontStyle = if (s.bodyItalic) androidx.compose.ui.text.font.FontStyle.Italic else null,
    // 两端对齐：除段末行外，每行都撑满版心，右侧齐边、字距均匀
    textAlign = align
    )
}

/** 解析 CSS 颜色：#RGB / #RRGGBB / #AARRGGBB / rgb(r,g,b)；不认返回 null */
private fun cssColorOf(value: String): Color? {
    val v = value.trim().lowercase()
    if (v.startsWith("rgb")) {
        val nums = Regex("([0-9.]+)").findAll(v).map { it.groupValues[1].toFloatOrNull() ?: 0f }.toList()
        if (nums.size >= 3) return Color(
            nums[0] / 255f, nums[1] / 255f, nums[2] / 255f,
            if (nums.size >= 4) nums[3] / 255f else 1f
        )
        return null
    }
    val h = v.removePrefix("#")
    return runCatching {
        when (h.length) {
            3 -> {
                val r = h[0].toString().repeat(2)
                val g = h[1].toString().repeat(2)
                val b = h[2].toString().repeat(2)
                Color("#FF$r$g$b".toLong(16))
            }
            6 -> Color("#FF$h".toLong(16))
            8 -> Color("#$h".toLong(16))
            else -> null
        }
    }.getOrNull()
}

private var builtinKai: FontFamily? = null

/** 内置文楷（assets/fonts/kai.ttf，随包发的楷体）：只解一次 */
fun builtinKaiOrNull(): FontFamily? {
    if (builtinKai != null) return builtinKai
    builtinKai = loadFontFamily("asset:fonts/kai.ttf")
    AppLog.i("font", if (builtinKai != null) "内置文楷已加载" else "内置文楷加载失败，退回衬线")
    return builtinKai
}

/** 导入字体的显示名：优先原文件名（去掉后缀）；没记到名字就退回去用路径里的文件名 */
fun userFontName(): String {
    val n = Prefs.get("userFontName", "").trim()
    val src = if (n.isNotBlank()) n else Prefs.get("userFont", "").substringAfterLast('/')
    return src.substringBeforeLast('.').ifBlank { "导入字体" }
}
/** 导入字体：选完顺手把文件名记下来当显示名，否则字体列表里只显示「导入字体」 */
fun importUserFont(onDone: (Boolean) -> Unit = {}) {
    pickFontFile { p ->
        if (p.isNullOrBlank()) {
            AppLog.i("font", "选字体取消/失败")
            onDone(false)
        } else {
            Prefs.put("userFont", p)
            Prefs.put("userFontName", p.substringAfterLast('/'))
            AppLog.i("font", "导入字体 $p")
            onDone(true)
        }
    }
}
/** 用户自己导进来的字体：按路径缓存，换字体只重解一次（非 Composable 环境也能调） */
private var userFontPath = ""
private var userFontFamily: FontFamily? = null

fun userFontOrNull(): FontFamily? {
    val path = Prefs.get("userFont", "")
    if (path.isBlank()) return null
    if (path == userFontPath) return userFontFamily
    userFontPath = path
    userFontFamily = loadFontFamily(path)
    AppLog.i("font", if (userFontFamily != null) "自定义字体已加载 $path" else "自定义字体加载失败，退回衬线")
    return userFontFamily
}

fun pageText(page: RPage): String = page.lines.joinToString("\n")

// ─────────────────────── 页位图缓存（全局一份） ───────────────────────

/**
 * 键里带「章号:页号:排版参数」，所以不同书、不同字号都不会撞；
 * LRU 只留 8 张，超了就丢最旧那张（一页位图约 3~4MB）。
 */
object PageBitmaps {
    internal val map = LinkedHashMap<String, ImageBitmap>()

    fun count(): Int = map.size

    fun clear() {
        map.clear()
        AppLog.i("cache", "清空页位图缓存")
    }
}

/** 正文插图位图缓存：键 `bookId|rel`，LRU 留 16 张，换书/换章不撞。 */
object PageImages {
    internal val map = LinkedHashMap<String, ImageBitmap>()

    fun clear() {
        map.clear()
    }
}

private fun cachedImage(bookId: String, rel: String): ImageBitmap? {
    if (bookId.isBlank()) return null
    val key = "$bookId|$rel"
    PageImages.map[key]?.let { return it }
    val bytes = Library.chapterImage(bookId, rel) ?: return null
    val bmp = decodeImageBytes(bytes, maxSide = 1080) ?: return null
    PageImages.map[key] = bmp
    while (PageImages.map.size > 16) PageImages.map.remove(PageImages.map.keys.first())
    return bmp
}

// ─────────────────────── 画一页 ───────────────────────

private fun slotText(kind: String, ctx: SlotCtx): String = when (kind) {
    "书名" -> ctx.book.take(15)
    "章节" -> ctx.chapter.take(15)
    "页码" -> "${ctx.pageNo}/${ctx.pageTotal}"
    "进度" -> "${(ctx.percent * 100).toInt()}%"
    "时间" -> nowHm()
    "电量" -> if (ctx.battery >= 0) "${ctx.battery}%" else ""
    else -> ""
}

data class SlotCtx(
    val book: String,
    val chapter: String,
    val pageNo: Int,
    val pageTotal: Int,
    val percent: Float,
    val battery: Int
)

/**
 * 一页里每一行量出来的 TextLayoutResult（含两端对齐的字距补偿）。
 * 画页位图、量取字框（选区 / 划线的横向范围）、按坐标反查落在哪个字，都用同一份，
 * 否则三处各量一遍，字距一改就会对不齐。
 */
fun pageLineLayouts(
    measurer: TextMeasurer,
    page: RPage,
    settings: ReaderSettings,
    metrics: PageMetrics,
    density: Density,
    layoutDirection: LayoutDirection
): List<TextLayoutResult> {
    val body = bodyStyle(settings)
    val out = ArrayList<TextLayoutResult>(page.lines.size)
    page.lines.forEachIndexed { i, line ->
        if (line.isEmpty()) {
            out += measurer.measure(AnnotatedString(""), style = body)
            return@forEachIndexed
        }
        val base = measurer.measure(
            AnnotatedString(line), style = body,
            constraints = Constraints(maxWidth = metrics.textW),
            maxLines = 1, softWrap = false,
            layoutDirection = layoutDirection
        )
        val gap = metrics.textW.toFloat() - base.size.width
        val lastOfPara = page.paraEnd.getOrElse(i) { true }
        out += if (settings.justify && !lastOfPara && gap > 1f && line.length > 1) {
            // 摊匀的余量叠在用户设的字距上，不能把字距设置覆盖掉
            val extraSp = with(density) { (gap / line.length).toSp().value }
            val totalSp = androidx.compose.ui.unit.TextUnit(
                settings.letterGap + extraSp,
                androidx.compose.ui.unit.TextUnitType.Sp
            )
            measurer.measure(
                AnnotatedString(line), style = body.copy(letterSpacing = totalSp),
                constraints = Constraints(maxWidth = Int.MAX_VALUE),
                maxLines = 1, softWrap = false,
                layoutDirection = layoutDirection
            )
        } else base
    }
    return out
}

/** 选区的一个端点：(页内行号, 行内第几个字) */
data class Tk(val line: Int, val ch: Int)

/** 当前这一页上的自由选区：起止两端，可跨多行 */
data class TxtSel(val page: Int, val a: Tk, val b: Tk) {
    /** 排好序的两端：起点在前、终点在后 */
    fun ordered(): Pair<Tk, Tk> {
        val x = if (a.line != b.line) (a.line < b.line) else (a.ch <= b.ch)
        return if (x) a to b else b to a
    }
}

/** 选区覆盖到的正文（跨行用换行拼，末尾不带空行） */
fun selText(page: RPage, sel: TxtSel): String {
    val (s, e) = sel.ordered()
    if (page.lines.isEmpty()) return ""
    val sLine = s.line.coerceIn(0, page.lines.lastIndex)
    val eLine = e.line.coerceIn(0, page.lines.lastIndex)
    if (sLine == eLine) {
        val t = page.lines[sLine]
        val from = s.ch.coerceIn(0, t.length)
        val to = e.ch.coerceIn(from, t.length)
        return t.substring(from, to)
    }
    val sb = StringBuilder()
    for (i in sLine..eLine) {
        val t = page.lines.getOrElse(i) { "" }
        when (i) {
            sLine -> sb.append(t.substring(s.ch.coerceIn(0, t.length)))
            eLine -> sb.append(t.substring(0, e.ch.coerceIn(0, t.length)))
            else -> sb.append(t)
        }
        if (i != eLine) sb.append('\n')
    }
    return sb.toString()
}

/** 行内第 ch 个字左边缘的 x（相对版心左边），ch 走到行尾就是整行的右边缘 */
fun charX(lay: TextLayoutResult, len: Int, ch: Int): Float {
    if (len <= 0) return 0f
    if (ch <= 0) return 0f
    if (ch >= len) return lay.getBoundingBox(len - 1).right
    return lay.getBoundingBox(ch).left
}

/** 坐标落在哪个字上（页内行号 + 行内字序），整页共用的量法 */
fun tkAt(lm: PageMetrics, pg: RPage, layouts: List<TextLayoutResult>, x: Float, y: Float): Tk {
    val rel = y - lm.textTop - pg.titleBlock
    // 按每行中线找最近行（对称分界），避免上探/下探不对称窗口把行盒下半的手指判到上一行
    var line = -1
    var best = Float.MAX_VALUE
    for (bi in pg.lines.indices) {
        val top = pg.offs.getOrElse(bi) { bi * lm.lineH }
        val center = top + lm.lineH * 0.5f
        val d = abs(rel - center)
        if (d < best) { best = d; line = bi }
    }
    if (line < 0) line = (rel / lm.lineH).roundToInt().coerceIn(0, pg.lines.lastIndex)
    val len = pg.lines.getOrElse(line) { "" }.length
    val lay = layouts.getOrNull(line) ?: return Tk(line, 0)
    val top = pg.offs.getOrElse(line) { line * lm.lineH }
    val off = lay.getOffsetForPosition(Offset(x - lm.left, y - lm.textTop - pg.titleBlock - top))
    return Tk(line, off.coerceIn(0, len))
}

/** 选区在一页上的矩形块（多行时首尾行按字框、中间行整行），给底色和两个手柄定位 */
fun selRects(pg: RPage, lm: PageMetrics, layouts: List<TextLayoutResult>, sel: TxtSel): List<Rect> {
    val (s, e) = sel.ordered()
    val out = ArrayList<Rect>(4)
    val sLine = s.line.coerceIn(0, pg.lines.lastIndex)
    val eLine = e.line.coerceIn(0, pg.lines.lastIndex)
    for (i in sLine..eLine) {
        val line = pg.lines.getOrElse(i) { "" }
        val lay = layouts.getOrNull(i) ?: continue
        if (line.isEmpty()) continue
        val top = lm.textTop + pg.titleBlock + pg.offs.getOrElse(i) { i * lm.lineH }
        val x0 = if (i == sLine) lm.left + charX(lay, line.length, s.ch) else lm.left
        val x1 = if (i == eLine) lm.left + charX(lay, line.length, e.ch) else lm.left + lay.size.width
        if (x1 - x0 < 1f) continue
        out += Rect(x0, top + lm.lineH * 0.04f, max(x1, x0 + 1f), top + lm.lineH * 0.96f)
    }
    return out
}

fun renderPageBitmap(
    measurer: TextMeasurer,
    page: RPage,
    bookTitle: String,
    settings: ReaderSettings,
    size: IntSize,
    density: Density,
    layoutDirection: LayoutDirection,
    bg: ImageBitmap?,
    battery: Int,
    insetTop: Float = 0f,
    insetBottom: Float = 0f,
    bookId: String = ""
): ImageBitmap {
    val metrics = pageMetrics(settings, size, density, insetTop, insetBottom)
    val bmp = ImageBitmap(size.width.coerceAtLeast(1), size.height.coerceAtLeast(1))
    val ink = inkColor(settings.theme)
    val paper = paperColor(settings.theme)
    val ctx = SlotCtx(
        bookTitle, page.title, page.pageNo, page.pageTotal,
        ((page.pageNo - 1f) / page.pageTotal.coerceAtLeast(1)).coerceIn(0f, 1f), battery
    )
    CanvasDrawScope().draw(density, layoutDirection, GfxCanvas(bmp), Size(size.width.toFloat(), size.height.toFloat())) {
        // 底：纸色（或自定义背景）＋纸样自带的弱纹理；有背景图时不叠纹理，免得脏
        drawRect(paper)
        if (bg == null) drawPaperGrain(Papers.pick(settings.theme), Papers.isNight(settings.theme))
        if (bg != null) {
            val scale = max(size.width.toFloat() / bg.width, size.height.toFloat() / bg.height)
            val srcW = (size.width / scale).toInt().coerceAtLeast(1)
            val srcH = (size.height / scale).toInt().coerceAtLeast(1)
            val sx = ((bg.width - srcW) / 2).coerceAtLeast(0)
            val sy = ((bg.height - srcH) / 2).coerceAtLeast(0)
            // 图压在底色上：顺序固定是「纸色在下、背景图在上」，图淡了才透出纸色。
            // 以前这里是先画图再盖一层纸色蒙版，等于颜色压在图上面，顺序反了。
            drawImage(
                image = bg,
                srcOffset = IntOffset(sx, sy),
                srcSize = IntSize(srcW, srcH),
                dstOffset = IntOffset(0, 0),
                dstSize = IntSize(size.width, size.height),
                alpha = (1f - settings.bgDim).coerceIn(0f, 1f),
                colorFilter = if (settings.bgGray > 0.01f)
                    ColorFilter.colorMatrix(grayMatrix(settings.bgGray)) else null
            )
        }

        val small = TextStyle(fontSize = 10.sp, fontFamily = FontFamily.SansSerif, color = ink.copy(alpha = 0.5f))
        // 页眉页脚文字的浓淡：参考项目里各有一档颜色可调
        fun tone(k: String): Float = when (k) {
            "light" -> 0.32f
            "deep" -> 0.78f
            else -> 0.55f
        }
        val hdrText = TextStyle(fontSize = settings.hdrSize.sp, fontFamily = FontFamily.SansSerif, color = ink.copy(alpha = tone(settings.hdrTone)))
        val ftrText = TextStyle(fontSize = settings.ftrSize.sp, fontFamily = FontFamily.SansSerif, color = ink.copy(alpha = tone(settings.ftrTone)))

        // allowBook=false：页眉不画书名，书名只在拉起顶栏时露一次
        // dropChapter=true：本章第一页正文里已经有大标题，页眉的「章节」就不再印一遍
        fun drawSlots(
            leftK: String, midK: String, rightK: String, y: Float,
            textStyle: TextStyle, allowBook: Boolean = true, dropChapter: Boolean = false,
            insetL: Float = 0f, insetR: Float = 0f
        ) {
            fun pick(k: String): String =
                if (k == "章节" && dropChapter) "" else slotText(k, ctx)
            val l = if (leftK == "书名" && !allowBook) "" else pick(leftK)
            val m = pick(midK)
            val r = pick(rightK)
            if (l.isNotEmpty()) {
                val tr = measurer.measure(AnnotatedString(l), style = textStyle)
                drawText(tr, topLeft = Offset(metrics.left + insetL, y))
            }
            if (m.isNotEmpty()) {
                val tr = measurer.measure(AnnotatedString(m), style = textStyle)
                drawText(tr, topLeft = Offset((size.width - tr.size.width) / 2f, y))
            }
            if (r.isNotEmpty()) {
                val tr = measurer.measure(AnnotatedString(r), style = textStyle)
                drawText(tr, topLeft = Offset(metrics.right - insetR - tr.size.width, y))
            }
        }

        if (settings.headerOn) {
            drawSlots(
                settings.headerLeft, settings.headerCenter, settings.headerRight, metrics.hdrY, hdrText,
                dropChapter = false,
                insetL = metrics.hdrInsetL, insetR = metrics.hdrInsetR
            )
            if (settings.headerLine) {
                drawRect(
                    ink.copy(alpha = tone(settings.lineTone) * 0.22f),
                    topLeft = Offset(metrics.left + metrics.hdrInsetL, metrics.hdrY + with(density) { 15.dp.toPx() }),
                    size = Size(metrics.textW - metrics.hdrInsetL - metrics.hdrInsetR, 1f)
                )
            }
        }

        if (page.firstOfChapter && settings.titleAlign != "hide") {
            // 标题：字号按用户偏移长、字重跟滑块，可居左/居中/不显示（照参考三态）
            // 位置只由「标题上边距」和版心顶决定，页眉怎么调都压不到它
            val tr = measurer.measure(
                AnnotatedString(page.title), style = titleStyleOf(settings),
                constraints = Constraints(maxWidth = metrics.textW)
            )
            val tx = if (settings.titleAlign == "center") (size.width - tr.size.width) / 2f else metrics.left
            drawText(tr, topLeft = Offset(tx, metrics.textTop + with(density) { settings.titleGapTop.dp.toPx() }))
            // 标题下面那条短红线：贴在第一行正文上面一点
            if (page.titleBlock > 0f) {
                drawRect(
                    Color(0x2AA63F2B),
                    topLeft = Offset((size.width - with(density) { 22.dp.toPx() }) / 2f, metrics.textTop + page.titleBlock - with(density) { 9.dp.toPx() }),
                    size = Size(with(density) { 22.dp.toPx() }, 1.4f)
                )
            }
        }

        if (page.lines.isNotEmpty()) {
            val layouts = pageLineLayouts(measurer, page, settings, metrics, density, layoutDirection)
            // 逐行画：段中每一行把右侧余量均摊进字距，行末正好贴到版心右边，
            // 每行字距一致、右边齐边；段落最后一行不拉伸。
            page.lines.forEachIndexed { i, line ->
                if (line.isEmpty()) return@forEachIndexed
                // 有段间距时行距不等，纵向位置照 offs 表；老版式还是等步长
                val y = metrics.textTop + page.titleBlock + page.offs.getOrElse(i) { i * metrics.lineH }
                drawText(layouts[i], topLeft = Offset(metrics.left, y))
            }
        }

        // 正文插图：块高预留、按位图比例 Fit 居中，不拉伸变形
        page.images.forEach { img ->
            val bmp = cachedImage(bookId, img.rel) ?: return@forEach
            val blockH = img.height
            val ratio = bmp.width.toFloat() / bmp.height.coerceAtLeast(1)
            var fitW = metrics.textW.toFloat()
            var fitH = fitW / ratio
            if (fitH > blockH) { fitH = blockH; fitW = fitH * ratio }
            val dx = metrics.left + (metrics.textW - fitW) / 2f
            val dy = metrics.textTop + page.titleBlock + img.top + (blockH - fitH) / 2f
            drawImage(
                image = bmp,
                dstOffset = IntOffset(dx.toInt(), dy.toInt()),
                dstSize = IntSize(fitW.toInt().coerceAtLeast(1), fitH.toInt().coerceAtLeast(1))
            )
        }

        if (settings.footerOn) {
            if (settings.footerLine) {
                drawRect(
                    ink.copy(alpha = tone(settings.lineTone) * 0.22f),
                    topLeft = Offset(metrics.left + metrics.ftrInsetL, metrics.ftrY - with(density) { 6.dp.toPx() }),
                    size = Size(metrics.textW - metrics.ftrInsetL - metrics.ftrInsetR, 1f)
                )
            }
            drawSlots(
                settings.footerLeft, settings.footerCenter, settings.footerRight, metrics.ftrY, ftrText,
                insetL = metrics.ftrInsetL, insetR = metrics.ftrInsetR
            )
        }
    }
    return bmp
}

// ─────────────────────── 纸卷翻页（移植 Lumi 的 curl 几何） ───────────────────────

private object Curl {
    const val WRAP = PI.toFloat()
    private const val R_HELD = 0.26f
    private const val R_END = 0.24f
    const val SHADOW = 0.075f

    fun smoothstep(e0: Float, e1: Float, x: Float): Float {
        val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    fun radius(u: Float, span: Float): Float = span * (R_HELD + (R_END - R_HELD) * smoothstep(0.45f, 0.95f, u))

    fun thetaForDeficit(k: Float): Float {
        if (k <= 0f) return 0f
        var t = min(kotlin.math.cbrt((6f * k).toDouble()).toFloat(), PI.toFloat())
        repeat(6) {
            val slope = 1f - cos(t)
            if (slope < 1e-6f) return t
            t = (t - (t - sin(t) - k) / slope).coerceIn(0f, PI.toFloat())
        }
        return t
    }

    fun arcForTravel(travel: Float, r: Float, alpha: Float): Float {
        if (travel <= 0f) return 0f
        val roll = r * (alpha - sin(alpha))
        if (travel <= roll) return r * thetaForDeficit(travel / r)
        return (travel + r * sin(alpha) - alpha * r * cos(alpha)) / (1f - cos(alpha))
    }

    /** s>0 的部分绕圆柱卷起的横向位移与面角 */
    fun bend(s: Float, r: Float, alpha: Float): Pair<Float, Float> {
        if (s <= 0f) return 0f to 0f
        if (s <= alpha * r) {
            val t = s / r
            return r * sin(t) to t
        }
        val rest = s - alpha * r
        return (r * sin(alpha) + rest * cos(alpha)) to alpha
    }

    fun frontShade(theta: Float): Float = 1f - 0.22f * sin(theta).let { it * it * it * it }
    fun backShade(theta: Float): Float {
        val c = max(-cos(theta), 0f)
        return 0.86f + 0.14f * kotlin.math.sqrt(c)
    }
}

/** 把一整页像纸一样绕着竖轴卷起来 */
fun DrawScope.drawCurlPage(
    sheet: ImageBitmap,
    under: ImageBitmap,
    u: Float,
    paper: Color
) {
    val w = size.width
    val h = size.height
    val span = max(1f, min(w, h))
    val shadowReach = span * Curl.SHADOW
    val travel = 2f * w - (PI.toFloat() - 2f) * span * 0.24f + 2f * shadowReach + 4f

    drawImage(under, dstOffset = IntOffset.Zero, dstSize = IntSize(w.toInt(), h.toInt()))
    if (u <= 0.001f) {
        drawImage(sheet, dstOffset = IntOffset.Zero, dstSize = IntSize(w.toInt(), h.toInt()))
        return
    }
    val r = Curl.radius(u, span)
    val s = Curl.arcForTravel(u * travel, r, Curl.WRAP)
    val c = w - s

    // 落在下页上的投影
    if (c < w) {
        val x0 = c
        val x1 = min(w, c + shadowReach)
        if (x1 > x0) {
            drawRect(
                brush = Brush.linearGradient(
                    0f to Color(0x002E000000),
                    0.25f to Color(0x382E000000),
                    0.55f to Color(0x182E000000),
                    1f to Color(0x00000000),
                    start = Offset(x0, 0f),
                    end = Offset(x1, h)
                ),
                topLeft = Offset(x0, 0f),
                size = Size((x1 - x0), h)
            )
        }
    }

    val cols = 88
    val step = w / cols
    fun offAt(x: Float): Pair<Float, Float> {
        val bend = Curl.bend(x - c, r, Curl.WRAP)
        return bend
    }

    // 正面：平整部分与立起的卷；背面的行只画到卷顶
    for (i in 0 until cols) {
        val xa = i * step
        val xb = xa + step
        if (xb <= c) {
            drawImage(
                sheet,
                srcOffset = IntOffset(xa.toInt(), 0),
                srcSize = IntSize(max(1, (xb - xa).toInt()), h.toInt()),
                dstOffset = IntOffset(xa.toInt(), 0),
                dstSize = IntSize(max(1, ceilStep(step).toInt()) + 1, h.toInt())
            )
            continue
        }
        val (oa, ta) = offAt(max(xa, c))
        val (ob, tb) = offAt(xb)
        val back = tb > PI.toFloat() / 2f
        val da0 = c + if (back) r else oa
        val da1 = c + if (back) r else ob
        if (abs(da1 - da0) >= 0.5f) {
            drawImage(
                sheet,
                srcOffset = IntOffset(xa.toInt(), 0),
                srcSize = IntSize(max(1, (xb - xa).toInt()), h.toInt()),
                dstOffset = IntOffset(min(da0, da1).toInt() - 1, 0),
                dstSize = IntSize(max(1, abs(da1 - da0).roundToInt() + 3), h.toInt())
            )
            val shade = Curl.frontShade(tb)
            if (shade < 0.999f) {
                drawRect(
                    Color.Black.copy(alpha = (1f - shade) * 0.22f),
                    topLeft = Offset(min(da0, da1) - 1f, 0f),
                    size = Size(abs(da1 - da0) + 3f, h)
                )
            }
        }
        // 背面：卷过 π/2 的部分铺在卷顶。纸背是不透的——先铺满纸色，只透一点墨
        if (back) {
            val (ba, _) = offAt(max(xa, c))
            val (bb, _) = offAt(xb)
            val db0 = c + ba
            val db1 = c + bb
            if (abs(db1 - db0) >= 0.5f) {
                drawRect(
                    paper,
                    topLeft = Offset(min(db0, db1) - 1f, 0f),
                    size = Size(abs(db1 - db0) + 3f, h)
                )
                drawImage(
                    sheet,
                    srcOffset = IntOffset(xa.toInt(), 0),
                    srcSize = IntSize(max(1, (xb - xa).toInt()), h.toInt()),
                    dstOffset = IntOffset(min(db0, db1).toInt() - 1, 0),
                    dstSize = IntSize(max(1, abs(db1 - db0).roundToInt() + 3), h.toInt()),
                    alpha = 0.075f
                )
                val bs = Curl.backShade(tb)
                if (bs < 1f) {
                    drawRect(
                        paper.copy(alpha = ((1f - bs) * 0.3f).coerceIn(0f, 1f)),
                        topLeft = Offset(min(db0, db1) - 1f, 0f),
                        size = Size(abs(db1 - db0) + 3f, h)
                    )
                }
            }
        }
    }
    // 卷顶那道厚边：让纸卷看起来有厚度，不是一张贴上去的透明片
    val crestX = c + r
    if (crestX < w + 2f) {
        drawLine(
            color = Color(0x55201812),
            start = Offset(crestX, 0f), end = Offset(crestX, h),
            strokeWidth = 1.5f
        )
    }
}

private fun ceilStep(v: Float): Float = v + 1f

/**
 * 折角翻页：从任意一个角把纸掀起一个三角折角。
 * corner：0 右下 / 1 左下 / 2 右上 / 3 左上；d 是折边长度（px）。
 * 掀起的三角露出下一页，折回去的那块是纸背（不透明纸，只透一点墨）。
 */
fun DrawScope.drawCornerFold(
    sheet: ImageBitmap,
    under: ImageBitmap,
    d: Float,
    corner: Int,
    paper: Color
) {
    val w = size.width
    val h = size.height
    if (d <= 1f) {
        drawImage(sheet, dstOffset = IntOffset.Zero, dstSize = IntSize(w.toInt(), h.toInt()))
        return
    }
    val dd = d.coerceAtMost(min(w, h) * 0.8f)
    val right = corner == 0 || corner == 2
    val bottom = corner == 0 || corner == 1
    val cx = if (right) w else 0f
    val cy = if (bottom) h else 0f
    val hx = if (right) 1f else -1f
    val hy = if (bottom) 1f else -1f
    val ax = cx - hx * dd      // 折边在横边上的端点
    val ay = cy
    val bx = cx
    val by = cy - hy * dd      // 折边在竖边上的端点

    // 下页先铺上：掀开的三角里看到的是它
    drawImage(under, dstOffset = IntOffset.Zero, dstSize = IntSize(w.toInt(), h.toInt()))

    // 当前页挖掉折角三角
    val tri = Path().apply {
        moveTo(ax, ay); lineTo(cx, cy); lineTo(bx, by); close()
    }
    clipPath(tri, ClipOp.Difference) {
        drawImage(sheet, dstOffset = IntOffset.Zero, dstSize = IntSize(w.toInt(), h.toInt()))
    }

    // 折线：同号 → x+y=c，异号 → x−y=c；折回去的三角就是折线另一侧那块
    val c = if (hx * hy > 0f) ax + ay else ax - ay
    val m = Matrix()
    if (hx * hy > 0f) {
        m.values[0] = 0f; m.values[1] = -1f; m.values[4] = -1f; m.values[5] = 0f
        m.values[12] = c; m.values[13] = c
    } else {
        m.values[0] = 0f; m.values[1] = 1f; m.values[4] = 1f; m.values[5] = 0f
        m.values[12] = c; m.values[13] = -c
    }
    fun reflect(x: Float, y: Float): Pair<Float, Float> =
        if (hx * hy > 0f) (c - y) to (c - x) else (y + c) to (x - c)

    val cp = reflect(cx, cy)
    val flap = Path().apply {
        moveTo(ax, ay); lineTo(cp.first, cp.second); lineTo(bx, by); close()
    }
    // 纸背：先铺满不透的纸色
    clipPath(flap) { drawRect(paper) }
    // 再透一点点正面的墨，像纸背透印
    clipPath(flap) {
        withTransform({ transform(m) }) {
            drawImage(
                sheet,
                dstOffset = IntOffset.Zero, dstSize = IntSize(w.toInt(), h.toInt()),
                alpha = 0.11f
            )
        }
    }
    // 折缝一圈的压痕，让折角不像贴纸
    drawLine(
        color = Color(0x33201812),
        start = Offset(ax, ay), end = Offset(bx, by),
        strokeWidth = 1.2f
    )
}

/** 覆盖式翻页：新页从右边盖上来 / 旧页滑走 */
fun DrawScope.drawCoverPage(sheet: ImageBitmap, under: ImageBitmap, u: Float) {
    val w = size.width
    val h = size.height
    drawImage(under, dstOffset = IntOffset.Zero, dstSize = IntSize(w.toInt(), h.toInt()))
    if (u <= 0.001f) {
        drawImage(sheet, dstOffset = IntOffset.Zero, dstSize = IntSize(w.toInt(), h.toInt()))
        return
    }
    val dx = -w * u
    drawImage(
        sheet,
        dstOffset = IntOffset(dx.toInt(), 0),
        dstSize = IntSize(w.toInt(), h.toInt())
    )
    // 旧页右边缘的投影
    val edge = dx + w
    if (edge in 0f..w) {
        drawRect(
            brush = Brush.horizontalGradient(
                0f to Color(0x2E000000), 1f to Color(0x00000000),
                startX = edge, endX = edge + 14f
            ),
            topLeft = Offset(edge, 0f), size = Size(14f, h)
        )
    }
}

/**
 * 往回翻（上一页）：上一页从左侧压进来铺满，当前页整体右移让出位置。
 * 不用纸卷反跑，也不镜像，所以两页都看得见、跟手。
 */
fun DrawScope.drawTurnBack(sheet: ImageBitmap, under: ImageBitmap, u: Float) {
    val w = size.width
    val h = size.height
    drawImage(under, dstOffset = IntOffset.Zero, dstSize = IntSize(w.toInt(), h.toInt()))
    if (u <= 0.001f) {
        drawImage(sheet, dstOffset = IntOffset.Zero, dstSize = IntSize(w.toInt(), h.toInt()))
        return
    }
    val dx = w * u
    drawImage(
        sheet,
        dstOffset = IntOffset(dx.toInt(), 0),
        dstSize = IntSize(w.toInt(), h.toInt())
    )
    // 当前页左缘的投影落在上一页上
    if (dx in 0f..w) {
        drawRect(
            brush = Brush.horizontalGradient(
                0f to Color(0x00000000), 1f to Color(0x30000000),
                startX = dx - 16f, endX = dx
            ),
            topLeft = Offset(dx - 16f, 0f), size = Size(16f, h)
        )
        drawLine(
            color = Color(0x40201812),
            start = Offset(dx, 0f), end = Offset(dx, h),
            strokeWidth = 1.2f
        )
    }
}

/**
 * 仿真翻页：折线在 fold 处，左边是平的纸，右边露出下页；
 * 折过去的那半张纸翻着卷回来，压在平纸上方（镜像 + 明暗），整块是不透的纸，没有缝。
 */
fun DrawScope.drawPageCurl(
    sheet: ImageBitmap,
    under: ImageBitmap,
    fold: Float,
    paper: Color
) {
    val w = size.width
    val h = size.height
    val full = IntSize(w.toInt(), h.toInt())
    if (fold >= w) {
        drawImage(sheet, dstOffset = IntOffset.Zero, dstSize = full)
        return
    }
    if (fold <= 1f) {
        drawImage(under, dstOffset = IntOffset.Zero, dstSize = full)
        return
    }
    drawImage(under, dstOffset = IntOffset.Zero, dstSize = full)

    val bow = w * 0.035f                 // 折线不是直的，中间往左凹一点
    fun edgeX(t: Float) = fold - bow * (1f - (2f * t - 1f) * (2f * t - 1f))

    // 下页上的投影
    val reach = min(w * 0.10f, 56f)
    if (fold + reach < w) {
        drawRect(
            brush = Brush.horizontalGradient(
                0f to Color(0x401F1611), 1f to Color(0x00000000),
                startX = fold, endX = fold + reach
            ),
            topLeft = Offset(fold, 0f), size = Size(reach, h)
        )
    }

    // 正面：右边界是一条弧线
    val flat = Path().apply {
        moveTo(0f, 0f)
        var t = 0f
        while (t <= 1f) {
            lineTo(edgeX(t), t * h)
            t += 1f / 24f
        }
        lineTo(0f, h)
        close()
    }
    clipPath(flat) { drawImage(sheet, dstOffset = IntOffset.Zero, dstSize = full) }

    // 纸背：翻过去的那块压在上面，纸色 + 很淡的镜像墨
    val backW = min(fold, w - fold)
    if (backW > 5f) {
        val band = Path().apply {
            moveTo(fold - backW, 0f)
            var t = 0f
            while (t <= 1f) {
                lineTo(edgeX(t), t * h)
                t += 1f / 24f
            }
            lineTo(fold - backW, h)
            close()
        }
        clipPath(band) {
            drawRect(paper)
            drawRect(Color(0x0DFFFFFF))
            val m = Matrix()
            m.values[0] = -1f; m.values[1] = 0f; m.values[4] = 0f; m.values[5] = 1f
            m.values[12] = 2f * fold; m.values[13] = 0f
            withTransform({ transform(m) }) {
                drawImage(sheet, dstOffset = IntOffset.Zero, dstSize = full, alpha = 0.11f)
            }
            // 越靠近折线越暗一点
            drawRect(
                brush = Brush.horizontalGradient(
                    0f to Color(0x00FFFFFF), 1f to Color(0x222C2117),
                    startX = fold - backW, endX = fold
                ),
                topLeft = Offset(fold - backW, 0f), size = Size(backW, h)
            )
        }
    }

    // 卷边：折线处窄窄一条，柔和渐变，不再画硬边
    val R = min(w * 0.055f, 40f)
    if (fold - R > 0f) {
        val srcX = fold.toInt().coerceIn(0, w.toInt() - 1)
        val srcW = min((R * 2f).toInt(), w.toInt() - srcX)
        if (srcW > 2) {
            drawImage(
                sheet,
                srcOffset = IntOffset(srcX, 0),
                srcSize = IntSize(srcW, h.toInt()),
                dstOffset = IntOffset((fold - R).toInt(), 0),
                dstSize = IntSize(R.toInt(), h.toInt())
            )
        }
        drawRect(
            brush = Brush.horizontalGradient(
                0f to Color(0x2A2C2117),
                0.18f to Color(0x122C2117),
                0.38f to Color(0x00000000),
                0.72f to Color(0x10000000),
                1f to Color(0x242C2117),
                startX = fold - R, endX = fold
            ),
            topLeft = Offset(fold - R, 0f), size = Size(R, h)
        )
    }
}

/** 镜像坐标系里跑同一套仿真几何（用于往回翻） */
fun DrawScope.drawPageCurlMirrored(
    sheetMirrored: ImageBitmap,
    underMirrored: ImageBitmap,
    foldInMirror: Float,
    paper: Color
) {
    val m = Matrix()
    m.values[0] = -1f; m.values[1] = 0f; m.values[4] = 0f; m.values[5] = 1f
    m.values[12] = size.width; m.values[13] = 0f
    withTransform({ transform(m) }) {
        drawPageCurl(sheetMirrored, underMirrored, foldInMirror, paper)
    }
}

// ─────────────────────── 分页阅读组件 ───────────────────────

/** 生成整页左右镜像的一份位图（往回翻在镜像坐标系里画时用） */
fun makeMirroredBitmap(src: ImageBitmap): ImageBitmap {
    val out = ImageBitmap(src.width, src.height)
    val canvas = androidx.compose.ui.graphics.Canvas(out)
    CanvasDrawScope().draw(
        Density(1f), LayoutDirection.Ltr, canvas,
        Size(src.width.toFloat(), src.height.toFloat())
    ) {
        val m = Matrix()
        m.values[0] = -1f; m.values[1] = 0f; m.values[4] = 0f; m.values[5] = 1f
        m.values[12] = src.width.toFloat(); m.values[13] = 0f
        withTransform({ transform(m) }) {
            drawImage(src, dstOffset = IntOffset.Zero, dstSize = IntSize(src.width, src.height))
        }
    }
    return out
}
private const val CURL_MAX_TILT = 0.45f
private const val CURL_CORNER_LIFT = 0.4f
private const val CURL_COMMIT = 0.3f

/**
 * 折线倾角：在页面角落捏住往上拖，折线跟着斜过来（角掀页），
 * 手指直着横划也能掀起斜卷。移植自 Lumi 的 desiredTilt。
 */
private fun curlTilt(
    w: Float, h: Float,
    x: Float, y: Float, originX: Float, originY: Float,
    grabY: Float, dirn: Int, density: Float
): Float {
    val dx = abs(x - originX)
    val fromCenter = (grabY / h - 0.5f) * 2f
    val zone = PaperCurl.smoothstep(0.2f, 0.6f, abs(fromCenter)) * if (fromCenter < 0f) -1f else 1f
    val corner = zone * CURL_CORNER_LIFT * dx * if (dirn < 0) -1f else 1f
    val t = atan2(-(y - originY) + corner, dx + 24f * density)
    return t.coerceIn(-CURL_MAX_TILT, CURL_MAX_TILT)
}

/** 手指位移 → 翻页进度：纸的自由边始终钉在手指下面。 */
private fun curlProgress(
    path: CurlPath,
    x: Float, y: Float, originX: Float, originY: Float,
    grabY: Float, tilt: Float, dirn: Int, density: Float
): Float {
    val w = path.width
    val dx = x - originX
    val dy = y - originY
    return if (dirn > 0) {
        // 从中间起手也要能翻完，起手点靠里时按比例放大
        val scale = (w / originX.coerceAtLeast(w * 0.5f)).coerceIn(1f, 2f)
        val travel = -scale * (cos(tilt) * dx + sin(tilt) * dy)
        (travel / path.travel).coerceIn(0f, 1f)
    } else {
        val scale = (w / (w - originX).coerceAtLeast(w * 0.5f)).coerceIn(1f, 2f)
        path.progressForRollEdge(dx.coerceAtLeast(0f) * scale - path.shadowReach, tilt, grabY)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PagedReader(
    bookTitle: String,
    chapter: RChap?,
    pages: List<RPage>,
    page: Int,
    bookId: String = "",
    /** 下一章第一页 / 上一章最后一页：到章末、章头时拿它们演翻页动画，演完再换章 */
    edgeNext: RPage? = null,
    edgePrev: RPage? = null,
    settings: ReaderSettings,
    bg: ImageBitmap?,
    battery: Int,
    onPage: (Int) -> Unit,
    onTurnPastEnd: () -> Unit,
    onTurnBeforeStart: () -> Unit,
    onToggle: () -> Unit,
    panelOpen: Boolean = false,
    /** 底部浮层（目录/书签/搜索/听书板）盖住正文：锁住翻页与点击，横拖不再穿透 */
    floatingUp: Boolean = false,
    /** 长按正文起选：按住先出放大镜，手指拖一段，抬手才把整段选区（含文字）丢出去 */
    onPickRange: ((TxtSel, String) -> Unit)? = null,
    /** 长按章首那个大标题：标题不在正文行里，单独给一条口子，把标题文字交出去 */
    onPickTitle: ((String) -> Unit)? = null,
    insetTop: Float = 0f,
    insetBottom: Float = 0f,
    /** 外面踢一脚就翻一页（自动翻页 / 音量键用），turnDir 正数是往后翻 */
    turnTick: Int = 0,
    turnDir: Int = 1,
    /** 外面把选区收掉（动作卡点空白关闭）时 +1 */
    clearTick: Int = 0,
    modifier: Modifier = Modifier
) {
    val measurer = rememberTextMeasurer()
    val density = androidx.compose.ui.platform.LocalDensity.current
    val layoutDirection = androidx.compose.ui.unit.LayoutDirection.Ltr
    val scope = rememberCoroutineScope()
    var widthPx by remember { mutableFloatStateOf(1f) }
    var sizePx by remember { mutableStateOf(IntSize(1, 1)) }
    var busy by remember { mutableStateOf(false) }
    // 一次翻页：0 是平纸，1 是整张纸翻出屏幕
    var progress by remember { mutableFloatStateOf(0f) }
    var tilt by remember { mutableFloatStateOf(0f) }
    var grabY by remember { mutableFloatStateOf(0f) }
    var mirror by remember { mutableStateOf(false) }
    var direction by remember { mutableIntStateOf(0) }
    // 覆盖模式渲染打点：按 25% 一档记，避免每帧刷日志（用普通数组，不动 snapshot）
    val coverLog = remember { intArrayOf(-1) }

    // 页位图缓存改成全 App 共用一份：阅读页进出不再各自重建，
    // 「我的 → 缓存清理」也能真的把这些图放掉
    val cache = PageBitmaps.map
    // 每帧都会查缓存，键前缀预先算好，别在绘制阶段反复拼字符串
    val keyBase = remember(bookId, sizePx, settings, insetTop, insetBottom, Papers.id, Regu.ruleVersion) {
        // 键必须带 bookId：跨书同章号/同页号不能命中上一本排好的位图，否则换书后首屏会露出旧书画面
        // 规则版本号一并入键：净化/替换规则改动后旧位图自动失效，不会画出改规则前的旧文本
        "$bookId:${settings.hashCode()}:${sizePx.width}x${sizePx.height}:${insetTop.toInt()}:${insetBottom.toInt()}:${Papers.id}:v${Regu.ruleVersion}"
    }
    fun bitmapOf(p: RPage): ImageBitmap? {
        if (sizePx.width < 10 || sizePx.height < 10) return null
        val key = "${p.chapter}:${p.pageNo}:$keyBase"
        cache[key]?.let {
            cache.remove(key); cache[key] = it; return it
        }
        val bmp = renderPageBitmap(measurer, p, bookTitle, settings, sizePx, density, layoutDirection, bg, battery, insetTop, insetBottom, bookId = bookId)
        cache[key] = bmp
        while (cache.size > 8) {
            val old = cache.keys.first()
            cache.remove(old)
        }
        return bmp
    }

    // 往回翻：翻回来的是上一页，整屏在镜像坐标系里画，内容才不会倒
    fun mirroredOf(p: RPage): ImageBitmap? {
        if (sizePx.width < 10 || sizePx.height < 10) return null
        val key = "${p.chapter}:${p.pageNo}:$keyBase:m"
        cache[key]?.let {
            cache.remove(key); cache[key] = it; return it
        }
        val src = bitmapOf(p) ?: return null
        val out = makeMirroredBitmap(src)
        cache[key] = out
        while (cache.size > 8) {
            val old = cache.keys.first { it.endsWith(":m") }
            cache.remove(old)
        }
        return out
    }

    // 章界那两页：空闲时就先把位图渲好，翻页落定那一帧才不会是「先出字再变图」的闪
    LaunchedEffect(edgeNext, edgePrev, sizePx, keyBase) {
        if (sizePx.width >= 10) {
            edgeNext?.let { bitmapOf(it) }
            edgePrev?.let { bitmapOf(it) }
        }
    }

    fun commit(d: Int) {
        if (d > 0) {
            if (page < pages.lastIndex) onPage(page + 1) else onTurnPastEnd()
        } else if (d < 0) {
            if (page > 0) onPage(page - 1) else onTurnBeforeStart()
        }
    }

    fun runTo(target: Float, turn: Boolean) {
        if (busy) return
        busy = true
        val from = progress
        scope.launch {
            // 时长照设置里的「翻页时长」倍数走，1.0 就是原来的手感
            val dur = ((140f + 260f * abs(target - from)) * settings.animScale.coerceIn(0.4f, 3f))
                .toLong() * 1_000_000L
            val t0 = withFrameNanos { it }
            var frames = 0
            var last = t0
            var worst = 0L
            while (true) {
                val now = withFrameNanos { it }
                if (frames > 0) worst = max(worst, now - last)
                last = now
                frames++
                val t = ((now - t0).toFloat() / dur).coerceIn(0f, 1f)
                progress = from + (target - from) * FastOutSlowInEasing.transform(t)
                if (t >= 1f) break
            }
            val ms = (dur / 1_000_000L).coerceAtLeast(1L)
            AppLog.i(
                "curl",
                "turn dir=$direction commit=$turn ${ms}ms frames=$frames avg=${ms / frames}ms worst=${worst / 1_000_000}ms" +
                    " ${sizePx.width}x${sizePx.height}"
            )
            val d = direction
            if (turn) commit(if (d > 0) 1 else -1)
            progress = 0f
            tilt = 0f
            mirror = false
            direction = 0
            busy = false
        }
    }

    fun settle(travelled: Float = 0f, pageWidth: Float = 0f) {
        // 正向：卷过三成才翻走，往回翻反过来——纸展开过七成才算翻回上一页；
        // 另外「手指横向滑过设置的滑动距离」也直接算翻，不必从头划到尾
        val slopPx = settings.turnSlop * density.density
        val far = travelled >= slopPx
        val turn = if (direction < 0) (progress <= 1f - CURL_COMMIT) || far else (progress >= CURL_COMMIT) || far
        if (direction < 0) runTo(if (turn) 0f else 1f, turn) else runTo(if (turn) 1f else 0f, turn)
    }

    fun flip(d: Int) {
        if (busy) return
        // 章末/章头：有邻章那一页就照样演动画（动画演完再换章），没有才直接换
        if (d > 0 && page >= pages.lastIndex && edgeNext == null) { onTurnPastEnd(); return }
        if (d < 0 && page <= 0 && edgePrev == null) { onTurnBeforeStart(); return }
        AppLog.i("page", "翻页 mode=${settings.pageMode} dir=$d page=$page/${pages.lastIndex}")
        if (settings.pageMode == "none") {
            // 无动画：直接换页
            commit(d)
            return
        }
        direction = d
        mirror = d < 0
        grabY = sizePx.height * 0.5f
        if (d < 0) {
            // 往回翻：从「纸已卷到边上、露出当前页」一路展开到上一页铺满
            progress = 0.99f
            runTo(0f, true)
        } else {
            progress = 0.02f
            runTo(1f, true)
        }
    }

    // 自动翻页 / 音量键：外面把 turnTick 加一，这里就翻一页（走正常动画）
    LaunchedEffect(turnTick) {
        if (turnTick > 0 && turnDir != 0) {
            AppLog.i("page", "外部触发翻页 dir=$turnDir tick=$turnTick mode=${settings.pageMode}")
            flip(if (turnDir > 0) 1 else -1)
        }
    }

    // 长按放大镜 + 自由选字：按住不动时在指尖上方放一枚放大镜（照参考项目 .magnifier(zoom = 1.2f) 的写法），
    // 手指拖动就按「起点—当前」拉出一段选区，抬手才弹选中菜单
    var magAt by remember { mutableStateOf<Offset?>(null) }
    // 选区两端（页内行号 + 行内字序）：a 是起选落点，b 是当前拖到的地方
    var selA by remember { mutableStateOf<Tk?>(null) }
    var selB by remember { mutableStateOf<Tk?>(null) }
    var selecting by remember { mutableStateOf(false) }
    // 起点定住后，手柄捏的是哪一头（跟手指更近的那端会被拖走）
    var dragAnchor by remember { mutableIntStateOf(1) }
    // 选着字的时候不许翻页：整页交给选区。选完抬手也留着底色，直到下一次落手才清
    val selActive = selA != null && selB != null

    val selCur: TxtSel? = if (selActive) {
        val a = selA!!; val b = selB!!
        TxtSel(page, a, b)
    } else null

    // 翻页了就别把上一页的选区留在新页上
    LaunchedEffect(page) { selA = null; selB = null }
    // 动作卡点空白关掉时，页内选区也一起收
    LaunchedEffect(clearTick) {
        if (clearTick > 0) { selA = null; selB = null; selecting = false; magAt = null }
    }

    Box(
        modifier
            // 放大镜只在按住选字时挂上：不按住就把这个 modifier 摘掉，
            // 否则松手后系统那枚放大镜窗口会留在屏幕上（看着就是「选中时头上多了一块透明弹窗」）
            .then(
                if (magAt != null) Modifier.magnifier(
                    sourceCenter = { magAt ?: Offset.Unspecified }, zoom = 1.2f
                ) else Modifier
            )
            .pointerInput(pages.size, page, panelOpen, floatingUp, sizePx, settings) {
                // 逐像素跟手：不用 detectHorizontalDragGestures，它要先吃掉一段滑动阈值。
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    // 新的一下落手：上一回的选区收起来
                    selA = null
                    selB = null
                    if (busy) return@awaitEachGesture
                    // 长按起选：手指按住不动就等 470ms，超时就在落点那个字上起一段选区
                    var longFired = false
                    val originX = down.position.x
                    val originY = down.position.y
                    val grab = originY
                    val path = CurlPath(size.width.toFloat(), size.height.toFloat())
                    var dirn = 0
                    var travelled = 0f
                    // 竖直方向走了多少：下拉书签那种手势也算「拖过」，不能再当成点按翻菜单
                    var vMoved = 0f
                    val noAnim = settings.pageMode == "none"
                    val hot = settings.hotZone.coerceIn(0.10f, 0.45f)
                    val follow = settings.followFinger
                    val slopPx = settings.turnSlop * density.density
                    // 这一页是不是本章第一页 / 最后一页：到头了就只能换章，不能卷纸
                    var edge = false
                    // 菜单（工具条）或底部浮层开着的时候，整页只接受「点一下收起菜单」：不翻页、不跟手、不长按
                    val lock = panelOpen || floatingUp
                    var up = false
                    // 起选后才量这一页：量一次，后面的行/字反查和手柄定位都用它
                    var selPg: RPage? = null
                    var selLm: PageMetrics? = null
                    var selLayouts: List<TextLayoutResult>? = null
                    fun focusCenter(tk: Tk): Offset? {
                        val pg = selPg ?: return null
                        val lm = selLm ?: return null
                        val lays = selLayouts ?: return null
                        val line = pg.lines.getOrNull(tk.line) ?: return null
                        val lay = lays.getOrNull(tk.line) ?: return null
                        if (line.isEmpty()) return null
                        val x0 = lm.left + charX(lay, line.length, tk.ch)
                        val x1 = lm.left + charX(lay, line.length, min(tk.ch + 1, line.length))
                        val top = lm.textTop + pg.offs.getOrElse(tk.line) { tk.line * lm.lineH }
                        return Offset((x0 + x1) / 2f, top + lm.lineH * 0.5f)
                    }
                    // 长按：指针不动时不会有事件，只能靠一枚计时器盯着；
                    // 手指一动（dirn 起来或位移超 8dp）就作废
                    val longJob = scope.launch {
                        kotlinx.coroutines.delay(470L)
                        if (!longFired && !busy && !lock && dirn == 0 &&
                            travelled < 8f * density.density &&
                            (onPickRange != null || onPickTitle != null)
                        ) {
                            val pg = pages.getOrNull(page)
                            val lm = pageMetrics(settings, sizePx, density, insetTop, insetBottom)
                            // 章首那块大标题不在正文行里，落点在标题带内就整段交出去
                            val hitTitle = onPickTitle != null && pg != null && pg.titleBlock > 0f &&
                                settings.titleAlign != "hide" && originY < lm.textTop + pg.titleBlock
                            if (hitTitle && pg != null) {
                                longFired = true
                                TextSelBusy.on = true
                                AppLog.i("reader", "长按标题（整段）y=${originY.toInt()}")
                                onPickTitle?.invoke(pg.title)
                            } else if (pg != null && pg.lines.isNotEmpty() && onPickRange != null) {
                                val lays = pageLineLayouts(measurer, pg, settings, lm, density, layoutDirection)
                                selPg = pg
                                selLm = lm
                                selLayouts = lays
                                val tk = tkAt(lm, pg, lays, originX, originY)
                                AppLog.i("reader", "长按起选 y=${originY.toInt()} → 行 ${tk.line} 字 ${tk.ch}")
                                longFired = true
                                // 先选中落点这一个字，拖出去再按「起点—当前」扩
                                selA = tk
                                selB = Tk(tk.line, (tk.ch + 1).coerceAtMost(pg.lines[tk.line].length))
                                selecting = true
                                dragAnchor = 1
                                magAt = focusCenter(tk)
                                // 起选了：告诉外面那条「下拉加书签」，这次手势归选字
                                TextSelBusy.on = true
                            }
                        }
                    }
                    while (!up) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id }
                        if (longFired) {
                            // 已经起选：这一下（和后面每一下）只改选区，不再判翻页。
                            // 计时器是在 awaitPointerEvent 阻塞期间到点的，所以这支「已起选」
                            // 的判断必须放在取事件之后，否则这一下移动会被当成翻页起手
                            if (ch != null && ch.pressed) {
                                val lays = selLayouts
                                val lm = selLm
                                val pg = selPg
                                if (lays != null && lm != null && pg != null) {
                                    val tk2 = tkAt(lm, pg, lays, ch.position.x, ch.position.y)
                                    AppLog.i("reader", "拖选 x=${ch.position.x.toInt()} y=${ch.position.y.toInt()} → 行${tk2.line} 字${tk2.ch}")
                                    selB = tk2
                                    magAt = focusCenter(tk2) ?: magAt
                                    ch.consume()
                                }
                            }
                            if (ev.changes.none { it.pressed }) break
                            continue
                        }
                        if (ch == null) break
                        if (ev.type == PointerEventType.Move && !busy && !lock) {
                            val x = ch.position.x
                            val y = ch.position.y
                            val dxTotal = x - originX
                            travelled = max(travelled, abs(dxTotal))
                            vMoved = max(vMoved, abs(y - originY))
                            if (!noAnim && dirn == 0 && abs(dxTotal) > slopPx &&
                                // 下拉加书签这条手势是竖直的：竖直走得多的时候不认横滑，
                                // 否则一往下拉就顺带把纸卷起来（用户说的「下拉过程中会左右滑动」）
                                abs(dxTotal) > vMoved * 1.25f
                            ) {
                                dirn = if (dxTotal < 0) 1 else -1
                                edge = (dirn > 0 && page >= pages.lastIndex && edgeNext == null) ||
                                    (dirn < 0 && page <= 0 && edgePrev == null)
                                AppLog.i("gesture", "起手 originX=${originX.toInt()} dx=${dxTotal.toInt()} → ${if (dirn > 0) "NEXT" else "PREV"} edge=$edge")
                            }
                            // 跟手关掉时不动纸：手指滑够一段，松手才整页翻过去
                            // 到本章头尾时不动纸：那张「下一页/上一页」不存在，硬卷只会把
                            // 当前页翻给自己看（屏幕上同一段字出现两份），所以直接放行给换章
                            if (dirn != 0 && follow && !edge) {
                                val wantTilt = if (settings.pageMode == "ios" || settings.pageMode == "google") 0f else
                                    curlTilt(size.width.toFloat(), size.height.toFloat(), x, y, originX, originY, grab, dirn, density.density)
                                tilt = wantTilt
                                grabY = grab
                                mirror = dirn < 0
                                direction = dirn
                                progress = curlProgress(path, x, y, originX, originY, grab, wantTilt, dirn, density.density)
                            }
                            ch.consume()
                        }
                        if (!ch.pressed) up = true
                    }
                    longJob.cancel()
                    magAt = null
                    // 这一轮手势结束：不管有没有起选，都把选字标记放下
                    TextSelBusy.on = false
                    if (longFired) {
                        // 抬手：把这段选区交出去（放大镜只是按住时给眼睛用的）
                        progress = 0f
                        val pg = selPg
                        val a = selA
                        val b = selB
                        selecting = false
                        // 抬手不清底色：菜单还开着时，用户得看得见自己圈了哪几个字
                        if (pg != null && a != null && b != null) {
                            val sel = TxtSel(page, a, b)
                            val txt = selText(pg, sel)
                            if (txt.isNotBlank()) {
                                AppLog.i("reader", "选中 行${sel.ordered().first.line}-${sel.ordered().second.line} ${txt.length}字")
                                onPickRange?.invoke(sel, txt)
                            }
                        }
                    } else if (dirn == 0) {
                        progress = 0f
                        // 菜单或浮层盖着：抬手什么都不做，不翻页、不切菜单
                        if (floatingUp) {
                            // 底部浮层开着：什么都不做
                        } else if (travelled > slopPx * 1.25f ||
                            vMoved > 24f * density.density
                        ) {
                            // 什么都不做
                        } else if (panelOpen) onToggle() else {
                            val x = down.position.x
                            when {
                                x < size.width * hot -> flip(-1)
                                x > size.width * (1f - hot) -> flip(1)
                                else -> onToggle()
                            }
                        }
                    } else if (!panelOpen && !floatingUp) {
                        if (edge) {
                            // 本章到头：不演那张假翻页，直接换章（换章后进度归零）
                            AppLog.i("page", "到本章边界 dir=$dirn page=$page/${pages.lastIndex} → 换章")
                            progress = 0f; tilt = 0f; mirror = false; direction = 0
                            commit(dirn)
                        } else if (follow) settle(travelled, size.width.toFloat()) else flip(dirn)
                    }
                }
            }
    ) {
        // 封面/扉页章：整页只铺封面大图，不排书名作者分类文字
        val coverBmp = if (chapter?.isCoverChapter() == true) Covers.bitmap(bookId) else null
        val p = pages.getOrNull(page)
        val prev = pages.getOrNull(page - 1) ?: edgePrev
        val next = pages.getOrNull(page + 1) ?: edgeNext
        Canvas(Modifier.fillMaxSize()) {
            widthPx = size.width
            if (sizePx.width != size.width.toInt() || sizePx.height != size.height.toInt()) {
                sizePx = IntSize(size.width.toInt(), size.height.toInt())
            }
            val paper = paperColor(settings.theme)
            drawRect(paper)
            if (p == null) return@Canvas
            val cp = bitmapOf(p)
            if (cp == null) {
                // 还没量出尺寸时先画文字，避免白屏
                val tr = measurer.measure(
                    AnnotatedString(pageText(p)),
                    style = bodyStyle(settings),
                    constraints = Constraints(maxWidth = size.width.toInt())
                )
                drawText(tr, topLeft = Offset(with(density) { settings.padLeft.dp.toPx() }, with(density) { (settings.padTop + 16f).dp.toPx() }))
                return@Canvas
            }
            val full = IntSize(size.width.toInt(), size.height.toInt())
            if (progress <= 0.0005f) {
                // 平纸：正向还是当前页；往回翻已经展开到头也该露出上一页
                val flat = if (direction < 0) (prev?.let { bitmapOf(it) } ?: cp) else cp
                drawImage(flat, dstOffset = IntOffset.Zero, dstSize = full)
                return@Canvas
            }
            val path = CurlPath(size.width.toFloat(), size.height.toFloat())
            // iOS 仿真：折线始终竖直、从页面正中横卷，不跟手指倾角，弧比「仿真」更浅
            val pose = if (settings.pageMode == "ios" || settings.pageMode == "google")
                path.pose(progress, 0f, size.height * 0.52f, true)
            else path.pose(progress, tilt, grabY, true)
            val argb = paper.toArgb()
            if (settings.pageMode == "cover") {
                // 覆盖：不卷纸。新页整张从边上滑进来，把旧页原样盖住
                // 本章头尾没有「新页」，就不演这场戏——否则盖上去的还是同一张
                val incoming = (if (direction < 0) prev else next)?.let { bitmapOf(it) }
                if (incoming == null) {
                    drawImage(cp, dstOffset = IntOffset.Zero, dstSize = full)
                    return@Canvas
                }
                // 正向：新页从右边缘滑进来（progress 0→1）；往回翻：上一页从左边缘滑进来（progress 1→0）
                val shift = if (direction < 0) progress * size.width else (1f - progress) * size.width
                val left = if (direction < 0) -shift else shift
                val rightEdge = left + size.width
                val step = (progress * 4f).toInt()
                if (step != coverLog[0]) {
                    coverLog[0] = step
                    AppLog.i("page", "cover 渲染 step=$step dir=$direction progress=${(progress * 100).toInt()}% left=${left.toInt()} 宽=${size.width.toInt()}")
                }
                val band = 26f * density.density
                drawImage(cp, dstOffset = IntOffset.Zero, dstSize = full)
                // 进来那一页压出的暗边落在它盖住的那页上
                val shade = if (direction < 0)
                    Brush.horizontalGradient(
                        listOf(Color(0x33000000), Color(0x00000000)),
                        startX = rightEdge, endX = rightEdge + band
                    )
                else
                    Brush.horizontalGradient(
                        listOf(Color(0x00000000), Color(0x33000000)),
                        startX = left - band, endX = left
                    )
                val shadeX = if (direction < 0) rightEdge else left - band
                drawRect(brush = shade, topLeft = Offset(shadeX, 0f), size = Size(band, size.height))
                drawImage(incoming, dstOffset = IntOffset(left.toInt(), 0), dstSize = full)
                return@Canvas
            }
            if (settings.pageMode == "fade") {
                // 淡入淡出：新页原地压着旧页淡进来，不位移
                val incoming = (if (direction < 0) prev else next)?.let { bitmapOf(it) }
                if (incoming == null) {
                    drawImage(cp, dstOffset = IntOffset.Zero, dstSize = full)
                    return@Canvas
                }
                val a = if (direction < 0) 1f - progress else progress
                drawImage(cp, dstOffset = IntOffset.Zero, dstSize = full)
                drawImage(incoming, dstOffset = IntOffset.Zero, dstSize = full, alpha = a.coerceIn(0f, 1f))
                return@Canvas
            }
            if (settings.pageMode == "slide" || settings.pageMode == "parallax") {
                // 滑动：两页像传送带一起横移，边界压一条窄影
                // 视差：当前页只挪一半多点，新页整幅跟进，中间露出的缝里是纸色
                val incoming = (if (direction < 0) prev else next)?.let { bitmapOf(it) }
                if (incoming == null) {
                    drawImage(cp, dstOffset = IntOffset.Zero, dstSize = full)
                    return@Canvas
                }
                val t01 = progress.coerceIn(0f, 1f)
                val back = settings.pageMode == "parallax"
                val curOff = if (direction < 0) (1f - t01) * size.width * (if (back) 0.55f else 1f)
                else -t01 * size.width * (if (back) 0.55f else 1f)
                val inOff = if (direction < 0) -t01 * size.width else (1f - t01) * size.width
                drawImage(cp, dstOffset = IntOffset(curOff.toInt(), 0), dstSize = full)
                drawImage(incoming, dstOffset = IntOffset(inOff.toInt(), 0), dstSize = full)
                // 滑动：不画任何边影。
                // 视差：进来那一页压出的暗边落在它盖住的当前页上（与 cover 同一惯例），
                // 贴着上层新页的边，朝当前页方向由深到浅。
                if (back) {
                    val band = 22f * density.density
                    if (direction < 0) {
                        // 上一页从左盖入：它的右缘压在当前页上，阴影向右淡出
                        val edge = inOff + size.width
                        drawRect(
                            brush = Brush.horizontalGradient(
                                listOf(Color(0x26000000), Color(0x00000000)),
                                startX = edge, endX = edge + band
                            ),
                            topLeft = Offset(edge, 0f), size = Size(band, size.height)
                        )
                    } else {
                        // 下一页从右盖入：它的左缘压在当前页上，阴影向左淡出
                        val edge = inOff
                        drawRect(
                            brush = Brush.horizontalGradient(
                                listOf(Color(0x00000000), Color(0x26000000)),
                                startX = edge - band, endX = edge
                            ),
                            topLeft = Offset(edge - band, 0f), size = Size(band, size.height)
                        )
                    }
                }
                return@Canvas
            }
            // 往回翻就是同一段动画反过来放——「上一页从左往右展开，把当前页盖住」。
            // 所以两侧的位图都用正的，不做镜像，卷筒方向也一样。
            // 本章头尾缺一张时只画当前页，绝不用当前页顶上去凑（那就是同一段字出现两份）
            if (direction < 0 && prev == null) {
                drawImage(cp, dstOffset = IntOffset.Zero, dstSize = full)
                return@Canvas
            }
            if (direction > 0 && next == null) {
                drawImage(cp, dstOffset = IntOffset.Zero, dstSize = full)
                return@Canvas
            }
            val sheet = if (direction < 0) (prev?.let { bitmapOf(it) } ?: cp) else cp
            val under = if (direction < 0) cp else ((next?.let { bitmapOf(it) }) ?: cp)
            drawIntoCanvas { c -> drawCurlMesh(c, sheet, under, pose, size.width, size.height, false, argb) }
        }

        // 封面章：封面大图铺在纸底之上，盖住纯纸色
        if (coverBmp != null) {
            Image(
                coverBmp, contentDescription = null,
                modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit
            )
        }

        // 自由选字：选中那段按字框铺一层淡底，两端各挂一枚圆形手柄（跟系统选词一个样子）。
        // 只画在纸面上，不进页位图——翻页那张纸卷走时选区也跟着走
        val sl = selCur
        if (sl != null && p != null) {
            val lm = pageMetrics(settings, sizePx, density, insetTop, insetBottom)
            val lays = remember(p, settings, sizePx) {
                pageLineLayouts(measurer, p, settings, lm, density, layoutDirection)
            }
            val rects = remember(sl, lays) { selRects(p, lm, lays, sl) }
            Canvas(Modifier.fillMaxSize()) {
                // 夜里纸上字是浅色的，蓝色太深就看不出圈了哪几个字：夜里用浅一档的靛色
                val night = settings.theme == "night"
                val fill = if (night) Color(0x664E86C6) else Color(0x4D2F6FA8)
                rects.forEach { r ->
                    drawRect(fill, topLeft = Offset(r.left, r.top), size = Size(r.width, r.height))
                }
                val first = rects.firstOrNull()
                val last = rects.lastOrNull()
                if (first != null && last != null) {
                    val accent = if (night) Color(0xFF6FA8E8) else Color(0xFF2F6FA8)
                    val hr = 5.5f * density.density
                    // 起点手柄挂第一块左端、终点手柄挂最后一块右端，都在下缘
                    drawCircle(accent, hr, Offset(first.left, first.bottom))
                    drawCircle(accent, hr, Offset(last.right, last.bottom))
                }
            }
        }
    }
}
