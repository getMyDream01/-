package com.king.novels

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates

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

internal val LocalPageBackdrop = compositionLocalOf<PageBackdrop?> { null }
