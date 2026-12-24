package com.wynstella.musicparty.ui.components

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import com.wynstella.musicparty.ui.theme.LocalCoverPalette
import kotlin.math.cos
import kotlin.math.sin

// 1:1 复刻原项目 atmosphere.tsx (@paper-design/shaders-react MeshGradient)
// 保持 4 通道独立色块层次（避免高斯平均化发灰），结合 distortion=0.48、swirl=0.32、rotation=12deg、grainOverlay=0.045
private const val MESH_GRADIENT_AGSL = """
uniform float2 u_resolution;
uniform float u_time;
uniform float u_intensity;
uniform float4 u_c0;
uniform float4 u_c1;
uniform float4 u_c2;
uniform float4 u_c3;
uniform float4 u_glow;

float hash(float2 p) {
    return fract(sin(dot(p, float2(127.1, 311.7))) * 43758.5453123);
}

float noise2d(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    float2 u = f * f * (3.0 - 2.0 * f);
    float a = hash(i);
    float b = hash(i + float2(1.0, 0.0));
    float c = hash(i + float2(0.0, 1.0));
    float d = hash(i + float2(1.0, 1.0));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / u_resolution;
    float aspect = u_resolution.x / max(1.0, u_resolution.y);

    // 居中并按 scale = 1.08 归一化（修正竖屏纵横比）
    float2 p = (uv - 0.5) * 1.08;
    p.x *= mix(1.0, aspect, 0.45);

    // 12 度倾角 (composition.rotation = 12)
    float angle = 0.20944;
    float cs = cos(angle);
    float sn = sin(angle);
    p = float2(p.x * cs - p.y * sn, p.x * sn + p.y * cs);

    float t = u_time;

    // 旋涡扭曲 (swirl = 0.32)
    float r = length(p);
    float swirlAngle = 0.42 * exp(-r * 1.15) * (0.65 + 0.35 * sin(t * 0.38 + r * 2.4));
    float swC = cos(swirlAngle);
    float swS = sin(swirlAngle);
    p = float2(p.x * swC - p.y * swS, p.x * swS + p.y * swC);

    // 双层有机域扭曲 (distortion = 0.48)
    float nA = noise2d(p * 2.1 + float2(t * 0.16, -t * 0.12));
    float nB = noise2d(p * 2.3 + float2(-t * 0.14, t * 0.18) + float2(4.2, 1.7));
    float2 warp = float2(
        (nA - 0.5) * 0.56 + 0.16 * sin(p.y * 2.8 + t * 0.44),
        (nB - 0.5) * 0.56 + 0.16 * cos(p.x * 2.6 - t * 0.40)
    );
    float2 q = p + warp * clamp(u_intensity, 0.35, 1.4);

    // 4 个充分分离的色块锚点（四角+流动画布），保留清晰明暗与色相层次
    float2 a0 = float2(-0.48 + 0.16 * sin(t * 0.37), -0.46 + 0.14 * cos(t * 0.31));
    float2 a1 = float2( 0.46 + 0.15 * cos(t * 0.29), -0.34 + 0.18 * sin(t * 0.39));
    float2 a2 = float2(-0.42 + 0.17 * cos(t * 0.35),  0.46 + 0.15 * sin(t * 0.27));
    float2 a3 = float2( 0.44 + 0.16 * sin(t * 0.33),  0.42 + 0.16 * cos(t * 0.36));

    // 更锐利的幂次径向权重，防止 4 色互相平均化成单调灰青色
    float w0 = pow(exp(-dot(q - a0, q - a0) * 3.85), 1.25);
    float w1 = pow(exp(-dot(q - a1, q - a1) * 3.70), 1.25);
    float w2 = pow(exp(-dot(q - a2, q - a2) * 3.90), 1.25);
    float w3 = pow(exp(-dot(q - a3, q - a3) * 3.60), 1.25);
    float wSum = max(0.0001, w0 + w1 + w2 + w3);

    float3 col = (u_c0.rgb * w0 + u_c1.rgb * w1 + u_c2.rgb * w2 + u_c3.rgb * w3) / wSum;

    // 柔和流动的高光极光带 (glow accent)
    float2 gPos = float2(0.32 * cos(t * 0.26), -0.14 + 0.26 * sin(t * 0.32));
    float glowAmt = exp(-dot(q - gPos, q - gPos) * 4.2) * 0.30 * clamp(u_intensity, 0.0, 1.5);
    col = mix(col, u_glow.rgb, glowAmt);

    // 胶片微粒质感 (grainOverlay ~ 0.04)
    float grain = (hash(fragCoord + fract(u_time) * 60.0) - 0.5) * 0.04;
    col = clamp(col + grain, 0.0, 1.0);

    return half4(col, 1.0);
}
"""

