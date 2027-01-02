package com.king.novels

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Surface
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import kotlinx.coroutines.launch
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import kotlin.math.roundToInt

/* ────────────────────────────────────────────────────────────────
   Md3 组件库 —— 对齐参考项目 legado-with-MD3 的 Material 引擎那一套：
   · MdSection  = SplicedColumnGroup：一整张 16dp 圆角卡包一组行，行间发丝分隔线
   · MdItem     = SettingItem：标题 + 描述 + 尾值（强调色）+ Chevron，可展开
   · MdChoice   = SettingItem + 单选弹层（OptionSheet），点在值上选，不再铺一排胶囊
   · MdSlider   = SliderSettingItem：行尾「− 值 +」步进胶囊，点行才展开滑块
   · MdSwitch   = SwitchSettingItem
   · MdSheet    = AppModalBottomSheet 的轻量版（底部圆角浮层 + 顶部把手）
   · MdTopBar   = 顶栏：返回 + 标题 + 右侧动作
   · MdNavBar   = ShortNavigationBar：64×32 选中指示胶囊 + 图标 + 常显文字
   配色仍用烬读的 Jin（surface / surfaceContainerLow / primary 三元映射）。
   ──────────────────────────────────────────────────────────────── */

internal val LocalMdRowIndex = compositionLocalOf { intArrayOf(0) }

@Composable
private fun mdClickable(enabled: Boolean = true, onClick: () -> Unit): Modifier =
    Modifier.clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null
    ) { if (enabled) onClick() }

/** 组内分隔线：第一行不画，其余行在行首画一条，起始留 16dp。外观里关掉「显示分隔线」就整组不画 */
@Composable
internal fun MdDivider() {
    val idx = LocalMdRowIndex.current
    val i = idx[0]++
    if (i > 0 && Skin.showDivider) {
        Box(
            Modifier.fillMaxWidth().padding(start = 16.dp).height(1.dp)
                .background(Jin.hairline.copy(alpha = 0.40f))
        )
    }
}

/** 弹窗底：不透明卡面 + 24dp 圆角（参考 CustomTipDialog） */
@Composable
fun MdDialogSurface(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        color = Jin.card, shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, Jin.hairline.copy(alpha = 0.55f))
    ) { Column(content = content) }
}

/** 分隔线（列表外也能用） */
@Composable
fun MdDividerLine() { MdDivider() }

/** 分组：可选小标题 + 一组独立卡片行（行自带半透明白卡，组间 8dp 间距） */
@Composable
fun MdSection(
    title: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier.fillMaxWidth().padding(top = 11.dp, bottom = 5.dp)) {
        if (title != null) {
            Text(
                title, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Jin.inkSoft,
                modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
            )
        }
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            content()
        }
    }
}

/** 列表行 */
@Composable
fun MdItem(
    title: String,
    modifier: Modifier = Modifier,
    desc: String? = null,
    descMaxLines: Int = Int.MAX_VALUE,
    value: String? = null,
    badge: String? = null,
    icon: ImageVector? = null,
    chevron: Boolean = true,
    enabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Jin.card)
            .then(if (onClick != null) mdClickable(enabled, onClick) else Modifier)
            .padding(horizontal = 13.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Box(
                    Modifier.size(26.dp).clip(RoundedCornerShape(8.dp))
                        .background(Jin.emberSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        icon, contentDescription = null,
                        tint = if (enabled) Jin.ember else Jin.inkFaint.copy(alpha = 0.5f),
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(11.dp))
            }
            Text(
                title, fontSize = 15.sp,
                color = if (enabled) Jin.ink else Jin.inkFaint,
                fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (badge != null) {
                val isRegex = badge == "正则"
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier.clip(RoundedCornerShape(999.dp))
                        .background(if (isRegex) Jin.emberSoft else Jin.inkSoft.copy(alpha = 0.08f))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(badge, fontSize = 10.sp, color = if (isRegex) Jin.ember else Jin.inkSoft)
                }
            }
            if (value != null) {
                Text(
                    value, fontSize = 13.sp, color = if (enabled) Jin.ember else Jin.inkFaint,
                    maxLines = 1, textAlign = TextAlign.End,
                    modifier = Modifier.widthIn(max = 150.dp).padding(start = 10.dp)
                )
            }
            trailing?.invoke()
            if (chevron && onClick != null) {
                Spacer(Modifier.width(4.dp))
                Icon(
                    Icons.Default.KeyboardArrowRight, contentDescription = null,
                    tint = Jin.inkSoft, modifier = Modifier.size(20.dp)
                )
            }
        }
        if (desc != null) {
            Text(
                desc, fontSize = 12.sp, color = Jin.inkSoft.copy(alpha = 0.8f),
                maxLines = descMaxLines, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 3.dp)
            )
        }
    }
}

/** 开关行 */
@Composable
fun MdSwitchItem(
    title: String,
    checked: Boolean,
    desc: String? = null,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    onToggle: (Boolean) -> Unit
) {
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp)).background(Jin.card)
            .then(mdClickable(enabled) { onToggle(!checked) })
            .padding(horizontal = 13.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Box(
                    Modifier.size(26.dp).clip(RoundedCornerShape(8.dp))
                        .background(Jin.emberSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        icon, contentDescription = null,
                        tint = if (enabled) Jin.ember else Jin.inkFaint.copy(alpha = 0.5f),
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(11.dp))
            }
            Text(
                title, fontSize = 15.sp, color = if (enabled) Jin.ink else Jin.inkFaint,
                fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = checked,
                onCheckedChange = { if (enabled) onToggle(it) },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Jin.white,
                    checkedTrackColor = Jin.ember,
                    uncheckedThumbColor = Color(0xFFD8D2C6),
                    uncheckedTrackColor = Jin.hairline.copy(alpha = 0.55f),
                    uncheckedBorderColor = Color.Transparent
                )
            )
        }
        if (desc != null) {
            Text(
                desc, fontSize = 12.sp, color = Jin.inkSoft.copy(alpha = 0.8f),
                modifier = Modifier.padding(top = 3.dp)
            )
        }
    }
}

/** 行尾步进胶囊：− 值 + */
@Composable
private fun MdStepperPill(valueText: String, unit: String, minus: (() -> Unit)?, plus: (() -> Unit)?) {
    Row(
        Modifier.clip(RoundedCornerShape(999.dp)).background(Jin.paper)
            .border(1.dp, Jin.hairline.copy(alpha = 0.6f), RoundedCornerShape(999.dp))
            .padding(horizontal = 2.dp, vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (minus != null) MdNudge("−", minus) else Spacer(Modifier.width(26.dp))
        Text(
            if (unit.isEmpty()) valueText else "$valueText$unit",
            fontSize = 13.sp, color = Jin.ink, textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 40.dp)
        )
        if (plus != null) MdNudge("+", plus) else Spacer(Modifier.width(26.dp))
    }
}

@Composable
private fun MdNudge(text: String, onClick: () -> Unit) {
    Box(
        Modifier.size(26.dp).clip(CircleShape).then(mdClickable { onClick() }),
        contentAlignment = Alignment.Center
    ) { Text(text, fontSize = 15.sp, color = Jin.ink, fontFamily = FontFamily.Serif) }
}

/** 滑块行：点行展开滑块，行尾常显步进胶囊（参考 SliderSettingItem） */
@Composable
fun MdSliderItem(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueText: String,
    unit: String = "",
    desc: String? = null,
    step: Float = 1f,
    icon: ImageVector? = null,
    onChange: (Float) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp)).background(Jin.card)
    ) {
        Row(
            Modifier.fillMaxWidth().then(mdClickable { open = !open }).padding(horizontal = 13.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Box(
                    Modifier.size(26.dp).clip(RoundedCornerShape(8.dp))
                        .background(Jin.emberSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        icon, contentDescription = null,
                        tint = Jin.ember,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(11.dp))
            }
            Text(
                title, fontSize = 15.sp, color = Jin.ink, fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            MdStepperPill(valueText, unit,
                { onChange((value - step).coerceAtLeast(range.start)) },
                { onChange((value + step).coerceAtMost(range.endInclusive)) })
            Spacer(Modifier.width(6.dp))
            val rot by animateFloatAsState(if (open) 180f else 0f, label = "mdArrow")
            Icon(
                Icons.Default.KeyboardArrowDown, contentDescription = null,
                tint = Jin.inkSoft, modifier = Modifier.size(20.dp).rotate(rot)
            )
        }
        if (desc != null) {
            Text(
                desc, fontSize = 12.sp, color = Jin.inkSoft.copy(alpha = 0.8f),
                modifier = Modifier.padding(start = 13.dp, end = 13.dp, top = 1.dp)
            )
        }
        AnimatedVisibility(visible = open, enter = expandVertically(), exit = shrinkVertically()) {
            Box(Modifier.fillMaxWidth().padding(start = 13.dp, end = 13.dp, bottom = 8.dp)) {
                Slider(
                    value = value.coerceIn(range.start, range.endInclusive),
                    onValueChange = onChange,
                    valueRange = range,
                    colors = SliderDefaults.colors(
                        thumbColor = Jin.ember,
                        activeTrackColor = Jin.ember,
                        inactiveTrackColor = Jin.hairline,
                        activeTickColor = Color.Transparent,
                        inactiveTickColor = Color.Transparent
                    ),
                    modifier = Modifier.fillMaxWidth().height(34.dp)
                )
            }
        }
    }
}

/** 步进行：行尾只有 − 值 +，不带滑块（预加载章数这种只要个整数的项用） */
@Composable
fun MdStepperItem(
    title: String,
    valueText: String,
    unit: String = "",
    desc: String? = null,
    onMinus: (() -> Unit)? = null,
    onPlus: (() -> Unit)? = null
) {
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp)).background(Jin.card)
            .padding(horizontal = 13.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title, fontSize = 15.sp, color = Jin.ink, fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            MdStepperPill(valueText, unit, onMinus, onPlus)
        }
        if (desc != null) {
            Text(
                desc, fontSize = 12.sp, color = Jin.inkSoft.copy(alpha = 0.8f),
                modifier = Modifier.padding(top = 3.dp)
            )
        }
    }
}

