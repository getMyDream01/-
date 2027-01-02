package com.king.novels

import kotlinx.coroutines.launch
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CropFree
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.RemoveRedEye
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material.icons.filled.Check
import kotlin.math.roundToInt

/* ────────────────────────────────────────────────────────────────
   阅读界面（阅读设置）—— 结构、控件形态、配色按参考项目 legado-with-MD3 重排：
   · 每个设置项 = 一张独立 12dp 圆角白卡，行高 56dp，标题在左、控件在右
   · 滑块 = 行尾胶囊 [− 值 +]，点行展开滑块（参考 TinySliderSettingItem）
   · 开关 = 行尾 M3 胶囊开关（参考 TinySwitchSettingItem）
   · 下拉 = 行尾当前值 + ›，点行展开选项胶囊（参考 AppChoiceDropdown）
   · 分组 = 小号灰字 SectionTitle（参考 SectionTitle）
   业务字段仍走 ReaderSettings；参考项目里我们没有对应字段的项一律不造。
   ──────────────────────────────────────────────────────────────── */

internal class MdsPalette(
    val sheet: Color,
    val card: Color,
    val ink: Color,
    val sub: Color,
    val accent: Color,
    val onAccent: Color,
    val chip: Color,
    val onChip: Color,
    val track: Color,
    val pillBg: Color,
    val pillSel: Color
)

private fun mdsPalette(night: Boolean): MdsPalette = if (night) {
    MdsPalette(
        sheet = Color(0xFF17140F), card = Color(0xFF221E18),
        ink = Color(0xFFEFE8DE), sub = Color(0xFF9E9486),
        accent = Color(0xFFC6705A), onAccent = Color(0xFF2A120A),
        chip = Color(0xFF2C2822), onChip = Color(0xFFDDD4C7),
        track = Color(0xFF3C4553), pillBg = Color(0xFF26221C), pillSel = Color(0xFF37312A)
    )
} else {
    MdsPalette(
        sheet = Color(0xFFF1ECE3), card = Color(0xFFFFFFFF),
        ink = Color(0xFF2B2925), sub = Color(0xFF8C8476),
        accent = Color(0xFFB4462F), onAccent = Color(0xFFFFFFFF),
        chip = Color(0xFFF2ECE2), onChip = Color(0xFF39393B),
        track = Color(0xFFE7DED0), pillBg = Color(0xFFEBE6DC), pillSel = Color(0xFFFFFFFF)
    )
}

/* ── 卡片与行 ─────────────────────────────────────────── */

@Composable
private fun MCard(p: MdsPalette, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier.fillMaxWidth().padding(bottom = 6.dp)
            .clip(RoundedCornerShape(12.dp)).background(p.card)
    ) { content() }
}

@Composable
private fun MSectionTitle(text: String, p: MdsPalette) {
    Text(
        text, fontSize = 12.sp, color = p.sub, fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 6.dp)
    )
}

@Composable
private fun MRow(
    title: String,
    p: MdsPalette,
    desc: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {}
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = p.ink)
            if (desc != null) Text(desc, fontSize = 11.sp, color = p.sub, modifier = Modifier.padding(top = 1.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            trailing()
        }
    }
}

@Composable
private fun MNudge(text: String, p: MdsPalette, onClick: () -> Unit) {
    Box(
        Modifier.size(26.dp).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(text, fontSize = 15.sp, color = p.ink) }
}

