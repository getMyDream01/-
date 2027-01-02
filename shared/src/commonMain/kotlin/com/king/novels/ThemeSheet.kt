package com.king.novels

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Colorize
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 长按主题（内置纸样或自建主题）弹出来的这一层，照范例：
 * 顶上主题名，下面一排五个动作（编辑=改名字 / 删除[内置灰置] / 恢复 / 导入 / 导出），
 * 再往下 背景颜色（左色块 + 右日夜开关）、背景图片（可折叠）、背景透明度。
 *
 * 两种对象（内置纸样 / 自建主题）共用这一层，靠 [ThemeTarget] 各自读写自己的那份设置，
 * 所以给 A 主题换的底色和背景图不会漏到 B 主题上去。
 */
internal class ThemeTarget(
    val title: String,
    val builtin: Boolean,
    private val getter: (String) -> String,
    private val setter: (String, String) -> Unit,
    private val resetter: () -> Unit,
    private val renamer: (String) -> Unit,
    private val deleter: () -> Unit,
    private val exporter: () -> String,
    val paperHint: String
) {
    fun get(key: String): String = getter(key)
    fun set(key: String, value: String) = setter(key, value)
    fun reset() = resetter()
    fun rename(name: String) = renamer(name)
    fun remove() = deleter()
    fun export() = exporter()
}

/** 自建主题：全部写在主题快照里，改完当场套到纸面上 */
internal fun themeTarget(t0: ReadThemes.T, onApply: (ReaderSettings) -> Unit): ThemeTarget {
    fun fresh(): ReadThemes.T =
        ReadThemes.list().firstOrNull { it.id == t0.id } ?: t0
    return ThemeTarget(
        title = fresh().name.ifBlank { "未命名主题" },
        builtin = false,
        getter = { k -> ReadThemes.getOf(fresh(), k) },
        setter = { k, v ->
            ReadThemes.patch(t0.id, mapOf(k to v))
            // 长按进来就是在改这一套：它还没在用就顺手切过来，改完当场能在纸面上看到
            ReadThemes.list().firstOrNull { it.id == t0.id }?.let { onApply(ReadThemes.apply(it)) }
        },
        resetter = {
            val t2 = ReadThemes.resetLook(t0.id)
            onApply(ReadThemes.apply(t2))
        },
        renamer = { name -> ReadThemes.rename(t0.id, name) },
        deleter = {
            ReadThemes.remove(t0.id)
            if (ReadThemes.editingId == t0.id) ReadThemes.endEdit()
        },
        exporter = { ReadThemes.exportText(fresh()) },
        paperHint = ReadThemes.paperOf(fresh().data)
    )
}

/** 内置纸样：名字 / 日夜色 / 日夜景 / 透明度存在 PaperLook 里，各套各一份 */
internal fun paperTarget(pp: Papers.P, onApply: (ReaderSettings) -> Unit): ThemeTarget {
     return ThemeTarget(
        title = PaperLook.nameOf(pp.id),
        builtin = true,
        getter = { k ->
            when (k) {
                "theme" -> Prefs.get("theme", "day")
                else -> PaperLook.of(pp.id).get(k)
            }
        },
        setter = { k, v ->
            if (k == "theme") {
                Prefs.put("theme", v)
                SettingsBus.bump()
                onApply(loadSettings())
            } else {
                PaperLook.patch(pp.id, mapOf(k to v))
                if (Papers.id == pp.id) onApply(loadSettings())
            }
        },
        resetter = {
            PaperLook.reset(pp.id)
            if (Papers.id == pp.id) onApply(loadSettings())
        },
        renamer = { name -> PaperLook.patch(pp.id, mapOf("name" to name)) },
        deleter = {},
        exporter = { ReadThemes.exportText(ReadThemes.T(pp.id, PaperLook.nameOf(pp.id), ReadThemes.snapshot())) },
        paperHint = pp.id
    )
}

