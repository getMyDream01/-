package com.king.novels

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Headphones

import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.gestures.detectTapGestures

/** 一首本地音乐。uri 是 SAF 的 content:// 地址，重启后靠持久授权还能用 */
data class Track(
    val uri: String,
    val title: String,
    val artist: String = "",
    val album: String = "",
    val durMs: Long = 0L,
    val format: String = "",
    val size: Long = 0L,
    val bitrate: Int = 0,
    val sampleRate: Int = 0
)

// ───────────────────────── 音乐库（落 Prefs，不依赖数据库） ─────────────────────────

object MusicLib {
    var tracks by mutableStateOf<List<Track>>(emptyList())
        private set
    private var loaded = false

    private const val SEP = "\u001F"

    fun load() {
        if (loaded) return
        loaded = true
        tracks = runCatching { decode(Prefs.get("musicLib", "")) }.getOrDefault(emptyList())
        AppLog.i("music", "音乐库 ${tracks.size} 首")
    }

    fun add(list: List<Track>) {
        if (list.isEmpty()) return
        val old = tracks
        val merged = ArrayList(old)
        list.forEach { t ->
            if (merged.none { it.uri == t.uri }) merged.add(t)
        }
        tracks = merged
        save()
        AppLog.i("music", "导入 ${list.size} 首，库内 ${tracks.size} 首")
    }

    fun remove(uri: String) {
        tracks = tracks.filterNot { it.uri == uri }
        save()
    }

    fun clear() {
        tracks = emptyList()
        save()
    }

    private fun save() = Prefs.put("musicLib", encode(tracks))

    private fun encode(list: List<Track>): String = list.joinToString("\n") { t ->
        listOf(
            t.uri, t.title, t.artist, t.album,
            t.durMs.toString(), t.format, t.size.toString(),
            t.bitrate.toString(), t.sampleRate.toString()
        ).joinToString(SEP)
    }

    private fun decode(raw: String): List<Track> {
        if (raw.isBlank()) return emptyList()
        return raw.split("\n").mapNotNull { line ->
            val f = line.split(SEP)
            if (f.size < 4 || f[0].isBlank()) return@mapNotNull null
            Track(
                uri = f[0], title = f[1], artist = f[2], album = f[3],
                durMs = f.getOrNull(4)?.toLongOrNull() ?: 0L,
                format = f.getOrNull(5).orEmpty(),
                size = f.getOrNull(6)?.toLongOrNull() ?: 0L,
                bitrate = f.getOrNull(7)?.toIntOrNull() ?: 0,
                sampleRate = f.getOrNull(8)?.toIntOrNull() ?: 0
            )
        }.filter { it.uri.isNotBlank() }
    }
}

// ───────────────────────── 播放器 ─────────────────────────

/** 朗读和音乐要不要一起出声；关着就互斥，开着一个就把另一个让开 */
fun audioMixOn(): Boolean = Prefs.get("audioMix", "false").toBoolean()

object MusicPlayer {
    var index by mutableIntStateOf(-1)
    var playing by mutableStateOf(false)
    var posMs by mutableLongStateOf(0L)
    var durMs by mutableLongStateOf(0L)
    var note by mutableStateOf("")

    val cur: Track? get() = MusicLib.tracks.getOrNull(index)

    fun playAt(i: Int) {
        val t = MusicLib.tracks.getOrNull(i) ?: return
        // 一头开口不能两张嘴：开着「音频同时播放」就各响各的，关着才把朗读让开
        if (!audioMixOn() && Read.on && Read.playing) Read.pause()
        index = i
        posMs = 0L
        durMs = t.durMs
        note = ""
        val ok = MusicEngine.play(t.uri) { onEnded() }
        playing = ok
        if (!ok) note = "这首放不出来：${t.format.ifBlank { "格式" }} 系统不支持"
        persist()
        AppLog.i("music", "播放 ${t.title} (${t.format}) ok=$ok")
    }

