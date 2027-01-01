package com.king.novels

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider

@Composable
actual fun DialogNoDim() {
    val view = LocalView.current
    val win = (view.parent as? DialogWindowProvider)?.window
    SideEffect { win?.setDimAmount(0f) }
}
