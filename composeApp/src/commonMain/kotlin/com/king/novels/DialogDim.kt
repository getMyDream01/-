package com.king.novels

import androidx.compose.runtime.Composable

/**
 * 把当前 Dialog 窗口的遮罩调成全透明。
 * 阅读区里的二级/三级弹层（目录、书签、搜索、笔记、跳章、链接）只要纸面本身，
 * 不要系统那层 0.6 的黑罩——压在正文上看不清字。
 * 安卓侧靠 DialogWindowProvider 改窗口 dimAmount，桌面侧是空实现。
 */
@Composable
expect fun DialogNoDim()