/** 单选行：点行弹选项浮层 */
@Composable
fun MdChoice(
    title: String,
    options: List<String>,
    selected: Int,
    desc: String? = null,
    anchorUnit: String = "",
    onSelect: (Int) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    MdItem(
        title = title, desc = desc,
        value = options.getOrElse(selected) { "" },
        onClick = { open = true }
    )
    if (open) {
        MdSheet(title = title, onDismiss = { open = false }) {
            options.forEachIndexed { i, s ->
                MdOptionRow(s, i == selected) { onSelect(i); open = false }
            }
        }
    }
}

/** 面板：底部圆角浮层（AppModalBottomSheet 的轻量版）
 *  surface / handleColor 可换：夜间阅读时弹层要跟着换成深纸色，不能永远是白卡（字会看不见）。 */
@Composable
fun MdSheet(
    title: String? = null,
    onDismiss: () -> Unit,
    surface: Color = Jin.card,
    handleColor: Color = Jin.hairline,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = true)
    ) {
        // 不要系统遮罩：弹层浮在正文上，后面那层纸面不该被压暗
        DialogNoDim()
        // 弹窗铺满整屏时系统认为「点击点都在弹窗里」，点空白永远收不到 dismiss；
        // 这里给空白区自己挂一次点按（下层以外的地方都算空白），底座那一块再吃掉点按，
        // 于是「点空白关掉、点面板不误关」两头都对。
        val blank = androidx.compose.foundation.interaction.MutableInteractionSource()
        // Dialog 窗口里 navigationBarsPadding() 恒为 0（insets 传不进弹窗），底边就会钻到
        // 手势条下面、内容被裁；这里按系统的真实导航栏高度自己让位。
        val navDp = with(androidx.compose.ui.platform.LocalDensity.current) {
            navBarHeightPx().toDp()
        }
        Box(
            Modifier.fillMaxSize().clickable(interactionSource = blank, indication = null) { onDismiss() },
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(Modifier.padding(bottom = navDp)) {
                SheetShell(surface = surface, handleColor = handleColor, title = title, content = content)
            }
        }
    }
}

/** 面板骨架：把手 + 可选标题 + 内容，两侧 10dp 外距、24dp 圆角、卡片色。
 *  Dialog 版（MdSheet）和页内版（目录那种直接画在阅读页里的）共用这一套，长相才不会跑偏。 */
@Composable
fun SheetShell(
    modifier: Modifier = Modifier,
    surface: Color = Jin.card,
    handleColor: Color = Jin.hairline,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 10.dp)
            .clip(RoundedCornerShape(24.dp)).background(surface)
            .clickable(
                interactionSource = androidx.compose.foundation.interaction.MutableInteractionSource(),
                indication = null
            ) {}
            .padding(bottom = 10.dp)
    ) {
        Box(Modifier.fillMaxWidth().padding(top = 10.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.width(36.dp).height(4.dp).background(handleColor, RoundedCornerShape(999.dp)))
        }
        if (title != null) {
            Text(
                title, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = Jin.ink,
                modifier = Modifier.padding(start = 20.dp, top = 12.dp, bottom = 6.dp)
            )
        } else Spacer(Modifier.height(8.dp))
        content()
    }
}

@Composable
fun MdOptionRow(text: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().then(mdClickable { onClick() })
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text, fontSize = 16.sp, color = Jin.ink, modifier = Modifier.weight(1f))
        if (selected) {
            Icon(Icons.Default.Check, contentDescription = null, tint = Jin.ember, modifier = Modifier.size(20.dp))
        }
    }
}

/** 搜索框：胶囊底、前置放大镜、有字才出清空。pal 传进来就跟阅读面板的日夜配色走 */
@Composable
internal fun MdSearchField(
    value: String,
    hint: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    pal: MdsPalette? = null
) {
    val bg = pal?.chip ?: Jin.card
    val ink = pal?.ink ?: Jin.ink
    val sub = pal?.sub ?: Jin.inkSoft
    val faint = pal?.sub?.copy(alpha = 0.75f) ?: Jin.inkFaint.copy(alpha = 0.75f)
    val accent = pal?.accent ?: Jin.ember
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(999.dp)).background(bg)
            .border(1.dp, (pal?.ink ?: Jin.hairline).copy(alpha = 0.25f), RoundedCornerShape(999.dp))
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        androidx.compose.material3.Icon(
            Icons.Default.Search, contentDescription = null,
            tint = sub, modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(hint, fontSize = 14.sp, color = faint)
            BasicTextField(
                value = value, onValueChange = onValueChange,
                textStyle = TextStyle(fontSize = 14.sp, color = ink),
                cursorBrush = SolidColor(accent),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (value.isNotEmpty()) {
            Spacer(Modifier.width(8.dp))
            Text(
                "×", fontSize = 16.sp, color = sub,
                modifier = Modifier.clip(CircleShape).then(mdClickable { onValueChange("") })
                    .padding(horizontal = 4.dp)
            )
        }
    }
}

/** 顶栏背景：对齐 Lumi 设置页 Scrim 支——工具条段铺页面底色半透明薄色面，过了工具条再在尾带内渐隐到透明。
 *  不采样离屏页面层做模糊：自研 drawLayer 与 Haze 1.x 在本版 Compose 上都会在 RenderThread 崩 SIGSEGV，
 *  真磨砂玻璃需随 Compose 升级到 1.12 / Haze 2.x 再接（见经验记录）。色面用 Jin.paper，与页面同色感。
 *  透明度接外观页「顶栏不透明度」（menuAlpha，45–100%）。 */
@Composable
private fun TopBarGlass(
    modifier: Modifier = Modifier,
    backdrop: PageBackdrop? = null,
    actions: @Composable () -> Unit
) {
    val barAlpha = (Prefs.get("menuAlpha", "100").toIntOrNull() ?: 100).coerceIn(45, 100) / 100f
    val bandColor = Jin.paper
    val barH = 48.dp
    val tailH = 40.dp
    // 工具条段（上 48dp）铺不透明纸色实底，压住钻到顶栏后的滚动内容；
    // 尾带（下 40dp）才按 menuAlpha 渐隐到透明，做玻璃过渡（对齐 Lumi Scrim solidFraction）。
    val solidStop = barH.value / (barH.value + tailH.value)

    Box(modifier) {
        Box(
            Modifier.fillMaxWidth()
                .align(Alignment.TopStart)
                .height(barH + tailH)
                .background(
                    Brush.verticalGradient(
                        0f to bandColor,
                        solidStop to bandColor.copy(alpha = barAlpha),
                        1f to bandColor.copy(alpha = 0f)
                    )
                )
        )
        Box(
            Modifier.fillMaxWidth().height(barH),
            contentAlignment = Alignment.CenterStart
        ) { actions() }
    }
}

/** 二级页统一顶栏。
 *  collapse=false（默认）：常驻 17sp 标题 + 副标题（听书/锁/详情/目录等短页面）；
 *  collapse=true：标题收进内容流 hero（见 MdSubHero），浮层只留 tonal 返回钮 + 随滚动淡入的 11sp 小标题。 */