    /** 记下当前曲目与暂停位置：冷启动后恢复到这首这个点，不重新选歌 */
    private fun persist() {
        Prefs.put("musicCurUri", cur?.uri ?: "")
        Prefs.put("musicCurPos", posMs.toString())
    }

    /** 冷启动把「正在播放」指到上次那首（静默，不自动出声）；库里没歌才留空 */
    fun prime() {
        if (index >= 0 || MusicLib.tracks.isEmpty()) return
        val savedUri = Prefs.get("musicCurUri", "")
        val savedPos = Prefs.get("musicCurPos", "0").toLongOrNull() ?: 0L
        val i = MusicLib.tracks.indexOfFirst { it.uri == savedUri }
        if (i >= 0) {
            index = i
            val dur = MusicLib.tracks[i].durMs
            posMs = savedPos.coerceIn(0L, dur.coerceAtLeast(0L))
            durMs = dur
        } else {
            index = 0
            posMs = 0L
            durMs = MusicLib.tracks[0].durMs
        }
        playing = false
    }

    fun toggle() {
        val c = cur ?: return
        if (playing) {
            MusicEngine.pause(); playing = false
            persist()
            AppLog.i("music", "暂停 ${c.title}")
        } else {
            if (index < 0) { playAt(0); return }
            // 冷启动后引擎实例已释放：先 resume，不行就按保存的位置重新装载再开播
            var ok = MusicEngine.resume()
            if (!ok) ok = MusicEngine.prepare(c.uri, posMs) && MusicEngine.resume()
            playing = ok
            if (!ok) playAt(index)
            AppLog.i("music", "继续 ${c.title} ok=$ok")
        }
    }

    fun next() {
        if (MusicLib.tracks.isEmpty()) return
        playAt((index + 1).mod(MusicLib.tracks.size))
    }

    fun prev() {
        if (MusicLib.tracks.isEmpty()) return
        playAt((index - 1).mod(MusicLib.tracks.size))
    }

    fun seekTo(ms: Long) {
        posMs = ms.coerceAtLeast(0L)
        MusicEngine.seek(posMs)
        persist()
    }

    fun onEnded() {
        if (MusicLib.tracks.isEmpty()) { playing = false; return }
        AppLog.i("music", "这首放完 → 下一首")
        next()
    }

    fun stop() {
        playing = false
        posMs = 0L
        MusicEngine.stop()
    }

    /** 开始听书前把音乐让开，别两路声音叠在一起 */
    fun pauseIfPlaying() {
        if (!playing) return
        MusicEngine.pause()
        playing = false
    }

    /** 每 400ms 对一次表：进度、总时长都以引擎为准 */
    fun refresh() {
        if (!playing) return
        val p = MusicEngine.positionMs()
        val d = MusicEngine.durationMs()
        if (p >= 0) posMs = p
        if (d > 0) durMs = d
    }
}

// ───────────────────────── 格式 ─────────────────────────

/** 认得的音频后缀：能读出来的按这个显示名字，读不出来的标「未知」 */
val AUDIO_FORMATS = listOf(
    "mp3", "m4a", "aac", "flac", "wav", "ogg", "opus", "amr", "mid", "wma", "ape", "alac"
)

fun audioExt(nameOrUri: String): String {
    val clean = nameOrUri.substringBefore('?')
    val ext = clean.substringAfterLast('.', "").lowercase()
    return if (ext in AUDIO_FORMATS) ext else ""
}

fun audioFormatLabel(ext: String): String = when (ext) {
    "mp3" -> "MP3"
    "m4a" -> "M4A"
    "aac" -> "AAC"
    "flac" -> "FLAC"
    "wav" -> "WAV"
    "ogg" -> "OGG"
    "opus" -> "OPUS"
    "amr" -> "AMR"
    "mid" -> "MIDI"
    "wma" -> "WMA"
    "ape" -> "APE"
    "alac" -> "ALAC"
    "" -> "未知"
    else -> ext.uppercase()
}

fun clockText(ms: Long): String {
    if (ms <= 0L) return "--:--"
    val total = ms / 1000L
    val h = total / 3600L
    val m = (total % 3600L) / 60L
    val s = total % 60L
    return if (h > 0) "$h:${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}"
    else "$m:${s.toString().padStart(2, '0')}"
}

