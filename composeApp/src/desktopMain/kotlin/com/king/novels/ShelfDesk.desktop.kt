package com.king.novels

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

/** 桌面端没有拟物书架（那套预渲染依赖 android.graphics），退回经典书架 */
@Composable
actual fun ShelfDeskHost(
    novels: List<NovelInfo>,
    onOpen: (String, Int) -> Unit,
    onImport: () -> Unit,
    onClassic: () -> Unit,
    modifier: Modifier
) {
    androidx.compose.runtime.LaunchedEffect(Unit) { onClassic() }
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text("拟物书架只在手机端可用", color = androidx.compose.ui.graphics.Color(0xFF9A9080))
    }
}
