package com.king.novels

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Comment
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FindReplace
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 阅读页共享状态持有对象。ReaderScreen 主闭包已达 dex 寄存器上限（269>255）触发 VerifyError，
 * 把跨块可变状态整体收进普通类持有，主方法只留一个 holder 引用槽位；派生只读值与 effect 仍留在主方法。
 * 重建键 = bookId + index，换书即整体重建，状态天然跨书隔离。
 */
private class ReaderHolder(bookId: String, index: Int, chapters: List<ChapterInfo>) {
    val meta = mutableStateOf<List<ChapterInfo>>(Library.chapters(bookId).ifEmpty { chapters })
    val cur = mutableIntStateOf(index)
    val page = mutableIntStateOf(0)
    val loaded = mutableStateMapOf<Int, RChap>()
    val loadErr = mutableStateOf("")
    val wantLast = mutableStateOf(false)
    val pickSel = mutableStateOf<Pair<TxtSel, String>?>(null)
    val selClear = mutableIntStateOf(0)
    val titlePick = mutableStateOf<String?>(null)
    val scrollPick = mutableStateOf<Triple<Int, Int, String>?>(null)
    /** 当页释义卡：本地词库命中后展示 词→释义；未命中走在线兜底，不挂这张卡 */
    val dictCard = mutableStateOf<Pair<String, String?>?>(null)
    /** 长选（>4 字）手动查词弹窗：预填选中文本，用户自己输入要查的词；null 即关闭 */
    val manualDict = mutableStateOf<String?>(null)

    /** 直接查一个词：本地命中弹释义卡，未命中走在线兜底 */
    fun runLookup(q: String) {
        val hit = Regu.lookupLocal(q)
        if (hit.second != null) dictCard.value = hit.first to hit.second
        else lookupWord(q)
    }

    /** 点字典入口：≤4 字直接查；超过 4 字不自动翻译整段，弹输入框让用户自己输 */
    fun lookupOrAsk(w: String) {
        if (w.length > 4) { manualDict.value = w; return }
        runLookup(w)
    }
    val chrome = mutableStateOf(false)
    val sizePx = mutableStateOf(IntSize(1, 1))
    val percent = mutableFloatStateOf(Stats.progressOf(bookId, index) ?: 0f)
    val turnTick = mutableIntStateOf(0)
    val turnDir = mutableIntStateOf(1)
    val markVer = mutableIntStateOf(0)
    val showMarks = mutableStateOf(false)
    val showSearch = mutableStateOf(false)
    val searchInit = mutableStateOf<String?>(null)
    val seek = mutableStateOf<Float?>(null)
    val retry = mutableIntStateOf(0)
    val lastRetry = mutableIntStateOf(0)
    val ttsBoard = mutableStateOf(false)
    val tip = mutableStateOf("")
    val tipTick = mutableIntStateOf(0)
    val showLinks = mutableStateOf(false)
    val showChapters = mutableStateOf(false)
    val showNotes = mutableStateOf(false)
    /** 段评锚点：正文上标点击后要定位到的段评组 id；打开面板时滚动并展开该组。 */
    val noteAnchor = mutableStateOf<String?>(null)
    /** 阅读时长计时：上一次结算秒数的时间戳（ms），用于把停留时长累计进统计 */
    val lastTickMs = mutableLongStateOf(0L)
    /** 排版结果缓存（章号+排版参数 → 页），随 holder 换书整体重建；不放主闭包，避免再占主方法槽位 */
    val pageCache = LinkedHashMap<String, List<RPage>>()
}

@Serializable
data class RChap(
    val index: Int,
    val title: String,
    val body: String,
    val isVolume: Boolean = false,
    val rich: ChapterRich = ChapterRich(),
    /** 解析层切好的富文本段；空时渲染层按 body 纯串兜底。 */
    val paras: List<RichPara> = emptyList(),
)

/** epub 封面/扉页章：正文不存书名作者分类那些字，只放这个标记；阅读端据此渲染封面大图 */
const val COVER_CHAPTER_MARK = "COVER"
fun RChap.isCoverChapter(): Boolean = body == COVER_CHAPTER_MARK

/** 正文里正在长按选字：这期间长按起选与翻页手势互斥，避免拖选时误触其他动作 */
object TextSelBusy {
    var on by mutableStateOf(false)
}

/**
 * 这一页记了书签时挂在页沿上的那条红绶带：从顶沿垂下来，离屏幕右边固定 20 像素，
 * 跟下拉加书签时那条绶带同一个位置。翻到别的页就没了，取消书签立刻收回。
 */
@Composable
private fun PageBookmarkRibbon(color: Color) {
    // 绶带贴着屏幕顶沿垂下来，跟下拉手势里那条绶带同一个位置
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
        val bw = 30.dp.toPx()
        val bh = 44.dp.toPx()
        val cx = (size.width - 20f - bw / 2f).coerceAtLeast(bw / 2f)
        // 绶带本体：上宽下收、底下剪一个 V 口，看着像一条布带压在纸上
        val ribbon = androidx.compose.ui.graphics.Path().apply {
            moveTo(cx - bw / 2f, 0f)
            lineTo(cx + bw / 2f, 0f)
            lineTo(cx + bw / 2f, bh)
            lineTo(cx, bh - bw * 0.44f)
            lineTo(cx - bw / 2f, bh)
            close()
        }
        drawPath(ribbon, color.copy(alpha = 0.92f))
        // 绶带左侧压一道深一点的边，纸面上才有厚度
        drawRect(
            color.copy(alpha = 0.28f),
            topLeft = Offset(cx - bw / 2f, 0f),
            size = Size(1.6f, bh - bw * 0.22f)
        )
    }
}

/** 卷轴模式页眉页脚画布：滚动无「页」，页码槽用章进度；文字槽/分隔线在 Canvas 作用域内自绘 */
@Composable
private fun ScrollHeaderFooterCanvas(
    settings: ReaderSettings,
    chapterTitle: String?,
    bookName: String,
    cur: Int,
    chapterCount: Int,
    percent: Float,
    sizePx: IntSize,
    insetTop: Float,
    insetBottom: Float
) {
    val density = LocalDensity.current
    val measurer2 = rememberTextMeasurer()
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
        val m = pageMetrics(settings, sizePx, density, insetTop, insetBottom)
        fun tone(k: String): Float = when (k) {
            "light" -> 0.32f
            "deep" -> 0.78f
            else -> 0.55f
        }
        fun put(kind: String): String = when (kind) {
            "书名" -> bookName.take(15)
            "章节" -> (chapterTitle ?: "").take(15)
            "页码" -> "${cur + 1}/${chapterCount.coerceAtLeast(1)}"
            "进度" -> "${(percent * 100).toInt()}%"
            "时间" -> nowHm()
            "电量" -> batteryPercent().let { if (it >= 0) "$it%" else "" }
            else -> ""
        }
        fun strip(
            l: String, c: String, r: String, y: Float,
            size: Float, textTone: Float, insetL: Float, insetR: Float
        ) {
            val st = TextStyle(
                fontSize = size.sp, fontFamily = FontFamily.SansSerif,
                color = inkColor(settings.theme).copy(alpha = textTone)
            )
            fun draw(kind: String, at: Float, alignEnd: Boolean = false) {
                val s = put(kind)
                if (s.isEmpty()) return
                val tr = measurer2.measure(AnnotatedString(s), style = st)
                val x = if (alignEnd) m.right - insetR - tr.size.width else at + insetL
                drawText(tr, topLeft = Offset(x, y))
            }
            draw(l, m.left)
            val cs = put(c)
            if (cs.isNotEmpty()) {
                val tr = measurer2.measure(AnnotatedString(cs), style = st)
                drawText(tr, topLeft = Offset((m.w - tr.size.width) / 2f, y))
            }
            draw(r, m.right - m.textW, alignEnd = true)
        }
        if (settings.headerOn) {
            strip(settings.headerLeft, settings.headerCenter, settings.headerRight, m.hdrY,
                settings.hdrSize, tone(settings.hdrTone), m.hdrInsetL, m.hdrInsetR)
            if (settings.headerLine) {
                drawRect(
                    inkColor(settings.theme).copy(alpha = tone(settings.lineTone) * 0.22f),
                    topLeft = Offset(m.left, m.hdrY + with(density) { 15.dp.toPx() }),
                    size = Size(m.textW.toFloat(), 1f)
                )
            }
        }
        if (settings.footerOn) {
            if (settings.footerLine) {
                drawRect(
                    inkColor(settings.theme).copy(alpha = tone(settings.lineTone) * 0.22f),
                    topLeft = Offset(m.left, m.ftrY - with(density) { 6.dp.toPx() }),
                    size = Size(m.textW.toFloat(), 1f)
                )
            }
            strip(settings.footerLeft, settings.footerCenter, settings.footerRight, m.ftrY,
                settings.ftrSize, tone(settings.ftrTone), m.ftrInsetL, m.ftrInsetR)
        }
    }
}

/** 标签划线画布：长按拖选一段后按规则颜色铺底/实线/虚线/波浪/双线，半字句掐首尾空白贴字 */
@Composable
private fun HighlightCanvas(
    settings: ReaderSettings,
    pg: RPage?,
    bookId: String,
    metrics: PageMetrics,
    sizePx: IntSize
) {
    if (pg == null || pg.lines.isEmpty()) return
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val hlv = Regu.hlVersion
    val marks = remember(pg, hlv) {
        val m = ArrayList<Regu.HlSeg>()
        Regu.segsOf(bookId, pg.chapter).forEach { s ->
            val i = s.line - pg.startLine
            if (i in pg.lines.indices) m += s
        }
        m
    }
    if (marks.isEmpty()) return
    val body = remember(pg, settings, sizePx) {
        pageLineLayouts(measurer, pg, settings, metrics, density, androidx.compose.ui.unit.LayoutDirection.Ltr)
    }
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
        val alpha = if (settings.theme == "night") 0.30f else 0.22f
        // 划线样式照参考项目：底色 / 实线 / 虚线 / 波浪 / 双线，粗细可调
        val sw = settings.markWeight.coerceIn(0.6f, 6f)
        marks.forEach { s ->
            val i = s.line - pg.startLine
            val argb = Regu.tags().getOrNull(s.tagIndex)?.argb ?: return@forEach
            val c = androidx.compose.ui.graphics.Color(argb)
            val line = pg.lines.getOrElse(i) { "" }
            val lay = body.getOrNull(i) ?: return@forEach
            // 横行范围按字框定：整行（老数据）就贴版心，半句就只到选中的那个字。
            // 半句划线要先把首尾空白掐掉：from/to 落在行首缩进、行尾空格或
            // 上下行的空行上时，原来会画出一截不贴字的灰线，看着像渲染错位
            val whole = s.from <= 0 && s.to < 0
            var a = s.from.coerceIn(0, line.length)
            var b = s.to.coerceIn(0, line.length)
            if (!whole) {
                if (b <= a) return@forEach
                while (a < b && line[a].isWhitespace()) a++
                while (b > a && line[b - 1].isWhitespace()) b--
                if (a >= b) return@forEach
            }
            val x0 = if (whole) metrics.left - 6f
            else metrics.left + charX(lay, line.length, a)
            val x1 = if (whole) metrics.left + metrics.textW + 6f
            else metrics.left + charX(lay, line.length, b)
            val l = x0
            val r = max(x1, x0 + 2f)
            val y = metrics.textTop + pg.titleBlock + pg.offs.getOrElse(i) { i * metrics.lineH }
            val baseY = y + metrics.lineH * 0.92f
            when (settings.markStyle) {
                "solid" -> drawLine(c.copy(alpha = 0.9f), Offset(l, baseY), Offset(r, baseY), sw)
                "dash" -> drawLine(
                    c.copy(alpha = 0.9f), Offset(l, baseY), Offset(r, baseY), sw,
                    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(sw * 4, sw * 3))
                )
                "wave" -> {
                    val path = androidx.compose.ui.graphics.Path()
                    path.moveTo(l, baseY)
                    var x = l
                    var up = true
                    while (x <= r) {
                        val nx = (x + 6f).coerceAtMost(r)
                        path.quadraticBezierTo((x + nx) / 2f, baseY + (if (up) -sw * 1.6f else sw * 1.6f), nx, baseY)
                        up = !up
                        x = nx
                    }
                    drawPath(path, c.copy(alpha = 0.9f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = sw))
                }
                "double" -> {
                    drawLine(c.copy(alpha = 0.9f), Offset(l, baseY), Offset(r, baseY), sw * 0.7f)
                    drawLine(c.copy(alpha = 0.55f), Offset(l, baseY - sw * 2.4f), Offset(r, baseY - sw * 2.4f), sw * 0.5f)
                }
                else -> drawRoundRect(
                    color = c.copy(alpha = alpha),
                    topLeft = Offset(l - 2f, y + metrics.lineH * 0.06f),
                    size = Size((r - l) + 4f, metrics.lineH * 0.94f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f)
                )
            }
        }
    }
}

/** 朗读高亮画布：正在念的这一段整段压一条连续色带，颜色可在朗读设置里换 */
@Composable
private fun TtsHighlightCanvas(
    settings: ReaderSettings,
    bookId: String,
    page: Int,
    pg: RPage?,
    metrics: PageMetrics
) {
    if (settings.pageMode == "scroll") return
    if (!Read.on || Read.bookId != bookId) return
    if (Read.page != page || Read.lineEnd < Read.lineStart) return
    if (pg == null || pg.lines.isEmpty()) return
    val hlKey = Prefs.get("ttsHlColor", "ember")
    val hl = when (hlKey) {
        "red" -> Color(0xFFE23D28)
        "amber" -> Color(0xFFD98A2B)
        "green" -> Color(0xFF4E8F6B)
        else -> emberOf(settings.theme)
    }
    val hlAlpha = Prefs.get("ttsHlAlpha", "0.16").toFloatOrNull()?.coerceIn(0.05f, 0.5f) ?: 0.16f
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
        val from = Read.lineStart.coerceAtLeast(0)
        val to = minOf(Read.lineEnd, pg.lines.lastIndex)
        if (to >= from) {
            val y0 = metrics.textTop + pg.titleBlock + pg.offs.getOrElse(from) { from * metrics.lineH }
            val y1 = metrics.textTop + pg.titleBlock + pg.offs.getOrElse(to) { to * metrics.lineH } + metrics.lineH * 0.9f
            drawRoundRect(
                color = hl.copy(alpha = hlAlpha),
                topLeft = androidx.compose.ui.geometry.Offset(metrics.left - 8f, y0 + metrics.lineH * 0.06f),
                size = androidx.compose.ui.geometry.Size(
                    metrics.textW + 16f,
                    (y1 - y0 - metrics.lineH * 0.06f).coerceAtLeast(metrics.lineH * 0.5f)
                ),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(7f, 7f)
            )
        }
    }
}

/** 选中动作条：复制 / 分享 / 浏览器 / 朗读 / 书签 / 笔记 / 字典 / 替换净化，一排图标在上、小字在下 */
@Composable
private fun PickRow(
    ink: Color,
    accent: Color,
    text: String,
    marked: Boolean,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onBrowse: () -> Unit,
    onSpeak: () -> Unit,
    onMark: () -> Unit,
    onNote: () -> Unit,
    onDict: () -> Unit = {},
    onPurify: () -> Unit = {}
) {
    // 点了复制就地回一句「已复制」，过一会儿随卡片一起收掉
    var copied by remember(text) { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth()) {
        @Composable fun act(
            icon: androidx.compose.ui.graphics.vector.ImageVector,
            label: String,
            tint: Color = ink.copy(alpha = 0.8f),
            onTap: () -> Unit
        ) {
            Column(
                Modifier.weight(1f).clickable(
                    interactionSource = remember { MutableInteractionSource() }, indication = null
                ) { onTap() }.padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                Spacer(Modifier.height(4.dp))
                Text(label, fontSize = 10.sp, color = ink.copy(alpha = 0.7f))
            }
        }
        act(Icons.Outlined.MenuBook, "字典") { onDict() }
        act(Icons.Outlined.FindReplace, "净化") { onPurify() }
        act(Icons.Outlined.ContentCopy, if (copied) "已复制" else "复制") { onCopy(); copied = true }
        act(Icons.Outlined.Share, "分享") { onShare() }
        act(Icons.Outlined.Public, "浏览器") { onBrowse() }
        act(Icons.Outlined.VolumeUp, "朗读") { onSpeak() }
        act(
            if (marked) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
            "书签",
            tint = if (marked) accent else ink.copy(alpha = 0.8f)
        ) { onMark() }
        act(Icons.Outlined.Edit, "笔记") { onNote() }
    }
}