@Composable
internal fun ThemeSheet(
    target: ThemeTarget,
    p: MdsPalette,
    onRename: (ThemeTarget) -> Unit,
    onClose: () -> Unit
) {
    var imgOpen by remember { mutableStateOf(false) }
    // 取色面板开在哪一边（day / night）；非空时整层换成「选择颜色」
    var pickSide by remember { mutableStateOf<String?>(null) }
    // 内置纸样那份设置不走 Compose 状态（存在 Prefs 里），进版号自己触发重画
    var ver by remember { mutableStateOf(0) }
    val stamp = ver
    fun put(k: String, v: String) {
        target.set(k, v)
        ver++
    }
    val night = remember(stamp, ReadThemes.version) { target.get("theme") == "night" }
    val dim = remember(stamp, ReadThemes.version) { target.get("bgDim").toFloatOrNull() ?: 0f }
    val paper = remember(target.paperHint) { Papers.byId(target.paperHint) }

    fun base(side: String): Color = if (side == "night") Color(paper.nightBg) else Color(paper.dayBg)
    fun colorOf(side: String): Color =
        colorOfHex(target.get(if (side == "night") "bgNightColor" else "bgDayColor")) ?: base(side)

    pickSide?.let { side ->
        ColorPickBody(
            p = p,
            side = side,
            initial = colorOf(side),
            bgImage = target.get(if (side == "night") "bgNight" else "bgDay"),
            onPick = { c ->
                target.set(if (side == "night") "bgNightColor" else "bgDayColor", hexOfColor(c))
            },
            onDone = { pickSide = null }
        )
        return
    }

    MdSheet(title = null, onDismiss = onClose, surface = p.sheet, handleColor = p.ink.copy(alpha = 0.22f)) {
        Column(Modifier.fillMaxWidth().heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
            Text(
                target.title, fontSize = 17.sp, fontWeight = FontWeight.Medium, color = p.ink,
                textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 4.dp)
            )
            // 五个动作：编辑=改名字；内置那几套不能删，删除按钮灰着
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ThemeAction("编辑", Icons.Outlined.Edit, p, Modifier.weight(1f)) { onRename(target) }
                ThemeAction("删除", Icons.Outlined.Delete, p, Modifier.weight(1f), enabled = !target.builtin) {
                    if (!target.builtin) onClose()
                }
                ThemeAction("恢复", Icons.Outlined.Refresh, p, Modifier.weight(1f)) { target.reset(); ver++ }
                ThemeAction("导入", Icons.Outlined.FileDownload, p, Modifier.weight(1f)) {
                    pickTextFile { f ->
                        if (f != null) {
                            val nt = ReadThemes.importText(f.text)
                            if (nt == null) AppLog.i("theme", "导入失败：不是悦听主题文件")
                            else onClose()
                        }
                    }
                }
                ThemeAction("导出", Icons.Outlined.FileUpload, p, Modifier.weight(1f)) {
                    saveTextFile("悦听主题-${target.title}.txt", target.export()) { ok ->
                        AppLog.i("theme", "导出「${target.title}」 = $ok")
                    }
                }
            }
            Spacer(Modifier.height(8.dp))

            // 背景颜色：左格是当前这一档的色块，右格是「切到另一档」的日月钮；切过去两格换位
            SheetCard(p) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("背景颜色", fontSize = 15.sp, color = p.ink, modifier = Modifier.weight(1f))
                    Row(
                        Modifier.clip(RoundedCornerShape(999.dp)).background(p.chip).padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!night) {
                            ColorDot(colorOf("day"), p) { pickSide = "day" }
                            ModeDot(Icons.Outlined.LightMode, p) { put("theme", "night") }
                        } else {
                            ModeDot(Icons.Outlined.DarkMode, p) { put("theme", "day") }
                            ColorDot(colorOf("night"), p) { pickSide = "night" }
                        }
                    }
                }
            }
            // 背景图片：点标题展开，白天 / 夜间各一格
            SheetCard(p) {
                Row(
                    Modifier.fillMaxWidth().clickable { imgOpen = !imgOpen }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("背景图片", fontSize = 15.sp, color = p.ink, modifier = Modifier.weight(1f))
                    Text(if (imgOpen) "︿" else "﹀", fontSize = 14.sp, color = p.sub)
                }
                if (imgOpen) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BgPickBox("白天", target.get("bgDay"), p, Modifier.weight(1f)) {
                            pickThemeImage("day") { path -> if (path != null) put("bgDay", path) }
                        }
                        BgPickBox("夜间", target.get("bgNight"), p, Modifier.weight(1f)) {
                            pickThemeImage("night") { path -> if (path != null) put("bgNight", path) }
                        }
                    }
                }
            }
            // 背景透明度：100 = 原图不遮，0 = 完全被纸色盖住（对应设置里的蒙版浓度）
            SheetCard(p) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("背景透明度", fontSize = 15.sp, color = p.ink, modifier = Modifier.weight(1f))
                    StepButton("－", p) {
                        put("bgDim", (((dim + 0.05f).coerceAtMost(0.95f)).toString()))
                    }
                    Text(
                        ((1f - dim) * 100f).roundToInt().toString(), fontSize = 14.sp, color = p.ink,
                        textAlign = TextAlign.Center, modifier = Modifier.width(52.dp)
                    )
                    StepButton("＋", p) {
                        put("bgDim", (((dim - 0.05f).coerceAtLeast(0f)).toString()))
                    }
                }
            }
            Spacer(Modifier.height(46.dp))
        }
    }
}

