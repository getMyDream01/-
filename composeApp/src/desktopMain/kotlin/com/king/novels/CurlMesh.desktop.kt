package com.king.novels

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap

/** 桌面端没有 drawBitmapMesh，退化成一页贴一页；手机上走原生网格卷曲。 */
actual fun drawCurlMesh(
    canvas: Canvas,
    sheet: ImageBitmap,
    under: ImageBitmap,
    pose: CurlPose,
    width: Float,
    height: Float,
    mirror: Boolean,
    paperArgb: Int
) {
    canvas.drawImage(under, Offset.Zero, androidx.compose.ui.graphics.Paint())
    if (pose.isFlat) canvas.drawImage(sheet, Offset.Zero, androidx.compose.ui.graphics.Paint())
}