/** 选中卡「更多」里那枚带色点的标签胶囊（重点/疑问/伏笔/金句） */
@Composable
private fun TagPill(label: String, on: Boolean, ink: Color, dot: Color, onTap: () -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (on) dot.copy(alpha = 0.16f) else ink.copy(alpha = 0.05f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onTap() }
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(9.dp).clip(CircleShape).background(dot))
        Spacer(Modifier.width(6.dp))
        Text(label, fontSize = 12.sp, color = ink.copy(alpha = if (on) 0.95f else 0.75f))
    }
}

/** 选中卡「更多」下面那一排小字动作 */
@Composable
private fun MiniAction(label: String, ink: Color, tint: Color = ink.copy(alpha = 0.75f), onTap: () -> Unit) {
    Text(
        label, fontSize = 12.5.sp, color = tint,
        modifier = Modifier
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onTap() }
            .padding(horizontal = 8.dp, vertical = 6.dp)
    )
}

@Composable
fun ReaderScreen(
    bookId: String,
    index: Int,
    chapters: List<ChapterInfo>,
    settings: ReaderSettings,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onGo: (Int) -> Unit,
    onTheme: (String) -> Unit = {},
    onOpenPages: () -> Unit = {},
    onSettingsChange: (ReaderSettings) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val measurer = rememberTextMeasurer()
    val h = remember(bookId, index) { ReaderHolder(bookId, index, chapters) }
    // 换页换章就把标题选中态 / 释义卡收掉，别挂到下一页上
    LaunchedEffect(h.page.value, h.cur.value) { h.titlePick.value = null; h.dictCard.value = null }
    // 听书与「切图页（漫画）」：两个圆钮就在底部面板上方
    // 朗读的状态不在这一页里：它挂在 Read 上，人退出阅读页还在念（播放页能看到）
    val ttsOn = Read.on && Read.bookId == bookId
    // 目录/书签/搜索/听书板这些从底部弹起的浮层任一开着：正文手势要锁，别穿透翻页/切菜单
    val panelUp = h.showChapters.value || h.showMarks.value || h.showSearch.value || h.ttsBoard.value || h.showNotes.value
    LaunchedEffect(h.tipTick.value) {
        if (h.tip.value.isEmpty()) return@LaunchedEffect
        delay(2400)
        h.tip.value = ""
    }
    DisposableEffect(Unit) {
        onDispose {
            AppLog.i(
                "tts",
                if (Read.on && Read.bookId == bookId) "离开阅读页，朗读继续（播放页可见）"
                else "离开阅读页"
            )
        }
    }

    val density = LocalDensity.current
    // 全局已经是 edge-to-edge（onCreate 里设的），这里只把窗口底色跟着纸色走，
    // 翻页时纸卷本来就能一路画到 y=0，不需要再临时开关。
    DisposableEffect(Unit) {
        setEdgeToEdge(true, settings.theme != "night", paperColor(settings.theme).toArgb())
        AppLog.i("reader", "edgeToEdge on")
        onDispose {
            // 退出阅读时必须把系统条和窗口底色还原成首页的，否则回首页会先按阅读页的
            // 内边距排一帧，正文看起来「扁一下」再弹回去
            syncSystemBars()
            setEdgeToEdge(true, true, Jin.paper.toArgb())
            AppLog.i("reader", "edgeToEdge off（还原首页）")
        }
    }
    LaunchedEffect(settings.theme) {
        setEdgeToEdge(true, settings.theme != "night", paperColor(settings.theme).toArgb())
    }
    // 版心的上下留白：系统栏高度从 Android 资源取，不用 WindowInsets
    // （Compose 的 WindowInsets 在进页面那一帧常是 0，标题和页眉就会被画进状态栏里）
    // 阅读页里只认阅读页自己那两个开关：全局开关管的是阅读页以外的页面，
    // 退出阅读页时 AppRoot 会把系统栏刷回全局那一组
    val barTop = remember(SettingsBus.version) {
        if (readerHideStatus()) 0f else statusBarHeightPx().toFloat()
    }
    val barBottom = remember(SettingsBus.version) {
        if (readerHideNav()) 0f else navBarHeightPx().toFloat()
    }
    val insetTop = barTop
    val insetBottom = barBottom
    val metrics = remember(h.sizePx.value, settings, insetTop, insetBottom) {
        pageMetrics(settings, h.sizePx.value, density, insetTop, insetBottom)
    }
    val chapter = h.loaded[h.cur.value]
    // 排版好了就交给朗读器；pageCache 挂在 holder 上，主方法不再持这个可变缓存槽位
    fun laidOut(ci: Int, c: RChap): List<RPage> {
        val k = "$ci|${settings.hashCode()}|${metrics.hashCode()}|${Regu.ruleVersion}"
        h.pageCache[k]?.let { return it }
        val ps = layoutChapter(measurer, c, settings, metrics, density, androidx.compose.ui.unit.LayoutDirection.Ltr, bookId)
        h.pageCache[k] = ps
        while (h.pageCache.size > 6) h.pageCache.remove(h.pageCache.keys.first())
        return ps
    }
    val pages = remember(chapter, metrics, settings.hashCode(), Regu.ruleVersion) {
        if (chapter == null) emptyList() else laidOut(h.cur.value, chapter)
    }
    // 章界那两页：翻到本章最后一页时，把下一章第一页排出来当「新页」；
    // 翻到本章第一页时同理取上一章最后一页。只在站到头尾那一页才算，平时不花这笔排版
    val edgeNextPage = remember(h.cur.value, pages.size, h.page.value, metrics, settings.hashCode(), h.loaded.size, Regu.ruleVersion) {
        if (pages.isNotEmpty() && h.page.value >= pages.lastIndex && h.cur.value < h.meta.value.lastIndex) {
            h.loaded[h.cur.value + 1]?.let { c -> laidOut(h.cur.value + 1, c).firstOrNull() }
        } else null
    }
    val edgePrevPage = remember(h.cur.value, pages.size, h.page.value, metrics, settings.hashCode(), h.loaded.size, Regu.ruleVersion) {
        if (h.page.value <= 0 && h.cur.value > 0) {
            h.loaded[h.cur.value - 1]?.let { c -> laidOut(h.cur.value - 1, c).lastOrNull() }
        } else null
    }
    // 超链接：本页（或整章）出现的网址，点一下用系统浏览器打开
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    val pageLinks = remember(chapter, h.page.value, pages, settings.pageMode) {
        val t = if (settings.pageMode == "scroll" || pages.isEmpty()) chapter?.body.orEmpty()
        else pages.getOrNull(h.page.value)?.let { pageText(it) }.orEmpty()
        Regex("https?://[^\\s\\u3000（）()「」，。；、]+")
            .findAll(t).map { it.value }.distinct().take(40).toList()
    }

    // 统计页「当前听书」要显示书名，这里先备一份，别在朗读回调里去读文件
    val listenBook = remember(bookId) { cleanTitle(Library.book(bookId)?.title ?: "") }

    // 阅读时长累计：进页起每 5 秒结算一次整秒到统计；离开页面时在 onDispose 里把不足 5 秒的余量一并落盘
    LaunchedEffect(Unit) {
        if (h.lastTickMs.value == 0L) h.lastTickMs.value = nowMillis()
        while (true) {
            delay(5000)
            val now = nowMillis()
            val elapsed = now - h.lastTickMs.value
            if (elapsed >= 5000L) {
                Stats.addSeconds(elapsed / 1000L)
                h.lastTickMs.value = now
            }
        }
    }

    // 排版好了就把分页交给朗读器：它按行切句、算高亮行区间；改字号边距会再交一次
    LaunchedEffect(pages, h.cur.value, h.meta.value.size) {
        if (Read.on && Read.bookId == bookId && Read.chapter == h.cur.value && pages.isNotEmpty()) {
            Read.bindPages(pages, h.page.value)
        }
    }
    // 朗读器翻页 / 换章：阅读页跟着走，读到的字才在眼前
    LaunchedEffect(Read.chapter, Read.page, pages.size, Read.on) {
        if (!Read.on || Read.bookId != bookId) return@LaunchedEffect
        if (Read.chapter != h.cur.value) {
            if (h.loaded[Read.chapter] == null) {
                runCatching { Library.chapter(bookId, Read.chapter) }.getOrNull()?.let { h.loaded[it.index] = it }
            }
            h.cur.value = Read.chapter
            h.page.value = 0
            return@LaunchedEffect
        }
        if (Read.page in 0 until pages.size && Read.page != h.page.value) h.page.value = Read.page
    }

    // 打开时：先按本机进度续页（同步、不碰网络），电脑上的进度晚点再问
    LaunchedEffect(bookId) {
        val localP = Library.progress(bookId)
        h.cur.value = index
        h.page.value = if (localP != null && localP.chapter == index) localP.page else 0
        // 先把「这一章」读出来上屏，别等前后几章都读完才显示第一页（那就是白屏）
        val t0 = nowMillis()
        if (h.loaded[h.cur.value] == null) {
            val c = runCatching { Library.chapter(bookId, h.cur.value) }.getOrNull()
            if (c == null) {
                h.loadErr.value = "这一章读取失败，检查本地文件或电脑服务"
                AppLog.i("reader", "加载失败 book=$bookId ch=${h.cur.value}")
            } else h.loaded[h.cur.value] = c
        }
        if (h.meta.value.isEmpty()) h.meta.value = Library.fetchChapters(bookId)
        AppLog.i("reader", "打开 book=$bookId ch=${h.cur.value} 目录=${h.meta.value.size} 首章=${nowMillis() - t0}ms")
    }

    // 换章：当前章先同步读出（一缺章就是白屏），前后几章按「由近及远」补，
    // 先 cur±1 再 cur±2……这样往回翻的那一章永远是最早备好的
    LaunchedEffect(h.cur.value, h.meta.value.size, settings.pageMode, h.retry.value) {
        // 点了「重试」：把这一章的缓存和错误信息清掉，目录也重新问一次
        if (h.retry.value != h.lastRetry.value) {
            h.lastRetry.value = h.retry.value
            h.loadErr.value = ""
            h.loaded.remove(h.cur.value)
            val m = Library.fetchChapters(bookId)
            if (m.isNotEmpty()) h.meta.value = m
            AppLog.i("reader", "重试 ch=${h.cur.value} 目录=${h.meta.value.size}")
        }
        if (h.loaded[h.cur.value] == null) {
            runCatching { Library.chapter(bookId, h.cur.value) }.getOrNull()?.let { h.loaded[h.cur.value] = it }
            if (h.loaded[h.cur.value] == null) {
                h.loadErr.value = "第 ${h.cur.value + 1} 章读取失败，检查本地文件或电脑服务"
                AppLog.i("reader", "当前章缺失 book=$bookId ch=${h.cur.value}")
            }
        } else if (h.loadErr.value.startsWith("第 ")) h.loadErr.value = ""
        if (h.meta.value.isEmpty()) h.meta.value = Library.fetchChapters(bookId)
        val pre = prefetchCount()
        for (d in 1..pre) {
            for (i in intArrayOf(h.cur.value + d, h.cur.value - d)) {
                if (i in 0 until h.meta.value.size && h.loaded[i] == null) {
                    Library.chapter(bookId, i)?.let { h.loaded[i] = it }
                    yield()
                }
            }
        }
        AppLog.i("reader", "预取 ch=${h.cur.value} ±$pre 已备=${h.loaded.size} 目录=${h.meta.value.size}")
    }

    // 跨章时页号必须重新落位：往前翻落最后一页，往后翻落第一页。
    // 键里带上 chapter，不然新章页数和旧章一样时这里根本不会重跑，页号就卡在越界值上 —— 白屏就是这么来的
    LaunchedEffect(chapter, pages.size, h.wantLast.value) {
        if (h.wantLast.value && pages.isNotEmpty()) {
            h.page.value = pages.lastIndex
            h.wantLast.value = false
            AppLog.i("reader", "跨章往回 ch=${h.cur.value} 落末页 ${h.page.value + 1}/${pages.size}")
        } else if (h.page.value > pages.lastIndex) {
            h.page.value = pages.lastIndex.coerceAtLeast(0)
        }
    }

    // 搜索 / 书签跳过来：按章内比例算页号。排版一变（字号、边距）比例也不会跑偏
    // 键里带上 chapter：换章后页数和上一章一样时，这个 effect 不然根本不会重跑，跳转就落空
    LaunchedEffect(h.cur.value, chapter, pages.size, h.seek.value) {
        val f = h.seek.value ?: return@LaunchedEffect
        if (pages.isEmpty()) return@LaunchedEffect
        val target = (f * pages.lastIndex).roundToInt().coerceIn(0, pages.lastIndex)
        h.page.value = target
        h.seek.value = null
        AppLog.i("reader", "跳定位 ch=${h.cur.value} frac=${(f * 100).toInt()}% → 第 ${target + 1} 页")
    }

    // 当前页在第几成（书签、搜索结果都用这个当位置标记）：分母用 lastIndex，
    // 跟上面对跳转的算法（f * lastIndex）保持一致，来回存取才不漂
    val curFrac = if (pages.size <= 1) 0f else h.page.value.toFloat() / pages.lastIndex.toFloat()
    val marks = remember(bookId, h.markVer.value) { Marks.list(bookId) }
    val markedHere = marks.any { it.chapter == h.cur.value && abs(it.frac - curFrac) < 0.03f }

    fun jumpTo(ch: Int, frac: Float) {
        val f = frac.coerceIn(0f, 1f)
        if (ch == h.cur.value) {
            if (pages.isNotEmpty()) h.page.value = (f * pages.lastIndex).roundToInt().coerceIn(0, pages.lastIndex)
            AppLog.i("reader", "章内跳 ch=$ch frac=${(f * 100).toInt()}%")
        } else {
            h.seek.value = f
            h.cur.value = ch
        }
    }

    // 音量键：阅读页开着就接管，退出阅读页就摘掉回调（别的地方音量键照旧）
    // 面板（设置/目录/朗读浮层）展开时不接管，音量键老老实实去调音量
    val volumeOn by rememberUpdatedState(settings.volumeTurn)
    // 面板展开就把音量键让回系统（Activity 那边看到 letSystemHandle 就不吃按键）
    SideEffect { HardKeys.letSystemHandle = h.chrome.value }
    DisposableEffect(Unit) {
        HardKeys.onTurn = { d ->
            if (volumeOn && !h.chrome.value) {
                if (settings.pageMode == "scroll") {
                    if (d > 0) { if (h.cur.value < h.meta.value.lastIndex) onGo(h.cur.value + 1) }
                    else { if (h.cur.value > 0) onGo(h.cur.value - 1) }
                } else {
                    h.turnDir.value = d
                    h.turnTick.value++
                }
            }
        }
        onDispose { HardKeys.onTurn = null; HardKeys.letSystemHandle = false }
    }

    // 自动翻页：不在菜单态、不是滚动模式的时，按间隔踢一下
    LaunchedEffect(settings.autoTurn, settings.autoTurnSec, h.chrome.value, h.cur.value, h.page.value, pages.size, settings.pageMode) {
        if (!settings.autoTurn || h.chrome.value) return@LaunchedEffect
        if (settings.pageMode == "scroll") return@LaunchedEffect
        if (pages.isEmpty()) return@LaunchedEffect
        if (h.page.value >= pages.lastIndex && h.cur.value >= h.meta.value.lastIndex) return@LaunchedEffect
        kotlinx.coroutines.delay((settings.autoTurnSec.coerceIn(2f, 30f) * 1000f).toLong())
        h.turnDir.value = 1
        h.turnTick.value++
        AppLog.i("reader", "自动翻页 tick ch=${h.cur.value} p=${h.page.value + 1}/${pages.size}")
    }

    LaunchedEffect(h.cur.value, h.page.value, pages.size, h.meta.value.size) {
        h.percent.value = ((h.cur.value + (h.page.value + 1f) / pages.size.coerceAtLeast(1)) / h.meta.value.size.coerceAtLeast(1)).coerceIn(0f, 1f)
        // 人自己翻页/跳章时，朗读器跟着从这一页头一句开始念
        if (Read.on && Read.bookId == bookId && (Read.chapter != h.cur.value || Read.page != h.page.value)) {
            Read.seek(h.cur.value, chapter?.title ?: h.meta.value.getOrNull(h.cur.value)?.title ?: "", h.page.value, pages)
        }
        val p = ReadProgress(
            bookId = bookId, chapter = h.cur.value, page = h.page.value, pageCount = pages.size,
            percent = h.percent.value, updatedAt = nowMillis(), title = chapter?.title ?: ""
        )
        Library.saveProgress(p)
    }

    // 退出阅读页时把进度落盘
    val curS = rememberUpdatedState(h.cur.value)
    val pageS = rememberUpdatedState(h.page.value)
    val pagesS = rememberUpdatedState(pages.size)
    val pctS = rememberUpdatedState(h.percent.value)
    DisposableEffect(bookId) {
        onDispose {
            val p = ReadProgress(bookId, curS.value, pageS.value, pagesS.value, pctS.value, nowMillis(), "")
            Library.saveProgress(p)
            Stats.setProgress(bookId, curS.value, pctS.value)
            // 把最后不足 5 秒的停留余量一并结算进阅读时长统计
            val remain = nowMillis() - h.lastTickMs.value
            if (remain > 1000L) Stats.addSeconds(remain / 1000L)
        }
    }

    val paper = paperColor(settings.theme)
    val ink = inkColor(settings.theme)
    val bgPath = when (settings.theme) {
        "night" -> settings.bgNight
        "sepia" -> settings.bgSepia
        "green" -> settings.bgGreen
        else -> settings.bgDay
    }
    val bgBmp = remember(bgPath) { if (bgPath.isBlank()) null else loadImageAt(bgPath) }
    val bgFilter = remember(settings.bgGray) {
        if (settings.bgGray <= 0.01f) null else ColorFilter.colorMatrix(grayMatrix(settings.bgGray))
    }
    val title = chapter?.title ?: h.meta.value.getOrNull(h.cur.value)?.title ?: "读取中…"
    val bookName = cleanTitle(Library.book(bookId)?.title ?: h.meta.value.firstOrNull()?.title ?: "")

    // 下拉加/删书签手势已整体关闭：翻页/滚动过程中纵向位移全部交还正文，不再因下拉误触发书签。
    // 加/删书签只走手动入口（顶栏书签钮、长按选字条书签钮、书签列表弹窗）。
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize()
                .onSizeChanged { h.sizePx.value = it }
        ) {
        Box(Modifier.fillMaxSize().background(paper))
        // 卷轴模式没有分页位图，纸纹铺在整块阅读区上；分页模式由页面位图自带，这层被盖住
        if (bgBmp == null) PaperGrain(settings.theme, Modifier.fillMaxSize())
        if (bgBmp != null) {
            // 层次：纸色/自定义底色铺最底，背景图压在上面。图太亮就往淡了画（透明度 100 = 原图不遮），
            // 不再拿纸色盖在图上面——那等于把颜色压在图上，顺序反了。
            Image(
                bgBmp, contentDescription = null, contentScale = ContentScale.Crop,
                colorFilter = bgFilter,
                alpha = (1f - settings.bgDim).coerceIn(0f, 1f),
                modifier = Modifier.fillMaxSize()
            )
        }

        if (settings.pageMode == "scroll") {
            val list = remember(h.cur.value, h.loaded.size, h.meta.value.size, Regu.ruleVersion) {
                // 按章节序号去重：Map 同 key 覆盖不会产生重复，但万一对象 index 错位，
                // 这里也只保留首个，避免 LazyColumn 抛 "ch-x already used"
                val v = h.loaded.keys.sorted().mapNotNull { h.loaded[it] }
                val dup = v.groupingBy { it.index }.eachCount().filter { it.value > 1 }
                if (dup.isNotEmpty()) AppLog.i("reader", "dupCh=$dup :: ${v.map { "${it.index}:${it.title.take(12)}" }}")
                v.distinctBy { it.index }
            }
            ContinuousReader(
                loaded = list, settings = settings, style = bodyStyle(settings),
                onCurrent = { c -> h.cur.value = c },
                onNeedNext = {
                    val lastLoaded = h.loaded.keys.maxOrNull() ?: h.cur.value
                    if (lastLoaded < h.meta.value.lastIndex) {
                        scope.launch { Library.chapter(bookId, lastLoaded + 1)?.let { h.loaded[it.index] = it } }
                    }
                },
                onToggle = { h.chrome.value = !h.chrome.value },
                bookId = bookId,
                onLongPress = { c, pi, txt -> h.scrollPick.value = Triple(c, pi, txt) },
                onAnchor = { link ->
                    val raw = if (link.startsWith("filepos:")) Library.mobiChapterIndexByHref(bookId, link) else null
                    if (raw != null) onGo(raw) else {
                        h.noteAnchor.value = link
                        h.showNotes.value = true
                    }
                },
                panelOpen = h.chrome.value,
                floatingUp = panelUp,
                insetTop = insetTop, insetBottom = insetBottom
            )
        } else {
            PagedReader(
                bookTitle = cleanTitle(Library.book(bookId)?.title ?: h.meta.value.firstOrNull()?.title ?: ""),
                chapter = chapter, pages = pages, page = h.page.value, bookId = bookId,
                edgeNext = edgeNextPage, edgePrev = edgePrevPage,
                settings = settings, bg = bgBmp, battery = batteryPercent(),
                onPage = { h.page.value = it },
                onTurnPastEnd = {
                    if (h.cur.value < h.meta.value.lastIndex) {
                        h.cur.value += 1; h.page.value = 0
                    } else {
                        scope.launch {
                            h.meta.value = Library.fetchChapters(bookId).ifEmpty { h.meta.value }
                            if (h.cur.value < h.meta.value.lastIndex) { h.cur.value += 1; h.page.value = 0 }
                        }
                    }
                },
                onTurnBeforeStart = {
                    if (h.cur.value > 0) {
                        // 换章和落页必须在同一帧里改完：先 cur-=1 再等 LaunchedEffect 补页号，
                        // 中间会露出上一章第 1 页一帧，看着就是闪一下
                        val ci = h.cur.value - 1
                        val prev = h.loaded[ci]
                        if (prev != null) {
                            h.cur.value = ci
                            h.page.value = laidOut(ci, prev).lastIndex.coerceAtLeast(0)
                            h.wantLast.value = false
                            AppLog.i("reader", "跨章往回 ch=$ci 落末页 ${h.page.value + 1}")
                        } else {
                            h.wantLast.value = true; h.cur.value = ci
                        }
                    }
                },
                onToggle = { h.chrome.value = !h.chrome.value },
                panelOpen = h.chrome.value,
                floatingUp = panelUp,
                onPickRange = { sel, txt ->
                    // 长按起选、拖着选一段，抬手才进菜单（阅读界面里可以关）
                    if (Prefs.get("selectText", "true").toBoolean() &&
                        (Prefs.get("lpTag", "true").toBoolean() || Prefs.get("lpWord", "true").toBoolean())
                    ) {
                        if (Prefs.get("hapticSelect", "false").toBoolean()) buzz(12)
                        h.pickSel.value = Pair(sel, txt)
                    }
                },
                onPickTitle = { t ->
                    // 长按章首标题：和大标题一起开动作条，选中态由下面那层淡底画
                    if (Prefs.get("selectText", "true").toBoolean()) {
                        if (Prefs.get("hapticSelect", "false").toBoolean()) buzz(12)
                        h.pickSel.value = null
                        h.titlePick.value = t
                    }
                },
                turnDir = h.turnDir.value,
                clearTick = h.selClear.value,
                insetTop = insetTop, insetBottom = insetBottom,
                modifier = Modifier.fillMaxSize()
            )
        }

        // 这一页有书签：红绶带常驻在页沿上
        if (markedHere) PageBookmarkRibbon(emberOf(settings.theme))

        // 卷轴模式的页眉页脚：滚动没有「页」，页码槽改用章进度，其余槽位与分页一致
        if (settings.pageMode == "scroll" && (settings.headerOn || settings.footerOn) && h.sizePx.value.height > 0) {
            ScrollHeaderFooterCanvas(
                settings = settings,
                chapterTitle = chapter?.title,
                bookName = bookName,
                cur = h.cur.value,
                chapterCount = h.meta.value.size,
                percent = h.percent.value,
                sizePx = h.sizePx.value,
                insetTop = insetTop, insetBottom = insetBottom
            )
        }

        // 划线：长按拖选一段后打标签，画法按「我的 → 标签规则」里的颜色；
        // 只划了半句的就只铺到那几个字上，整行划的还是铺满一行
        if (settings.pageMode != "scroll") {
            HighlightCanvas(
                settings = settings,
                pg = pages.getOrNull(h.page.value),
                bookId = bookId,
                metrics = metrics,
                sizePx = h.sizePx.value
            )
        }
        // 听书选中：正在念的这一段整段压一条连续色带（番茄那种「被划到」），不再逐行切块。
        // 颜色可在朗读设置里换：朱红 / 暖橙 / 青绿 / 跟随主题
        TtsHighlightCanvas(
            settings = settings,
            bookId = bookId,
            page = h.page.value,
            pg = pages.getOrNull(h.page.value),
            metrics = metrics
        )

        // 章还没到 / 正在排版的时候先给个加载态，别让整屏空白；封面章不排正文，也不转圈
        val blankChapter = chapter != null && (chapter.body.isBlank() || chapter.isCoverChapter())
        if ((chapter == null || (pages.isEmpty() && !blankChapter)) && h.loadErr.value.isEmpty()) {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp), strokeWidth = 2.dp,
                    color = ink.copy(alpha = 0.45f)
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    if (chapter == null) "正在载入第 ${h.cur.value + 1} 章…" else "正在排版…",
                    fontSize = 12.sp, color = ink.copy(alpha = 0.55f)
                )
            }
        }
        if (blankChapter && chapter?.isCoverChapter() != true && h.loadErr.value.isEmpty()) {
            Text("这一章没有正文，翻下一页试试", fontSize = 12.sp, color = ink.copy(alpha = 0.55f),
                modifier = Modifier.align(Alignment.Center).padding(24.dp))
        }

        if (h.loadErr.value.isNotEmpty()) {
            Column(
                Modifier.align(Alignment.Center).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(h.loadErr.value, color = emberOf(settings.theme), fontSize = 13.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(14.dp))
                Box(
                    Modifier.background(ink.copy(alpha = 0.07f), RoundedCornerShape(999.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() }, indication = null
                        ) {
                            h.retry.value++
                            AppLog.i("reader", "点重试 ch=${h.cur.value}")
                        }
                        .padding(horizontal = 18.dp, vertical = 8.dp)
                ) {
                    Text("重试", fontSize = 13.sp, color = ink.copy(alpha = 0.85f))
                }
            }
        }

        // 护眼：一层暖色蒙版，压在正文之上、控件之下；强度在「阅读界面 → 护眼强度」里调
        // 夜里不叠暖罩：夜间纸色本来就把亮度压下去了，再盖一层黄会把夜读糊掉
        if (settings.eyeCare && settings.theme != "night") {
            val st = (Prefs.get("eyeStrength", "30").toIntOrNull() ?: 30).coerceIn(0, 100)
            Box(Modifier.fillMaxSize().background(Color(0xFFFFBF73).copy(alpha = st / 100f * 0.42f)))
        }

        // 顶栏：照参考 MenuTitleBar —— 一层横向满宽的菜单面（纸色按不透明度压）
        // 上行：[返回圆钮] 书名（左对齐）……… [搜索圆钮] [书签圆钮]
        // 下行：章节名（小字）……… 页码附加区
        // 目录 / 书签 / 搜索 / 听书这些从底部弹起的面板一开，顶栏和底栏一起退场：
        // 面板本身是卡片色，chrome 是纸色，同屏三层同色就会糊在一起。
        ReaderTopBar(
            modifier = Modifier.align(Alignment.TopCenter),
            h = h, settings = settings, ink = ink, paper = paper,
            bookName = bookName, title = title, markedHere = markedHere,
            curFrac = curFrac, bookId = bookId, chapter = chapter,
            pages = pages, marks = marks, panelUp = panelUp, onBack = onBack
        )

        // 点按钮给出的短提示：一个小气泡，别用弹窗挡正文
        if (h.tip.value.isNotEmpty()) {
            Box(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                    .padding(bottom = 210.dp)
                    .background(ink.copy(alpha = 0.84f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 16.dp, vertical = 9.dp)
            ) {
                Text(h.tip.value, fontSize = 12.sp, color = paper)
            }
        }

        // 底部菜单：照参考 MenuBottomBar —— 不带浮动卡片、不画出圆角与阴影，
        // 整条横向满宽的菜单面（纸色按「菜单不透明度」压），三行堆叠：
        // ① ‹ [本章进度条] ›   ② 五个工具圆钮（图标 + 小字）   ③ 底边留白
        ReaderBottomBar(
            modifier = Modifier.align(Alignment.BottomCenter),
            h = h, settings = settings, ink = ink, paper = paper,
            accent = emberOf(settings.theme), bookId = bookId, listenBook = listenBook,
            chapter = chapter, pages = pages, markedHere = markedHere, ttsOn = ttsOn,
            panelUp = panelUp, onGo = onGo, onOpenSettings = onOpenSettings
        )
        // 滑动条常驻：菜单收起时也留一条细细的本章进度在底边，按住就能拖
        if (Prefs.get("sliderAlways", "false").toBoolean() && !h.chrome.value &&
            settings.pageMode != "scroll" && pages.size > 1
        ) {
            Box(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                    .padding(bottom = 2.dp).fillMaxWidth().padding(horizontal = 26.dp)
            ) {
                Slider(
                    value = h.page.value.toFloat() / (pages.size - 1).coerceAtLeast(1),
                    onValueChange = { v ->
                        val idx = (v * (pages.size - 1)).toInt().coerceIn(0, pages.lastIndex)
                        if (idx != h.page.value) {
                            h.page.value = idx
                            if (Prefs.get("hapticSlider", "true").toBoolean()) buzz(6)
                        }
                    },
                    valueRange = 0f..1f,
                    modifier = Modifier.fillMaxWidth().height(18.dp)
                )
            }
        }

        // 朗读迷你条：展开胶囊 / 3 秒收成贴左半隐圆。浮在左下角，退出阅读页不影响朗读本身
        TtsMiniBar(
            bookId = bookId, theme = settings.theme, ink = ink, paper = paper,
            chromeVisible = h.chrome.value
        )
        // 上/下翻页按钮（设置里可开）：只压在右侧边缘，不挡正文，也不跟菜单一起收起
        if (settings.navButtons && settings.pageMode != "scroll") {
            Column(
                Modifier.align(Alignment.CenterEnd).padding(end = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                RoundIcon(Icons.Outlined.KeyboardArrowUp, ink, paper.copy(alpha = 0.92f)) {
                    if (h.page.value > 0) h.page.value -= 1
                    else if (h.cur.value > 0) { h.wantLast.value = true; h.cur.value -= 1 }
                }
                RoundIcon(Icons.Outlined.KeyboardArrowDown, ink, paper.copy(alpha = 0.92f)) {
                    if (h.page.value < pages.lastIndex) h.page.value += 1
                    else if (h.cur.value < h.meta.value.lastIndex) { h.cur.value += 1; h.page.value = 0 }
                }
            }
        }

        // 目录：点 ☰ 打开章节列表，不再直接退出阅读页
        if (h.showChapters.value) ReaderChaptersPanel(
            meta = h.meta.value, cur = h.cur.value, bookName = bookName, paper = paper, ink = ink,
            accent = emberOf(settings.theme), onJump = onGo, onDismiss = { h.showChapters.value = false }
        )
        // 听书设置：长按底部那枚喇叭进来
        if (h.ttsBoard.value) {
            TtsSettingsSheet(paper = paper, ink = ink, accent = emberOf(settings.theme)) { h.ttsBoard.value = false }
        }
        // 书签列表：底部菜单的「书签 N」点进来
        if (h.showMarks.value) {
            BookmarkDialog(
                bookId = bookId, paper = paper, ink = ink, accent = emberOf(settings.theme),
                onJump = { bm -> jumpTo(bm.chapter, bm.frac) },
                onDismiss = { h.showMarks.value = false; h.markVer.value++ },
                chapters = h.meta.value
            )
        }
        // 书内搜索：顶栏那枚放大镜点进来
        if (h.showSearch.value) {
            SearchDialog(
                bookId = bookId, paper = paper, ink = ink, accent = emberOf(settings.theme),
                onJump = { h -> jumpTo(h.chapter, h.frac) },
                initial = h.searchInit.value ?: "",
                onDismiss = { h.showSearch.value = false; h.searchInit.value = null }
            )
        }
        // 长按起选、拖出一段之后用这张卡：复制 / 分享 / 浏览器 / 朗读 / 书签 / 笔记 / 更多
        h.pickSel.value?.let { ps ->
            ReaderPickCard(
                h = h, settings = settings, ink = ink, paper = paper,
                accent = emberOf(settings.theme), bookId = bookId, chapter = chapter,
                pages = pages, marks = marks, curFrac = curFrac,
                insetTop = insetTop, insetBottom = insetBottom, sel = ps.first, txt = ps.second
            )
        }
        // 长按章首那个大标题：标题不在正文行里，这里单开一张同样的动作条，
        // 贴标题带下方，整段标题用同一层淡底罩住（和选正文一个观感）
        h.titlePick.value?.let { t ->
            ReaderTitlePickCard(
                h = h, settings = settings, ink = ink, paper = paper,
                accent = emberOf(settings.theme), bookId = bookId, chapter = chapter,
                pages = pages, marks = marks, curFrac = curFrac,
                insetTop = insetTop, insetBottom = insetBottom, t = t
            )
        }
        // 卷轴模式长按一段：动作条与翻页模式一致，标签按「章号 + 段序号」存
        h.scrollPick.value?.let { sp ->
            ReaderScrollPickDialog(
                h = h, settings = settings, ink = ink, paper = paper,
                accent = emberOf(settings.theme), bookId = bookId, listenBook = listenBook,
                chapter = chapter, pages = pages, marks = marks, sp = sp
            )
        }
        // 当页释义卡：本地词库命中后展示；未命中走在线兜底，不挂这张卡
        h.dictCard.value?.let { entry ->
            DictCardDialog(
                paper = paper, ink = ink, accent = emberOf(settings.theme),
                word = entry.first, mean = entry.second.orEmpty(),
                onOnline = { lookupWord(it) },
                onDismiss = { h.dictCard.value = null }
            )
        }
        // 长选（>4 字）手动查词：不自动翻译整段，输入框让用户自己输要查的词
        h.manualDict.value?.let { pre ->
            ManualDictDialog(
                paper = paper, ink = ink, accent = emberOf(settings.theme),
                initial = pre,
                onLookup = { q -> h.manualDict.value = null; h.runLookup(q) },
                onDismiss = { h.manualDict.value = null }
            )
        }
        // 超链接面板：这一页里出现的网址，点一条就交给系统浏览器
        if (h.showLinks.value) ReaderLinksDialog(
            links = pageLinks, paper = paper, ink = ink, accent = emberOf(settings.theme),
            onDismiss = { h.showLinks.value = false }
        )
        // 段评面板：本章批注分组楼层（解析层已进 chapter.rich.notes）
        if (h.showNotes.value) ReaderNotesPanel(
            bookId = bookId,
            notes = chapter?.rich?.notes.orEmpty(),
            paper = paper, ink = ink, accent = emberOf(settings.theme),
            activeNoteId = h.noteAnchor.value,
            onDismiss = { h.showNotes.value = false }
        )
        }
        // 一镜到底承接层：进入/退出动画期间盖在正文之上的全屏封面，随位形缩放到书架格位；落定后隐藏
        ReaderCoverLayer(bookId, bookName)
    }
}

