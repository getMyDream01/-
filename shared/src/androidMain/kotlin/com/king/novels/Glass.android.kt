package com.king.novels

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect

/* ── 圆角矩形有向距离场（SDF） ────────────────────────────────────────────
   出自 Kyant0/AndroidLiquidGlass（Apache-2.0, internal/Shaders.kt）。
   玻璃边缘的折光就是靠这个 SDF 算出来的：到边界的距离 → 法线方向 → 采样偏移。 */
private const val SDF = """
float radiusAt(float2 centeredCoord, float4 radii) {
    if (centeredCoord.x >= 0.0) {
        if (centeredCoord.y <= 0.0) return radii.y;
        else return radii.z;
    } else {
        if (centeredCoord.y <= 0.0) return radii.x;
        else return radii.w;
    }
}

float sdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    float outside = length(max(cornerCoord, 0.0)) - radius;
    float inside = min(max(cornerCoord.x, cornerCoord.y), 0.0);
    return outside + inside;
}

float2 gradSdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    if (cornerCoord.x >= 0.0 || cornerCoord.y >= 0.0) {
        return sign(coord) * normalize(max(cornerCoord, 0.0));
    } else {
        float gradX = step(cornerCoord.y, cornerCoord.x);
        return sign(coord) * float2(gradX, 1.0 - gradX);
    }
}"""

/** 只有折光、不带色散 */
private const val REFRACTION = """
uniform shader content;

uniform float2 size;
uniform float2 offset;
uniform float4 cornerRadii;
uniform float refractionHeight;
uniform float refractionAmount;
uniform float depthEffect;
uniform float blurRadius;
uniform float2 bumpCenter;
uniform float bumpRadius;
uniform float bumpRadiusY;
uniform float bumpBand;
uniform float bumpPull;
uniform float bumpOn;

$SDF

float circleMap(float x) {
    return 1.0 - sqrt(1.0 - x * x);
}

/* 自己做的高斯：内置 createBlurEffect 挂在这条 RenderEffect 链上不生效（实测糊不出来），
   所以直接在着色器里双环 25 点采样。radius<=0.5 直接原样取值，不白花采样。 */
half4 blurred(float2 c, float radius) {
    if (radius <= 0.5) {
        return content.eval(c);
    }
    half4 sum = content.eval(c) * 8.0;
    for (int i = 0; i < 12; i++) {
        float a = float(i) * 0.5235988;
        float2 d = float2(cos(a), sin(a));
        sum += content.eval(c + d * (radius * 0.20));
        sum += content.eval(c + d * (radius * 0.36));
        sum += content.eval(c + d * (radius * 0.52));
        sum += content.eval(c + d * (radius * 0.68));
        sum += content.eval(c + d * (radius * 0.84));
        sum += content.eval(c + d * radius);
    }
    return sum / 80.0;
}

half4 main(float2 coord) {
    /* 球壁先算：胶囊中间那片会走下面"直接取样"的早退路径，
       写在后头就永远轮不到它 —— 这正是上一版图标纹丝不动的原因。 */
    /* 球是椭圆（宽 sx 倍、高 sy 倍），用归一化距离判球壁：
       按圆算的话球下方一大片会被误伤，底下的文字会被复制一份出来。 */
    float ry = max(bumpRadiusY, 0.001);
    float2 dv = coord - bumpCenter;
    float2 rel = dv / float2(max(bumpRadius, 0.001), ry);
    float nd = length(rel);
    /* 球体内部不动（否则球里那枚图标会被拉成一圈彩虹），只有球壁外这一圈被带出去 */
    float outside = clamp((nd - 1.0) * min(bumpRadius, ry) / bumpBand, 0.0, 1.0);
    float ins = step(1.0, nd);
    float t = 1.0 - outside;
    float k = t * t * ins * bumpOn;
    float2 dir = dv / max(length(dv), 0.001);
    /* 只在球的左右两侧起鼓：上下两侧压下去会把球下方的文字复制出一份 */
    k *= smoothstep(0.55, 0.95, abs(dir.x));
    float pull = bumpPull * k;
    /* 球壁只做位移，不按 R/G/B 分三次采样：
       拖动时这道带会一路扫过邻格图标和文字，分通道出来是一条条彩虹横杠，看着脏。
       彩边留给药丸自己的镜头（边缘色散）去出。 */
    half4 bumpColor = content.eval(coord - dir * pull);

    float2 halfSize = size * 0.5;
    float2 centeredCoord = (coord + offset) - halfSize;
    float radius = radiusAt(centeredCoord, cornerRadii);

    float sd = sdRoundedRect(centeredCoord, halfSize, radius);
    half4 capsuleColor;
    if (-sd >= refractionHeight) {
        capsuleColor = blurred(coord, blurRadius);
    } else {
        sd = min(sd, 0.0);
        float d = circleMap(1.0 - -sd / refractionHeight) * refractionAmount;
        float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
        float2 grad = normalize(gradSdRoundedRect(centeredCoord, halfSize, gradRadius) + depthEffect * normalize(centeredCoord));
        capsuleColor = blurred(coord + d * grad, blurRadius);
    }
    if (pull > 0.5) {
        return bumpColor;
    }
    return capsuleColor;
}"""