@Composable
internal fun MdTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    subtitle: String? = null,
    backdrop: PageBackdrop? = null,
    actions: (@Composable () -> Unit)? = null,
    collapse: Boolean = false,
    scrollPx: Float = 0f
) {
    val unit = with(LocalDensity.current) { 64.dp.toPx() }
    val c = if (collapse) (scrollPx / unit).coerceIn(0f, 1f) else 1f
    TopBarGlass(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp), backdrop) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                MdTonalIconButton(
                    icon = Icons.Default.ArrowBack,
                    label = "返回",
                    onClick = onBack
                )
                Spacer(Modifier.width(12.dp))
            }
            Column(
                Modifier.weight(1f).graphicsLayer { alpha = c }
            ) {
                Text(
                    title,
                    fontSize = if (collapse) 11.sp else 17.sp,
                    fontWeight = if (collapse) FontWeight(700) else FontWeight.SemiBold,
                    color = Jin.ink, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                if (subtitle != null) Text(subtitle, fontSize = 11.sp, color = Jin.inkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            actions?.invoke()
        }
    }
}

/** 二级页内容流顶部 hero：40sp/800 大标题 + 副标题，随滚动上移缩小淡出（配合 MdTopBar collapse=true） */
@Composable
internal fun MdSubHero(
    title: String,
    subtitle: String?,
    scrollPx: Float
) {
    val density = LocalDensity.current
    val unit = with(density) { 64.dp.toPx() }
    val c = (scrollPx / unit).coerceIn(0f, 1f)
    Column(
        Modifier.fillMaxWidth()
            .graphicsLayer {
                alpha = 1 - c
                translationY = -with(density) { 14.dp.toPx() } * c
                val s = 1 - 0.16f * c
                scaleX = s; scaleY = s
            }
            .padding(top = 6.dp, bottom = 10.dp)
    ) {
        Text(
            title, fontSize = 40.sp, fontWeight = FontWeight(800), color = Jin.ink,
            letterSpacing = (-1).sp, lineHeight = 42.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                subtitle, fontSize = 12.sp, color = Jin.inkSoft,
                modifier = Modifier.padding(top = 6.dp),
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** 顶栏 tonal 圆钮：浅色容器底包 20dp 图标（对齐 Legado TopBarButtonStyle.Tonal） */
@Composable
fun MdTonalIconButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    active: Boolean = false
) {
    Box(
        Modifier.size(36.dp).clip(CircleShape)
            .background(if (active) Jin.emberSoft else Jin.card)
            .then(mdClickable { onClick() }),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon, contentDescription = label,
            tint = if (active) Jin.ember else Jin.inkSoft,
            modifier = Modifier.size(20.dp)
        )
    }
}

/** 顶栏动作钮：沿用 tonal 容器底（旧调用保留） */
@Composable
fun MdTopBarIcon(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) = MdTonalIconButton(icon, label, onClick)

/** 圆图标钮（顶栏动作，旧调用保留） */
@Composable
fun MdIconButton(icon: ImageVector, label: String, onClick: () -> Unit) =
    MdTopBarIcon(icon, label, onClick)

/** 底栏尺寸（照参考 legado-with-MD3 FloatingBottomBar：每格 76dp、胶囊高 64dp） */
val DockItemW = 76.dp
val DockBarH = 64.dp
fun dockBarWidth(items: Int): Dp = DockItemW * items + 8.dp
/** 按住时选中药丸胀开的倍数：照参考 DampedDragAnimation 的 pressedScale = 78f / 56f。
 *  横竖分开给：竖着胀得比横着多，按下去才是一颗接近正圆的玻璃球，
 *  而不是把一条 76×56 的横片整体放大（那样上下边是直线，看着有棱角）。 */
private const val PressedScale = 78f / 56f
/**
 * 悬浮底栏那块玻璃：真·高斯模糊（采样页面内容 → RenderEffect 模糊）+ 一层很薄的提亮
 * + 一道很细的亮色边界。不支持 AGSL 的设备退回原来的半透明纸色面。
 */
@Composable
private fun DockGlassBar(
    modifier: Modifier,
    height: Dp,
    radius: Dp
) {
    val glass = Prefs.get("navGlass", "true").toBoolean()
    val blurLevel = (Prefs.get("navBlur", "30").toIntOrNull() ?: 30).coerceIn(0, 100)
    // 模糊半径单独一项：照参考「外观」页把强度与半径拆开，半径直接决定高斯半径
    val blurRadiusDp = (Prefs.get("navRadius", "10").toIntOrNull() ?: 10).coerceIn(0, 40)
    val barAlpha = (Prefs.get("navBarAlpha", "100").toIntOrNull() ?: 100).coerceIn(20, 100)
    val backdrop = LocalPageBackdrop.current
    val glassOk = remember { glassLensSupported() }
    val layer = rememberGraphicsLayer()
    val coords = remember { mutableStateOf<LayoutCoordinates?>(null) }
    val blurKey = remember { mutableFloatStateOf(-1f) }
    val blurEffect = remember { mutableStateOf<RenderEffect?>(null) }
    /* 每帧心跳：画的时候读一次，底栏里的模糊画面才会跟着页面实时刷新 */
    val frameTick = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            withFrameMillis { }
            frameTick.value += 1f
        }
    }

    Box(
        modifier
            .shadow(
                10.dp, RoundedCornerShape(radius), clip = false,
                ambientColor = Color(0x24000000), spotColor = Color(0x24000000)
            )
            .clip(RoundedCornerShape(radius))
            .onGloballyPositioned { coords.value = it }
    ) {
        val useGlass = glass && glassOk && backdrop != null && coords.value != null
        // 草稿 idleBlur=24px 为空闲基底模糊基准；强度滑块缩放深浅，半径滑块作额外倍率
        val levelFactor = 0.5f + 0.5f * (blurLevel / 100f)
        val radiusFactor = (blurRadiusDp / 10f).coerceIn(0.5f, 2f)
        if (useGlass) {
            /* 真·高斯模糊 + 边缘折光：把页面内容画进这个节点自己的图层，
               再用节点级 graphicsLayer{ renderEffect } 一次性"先糊、再折"。
               （把内容录进 GraphicsLayer 再设 layer.renderEffect 那一路在这版 Compose 上
               录出来是空的，糊不出来也折不出来 —— 只剩一层透明色块。） */
            Canvas(
                Modifier.matchParentSize()
                    .graphicsLayer {
                        renderEffect = blurEffect.value
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
            ) {
                val off = try {
                    backdrop!!.coords!!.localPositionOf(coords.value!!)
                } catch (_: Throwable) {
                    Offset.Zero
                }
                val w = size.width
                val h = size.height
                val blurPx = LIQUID_IDLE_BLUR_PX * levelFactor * radiusFactor
                val key = (w * 5.1f + h * 2.7f) * 1000f + blurPx
                if (key != blurKey.value) {
                    blurKey.value = key
                    blurEffect.value = glassLensEffect(
                        GlassLens(
                            widthPx = w,
                            heightPx = h,
                            radiusPx = h / 2f,
                            refractionHeightPx = 24.dp.toPx(),
                            refractionAmountPx = 26.dp.toPx(),
                            blurPx = blurPx,
                            dispersion = false,
                            padPx = 0f
                        )
                    )
                }
                translate(-off.x, -off.y) { drawLayer(backdrop!!.layer) }
                val tickNow = frameTick.value
                if (tickNow < 0f) return@Canvas
            }
            // vibrancy / 色面：照参考 onDrawSurface 那层 containerColor —— 深色压一层黑、
            // 浅色铺一层白，玻璃才有"厚度"，页面文字也不会顶到脸上。barAlpha 控制这层的浓度。
            Box(
                Modifier.matchParentSize().background(
                    if (Skin.dark) {
                        Color.Black.copy(alpha = 0.20f + 0.14f * (barAlpha / 100f))
                    } else {
                        Color.White.copy(alpha = 0.30f + 0.16f * (barAlpha / 100f))
                    }
                )
            )
        } else {
            Box(
                Modifier.matchParentSize().background(
                    Jin.card.copy(alpha = (0.62f + blurLevel / 100f * 0.18f) * (barAlpha / 100f))
                )
            )
        }
        // 很细的亮色边界：上亮下暗，0.7dp，不整圈实线
        Canvas(Modifier.matchParentSize()) {
            val h = size.height
            val body = Path().apply {
                addRoundRect(RoundRect(0f, 0f, size.width, h, CornerRadius(h / 2f, h / 2f)))
            }
            drawPath(
                body,
                brush = Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = if (Skin.dark) 0.55f else 0.85f),
                        Color.White.copy(alpha = if (Skin.dark) 0.28f else 0.50f),
                        Color.White.copy(alpha = if (Skin.dark) 0.10f else 0.22f)
                    ),
                    startY = 0f, endY = h
                ),
                style = Stroke(width = 0.7.dp.toPx())
            )
        }
    }
}

/**
 * 图标折光层：把「底栏图标 + 文字」那一层按胶囊边缘走一遍镜头，只是不过高斯。
 * 整条胶囊是玻璃，贴着边、贴着球壁的内容就该被折弯 —— 用户要的「边缘下面的内容发生形变」。
 * 药丸胀开时，球壁再额外把周围一圈往外带、分通道错位，于是左右的图标会跟着歪 + 散彩边。
 */
