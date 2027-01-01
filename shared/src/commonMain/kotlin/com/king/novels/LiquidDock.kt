package com.king.novels

import androidx.compose.ui.graphics.RenderEffect

/**
 * 按用户提供的 A.md 草稿落地的液态 Dock 镜头规格。
 *
 * 与既有 Kyant 路线（Glass.kt / Glass.android.kt）并列：这套着色器按草稿实现
 * 椭圆 SDF 凸起、椭圆法线折射、R/G/B 三路色散、菲涅尔细高光与空闲旁路。
 */

/** 球壁左右鼓包带宽（dp），草稿 42 */
internal const val LIQUID_BUMP_BAND_DP = 42f
/** 球壁上下鼓包带宽（dp），草稿 28 */
internal const val LIQUID_BUMP_PULL_DP = 28f
/** 色散强度倍率，草稿 1.0 */
internal const val LIQUID_CHROMATIC_SCALE = 1f
/** 空闲基底模糊（px），草稿 24 */
internal const val LIQUID_IDLE_BLUR_PX = 24f
/** 凸起球内部模糊（px），草稿 0：球内文字锐利 */
internal const val LIQUID_ACTIVE_BLUR_PX = 0f
/** 菲涅尔亮边宽度（dp），草稿 1.2 */
internal const val LIQUID_BORDER_WIDTH_DP = 1.2f
/** 按压放大缩减系数：1 − 1/15，草稿 */
internal const val LIQUID_SCALE_REDUCE = 1f - 1f / 15f

/** A.md 草稿镜头参数（单位 px） */
internal data class LiquidDockSpec(
    val widthPx: Float,
    val heightPx: Float,
    /** 凸起椭圆中心（镜头局部坐标） */
    val bumpCenterXPx: Float,
    val bumpCenterYPx: Float,
    /** 凸起高度 0..1，已乘缩减系数 */
    val bumpHeight: Float,
    /** 椭圆半轴/壁宽（px） */
    val bumpBandPx: Float,
    val bumpPullPx: Float,
    /** 空闲旁路：true 时着色器直接返回基底，跳过折射色散 */
    val isIdle: Boolean,
    val borderWidthPx: Float
)

/** 这台设备能不能跑 AGSL 草稿镜头（Android API 33+） */
internal expect fun liquidDockSupported(): Boolean

/** 造 A.md 草稿的「椭圆凸起 + 折射 + 色散 + 菲涅尔」RenderEffect；不支持返回 null */
internal expect fun liquidDockEffect(spec: LiquidDockSpec): RenderEffect?