@Composable
fun AmbientBackdrop(
    isDark: Boolean,
    intensity: Float = 1f,
    speedScale: Float = 1f,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalCoverPalette.current
    val ramp = if (isDark) palette.dark else palette.light

    val c0 by animateColorAsState(ramp.getOrElse(0) { Color(0xFF1A2220) }, tween(1100), label = "c0")
    val c1 by animateColorAsState(ramp.getOrElse(1) { Color(0xFF23322E) }, tween(1100), label = "c1")
    val c2 by animateColorAsState(ramp.getOrElse(2) { Color(0xFF2D403A) }, tween(1100), label = "c2")
    val c3 by animateColorAsState(ramp.getOrElse(3) { Color(0xFF39524A) }, tween(1100), label = "c3")
    val glow by animateColorAsState(palette.glow, tween(1100), label = "glow")

    var timeSec by remember { mutableFloatStateOf(19f) }

    LaunchedEffect(speedScale, intensity) {
        if (speedScale <= 0.01f || intensity <= 0.01f) return@LaunchedEffect
        var lastNs = 0L
        while (true) {
            withFrameNanos { frameNs ->
                if (lastNs != 0L) {
                    val dt = ((frameNs - lastNs) / 1_000_000_000f).coerceIn(0f, 0.1f)
                    timeSec += dt * 0.45f * speedScale
                }
                lastNs = frameNs
            }
        }
    }

    val runtimeShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(MESH_GRADIENT_AGSL) }.getOrNull()
        } else null
    }

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && runtimeShader != null && intensity > 0.01f) {
                runtimeShader.setFloatUniform("u_resolution", size.width, size.height)
                runtimeShader.setFloatUniform("u_time", timeSec)
                runtimeShader.setFloatUniform("u_intensity", intensity)
                runtimeShader.setFloatUniform("u_c0", c0.red, c0.green, c0.blue, 1f)
                runtimeShader.setFloatUniform("u_c1", c1.red, c1.green, c1.blue, 1f)
                runtimeShader.setFloatUniform("u_c2", c2.red, c2.green, c2.blue, 1f)
                runtimeShader.setFloatUniform("u_c3", c3.red, c3.green, c3.blue, 1f)
                runtimeShader.setFloatUniform("u_glow", glow.red, glow.green, glow.blue, 1f)
                drawRect(brush = ShaderBrush(runtimeShader))
            } else {
                // Android 8–12 高层次流光色块回退
                drawRect(brush = Brush.verticalGradient(colors = listOf(c0, c2, c1)))
                val a1 = (if (isDark) 0.72f else 0.66f) * intensity.coerceIn(0f, 1.3f)
                val a2 = (if (isDark) 0.46f else 0.40f) * intensity.coerceIn(0f, 1.3f)
                val p1 = Offset(
                    size.width * (0.14f + 0.16f * sin(timeSec * 0.65f)),
                    size.height * (0.16f + 0.12f * cos(timeSec * 0.55f))
                )
                val p2 = Offset(
                    size.width * (0.88f + 0.14f * cos(timeSec * 0.50f)),
                    size.height * (0.32f + 0.16f * sin(timeSec * 0.60f))
                )
                val p3 = Offset(
                    size.width * (0.24f + 0.18f * sin(timeSec * 0.45f)),
                    size.height * (0.86f + 0.10f * cos(timeSec * 0.48f))
                )
                val p4 = Offset(
                    size.width * (0.82f + 0.14f * cos(timeSec * 0.42f)),
                    size.height * (0.82f + 0.12f * sin(timeSec * 0.52f))
                )
                drawCircle(
                    brush = Brush.radialGradient(listOf(c3.copy(alpha = a1.coerceAtMost(0.92f)), Color.Transparent), p1, size.maxDimension * 0.62f),
                    radius = size.maxDimension * 0.62f,
                    center = p1
                )
                drawCircle(
                    brush = Brush.radialGradient(listOf(glow.copy(alpha = a2.coerceAtMost(0.78f)), Color.Transparent), p2, size.maxDimension * 0.58f),
                    radius = size.maxDimension * 0.58f,
                    center = p2
                )
                drawCircle(
                    brush = Brush.radialGradient(listOf(c2.copy(alpha = a1.coerceAtMost(0.88f)), Color.Transparent), p3, size.maxDimension * 0.60f),
                    radius = size.maxDimension * 0.60f,
                    center = p3
                )
                drawCircle(
                    brush = Brush.radialGradient(listOf(c1.copy(alpha = a1.coerceAtMost(0.88f)), Color.Transparent), p4, size.maxDimension * 0.58f),
                    radius = size.maxDimension * 0.58f,
                    center = p4
                )
            }
        }
        content()
    }
}
