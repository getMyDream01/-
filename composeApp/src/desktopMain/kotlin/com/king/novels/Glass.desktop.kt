package com.king.novels

import androidx.compose.ui.graphics.RenderEffect

/** 桌面端先不接：没有 AGSL，保持画出来的那套玻璃 */
internal actual fun glassLensSupported(): Boolean = false

internal actual fun glassLensEffect(spec: GlassLens): RenderEffect? = null

internal actual fun glassBlurEffect(radiusPx: Float): RenderEffect? = null