fun sizeText(bytes: Long): String {
    if (bytes <= 0L) return "—"
    val mb = bytes / 1024.0 / 1024.0
    return when {
        mb >= 1024.0 -> "${(mb / 1024.0 * 10).toInt() / 10.0} GB"
        mb >= 1.0 -> "${(mb * 10).toInt() / 10.0} MB"
        bytes >= 1024L -> "${bytes / 1024} KB"
        else -> "$bytes B"
    }
}

// ───────────────────────── 播放页：音乐 / 正在朗读的那本 ─────────────────────────

@Composable
fun PlayPage(onOpenChapter: (String, Int) -> Unit) {
    LaunchedEffect(Unit) {
        MusicLib.load()
        // 库里有歌就先把「正在播放」落到第一首，别让首页那一帧误报「还没有导入音乐」
        MusicPlayer.prime()
        MusicPlayer.refresh()
    }
    // 播放中每 400ms 对一次表，进度条才跟得上
    LaunchedEffect(MusicPlayer.playing, MusicPlayer.index) {
        while (MusicPlayer.playing) {
            MusicPlayer.refresh()
            kotlinx.coroutines.delay(400)
        }
    }

    var menu by remember { mutableStateOf(false) }
    val importMusic: () -> Unit = {
        MusicEngine.pick { list ->
            MusicLib.add(list)
            // 导入后不自动开播；当前没在播就静默指到新库第一首，由用户点播放
            if (MusicPlayer.index < 0) MusicPlayer.prime()
        }
    }
    val scroll = rememberScrollState()
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize()
                .verticalScroll(scroll)
                .padding(horizontal = if (isDesktop) 44.dp else 16.dp)
                .padding(top = if (isDesktop) 30.dp else 0.dp, bottom = if (isDesktop) 24.dp else 116.dp)
        ) {
            MdFlexTopBar("音乐", scroll.value.toFloat()) {
                MoreDot { menu = true }
            }
            Spacer(Modifier.height(14.dp))

            // 这一页只管本地音乐：朗读有自己的入口（阅读页迷你条 / 全屏听书），不在这里混着
            MusicCard()
            Spacer(Modifier.height(14.dp))
            PlayListCard()
            Spacer(Modifier.height(14.dp))
            MusicFooter()
        }
        MusicMoreMenu(visible = menu, onDismiss = { menu = false }, onImport = { menu = false; importMusic() })
    }
}

/** 右上角那颗「更多」圆钮：和书架右上那颗同一套——pill 形奶油底 + MoreVert 图标，无阴影/渐变/描边 */
@Composable
private fun MoreDot(onClick: () -> Unit) {
    val shape = RoundedCornerShape(percent = 50)
    Box(
        Modifier.size(38.dp)
            .clip(shape)
            .background(Jin.card)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(Icons.Default.MoreVert, contentDescription = "音乐菜单", tint = Jin.inkSoft, modifier = Modifier.size(20.dp)) }
}

/** 和首页一样的窄菜单：屏宽 2/5、贴右上圆钮下方，只有「导入音乐」一行，没有标题 / 叉号 / 完成 */
@Composable
private fun MusicMoreMenu(visible: Boolean, onDismiss: () -> Unit, onImport: () -> Unit) {
    if (!visible) return
    PlatformBackHandler(enabled = true) { onDismiss() }
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize().clickable(
                interactionSource = remember { MutableInteractionSource() }, indication = null
            ) { onDismiss() }
        )
        Surface(
            Modifier.align(Alignment.TopEnd)
                .padding(top = if (isDesktop) 76.dp else 56.dp, end = if (isDesktop) 44.dp else 20.dp)
                .fillMaxWidth(0.4f)
                .shadow(
                    7.dp, RoundedCornerShape(14.dp), clip = false,
                    ambientColor = Color(0x14000000), spotColor = Color(0x14000000)
                ),
            color = Jin.card,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, Jin.hairline)
        ) {
            Text(
                "导入音乐", fontSize = 13.sp, color = Jin.ink,
                modifier = Modifier.fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() }, indication = null
                    ) { onImport() }
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            )
        }
    }
}

