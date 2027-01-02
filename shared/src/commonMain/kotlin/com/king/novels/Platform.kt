package com.king.novels

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.ktor.client.engine.HttpClientEngine

expect fun platformHttpEngine(): HttpClientEngine

/** 从相册挑一张图，kind = "day"/"night"，返回存到本机后的绝对路径；取消返回 null */
expect fun pickThemeImage(kind: String, onResult: (String?) -> Unit)

/** 从相册挑一张图当书封，返回原始字节；取消返回 null */
expect fun pickCoverImage(onResult: (ByteArray?) -> Unit)

/** 挑一个字体文件（ttf/otf）：拷进应用目录后把绝对路径回给上层；取消返回 null */
expect fun pickFontFile(onResult: (String?) -> Unit)

/** 按绝对路径加载自定义字体；文件不在或解析不了就返回 null，上层退回系统字体 */
expect fun loadFontFamily(path: String): androidx.compose.ui.text.font.FontFamily?

/** 读取本地图片；失败返回 null */
expect fun loadImageAt(path: String): androidx.compose.ui.graphics.ImageBitmap?

/** 把网络/内存里的图片字节解成位图（封面用）；失败返回 null。
 *  maxSide > 0 时把最长边缩到不超过它——书架封面只要一小张，按 1080 解比原图快两三倍 */
expect fun decodeImageBytes(bytes: ByteArray, maxSide: Int = 0): androidx.compose.ui.graphics.ImageBitmap?

/** 把一张图按 PNG 落盘（封面缩略图缓存用）；桌面版不支持，返回 false */
expect fun saveBitmapPng(bmp: androidx.compose.ui.graphics.ImageBitmap, rel: String): Boolean

/** 返回 0-100 的电量，桌面端返回 -1（不显示） */
expect fun batteryPercent(): Int

/** 系统状态栏高度（px）。Compose 的 WindowInsets 在刚进页面那一帧常拿到 0，
 *  排版直接用 0 会把标题、页眉画进状态栏里，所以这里从系统资源取真实值 */
expect fun statusBarHeightPx(): Int

/** 系统导航栏高度（px），桌面端返回 0 */
expect fun navBarHeightPx(): Int

/** 当前端是不是桌面端（true = PC 外壳：左侧栏；false = 手机外壳：底部 dock） */
expect val isDesktop: Boolean

/** 系统朗读（听书）。安卓走 TextToSpeech，桌面端没有实现，available() 直接 false */
expect object Speech {
    fun available(): Boolean
    /** 念完这一段回调 onDone（在主线程外，回来记得切线程） */
    fun speak(text: String, onDone: () -> Unit)
    /** 语速，1.0 是正常；安卓在下一段生效 */
    fun setRate(rate: Float)
    /** 音调，1.0 是正常（0.6 低沉、1.4 尖一点） */
    fun setPitch(pitch: Float)
    /** 系统里可用的中文音色：id 与给人看的名字 */
    fun voices(): List<Pair<String, String>>
    /** 指定音色（voices() 里的 id），空串表示用引擎默认 */
    fun setVoice(id: String)
    fun stop()
    fun speaking(): Boolean
}

/** 本地音乐播放（安卓走 MediaPlayer）。选歌、播放、暂停、跳转都在这里 */
expect object MusicEngine {
    /** 弹系统文件选择器，可多选；取消回调空列表 */
    fun pick(onDone: (List<Track>) -> Unit)
    /** 放这首；返回 false 表示这个格式系统解不了 */
    fun play(uri: String, onEnd: () -> Unit): Boolean
    /** 只装载并定位到 startMs，不开始播放；冷启动恢复上次曲目/进度时用，成功 true */
    fun prepare(uri: String, startMs: Long): Boolean
    fun resume(): Boolean
    fun pause()
    fun stop()
    fun seek(ms: Long)
    fun positionMs(): Long
    fun durationMs(): Long
}