/** 滑块行：行尾 [− 值 +]，点行展开滑块；lead 是行首的方向小箭头（边上距页用 ↑↓←→） */
@Composable
private fun MSlider(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueText: String,
    p: MdsPalette,
    step: Float = 1f,
    lead: String? = null,
    onChange: (Float) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    // 拖动中的临时值：数字和滑块先跟手，落盘与整章重排交给节流
    var dragNow by remember { mutableStateOf<Float?>(null) }
    var lastPush by remember { mutableStateOf(0L) }
    MCard(p) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().height(56.dp).clickable { open = !open }.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (lead != null) {
                    Text(lead, fontSize = 14.sp, color = p.sub, modifier = Modifier.padding(end = 8.dp))
                }
                Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = p.ink, modifier = Modifier.weight(1f))
                Row(
                    Modifier.clip(RoundedCornerShape(999.dp)).background(p.chip).padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MNudge("−", p) { onChange((value - step).coerceAtLeast(range.start)) }
                    Text(
                        dragNow?.let { it.roundToInt().toString() } ?: valueText,
                        fontSize = 13.sp, color = p.ink,
                        textAlign = TextAlign.Center, modifier = Modifier.widthIn(min = 40.dp)
                    )
                    MNudge("+", p) { onChange((value + step).coerceAtMost(range.endInclusive)) }
                }
            }
            if (open) {
                // 拖动期间只在本地跟手，按节流推给外层：每推一次都要落盘 + 整章重排 + 重画，
                // 每个手势事件都推会把滑块拖成一跳一格（以前就是这样）。
                val shown = dragNow ?: value
                Box(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 10.dp)) {
                    Slider(
                        value = shown.coerceIn(range.start, range.endInclusive),
                        onValueChange = { v ->
                            dragNow = v
                            val now = System.currentTimeMillis()
                            if (now - lastPush >= 160) { lastPush = now; onChange(v) }
                        },
                        onValueChangeFinished = {
                            dragNow?.let { onChange(it) }
                            dragNow = null
                        },
                        valueRange = range,
                        colors = SliderDefaults.colors(
                            thumbColor = p.accent,
                            activeTrackColor = p.accent,
                            inactiveTrackColor = p.track,
                            activeTickColor = Color.Transparent,
                            inactiveTickColor = Color.Transparent
                        ),
                        modifier = Modifier.fillMaxWidth().height(34.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MSwitch(title: String, checked: Boolean, p: MdsPalette, desc: String? = null, onChange: (Boolean) -> Unit) {
    MRow(title, p, desc = desc, onClick = { onChange(!checked) }) {
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = p.accent,
                uncheckedThumbColor = Color(0xFFC7C2BA),
                uncheckedTrackColor = p.track,
                uncheckedBorderColor = p.ink.copy(alpha = 0.28f)
            )
        )
    }
}

/** 下拉行：行尾 当前值 + ›，点行展开胶囊选项 */
@Composable
private fun MChoice(title: String, items: List<String>, index: Int, p: MdsPalette, perRow: Int = 3, onSelect: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    MCard(p) {
        Column(Modifier.fillMaxWidth()) {
            MRow(title, p, onClick = { open = !open }) {
                Text(items.getOrElse(index) { "" }, fontSize = 12.sp, color = p.sub)
                Text("›", fontSize = 17.sp, color = p.sub)
            }
            if (open) {
                Box(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
                    MdsChips(items, index, p, perRow) { onSelect(it); open = false }
                }
            }
        }
    }
}

@Composable
private fun MEntry(title: String, p: MdsPalette, value: String = "", onClick: () -> Unit) {
    MRow(title, p, onClick = onClick) {
        if (value.isNotEmpty()) Text(value, fontSize = 12.sp, color = p.sub)
        Text("›", fontSize = 17.sp, color = p.sub)
    }
}

/** 翻页动画可选方式（已并入 iOS / Google 仿真变体，不再单列） */
private val animModes = listOf("cover", "slide", "flip", "parallax", "scroll", "fade", "none")

/**
 * 点「翻页动画」行直接从该行位置浮出竖向选项卡（参考 Legado 下拉）：
 * 每项一行，当前项打勾；点浮层外面即关闭，不再进二级页。
 */
@Composable
private fun MAnimMenu(p: MdsPalette, current: String, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    DropdownMenu(
        expanded = true,
        onDismissRequest = onDismiss,
        offset = DpOffset(0.dp, (-8).dp),
        shape = RoundedCornerShape(16.dp),
        containerColor = p.card,
        shadowElevation = 4.dp,
    ) {
        Column(Modifier.width(220.dp)) {
            animModes.forEachIndexed { i, key ->
                val on = current == key
                if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(p.chip))
                Row(
                    Modifier.fillMaxWidth().height(50.dp)
                        .clickable { onPick(key) }
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        pagemodeName(key), fontSize = 15.sp, color = p.ink,
                        maxLines = 1, modifier = Modifier.weight(1f)
                    )
                    if (on) Icon(Icons.Default.Check, contentDescription = null, tint = p.accent, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun MStepper(title: String, value: String, unit: String, p: MdsPalette, onMinus: () -> Unit, onPlus: () -> Unit) {
    MCard(p) {
        Row(
            Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = p.ink, modifier = Modifier.weight(1f))
            Row(
                Modifier.clip(RoundedCornerShape(999.dp)).background(p.chip).padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MNudge("−", p, onMinus)
                Text(value, fontSize = 13.sp, color = p.ink, textAlign = TextAlign.Center, modifier = Modifier.widthIn(min = 40.dp))
                MNudge("+", p, onPlus)
            }
            if (unit.isNotEmpty()) Text(unit, fontSize = 11.sp, color = p.sub, modifier = Modifier.padding(start = 6.dp))
        }
    }
}

@Composable
private fun MdsChip(text: String, selected: Boolean, p: MdsPalette, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(999.dp))
            .background(if (selected) p.accent else p.chip)
            .clickable(onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 9.dp)
    ) { Text(text, fontSize = 13.sp, color = if (selected) p.onAccent else p.onChip) }
}

@Composable
private fun MdsChips(items: List<String>, index: Int, p: MdsPalette, perRow: Int = 3, onSelect: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.indices.toList().chunked(perRow).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { i -> MdsChip(items[i], i == index, p) { onSelect(i) } }
            }
        }
    }
}

@Composable
private fun MdsSquare(text: String, p: MdsPalette, onClick: () -> Unit) {
    Box(
        Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)).background(p.card).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(text, fontSize = 15.sp, color = p.ink, fontFamily = Jin.serif) }
}

/** 同尺寸的图标按钮：菜单里能画成图标的就别再摆一个字当图标 */
@Composable
private fun MdsSquareIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, p: MdsPalette, onClick: () -> Unit) {
    Box(
        Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)).background(p.card).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, contentDescription = null, tint = p.ink, modifier = Modifier.size(22.dp)) }
}

@Composable
private fun MdsRound(text: String, p: MdsPalette, selected: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.size(34.dp).clip(CircleShape)
            .background(if (selected) p.accent else p.chip)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(text, fontSize = 13.sp, color = if (selected) p.onAccent else p.ink) }
}

@Composable
private fun MdsRoundIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector, p: MdsPalette,
    selected: Boolean = false, onClick: () -> Unit
) {
    Box(
        Modifier.size(34.dp).clip(CircleShape)
            .background(if (selected) p.accent else p.chip)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, contentDescription = null, tint = if (selected) p.onAccent else p.ink, modifier = Modifier.size(17.dp)) }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun MdsStyleCard(
    paper: Papers.P,
    theme: String,
    selected: Boolean,
    p: MdsPalette,
    onClick: () -> Unit,
    onLong: () -> Unit
) {
    val night = Papers.isNight(theme)
    val bg = if (night) Color(paper.nightBg) else Color(paper.dayBg)
    val fg = if (night) Color(paper.nightInk) else Color(paper.dayInk)
    Box(
        Modifier.width(44.dp).height(56.dp).clip(RoundedCornerShape(8.dp))
            .background(bg)
            .then(if (selected) Modifier.border(1.dp, p.accent, RoundedCornerShape(8.dp)) else Modifier)
            // 用 combinedClickable 而不是 pointerInput+detectTapGestures：
            // 后者在横向滚动的行里点一下常常被滚动容器吃掉，只留长按能响应
            .combinedClickable(onClick = onClick, onLongClick = onLong)
    ) {
        Text(
            PaperLook.nameOf(paper.id), fontSize = 10.sp, color = fg, textAlign = TextAlign.Center,
            maxLines = 2,
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 3.dp)
        )
    }
}