@Composable
private fun DockIconGlass(
    iconLayer: GraphicsLayer,
    bumpX: Float,
    bumpY: Float,
    bumpR: Float,
    bumpRY: Float,
    bumpOn: Boolean
) {
    val key0 = remember { mutableFloatStateOf(-1f) }
    val effect = remember { mutableStateOf<RenderEffect?>(null) }
    Canvas(Modifier.fillMaxSize().graphicsLayer { renderEffect = effect.value }) {
        val w = size.width
        val h = size.height
        /* 凸起一动就得重造 effect（uniform 造的时候写死），按 4px 一档量化，拖动不会每帧重编译 */
        val bqx = (bumpX / 4f).toInt()
        val bqy = (bumpY / 4f).toInt()
        val bqr = (bumpR / 4f).toInt()
        val bqry = (bumpRY / 4f).toInt()
        val key = (w * 9.7f + h * 4.3f) * 1000f +
            (if (bumpOn) 1f else 0f) * 100000f +
            (bqx % 1000) * 100f + (bqy % 1000) * 10f + (bqr % 100) + bqry * 0.01f
        if (key != key0.value) {
            key0.value = key
            effect.value = glassLensEffect(
                GlassLens(
                    widthPx = w,
                    heightPx = h,
                    radiusPx = h / 2f,
                    // 图标层只跟着球壁走，不再过胶囊边缘的折光带：
                    // 下沿那道带会把底栏自己的文字压出一份重影（"音乐"变两条）
                    refractionHeightPx = 0f,
                    refractionAmountPx = 0f,
                    blurPx = 0f,
                    dispersion = false,
                    padPx = 0f,
                    bumpCenterXPx = bumpX,
                    bumpCenterYPx = bumpY,
                    bumpRadiusPx = bumpR,
                    bumpRadiusYPx = bumpRY,
                    bumpBandPx = 42.dp.toPx(),
                    bumpPullPx = 28.dp.toPx(),
                    bumpOn = bumpOn
                )
            )
        }
        // 这一层是按胶囊本地坐标录的：直接画，不掺页面原点
        drawLayer(iconLayer)
    }
}

/** 按压胀开倍数：原生 78/56，再按草稿 scaleReduceFactor = 1 − 1/15 缩减，横竖同比例 */
private const val PressedScaleX = PressedScale * LIQUID_SCALE_REDUCE
private const val PressedScaleY = PressedScale * LIQUID_SCALE_REDUCE

/**
 * 玻璃面：纸色半透明 + 顶部高光 + 1dp 细边。底栏、书架编辑操作条共用这一套，
 * 「导航栏」页里的玻璃开关 / 模糊强度 / 不透明度一改，两面一起变。
 */
@Composable
fun GlassSurface(
    shape: androidx.compose.ui.graphics.Shape,
    modifier: Modifier = Modifier,
    shadow: Dp = 16.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = Prefs.get("navGlass", "true").toBoolean()
    val blur = (Prefs.get("navBlur", "30").toIntOrNull() ?: 30).coerceIn(0, 100)
    // 底栏不透明度：盖在纸色底上的另一层强度，100 就是纸色底按「模糊强度」算出来的原样
    val barAlpha = (Prefs.get("navBarAlpha", "100").toIntOrNull() ?: 100).coerceIn(20, 100)
    /* 参考的玻璃底是「模糊 + vibrancy」：模糊把背后的内容糊开，vibrancy 再把这一片提亮，
       所以在深色书封上它仍然是一块偏亮的玻璃，里面那枚 10% 墨的指示片才看得见。
       我们没接真模糊，就靠底色不透明度把这块托起来：0.62 → 0.80，背后封面只透个轮廓。 */
    val solid = 0.62f + blur / 100f * 0.18f
    val cardAlpha = (if (glass) solid else 0.98f) * (barAlpha / 100f)
    Box(
        modifier
            .shadow(shadow, shape, clip = false, ambientColor = Color(0x1F000000), spotColor = Color(0x1F000000))
            .clip(shape)
            .background(Jin.card.copy(alpha = cardAlpha))
            .then(
                // 参考玻璃只靠 Highlight.Default（顶上一道渐变高光），没有整圈描边；
                // 之前那圈 1dp 白线是自加的"细边"，已按用户要求去掉
                if (glass) Modifier.background(
                    Brush.verticalGradient(
                        0f to Color.White.copy(alpha = 0.30f),
                        0.45f to Color.White.copy(alpha = 0f),
                        1f to Color.White.copy(alpha = 0.06f)
                    )
                ) else Modifier
            )
            .then(
                if (glass) Modifier else Modifier.border(1.dp, Jin.hairline.copy(alpha = 0.6f), shape)
            ),
        content = content
    )
}

/** 三个 Tab 页（书架/音乐/我的）共用的左上角大标题，字号与留白只有这一处 */
@Composable
fun PageTitle(title: String, modifier: Modifier = Modifier) {
    Text(
        title, fontSize = 27.sp, fontWeight = FontWeight.Normal, color = Jin.ink,
        modifier = modifier.padding(start = if (isDesktop) 44.dp else 20.dp)
    )
}

/**
 * 底部导航条。两副样子，都在「我的 → 主题外观 → 导航栏」里切：
 *  · 一条：通栏横条，贴屏幕底，整条可左右滑
 *  · 悬浮胶囊（默认）：照参考 App「阅读」的底栏 —— 左右各留 8dp、几乎通栏的圆头长胶囊，
 *    每格等分，图标 24dp 常显文字 11sp；选中的那一格图标底下垫一枚淡灰胶囊。
 * 玻璃（半透明纸 + 高光 + 细边）与模糊强度也读同一页的设置。
 */
/**
 * 底栏图标一律用墨线自绘（24dp，线宽 1.7dp）：
 *  阅读 = 摊开的书，两页对称、中间一道书脊；
 *  音乐 = 黑胶唱片（外盘 + 中心纸标 + 一枚小孔），和播放页那只唱片同一个语汇；
 *  我的 = 一枚头 + 一副肩。
 * 不再混用 Material 图标，粗细分、留白都跟正文的墨线一套规矩。
 */
