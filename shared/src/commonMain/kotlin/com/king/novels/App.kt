@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.king.novels
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.ui.geometry.Rect
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.FindReplace
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.automirrored.filled.ExitToApp

import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Dock
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.BlurCircular
import androidx.compose.material.icons.outlined.Opacity
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.zIndex
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.datetime.minus
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.coroutineScope
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.math.roundToInt
import androidx.compose.foundation.horizontalScroll

sealed interface Overlay {
    data class Chapters(val novel: String) : Overlay
    data class Reader(val novel: String, val index: Int) : Overlay
    data class Pages(val novel: String, val index: Int) : Overlay
    data class Detail(val novel: String) : Overlay
    /** 书架 ⋮ 更多里的「我的 / 设置」二级页（原底栏「我的」收进来） */
    object Mine : Overlay
}

enum class Tab(val label: String) { Shelf("书架"), Play("音乐"), Stats("统计"), Mine("我的") }

/**
 * 跨页面的壳状态：非 tab 页（书籍详情、我的二级页、设置面板…）打开时把底部 dock 收起来。
 * 用单例而不是一层层传参，省得每个子页都要加一个 onVisible 回调。
 */
object Chrome {
    var hideDock by mutableStateOf(false)
}

/** 书架自己这一层的壳状态：搜索框展开、或 ⋮ 菜单/二级面板开着时，底部 dock 让开 */
object ShelfChrome {
    var hideDock by mutableStateOf(false)
}

/** 书架跨组合存活的轻量状态：离开书架（详情/阅读页）再返回时，恢复滚动位置，
 *  避免列表重建后滚回顶部、共享封面飞回第一个格子造成穿模。 */
object ShelfState {
    var scroll by mutableStateOf(0)
    var lastId by mutableStateOf("")
    // 点开书的瞬间，该格在滚动内容内的 top（px）；返回书架后直接按此落位，
    // 不再在返回后重新测量 window 坐标反推，避免滚动中坐标反复刷新造成定位循环
    var bookTop by mutableStateOf(0f)
}

/** 批量导入：并发路数与单本解析超时（毫秒），超时放弃该本不堵后续 */
private const val IMPORT_CONCURRENCY = 2
private const val IMPORT_TIMEOUT_MS = 15_000L

/**
 * 硬限时兜底：同步解析放到独立 daemon 线程跑，外层超时即丢弃结果引用、不等线程收尾。
 * 线程无法被强制中断，超时后它仍在后台跑到结束（daemon 不阻塞进程退出）；这里只保证主流程与 UI 不被一本坏书拖死。
 */
private suspend fun <T> runImportHardTimeout(timeoutMs: Long, block: () -> T): Result<T> {
    val deferred = CompletableDeferred<Result<T>>()
    val t = Thread { deferred.complete(runCatching(block)) }
    t.isDaemon = true
    t.name = "import-worker"
    t.start()
    val res = runCatching { withTimeoutOrNull(timeoutMs) { deferred.await() } }.getOrNull()
    return res ?: Result.failure(IllegalStateException("解析超时"))
}

/**
 * 启动自检：上次启动半路死过（启动痕迹没写 ready，或者留了崩溃记录），
 * 就先不进书架，把原因摊在界面上——闪退的人下一次打开就能看见到底炸在哪。
 */
@Composable
fun CrashAware(content: @Composable () -> Unit) {
    var retry by remember { mutableStateOf(false) }
    val bootTrace = remember { Boot.lastRun }
    val crashBody = remember { Crash.text() }
    val bad = remember { (bootTrace.isNotBlank() && !Boot.finished()) || crashBody.isNotBlank() }
    if (bad && !retry) {
        CrashScreen(
            bootTrace = bootTrace,
            crashBody = crashBody,
            onRetry = { Crash.clear(); Boot.clear(); Boot.begin("retry"); retry = true },
            onSafe = {
                // 收货保底：先把 3D 书架关掉再进，万一是那排立体书画的崩的也能开起来
                Prefs.put("shelfLoop", "false")
                Crash.clear(); Boot.clear(); Boot.begin("safe"); retry = true
            }
        )
    } else content()
}

@Composable
private fun CrashScreen(
    bootTrace: String,
    crashBody: String,
    onRetry: () -> Unit,
    onSafe: () -> Unit
) {
    Column(
        Modifier.fillMaxSize()
            .background(Jin.paper)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 40.dp)
    ) {
        Text("上次没启动成功", fontFamily = FontFamily.Serif, fontSize = 22.sp,
            fontWeight = FontWeight.SemiBold, color = Jin.ink)
        Spacer(Modifier.height(6.dp))
        Text("下面是崩溃栈和当时的启动痕迹，可以截图发出来。", fontSize = 12.sp, color = Jin.inkFaint)
        Spacer(Modifier.height(16.dp))
        val body = buildString {
            if (bootTrace.isNotBlank()) {
                append("── 启动痕迹（上次）──\n")
                append(bootTrace.take(4000)).append('\n')
            }
            if (crashBody.isNotBlank()) {
                append("\n── 崩溃记录 ──\n")
                append(crashBody.take(9000))
            }
        }.ifBlank { "（没有留下记录：可能是原生库崩的，先试下面的保守启动）" }
        Text(body, fontSize = 10.sp, color = Jin.inkSoft, fontFamily = FontFamily.Monospace)
        Spacer(Modifier.height(20.dp))
        PillButton("清掉记录，正常启动", filled = true) { onRetry() }
        Spacer(Modifier.height(10.dp))
        PillButton("保守启动（关掉 3D 书架）", filled = false) { onSafe() }
    }
}

@Composable
fun AppRoot() {
    val scope = rememberCoroutineScope()
    var tab by remember { mutableStateOf(Tab.Shelf) }
    var overlay by remember { mutableStateOf<Overlay?>(null) }
    var novels by remember { mutableStateOf<List<NovelInfo>>(emptyList()) }
    var novel by remember { mutableStateOf<String?>(Prefs.get("lastNovel", "").ifBlank { null }) }
    var chapters by remember { mutableStateOf<List<ChapterInfo>>(emptyList()) }
    var settings by remember { mutableStateOf(ReaderSettings()) }
    // 首帧先上默认空壳，书架书目与排版设置挪到后台协程读，不阻塞首帧组合；读完回填
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            novels = runCatching { Library.asNovels() }.getOrElse { emptyList() }
            settings = runCatching { loadSettings() }.getOrElse { ReaderSettings() }
        }
    }
    // 别处（外观页、阅读界面整页）落过盘就重读一遍：阅读页要吃到新字体、新纸色、新字号
    val settingsVer = SettingsBus.version
    LaunchedEffect(settingsVer) {
        if (settingsVer > 0) settings = runCatching { loadSettings() }.getOrElse { settings }
    }
    var err by remember { mutableStateOf("") }
    var importing by remember { mutableStateOf(false) }
    var importDone by remember { mutableStateOf(0) }
    var importTotal by remember { mutableStateOf(0) }
    // 当前正在导入的书名（标题胶囊里显示）；空串表示没在导
    var importCurrent by remember { mutableStateOf("") }
    // 顶部轻提示：导入完成 / 失败后回书架弹一条，不再进整屏导入进度页
    var toast by remember { mutableStateOf("") }
    LaunchedEffect(toast) {
        if (toast.isNotEmpty()) { delay(2200); toast = "" }
    }
    var loading by remember { mutableStateOf(false) }
    var connected by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    // 书籍详情是首页内部的一页，开着的时候底部 dock 要一起收起来，来回切才不闪
    var libDetailOpen by remember { mutableStateOf(false) }
    // 扫描授权文件夹的二级页
    var scanOpen by remember { mutableStateOf(false) }
    var scanItems by remember { mutableStateOf<List<ScanItem>>(emptyList()) }
    var scanFolder by remember { mutableStateOf("") }
    var scanSel by remember { mutableStateOf(setOf<String>()) }
    var scanBusy by remember { mutableStateOf(false) }
    var scanMsg by remember { mutableStateOf("") }
    // 导入撞上书库里已有的同一本：先问「合并还是继续导入」，选完再继续
    var dupAskNames by remember { mutableStateOf(listOf<String>()) }
    var dupAskRun by remember { mutableStateOf<((Library.DupMode) -> Unit)?>(null) }
    // 冷启动判定：设过密码就先锁着，解锁后本次运行不再拦
    remember { Lock.locked = Lock.hasCode() }

    Boot.mark("AppRoot ${novels.size} 本")
    // 书架分组每次冷启动都从「全部」开始；会话里切过的分组只在这段时间有效，
    // 免得下次开 App 一进来就是只剩几本的过滤状态
    remember { runCatching { Library.setShelfFilter("all") } }
    // 「播放」页真正开口的这一下挂在这儿：AppRoot 一直在组合树上，
    // 所以切到书架、翻进阅读页都不会把朗读打断。每念完一段回调一次、token 一变再念下一段。
    LaunchedEffect(Read.token, Read.playing) {
        if (!Read.playing) return@LaunchedEffect
        val chunk = Read.take()
        if (chunk.isNullOrBlank()) {
            Read.playing = false
            Listen.stop()
            AppLog.i("tts", "这一段取不到正文，先停下")
        } else {
            runCatching { Speech.setRate(Prefs.get("ttsRate", "1.0").toFloatOrNull() ?: 1.0f) }
            runCatching { Speech.setPitch(Prefs.get("ttsPitch", "1.0").toFloatOrNull() ?: 1.0f) }
            runCatching { Speech.setVoice(Prefs.get("ttsVoice", "")) }
            Speech.speak(chunk) { Read.onDone() }
        }
    }
    // 听书翻章时，若阅读页正好开着这一本，就把它推到同一章，别让文字停在上一章
    LaunchedEffect(Read.chapter, Read.bookId, overlay) {
        val o = overlay
        if (o is Overlay.Reader && Read.on && o.novel == Read.bookId && o.index != Read.chapter) {
            AppLog.i("tts", "阅读页跟着听书跳到第 ${Read.chapter + 1} 章")
            overlay = Overlay.Reader(o.novel, Read.chapter)
        }
    }
    // 第一帧真画出来了才算启动成功；崩在哪儿，启动痕迹就停在哪一行
    LaunchedEffect(Unit) {
        // 预置那几套阅读主题（素纸/青简/旧书/松烟）首启补进来
        runCatching { ReadPresets.seed() }
        withFrameNanos { }
        Boot.mark("ready")
        // 顺利画出第一帧就在「下载」里留一份：没有这个文件 = 启动段就死了
        savePublicText("jindushijie-boot-ok.txt", Boot.text())
    }

    Api.baseUrl = Prefs.get("serverUrl", Api.baseUrl)

    fun applyBooks() {
        novels = Library.asNovels()
        val cur = novel
        if (cur == null || novels.none { it.id == cur }) novel = novels.firstOrNull()?.id
    }

    // 进首页：先用本地缓存秒开，再后台刷新服务端目录
    fun loadNovels() {
        // 书架上已经有书时不打开 loading：那一帧会把列表当成空库重排，
        // 看着就像「封面全部重新刷了一遍」
        if (novels.isEmpty()) loading = true
        scope.launch {
            val ok = Library.refresh()
            connected = ok || !Library.syncEnabled()
            applyBooks()
            Boot.mark("books ${novels.size} 本 sync=$ok")
            novel?.let { n -> chapters = Library.chapters(n) }
            loading = false
        }
    }

    fun loadChapters(n: String) {
        scope.launch {
            val list = Library.fetchChapters(n)
            chapters = list
            connected = list.isNotEmpty() || connected
        }
    }

    // 退出阅读/详情/目录回到书架时，按当前排序规则重排一次：最近读过等顺序才会跟上，
    // 不必再手动点排序或刷新。
    LaunchedEffect(overlay) {
        if (overlay == null) applyBooks()
    }

    /** 导入前先查重：撞上已有书就先弹窗问用户，选的是合并还是继续导入 */
    fun withDupCheck(names: List<String>, run: (Library.DupMode) -> Unit) {
        if (names.isEmpty()) {
            run(Library.DupMode.MERGE)
        } else {
            dupAskNames = names
            dupAskRun = { mode -> dupAskRun = null; dupAskNames = emptyList(); run(mode) }
        }
    }

    /** 书库里已有这本时问一句；返回 null 表示不用问 */
    fun dupNamesOf(fileNames: List<String>): List<String> =
        fileNames.filter { runCatching { Library.duplicateOf(it) }.getOrNull() != null }

    fun importOne(imp: ImportedFile, mode: Library.DupMode = Library.DupMode.MERGE) {
        scope.launch {
            err = ""
            importing = true
            importCurrent = imp.fileName
            // 全部在本机解析，不碰电脑上的服务；独立线程跑同步解析，硬限时兜底，超时放弃不堵后续
            val r = runImportHardTimeout(IMPORT_TIMEOUT_MS) {
                Library.importBook(imp.fileName, imp.bytes, mode) { _, _ -> }.getOrThrow()
            }
            importing = false
            importCurrent = ""
            r.onSuccess { b ->
                Library.refresh()
                applyBooks()
                ShelfState.lastId = b.id
                ShelfState.bookTop = 0f
                novel = b.id
                Prefs.put("lastNovel", b.id)
                chapters = Library.chapters(b.id)
                if (b.cover.isNotBlank()) scope.launch { Covers.ensure(b.id) }
                toast = "导入了一本书籍"
            }.onFailure {
                val ext = imp.fileName.substringAfterLast('.', "").lowercase()
                toast = if (ext !in BookParser.EXTS)
                    "这种格式（$ext）暂时读不了，换成 epub / mobi / txt / docx 再试"
                else "导入失败：${imp.fileName}（${it.message ?: "读不出正文"}）"
            }
        }
    }

    fun doImport() {
        pickBookFile { imp ->
            if (imp == null) return@pickBookFile
            withDupCheck(dupNamesOf(listOf(imp.fileName))) { mode -> importOne(imp, mode) }
        }
    }

    /** 外部打开且被判为规则文件：按目录/净化分别导入，不落书库 */
    fun importIncomingRule(imp: ImportedFile, kind: Regu.RuleFileKind) {
        scope.launch {
            val text = withContext(Dispatchers.Default) { decodeBookText(imp.bytes) }
            val r = when (kind) {
                Regu.RuleFileKind.Toc -> Regu.importTocRules(text)
                Regu.RuleFileKind.Replace -> Regu.importReplaceRules(text)
                Regu.RuleFileKind.Book -> return@launch
            }
            AppLog.i("rule", "外部打开导入规则 ${imp.fileName} 新增 ${r.added} 更新 ${r.updated} 跳过 ${r.skipped}")
            toast = "导入规则：新增 ${r.added} · 更新 ${r.updated} · 跳过 ${r.skipped}"
        }
    }

    /** 打开扫描页。pick=true 弹系统目录选择器（重新授权/换目录）；pick=false 用上次授权的目录重扫 */
    fun openScan(pick: Boolean) {
        ScanCovers.clear()
        scanOpen = true
        scanBusy = true
        scanSel = emptySet()
        if (pick) { scanItems = emptyList(); scanFolder = "" }
        scanMsg = if (pick) "等你在系统里挑一个文件夹…" else "重新扫一遍…"
        scanBookFolder(pick) { list, folder ->
            scanBusy = false
            scanItems = list
            if (folder.isNotBlank()) scanFolder = folder
            scanMsg = when {
                folder.isBlank() -> "还没拿到目录授权，点右上「换文件夹」挑一个"
                list.isEmpty() -> "这个文件夹里没找到能读的书（txt / epub / mobi / pdf / docx / cbz）"
                else -> "共 ${list.size} 本，勾上要的那几本，再点右下角导入"
            }
            AppLog.i("scan", "扫描 ${folder.ifBlank { "未授权" }} → ${list.size} 本")
        }
    }

    /** 把扫描页勾选的那几本一起导进来：点导入立即关弹窗，后台继续跑，书架挂「导入中」胶囊 */
    fun importScanned(mode: Library.DupMode = Library.DupMode.MERGE) {
        val picked = scanItems.filter { it.uri in scanSel }
        if (picked.isEmpty() || scanBusy) return
        scanBusy = true
        // 立即关掉扫描弹窗：协程挂在长期存活的 AppRoot scope，弹窗节点销毁不会取消它；
        // 导入在后台 IO 线程继续，书架右侧显示进度胶囊。
        scanOpen = false
        scanSel = emptySet()
        ScanCovers.clear()
        importing = true
        importTotal = picked.size
        importDone = 0
        scope.launch {
            var ok = 0
            val failed = ArrayList<String>()
            try {
                // 并发上限 IMPORT_CONCURRENCY：大书解压/占内存都重，两路并行提速但不打爆内存；
                // 落库、刷新书目、计数用互斥锁串行，避免并行写串。
                withContext(Dispatchers.IO) {
                    val sem = Semaphore(IMPORT_CONCURRENCY)
                    val lock = Mutex()
                    coroutineScope {
                        picked.map { item ->
                            async {
                                sem.acquire()
                                try {
                                    // 响应弹窗关闭/返回：协程一旦被取消立刻停下，不再往下读字节/解析
                                    currentCoroutineContext().ensureActive()
                                    val t0 = nowMillis()
                                    importCurrent = item.name
                                    AppLog.i("scan", "→ 开始 ${item.name}")
                                    val relTop = item.rel.trim().substringBefore('/').trim()
                                    val book = try {
                                        val bytes = withContext(Dispatchers.IO) { readScanItem(item) }
                                            ?: throw IllegalStateException("读不到文件")
                                        // 硬限时：独立线程跑同步解析，超时丢弃结果继续下一本；信号量在 finally 释放
                                        runImportHardTimeout(IMPORT_TIMEOUT_MS) {
                                            Library.importBook(item.name, bytes, mode) { _, _ -> }.getOrThrow()
                                        }.getOrNull() ?: throw IllegalStateException("导入失败/超时")
                                    } catch (c: CancellationException) {
                                        throw c // 取消要向上传播，不能被记成普通失败
                                    } catch (t: Throwable) {
                                        AppLog.i("scan", "${item.name} 失败: ${t.message ?: t::class.simpleName}")
                                        null
                                    }
                                    lock.withLock {
                                        if (book != null) {
                                            ok++
                                            // 授权目录里的子目录：按顶层目录名归到同名书架分组（书架侧映射；真实 SAF 目录待接）
                                            if (relTop.isNotBlank()) {
                                                val g = Library.ensureGroup(relTop)
                                                Library.setGroup(listOf(book.id), g.id)
                                            }
                                            // 导入一本就进书架：立刻刷新书目，不等整批导完再一次性挂上
                                            Library.refresh()
                                            applyBooks()
                                            // 成功一本就把它滚进可视区：标题旁定位到刚导入的新书
                                            ShelfState.lastId = book.id
                                            ShelfState.bookTop = 0f
                                        } else failed.add(item.name)
                                        importDone++
                                    }
                                    AppLog.i("scan", "${item.name} 用时 ${nowMillis() - t0}ms")
                                } finally {
                                    sem.release()
                                }
                            }
                        }.awaitAll()
                    }
                }
                Library.refresh()
                applyBooks()
                AppLog.i("scan", "导入完成 $ok 本，失败 ${failed.size} 本")
                toast = when {
                    failed.isEmpty() && ok > 0 -> "导入了 $ok 本书籍"
                    ok > 0 -> "导入 $ok 本，失败：" + failed.take(3).joinToString("、")
                    else -> "没读进来：" + failed.take(3).joinToString("、")
                }
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                AppLog.i("scan", "导入流程异常：${t.message ?: t::class.simpleName}")
                toast = "导入中断：${t.message ?: "读取或解析失败"}"
            } finally {
                scanBusy = false
                importing = false
                importCurrent = ""
            }
        }
    }

    LaunchedEffect(Unit) {
        // 本地缓存先上屏
        applyBooks()
        novel?.let { chapters = Library.chapters(it) }
        loadNovels()
    }

    // 外部「打开方式」送进来的文件：冷启动和 App 已开着时都要能接住；先分辨是书还是规则
    LaunchedEffect(IncomingQueue.version) {
        val inc = runCatching { takeIncomingOpen() }.getOrNull()
        if (inc != null) {
            AppLog.i("open", "接住外部打开 ${inc.fileName} ${inc.bytes.size / 1024}KB")
            val kind = Regu.classifyRuleFile(inc.fileName, inc.bytes)
            if (kind == Regu.RuleFileKind.Book) {
                tab = Tab.Shelf
                withDupCheck(dupNamesOf(listOf(inc.fileName))) { mode -> importOne(inc, mode) }
            } else {
                importIncomingRule(inc, kind)
            }
        }
    }

    // 系统栏听谁的：进阅读页交给阅读页自己那两个开关，退回主界面立刻交回全局开关
    LaunchedEffect(overlay, tab) {
        enterReaderBars(overlay is Overlay.Reader || overlay is Overlay.Pages)
    }

    fun openReader(n: String, idx: Int) {
        Prefs.put("lastNovel", n); Prefs.put("lastIndex", idx.toString())
        // 记录当前书：返回书架后据此把封面格滚进可视区（书架内点击已记 scroll，这里补 lastId，
        // 覆盖阅读记录/书签/继续阅读等非书架入口）；非书架入口没记 bookTop，清掉避免拿上次位置校正
        ShelfState.lastId = n
        ShelfState.bookTop = 0f
        // 从详情页 / 宫格点进来的书不一定是「当前书」，目录先换成它的，
        // 否则阅读页拿到的还是上一本的分章，第一屏就是空的
        novel = n
        chapters = Library.chapters(n)
        // PDF / CBZ 这类图片页书走看图页，不进正文排版
        if (Library.isImgBook(n)) {
            overlay = Overlay.Pages(n, Library.imgPageSaved(n))
            return
        }
        overlay = Overlay.Reader(n, idx)
    }

    var lastBackAt by remember { mutableStateOf(0L) }
    var backHint by remember { mutableStateOf(false) }

    PlatformBackHandler {
        when {
            scanOpen -> scanOpen = false
            showAbout -> showAbout = false
            showSettings -> showSettings = false
            overlay != null -> overlay = null
            tab != Tab.Shelf -> tab = Tab.Shelf
            else -> {
                val t = nowMillis()
                if (t - lastBackAt < 2000L) exitApp() else { lastBackAt = t; backHint = true }
            }
        }
    }
    LaunchedEffect(backHint) {
        if (backHint) { delay(2000); backHint = false }
    }

    // 深浅双套 M3 色板：槽位转发到 Jin/Skin，外观页改纸色、主题色、卡片透明度时整站跟着变；
    // 官方 M3 组件（Button/Chip/Card/ListItem 等）读 MaterialTheme.colorScheme 即可取到一致配色。
    val m3Scheme = if (Skin.dark) darkColorScheme(
        primary = Jin.ember, onPrimary = Jin.white,
        primaryContainer = Jin.emberSoft, onPrimaryContainer = Jin.ember,
        background = Jin.paper, onBackground = Jin.ink,
        surface = Jin.card, onSurface = Jin.ink,
        surfaceVariant = Jin.paperDeep, onSurfaceVariant = Jin.inkSoft,
        outline = Jin.hairline
    ) else lightColorScheme(
        primary = Jin.ember, onPrimary = Jin.white,
        primaryContainer = Jin.emberSoft, onPrimaryContainer = Jin.ember,
        background = Jin.paper, onBackground = Jin.ink,
        surface = Jin.card, onSurface = Jin.ink,
        surfaceVariant = Jin.paperDeep, onSurfaceVariant = Jin.inkSoft,
        outline = Jin.hairline
    )
    MaterialTheme(
        colorScheme = m3Scheme
    ) {
        val body: @Composable () -> Unit = {
            AppBody(
                tab = tab, overlay = overlay,
                novels = novels, novel = novel, chapters = chapters,
                settings = settings, connected = connected, loading = loading, err = err,
                importing = importing, importDone = importDone, importTotal = importTotal,
                importCurrent = importCurrent,
                onBooksChanged = {
                    // 改书名/封面/分组后，书架和阅读页拿到的书目一起更新
                    applyBooks()
                    novel?.let { n -> chapters = Library.chapters(n) }
                },
                onDetailVisible = { libDetailOpen = it },
                onOpenPages = { id ->
                    AppLog.i("nav", "切图页 $id")
                    overlay = Overlay.Pages(id, Library.imgPageSaved(id))
                },
                onTab = { t ->
                    AppLog.i("nav", "tab → ${t.label}")
                    tab = t; overlay = null
                    when (t) {
                        Tab.Shelf -> loadNovels()
                        Tab.Play -> applyBooks()
                        Tab.Stats -> Unit
                        Tab.Mine -> Unit
                    }
                },
                onOpenNovel = { n ->
                    AppLog.i("nav", "打开目录 $n")
                    novel = n
                    Prefs.put("lastNovel", n)
                    loadChapters(n)
                    overlay = Overlay.Chapters(n)
                },
                onOpenChapter = { n, idx -> openReader(n, idx) },
                onOpenDetail = { n ->
                    novel = n
                    Prefs.put("lastNovel", n)
                    loadChapters(n)
                    overlay = Overlay.Detail(n)
                },
                onSelectBook = { id ->
                    novel = id
                    Prefs.put("lastNovel", id)
                    chapters = Library.chapters(id)
                },
                onRefresh = { loadNovels() },
                onImport = { doImport() },
                // 授权文件夹后先进扫描弹窗：九宫格勾选要导入的书，不再整本直读
                onImportFolder = { openScan(Prefs.get("folderTree", "").isBlank()) },
                onRefreshFolder = { openScan(false) },
                // 授权过一次就直接重扫，别再弹系统选目录
                onScanFolder = { openScan(Prefs.get("folderTree", "").isBlank()) },
                onBack = { overlay = null },
                onSettings = { AppLog.i("nav", "打开全局设置面板"); showSettings = true },
                onSettingsChange = { s -> settings = s; saveSettings(s) },
                onAbout = { showAbout = true },
                onOpenMine = { tab = Tab.Mine; overlay = null }
            )
        }

        if (isDesktop) {
            DesktopShell(
                tab = tab, novel = novel, chapters = chapters, currentIndex = (overlay as? Overlay.Reader)?.index,
                connected = connected, error = err,
                onTab = { t -> tab = t; overlay = null },
                onChapter = { idx -> novel?.let { n -> openReader(n, idx) } },
                onRefresh = { loadNovels(); novel?.let { loadChapters(it) } }
            ) { body() }
        } else {
            MobileShell(
                // 拟物书架桌面自带地面和书，dock 不压上去（回经典书架才出来）
                tab = tab,
                showDock = overlay == null && !libDetailOpen && !scanOpen && !Chrome.hideDock && !ShelfChrome.hideDock &&
                    !(tab == Tab.Shelf && DeskMode.mode != "classic"),
                fullBleed = overlay is Overlay.Reader || overlay is Overlay.Pages ||
                    (tab == Tab.Shelf && DeskMode.mode != "classic"),
                onTab = { t -> tab = t; overlay = null },
                error = err, onRefresh = { loadNovels() }
            ) { body() }
        }

        // 全局护眼（外观页的「启用护眼模式」）：一层极淡暖色盖全站，压蓝光
        if (Skin.warm) {
            Box(Modifier.fillMaxSize().background(Color(0x16FFB36B)))
        }

        // 导入完成 / 失败的轻提示：底部居中胶囊，不拦截点击，2.2 秒自动消失
        if (toast.isNotEmpty()) {
            Box(
                Modifier.fillMaxSize().padding(bottom = 96.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                Surface(
                    color = Color(0xCC221E19),
                    shape = RoundedCornerShape(999.dp),
                    shadowElevation = 4.dp
                ) {
                    Text(
                        toast,
                        color = Color(0xFFFFFDF8),
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                    )
                }
            }
        }

        if (scanOpen) {
            // 哪几本已经在书库里：文件名或书名任一撞上就算已导入
            val have = remember(scanItems, novels) {
                val keys = HashSet<String>()
                runCatching { Library.books() }.getOrNull()?.forEach { b ->
                    if (b.src.isNotBlank()) keys.add(b.src.lowercase())
                    keys.add(cleanTitle(b.title).lowercase())
                }
                scanItems.filter { item ->
                    val byName = item.name.lowercase()
                    val byTitle = cleanTitle(item.name.substringBeforeLast('.')).lowercase()
                    byName in keys || byTitle in keys
                }.map { it.uri }.toSet()
            }
            ScanSheet(
                folder = scanFolder, items = scanItems, imported = have,
                selected = scanSel, busy = scanBusy, msg = scanMsg,
                onDismiss = { scanOpen = false; ScanCovers.clear() },
                onToggle = { uri -> scanSel = if (uri in scanSel) scanSel - uri else scanSel + uri },
                onSelectAll = { all -> scanSel = if (all) scanItems.map { it.uri }.toSet() - have else emptySet() },
                onImport = { withDupCheck(dupNamesOf(scanItems.filter { it.uri in scanSel }.map { it.name })) { m -> importScanned(m) } },
                onPickFolder = { openScan(true) },
                onRescan = { openScan(false) }
            )
        }

        // 扫描页/导入页是盖在最上面的整屏流程：这时候不许设置面板压上来
        if (showSettings && !scanOpen) {
            SettingsSheet(settings, onDismiss = { showSettings = false }) {
                settings = it; saveSettings(it)
            }
        }
        if (showAbout) {
            AboutDialog(onClose = { showAbout = false })
        }

        // 导入撞上书库里已有的书：先问合并还是另存副本
        if (dupAskNames.isNotEmpty() && dupAskRun != null) {
            val dupNames = dupAskNames
            MdDialog(
                title = "书库里已经有这本书",
                onDismiss = {
                    AppLog.i("import", "重复书询问：取消")
                    dupAskNames = emptyList(); dupAskRun = null
                },
                buttons = {
                    MdTextButton("取消") {
                        AppLog.i("import", "重复书询问：放弃")
                        dupAskNames = emptyList(); dupAskRun = null
                    }
                    MdTextButton("继续导入") { dupAskRun?.invoke(Library.DupMode.COPY) }
                    MdFilledButton("合并") { dupAskRun?.invoke(Library.DupMode.MERGE) }
                },
                content = {
                    Text(
                        (if (dupNames.size == 1) "《${dupNames.first()}》"
                        else "选中的 ${dupNames.size} 本（如 ${dupNames.first()}）") + "在书库里已经有一份。",
                        fontSize = 13.sp, color = Jin.ink, lineHeight = 20.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "合并：沿用原来那条记录，进度、书签、分组都接着用，正文按这次的文件重写。\n" +
                            "继续导入：另存一份，书名后加「（1）」，两条各自独立。",
                        fontSize = 12.sp, color = Jin.inkSoft, lineHeight = 19.sp
                    )
                }
            )
        }

        // 应用锁：冷启动先过这一关，底下照常组合但看不见也点不到
        if (Lock.locked) {
            LockScreen(onUnlock = { Lock.locked = false })
        }

        if (backHint) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                Box(
                    Modifier.padding(bottom = 92.dp)
                        .background(Color(0xE61F1D1A), RoundedCornerShape(999.dp))
                        .padding(horizontal = 18.dp, vertical = 9.dp)
                ) { Text("再滑一次退出", fontSize = 12.sp, color = Color(0xFFF6F1E7)) }
            }
        }
    }
}

