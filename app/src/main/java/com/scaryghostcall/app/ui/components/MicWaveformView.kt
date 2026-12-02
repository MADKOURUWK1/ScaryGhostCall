package com.scaryghostcall.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import com.scaryghostcall.app.ui.theme.EctoplasmCyan
import com.scaryghostcall.app.ui.theme.SpectralLavender
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun MicWaveformView(
    isActive: Boolean,
    micLevel: Float,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "mic_wave")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
    ) {
        val bars = 19
        val barWidth = 5.dp.toPx()
        val gap = (size.width - bars * barWidth) / (bars + 1)
        val centerIdx = bars / 2f

        for (i in 0 until bars) {
            val distanceFactor = 1f - (abs(i - centerIdx) / centerIdx) * 0.65f
            val baseHeight = if (!isActive) {
                4.dp.toPx()
            } else {
                val wave = 0.4f + 0.6f * abs(sin(phase + i * 0.55f))
                val energy = (0.22f + micLevel * 0.95f).coerceIn(0.2f, 1.15f)
                (size.height * wave * energy * distanceFactor).coerceIn(5.dp.toPx(), size.height)
            }

            val x = gap + i * (barWidth + gap)
            val y = (size.height - baseHeight) * 0.5f
            drawRoundRect(
                color = if (isActive) EctoplasmCyan else SpectralLavender.copy(alpha = 0.25f),
                topLeft = Offset(x, y),
                size = Size(barWidth, baseHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