/**
 * 阅读页一镜到底承接层：与书架格位封面共用 key `cover:<bookId>`。
 * 进入(PreEnter)/退出(PostExit)阶段全屏封面可见，位形由 sharedBounds 在书架小盒 ↔ 全屏之间插值；
 * 静止(Visible)时 alpha=0，不遮挡正文。进入方向封面走到约三成后交叉淡出，阅读层渐显，
 * 不再让封面图一路放大到底；退出方向封面保持可见缩回格位。
 */
@Composable
private fun ReaderCoverLayer(bookId: String, title: String) {
    val anim = LocalAppAnimatedScope.current
    val target = anim?.transition?.targetState
    val entering = target == EnterExitState.PreEnter
    val show = target == EnterExitState.PreEnter || target == EnterExitState.PostExit
    val bmp = Covers.bitmap(bookId)
    val progress = remember(bookId) { Animatable(0f) }
    LaunchedEffect(entering, show) {
        if (entering && show) {
            progress.animateTo(1f, tween(500, easing = FastOutSlowInEasing))
        } else {
            progress.snapTo(if (entering) 0f else 1f)
        }
    }
    // 进入方向封面交叉淡出的进度（0=全显，1=全隐）；退出方向保持全显
    val dissolve = if (entering) coverFade(progress.value) else 0f
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = if (show) 1f - dissolve else 0f }
            .sharedBookCover(bookId)
    ) {
        if (bmp == null) {
            Box(Modifier.fillMaxSize().background(Jin.paper), contentAlignment = Alignment.Center) {
                Text(
                    cleanTitle(title), fontSize = 26.sp, color = Jin.inkSoft, maxLines = 2,
                    textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            Image(
                bitmap = bmp, contentDescription = cleanTitle(title),
                contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/** Lumi 式封面交叉淡出：0.30 阶段、0.16 交叉窗；progress 0→1 */
private fun coverFade(progress: Float): Float {
    val halfWindow = 0.16f / 2f
    return ((progress - (0.30f - halfWindow)) / 0.16f).coerceIn(0f, 1f)
}

/** 朗读迷你条：可跟随手指拖动，松开按屏幕中线 50% 吸附左/右；3 秒无操作收成半隐圆；状态自持 */
@Composable
private fun TtsMiniBar(
    bookId: String,
    theme: String,
    ink: Color,
    paper: Color,
    chromeVisible: Boolean
) {
    if (!(Read.on && Read.bookId == bookId)) return
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    var expanded by remember { mutableStateOf(true) }
    var autoJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    fun armAutoCollapse() {
        autoJob?.cancel()
        autoJob = scope.launch { delay(3000); expanded = false }
    }
    LaunchedEffect(Unit) { armAutoCollapse() }

    val accent = emberOf(theme)
    val rot = rememberInfiniteTransition(label = "ttsMiniRot")
    val rotation by rot.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(6000), RepeatMode.Restart),
        label = "ttsMiniRot"
    )

    val marginPx = with(density) { 12.dp.toPx() }
    val bottomPadPx = with(density) { (if (chromeVisible) 224.dp else 24.dp).toPx() }

    var parentW by remember { mutableStateOf(0) }
    var parentH by remember { mutableStateOf(0) }
    var barW by remember { mutableStateOf(0) }
    var barH by remember { mutableStateOf(0) }
    var posX by remember { mutableStateOf(0f) }
    var posY by remember { mutableStateOf(0f) }
    var positioned by remember { mutableStateOf(false) }

    // 首次拿到尺寸后贴左、贴底归位
    LaunchedEffect(parentW, parentH, barH) {
        if (parentW > 0 && barH > 0 && !positioned) {
            posX = marginPx
            posY = (parentH - barH - bottomPadPx).coerceAtLeast(0f)
            positioned = true
        }
    }
    // chrome 呼出避让：沉到底部底线以下就拉回避让线之上
    LaunchedEffect(parentH, barH, bottomPadPx) {
        if (positioned) {
            val floor = (parentH - barH - bottomPadPx).coerceAtLeast(0f)
            if (posY > floor) posY = floor
        }
    }

    val clampX = { x: Float -> x.coerceIn(0f, (parentW - barW).toFloat().coerceAtLeast(0f)) }
    val clampY = { y: Float -> y.coerceIn(0f, (parentH - barH).toFloat().coerceAtLeast(0f)) }

    // 展开/收起切换或父宽变化后，宽度跟着变，把横向位置约束回新范围，避免溢出/缩边
    LaunchedEffect(parentW, barW) { posX = clampX(posX) }

    Box(Modifier.fillMaxSize().onSizeChanged { parentW = it.width; parentH = it.height }) {
        Row(
            modifier = Modifier
                .onSizeChanged { barW = it.width; barH = it.height }
                .offset { IntOffset(posX.roundToInt(), posY.roundToInt()) }
                .pointerInput(parentW, parentH, barW, barH) {
                    detectDragGestures(
                        onDrag = { change, delta ->
                            change.consume()
                            posX = clampX(posX + delta.x)
                            posY = clampY(posY + delta.y)
                        },
                        onDragEnd = {
                            val center = posX + barW / 2f
                            val tx = if (center < parentW / 2f) marginPx
                                else (parentW - barW - marginPx).toFloat().coerceAtLeast(0f)
                            // 垂直松手不悬在正文中间：贴回底部避让线（水平吸附左/右缘，垂直贴底）
                            val ty = (parentH - barH - bottomPadPx).toFloat().coerceAtLeast(0f)
                            scope.launch {
                                val ax = Animatable(posX)
                                ax.animateTo(tx, tween(180)) { posX = value }
                            }
                            scope.launch {
                                val ay = Animatable(posY)
                                ay.animateTo(ty, tween(180)) { posY = value }
                            }
                        }
                    )
                }
                .pointerInput(expanded) {
                    detectTapGestures {
                        if (expanded) {
                            AppLog.i("tts", "迷你条点开全屏听书"); ListenUi.open = true
                        } else {
                            expanded = true; armAutoCollapse()
                        }
                    }
                }
                .graphicsLayer { if (!expanded) alpha = 0.55f }
                .background(paper.copy(alpha = 0.97f), RoundedCornerShape(999.dp))
                .border(1.dp, ink.copy(alpha = 0.10f), RoundedCornerShape(999.dp))
                .padding(horizontal = if (expanded) 8.dp else 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MiniTtsCover(
                bookId = bookId, accent = accent,
                size = if (expanded) 36.dp else 44.dp,
                rotation = if (expanded) null else rotation
            )
            if (expanded) {
                Spacer(Modifier.width(6.dp))
                // 暂停 / 继续：带本章进度环
                Box(
                    Modifier.size(34.dp).clip(CircleShape)
                        .drawBehind {
                            val stroke = 2.dp.toPx()
                            val inset = stroke / 2f + 3.dp.toPx()
                            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                            val topLeft = Offset(inset, inset)
                            drawArc(ink.copy(alpha = 0.14f), 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
                            drawArc(
                                accent, -90f, 360f * Read.percent.coerceIn(0f, 1f), false,
                                topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round)
                            )
                        }
                        .clickable { Read.toggle(); armAutoCollapse() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (Read.playing) Icons.Outlined.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (Read.playing) "暂停" else "继续",
                        tint = ink.copy(alpha = 0.8f), modifier = Modifier.size(17.dp)
                    )
                }
                Spacer(Modifier.width(6.dp))
                MiniTtsIconButton(Icons.Outlined.Close, ink) {
                    AppLog.i("tts", "迷你条点结束 → 停止朗读"); Read.stop()
                }
                Spacer(Modifier.width(6.dp))
                MiniTtsIconButton(Icons.Outlined.OpenInFull, ink) {
                    AppLog.i("tts", "迷你条点展开 → 全屏听书"); ListenUi.open = true
                }
            }
        }
    }
}

/** 迷你条封面：展开态静止方形圆，收起态整圆慢速旋转；无封面画「听」字 */
@Composable
private fun MiniTtsCover(bookId: String, accent: Color, size: androidx.compose.ui.unit.Dp, rotation: Float?) {
    val bmp = Covers.bitmap(bookId)
    Box(
        Modifier.size(size).clip(CircleShape).background(accent.copy(alpha = 0.16f))
            .graphicsLayer { if (rotation != null) rotationZ = rotation },
        contentAlignment = Alignment.Center
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp, contentDescription = null,
                modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop
            )
        } else {
            Text("听", fontSize = 13.sp, color = accent)
        }
    }
}

/** 迷你条圆形小按钮：与暂停/继续钮同风格，无浅底色块，图标同 17dp */
@Composable
private fun MiniTtsIconButton(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, onClick: () -> Unit) {
    Box(
        Modifier.size(34.dp).clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint.copy(alpha = 0.8f), modifier = Modifier.size(17.dp))
    }
}

/** 阅读页顶栏：返回/书名/搜索/书签 + 章节名页码，状态自含，不占 ReaderScreen 主闭包槽位 */
@Composable
private fun ReaderTopBar(
    modifier: Modifier,
    h: ReaderHolder,
    settings: ReaderSettings,
    ink: Color,
    paper: Color,
    bookName: String,
    title: String,
    markedHere: Boolean,
    curFrac: Float,
    bookId: String,
    chapter: RChap?,
    pages: List<RPage>,
    marks: List<BookMark>,
    panelUp: Boolean,
    onBack: () -> Unit
) {
    AnimatedVisibility(
        visible = h.chrome.value && !ReaderPanel.open && !panelUp,
        enter = fadeIn(), exit = fadeOut(), modifier = modifier
    ) {
        val barAlpha = (Prefs.get("menuAlpha", "100").toIntOrNull() ?: 100)
            .coerceIn(45, 100) / 100f
        val density = LocalDensity.current
        val sbTop = remember { with(density) { statusBarHeightPx().toDp() } }
        var purifyOn by remember { mutableStateOf(Regu.purifyEnabled()) }
        var moreOpen by remember { mutableStateOf(false) }
        val accent = emberOf(settings.theme)
        Column(
            Modifier.fillMaxWidth()
                .background(paper.copy(alpha = barAlpha))
                .padding(top = sbTop)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MenuIconBtn(Icons.Default.ArrowBack, ink) { onBack() }
                Text(
                    bookName.ifEmpty { title },
                    fontSize = 16.sp, color = ink, maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = 6.dp)
                )
                MenuIconBtn(Icons.Outlined.Search, ink) {
                    AppLog.i("search", "打开书内搜索")
                    h.showSearch.value = true
                }
                MenuIconBtn(
                    if (markedHere) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                    ink, active = markedHere
                ) {
                    val snippet = pages.getOrNull(h.page.value)?.let { pageText(it) }?.lineSequence()
                        ?.firstOrNull { it.isNotBlank() }?.trim()?.take(28).orEmpty()
                    if (markedHere) {
                        marks.firstOrNull { it.chapter == h.cur.value && abs(it.frac - curFrac) < 0.03f }
                            ?.let { Marks.remove(bookId, it.chapter, it.frac) }
                        AppLog.i("mark", "取消书签 ch=${h.cur.value}")
                    } else {
                        Marks.add(
                            BookMark(
                                book = bookId, chapter = h.cur.value, frac = curFrac,
                                title = chapter?.title ?: "", snippet = snippet
                            )
                        )
                        AppLog.i("mark", "加书签 ch=${h.cur.value} frac=${(curFrac * 100).toInt()}%")
                    }
                    h.markVer.value++
                }
                Box {
                    MenuIconBtn(Icons.Outlined.MoreVert, ink, active = purifyOn) { moreOpen = true }
                    DropdownMenu(expanded = moreOpen, onDismissRequest = { moreOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("替换净化", fontSize = 14.sp, color = ink) },
                            trailingIcon = {
                                if (purifyOn) Icon(Icons.Default.Check, contentDescription = null, tint = accent)
                            },
                            onClick = {
                                purifyOn = !purifyOn
                                Regu.setPurifyEnabled(purifyOn)
                                AppLog.i("rule", "阅读页净化总开关 ${if (purifyOn) "开启" else "关闭"}")
                                moreOpen = false
                            }
                        )
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    title, fontSize = 11.sp, color = ink.copy(alpha = 0.6f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (Prefs.get("topExtra", "true").toBoolean()) {
                    Text(
                        if (settings.pageMode == "scroll") "${h.cur.value + 1}/${h.meta.value.size.coerceAtLeast(1)}"
                        else "${h.page.value + 1}/${pages.size.coerceAtLeast(1)}",
                        fontSize = 11.sp, color = ink.copy(alpha = 0.5f),
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(ink.copy(alpha = 0.10f)))
        }
    }
}

/** 阅读页底栏：亮度条 · 章节进度 · 目录/听书/设置/日夜/书签，亮度状态自含 */
@Composable
private fun ReaderBottomBar(
    modifier: Modifier,
    h: ReaderHolder,
    settings: ReaderSettings,
    ink: Color,
    paper: Color,
    accent: Color,
    bookId: String,
    listenBook: String,
    chapter: RChap?,
    pages: List<RPage>,
    markedHere: Boolean,
    ttsOn: Boolean,
    panelUp: Boolean,
    onGo: (Int) -> Unit,
    onOpenSettings: () -> Unit
) {
    AnimatedVisibility(
        visible = h.chrome.value && !ReaderPanel.open && !panelUp,
        enter = fadeIn(), exit = fadeOut(), modifier = modifier
    ) {
        val barAlpha = (Prefs.get("menuAlpha", "100").toIntOrNull() ?: 100)
            .coerceIn(45, 100) / 100f
        val menuIcons = Prefs.get("menuIcons", "true").toBoolean()
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding()
                .background(paper.copy(alpha = barAlpha))
        ) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(ink.copy(alpha = 0.10f)))
            if (Prefs.get("brightnessBar", "false").toBoolean()) {
                var autoBright by remember { mutableStateOf(Prefs.get("brightnessAuto", "true").toBoolean()) }
                var bright by remember {
                    mutableStateOf((Prefs.get("readBrightness", "60").toIntOrNull() ?: 60).coerceIn(1, 100))
                }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Slider(
                        value = if (autoBright) 100f else bright.toFloat(),
                        onValueChange = { v ->
                            if (!autoBright) {
                                bright = v.toInt().coerceIn(1, 100)
                                Prefs.put("readBrightness", bright.toString())
                                setBrightness(bright)
                            }
                        },
                        valueRange = 1f..100f,
                        enabled = !autoBright,
                        modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
                    )
                    Text(
                        if (autoBright) "自动" else "$bright%",
                        fontSize = 11.sp, color = ink.copy(alpha = 0.55f),
                        modifier = Modifier.width(38.dp)
                    )
                    MenuIconBtn(Icons.Filled.BrightnessAuto, ink, active = autoBright) {
                        autoBright = !autoBright
                        Prefs.put("brightnessAuto", autoBright.toString())
                        if (autoBright) setBrightness(-1)
                        else {
                            Prefs.put("readBrightness", bright.toString())
                            setBrightness(bright)
                        }
                        AppLog.i("reader", "阅读亮度 → ${if (autoBright) "自动" else "$bright%"}")
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MenuIconBtn(Icons.Outlined.ChevronLeft, ink) { if (h.cur.value > 0) onGo(h.cur.value - 1) }
                Box(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                    if (settings.pageMode == "scroll") {
                        Text(
                            "第 ${h.cur.value + 1}/${h.meta.value.size.coerceAtLeast(1)} 章",
                            fontSize = 12.sp, color = ink.copy(alpha = 0.55f),
                            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Slider(
                            value = if (pages.isEmpty()) 0f else h.page.value.toFloat() / (pages.size - 1).coerceAtLeast(1),
                            onValueChange = { v ->
                                if (pages.size > 1) {
                                    val idx = (v * (pages.size - 1)).toInt().coerceIn(0, pages.lastIndex)
                                    if (idx != h.page.value) {
                                        h.page.value = idx
                                        if (Prefs.get("hapticSlider", "true").toBoolean()) buzz(6)
                                    }
                                }
                            },
                            valueRange = 0f..1f,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                MenuIconBtn(Icons.Outlined.ChevronRight, ink) {
                    if (h.cur.value < h.meta.value.size - 1) onGo(h.cur.value + 1)
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ToolBtn(Icons.Outlined.Menu, "目录", ink, accent, menuIcons) {
                    h.showChapters.value = true
                }
                if (chapter?.rich?.notes?.isNotEmpty() == true) {
                    ToolBtn(Icons.Outlined.Comment, "段评", ink, accent, menuIcons, true) {
                        h.noteAnchor.value = null
                        h.showNotes.value = true
                    }
                }
                ToolBtn(Icons.Outlined.VolumeUp, "听书", ink, accent, menuIcons, ttsOn,
                    onLongClick = { h.ttsBoard.value = true }) {
                    if (!Read.on || Read.bookId != bookId) {
                        val ok = Read.start(
                            bookId, listenBook, h.cur.value,
                            chapter?.title ?: h.meta.value.getOrNull(h.cur.value)?.title ?: "",
                            pages, h.page.value
                        )
                        if (ok) AppLog.i("tts", "开始听书 ch=${h.cur.value} p=${h.page.value + 1}")
                        else {
                            h.tip.value = Read.note.ifBlank { "这端没有系统朗读，听书请在安卓手机上用" }
                            h.tipTick.value++
                        }
                    } else if (Read.playing) Read.pause() else Read.resume()
                }
                ToolBtn(Icons.Outlined.Settings, "设置", ink, accent, menuIcons) {
                    onOpenSettings()
                }
                ToolBtn(
                    if (markedHere) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                    "书签", ink, accent, menuIcons
                ) { h.showMarks.value = true }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

/** 正文长按选中动作卡：复制/分享/浏览器/朗读/书签/笔记，选中态与笔记状态自含 */
@Composable
private fun ReaderPickCard(
    h: ReaderHolder,
    settings: ReaderSettings,
    ink: Color,
    paper: Color,
    accent: Color,
    bookId: String,
    chapter: RChap?,
    pages: List<RPage>,
    marks: List<BookMark>,
    curFrac: Float,
    insetTop: Float,
    insetBottom: Float,
    sel: TxtSel,
    txt: String
) {
    val density = LocalDensity.current
    val pg = pages.getOrNull(sel.page)
    val (sTk, eTk) = sel.ordered()
    val ln = txt
    val chapLine = if (pg != null) pg.startLine + sTk.line else 0
    val clip = androidx.compose.ui.platform.LocalClipboardManager.current
    val cardY = run {
        val pg2 = pg
        if (pg2 == null || h.sizePx.value.height < 10) return@run 0f
        val lm = pageMetrics(settings, h.sizePx.value, density, insetTop, insetBottom)
        val top = lm.textTop + pg2.titleBlock + pg2.offs.getOrElse(sTk.line) { sTk.line * lm.lineH }
        val bottom = lm.textTop + pg2.titleBlock + pg2.offs.getOrElse(eTk.line) { eTk.line * lm.lineH } + lm.lineH
        val cardH = with(density) { 84.dp.toPx() }
        val gap = with(density) { 10.dp.toPx() }
        if (bottom + cardH < h.sizePx.value.height) bottom + gap
        else (top - cardH - gap).coerceAtLeast(gap)
    }
    var noteOpen by remember(ln) { mutableStateOf(false) }
    var purifyOpen by remember(ln) { mutableStateOf(false) }
    val markedNow = marks.any { it.chapter == h.cur.value && abs(it.frac - curFrac) < 0.03f }
    androidx.compose.foundation.layout.Box(
        Modifier.fillMaxSize().clickable(
            interactionSource = remember { MutableInteractionSource() }, indication = null
        ) { h.pickSel.value = null; h.selClear.value++ }
    ) {
        androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
            androidx.compose.foundation.layout.Box(
                Modifier.fillMaxSize().offset {
                    androidx.compose.ui.unit.IntOffset(0, cardY.toInt())
                }
            ) {
                Surface(
                    color = paper, shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 16.dp)
                        .border(1.dp, ink.copy(alpha = 0.10f), RoundedCornerShape(20.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() }, indication = null
                        ) {}
                ) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp)) {
                        PickRow(
                            ink = ink, accent = accent, text = ln, marked = markedNow,
                            onCopy = {
                                clip.setText(AnnotatedString(ln.trim()))
                                AppLog.i("mark", "复制：${ln.take(12)}…")
                            },
                            onShare = {
                                shareText(ln.trim())
                                AppLog.i("mark", "分享：${ln.take(12)}…")
                                h.pickSel.value = null; h.selClear.value++
                            },
                            onBrowse = {
                                openSearch(ln.trim())
                                AppLog.i("mark", "浏览器搜：${ln.take(12)}…")
                                h.pickSel.value = null; h.selClear.value++
                            },
                            onSpeak = {
                                if (!Read.speakOnce(ln)) {
                                    h.tip.value = Read.note.ifBlank { "这端没有系统朗读" }; h.tipTick.value++
                                }
                                h.pickSel.value = null
                                h.selClear.value++
                            },
                            onMark = {
                                if (markedNow) {
                                    marks.firstOrNull { it.chapter == h.cur.value && abs(it.frac - curFrac) < 0.03f }
                                        ?.let { Marks.remove(bookId, it.chapter, it.frac) }
                                    AppLog.i("mark", "长按取消书签 ch=${h.cur.value}")
                                } else {
                                    val snip = pages.getOrNull(h.page.value)?.let { pageText(it) }?.lineSequence()
                                        ?.firstOrNull { it.isNotBlank() }?.trim()?.take(28).orEmpty()
                                    Marks.add(
                                        BookMark(
                                            book = bookId, chapter = h.cur.value, frac = curFrac,
                                            title = chapter?.title ?: "", snippet = snip
                                        )
                                    )
                                    AppLog.i("mark", "长按加书签 ch=${h.cur.value}")
                                }
                                h.markVer.value++
                                h.pickSel.value = null; h.selClear.value++
                            },
                            onNote = { noteOpen = true },
                            onDict = {
                                val w = ln.trim()
                                if (w.isNotEmpty()) h.lookupOrAsk(w)
                            },
                            onPurify = { purifyOpen = true }
                        )
                        if (noteOpen) {
                            NoteEditDialog(
                                paper = paper, ink = ink, accent = accent,
                                bookId = bookId, chapter = h.cur.value, line = chapLine, snippet = ln,
                                onSaved = { AppLog.i("note", "存笔记 ch=${h.cur.value}"); noteOpen = false },
                                onDismiss = { noteOpen = false }
                            )
                        }
                        if (purifyOpen) {
                            ReplacePickDialog(
                                paper = paper, ink = ink, accent = accent,
                                initFind = ln.trim(),
                                onCancel = { purifyOpen = false },
                                onOk = { find, repl ->
                                    Regu.addLiteralRule(find, repl, bookId)
                                    h.tip.value = "已净化「${find.take(20)}」"; h.tipTick.value++
                                    AppLog.i("rule", "阅读页落字面量净化规则：$find → ${repl.ifBlank { "（删除）" }}")
                                    purifyOpen = false
                                    h.pickSel.value = null; h.selClear.value++
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 标题长按选中动作卡：与正文同一观感，单开一张贴标题带下方 */
@Composable
private fun ReaderTitlePickCard(
    h: ReaderHolder,
    settings: ReaderSettings,
    ink: Color,
    paper: Color,
    accent: Color,
    bookId: String,
    chapter: RChap?,
    pages: List<RPage>,
    marks: List<BookMark>,
    curFrac: Float,
    insetTop: Float,
    insetBottom: Float,
    t: String
) {
    val density = LocalDensity.current
    val clipT = androidx.compose.ui.platform.LocalClipboardManager.current
    var noteOpenT by remember(t) { mutableStateOf(false) }
    val markedNow = marks.any { it.chapter == h.cur.value && abs(it.frac - curFrac) < 0.03f }
    val ready = h.sizePx.value.height > 10
    val lmT = pageMetrics(settings, h.sizePx.value, density, insetTop, insetBottom)
    val bandH = pages.getOrNull(h.page.value)?.titleBlock ?: 0f
    Box(
        Modifier.fillMaxSize().clickable(
            interactionSource = remember { MutableInteractionSource() }, indication = null
        ) { h.titlePick.value = null }
    ) {
        if (ready && bandH > 0f) {
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val night = settings.theme == "night"
                val fill = if (night) Color(0x664E86C6) else Color(0x4D2F6FA8)
                drawRect(
                    fill,
                    topLeft = Offset(lmT.left, lmT.textTop + 2f),
                    size = Size(lmT.textW.toFloat(), (bandH - 8f).coerceAtLeast(4f))
                )
            }
        }
        androidx.compose.foundation.layout.Box(
            Modifier.fillMaxSize().offset {
                androidx.compose.ui.unit.IntOffset(
                    0, (lmT.textTop + bandH + with(density) { 10.dp.toPx() }).toInt()
                )
            }
        ) {
            Surface(
                color = paper, shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 16.dp)
                    .border(1.dp, ink.copy(alpha = 0.10f), RoundedCornerShape(20.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() }, indication = null
                    ) {}
            ) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp)) {
                    PickRow(
                        ink = ink, accent = accent, text = t, marked = markedNow,
                        onCopy = {
                            clipT.setText(AnnotatedString(t.trim()))
                            AppLog.i("mark", "标题复制：${t.take(12)}…")
                        },
                        onShare = {
                            shareText(t.trim())
                            h.titlePick.value = null
                        },
                        onBrowse = {
                            openSearch(t.trim())
                            h.titlePick.value = null
                        },
                        onSpeak = {
                            if (!Read.speakOnce(t)) {
                                h.tip.value = Read.note.ifBlank { "这端没有系统朗读" }; h.tipTick.value++
                            }
                            h.titlePick.value = null
                        },
                        onMark = {
                            if (markedNow) {
                                marks.firstOrNull { it.chapter == h.cur.value && abs(it.frac - curFrac) < 0.03f }
                                    ?.let { Marks.remove(bookId, it.chapter, it.frac) }
                                AppLog.i("mark", "标题取消书签 ch=${h.cur.value}")
                            } else {
                                Marks.add(
                                    BookMark(
                                        book = bookId, chapter = h.cur.value, frac = curFrac,
                                        title = chapter?.title ?: "", snippet = t.take(28)
                                    )
                                )
                                AppLog.i("mark", "标题加书签 ch=${h.cur.value}")
                            }
                            h.markVer.value++
                            h.titlePick.value = null
                        },
                        onNote = { noteOpenT = true },
                        onDict = {
                            val w = t.trim()
                            if (w.isNotEmpty()) h.lookupOrAsk(w)
                        }
                    )
                    if (noteOpenT) {
                        NoteEditDialog(
                            paper = paper, ink = ink, accent = accent,
                            bookId = bookId, chapter = h.cur.value, line = 0, snippet = t,
                            onSaved = { AppLog.i("note", "标题存笔记 ch=${h.cur.value}"); noteOpenT = false },
                            onDismiss = { noteOpenT = false }
                        )
                    }
                }
            }
        }
    }
}

/** 卷轴模式长按段落动作对话框：与翻页模式一致，段序号参与书签定位 */
@Composable
private fun ReaderScrollPickDialog(
    h: ReaderHolder,
    settings: ReaderSettings,
    ink: Color,
    paper: Color,
    accent: Color,
    bookId: String,
    listenBook: String,
    chapter: RChap?,
    pages: List<RPage>,
    marks: List<BookMark>,
    sp: Triple<Int, Int, String>
) {
    val (pCh, pi, paraTxt) = sp
    val paraCount = remember(pCh, chapter, settings.hant, settings.indent) {
        val b = if (settings.hant) Hant.toTrad(chapter?.body.orEmpty()) else chapter?.body.orEmpty()
        paragraphsOf(b, settings.indent).size.coerceAtLeast(1)
    }
    val frac = ((pi + 0.5f) / paraCount).coerceIn(0f, 1f)
    val clip = androidx.compose.ui.platform.LocalClipboardManager.current
    var copied by remember(paraTxt) { mutableStateOf(false) }
    var noteOpen by remember(paraTxt) { mutableStateOf(false) }
    var purifyOpen by remember(paraTxt) { mutableStateOf(false) }
    val markedNow = marks.any { it.chapter == pCh && abs(it.frac - frac) < 0.03f }
    androidx.compose.ui.window.Dialog(
        onDismissRequest = { h.scrollPick.value = null },
        properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = true)
    ) {
        DialogNoDim()
        Surface(color = paper, shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp)) {
                Row(Modifier.fillMaxWidth()) {
                    @Composable fun act(
                        icon: androidx.compose.ui.graphics.vector.ImageVector,
                        label: String,
                        tint: Color = ink.copy(alpha = 0.8f),
                        onTap: () -> Unit
                    ) {
                        Column(
                            Modifier.weight(1f).clickable(
                                interactionSource = remember { MutableInteractionSource() }, indication = null
                            ) { onTap() }.padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.height(4.dp))
                            Text(label, fontSize = 10.sp, color = ink.copy(alpha = 0.7f))
                        }
                    }
                    act(Icons.Outlined.MenuBook, "字典") {
                        val w = paraTxt.trim()
                        if (w.isNotEmpty()) h.lookupOrAsk(w)
                    }
                    act(Icons.Outlined.FindReplace, "净化") { purifyOpen = true }
                    act(Icons.Outlined.ContentCopy, if (copied) "已复制" else "复制") {
                        clip.setText(AnnotatedString(paraTxt.trim()))
                        copied = true
                        AppLog.i("mark", "卷轴复制：${paraTxt.take(12)}…")
                    }
                    act(Icons.Outlined.Share, "分享") {
                        shareText(paraTxt.trim())
                        AppLog.i("mark", "卷轴分享：${paraTxt.take(12)}…")
                        h.scrollPick.value = null
                    }
                    act(Icons.Outlined.Public, "浏览器") {
                        openSearch(paraTxt.trim())
                        AppLog.i("mark", "卷轴浏览器搜：${paraTxt.take(12)}…")
                        h.scrollPick.value = null
                    }
                    act(Icons.Outlined.VolumeUp, "朗读") {
                        if (!Read.on || Read.bookId != bookId) {
                            val ok = Read.start(
                                bookId, listenBook, pCh,
                                h.loaded[pCh]?.title ?: h.meta.value.getOrNull(pCh)?.title ?: "",
                                pages, h.page.value
                            )
                            if (ok) AppLog.i("tts", "卷轴长按起播 ch=$pCh") else {
                                h.tip.value = Read.note.ifBlank { "这端没有系统朗读" }; h.tipTick.value++
                            }
                        } else if (Read.playing) Read.pause() else Read.resume()
                        h.scrollPick.value = null
                    }
                    act(
                        if (markedNow) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                        "书签",
                        tint = if (markedNow) accent else ink.copy(alpha = 0.8f)
                    ) {
                        if (markedNow) {
                            marks.firstOrNull { it.chapter == pCh && abs(it.frac - frac) < 0.03f }
                                ?.let { Marks.remove(bookId, it.chapter, it.frac) }
                            AppLog.i("mark", "卷轴取消书签 ch=$pCh")
                        } else {
                            Marks.add(
                                BookMark(
                                    book = bookId, chapter = pCh, frac = frac,
                                    title = h.loaded[pCh]?.title ?: h.meta.value.getOrNull(pCh)?.title ?: "",
                                    snippet = paraTxt.trim().take(28)
                                )
                            )
                            AppLog.i("mark", "卷轴加书签 ch=$pCh")
                        }
                        h.markVer.value++
                        h.scrollPick.value = null
                    }
                    act(Icons.Outlined.Edit, "笔记") { noteOpen = true }
                }
                if (noteOpen) {
                    NoteEditDialog(
                        paper = paper, ink = ink, accent = accent,
                        bookId = bookId, chapter = pCh, line = pi, snippet = paraTxt,
                        onSaved = { AppLog.i("note", "卷轴存笔记 ch=$pCh"); noteOpen = false },
                        onDismiss = { noteOpen = false }
                    )
                }
                if (purifyOpen) {
                    ReplacePickDialog(
                        paper = paper, ink = ink, accent = accent,
                        initFind = paraTxt.trim(),
                        onCancel = { purifyOpen = false },
                        onOk = { find, repl ->
                            Regu.addLiteralRule(find, repl, bookId)
                            h.tip.value = "已净化「${find.take(20)}」"; h.tipTick.value++
                            AppLog.i("rule", "卷轴落字面量净化规则：$find → ${repl.ifBlank { "（删除）" }}")
                            purifyOpen = false
                            h.scrollPick.value = null
                        }
                    )
                }
            }
        }
    }
}

/** 阅读页目录面板：抽成独立组件，避免 ReaderScreen 主闭包堆积状态与局部槽位 */
@Composable
private fun ReaderChaptersPanel(
    meta: List<ChapterInfo>,
    cur: Int,
    bookName: String,
    paper: Color,
    ink: Color,
    accent: Color,
    onJump: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var cnq by remember { mutableStateOf("") }
    var cnDesc by remember { mutableStateOf(false) }
    // 卷折叠态：key=「vol$条目序号」，true=收起；仅正序、非搜索时生效
    val collapsed = remember { mutableStateMapOf<String, Boolean>() }
    val hits = remember(cnq, meta.size) {
        val q = cnq.trim()
        if (q.isEmpty()) meta.indices.toList()
        else meta.withIndex().filter { it.value.title.contains(q, ignoreCase = true) }.map { it.index }
    }
    // 搜索/倒序不做折叠，避免卷内章节被收掉找不到
    val applyFold = cnq.isEmpty() && !cnDesc
    val shown = if (cnDesc) hits.reversed() else hits
    val visible = remember(shown, collapsed, applyFold) {
        if (!applyFold) shown
        else {
            var vol: String? = null
            shown.filter { i ->
                val m = meta[i]
                if (m.isVolume) { vol = "vol$i"; true }
                else if (vol != null && collapsed[vol] == true) false
                else true
            }
        }
    }
    Box(
        Modifier.fillMaxSize().imePadding(),
        contentAlignment = Alignment.BottomCenter
    ) {
        Box(
            Modifier.matchParentSize().clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                AppLog.i("catalog", "点空白关目录")
                onDismiss()
            }
        )
        BoxWithConstraints(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 10.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            val listMax = (maxHeight - 210.dp).coerceIn(96.dp, 440.dp)
            SheetShell(surface = paper) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (bookName.isNotEmpty()) bookName else "目录",
                            fontFamily = FontFamily.Serif, fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold, color = ink
                        )
                        Text("共 ${meta.size} 章", fontSize = 11.sp, color = ink.copy(alpha = 0.5f))
                    }
                    Text(
                        if (cnDesc) "倒序" else "正序", fontSize = 12.sp, color = accent,
                        modifier = Modifier.clickable { cnDesc = !cnDesc; AppLog.i("catalog", "目录 ${if (cnDesc) "倒序" else "正序"}") }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
                        .height(38.dp).clip(RoundedCornerShape(999.dp))
                        .background(ink.copy(alpha = 0.055f))
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Outlined.Search, "搜章节", tint = ink.copy(alpha = 0.45f),
                        modifier = Modifier.size(16.dp)
                    )
                    val cnFocus = remember { MutableInteractionSource() }
                    val cnFocused by cnFocus.collectIsFocusedAsState()
                    androidx.compose.foundation.text.BasicTextField(
                        value = cnq, onValueChange = { cnq = it }, singleLine = true,
                        textStyle = TextStyle(fontSize = 13.sp, color = ink),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(accent),
                        interactionSource = cnFocus,
                        modifier = Modifier.weight(1f),
                        decorationBox = { inner ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (cnq.isEmpty() && !cnFocused) {
                                    Text("搜章节名", fontSize = 13.sp, color = ink.copy(alpha = 0.4f))
                                }
                                inner()
                            }
                        }
                    )
                }
                Box(Modifier.height(1.dp).fillMaxWidth().background(ink.copy(alpha = 0.10f)))
                if (visible.isEmpty()) {
                    Text(
                        "没有匹配「${cnq.trim()}」的章节", fontSize = 12.sp,
                        color = ink.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 30.dp),
                        textAlign = TextAlign.Center
                    )
                } else LazyColumn(Modifier.fillMaxWidth().heightIn(max = listMax)) {
                    items(visible.size) { pos ->
                        val i = visible[pos]
                        val m = meta[i]
                        val now = i == cur
                        val read = i < cur
                        val volKey = "vol$i"
                        val isCollapsed = m.isVolume && collapsed[volKey] == true
                        Row(
                            Modifier.fillMaxWidth()
                                .thresholdTap {
                                    if (m.isVolume) {
                                        collapsed[volKey] = !isCollapsed
                                        AppLog.i("catalog", "卷折叠 ${if (isCollapsed) "展开" else "收起"}「${m.title}」")
                                    } else {
                                        onDismiss()
                                        onJump(i)
                                        AppLog.i("catalog", "目录跳 ${i + 1}「${m.title}」")
                                    }
                                }
                                .padding(start = 20.dp + ((m.level.coerceAtLeast(1) - 1) * 12).dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (m.isVolume) "卷" else "${i + 1}", fontSize = 11.sp,
                                color = ink.copy(alpha = 0.4f),
                                modifier = Modifier.width(30.dp)
                            )
                            Text(
                                m.title, fontSize = 14.sp, fontFamily = FontFamily.Serif,
                                fontWeight = if (m.isVolume) FontWeight.Bold else FontWeight.Normal,
                                color = if (now) accent else ink.copy(alpha = if (read) 0.62f else 0.9f),
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (m.isVolume) {
                                Icon(
                                    if (isCollapsed) Icons.Outlined.ChevronRight else Icons.Outlined.KeyboardArrowDown,
                                    "卷折叠", tint = ink.copy(alpha = 0.4f),
                                    modifier = Modifier.size(16.dp)
                                )
                            } else if (now) Text("在读", fontSize = 10.sp, color = accent)
                            else if (read) Text("已读", fontSize = 10.sp, color = ink.copy(alpha = 0.32f))
                        }
                    }
                }
            }
        }
    }
}