/** 系统返回（安卓侧边滑动手势也算） */
@Composable
expect fun PlatformBackHandler(enabled: Boolean = true, onBack: () -> Unit)

/** 当前毫秒时间，用于「再滑一次退出」的连击判定 */
expect fun nowMillis(): Long

/** 本地时钟的钟点（0–23）与分钟（0–59）：封面书名那圈光晕要按时间从淡灰走到淡白 */
expect fun localHour(): Int
expect fun localMinute(): Int

/** 关闭 App（安卓 finish，桌面 exit） */
expect fun exitApp()

/** 选一个 txt/md 文件读进内存（文件名 + 正文）；取消返回 null */
data class ImportedText(val fileName: String, val text: String)
expect fun pickTextFile(onResult: (ImportedText?) -> Unit)

/** 另存为文本（SAF 新建文档）：备份导出用，返回是否写成功 */
expect fun saveTextFile(suggestedName: String, text: String, onResult: (Boolean) -> Unit)

/** 选中一本书的原始字节：txt/epub/mobi/docx 都能选，解析交给电脑上的服务 */
class ImportedFile(val fileName: String, val bytes: ByteArray)
expect fun pickBookFile(onResult: (ImportedFile?) -> Unit)

/** PDF 页渲染：安卓用 PdfRenderer 逐页出图；桌面端没有这能力，返回 0 / null */
expect object PdfPainter {
    fun pageCount(rel: String): Int
    fun renderPage(rel: String, index: Int, widthPx: Int): androidx.compose.ui.graphics.ImageBitmap?
    fun forget()
}

/**
 * 授权文件夹扫出来的一本书：只带元信息，不立刻读字节——
 * 扫描列表可能有几十本，全读进内存会直接 OOM。
 * uri 只在本机这一侧有效（content://…），选中之后再 readScanItem 取字节。
 */
class ScanItem(val uri: String, val name: String, val size: Long, val rel: String, val lastMod: Long = 0L)

/**
 * 扫一遍用户授权的文件夹（SAF）。pick=true 时先弹系统目录选择器让人授权，
 * pick=false 时沿用上次授权的目录直接重扫。
 * 回调第二个参数是这次扫的目录名（如 "Download/Books"），没授权就是空串。
 */
expect fun scanBookFolder(pick: Boolean, onResult: (List<ScanItem>, String) -> Unit)

/** 读一个扫描条目的原始字节；读不到返回 null */
expect fun readScanItem(item: ScanItem): ByteArray?

/**
 * 在已授权目录下找/建「位置大类/分组名」两级文件夹，返回分组文件夹的 SAF uri。
 * 轻量映射：只找/建目录并回链，不删除、不改名、不搬文件。未授权或失败返回 null。
 * location = rel:reading（阅读相关）/ rel:download（书籍下载）；local 不调用。
 */
expect fun ensureGroupFolder(location: String, groupName: String): String?

/** 本地化书名比较：中文按本地拼音/笔画序排序，跨平台兜底大小写无关 */
expect fun localizedCompare(a: String, b: String): Int

/** 别的应用「打开方式 → 悦听」递进来的文件；取走一次就清空，没有返回 null */
expect fun takeIncomingOpen(): ImportedFile?

/**
 * 外部打开的信号灯：平台侧收到 ACTION_VIEW 就把 version 加一，
 * 界面侧 observe 它再 takeIncomingOpen()。只在冷启动读一次会让「App 已开着时点打开方式」整票丢掉。
 */
object IncomingQueue {
    var version by androidx.compose.runtime.mutableStateOf(0)
}

/**
 * 3D 书架那张背景图换了（在「我的 · 主题外观」里上传/恢复默认）就 +1，
 * 拟物桌面 observe 它，把烘好的背景丢掉重做。
 */
object DeskBg {
    var version by androidx.compose.runtime.mutableStateOf(0)
}

