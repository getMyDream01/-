package com.king.novels

import androidx.compose.ui.graphics.RenderEffect

/** 桌面端先不接 AGSL 草稿镜头，保持画出来的那套玻璃 */
internal actual fun liquidDockSupported(): Boolean = false

internal actual fun liquidDockEffect(spec: LiquidDockSpec): RenderEffect? = null