@Composable
fun DockGlyph(tab: Tab, color: Color, modifier: Modifier = Modifier.size(24.dp)) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val sw = 1.7.dp.toPx()
        when (tab) {
            Tab.Shelf -> {
                // 左页：从书脊往左摊开，上下两条边带一点弧度，像纸被压着
                val left = Path().apply {
                    moveTo(w * 0.5f, h * 0.24f)
                    cubicTo(w * 0.36f, h * 0.18f, w * 0.22f, h * 0.18f, w * 0.08f, h * 0.24f)
                    lineTo(w * 0.08f, h * 0.76f)
                    cubicTo(w * 0.22f, h * 0.70f, w * 0.36f, h * 0.70f, w * 0.5f, h * 0.76f)
                    close()
                }
                val right = Path().apply {
                    moveTo(w * 0.5f, h * 0.24f)
                    cubicTo(w * 0.64f, h * 0.18f, w * 0.78f, h * 0.18f, w * 0.92f, h * 0.24f)
                    lineTo(w * 0.92f, h * 0.76f)
                    cubicTo(w * 0.78f, h * 0.70f, w * 0.64f, h * 0.70f, w * 0.5f, h * 0.76f)
                    close()
                }
                drawPath(left, color, style = Stroke(sw))
                drawPath(right, color, style = Stroke(sw))
                drawLine(color, Offset(w * 0.5f, h * 0.24f), Offset(w * 0.5f, h * 0.76f), sw)
            }
            Tab.Play -> {
                // 唱片：外盘一圈、中心纸标一圈、轴孔一个点，外盘左上角一道高光弧
                val c = Offset(w * 0.5f, h * 0.5f)
                drawCircle(color, radius = w * 0.42f, center = c, style = Stroke(sw))
                drawCircle(color, radius = w * 0.17f, center = c, style = Stroke(sw * 0.85f))
                drawCircle(color, radius = w * 0.045f, center = c)
                drawArc(
                    color = color.copy(alpha = 0.55f),
                    startAngle = 196f, sweepAngle = 52f, useCenter = false,
                    topLeft = Offset(w * 0.12f, h * 0.12f),
                    size = Size(w * 0.76f, h * 0.76f),
                    style = Stroke(sw * 0.8f)
                )
            }
            Tab.Stats -> {
                // 统计柱状图：三根高度递增的竖条，底沿对齐
                val bw = w * 0.13f
                val base = h * 0.78f
                val bars = listOf(0.30f, 0.50f, 0.70f)
                bars.forEachIndexed { i, bh ->
                    val x = w * 0.22f + i * w * 0.28f
                    drawRect(
                        color,
                        topLeft = Offset(x, base - h * bh),
                        size = Size(bw, h * bh),
                        style = Stroke(sw)
                    )
                }
            }
            Tab.Mine -> {
                // 人形：圆头 + 肩部上弧
                val headR = w * 0.16f
                drawCircle(
                    color,
                    radius = headR,
                    center = Offset(w * 0.5f, h * 0.32f),
                    style = Stroke(sw)
                )
                val shoulderR = w * 0.30f
                drawArc(
                    color,
                    startAngle = 180f, sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(w * 0.5f - shoulderR, h * 0.52f),
                    size = Size(shoulderR * 2, shoulderR * 2),
                    style = Stroke(sw)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MdNavBar(
    items: List<Triple<String, Tab, Boolean>>,
    onSelect: (Int) -> Unit
) {
    // 订阅设置总线：那几项一改，这里立刻重画
    val bus = SettingsBus.version
    // 默认是那枚悬浮胶囊；通栏要自己在「导航栏」页切回去
    val floating = Prefs.get("navDockFloat", "true").toBoolean()
    val canSwipe = Prefs.get("navSwipe", "true").toBoolean()
    val cur = items.indexOfFirst { it.third }.coerceAtLeast(0)
    val shape = RoundedCornerShape(DockBarH / 2)

    /* ── 照参考 FloatingBottomBar + DampedDragAnimation 的做法重写 ──────────
       参考里的三件事，这里一件件对上：
       1. 选中指示片 = 整格大小（宽 = 一格宽、高 = 胶囊高 − 8dp），把图标和文字一起包进
          那枚药丸里（老实现只垫图标那 56×30，文字露在外面）；
       2. 指示片可以跟手左右拖：拖动时位置实时跟手，抬手按落点吸附到最近一格并选中；
       3. 按住（长按）时 pressProgress 起：指示片按 78/56 的比例胀开，同时叠一层白光
          和中心径向高光，松手再弹回去（参考里就是 press / release 那对 spring）。
       参数与参考 DampedDragAnimation 一一对应：value spring(1,1000)、press spring(1,1000)、
       scaleX spring(0.6,250)、scaleY spring(0.7,250)，pressedScale = 78f/56f。 */
    val scope = rememberCoroutineScope()
    val dens = LocalDensity.current
    val cellPx = with(dens) { DockItemW.toPx() }
    val insetPx = with(dens) { 4.dp.toPx() }
    val pos = remember { Animatable(cur.toFloat()) }
    val press = remember { Animatable(0f) }
    val sxAnim = remember { Animatable(1f) }
    val syAnim = remember { Animatable(1f) }
    val valueSpec = spring<Float>(dampingRatio = 1f, stiffness = 1000f, visibilityThreshold = 0.001f)
    val pressSpec = spring<Float>(dampingRatio = 1f, stiffness = 1000f, visibilityThreshold = 0.001f)
    val sxSpec = spring<Float>(dampingRatio = 0.6f, stiffness = 250f, visibilityThreshold = 0.001f)
    val sySpec = spring<Float>(dampingRatio = 0.7f, stiffness = 250f, visibilityThreshold = 0.001f)

    /* 按压是「一个布尔状态 + 三条弹簧」，不再由手势协程里零散 launch 驱动。
       原先松手是在手势协程尾部 launch 三条回弹；可拖到别的格松手时会同时切页，
       pointerInput 以 cur 为 key 被重启，那几条回弹协程跟着一起没了 ——
       玻璃球就停在胀开态，非得再点一次才缩回去。改成状态驱动：
       pressed 一变，LaunchedEffect 重跑整组弹簧，谁被取消都不影响最终落点。 */
    val pressed = remember { mutableStateOf(false) }
    LaunchedEffect(pressed.value) {
        if (pressed.value) {
            launch { press.animateTo(1f, pressSpec) }
            launch { sxAnim.animateTo(PressedScaleX, sxSpec) }
            launch { syAnim.animateTo(PressedScaleY, sySpec) }
        } else {
            launch { press.animateTo(0f, pressSpec) }
            launch { sxAnim.animateTo(1f, sxSpec) }
            launch { syAnim.animateTo(1f, sySpec) }
        }
    }

    /* 指示片的位置只有一个来源：当前选中的页。
       手势拖动时先跟手，抬手只负责 onSelect，位置仍旧由 cur 拉回去 —— 这样
       「片停在格子 3、页面却停在音乐」这种错位不会出现（页面没切，片就弹回原格）。 */
    LaunchedEffect(cur, items.size) { pos.animateTo(cur.toFloat(), valueSpec) }

    /* 整条胶囊接管手势。按下分两种：
       · 按在**当前选中**那一格上 → 药丸起玻璃、胀开，并且可以跟手拖到别的格；
       · 按在别的格上 → 不动药丸、不弹玻璃，抬手就当点选处理（药丸再滑过去）。
       参考 App 里那枚玻璃只代表"当前选中"，按到别处把它拽过来会显得位置和页面分家。 */
    val dockGesture = Modifier.pointerInput(items.size, cellPx, canSwipe, cur) {
        /* 手势协程有被取消的时候（换页导致上面的 key 变、窗口失焦、别的手势抢指针），
           awaitEachGesture 直接抛出去，下面那段「松手收尾」根本不会跑 —— 结果就是药丸
           永久停在按住的那颗玻璃球上：松手后一直不回默认选中态、边缘色散也一直挂着。
           所以用 try/finally 兜一层，无论如何都把按压状态归零。 */
        try {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val downX = down.position.x
            val downCell = ((downX - insetPx) / cellPx).toInt().coerceIn(0, items.lastIndex)
            val onSelected = downCell == cur
            AppLog.i("dock", "底栏按下 x=${downX.toInt()} 格=$downCell 选中=$cur 玻璃=$onSelected")
            if (onSelected) pressed.value = true
            var dragged = false
            var accum = 0f
            // 跟手位置单独记一份：每帧只留最后一个协程去写 pos，避免快拖时多个 snapTo 乱序回跳
            var followPos = pos.value
            var dragJob: kotlinx.coroutines.Job? = null
            drag(down.id) { change ->
                val dx = change.positionChange().x
                accum += dx
                if (!dragged && kotlin.math.abs(accum) > viewConfiguration.touchSlop) {
                    dragged = true
                    AppLog.i("dock", "底栏开始拖")
                }
                if (dragged && canSwipe && onSelected) {
                    followPos = (followPos + dx / cellPx)
                        .coerceIn(0f, (items.size - 1).toFloat())
                    dragJob?.cancel()
                    dragJob = scope.launch { pos.snapTo(followPos) }
                    change.consume()
                }
            }
            /* 没拖动就按按下的横坐标算：格 i 覆盖 [4dp + i*76dp, 4dp + (i+1)*76dp)，
               格中心落在 i+0.5，所以这里必须向下取整 —— 之前用 roundToInt 一律向上进位，
               点第 2 格会被算成第 3 格，页面和药丸就对不上了。 */
            val hit = if (dragged && onSelected) followPos.roundToInt() else downCell
            val target = hit.coerceIn(0, items.lastIndex)
            // 松手先落「不按」这个状态，弹簧由 LaunchedEffect(pressed) 收回，不依赖本协程活着
            pressed.value = false
            scope.launch {
                /* 松手一定要把药丸送回「该在的那一格」。
                   以前只靠 LaunchedEffect(cur) 收：拖了半格又松手时 target 还是 cur，
                   页面没换、cur 没变、那个 effect 不会再跑，药丸就停在拖到的半路 ——
                   看着就是「松手不回选中页面的位置」。这里显式收一次。 */
                pos.animateTo(target.toFloat(), valueSpec)
            }
            if (target != cur) AppLog.i("dock", "底栏拖到第 ${target + 1} 格 → 切页（松手回收）") else AppLog.i("dock", "底栏停在 ${items[target].first}（松手回收）")
            // 位置不在这里写：交给上面的 LaunchedEffect(cur) 收，片和页永远一致
            onSelect(target)
        }
        } finally {
            // 手势被取消 / 被别的指针顶掉时也要收：按压归零、缩放回 1，药丸不会悬在半空
            AppLog.i("dock", "手势收尾 → 按压归零 p=${press.value}")
            pressed.value = false
        }
    }

    // 每一格只画图标 + 文字；点击/拖动都不挂在格上，交给外层那条手势，避免两套手势互抢
    // 文字按「导航栏标签显示方式」出：自动/始终显示 → 都显示；仅选中 → 只选中的那格显示；不显示 → 只留图标
    val labelsMode = Prefs.get("navLabels", "auto")
    val cells = @Composable { rowModifier: Modifier ->
        Row(rowModifier, verticalAlignment = Alignment.CenterVertically) {
            items.forEachIndexed { i, (label, tabOfItem, selected) ->
                Box(Modifier.weight(1f).height(DockBarH), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        DockGlyph(
                            tab = tabOfItem,
                            color = if (selected) Jin.ink else Jin.inkSoft,
                            modifier = Modifier.size(24.dp)
                        )
                        val showLabel = when (labelsMode) {
                            "never" -> false
                            "selected" -> selected
                            else -> true
                        }
                        if (showLabel) {
                            Text(
                                label, fontSize = 12.sp, lineHeight = 13.sp, maxLines = 1,
                                color = if (selected) Jin.ink else Jin.inkSoft,
                                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    /* 指示片层级照范例 FloatingBottomBar（474–541 行）：
       · 外层 Box 与胶囊同尺寸、不裁剪，按压胀开时才能越过胶囊上下边；
       · 内层 align(CenterStart) 垂直居中、左起 4dp，平移量 = 格号×格宽，
         不再用居中补偿公式（旧公式格宽/总宽一变就会偏出屏幕）；
       · 片高 = 胶囊高 − 8dp，宽 = 一格宽，两端半圆。 */
    val indicatorBase = if (Skin.dark) Color.White else Jin.ink

    /* 液态玻璃的取景：页面内容那一层（AppShell 录的）、药丸自己的位置、药丸的离屏图层。
       按住时才录一层背景做折光，常态一律走画出来的那套（不花 GPU）。 */
    val glassOk = remember { glassLensSupported() }
    val pageBackdrop = LocalPageBackdrop.current
    val pillCoords = remember { mutableStateOf<LayoutCoordinates?>(null) }
    /* 胶囊本身的布局坐标（不跟着药丸平移的那一层）：取景原点每帧由它 + pos 现算。
       平移写在 graphicsLayer 里，布局坐标不会变，所以不能靠药丸自己的坐标去取景。 */
    val barCoords = remember { mutableStateOf<LayoutCoordinates?>(null) }
    /* 底栏自己的内容层（图标 + 文字）。参考 LiquidBottomTabs 里叫 tabsBackdrop：
       那枚药丸采样的是 rememberCombinedBackdrop(页面, 底栏内容) —— 合成一张背景再走镜头，
       所以胀开的玻璃球会把压在它底下的图标一起咬弯。我们以前只采页面层，
       球盖到邻格时左右图标纹丝不动，看着就不像一块真玻璃。 */
    val barContentLayer = rememberGraphicsLayer()
    /* 每帧心跳：玻璃采样在 draw 里读它，读数本身就让这一帧重画，
       页面上的动效（黑胶在转、列表在滚）才会实时透进玻璃里，而不是停在按下那一刻。 */
    val frameTick = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            withFrameMillis { }
            frameTick.value += 1f
        }
    }
    val effectKey = remember { mutableFloatStateOf(-1f) }
    val lensEffect = remember { mutableStateOf<RenderEffect?>(null) }

    val pill = @Composable {
        Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .padding(horizontal = 4.dp)
                .graphicsLayer {
                    translationX = pos.value * cellPx
                    scaleX = sxAnim.value
                    scaleY = syAnim.value
                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                }
                .width(DockItemW)
                // 常态高 = 胶囊高 − 8dp（上下各让 4dp，和参考 indicator 同高），按住时再靠 scale 胀出去
                .height(DockBarH - 8.dp)
                .onGloballyPositioned { pillCoords.value = it }
        ) {
            val p = press.value
            val glassActive = glassOk && pageBackdrop != null && p > 0.02f

            /* ① 玻璃本体：直接让这个节点自己的内容 = 页面像素 + 折光/色散。
               以前的做法是先把页面录进一张 GraphicsLayer，再在 layer.record 里 drawLayer 它，
               最后套 renderEffect —— 实测这条路在 Compose 1.7 上录出来是空的：
               玻璃看着"透明"，其实一个像素都没采到，所以既没有折射也没有形变。
               改成节点级 graphicsLayer{ renderEffect } 才真的把像素折起来。 */
            if (glassActive) {
                Canvas(
                    Modifier.fillMaxSize()
                        .clip(RoundedCornerShape(percent = 50))
                        .graphicsLayer { renderEffect = lensEffect.value }
                ) {
                    val w = size.width
                    val h = size.height
                    /* 参数照参考 LiquidBottomTabs 那枚指示片：lens(10dp, 14dp, 色散)。
                       折光带只有 10dp 宽、往里挤 14dp —— 只在贴边一圈把像素压弯，
                       中间大片保持 1:1 透过去；给太大整块就成鱼眼，反而不像玻璃。 */
                    val key = (w * 7.3f + h * 3.1f) * 1000f + (p * 100f)
                    if (key != effectKey.value) {
                        effectKey.value = key
                        // A.md 草稿镜头：椭圆 SDF 凸起 + 法线折射 + 三路色散 + 菲涅尔细高光；
                        // 设备不支持 AGSL 时回退旧 Kyant 镜头，避免玻璃层变透明。
                        val liquid = liquidDockEffect(
                            LiquidDockSpec(
                                widthPx = w,
                                heightPx = h,
                                bumpCenterXPx = w / 2f,
                                bumpCenterYPx = h / 2f,
                                bumpHeight = p * LIQUID_SCALE_REDUCE,
                                bumpBandPx = with(dens) { LIQUID_BUMP_BAND_DP.dp.toPx() },
                                bumpPullPx = with(dens) { LIQUID_BUMP_PULL_DP.dp.toPx() },
                                isIdle = p < 0.01f,
                                borderWidthPx = with(dens) { LIQUID_BORDER_WIDTH_DP.dp.toPx() }
                            )
                        )
                        lensEffect.value = liquid ?: glassLensEffect(
                            GlassLens(
                                widthPx = w,
                                heightPx = h,
                                radiusPx = h / 2f,
                                refractionHeightPx = 10.dp.toPx() * p,
                                refractionAmountPx = 13.dp.toPx() * p,
                                /* 球里的页面保持锐利，不过高斯：草稿 activeBlur=0，尖字 + 彩边 */
                                blurPx = LIQUID_ACTIVE_BLUR_PX,
                                dispersion = true,
                                chromaticScale = 1f,
                                padPx = 0f
                            )
                        )
                    }
                    /* 取景原点在这里「现算」，不能读布局坐标：药丸的平移和胀开都写在
                       graphicsLayer 里，布局坐标一动不动 —— 拖动时取景还停在按下那一刻，
                       玻璃底下的画面就跟着药丸一起走，看着就是「拖动过程玻璃后面没变化」。
                       改成每帧读 pos / sx / sy 重算，读数本身会让这一帧重画，镜头才跟得上。 */
                    val pageCoords = pageBackdrop?.coords
                    val bar = barCoords.value
                    if (pageCoords != null && bar != null) {
                        val base = try {
                            pageCoords.localPositionOf(bar)
                        } catch (_: Throwable) {
                            Offset.Zero
                        }
                        val sx = sxAnim.value
                        val sy = syAnim.value
                        // 药丸在胶囊里的位置：左起 4dp + 格号×格宽，上下各让 4dp
                        // 缩放绕中心做，可见范围左上角要比未缩放时再往左上让出 (1−s)/2
                        val ox = base.x + 4.dp.toPx() + pos.value * cellPx + (1f - sx) * w / 2f
                        val oy = base.y + 4.dp.toPx() + (1f - sy) * h / 2f
                        translate(-ox, -oy) { drawLayer(pageBackdrop!!.layer) }
                    }
                    // 读一次心跳：这一帧靠它重画，玻璃里的画面才是实时的
                    val tickNow = frameTick.value
                    if (tickNow < 0f) return@Canvas
                    /* 球体本身：不填奶白（填白会把透明玻璃压成厚磨砂块）。
                       照范例 onDrawSurface 只压一层极淡的明暗：浅色页 3% 黑、深色页 3% 白，
                       通透感靠下面的折光 + 色散，不靠乳白托底。 */
                    drawRect(
                        if (Skin.dark) Color.White.copy(alpha = 0.03f * p)
                        else Color.Black.copy(alpha = 0.03f * p)
                    )
                }
            }

            /* ② 装饰层：柔影 / 常态色面 / 高光 / 棱边。玻璃之外和之上的东西都在这儿画。 */
            Canvas(Modifier.fillMaxSize()) {
                /* 用 Path 画真正的胶囊：圆角半径恒等于高度一半。之前用
                   drawRoundRect(cornerRadius = height/2) 再被 graphicsLayer 缩，
                   两端口径会被拉成椭圆，看着就有棱角。 */
                fun capsule(atX: Float, atY: Float, w: Float, h: Float): Path {
                    val r = h / 2f
                    return Path().apply {
                        addRoundRect(RoundRect(atX, atY, atX + w, atY + h, CornerRadius(r, r)))
                    }
                }
                val body = capsule(0f, 0f, size.width, size.height)

                /* 柔和投影：常态也要有。参考里那枚玻璃一直浮在胶囊上面，
                   靠这一圈柔影把轮廓晕开；只画一块硬色块，边上就会显得"有棱角"。
                   按住时投影加深、往外扩，像被手指按起来的液体。 */
                val lift = 0.5f + 0.5f * p
                clipPath(body, clipOp = ClipOp.Difference) {
                    for (i in 1..3) {
                        val e = i * 2.5.dp.toPx() * lift
                        val a = (0.05f - i * 0.013f).coerceAtLeast(0f) * lift
                        drawPath(
                            capsule(
                                -e, -e + 0.5.dp.toPx() * i * lift,
                                size.width + e * 2, size.height + e * 2
                            ),
                            color = Color.Black.copy(alpha = a)
                        )
                    }
                }

                /* 常态色面：深色给 10% 白、浅色给 10% 黑（照参考指示片），
                   不再填到 0.46 那种实心塑料。按住时玻璃自己拿页面像素，这里就不填。 */
                if (!glassActive) {
                    if (Skin.dark) {
                        drawPath(body, color = Color.White.copy(alpha = 0.12f + 0.12f * p))
                    } else {
                        drawPath(body, color = Color.Black.copy(alpha = 0.10f + 0.06f * p))
                    }
                }

                // 面上的玻璃渐变：上亮下暗一层，常态就有，按住再加强
                clipPath(body) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            listOf(
                                Color.White.copy(
                                    alpha = if (glassActive) 0.09f * p else 0.13f + 0.10f * p
                                ),
                                Color.White.copy(alpha = if (glassActive) 0.02f * p else 0.03f),
                                Color.White.copy(alpha = 0f)
                            ),
                            startY = 0f, endY = size.height * 1.05f
                        )
                    )
                    // 底部一点内阴影，托出玻璃厚度
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.6f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.02f + 0.04f * p)
                        ),
                        size = size
                    )
                }

                if (glassActive) {
                    /* 底边内阴影：球被按下去，下半部压一层很淡的暗，不再叠径向白晕（那层白是厚磨砂感的主要来源） */
                    clipPath(body) {
                        drawRect(
                            brush = Brush.verticalGradient(
                                0.55f to Color.Transparent,
                                1f to Color.Black.copy(alpha = 0.05f * p)
                            ),
                            size = size
                        )
                    }
                }

                if (true) {
                    /* 按住才有的一道弱斜向反光；不再画顶部椭圆白斑 —— 范例只靠轮廓细高光，没有顶部亮斑，
                       顶部那块白是按压球看着厚、发闷的另一处来源。 */
                    clipPath(body) {
                        drawRect(
                            brush = Brush.linearGradient(
                                0f to Color.White.copy(alpha = 0.05f + 0.07f * p),
                                0.5f to Color.White.copy(alpha = 0f),
                                1f to Color.White.copy(alpha = 0.02f + 0.03f * p),
                                start = Offset(0f, 0f),
                                end = Offset(size.width, size.height)
                            )
                        )
                    }

                    /* 边缘色散：只有不走真玻璃时才补一圈彩虹棱边；
                       着色器里已经算出色散了，再叠一圈会脏。
                       常温下 p=0，一圈彩虹必须完全消失 —— 之前给了 0.10/0.12 的常数底，
                       松手后药丸边缘就一直挂着一条蓝紫边，看着像没收回常态。 */
                    if (!glassActive) {
                        val rainbow = listOf(
                            Color.White.copy(alpha = 0f),
                            Color(0xFFE24BE2).copy(alpha = 0.48f * p),
                            Color(0xFF4DA8FF).copy(alpha = 0.56f * p),
                            Color.White.copy(alpha = 0f),
                            Color.White.copy(alpha = 0f),
                            Color(0xFFFFD24D).copy(alpha = 0.56f * p),
                            Color(0xFF57E07A).copy(alpha = 0.48f * p),
                            Color.White.copy(alpha = 0f)
                        )
                        drawPath(
                            body,
                            brush = Brush.sweepGradient(
                                rainbow,
                                center = Offset(size.width * 0.5f, size.height * 0.5f)
                            ),
                            style = Stroke(width = 1.5.dp.toPx())
                        )
                    }
                }

                /* 外沿一道细白亮边：常态靠它把"选中的格子"托出来（填色只剩 10% 白），
                   按住再亮一档。不是整圈实线，上亮下隐。 */
                drawPath(
                    body,
                    brush = Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.16f + 0.35f * p),
                            Color.White.copy(alpha = 0.10f + 0.08f * p),
                            Color.White.copy(alpha = 0.04f + 0.02f * p)
                        ),
                        startY = 0f, endY = size.height
                    ),
                    style = Stroke(width = 1.0.dp.toPx())
                )
            }
        }
        }
    }

    if (floating) {
        // 悬浮胶囊：宽度按每格 76dp 自然算出来、居中放，不满铺整屏；胶囊底部离内容 12dp。
        // 玻璃底与内容分层：底只裁自己那块形状，指示片单独浮在它上面、不受裁剪，
        // 按住胀开时才能越过胶囊上下边（参考里指示片的 scale 也是画在胶囊之外）。
        Box(
            Modifier.fillMaxWidth().padding(bottom = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier.width(dockBarWidth(items.size)).height(DockBarH)
                    .onGloballyPositioned { barCoords.value = it },
                contentAlignment = Alignment.Center
            ) {
                /* 图标层单独录一张离屏图层：整条胶囊是玻璃，贴着边的内容（图标、文字）
                   要跟着同一套镜头一起被折弯；录完照常画出来，位置和以前一模一样。 */
                val iconsThroughGlass = glassOk && pageBackdrop != null &&
                    Prefs.get("navGlass", "true").toBoolean()
                Box(
                    Modifier.fillMaxSize()
                        .drawWithContent {
                            barContentLayer.record(
                                size = IntSize(size.width.toInt(), size.height.toInt())
                            ) { this@drawWithContent.drawContent() }
                            // 玻璃在时这里不再自己画一份：屏幕上那套图标由胶囊的折光通道统一出，
                            // 不然就是「一套被球壁带偏 + 一套没折的」叠着，看着像重影
                            if (!iconsThroughGlass) drawLayer(barContentLayer)
                        }
                        .then(dockGesture)
                ) {
                    cells(Modifier.fillMaxSize().padding(horizontal = 4.dp))
                }
                val cellWpx = with(dens) { DockItemW.toPx() }
                val barHpx = with(dens) { DockBarH.toPx() }
                val pillHpx = with(dens) { (DockBarH - 8.dp).toPx() }
                DockGlassBar(
                    modifier = Modifier.matchParentSize(),
                    height = DockBarH,
                    radius = DockBarH / 2
                )
                // 药丸压在玻璃之上：球面自己折页面那一层
                pill()
                // 图标与文字最后画，并且过一遍镜头：贴着胶囊边、贴着球壁的图标会被咬弯
                if (iconsThroughGlass) {
                    DockIconGlass(
                        iconLayer = barContentLayer,
                        // 凸起 = 胀开后的那枚球：中心取胶囊坐标系里的格中心，半径跟 sx 走
                        bumpX = insetPx + pos.value * cellPx + cellWpx / 2f,
                        bumpY = barHpx / 2f,
                        bumpR = cellWpx * sxAnim.value / 2f,
                        bumpRY = pillHpx * syAnim.value / 2f,
                        bumpOn = press.value > 0.04f
                    )
                }
            }
        }
    } else {
        Row(
            Modifier.fillMaxWidth()
                .padding(start = 8.dp, end = 8.dp, bottom = 12.dp)
                .height(DockBarH)
                .clip(shape)
                .background(Jin.card)
                .border(1.dp, Jin.hairline.copy(alpha = 0.6f), shape)
                .then(dockGesture),
            verticalAlignment = Alignment.CenterVertically
        ) { cells(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) }
    }
}