/**
 * 自定义主题的一格：底色 = 这条主题自己的纸色。
 * 底色不跟当前设置走，所以一眼能看出这是「另一套」而不是纸色预设。
 * 点 = 整套设置换上；长按 = 重命名 / 用当前设置更新 / 删除。
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun MdsThemeCard(
    t: ReadThemes.T,
    active: Boolean,
    p: MdsPalette,
    onTap: () -> Unit,
    onLong: () -> Unit
) {
    val night = ReadThemes.themeOf(t.data) == "night"
    val pp = Papers.byId(ReadThemes.paperOf(t.data))
    val paper = if (night) Color(pp.nightBg) else Color(pp.dayBg)
    val ink = if (night) Color(pp.nightInk) else Color(pp.dayInk)
    // 带底图的主题直接把那张纸底缩成缩略图：一眼能看出这套是"带图"的，不用点进去试
    val bgPath = ReadThemes.getOf(t, if (night) "bgNight" else "bgDay")
    val bmp = remember(bgPath) { if (bgPath.isBlank()) null else loadImageAt(bgPath) }
    Box(
        Modifier.width(44.dp).height(56.dp).clip(RoundedCornerShape(8.dp))
            .background(paper)
            .then(if (active) Modifier.border(1.dp, p.accent, RoundedCornerShape(8.dp)) else Modifier)
            .combinedClickable(onClick = onTap, onLongClick = onLong)
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp, contentDescription = t.name,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
        }
        // 名称与内置纸样格一致：句中居中、用纸样墨色，不压半透明暗条/白字
        Text(
            t.name, fontSize = 10.sp, color = ink, textAlign = TextAlign.Center, maxLines = 2,
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 3.dp)
        )
    }
}

/** 新增/重命名主题的输入窗：一个输入框 + 取消/确定，不做标题栏和说明小字 */
@Composable
private fun ThemeNameDialog(
    title: String,
    initial: String,
    p: MdsPalette,
    onCancel: () -> Unit,
    onOk: (String) -> Unit
) {
    var text by remember { mutableStateOf(initial) }
    Dialog(onDismissRequest = onCancel, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxWidth(0.82f).clip(RoundedCornerShape(20.dp)).background(p.sheet)
                .padding(horizontal = 18.dp, vertical = 16.dp)
        ) {
            Text(title, fontSize = 16.sp, color = p.ink)
            Spacer(Modifier.height(12.dp))
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(p.chip)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                BasicTextField(
                    value = text, onValueChange = { text = it },
                    textStyle = TextStyle(fontSize = 15.sp, color = p.ink),
                    singleLine = true,
                    cursorBrush = SolidColor(p.accent),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Text(
                    "取消", fontSize = 14.sp, color = p.sub,
                    modifier = Modifier.clickable(onClick = onCancel).padding(horizontal = 12.dp, vertical = 6.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "确定", fontSize = 14.sp, color = p.accent, fontWeight = FontWeight.Medium,
                    modifier = Modifier.clickable { onOk(text) }.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

/** 长按一条主题出来的小菜单：重命名 / 用当前设置更新 / 删除 */
@Composable
private fun ThemeActionsDialog(
    t: ReadThemes.T,
    p: MdsPalette,
    editing: Boolean,
    onCancel: () -> Unit,
    onEdit: () -> Unit,
    onRename: () -> Unit,
    onRefresh: () -> Unit,
    onDelete: () -> Unit
) {
    Dialog(onDismissRequest = onCancel, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxWidth(0.82f).clip(RoundedCornerShape(20.dp)).background(p.sheet)
                .padding(vertical = 6.dp)
        ) {
            Text(
                t.name, fontSize = 15.sp, color = p.ink,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
            )
            listOf(
                (if (editing) "结束编辑" else "编辑这套主题") to onEdit,
                "重命名" to onRename,
                "用当前设置更新" to onRefresh
            ).plus(
                // 预置主题不许删，这一行就不出现（摆一行点了没反应等于假按钮）
                if (ReadThemes.isPreset(t.id)) emptyList() else listOf("删除" to onDelete)
            ).forEach { (label, action) ->
                Text(
                    label, fontSize = 15.sp, color = if (label == "删除") p.accent else p.ink,
                    modifier = Modifier.fillMaxWidth()
                        .clickable { action() }
                        .padding(horizontal = 18.dp, vertical = 13.dp)
                )
            }
        }
    }
}

@Composable
private fun MdsPillTabs(labels: List<String>, index: Int, p: MdsPalette, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(999.dp)).background(p.pillBg).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        labels.forEachIndexed { i, s ->
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(999.dp))
                    .background(if (i == index) p.pillSel else Color.Transparent)
                    .clickable { onSelect(i) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(s, fontSize = 14.sp,
                    color = if (i == index) p.ink else p.sub,
                    fontWeight = if (i == index) FontWeight.Medium else FontWeight.Normal)
            }
        }
    }
}

/* ── 主面板 ───────────────────────────────────────────── */

private val subTitles = mapOf(
    "margin" to "边距",
    "hf" to "页眉 · 页脚",
    "info" to "排版"
)

@Composable
fun SettingsSheet(settings: ReaderSettings, onDismiss: () -> Unit, onChange: (ReaderSettings) -> Unit) {
    val night = settings.theme == "night"
    val p = mdsPalette(night)
    var tab by remember { mutableStateOf(0) }
    var sub by remember { mutableStateOf<String?>(null) }
    var showLog by remember { mutableStateOf(false) }
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 4 })
    val pageHeights = remember { mutableStateMapOf<Int, Int>() }
    val animatedHeight by rememberPagerAnimatedHeight(pagerState, pageHeights)
    LaunchedEffect(pagerState.currentPage) { tab = pagerState.currentPage }
    val scope = rememberCoroutineScope()
    PlatformBackHandler(enabled = sub != null || showLog) {
        if (showLog) showLog = false else sub = null
    }
    val open: (String) -> Unit = { sub = it }
    // 正在编辑某条主题时：面板里改的每一项都立刻写回那条主题（范例：长按主题即进配置）
    val applyAll: (ReaderSettings) -> Unit = { ns ->
        onChange(ns)
        val eid = ReadThemes.editingId
        if (eid.isNotBlank()) ReadThemes.refresh(eid)
    }
    // 面板浮起时不压暗正文（调边距要看得到纸面变化），阅读页顶栏底栏同时退场
    SideEffect { ReaderPanel.open = true; ReaderPanel.sub = sub }
    DisposableEffect(Unit) {
        onDispose { ReaderPanel.open = false; ReaderPanel.sub = null }
    }
    Box(
        Modifier.fillMaxSize().clickable(
            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
            indication = null
        ) {
            // 点面板外面的空白：先退回上一级，已经在最外层就直接关掉。
            // 阅读页里的面板不要遮罩、也不要点不动，点空白就是「关掉这个弹窗」
            if (sub != null) sub = null else onDismiss()
        }
    ) {
        BoxWithConstraints(
            Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 26.dp),
            // 边距面板摆屏幕正中：上下两头都露出来，调上下边距/页脚时才看得见效果
            contentAlignment = if (sub == "margin") Alignment.Center else Alignment.BottomCenter
        ) {
            val boxH = maxHeight * if (sub == "margin") 0.62f else 0.68f
            Column(
                Modifier.fillMaxWidth().heightIn(max = boxH)
                    // 面板贴在屏幕左右边缘时，滑块起点会落进系统「侧边返回」手势区：
                    // 用户从最左端向右拖滑块会被系统当成返回，面板直接被退回上一级。
                    // 把面板区域的系统手势排除掉，滑块从 0 往外拖才拖得动。
                    .systemGestureExclusion()
                    .clip(RoundedCornerShape(22.dp)).background(p.sheet)
                    // 面板自己吃掉点击：只有点在面板外面的空白才算「关掉弹窗」
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null
                    ) { }
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(38.dp).clip(CircleShape).background(p.pillBg)
                            .clickable { if (sub != null) sub = null else onDismiss() },
                        contentAlignment = Alignment.Center
                    ) { Text("‹", fontSize = 20.sp, color = p.ink) }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Text(
                            sub?.let { subTitles[it] ?: "阅读界面" } ?: "阅读界面",
                            fontSize = 19.sp, color = p.ink, fontFamily = Jin.serif, fontWeight = FontWeight.Medium
                        )
                    }
                    // 占位，保持标题居中与左侧返回钮对称
                    Box(Modifier.size(38.dp))
                }

                Box(Modifier.weight(1f, fill = false)) {
                    when (sub) {
                        null -> HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxWidth().clipToBounds().pagerHeight(animatedHeight)
                        ) { page ->
                            Box(
                                Modifier.fillMaxWidth()
                                    .onSizeChanged { pageHeights[page] = it.height }
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 14.dp)
                            ) {
                                when (page) {
                                    0 -> GlobalPage(p, settings, applyAll, open)
                                    1 -> MenuPage(p, settings, applyAll)
                                    2 -> InfoPage(p, settings, applyAll, open)
                                    else -> MorePage(p, settings, applyAll, open) { showLog = true }
                                }
                            }
                        }
                        else -> Box(
                            Modifier.fillMaxWidth().heightIn(max = boxH)
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 14.dp)
                        ) {
                            when (sub) {
                                "margin" -> MarginPage(p, settings, applyAll)
                                "hf" -> HfPage(p, settings, applyAll)
                                "info" -> InfoPage(p, settings, applyAll, open)
                                else -> {}
                            }
                        }
                    }
                }

                if (sub == null) {
                    Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
                        MdsPillTabs(listOf("全局", "菜单", "信息", "更多"), tab, p) {
                            scope.launch { pagerState.animateScrollToPage(it) }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
        if (showLog) LogDialog(settings.theme) { showLog = false }
    }
}