/** 阅读页超链接面板：抽出独立组件，链接列表与打开逻辑闭环在内部 */
@Composable
private fun ReaderLinksDialog(
    links: List<String>,
    paper: Color,
    ink: Color,
    accent: Color,
    onDismiss: () -> Unit
) {
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = true)
    ) {
        DialogNoDim()
        Surface(color = paper, shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
                    Text("本页链接", fontFamily = FontFamily.Serif, fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold, color = ink)
                    Text("共 ${links.size} 条", fontSize = 11.sp, color = ink.copy(alpha = 0.5f))
                }
                Box(Modifier.height(1.dp).fillMaxWidth().background(ink.copy(alpha = 0.10f)))
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                    items(links.size) { i ->
                        val u = links[i]
                        Text(
                            u, fontSize = 12.sp, color = accent,
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth()
                                .clickable {
                                    runCatching { uriHandler.openUri(u) }
                                    AppLog.i("reader", "打开链接 $u")
                                    onDismiss()
                                }
                                .padding(horizontal = 20.dp, vertical = 11.dp)
                        )
                    }
                }
            }
        }
    }
}

/** 阅读页段评面板：按分组折叠展示本章批注楼层；批注图按需从留盘 epub 取字节解码 */
@Composable
private fun ReaderNotesPanel(
    bookId: String,
    notes: List<NoteGroup>,
    paper: Color,
    ink: Color,
    accent: Color,
    activeNoteId: String?,
    onDismiss: () -> Unit
) {
    val collapsed = remember { mutableStateMapOf<String, Boolean>() }
    val listState = remember { LazyListState() }
    LaunchedEffect(activeNoteId) {
        val idx = notes.indexOfFirst { it.id == activeNoteId }
        if (idx >= 0) {
            collapsed[activeNoteId!!] = false
            listState.animateScrollToItem(idx)
        }
    }
    val total = notes.sumOf { it.comments.size }
    Box(
        Modifier.fillMaxSize().imePadding(),
        contentAlignment = Alignment.BottomCenter
    ) {
        Box(
            Modifier.matchParentSize().clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onDismiss() }
        )
        BoxWithConstraints(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 10.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            val listMax = (maxHeight - 210.dp).coerceIn(96.dp, 460.dp)
            SheetShell(surface = paper) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
                    Text(
                        "段评", fontFamily = FontFamily.Serif, fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold, color = ink
                    )
                    Text("${notes.size} 组 · $total 条", fontSize = 11.sp, color = ink.copy(alpha = 0.5f))
                }
                if (notes.isEmpty()) {
                    Text(
                        "本章没有段评", fontSize = 13.sp, color = ink.copy(alpha = 0.5f),
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp)
                    )
                } else {
                    LazyColumn(state = listState, modifier = Modifier.fillMaxWidth().heightIn(max = listMax)) {
                        items(notes.size) { gi ->
                            val g = notes[gi]
                            val isCollapsed = collapsed[g.id] == true
                            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                                Row(
                                    Modifier.fillMaxWidth().clickable {
                                        collapsed[g.id] = !isCollapsed
                                    }.padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            g.title.ifBlank { "段评 ${gi + 1}" },
                                            fontSize = 14.sp, fontWeight = FontWeight.Medium, color = ink
                                        )
                                        Text("${g.comments.size} 条", fontSize = 11.sp, color = ink.copy(alpha = 0.5f))
                                    }
                                    Icon(
                                        if (isCollapsed) Icons.Outlined.KeyboardArrowRight else Icons.Outlined.KeyboardArrowDown,
                                        contentDescription = null, tint = ink.copy(alpha = 0.6f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                if (!isCollapsed) {
                                    g.comments.forEach { c ->
                                        Column(
                                            Modifier.fillMaxWidth().padding(start = 12.dp, top = 6.dp, bottom = 6.dp)
                                        ) {
                                            Text(
                                                listOf(c.user, c.likes).filter { it.isNotBlank() }
                                                    .joinToString(" · "),
                                                fontSize = 11.sp, color = accent.copy(alpha = 0.8f)
                                            )
                                            if (c.text.isNotBlank()) {
                                                Text(
                                                    c.text, fontSize = 13.sp, color = ink,
                                                    modifier = Modifier.padding(top = 2.dp)
                                                )
                                            }
                                            c.images.forEach { img ->
                                                NoteImage(bookId, img, ink)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 楼层批注图在面板内的最大显示高度，超出按高度等比缩窄，避免竖长图把组标题挤出视口 */
private val MAX_NOTE_IMG_H = 260.dp

/** 楼层批注图：后台按 rel 从留盘 epub 取字节解码，主线程先画占位；解码失败退回文字附图 */
@Composable
private fun NoteImage(bookId: String, image: RichImage, ink: Color) {
    var bmp by remember(image.rel) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(image.rel) {
        bmp = withContext(Dispatchers.Default) {
            Library.chapterImage(bookId, image.rel)?.let { decodeImageBytes(it, maxSide = 1080) }
        }
    }
    val b = bmp
    if (b != null) {
        BoxWithConstraints(
            Modifier.fillMaxWidth().padding(top = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            val ratio = b.width.toFloat() / b.height.coerceAtLeast(1).toFloat()
            val byWidth = maxWidth / ratio
            val targetH = minOf(byWidth, MAX_NOTE_IMG_H)
            val targetW = targetH * ratio
            Image(
                b, contentDescription = image.alt,
                contentScale = ContentScale.Fit,
                modifier = Modifier.width(targetW).height(targetH).clip(RoundedCornerShape(10.dp))
            )
        }
    } else {
        Text(
            if (image.alt.isNotBlank()) "附图：${image.alt}" else "附图",
            fontSize = 11.sp, color = ink.copy(alpha = 0.5f),
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

/** 阅读页长按「净化」弹窗：首行选中内容（可改，限 60），次行替换为（空＝删除，限 60）；落字面量规则，不当正则执行 */
@Composable
private fun ReplacePickDialog(
    paper: Color,
    ink: Color,
    accent: Color,
    initFind: String,
    onCancel: () -> Unit,
    onOk: (String, String) -> Unit
) {
    var find by remember(initFind) { mutableStateOf(initFind.take(60)) }
    var repl by remember { mutableStateOf("") }
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onCancel,
        properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = true)
    ) {
        DialogNoDim()
        Surface(color = paper, shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                Text("替换净化", fontFamily = FontFamily.Serif, fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold, color = ink)
                Text("全文相同的文字都会被替换；替换值留空即删除", fontSize = 11.sp,
                    color = ink.copy(alpha = 0.55f))
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = find,
                    onValueChange = { find = it.take(60) },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = TextStyle(fontSize = 14.sp, color = ink),
                    placeholder = { Text("要净化的文字", fontSize = 13.sp, color = ink.copy(alpha = 0.4f)) },
                    singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = repl,
                    onValueChange = { repl = it.take(60) },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = TextStyle(fontSize = 14.sp, color = ink),
                    placeholder = { Text("替换为，留空即删除", fontSize = 13.sp, color = ink.copy(alpha = 0.4f)) },
                    singleLine = true
                )
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Text(
                        "取消", fontSize = 13.sp, color = ink.copy(alpha = 0.55f),
                        modifier = Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() }, indication = null
                        ) { onCancel() }.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                    val enabled = find.isNotBlank()
                    Text(
                        "确定", fontSize = 13.sp,
                        color = if (enabled) accent else ink.copy(alpha = 0.3f),
                        modifier = Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() }, indication = null
                        ) { if (enabled) onOk(find.trim(), repl.trim()) }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

/** 阅读页当页释义卡：本地词库命中后展示；底部「在线查词」兜底跳系统字典/浏览器 */
@Composable
private fun DictCardDialog(
    paper: Color, ink: Color, accent: Color,
    word: String, mean: String,
    onOnline: (String) -> Unit, onDismiss: () -> Unit
) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = true)
    ) {
        DialogNoDim()
        Surface(color = paper, shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                Text(
                    word, fontFamily = FontFamily.Serif, fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold, color = ink
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    mean.ifBlank { "本地词库未收录释义" },
                    fontSize = 14.sp, color = ink.copy(alpha = 0.85f),
                    lineHeight = 21.sp, maxLines = 8, overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Text(
                        "关闭", fontSize = 13.sp, color = ink.copy(alpha = 0.55f),
                        modifier = Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() }, indication = null
                        ) { onDismiss() }.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                    Text(
                        "在线查词", fontSize = 13.sp, color = accent,
                        modifier = Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() }, indication = null
                        ) { onOnline(word) }.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

/** 长选（>4 字）手动查词弹窗：整段不自动翻译，输入框让用户自己输要查的词 */
@Composable
private fun ManualDictDialog(
    paper: Color, ink: Color, accent: Color,
    initial: String,
    onLookup: (String) -> Unit, onDismiss: () -> Unit
) {
    var text by remember(initial) { mutableStateOf(initial) }
    val focus = remember { MutableInteractionSource() }
    val focused by focus.collectIsFocusedAsState()
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = true)
    ) {
        DialogNoDim()
        Surface(color = paper, shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                Text("查词", fontFamily = FontFamily.Serif, fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold, color = ink)
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(999.dp))
                        .background(ink.copy(alpha = 0.055f)).padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    androidx.compose.foundation.text.BasicTextField(
                        value = text, onValueChange = { text = it }, singleLine = true,
                        textStyle = TextStyle(fontSize = 14.sp, color = ink),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(accent),
                        interactionSource = focus, modifier = Modifier.weight(1f),
                        decorationBox = { inner ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (text.isEmpty() && !focused) {
                                    Text("输入要查的词", fontSize = 14.sp, color = ink.copy(alpha = 0.4f))
                                }
                                inner()
                            }
                        }
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Text("取消", fontSize = 13.sp, color = ink.copy(alpha = 0.55f),
                        modifier = Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() }, indication = null
                        ) { onDismiss() }.padding(horizontal = 12.dp, vertical = 6.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("查词", fontSize = 13.sp, color = accent,
                        modifier = Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() }, indication = null
                        ) {
                            val q = text.trim()
                            if (q.isNotEmpty()) onLookup(q)
                        }.padding(horizontal = 12.dp, vertical = 6.dp))
                }
            }
        }
    }
}

/** 阅读页里的圆形小钮 */
@Composable
private fun RoundIcon(label: String, ink: Color, paper: Color, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp)
            .background(paper, RoundedCornerShape(999.dp))
            .border(1.dp, ink.copy(alpha = 0.18f), RoundedCornerShape(999.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() }, indication = null
            ) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = 15.sp, color = ink.copy(alpha = 0.8f), fontFamily = FontFamily.Serif)
    }
}