/** 分段页签（CardTabRow 形态）：底轨 + 选中白胶囊 */
@Composable
fun MdSegTabs(labels: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(999.dp))
            .background(Jin.ink.copy(alpha = 0.055f)).padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        labels.forEachIndexed { i, s ->
            val sel = i == selected
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(999.dp))
                    .background(if (sel) Jin.card else Color.Transparent)
                    .then(if (sel) Modifier.border(1.dp, Jin.hairline.copy(alpha = 0.6f), RoundedCornerShape(999.dp)) else Modifier)
                    .then(mdClickable { onSelect(i) })
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    s, fontSize = 13.sp, maxLines = 1,
                    color = if (sel) Jin.ink else Jin.inkSoft,
                    fontWeight = if (sel) FontWeight.Medium else FontWeight.Normal
                )
            }
        }
    }
}

/** 颜色圆点（主题色选择） */
@Composable
fun MdColorDot(color: Color, name: String, selected: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = mdClickable { onClick() }) {
        Box(
            Modifier.size(36.dp).clip(CircleShape).background(color)
                .then(if (selected) Modifier.border(2.dp, Jin.ink.copy(alpha = 0.5f), CircleShape) else Modifier)
        ) {
            if (selected) {
                Icon(
                    Icons.Default.Check, contentDescription = null, tint = Jin.white,
                    modifier = Modifier.align(Alignment.Center).size(18.dp)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(name, fontSize = 11.sp, color = if (selected) Jin.ink else Jin.inkSoft)
    }
}

/** 样式卡（纸色 / 主题卡）：44×56，选中底部强调条 */
@Composable
fun MdStyleCard(
    label: String,
    fill: Color,
    ink: Color,
    selected: Boolean,
    width: Dp = 44.dp,
    onClick: () -> Unit
) {
    Box(
        Modifier.width(width).height(56.dp).clip(RoundedCornerShape(8.dp)).background(fill)
            .then(if (selected) Modifier.border(1.5.dp, Jin.ember, RoundedCornerShape(8.dp)) else Modifier)
            .then(mdClickable { onClick() })
    ) {
        Text(
            label, fontSize = 10.sp, color = ink,
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 3.dp),
            textAlign = TextAlign.Center
        )
        if (selected) {
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(11.dp).background(Jin.ember),
                contentAlignment = Alignment.Center
            ) { Text("✓", fontSize = 8.sp, color = Jin.white) }
        }
    }
}

