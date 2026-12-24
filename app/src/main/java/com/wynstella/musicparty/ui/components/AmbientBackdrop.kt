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

// 1:1 复刻原项目 atmosphere.tsx MeshGradient (distortion=0.48, swirl=0.32, rotation=12deg, grain=0.05)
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

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / u_resolution;
    float2 p = (uv - 0.5) * 1.08;

    // 12 degree rotation matching composition.rotation = 12
    float angle = 0.20944;
    float cs = cos(angle);
    float sn = sin(angle);
    p = float2(p.x * cs - p.y * sn, p.x * sn + p.y * cs);

    // Organic swirl (0.32) & domain warp distortion (0.48)
    float r = length(p);
    float swirlAngle = 0.32 * exp(-r * 1.4) * sin(u_time * 0.45 + r * 2.2);
    float swC = cos(swirlAngle);
    float swS = sin(swirlAngle);
    p = float2(p.x * swC - p.y * swS, p.x * swS + p.y * swC);

    float t = u_time;
    float2 warp = float2(
        sin(p.y * 2.6 + t * 0.52) + 0.5 * cos(p.x * 2.1 - t * 0.38),
        cos(p.x * 2.5 - t * 0.46) + 0.5 * sin(p.y * 2.2 + t * 0.41)
    ) * 0.24;
    float2 q = p + warp;

    // 4 moving control nodes
    float2 n0 = float2(-0.34 + 0.14 * sin(t * 0.41), -0.32 + 0.12 * cos(t * 0.37));
    float2 n1 = float2( 0.36 + 0.13 * cos(t * 0.33), -0.22 + 0.16 * sin(t * 0.44));
    float2 n2 = float2(-0.26 + 0.15 * cos(t * 0.39),  0.34 + 0.14 * sin(t * 0.31));
    float2 n3 = float2( 0.32 + 0.14 * sin(t * 0.35),  0.30 + 0.13 * cos(t * 0.42));

    float w0 = exp(-dot(q - n0, q - n0) * 2.45);
    float w1 = exp(-dot(q - n1, q - n1) * 2.35);
    float w2 = exp(-dot(q - n2, q - n2) * 2.40);
    float w3 = exp(-dot(q - n3, q - n3) * 2.20);
    float wSum = max(0.0001, w0 + w1 + w2 + w3);

    float3 col = (u_c0.rgb * w0 + u_c1.rgb * w1 + u_c2.rgb * w2 + u_c3.rgb * w3) / wSum;

    // Soft floating glow accent
    float2 gPos = float2(0.28 * cos(t * 0.29), -0.18 + 0.22 * sin(t * 0.34));
    float glowAmt = exp(-dot(q - gPos, q - gPos) * 3.1) * 0.28 * clamp(u_intensity, 0.0, 1.5);
    col = mix(col, u_glow.rgb, glowAmt);

    // Subtle film grain overlay (grainOverlay ~ 0.045)
    float grain = (hash(fragCoord + fract(u_time) * 100.0) - 0.5) * 0.045;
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
                    timeSec += dt * 0.42f * speedScale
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
                // Android 8–12 smooth flowing multi-orb mesh fallback
                drawRect(brush = Brush.verticalGradient(colors = listOf(c0, c1, c2)))
                val a1 = (if (isDark) 0.58f else 0.52f) * intensity.coerceIn(0f, 1.3f)
                val a2 = (if (isDark) 0.36f else 0.30f) * intensity.coerceIn(0f, 1.3f)
                val p1 = Offset(
                    size.width * (0.22f + 0.16f * sin(timeSec * 0.7f)),
                    size.height * (0.20f + 0.12f * cos(timeSec * 0.6f))
                )
                val p2 = Offset(
                    size.width * (0.80f + 0.15f * cos(timeSec * 0.55f)),
                    size.height * (0.36f + 0.16f * sin(timeSec * 0.65f))
                )
                val p3 = Offset(
                    size.width * (0.48f + 0.18f * sin(timeSec * 0.48f)),
                    size.height * (0.84f + 0.10f * cos(timeSec * 0.52f))
                )
                drawCircle(
                    brush = Brush.radialGradient(listOf(c3.copy(alpha = a1.coerceAtMost(0.9f)), Color.Transparent), p1, size.maxDimension * 0.72f),
                    radius = size.maxDimension * 0.72f,
                    center = p1
                )
                drawCircle(
                    brush = Brush.radialGradient(listOf(glow.copy(alpha = a2.coerceAtMost(0.75f)), Color.Transparent), p2, size.maxDimension * 0.62f),
                    radius = size.maxDimension * 0.62f,
                    center = p2
                )
                drawCircle(
                    brush = Brush.radialGradient(listOf(c1.copy(alpha = a1.coerceAtMost(0.85f)), Color.Transparent), p3, size.maxDimension * 0.68f),
                    radius = size.maxDimension * 0.68f,
                    center = p3
                )
            }
        }
        content()
    }
}