/** 同样的圆钮，里面放矢量图标 */
@Composable
private fun RoundIcon(
    image: androidx.compose.ui.graphics.vector.ImageVector,
    ink: Color,
    paper: Color,
    onClick: () -> Unit
) {
    Box(
        Modifier.size(44.dp)
            .background(Color.Transparent, RoundedCornerShape(999.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() }, indication = null
            ) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(image, contentDescription = null, tint = ink.copy(alpha = 0.8f), modifier = Modifier.size(19.dp))
    }
}

/** 浮在面板上方的圆钮：带投影，开了状态就换底色（听书正在念时用）。长按可换语速 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RoundSoft(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    ink: Color,
    paper: Color,
    ember: Color,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    Box(
        Modifier
            .size(46.dp)
            .shadow(10.dp, RoundedCornerShape(999.dp), clip = false)
            .background(if (active) ember else paper, RoundedCornerShape(999.dp))
            .border(1.dp, ink.copy(alpha = if (active) 0.02f else 0.12f), RoundedCornerShape(999.dp))
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() }, indication = null,
                onLongClick = onLongClick,
                onClick = { onClick() }
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon, contentDescription = null,
            tint = if (active) paper else ink.copy(alpha = 0.8f),
            modifier = Modifier.size(19.dp)
        )
    }
}

/** 连续滚动阅读：一章读完自动接下一章（滚动模式下用） */
@Composable
fun ContinuousReader(
    loaded: List<RChap>,
    settings: ReaderSettings,
    style: TextStyle,
    onCurrent: (Int) -> Unit,
    onNeedNext: () -> Unit,
    onToggle: () -> Unit,
    bookId: String = "",
    onLongPress: (chapter: Int, paraIndex: Int, text: String) -> Unit = { _, _, _ -> },
    onAnchor: (String) -> Unit = {},
    panelOpen: Boolean = false,
    floatingUp: Boolean = false,
    insetTop: Float = 0f,
    insetBottom: Float = 0f
) {
    // 按 bookId 重建列表状态：换书不复用旧滚动位置/旧 item 视图
    val listState = remember(bookId) { LazyListState() }
    val locked = panelOpen || floatingUp

    LaunchedEffect(bookId) { if (bookId.isNotBlank()) Covers.ensure(bookId) }

    LaunchedEffect(listState, loaded.size) {
        snapshotFlow<Pair<Int?, Int>> {
            val vis = listState.layoutInfo.visibleItemsInfo
            vis.lastOrNull()?.index to listState.firstVisibleItemIndex
        }.collect { (lastItem, firstItem) ->
            if (firstItem in loaded.indices) onCurrent(loaded[firstItem].index)
            if (lastItem != null && lastItem >= loaded.size - 1) onNeedNext()
        }
    }

    // 卷轴模式也要让开系统栏和页眉页脚那两条带，否则首行标题会被状态栏压住
    // 上下让开的就是「上边距 + 页眉上/下边距 + 页眉本体」这一整条带，跟翻页模式同一套算法
    val ld = LocalDensity.current
    val topPad = with(ld) {
        (insetTop + settings.padTop.dp.toPx() +
            (if (settings.headerOn) (settings.hdrTop + settings.hdrBottom).dp.toPx() + 22.dp.toPx() else 0f)).toDp()
    }
    val bottomPad = with(ld) {
        (insetBottom + settings.padBottom.dp.toPx() +
            (if (settings.footerOn) (settings.ftrTop + settings.ftrBottom).dp.toPx() + 24.dp.toPx() else 0f)).toDp()
    }
    LazyColumn(
        state = listState,
        // 工具条或浮层开着时锁住正文：不跟着手指滚、也不让点击/长按打扰菜单
        userScrollEnabled = !locked,
        modifier = Modifier.fillMaxSize()
            .padding(start = settings.padLeft.dp, end = settings.padRight.dp, top = topPad, bottom = bottomPad)
            .pointerInput(panelOpen, floatingUp) { detectTapGestures { onToggle() } }
    ) {
        loaded.forEach { ch ->
            item(key = "ch-${ch.index}") {
                if (ch.isCoverChapter()) {
                    val cb = if (bookId.isBlank()) null else Covers.bitmap(bookId)
                    if (cb != null) Image(
                        cb, contentDescription = null,
                        modifier = Modifier.fillMaxWidth(), contentScale = ContentScale.Fit
                    )
                } else Column(Modifier.fillMaxWidth()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        if (settings.hant) Hant.toTrad(ch.title) else ch.title, fontFamily = FontFamily.Serif, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                        color = inkColor(settings.theme).copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                    )
                    val bodyText = Regu.purify(if (settings.hant) Hant.toTrad(ch.body) else ch.body, bookId)
                    // 正文开头又写了一遍章节名的（导入时标题行被切进正文），这里摘掉，
                    // 免得上面那行标题和下面正文第一句是同一句话
                    val scrollBody = if (settings.sameTitleDrop) dropChapterTitleLine(bodyText, ch.title, settings.hant) else bodyText
                    // 段间距：整章一次算好，别在每段里重复解析 css
                    val cssGap = if (settings.cssEnabled) parseCssSource(settings.cssSource).paraGap else null
                    val gapDp = (cssGap ?: settings.paraGap).let { g ->
                        if (g > 0.02f) (settings.fontSize * settings.lineHeight * g).dp
                        else (settings.fontSize * 0.55f).dp
                    }
                    // 富文本段：epub 解析层切好的段模型；纯文本链路（txt/mobi/旧缓存）回退纯串兜底
                    val paras: List<RichPara> = if (ch.paras.isNotEmpty()) {
                        dropFirstTitlePara(ch.paras, ch.title, settings.hant).map { p ->
                            if (p is RichPara.TextPara) {
                                val t = Regu.purify(if (settings.hant) Hant.toTrad(p.text) else p.text, bookId)
                                RichPara.TextPara(t, p.style, p.runs)
                            } else p
                        }
                    } else {
                        paragraphsOf(scrollBody, settings.indent).map {
                            RichPara.TextPara(it, ParaStyle(indent = false))
                        }
                    }
                    var textPi = 0
                    val noteIds = ch.rich.notes.map { it.id }.toSet()
                    paras.forEach { para ->
                        when (para) {
                            is RichPara.TextPara -> {
                                val pi = textPi
                                textPi++
                                ReaderTextPara(
                                    para = para, textPi = pi, chIndex = ch.index, bookId = bookId,
                                    baseStyle = style, indent = settings.indent, gapDp = gapDp,
                                    markStyle = settings.markStyle, theme = settings.theme,
                                    locked = locked, accent = emberOf(settings.theme),
                                    onToggle = onToggle, onLongPress = onLongPress,
                                    noteIds = noteIds,
                                    onAnchor = onAnchor
                                )
                            }
                            is RichPara.ImagePara -> ReaderBodyImage(bookId, para.image, settings.theme)
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(70.dp)) }
    }
}

/** 卷轴正文单段文本：标签高亮 + 段级样式（粗/斜/居中/引用缩进），长按选段。抽成独立组件，不往主闭包堆槽位。 */
@Composable
private fun ReaderTextPara(
    para: RichPara.TextPara,
    textPi: Int,
    chIndex: Int,
    bookId: String,
    baseStyle: TextStyle,
    indent: Boolean,
    markStyle: String,
    theme: String,
    gapDp: androidx.compose.ui.unit.Dp,
    locked: Boolean,
    accent: Color,
    onToggle: () -> Unit,
    onLongPress: (Int, Int, String) -> Unit,
    noteIds: Set<String>,
    onAnchor: (String) -> Unit,
) {
    val tgArgb = remember(textPi, chIndex, markStyle, Regu.hlVersion) {
        if (bookId.isBlank()) null
        else Regu.highlightTag(bookId, chIndex, textPi)?.let { Regu.tags().getOrNull(it)?.argb }
    }
    val st = para.style
    val leading = if (indent && st.indent && !st.quote && st.align == ParaAlign.START) "　　" else ""
    val text = leading + para.text
    val align = when (st.align) {
        ParaAlign.CENTER -> TextAlign.Center
        ParaAlign.END -> TextAlign.End
        ParaAlign.START -> TextAlign.Start
    }
    val mergedStyle = baseStyle.merge(
        TextStyle(
            fontWeight = if (st.bold) FontWeight.Bold else FontWeight.Normal,
            fontStyle = FontStyle.Normal,
            textAlign = align,
        )
    )
    val builder = AnnotatedString.Builder(text)
    val leadLen = leading.length
    para.runs.forEach { r ->
        val supSize = if (r.sup) {
            val fs = baseStyle.fontSize
            if (fs != androidx.compose.ui.unit.TextUnit.Unspecified) fs * 0.72f else null
        } else null
        val span = androidx.compose.ui.text.SpanStyle(
            fontWeight = if (r.bold) FontWeight.Bold else null,
            fontStyle = if (r.italic) FontStyle.Italic else null,
            color = if (r.link != null) accent else androidx.compose.ui.graphics.Color.Unspecified,
            textDecoration = if (r.link != null) androidx.compose.ui.text.style.TextDecoration.Underline else null,
            baselineShift = if (r.sup) BaselineShift.Superscript else null,
            fontSize = supSize ?: androidx.compose.ui.unit.TextUnit.Unspecified,
        )
        val rs = (r.start + leadLen).coerceIn(0, text.length)
        val re = (r.end + leadLen).coerceIn(0, text.length)
        if (re > rs) builder.addStyle(span, rs, re)
    }
    if (tgArgb != null) {
        val c = androidx.compose.ui.graphics.Color(tgArgb)
        if (markStyle == "fill") {
            builder.addStyle(
                androidx.compose.ui.text.SpanStyle(background = c.copy(alpha = if (theme == "night") 0.26f else 0.20f)),
                0, text.length
            )
        } else {
            builder.addStyle(
                androidx.compose.ui.text.SpanStyle(
                    color = c,
                    textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline
                ),
                0, text.length
            )
        }
    }
    val shown = builder.toAnnotatedString()
    var layoutResult by remember(text, para) { mutableStateOf<TextLayoutResult?>(null) }
    Text(
        shown, style = mergedStyle,
        onTextLayout = { layoutResult = it },
        modifier = Modifier.fillMaxWidth()
            .padding(bottom = gapDp, start = if (st.quote) 16.dp else 0.dp)
            .pointerInput(text, locked, noteIds) {
                detectTapGestures(
                    onTap = { pos ->
                        val hit = layoutResult?.let { lr ->
                            val off = lr.getOffsetForPosition(pos)
                            para.runs.firstOrNull { r ->
                                val rs = r.start + leadLen
                                val re = r.end + leadLen
                                r.link != null && off in rs until re
                            }
                        }
                        val target = hit?.link
                        when {
                            target == null -> onToggle()
                            target.startsWith("filepos:") -> onAnchor(target)
                            target.removePrefix("#") in noteIds -> onAnchor(target.removePrefix("#"))
                            else -> onToggle()
                        }
                    },
                    onLongPress = { if (!locked) onLongPress(chIndex, textPi, para.text) }
                )
            }
    )
}

/** 卷轴正文插图：后台解码、等比居中，解码失败退回文字占位。 */
@Composable
private fun ReaderBodyImage(bookId: String, image: RichImage, theme: String) {
    var bmp by remember(image.rel) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(image.rel) {
        bmp = withContext(Dispatchers.Default) {
            Library.chapterImage(bookId, image.rel)?.let { decodeImageBytes(it, maxSide = 1080) }
        }
    }
    val b = bmp
    if (b != null) {
        BoxWithConstraints(
            Modifier.fillMaxWidth().padding(vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            val ratio = b.width.toFloat() / b.height.coerceAtLeast(1).toFloat()
            val byWidth = maxWidth / ratio
            val targetH = minOf(byWidth, 320.dp)
            val targetW = targetH * ratio
            Image(
                b, contentDescription = image.alt, contentScale = ContentScale.Fit,
                modifier = Modifier.width(targetW).height(targetH).clip(RoundedCornerShape(10.dp))
            )
        }
    } else {
        Text(
            if (image.alt.isNotBlank()) "附图：${image.alt}" else "附图",
            fontSize = 11.sp, color = inkColor(theme).copy(alpha = 0.5f),
            modifier = Modifier.padding(vertical = 4.dp)
        )
    }
}

// ───────────────────────────── 听书设置 ─────────────────────────────

/**
 * 听书设置纯内容块：在念书行 / 语速 / 音调 / 高亮 / 音色 / 试听，不带弹窗壳。
 * 供「我的 → 听书」二级页与阅读页、听书页的底部面板复用。
 */
@Composable
internal fun TtsSettingsContent(ink: Color, accent: Color, onDismiss: () -> Unit) {
    var ver by remember { mutableIntStateOf(0) }
    var voices by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    LaunchedEffect(Unit) {
        voices = runCatching { Speech.voices() }.getOrDefault(emptyList())
        AppLog.i("tts", "系统音色 ${voices.size} 个")
    }
    val rate = Prefs.get("ttsRate", "1.0")
    val pitch = Prefs.get("ttsPitch", "1.0")
    // 正在念的这一本：封面 + 章节页码，一眼知道在念哪儿
    TtsNowPlayingRow(ink = ink, accent = accent)
    TtsGroup("语速", listOf("0.6", "0.8", "1.0", "1.2", "1.5", "1.8"), rate, ink, accent) { v ->
        Prefs.put("ttsRate", v)
        runCatching { Speech.setRate(v.toFloat()) }
        ver++
    }
    TtsGroup("音调", listOf("0.8", "1.0", "1.2", "1.4"), pitch, ink, accent) { v ->
        Prefs.put("ttsPitch", v)
        runCatching { Speech.setPitch(v.toFloat()) }
        ver++
    }
    // 朗读高亮：整段色带的颜色与浓淡（正在念的那一段会被「划到」）
    TtsHighlightBlock(ink = ink, accent = accent, onVer = { ver++ })
    TtsVoiceBlock(ink = ink, accent = accent, voices = voices, onVer = { ver++ })
    TtsPreviewRow(ink = ink, accent = accent, onDismiss = onDismiss)
}

/**
 * 听书设置底部上滑面板：整屏暗雾 + 底部圆角壳，内部挂 TtsSettingsContent。
 * 阅读页、全屏听书页临时调设置走这里；设置页二级页直接用 TtsSettingsContent。
 */
@Composable
fun TtsSettingsSheet(paper: Color, ink: Color, accent: Color, onDismiss: () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color(0x88000000))
            .clickable(
                interactionSource = remember { MutableInteractionSource() }, indication = null
            ) { onDismiss() },
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            Modifier.fillMaxWidth()
                .background(paper, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() }, indication = null
                ) {}
                .padding(vertical = 16.dp)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "听书设置", fontFamily = FontFamily.Serif, fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold, color = ink, modifier = Modifier.weight(1f)
                )
                Text(
                    "关闭", fontSize = 12.sp, color = ink.copy(alpha = 0.5f),
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() }, indication = null
                    ) { onDismiss() }.padding(6.dp)
                )
            }
            Spacer(Modifier.height(6.dp))
            TtsSettingsContent(ink = ink, accent = accent, onDismiss = onDismiss)
        }
    }
}