/** 弹窗：标题 + 内容 + 右下按钮（M3 Surface 卡面） */
@Composable
fun MdDialog(
    title: String?,
    onDismiss: () -> Unit,
    dismissible: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
    buttons: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {}
) {
    Dialog(
        onDismissRequest = { if (dismissible) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = true)
    ) {
        Surface(
            color = Jin.card,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, Jin.hairline.copy(alpha = 0.55f))
        ) {
            Column(
                Modifier.padding(horizontal = 22.dp, vertical = 18.dp)
            ) {
                if (title != null) {
                    Text(title, fontSize = 19.sp, fontWeight = FontWeight.Medium, color = Jin.ink,
                        modifier = Modifier.padding(bottom = 10.dp))
                }
                content()
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically) {
                    buttons()
                }
            }
        }
    }
}

/** 文字按钮（M3 TextButton） */
@Composable
fun androidx.compose.foundation.layout.RowScope.MdTextButton(text: String, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        colors = ButtonDefaults.textButtonColors(contentColor = Jin.ember)
    ) {
        Text(text, fontSize = 14.sp, color = Jin.ember, fontWeight = FontWeight.Medium)
    }
}

/** 实心按钮（M3 Button） */
@Composable
fun androidx.compose.foundation.layout.RowScope.MdFilledButton(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Jin.ember, contentColor = Jin.white),
    ) {
        Text(text, fontSize = 14.sp, color = Jin.white, fontWeight = FontWeight.Medium)
    }
}

