package com.king.novels

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 调数值时把整块面板让开：手指按在步进器/滑块上，面板整体隐去，
 * 只留一枚数值药丸，能看见整页排版跟着变；手一松面板就回来。
 */
object SheetDrag {
    var active by mutableStateOf(false)
    var tip by mutableStateOf("")
}

/** 按住即隐面板；tip 在按下的那一刻取值，拖动中值变了也不会重建手势 */
fun Modifier.hideSheetOnPress(tip: () -> String = { "" }): Modifier = this.pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        SheetDrag.tip = tip()
        SheetDrag.active = true
        waitForUpOrCancellation()
        SheetDrag.active = false
    }
}

/**
 * 带位移阈值的点按：快速横/竖滑超过 [slop] 不当作点击，避免列表被拖动误触跳转。
 * 松手时按「落点—抬手位置」直接比对，不依赖中间 Move 事件是否被批量分发。
 */
fun Modifier.thresholdTap(slop: Dp = 24.dp, onClick: () -> Unit): Modifier = this.pointerInput(slop) {
    val slopPx = slop.toPx()
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val up = waitForUpOrCancellation()
        if (up != null && (up.position - down.position).getDistance() <= slopPx) onClick()
    }
}

/**
 * 界面小零件：分组标题、列表行、步进器、分段胶囊、方形动作键。
 * 参考番茄那套「青绿小标题 + 白卡 + 副标题 + 箭头」的设置语言，
 * 书架/我的/设置/阅读面板共用同一套，免得每页各写一遍。
 */

/** 分组小标题：对齐参考项目 SectionTitle / AdaptiveTitle —— 12sp、次要色、无青绿、无字距 */
@Composable
fun GroupLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text, fontSize = 12.sp, fontWeight = FontWeight.Medium,
        color = Jin.inkSoft,
        modifier = modifier.padding(start = 4.dp, top = 2.dp, bottom = 6.dp)
    )
}

/** 列表行：对齐参考项目 SettingItem —— 标题 16sp、描述 12sp、尾值用主题色、右侧 Chevron */
@Composable
fun NavRow(
    icon: ImageVector,
    title: String,
    subtitle: String = "",
    trailing: String = "",
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { if (enabled) onClick() }
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon, contentDescription = null,
            tint = if (enabled) Jin.inkSoft else Jin.inkFaint.copy(alpha = 0.5f),
            modifier = Modifier.size(21.dp)
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title, fontSize = 16.sp,
                color = if (enabled) Jin.ink else Jin.inkFaint,
                fontWeight = FontWeight.Normal
            )
            if (subtitle.isNotEmpty()) {
                Text(
                    subtitle, fontSize = 12.sp, color = Jin.inkSoft.copy(alpha = 0.8f),
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        if (trailing.isNotEmpty()) {
            Text(trailing, fontSize = 13.sp, color = Jin.ember)
            Spacer(Modifier.width(8.dp))
        }
        Icon(
            androidx.compose.material.icons.Icons.Default.KeyboardArrowRight,
            contentDescription = null,
            tint = Jin.inkSoft, modifier = Modifier.size(20.dp)
        )
    }
}

/** 带开关的列表行：图标 + 主标题 + 副标题 + 右侧 Switch（点整行也能切） */
@Composable
fun NavSwitch(
    icon: ImageVector,
    title: String,
    subtitle: String = "",
    checked: Boolean,
    onToggle: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onToggle() }
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = Jin.inkSoft, modifier = Modifier.size(21.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, color = Jin.ink)
            if (subtitle.isNotEmpty()) {
                Text(subtitle, fontSize = 12.sp, color = Jin.inkSoft.copy(alpha = 0.8f), modifier = Modifier.padding(top = 2.dp))
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = Jin.white,
                checkedTrackColor = Jin.ember,
                uncheckedThumbColor = Color(0xFFD8D2C6),
                uncheckedTrackColor = Jin.hairline.copy(alpha = 0.55f),
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}

/** 白卡包一组行（行间自己插 DividerLine）：16dp 圆角、发丝线 */
@Composable
fun NavCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Jin.card,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Jin.hairline.copy(alpha = 0.55f))
    ) {
        Column { content() }
    }
}

/** 步进器一行：标题 + [− 值 +] 胶囊（对齐 SliderSettingItem 的行尾形态） */
@Composable
fun StepRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    unit: String = "",
    canMinus: Boolean = true,
    canPlus: Boolean = true,
    onMinus: () -> Unit,
    onPlus: () -> Unit
) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 16.sp, color = Jin.ink, modifier = Modifier.weight(1f))
        Row(
            Modifier.background(Jin.paper, RoundedCornerShape(999.dp))
                .border(1.dp, Jin.hairline.copy(alpha = 0.6f), RoundedCornerShape(999.dp))
                .padding(horizontal = 2.dp, vertical = 1.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StepCircle("−", canMinus, onMinus)
            Text(
                if (unit.isEmpty()) value else "$value$unit",
                fontSize = 13.sp, color = Jin.ink, maxLines = 1, textAlign = TextAlign.Center,
                modifier = Modifier.width(46.dp)
            )
            StepCircle("+", canPlus, onPlus)
        }
    }
}