/** 页面最底下那两行：中文一行、英文一行，和书架底部同一套写法 */
@Composable
private fun MusicFooter() {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("听歌何尝不是在听自己的过去", fontFamily = FontFamily.Serif, fontSize = 15.sp, color = Jin.inkSoft)
        Spacer(Modifier.height(7.dp))
        Box(Modifier.width(26.dp).height(1.dp).background(Jin.hairline))
        Spacer(Modifier.height(9.dp))
        Text("A SONG IS A MIRROR OF WHO YOU WERE.", fontSize = 9.sp, color = Jin.inkFaint,
            letterSpacing = 1.2.sp)
    }
}


@Composable
private fun MusicCard() {
    val t = MusicPlayer.cur
    val has = MusicLib.tracks.isNotEmpty()
    val shape = RoundedCornerShape(16.dp)
    // 一张压在纸上的「唱片卡」：卡本身是纸色渐变 + 发丝边 + 轻投影，
    // 唱片和曲目信息都收进这张卡里，不再散在页面空白处
    Box(
        Modifier.fillMaxWidth()
            .shadow(12.dp, shape, clip = false, ambientColor = Color(0x14000000), spotColor = Color(0x1A000000))
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Jin.card, Jin.card.copy(alpha = 0.55f), Jin.paperDeep)))
            .border(1.dp, Jin.hairline.copy(alpha = 0.55f), shape)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 黑的不是一块封面图，是一张压在纸上的唱片：播放时按 33 转那样慢慢转
            VinylDisc(playing = MusicPlayer.playing, seed = (t?.title ?: "烬") + "_" + MusicPlayer.index)
            Spacer(Modifier.height(16.dp))
            Text(
                t?.title ?: if (has) MusicLib.tracks[0].title else "还没有导入音乐",
                fontFamily = FontFamily.Serif, fontSize = 19.sp, fontWeight = FontWeight.SemiBold,
                color = Jin.ink, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(5.dp))
            Text(
                t?.let { listOf(it.artist.ifBlank { "未知艺人" }, it.album.ifBlank { "未知专辑" }).joinToString(" · ") }
                    ?: "点右上「⋮」→「导入音乐」选手机里的歌",
                fontSize = 12.sp, color = Jin.inkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            if (MusicPlayer.note.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(MusicPlayer.note, fontSize = 11.sp, color = Jin.ember)
            }
            Spacer(Modifier.height(14.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Jin.hairline.copy(alpha = 0.7f)))
            Spacer(Modifier.height(14.dp))

            MusicProgress(
                progress = if (MusicPlayer.durMs > 0) (MusicPlayer.posMs.toFloat() / MusicPlayer.durMs) else 0f,
                onSeek = { f ->
                    if (MusicPlayer.durMs > 0) MusicPlayer.seekTo((f * MusicPlayer.durMs).toLong())
                }
            )
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth()) {
                Text(clockText(MusicPlayer.posMs), fontSize = 10.sp, color = Jin.inkFaint)
                Spacer(Modifier.weight(1f))
                Text(clockText(MusicPlayer.durMs), fontSize = 10.sp, color = Jin.inkFaint)
            }
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircleAction(Icons.Outlined.SkipPrevious, 44.dp, false) { MusicPlayer.prev() }
                Spacer(Modifier.width(26.dp))
                CircleAction(if (MusicPlayer.playing) Icons.Outlined.Pause else Icons.Filled.PlayArrow, 66.dp, true) {
                    MusicPlayer.toggle()
                }
                Spacer(Modifier.width(26.dp))
                CircleAction(Icons.Outlined.SkipNext, 44.dp, false) { MusicPlayer.next() }
            }
        }
    }
}

/** 黑胶唱片：纹路一圈圈画出来，中心一张纸标签、一个中心孔；playing 时慢慢转，暂停就停在原角度。
 *  右上压一根不跟盘转的唱针，播放时落到盘面上，暂停时抬起来——照网易云那张的样子做的 */
