package com.king.novels

import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap

/**
 * 用网格把纸弯成卷筒画出来：正面一遍（平纸 + 卷筒前半，被卷过去的顶点压到卷顶），
 * 背面一遍（纸色 + 镜像淡墨，盖住折回来的那半张）。
 * 安卓端走原生 drawBitmapMesh，桌面端退化成直接贴图。
 */
expect fun drawCurlMesh(
    canvas: Canvas,
    sheet: ImageBitmap,
    under: ImageBitmap,
    pose: CurlPose,
    width: Float,
    height: Float,
    mirror: Boolean,
    paperArgb: Int
)
