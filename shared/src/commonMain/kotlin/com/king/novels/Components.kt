package com.king.novels

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun JinCard(
    modifier: Modifier = Modifier,
    padding: Dp = 16.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val base = modifier
        .background(Jin.card, RoundedCornerShape(16.dp))
        .then(if (onClick != null) Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() }, indication = null
        ) { onClick() } else Modifier)
        .padding(padding)
    Column(base) { content() }
}

/** 极细描边卡片（白底 + 发丝线，不用阴影） */
@Composable
fun HairCard(
    modifier: Modifier = Modifier,
    padding: Dp = 16.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth()
            .then(
                if (onClick != null) Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() }, indication = null
                ) { onClick() } else Modifier
            ),
        color = Jin.card,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Jin.hairline.copy(alpha = 0.55f))
    ) {
        Column(Modifier.padding(padding)) { content() }
    }
}

@Composable
fun SectionRow(
    icon: ImageVector,
    title: String,
    trailing: String = "",
    onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = Jin.inkSoft, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(title, fontSize = 15.sp, color = Jin.ink, modifier = Modifier.weight(1f))
        if (trailing.isNotEmpty()) {
            Text(trailing, fontSize = 12.sp, color = Jin.inkFaint)
            Spacer(Modifier.width(8.dp))
        }
        Text("›", fontSize = 18.sp, color = Jin.inkFaint)
    }
}

@Composable
fun DividerLine(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(Jin.hairline.copy(alpha = 0.55f)))
}

@Composable
fun PillButton(
    text: String,
    modifier: Modifier = Modifier,
    filled: Boolean = true,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val bg = if (filled) Jin.ember else Color.Transparent
    val fg = if (filled) Jin.white else Jin.ink
    Box(
        modifier = modifier
            .then(
                if (filled) Modifier.background(bg, RoundedCornerShape(999.dp))
                else Modifier.background(Color.Transparent, RoundedCornerShape(999.dp))
                    .then(Modifier.padding(0.dp))
            )
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                if (enabled) onClick()
            }
            .padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text, fontSize = 14.sp, color = if (enabled) fg else fg.copy(alpha = 0.4f),
            fontWeight = if (filled) FontWeight.Medium else FontWeight.Normal
        )
    }
}

@Composable
fun PageTitle(text: String, subtitle: String = "") {
    Column {
        Text(text, fontFamily = FontFamily.Serif, fontSize = 28.sp, fontWeight = FontWeight.SemiBold,
            color = Jin.ink, lineHeight = 34.sp)
        if (subtitle.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(subtitle, fontSize = 12.sp, color = Jin.inkFaint)
        }
    }
}

@Composable
fun OutlinePill(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .background(Color.Transparent, RoundedCornerShape(999.dp))
            .border(1.dp, Jin.hairline.copy(alpha = 0.75f), RoundedCornerShape(999.dp))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onClick() }
            .padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 14.sp, color = Jin.ink)
    }
}

@Composable
fun EmptyHint(text: String) {
    Box(Modifier.fillMaxWidth().padding(vertical = 40.dp), contentAlignment = Alignment.Center) {
        Text(text, fontSize = 13.sp, color = Jin.inkFaint)
    }
}

@Composable
fun StatusDot(connected: Boolean, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(6.dp)
                .background(if (connected) Jin.ok else Jin.ember, RoundedCornerShape(999.dp))
        )
        Spacer(Modifier.width(6.dp))
        Text(text, fontSize = 11.sp, color = Jin.inkFaint)
    }
}
