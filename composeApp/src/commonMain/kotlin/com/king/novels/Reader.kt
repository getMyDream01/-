package com.king.novels

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Serializable
data class RChap(val index: Int, val title: String, val body: String)

/** epub 封面/扉页章：正文不存书名作者分类那些字，只放这个标记；阅读端据此渲染封面大图 */
const val COVER_CHAPTER_MARK = "COVER"
fun RChap.isCoverChapter(): Boolean = body == COVER_CHAPTER_MARK

/** 下拉书签手势进行中：这期间正文里的长按起选、翻页都不接 */
object PullBusy {
    var on by mutableStateOf(false)
    /** 上一次下拉抬手的时间：下拉会吃掉位移，正文那边读不到位移量，
     *  抬手后 250ms 内一律不许当成「点一下开菜单」 */
    var lastAt = 0L
    fun justEnded(window: Long = 250L): Boolean =
        System.currentTimeMillis() - lastAt < window
}

/** 正文里正在长按选字：这期间外面的「下拉加书签」手势整条作废，
 *  否则按住往下拖选一段，松手就被判成下拉、顺手把这一页加了书签 */
object TextSelBusy {
    var on by mutableStateOf(false)
}

/** 下拉时从顶沿垂下来的那条书签绶带，底下先铺回纸色，别让应用底色透上来 */
@Composable
private fun PullRibbon(pull: Float, hot: Boolean, paper: Color, ribbonColor: Color) {
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
        if (pull <= 2f) return@Canvas
        drawRect(paper)
        val bw = 30.dp.toPx()
        val bh = (pull - 8.dp.toPx()).coerceAtLeast(0f)
        // 绶带挂在右端：离屏幕右边固定 20 像素（照书页右侧那根书签条的位置）
        val cx = (size.width - 20f - bw / 2f).coerceAtLeast(bw / 2f)
        val ribbon = androidx.compose.ui.graphics.Path().apply {
            moveTo(cx - bw / 2f, 0f)
            lineTo(cx + bw / 2f, 0f)
            lineTo(cx + bw / 2f, bh)
            lineTo(cx, bh - bw * 0.44f)
            lineTo(cx - bw / 2f, bh)
            close()
        }
        drawPath(ribbon, ribbonColor.copy(alpha = if (hot) 0.95f else 0.55f))
    }
}

/**
 * 这一页记了书签时挂在页沿上的那条红绶带：从顶沿垂下来，离屏幕右边固定 20 像素，
 * 跟下拉加书签时那条绶带同一个位置。翻到别的页就没了，取消书签立刻收回。
 */