/** 听书设置：正在朗读的书封面 + 章节页码，纯读 Read 单例，无本地状态 */
@Composable
private fun TtsNowPlayingRow(ink: Color, accent: Color) {
    if (Read.bookId.isBlank()) return
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
            .background(ink.copy(alpha = 0.04f), RoundedCornerShape(14.dp))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val bmp = Covers.bitmap(Read.bookId)
        Box(
            Modifier.size(38.dp).background(accent.copy(alpha = 0.16f), RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (bmp != null) {
                Image(
                    bitmap = bmp, contentDescription = null,
                    modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop
                )
            } else {
                Text("听", fontSize = 13.sp, color = accent)
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                Read.bookTitle.ifBlank { "未命名" },
                fontSize = 13.sp, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                listOfNotNull(
                    "第 ${Read.chapter + 1} 章",
                    Read.chapterTitle.ifBlank { null },
                    "第 ${Read.page + 1}/${Read.pageCount.coerceAtLeast(1)} 页"
                ).joinToString(" · "),
                fontSize = 10.sp, color = ink.copy(alpha = 0.45f),
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            if (Read.playing) "朗读中" else "已暂停",
            fontSize = 10.sp, color = if (Read.playing) accent else ink.copy(alpha = 0.45f)
        )
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("从阅读位置听起", fontSize = 12.sp, color = ink.copy(alpha = 0.8f))
        Spacer(Modifier.width(8.dp))
        Text("已开启：翻页、跳章都跟着念", fontSize = 10.sp, color = ink.copy(alpha = 0.4f))
        Spacer(Modifier.weight(1f))
        Text("✓", fontSize = 13.sp, color = accent)
    }
}

/** 朗读高亮：色带颜色与浓淡，选中态自持 */
@Composable
private fun TtsHighlightBlock(ink: Color, accent: Color, onVer: () -> Unit) {
    var hlKey by remember { mutableStateOf(Prefs.get("ttsHlColor", "ember")) }
    var hlAlpha by remember { mutableStateOf(Prefs.get("ttsHlAlpha", "0.16").toFloatOrNull() ?: 0.16f) }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
        Text("朗读高亮", fontSize = 11.sp, color = ink.copy(alpha = 0.5f))
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                "ember" to "跟随主题", "red" to "朱红",
                "amber" to "暖橙", "green" to "青绿"
            ).forEach { (k, name) ->
                val on = hlKey == k
                Box(
                    Modifier
                        .background(
                            if (on) accent.copy(alpha = 0.14f) else ink.copy(alpha = 0.05f),
                            RoundedCornerShape(999.dp)
                        )
                        .border(
                            1.dp,
                            if (on) accent.copy(alpha = 0.5f) else Color.Transparent,
                            RoundedCornerShape(999.dp)
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() }, indication = null
                        ) {
                            Prefs.put("ttsHlColor", k)
                            hlKey = k
                            onVer()
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(name, fontSize = 12.sp, color = if (on) accent else ink.copy(alpha = 0.75f))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("浓淡", fontSize = 11.sp, color = ink.copy(alpha = 0.5f), modifier = Modifier.width(36.dp))
            androidx.compose.material3.Slider(
                value = hlAlpha,
                onValueChange = {
                    hlAlpha = it
                    Prefs.put("ttsHlAlpha", it.toString())
                },
                valueRange = 0.06f..0.4f, modifier = Modifier.weight(1f)
            )
            Text("${(hlAlpha * 100).toInt()}%", fontSize = 11.sp, color = ink.copy(alpha = 0.5f))
        }
        Text(
            "整段变色带，读到哪段扫到哪段；分页模式可见，滚动模式暂不画。",
            fontSize = 10.sp, color = ink.copy(alpha = 0.4f)
        )
    }
}