// ───────────────────────────── 外壳 ─────────────────────────────

@Composable
fun MobileShell(
    tab: Tab,
    showDock: Boolean,
    onTab: (Tab) -> Unit,
    error: String,
    onRefresh: () -> Unit,
    fullBleed: Boolean = false,
    content: @Composable () -> Unit
) {
    // fullBleed：阅读页要自己把纸画到状态栏后面，这里就不能替系统栏留位
    // 系统栏让位一律按系统资源里的真实高度算（不用 WindowInsets）：
    // WindowInsets 在系统条临时显隐（沉浸式上滑、返回动画）时会来回变，
    // 整页内容就会跟着重排，看着就是「回首页高度跳一下 / 阅读页顶上先空一条」。
    // 顶上一律留一条状态栏高度：系统条藏起来时也留，内容就不会顶着屏幕最上沿；
    // 这个值不随系统条显隐变化，所以来回切页不会重排、也不会闪
    val d = LocalDensity.current
    // 状态栏高度 + 8dp：参考 App「阅读」的标题区就在状态栏下面再隔一小段，
    // 只留状态栏那一块还是显得顶得太紧
    val barTop = remember(d) { with(d) { statusBarHeightPx().toDp() } + 8.dp }
    val insetTopDp = if (fullBleed) 0.dp else barTop
    val insetBottomDp = if (fullBleed) 0.dp else barBottomDp()

    /* 液态玻璃要「看见玻璃底下压着什么」，所以把这一页的内容先画进一张离屏图层，
       玻璃再去采样它（参考项目 Kyant0/AndroidLiquidGlass 的 Backdrop 机制）。
       不支持 AGSL 的设备不录这一层，免得白花 GPU。 */
    val glassOk = remember { glassLensSupported() }
    val pageLayer = rememberGraphicsLayer()
    val pageBackdrop = remember(pageLayer) { PageBackdrop(pageLayer) }

    Box(Modifier.fillMaxSize().background(Jin.paper)) {
        // 全站界面背景图：白天/夜间各一张，按当前深浅模式取；没传就保留纸色底
        val uiBmp = remember(Skin.uiBg) { Skin.uiBg.let { if (it.isBlank()) null else loadImageAt(it) } }
        // 阅读页 / 3D 书架桌面走自有背景，不铺全站界面图
        if (!fullBleed && uiBmp != null) {
            Image(
                uiBmp, contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        // 内容铺满整屏：顶栏/底栏都是浮在内容之上的独立槽位（照参考 AppScaffold 结构），
        // 不再在内容后面垫不透挡条，也不在外壳里铺整幅渐变遮罩。
        CompositionLocalProvider(LocalPageBackdrop provides pageBackdrop) {
            Box(
                Modifier.fillMaxSize()
                    .padding(top = insetTopDp, bottom = insetBottomDp)
                    .then(
                        if (glassOk) Modifier
                            .onGloballyPositioned { pageBackdrop.coords = it }
                            .drawWithContent {
                                pageLayer.record(
                                    size = IntSize(size.width.toInt(), size.height.toInt())
                                ) { this@drawWithContent.drawContent() }
                                drawLayer(pageLayer)
                            }
                        else Modifier
                    )
            ) { content() }

            Box(
                Modifier.fillMaxSize().padding(bottom = insetBottomDp),
                contentAlignment = Alignment.BottomCenter
            ) {
                AnimatedVisibility(
                    visible = showDock && dockVisible(),
                    enter = slideInVertically(tween(240)) { it / 2 } + fadeIn(tween(200)),
                    exit = slideOutVertically(tween(200)) { it / 2 } + fadeOut(tween(150))
                ) { MobileDock(tab, onTab) }
            }
        }
    }
}

/** 状态栏真实高度（dp）：藏起来时按 0 算，和阅读页排版用的是同一个判定 */
@Composable
fun barTopDp(): androidx.compose.ui.unit.Dp {
    val bus = SettingsBus.version
    val d = LocalDensity.current
    return remember(bus, d) { if (hideStatusEffective()) 0.dp else with(d) { statusBarHeightPx().toDp() } }
}

/** 导航栏真实高度（dp） */
@Composable
fun barBottomDp(): androidx.compose.ui.unit.Dp {
    val bus = SettingsBus.version
    val d = LocalDensity.current
    return remember(bus, d) { if (hideNavEffective()) 0.dp else with(d) { navBarHeightPx().toDp() } }
}

@Composable
/** 底栏显示统一从这里读，外观页改完立刻生效 */
fun dockVisible(): Boolean {
    val bus = SettingsBus.version
    return Prefs.get("navDockShow", "true").toBoolean()
}

@Composable
fun MobileDock(tab: Tab, onTab: (Tab) -> Unit) {
    // 照参考项目 MainScreen 的 useFloatingBottomBar：贴底居中的一枚圆头胶囊条
    // （76dp/项 + 8dp，高 64dp，选中项只有 64×32 指示胶囊 + 常显 12sp 文字），
    // 不再是拉满整屏的一条白栏，也不是玻璃圆条。
    MdNavBar(
        items = Tab.entries.map { Triple(it.label, it, tab == it) },
        onSelect = { i -> onTab(Tab.entries[i]) }
    )
}

@Composable
private fun DockItem(t: Tab, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale = animateFloatAsState(if (pressed) 0.9f else 1f, tween(110), label = "dockScale")
    val tint = animateColorAsState(if (selected) Jin.ember else Jin.inkFaint, tween(160), label = "dockTint")
    Column(
        modifier.fillMaxHeight()
            .scale(scale.value)
            .clickable(interactionSource = source, indication = null, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(tabIcon(t), contentDescription = t.label, tint = tint.value, modifier = Modifier.size(23.dp))
        Spacer(Modifier.height(5.dp))
        Text(t.label, fontSize = 11.sp, color = tint.value)
    }
}

private fun tabIcon(t: Tab) = when (t) {
    Tab.Shelf -> Icons.Outlined.MenuBook
    // 原来是一枚光秃秃的三角（PlayArrow），放在书卷和人像中间看着像个播放器按钮；
    // 换成唱片/乐库那一枚，和「播放」这一页真正干的事对得上
    Tab.Play -> Icons.Outlined.LibraryMusic
    Tab.Stats -> Icons.Outlined.BarChart
    Tab.Mine -> Icons.Outlined.Person
}

/** 编辑操作条里的一格：一枚居中文字钮，和 dock 同宽同材质，只矮一档 */
@Composable
private fun EditBarAction(
    label: String, active: Boolean, modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier.fillMaxHeight().clickable(
            interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick
        ),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center) {
            Text(
                label, fontSize = 12.5.sp, maxLines = 1,
                color = if (active) Jin.ember else Jin.inkSoft,
                fontWeight = if (active) FontWeight.Medium else FontWeight.Normal
            )
        }
    }
}



@Composable
fun DesktopShell(
    tab: Tab,
    novel: String?,
    chapters: List<ChapterInfo>,
    currentIndex: Int?,
    connected: Boolean,
    error: String,
    onTab: (Tab) -> Unit,
    onChapter: (Int) -> Unit,
    onRefresh: () -> Unit,
    content: @Composable () -> Unit
) {
    Row(Modifier.fillMaxSize().background(Jin.paper)) {
        Column(Modifier.width(Jin.sideWidth).fillMaxHeight().background(Jin.paperDeep)) {
            // 品牌
            Row(
                Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(24.dp).background(Jin.ember, RoundedCornerShape(5.dp)),
                    contentAlignment = Alignment.Center
                ) { Text("悦", color = Jin.white, fontSize = 13.sp, fontFamily = FontFamily.Serif) }
                Spacer(Modifier.width(10.dp))
                Text("悦听", fontFamily = FontFamily.Serif, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Jin.ink)
            }
            // 导航
            Tab.entries.forEach { t ->
                val sel = tab == t
                Row(
                    Modifier.fillMaxWidth().height(42.dp)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onTab(t) }
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.width(3.dp).height(18.dp)
                            .background(if (sel) Jin.ember else Color.Transparent, RoundedCornerShape(2.dp))
                    )
                    Spacer(Modifier.width(9.dp))
                    Icon(tabIcon(t), contentDescription = t.label, tint = if (sel) Jin.ember else Jin.inkSoft,
                        modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(9.dp))
                    Text(t.label, fontSize = 14.sp, color = if (sel) Jin.ember else Jin.ink)
                }
            }
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Jin.hairline))
            Spacer(Modifier.height(10.dp))

            // 章节目录
            Text(
                cleanTitle(novel ?: "未选择书"), fontSize = 12.sp, color = Jin.inkFaint,
                modifier = Modifier.padding(horizontal = 23.dp, vertical = 6.dp),
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                items(chapters) { c ->
                    val sel = currentIndex == c.index
                    Row(
                        Modifier.fillMaxWidth()
                            .background(if (sel) Jin.emberSoft else Color.Transparent)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                onChapter(c.index)
                            }
                            .padding(start = 23.dp, end = 16.dp, top = 9.dp, bottom = 9.dp)
                    ) {
                        Text(
                            c.title, fontSize = 13.sp, color = if (sel) Jin.ember else Jin.ink,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
                        )
                        Text(fmtCharsShort(c.chars), fontSize = 11.sp, color = Jin.inkFaint)
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Jin.hairline))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusDot(connected, if (connected) "已连接 · ${Api.baseUrl.substringAfter("//")}" else "未连接")
                Spacer(Modifier.weight(1f))
                Icon(
                    Icons.Default.Refresh, contentDescription = "刷新", tint = Jin.inkFaint,
                    modifier = Modifier.size(18.dp).clickable { onRefresh() }
                )
            }
        }
        Box(Modifier.weight(1f).fillMaxHeight()) { content() }
    }
}

// ── 书架 ↔ 详情页封面共享元素转场 ──────────────────────────────────────────
internal val LocalAppSharedScope = compositionLocalOf<SharedTransitionScope?> { null }
internal val LocalAppAnimatedScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun Modifier.sharedBookCover(bookId: String): Modifier {
    val shared = LocalAppSharedScope.current
    val animated = LocalAppAnimatedScope.current
    if (shared == null || animated == null) return this
    return with(shared) {
        this@sharedBookCover.sharedBounds(
            sharedContentState = rememberSharedContentState("cover:$bookId"),
            animatedVisibilityScope = animated,
            resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(ContentScale.Fit, Alignment.Center),
            boundsTransform = CoverBoundsTransform
        )
    }
}

/** 封面位形插值：500ms 缓出曲线，起步即动、收尾渐停，去掉弹簧惯性带来的起步一顿 */
private object CoverBoundsTransform : BoundsTransform {
    override fun createAnimationSpec(from: Rect, to: Rect): FiniteAnimationSpec<Rect> =
        tween(durationMillis = 500, easing = FastOutSlowInEasing)
}

/** 开关统一配色：关闭态轨道给可见浅底，避免只剩一枚灰圆球（CMP 默认 unchecked 轨道偏透） */
@Composable
private fun appSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = Jin.white,
    checkedTrackColor = Jin.ember,
    uncheckedThumbColor = Color(0xFFD8D2C6),
    uncheckedTrackColor = Jin.ink.copy(alpha = 0.12f),
    uncheckedBorderColor = Color.Transparent
)

// ───────────────────────────── 内容分发 ─────────────────────────────

@Composable
fun AppBody(
    tab: Tab,
    overlay: Overlay?,
    novels: List<NovelInfo>,
    novel: String?,
    chapters: List<ChapterInfo>,
    settings: ReaderSettings,
    connected: Boolean,
    loading: Boolean,
    err: String,
    importing: Boolean = false,
    importDone: Int = 0,
    importTotal: Int = 0,
    importCurrent: String = "",
    onTab: (Tab) -> Unit,
    onOpenNovel: (String) -> Unit,
    onOpenChapter: (String, Int) -> Unit,
    onSelectBook: (String) -> Unit = {},
    onOpenPages: (String) -> Unit = {},
    onRefresh: () -> Unit,
    onImport: () -> Unit,
    onImportFolder: () -> Unit = {},
    onRefreshFolder: () -> Unit = {},
    onScanFolder: () -> Unit = {},
    onBack: () -> Unit,
    onOpenDetail: (String) -> Unit,
    onSettings: () -> Unit,
    onSettingsChange: (ReaderSettings) -> Unit,
    onAbout: () -> Unit,
    onOpenMine: () -> Unit = {},
    onBooksChanged: () -> Unit = {},
    onDetailVisible: (Boolean) -> Unit = {}
) {
    SharedTransitionLayout {
    CompositionLocalProvider(LocalAppSharedScope provides this) {
    AnimatedContent(
        targetState = overlay,
        transitionSpec = {
            if (targetState != null) {
                (slideInHorizontally(tween(260)) { it / 5 } + fadeIn(tween(220))) togetherWith fadeOut(tween(140))
            } else {
                fadeIn(tween(260)) togetherWith (slideOutHorizontally(tween(300)) { it / 5 } + fadeOut(tween(280)))
            }
        },
        label = "page"
    ) { o ->
    CompositionLocalProvider(LocalAppAnimatedScope provides this) {
    when (o) {
        is Overlay.Chapters -> ChaptersPage(
            novel = o.novel, chapters = chapters, onBack = onBack,
            onOpen = { idx -> onOpenChapter(o.novel, idx) }
        )

        is Overlay.Reader -> {
            // 进来只做淡入，不再把整页缩到 0.93：缩放着进来时纸面盖不满，
            // 顶上就会先露出一条底色，看着就是「阅读页上面空一下」再弹满
            var entered by remember(o) { mutableStateOf(false) }
            LaunchedEffect(o) { entered = true }
            // 阅读层延后到封面走到约三成处再淡入，与封面交叉淡出；不再让封面图一路放大到底
            val ease by animateFloatAsState(if (entered) 1f else 0f,
                tween(300, delayMillis = 140, easing = FastOutSlowInEasing))
            Box(Modifier.fillMaxSize().background(Jin.paper)) {
                Box(Modifier.fillMaxSize().graphicsLayer { alpha = ease }) {
                    ReaderScreen(
                        bookId = o.novel, index = o.index, chapters = chapters, settings = settings,
                        onBack = onBack, onOpenSettings = onSettings,
                        onGo = { idx -> onOpenChapter(o.novel, idx) },
                        onTheme = { t -> onSettingsChange(settings.copy(theme = t)) },
                        onOpenPages = { onOpenPages(o.novel) },
                        onSettingsChange = onSettingsChange
                    )
                }
            }
        }

        is Overlay.Pages -> ImgBookScreen(id = o.novel, startIndex = o.index, onBack = onBack)

        is Overlay.Detail -> BookDetailRoute(
            id = o.novel,
            onBack = onBack,
            onOpenChapter = onOpenChapter,
            onBooksChanged = onBooksChanged
        )

        is Overlay.Mine -> MinePage(
            novel = novel, chapters = chapters, connected = connected,
            onAbout = onAbout, onSettings = onSettings, onScanFolder = onScanFolder,
            onOpenChapter = { n, idx -> onOpenChapter(n, idx) }
        )

        null -> when (tab) {
            Tab.Shelf -> if (DeskMode.mode == "classic") {
                LibraryPage(
                    novels = novels, novel = novel, chapters = chapters,
                    loading = loading, connected = connected,
                    importing = importing, importDone = importDone, importTotal = importTotal,
                    importCurrent = importCurrent,
                    onRefresh = onRefresh, onImport = onImport, onImportFolder = onImportFolder,
                    onRefreshFolder = onRefreshFolder, onOpen = onOpenNovel,
                    onDetail = { n -> onOpenDetail(n) },
                    onContinue = { n, idx -> onOpenChapter(n, idx) },
                    onBooksChanged = onBooksChanged,
                    onDetailVisible = onDetailVisible,
                    onOpenMine = onOpenMine
                )
            } else {
                ShelfDeskHost(
                    novels = novels,
                    onOpen = { id, idx -> onOpenChapter(id, idx) },
                    onClassic = { DeskMode.toClassic() },
                    onAdd = onImport,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Tab.Play -> PlayPage(
                onOpenChapter = { n, idx -> onOpenChapter(n, idx) }
            )

            Tab.Stats -> StatsPage(
                novels = novels, novel = novel, chapters = chapters,
                onContinue = { n, idx -> onOpenChapter(n, idx) }
            )

            Tab.Mine -> MinePage(
                novel = novel, chapters = chapters, connected = connected,
                onAbout = onAbout, onSettings = onSettings, onScanFolder = onScanFolder,
                onOpenChapter = { n, idx -> onOpenChapter(n, idx) }
            )
        }
    }
        // 全屏听书页：淡入淡出叠在阅读页之上；退出不打断朗读。
        AnimatedVisibility(
            visible = ListenUi.open,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(160))
        ) {
            ListenPage(onClose = { ListenUi.open = false })
        }
    }
    }
    }
    }
}

// ───────────────────────────── 阅读区：书架 ─────────────────────────────

// ── 书架页状态全收进一个对象 ──
// 这些原来散在 LibraryPage 里当局部变量，方法被压到 239 个寄存器，
// 手机上的 ART 校验器嫌它太大，直接把整个 AppKt 类拒了（java.lang.VerifyError）。
// 收进对象以后 LibraryPage 只剩一个局部，真正画界面的活拆给几个小函数去做。
private class LibUi {
    var layout by mutableStateOf(Prefs.get("shelfLayout", "grid"))
    var gcols by mutableStateOf(Prefs.get("gridCols", "2").toIntOrNull()?.coerceIn(2, 3) ?: 2)
    // 书架无限循环已撤：总库就那么点书，滑到头就是到头，不再首尾相接
    var loop by mutableStateOf(false)
    var menu by mutableStateOf(false)
    // 窄菜单点开的二级是哪一页："" 没有 · "layout" 布局设置 · "add" 添加与书单
    var menuSheet by mutableStateOf("")
    // 书架分组（全部 / 在读 / 已读完）：菜单和右上三横钮改的都是这一处
    var filter by mutableStateOf(Library.shelfFilter())
    var shelfF by mutableStateOf(0f)
    var libVer by mutableStateOf(0)
    var editMode by mutableStateOf(false)
    var selBooks by mutableStateOf(setOf<String>())
    var selGroups by mutableStateOf(setOf<String>())
    var infoId by mutableStateOf<String?>(null)
    var detailId by mutableStateOf<String?>(null)
    var openFolder by mutableStateOf<String?>(null)
    var askGroup by mutableStateOf(false)
    var askNewGroup by mutableStateOf(false)
    var afterNewGroup by mutableStateOf(false)
    var askDelGroup by mutableStateOf<String?>(null)
    var delConfirm by mutableStateOf(setOf<String>())
    var infoTip by mutableStateOf("")
    var dedupeGroups by mutableStateOf<List<List<LibBook>>>(emptyList())
    var defCoverSheet by mutableStateOf(false)
    var defCoverTick by mutableStateOf(0)
    // 顶栏搜索：点放大镜把圆钮拉长成胶囊，只搜书目（书名 / 作者），不翻正文
    var searchOpen by mutableStateOf(false)
    var sQ by mutableStateOf("")
}

/** 书目匹配：书名或作者命中，就留在结果里。作者存在 LibBook 上，不在 NovelInfo 上 */
private fun shelHit(n: NovelInfo, q: String, libMap: Map<String, LibBook>): Boolean {
    if (q.isEmpty()) return true
    if (n.title.contains(q, ignoreCase = true)) return true
    val a = libMap[n.id]?.author ?: ""
    return a.contains(q, ignoreCase = true)
}

@Composable
fun LibraryPage(
    novels: List<NovelInfo>,
    novel: String?,
    chapters: List<ChapterInfo>,
    loading: Boolean,
    connected: Boolean = false,
    importing: Boolean = false,
    importDone: Int = 0,
    importTotal: Int = 0,
    importCurrent: String = "",
    onRefresh: () -> Unit,
    onImport: () -> Unit,
    onImportFolder: () -> Unit = {},
    onRefreshFolder: () -> Unit = {},
    onOpen: (String) -> Unit,
    onDetail: (String) -> Unit,
    onContinue: (String, Int) -> Unit,
    onBooksChanged: () -> Unit = {},
    onDetailVisible: (Boolean) -> Unit = {},
    onOpenMine: () -> Unit = {}
) {
    val ui = remember { LibUi() }
    LibScreen(
        ui = ui, novels = novels, novel = novel, loading = loading, connected = connected,
        importing = importing, importDone = importDone, importTotal = importTotal,
        importCurrent = importCurrent,
        onRefresh = onRefresh, onImport = onImport, onImportFolder = onImportFolder,
        onRefreshFolder = onRefreshFolder, onOpen = onOpen, onDetail = onDetail, onContinue = onContinue,
        onBooksChanged = onBooksChanged, onDetailVisible = onDetailVisible, onOpenMine = onOpenMine
    )
}

@Composable
private fun LibScreen(
    ui: LibUi, novels: List<NovelInfo>, novel: String?, loading: Boolean, connected: Boolean,
    importing: Boolean, importDone: Int, importTotal: Int,
    importCurrent: String,
    onRefresh: () -> Unit, onImport: () -> Unit, onImportFolder: () -> Unit, onRefreshFolder: () -> Unit,
    onOpen: (String) -> Unit, onDetail: (String) -> Unit, onContinue: (String, Int) -> Unit,
    onBooksChanged: () -> Unit, onDetailVisible: (Boolean) -> Unit, onOpenMine: () -> Unit = {}
) {
    val scrollState = rememberScrollState()
    // 上滑联动：滚动 0→48dp 内，大标题淡出、导航遮罩渐入（0=顶部展开态，1=收缩导航态）
    val collapse = with(LocalDensity.current) {
        (scrollState.value / 48.dp.toPx()).coerceIn(0f, 1f)
    }
    val pageScope = rememberCoroutineScope()
    // 每本书格子的 window top（px），由格子回写；点开书瞬间取它换算内容内偏移 bookTop
    val bookPos = remember { mutableStateMapOf<String, Float>() }
    // 视口容器在 window 中的 top，用于把格子 window 坐标换算成滚动内容内偏移
    var containerTop by remember { mutableFloatStateOf(0f) }
    var containerH by remember { mutableFloatStateOf(0f) }
    val padPx = with(LocalDensity.current) { 24.dp.toPx() }
    // 离开书架时记录的滚动偏移，本组合只恢复一次；避免定位 effect 重跑时把已滚好的位置反复拉回
    var scrollRestored by remember { mutableStateOf(false) }
    // 已完成落位的书：同一本书返回后只自动校正一次，落位后即锁死，后续坐标刷新 / 手动滚动不再介入
    var locatedId by remember { mutableStateOf("") }
    // 返回书架后，若被点的书因重排跑到视口外，按点开瞬间记录的 bookTop 把它滚进可见区；
    // 对照 Lumi BookshelfScreen 的 closingBookId + visibleItemsInfo + scrollToItem 定位。
    // 位置在点开书时就记到 ShelfState.bookTop，返回后不再重新测 window 坐标反推；
    // 视口、maxValue 未就绪就等下一帧，不强行滚到顶部。
    val shelfLastId = ShelfState.lastId
    LaunchedEffect(novels, shelfLastId, containerTop, containerH) {
        // 先恢复离开书架时的滚动位置，再在恢复后的偏移上判断目标格是否在视口内，避免两次 scrollTo 互相覆盖
        if (!scrollRestored) {
            if (ShelfState.scroll > 0) scrollState.scrollTo(ShelfState.scroll)
            scrollRestored = true
        }
        val id = shelfLastId
        if (id.isBlank()) return@LaunchedEffect
        // 目标书已不在当前书库（被删 / 被分组筛选隐藏）：放弃定位，不拿残留坐标去滚
        if (novels.none { it.id == id }) return@LaunchedEffect
        // 已落位：后续 bookPos 刷新、用户手动滚动都不再介入
        if (locatedId == id) return@LaunchedEffect
        if (containerH <= 0f || containerTop <= 0f) return@LaunchedEffect
        val max = runCatching { scrollState.maxValue }.getOrDefault(0)
        if (max <= 0f) return@LaunchedEffect
        // 非书架入口（书签 / 继续阅读 / 导入）没记 bookTop：只恢复滚动，不校正位置，避免被拉回顶部
        val bookTop = ShelfState.bookTop
        if (bookTop <= 0f) { locatedId = id; return@LaunchedEffect }
        val cur = scrollState.value
        val inView = bookTop >= cur + 8f && bookTop <= cur + containerH - 8f
        if (inView) { locatedId = id; return@LaunchedEffect }
        val target = (bookTop - padPx).toInt().coerceIn(0, max)
        AppLog.i("shelf", "定位回书架书 $id bookTop=${bookTop.toInt()} cur=${cur} h=${containerH.toInt()} → scroll $target")
        scrollState.scrollTo(target)
        // 校正一次即锁死，不等下一帧测量再判，避免滚动中坐标未稳反复滚
        locatedId = id
    }
    val shelfIdx = novels.let { ns ->
        if (ns.isEmpty()) 0 else ((ui.shelfF.roundToInt() % ns.size) + ns.size) % ns.size
    }
    val sel = novels.getOrNull(shelfIdx)

    // 详情页开着时通知外层把 dock 收起来
    LaunchedEffect(ui.detailId) {
        onDetailVisible(ui.detailId != null)
    }

    // 搜索框展开、或 ⋮ 菜单 / 二级面板开着时，底部 dock 跟着让开，不再压在列表上
    LaunchedEffect(ui.searchOpen, ui.menu, ui.menuSheet) {
        ShelfChrome.hideDock = ui.searchOpen || ui.menu || ui.menuSheet.isNotEmpty()
    }
    // 离开书架这一页就把标记放回去，免得切到别的 tab 时 dock 还躲着
    DisposableEffect(Unit) { onDispose { ShelfChrome.hideDock = false } }

    val libMap = remember(ui.libVer, novels) { Library.books().associateBy { it.id } }
    val allGroups = remember(ui.libVer, novels) { Library.groups() }
    val groupedIds = remember(libMap) { libMap.values.filter { it.group.isNotBlank() }.map { it.id }.toSet() }
    val looseBooks = novels.filter { it.id !in groupedIds }

    // 顶栏搜索：只筛书目（书名 / 作者），点开一本就收起
    val sKey = ui.sQ.trim()
    val searching = ui.searchOpen && sKey.isNotEmpty()
    val hitIds = remember(sKey, ui.searchOpen, novels, libMap) {
        if (!searching) null else novels.filter { shelHit(it, sKey, libMap) }.map { it.id }.toSet()
    }
    val shownLoose = if (hitIds == null) looseBooks else looseBooks.filter { it.id in hitIds }
    val shownGroups = if (hitIds == null) allGroups else allGroups.filter { g ->
        runCatching { Library.booksIn(g.id) }.getOrDefault(emptyList()).any { it.id in hitIds }
    }
    // 搜索 / 分组切换后，不再渲染的格子其旧 top 会残留在 bookPos 里；清掉不可见条目，避免脏坐标污染定位
    LaunchedEffect(shownLoose, shownGroups) {
        val visible = HashSet<String>()
        shownLoose.forEach { visible.add(it.id) }
        shownGroups.forEach { g ->
            visible.add(g.id)
            runCatching { Library.booksIn(g.id) }.getOrDefault(emptyList()).forEach { visible.add(it.id) }
        }
        bookPos.keys.toList().forEach { k -> if (k !in visible) bookPos.remove(k) }
    }
    val closeSearch = { ui.searchOpen = false; ui.sQ = "" }

    fun afterChange() { ui.libVer++; onBooksChanged() }

    // 不循环时把页码夹在本数里，循环时随便转
    fun clampF(v: Float): Float =
        if (ui.loop) v else v.coerceIn(0f, (novels.size - 1).coerceAtLeast(0).toFloat())

    LaunchedEffect(novels, novel) {
        val i = novels.indexOfFirst { it.id == novel }
        if (i >= 0 && kotlin.math.abs(ui.shelfF - i) > 0.02f) ui.shelfF = clampF(i.toFloat())
    }

    LaunchedEffect(novels) {
        // 封面一本一本拉：先拉正中那本，让用户在第一个可交互的帧就看到封面；
        // 剩下的三本一组并行解（解码本身在 Default 线程），别在冷启动那一下串着等六次
        val t0 = nowMillis()
        val cur = novels.firstOrNull { it.id == novel }
        if (cur != null && cur.hasCover) Covers.ensure(cur.id)
        var done = if (cur != null && cur.hasCover) 1 else 0
        val rest = novels.filter { it.hasCover && it.id != cur?.id }
        done += rest.size
        rest.chunked(3).forEach { group ->
            coroutineScope {
                group.forEach { n -> launch { Covers.ensure(n.id) } }
            }
        }
        AppLog.i("shelf", "封面预热 ${done} 本 用时 ${nowMillis() - t0}ms")
    }

    // 长按一本书 → 书籍详情：封面、书籍信息、目录，底部「删除书籍 / 阅读」
    val dBook = ui.detailId?.let { Library.book(it) }
    if (dBook != null) {
        BookDetailPage(
            book = dBook,
            onBack = { ui.detailId = null },
            onRead = { idx -> onContinue(dBook.id, idx) },
            onEditInfo = { ui.detailId = null; ui.infoId = dBook.id },
            onDelete = {
                Library.deleteBook(dBook.id)
                Covers.map.remove(dBook.id)
                Covers.tint.remove(dBook.id)
                ui.detailId = null
                afterChange()
            },
            onShelfChanged = { afterChange() }
        )
        return
    }

    Column(Modifier.fillMaxSize()) {
        // 顶上这行「书架 N 本 ⋮」绝对定位钉住，底下无论怎么滚它都不动
        LibTopRow(
            ui = ui, collapse = collapse,
            importing = importing, done = importDone, total = importTotal,
            current = importCurrent
        )
        Box(
            Modifier.fillMaxSize()
                .padding(horizontal = if (isDesktop) 44.dp else 16.dp)
                .clipToBounds()
                .onGloballyPositioned { cp ->
                    containerTop = cp.boundsInWindow().top
                    containerH = cp.size.height.toFloat()
                }
                // 搜索展开时，点列表的空白处（没点到书）就把搜索框收回去：
                // 书自己的点击会先把事件吃掉，所以这里只接到「落空」的那些点
                .pointerInput(ui.searchOpen) {
                    if (ui.searchOpen) detectTapGestures { closeSearch() }
                }
        ) {
            Column(
                Modifier.fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(top = if (isDesktop) 4.dp else 8.dp, bottom = if (isDesktop) 24.dp else 116.dp)
            ) {
                if (hitIds != null && shownLoose.isEmpty() && shownGroups.isEmpty()) {
                    Spacer(Modifier.height(18.dp))
                    Text("没有书名或作者对得上的书，换个词试试", fontSize = 12.sp, color = Jin.inkFaint)
                } else {
                    LibListBlock(
                        ui = ui, novels = novels, looseBooks = shownLoose,
                        allGroups = shownGroups, libMap = libMap,
                        searchKey = sKey, searching = hitIds != null,
                        onBookPos = { id, top -> bookPos[id] = top },
                        onContinue = { id, ch ->
                            closeSearch()
                            ShelfState.scroll = scrollState.value
                            ShelfState.bookTop = (bookPos[id] ?: 0f) - containerTop + scrollState.value
                            ShelfState.lastId = id
                            locatedId = ""
                            onContinue(id, ch)
                        },
                        afterChange = { afterChange() },
                        onDetail = { id ->
                            ShelfState.scroll = scrollState.value
                            ShelfState.bookTop = (bookPos[id] ?: 0f) - containerTop + scrollState.value
                            ShelfState.lastId = id
                            locatedId = ""
                            onDetail(id)
                        },
                        onAdd = onImport
                    )
                }
                Spacer(Modifier.height(26.dp))
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("「有些故事，", fontFamily = FontFamily.Serif, fontSize = 15.sp, color = Jin.inkSoft)
                    Text("只有被写下，才会真正发生。」", fontFamily = FontFamily.Serif, fontSize = 15.sp, color = Jin.inkSoft)
                    Spacer(Modifier.height(14.dp))
                    Box(Modifier.width(26.dp).height(1.dp).background(Jin.hairline))
                    Spacer(Modifier.height(10.dp))
                    Text("A STORY A DAY KEEPS THE DARKNESS AWAY.", fontSize = 9.sp, color = Jin.inkFaint,
                        letterSpacing = 1.2.sp)
                }
            }

            // 编辑入口已挪到「书籍列表」标题行右侧（见 LibListBlock）；
            // 这里只留编辑态动作条：默认不显示，点编辑后才在 dock 上方弹出。
            // 编辑态动作条：绝对定位浮在 dock 上方，与 dock 同宽、同材质，高度只矮 1/5。
            // 列表本身不动（不挤占、不插两行按钮），点列表照样选书
            // 编辑态动作条：默认不显示，点编辑后才在 dock 上方弹出；抽成独立组件
            if (ui.editMode && !ui.searchOpen) {
                LibEditBar(
                    ui = ui, shownLoose = shownLoose, shownGroups = shownGroups,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 104.dp)
                )
            }
        }
    }

    LibMenuDialog(
        ui = ui, onImport = onImport, onImportFolder = onImportFolder,
        onRefreshFolder = onRefreshFolder, onBooksChanged = onBooksChanged, onRefresh = onRefresh,
        onOpenMine = onOpenMine
    )
    LibManageDialogs(
        ui = ui, novels = novels, allGroups = allGroups, libMap = libMap,
        onOpenBook = onOpen, onDetailBook = onDetail, afterChange = { afterChange() }
    )
    // 搜索框展开时，系统返回先把它收回去，别一下退到别的页
    PlatformBackHandler(enabled = ui.searchOpen) { closeSearch() }
}