/* ── 一级页：全局 ─────────────────────────────────────── */

@Composable
private fun GlobalPage(p: MdsPalette, s: ReaderSettings, onChange: (ReaderSettings) -> Unit, open: (String) -> Unit) {
    val night = s.theme == "night"
    // 主题（参考项目的「阅读主题」）：一条主题 = 整套阅读设置的一次快照
    val themes = remember(ReadThemes.version) { ReadThemes.list() }
    var askNew by remember { mutableStateOf(false) }
    var askRename by remember { mutableStateOf<ThemeTarget?>(null) }
    var actions by remember { mutableStateOf<ThemeTarget?>(null) }
    var animMenu by remember { mutableStateOf(false) }
    // 新主题的默认名字按现有条数往后排，省得每次都要自己起
    val defaultName = "主题 " + (themes.size + 1)

    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
            Box(Modifier.weight(1f)) {
                MSlider("字号", s.fontSize, 14f..30f, s.fontSize.roundToInt().toString(), p) {
                    onChange(s.copy(fontSize = it))
                }
            }
            MdsSquareIcon(Icons.Outlined.TextFields, p) { open("info") }
        }
        MCard(p) {
            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("背景样式", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = p.ink)
                        val eid = ReadThemes.editingId
                        if (eid.isNotBlank()) {
                            val en = themes.firstOrNull { it.id == eid }?.name.orEmpty()
                            Text(
                                "正在编辑「$en」· 下面改的字号/边距/页眉页脚都会存进这套主题",
                                fontSize = 9.5.sp, color = p.accent, maxLines = 2
                            )
                        }
                    }
                    // 白天 / 夜间切换：从面板头部挪到小眼睛左边，同一行右侧
                    MdsRoundIcon(
                        if (night) Icons.Outlined.LightMode else Icons.Outlined.DarkMode, p
                    ) { onChange(s.copy(theme = if (night) "day" else "night")) }
                    MdsRoundIcon(Icons.Outlined.RemoveRedEye, p, selected = s.eyeCare) { onChange(s.copy(eyeCare = !s.eyeCare)) }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // 第一格「默认主题」：没有背景图、没有自定义色的那一套（照范例宫格首格）
                    val defOn = ReadThemes.activeId.isBlank() && Papers.id == "suzhi" &&
                        s.bgDay.isBlank() && s.bgNight.isBlank() &&
                        s.bgDayColor.isBlank() && s.bgNightColor.isBlank()
                    Box(
                        Modifier.width(40.dp).height(56.dp).clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFFF2F2F2))
                            .then(if (defOn) Modifier.border(1.dp, p.accent, RoundedCornerShape(8.dp)) else Modifier)
                            .clickable {
                                // 默认：素纸 + 清掉背景图/自定义底色/蒙版，回到出厂外观
                                ReadThemes.markActive("")
                                ReadThemes.endEdit()
                                Papers.choose("suzhi")
                                onChange(
                                    loadSettings().copy(
                                        theme = "day", bgDay = "", bgNight = "", bgGreen = "", bgSepia = "",
                                        bgDayColor = "", bgNightColor = "", bgDim = 0f, bgGray = 0f
                                    )
                                )
                                AppLog.i("theme", "回到默认主题")
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            androidx.compose.foundation.Canvas(Modifier.size(18.dp)) {
                                val cell = size.width / 2f
                                for (r in 0 until 2) for (c in 0 until 2) {
                                    drawRect(
                                        color = Color(0xFF4A4A4A),
                                        topLeft = Offset(c * cell + 1.5f, r * cell + 1.5f),
                                        size = androidx.compose.ui.geometry.Size(cell - 3f, cell - 3f)
                                    )
                                }
                            }
                            Spacer(Modifier.height(3.dp))
                            Text("默认", fontSize = 9.sp, color = Color(0xFF4A4A4A))
                        }
                    }
                    // 内置纸样：只换纸底与墨色，排版不动；长按进去改这套的底色/背景图。
                    // 素纸不列 —— 它就是第一格「默认」，两格同色同一套会同时高亮、名字还重
                    Papers.all.filter { it.id != "suzhi" }.forEach { pp ->
                        MdsStyleCard(
                            pp, s.theme,
                            Papers.id == pp.id && ReadThemes.activeId.isBlank(), p,
                            onClick = {
                                ReadThemes.markActive("")
                                ReadThemes.endEdit()
                                Papers.choose(pp.id)
                            },
                            onLong = { actions = paperTarget(pp, onChange) }
                        )
                    }
                    // 自定义主题：点 = 整套设置换上；长按 = 那一层（编辑名/删/恢复/导入/导出 + 背景）
                    themes.forEach { t ->
                        MdsThemeCard(
                            t = t,
                            active = ReadThemes.activeId == t.id,
                            p = p,
                            onTap = {
                                AppLog.i("theme", "应用主题「${t.name}」")
                                ReadThemes.endEdit()
                                onChange(ReadThemes.apply(t))
                            },
                            onLong = { actions = themeTarget(t, onChange) }
                        )
                    }
                    // 空白的＋：把当前这套设置存成一条新主题，起个名字
                    Box(
                        Modifier.size(40.dp, 56.dp).clip(RoundedCornerShape(8.dp))
                            .background(p.chip).border(1.dp, p.accent.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                            .clickable { askNew = true },
                        contentAlignment = Alignment.Center
                    ) { Text("＋", fontSize = 16.sp, color = p.ink) }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                MEntry("翻页动画", p, pagemodeName(s.pageMode)) { animMenu = true }
                if (animMenu) {
                    MAnimMenu(p, current = s.pageMode, onDismiss = { animMenu = false }) { key ->
                        onChange(s.copy(pageMode = key))
                        animMenu = false
                    }
                }
            }
            MdsSquareIcon(Icons.Outlined.Speed, p) { animMenu = true }
            MdsSquareIcon(Icons.Outlined.CropFree, p) { open("margin") }
        }
    }

    if (askNew) {
        ThemeNameDialog(
            title = "新增主题", initial = defaultName, p = p,
            onCancel = { askNew = false },
            onOk = { name ->
                val data = ReadThemes.snapshot()
                val t = ReadThemes.add(name, data)
                askNew = false
                onChange(ReadThemes.apply(t))
                // 新建完直接进编辑态：接着调字号、边距、页眉页脚都算这条主题的
                ReadThemes.edit(t.id)
            }
        )
    }
    askRename?.let { t ->
        ThemeNameDialog(
            title = "重命名主题", initial = t.title, p = p,
            onCancel = { askRename = null },
            onOk = { name -> t.rename(name); askRename = null }
        )
    }
    actions?.let { t ->
        // 长按主题 → 那一层（照范例）：名字 + 编辑(改名)/删除(内置灰置)/恢复/导入/导出 + 背景那几项
        ThemeSheet(
            target = t, p = p,
            onRename = { tt -> actions = null; askRename = tt },
            onClose = { actions = null }
        )
    }
}