@Composable
private fun VinylDisc(playing: Boolean, seed: String) {
    val angle = remember { Animatable(0f) }
    LaunchedEffect(playing) {
        if (!playing) return@LaunchedEffect
        while (true) {
            angle.animateTo(angle.value + 360f, tween(16000, easing = LinearEasing))
            angle.snapTo(angle.value % 360f)
        }
    }
    // 唱针绕支点的角度：0° = 落在盘上；42° = 摆到盘外靠边待着。
    // 播放时从旁边转过来压到唱片上，暂停再摆回去
    val swing by animateFloatAsState(
        targetValue = if (playing) 0f else 42f,
        animationSpec = tween(650), label = "唱针"
    )
    Box(Modifier.size(292.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(248.dp)
                .shadow(16.dp, CircleShape, clip = false)
                .graphicsLayer { rotationZ = angle.value }
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val R = size.minDimension / 2f
                val c = center
                // 盘面：中间略亮、边缘压黑，看着有点弧度
                drawCircle(
                    Brush.radialGradient(
                        listOf(Color(0xFF302A26), Color(0xFF181412), Color(0xFF0B0908)),
                        center = c, radius = R
                    ), R, c
                )
                // 纹路：从标签外一直排到盘边
                for (i in 0 until 34) {
                    val r = R * (0.40f + 0.575f * i / 34f)
                    drawCircle(Color(0x12FFFFFF), r, c, style = Stroke(1f))
                }
                drawCircle(Color(0x24FFFFFF), R * 0.995f, c, style = Stroke(2f))
                // 一道斜着扫过来的反光
                drawArc(
                    Color(0x2AFFFFFF), 202f, 56f, false,
                    topLeft = Offset(c.x - R * 0.94f, c.y - R * 0.94f),
                    size = Size(R * 1.88f, R * 1.88f),
                    style = Stroke(2.4f)
                )
                // 中心纸标签 + 两道细压线 + 中心孔（宣纸色，留给上面那张四君子小画）
                drawCircle(Color(0xFFF6EBD7), R * 0.33f, c)
                drawCircle(Color(0x1F000000), R * 0.33f, c, style = Stroke(1f))
                drawCircle(Color(0x12000000), R * 0.27f, c, style = Stroke(1f))
                drawCircle(Color(0xFF141110), R * 0.032f, c)
            }
            // 标签正中贴一张国画小品：梅 / 兰 / 竹 / 菊，按曲目随机取一张，跟着唱片一起转
            val kind = remember(seed) { kotlin.random.Random.nextInt(4) }
            Canvas(
                Modifier.align(Alignment.Center)
                    .size(248.dp * 0.30f)
                    .clip(CircleShape)
            ) { drawJunzi(kind) }
        }
        // 唱针臂：画在盘面之上，自己不转，只跟着播放状态起落
        Canvas(Modifier.fillMaxSize()) {
            val discR = 248.dp.toPx() / 2f
            val c = center
            val metal = Color(0xFFCFC6B8)
            val dark = Color(0xFF4A4238)
            // 支点就在臂的尾巴尖上：整条臂绕这个端点转，不是绕中间
            val pivot = Offset(c.x + discR * 1.02f, c.y - discR * 0.96f)
            val cap = StrokeCap.Round
            // 底座
            drawCircle(dark, discR * 0.076f, pivot)
            drawCircle(metal.copy(alpha = 0.45f), discR * 0.076f, pivot, style = Stroke(1.6f))
            // 臂整条绕尾端转：playing 时 0°，暂停时 44° 抬到盘沿外
            rotate(degrees = swing, pivot = pivot) {
                // 落针点：盘面外圈靠右上的沟槽上（约 0.83R）
                val tip = Offset(c.x + discR * 0.55f, c.y - discR * 0.62f)
                // 臂身
                drawLine(metal, pivot, tip, strokeWidth = discR * 0.020f, cap = cap)
                // 唱头：贴着盘面往下压的那一小块
                val head = Offset(tip.x - discR * 0.035f, tip.y + discR * 0.10f)
                drawLine(dark, tip, head, strokeWidth = discR * 0.056f, cap = cap)
                drawCircle(metal.copy(alpha = 0.8f), discR * 0.017f, head)
            }
        }
    }
}

