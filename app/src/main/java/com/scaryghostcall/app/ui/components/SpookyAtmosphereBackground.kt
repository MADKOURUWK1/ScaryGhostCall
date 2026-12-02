package com.scaryghostcall.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.scaryghostcall.app.model.GhostAnimationState
import com.scaryghostcall.app.ui.theme.AbyssPurple
import com.scaryghostcall.app.ui.theme.BloodCrimson
import com.scaryghostcall.app.ui.theme.CryptPurple
import com.scaryghostcall.app.ui.theme.EctoplasmCyan
import com.scaryghostcall.app.ui.theme.SpectralLavender
import com.scaryghostcall.app.ui.theme.VoidBlack
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class SpiritParticle(
    val xFraction: Float,
    val startY: Float,
    val radiusPx: Float,
    val speedFactor: Float,
    val driftPhase: Float,
    val isCyan: Boolean
)

@Composable
fun SpookyAtmosphereBackground(
    ghostState: GhostAnimationState,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "spooky_bg")

    val fogPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "fog_phase"
    )

    val particleProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "particle_progress"
    )

    val lightningCycle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "lightning_cycle"
    )

    val particles = remember {
        val rng = Random(42)
        List(22) {
            SpiritParticle(
                xFraction = rng.nextFloat(),
                startY = rng.nextFloat(),
                radiusPx = 2.2f + rng.nextFloat() * 4.5f,
                speedFactor = 0.6f + rng.nextFloat() * 0.9f,
                driftPhase = rng.nextFloat() * 6.28f,
                isCyan = rng.nextBoolean()
            )
        }
    }

    val auraTint = when (ghostState) {
        GhostAnimationState.ANGRY -> BloodCrimson
        GhostAnimationState.LISTENING -> EctoplasmCyan
        else -> SpectralLavender
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Deep black & dark purple supernatural base gradient
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(VoidBlack, AbyssPurple, CryptPurple, VoidBlack)
            )
        )

        // Occasional subtle lightning flicker
        val flashAlpha = when {
            lightningCycle in 0.72f..0.735f -> 0.14f
            lightningCycle in 0.75f..0.77f -> 0.20f
            else -> 0f
        }
        if (flashAlpha > 0f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        SpectralLavender.copy(alpha = flashAlpha),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.5f, h * 0.25f),
                    radius = w * 0.95f
                ),
                center = Offset(w * 0.5f, h * 0.25f),
                radius = w * 0.95f
            )
        }

        // Animated drifting smoke & fog clouds behind the ghost
        val fogCenters = listOf(
            Offset(
                w * (0.28f + 0.14f * sin(fogPhase)),
                h * (0.44f + 0.04f * cos(fogPhase))
            ),
            Offset(
                w * (0.72f - 0.16f * cos(fogPhase * 0.8f)),
                h * (0.56f + 0.05f * sin(fogPhase * 0.9f))
            ),
            Offset(
                w * (0.5f + 0.10f * sin(fogPhase * 1.2f)),
                h * (0.78f + 0.03f * cos(fogPhase))
            )
        )

        fogCenters.forEachIndexed { idx, center ->
            val r = w * (0.55f + idx * 0.12f)
            val fogColor = if (idx == 1) auraTint.copy(alpha = 0.11f) else Color(0xFF472578).copy(alpha = 0.16f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(fogColor, Color.Transparent),
                    center = center,
                    radius = r
                ),
                center = center,
                radius = r
            )
        }

        // Subtle floating spirit particles
        particles.forEach { p ->
            val yFrac = ((p.startY - particleProgress * p.speedFactor) % 1f + 1f) % 1f
            val xDrift = sin(particleProgress * 2 * PI + p.driftPhase).toFloat() * 18f
            val cx = (p.xFraction * w + xDrift).coerceIn(0f, w)
            val cy = yFrac * h
            val alpha = (sin(yFrac * PI).toFloat() * 0.55f).coerceIn(0.05f, 0.55f)
            val color = if (p.isCyan) EctoplasmCyan else SpectralLavender

            drawCircle(
                color = color.copy(alpha = alpha),
                radius = p.radiusPx,
                center = Offset(cx, cy)
            )
        }
    }
}