/* ── 一级页：菜单（翻页控制） ─────────────────────────── */

@Composable
private fun MenuPage(p: MdsPalette, s: ReaderSettings, onChange: (ReaderSettings) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        MSectionTitle("翻页控制", p)
        MSwitch("音量键翻页", s.volumeTurn, p) { onChange(s.copy(volumeTurn = it)) }
        MSwitch("跟手翻页", s.followFinger, p) { onChange(s.copy(followFinger = it)) }
        MSwitch("上下翻页按钮", s.navButtons, p) { onChange(s.copy(navButtons = it)) }
        MSlider("点击热区", s.hotZone, 0.1f..0.5f, "${(s.hotZone * 100).roundToInt()}%", p, step = 0.02f) {
            onChange(s.copy(hotZone = it))
        }
        MSlider("滑动距离", s.turnSlop, 12f..60f, "${s.turnSlop.roundToInt()}px", p, step = 1f) {
            onChange(s.copy(turnSlop = it))
        }
        MSlider("动画速度", s.animScale, 0.6f..1.4f, round1(s.animScale), p, step = 0.1f) {
            onChange(s.copy(animScale = it))
        }
    }
}

/* ── 一级页：信息（正文 / 标题） ──────────────────────── */

@Composable
private fun InfoPage(p: MdsPalette, s: ReaderSettings, onChange: (ReaderSettings) -> Unit, open: (String) -> Unit) {
    var seg by remember { mutableStateOf(0) }
    var fontSheet by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        if (fontSheet) {
            FontPickerSheet(
                p = p, current = s.fontFamily,
                onDismiss = { fontSheet = false },
                onPick = { key -> onChange(s.copy(fontFamily = key)); fontSheet = false }
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            MdsPillTabs(listOf("正文", "标题"), seg, p, Modifier.weight(1f)) { seg = it }
            MdsSquareIcon(Icons.Outlined.CropFree, p) { open("margin") }
        }
        Spacer(Modifier.height(8.dp))
        if (seg == 0) {
            val weights = listOf("light", "normal", "bold")
            val weightNames = listOf("细", "常规", "中黑")
            val colorKeys = listOf("ink", "gray", "brown", "green", "blue")
            val colorNames = listOf("墨色", "灰", "棕", "绿", "靛")
            MSectionTitle("字形", p)
            // 字体不再摊成一排小胶囊：点开是一张「选择字体」弹窗，里面搜索 + 两列大卡，
            // 每张卡用它自己的字体写自己的名字，选中打勾（照范例的字体弹窗）
            MEntry("字体", p, fontDisplayName(s.fontFamily)) { fontSheet = true }
            MSwitch("斜体", s.bodyItalic, p) { onChange(s.copy(bodyItalic = it)) }
            MChoice("字重", weightNames, weights.indexOf(s.fontWeight).coerceAtLeast(0), p, 3) {
                onChange(s.copy(fontWeight = weights[it]))
            }
            MChoice("正文颜色", colorNames, colorKeys.indexOf(s.bodyColor).coerceAtLeast(0), p, 5) {
                onChange(s.copy(bodyColor = colorKeys[it]))
            }
            MSectionTitle("字号与间距", p)
            MSlider("字号", s.fontSize, 14f..30f, s.fontSize.roundToInt().toString(), p) { onChange(s.copy(fontSize = it)) }
            MSlider("行距", s.lineHeight, 1.4f..2.4f, round1(s.lineHeight), p, step = 0.1f) { onChange(s.copy(lineHeight = it)) }
            MSlider("字距", s.letterGap, -2f..6f, round1(s.letterGap), p, step = 0.5f) { onChange(s.copy(letterGap = it)) }
            MSlider("段距", s.paraGap, 0f..1f, round1(s.paraGap), p, step = 0.1f) { onChange(s.copy(paraGap = it)) }
            MSwitch("首行缩进", s.indent, p) { onChange(s.copy(indent = it)) }
            MSwitch("两端对齐", s.justify, p) { onChange(s.copy(justify = it)) }
            MSwitch("繁体显示", s.hant, p) { onChange(s.copy(hant = it)) }
            MSwitch("中文断行", s.cnLineBreak, p) { onChange(s.copy(cnLineBreak = it)) }
            MSectionTitle("划线（长按标注）", p)
            val markKeys = listOf("fill", "solid", "dash", "wave", "double")
            val markNames = listOf("底色", "实线", "虚线", "波浪", "双线")
            MChoice("划线样式", markNames, markKeys.indexOf(s.markStyle).coerceAtLeast(0), p, 3) {
                onChange(s.copy(markStyle = markKeys[it]))
            }
            MSlider("划线粗细", s.markWeight, 0.5f..6f, round1(s.markWeight), p, step = 0.5f) {
                onChange(s.copy(markWeight = it))
            }
        } else {
            val colors = listOf("ink", "gray", "brown", "green", "blue")
            val colorNames = listOf("墨色", "灰", "棕", "绿", "靛")
            val tWeights = listOf(400, 500, 600, 700, 900)
            val tWeightNames = listOf("常规", "中", "半粗", "粗", "特粗")
            MSectionTitle("标题字体", p)
            MChoice("标题字重", tWeightNames, tWeights.indexOf(s.titleWeight).coerceAtLeast(0), p, 5) {
                onChange(s.copy(titleWeight = tWeights[it]))
            }
            MChoice("标题颜色", colorNames, colors.indexOf(s.titleColor).coerceAtLeast(0), p, 5) {
                onChange(s.copy(titleColor = colors[it]))
            }
            MSectionTitle("标题版式", p)
            // 字号增量是相对正文字号的：显示出来的是标题最终的 sp，
            // 上下限给到 -6..+20（24 号正文时标题能从 18 长到 40）
            MSlider("标题字号", s.titleSize, -6f..20f, s.titleSp().roundToInt().toString(), p) {
                onChange(s.copy(titleSize = it))
            }
            val tAlignKeys = listOf("left", "center", "hide")
            val tAlignNames = listOf("居左", "居中", "隐藏")
            MChoice("标题位置", tAlignNames, tAlignKeys.indexOf(s.titleAlign).coerceAtLeast(0), p, 3) {
                onChange(s.copy(titleAlign = tAlignKeys[it]))
            }
            MSlider("标题上边距", s.titleGapTop, 0f..60f, s.titleGapTop.roundToInt().toString(), p) {
                onChange(s.copy(titleGapTop = it))
            }
            MSlider("标题下边距", s.titleGap, 0f..60f, s.titleGap.roundToInt().toString(), p) {
                onChange(s.copy(titleGap = it))
            }
            MSwitch("同标题去重", s.sameTitleDrop, p) { onChange(s.copy(sameTitleDrop = it)) }
        }
    }
}