/* ── 取色面板：「选择颜色」——色板 + 明度/透明条 + 色值 + 历史/保存/吸色 ── */

@Composable
private fun ColorPickBody(
    p: MdsPalette,
    side: String,
    initial: Color,
    bgImage: String,
    onPick: (Color) -> Unit,
    onDone: () -> Unit
) {
    // 进面板时的色：主题设过就用它，没设过就用这套纸样的本底色
    var argb by remember { mutableStateOf(initial) }
    var text by remember { mutableStateOf(hexOfColor(initial)) }
    var showRecent by remember { mutableStateOf(false) }
    val recent = remember(showRecent) { PaperLook.recent() }

    fun put(c: Color) {
        argb = c
        text = hexOfColor(c)
        onPick(c)
    }

    MdSheet(title = null, onDismiss = onDone, surface = p.sheet, handleColor = p.ink.copy(alpha = 0.22f)) {
        Column(Modifier.fillMaxWidth().heightIn(max = 440.dp).verticalScroll(rememberScrollState()).padding(bottom = 4.dp)) {
            // 顶上三样：左 历史色、中 标题、右 保存（跟范例一样两颗圆钮夹一个标题）
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RoundIconBtn(Icons.Outlined.History, p, active = showRecent) { showRecent = !showRecent }
                Text(
                    "选择颜色", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = p.ink,
                    textAlign = TextAlign.Center, modifier = Modifier.weight(1f)
                )
                RoundIconBtn(Icons.Outlined.Save, p) {
                    PaperLook.remember(hexOfColor(argb))
                    showRecent = true
                }
            }
            if (showRecent && recent.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    recent.take(8).forEach { h ->
                        val c = colorOfHex(h) ?: Color.Transparent
                        Box(
                            Modifier.size(26.dp).clip(CircleShape).background(c)
                                .border(1.dp, p.ink.copy(alpha = 0.15f), CircleShape)
                                .clickable { put(c) }
                        )
                    }
                }
            }
            // 色板：12 列色相 × 6 行明度（第一行淡、往下逐级压深，照范例那块的观感）
            Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                for (r in 0 until 6) {
                    Row(Modifier.fillMaxWidth()) {
                        for (c in 0 until 12) {
                            val sat = if (r == 0) 0.22f else 1f
                            val v = if (r == 0) 1f else (1f - (r - 1) * 0.13f).coerceAtLeast(0.42f)
                            val col = hsvColor(c * 30f, sat, v, argb.alpha)
                            Box(
                                Modifier.weight(1f).height(30.dp)
                                    .background(col)
                                    .clickable { put(hsvColor(c * 30f, sat, v, argb.alpha)) }
                            )
                        }
                    }
                }
            }
            // 明度/透明条：棋盘格打底，左透右实；拖动或点都改 alpha
            var barW by remember { mutableStateOf(1f) }
            Box(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
                    .height(26.dp).clip(RoundedCornerShape(999.dp))
                    .pointerInput(Unit) {
                        detectTapGestures { o -> barW = size.width.toFloat(); put(argb.copy(alpha = (o.x / barW).coerceIn(0f, 1f))) }
                    }
                    .pointerInput(Unit) {
                        detectDragGestures { ch, _ ->
                            ch.consume()
                            put(argb.copy(alpha = ((ch.position.x / size.width.toFloat())).coerceIn(0f, 1f)))
                        }
                    }
            ) {
                Canvas(Modifier.fillMaxWidth().height(26.dp)) {
                    barW = size.width
                    val cell = 8.dp.toPx()
                    var y = 0f
                    var row = 0
                    while (y < size.height) {
                        var x = 0f
                        var col = 0
                        while (x < size.width) {
                            drawRect(
                                color = if ((row + col) % 2 == 0) Color(0xFFE9E9E9) else Color(0xFFBFBFBF),
                                topLeft = Offset(x, y), size = androidx.compose.ui.geometry.Size(cell, cell)
                            )
                            x += cell; col++
                        }
                        y += cell; row++
                    }
                    drawRect(
                        brush = Brush.horizontalGradient(
                            listOf(argb.copy(alpha = 0f), argb.copy(alpha = 1f))
                        )
                    )
                }
            }
            // 色值：左边预览方块（带吸管），右边输入框显示 #AARRGGBB
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)).background(argb)
                        .border(1.dp, p.ink.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
                        .clickable {
                            // 吸色：有背景图就从图中间取一个像素，没有就记一条日志
                            val bmp: ImageBitmap? = if (bgImage.isBlank()) null else loadImageAt(bgImage)
                            if (bmp == null) AppLog.i("color", "吸色：这套主题没有背景图")
                            else {
                                val px = bmp.toPixelMap()[bmp.width / 2, bmp.height / 2]
                                if (px.alpha > 0.02f) put(px.copy(alpha = argb.alpha))
                                AppLog.i("color", "吸色 → ${hexOfColor(px)}")
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.Colorize, "吸色", tint = if (argb.luminance() > 0.55f) Color(0xFF333333) else Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(p.chip)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("色值", fontSize = 11.sp, color = p.sub, modifier = Modifier.weight(1f))
                        // 历史色：把上一档的色存进来，方便两档来回切
                        Text(
                            if (side == "night") "存为夜间色" else "存为白天色", fontSize = 11.sp,
                            color = p.sub, modifier = Modifier.clickable { PaperLook.remember(text) }
                        )
                    }
                    BasicTextField(
                        value = text,
                        onValueChange = { v ->
                            text = v
                            colorOfHex(v)?.let { argb = it; onPick(it) }
                        },
                        singleLine = true,
                        textStyle = TextStyle(fontSize = 14.sp, color = p.ink),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(p.accent),
                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

/* ── 小零件 ───────────────────────────────────────────── */

private fun hsvColor(h: Float, s: Float, v: Float, a: Float): Color {
    val hp = (h % 360f) / 60f
    val c = v * s
    val x = c * (1f - abs(hp % 2f - 1f))
    val (r1, g1, b1) = when (hp.toInt().coerceIn(0, 5)) {
        0 -> Triple(c, x, 0f)
        1 -> Triple(x, c, 0f)
        2 -> Triple(0f, c, x)
        3 -> Triple(0f, x, c)
        4 -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    val m = v - c
    return Color(r1 + m, g1 + m, b1 + m, a)
}

@Composable
private fun RoundIconBtn(icon: ImageVector, p: MdsPalette, active: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.size(34.dp).clip(CircleShape)
            .background(if (active) p.accent.copy(alpha = 0.16f) else p.chip)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, null, tint = p.ink, modifier = Modifier.size(18.dp)) }
}

/** 当前这一档的底色圆点：点它开取色面板 */
@Composable
private fun ColorDot(c: Color, p: MdsPalette, onClick: () -> Unit) {
    Box(
        Modifier.size(34.dp, 26.dp).clip(RoundedCornerShape(999.dp)).background(p.card)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.size(20.dp).clip(CircleShape).background(c)
                .border(1.dp, p.ink.copy(alpha = 0.12f), CircleShape)
        )
    }
}

/** 「切到另一档」的日月钮 */
@Composable
private fun ModeDot(icon: ImageVector, p: MdsPalette, onClick: () -> Unit) {
    Box(
        Modifier.size(34.dp, 26.dp).clip(RoundedCornerShape(999.dp)).background(p.card)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, null, tint = p.ink, modifier = Modifier.size(16.dp)) }
}