/** 书架编辑态动作条：全选/分组/移入/删除/完成，选中集合与提示语都挂在 ui 上 */
@Composable
private fun LibEditBar(
    ui: LibUi,
    shownLoose: List<NovelInfo>,
    shownGroups: List<LibGroup>,
    modifier: Modifier
) {
    val allBookIds = remember(ui.libVer, shownLoose, shownGroups) {
        (shownLoose.map { it.id } + shownGroups.flatMap { g ->
            runCatching { Library.booksIn(g.id) }.getOrDefault(emptyList()).map { it.id }
        }).toSet()
    }
    val allGroupIds = remember(shownGroups) { shownGroups.map { it.id }.toSet() }
    val everythingOn = allBookIds.isNotEmpty() &&
        ui.selBooks.containsAll(allBookIds) && ui.selGroups.containsAll(allGroupIds)
    val nSel = ui.selBooks.size + ui.selGroups.size
    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (ui.infoTip.isNotBlank()) {
            Text(
                ui.infoTip, fontSize = 11.sp, color = Jin.ember,
                modifier = Modifier.padding(bottom = 6.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Jin.card.copy(alpha = 0.92f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
        GlassSurface(
            shape = RoundedCornerShape(24.dp), shadow = 14.dp,
            modifier = Modifier.width(dockBarWidth(3)).height(DockBarH * 0.8f)
        ) {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                EditBarAction(
                    if (everythingOn) "取消" else "全选",
                    active = nSel > 0, modifier = Modifier.weight(1f)
                ) {
                    if (everythingOn) { ui.selBooks = emptySet(); ui.selGroups = emptySet() }
                    else { ui.selBooks = allBookIds; ui.selGroups = allGroupIds }
                    AppLog.i("shelf", "编辑条${if (everythingOn) "取消全选" else "全选"}：${ui.selBooks.size} 本 / ${ui.selGroups.size} 组")
                }
                EditBarAction("分组", false, Modifier.weight(1f)) {
                    ui.askNewGroup = true
                    ui.afterNewGroup = ui.selBooks.isNotEmpty()
                }
                EditBarAction("移入", false, Modifier.weight(1f)) {
                    if (ui.selBooks.isEmpty()) ui.infoTip = "先选书再移入分组" else ui.askGroup = true
                }
                EditBarAction("删除", false, Modifier.weight(1f)) {
                    if (ui.selGroups.isNotEmpty()) ui.askDelGroup = ui.selGroups.first()
                    else if (ui.selBooks.isNotEmpty()) ui.delConfirm = ui.selBooks
                    else ui.infoTip = "先点一下要删的书或分组，再按删除"
                }
                EditBarAction("完成", true, Modifier.weight(1f)) {
                    ui.editMode = false
                    ui.selBooks = emptySet(); ui.selGroups = emptySet()
                    ui.infoTip = ""
                }
            }
        }
    }
}

@Composable
private fun LibTopRow(
    ui: LibUi,
    collapse: Float,
    importing: Boolean = false,
    done: Int = 0,
    total: Int = 0,
    current: String = "",
) {
    val side = if (isDesktop) 44.dp else 16.dp
    val topPad = if (isDesktop) 30.dp else 6.dp
    val barH = 56.dp
    val roundBtn = 40.dp
    // 与二级页 TopBarGlass 同款：页面底色实心段 + 尾带向下渐隐，色面用 paper 不压白/黑块
    val bus = SettingsBus.version
    val barAlpha = (Prefs.get("menuAlpha", "100").toIntOrNull() ?: 100).coerceIn(45, 100) / 100f
    val bandColor = Jin.paper
    val topBrush = Brush.verticalGradient(
        0f to bandColor.copy(alpha = barAlpha),
        0.55f to bandColor.copy(alpha = barAlpha),
        1f to bandColor.copy(alpha = 0f)
    )
    // 胶囊就是那颗放大镜圆钮本身：同一个形状（圆 → 长条两端半圆），只改宽度和位置，
    // 所以点开时是「这颗钮自己变长」，不是再叠一层搜索条上去
    val pill = RoundedCornerShape(percent = 50)
    BoxWithConstraints(
        Modifier.fillMaxWidth()
            .background(topBrush)
            .padding(start = side, end = side)
            .padding(top = topPad)
    ) {
        val fullW = maxWidth
        val open = ui.searchOpen
        val ease = CubicBezierEasing(0.22f, 0.86f, 0.2f, 1f)
        val w by animateDpAsState(
            targetValue = if (open) fullW else roundBtn,
            animationSpec = tween(220, easing = ease), label = "搜索框宽度"
        )
        // 收起时搜索钮缩回右边，与 ⋮ 之间留 26dp（两颗圆钮要拉得开，不挤在一起）；展开时顶到行首
        val x by animateDpAsState(
            targetValue = if (open) 0.dp else (fullW - roundBtn * 2 - 26.dp),
            animationSpec = tween(220, easing = ease), label = "搜索框左移"
        )
        val chrome by animateFloatAsState(
            targetValue = if (open) 0f else 1f,
            animationSpec = tween(140), label = "标题与更多淡出"
        )
        // 宽度没长到接近满行之前，里面什么都不挂（尤其不挂输入框），
        // 否则刚点放大镜那一瞬，光标会在小圆钮里先冒出来。长开了再装输入框、再取焦点。
        val wide = w >= fullW * 0.92f

        // 滚动收缩态的导航遮罩：随 collapse 渐入的纸色实色条，盖住下方穿过的封面
        Box(
            Modifier.fillMaxWidth().height(barH)
                .background(Jin.paper.copy(alpha = collapse * barAlpha))
        )

        // 照参考 GlassTopAppBar：标题在左、右侧动作钮在同一行，不再上下叠两行。
        // 搜索胶囊单独浮在这行上面（绝对定位），这样它长成整行时不吃标题与 ⋮ 的占位，
        // 也不会把整行挤出屏幕右边
        Box(Modifier.fillMaxWidth().height(barH)) {
            Row(
                Modifier.fillMaxWidth().height(barH),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "书架",
                            fontSize = (40 + (11 - 40) * collapse).sp,
                            fontWeight = FontWeight(800),
                            letterSpacing = (-1).sp,
                            color = Jin.ink,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.alpha(chrome * (1f - collapse))
                        )
                        Spacer(Modifier.width(10.dp))
                        ImportingCapsule(importing, done, total, current)
                    }
                }
                // 全部折叠进这一颗 ⋮：本机书库、导入、整理、同步都在里面
                Box(
                    Modifier.alpha(chrome)
                        .size(roundBtn)
                        .clip(pill)
                        .background(Jin.card)
                        .clickable {
                            // 搜索开着的时候点这颗 ⋮，先把搜索收起，别直接弹菜单
                            if (open) { ui.sQ = ""; ui.searchOpen = false } else { ui.menu = true; ui.menuSheet = "" }
                        },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Default.MoreVert, contentDescription = "书库菜单", tint = Jin.inkSoft,
                    modifier = Modifier.size(20.dp)) }
            }

            // 搜索胶囊（收起是圆钮，展开是长条）
            val fr = remember { FocusRequester() }
            LaunchedEffect(open, wide) {
                if (open && wide) {
                    // 等输入框这一帧挂上去再要焦点；宽度没长开时上面根本不组合它
                    delay(40)
                    runCatching { fr.requestFocus() }
                    AppLog.i("search", "展开书目搜索（书名 / 作者）")
                }
            }
            Box(
                Modifier
                    .offset(x = x)
                    .align(Alignment.Center)
                    .height(if (open) barH else roundBtn)
                    .width(w)
                    .clip(pill)
                    .background(Jin.card)
                    .clickable(
                        enabled = !open,
                        interactionSource = remember { MutableInteractionSource() }, indication = null
                    ) { ui.searchOpen = true },
                contentAlignment = Alignment.CenterStart
            ) {
                    if (!open || !wide) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Search, contentDescription = "搜索", tint = Jin.inkSoft,
                                modifier = Modifier.size(20.dp))
                        }
                    } else {
                        Row(
                            Modifier.fillMaxSize().padding(start = 13.dp, end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.Search, contentDescription = null, tint = Jin.inkSoft,
                                modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(9.dp))
                    // 输入框、光标、提示字共用一份行高，量出来的高度一致，
                    // 光标就和提示字、放大镜在同一根水平中线上，不再一高一低
                    val fieldStyle = TextStyle(fontSize = 14.sp, color = Jin.ink, lineHeight = 22.sp)
                    Box(Modifier.weight(1f).height(22.dp), contentAlignment = Alignment.CenterStart) {
                        if (ui.sQ.isEmpty()) {
                            Text(
                                "搜书名、作者", style = fieldStyle,
                                color = Jin.inkFaint, maxLines = 1
                            )
                        }
                        BasicTextField(
                            value = ui.sQ,
                            onValueChange = { ui.sQ = it },
                            singleLine = true,
                            textStyle = fieldStyle,
                            cursorBrush = SolidColor(Jin.ember),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            modifier = Modifier.fillMaxWidth().height(22.dp).focusRequester(fr)
                        )
                    }
                    // × 只清空输入；本来就空着，那就把搜索框收回去
                    Box(
                        Modifier.size(26.dp).clickable(
                            interactionSource = remember { MutableInteractionSource() }, indication = null
                        ) {
                            if (ui.sQ.isEmpty()) ui.searchOpen = false else ui.sQ = ""
                        },
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(Modifier.size(11.dp)) {
                            val ink = Color(0xFF6B5A44)
                            drawLine(ink, Offset(0f, 0f), Offset(size.width, size.height),
                                strokeWidth = 1.6f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                            drawLine(ink, Offset(size.width, 0f), Offset(0f, size.height),
                                strokeWidth = 1.6f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                        }
                    }
                        }
                    }
                }
        }
    }
}

/** 手描放大镜：镜圈 + 一点玻璃高光 + 斜手柄，和书架的浅橡木同一个色系 */
@Composable
private fun Magnifier(modifier: Modifier, ink: Color) {
    Canvas(modifier) {
        val r = size.minDimension * 0.31f
        val c = Offset(size.width * 0.41f, size.height * 0.41f)
        // 镜面：一圈深色描边 + 里面一层很淡的高光，看着像块玻璃
        drawCircle(ink, radius = r, center = c, style = Stroke(width = 1.9f))
        drawCircle(Color(0x33FFFFFF), radius = r * 0.66f,
            center = Offset(c.x - r * 0.2f, c.y - r * 0.22f))
        // 手柄
        drawLine(
            ink,
            Offset(c.x + r * 0.68f, c.y + r * 0.68f),
            Offset(size.width * 0.87f, size.height * 0.87f),
            strokeWidth = 2.1f, cap = androidx.compose.ui.graphics.StrokeCap.Round
        )
    }
}

/** 三横小钮：一按就在「全部 / 在读 / 已读完」之间轮转，列表只留这一颗，不再摆一排分类 */
@Composable
private fun ShelfFilterButton(filter: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        Modifier
            .size(30.dp)
            .shadow(3.dp, shape, clip = false)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFFFFFDF7), Color(0xFFEDE3D1))))
            .border(1.dp, Color(0x1A3A2E20), shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(15.dp)) {
            val ink = Color(0xFF4A3B2A)
            // 三横长短不一，本身就是「筛选/排序」的样子
            val lens = when (filter) {
                "doing" -> listOf(1.0f, 0.66f, 1.0f)
                "read" -> listOf(1.0f, 1.0f, 0.5f)
                else -> listOf(1.0f, 0.72f, 0.88f)
            }
            val h = size.height
            val bw = size.width
            lens.forEachIndexed { i, f ->
                val y = h * (0.16f + i * 0.30f)
                drawRoundRect(
                    ink,
                    topLeft = Offset((bw - bw * f) / 2f, y),
                    size = Size(bw * f, h * 0.13f),
                    cornerRadius = CornerRadius(h * 0.065f, h * 0.065f)
                )
            }
        }
    }
}

/**
 * 书架分组定义。「全部」永远有；「在读」「已读完」只有确实存在这类书时才出现，
 * 空分组绝不进列表——否则切过去就是一屏空白，用户会以为书没了。
 */
private fun shelfGroupDefs(): List<Pair<String, String>> {
    var doing = 0
    var read = 0
    runCatching {
        val hidden = Library.hiddenIds()
        for (b in Library.books()) {
            if (b.id in hidden) continue
            val p = Library.progress(b.id) ?: continue
            if (p.percent >= 99.5f) read++ else if (p.percent >= 0.5f) doing++
        }
    }
    val out = mutableListOf("all" to "全部")
    if (doing > 0) out += "doing" to "在读"
    if (read > 0) out += "read" to "已读完"
    return out
}

/** 导入中标题后缀：紧挨「书架」标题，小转圈 + 进度 + 当前书名；不导入时不占位。 */
@Composable
private fun ImportingCapsule(
    importing: Boolean,
    done: Int,
    total: Int,
    current: String = "",
    modifier: Modifier = Modifier,
) {
    if (!importing) return
    val label = buildString {
        if (total > 1) append("导入中 $done/$total")
        else append("正在导入")
        if (current.isNotBlank()) {
            append(" · 《")
            append(current.substringBeforeLast('.', current))
            append("》")
        }
    }
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircularProgressIndicator(
            Modifier.size(12.dp), strokeWidth = 1.5.dp, color = Jin.ember
        )
        Spacer(Modifier.width(8.dp))
        Text(
            label,
            fontSize = 12.sp, color = Jin.inkSoft,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LibListBlock(
    ui: LibUi, novels: List<NovelInfo>, looseBooks: List<NovelInfo>,
    allGroups: List<LibGroup>, libMap: Map<String, LibBook>,
    searchKey: String = "", searching: Boolean = false,
    onBookPos: (String, Float) -> Unit = { _, _ -> },
    onContinue: (String, Int) -> Unit, afterChange: () -> Unit,
    onDetail: (String) -> Unit,
    onAdd: () -> Unit = {}
) {
    Spacer(Modifier.height(16.dp))
    // 分组：默认只有「全部」；只有在读、已读完里真有书，才会多出那一个分组。
    // 切分组的方式是左右拨列表（或点右上那颗三横钮），不再按「全部→在读→已读完→全部」硬轮转，
    // 所以点多少下都不会切到一个空分组、把整屏书架切没了
    val groups = remember(novels) { shelfGroupDefs() }
    // 分组状态放在 ui.filter 里：右上三横钮、窄菜单、左右拨列表改的都是同一处
    val gIdx = groups.indexOfFirst { it.first == ui.filter }.coerceAtLeast(0)
    val switchTo: (Int) -> Unit = { i ->
        if (i in groups.indices && i != gIdx) {
            ui.filter = groups[i].first
            Library.setShelfFilter(ui.filter)
            AppLog.i("shelf", "分组 → ${groups[i].first}")
            afterChange()
        }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(if (searching) "搜索结果" else "书籍列表",
            fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Jin.inkSoft)
        Spacer(Modifier.width(8.dp))
        if (searching) Text(
            "「$searchKey」 ${looseBooks.size + allGroups.size} 本",
            fontSize = 12.sp, color = Jin.inkFaint
        )
        Spacer(Modifier.weight(1f))
        // 编辑入口就放在这一行右边：常态是一枚「编辑」文字钮；
        // 点进去后由 dock 上方的动作条接管（全选/分组/移入/删除/完成），这里不再挂第二颗「完成」
        if (!ui.editMode && !searching) {
            Box(
                Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() }, indication = null
                ) {
                    ui.editMode = true
                    ui.selBooks = emptySet(); ui.selGroups = emptySet()
                    AppLog.i("shelf", "进入书架编辑态（列表行右侧编辑钮）")
                },
                contentAlignment = Alignment.Center
            ) {
                Text("编辑", fontSize = 12.5.sp, color = Jin.inkSoft)
            }
        }
    }
    Spacer(Modifier.height(8.dp))
    if (groups.size > 1 && !searching) {
        MdChipRow(groups.map { it.second }, gIdx) { switchTo(it) }
        Spacer(Modifier.height(10.dp))
    } else {
        Spacer(Modifier.height(4.dp))
    }
    val tapBook: (NovelInfo) -> Unit = { n -> onContinue(n.id, Library.progress(n.id)?.chapter ?: 0) }
    // 长按 → 外层 Overlay.Detail 路由（BookDetailRoute），与书架同处 AnimatedContent，
    // 封面共享元素才有两端同时布局的窗口；走内部 ui.detailId 会提前 return 把书架销毁，飞不起来。
    val longBook: (NovelInfo) -> Unit = { n -> onDetail(n.id) }
    val selectBook: (String) -> Unit = { id ->
        ui.selBooks = if (id in ui.selBooks) ui.selBooks - id else ui.selBooks + id
    }
    val openFolder: (LibGroup) -> Unit = { g -> ui.openFolder = g.id }
    val selectFolder: (String) -> Unit = { id ->
        ui.selGroups = if (id in ui.selGroups) ui.selGroups - id else ui.selGroups + id
    }
    // 左右拨整块列表就切分组；只有一个分组时这层手势直接不挂，上下滚动照旧
    Box(
        Modifier.fillMaxWidth().pointerInput(groups.size, gIdx, searching) {
            if (groups.size <= 1 || searching) return@pointerInput
            val th = 52.dp.toPx()
            var acc = 0f
            detectHorizontalDragGestures(
                onDragStart = { acc = 0f },
                onHorizontalDrag = { _, d -> acc += d },
                onDragEnd = {
                    if (acc <= -th) switchTo(gIdx + 1) else if (acc >= th) switchTo(gIdx - 1)
                    acc = 0f
                }
            )
        }
    ) {
        if (ui.layout == "grid") {
            BookGrid(
                books = looseBooks, folders = allGroups, lib = libMap, cols = ui.gcols,
                editMode = ui.editMode, selBooks = ui.selBooks, selGroups = ui.selGroups,
                onBookPos = onBookPos,
                onTap = tapBook, onLong = longBook,
                onSelectBook = selectBook, onFolderTap = openFolder, onFolderSelect = selectFolder,
                onMergeBook = { src, dst ->
                    val dstBook = libMap[dst]
                    val gid = when {
                        dstBook == null -> ""
                        dstBook.group.isNotBlank() -> dstBook.group
                        else -> Library.newGroup(cleanTitle(dstBook.title), listOf(dst, src)).id
                    }
                    if (gid.isNotBlank()) {
                        if (dstBook != null && dstBook.group.isBlank()) Library.setGroup(listOf(src, dst), gid)
                        else Library.setGroup(listOf(src), gid)
                        afterChange()
                    }
                },
                onMoveIntoFolder = { src, gid -> Library.setGroup(listOf(src), gid); afterChange() },
                onAdd = onAdd
            )
        } else {
            BookRows(
                books = looseBooks, folders = allGroups, lib = libMap, cols = ui.gcols, editMode = ui.editMode,
                selBooks = ui.selBooks, selGroups = ui.selGroups,
                onBookPos = onBookPos,
                onTap = tapBook, onLong = longBook,
                onSelectBook = selectBook, onFolderTap = openFolder, onFolderSelect = selectFolder,
                onAdd = onAdd
            )
        }
    }

}

@Composable
private fun LibMenuDialog(
    ui: LibUi,
    onImport: () -> Unit, onImportFolder: () -> Unit, onRefreshFolder: () -> Unit,
    onBooksChanged: () -> Unit, onRefresh: () -> Unit,
    onOpenMine: () -> Unit = {}
) {
    if (!ui.menu) return
    // 系统返回先关二级，再关一级，别一下退到别的页
    PlatformBackHandler(enabled = true) {
        if (ui.menuSheet.isNotEmpty()) ui.menuSheet = "" else ui.menu = false
    }
    // 一级：一颗窄菜单，钉在右上「⋮」正下方；没有标题、没有叉号、没有底部按钮。
    // 分组在顶上那排胶囊里点，宫格/列表在「布局设置」里选，所以这里只留两个入口，
    // 跟范例一样：⋮ 只负责把设置面板拉出来，不再塞一行行切换动作
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() }, indication = null
                ) {
                    if (ui.menuSheet.isNotEmpty()) ui.menuSheet = "" else ui.menu = false
                }
        )
        if (ui.menuSheet.isEmpty()) {
            Surface(
                Modifier.align(Alignment.TopEnd)
                    .padding(top = if (isDesktop) 76.dp else 56.dp, end = if (isDesktop) 44.dp else 20.dp)
                    .width(190.dp)
                    .shadow(
                        7.dp, RoundedCornerShape(14.dp), clip = false,
                        ambientColor = Color(0x14000000), spotColor = Color(0x14000000)
                    ),
                color = Jin.card,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, Jin.hairline)
            ) {
                Column(Modifier.padding(vertical = 3.dp)) {
                    ShelfMenuRow("导入书籍", "", arrow = true) { ui.menuSheet = "import" }
                    ShelfMenuRow("排序方式", shelfSortLabel(), arrow = true) { ui.menuSheet = "sort" }
                    ShelfMenuRow("新建分类文件夹", "", arrow = false) { ui.menu = false; ui.askNewGroup = true }
                    ShelfMenuRow("刷新授权文件夹", "", arrow = false) { ui.menu = false; onRefreshFolder() }
                    DividerLine()
                    ShelfMenuRow("书架布局", shelfLayoutLabel(ui), arrow = true) { ui.menuSheet = "layout" }
                    ShelfMenuRow("整理书架", "", arrow = true) { ui.menuSheet = "add" }
                }
            }
        } else {
            // 二级：从底部升起的设置纸，只有点「布局设置 / 添加与书单」才出来
            Surface(
                Modifier.align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp)
                    .shadow(
                        10.dp, RoundedCornerShape(22.dp), clip = false,
                        ambientColor = Color(0x16000000), spotColor = Color(0x16000000)
                    ),
                color = Jin.card,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, Jin.hairline)
            ) {
                Column(
                    Modifier.fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    if (ui.menuSheet == "layout") {
                        Text("书架布局", fontSize = 20.sp, fontWeight = FontWeight.Medium, color = Jin.ink)
                        Spacer(Modifier.height(12.dp))
                        val desk = DeskMode.mode != "classic"
                        MenuCheckRow("标准两列", !desk && ui.layout == "grid" && ui.gcols == 2) {
                            ui.layout = "grid"; ui.gcols = 2
                            Prefs.put("shelfLayout", ui.layout); Prefs.put("gridCols", ui.gcols.toString())
                            DeskMode.toClassic()
                        }
                        MenuCheckRow("紧凑三列", !desk && ui.layout == "grid" && ui.gcols == 3) {
                            ui.layout = "grid"; ui.gcols = 3
                            Prefs.put("shelfLayout", ui.layout); Prefs.put("gridCols", ui.gcols.toString())
                            DeskMode.toClassic()
                        }
                        MenuCheckRow("列表", !desk && ui.layout == "list") {
                            ui.layout = "list"; Prefs.put("shelfLayout", ui.layout)
                            DeskMode.toClassic()
                        }
                        MenuCheckRow("仿真书架", desk) { DeskMode.toDesk() }
                        Spacer(Modifier.height(10.dp))
                        DividerLine()
                        SheetRow("默认封面") { ui.menuSheet = ""; ui.menu = false; ui.defCoverSheet = true }
                    } else if (ui.menuSheet == "sort") {
                        Text("排序方式", fontSize = 20.sp, fontWeight = FontWeight.Medium, color = Jin.ink)
                        Spacer(Modifier.height(12.dp))
                        val sortNow = Library.shelfSort()
                        MenuCheckRow("最近阅读", sortNow == "recent") { Library.setShelfSort("recent"); onBooksChanged() }
                        MenuCheckRow("加入时间", sortNow == "added") { Library.setShelfSort("added"); onBooksChanged() }
                        MenuCheckRow("书名首字母", sortNow == "titlePinyin") { Library.setShelfSort("titlePinyin"); onBooksChanged() }
                        MenuCheckRow("作者首字母", sortNow == "authorPinyin") { Library.setShelfSort("authorPinyin"); onBooksChanged() }
                        MenuCheckRow("自定义", sortNow == "custom") { Library.setShelfSort("custom"); onBooksChanged() }
                    } else if (ui.menuSheet == "import") {
                        Text("导入", fontSize = 20.sp, fontWeight = FontWeight.Medium, color = Jin.ink)
                        Spacer(Modifier.height(10.dp))
                        Text("选择文件：可多选，复制到应用，原文件保留。", fontSize = 13.sp, color = Jin.inkSoft)
                        Spacer(Modifier.height(4.dp))
                        Text("授权文件夹：直接读取授权目录里的原文件，不复制到应用。", fontSize = 13.sp, color = Jin.inkSoft)
                        Spacer(Modifier.height(14.dp))
                        val closeImport = { ui.menuSheet = ""; ui.menu = false }
                        MdOutlinedButton("选择文件", Modifier.fillMaxWidth()) { closeImport(); onImport() }
                        Spacer(Modifier.height(10.dp))
                        MdOutlinedButton("授权一个书籍文件夹", Modifier.fillMaxWidth()) { closeImport(); onImportFolder() }
                        Spacer(Modifier.height(10.dp))
                        MdOutlinedButton("选择文件夹书籍", Modifier.fillMaxWidth()) { closeImport(); onRefreshFolder() }
                        Spacer(Modifier.height(10.dp))
                        Text("当前授权的文件夹可在「选择文件夹书籍」中重新扫描。", fontSize = 12.sp, color = Jin.inkFaint)
                    } else {
                        Text("整理书架", fontSize = 20.sp, fontWeight = FontWeight.Medium, color = Jin.ink)
                        Spacer(Modifier.height(10.dp))
                        DividerLine()
                        SheetRow("新建分类文件夹") { ui.menuSheet = ""; ui.menu = false; ui.askNewGroup = true }
                        SheetRow("书籍管理（选书 · 分组 · 移出）") {
                            ui.menuSheet = ""; ui.menu = false; ui.editMode = true
                        }
                        val hiddenCount = Library.hiddenBooks().size
                        if (hiddenCount > 0) {
                            SheetRow("恢复移出的书（$hiddenCount 本）") {
                                ui.menuSheet = ""
                                ui.menu = false
                                Library.hiddenBooks().forEach { Library.setHidden(it.id, false) }
                                onBooksChanged()
                            }
                        }
                        // 重复书：同名合并，留读过的那本
                        SheetRow("查找重复书") {
                            ui.menuSheet = ""
                            ui.menu = false
                            ui.dedupeGroups = Library.duplicateGroups()
                            if (ui.dedupeGroups.isEmpty()) ui.infoTip = "没有重名的书"
                        }
                        SheetRow("刷新书架") { ui.menuSheet = ""; ui.menu = false; onRefresh() }
                    }
                }
            }
        }
    }
}