/** 音色选择：引擎默认 + 系统音色列表，选中态读 Prefs */
@Composable
private fun TtsVoiceBlock(
    ink: Color,
    accent: Color,
    voices: List<Pair<String, String>>,
    onVer: () -> Unit
) {
    val voice = Prefs.get("ttsVoice", "")
    Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
        Text("音色", fontSize = 11.sp, color = ink.copy(alpha = 0.5f))
        Spacer(Modifier.height(6.dp))
        Row(
            Modifier.fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            val opts = ArrayList<Pair<String, String>>()
            opts.add("" to "引擎默认")
            voices.forEach { opts.add(it) }
            opts.forEach { (id, label) ->
                val on = id == voice
                Box(
                    Modifier.padding(end = 8.dp)
                        .background(
                            if (on) accent.copy(alpha = 0.14f) else ink.copy(alpha = 0.05f),
                            RoundedCornerShape(999.dp)
                        )
                        .border(
                            1.dp,
                            if (on) accent.copy(alpha = 0.5f) else Color.Transparent,
                            RoundedCornerShape(999.dp)
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() }, indication = null
                        ) {
                            Prefs.put("ttsVoice", id)
                            runCatching { Speech.setVoice(id) }
                            onVer()
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        label.take(16), fontSize = 12.sp,
                        color = if (on) accent else ink.copy(alpha = 0.75f)
                    )
                }
            }
        }
        if (voices.isEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(
                "系统只报了默认这一档；装一个中文语音包，这里会多出可选音色",
                fontSize = 10.sp, color = ink.copy(alpha = 0.4f)
            )
        }
    }
}