/** 折光 + 色散：R/G/B 沿同一条法线按不同倍数错位采样，边缘就散出青/黄/品红 */
private const val REFRACTION_DISPERSION = """
uniform shader content;

uniform float2 size;
uniform float2 offset;
uniform float4 cornerRadii;
uniform float refractionHeight;
uniform float refractionAmount;
uniform float depthEffect;
uniform float chromaticAberration;
uniform float blurRadius;
uniform float2 bumpCenter;
uniform float bumpRadius;
uniform float bumpRadiusY;
uniform float bumpBand;
uniform float bumpPull;
uniform float bumpOn;

$SDF

float circleMap(float x) {
    return 1.0 - sqrt(1.0 - x * x);
}

half4 blurred(float2 c, float radius) {
    if (radius <= 0.5) {
        return content.eval(c);
    }
    half4 sum = content.eval(c) * 8.0;
    for (int i = 0; i < 12; i++) {
        float a = float(i) * 0.5235988;
        float2 d = float2(cos(a), sin(a));
        sum += content.eval(c + d * (radius * 0.20));
        sum += content.eval(c + d * (radius * 0.36));
        sum += content.eval(c + d * (radius * 0.52));
        sum += content.eval(c + d * (radius * 0.68));
        sum += content.eval(c + d * (radius * 0.84));
        sum += content.eval(c + d * radius);
    }
    return sum / 80.0;
}

half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centeredCoord = (coord + offset) - halfSize;
    float radius = radiusAt(centeredCoord, cornerRadii);

    float sd = sdRoundedRect(centeredCoord, halfSize, radius);
    if (-sd >= refractionHeight) {
        return content.eval(coord);
    }
    sd = min(sd, 0.0);

    float d = circleMap(1.0 - -sd / refractionHeight) * refractionAmount;
    float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
    float2 grad = normalize(gradSdRoundedRect(centeredCoord, halfSize, gradRadius) + depthEffect * normalize(centeredCoord));

    float2 refractedCoord = coord + d * grad;
    float dispersionIntensity = chromaticAberration * ((centeredCoord.x * centeredCoord.y) / (halfSize.x * halfSize.y));
    float2 dispersedCoord = d * grad * dispersionIntensity;

    half4 color = half4(0.0);

    half4 red = blurred(refractedCoord + dispersedCoord, blurRadius);
    color.r += red.r / 3.5;
    color.a += red.a / 7.0;

    half4 orange = blurred(refractedCoord + dispersedCoord * (2.0 / 3.0), blurRadius);
    color.r += orange.r / 3.5;
    color.g += orange.g / 7.0;
    color.a += orange.a / 7.0;

    half4 yellow = blurred(refractedCoord + dispersedCoord * (1.0 / 3.0), blurRadius);
    color.r += yellow.r / 3.5;
    color.g += yellow.g / 3.5;
    color.a += yellow.a / 7.0;

    half4 green = blurred(refractedCoord, blurRadius);
    color.g += green.g / 3.5;
    color.a += green.a / 7.0;

    half4 cyan = blurred(refractedCoord - dispersedCoord * (1.0 / 3.0), blurRadius);
    color.g += cyan.g / 3.5;
    color.b += cyan.b / 3.0;
    color.a += cyan.a / 7.0;

    half4 blue = blurred(refractedCoord - dispersedCoord * (2.0 / 3.0), blurRadius);
    color.b += blue.b / 3.0;
    color.a += blue.a / 7.0;

    half4 purple = blurred(refractedCoord - dispersedCoord, blurRadius);
    color.r += purple.r / 7.0;
    color.b += purple.b / 3.0;
    color.a += purple.a / 7.0;

    // vibrancy（参考 effects { vibrancy(); blur(); lens() } 里的第一步）：
    // 玻璃里的颜色提纯一点，透明度上来之后才不会糊成一层灰。
    float luma = 0.299 * float(color.r) + 0.587 * float(color.g) + 0.114 * float(color.b);
    color.r = half(clamp(luma + (float(color.r) - luma) * 1.35, 0.0, 1.0));
    color.g = half(clamp(luma + (float(color.g) - luma) * 1.35, 0.0, 1.0));
    color.b = half(clamp(luma + (float(color.b) - luma) * 1.35, 0.0, 1.0));

    return color;
}"""