@Composable
private fun PageBookmarkRibbon(color: Color) {
    // 从状态栏下面开始垂，别糊到时间电量和页码上
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize().statusBarsPadding()) {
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

/** 正文整体下拉：锁定向下的竖直拖动，松手回调「有没有拉够」 */
private fun Modifier.pullDownGesture(
    chrome: Boolean,
    pullNeed: Float,
    pullCap: Float,
    onMove: (Float) -> Unit,
    onEnd: (Boolean) -> Unit
): Modifier = this.pointerInput(chrome, pullNeed, pullCap) {
    awaitEachGesture {
        val d0 = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (chrome) return@awaitEachGesture
        var dy = 0f
        var lock = false
        var giveUp = false
        while (true) {
            val ev = awaitPointerEvent(PointerEventPass.Initial)
            val ch = ev.changes.firstOrNull { it.id == d0.id } ?: break
            // 正文那边已经长按起选了：这条下拉手势立刻作废，别和拖选抢
            if (TextSelBusy.on) {
                if (lock) { dy = 0f; onMove(0f) }
                lock = false
                giveUp = true
                break
            }
            val sy = ch.position.y - d0.position.y
            val sx = ch.position.x - d0.position.x
            if (!lock) {
                // 竖直先起来就锁死这条手势；小指头滑的那点也算进下拉距离，
                // 不然「先滑 18dp 才开始计数」，实际要拉的距离比设定的阈值长一截
                if (sy > 12.dp.toPx() && kotlin.math.abs(sy) > kotlin.math.abs(sx) * 1.4f) {
                    lock = true
                    dy = sy.coerceIn(0f, pullCap)
                    PullBusy.on = true
                    onMove(dy)
                } else if (sy < -10.dp.toPx()) break
            } else {
                ch.consume()
                dy = (dy + ch.positionChangeIgnoreConsumed().y).coerceIn(0f, pullCap)
                onMove(dy)
            }
            if (!ch.pressed) {
                // 抬手这一下也要吃掉，否则正文那边会把它当成一次点击、顺手把菜单翻出来
                if (lock) ch.consume()
                break
            }
        }
        if (lock && !giveUp) {
            PullBusy.lastAt = System.currentTimeMillis()
            onEnd(dy >= pullNeed)
        }
        PullBusy.on = false
    }
}

/** 选中动作条：复制 / 分享 / 浏览器 / 朗读 / 书签 / 笔记，一排图标在上、小字在下 */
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
    onNote: () -> Unit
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
    onOpenPages: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val measurer = rememberTextMeasurer()
    var meta by remember(bookId) { mutableStateOf(Library.chapters(bookId).ifEmpty { chapters }) }
    var cur by remember(bookId, index) { mutableIntStateOf(index) }
    var page by remember(bookId) { mutableIntStateOf(0) }
    val loaded = remember(bookId) { mutableStateMapOf<Int, RChap>() }
    var loadErr by remember(bookId) { mutableStateOf("") }
    // 往回翻跨章时，新章要落在「最后一页」；用一次性标记，别用 Int.MAX_VALUE 这种哨兵
    var wantLast by remember(bookId) { mutableStateOf(false) }
    // 长按正文取到的行：页码 + 页内行号，选标签或查词都在这个弹窗里做
    var pickSel by remember(bookId) { mutableStateOf<Pair<TxtSel, String>?>(null) }
    // 收掉动作卡时把页内选区一起清掉（点空白关闭）
    var selClear by remember(bookId) { mutableIntStateOf(0) }
    // 长按章首大标题：标题不是正文行，单独记一下被选中的标题文字
    var titlePick by remember(bookId) { mutableStateOf<String?>(null) }
    // 换页换章就把标题选中态收掉，别挂到下一页上
    LaunchedEffect(page, cur) { titlePick = null }
    // 卷轴模式长按取到的段：章号 + 段序号 + 段原文
    var scrollPick by remember(bookId) { mutableStateOf<Triple<Int, Int, String>?>(null) }
    var chrome by remember { mutableStateOf(false) }
    var sizePx by remember { mutableStateOf(IntSize(1, 1)) }
    var percent by remember(bookId) { mutableFloatStateOf(Stats.progressOf(bookId, index) ?: 0f) }
    var label by remember { mutableStateOf("") }
    // 音量键 / 自动翻页：把 turnTick 加一，PagedReader 就照着 turnDir 翻一页（走正常动画）
    var turnTick by remember { mutableIntStateOf(0) }
    var turnDir by remember { mutableIntStateOf(1) }
    // 书签：加删之后换个版本号，顶栏那枚图标和底部计数立刻跟着变
    var markVer by remember(bookId) { mutableIntStateOf(0) }
    var showMarks by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    // 从长按正文「搜索」进来时带进搜索框的词，关掉弹窗就清掉
    var searchInit by remember { mutableStateOf<String?>(null) }
    // 搜索 / 书签跳过来时先记下「章内比例」，等这一章排好版再落到对应页
    var seek by remember(bookId) { mutableStateOf<Float?>(null) }
    // 加载失败的重试：retry 一加就清缓存重读这一章
    var retry by remember(bookId) { mutableIntStateOf(0) }
    var lastRetry by remember(bookId) { mutableIntStateOf(0) }
    // 听书与「切图页（漫画）」：两个圆钮就在底部面板上方
    // 朗读的状态不在这一页里：它挂在 Read 上，人退出阅读页还在念（播放页能看到）
    val ttsOn = Read.on && Read.bookId == bookId
    var ttsBoard by remember { mutableStateOf(false) }
    var ttsVoiceList by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var rateTick by remember { mutableIntStateOf(0) }
    var tip by remember { mutableStateOf("") }
    var tipTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(tipTick) {
        if (tip.isEmpty()) return@LaunchedEffect
        delay(2400)
        tip = ""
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
    val metrics = remember(sizePx, settings, insetTop, insetBottom) {
        pageMetrics(settings, sizePx, density, insetTop, insetBottom)
    }
    val chapter = loaded[cur]
    // 排版结果按「章号 + 排版参数」缓存：跨章翻页落定那一帧直接拿排好的页，
    // 不用再花几十毫秒重排整章（重排就是那一闪的来源）。key 带 bookId：切到另一本书
    // 旧排版不能带过来，否则同章号会串上一本排好的页
    val pageCache = remember(bookId) { LinkedHashMap<String, List<RPage>>() }
    fun laidOut(ci: Int, c: RChap): List<RPage> {
        val k = "$ci|${settings.hashCode()}|${metrics.hashCode()}"
        pageCache[k]?.let { return it }
        val ps = layoutChapter(measurer, c, settings, metrics, density, androidx.compose.ui.unit.LayoutDirection.Ltr)
        pageCache[k] = ps
        while (pageCache.size > 6) pageCache.remove(pageCache.keys.first())
        return ps
    }
    val pages = remember(chapter, metrics, settings.hashCode()) {
        if (chapter == null) emptyList() else laidOut(cur, chapter)
    }
    // 章界那两页：翻到本章最后一页时，把下一章第一页排出来当「新页」；
    // 翻到本章第一页时同理取上一章最后一页。只在站到头尾那一页才算，平时不花这笔排版
    val edgeNextPage = remember(cur, pages.size, page, metrics, settings.hashCode(), loaded.size) {
        if (pages.isNotEmpty() && page >= pages.lastIndex && cur < meta.lastIndex) {
            loaded[cur + 1]?.let { c -> laidOut(cur + 1, c).firstOrNull() }
        } else null
    }
    val edgePrevPage = remember(cur, pages.size, page, metrics, settings.hashCode(), loaded.size) {
        if (page <= 0 && cur > 0) {
            loaded[cur - 1]?.let { c -> laidOut(cur - 1, c).lastOrNull() }
        } else null
    }
    // 超链接：本页（或整章）出现的网址，点一下用系统浏览器打开
    var showLinks by remember { mutableStateOf(false) }
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    val pageLinks = remember(chapter, page, pages, settings.pageMode) {
        val t = if (settings.pageMode == "scroll" || pages.isEmpty()) chapter?.body.orEmpty()
        else pages.getOrNull(page)?.let { pageText(it) }.orEmpty()
        Regex("https?://[^\\s\\u3000（）()「」，。；、]+")
            .findAll(t).map { it.value }.distinct().take(40).toList()
    }

    // 统计页「当前听书」要显示书名，这里先备一份，别在朗读回调里去读文件
    val listenBook = remember(bookId) { cleanTitle(Library.book(bookId)?.title ?: "") }

    // 排版好了就把分页交给朗读器：它按行切句、算高亮行区间；改字号边距会再交一次
    LaunchedEffect(pages, cur, meta.size) {
        if (Read.on && Read.bookId == bookId && Read.chapter == cur && pages.isNotEmpty()) {
            Read.bindPages(pages, page)
        }
    }
    // 朗读器翻页 / 换章：阅读页跟着走，读到的字才在眼前
    LaunchedEffect(Read.chapter, Read.page, pages.size, Read.on) {
        if (!Read.on || Read.bookId != bookId) return@LaunchedEffect
        if (Read.chapter != cur) {
            if (loaded[Read.chapter] == null) {
                runCatching { Library.chapter(bookId, Read.chapter) }.getOrNull()?.let { loaded[it.index] = it }
            }
            cur = Read.chapter
            page = 0
            return@LaunchedEffect
        }
        if (Read.page in 0 until pages.size && Read.page != page) page = Read.page
    }

    // 打开时：先按本机进度续页（同步、不碰网络），电脑上的进度晚点再问
    LaunchedEffect(bookId) {
        val localP = Library.progress(bookId)
        cur = index
        page = if (localP != null && localP.chapter == index) localP.page else 0
        // 先把「这一章」读出来上屏，别等前后几章都读完才显示第一页（那就是白屏）
        val t0 = nowMillis()
        if (loaded[cur] == null) {
            val c = Library.chapter(bookId, cur)
            if (c == null) {
                loadErr = "这一章读取失败，检查本地文件或电脑服务"
                AppLog.i("reader", "加载失败 book=$bookId ch=$cur")
            } else loaded[cur] = c
        }
        if (meta.isEmpty()) meta = Library.fetchChapters(bookId)
        AppLog.i("reader", "打开 book=$bookId ch=$cur 目录=${meta.size} 首章=${nowMillis() - t0}ms")
        Stats.addSeconds(0)
    }

    // 换章：当前章先同步读出（一缺章就是白屏），前后几章按「由近及远」补，
    // 先 cur±1 再 cur±2……这样往回翻的那一章永远是最早备好的
    LaunchedEffect(cur, meta.size, settings.pageMode, retry) {
        // 点了「重试」：把这一章的缓存和错误信息清掉，目录也重新问一次
        if (retry != lastRetry) {
            lastRetry = retry
            loadErr = ""
            loaded.remove(cur)
            val m = Library.fetchChapters(bookId)
            if (m.isNotEmpty()) meta = m
            AppLog.i("reader", "重试 ch=$cur 目录=${meta.size}")
        }
        if (loaded[cur] == null) {
            Library.chapter(bookId, cur)?.let { loaded[cur] = it }
            if (loaded[cur] == null) {
                loadErr = "第 ${cur + 1} 章读取失败，检查本地文件或电脑服务"
                AppLog.i("reader", "当前章缺失 book=$bookId ch=$cur")
            }
        } else if (loadErr.startsWith("第 ")) loadErr = ""
        if (meta.isEmpty()) meta = Library.fetchChapters(bookId)
        val pre = prefetchCount()
        for (d in 1..pre) {
            for (i in intArrayOf(cur + d, cur - d)) {
                if (i in 0 until meta.size && loaded[i] == null) {
                    Library.chapter(bookId, i)?.let { loaded[i] = it }
                    yield()
                }
            }
        }
        AppLog.i("reader", "预取 ch=$cur ±$pre 已备=${loaded.size} 目录=${meta.size}")
    }

    // 跨章时页号必须重新落位：往前翻落最后一页，往后翻落第一页。
    // 键里带上 chapter，不然新章页数和旧章一样时这里根本不会重跑，页号就卡在越界值上 —— 白屏就是这么来的
    LaunchedEffect(chapter, pages.size, wantLast) {
        if (wantLast && pages.isNotEmpty()) {
            page = pages.lastIndex
            wantLast = false
            AppLog.i("reader", "跨章往回 ch=$cur 落末页 ${page + 1}/${pages.size}")
        } else if (page > pages.lastIndex) {
            page = pages.lastIndex.coerceAtLeast(0)
        }
    }

    // 搜索 / 书签跳过来：按章内比例算页号。排版一变（字号、边距）比例也不会跑偏
    // 键里带上 chapter：换章后页数和上一章一样时，这个 effect 不然根本不会重跑，跳转就落空
    LaunchedEffect(cur, chapter, pages.size, seek) {
        val f = seek ?: return@LaunchedEffect
        if (pages.isEmpty()) return@LaunchedEffect
        val target = (f * pages.lastIndex).roundToInt().coerceIn(0, pages.lastIndex)
        page = target
        seek = null
        AppLog.i("reader", "跳定位 ch=$cur frac=${(f * 100).toInt()}% → 第 ${target + 1} 页")
    }

    // 当前页在第几成（书签、搜索结果都用这个当位置标记）：分母用 lastIndex，
    // 跟上面对跳转的算法（f * lastIndex）保持一致，来回存取才不漂
    val curFrac = if (pages.size <= 1) 0f else page.toFloat() / pages.lastIndex.toFloat()
    val marks = remember(bookId, markVer) { Marks.list(bookId) }
    val markedHere = marks.any { it.chapter == cur && abs(it.frac - curFrac) < 0.03f }

    fun jumpTo(ch: Int, frac: Float) {
        val f = frac.coerceIn(0f, 1f)
        if (ch == cur) {
            if (pages.isNotEmpty()) page = (f * pages.lastIndex).roundToInt().coerceIn(0, pages.lastIndex)
            AppLog.i("reader", "章内跳 ch=$ch frac=${(f * 100).toInt()}%")
        } else {
            seek = f
            cur = ch
        }
    }

    // 音量键：阅读页开着就接管，退出阅读页就摘掉回调（别的地方音量键照旧）
    // 面板（设置/目录/朗读浮层）展开时不接管，音量键老老实实去调音量
    val volumeOn by rememberUpdatedState(settings.volumeTurn)
    // 面板展开就把音量键让回系统（Activity 那边看到 letSystemHandle 就不吃按键）
    SideEffect { HardKeys.letSystemHandle = chrome }
    DisposableEffect(Unit) {
        HardKeys.onTurn = { d ->
            if (volumeOn && !chrome) {
                if (settings.pageMode == "scroll") {
                    if (d > 0) { if (cur < meta.lastIndex) onGo(cur + 1) }
                    else { if (cur > 0) onGo(cur - 1) }
                } else {
                    turnDir = d
                    turnTick++
                }
            }
        }
        onDispose { HardKeys.onTurn = null; HardKeys.letSystemHandle = false }
    }

    // 自动翻页：不在菜单态、不是滚动模式的时，按间隔踢一下
    LaunchedEffect(settings.autoTurn, settings.autoTurnSec, chrome, cur, page, pages.size, settings.pageMode) {
        if (!settings.autoTurn || chrome) return@LaunchedEffect
        if (settings.pageMode == "scroll") return@LaunchedEffect
        if (pages.isEmpty()) return@LaunchedEffect
        if (page >= pages.lastIndex && cur >= meta.lastIndex) return@LaunchedEffect
        kotlinx.coroutines.delay((settings.autoTurnSec.coerceIn(2f, 30f) * 1000f).toLong())
        turnDir = 1
        turnTick++
        AppLog.i("reader", "自动翻页 tick ch=$cur p=${page + 1}/${pages.size}")
    }

    LaunchedEffect(cur, page, pages.size, meta.size) {
        percent = ((cur + (page + 1f) / pages.size.coerceAtLeast(1)) / meta.size.coerceAtLeast(1)).coerceIn(0f, 1f)
        // 人自己翻页/跳章时，朗读器跟着从这一页头一句开始念
        if (Read.on && Read.bookId == bookId && (Read.chapter != cur || Read.page != page)) {
            Read.seek(cur, chapter?.title ?: meta.getOrNull(cur)?.title ?: "", page, pages)
        }
        label = "第 ${page + 1}/${pages.size.coerceAtLeast(1)} 页 · 第 ${cur + 1} 章"
        val p = ReadProgress(
            bookId = bookId, chapter = cur, page = page, pageCount = pages.size,
            percent = percent, updatedAt = nowMillis(), title = chapter?.title ?: ""
        )
        Library.saveProgress(p)
    }

    // 退出阅读页时把进度落盘
    val curS = rememberUpdatedState(cur)
    val pageS = rememberUpdatedState(page)
    val pagesS = rememberUpdatedState(pages.size)
    val pctS = rememberUpdatedState(percent)
    DisposableEffect(bookId) {
        onDispose {
            val p = ReadProgress(bookId, curS.value, pageS.value, pagesS.value, pctS.value, nowMillis(), "")
            Library.saveProgress(p)
            Stats.setProgress(bookId, curS.value, pctS.value)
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
    val title = chapter?.title ?: meta.getOrNull(cur)?.title ?: "读取中…"
    val bookName = cleanTitle(Library.book(bookId)?.title ?: meta.firstOrNull()?.title ?: "")
    var showChapters by remember { mutableStateOf(false) }

    // 下拉正文：整块阅读区跟着往下走，一条书签绶带从顶沿一起垂下来，
    // 松手回位；拉过一半就加/取消这一页的书签（照参考项目的下拉加书签）
    var pullTo by remember { mutableFloatStateOf(0f) }
    var pulling by remember { mutableStateOf(false) }
    val pull by animateFloatAsState(
        targetValue = pullTo,
        animationSpec = tween(if (pulling) 0 else 240),
        label = "pullDown"
    )
    val pullNeed = with(density) { 26.dp.toPx() }
    val pullCap = with(density) { 50.dp.toPx() }
    // 手势回调一辈子只拿第一帧的 lambda，组合期算出来的 pages / curFrac 在里面都是旧值：
    // 翻过页再下拉，就会按「第 1 页」的分母记账。这两样走 rememberUpdatedState，每次现读。
    val pagesNow = rememberUpdatedState(pages)
    fun flipMarkHere() {
        val ps = pagesNow.value
        val frac = if (ps.size <= 1) 0f else page.toFloat() / ps.lastIndex.toFloat()
        val snippet = ps.getOrNull(page)?.let { pageText(it) }?.lineSequence()
            ?.firstOrNull { it.isNotBlank() }?.trim()?.take(28).orEmpty()
        // 这里不能用组合期算出来的 markedHere：手势回调一直被第一帧的 lambda 持有，
        // 读到的是旧值，第二次下拉就会当成「还没加过」再加一条。每次都从本机重新读一遍。
        val same = Marks.list(bookId).firstOrNull { it.chapter == cur && abs(it.frac - frac) < 0.03f }
        if (same != null) {
            Marks.remove(bookId, same.chapter, same.frac)
            tip = "已取消这页的书签"; tipTick++
            AppLog.i("mark", "下拉取消书签 ch=$cur frac=${(frac * 100).toInt()}%")
        } else {
            Marks.add(BookMark(book = bookId, chapter = cur, frac = frac,
                title = ps.getOrNull(page)?.title ?: "", snippet = snippet))
            tip = "已加书签 ch${cur + 1}"; tipTick++
            AppLog.i("mark", "下拉加书签 ch=$cur frac=${(frac * 100).toInt()}%")
        }
        markVer++
    }

    Box(Modifier.fillMaxSize()) {
        // 绶带画在正文下层：正文下移多少，它就从顶沿垂下来多少
        PullRibbon(pull, pullTo >= pullNeed, paper, emberOf(settings.theme))

        Box(
            Modifier.fillMaxSize()
                .graphicsLayer { translationY = pull }
                .pullDownGesture(chrome, pullNeed, pullCap,
                    onMove = { d -> PullBusy.on = true; pulling = true; pullTo = d },
                    onEnd = { hit ->
                        pulling = false
                        pullTo = 0f
                        PullBusy.on = false
                        if (hit) flipMarkHere()
                    })
                .onSizeChanged { sizePx = it }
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
            val list = remember(cur, loaded.size, meta.size) {
                loaded.keys.sorted().mapNotNull { loaded[it] }
            }
            ContinuousReader(
                loaded = list, settings = settings, style = bodyStyle(settings),
                onCurrent = { c -> cur = c },
                onNeedNext = {
                    val lastLoaded = loaded.keys.maxOrNull() ?: cur
                    if (lastLoaded < meta.lastIndex) {
                        scope.launch { Library.chapter(bookId, lastLoaded + 1)?.let { loaded[it.index] = it } }
                    }
                },
                onToggle = { chrome = !chrome },
                bookId = bookId,
                onLongPress = { c, pi, txt -> scrollPick = Triple(c, pi, txt) },
                panelOpen = chrome,
                insetTop = insetTop, insetBottom = insetBottom
            )
        } else {
            PagedReader(
                bookTitle = cleanTitle(Library.book(bookId)?.title ?: meta.firstOrNull()?.title ?: ""),
                chapter = chapter, pages = pages, page = page, bookId = bookId,
                edgeNext = edgeNextPage, edgePrev = edgePrevPage,
                settings = settings, bg = bgBmp, battery = batteryPercent(),
                onPage = { page = it },
                onTurnPastEnd = {
                    if (cur < meta.lastIndex) {
                        cur += 1; page = 0
                    } else {
                        scope.launch {
                            meta = Library.fetchChapters(bookId).ifEmpty { meta }
                            if (cur < meta.lastIndex) { cur += 1; page = 0 }
                        }
                    }
                },
                onTurnBeforeStart = {
                    if (cur > 0) {
                        // 换章和落页必须在同一帧里改完：先 cur-=1 再等 LaunchedEffect 补页号，
                        // 中间会露出上一章第 1 页一帧，看着就是闪一下
                        val ci = cur - 1
                        val prev = loaded[ci]
                        if (prev != null) {
                            cur = ci
                            page = laidOut(ci, prev).lastIndex.coerceAtLeast(0)
                            wantLast = false
                            AppLog.i("reader", "跨章往回 ch=$ci 落末页 ${page + 1}")
                        } else {
                            wantLast = true; cur = ci
                        }
                    }
                },
                onToggle = { chrome = !chrome },
                panelOpen = chrome,
                onPickRange = { sel, txt ->
                    // 长按起选、拖着选一段，抬手才进菜单（阅读界面里可以关）
                    if (Prefs.get("selectText", "true").toBoolean() &&
                        (Prefs.get("lpTag", "true").toBoolean() || Prefs.get("lpWord", "true").toBoolean())
                    ) {
                        if (Prefs.get("hapticSelect", "false").toBoolean()) buzz(12)
                        pickSel = Pair(sel, txt)
                    }
                },
                onPickTitle = { t ->
                    // 长按章首标题：和大标题一起开动作条，选中态由下面那层淡底画
                    if (Prefs.get("selectText", "true").toBoolean()) {
                        if (Prefs.get("hapticSelect", "false").toBoolean()) buzz(12)
                        pickSel = null
                        titlePick = t
                    }
                },
                turnDir = turnDir,
                clearTick = selClear,
                insetTop = insetTop, insetBottom = insetBottom,
                modifier = Modifier.fillMaxSize()
            )
        }

        // 这一页有书签：红绶带就常驻在页沿上（下拉过程中由 PullRibbon 画，这里让开）
        if (markedHere && pull <= 2f) PageBookmarkRibbon(emberOf(settings.theme))

        // 卷轴模式的页眉页脚：滚动没有「页」，页码槽改用章进度，其余槽位与分页一致
        if (settings.pageMode == "scroll" && (settings.headerOn || settings.footerOn) && sizePx.height > 0) {
            val measurer2 = rememberTextMeasurer()
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val m = pageMetrics(settings, sizePx, density, insetTop, insetBottom)
                fun tone(k: String): Float = when (k) {
                    "light" -> 0.32f
                    "deep" -> 0.78f
                    else -> 0.55f
                }
                fun put(kind: String): String = when (kind) {
                    "书名" -> bookName
                    "章节" -> chapter?.title ?: ""
                    "页码" -> "${cur + 1}/${meta.size.coerceAtLeast(1)}"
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

        // 划线：长按拖选一段后打标签，画法按「我的 → 标签规则」里的颜色；
        // 只划了半句的就只铺到那几个字上，整行划的还是铺满一行
        if (settings.pageMode != "scroll") {
            val pg = pages.getOrNull(page)
            if (pg != null && pg.lines.isNotEmpty()) {
                val hlv = Regu.hlVersion
                val marks = remember(pg, hlv) {
                    val m = ArrayList<Regu.HlSeg>()
                    Regu.segsOf(bookId, pg.chapter).forEach { s ->
                        val i = s.line - pg.startLine
                        if (i in pg.lines.indices) m += s
                    }
                    m
                }
                if (marks.isNotEmpty()) {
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
            }
        }
        // 听书选中：正在念的这一段整段压一条连续色带（番茄那种「被划到」），不再逐行切块。
        // 颜色可在朗读设置里换：朱红 / 暖橙 / 青绿 / 跟随主题
        if (settings.pageMode != "scroll" && Read.on && Read.bookId == bookId &&
            Read.page == page && Read.lineEnd >= Read.lineStart
        ) {
            val pg = pages.getOrNull(page)
            if (pg != null && pg.lines.isNotEmpty()) {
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
        }

        // 章还没到 / 正在排版的时候先给个加载态，别让整屏空白；封面章不排正文，也不转圈
        val blankChapter = chapter != null && (chapter.body.isBlank() || chapter.isCoverChapter())
        if ((chapter == null || (pages.isEmpty() && !blankChapter)) && loadErr.isEmpty()) {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp), strokeWidth = 2.dp,
                    color = ink.copy(alpha = 0.45f)
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    if (chapter == null) "正在载入第 ${cur + 1} 章…" else "正在排版…",
                    fontSize = 12.sp, color = ink.copy(alpha = 0.55f)
                )
            }
        }
        if (blankChapter && chapter?.isCoverChapter() != true && loadErr.isEmpty()) {
            Text("这一章没有正文，翻下一页试试", fontSize = 12.sp, color = ink.copy(alpha = 0.55f),
                modifier = Modifier.align(Alignment.Center).padding(24.dp))
        }

        if (loadErr.isNotEmpty()) {
            Column(
                Modifier.align(Alignment.Center).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(loadErr, color = emberOf(settings.theme), fontSize = 13.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(14.dp))
                Box(
                    Modifier.background(ink.copy(alpha = 0.07f), RoundedCornerShape(999.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() }, indication = null
                        ) {
                            retry++
                            AppLog.i("reader", "点重试 ch=$cur")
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
        val panelUp = showChapters || showMarks || showSearch || ttsBoard
        AnimatedVisibility(visible = chrome && !ReaderPanel.open && !panelUp, enter = fadeIn(), exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)) {
            val barAlpha = (Prefs.get("menuAlpha", "100").toIntOrNull() ?: 100)
                .coerceIn(45, 100) / 100f
            // 顶栏给状态栏留的那一档是写死的：条露出来时状态栏叠在菜单面上，
            // 条藏起来时菜单照样这么高（不再随状态栏有无伸缩）
            val sbTop = remember { with(density) { statusBarHeightPx().toDp() } }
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
                        showSearch = true
                    }
                    MenuIconBtn(
                        if (markedHere) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                        ink, active = markedHere
                    ) {
                        val snippet = pages.getOrNull(page)?.let { pageText(it) }?.lineSequence()
                            ?.firstOrNull { it.isNotBlank() }?.trim()?.take(28).orEmpty()
                        if (markedHere) {
                            marks.firstOrNull { it.chapter == cur && abs(it.frac - curFrac) < 0.03f }
                                ?.let { Marks.remove(bookId, it.chapter, it.frac) }
                            AppLog.i("mark", "取消书签 ch=$cur")
                        } else {
                            Marks.add(
                                BookMark(
                                    book = bookId, chapter = cur, frac = curFrac,
                                    title = chapter?.title ?: "", snippet = snippet
                                )
                            )
                            AppLog.i("mark", "加书签 ch=$cur frac=${(curFrac * 100).toInt()}%")
                        }
                        markVer++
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
                    // 顶部工具栏附加区域（阅读界面里可关）：本章页码／整本章数
                    if (Prefs.get("topExtra", "true").toBoolean()) {
                        Text(
                            if (settings.pageMode == "scroll") "${cur + 1}/${meta.size.coerceAtLeast(1)}"
                            else "${page + 1}/${pages.size.coerceAtLeast(1)}",
                            fontSize = 11.sp, color = ink.copy(alpha = 0.5f),
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(ink.copy(alpha = 0.10f)))
            }
        }

        // 点按钮给出的短提示：一个小气泡，别用弹窗挡正文
        if (tip.isNotEmpty()) {
            Box(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                    .padding(bottom = 210.dp)
                    .background(ink.copy(alpha = 0.84f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 16.dp, vertical = 9.dp)
            ) {
                Text(tip, fontSize = 12.sp, color = paper)
            }
        }

        // 底部菜单：照参考 MenuBottomBar —— 不带浮动卡片、不画出圆角与阴影，
        // 整条横向满宽的菜单面（纸色按「菜单不透明度」压），三行堆叠：
        // ① ‹ [本章进度条] ›   ② 五个工具圆钮（图标 + 小字）   ③ 底边留白
        AnimatedVisibility(visible = chrome && !ReaderPanel.open && !panelUp, enter = fadeIn(), exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)) {
            val barAlpha = (Prefs.get("menuAlpha", "100").toIntOrNull() ?: 100)
                .coerceIn(45, 100) / 100f
            val menuIcons = Prefs.get("menuIcons", "true").toBoolean()
            Column(
                Modifier.fillMaxWidth().navigationBarsPadding()
                    .background(paper.copy(alpha = barAlpha))
            ) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(ink.copy(alpha = 0.10f)))
                // 亮度条（阅读界面 → 显示亮度调节控件）：跟系统自动，或自己拖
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
                        MenuIconBtn(Icons.Outlined.LightMode, ink) { }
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
                // ① 上一章 · 进度条 · 下一章
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MenuIconBtn(Icons.Outlined.ChevronLeft, ink) { if (cur > 0) onGo(cur - 1) }
                    Box(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                        if (settings.pageMode == "scroll") {
                            Text(
                                "第 ${cur + 1}/${meta.size.coerceAtLeast(1)} 章",
                                fontSize = 12.sp, color = ink.copy(alpha = 0.55f),
                                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            Slider(
                                value = if (pages.isEmpty()) 0f else page.toFloat() / (pages.size - 1).coerceAtLeast(1),
                                onValueChange = { v ->
                                    if (pages.size > 1) {
                                        val idx = (v * (pages.size - 1)).toInt().coerceIn(0, pages.lastIndex)
                                        if (idx != page) {
                                            page = idx
                                            // 滑动进度条时震动（阅读界面里可关）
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
                        if (cur < meta.size - 1) onGo(cur + 1)
                    }
                }
                Spacer(Modifier.height(12.dp))
                // ② 工具按钮：目录 / 听书 / 设置 / 日夜 / 书签
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    ToolBtn(Icons.Outlined.Menu, "目录", ink, emberOf(settings.theme), menuIcons) {
                        showChapters = true
                    }
                    ToolBtn(Icons.Outlined.VolumeUp, "听书", ink, emberOf(settings.theme), menuIcons, ttsOn) {
                        if (!Read.on || Read.bookId != bookId) {
                            val ok = Read.start(
                                bookId, listenBook, cur,
                                chapter?.title ?: meta.getOrNull(cur)?.title ?: "",
                                pages, page
                            )
                            if (ok) AppLog.i("tts", "开始听书 ch=$cur p=${page + 1}")
                            else {
                                tip = Read.note.ifBlank { "这端没有系统朗读，听书请在安卓手机上用" }
                                tipTick++
                            }
                        } else if (Read.playing) Read.pause() else Read.resume()
                    }
                    ToolBtn(Icons.Outlined.Settings, "设置", ink, emberOf(settings.theme), menuIcons) {
                        onOpenSettings()
                    }
                    ToolBtn(
                        if (settings.theme == "night") Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                        if (settings.theme == "night") "白天" else "夜间",
                        ink, emberOf(settings.theme), menuIcons
                    ) { onTheme(if (settings.theme == "night") "day" else "night") }
                    ToolBtn(
                        if (markedHere) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                        "书签", ink, emberOf(settings.theme), menuIcons
                    ) { showMarks = true }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
        // 滑动条常驻：菜单收起时也留一条细细的本章进度在底边，按住就能拖
        if (Prefs.get("sliderAlways", "false").toBoolean() && !chrome &&
            settings.pageMode != "scroll" && pages.size > 1
        ) {
            Box(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                    .padding(bottom = 2.dp).fillMaxWidth().padding(horizontal = 26.dp)
            ) {
                Slider(
                    value = page.toFloat() / (pages.size - 1).coerceAtLeast(1),
                    onValueChange = { v ->
                        val idx = (v * (pages.size - 1)).toInt().coerceIn(0, pages.lastIndex)
                        if (idx != page) {
                            page = idx
                            if (Prefs.get("hapticSlider", "true").toBoolean()) buzz(6)
                        }
                    },
                    valueRange = 0f..1f,
                    modifier = Modifier.fillMaxWidth().height(18.dp)
                )
            }
        }

        // 朗读迷你条：小封面 + 播放/暂停 + 关闭。浮在左下角，退出阅读页也不影响朗读本身
        if (Read.on && Read.bookId == bookId) {
            Row(
                Modifier.align(Alignment.BottomStart)
                    .padding(start = 14.dp, bottom = 24.dp)
                    .background(paper.copy(alpha = 0.97f), RoundedCornerShape(999.dp))
                    .border(1.dp, ink.copy(alpha = 0.10f), RoundedCornerShape(999.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() }, indication = null
                    ) { AppLog.i("tts", "迷你条点开全屏听书"); ListenUi.open = true }
                    .padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val bmp = Covers.bitmap(bookId)
                Box(
                    Modifier.size(26.dp)
                        .background(emberOf(settings.theme).copy(alpha = 0.16f), RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (bmp != null) {
                        Image(
                            bitmap = bmp, contentDescription = null,
                            modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop
                        )
                    } else {
                        Text("听", fontSize = 11.sp, color = emberOf(settings.theme))
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    if (Read.playing) "朗读中" else "已暂停",
                    fontSize = 11.sp, color = ink.copy(alpha = 0.72f)
                )
                Spacer(Modifier.width(6.dp))
                Box(
                    Modifier.size(26.dp)
                        .background(ink.copy(alpha = 0.06f), RoundedCornerShape(999.dp))
                        .clickable { Read.toggle() },
                    contentAlignment = Alignment.Center
                ) { Text(if (Read.playing) "❚❚" else "▶", fontSize = 9.sp, color = ink.copy(alpha = 0.8f)) }
                Spacer(Modifier.width(4.dp))
                Box(
                    Modifier.size(26.dp)
                        .background(ink.copy(alpha = 0.06f), RoundedCornerShape(999.dp))
                        .clickable { AppLog.i("tts", "迷你条点关闭 → 停止朗读"); Read.stop() },
                    contentAlignment = Alignment.Center
                ) { Text("×", fontSize = 13.sp, color = ink.copy(alpha = 0.7f)) }
            }
        }
        // 上/下翻页按钮（设置里可开）：只压在右侧边缘，不挡正文，也不跟菜单一起收起
        if (settings.navButtons && settings.pageMode != "scroll") {
            Column(
                Modifier.align(Alignment.CenterEnd).padding(end = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                RoundIcon(Icons.Outlined.KeyboardArrowUp, ink, paper.copy(alpha = 0.92f)) {
                    if (page > 0) page -= 1
                    else if (cur > 0) { wantLast = true; cur -= 1 }
                }
                RoundIcon(Icons.Outlined.KeyboardArrowDown, ink, paper.copy(alpha = 0.92f)) {
                    if (page < pages.lastIndex) page += 1
                    else if (cur < meta.lastIndex) { cur += 1; page = 0 }
                }
            }
        }

        // 目录：点 ☰ 打开章节列表，不再直接退出阅读页
        if (showChapters) {
            var cnq by remember { mutableStateOf("") }
            var cnDesc by remember { mutableStateOf(false) }
            val hits = remember(cnq, meta.size) {
                val q = cnq.trim()
                if (q.isEmpty()) meta.indices.toList()
                else meta.withIndex().filter { it.value.title.contains(q, ignoreCase = true) }.map { it.index }
            }
            // 和「阅读界面」面板同一套骨架（SheetShell）。
            // 关键：不再单开 Dialog。Dialog 窗口在输入法弹起时会被系统重新量高、复位不回来，
            // 输入一个字整块面板就被挤到屏幕外（正文露出来、键盘还挂着）。画在阅读页里就靠
            // imePadding 自动让开键盘，键盘收回去也不用等窗口复位。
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
                        showChapters = false
                    }
                )
                BoxWithConstraints(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 10.dp),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    // 列表高度跟着实际可用高度缩：键盘占掉一截时，列表要让位而不是把标题顶出屏幕
                    val listMax = (maxHeight - 210.dp).coerceIn(96.dp, 440.dp)
                    SheetShell(surface = Jin.card) {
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
                            // 正序 / 倒序：点一下换一下，带名字搜也照样按这个方向排
                            Text(
                                if (cnDesc) "倒序" else "正序", fontSize = 12.sp, color = emberOf(settings.theme),
                                modifier = Modifier.clickable { cnDesc = !cnDesc; AppLog.i("catalog", "目录 ${if (cnDesc) "倒序" else "正序"}") }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                        // 搜索框：细长胶囊，别用 Material 默认那套 56dp 高的大方块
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
                                cursorBrush = androidx.compose.ui.graphics.SolidColor(emberOf(settings.theme)),
                                interactionSource = cnFocus,
                                modifier = Modifier.weight(1f),
                                decorationBox = { inner ->
                                    // 占位字和输入框叠在同一格；点进去那一瞬要把占位字收掉，
                                    // 否则光标压着占位字的第一笔，看着就是「光标位置不对」。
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
                        var shown = if (cnDesc) hits.reversed() else hits
                        if (shown.isEmpty()) {
                            // 搜不到就别把面板缩成一条，给一句明确的空态
                            Text(
                                "没有匹配「${cnq.trim()}」的章节", fontSize = 12.sp,
                                color = ink.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth().padding(vertical = 30.dp),
                                textAlign = TextAlign.Center
                            )
                        } else LazyColumn(Modifier.fillMaxWidth().heightIn(max = listMax)) {
                            items(shown.size) { pos ->
                                val i = shown[pos]
                                val m = meta[i]
                                val now = i == cur
                                val read = i < cur
                                Row(
                                    Modifier.fillMaxWidth()
                                        .clickable {
                                            showChapters = false
                                            onGo(i)
                                            AppLog.i("catalog", "目录跳 ${i + 1}「${m.title}」")
                                        }
                                        .padding(horizontal = 20.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "${i + 1}", fontSize = 11.sp,
                                        color = ink.copy(alpha = 0.4f),
                                        modifier = Modifier.width(30.dp)
                                    )
                                    Text(
                                        m.title, fontSize = 14.sp, fontFamily = FontFamily.Serif,
                                        color = if (now) emberOf(settings.theme) else ink.copy(alpha = if (read) 0.62f else 0.9f),
                                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (now) Text("在读", fontSize = 10.sp, color = emberOf(settings.theme))
                                    else if (read) Text("已读", fontSize = 10.sp, color = ink.copy(alpha = 0.32f))
                                }
                            }
                        }
                    }
                }
            }
        }
        // 听书设置：长按底部那枚喇叭进来
        if (ttsBoard) {
            TtsSettingsSheet(paper = Jin.card, ink = ink, accent = emberOf(settings.theme)) { ttsBoard = false }
        }
        // 书签列表：底部菜单的「书签 N」点进来
        if (showMarks) {
            BookmarkDialog(
                bookId = bookId, paper = Jin.card, ink = ink, accent = emberOf(settings.theme),
                onJump = { bm -> jumpTo(bm.chapter, bm.frac) },
                onDismiss = { showMarks = false; markVer++ },
                chapters = meta
            )
        }
        // 书内搜索：顶栏那枚放大镜点进来
        if (showSearch) {
            SearchDialog(
                bookId = bookId, paper = Jin.card, ink = ink, accent = emberOf(settings.theme),
                onJump = { h -> jumpTo(h.chapter, h.frac) },
                initial = searchInit ?: "",
                onDismiss = { showSearch = false; searchInit = null }
            )
        }
        // 长按起选、拖出一段之后用这张卡：复制 / 分享 / 浏览器 / 朗读 / 书签 / 笔记 / 更多
        pickSel?.let { ps ->
            val sel = ps.first
            val txt = ps.second
            val pg = pages.getOrNull(sel.page)
            val (sTk, eTk) = sel.ordered()
            // 选中的这一段字：复制、分享、浏览器、朗读都拿它
            val ln = txt
            val chapLine = if (pg != null) pg.startLine + sTk.line else 0
            val clip = androidx.compose.ui.platform.LocalClipboardManager.current
            // 卡片贴着选区放：下面放得下就落在选区尾巴下，放不下就浮到选区头顶，
            // 不再一律弹在屏幕正中把人刚选的几行盖住
            val cardY = run {
                val pg2 = pg
                if (pg2 == null || sizePx.height < 10) return@run 0f
                val lm = pageMetrics(settings, sizePx, density, insetTop, insetBottom)
                val top = lm.textTop + pg2.titleBlock + pg2.offs.getOrElse(sTk.line) { sTk.line * lm.lineH }
                val bottom = lm.textTop + pg2.titleBlock + pg2.offs.getOrElse(eTk.line) { eTk.line * lm.lineH } + lm.lineH
                val cardH = with(density) { 84.dp.toPx() }
                val gap = with(density) { 10.dp.toPx() }
                if (bottom + cardH < sizePx.height) bottom + gap
                else (top - cardH - gap).coerceAtLeast(gap)
            }
            // 选中的动作卡不另开窗口：直接画在阅读页上，透明、无遮罩，点卡片外面空白就收掉
            androidx.compose.foundation.layout.Box(
                Modifier.fillMaxSize().clickable(
                    interactionSource = remember { MutableInteractionSource() }, indication = null
                ) { pickSel = null; selClear++ }
            ) {
                androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
                    // 位移要套在这一层外面：写在 Surface 的 modifier 末尾的话，
                    // offset 会把边框和纸色底留在原位（屏幕上就是头顶多出一块空的透明框），
                    // 只有里面的图标被挪下去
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
                        // 选中菜单动作条：照参考项目的 复制 / 分享 / 浏览器 / 朗读 / 书签 / 笔记，
                        // 只留这一排图标+小字，不再在头顶复述一遍选中的原文
                        var noteOpen by remember(ln) { mutableStateOf(false) }
                        val markedNow = marks.any { it.chapter == cur && abs(it.frac - curFrac) < 0.03f }
                        PickRow(
                            ink = ink, accent = emberOf(settings.theme), text = ln, marked = markedNow,
                            onCopy = {
                                clip.setText(AnnotatedString(ln.trim()))
                                AppLog.i("mark", "复制：${ln.take(12)}…")
                            },
                            onShare = {
                                shareText(ln.trim())
                                AppLog.i("mark", "分享：${ln.take(12)}…")
                                pickSel = null; selClear++
                            },
                            onBrowse = {
                                openSearch(ln.trim())
                                AppLog.i("mark", "浏览器搜：${ln.take(12)}…")
                                pickSel = null; selClear++
                            },
                            onSpeak = {
                                // 长按菜单里的朗读 = 只念选中的这一段，不接管整本书
                                if (!Read.speakOnce(ln)) {
                                    tip = Read.note.ifBlank { "这端没有系统朗读" }; tipTick++
                                }
                                pickSel = null
                                selClear++
                            },
                            onMark = {
                                if (markedNow) {
                                    marks.firstOrNull { it.chapter == cur && abs(it.frac - curFrac) < 0.03f }
                                        ?.let { Marks.remove(bookId, it.chapter, it.frac) }
                                    AppLog.i("mark", "长按取消书签 ch=$cur")
                                } else {
                                    val snip = pages.getOrNull(page)?.let { pageText(it) }?.lineSequence()
                                        ?.firstOrNull { it.isNotBlank() }?.trim()?.take(28).orEmpty()
                                    Marks.add(
                                        BookMark(
                                            book = bookId, chapter = cur, frac = curFrac,
                                            title = chapter?.title ?: "", snippet = snip
                                        )
                                    )
                                    AppLog.i("mark", "长按加书签 ch=$cur")
                                }
                                markVer++
                                pickSel = null; selClear++
                            },
                            onNote = { noteOpen = true }
                        )
                        if (noteOpen) {
                            NoteEditDialog(
                                paper = paper, ink = ink, accent = emberOf(settings.theme),
                                bookId = bookId, chapter = cur, line = chapLine, snippet = ln,
                                onSaved = { AppLog.i("note", "存笔记 ch=$cur"); noteOpen = false },
                                onDismiss = { noteOpen = false }
                            )
                        }
                    }
                }
            }
            }
            }
        }
        // 长按章首那个大标题：标题不在正文行里，这里单开一张同样的动作条，
        // 贴标题带下方，整段标题用同一层淡底罩住（和选正文一个观感）
        titlePick?.let { t ->
            val clipT = androidx.compose.ui.platform.LocalClipboardManager.current
            var noteOpenT by remember(t) { mutableStateOf(false) }
            val markedNow = marks.any { it.chapter == cur && abs(it.frac - curFrac) < 0.03f }
            val ready = sizePx.height > 10
            val lmT = pageMetrics(settings, sizePx, density, insetTop, insetBottom)
            val bandH = pages.getOrNull(page)?.titleBlock ?: 0f
            Box(
                Modifier.fillMaxSize().clickable(
                    interactionSource = remember { MutableInteractionSource() }, indication = null
                ) { titlePick = null }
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
                            ink = ink, accent = emberOf(settings.theme), text = t, marked = markedNow,
                            onCopy = {
                                clipT.setText(AnnotatedString(t.trim()))
                                AppLog.i("mark", "标题复制：${t.take(12)}…")
                            },
                            onShare = {
                                shareText(t.trim())
                                titlePick = null
                            },
                            onBrowse = {
                                openSearch(t.trim())
                                titlePick = null
                            },
                            onSpeak = {
                                if (!Read.speakOnce(t)) {
                                    tip = Read.note.ifBlank { "这端没有系统朗读" }; tipTick++
                                }
                                titlePick = null
                            },
                            onMark = {
                                if (markedNow) {
                                    marks.firstOrNull { it.chapter == cur && abs(it.frac - curFrac) < 0.03f }
                                        ?.let { Marks.remove(bookId, it.chapter, it.frac) }
                                    AppLog.i("mark", "标题取消书签 ch=$cur")
                                } else {
                                    Marks.add(
                                        BookMark(
                                            book = bookId, chapter = cur, frac = curFrac,
                                            title = chapter?.title ?: "", snippet = t.take(28)
                                        )
                                    )
                                    AppLog.i("mark", "标题加书签 ch=$cur")
                                }
                                markVer++
                                titlePick = null
                            },
                            onNote = { noteOpenT = true }
                        )
                        if (noteOpenT) {
                            NoteEditDialog(
                                paper = paper, ink = ink, accent = emberOf(settings.theme),
                                bookId = bookId, chapter = cur, line = 0, snippet = t,
                                onSaved = { AppLog.i("note", "标题存笔记 ch=$cur"); noteOpenT = false },
                                onDismiss = { noteOpenT = false }
                            )
                        }
                    }
                }
                }
            }
        }
        // 卷轴模式长按一段：动作条与翻页模式一致，标签按「章号 + 段序号」存
        scrollPick?.let { sp ->
            val (pCh, pi, paraTxt) = sp
            val paraCount = remember(pCh, chapter, settings.hant, settings.indent) {
                val b = if (settings.hant) Hant.toTrad(chapter?.body.orEmpty()) else chapter?.body.orEmpty()
                paragraphsOf(b, settings.indent).size.coerceAtLeast(1)
            }
            val frac = ((pi + 0.5f) / paraCount).coerceIn(0f, 1f)
            val clip = androidx.compose.ui.platform.LocalClipboardManager.current
            var copied by remember(paraTxt) { mutableStateOf(false) }
            var noteOpen by remember(paraTxt) { mutableStateOf(false) }
            val markedNow = marks.any { it.chapter == pCh && abs(it.frac - frac) < 0.03f }
            androidx.compose.ui.window.Dialog(
                onDismissRequest = { scrollPick = null },
                properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = true)
            ) {
                DialogNoDim()
                Surface(color = paper, shape = RoundedCornerShape(20.dp)) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp)) {
                        // 和翻页模式一样：只留一排动作，不再复述选中的原文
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
                            act(Icons.Outlined.ContentCopy, if (copied) "已复制" else "复制") {
                                clip.setText(AnnotatedString(paraTxt.trim()))
                                copied = true
                                AppLog.i("mark", "卷轴复制：${paraTxt.take(12)}…")
                            }
                            act(Icons.Outlined.Share, "分享") {
                                shareText(paraTxt.trim())
                                AppLog.i("mark", "卷轴分享：${paraTxt.take(12)}…")
                                scrollPick = null
                            }
                            act(Icons.Outlined.Public, "浏览器") {
                                openSearch(paraTxt.trim())
                                AppLog.i("mark", "卷轴浏览器搜：${paraTxt.take(12)}…")
                                scrollPick = null
                            }
                            act(Icons.Outlined.VolumeUp, "朗读") {
                                if (!Read.on || Read.bookId != bookId) {
                                    val ok = Read.start(
                                        bookId, listenBook, pCh,
                                        loaded[pCh]?.title ?: meta.getOrNull(pCh)?.title ?: "",
                                        pages, page
                                    )
                                    if (ok) AppLog.i("tts", "卷轴长按起播 ch=$pCh") else {
                                        tip = Read.note.ifBlank { "这端没有系统朗读" }; tipTick++
                                    }
                                } else if (Read.playing) Read.pause() else Read.resume()
                                scrollPick = null
                            }
                            act(
                                if (markedNow) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                                "书签",
                                tint = if (markedNow) emberOf(settings.theme) else ink.copy(alpha = 0.8f)
                            ) {
                                if (markedNow) {
                                    marks.firstOrNull { it.chapter == pCh && abs(it.frac - frac) < 0.03f }
                                        ?.let { Marks.remove(bookId, it.chapter, it.frac) }
                                    AppLog.i("mark", "卷轴取消书签 ch=$pCh")
                                } else {
                                    Marks.add(
                                        BookMark(
                                            book = bookId, chapter = pCh, frac = frac,
                                            title = loaded[pCh]?.title ?: meta.getOrNull(pCh)?.title ?: "",
                                            snippet = paraTxt.trim().take(28)
                                        )
                                    )
                                    AppLog.i("mark", "卷轴加书签 ch=$pCh")
                                }
                                markVer++
                                scrollPick = null
                            }
                            act(Icons.Outlined.Edit, "笔记") { noteOpen = true }
                        }
                        if (noteOpen) {
                            NoteEditDialog(
                                paper = paper, ink = ink, accent = emberOf(settings.theme),
                                bookId = bookId, chapter = pCh, line = pi, snippet = paraTxt,
                                onSaved = { AppLog.i("note", "卷轴存笔记 ch=$pCh"); noteOpen = false },
                                onDismiss = { noteOpen = false }
                            )
                        }
                    }
                }
            }
        }
        // 超链接面板：这一页里出现的网址，点一条就交给系统浏览器
        if (showLinks) {
            androidx.compose.ui.window.Dialog(
                onDismissRequest = { showLinks = false },
                properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = true)
            ) {
                DialogNoDim()
                Surface(color = paper, shape = RoundedCornerShape(20.dp)) {
                    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        Column(Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
                            Text(
                                "本页链接", fontFamily = FontFamily.Serif, fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold, color = ink
                            )
                            Text("共 ${pageLinks.size} 条", fontSize = 11.sp, color = ink.copy(alpha = 0.5f))
                        }
                        Box(Modifier.height(1.dp).fillMaxWidth().background(ink.copy(alpha = 0.10f)))
                        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                            items(pageLinks.size) { i ->
                                val u = pageLinks[i]
                                Text(
                                    u, fontSize = 12.sp, color = emberOf(settings.theme),
                                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth()
                                        .clickable {
                                            runCatching { uriHandler.openUri(u) }
                                            AppLog.i("reader", "打开链接 $u")
                                            showLinks = false
                                        }
                                        .padding(horizontal = 20.dp, vertical = 11.dp)
                                )
                            }
                        }
                    }
                }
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
    panelOpen: Boolean = false,
    insetTop: Float = 0f,
    insetBottom: Float = 0f
) {
    val listState = rememberLazyListState()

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
        // 工具条开着时锁住正文：不跟着手指滚、也不让长按选词打扰菜单
        userScrollEnabled = !panelOpen,
        modifier = Modifier.fillMaxSize()
            .padding(start = settings.padLeft.dp, end = settings.padRight.dp, top = topPad, bottom = bottomPad)
            .pointerInput(Unit) { detectTapGestures { onToggle() } }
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
                    val bodyText = if (settings.hant) Hant.toTrad(ch.body) else ch.body
                    // 正文开头又写了一遍章节名的（导入时标题行被切进正文），这里摘掉，
                    // 免得上面那行标题和下面正文第一句是同一句话
                    val scrollBody = if (settings.sameTitleDrop) dropChapterTitleLine(bodyText, ch.title, settings.hant) else bodyText
                    paragraphsOf(scrollBody, settings.indent).forEachIndexed { pi, para ->
                        // 划过的段要看得见：底色按标签色铺，线样式（实线/虚线/波浪/双线）化简成同色下划线
                        val tgArgb = remember(pi, ch.index, settings.markStyle, Regu.hlVersion) {
                            if (bookId.isBlank()) null
                            else Regu.highlightTag(bookId, ch.index, pi)?.let { Regu.tags().getOrNull(it)?.argb }
                        }
                        val cssGap = if (settings.cssEnabled) parseCssSource(settings.cssSource).paraGap else null
                        // 卷轴模式也听段间距设置；0 时保留原来的固定缝隙，别让老读者觉得变了
                        val gapDp = (cssGap ?: settings.paraGap).let { g ->
                            if (g > 0.02f) (settings.fontSize * settings.lineHeight * g).dp
                            else (settings.fontSize * 0.55f).dp
                        }
                        val shown: androidx.compose.ui.text.AnnotatedString = if (tgArgb == null) {
                            androidx.compose.ui.text.AnnotatedString(para)
                        } else {
                            val c = androidx.compose.ui.graphics.Color(tgArgb)
                            if (settings.markStyle == "fill") {
                                androidx.compose.ui.text.AnnotatedString(
                                    para,
                                    androidx.compose.ui.text.SpanStyle(
                                        background = c.copy(alpha = if (settings.theme == "night") 0.26f else 0.20f)
                                    )
                                )
                            } else {
                                androidx.compose.ui.text.AnnotatedString(
                                    para,
                                    androidx.compose.ui.text.SpanStyle(
                                        color = c,
                                        textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline
                                    )
                                )
                            }
                        }
                        Text(
                            shown, style = style,
                            modifier = Modifier.fillMaxWidth().padding(bottom = gapDp)
                                // 长按选这一段：动作跟翻页模式的长按菜单一样，点一下还是切菜单
                                .pointerInput(para) {
                                    detectTapGestures(
                                        onTap = { onToggle() },
                                        onLongPress = { onLongPress(ch.index, pi, para) }
                                    )
                                }
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(70.dp)) }
    }
}

