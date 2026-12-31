package com.king.novels

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect

/**
 * A.md 草稿着色器（LiquidDockGlass.sksl），Android 上映射为 AGSL。
 * 椭圆 SDF 凸起 → 椭圆法线 → UV 折射 → R/G/B 三路色散 → 菲涅尔细高光；
 * isIdle 时直接返回基底，跳过折射色散（旁路优化）。
 */
private const val LIQUID_DOCK_SHADER = """
uniform shader content;
uniform float2 size;
uniform float2 bumpCenter;
uniform float bumpHeight;
uniform float chromaticScale;
uniform float borderWidth;
uniform float bumpBand;
uniform float bumpPull;
uniform int isIdle;

half4 main(float2 fragCoord) {
    float2 p = fragCoord - bumpCenter;

    // SDF 椭圆（左右鼓）
    float ellipseSDF = length(float2(p.x / bumpBand, p.y / bumpPull)) - 1.0;
    float dist = ellipseSDF;

    // 空闲旁路：直接返回基底，跳过昂贵的折射/色散/高光
    if (isIdle != 0) {
        return content.eval(fragCoord);
    }

    // 椭圆法线
    float2 normal = normalize(float2(
        p.x / (bumpBand * bumpBand),
        p.y / (bumpPull * bumpPull)
    ));

    // 折射偏移
    float refractOffset = bumpHeight * saturate(-dist) * 12.0;
    float2 offset = normal * refractOffset;

    // 色散：R/G/B 分别沿法线错位采样
    half r = content.eval(fragCoord + offset * chromaticScale * 1.0).r;
    half g = content.eval(fragCoord + offset * chromaticScale * 0.5).g;
    half b = content.eval(fragCoord + offset * chromaticScale * 0.0).b;
    half3 color = half3(r, g, b);

    // 菲涅尔高光
    float fresnel = pow(1.0 - dot(normal, float2(0.0, -1.0)), 3.0);
    float edge = smoothstep(-borderWidth, 0.0, -dist);
    color += half3(fresnel * edge * 0.75);

    // 基底混合：椭圆内部用折光色散，外部回到基底
    half4 base = content.eval(fragCoord);
    float mask = smoothstep(0.0, 6.0, -dist);
    return half4(mix(base.rgb, color, mask), base.a);
}
"""

internal actual fun liquidDockSupported(): Boolean =
    android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU

internal actual fun liquidDockEffect(spec: LiquidDockSpec): RenderEffect? {
    if (!liquidDockSupported()) return null
    if (spec.widthPx <= 0f || spec.heightPx <= 0f) return null

    val shader = try {
        RuntimeShader(LIQUID_DOCK_SHADER)
    } catch (t: Throwable) {
        AppLog.i("liquid", "shader build failed: " + t.message)
        return null
    }

    try {
        shader.setFloatUniform("size", spec.widthPx, spec.heightPx)
        shader.setFloatUniform("bumpCenter", spec.bumpCenterXPx, spec.bumpCenterYPx)
        shader.setFloatUniform("bumpHeight", spec.bumpHeight)
        shader.setFloatUniform("chromaticScale", LIQUID_CHROMATIC_SCALE)
        shader.setFloatUniform("borderWidth", spec.borderWidthPx)
        shader.setFloatUniform("bumpBand", spec.bumpBandPx)
        shader.setFloatUniform("bumpPull", spec.bumpPullPx)
        shader.setIntUniform("isIdle", if (spec.isIdle) 1 else 0)
    } catch (t: Throwable) {
        AppLog.i("liquid", "uniform set failed: " + t.message)
        return null
    }

    return AndroidRenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
}
