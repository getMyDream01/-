package com.king.novels

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntSize

/**
 * 液态玻璃（Liquid Glass）取样参数，单位全是 px。
 *
 * 出处：Kyant0/AndroidLiquidGlass（Apache-2.0）里的 `BackdropEffectScope.lens()`
 * —— `refractionHeight` = 边缘折光带宽度，`refractionAmount` = 折光把背景往里推的像素量，
 * `blurPx` = 先把背景糊掉多少，`dispersion` = 是否做色散（R/G/B 分别沿法线错位采样）。
 */
internal data class GlassLens(
    val widthPx: Float,
    val heightPx: Float,
    val radiusPx: Float,
    val refractionHeightPx: Float,
    val refractionAmountPx: Float,
    val blurPx: Float,
    val dispersion: Boolean,
    val padPx: Float,
    /** 色散强度倍率：1f 照参考，调小则彩边收敛、球心不脏 */
    val chromaticScale: Float = 1f,
    /* 药丸那颗「凸起的玻璃球」在底栏玻璃面上的位置与隆起量。
       球压在胶囊上时，球壁附近的图标会被这圈凸起带偏 + 散出彩边，
       看上去才是同一块玻璃被顶起了一个泡，而不是两个互不相干的图层。 */
    val bumpCenterXPx: Float = 0f,
    val bumpCenterYPx: Float = 0f,
    val bumpRadiusPx: Float = 0f,
    val bumpRadiusYPx: Float = 0f,
    val bumpBandPx: Float = 0f,
    val bumpPullPx: Float = 0f,
    val bumpOn: Boolean = false
)

/** 这台设备能不能跑 AGSL 折光（Android 只有 API 33+ 有 RuntimeShader） */
internal expect fun glassLensSupported(): Boolean

/** 造一个「模糊 + 圆角折光（可选色散）」的 RenderEffect；不支持时返回 null */
internal expect fun glassLensEffect(spec: GlassLens): RenderEffect?

/** 只做高斯模糊（底栏那种"磨砂玻璃"用它） */
internal expect fun glassBlurEffect(radiusPx: Float): RenderEffect?

/**
 * 页面内容的离屏图层：玻璃要从这里采样「玻璃底下压着什么」。
 * 参考项目里叫 Backdrop（`rememberLayerBackdrop()` + `layerBackdrop()`）。
 */
internal class PageBackdrop(val layer: GraphicsLayer) {
    /** 这一层在窗口里的位置，用来把玻璃自己那块矩形换算到图层坐标系 */
    var coords: LayoutCoordinates? by mutableStateOf(null)
}

/**
 * 自研录制层（与书架壳 / 底栏玻璃同源，已验证可用）：把二级页内容录进离屏图层，
 * 供顶栏磨砂玻璃采样。设备不支持时返回 null，顶栏退回普通纸色面。
 * 注意：com.kyant.backdrop 的 LayerBackdrop 录制路径在本版 Compose 上录空，勿再用。
 */
@Composable
internal fun rememberPageBackdrop(): PageBackdrop? {
    val layer = rememberGraphicsLayer()
    val ok = glassLensSupported()
    return remember(layer, ok) { if (ok) PageBackdrop(layer) else null }
}

/** 把内容容器录制进 [pb] 的离屏图层，并记录自身布局坐标；采样端据此换算取景偏移。 */
internal fun Modifier.pageBackdropRecord(pb: PageBackdrop?): Modifier {
    if (pb == null) return this
    return this
        .onGloballyPositioned { pb.coords = it }
        .drawWithContent {
            pb.layer.record(IntSize(size.width.toInt(), size.height.toInt())) { this@drawWithContent.drawContent() }
            drawLayer(pb.layer)
        }
}

internal val LocalPageBackdrop = compositionLocalOf<PageBackdrop?> { null }