internal actual fun glassLensSupported(): Boolean =
    android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU

internal actual fun glassBlurEffect(radiusPx: Float): RenderEffect? {
    if (!glassLensSupported()) return null
    if (radiusPx <= 0.05f) return null
    val blur = AndroidRenderEffect.createBlurEffect(radiusPx, radiusPx, Shader.TileMode.CLAMP)
    return blur.asComposeRenderEffect()
}

internal actual fun glassLensEffect(spec: GlassLens): RenderEffect? {
    if (!glassLensSupported()) return null
    if (spec.widthPx <= 0f || spec.heightPx <= 0f) return null

    val shader = try {
        RuntimeShader(if (spec.dispersion) REFRACTION_DISPERSION else REFRACTION)
    } catch (t: Throwable) {
        AppLog.i("glass", "shader build failed: " + t.message)
        return null
    }
    try {
        val r = spec.radiusPx.coerceAtLeast(0f)
        shader.setFloatUniform("size", spec.widthPx, spec.heightPx)
        shader.setFloatUniform("offset", -spec.padPx, -spec.padPx)
        shader.setFloatUniform("cornerRadii", floatArrayOf(r, r, r, r))
        shader.setFloatUniform("refractionHeight", spec.refractionHeightPx.coerceAtLeast(0.001f))
        // 参考里传的是负值：把背景往玻璃内侧挤，边缘才像被透镜吸进来
        shader.setFloatUniform("refractionAmount", -spec.refractionAmountPx)
        shader.setFloatUniform("depthEffect", 0f)
        shader.setFloatUniform("blurRadius", spec.blurPx.coerceAtLeast(0f))
        if (spec.dispersion) {
            shader.setFloatUniform("chromaticAberration", spec.chromaticScale)
        }
        shader.setFloatUniform(
            "bumpCenter", spec.bumpCenterXPx, spec.bumpCenterYPx
        )
        shader.setFloatUniform("bumpRadius", spec.bumpRadiusPx.coerceAtLeast(0.001f))
        shader.setFloatUniform(
            "bumpRadiusY",
            (if (spec.bumpRadiusYPx > 0f) spec.bumpRadiusYPx else spec.bumpRadiusPx)
                .coerceAtLeast(0.001f)
        )
        shader.setFloatUniform("bumpBand", spec.bumpBandPx.coerceAtLeast(0.001f))
        shader.setFloatUniform("bumpPull", spec.bumpPullPx)
        shader.setFloatUniform("bumpOn", if (spec.bumpOn) 1f else 0f)
    } catch (t: Throwable) {
        AppLog.i("glass", "uniform set failed: " + t.message)
        return null
    }

    // 模糊已经在着色器里做了：内置 createBlurEffect 挂在这条链上不生效（实测糊不出来）
    val lens = AndroidRenderEffect.createRuntimeShaderEffect(shader, "content")
    return lens.asComposeRenderEffect()
}