// ───────────────────────────── 听书设置 ─────────────────────────────

/**
 * 听书设置：语速 / 音调 / 音色，改完下一句就按新参数念；试听用一句话现念一嗓。
 * 只动 Prefs，真正的引擎参数由 AppRoot 那边每念一句现设，所以这里改完不用重开。
 */
@Composable
fun TtsSettingsSheet(paper: Color, ink: Color, accent: Color, scrim: Boolean = false, onDismiss: () -> Unit) {
    var ver by remember { mutableIntStateOf(0) }
    var voices by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var tip by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        voices = runCatching { Speech.voices() }.getOrDefault(emptyList())
        AppLog.i("tts", "系统音色 ${voices.size} 个")
    }
    val rate = Prefs.get("ttsRate", "1.0")
    val pitch = Prefs.get("ttsPitch", "1.0")
    val voice = Prefs.get("ttsVoice", "")
    var hlKey by remember { mutableStateOf(Prefs.get("ttsHlColor", "ember")) }
    var hlAlpha by remember { mutableStateOf(Prefs.get("ttsHlAlpha", "0.16").toFloatOrNull() ?: 0.16f) }
    Box(
        Modifier.fillMaxSize().background(if (scrim) Color(0x88000000) else Color.Transparent)
            .clickable(
                interactionSource = remember { MutableInteractionSource() }, indication = null
            ) { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier.padding(horizontal = 20.dp).fillMaxWidth()
                .background(paper, RoundedCornerShape(20.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() }, indication = null
                ) { }
                .padding(vertical = 16.dp)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp),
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
            // 正在念的这一本：封面 + 章节页码，一眼知道在念哪儿
            if (Read.bookId.isNotBlank()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)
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
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("从阅读位置听起", fontSize = 12.sp, color = ink.copy(alpha = 0.8f))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "已开启：翻页、跳章都跟着念",
                        fontSize = 10.sp, color = ink.copy(alpha = 0.4f)
                    )
                    Spacer(Modifier.weight(1f))
                    Text("✓", fontSize = 13.sp, color = accent)
                }
            }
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
            Column(Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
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
                                    ver++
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
            Column(Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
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
                                    ver++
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
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp),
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
    Column(Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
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
@Composable
private fun ToolBtn(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    ink: Color,
    ember: Color,
    showIcon: Boolean,
    active: Boolean = false,
    onClick: () -> Unit
) {
    Column(
        Modifier.width(56.dp).clickable(
            interactionSource = remember { MutableInteractionSource() }, indication = null
        ) { onClick() },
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