/** 小号 tonal 按钮（M3 FilledTonalButton） */
@Composable
fun MdTonalButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = RoundedCornerShape(999.dp),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = if (enabled) Jin.ember.copy(alpha = 0.12f) else Jin.hairline.copy(alpha = 0.5f),
            contentColor = if (enabled) Jin.ember else Jin.inkSoft.copy(alpha = 0.5f)
        ),
    ) {
        Text(text, fontSize = 13.sp, color = if (enabled) Jin.ember else Jin.inkSoft.copy(alpha = 0.5f), fontWeight = FontWeight.Medium)
    }
}

/** 小号 outlined 按钮（M3 OutlinedButton） */
@Composable
fun MdOutlinedButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Jin.ink),
        border = BorderStroke(1.dp, Jin.ink.copy(alpha = 0.22f)),
    ) {
        Text(text, fontSize = 13.sp, color = Jin.ink)
    }
}

/** 空态 */
@Composable
fun MdEmpty(text: String) {
    Box(Modifier.fillMaxWidth().padding(vertical = 44.dp), contentAlignment = Alignment.Center) {
        Text(text, fontSize = 13.sp, color = Jin.inkSoft)
    }
}

/** 可点小卡（横排样式卡容器，带边线） */
@Composable
fun MdSquareCard(text: String, selected: Boolean = false, size: Dp = 44.dp, onClick: () -> Unit) {
    Box(
        Modifier.size(size, 56.dp).clip(RoundedCornerShape(8.dp))
            .background(if (selected) Jin.ember.copy(alpha = 0.12f) else Jin.paper)
            .border(
                if (selected) 1.5.dp else 1.dp,
                if (selected) Jin.ember else Jin.hairline,
                RoundedCornerShape(8.dp)
            )
            .then(mdClickable { onClick() }),
        contentAlignment = Alignment.Center
    ) { Text(text, fontSize = 13.sp, color = if (selected) Jin.ember else Jin.ink) }
}

/** 卡片标题（背景样式那种带右侧按钮的小标题行） */
@Composable
fun MdCardHeader(title: String, desc: String? = null, trailing: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 6.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, color = Jin.ink)
            if (desc != null) Text(desc, fontSize = 12.sp, color = Jin.inkSoft.copy(alpha = 0.8f), modifier = Modifier.padding(top = 2.dp))
        }
        trailing?.invoke()
    }
}

/** 无边框裸卡（M3 Card，放自定义内容：预览、色卡排） */
@Composable
fun MdCard(noPad: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Skin.radiusSection),
        colors = CardDefaults.cardColors(containerColor = Jin.card, contentColor = Jin.ink),
        border = if (Skin.flat) null else BorderStroke(1.dp, Jin.hairline.copy(alpha = 0.55f)),
        elevation = CardDefaults.cardElevation(defaultElevation = if (Skin.flat) 0.dp else 1.dp)
    ) {
        Column(Modifier.padding(if (noPad) 0.dp else 16.dp)) { content() }
    }
}

/** 实心主按钮（M3 Button，弹窗确认这类） */
@Composable
fun MdPrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = RoundedCornerShape(999.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Jin.ember,
            contentColor = Jin.white,
            disabledContainerColor = Jin.ember.copy(alpha = 0.35f),
            disabledContentColor = Jin.white
        ),
    ) {
        Text(text, fontSize = 14.sp, color = Jin.white, fontWeight = FontWeight.Medium)
    }
}

/** 可左右滑的筛选芯片行（参考 M3 FilterChip 排） */
@Composable
fun MdChipRow(
    labels: List<String>,
    selected: Int,
    modifier: Modifier = Modifier,
    onSelect: (Int) -> Unit
) {
    Row(
        modifier.fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        labels.forEachIndexed { i, label ->
            val on = i == selected
            FilterChip(
                selected = on,
                onClick = { onSelect(i) },
                shape = RoundedCornerShape(8.dp),
                label = {
                    Text(
                        label, fontSize = 13.sp,
                        color = if (on) Jin.ember else Jin.inkSoft,
                        fontWeight = if (on) FontWeight.Medium else FontWeight.Normal
                    )
                }
            )
        }
    }
}


/* ────────────────────────────────────────────────────────────────
   以下两个是「我的」页 1:1 参考 MyScreen.kt 时补的：
   · MdFlexTopBar      = GlassMediumFlexibleTopAppBar 的 Material 形态：
                         64dp 固定条 + 会随滚动收起的大标题（28sp → 22sp），没有右侧动作
   · MdSmallPlainButton = SmallPlainButton：透明底、文字 + 前置小图标，右对齐排在行下
   ──────────────────────────────────────────────────────────────── */

/** 折叠大标题顶栏：首屏 40sp/800 大标题，随滚动原位收缩、淡出上移；右侧可挂动作钮 */
@Composable
fun MdFlexTopBar(
    title: String,
    scrollPx: Float,
    actions: (@Composable RowScope.() -> Unit)? = null
) {
    val unit = with(LocalDensity.current) { 64.dp.toPx() }
    val c = (scrollPx / unit).coerceIn(0f, 1f)
    val big = 40f
    val mini = 11f
    val density = LocalDensity.current
    Row(
        Modifier.fillMaxWidth()
            .padding(start = if (isDesktop) 28.dp else 4.dp, top = 14.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            fontSize = (big + (mini - big) * c).sp,
            color = Jin.ink,
            fontWeight = FontWeight(800),
            letterSpacing = (-1).sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).graphicsLayer {
                alpha = 1 - c
                translationY = -with(density) { 14.dp.toPx() } * c
                val s = 1 - 0.16f * c
                scaleX = s; scaleY = s
            }
        )
        if (actions != null) {
            Spacer(Modifier.width(8.dp))
            actions()
        }
    }
}

/** 行下的小文字按钮（透明底 + 前置图标） */
@Composable
fun RowScope.MdSmallPlainButton(icon: ImageVector, text: String, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(999.dp)).then(mdClickable { onClick() })
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = Jin.ember, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, fontSize = 13.sp, color = Jin.ember, fontWeight = FontWeight.Medium)
    }
}