/* ── 一级页：更多（屏幕设置 / 其它） ──────────────────── */

@Composable
private fun MorePage(
    p: MdsPalette,
    s: ReaderSettings,
    onChange: (ReaderSettings) -> Unit,
    open: (String) -> Unit,
    onOpenLog: () -> Unit
) {
    val orients = listOf("跟随系统", "竖屏", "横屏")
    var orient by remember { mutableStateOf(Prefs.get("screenOrientation", "跟随系统")) }
    var keepLight by remember { mutableStateOf(Prefs.get("screenTimeout", "true").toBoolean()) }
    // 阅读页自己那两个开关：只管阅读页里，退出阅读页交回设置里的全局开关
    var hideStatus by remember { mutableStateOf(readerHideStatus()) }
    var hideNav by remember { mutableStateOf(readerHideNav()) }
    Column(Modifier.fillMaxWidth()) {
        MSectionTitle("屏幕设置", p)
        MChoice("屏幕方向", orients, orients.indexOf(orient).coerceAtLeast(0), p, 3) {
            orient = orients[it]; Prefs.put("screenOrientation", orient)
        }
        MSwitch("屏幕常亮", keepLight, p) { keepLight = it; Prefs.put("screenTimeout", it.toString()) }
        MSwitch("隐藏状态栏", hideStatus, p) {
            hideStatus = it; setReaderHideStatus(it)
        }
        MSwitch("隐藏导航栏", hideNav, p) {
            hideNav = it; setReaderHideNav(it)
        }
        MSwitch("护眼", s.eyeCare, p) { onChange(s.copy(eyeCare = it)) }

        MSectionTitle("其它", p)
        MEntry("页眉 · 页脚", p, if (s.headerOn || s.footerOn) "开" else "关") { open("hf") }
        // 原本占着「＋」那一格的清背景功能挪到这里：主题格子是存整套设置的，不再拿它当清除钮
        MEntry(
            "清除背景图与蒙版", p,
            if (s.bgDay.isBlank() && s.bgNight.isBlank() && s.bgGreen.isBlank() && s.bgSepia.isBlank() && s.bgGray == 0f && s.bgDim == 0f) "无" else "有"
        ) {
            onChange(s.copy(bgDay = "", bgNight = "", bgGreen = "", bgSepia = "", bgGray = 0f, bgDim = 0f))
        }
        MStepper("预加载章节", Prefs.get("prefetch", "5"), "章", p,
            {
                val v = (Prefs.get("prefetch", "5").toIntOrNull() ?: 5) - 1
                if (v >= 1) Prefs.put("prefetch", v.toString())
            },
            {
                val v = (Prefs.get("prefetch", "5").toIntOrNull() ?: 5) + 1
                if (v <= 20) Prefs.put("prefetch", v.toString())
            })
        MEntry("运行日志", p, onClick = onOpenLog)
    }
}