/**
 * 唱片标签正中的那张小画：梅 / 兰 / 竹 / 菊，四君子各一张，按曲目随机贴一张。
 * 全是墨线画的，不用贴图：半径按画布归一化，换多大的盘都不变形。
 */
private fun DrawScope.drawJunzi(kind: Int) {
    val R = size.minDimension * 0.47f
    val c = center
    fun p(x: Float, y: Float) = Offset(c.x + x * R, c.y + y * R)
    val ink = Color(0xFF3A3026)
    val inkLight = Color(0xA63A3026)
    val seal = Color(0xC0A33A2A)

    // 一层极淡的墨晕，把宣纸的白压下去一点，画才站得住
    drawCircle(Color(0x0D3A3026), R, c)

    when (kind) {
        0 -> { // 梅
            val stem = Path().apply {
                val a = p(-0.95f, 0.72f); moveTo(a.x, a.y)
                val b = p(-0.32f, 0.20f); val d = p(-0.02f, -0.14f)
                quadraticBezierTo(b.x, b.y, d.x, d.y)
                val e = p(0.34f, -0.46f); val f = p(0.88f, -0.86f)
                quadraticBezierTo(e.x, e.y, f.x, f.y)
            }
            drawPath(stem, ink, style = Stroke(R * 0.050f, cap = StrokeCap.Round))
            val twig = Path().apply {
                val a = p(-0.34f, 0.30f); moveTo(a.x, a.y)
                val b = p(0.08f, 0.34f); val d = p(0.44f, 0.28f)
                quadraticBezierTo(b.x, b.y, d.x, d.y)
            }
            drawPath(twig, inkLight, style = Stroke(R * 0.034f, cap = StrokeCap.Round))
            // 三朵花 + 两个花苞
            listOf(p(0.06f, -0.24f) to 1f, p(-0.50f, -0.12f) to 0.86f, p(0.40f, 0.12f) to 0.8f)
                .forEach { (o, s) ->
                    repeat(5) { i ->
                        val a = (i * 72f + 90f) * PI.toFloat() / 180f
                        val pr = R * 0.105f * s
                        drawCircle(
                            ink, pr,
                            Offset(o.x + cos(a) * pr * 0.92f, o.y + sin(a) * pr * 0.92f)
                        )
                    }
                    drawCircle(seal, R * 0.028f * s, o)
                }
            drawCircle(inkLight, R * 0.030f, p(0.62f, -0.58f))
            drawCircle(inkLight, R * 0.026f, p(-0.76f, 0.40f))
        }
        1 -> { // 兰
            val base = p(0.14f, 0.90f)
            val leaves = listOf(
                Triple(base, p(-0.45f, 0.30f), p(-0.82f, -0.50f)),
                Triple(base, p(-0.05f, 0.10f), p(-0.34f, -0.80f)),
                Triple(base, p(0.40f, 0.25f), p(0.74f, -0.42f)),
                Triple(base, p(0.62f, 0.55f), p(0.90f, 0.04f))
            )
            leaves.forEachIndexed { i, (a, b, d) ->
                val lf = Path().apply {
                    moveTo(a.x, a.y); quadraticBezierTo(b.x, b.y, d.x, d.y)
                }
                drawPath(
                    lf, if (i % 2 == 0) ink else inkLight,
                    style = Stroke(R * (if (i % 2 == 0) 0.044f else 0.036f), cap = StrokeCap.Round)
                )
            }
            drawLine(inkLight, base, p(0.12f, 0.14f), strokeWidth = R * 0.026f, cap = StrokeCap.Round)
            val fc = p(0.12f, 0.02f)
            repeat(5) { i ->
                val a = (i * 72f + 126f) * PI.toFloat() / 180f
                drawCircle(ink, R * 0.070f, Offset(fc.x + cos(a) * R * 0.072f, fc.y + sin(a) * R * 0.072f))
            }
            drawCircle(seal, R * 0.034f, fc)
        }
        2 -> { // 竹
            val xs = listOf(-0.46f, 0.04f, 0.46f)
            xs.forEachIndexed { i, x ->
                drawLine(ink, p(x, 0.92f), p(x, -0.92f), strokeWidth = R * 0.048f, cap = StrokeCap.Round)
                listOf(-0.52f, -0.10f, 0.36f, 0.74f).forEach { y ->
                    drawLine(
                        if (i == 1) ink else inkLight, p(x - 0.055f, y), p(x + 0.055f, y),
                        strokeWidth = R * 0.028f, cap = StrokeCap.Round
                    )
                }
            }
            listOf(
                p(-0.46f, -0.42f) to p(-0.80f, -0.64f),
                p(-0.46f, -0.28f) to p(-0.12f, -0.50f),
                p(0.04f, -0.62f) to p(-0.30f, -0.84f),
                p(0.46f, -0.44f) to p(0.80f, -0.66f),
                p(0.46f, -0.24f) to p(0.10f, -0.44f)
            ).forEach { (a, b) ->
                drawLine(ink, a, b, strokeWidth = R * 0.042f, cap = StrokeCap.Round)
            }
        }
        else -> { // 菊
            repeat(16) { i ->
                val a = i * 22.5f * PI.toFloat() / 180f
                drawLine(
                    inkLight, Offset(c.x + cos(a) * R * 0.30f, c.y + sin(a) * R * 0.30f),
                    Offset(c.x + cos(a) * R * 0.76f, c.y + sin(a) * R * 0.76f),
                    strokeWidth = R * 0.040f, cap = StrokeCap.Round
                )
            }
            repeat(11) { i ->
                val a = (i * 32.7f + 16f) * PI.toFloat() / 180f
                drawLine(
                    ink, Offset(c.x + cos(a) * R * 0.16f, c.y + sin(a) * R * 0.16f),
                    Offset(c.x + cos(a) * R * 0.46f, c.y + sin(a) * R * 0.46f),
                    strokeWidth = R * 0.034f, cap = StrokeCap.Round
                )
            }
            drawCircle(ink, R * 0.095f, c)
            val leaf = Path().apply {
                val a = p(0.02f, 0.86f); moveTo(a.x, a.y)
                val b = p(-0.32f, 0.74f); val d = p(-0.66f, 0.80f)
                quadraticBezierTo(b.x, b.y, d.x, d.y)
            }
            drawPath(leaf, inkLight, style = Stroke(R * 0.040f, cap = StrokeCap.Round))
        }
    }
    // 中心轴孔照旧透出来，画在画上也当成「穿过标签的孔」
    drawCircle(Color(0xFF141110), 4.1.dp.toPx(), c)
}