@Composable
fun StepCircle(label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(26.dp)
            .clip(RoundedCornerShape(999.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { if (enabled) onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            label, fontSize = 16.sp, fontFamily = FontFamily.Serif,
            color = if (enabled) Jin.ink else Jin.inkFaint.copy(alpha = 0.45f)
        )
    }
}

/** 分段胶囊：对齐 CardTabRow —— 底轨 + 选中白胶囊 + 发丝描边 */
@Composable
fun SegRow(
    items: List<String>,
    selected: Int,
    modifier: Modifier = Modifier,
    onSelect: (Int) -> Unit
) {
    Row(
        modifier.fillMaxWidth()
            .background(Jin.ink.copy(alpha = 0.055f), RoundedCornerShape(999.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        items.forEachIndexed { i, t ->
            val sel = i == selected
            Box(
                Modifier.weight(1f)
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (sel) Jin.card else Color.Transparent)
                    .then(
                        if (sel) Modifier.border(1.dp, Jin.hairline.copy(alpha = 0.6f), RoundedCornerShape(999.dp))
                        else Modifier
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onSelect(i) }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    t, fontSize = 13.sp,
                    color = if (sel) Jin.ink else Jin.inkSoft,
                    fontWeight = if (sel) FontWeight.Medium else FontWeight.Normal,
                    maxLines = 1
                )
            }
        }
    }
}

/** 方形动作键（书籍详情那排）：64 方块 + 图标 + 文字 */
@Composable
fun SquareAction(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(60.dp)
                .background(Jin.card, RoundedCornerShape(18.dp))
                .border(1.dp, Jin.hairline, RoundedCornerShape(18.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { if (enabled) onClick() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon, contentDescription = null,
                tint = if (enabled) Jin.ink.copy(alpha = 0.85f) else Jin.inkFaint.copy(alpha = 0.45f),
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            label, fontSize = 11.sp,
            color = if (enabled) Jin.inkSoft else Jin.inkFaint.copy(alpha = 0.5f),
            maxLines = 1
        )
    }
}

/** 小圆钮：白底 + 图标或单字，直径默认 34 */
@Composable
fun RoundGhost(
    label: String,
    modifier: Modifier = Modifier,
    diameter: androidx.compose.ui.unit.Dp = 34.dp,
    onClick: () -> Unit
) {
    Box(
        modifier.size(diameter)
            .background(Jin.card, RoundedCornerShape(999.dp))
            .border(1.dp, Jin.hairline, RoundedCornerShape(999.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = 15.sp, color = Jin.inkSoft, fontFamily = FontFamily.Serif)
    }
}

/** 半透明圆图标钮：浮在纸面上的工具条用 */
@Composable
fun GlassRound(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    diameter: androidx.compose.ui.unit.Dp = 42.dp,
    tint: Color = Jin.ink,
    onClick: () -> Unit
) {
    Box(
        modifier.size(diameter)
            .background(tint.copy(alpha = 0.06f), RoundedCornerShape(999.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint.copy(alpha = 0.82f), modifier = Modifier.size(diameter * 0.46f))
    }
}

/** 卡片里的一行纯文本 + 右侧值（无箭头，不可点） */
@Composable
fun PlainRow(label: String, value: String, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 14.sp, color = Jin.ink, modifier = Modifier.weight(1f))
        Text(value, fontSize = 12.sp, color = Jin.inkFaint)
    }
}

/** 面板顶部：小横条 + 标题 + 可选关闭 */
@Composable
fun SheetHead(title: String, subtitle: String = "", onClose: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Spacer(Modifier.weight(1f))
            Text(
                title, fontFamily = FontFamily.Serif, fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold, color = Jin.ink
            )
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                if (onClose != null) {
                    Box(
                        Modifier.size(30.dp)
                            .background(Jin.ink.copy(alpha = 0.05f), RoundedCornerShape(999.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onClose() },
                        contentAlignment = Alignment.Center
                    ) { Text("×", fontSize = 16.sp, color = Jin.inkSoft) }
                }
            }
        }
        if (subtitle.isNotEmpty()) {
            Spacer(Modifier.height(3.dp))
            Text(subtitle, fontSize = 11.sp, color = Jin.inkFaint, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        }
    }
}