/** 试听 + 停止朗读：提示语自持 */
@Composable
private fun TtsPreviewRow(ink: Color, accent: Color, onDismiss: () -> Unit) {
    var tip by remember { mutableStateOf("") }
    Spacer(Modifier.height(10.dp))
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.background(accent, RoundedCornerShape(999.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() }, indication = null
                ) {
                    if (!Speech.available()) {
                        tip = "这端没有系统朗读"
                    } else {
                        runCatching { Speech.setRate(Prefs.get("ttsRate", "1.0").toFloat()) }
                        runCatching { Speech.setPitch(Prefs.get("ttsPitch", "1.0").toFloat()) }
                        runCatching { Speech.setVoice(Prefs.get("ttsVoice", "")) }
                        Speech.speak("这是听书的声音。语速、音调都能调，念到哪一句，书页就跟到哪一句。") {}
                        tip = "试听中"
                    }
                }
                .padding(horizontal = 16.dp, vertical = 9.dp)
        ) {
            Text("试听", fontSize = 13.sp, color = Color.White)
        }
        Spacer(Modifier.width(12.dp))
        if (tip.isNotEmpty()) {
            Text(tip, fontSize = 11.sp, color = ink.copy(alpha = 0.5f))
        }
        Spacer(Modifier.weight(1f))
        if (Read.on) {
            Text(
                "停止朗读", fontSize = 12.sp, color = ink.copy(alpha = 0.55f),
                modifier = Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() }, indication = null
                ) { Read.stop(); onDismiss() }.padding(6.dp)
            )
        }
    }
}

@Composable
private fun TtsGroup(
    label: String,
    options: List<String>,
    selected: String,
    ink: Color,
    accent: Color,
    onPick: (String) -> Unit
) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
        Text(label, fontSize = 11.sp, color = ink.copy(alpha = 0.5f))
        Spacer(Modifier.height(6.dp))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
        ) {
            options.forEach { o ->
                val on = o == selected
                Box(
                    Modifier.padding(end = 8.dp)
                        .background(
                            if (on) accent.copy(alpha = 0.14f) else ink.copy(alpha = 0.05f),
                            RoundedCornerShape(999.dp)
                        )
                        .border(
                            1.dp, if (on) accent.copy(alpha = 0.5f) else Color.Transparent,
                            RoundedCornerShape(999.dp)
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() }, indication = null
                        ) { onPick(o) }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        if (o.toFloatOrNull() != null && label != "音调") "×$o" else o,
                        fontSize = 12.sp, color = if (on) accent else ink.copy(alpha = 0.75f)
                    )
                }
            }
        }
    }
}

/** 菜单里的圆形图标钮：36dp 圆底、无描边，选中时用主题色（参考 MenuTitleGlassButton） */
@Composable
private fun MenuIconBtn(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    ink: Color,
    active: Boolean = false,
    onClick: () -> Unit
) {
    val ember = Jin.ember
    Box(
        Modifier.size(36.dp).clip(CircleShape)
            .background(if (active) ember.copy(alpha = 0.12f) else Color.Transparent)
            .clickable(
                interactionSource = remember { MutableInteractionSource() }, indication = null
            ) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon, contentDescription = null,
            tint = if (active) ember else ink.copy(alpha = 0.78f),
            modifier = Modifier.size(20.dp)
        )
    }
}

/** 底部工具钮：40dp 圆底图标 + 下面一行小字（参考 ToolButtonItem；showIcon=false 时只留小字） */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ToolBtn(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    ink: Color,
    ember: Color,
    showIcon: Boolean,
    active: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    Column(
        Modifier.width(56.dp).combinedClickable(
            interactionSource = remember { MutableInteractionSource() }, indication = null,
            onLongClick = onLongClick,
            onClick = { onClick() }
        ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (showIcon) {
            Box(
                Modifier.size(40.dp).clip(CircleShape)
                    .background(
                        if (active) ember.copy(alpha = 0.14f) else Color.Transparent
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icon, contentDescription = null,
                    tint = if (active) ember else ink.copy(alpha = 0.8f),
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.height(3.dp))
            Text(
                label, fontSize = 10.sp, maxLines = 1,
                color = if (active) ember else ink.copy(alpha = 0.62f)
            )
        } else {
            Box(
                Modifier.height(40.dp).padding(horizontal = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label, fontSize = 13.sp, maxLines = 1,
                    color = if (active) ember else ink.copy(alpha = 0.8f),
                    fontFamily = FontFamily.Serif
                )
            }
        }
    }
}