@Composable
private fun PlayListCard() {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(18.dp).height(1.dp).background(Jin.ember))
        Spacer(Modifier.width(8.dp))
        Text("播放列表", fontFamily = FontFamily.Serif, fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold, color = Jin.ink)
        Spacer(Modifier.width(8.dp))
        Text("${MusicLib.tracks.size} 首", fontSize = 10.sp, color = Jin.inkFaint)
        Spacer(Modifier.weight(1f))
        if (MusicLib.tracks.isNotEmpty()) {
            Text(
                "清空", fontSize = 11.sp, color = Jin.inkFaint,
                modifier = Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() }, indication = null
                ) {
                    MusicPlayer.stop(); MusicLib.clear()
                }.padding(6.dp)
            )
        }
    }
    Spacer(Modifier.height(8.dp))
    val shape = RoundedCornerShape(16.dp)
    // 列表也收进一张纸卡：行间发丝分隔线，当前那首左侧一道主题色竖线
    Column(
        Modifier.fillMaxWidth().clip(shape)
            .background(Jin.card.copy(alpha = 0.72f))
            .border(1.dp, Jin.hairline.copy(alpha = 0.5f), shape)
    ) {
        if (MusicLib.tracks.isEmpty()) {
            Text(
                "还没有音乐 · 右上角导入本地音频", fontSize = 12.sp, color = Jin.inkFaint,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp)
            )
        } else {
            MusicLib.tracks.forEachIndexed { i, t ->
                val isCur = i == MusicPlayer.index
                Row(
                    Modifier.fillMaxWidth()
                        .background(if (isCur) Jin.ember.copy(alpha = 0.07f) else Color.Transparent)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() }, indication = null
                        ) { if (isCur) MusicPlayer.toggle() else MusicPlayer.playAt(i) }
                        .padding(horizontal = 13.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.width(3.dp).height(30.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(if (isCur) Jin.ember else Color.Transparent)
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(
                        Modifier.size(34.dp).clip(RoundedCornerShape(8.dp))
                            .background(Jin.ink.copy(alpha = 0.06f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Outlined.Headphones, contentDescription = null,
                            tint = if (isCur) Jin.ember else Jin.inkSoft, modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            t.title, fontSize = 13.sp, color = if (isCur) Jin.ember else Jin.ink,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            listOf(
                                t.artist.ifBlank { "未知艺人" },
                                audioFormatLabel(t.format),
                                clockText(t.durMs)
                            ).joinToString(" · "),
                            fontSize = 10.sp, color = Jin.inkFaint, maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        if (isCur && MusicPlayer.playing) "❚❚" else "▶", fontSize = 11.sp,
                        color = if (isCur) Jin.ember else Jin.inkFaint
                    )
                }
                if (i != MusicLib.tracks.lastIndex) {
                    Box(Modifier.fillMaxWidth().padding(start = 56.dp).height(1.dp)
                        .background(Jin.hairline.copy(alpha = 0.7f)))
                }
            }
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label, fontSize = 12.sp, color = Jin.inkFaint)
        Spacer(Modifier.weight(1f))
        Text(value, fontSize = 12.sp, color = Jin.inkSoft)
    }
}