/** 二级面板的一行：跟面板里的标题、胶囊同一条左线，不再多缩 20dp */
@Composable
private fun SheetRow(text: String, onClick: () -> Unit) {
    Text(
        text, fontSize = 16.sp, color = Jin.ink,
        modifier = Modifier.fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick
            )
            .padding(vertical = 12.dp)
    )
}

/** 窄菜单的一行：左边叫法、右边现值，进二级的带一个小箭头 */
@Composable
private fun ShelfMenuRow(label: String, value: String, arrow: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick
            )
            .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label, fontSize = 14.sp, color = Jin.ink,
            modifier = Modifier.weight(1f), maxLines = 1, softWrap = false
        )
        if (value.isNotEmpty()) {
            Text(value, fontSize = 12.sp, color = Jin.inkSoft, maxLines = 1, softWrap = false)
            Spacer(Modifier.width(4.dp))
        }
        if (arrow) {
            Icon(
                Icons.Filled.KeyboardArrowRight, contentDescription = null,
                tint = Jin.inkFaint, modifier = Modifier.size(14.dp)
            )
        }
    }
}

/** 排序键 → 菜单右侧现值文案 */
private fun shelfSortLabel(): String = when (Library.shelfSort()) {
    "added" -> "加入时间"
    "title", "titlePinyin" -> "书名首字母"
    "authorPinyin" -> "作者首字母"
    "custom" -> "自定义"
    else -> "最近阅读"
}

/** 布局 → 菜单右侧现值文案 */
private fun shelfLayoutLabel(ui: LibUi): String = when {
    DeskMode.mode != "classic" -> "仿真书架"
    ui.layout == "list" -> "列表"
    ui.gcols == 3 -> "紧凑三列"
    else -> "标准两列"
}

/** 子菜单里的一行单选：左侧叫法，当前项右侧打勾 */
@Composable
private fun MenuCheckRow(label: String, checked: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 16.sp, color = Jin.ink, modifier = Modifier.weight(1f))
        if (checked) {
            Icon(Icons.Filled.Check, contentDescription = null, tint = Jin.ember, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun LibManageDialogs(
    ui: LibUi, novels: List<NovelInfo>, allGroups: List<LibGroup>, libMap: Map<String, LibBook>,
    onOpenBook: (String) -> Unit, onDetailBook: (String) -> Unit, afterChange: () -> Unit
) {
    val scope = rememberCoroutineScope()
    // ── 长按书籍：改书名 / 作者 / 封面，或者删掉 ──
    val bid = ui.infoId
    if (bid != null) {
        val bk = libMap[bid]
        if (bk != null) BookInfoDialog(
            book = bk,
            onClose = { ui.infoId = null },
            onSave = { t, a -> Library.editInfo(bid, t, a); ui.infoId = null; afterChange() },
            onCover = { bytes ->
                if (Library.setCover(bid, bytes)) {
                    Covers.map.remove(bid); Covers.tint.remove(bid)
                    afterChange()
                    scope.launch { Covers.ensure(bid) }
                }
            },
            onDelete = {
                Library.deleteBook(bid); Covers.map.remove(bid)
                ui.infoId = null; ui.selBooks = ui.selBooks - bid; afterChange()
            }
        )
    }

    // ── 打开文件夹 ──
    val gid = ui.openFolder
    if (gid != null) {
        val g = allGroups.firstOrNull { it.id == gid }
        if (g != null) FolderDialog(
            group = g,
            books = novels.filter { libMap[it.id]?.group == gid },
            lib = libMap,
            onOpen = { n -> ui.openFolder = null; onDetailBook(n.id) },
            onPull = { n -> Library.setGroup(listOf(n.id), ""); afterChange() },
            onManage = { ui.openFolder = null; ui.askDelGroup = gid },
            onClose = { ui.openFolder = null }
        ) else ui.openFolder = null
    }

    if (ui.askGroup) GroupPickDialog(
        groups = allGroups,
        count = ui.selBooks.size,
        onPick = { g ->
            Library.setGroup(ui.selBooks.toList(), g)
            ui.askGroup = false; ui.selBooks = emptySet(); afterChange()
        },
        onNew = { ui.askGroup = false; ui.askNewGroup = true; ui.afterNewGroup = true },
        onClose = { ui.askGroup = false }
    )

    if (ui.askNewGroup) GroupLocationDialog(
        onCancel = { ui.askNewGroup = false; ui.afterNewGroup = false },
        onOk = { name, location ->
            Library.newGroup(name, if (ui.afterNewGroup) ui.selBooks.toList() else emptyList(), location)
            ui.askNewGroup = false; ui.afterNewGroup = false
            ui.selBooks = emptySet(); afterChange()
        }
    )

    val delGid = ui.askDelGroup
    if (delGid != null) {
        val g = allGroups.firstOrNull { it.id == delGid }
        if (g != null) GroupDialog(
            group = g,
            count = libMap.values.count { it.group == delGid },
            onDissolve = {
                Library.dissolveGroup(delGid); ui.askDelGroup = null
                ui.selGroups = emptySet(); afterChange()
            },
            onDeleteAll = {
                Library.deleteGroupWithBooks(delGid)
                ui.askDelGroup = null
                ui.selGroups = emptySet(); ui.selBooks = emptySet(); afterChange()
            },
            onRename = { name -> Library.renameGroup(delGid, name); ui.askDelGroup = null; afterChange() },
            onClose = { ui.askDelGroup = null }
        ) else ui.askDelGroup = null
    }

    if (ui.delConfirm.isNotEmpty()) ConfirmDialog(
        title = "删除 ${ui.delConfirm.size} 本书？",
        text = "正文、封面和阅读进度会一起删掉，删了找不回来",
        onOk = {
            ui.delConfirm.forEach { Library.deleteBook(it); Covers.map.remove(it) }
            ui.delConfirm = emptySet(); ui.selBooks = emptySet(); afterChange()
        },
        onCancel = { ui.delConfirm = emptySet() }
    )

    // ── 重复书确认：列出每组重复，点合并就留一本 ──
    if (ui.dedupeGroups.isNotEmpty()) ConfirmDialog(
        title = "发现 ${ui.dedupeGroups.size} 组重复书",
        text = ui.dedupeGroups.take(5).joinToString("\n") { g ->
            g.joinToString(" / ") { it.title } + "（${g.size} 本）"
        } + if (ui.dedupeGroups.size > 5) "\n……还有 ${ui.dedupeGroups.size - 5} 组" else "",
        okText = "合并",
        onOk = {
            val dropped = Library.mergeDuplicates()
            ui.dedupeGroups = emptyList()
            Covers.map.clear()
            ui.infoTip = "合并完成，删掉 $dropped 本重复"
            afterChange()
        },
        onCancel = { ui.dedupeGroups = emptyList() }
    )

    // ── 默认封面 ──
    if (ui.defCoverSheet) DefaultCoverDialog(
        has = Library.defaultCover().isNotBlank(),
        all = Library.coverDefaultAll(),
        onPick = { bytes ->
            val ext = if (bytes.size > 3 && bytes[0] == 0xFF.toByte()) "jpg" else "png"
            if (Library.setDefaultCover(bytes, ext)) {
                Covers.clearAll()
                ui.defCoverTick++
                ui.infoTip = "默认封面已设置"
            }
        },
        onToggleAll = { v ->
            Library.setCoverDefaultAll(v)
            Covers.clearAll()
            ui.defCoverTick++
            ui.defCoverSheet = false
            afterChange()
            scope.launch { novels.forEach { if (it.hasCover || Library.coverDefaultAll()) Covers.ensure(it.id) } }
        },
        onClear = {
            Library.clearDefaultCover()
            Covers.clearAll()
            ui.defCoverTick++
            ui.defCoverSheet = false
            afterChange()
        },
        onClose = { ui.defCoverSheet = false }
    )
}

@Composable
private fun MenuLabel(text: String) {
    Text(text, fontSize = 11.sp, color = Jin.inkFaint,
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, top = 12.dp, bottom = 2.dp))
}

@Composable
private fun MenuItem(text: String, onClick: () -> Unit) {
    Text(
        text, fontSize = 16.sp, color = Jin.ink,
        modifier = Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 20.dp, vertical = 14.dp))
}


@Composable
private fun DefaultCoverDialog(
    has: Boolean,
    all: Boolean,
    onPick: (ByteArray) -> Unit,
    onToggleAll: (Boolean) -> Unit,
    onClear: () -> Unit,
    onClose: () -> Unit
) {
    Dialog(onDismissRequest = onClose) {
        MdDialogSurface {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp)) {
                DlgTitle("默认封面")
                Text(
                    if (has) "已设置一张默认封面" else "还没有默认封面：先在相册里选一张",
                    fontSize = 11.sp, color = Jin.inkFaint
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton(if (has) "换一张" else "选一张") { pickCoverImage { bytes -> if (bytes != null) onPick(bytes) } }
                    if (has) OutlinePill("清除") { onClear() }
                }
                Spacer(Modifier.height(12.dp))
                DividerLine()
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("全部书都用默认封面", fontSize = 13.sp, color = Jin.ink)
                        Text("打开后书架上所有书都显示这一张，单本自己的封面暂时不显示", fontSize = 10.sp, color = Jin.inkFaint)
                    }
                    Switch(
                        checked = all, onCheckedChange = onToggleAll,
                        modifier = Modifier.scale(0.8f), colors = appSwitchColors()
                    )
                }
                DividerLine()
                Text(
                    "关掉上面的开关就回到各书自己的封面；清除会把默认封面和开关一起复位。",
                    fontSize = 10.sp, color = Jin.inkFaint, modifier = Modifier.padding(top = 8.dp)
                )
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.End) {
                    Text("关闭", fontSize = 13.sp, color = Jin.inkSoft,
                        modifier = Modifier.clickable { onClose() }.padding(horizontal = 12.dp, vertical = 8.dp))
                }
            }
        }
    }
}

// ───────────────────────────── 书架编辑弹窗 ─────────────────────────────

@Composable
private fun DlgShell(content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = { }) {
        // 对齐参考项目 CustomTipDialog：不透明 surface 卡、24dp 圆角、标题 22sp 上下留白
        Surface(
            color = Jin.card,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, Jin.hairline.copy(alpha = 0.55f))
        ) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 18.dp),
                content = content
            )
        }
    }
}

@Composable
private fun DlgTitle(text: String, onClose: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text, fontSize = 20.sp, fontWeight = FontWeight.Medium, color = Jin.ink)
        Spacer(Modifier.weight(1f))
        if (onClose != null) Box(
            Modifier.size(32.dp).clickable { onClose() },
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Default.Close, contentDescription = "关闭", tint = Jin.inkSoft, modifier = Modifier.size(19.dp)) }
    }
}

@Composable
private fun DlgField(value: String, hint: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = onChange, singleLine = true,
        placeholder = { Text(hint, fontSize = 13.sp, color = Jin.inkFaint) },
        textStyle = TextStyle(fontSize = 14.sp, color = Jin.ink),
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
    )
}

@Composable
private fun ConfirmDialog(title: String, text: String, okText: String = "删除", onOk: () -> Unit, onCancel: () -> Unit) {
    Dialog(onDismissRequest = onCancel) {
        Surface(
            color = Jin.card, shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, Jin.hairline.copy(alpha = 0.55f))
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 18.dp)) {
                DlgTitle(title)
                Text(text, fontSize = 13.sp, color = Jin.inkSoft, lineHeight = 19.sp,
                    modifier = Modifier.padding(top = 10.dp, bottom = 16.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically) {
                    MdTonalButton("取消") { onCancel() }
                    Spacer(Modifier.width(8.dp))
                    MdPrimaryButton(okText) { onOk() }
                }
            }
        }
    }
}

@Composable
private fun NameDialog(title: String, hint: String, onCancel: () -> Unit, onOk: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onCancel) {
        Surface(
            color = Jin.card, shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, Jin.hairline.copy(alpha = 0.55f))
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 18.dp)) {
                DlgTitle(title, onCancel)
                DlgField(name, hint) { name = it }
                Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically) {
                    MdTonalButton("取消") { onCancel() }
                    Spacer(Modifier.width(8.dp))
                    MdPrimaryButton("确定") { onOk(name) }
                }
            }
        }
    }
}

/** 新建分类文件夹弹窗：名称 + 位置单选（仅书架分类 / 授权目录·阅读相关 / 授权目录·书籍下载） */
@Composable
private fun GroupLocationDialog(onCancel: () -> Unit, onOk: (String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("local") }
    Dialog(onDismissRequest = onCancel) {
        Surface(
            color = Jin.card, shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, Jin.hairline.copy(alpha = 0.55f))
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 18.dp)) {
                DlgTitle("新建分类文件夹", onCancel)
                DlgField(name, "输入文件夹名称") { name = it }
                Spacer(Modifier.height(16.dp))
                Text("文件夹位置", fontSize = 12.sp, color = Jin.inkFaint)
                Spacer(Modifier.height(6.dp))
                LocationOption("仅书架分类", "仅改变书架中的分类，不会创建真实文件夹。", location == "local") { location = "local" }
                LocationOption("授权目录：阅读相关", "在授权目录中创建映射文件夹，不复制书籍。", location == "rel:reading") { location = "rel:reading" }
                LocationOption("授权目录：书籍下载", "在授权目录中创建映射文件夹，不复制书籍。", location == "rel:download") { location = "rel:download" }
                Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically) {
                    MdTonalButton("取消") { onCancel() }
                    Spacer(Modifier.width(8.dp))
                    MdPrimaryButton("确定") { onOk(name.trim(), location) }
                }
            }
        }
    }
}

@Composable
private fun LocationOption(title: String, desc: String, checked: Boolean, onSelect: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onSelect)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            Modifier.size(18.dp)
                .clip(RoundedCornerShape(50))
                .border(
                    if (checked) 1.5.dp else 1.dp,
                    if (checked) Jin.ember else Jin.inkFaint,
                    RoundedCornerShape(50)
                )
                .padding(4.dp),
            contentAlignment = Alignment.Center
        ) {
            if (checked) Box(Modifier.size(8.dp).background(Jin.ember, RoundedCornerShape(50)))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, color = Jin.ink)
            Spacer(Modifier.height(2.dp))
            Text(desc, fontSize = 12.sp, color = Jin.inkFaint)
        }
    }
}

/** 长按一本书：书名、作者、封面、删除 */
@Composable
private fun BookInfoDialog(
    book: LibBook,
    onClose: () -> Unit,
    onSave: (String, String) -> Unit,
    onCover: (ByteArray) -> Unit,
    onDelete: () -> Unit
) {
    var title by remember(book.id) { mutableStateOf(cleanTitle(book.title)) }
    var author by remember(book.id) { mutableStateOf(book.author) }
    val bmp = Covers.map[book.id]
    Dialog(onDismissRequest = onClose) {
        MdDialogSurface {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp)) {
                DlgTitle("书籍信息", onClose)
                Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(64.dp).height(88.dp).clip(RoundedCornerShape(0.dp))
                        .background(Color(0xFFF6EEDE)), contentAlignment = Alignment.Center) {
                        if (bmp != null) Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        else Text(cleanTitle(book.title).take(4), fontFamily = FontFamily.Serif,
                            fontSize = 11.sp, color = Jin.inkSoft, textAlign = TextAlign.Center)
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        OutlinePill("换封面") { pickCoverImage { bytes -> if (bytes != null) onCover(bytes) } }
                        Spacer(Modifier.height(8.dp))
                        Text("${book.chapterCount} 章 · " + if (book.kind == "local") "本机导入" else "书库",
                            fontSize = 11.sp, color = Jin.inkFaint)
                    }
                }
                DlgField(title, "书名") { title = it }
                DlgField(author, "作者") { author = it }
                Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("删除", fontSize = 12.sp, color = Jin.ember,
                        modifier = Modifier.clickable { onDelete() }.padding(vertical = 8.dp, horizontal = 4.dp))
                    Spacer(Modifier.weight(1f))
                    Text("取消", fontSize = 13.sp, color = Jin.inkSoft,
                        modifier = Modifier.clickable { onClose() }.padding(horizontal = 12.dp, vertical = 8.dp))
                    Spacer(Modifier.width(6.dp))
                    PillButton("保存") { onSave(title, author) }
                }
            }
        }
    }
}

/** 独立路由：详情页（Overlay.Detail），不依赖书架内部 ui.detailId */
@Composable
private fun BookDetailRoute(
    id: String,
    onBack: () -> Unit,
    onOpenChapter: (String, Int) -> Unit,
    onBooksChanged: () -> Unit
) {
    val book = remember(id) { Library.book(id) }
    if (book == null) { onBack(); return }
    var infoOpen by remember(book.id) { mutableStateOf(false) }
    BookDetailPage(
        book = book,
        onBack = onBack,
        onRead = { idx -> onOpenChapter(book.id, idx) },
        onEditInfo = { infoOpen = true },
        onDelete = {
            Library.deleteBook(book.id)
            Covers.map.remove(book.id)
            Covers.tint.remove(book.id)
            onBooksChanged()
            onBack()
        },
        onShelfChanged = { onBooksChanged() }
    )
    if (infoOpen) {
        BookInfoDialog(
            book = book,
            onClose = { infoOpen = false },
            onSave = { t, a -> Library.editInfo(book.id, t, a); infoOpen = false; onBooksChanged() },
            onCover = { bytes ->
                if (Library.setCover(book.id, bytes)) {
                    Covers.map.remove(book.id); Covers.tint.remove(book.id)
                    onBooksChanged()
                }
            },
            onDelete = {
                Library.deleteBook(book.id)
                Covers.map.remove(book.id); Covers.tint.remove(book.id)
                onBooksChanged()
                onBack()
            }
        )
    }
}

/** 文件夹里面：列出书，能拉出来、能管理 */
@Composable
private fun FolderDialog(
    group: LibGroup,
    books: List<NovelInfo>,
    lib: Map<String, LibBook>,
    onOpen: (NovelInfo) -> Unit,
    onPull: (NovelInfo) -> Unit,
    onManage: () -> Unit,
    onClose: () -> Unit
) {
    Dialog(onDismissRequest = onClose) {
        MdDialogSurface {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp)) {
                DlgTitle(group.name, onClose)
                Text("${books.size} 本 · 长按书架上的书可移进这里", fontSize = 11.sp, color = Jin.inkFaint,
                    modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
                Column(Modifier.fillMaxWidth().heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                    books.forEach { n ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            NovelCover(n, Modifier.width(38.dp).height(52.dp), 9.sp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f).clickable { onOpen(n) }) {
                                Text(cleanTitle(lib[n.id]?.title ?: n.title), fontFamily = FontFamily.Serif,
                                    fontSize = 15.sp, color = Jin.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${n.chapterCount} 章", fontSize = 10.sp, color = Jin.inkFaint)
                            }
                            Text("移出", fontSize = 11.sp, color = Jin.inkSoft,
                                modifier = Modifier.clickable { onPull(n) }.padding(horizontal = 8.dp, vertical = 6.dp))
                        }
                        DividerLine()
                    }
                    if (books.isEmpty()) Text("空的", fontSize = 12.sp, color = Jin.inkFaint,
                        modifier = Modifier.padding(vertical = 12.dp))
                }
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.End) {
                    Text("管理分组", fontSize = 13.sp, color = Jin.ember,
                        modifier = Modifier.clickable { onManage() }.padding(horizontal = 8.dp, vertical = 8.dp))
                    Spacer(Modifier.weight(1f))
                    Text("关闭", fontSize = 13.sp, color = Jin.inkSoft,
                        modifier = Modifier.clickable { onClose() }.padding(horizontal = 12.dp, vertical = 8.dp))
                }
            }
        }
    }
}

/** 选一个已有文件夹，或者新建 */
@Composable
private fun GroupPickDialog(
    groups: List<LibGroup>,
    count: Int,
    onPick: (String) -> Unit,
    onNew: () -> Unit,
    onClose: () -> Unit
) {
    Dialog(onDismissRequest = onClose) {
        MdDialogSurface {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp)) {
                DlgTitle("移入分组", onClose)
                Text("已选 $count 本", fontSize = 11.sp, color = Jin.inkFaint,
                    modifier = Modifier.padding(top = 4.dp, bottom = 6.dp))
                Column(Modifier.fillMaxWidth().heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                    groups.forEach { g ->
                        Row(Modifier.fillMaxWidth().clickable { onPick(g.id) }.padding(vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text("▤", fontSize = 15.sp, color = Jin.inkSoft)
                            Spacer(Modifier.width(10.dp))
                            Text(g.name, fontSize = 14.sp, color = Jin.ink, modifier = Modifier.weight(1f))
                            Text("›", fontSize = 16.sp, color = Jin.inkFaint)
                        }
                        DividerLine()
                    }
                    if (groups.isEmpty()) Text("还没有分组", fontSize = 12.sp, color = Jin.inkFaint,
                        modifier = Modifier.padding(vertical = 10.dp))
                }
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.End) {
                    Text("+ 新建分组", fontSize = 13.sp, color = Jin.ember,
                        modifier = Modifier.clickable { onNew() }.padding(horizontal = 8.dp, vertical = 8.dp))
                }
            }
        }
    }
}