/* ── 二级页：边距 ─────────────────────────────────────── */

@Composable
private fun MarginPage(p: MdsPalette, s: ReaderSettings, onChange: (ReaderSettings) -> Unit) {
    var which by remember { mutableStateOf(0) }
    Column(Modifier.fillMaxWidth()) {
        MdsPillTabs(listOf("正文", "页眉", "页脚"), which, p) { which = it }
        Spacer(Modifier.height(8.dp))
        // 照参考项目：正文/页眉/页脚三页各自四条滑块，上下左右分开、都是绝对值，
        // 滑块写多少纸面上就是多少，不再另外叠基数
        when (which) {
            0 -> {
                MSlider("上边距", s.padTop, 0f..80f, s.padTop.roundToInt().toString(), p, lead = "↑") { onChange(s.copy(padTop = it)) }
                MSlider("下边距", s.padBottom, 0f..80f, s.padBottom.roundToInt().toString(), p, lead = "↓") { onChange(s.copy(padBottom = it)) }
                MSlider("左边距", s.padLeft, 0f..80f, s.padLeft.roundToInt().toString(), p, lead = "←") { onChange(s.copy(padLeft = it)) }
                MSlider("右边距", s.padRight, 0f..80f, s.padRight.roundToInt().toString(), p, lead = "→") { onChange(s.copy(padRight = it)) }
            }
            1 -> {
                MSlider("上边距", s.hdrTop, 0f..60f, s.hdrTop.roundToInt().toString(), p, lead = "↑") { onChange(s.copy(hdrTop = it)) }
                MSlider("下边距", s.hdrBottom, 0f..60f, s.hdrBottom.roundToInt().toString(), p, lead = "↓") { onChange(s.copy(hdrBottom = it)) }
                MSlider("左边距", s.hdrLeft, 0f..60f, s.hdrLeft.roundToInt().toString(), p, lead = "←") { onChange(s.copy(hdrLeft = it)) }
                MSlider("右边距", s.hdrRight, 0f..60f, s.hdrRight.roundToInt().toString(), p, lead = "→") { onChange(s.copy(hdrRight = it)) }
            }
            else -> {
                MSlider("上边距", s.ftrTop, 0f..60f, s.ftrTop.roundToInt().toString(), p, lead = "↑") { onChange(s.copy(ftrTop = it)) }
                MSlider("下边距", s.ftrBottom, 0f..60f, s.ftrBottom.roundToInt().toString(), p, lead = "↓") { onChange(s.copy(ftrBottom = it)) }
                MSlider("左边距", s.ftrLeft, 0f..60f, s.ftrLeft.roundToInt().toString(), p, lead = "←") { onChange(s.copy(ftrLeft = it)) }
                MSlider("右边距", s.ftrRight, 0f..60f, s.ftrRight.roundToInt().toString(), p, lead = "→") { onChange(s.copy(ftrRight = it)) }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "边距都是绝对值：滑块写多少，纸面上就留多少。页眉/页脚的左右 25 就是与正文对齐；上/下边距分开管「离纸边多远」和「与正文之间的空白」。",
            fontSize = 11.sp, color = p.sub, modifier = Modifier.padding(horizontal = 12.dp)
        )
    }
}

/* ── 二级页：页眉 · 页脚 ──────────────────────────────── */

@Composable
private fun HfPage(p: MdsPalette, s: ReaderSettings, onChange: (ReaderSettings) -> Unit) {
    var which by remember { mutableStateOf(0) }
    val opts = slotOptions
    Column(Modifier.fillMaxWidth()) {
        MdsPillTabs(listOf("页眉", "页脚"), which, p) { which = it }
        Spacer(Modifier.height(8.dp))
        if (which == 0) {
            MSwitch("页眉", s.headerOn, p) { onChange(s.copy(headerOn = it)) }
            MSlider("字号", s.hdrSize, 8f..16f, s.hdrSize.roundToInt().toString(), p) { onChange(s.copy(hdrSize = it)) }
            val toneKeys = listOf("light", "mid", "deep")
            val toneNames = listOf("淡", "中", "浓")
            MChoice("颜色", toneNames, toneKeys.indexOf(s.hdrTone).coerceAtLeast(0), p, 3) {
                onChange(s.copy(hdrTone = toneKeys[it]))
            }
            MSwitch("页眉分隔线", s.headerLine, p) { onChange(s.copy(headerLine = it)) }
            MChoice("左", opts, opts.indexOf(s.headerLeft).coerceAtLeast(0), p, 4) { onChange(s.copy(headerLeft = opts[it])) }
            MChoice("中", opts, opts.indexOf(s.headerCenter).coerceAtLeast(0), p, 4) { onChange(s.copy(headerCenter = opts[it])) }
            MChoice("右", opts, opts.indexOf(s.headerRight).coerceAtLeast(0), p, 4) { onChange(s.copy(headerRight = opts[it])) }
        } else {
            MSwitch("页脚", s.footerOn, p) { onChange(s.copy(footerOn = it)) }
            // 参考项目页脚有「套用页眉样式」：槽位、字号、颜色、分隔线一次抄过来
            MEntry("套用页眉样式", p, "抄过来") {
                onChange(
                    s.copy(
                        footerLeft = s.headerLeft, footerCenter = s.headerCenter, footerRight = s.headerRight,
                        ftrSize = s.hdrSize, ftrTone = s.hdrTone,
                        footerLine = s.headerLine, ftrLeft = s.hdrLeft, ftrRight = s.hdrRight
                    )
                )
            }
            MSlider("字号", s.ftrSize, 8f..16f, s.ftrSize.roundToInt().toString(), p) { onChange(s.copy(ftrSize = it)) }
            val toneKeys = listOf("light", "mid", "deep")
            val toneNames = listOf("淡", "中", "浓")
            MChoice("颜色", toneNames, toneKeys.indexOf(s.ftrTone).coerceAtLeast(0), p, 3) {
                onChange(s.copy(ftrTone = toneKeys[it]))
            }
            MSwitch("页脚分隔线", s.footerLine, p) { onChange(s.copy(footerLine = it)) }
            MChoice("左", opts, opts.indexOf(s.footerLeft).coerceAtLeast(0), p, 4) { onChange(s.copy(footerLeft = opts[it])) }
            MChoice("中", opts, opts.indexOf(s.footerCenter).coerceAtLeast(0), p, 4) { onChange(s.copy(footerCenter = opts[it])) }
            MChoice("右", opts, opts.indexOf(s.footerRight).coerceAtLeast(0), p, 4) { onChange(s.copy(footerRight = opts[it])) }
        }
    }
}

/* ── 二级页：翻页动画 ─────────────────────────────────── */

/* ── 小工具 ───────────────────────────────────────────── */

private fun round1(v: Float): String = ((v * 10).roundToInt() / 10.0).toString()