@Composable
private fun CircleAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    size: androidx.compose.ui.unit.Dp,
    primary: Boolean,
    onClick: () -> Unit
) {
    Box(
        Modifier.size(size)
            .then(if (primary) Modifier.shadow(14.dp, CircleShape, clip = false) else Modifier)
            .clip(CircleShape)
            .background(
                if (primary) Brush.verticalGradient(listOf(Jin.ember, Jin.ember.copy(alpha = 0.86f)))
                else Brush.verticalGradient(listOf(Jin.ink.copy(alpha = 0.06f), Jin.ink.copy(alpha = 0.06f)))
            )
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon, contentDescription = null,
            tint = if (primary) Jin.white else Jin.ink.copy(alpha = 0.72f),
            modifier = Modifier.size(if (primary) 30.dp else 22.dp)
        )
    }
}

/** 播放进度条：一根细轨、一个小圆钮，点哪跳哪 */
@Composable
private fun MusicProgress(progress: Float, onSeek: (Float) -> Unit) {
    var w by remember { mutableStateOf(1f) }
    val p = progress.coerceIn(0f, 1f)
    Box(
        Modifier.fillMaxWidth().height(26.dp)
            .onSizeChanged { w = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(w) {
                detectTapGestures { pos -> onSeek((pos.x / w).coerceIn(0f, 1f)) }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp))
                .background(Jin.ink.copy(alpha = 0.10f))
        )
        Box(
            Modifier.fillMaxWidth(p).height(4.dp).clip(RoundedCornerShape(2.dp))
                .background(Brush.horizontalGradient(listOf(Jin.ember.copy(alpha = 0.55f), Jin.ember)))
        )
        Box(
            Modifier.offset { IntOffset((w * p - 7f).toInt().coerceAtLeast(0), 0) }
                .size(15.dp)
                .background(Jin.white, CircleShape)
                .border(1.dp, Jin.ember.copy(alpha = 0.55f), CircleShape)
        )
    }
}