/** 文件夹管理：改名 / 解散（书留着）/ 连书删掉 */
@Composable
private fun GroupDialog(
    group: LibGroup,
    count: Int,
    onDissolve: () -> Unit,
    onDeleteAll: () -> Unit,
    onRename: (String) -> Unit,
    onClose: () -> Unit
) {
    var name by remember(group.id) { mutableStateOf(group.name) }
    var confirmAll by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onClose) {
        MdDialogSurface {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp)) {
                DlgTitle("分组「${group.name}」", onClose)
                Text("$count 本", fontSize = 11.sp, color = Jin.inkFaint, modifier = Modifier.padding(top = 4.dp))
                DlgField(name, "分组名") { name = it }
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.End) {
                    Text("改名", fontSize = 13.sp, color = Jin.ink,
                        modifier = Modifier.clickable { onRename(name) }.padding(horizontal = 10.dp, vertical = 8.dp))
                }
                DividerLine()
                MenuItem("解散分组（书留在书架）") { onDissolve() }
                DividerLine()
                if (!confirmAll) {
                    MenuItem("连书一起删掉") { confirmAll = true }
                } else {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text("真的删掉 $count 本？", fontSize = 12.sp, color = Jin.ember, modifier = Modifier.weight(1f))
                        Text("确认", fontSize = 12.sp, color = Jin.ember,
                            modifier = Modifier.clickable { onDeleteAll() }.padding(horizontal = 8.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun LayoutChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .background(if (selected) Jin.ember else Color.Transparent, RoundedCornerShape(999.dp))
            .border(1.dp, if (selected) Jin.ember else Jin.hairline, RoundedCornerShape(999.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 5.dp)
    ) {
        Text(text, fontSize = 12.sp, color = if (selected) Color(0xFFFFFBF4) else Jin.inkSoft)
    }
}



/**
 * 竖排书名：按列拆，最多 colsMax 列、每列最多 rowsMax 字；列从右往左依次排（中文竖排习惯）。
 * 书脊窄、封面卡片宽，两处共用，只是字号和行列上限不同。
 */
@Composable
private fun VerticalTitle(
    title: String,
    colsMax: Int,
    rowsMax: Int,
    fontSize: androidx.compose.ui.unit.TextUnit,
    lineHeight: androidx.compose.ui.unit.TextUnit,
    color: Color,
    modifier: Modifier = Modifier,
    gap: androidx.compose.ui.unit.Dp = 2.dp,
    glow: Color = Color.Transparent,
    outline: Color = Color.Transparent
) {
    val chunks = verticalChunks(title, colsMax, rowsMax)
    if (chunks.isEmpty()) return
    val halo = glow.alpha > 0.01f || outline.alpha > 0.01f
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 阅读顺序从左列到右列（不按传统竖排的从右往左）
        for (c in chunks.indices) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                chunks[c].forEach { ch ->
                    if (!halo) {
                        Text(
                            text = ch.toString(),
                            fontFamily = FontFamily.Serif,
                            fontSize = fontSize,
                            lineHeight = lineHeight,
                            color = color,
                            maxLines = 1
                        )
                    } else {
                        // 封面上的书名：底下垫一层描边 + 光晕，上面再压一层实心字。
                        // 光晕颜色按钟点从淡灰走到淡白，字本身保持接近纸白，压在任何封面上都读得清。
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = ch.toString(),
                                fontSize = fontSize,
                                lineHeight = lineHeight,
                                maxLines = 1,
                                style = TextStyle(
                                    fontFamily = FontFamily.Serif,
                                    color = if (outline.alpha > 0.01f) outline else glow,
                                    shadow = androidx.compose.ui.graphics.Shadow(
                                        color = glow, blurRadius = fontSize.value * 1.35f
                                    ),
                                    drawStyle = if (outline.alpha > 0.01f)
                                        Stroke(width = fontSize.value * 0.17f) else null
                                )
                            )
                            Text(
                                text = ch.toString(),
                                fontFamily = FontFamily.Serif,
                                fontSize = fontSize,
                                lineHeight = lineHeight,
                                color = color,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 封面书名那圈光晕：凌晨最灰、晌午最白，按钟点连续过渡，不做硬切换 */
private fun coverTitleGlow(): Color {
    val h = localHour() + localMinute() / 60f
    // 以 13 点为最白、1 点为最灰，一整天走一条余弦
    val day = 0.5f + 0.5f * kotlin.math.cos(((h - 13f) / 24f) * 6.2831855f)
    return lerp(Color(0xFF9C968B), Color(0xFFFFFFFF), day.coerceIn(0f, 1f))
}

private fun verticalChunks(title: String, colsMax: Int, rowsMax: Int): List<String> {
    val text = title.trim()
    if (text.isEmpty() || colsMax <= 0 || rowsMax <= 0) return emptyList()
    // 左列先写满，剩下的才落到右列——这样永远是「左边高、右边短」，
    // 不会出现两列一样长、看起来像横排折行的情况
    val out = ArrayList<String>(colsMax)
    var i = 0
    while (i < text.length && out.size < colsMax) {
        val end = minOf(text.length, i + rowsMax)
        val room = colsMax - out.size - 1
        if (end < text.length && room <= 0) {
            // 已经是最后一列且还有字：截断，末尾换省略号
            val cut = (end - 1).coerceAtLeast(i + 1)
            out.add(text.substring(i, cut) + "…")
            i = text.length
        } else {
            out.add(text.substring(i, end))
            i = end
        }
    }
    return out
}

/**
 * 书架 3D 里正对读者那本的封面：纸白底、竖排书名、一枚书签，不点任聊朱红。
 */
@Composable
private fun ShelfCoverCard(title: String, count: Int, bare: Boolean = false) {
    // 这层是「书的纸」：不管全站切黑夜，纸永远米白，所以字色写死深墨，
    // 别用会跟着皮肤变浅的 Jin.ink，否则黑夜里书名会变成白字打在米白纸上
    val paperInk = Color(0xFF1F1D1A)
    val paperFaint = Color(0xFF8C837A)
    Box(
        Modifier
            .fillMaxSize()
            .let { if (bare) it else it.background(Color(0xFFFCFBF6)).border(0.8.dp, Color(0xFFE4E0D5)) }
    ) {
        if (!bare) Box(
            Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(1.5.dp)
                .background(Color(0xFFEEEBE2))
        )
        Column(
            Modifier
                .fillMaxSize()
                .padding(start = 8.dp, end = 8.dp, top = 14.dp, bottom = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("悦 听", fontSize = 5.sp, color = paperFaint, letterSpacing = 0.4.sp, maxLines = 1)
            Spacer(Modifier.height(14.dp))
            VerticalTitle(
                title = title,
                colsMax = 2,
                rowsMax = 6,
                fontSize = 13.sp,
                lineHeight = 15.sp,
                color = paperInk
            )
            Spacer(Modifier.weight(1f))
            Box(
                Modifier
                    .size(width = 9.dp, height = 13.dp)
                    .background(Color(0xFFE7E3D8))
            )
            Spacer(Modifier.height(6.dp))
            Text("$count 章", fontSize = 5.sp, color = paperFaint, maxLines = 1)
        }
    }
}

/**
 * 每本书自己的那一色：有自带封面的取封面平均色，没有封面的按书名稳定地分到一个陈木色。
 * 书脊、封面上的「烬读」小方框都用它，同一本到哪儿都是同一个颜色。
 */
private val bookAccentPalette = listOf(
    Color(0xFF8C6146), // 陈木棕
    Color(0xFF9C5B4A), // 赭红
    Color(0xFF5F6E63), // 苔绿
    Color(0xFF55607A), // 墨蓝
    Color(0xFF8A7A46), // 陈黄
    Color(0xFF7A5566)  // 紫褐
)

private fun bookAccent(id: String): Color {
    Covers.spineColor(id)?.let { return it }
    val h = id.fold(7) { acc, c -> acc * 31 + c.code }
    val i = ((h % bookAccentPalette.size) + bookAccentPalette.size) % bookAccentPalette.size
    return bookAccentPalette[i]
}

/**
 * 没有自带封面的书，就用这张「空白纸封面」：纸的质感、书脊那道朱红，
 * 靠书脊一竖条这本书自己颜色的长方形细框（高约书的三分之二），框里竖着排「烬」「读」。
 * 不写书名、不写章数——书名统一放到书下面那块木托上（见 BookGrid 的托盘书名）。
 */
@Composable
private fun BookFace(title: String, count: Int, accent: Color) {
    BoxWithConstraints(
        Modifier.fillMaxSize()
            .background(Color(0xFFF1E6CE), RoundedCornerShape(0.dp))
            .border(1.dp, Jin.hairline, RoundedCornerShape(0.dp))
    ) {
        val bookH = maxHeight
        // 书脊那道朱红
        Box(Modifier.fillMaxHeight().width(7.dp).background(Jin.ember))
        // 靠右一点点纸白，做出翻口的层次
        Box(Modifier.align(Alignment.TopEnd).fillMaxHeight().width(3.dp).background(Color(0xFFE8DDC8)))
        // 右上角一竖条：这本书自己颜色的细框，高约书的三分之二，
        // 上边距和右边距相等；框里「烬」「读」两个字正着竖排，不做任何旋转
        Box(Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 10.dp)) {
            Box(
                Modifier
                    .width(19.dp)
                    .height(bookH * 0.66f)
                    .border(1.dp, accent.copy(alpha = 0.9f), RoundedCornerShape(1.dp)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    Modifier.fillMaxHeight().padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceEvenly
                ) {
                    Text("悦", fontSize = 8.5.sp, lineHeight = 9.sp, color = accent, maxLines = 1)
                    Text("听", fontSize = 8.5.sp, lineHeight = 9.sp, color = accent, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun NovelCoverFace(n: NovelInfo) {
    val bmp = Covers.bitmap(n.id)
    if (bmp == null) {
        BookFace(cleanTitle(n.title), n.chapterCount, bookAccent(n.id))
    } else {
        Image(
            bitmap = bmp,
            contentDescription = cleanTitle(n.title),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
                .clip(RoundedCornerShape(4.dp))
                .border(1.dp, Jin.hairline, RoundedCornerShape(4.dp))
        )
    }
}

@Composable
private fun NovelCover(n: NovelInfo, modifier: Modifier = Modifier,
                       fs: androidx.compose.ui.unit.TextUnit = 10.sp) {
    val bmp = Covers.bitmap(n.id)
    if (bmp == null) {
        BookCover(cleanTitle(n.title), modifier, fs)
    } else {
        Image(
            bitmap = bmp,
            contentDescription = cleanTitle(n.title),
            contentScale = ContentScale.Crop,
            modifier = modifier.clip(RoundedCornerShape(0.dp))
        )
    }
}

/**
 * 详情页背景：这本的封面通栏放大、糊成一片磨砂，往下用纸色渐变淡出去，
 * 标题和封面卡就浮在上面。没有封面就用主题色做一块淡淡的底。
 */
@Composable
private fun DetailBackdrop(bmp: androidx.compose.ui.graphics.ImageBitmap?, height: Dp) {
    Box(Modifier.fillMaxWidth().height(height).clipToBounds()) {
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
                    .blur(radius = 40.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
                    .alpha(0.92f)
            )
        } else {
            Box(Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Jin.ember.copy(alpha = 0.16f), Jin.ember.copy(alpha = 0.03f)))
            ))
        }
        // 纸色压一层：上面轻、下面重，最后完全接到纸色，正文区才干净
        Box(Modifier.fillMaxSize().background(
            Brush.verticalGradient(
                0f to Jin.paper.copy(alpha = 0.46f),
                0.62f to Jin.paper.copy(alpha = 0.86f),
                1f to Jin.paper
            )
        ))
    }
}

// ───────────────────────────── 书籍详情（长按进来）─────────────────────────────

/** 长按一本书进来：封面、书籍信息、目录，底部「删除书籍 / 阅读」 */
@Composable
fun BookDetailPage(
    book: LibBook,
    onBack: () -> Unit,
    onRead: (Int) -> Unit,
    onEditInfo: () -> Unit,
    onDelete: () -> Unit,
    onShelfChanged: () -> Unit = {}
) {
    var reTick by remember { mutableIntStateOf(0) }          // 换编码重读后 +1，让目录与进度重新取
    val chapters = remember(book.id, reTick) { Library.chapters(book.id) }
    val prog = remember(book.id) { Library.progress(book.id) }
    var askDel by remember { mutableStateOf(false) }
    var askHide by remember { mutableStateOf(false) }
    var askEnc by remember { mutableStateOf(false) }
    var reBusy by remember { mutableStateOf(false) }
    var reMsg by remember { mutableStateOf("") }
    var reFail by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var pinned by remember(book.id) { mutableStateOf(Library.isPinned(book.id)) }
    var showMarks by remember { mutableStateOf(false) }
    var markCount by remember(book.id) { mutableStateOf(Marks.count(book.id)) }
    var desc by remember { mutableStateOf(false) }        // 目录正序 / 倒序
    val cur = prog?.chapter ?: 0
    LaunchedEffect(book.id) { if (book.hasCover) Covers.ensure(book.id) }
    val bmp = Covers.bitmap(book.id)
    val chapterCount = chapters.size
    val wordTotal = chapters.sumOf { it.chars }
    // 系统返回键 / 全面屏手势返回都先关详情，不落到「再滑一次退出」
    PlatformBackHandler(enabled = true) { onBack() }
    val backdrop = rememberPageBackdrop()
    // 左边缘右划返回（跟阅读页一个手感）
    val edgePx = with(LocalDensity.current) { 84.dp.toPx() }
    val swipePx = with(LocalDensity.current) { 96.dp.toPx() }

    BoxWithConstraints(
        Modifier.fillMaxSize().background(Jin.paper)
            .pointerInput(book.id) {
                var fromEdge = false
                var acc = 0f
                var fired = false
                detectHorizontalDragGestures(
                    onDragStart = { p -> fromEdge = p.x <= edgePx; acc = 0f; fired = false },
                    onHorizontalDrag = { _, d ->
                        if (!fromEdge) return@detectHorizontalDragGestures
                        acc += d
                        if (!fired && acc > swipePx) {
                            fired = true
                            onBack()
                        }
                    },
                    onDragEnd = { fromEdge = false; acc = 0f }
                )
            }
    ) {
        // 背景：这本的封面放大、磨砂一样糊开，通栏铺到屏高的三分之二，往下淡回纸色
        DetailBackdrop(bmp = bmp, height = maxHeight * 0.66f)
        Column(Modifier.fillMaxSize().pageBackdropRecord(backdrop)
            .verticalScroll(rememberScrollState())
            .padding(top = 56.dp, start = if (isDesktop) 44.dp else 18.dp, end = if (isDesktop) 44.dp else 18.dp)) {
            DetailHead(book = book, chapters = chapters, prog = prog, bmp = bmp)
            Spacer(Modifier.height(18.dp))
        // 书签入口：点开就是这本书的书签清单，点一条直接回那一章
        MdSection {
            MdItem(title = "书签", value = "$markCount 条", icon = Icons.Outlined.Description,
                onClick = { showMarks = true })
        }
        Spacer(Modifier.height(10.dp))
        DetailChapterHead(count = chapters.size, desc = desc, onToggle = { desc = !desc })
        Spacer(Modifier.height(8.dp))
        DetailChapterList(chapters = chapters, cur = cur, prog = prog, desc = desc, kind = book.kind,
            onRead = onRead)
        DetailActions(
            book = book, prog = prog, cur = cur, pinned = pinned,
            onEditInfo = onEditInfo,
            onTogglePin = {
                pinned = Library.togglePin(book.id)
                AppLog.i("shelf", "置顶 ${book.id} on=$pinned")
                onShelfChanged()
            },
            onDeleteClick = { askDel = true },
            onHideClick = { askHide = true },
            onReencode = { if (!reBusy) askEnc = true },
            onRead = onRead
        )
        Spacer(Modifier.height(8.dp))
        }
        // 顶栏固定前景层：不随内容滚动（对齐 Lumi 二级页结构）
        DetailTop(
            book = book,
            chapterCount = chapterCount,
            wordTotal = wordTotal,
            onBack = onBack, onEditInfo = onEditInfo,
            backdrop = backdrop
        )
    }

    if (askHide) {
        Dialog(onDismissRequest = { askHide = false }) {
            MdDialogSurface {
                Column(Modifier.padding(20.dp)) {
                    Text("把《${cleanTitle(book.title)}》移出书架？", fontFamily = FontFamily.Serif,
                        fontSize = 16.sp, color = Jin.ink)
                    Spacer(Modifier.height(8.dp))
                    Text("只是从书架上收起来，正文、封面、书签和进度都留着；想找回就去书架右上 ⋮ 里「恢复移出的书」。",
                        fontSize = 12.sp, color = Jin.inkFaint, lineHeight = 18.sp)
                    Spacer(Modifier.height(16.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Spacer(Modifier.weight(1f))
                        Text("取消", fontSize = 13.sp, color = Jin.inkSoft,
                            modifier = Modifier.clickable { askHide = false }.padding(10.dp))
                        Text("移出", fontSize = 13.sp, color = Jin.ember, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable {
                                askHide = false
                                Library.setHidden(book.id, true)
                                AppLog.i("shelf", "移出书架 ${book.id}")
                                onShelfChanged()
                                onBack()
                            }.padding(10.dp))
                    }
                }
            }
        }
    }

    if (showMarks) {
        BookmarkDialog(
            bookId = book.id, paper = Jin.paper, ink = Jin.ink, accent = Jin.ember,
            onJump = { bm -> onRead(bm.chapter) },
            onDismiss = { showMarks = false; markCount = Marks.count(book.id) }
        )
    }

    if (askEnc) {
        // 换编码重读：先把编码挑好，再让用户重新选这个文件（手机里不存原始文件字节）
        Dialog(onDismissRequest = { askEnc = false }) {
            MdDialogSurface {
                Column(Modifier.padding(20.dp)) {
                    Text("换编码重读", fontFamily = FontFamily.Serif, fontSize = 16.sp, color = Jin.ink)
                    Spacer(Modifier.height(6.dp))
                    Text("这本书看着像乱码？选一个编码，再重新选同一个文件读一遍。进度、封面、分组都留着。",
                        fontSize = 12.sp, color = Jin.inkFaint)
                    Spacer(Modifier.height(14.dp))
                    val encs = listOf("UTF-8", "GBK", "GB18030", "BIG5", "UTF-16LE", "ISO-8859-1")
                    encs.chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { enc ->
                                Surface(color = Jin.card, shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, Jin.hairline),
                                    modifier = Modifier.weight(1f).clickable {
                                        askEnc = false
                                        reBusy = true
                                        reMsg = ""
                                        reFail = false
                                        pickBookFile { imp ->
                                            if (imp == null) { reBusy = false; return@pickBookFile }
                                            scope.launch {
                                                val r = runCatching {
                                                    withContext(Dispatchers.Default) {
                                                        Library.reimport(book.id, imp.fileName, imp.bytes, enc) { _, msg ->
                                                            AppLog.i("decode", msg)
                                                        }
                                                    }
                                                }.getOrThrow()
                                                reBusy = false
                                                r.onSuccess {
                                                    reFail = false
                                                    reMsg = "已按 $enc 重新解析，共 ${it.chapterCount} 章"
                                                    reTick++
                                                    onShelfChanged()
                                                }.onFailure { reFail = true; reMsg = it.message ?: "按 $enc 没读出正文" }
                                            }
                                        }
                                    }) {
                                    Text(enc, fontSize = 13.sp, color = Jin.ink,
                                        modifier = Modifier.padding(vertical = 10.dp).fillMaxWidth(),
                                        textAlign = TextAlign.Center)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(reMsg.ifBlank { "选错了也没事，章节没变的话再换一个编码重读一遍就行。" },
                        fontSize = 11.sp, color = if (reFail) Jin.ember else Jin.inkFaint)
                }
            }
        }
    }

    if (reBusy) {
        Dialog(onDismissRequest = {}) {
            MdDialogSurface {
                Row(Modifier.padding(horizontal = 22.dp, vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(18.dp), color = Jin.ember, strokeWidth = 2.dp)
                    Spacer(Modifier.size(12.dp))
                    Text("正在按新编码重读…", fontSize = 13.sp, color = Jin.ink)
                }
            }
        }
    }

    if (askDel) {
        Dialog(onDismissRequest = { askDel = false }) {
            MdDialogSurface {
                Column(Modifier.padding(20.dp)) {
                    Text("删除《${cleanTitle(book.title)}》？", fontFamily = FontFamily.Serif,
                        fontSize = 16.sp, color = Jin.ink)
                    Spacer(Modifier.height(8.dp))
                    Text("这本的正文、封面和阅读进度会一起清掉，删了找不回来。",
                        fontSize = 12.sp, color = Jin.inkFaint)
                    Spacer(Modifier.height(16.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Spacer(Modifier.weight(1f))
                        Text("取消", fontSize = 13.sp, color = Jin.inkSoft,
                            modifier = Modifier.clickable { askDel = false }.padding(10.dp))
                        Text("删除", fontSize = 13.sp, color = Jin.ember, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable { askDel = false; onDelete() }.padding(10.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailTop(
    book: LibBook,
    chapterCount: Int,
    wordTotal: Int,
    onBack: () -> Unit,
    onEditInfo: () -> Unit,
    backdrop: PageBackdrop? = null
) {
    MdTopBar(
        title = book.title,
        subtitle = "${chapterCount} 章 · 共 $wordTotal 字",
        onBack = onBack,
        backdrop = backdrop,
        actions = {
            MdTopBarIcon(Icons.Outlined.Edit, "改信息") { onEditInfo() }
        }
    )
}

@Composable
private fun DetailHead(
    book: LibBook, chapters: List<ChapterInfo>,
    prog: ReadProgress?, bmp: ImageBitmap?
) {
    val pct = prog?.percent ?: 0f
    val cur = prog?.chapter ?: 0
    Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Box(Modifier.width(96.dp).height(133.dp).shadow(3.dp, RoundedCornerShape(0.dp)).sharedBookCover(book.id)) {
            if (bmp == null) BookFace(cleanTitle(book.title), book.chapterCount, bookAccent(book.id))
            else Image(bitmap = bmp, contentDescription = cleanTitle(book.title),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(0.dp)))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(cleanTitle(book.title), fontSize = 22.sp,
                fontWeight = FontWeight.Medium, color = Jin.ink, maxLines = 2,
                overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(6.dp))
            Text(if (book.author.isNotBlank()) book.author else "未填作者",
                fontSize = 13.sp, color = Jin.inkSoft)
            Spacer(Modifier.height(4.dp))
            // 详情补全：章数、总字数（章节自带字数求和）、来源，再补一行分组
            val totalChars = remember(chapters) { chapters.sumOf { it.chars.toLong() } }
            Text(
                "${chapters.size} 章 · ${fmtChars(totalChars)} · ${if (book.kind == "local") "本机" else "书库"}",
                fontSize = 11.sp, color = Jin.inkFaint
            )
            val groupName = remember(book.group) {
                if (book.group.isBlank()) "" else Library.groups().firstOrNull { it.id == book.group }?.name ?: ""
            }
            if (groupName.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text("分组：$groupName", fontSize = 11.sp, color = Jin.inkFaint)
            }
            if (prog != null && chapters.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text("上次读到 第 ${cur + 1} 章 · ${(pct * 100).roundToInt()}%",
                    fontSize = 11.sp, color = Jin.ember)
                Spacer(Modifier.height(6.dp))
                Box(Modifier.fillMaxWidth().height(3.dp).background(Jin.hairline, RoundedCornerShape(2.dp))) {
                    Box(Modifier.fillMaxWidth(pct.coerceIn(0f, 1f)).height(3.dp)
                        .background(Jin.ember, RoundedCornerShape(2.dp)))
                }
            }
        }
    }
}


@Composable
private fun DetailChapterHead(count: Int, desc: Boolean, onToggle: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("目录", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Jin.inkSoft)
        Spacer(Modifier.width(8.dp))
        Text("共 $count 章", fontSize = 12.sp, color = Jin.inkFaint)
        Spacer(Modifier.weight(1f))
        // 正序 / 倒序：点一下换一下，目录本身高度固定、上下滑
        Text(
            if (desc) "倒序" else "正序",
            fontSize = 12.sp, color = Jin.ember,
            modifier = Modifier.clickable { onToggle() }.padding(horizontal = 8.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun DetailChapterList(
    chapters: List<ChapterInfo>, cur: Int, prog: ReadProgress?, desc: Boolean, kind: String,
    onRead: (Int) -> Unit
) {
    Box(Modifier.fillMaxWidth()) {
        if (chapters.isEmpty()) {
            Text(if (kind == "local") "这本还没切出章节" else "目录还没取到，重开一次试试",
                fontSize = 12.sp, color = Jin.inkFaint, modifier = Modifier.align(Alignment.Center))
        } else {
            Column(Modifier.fillMaxWidth()) {
                repeat(chapters.size) { pos ->
                    val i = if (desc) chapters.lastIndex - pos else pos
                    val c = chapters[i]
                    val here = prog != null && i == cur
                    Row(Modifier.fillMaxWidth()
                        .clickable { onRead(i) }
                        .padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text("${i + 1}", fontSize = 11.sp, color = Jin.inkFaint,
                            modifier = Modifier.width(34.dp))
                        Text(c.title, fontSize = 15.sp,
                            color = if (here) Jin.ember else Jin.ink, maxLines = 1,
                            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        if (here) Text("读到这", fontSize = 10.sp, color = Jin.ember)
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Jin.hairline.copy(alpha = 0.5f)))
                }
            }
        }
    }
}

@Composable
private fun DetailActions(
    book: LibBook, prog: ReadProgress?, cur: Int, pinned: Boolean,
    onEditInfo: () -> Unit,
    onTogglePin: () -> Unit, onDeleteClick: () -> Unit, onHideClick: () -> Unit,
    onReencode: () -> Unit,
    onRead: (Int) -> Unit
) {
    val canEnc = book.kind == "local" && !Library.isImgBook(book.id)
    Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        MdSection(title = "本书操作") {
            MdItem(title = "编辑信息", icon = Icons.Outlined.Edit, onClick = { onEditInfo() })
            MdItem(title = if (pinned) "取消置顶" else "置顶", icon = Icons.Filled.Star,
                onClick = { onTogglePin() })
            MdItem(title = "移出书架", icon = Icons.Outlined.MenuBook, onClick = { onHideClick() })
            MdItem(title = "改编码重读", icon = Icons.Outlined.Description,
                desc = if (canEnc) "看着像乱码时换一种编码重读" else "只对本机导入的正文书可用",
                enabled = canEnc, onClick = { onReencode() })
            MdItem(title = "删除这本书", icon = Icons.Filled.Delete, onClick = { onDeleteClick() })
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            MdPrimaryButton(if (prog != null) "继续阅读" else "开始阅读") { onRead(cur) }
            Spacer(Modifier.weight(1f))
        }
}
}

/** 书架网格拖拽/长按状态：跨格共享，收进状态对象，避免堆在 BookGrid 主闭包槽位 */
private class BookGridDrag {
    val dragging = mutableIntStateOf(-1)
    val off = mutableStateOf(Offset.Zero)
    val hot = mutableIntStateOf(-1)
    val moved = mutableFloatStateOf(0f)
    val longAt = mutableLongStateOf(0L)
}

@Composable
private fun BookGrid(
    books: List<NovelInfo>,
    folders: List<LibGroup>,
    lib: Map<String, LibBook>,
    cols: Int,
    editMode: Boolean,
    selBooks: Set<String>,
    selGroups: Set<String>,
    onBookPos: (String, Float) -> Unit = { _, _ -> },
    onTap: (NovelInfo) -> Unit,
    onLong: (NovelInfo) -> Unit,
    onSelectBook: (String) -> Unit,
    onFolderTap: (LibGroup) -> Unit,
    onFolderSelect: (String) -> Unit,
    onMergeBook: (String, String) -> Unit,
    onMoveIntoFolder: (String, String) -> Unit,
    onAdd: () -> Unit = {}
) {
    // 一格 = 一个文件夹或一本书；文件夹排前面。有书时末尾留一个「＋」导入格；
    // 空书架只保留一个导入格占位，不再补多行空格。
    val emptyShelf = folders.isEmpty() && books.isEmpty()
    val cells: List<Pair<LibGroup?, NovelInfo?>> = remember(folders, books, lib, cols) {
        val real = folders.map { g -> g to null as NovelInfo? } +
            books.map { null as LibGroup? to it }
        if (real.isEmpty()) listOf(null to null) else real + listOf(null to null)
    }
    val addIdx = if (emptyShelf) 0 else cells.lastIndex
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gap = 12.dp
        val cellW = maxWidth / cols.toFloat()
        val cellH = cellW / 0.75f
        val dCol = with(LocalDensity.current) { (cellW + gap).toPx() }
        val dRow = with(LocalDensity.current) { (cellH + gap).toPx() }
        val drag = remember { BookGridDrag() }

        Column(Modifier.fillMaxWidth()) {
            cells.chunked(cols).forEachIndexed { rowIdx, row ->
                Box(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(gap)
                    ) {
                        row.forEachIndexed { colIdx, cell ->
                            val idx = rowIdx * cols + colIdx
                            val gv = cell.first
                            val bv = cell.second
                            BookGridCell(
                                modifier = Modifier.weight(1f),
                                idx = idx, rowIdx = rowIdx, colIdx = colIdx, g = gv, b = bv,
                                drag = drag, lib = lib, cols = cols, dCol = dCol, dRow = dRow,
                                cells = cells, addIdx = addIdx, editMode = editMode,
                                isSel = if (gv != null) gv.id in selGroups
                                    else bv != null && bv.id in selBooks,
                                onBookPos = onBookPos,
                                onTap = onTap, onLong = onLong, onSelectBook = onSelectBook,
                                onFolderTap = onFolderTap, onFolderSelect = onFolderSelect,
                                onMergeBook = onMergeBook, onMoveIntoFolder = onMoveIntoFolder, onAdd = onAdd
                            )
                        }
                        repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                Spacer(Modifier.height(gap))
            }
        }
    }
}

/** 书架网格单格：文件夹/书/添加格三视图 + 长按拖拽与点击，拖拽共享状态走 drag 对象 */
@Composable
private fun BookGridCell(
    modifier: Modifier,
    idx: Int,
    rowIdx: Int,
    colIdx: Int,
    g: LibGroup?,
    b: NovelInfo?,
    drag: BookGridDrag,
    lib: Map<String, LibBook>,
    cols: Int,
    dCol: Float,
    dRow: Float,
    cells: List<Pair<LibGroup?, NovelInfo?>>,
    addIdx: Int,
    editMode: Boolean,
    isSel: Boolean,
    onBookPos: (String, Float) -> Unit = { _, _ -> },
    onTap: (NovelInfo) -> Unit,
    onLong: (NovelInfo) -> Unit,
    onSelectBook: (String) -> Unit,
    onFolderTap: (LibGroup) -> Unit,
    onFolderSelect: (String) -> Unit,
    onMergeBook: (String, String) -> Unit,
    onMoveIntoFolder: (String, String) -> Unit,
    onAdd: () -> Unit
) {
    val key = g?.id ?: b?.id ?: ""
    val isDrag = drag.dragging.value == idx
    val isHot = drag.hot.value == idx && drag.dragging.value >= 0 && drag.dragging.value != idx
    Column(
        modifier
            .onGloballyPositioned { cp ->
                if (key.isNotBlank() && !isDrag) onBookPos(key, cp.boundsInWindow().top)
            }
            .graphicsLayer {
                if (isDrag) {
                    translationX = drag.off.value.x
                    translationY = drag.off.value.y
                    scaleX = 0.94f; scaleY = 0.94f
                }
            }
            .zIndex(if (isDrag) 6f else 0f)
            .pointerInput(key, editMode, cells.size) {
                if (!editMode) return@pointerInput
                detectDragGesturesAfterLongPress(
                    onDragStart = {
                        drag.dragging.value = idx
                        drag.off.value = Offset.Zero
                        drag.moved.value = 0f
                        drag.hot.value = -1
                        drag.longAt.value = nowMillis()
                    },
                    onDrag = { ch, d ->
                        ch.consume()
                        drag.off.value = drag.off.value + d
                        drag.moved.value += kotlin.math.abs(d.x) + kotlin.math.abs(d.y)
                        val nc = (colIdx + (drag.off.value.x / dCol).roundToInt()).coerceIn(0, cols - 1)
                        val nr = (rowIdx + (drag.off.value.y / dRow).roundToInt()).coerceAtLeast(0)
                        val t = nr * cols + nc
                        drag.hot.value = if (t in cells.indices && t != idx) t else -1
                    },
                    onDragEnd = {
                        val t = drag.hot.value
                        drag.dragging.value = -1
                        drag.hot.value = -1
                        val src = b
                        if (drag.moved.value >= 24f && src != null && t >= 0) {
                            val dstG = cells[t].first
                            val dstB = cells[t].second
                            if (dstG != null) onMoveIntoFolder(src.id, dstG.id)
                            else if (dstB != null) onMergeBook(src.id, dstB.id)
                        }
                        drag.off.value = Offset.Zero
                        drag.moved.value = 0f
                        drag.longAt.value = nowMillis()
                    },
                    onDragCancel = { drag.dragging.value = -1; drag.hot.value = -1; drag.off.value = Offset.Zero; drag.moved.value = 0f; drag.longAt.value = nowMillis() }
                )
            }
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    if (g == null && b == null) {
                        if (idx == addIdx) onAdd()
                        return@combinedClickable
                    }
                    if (nowMillis() - drag.longAt.value < 400) Unit
                    else if (editMode) { if (g != null) onFolderSelect(g.id) else b?.let { onSelectBook(it.id) } }
                    else if (g != null) onFolderTap(g) else b?.let(onTap)
                },
                onLongClick = {
                    if (editMode) Unit
                    else {
                        AppLog.i("shelf", "长按 ${b?.title ?: g?.name ?: ""} → 详情")
                        if (b != null) onLong(b) else if (g != null) onFolderTap(g)
                    }
                }
            )
            .padding(2.dp)
    ) {
        if (g != null) {
            Box(Modifier.fillMaxWidth().aspectRatio(0.75f)) {
                FolderFace(g, lib.values.count { it.group == g.id }, isSel)
            }
            Spacer(Modifier.height(6.dp))
            Text(g.name, fontSize = 12.sp, fontWeight = FontWeight.Medium,
                color = Jin.inkSoft, maxLines = 2, overflow = TextOverflow.Ellipsis)
        } else if (b != null) {
            Box(Modifier.fillMaxWidth().aspectRatio(0.75f)) {
                BookCellFlat(b, isSel, isHot)
                if (isSel) {
                    Box(
                        Modifier.matchParentSize()
                            .background(Jin.ember.copy(alpha = 0.22f), RoundedCornerShape(12.dp))
                    )
                    Box(
                        Modifier.matchParentSize()
                            .border(2.5.dp, Jin.ember, RoundedCornerShape(12.dp))
                    )
                    Box(
                        Modifier.align(Alignment.TopEnd).padding(1.dp)
                            .size(27.dp).clip(CircleShape).background(Jin.ember),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Check, contentDescription = "已选",
                            tint = Color.White, modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(cleanTitle(b.title), fontSize = 12.sp, fontWeight = FontWeight.Medium,
                color = Jin.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
        } else {
            val isAdd = idx == addIdx
            Box(Modifier.fillMaxWidth().aspectRatio(0.75f), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp))
                        .border(1.dp, Jin.inkFaint.copy(alpha = if (isAdd) 0.5f else 0.22f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (isAdd) Icon(Icons.Default.Add, contentDescription = "添加",
                        tint = Jin.inkFaint, modifier = Modifier.size(22.dp))
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

/** 书架网格单本书封面：平面圆角封面卡，共享节点包最外层保证一镜到底不脱开 */
@Composable
private fun BookCellFlat(b: NovelInfo, sel: Boolean, hot: Boolean) {
    Box(Modifier.fillMaxSize().sharedBookCover(b.id)) {
        Box(Modifier.fillMaxSize()
            .shadow(8.dp, RoundedCornerShape(12.dp), ambientColor = Jin.inkFaint, spotColor = Jin.inkFaint)
            .clip(RoundedCornerShape(12.dp))) {
            NovelCoverFace(b)
        }
        if (sel || hot) {
            Box(
                Modifier.matchParentSize().background(
                    if (hot) Jin.ember.copy(alpha = 0.30f) else Jin.ink.copy(alpha = 0.14f),
                    RoundedCornerShape(12.dp)
                )
            )
        }
    }
}

/**
 * 封面左侧的竖排书名：两列并排，左列一直写到封面下沿（更高），右列只剩一截（更短），
 * 两列合起来压在封面高度的三分之二以内；字上带一圈随时间从淡灰走到淡白的光晕。
 */
@Composable
private fun CoverTitleVertical(title: String) {
    if (title.isBlank()) return
    val ink = Color(0xFFFCFAF3)
    val glow = coverTitleGlow()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth
        val h = maxHeight
        // 字号跟着格子走：2 列宫格里能看清，3 列宫格也不糊
        val fs = (w.value * 0.068f).coerceIn(7.5f, 12.5f)
        val lh = fs * 1.14f
        val rowsMax = ((h.value * 0.66f) / lh).toInt().coerceIn(3, 14)
        val cap = rowsMax * 2
        val txt = if (title.length > cap) title.take((cap - 1).coerceAtLeast(1)) + "…" else title
        Box(
            Modifier.fillMaxSize().padding(start = w * 0.045f),
            contentAlignment = Alignment.CenterStart
        ) {
            VerticalTitle(
                title = txt,
                colsMax = 2,
                rowsMax = rowsMax,
                fontSize = fs.sp,
                lineHeight = lh.sp,
                color = ink,
                gap = (fs * 0.26f).dp,
                glow = glow,
                outline = Color(0x99150E07)
            )
        }
    }
}

/**
 * 手绘磨砂玻璃：不改结构、不引三方库，就在原有 Compose 里用 Canvas 一层一层刷出来。
 * 乳白底 → 两团散光 → 一道横向反光带 → 碎冰颗粒 → 玻璃边，五层叠出一块厚玻璃的材料感。
 * 书架那一长条玻璃用它，以后 dock、弹窗背板也能直接套。
 */
@Composable
private fun FrostGlass(
    modifier: Modifier,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(3.dp),
    base: Color = Color.Transparent,
    veil: Float = 0f
) {
    val tex = remember { frostTexture(1080, 216) }
    Box(modifier.clip(shape)) {
        Canvas(Modifier.fillMaxSize()) { drawFrostGlass(tex, base, veil) }
    }
}

/**
 * 玻璃背板：给 dock、弹窗这类「浮在内容上面」的板子用。底座铺一层底色（veil 控制雾的浓度，
 * 保证字压在上面读得清），再叠同一套手绘玻璃，形状/阴影和原来一致，结构一点没动。
 */
@Composable
private fun GlassPanel(
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(20.dp),
    base: Color = Jin.paper,
    veil: Float = 0.90f,
    elevation: Dp = 14.dp,
    content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit
) {
    Box(modifier.shadow(elevation, shape, clip = false).clip(shape)) {
        FrostGlass(Modifier.matchParentSize(), shape = shape, base = base, veil = veil)
        content()
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFrostGlass(
    tex: ImageBitmap,
    base: Color = Color.Transparent,
    veil: Float = 0f
) {
    if (veil > 0f) drawRect(base.copy(alpha = veil.coerceIn(0f, 1f)))
    val w = size.width
    val h = size.height
    // 一、乳白底：上沿最薄、中段最厚、下沿再亮一线，像一块压在书上的厚玻璃
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0x30FFFFFF), Color(0x14FFFFFF), Color(0x1FFFFFFF), Color(0x2BFFFFFF)),
            endY = h
        )
    )
    // 二、散光：左上偏中一大团，右下角一小团
    drawRect(
        Brush.radialGradient(
            0f to Color(0x38FFFFFF), 0.55f to Color(0x12FFFFFF), 1f to Color(0x00FFFFFF),
            center = Offset(w * 0.32f, h * 0.04f), radius = w * 0.66f
        )
    )
    drawRect(
        Brush.radialGradient(
            0f to Color(0x10FFFFFF), 1f to Color(0x00FFFFFF),
            center = Offset(w * 0.84f, h * 0.96f), radius = w * 0.44f
        )
    )
    // 三、一条横向反光带：有这道光，才不是一片白雾
    drawRect(
        Brush.horizontalGradient(
            0f to Color(0x00FFFFFF), 0.30f to Color(0x18FFFFFF),
            0.62f to Color(0x0AFFFFFF), 1f to Color(0x00FFFFFF)
        ),
        topLeft = Offset(0f, h * 0.18f),
        size = Size(w, h * 0.18f)
    )
    // 四、碎冰颗粒：一张细颗粒小图铺满，颗粒只有一两个像素，不再是白汤圆
    drawImage(
        image = tex,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(tex.width, tex.height),
        dstOffset = IntOffset.Zero,
        dstSize = IntSize(w.toInt().coerceAtLeast(1), h.toInt().coerceAtLeast(1))
    )
    // 五、折射边：内缘一圈亮环 + 再往里一圈更淡的，像透镜把光折进来；下沿内侧压一线暗
    drawRect(Color(0x4DFFFFFF), style = Stroke(1.4f))
    drawRect(
        Color(0x1FFFFFFF),
        topLeft = Offset(2.6f, 2.6f),
        size = Size((w - 5.2f).coerceAtLeast(1f), (h - 5.2f).coerceAtLeast(1f)),
        style = Stroke(1f)
    )
    drawRect(
        Color(0x1A000000),
        topLeft = Offset(1.6f, (h - 4.2f).coerceAtLeast(0f)),
        size = Size((w - 3.2f).coerceAtLeast(1f), 2.6f)
    )
    // 六、顶部一道高光弧：光从上方压下来，玻璃上沿才亮
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0x3DFFFFFF), Color(0x0AFFFFFF), Color(0x00FFFFFF)),
            startY = 0f, endY = h * 0.34f
        )
    )
    drawRect(
        Brush.verticalGradient(listOf(Color(0x00000000), Color(0x12000000)), startY = h * 0.72f, endY = h)
    )
}

/** 磨砂玻璃的碎冰纹理：透明底上撒白色细小亮点和几条弧纹，画一次存成小图反复拉伸 */
private fun frostTexture(w: Int, h: Int): ImageBitmap {
    val bmp = ImageBitmap(w, h)
    val scope = androidx.compose.ui.graphics.drawscope.CanvasDrawScope()
    scope.draw(
        androidx.compose.ui.unit.Density(1f),
        androidx.compose.ui.unit.LayoutDirection.Ltr,
        androidx.compose.ui.graphics.Canvas(bmp),
        Size(w.toFloat(), h.toFloat())
    ) {
        var seed = 20261228
        fun rnd(): Float {
            seed = (seed * 1103515245 + 12345) and 0x7fffffff
            return (seed % 9973).toFloat() / 9973f
        }
        val n = (w * h / 96).coerceIn(600, 3600)
        for (i in 0 until n) {
            val x = rnd() * w
            val y = rnd() * h
            val r = 0.4f + rnd() * 0.7f
            if (rnd() > 0.52f) {
                drawCircle(Color(1f, 1f, 1f, 0.13f + rnd() * 0.22f), r, Offset(x, y))
            } else {
                drawCircle(Color(0.40f, 0.36f, 0.30f, 0.05f + rnd() * 0.09f), r, Offset(x, y))
            }
        }
        for (i in 0 until 14) {
            val cx = rnd() * w
            val cy = rnd() * h
            val rr = 5f + rnd() * 22f
            drawArc(
                color = Color(1f, 1f, 1f, 0.10f + rnd() * 0.12f),
                startAngle = 190f + rnd() * 40f,
                sweepAngle = 60f + rnd() * 50f,
                useCenter = false,
                topLeft = Offset(cx - rr, cy - rr),
                size = Size(rr * 2f, rr * 2f),
                style = Stroke(0.7f)
            )
        }
    }
    return bmp
}
/** 文件夹的那一格：一个带书角的纸文件夹，里侧摞两本小封面 */
@Composable
private fun FolderFace(g: LibGroup, count: Int, sel: Boolean = false) {
    Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().background(Color(0xFFF1E6D2), RoundedCornerShape(12.dp))
                .border(1.dp, Jin.hairline, RoundedCornerShape(12.dp)))
            Column(
                Modifier.fillMaxSize().padding(horizontal = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    g.name.take(6), fontFamily = FontFamily.Serif, fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold, color = Color(0xFF3A2E22),
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(20.dp).height(15.dp).background(Color(0xFFC2705A), RoundedCornerShape(2.dp)))
                    Spacer(Modifier.width(3.dp))
                    Box(Modifier.width(17.dp).height(13.dp).background(Color(0xFFB7A992), RoundedCornerShape(2.dp)))
                }
                Spacer(Modifier.height(5.dp))
                Text("$count 本", fontSize = 9.sp, color = Color(0xFF6B5B45))
            }
            // 选中态跟书一样：描边 + 右上角圆形勾
            if (sel) {
                Box(Modifier.matchParentSize().border(2.5.dp, Jin.ember, RoundedCornerShape(12.dp)))
                Box(
                    Modifier.align(Alignment.TopEnd).padding(1.dp)
                        .size(27.dp).clip(CircleShape).background(Jin.ember),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Check, contentDescription = "已选", tint = Color.White,
                        modifier = Modifier.size(15.dp))
                }
            }
        }
    }

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BookRows(
    books: List<NovelInfo>,
    folders: List<LibGroup>,
    lib: Map<String, LibBook>,
    cols: Int,
    editMode: Boolean,
    selBooks: Set<String>,
    selGroups: Set<String>,
    onBookPos: (String, Float) -> Unit = { _, _ -> },
    onTap: (NovelInfo) -> Unit,
    onLong: (NovelInfo) -> Unit,
    onSelectBook: (String) -> Unit,
    onFolderTap: (LibGroup) -> Unit,
    onFolderSelect: (String) -> Unit,
    onAdd: () -> Unit = {}
) {
    Column(Modifier.fillMaxWidth()) {
        folders.forEach { g ->
            val cnt = lib.values.count { it.group == g.id }
            val on = g.id in selGroups
            Row(
                Modifier.fillMaxWidth()
                    .onGloballyPositioned { cp -> onBookPos(g.id, cp.boundsInWindow().top) }
                    .combinedClickable(
                        onClick = { if (editMode) onFolderSelect(g.id) else onFolderTap(g) },
                        onLongClick = { onFolderTap(g) }
                    )
                    .padding(vertical = 11.dp, horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.width(42.dp).height(52.dp).background(Color(0xFFF1E6D2), RoundedCornerShape(6.dp))
                    .border(1.dp, Jin.hairline, RoundedCornerShape(6.dp)), contentAlignment = Alignment.Center) {
                    Text("▤", fontSize = 18.sp, color = Jin.inkSoft)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(g.name, fontFamily = FontFamily.Serif, fontSize = 17.sp,
                        color = if (on) Jin.ember else Jin.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(4.dp))
                    Text("分组 · $cnt 本", fontSize = 11.sp, color = Jin.inkFaint)
                }
                if (editMode) {
                    Box(
                        Modifier.size(22.dp).clip(CircleShape)
                            .background(if (on) Jin.ember else Color.Transparent)
                            .border(1.5.dp, if (on) Jin.ember else Jin.hairline, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (on) Icon(Icons.Default.Check, contentDescription = "已选",
                            tint = Color.White, modifier = Modifier.size(15.dp))
                    }
                } else {
                    Text("›", fontSize = 18.sp, color = Jin.inkFaint)
                }
            }
            DividerLine()
        }
        books.forEach { n ->
            val on = n.id in selBooks
            Row(
                Modifier.fillMaxWidth()
                    .onGloballyPositioned { cp -> onBookPos(n.id, cp.boundsInWindow().top) }
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (on) Jin.emberSoft else Jin.card)
                    .border(1.dp, Jin.hairline, RoundedCornerShape(16.dp))
                    .combinedClickable(
                        onClick = { if (editMode) onSelectBook(n.id) else onTap(n) },
                        onLongClick = { onLong(n) }
                    )
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.width(60.dp).height(80.dp).sharedBookCover(n.id)) {
                    NovelCover(n, Modifier.fillMaxSize(), 10.sp)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(cleanTitle(lib[n.id]?.title ?: n.title), fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (on) Jin.ember else Jin.ink,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(3.dp))
                    val author = lib[n.id]?.author.orEmpty()
                    Text(
                        if (author.isNotBlank()) author + " · ${n.chapterCount} 章" else "${n.chapterCount} 章 · " +
                            if (n.kind != "txt") n.kind.uppercase() else "连载中",
                        fontSize = 11.sp, color = Jin.inkFaint, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                if (editMode) {
                    Box(
                        Modifier.size(22.dp).clip(CircleShape)
                            .background(if (on) Jin.ember else Color.Transparent)
                            .border(1.5.dp, if (on) Jin.ember else Jin.hairline, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (on) Icon(Icons.Default.Check, contentDescription = "已选",
                            tint = Color.White, modifier = Modifier.size(15.dp))
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        // 末尾「＋」空格：点它导入新书
        Row(
            Modifier.fillMaxWidth().combinedClickable(onClick = onAdd)
                .padding(vertical = 11.dp, horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.width(46.dp).height(62.dp)
                    .border(1.dp, Jin.inkFaint.copy(alpha = 0.5f), RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Add, contentDescription = "添加",
                    tint = Jin.inkFaint, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(14.dp))
            Text("导入书籍", fontFamily = FontFamily.Serif, fontSize = 17.sp, color = Jin.ink)
        }
        DividerLine()
    }
}

@Composable
private fun BookCard(n: NovelInfo, selected: Boolean, onClick: () -> Unit) {
    val title = cleanTitle(n.title)
    val blurb = when {
        title.contains("血烬") -> "在灰烬之上，\n我将重建属于我的世界。"
        else -> null
    }
    HairCard(onClick = onClick, padding = 0.dp) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            NovelCover(n, Modifier.width(52.dp).height(72.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontFamily = FontFamily.Serif, fontSize = 21.sp, fontWeight = FontWeight.SemiBold,
                    color = Jin.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(5.dp))
                Text("${n.chapterCount} 章 · " + if (n.kind != "txt") n.kind.uppercase() else "连载中", fontSize = 12.sp, color = Jin.inkFaint)
                if (blurb != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(blurb, fontFamily = FontFamily.Serif, fontSize = 13.sp, color = Jin.inkSoft, lineHeight = 20.sp)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TagChip("奇幻")
                        TagChip("史诗")
                    }
                }
            }
            Text("›", fontSize = 20.sp, color = Jin.inkFaint)
        }
    }
}

@Composable
fun TagChip(text: String) {
    Box(
        Modifier.background(Color(0xFFEFE6D6), RoundedCornerShape(999.dp)).padding(horizontal = 10.dp, vertical = 4.dp)
    ) { Text(text, fontSize = 10.sp, color = Jin.inkSoft) }
}

/** 用纸色+朱砂书脊现画的小封面，标题竖排 */
@Composable
fun BookCover(title: String, modifier: Modifier = Modifier, fs: androidx.compose.ui.unit.TextUnit = 10.sp, spine: Color = Jin.ember) {
    val lines = title.take(4).chunked(2)
    Box(
        modifier
            .background(Color(0xFFFAF0DC), RoundedCornerShape(0.dp))
            .border(1.dp, Jin.hairline, RoundedCornerShape(0.dp))
    ) {
        Box(Modifier.fillMaxHeight().width(7.dp).background(spine))
        Column(
            Modifier.fillMaxSize().padding(start = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            lines.forEach { line ->
                Text(line, fontFamily = FontFamily.Serif, fontSize = fs, color = Jin.ink, lineHeight = fs * 1.15f)
            }
        }
    }
}

// ───────────────────────────── 章节目录 ─────────────────────────────

@Composable
fun ChaptersPage(
    novel: String,
    chapters: List<ChapterInfo>,
    onBack: () -> Unit,
    onOpen: (Int) -> Unit
) {
    val bookTitle = Library.book(novel)?.title ?: cleanTitle(novel)
    val backdrop = rememberPageBackdrop()
    Box(Modifier.fillMaxSize().background(Jin.paper)) {
        LazyColumn(
            Modifier.fillMaxSize().pageBackdropRecord(backdrop)
                .padding(top = 56.dp)
                .padding(horizontal = if (isDesktop) 40.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            var lastVolume = ""
            items(chapters) { c ->
                if (c.volume != lastVolume) {
                    lastVolume = c.volume
                    Text(c.volume, fontSize = 12.sp, color = Jin.inkFaint,
                        modifier = Modifier.padding(start = 2.dp, top = 14.dp, bottom = 6.dp))
                }
                MdItem(
                    title = c.title,
                    desc = "${c.chars} 字 · ${c.updatedAt}",
                    onClick = { onOpen(c.index) }
                )
            }
        }
        TopBar(title = bookTitle, subtitle = "${chapters.size} 章 · 共 ${fmtChars(chapters.sumOf { it.chars }.toLong())}", onBack = onBack, backdrop = backdrop)
    }
}

@Composable
internal fun TopBar(title: String, subtitle: String = "", onBack: () -> Unit, backdrop: PageBackdrop? = null, actions: @Composable RowScope.() -> Unit = {}) {
    MdTopBar(
        title = title,
        subtitle = subtitle.ifEmpty { null },
        onBack = onBack,
        backdrop = backdrop,
        actions = {
            // MdTopBar 的 actions 是无作用域，这里把 RowScope 作用域交回去
            Row { actions() }
        }
    )
}

// ───────────────────────────── 统计（dock 第三个入口）─────────────────────────────

@Composable
fun StatsPage(
    novels: List<NovelInfo>,
    novel: String?,
    chapters: List<ChapterInfo>,
    onContinue: (String, Int) -> Unit
) {
    val days = Stats.allDays()
    val todaySec = days[Stats.today().toString()] ?: 0L
    val monthSec = Stats.monthSecondsAll()
    val weekSec = Stats.weekSeconds()
    val lastWeek = Stats.lastWeekSecondsAll()
    val cumulative = novel?.let { Stats.cumulativeChars(it, chapters) } ?: 0L
    val streak = Stats.streak()

    // 当前阅读：优先「最后打开的那本」，否则退回最近有进度的书
    val reading = novels.firstOrNull { it.id == novel && Library.progress(it.id) != null }
        ?: novels.filter { Library.progress(it.id) != null }
            .maxByOrNull { Library.progress(it.id)?.updatedAt ?: 0L }
    val prog = reading?.let { Library.progress(it.id) }

    val scroll = rememberScrollState()
    Column(
        Modifier.fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = if (isDesktop) 44.dp else 16.dp)
            .padding(top = if (isDesktop) 36.dp else 0.dp, bottom = if (isDesktop) 24.dp else 116.dp)
    ) {
        MdFlexTopBar("统计", scroll.value.toFloat())
        Spacer(Modifier.height(14.dp))

        MdCard {
            Row(Modifier.fillMaxWidth()) {
                StatCell(fmtDuration(todaySec), "今日", Modifier.weight(1f))
                StatCell(fmtDuration(monthSec), "本月", Modifier.weight(1f))
                StatCell("$streak 天", "连续", Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth()) {
                StatCell(fmtDuration(weekSec), "近七日", Modifier.weight(1f))
                StatCell(fmtDuration(lastWeek), "上周", Modifier.weight(1f))
                StatCell(fmtChars(cumulative), "累计字数", Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(14.dp))

        // 热力图：最近 12 周，一列一周，一行一天
        MdCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("阅读热力", fontSize = 13.sp, color = Jin.inkSoft, modifier = Modifier.weight(1f))
                Text("最近 12 周", fontSize = 10.sp, color = Jin.inkFaint)
            }
            Spacer(Modifier.height(12.dp))
            HeatGrid(days)
        }
        Spacer(Modifier.height(14.dp))

        // 当前阅读
        MdCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.MenuBook, null, tint = Jin.ember, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("当前阅读", fontSize = 13.sp, color = Jin.inkSoft, modifier = Modifier.weight(1f))
                if (reading != null && prog != null) {
                    PillButton("继续", filled = false) { onContinue(reading.id, prog.chapter) }
                }
            }
            Spacer(Modifier.height(10.dp))
            if (reading == null || prog == null) {
                Text("还没有在读的书。回书库挑一本，读几页这里就会接上。", fontSize = 12.sp, color = Jin.inkFaint)
            } else {
                Text(cleanTitle(reading.title), fontSize = 15.sp, color = Jin.ink, maxLines = 1)
                Spacer(Modifier.height(4.dp))
                Text(
                    "${prog.title.ifBlank { "第 ${prog.chapter + 1} 章" }} · ${(prog.percent).roundToInt()}% · 共 ${reading.chapterCount} 章",
                    fontSize = 11.sp, color = Jin.inkFaint, maxLines = 1
                )
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier.fillMaxWidth().height(3.dp)
                        .background(Jin.hairline, RoundedCornerShape(2.dp))
                ) {
                    Box(
                        Modifier.fillMaxWidth((prog.percent / 100f).coerceIn(0f, 1f)).fillMaxHeight()
                            .background(Jin.ember, RoundedCornerShape(2.dp))
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))

        // 当前听书：阅读页点耳机开始念，这里就跟着变成「正在念什么」
        MdCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Headphones, null, tint = Jin.inkFaint, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("当前听书", fontSize = 13.sp, color = Jin.inkSoft, modifier = Modifier.weight(1f))
                TagChip(if (Listen.on) "朗读中" else "未开始")
            }
            Spacer(Modifier.height(8.dp))
            if (Listen.on) {
                Text(
                    "${Listen.bookTitle.ifBlank { "这本书" }} · 第 ${Listen.chapter + 1} 章"
                        + (if (Listen.page > 0) " 第 ${Listen.page + 1} 页" else ""),
                    fontSize = 12.sp, color = Jin.ink, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                if (Listen.chapterTitle.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        Listen.chapterTitle, fontSize = 11.sp, color = Jin.inkFaint,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text("已念 ${Listen.minutes()} 分钟", fontSize = 10.sp, color = Jin.inkFaint)
            } else {
                Text(
                    "进阅读页呼出菜单，点面板上方的耳机圆钮开始念；念完一页自动往下翻。",
                    fontSize = 11.sp, color = Jin.inkFaint
                )
            }
        }
    }
}

/** 热力图：7 行 × 12 列小方块，颜色深浅按当天阅读时长分五档 */
@Composable
private fun HeatGrid(days: Map<String, Long>) {
    val today = Stats.today()
    val cells = remember(days.size, today) {
        val out = ArrayList<Pair<kotlinx.datetime.LocalDate, Long>>(84)
        for (i in 83 downTo 0) {
            val d = today.minus(i, kotlinx.datetime.DateTimeUnit.DAY)
            out.add(d to (days[d.toString()] ?: 0L))
        }
        out
    }
    val maxSec = (cells.maxOfOrNull { it.second } ?: 0L).coerceAtLeast(1L)
    Column {
        for (row in 0 until 7) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                for (col in 0 until 12) {
                    val cell = cells.getOrNull(col * 7 + row)
                    val sec = cell?.second ?: 0L
                    val lv = when {
                        sec <= 0L -> 0
                        sec < maxSec * 0.15f -> 1
                        sec < maxSec * 0.4f -> 2
                        sec < maxSec * 0.7f -> 3
                        else -> 4
                    }
                    val c = when (lv) {
                        0 -> Color(0x0F1F1D1A)
                        1 -> Jin.ember.copy(alpha = 0.18f)
                        2 -> Jin.ember.copy(alpha = 0.38f)
                        3 -> Jin.ember.copy(alpha = 0.62f)
                        else -> Jin.ember
                    }
                    Box(
                        Modifier.weight(1f).height(14.dp)
                            .background(c, RoundedCornerShape(3.dp))
                    )
                }
            }
            Spacer(Modifier.height(3.dp))
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("少", fontSize = 9.sp, color = Jin.inkFaint)
            listOf(0.18f, 0.38f, 0.62f, 1f).forEach {
                Spacer(Modifier.width(3.dp))
                Box(Modifier.size(9.dp).background(Jin.ember.copy(alpha = it), RoundedCornerShape(2.dp)))
            }
            Spacer(Modifier.width(3.dp))
            Text("多", fontSize = 9.sp, color = Jin.inkFaint)
        }
    }
}

/** 我的页内部导航路由：子规则页按栈推进，返回逐层 pop，避免三级页一口气退回我的主页 */
private sealed interface MineRoute {
    data class Sub(val sub: MineSub) : MineRoute
}

@Composable
fun MinePage(
    novel: String?,
    chapters: List<ChapterInfo>,
    connected: Boolean,
    onAbout: () -> Unit,
    onSettings: () -> Unit = {},
    onScanFolder: () -> Unit = {},
    onOpenChapter: (String, Int) -> Unit = { _, _ -> }
) {
    var stack by remember { mutableStateOf<List<MineRoute>>(emptyList()) }
    val popMine = { stack = stack.dropLast(1) }
    val pushMine = { r: MineRoute -> stack = stack + r }
    LaunchedEffect(stack) {
        AppLog.i("mine", if (stack.isNotEmpty()) "进二级页栈深 ${stack.size} → dock 收起" else "回我的 → dock 复位")
        Chrome.hideDock = stack.isNotEmpty()
    }

    Box(Modifier.fillMaxSize()) {
    val scroll = rememberScrollState()

    Box(Modifier.fillMaxSize()) {
        // 照参考 MyScreen.kt：整页一条竖滚，水平 16dp、底留 120dp 给浮动导航，
        // 顶上是会随滚动收起来的大标题，右上一个动作按钮都不挂
        Column(
            Modifier.fillMaxSize()
                .verticalScroll(scroll)
                .padding(horizontal = if (isDesktop) 44.dp else 16.dp)
                .padding(bottom = if (isDesktop) 24.dp else 116.dp)
        ) {
            MdFlexTopBar("我的", scroll.value.toFloat())

            // 一、常用功能
            MdSection("常用功能") {
                MdItem(
                    "书签",
                    desc = "查看收藏的全部书签与批注",
                    icon = Icons.Outlined.Bookmark
                ) {
                    AppLog.i("mine", "书签 → 全部书签")
                    stack = listOf(MineRoute.Sub(MineSub.BOOKMARKS))
                }
                MdItem(
                    "阅读记录",
                    desc = "最近阅读历史与时长统计",
                    icon = Icons.Outlined.History
                ) {
                    AppLog.i("mine", "阅读记录 → 历史与时长")
                    stack = listOf(MineRoute.Sub(MineSub.HISTORY))
                }
            }

            // 二、外观与阅读
            MdSection("外观与阅读") {
                MdItem(
                    "主题",
                    desc = "模式、主题色、纸色与卡片样式",
                    icon = Icons.Outlined.Palette
                ) {
                    AppLog.i("mine", "主题 → 外观页")
                    stack = listOf(MineRoute.Sub(MineSub.THEME))
                }
                MdItem(
                    "阅读界面",
                    desc = "翻页方式、排版、边距与点击区域",
                    icon = Icons.Outlined.Description
                ) {
                    AppLog.i("mine", "阅读界面 → 阅读设置")
                    stack = listOf(MineRoute.Sub(MineSub.READCFG))
                }
                MdItem(
                    "朗读",
                    desc = "引擎、音色、语速与定时",
                    icon = Icons.Outlined.Headphones
                ) {
                    AppLog.i("mine", "朗读 → 听书设置")
                    stack = listOf(MineRoute.Sub(MineSub.LISTEN))
                }
            }

            // 三、规则
            MdSection("规则") {
                MdItem(
                    "替换净化",
                    desc = "过滤正文广告与替换错别字",
                    icon = Icons.Outlined.FindReplace
                ) {
                    AppLog.i("mine", "替换净化 → 规则列表")
                    stack = listOf(MineRoute.Sub(MineSub.REPLACE))
                }
                MdItem(
                    "目录规则",
                    desc = "识别章节标题的规则，导入时自动切目录",
                    icon = Icons.Outlined.MenuBook
                ) {
                    AppLog.i("mine", "目录规则 → 正则列表")
                    stack = listOf(MineRoute.Sub(MineSub.TOC))
                }
                MdItem(
                    "重点划线",
                    desc = "正文长按可打的划线颜色",
                    icon = Icons.Outlined.Palette
                ) {
                    AppLog.i("mine", "重点划线 → 划线标签列表")
                    stack = listOf(MineRoute.Sub(MineSub.TAGS))
                }
                MdItem(
                    "字典",
                    desc = "本地词库与个人词条，长按正文查词",
                    icon = Icons.Outlined.Description
                ) {
                    AppLog.i("mine", "字典 → 词典目录")
                    stack = listOf(MineRoute.Sub(MineSub.DICT))
                }
            }

            // 四、安全与信息
            MdSection("安全与信息") {
                MdItem(
                    "安全锁",
                    desc = if (Lock.hasCode()) "已开启 · 冷启动要输四位密码" else "没开 · 冷启动先过这一关",
                    icon = Icons.Outlined.Lock
                ) {
                    AppLog.i("mine", "安全锁 → 应用锁")
                    stack = listOf(MineRoute.Sub(MineSub.LOCK))
                }
                MdItem(
                    "运行日志",
                    desc = "最近的操作与诊断记录",
                    icon = Icons.Outlined.Info
                ) {
                    AppLog.i("mine", "日志 → 运行日志")
                    stack = listOf(MineRoute.Sub(MineSub.LOG))
                }
                MdItem(
                    "储存管理",
                    desc = "书籍、缓存、封面与字体各占多少空间",
                    icon = Icons.Outlined.Download
                ) {
                    AppLog.i("mine", "储存管理 → 储存页")
                    stack = listOf(MineRoute.Sub(MineSub.CACHE))
                }
                MdItem(
                    "备份与恢复",
                    desc = "换机、重装前先导一份",
                    icon = Icons.Outlined.History
                ) {
                    AppLog.i("mine", "备份与恢复 → 备份页")
                    stack = listOf(MineRoute.Sub(MineSub.BACKUP))
                }
                MdItem(
                    "关于",
                    desc = "版本号与项目说明",
                    icon = Icons.Outlined.Info
                ) {
                    AppLog.i("mine", "关于 → 关于页")
                    stack = listOf(MineRoute.Sub(MineSub.ABOUT))
                }
                MdItem(
                    "退出",
                    desc = null,
                    icon = Icons.AutoMirrored.Filled.ExitToApp
                ) {
                    AppLog.i("mine", "退出 → 关闭 App")
                    exitApp()
                }
            }
        }
        }

        stack.lastOrNull()?.let { top ->
            when (top) {
                is MineRoute.Sub -> MineSubPage(
                    sub = top.sub, novel = novel, chapters = chapters,
                    onBack = popMine,
                    onSub = { s -> if (s == null) popMine() else pushMine(MineRoute.Sub(s)) },
                    onOpenAt = { id, ch -> onOpenChapter(id, ch) }
                )
            }
        }
    }
}

@Composable
private fun RowLabel(text: String) {
    Text(text, fontSize = 11.sp, color = Jin.inkFaint, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp))
}

private enum class MineSub(val title: String, val hint: String) {
    BOOKMARKS("书签", "书里夹过的每一处，点一条直接回到那一章"),
    HISTORY("阅读记录", "最近在读、读到哪、这周花了多少时间"),
    REPLACE("替换净化", "净化正文广告语、乱码与错别字；阅读时长按选中文字即可添加"),
    TOC("目录规则", "自己写规则认章节，导入时自动切目录"),
    DICT("字典", "在线词典与离线词库链接，本地词条在这里查"),
    TAGS("重点划线", "正文长按可打的划线颜色"),
    THEME("外观", "主题模式、主题色、纸色与卡片样式"),
    READCFG("阅读界面", "屏幕、翻页控制、震动与目录切分"),
    LISTEN("听书（TTS）", "语速、音调与音色"),
    ABOUT("关于", "悦听"),
    CACHE("储存管理", "书籍文件、章节缓存、封面与字体各自占多少"),
    BACKUP("备份与恢复", "书库 · 分组 · 书签 · 进度 · 设置"),
    LOG("运行日志", "最近的操作与诊断记录"),
    LOCK("安全锁", "冷启动四位数字密码")
}

/** 我的页的二级页：左缘往右滑（或点左上「‹」）退回「我的」 */
@Composable
private fun MineSubPage(
    sub: MineSub,
    novel: String?,
    chapters: List<ChapterInfo>,
    onBack: () -> Unit,
    onSub: (MineSub?) -> Unit = {},
    onOpenAt: (String, Int) -> Unit = { _, _ -> },
) {
    var sw by remember(sub) { mutableStateOf(0f) }
    val backdrop = rememberPageBackdrop()
    // 系统返回（含手势导航的左缘右滑）先只负责关这一层子页，
    // 别再冒泡到 AppRoot 那边把「我的」整页踢回首页书架
    PlatformBackHandler(enabled = true) {
        AppLog.i("mine", "系统返回 → 关子页 ${sub.title}")
        sw = 0f
        onBack()
    }
    val edgePx = with(LocalDensity.current) { 52.dp.toPx() }
    Box(
        Modifier
            .fillMaxSize()
            .background(Jin.paper)
            .graphicsLayer { translationX = sw }
            .pointerInput(sub) {
                awaitEachGesture {
                    val d = awaitFirstDown(requireUnconsumed = false)
                    // 只认屏幕左边缘起手，免得抢了竖向滚动
                    if (d.position.x > edgePx) return@awaitEachGesture
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == d.id } ?: break
                        val dx = (ch.position.x - d.position.x).coerceAtLeast(0f)
                        if (dx > 6f) {
                            sw = dx * 0.9f
                            ch.consume()
                        }
                        if (!ch.pressed) break
                    }
                    if (sw > size.width * 0.30f) {
                        AppLog.i("mine", "左缘右滑 ${sw.toInt()} → 返回${sub.title}")
                        sw = 0f
                        onBack()
                    } else {
                        sw = 0f
                    }
                }
            }
    ) {
        val scroll = rememberScrollState()
        Column(
            Modifier.fillMaxSize().pageBackdropRecord(backdrop)
                .verticalScroll(scroll)
                .padding(horizontal = if (isDesktop) 44.dp else 16.dp)
                .padding(top = if (isDesktop) 30.dp else 48.dp, bottom = 96.dp)
        ) {
            // 应用锁子页自己带 MdTopBar，外层不再叠一道，避免顶栏画两遍
            when (sub) {
                MineSub.LOCK -> LockSetupPage(onBack = { onSub(null) })
                else -> {
                    MdSubHero(title = sub.title, subtitle = sub.hint, scrollPx = scroll.value.toFloat())
                    when (sub) {
                        MineSub.BOOKMARKS -> MineBookmarksBody(onOpen = { id, ch -> onSub(null); onOpenAt(id, ch) })
                        MineSub.HISTORY -> MineHistoryBody()
                        MineSub.REPLACE -> MineReplaceBody()
                        MineSub.TOC -> MineTocBody()
                        MineSub.DICT -> MineDictBody()
                        MineSub.TAGS -> MineTagsBody()
                        MineSub.THEME -> ThemeBody()
                        MineSub.READCFG -> ReadInterfaceBody()
                        MineSub.LISTEN -> MineListenBody()
                        MineSub.ABOUT -> MineAboutBody()
                        MineSub.CACHE -> MineCacheBody()
                        MineSub.BACKUP -> MineBackupBody()
                        MineSub.LOG -> MineLogBody()
                        else -> Unit
                    }
                }
            }
        }
        // 前景层：子页顶栏固定在顶部、不随内容滚动（应用锁自带顶栏，这里不重复画）
        when (sub) {
            MineSub.LOCK -> Unit
            else -> MdTopBar(
                title = sub.title, subtitle = sub.hint, onBack = onBack, backdrop = backdrop,
                collapse = true, scrollPx = scroll.value.toFloat()
            )
        }
    }
}

@Composable
private fun MineStatsBody(novel: String?, chapters: List<ChapterInfo>) {
    val cumulative = novel?.let { Stats.cumulativeChars(it, chapters) } ?: 0L
    val streak = Stats.streak()
    val week = Stats.weekSeconds()
    val last7 = Stats.last7()
    val maxDay = (last7.maxOfOrNull { it.second } ?: 0L).coerceAtLeast(1L)
    val total = last7.sumOf { it.second }
    MdCard {
        Row(Modifier.fillMaxWidth()) {
            StatCell(fmtChars(cumulative), "本书累计", Modifier.weight(1f))
            StatCell("$streak 天", "连续", Modifier.weight(1f))
            StatCell(fmtDuration(week), "本周", Modifier.weight(1f))
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth().height(72.dp), verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            last7.forEach { (_, sec) ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.fillMaxWidth().height((4 + 60f * sec / maxDay).dp)
                            .background(if (sec > 0) Jin.ember.copy(alpha = 0.75f) else Jin.hairline,
                                RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            last7.forEach { (d, _) ->
                Text(weekLabel(d.dayOfWeek), fontSize = 10.sp, color = Jin.inkFaint,
                    modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
        Spacer(Modifier.height(10.dp))
        Text("七日合计 ${fmtDuration(total)}", fontSize = 11.sp, color = Jin.inkFaint)
    }
    Spacer(Modifier.height(12.dp))
    MdSection {
        Column {
            last7.reversed().forEachIndexed { i, row ->
                if (i > 0) DividerLine()
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${row.first.month.ordinal + 1} 月 ${row.first.day} 日", fontSize = 13.sp,
                        color = Jin.ink, modifier = Modifier.weight(1f))
                    Text(if (row.second > 0) fmtDuration(row.second) else "—", fontSize = 12.sp,
                        color = if (row.second > 0) Jin.ember else Jin.inkFaint)
                }
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    // 扩展口径：今天、本月、与上周比一比，最后给一个清空统计的口子
    val todaySec = Stats.secondsOn(Stats.today())
    val monthSec = remember { Stats.monthSecondsAll() }
    val lastWeek = remember { Stats.lastWeekSecondsAll() }
    var askReset by remember { mutableStateOf(false) }
    MdCard {
        Row(Modifier.fillMaxWidth()) {
            StatCell(fmtDuration(todaySec), "今天", Modifier.weight(1f))
            StatCell(fmtDuration(monthSec), "本月", Modifier.weight(1f))
            StatCell(fmtDuration(lastWeek), "上周", Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        val diff = Stats.weekSeconds() - lastWeek
        Text(
            when {
                lastWeek == 0L && Stats.weekSeconds() == 0L -> "本周还没开始读。"
                lastWeek == 0L -> "本周比上周多出 ${fmtDuration(Stats.weekSeconds())}（上周没读）。"
                diff >= 0 -> "本周比上周多 ${fmtDuration(diff)}。"
                else -> "本周比上周少 ${fmtDuration(-diff)}。"
            },
            fontSize = 11.sp, color = Jin.inkFaint
        )
        Spacer(Modifier.height(12.dp))
        DividerLine()
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("清空阅读统计", fontFamily = FontFamily.Serif, fontSize = 14.sp, color = Jin.ink)
            Spacer(Modifier.weight(1f))
            Text("重置 ›", fontSize = 12.sp, color = Jin.ember,
                modifier = Modifier.clickable { askReset = true }.padding(8.dp))
        }
        Text("只清时长与七日柱状，不动书、书签和阅读进度。", fontSize = 11.sp, color = Jin.inkFaint)
    }
    if (askReset) {
        Dialog(onDismissRequest = { askReset = false }) {
            MdDialogSurface {
                Column(Modifier.padding(20.dp)) {
                    Text("清空阅读统计？", fontFamily = FontFamily.Serif, fontSize = 16.sp, color = Jin.ink)
                    Spacer(Modifier.height(8.dp))
                    Text("时长和连续天数会一起归零，书和进度不受影响。", fontSize = 12.sp, color = Jin.inkFaint)
                    Spacer(Modifier.height(16.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Spacer(Modifier.weight(1f))
                        Text("取消", fontSize = 13.sp, color = Jin.inkSoft,
                            modifier = Modifier.clickable { askReset = false }.padding(10.dp))
                        Text("清空", fontSize = 13.sp, color = Jin.ember, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable {
                                askReset = false
                                Stats.reset()
                                AppLog.i("stats", "清空阅读统计")
                            }.padding(10.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun MineVolumesBody(chapters: List<ChapterInfo>) {
    if (chapters.isEmpty()) {
        EmptyHint("这本书还没有目录，先读一次让它切好章")
        return
    }
    val marks = chapters.filter { it.title.contains("卷") }
    MdCard {
        Text("共 ${chapters.size} 章", fontFamily = FontFamily.Serif, fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold, color = Jin.ink)
        Spacer(Modifier.height(10.dp))
        if (marks.isEmpty()) {
            Text("目录里没有带「卷」字样的标题。想分卷，就在书的目录放一个 分卷.json。",
                fontSize = 11.sp, color = Jin.inkFaint, lineHeight = 18.sp)
        } else {
            marks.take(60).forEach { m ->
                Text("· ${m.title}", fontSize = 12.sp, color = Jin.inkSoft,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun MineListenBody() {
    // 听书设置直接挂纯内容块，外层 MinePage 已是标准二级页（滚动列 + 顶栏），不再套弹窗卡片
    TtsSettingsContent(ink = Jin.ink, accent = Jin.ember) {}
}

@Composable
private fun MineAboutBody() {
    val version = remember { Prefs.get("appVersion", "3.11.0") }
    var showDisc by remember { mutableStateOf(false) }
    var showZan by remember { mutableStateOf(false) }
    var showLicense by remember { mutableStateOf(false) }

    MdCard {
        Text("悦听", fontSize = 24.sp, fontWeight = FontWeight.Medium, color = Jin.ink)
        Spacer(Modifier.height(6.dp))
        Text("版本 $version · 本地书库", fontSize = 12.sp, color = Jin.inkSoft)
        Spacer(Modifier.height(14.dp))
        Text(
            "一本只在家里用的阅读器：只读书，不改字；" +
                "能读 txt / md / epub / mobi / azw3 / docx / rtf / fb2 / html / pdf / cbz，" +
                "书架有 3D、宫格与列表三种摆法。书、封面和进度全在本机，不往外送。",
            fontSize = 13.sp, color = Jin.inkSoft, lineHeight = 22.sp
        )
    }

    Spacer(Modifier.height(12.dp))
    MdSection {
        MdItem(title = "免责声明", desc = "仅作本地阅读", icon = Icons.Outlined.Description,
            onClick = { showDisc = true })
        MdItem(title = "请我喝杯咖啡", desc = "看得顺心就打赏", icon = Icons.Outlined.Person,
            onClick = { showZan = true })
        MdItem(title = "开源许可", desc = "第三方组件", icon = Icons.Outlined.Settings,
            onClick = { showLicense = true })
        MdItem(title = "版本信息", value = version, icon = Icons.Outlined.Description, chevron = false)
    }

    Spacer(Modifier.height(12.dp))
    Text(
        "这个 App 不联网取书、不代下载、不提供任何书源。书是你自己放进来的，" +
            "读的也是你本机上的文件。",
        fontSize = 12.sp, color = Jin.inkSoft.copy(alpha = 0.85f), lineHeight = 20.sp,
        modifier = Modifier.padding(horizontal = 16.dp)
    )

    if (showDisc) {
        AboutDialog("免责声明", onDismiss = { showDisc = false }) {
            Text(
                "一、本应用只是本地阅读与书籍管理工具，不提供任何书籍的下载、搜索书源或分发服务，" +
                    "所有书籍均由使用者自行导入本机。\n\n" +
                    "二、书籍内容的著作权归原作者与出版方所有。因导入、复制、传播他人作品产生的责任由使用者自行承担。\n\n" +
                    "三、书籍、封面与阅读进度全部保存在本机应用目录，不上传任何服务器；" +
                    "卸载应用或清除数据会一起清掉，请自行备份重要内容。\n\n" +
                    "四、应用不收集、不上报你的书单与阅读记录。",
                fontSize = 12.sp, color = Jin.inkSoft, lineHeight = 22.sp
            )
        }
    }

    if (showZan) {
        AboutDialog("请我喝杯咖啡", onDismiss = { showZan = false }) {
            Text(
                "这软件没广告、没内购、也不卖书。要是它替你省了事，随手请作者喝杯咖啡就行——" +
                    "不给也照样能一直用。",
                fontSize = 12.sp, color = Jin.inkSoft, lineHeight = 22.sp
            )
            Spacer(Modifier.height(14.dp))
            val zan = remember { fsReadBytes("zan.png")?.let { decodeImageBytes(it) } }
            Box(
                Modifier.fillMaxWidth().height(200.dp)
                    .background(Jin.paper, RoundedCornerShape(12.dp))
                    .border(1.dp, Jin.hairline, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (zan != null) {
                    Image(zan, contentDescription = "赞赏码", contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(10.dp))
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("赞赏码未放", fontSize = 13.sp, color = Jin.inkFaint)
                        Spacer(Modifier.height(6.dp))
                        Text("把微信/支付宝收款码存成 zan.png 放进应用目录，这里就会显示。",
                            fontSize = 10.sp, color = Jin.inkFaint, textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 18.dp))
                    }
                }
            }
        }
    }

    if (showLicense) {
        AboutDialog("开源许可", onDismiss = { showLicense = false }) {
            Text(
                "本应用建立在这些开源项目之上，它们大多是 Apache-2.0 许可：\n\n" +
                    "· Kotlin 与 kotlinx 系列（serialization / datetime / coroutines）\n" +
                    "· Compose Multiplatform 与 AndroidX / Jetpack Compose\n" +
                    "· Ktor（网络与本地文件服务）\n" +
                    "· 各平台的电子书解析与位图解码实现\n\n" +
                    "完整的许可文本随依赖一起分发，可在工程目录的 LICENSE 与依赖声明中查阅。",
                fontSize = 12.sp, color = Jin.inkSoft, lineHeight = 22.sp
            )
        }
    }
}

/** 关于页里的弹窗：统一版式，点空白关掉 */
@Composable
private fun AboutDialog(title: String, onDismiss: () -> Unit, body: @Composable () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(color = Jin.card, shape = RoundedCornerShape(18.dp)) {
            Column(
                Modifier.fillMaxWidth().padding(22.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(title, fontFamily = FontFamily.Serif, fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold, color = Jin.ink)
                body()
                Spacer(Modifier.height(4.dp))
                Row(Modifier.fillMaxWidth()) {
                    Spacer(Modifier.weight(1f))
                    PillButton("知道了") { onDismiss() }
                }
            }
        }
    }
}

// ───────────────────────────── 主题外观（我的 · 二级页）─────────────────────────────

internal val accentChoices = listOf(
    "ember" to "朱红",
    "indigo" to "靛青",
    "pine" to "松绿",
    "gold" to "秋金"
)

internal val paperChoices = listOf(
    "paper" to "纸白",
    "moon" to "月白",
    "sepia" to "暖纸"
)

internal fun accentName(key: String): String =
    accentChoices.firstOrNull { it.first == key }?.second ?: "朱红"

@Composable
internal fun MineDockBody() {
    // 照参考项目外观页「底部导航」那几项：显示导航栏 / 悬浮底栏 / 液态玻璃 / 模糊强度 / 顶栏不透明度。
    // 默认是「一条」通栏，悬浮胶囊才按项数算宽度
    var showDock by remember { mutableStateOf(Prefs.get("navDockShow", "true").toBoolean()) }
    var swipeDock by remember { mutableStateOf(Prefs.get("navSwipe", "true").toBoolean()) }
    var floatDock by remember { mutableStateOf(Prefs.get("navDockFloat", "true").toBoolean()) }
    var glass by remember { mutableStateOf(Prefs.get("navGlass", "true").toBoolean()) }
    var blur by remember { mutableStateOf((Prefs.get("navBlur", "30").toIntOrNull() ?: 30).toFloat()) }
    var topAlpha by remember { mutableStateOf((Prefs.get("menuAlpha", "100").toIntOrNull() ?: 100).toFloat()) }
    var barAlpha by remember { mutableStateOf((Prefs.get("navBarAlpha", "100").toIntOrNull() ?: 100).toFloat()) }
    var radius by remember { mutableStateOf((Prefs.get("navRadius", "10").toIntOrNull() ?: 10).toFloat()) }
    // 导航栏标签显示方式：照参考「外观」页第一行做的四选一
    var labels by remember { mutableStateOf(Prefs.get("navLabels", "auto")) }
    var labelsOpen by remember { mutableStateOf(false) }
    val labelNames = mapOf(
        "auto" to "自动", "always" to "始终显示", "selected" to "仅选中显示", "never" to "不显示"
    )

    Column {
        // 照截图那张「外观」页排：三枚开关在上，三条滑块在下，组标题只留一个
        MdSection {
            Column {
                OptionRow("导航栏标签显示方式", labelNames[labels] ?: "自动", labelsOpen) {
                    labelsOpen = !labelsOpen
                }
                if (labelsOpen) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("auto", "always", "selected", "never").forEach { k ->
                            SkinChip(labelNames[k] ?: k, labels == k) {
                                labels = k
                                Prefs.put("navLabels", k)
                                AppLog.i("dock", "导航栏标签显示方式 = $k")
                                SettingsBus.bump()
                            }
                        }
                    }
                }
                DividerLine()
            }
            MdSwitchItem("显示导航栏", showDock, desc = "仍可滑动切换页面", icon = Icons.Outlined.Dock) { v ->
                showDock = v
                Prefs.put("navDockShow", v.toString())
                AppLog.i("dock", "显示导航栏 = $v")
                SettingsBus.bump()
            }
            MdSwitchItem("可滑动切页", swipeDock, desc = "在底栏上左右滑一下就能翻到下一页", icon = Icons.Outlined.SwapHoriz) { v ->
                swipeDock = v
                Prefs.put("navSwipe", v.toString())
                AppLog.i("dock", "可滑动切页 = $v")
                SettingsBus.bump()
            }
            MdSwitchItem("悬浮底栏", floatDock, desc = "底部导航栏使用悬浮胶囊样式", icon = Icons.Outlined.Dashboard) { v ->
                floatDock = v
                Prefs.put("navDockFloat", v.toString())
                AppLog.i("dock", "悬浮底栏 = $v")
                SettingsBus.bump()
            }
            MdSwitchItem("液态玻璃效果", glass, desc = "为悬浮底栏铺一层纸底 + 顶部高光 + 细边", icon = Icons.Outlined.BlurOn) { v ->
                glass = v
                Prefs.put("navGlass", v.toString())
                AppLog.i("dock", "液态玻璃 = $v")
                SettingsBus.bump()
            }
            MdSliderItem(
                "底栏模糊强度", blur, 0f..100f, "${blur.toInt()}", "",
                desc = "控制液态玻璃的扭曲程度", icon = Icons.Outlined.Tune
            ) {
                blur = it
                Prefs.put("navBlur", it.toInt().toString())
                SettingsBus.bump()
            }
            MdSliderItem(
                "底栏模糊半径", radius, 0f..40f, "${radius.toInt()}", "dp",
                desc = "模糊半径越大，系统运行越卡顿", icon = Icons.Outlined.BlurCircular
            ) {
                radius = it
                Prefs.put("navRadius", it.toInt().toString())
                SettingsBus.bump()
            }
            MdSliderItem(
                "顶栏不透明度", topAlpha, 45f..100f, "${topAlpha.toInt()}", "%",
                desc = "阅读页与二级页顶栏那层纸的浓淡，45% 起", icon = Icons.Outlined.Opacity
            ) {
                topAlpha = it
                Prefs.put("menuAlpha", it.toInt().toString())
                SettingsBus.bump()
            }
            MdSliderItem(
                "底栏不透明度", barAlpha, 20f..100f, "${barAlpha.toInt()}", "%",
                desc = "底栏纸色底的浓淡，越低越透", icon = Icons.Outlined.Visibility
            ) {
                barAlpha = it
                Prefs.put("navBarAlpha", it.toInt().toString())
                SettingsBus.bump()
            }
        }
    }
}

@Composable
private fun OptionRow(label: String, value: String, expanded: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 14.sp, color = Jin.ink, modifier = Modifier.weight(1f))
        Text(value, fontSize = 12.sp, color = Jin.inkFaint)
        Spacer(Modifier.width(6.dp))
        Icon(
            if (expanded) Icons.Outlined.KeyboardArrowUp else Icons.Default.KeyboardArrowRight,
            null, tint = Jin.inkFaint, modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun MineThemeBody() {
    var open by remember { mutableStateOf<String?>(null) }
    var fontPath by remember { mutableStateOf(Prefs.get("userFont", "")) }
    var fontOn by remember { mutableStateOf(loadSettings().fontFamily == "user") }

    // 三行「选项」：点开才展开选择，收起时只有当前值
    MdSection {
        Column {
            OptionRow("模式", if (Skin.dark) "黑夜" else "白天", open == "mode") {
                open = if (open == "mode") null else "mode"
            }
            if (open == "mode") {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SkinChip("白天", !Skin.dark) { Skin.switchMode(false) }
                    SkinChip("黑夜", Skin.dark) { Skin.switchMode(true) }
                }
            }
            DividerLine()
            OptionRow("主题色", accentName(Skin.accentKey), open == "accent") {
                open = if (open == "accent") null else "accent"
            }
            if (open == "accent") {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    accentChoices.forEach { (key, name) ->
                        val c = when (key) {
                            "indigo" -> Color(0xFF2F4E75)
                            "pine" -> Color(0xFF3E6B4F)
                            "gold" -> Color(0xFF9A7420)
                            else -> Color(0xFFA63F2B)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier.size(34.dp)
                                    .background(c, RoundedCornerShape(999.dp))
                                    .then(
                                        if (Skin.accentKey == key)
                                            Modifier.border(2.dp, Jin.ink.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                                        else Modifier
                                    )
                                    .clickable { Skin.chooseAccent(key) }
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(name, fontSize = 10.sp,
                                color = if (Skin.accentKey == key) Jin.ember else Jin.inkFaint)
                        }
                    }
                }
            }
            DividerLine()
            OptionRow(
                "纸色",
                paperChoices.firstOrNull { it.first == Skin.paperKey }?.second ?: "纸白",
                open == "paper"
            ) { open = if (open == "paper") null else "paper" }
            if (open == "paper") {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    paperChoices.forEach { (key, name) ->
                        val c = when (key) {
                            "moon" -> Color(0xFFF2F3F0)
                            "sepia" -> Color(0xFFEFE3CE)
                            else -> Color(0xFFF6F1E7)
                        }
                        Column(Modifier.weight(1f).clickable { Skin.choosePaper(key) },
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier.fillMaxWidth().height(38.dp)
                                    .background(c, RoundedCornerShape(10.dp))
                                    .then(
                                        if (Skin.paperKey == key)
                                            Modifier.border(2.dp, Jin.ember, RoundedCornerShape(10.dp))
                                        else Modifier.border(1.dp, Jin.hairline, RoundedCornerShape(10.dp))
                                    )
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(name, fontSize = 10.sp,
                                color = if (Skin.paperKey == key) Jin.ember else Jin.inkFaint)
                        }
                    }
                }
                Text("黑夜模式下纸色只影响白天那套，夜里一律用夜纸。",
                    fontSize = 10.sp, color = Jin.inkFaint,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp))
            }
        }
    }

    Spacer(Modifier.height(12.dp))

    // 阅读背景 + 状态栏：正文底下那张纸/那张图都在这里管，进阅读页立刻生效
    var st by remember { mutableStateOf(loadSettings()) }
    var fullBar by remember { mutableStateOf(hideStatusEffective()) }
    MdCard {
        Column {
            Text("阅读纸样", fontSize = 13.sp, color = Jin.ink)
            Spacer(Modifier.height(2.dp))
            Text(
                "五套纸样，日夜各一副；纸底与正文墨色一起定下来",
                fontSize = 10.sp, color = Jin.inkFaint
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Papers.all.forEach { pp ->
                val sel = Papers.id == pp.id
                Column(
                    Modifier.weight(1f).clickable(
                        interactionSource = remember { MutableInteractionSource() }, indication = null
                    ) {
                        Papers.choose(pp.id)
                    },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Column(
                        Modifier.fillMaxWidth().height(48.dp)
                            .background(Color(pp.dayBg), RoundedCornerShape(10.dp))
                            .then(
                                if (sel) Modifier.border(2.dp, Jin.ember, RoundedCornerShape(10.dp))
                                else Modifier.border(1.dp, Jin.hairline, RoundedCornerShape(10.dp))
                            )
                    ) {
                        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                            Text("文", fontSize = 10.sp, color = Color(pp.dayInk))
                        }
                        Box(
                            Modifier.fillMaxWidth().weight(1f)
                                .background(Color(pp.nightBg), RoundedCornerShape(bottomStart = 9.dp, bottomEnd = 9.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("文", fontSize = 10.sp, color = Color(pp.nightInk))
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(pp.name, fontSize = 10.sp, color = if (sel) Jin.ember else Jin.inkFaint)
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        val curBg = when (st.theme) {
            "green" -> st.bgGreen
            "sepia" -> st.bgSepia
            "night" -> st.bgNight
            else -> st.bgDay
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("这一套的背景图", fontSize = 12.sp, color = Jin.ink)
                Text(
                    if (curBg.isBlank()) "还没传，用的是纯纸色" else "已传一张，按屏幕比例居中裁切",
                    fontSize = 10.sp, color = Jin.inkFaint
                )
            }
            PillButton(if (curBg.isBlank()) "上传" else "换一张", filled = false) {
                pickThemeImage(st.theme) { p ->
                    if (p != null) {
                        val s = when (st.theme) {
                            "green" -> st.copy(bgGreen = p)
                            "sepia" -> st.copy(bgSepia = p)
                            "night" -> st.copy(bgNight = p)
                            else -> st.copy(bgDay = p)
                        }
                        st = s
                        saveSettings(s)
                        AppLog.i("theme", "背景图（${st.theme}）= $p")
                    }
                }
            }
            if (curBg.isNotBlank()) {
                OutlinePill("清除") {
                    val s = when (st.theme) {
                        "green" -> st.copy(bgGreen = "")
                        "sepia" -> st.copy(bgSepia = "")
                        "night" -> st.copy(bgNight = "")
                        else -> st.copy(bgDay = "")
                    }
                    st = s
                    saveSettings(s)
                    AppLog.i("theme", "清除背景图（${st.theme}）")
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("透明度", fontSize = 12.sp, color = Jin.ink, modifier = Modifier.width(52.dp))
            Slider(
                value = st.bgDim,
                onValueChange = { v ->
                    val s = st.copy(bgDim = v)
                    st = s
                    saveSettings(s)
                },
                valueRange = 0f..0.9f, modifier = Modifier.weight(1f)
            )
            Text(
                "${(st.bgDim * 100).toInt()}%",
                fontSize = 10.sp, color = Jin.inkFaint, modifier = Modifier.width(34.dp)
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("去色", fontSize = 12.sp, color = Jin.ink, modifier = Modifier.width(52.dp))
            Slider(
                value = st.bgGray,
                onValueChange = { v ->
                    val s = st.copy(bgGray = v)
                    st = s
                    saveSettings(s)
                },
                valueRange = 0f..1f, modifier = Modifier.weight(1f)
            )
            Text(
                "${(st.bgGray * 100).toInt()}%",
                fontSize = 10.sp, color = Jin.inkFaint, modifier = Modifier.width(34.dp)
            )
        }
        Text(
            "透明度是盖在图上的纸色蒙版，越浓字越清楚；去色把彩图压成灰调。",
            fontSize = 10.sp, color = Jin.inkFaint
        )

        Spacer(Modifier.height(12.dp))
        DividerLine()
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("深色状态栏", fontSize = 12.sp, color = Jin.ink)
                Text(
                    "开着时阅读页把纸画到状态栏后面，时间电量跟着纸色变；关掉就留一条系统栏",
                    fontSize = 10.sp, color = Jin.inkFaint
                )
            }
            Switch(
                checked = fullBar,
                onCheckedChange = { v ->
                    fullBar = v
                    setReaderHideStatus(v)
                    AppLog.i("theme", "深色状态栏 = $v")
                },
                modifier = Modifier.scale(0.8f), colors = appSwitchColors()
            )
        }
    }

    Spacer(Modifier.height(12.dp))

    // 正文字体：可以用自己导进来的 ttf/otf
    // 正文字体：可以用自己导进来的 ttf/otf
    MdCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("自定义字体", fontSize = 13.sp, color = Jin.ink)
                Text(
                    when {
                        fontPath.isBlank() -> "还没有导入字体文件（ttf / otf）"
                        fontOn -> "正在用导入的字体，正文按它排"
                        else -> "已导入，但当前用的是内置字体"
                    },
                    fontSize = 10.sp, color = Jin.inkFaint
                )
            }
            Switch(checked = fontOn && fontPath.isNotBlank(), onCheckedChange = { v ->
                if (fontPath.isBlank()) return@Switch
                fontOn = v
                val s = loadSettings().copy(fontFamily = if (v) "user" else "serif")
                saveSettings(s)
                AppLog.i("font", "自定义字体开关 = $v")
            }, modifier = Modifier.scale(0.8f), colors = appSwitchColors())
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton(if (fontPath.isBlank()) "导入字体" else "换一个", filled = false) {
                importUserFont { ok ->
                    if (!ok) {
                        AppLog.i("font", "选字体取消/失败")
                    } else {
                        fontPath = Prefs.get("userFont", "")
                        val s = loadSettings().copy(fontFamily = "user")
                        saveSettings(s)
                        fontOn = true
                    }
                }
            }
            if (fontPath.isNotBlank()) {
                OutlinePill("清除") {
                    Prefs.put("userFont", "")
                    Prefs.put("userFontName", "")
                    fontPath = ""
                    fontOn = false
                    saveSettings(loadSettings().copy(fontFamily = "serif"))
                    AppLog.i("font", "清除自定义字体")
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("字体文件只存在手机本机，换机会一起丢；显示效果跟着「字重」「字距」走。",
            fontSize = 10.sp, color = Jin.inkFaint)
    }

    Spacer(Modifier.height(12.dp))

    // 3D 书架的背景图：默认一张奶油墙，也能自己传一张
    MdCard {
        var bgPath by remember { mutableStateOf(Prefs.get("deskBg", "")) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("3D 书架背景", fontSize = 13.sp, color = Jin.ink)
                Text(
                    if (bgPath.isBlank()) "现在用默认那张（奶油色墙面 + 隔板）"
                    else "现在用你自己传的那张",
                    fontSize = 10.sp, color = Jin.inkFaint
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton(if (bgPath.isBlank()) "上传背景图" else "换一张", filled = false) {
                pickThemeImage("desk") { p ->
                    if (p == null) {
                        AppLog.i("desk", "选 3D 书架背景取消/失败")
                    } else {
                        bgPath = p
                        Prefs.put("deskBg", p)
                        DeskBg.version += 1
                        AppLog.i("desk", "3D 书架背景 = $p")
                    }
                }
            }
            if (bgPath.isNotBlank()) {
                OutlinePill("恢复默认") {
                    Prefs.put("deskBg", "")
                    bgPath = ""
                    DeskBg.version += 1
                    AppLog.i("desk", "3D 书架背景恢复默认")
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("图会按屏幕比例居中裁切，并压一层很淡的暖色，保证书脊看得清；换图立刻生效，回书架就能看到。",
            fontSize = 10.sp, color = Jin.inkFaint)
    }

    Spacer(Modifier.height(12.dp))

    // 书架右上角那件吊着的小东西：就是原来的「更多」，点它才出菜单。只有内置这几样能挑，不接受自己传
    MdCard {
        val list = listOf(
            "parrot" to "金刚鹦鹉",
            "budgie" to "虎皮鹦鹉",
            "cockatiel" to "玄凤鹦鹉",
            "lovebird" to "桃脸牡丹",
            "white" to "白文鸟",
            "canary" to "金丝雀",
            "hamster" to "三线仓鼠",
            "goldham" to "金丝熊",
            "glider" to "蜜袋鼯",
            "chinchilla" to "龙猫",
            "plant" to "绿植秋千"
        )
        val cur0 = Prefs.get("deskEntry", "parrot")
        var entry by remember { mutableStateOf(if (list.any { it.first == cur0 }) cur0 else "parrot") }
        Text("书架右上角摆件", fontSize = 13.sp, color = Jin.ink)
        Text(
            "现在挂的是：" + (list.firstOrNull { it.first == entry }?.second ?: "金刚鹦鹉") + "（十种家养小动物 + 一张绿植，全部内置）",
            fontSize = 10.sp, color = Jin.inkFaint
        )
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            list.forEach { kv ->
                PillButton(kv.second, filled = entry == kv.first) {
                    entry = kv.first
                    Prefs.put("deskEntry", kv.first)
                    AppLog.i("desk", "右上角摆件 = " + kv.first)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "每样都是一张透明贴图，进书架时在手机上现场烘成三十帧，绕顶部绳结轻摆着循环播放；" +
                "点它整面书架糊掉，两行字浮出来。只内置、不支持自己上传。",
            fontSize = 10.sp, color = Jin.inkFaint
        )
    }

    Spacer(Modifier.height(12.dp))

    // 全局系统栏：开了以后所有页面都不显示，优先级高于阅读页里那两个开关
    MdCard {
        Text("全局系统栏", fontSize = 13.sp, color = Jin.inkSoft)
        Spacer(Modifier.height(6.dp))
        Text("这里打开对所有页面生效，优先级高于阅读页「屏幕与亮度」里的同名开关。", fontSize = 10.sp, color = Jin.inkFaint)
        Spacer(Modifier.height(8.dp))
        var gS by remember { mutableStateOf(Prefs.get("gHideStatus", "false").toBoolean()) }
        var gN by remember { mutableStateOf(Prefs.get("gHideNav", "false").toBoolean()) }
        val themeNow = if (Skin.dark) "night" else "day"
        SettingSwitch("全局隐藏状态栏", "首页、我的、所有二级页都不显示状态栏", gS, themeNow, Jin.paper) { v ->
            gS = v
            setHideStatus(v)
            AppLog.i("edge", "全局隐藏状态栏 = $v")
        }
        SettingSwitch("全局隐藏导航栏", "所有页面都不显示底部三键/手势条", gN, themeNow, Jin.paper) { v ->
            gN = v
            setHideNav(v)
            AppLog.i("edge", "全局隐藏导航栏 = $v")
        }
    }

    Spacer(Modifier.height(12.dp))

    // 一张小预览卡，改完立刻能看出对不对
    MdCard {
        Text("预览", fontSize = 12.sp, color = Jin.inkFaint)
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier.fillMaxWidth().height(150.dp)
                .background(Jin.paper, RoundedCornerShape(12.dp))
                .border(1.dp, Jin.hairline, RoundedCornerShape(12.dp))
                .padding(16.dp)
        ) {
            Column {
                Text("第一章 · 起手", fontFamily = FontFamily.Serif, fontSize = 13.sp,
                    color = Jin.ink.copy(alpha = 0.6f))
                Spacer(Modifier.height(8.dp))
                Text("夜里翻书，纸是暖的，字是沉的火。", fontFamily = FontFamily.Serif, fontSize = 14.sp,
                    color = Jin.ink, lineHeight = 24.sp)
                Spacer(Modifier.height(8.dp))
                Text("这是正文的样子，行距、纸色、主题色都跟着上面走。",
                    fontSize = 11.sp, color = Jin.inkSoft)
                Spacer(Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("第 1/8 页", fontSize = 10.sp, color = Jin.inkFaint, modifier = Modifier.weight(1f))
                    Text("翻一页", fontSize = 11.sp, color = Jin.white,
                        modifier = Modifier.background(Jin.ember, RoundedCornerShape(999.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp))
                }
            }
        }
    }
}

@Composable
private fun SkinChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.background(if (selected) Jin.ember else Jin.card, RoundedCornerShape(999.dp))
            .then(if (selected) Modifier else Modifier.border(1.dp, Jin.hairline, RoundedCornerShape(999.dp)))
            .clickable { onClick() }
            .padding(horizontal = 18.dp, vertical = 9.dp)
    ) {
        Text(label, fontSize = 12.sp, color = if (selected) Jin.white else Jin.inkSoft)
    }
}

@Composable
private fun MineCacheBody() {
    // tick 一动就重新读一遍：（目录占用要真去走一遍文件，别逐帧算，点一下读一次）
    var tick by remember { mutableIntStateOf(0) }
    val sizes = remember(tick) {
        val books = fsSizeOf("books")
        val chapCache = fsSizeOf("cache")
        val thumbs = fsSizeOf("coverthumbs")
        val bgs = fsSizeOf("backgrounds")
        val fonts = fsSizeOf("fonts")
        val rows = listOf(
            Triple("书籍文件", books, "正文与目录索引，本机自己的那几本"),
            Triple("章节缓存", chapCache, "从电脑服务拉下来的章节，删了会重新拉"),
            Triple("封面缩略图", thumbs, "书架封面那批 512px 小图"),
            Triple("主题背景图", bgs, "自己挑过的白天 / 夜间背景"),
            Triple("自定义字体", fonts, "导入的 ttf / otf")
        )
        rows to (books + chapCache + thumbs + bgs + fonts)
    }
    var prefetch by remember { mutableStateOf(Prefs.get("prefetch", "5").toIntOrNull() ?: 5) }

    // ── 一、真实占用（走文件系统，不是只看内存）
    MdSection(title = "占用") {
        sizes.first.forEach { (name, bytes, desc) ->
            MdItem(title = name, desc = desc, value = fmtSize(bytes), chevron = false)
        }
        MdItem(title = "合计", value = fmtSize(sizes.second), chevron = false)
    }
    Spacer(Modifier.height(12.dp))

    // ── 二、内存缓存（关掉 App 就归零的那一批）
    MdSection(title = "内存缓存") {
        MdItem(title = "页位图", desc = "翻过的页渲染好的整页图，翻页时直接贴", value = "${PageBitmaps.count()} 张", chevron = false)
        MdItem(title = "章节 · 正文", desc = "最近几章的排版与正文，来回翻章不用重读", value = "${Library.chapterCacheCount()} 章 / ${Library.textCacheCount()} 份", chevron = false)
        MdItem(title = "封面", value = "${Covers.map.size} 本", chevron = false)
        MdItem(title = "运行日志", value = "${AppLog.lines().size} 条", chevron = false)
    }
    Spacer(Modifier.height(12.dp))
    Text(
        "清掉只是下次打开要重读、重排，书、进度、书签都不会动。",
        fontSize = 12.sp, color = Jin.inkSoft, modifier = Modifier.padding(start = 16.dp, bottom = 8.dp)
    )

    // ── 三、清理
    MdSection(title = "清理") {
        // 这几行点一下就直接清，不是跳二级页，所以都不带右箭头
        MdItem(title = "清页位图缓存", desc = "翻页会重新渲染", value = "${PageBitmaps.count()} 张", chevron = false) {
            PageBitmaps.clear(); PageImages.clear(); tick++
        }
        MdItem(title = "清章节 · 正文缓存", desc = "下次打开重读文件", value = "${Library.chapterCacheCount()} 章", chevron = false) {
            Library.clearMemoryCache(); tick++
        }
        MdItem(title = "清封面缓存", desc = "回书架重新解码", value = "${Covers.map.size} 本", chevron = false) {
            Covers.clearAll(); tick++
        }
        MdItem(title = "清空运行日志", desc = "诊断记录会一起没", value = "${AppLog.lines().size} 条", chevron = false) {
            AppLog.clear(); tick++
        }
        MdItem(title = "全部清理", desc = "上面四项一起清，书籍文件不动", value = "清 ${PageBitmaps.count() + Covers.map.size + AppLog.lines().size} 项", chevron = false) {
            PageBitmaps.clear(); PageImages.clear(); Library.clearMemoryCache(); Covers.clearAll(); AppLog.clear()
            AppLog.i("cache", "全部缓存已清理")
            tick++
        }
    }
    Spacer(Modifier.height(12.dp))

    // ── 四、预加载：和阅读界面里那个「预加载章节」是同一个键
    MdSection(title = "预加载") {
        MdStepperItem(
            title = "向后预加载",
            valueText = "$prefetch", unit = " 章",
            desc = "读完当前章自动把后面几章备好，断网也能连着翻",
            onMinus = {
                if (prefetch > 1) {
                    prefetch -= 1; Prefs.put("prefetch", prefetch.toString())
                    AppLog.i("cache", "预加载章节 → $prefetch")
                }
            },
            onPlus = {
                if (prefetch < 20) {
                    prefetch += 1; Prefs.put("prefetch", prefetch.toString())
                    AppLog.i("cache", "预加载章节 → $prefetch")
                }
            }
        )
        MdItem(
            title = "章节缓存占用",
            desc = "预加载与翻过的章节都存在这一块里",
            value = fmtSize(sizes.first[1].second), chevron = false
        )
    }
}

@Composable
private fun MineBackupBody() {
    var msg by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val stamp = remember { backupStamp() }
    MdSection(title = "备份里有什么") {
        MdItem(
            title = "书库清单 · 分组 · 书签",
            desc = "阅读进度与阅读设置；正文不重复打包，恢复时按书 id 找回",
            chevron = false
        )
        if (msg.isNotEmpty()) MdItem(title = msg, chevron = false)
    }
    Spacer(Modifier.height(12.dp))
    MdSection(title = "操作") {
        MdItem(
            title = "导出备份",
            value = if (busy) "写入中…" else "json",
            onClick = {
                if (!busy) {
                    busy = true
                    msg = "请选择保存位置…"
                    val text = Backup.dump()
                    saveTextFile("悦听备份-$stamp.json", text) { ok ->
                        busy = false
                        msg = if (ok) "备份已保存（${text.length / 1024} KB）" else "没有保存：已取消或写入失败"
                    }
                }
            }
        )
        MdItem(title = "恢复备份", desc = "从 json 读回，只补不覆盖", onClick = {
            msg = "请选择要恢复的备份文件…"
            pickTextFile { f ->
                msg = if (f == null) "没有选中文件" else Backup.restore(f.text)
            }
        })
    }
}

/** 备份文件名的日期戳：2026-12-27-1813 */
private fun backupStamp(): String {
    val now = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
    fun two(n: Int) = if (n < 10) "0$n" else "$n"
    return "${now.year}-${two(now.month.ordinal + 1)}-${two(now.day)}-${two(now.hour)}${two(now.minute)}"
}

@Composable
private fun MineLogBody() {
    var ver by remember { mutableStateOf(0) }
    var showAll by remember { mutableStateOf(false) }
    var openIdx by remember { mutableStateOf(-1) }
    var tip by remember { mutableStateOf("") }
    val clip = androidx.compose.ui.platform.LocalClipboardManager.current
    val lines = remember(ver) { AppLog.lines() }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("${lines.size} 条", fontSize = 12.sp, color = Jin.inkFaint, modifier = Modifier.weight(1f))
        Text(
            if (showAll) "收起" else "全部展开",
            fontSize = 12.sp, color = Jin.inkSoft,
            modifier = Modifier.clickable { showAll = !showAll; openIdx = -1 }.padding(6.dp)
        )
        Text("复制", fontSize = 12.sp, color = Jin.inkSoft,
            modifier = Modifier.clickable {
                val txt = AppLog.dump()
                clip.setText(androidx.compose.ui.text.AnnotatedString(txt))
                tip = "已复制 ${txt.lineSequence().count()} 行"
            }.padding(6.dp))
        Text("清空", fontSize = 12.sp, color = Jin.inkSoft,
            modifier = Modifier.clickable { AppLog.clear(); ver++; tip = "" }.padding(6.dp))
    }
    if (tip.isNotEmpty()) {
        Spacer(Modifier.height(6.dp))
        Text(tip, fontSize = 11.sp, color = Jin.ember)
    }
    Spacer(Modifier.height(10.dp))
    Text(
        "默认每条只显示一行，点一条展开那一条；要一次看全用「全部展开」。",
        fontSize = 10.sp, color = Jin.inkFaint
    )
    Spacer(Modifier.height(8.dp))
    MdCard {
        Column {
            if (lines.isEmpty()) Text("还没有日志", fontSize = 12.sp, color = Jin.inkFaint)
            lines.reversed().take(300).forEachIndexed { i, l ->
                val one = l.lineSequence().first()
                val more = l.contains('\n')
                val open = showAll || openIdx == i
                Column(
                    Modifier.fillMaxWidth()
                        .clickable(enabled = more && !showAll) { openIdx = if (openIdx == i) -1 else i }
                        .padding(vertical = 2.dp)
                ) {
                    Text(
                        if (open) l else one,
                        fontSize = 10.5.sp, lineHeight = 16.sp, color = Jin.inkSoft,
                        fontFamily = FontFamily.Monospace,
                        maxLines = if (open) Int.MAX_VALUE else 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun StatCell(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(value, fontFamily = FontFamily.Serif, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = Jin.ember)
        Spacer(Modifier.height(4.dp))
        Text(label, fontSize = 11.sp, color = Jin.inkFaint)
    }
}

private fun fmtDuration(sec: Long): String {
    val h = sec / 3600.0
    return when {
        sec < 60L -> "${sec} 秒"
        h >= 1 -> "${(h * 10).toInt() / 10.0} 小时"
        else -> "${sec / 60} 分"
    }
}

private fun weekLabel(d: kotlinx.datetime.DayOfWeek): String = when (d) {
    kotlinx.datetime.DayOfWeek.MONDAY -> "一"
    kotlinx.datetime.DayOfWeek.TUESDAY -> "二"
    kotlinx.datetime.DayOfWeek.WEDNESDAY -> "三"
    kotlinx.datetime.DayOfWeek.THURSDAY -> "四"
    kotlinx.datetime.DayOfWeek.FRIDAY -> "五"
    kotlinx.datetime.DayOfWeek.SATURDAY -> "六"
    else -> "日"
}

// ───────────────────────────── 对话框 ─────────────────────────────

@Composable
fun AboutDialog(onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose) {
        Surface(color = Jin.card, shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.padding(24.dp)) {
                Text("悦听", fontFamily = FontFamily.Serif, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = Jin.ink)
                Spacer(Modifier.height(8.dp))
                Text(
                    "版本 2.1.0 · 悦听\n" +
                    "本地阅读工具。书是只读的，改字请在原文件上改，改完重新导入即可。\n" +
                        "分卷：在书的目录放 分卷.json，写 {\"volumes\":[{\"name\":\"卷一\",\"from\":1,\"to\":10}]}。",
                    fontSize = 12.sp, color = Jin.inkSoft, lineHeight = 20.sp
                )
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    PillButton("知道了") { onClose() }
                }
            }
        }
    }
}


fun cleanTitle(s: String): String = s.trim().removeSurrounding("（", "）").removeSurrounding("(", ")")




@Composable
fun ImgBookScreen(
    id: String,
    startIndex: Int,
    onBack: () -> Unit
) {
    val book = remember(id) { Library.book(id) }
    val total = (book?.chapterCount ?: 0).coerceAtLeast(1)
    var index by remember(id) {
        mutableStateOf(Library.imgPageSaved(id).takeIf { it in 0 until total }
            ?: startIndex.coerceIn(0, total - 1))
    }
    val isPdf = Library.imgKind(id) == "pdf"
    val pages = remember(id) { Library.imgPages(id) }
    var bmp by remember(id) { mutableStateOf<ImageBitmap?>(null) }
    var loading by remember(id) { mutableStateOf(true) }
    var scale by remember(id) { mutableFloatStateOf(1f) }
    var panX by remember(id) { mutableFloatStateOf(0f) }
    var panY by remember(id) { mutableFloatStateOf(0f) }
    var contrast by remember(id) { mutableFloatStateOf(0f) }
    var chrome by remember(id) { mutableStateOf(true) }
    val scope = rememberCoroutineScope()
    var boxW by remember(id) { mutableFloatStateOf(1080f) }

    // 色彩矩阵：对比度 c=1+k，灰度中轴不移位；k 取 -0.45…1.0
    val filter = remember(contrast) {
        val c = 1f + contrast
        val t = (1f - c) * 128f
        androidx.compose.ui.graphics.ColorFilter.colorMatrix(
            androidx.compose.ui.graphics.ColorMatrix(
                floatArrayOf(
                    c, 0f, 0f, 0f, t,
                    0f, c, 0f, 0f, t,
                    0f, 0f, c, 0f, t,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }

    LaunchedEffect(id, index, boxW) {
        loading = true
        bmp = null
        val targetW = (boxW * 1.4f).toInt().coerceIn(720, 2200)
        bmp = withContext(Dispatchers.Default) {
            if (isPdf) {
                PdfPainter.renderPage(Library.pdfRel(id), index, targetW)
            } else {
                val rel = pages.getOrNull(index) ?: return@withContext null
                fsReadBytes(rel)?.let { decodeImageBytes(it) }
            }
        }
        loading = false
        Library.saveImgPage(id, index)
        AppLog.i("img", "第 ${index + 1}/${total} 页 渲染 ${if (bmp != null) "成功" else "失败"}")
    }

    fun turn(d: Int) {
        val t = (index + d).coerceIn(0, total - 1)
        if (t == index) return
        index = t
        scale = 1f; panX = 0f; panY = 0f
    }

    Box(Modifier.fillMaxSize().background(Color(0xFF161514))) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            boxW = constraints.maxWidth.toFloat()
            Box(
                Modifier.fillMaxSize()
                    .pointerInput(id, scale) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            if (scale > 1.02f || zoom > 1f) {
                                scale = (scale * zoom).coerceIn(1f, 4f)
                                panX += pan.x
                                panY += pan.y
                            } else {
                                // 没放大时左右滑就当翻页
                                panX += pan.x
                            }
                        }
                    }
                    .pointerInput(id) {
                        detectTapGestures(
                            onTap = { p ->
                                if (chrome && p.y > size.height * 0.86f) { } else chrome = !chrome
                            },
                            onDoubleTap = { p ->
                                if (scale > 1.05f) { scale = 1f; panX = 0f; panY = 0f }
                                else {
                                    scale = 2.2f
                                    panX = (size.width / 2f - p.x) * 1.2f
                                    panY = (size.height / 2f - p.y) * 1.2f
                                }
                            }
                        )
                    }
                    .pointerInput(id, index, scale) {
                        // 未放大时横向拖动过屏宽 1/4 松手就翻页
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            if (scale > 1.02f) return@awaitEachGesture
                            var dx = 0f
                            while (true) {
                                val ev = awaitPointerEvent()
                                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                dx = ch.position.x - down.position.x
                                if (!ch.pressed) break
                            }
                            val w = size.width
                            if (dx < -w * 0.18f) turn(1) else if (dx > w * 0.18f) turn(-1)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                val cur = bmp
                when {
                    cur != null -> Image(
                        bitmap = cur,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize()
                            .graphicsLayer {
                                scaleX = scale; scaleY = scale
                                translationX = panX
                                translationY = panY
                            },
                        contentScale = ContentScale.Fit,
                        colorFilter = filter
                    )
                    loading -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = Color(0xFFE8DFCB))
                        Spacer(Modifier.height(10.dp))
                        Text("正在渲染第 ${index + 1} 页…", fontSize = 12.sp, color = Color(0xFFBFB6A4))
                    }
                    else -> Text("这一页渲染失败（可能超出 PdfRenderer 能力）", fontSize = 12.sp,
                        color = Color(0xFFBFB6A4))
                }
            }
        }

        if (chrome) {
            Row(
                Modifier.fillMaxWidth().align(Alignment.TopCenter)
                    .background(Brush.verticalGradient(listOf(Color(0xB3000000), Color(0x00000000)))
                        .let { it })
                    .padding(top = if (isDesktop) 26.dp else 10.dp, start = 10.dp, end = 14.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(38.dp).clickable { onBack() }, contentAlignment = Alignment.Center) {
                    Text("‹", fontSize = 26.sp, color = Color(0xFFEDE6D6))
                }
                Spacer(Modifier.width(4.dp))
                Column(Modifier.weight(1f)) {
                    Text(cleanTitle(book?.title ?: ""), fontSize = 14.sp, color = Color(0xFFEDE6D6),
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${index + 1} / $total 页 · 双指放大，双击缩放，左右滑翻页", fontSize = 10.sp,
                        color = Color(0xFFA79E8C))
                }
            }

            Column(Modifier.fillMaxWidth().align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color(0x00000000), Color(0xB3000000)))
                    .let { it })
                .padding(horizontal = 16.dp, vertical = 12.dp).padding(bottom = if (isDesktop) 6.dp else 12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("对比度", fontSize = 11.sp, color = Color(0xFFA79E8C), modifier = Modifier.width(48.dp))
                    Slider(
                        value = contrast,
                        onValueChange = { contrast = it },
                        valueRange = -0.45f..1f,
                        modifier = Modifier.weight(1f)
                    )
                    Text("${(contrast * 100).toInt()}", fontSize = 11.sp, color = Color(0xFFA79E8C),
                        modifier = Modifier.width(34.dp))
                }
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ImgBtn("上一页", index > 0) { turn(-1) }
                    ImgBtn("下一页", index < total - 1) { turn(1) }
                    Spacer(Modifier.weight(1f))
                    ImgBtn("适应宽度", scale != 1f) { scale = 1f; panX = 0f; panY = 0f }
                }
            }
        }
    }
}

@Composable
private fun ImgBtn(text: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .background(Color(0x2EFFFFFF), RoundedCornerShape(999.dp))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                if (enabled) onClick()
            }
            .padding(horizontal = 16.dp, vertical = 9.dp)
    ) {
        Text(text, fontSize = 12.sp, color = if (enabled) Color(0xFFEDE6D6) else Color(0x66EDE6D6))
    }
}

/**
 * 授权文件夹扫出来的书，用九宫格弹窗列给用户勾选：默认全不选，
 * 可全选未导入、单选、按书名搜索、按名称/格式/时间排序；点弹层空白处直接关闭，不导入。
 */
@Composable
private fun ScanSheet(
    folder: String, items: List<ScanItem>, imported: Set<String>,
    selected: Set<String>, busy: Boolean, msg: String,
    onDismiss: () -> Unit, onToggle: (String) -> Unit, onSelectAll: (Boolean) -> Unit,
    onImport: () -> Unit, onPickFolder: () -> Unit, onRescan: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var sort by remember { mutableStateOf("name") } // name / format / time

    val filtered = remember(items, query, sort) {
        val q = query.trim().lowercase()
        val base = if (q.isEmpty()) items else items.filter { it.name.lowercase().contains(q) }
        when (sort) {
            "format" -> base.sortedWith(
                compareBy(
                    { it.name.substringAfterLast('.', "").lowercase() },
                    { localizedCompare(it.name, it.name) }
                )
            )
            "time" -> base.sortedByDescending { it.lastMod }
            else -> base.sortedWith(compareBy { localizedCompare(it.name, it.name) })
        }
    }
    val pending = items.count { it.uri !in imported }
    val allOn = pending > 0 && selected.size == pending

    // 遮罩吃掉落在这里的点击：点空白处关闭且不导入；卡片内部拦截，不穿透
    Box(
        Modifier.fillMaxSize().background(Color(0x99171310))
            .pointerInput(Unit) { detectTapGestures { onDismiss() } }
    ) {
        Surface(
            Modifier.fillMaxSize()
                .padding(top = 56.dp, bottom = 18.dp, start = 16.dp, end = 16.dp),
            color = Jin.paper,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, Jin.hairline),
            shadowElevation = 6.dp
        ) {
            Column(Modifier.fillMaxSize()) {
                // 顶部：标题 + 换文件夹
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("选择要导入的书", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Jin.ink)
                        if (folder.isNotBlank()) Text(folder, fontSize = 10.sp, color = Jin.inkFaint, maxLines = 1)
                    }
                    Box(
                        Modifier.clip(RoundedCornerShape(999.dp))
                            .border(1.dp, Jin.hairline, RoundedCornerShape(999.dp))
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onPickFolder() }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) { Text("换文件夹", fontSize = 11.sp, color = Jin.ember) }
                }

                // 搜索框
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Search, contentDescription = null, tint = Jin.inkFaint, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, color = Jin.ink),
                        modifier = Modifier.weight(1f),
                        decorationBox = { inner ->
                            if (query.isEmpty()) Text("搜索书名", fontSize = 13.sp, color = Jin.inkFaint)
                            inner()
                        }
                    )
                }

                // 排序切换：名称（默认，A–Z / 拼音序）、格式、时间
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("name" to "名称", "format" to "格式", "time" to "时间").forEach { (key, label) ->
                        val on = sort == key
                        Box(
                            Modifier.clip(RoundedCornerShape(999.dp))
                                .background(if (on) Jin.ember else Jin.card, RoundedCornerShape(999.dp))
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { sort = key }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(label, fontSize = 11.sp, color = if (on) Jin.white else Jin.inkSoft)
                        }
                    }
                }

                if (msg.isNotBlank()) {
                    Text(
                        msg, fontSize = 11.sp, color = Jin.inkSoft,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp)
                    )
                }

                if (filtered.isEmpty()) {
                    Column(
                        Modifier.weight(1f).fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(if (items.isEmpty()) "还没有扫到书" else "没有匹配的书", fontFamily = FontFamily.Serif, fontSize = 15.sp, color = Jin.inkSoft)
                        Spacer(Modifier.height(18.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ScanBtn("选文件夹", primary = true) { onPickFolder() }
                            ScanBtn("重新扫一遍", primary = false) { onRescan() }
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filtered, key = { it.uri }) { item ->
                            ScanCell(
                                item = item,
                                selected = item.uri in selected,
                                have = item.uri in imported,
                                onClick = { if (item.uri !in imported) onToggle(item.uri) }
                            )
                        }
                    }
                }

                // 底部：全选未导入 + 导入所选
                Box(Modifier.fillMaxWidth().height(1.dp).background(Jin.hairline))
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            onSelectAll(!allOn)
                        },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(18.dp)
                                .background(if (allOn) Jin.ember else Color.Transparent, RoundedCornerShape(4.dp))
                                .border(1.dp, if (allOn) Jin.ember else Jin.hairline, RoundedCornerShape(4.dp)),
                            contentAlignment = Alignment.Center
                        ) { if (allOn) Text("✓", fontSize = 11.sp, color = Jin.white) }
                        Spacer(Modifier.width(6.dp))
                        Text("全选未导入", fontSize = 12.sp, color = Jin.ink)
                    }
                    Spacer(Modifier.weight(1f))
                    Box(
                        Modifier
                            .background(if (busy || selected.isEmpty()) Jin.paperDeep else Jin.ember, RoundedCornerShape(999.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() }, indication = null
                            ) { if (!busy && selected.isNotEmpty()) onImport() }
                            .padding(horizontal = 18.dp, vertical = 10.dp)
                    ) {
                        Text(
                            if (busy) "导入中…" else "导入所选 ${selected.size} 本",
                            fontSize = 12.sp, color = if (busy || selected.isEmpty()) Jin.inkFaint else Jin.white
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScanCell(item: ScanItem, selected: Boolean, have: Boolean, onClick: () -> Unit) {
    val title = item.name.substringBeforeLast('.', "")
    LaunchedEffect(item.uri) { ScanCovers.ensure(item) }
    val bmp = ScanCovers.map[item.uri]
    Column(
        Modifier.fillMaxWidth().clickable(
            interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick
        )
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(0.72f)
                .background(Jin.card, RoundedCornerShape(0.dp))
                .border(1.dp, if (selected) Jin.ember else Jin.hairline, RoundedCornerShape(0.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(0.dp))
                )
            } else {
                BookCover(title, Modifier.fillMaxSize(), fs = 11.sp)
            }
            // 勾选角标：右上角
            Box(
                Modifier.align(Alignment.TopEnd).padding(6.dp).size(18.dp)
                    .background(if (selected) Jin.ember else Color.Transparent, RoundedCornerShape(5.dp))
                    .border(1.dp, if (selected) Jin.ember else Jin.hairline, RoundedCornerShape(5.dp)),
                contentAlignment = Alignment.Center
            ) { if (selected) Text("✓", fontSize = 11.sp, color = Jin.white) }
            if (have) {
                Text(
                    "已导入", fontSize = 9.sp, color = Color(0xFF4F7F5B),
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            title, fontSize = 12.sp, lineHeight = 15.sp, color = if (have) Jin.inkSoft else Jin.ink,
            maxLines = 2, overflow = TextOverflow.Ellipsis
        )
        Text(
            if (item.size > 0) fmtSize(item.size) else "大小未知",
            fontSize = 10.sp, color = Jin.inkFaint, maxLines = 1, overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ScanBtn(text: String, primary: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .background(if (primary) Jin.ember else Jin.card, RoundedCornerShape(999.dp))
            .border(1.dp, if (primary) Jin.ember else Jin.hairline, RoundedCornerShape(999.dp))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onClick() }
            .padding(horizontal = 16.dp, vertical = 9.dp)
    ) {
        Text(text, fontSize = 12.sp, color = if (primary) Jin.white else Jin.ink)
    }
}

private fun fmtSize(bytes: Long): String = when {
    bytes >= 1024L * 1024 -> {
        val mb = (bytes / (1024f * 1024f) * 10f).roundToInt() / 10f
        "$mb MB"
    }
    bytes >= 1024L -> "${bytes / 1024} KB"
    else -> "$bytes B"
}




