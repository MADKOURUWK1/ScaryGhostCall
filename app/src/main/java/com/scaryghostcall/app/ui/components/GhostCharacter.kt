package com.scaryghostcall.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.scaryghostcall.app.model.GhostAnimationState
import com.scaryghostcall.app.ui.theme.BloodCrimson
import com.scaryghostcall.app.ui.theme.EctoplasmCyan
import com.scaryghostcall.app.ui.theme.GhostGlowGreen
import com.scaryghostcall.app.ui.theme.GhostSheetShadow
import com.scaryghostcall.app.ui.theme.GhostSheetWhite
import com.scaryghostcall.app.ui.theme.SpectralLavender
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun GhostCharacter(
    state: GhostAnimationState,
    micLevel: Float = 0f,
    speechAmplitude: Float = 0f,
    isConnecting: Boolean = false,
    size: Dp = 270.dp,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "ghost_anim")

    val floatPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "float_phase"
    )

    val swayPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4700, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sway_phase"
    )

    val mouthWave by infinite.animateFloat(
        initialValue = 0.15f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 190, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mouth_wave"
    )

    val laughBounce by infinite.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 130, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "laugh_bounce"
    )

    val connectingPulse by infinite.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "connecting_pulse"
    )

    // Natural random eye blinking
    var targetEyeOpen by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(state) {
        while (true) {
            delay(Random.nextLong(2400L, 4800L))
            if (state != GhostAnimationState.SURPRISED) {
                targetEyeOpen = 0.08f
                delay(120L)
                targetEyeOpen = 1f
            }
        }
    }
    val eyeOpen by animateFloatAsState(
        targetValue = targetEyeOpen,
        animationSpec = tween(durationMillis = 90),
        label = "eye_open"
    )

    val reactiveScale by animateFloatAsState(
        targetValue = when {
            state == GhostAnimationState.SURPRISED -> 1.08f
            state == GhostAnimationState.LISTENING -> 1.02f + micLevel * 0.08f
            state == GhostAnimationState.SPEAKING -> 1.01f + speechAmplitude * 0.04f
            else -> 1f
        },
        animationSpec = tween(140),
        label = "reactive_scale"
    )

    val bodyPath = remember { Path() }
    val mouthPath = remember { Path() }
    val browPath = remember { Path() }

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        // Central anchor with gentle floating + side-to-side sway
        val bobY = sin(floatPhase) * (h * 0.042f) +
            if (state == GhostAnimationState.LAUGHING) laughBounce * (h * 0.024f) else 0f
        val swayX = sin(swayPhase) * (w * 0.03f) +
            if (state == GhostAnimationState.ANGRY) laughBounce * (w * 0.018f) else 0f

        val tiltDeg = when (state) {
            GhostAnimationState.LISTENING -> 5.5f + micLevel * 4f
            GhostAnimationState.THINKING -> -7f
            GhostAnimationState.LAUGHING -> laughBounce * 4.5f
            GhostAnimationState.ANGRY -> laughBounce * 3f
            else -> sin(swayPhase) * 2.5f
        }

        val ghostAlpha = if (isConnecting) connectingPulse * 0.72f else 0.96f
        val cx = w * 0.5f + swayX
        val cy = h * 0.48f + bobY

        val auraColor = when (state) {
            GhostAnimationState.ANGRY -> BloodCrimson
            GhostAnimationState.LISTENING -> EctoplasmCyan
            GhostAnimationState.LAUGHING -> GhostGlowGreen
            GhostAnimationState.THINKING -> SpectralLavender
            else -> EctoplasmCyan
        }

        val auraRadius = w * (0.44f + if (state == GhostAnimationState.LISTENING) micLevel * 0.14f else 0.03f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    auraColor.copy(alpha = if (isConnecting) 0.42f else 0.28f),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = auraRadius
            ),
            center = Offset(cx, cy),
            radius = auraRadius
        )

        rotate(degrees = tiltDeg, pivot = Offset(cx, cy)) {
            val bodyWidth = w * 0.56f * reactiveScale
            val bodyHeight = h * 0.66f * reactiveScale
            val topY = cy - bodyHeight * 0.46f
            val bottomY = cy + bodyHeight * 0.54f
            val leftX = cx - bodyWidth * 0.5f
            val rightX = cx + bodyWidth * 0.5f

            // Build cartoon-horror ghostly sheet silhouette with wavy floating bottom
            bodyPath.reset()
            bodyPath.moveTo(cx, topY)
            bodyPath.cubicTo(
                cx + bodyWidth * 0.42f, topY,
                rightX, topY + bodyHeight * 0.24f,
                rightX, cy + bodyHeight * 0.06f
            )
            bodyPath.quadraticTo(
                rightX + bodyWidth * 0.04f, bottomY - bodyHeight * 0.14f,
                rightX - bodyWidth * 0.04f, bottomY
            )

            // Ragged spectral tail scallops animated by floatPhase
            val scallops = 5
            val stepW = (bodyWidth * 0.92f) / scallops
            for (i in 0 until scallops) {
                val endX = (rightX - bodyWidth * 0.04f) - (i + 1) * stepW
                val midX = endX + stepW * 0.5f
                val waveLift = sin(floatPhase * 2f + i * 1.25f) * (bodyHeight * 0.045f)
                val peakY = bottomY - bodyHeight * 0.09f + waveLift
                bodyPath.quadraticTo(midX, peakY, endX, bottomY - waveLift * 0.4f)
            }

            bodyPath.quadraticTo(
                leftX - bodyWidth * 0.04f, bottomY - bodyHeight * 0.14f,
                leftX, cy + bodyHeight * 0.06f
            )
            bodyPath.cubicTo(
                leftX, topY + bodyHeight * 0.24f,
                cx - bodyWidth * 0.42f, topY,
                cx, topY
            )
            bodyPath.close()

            // Ghost sheet fill
            drawPath(
                path = bodyPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        GhostSheetWhite.copy(alpha = ghostAlpha),
                        Color(0xFFDDD2FF).copy(alpha = ghostAlpha * 0.94f),
                        GhostSheetShadow.copy(alpha = ghostAlpha * 0.55f)
                    ),
                    startY = topY,
                    endY = bottomY
                )
            )

            // Crisp glowing ectoplasm outline
            drawPath(
                path = bodyPath,
                color = auraColor.copy(alpha = 0.55f),
                style = Stroke(width = 3.5f, join = StrokeJoin.Round)
            )

            // Little spooky floating hands
            val handWave = sin(floatPhase * 1.5f) * (bodyHeight * 0.04f)
            val leftHandX = leftX - bodyWidth * 0.08f
            val rightHandX = rightX + bodyWidth * 0.08f
            val handY = cy + bodyHeight * 0.04f + handWave

            drawOval(
                color = GhostSheetWhite.copy(alpha = ghostAlpha * 0.92f),
                topLeft = Offset(leftHandX - bodyWidth * 0.08f, handY - bodyHeight * 0.05f),
                size = Size(bodyWidth * 0.16f, bodyHeight * 0.12f)
            )
            drawOval(
                color = GhostSheetWhite.copy(alpha = ghostAlpha * 0.92f),
                topLeft = Offset(rightHandX - bodyWidth * 0.08f, handY - handWave - bodyHeight * 0.05f),
                size = Size(bodyWidth * 0.16f, bodyHeight * 0.12f)
            )

            // Eyes positioning
            val eyeY = topY + bodyHeight * 0.31f
            val eyeSpacing = bodyWidth * 0.20f
            val eyeRadius = bodyWidth * (if (state == GhostAnimationState.SURPRISED) 0.115f else 0.095f)

            val eyeColor = when (state) {
                GhostAnimationState.ANGRY -> BloodCrimson
                GhostAnimationState.LISTENING -> EctoplasmCyan
                else -> Color(0xFF1A0F2E)
            }
            val pupilGlow = when (state) {
                GhostAnimationState.ANGRY -> Color(0xFFFFD54F)
                GhostAnimationState.LISTENING -> Color.White
                else -> EctoplasmCyan
            }

            val lookOffsetX = when (state) {
                GhostAnimationState.THINKING -> eyeRadius * 0.35f
                GhostAnimationState.LISTENING -> -eyeRadius * 0.18f
                else -> sin(swayPhase) * eyeRadius * 0.18f
            }
            val lookOffsetY = if (state == GhostAnimationState.THINKING) -eyeRadius * 0.28f else 0f

            listOf(cx - eyeSpacing, cx + eyeSpacing).forEachIndexed { idx, ex ->
                if (state == GhostAnimationState.LAUGHING) {
                    // Happy-creepy curved laughing eyes ^ ^
                    val arcPath = Path().apply {
                        moveTo(ex - eyeRadius, eyeY + eyeRadius * 0.2f)
                        quadraticTo(ex, eyeY - eyeRadius * 0.9f, ex + eyeRadius, eyeY + eyeRadius * 0.2f)
                    }
                    drawPath(
                        path = arcPath,
                        color = Color(0xFF1A0F2E),
                        style = Stroke(width = 7f, cap = StrokeCap.Round)
                    )
                } else {
                    val hScale = eyeOpen
                    val eyeH = (eyeRadius * 2.25f * hScale).coerceAtLeast(5f)
                    drawRoundRect(
                        color = eyeColor,
                        topLeft = Offset(ex - eyeRadius, eyeY - eyeH * 0.5f),
                        size = Size(eyeRadius * 2f, eyeH),
                        cornerRadius = CornerRadius(eyeRadius, eyeRadius)
                    )
                    if (eyeOpen > 0.35f) {
                        drawCircle(
                            color = pupilGlow,
                            radius = eyeRadius * 0.32f,
                            center = Offset(ex + lookOffsetX, eyeY - eyeRadius * 0.18f + lookOffsetY)
                        )
                    }
                }

                // Dynamic Eyebrows for Angry / Surprised / Thinking
                if (state == GhostAnimationState.ANGRY ||
                    state == GhostAnimationState.SURPRISED ||
                    state == GhostAnimationState.THINKING
                ) {
                    browPath.reset()
                    val browY = eyeY - eyeRadius * 1.35f
                    val innerY = when {
                        state == GhostAnimationState.ANGRY -> browY + eyeRadius * 0.55f
                        state == GhostAnimationState.SURPRISED -> browY - eyeRadius * 0.35f
                        idx == 0 -> browY - eyeRadius * 0.2f
                        else -> browY + eyeRadius * 0.2f
                    }
                    if (idx == 0) {
                        browPath.moveTo(ex - eyeRadius * 1.1f, browY)
                        browPath.lineTo(ex + eyeRadius * 0.9f, innerY)
                    } else {
                        browPath.moveTo(ex - eyeRadius * 0.9f, innerY)
                        browPath.lineTo(ex + eyeRadius * 1.1f, browY)
                    }
                    drawPath(
                        path = browPath,
                        color = if (state == GhostAnimationState.ANGRY) BloodCrimson else Color(0xFF281748),
                        style = Stroke(width = 6.5f, cap = StrokeCap.Round)
                    )
                }
            }

            // Cheek glow when laughing or listening
            if (state == GhostAnimationState.LAUGHING || state == GhostAnimationState.LISTENING) {
                val blushColor = if (state == GhostAnimationState.LAUGHING) {
                    Color(0xFFFF7AA2).copy(alpha = 0.35f)
                } else {
                    EctoplasmCyan.copy(alpha = 0.28f)
                }
                drawCircle(blushColor, radius = eyeRadius * 0.7f, center = Offset(cx - eyeSpacing * 1.45f, eyeY + eyeRadius * 1.1f))
                drawCircle(blushColor, radius = eyeRadius * 0.7f, center = Offset(cx + eyeSpacing * 1.45f, eyeY + eyeRadius * 1.1f))
            }

            // Expressive Animated Mouth
            val mouthY = topY + bodyHeight * 0.51f
            val mouthColor = Color(0xFF1A0D2E)
            val tongueColor = Color(0xFFFF5F87)

            when (state) {
                GhostAnimationState.SPEAKING -> {
                    val openness = ((0.35f + speechAmplitude * 0.65f) * mouthWave).coerceIn(0.22f, 1f)
                    val mw = bodyWidth * 0.22f
                    val mh = bodyHeight * (0.04f + openness * 0.11f)
                    drawOval(
                        color = mouthColor,
                        topLeft = Offset(cx - mw * 0.5f, mouthY - mh * 0.5f),
                        size = Size(mw, mh)
                    )
                    if (openness > 0.45f) {
                        drawOval(
                            color = tongueColor,
                            topLeft = Offset(cx - mw * 0.28f, mouthY),
                            size = Size(mw * 0.56f, mh * 0.42f)
                        )
                    }
                }

                GhostAnimationState.LAUGHING -> {
                    val mw = bodyWidth * 0.30f
                    val mh = bodyHeight * (0.11f + 0.04f * mouthWave)
                    mouthPath.reset()
                    mouthPath.moveTo(cx - mw * 0.5f, mouthY - mh * 0.2f)
                    mouthPath.quadraticTo(cx, mouthY + mh * 1.1f, cx + mw * 0.5f, mouthY - mh * 0.2f)
                    mouthPath.close()
                    drawPath(mouthPath, color = mouthColor)
                    drawOval(
                        color = tongueColor,
                        topLeft = Offset(cx - mw * 0.22f, mouthY + mh * 0.1f),
                        size = Size(mw * 0.44f, mh * 0.38f)
                    )
                }

                GhostAnimationState.SURPRISED -> {
                    val r = bodyWidth * 0.085f
                    drawOval(
                        color = mouthColor,
                        topLeft = Offset(cx - r, mouthY - r * 1.25f),
                        size = Size(r * 2f, r * 2.5f)
                    )
                }

                GhostAnimationState.ANGRY -> {
                    val mw = bodyWidth * 0.28f
                    mouthPath.reset()
                    mouthPath.moveTo(cx - mw * 0.5f, mouthY + bodyHeight * 0.03f)
                    mouthPath.lineTo(cx - mw * 0.25f, mouthY - bodyHeight * 0.015f)
                    mouthPath.lineTo(cx, mouthY + bodyHeight * 0.03f)
                    mouthPath.lineTo(cx + mw * 0.25f, mouthY - bodyHeight * 0.015f)
                    mouthPath.lineTo(cx + mw * 0.5f, mouthY + bodyHeight * 0.03f)
                    drawPath(
                        path = mouthPath,
                        color = BloodCrimson,
                        style = Stroke(width = 6.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }

                GhostAnimationState.THINKING -> {
                    val mw = bodyWidth * 0.16f
                    drawLine(
                        color = mouthColor,
                        start = Offset(cx - mw * 0.4f, mouthY),
                        end = Offset(cx + mw * 0.5f, mouthY - bodyHeight * 0.02f),
                        strokeWidth = 6f,
                        cap = StrokeCap.Round
                    )
                }

                GhostAnimationState.LISTENING -> {
                    val mw = bodyWidth * 0.18f
                    val mh = bodyHeight * (0.035f + micLevel * 0.035f)
                    mouthPath.reset()
                    mouthPath.moveTo(cx - mw * 0.5f, mouthY)
                    mouthPath.quadraticTo(cx, mouthY + mh * 1.3f, cx + mw * 0.5f, mouthY)
                    drawPath(
                        path = mouthPath,
                        color = mouthColor,
                        style = Stroke(width = 6f, cap = StrokeCap.Round)
                    )
                }

                GhostAnimationState.IDLE -> {
                    val mw = bodyWidth * 0.22f
                    mouthPath.reset()
                    mouthPath.moveTo(cx - mw * 0.5f, mouthY)
                    mouthPath.quadraticTo(cx - mw * 0.25f, mouthY + 14f, cx, mouthY)
                    mouthPath.quadraticTo(cx + mw * 0.25f, mouthY + 14f, cx + mw * 0.5f, mouthY)
                    drawPath(
                        path = mouthPath,
                        color = mouthColor,
                        style = Stroke(width = 5.5f, cap = StrokeCap.Round)
                    )
                }
            }
        }
    }
}