/** 猜编码把字节读成文本（UTF-8 / GB18030 / UTF-16 / Big5 里挑最像中文的） */
expect fun decodeBookText(bytes: ByteArray): String

/** 按指定编码解一段字节；编名字不认或解不出返回 null（换编码重读用） */
expect fun decodeTextWith(bytes: ByteArray, charset: String): String?

/** 解开 zip（epub/docx 用）；不是 zip 返回 null */
expect fun unzipBytes(bytes: ByteArray): Map<String, ByteArray>?

/** 解开 epub 里的正文文本条目（xhtml/html/htm/svg/ncx/opf/xml），图片/字体/媒体/CSS 一律不读进内存，避免大包 OOM */
expect fun unzipEpubText(bytes: ByteArray): Map<String, ByteArray>?

/** 按需从 zip 里按条目名取单个条目字节（图片等）；不全量解压，找不到返回 null */
expect fun unzipEntry(bytes: ByteArray, name: String): ByteArray?

/** 二进制文件存取（封面用） */
expect fun fsWriteBytes(rel: String, bytes: ByteArray): Boolean
expect fun fsReadBytes(rel: String): ByteArray?

/** 私有目录相对路径转绝对路径（指纹缓存定位用）；取不到返回 null */
expect fun fsAbsolutePath(rel: String): String?

/**
 * 流式下载一个公网文件到私有目录 destRel：边下边写、不整包进内存。
 * 进度回调 bytes/total（拿不到 Content-Length 时 total 为 0）；成功返回字节数，失败返回 null。
 * 词典离线词包用。
 */
expect suspend fun downloadUrlToFile(url: String, destRel: String, onProgress: (bytes: Long, total: Long) -> Unit): Long?

/** mobi/azw3 按需读取：打开私有目录文件为随机访问句柄，按 record 偏移 seek 读，不把整文件读进内存 */
expect fun mobiOpenRandomAccess(rel: String): java.io.RandomAccessFile?

/** 应用私有目录里的文本文件读写（相对路径，如 "books/b1.json"） */
expect fun fsWrite(rel: String, text: String): Boolean
expect fun fsRead(rel: String): String?
expect fun fsDelete(rel: String)
expect fun fsExists(rel: String): Boolean

/** 私有目录里某一块（文件或整个目录，递归）占多少字节：储存管理页显示真实占用用 */
expect fun fsSizeOf(rel: String): Long

/** 私有目录里某个文件最近改动时间（毫秒），没有就 0 */
expect fun fsLastModified(rel: String): Long

/** 屏幕方向："跟随系统" / "竖屏" / "横屏" */
expect fun setScreenOrientation(mode: String)

/** 系统是否深色（主题模式「跟随系统」用） */
expect fun systemDark(): Boolean

/** 系统动态取色（Android 12+ 壁纸取色）的 ARGB；拿不到返回 0。
 *  外观页「主题色 · 动态取色」用它，桌面端恒为 0 */
expect fun systemAccentColor(): Int

/** 轻震一下（毫秒）：滑动进度条、选择文本时的反馈 */
expect fun buzz(ms: Int = 12)

/** 阅读时常亮（屏幕超时） */
expect fun keepScreenOn(on: Boolean)

/** 阅读页亮度：0–100 直接改窗口亮度；传 -1 交回系统自动 */
expect fun setBrightness(pct: Int)

/** 沉浸：隐藏状态栏 / 导航栏 */
expect fun setSystemBars(hideStatus: Boolean, hideNav: Boolean)

/** 当前是不是在阅读页（正文页 / 图片页）——系统栏听哪一组开关，靠这个分 */
object Bars {
    var inReader = false
}

/**
 * 两组开关各管一段：
 * - 全局（设置 · 阅读界面 / 我的 · 主题外观的「主界面」）：主界面、书架、我的、音乐这些页面听它的；
 * - 阅读页自己那两个：只管阅读页里，退出阅读页就交回全局。
 */
