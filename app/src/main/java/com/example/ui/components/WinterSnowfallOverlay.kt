package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.IcePrimary
import com.example.ui.theme.IceSecondary
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private data class SnowflakeParticle(
    val xFraction: Float,
    val yStart: Float,
    val radiusDp: Float,
    val speedPerSec: Float,
    val swayAmplitude: Float,
    val swayFreq: Float,
    val phase: Float,
    val alpha: Float,
    val isFrostTint: Boolean,
)

/**
 * Lightweight, non-touch-blocking ambient snowfall overlay shown when Winter Ice theme is active.
 */
@Composable
fun WinterSnowfallOverlay(
    modifier: Modifier = Modifier,
) {
    val flakes = remember {
        val rng = Random(2026)
        List(38) {
            SnowflakeParticle(
                xFraction = rng.nextFloat(),
                yStart = rng.nextFloat(),
                radiusDp = 1.6f + rng.nextFloat() * 3.2f,
                speedPerSec = 0.035f + rng.nextFloat() * 0.065f,
                swayAmplitude = 8f + rng.nextFloat() * 18f,
                swayFreq = 0.6f + rng.nextFloat() * 1.4f,
                phase = rng.nextFloat() * (2f * PI.toFloat()),
                alpha = 0.25f + rng.nextFloat() * 0.55f,
                isFrostTint = rng.nextBoolean(),
            )
        }
    }

    var elapsedNanos by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) {
            elapsedNanos = withFrameNanos { it - start }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val elapsedSec = elapsedNanos / 1_000_000_000f
        val w = size.width
        val h = size.height
        val density = density
        flakes.forEach { flake ->
            val yFrac = (flake.yStart + elapsedSec * flake.speedPerSec) % 1.0f
            val swayPx = sin(elapsedSec * flake.swayFreq + flake.phase) * flake.swayAmplitude * density
            val x = (flake.xFraction * w + swayPx).coerceIn(-10f, w + 10f)
            val y = yFrac * h
            val color: Color = if (flake.isFrostTint) {
                IcePrimary.copy(alpha = flake.alpha)
            } else {
                IceSecondary.copy(alpha = flake.alpha)
            }
            drawCircle(
                color = color,
                radius = flake.radiusDp * density,
                center = Offset(x, y),
            )
        }
    }
}