@Composable
private fun ThemeAction(
    label: String,
    icon: ImageVector,
    p: MdsPalette,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Column(
        modifier.height(46.dp).clip(RoundedCornerShape(14.dp)).background(p.card)
            .border(1.dp, p.ink.copy(alpha = 0.05f), RoundedCornerShape(14.dp))
            .clickable(enabled = enabled) { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            icon, label,
            tint = if (enabled) p.ink else p.ink.copy(alpha = 0.28f),
            modifier = Modifier.size(19.dp)
        )
        Spacer(Modifier.height(4.dp))
        Text(label, fontSize = 10.5.sp, color = if (enabled) p.ink else p.ink.copy(alpha = 0.28f))
    }
}

@Composable
private fun SheetCard(p: MdsPalette, content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 1.dp)
            .clip(RoundedCornerShape(16.dp)).background(p.card)
    ) { Column(Modifier.fillMaxWidth()) { content() } }
}

@Composable
private fun BgPickBox(label: String, path: String, p: MdsPalette, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(72.dp).clip(RoundedCornerShape(12.dp)).background(p.chip)
            .clickable { onClick() }.padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, fontSize = 13.sp, color = p.ink, modifier = Modifier.weight(1f))
            Text(if (path.isBlank()) "＋" else "换", fontSize = 15.sp, color = p.sub)
        }
    }
}

@Composable
private fun StepButton(text: String, p: MdsPalette, onClick: () -> Unit) {
    Box(
        Modifier.size(34.dp).clip(CircleShape).background(p.chip)
            .border(1.dp, p.ink.copy(alpha = 0.10f), CircleShape).clickable { onClick() },
        contentAlignment = Alignment.Center
    ) { Text(text, fontSize = 15.sp, color = p.ink) }
}