fun syncSystemBars() {
    setSystemBars(hideStatusEffective(), hideNavEffective())
}

fun globalHideStatus(): Boolean = Prefs.get("gHideStatus", "false").toBoolean()
fun globalHideNav(): Boolean = Prefs.get("gHideNav", "false").toBoolean()

/** 阅读页自己的开关，第一次没设过就跟随全局，之后各管各的 */
fun readerHideStatus(): Boolean =
    Prefs.get("hideStatusBar", globalHideStatus().toString()).toBoolean()

fun readerHideNav(): Boolean =
    Prefs.get("hideNavBar", globalHideNav().toString()).toBoolean()

/** 当前生效值：在阅读页读阅读页开关，别处读全局开关；排版留白与系统栏都读这一处 */
fun hideStatusEffective(): Boolean = if (Bars.inReader) readerHideStatus() else globalHideStatus()
fun hideNavEffective(): Boolean = if (Bars.inReader) readerHideNav() else globalHideNav()

/** 全局开关：只写全局键，不碰阅读页那对键 */
fun setHideStatus(v: Boolean) {
    Prefs.put("gHideStatus", v.toString())
    syncSystemBars()
    SettingsBus.bump()
}

fun setHideNav(v: Boolean) {
    Prefs.put("gHideNav", v.toString())
    syncSystemBars()
    SettingsBus.bump()
}

/** 阅读页自己那一组：只写阅读页的键，退出阅读页立刻回全局控制的结果 */
fun setReaderHideStatus(v: Boolean) {
    Prefs.put("hideStatusBar", v.toString())
    syncSystemBars()
    SettingsBus.bump()
}

fun setReaderHideNav(v: Boolean) {
    Prefs.put("hideNavBar", v.toString())
    syncSystemBars()
    SettingsBus.bump()
}

/** 进 / 出阅读页时换一套开关，并立刻把系统栏刷成对应那一组的状态 */
fun enterReaderBars(inReader: Boolean) {
    if (Bars.inReader == inReader) return
    Bars.inReader = inReader
    syncSystemBars()
    SettingsBus.bump()
}

/** 刘海屏：fill = 内容画进刘海区（短边/始终），optOutEdgeToEdge = 关掉系统强制边到边 */
expect fun setDisplayCompat(fill: Boolean, expand: Boolean, optOutEdgeToEdge: Boolean)

/**
 * 阅读页专用：内容铺到状态栏/导航栏之后（返回 true 表示真的铺满了）。
 * 铺满后纸张与翻页卷筒才会盖住状态栏那一条，正文自己让出 inset。
 */
expect fun setEdgeToEdge(on: Boolean, lightIcons: Boolean = true, bgArgb: Int = 0): Boolean

/** 把一段文本写进系统可见的位置（安卓落在「下载/NovelDesk」），崩溃排查用 */
expect fun savePublicText(name: String, text: String): Boolean

/** 把一段文字交给系统分享面板（参考项目的「分享」） */
expect fun shareText(text: String)

/** 拿一段文字去浏览器搜（参考项目的「浏览器」） */
expect fun openSearch(text: String)

/** 查一个词：先交给系统能处理「选中文字」的词典/翻译（ACTION_PROCESS_TEXT），没有就退网页词典 */
expect fun lookupWord(word: String)

expect object Prefs {
    fun get(key: String, def: String): String
    fun put(key: String, value: String)
}

/**
 * 硬按键（音量键）翻页：阅读页装上回调、退出时摘掉。
 * -1 是上一页，+1 是下一页；安卓那边只在「阅读页开着 + 设置里开着」时才吃掉按键。
 */
object HardKeys {
    var onTurn: ((Int) -> Unit)? = null
    /** 面板（设置 / 目录 / 朗读浮层）展开时置 true：音量键不吃，交回系统调音量 */
    var letSystemHandle = false
}

