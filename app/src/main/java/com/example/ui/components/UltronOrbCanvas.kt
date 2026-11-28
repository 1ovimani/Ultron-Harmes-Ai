package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.DeepSpaceSurface
import com.example.ui.theme.HudGridLine
import com.example.ui.theme.IceCyan
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.OrbitalBlue
import com.example.ui.theme.ReactorAmber
import com.example.ui.theme.ReactorCoreWhite
import com.example.ui.theme.ReactorOrange
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun CyberGridBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(ObsidianVoid, DeepSpaceSurface, ObsidianVoid)
                )
            )
            .drawBehind {
                val w = size.width
                val h = size.height

                // Ambient warm orange glow top-right & cyan glow bottom-left
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(ReactorOrange.copy(alpha = 0.14f), Color.Transparent),
                        center = Offset(w * 0.85f, h * 0.12f),
                        radius = w * 0.7f
                    ),
                    center = Offset(w * 0.85f, h * 0.12f),
                    radius = w * 0.7f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(IceCyan.copy(alpha = 0.10f), Color.Transparent),
                        center = Offset(w * 0.12f, h * 0.82f),
                        radius = w * 0.65f
                    ),
                    center = Offset(w * 0.12f, h * 0.82f),
                    radius = w * 0.65f
                )

                // Subtle perspective cyber floor grid at bottom 32%
                val horizonY = h * 0.68f
                val gridColor = HudGridLine.copy(alpha = 0.55f)
                val rows = 8
                for (i in 0..rows) {
                    val fraction = (i.toFloat() / rows)
                    val y = horizonY + (h - horizonY) * (fraction * fraction)
                    drawLine(
                        color = gridColor.copy(alpha = 0.15f + 0.35f * fraction),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1f
                    )
                }
                val cols = 10
                val vanishX = w * 0.5f
                for (c in -cols / 2..cols / 2) {
                    val bottomX = vanishX + c * (w / 5f)
                    val topX = vanishX + c * (w / 18f)
                    drawLine(
                        color = gridColor.copy(alpha = 0.28f),
                        start = Offset(topX, horizonY),
                        end = Offset(bottomX, h),
                        strokeWidth = 1f
                    )
                }
            }
    ) {
        content()
    }
}

@Composable
fun UltronOrbCore(
    listening: Boolean,
    thinking: Boolean,
    speaking: Boolean,
    rmsLevel: Float,
    contentDescriptionText: String,
    modifier: Modifier = Modifier,
    size: Dp = 188.dp,
    onClick: (() -> Unit)? = null
) {
    val infiniteTransition = rememberInfiniteTransition(label = "ultron_orb")

    val outerRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (thinking) 3200 else if (listening) 5500 else 16000,
                easing = LinearEasing
            )
        ),
        label = "outer_ring_rot"
    )

    val innerRotation by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (thinking) 2400 else if (listening) 4500 else 12000,
                easing = LinearEasing
            )
        ),
        label = "inner_ring_rot"
    )

    val breathe by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (speaking || listening) 650 else 2000,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "core_breathe"
    )

    val reactiveBoost by animateFloatAsState(
        targetValue = when {
            listening -> 0.16f + (rmsLevel * 0.25f)
            speaking -> 0.18f
            thinking -> 0.12f
            else -> 0f
        },
        animationSpec = spring(stiffness = 220f),
        label = "rms_boost"
    )

    val interactionSource = remember { MutableInteractionSource() }
    val clickModifier = if (onClick != null) {
        Modifier
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = ReactorAmber),
                role = Role.Button,
                onClick = onClick
            )
    } else {
        Modifier
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .testTag("ultron_voice_orb")
            .semantics { contentDescription = contentDescriptionText }
            .then(clickModifier)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val canvasRadius = this.size.minDimension / 2f
            val center = Offset(this.size.width / 2f, this.size.height / 2f)

            // 1. Ambient outer plasma aura
            val auraRadius = canvasRadius * (0.94f + reactiveBoost * 0.22f).coerceAtMost(1.0f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        if (thinking) IceCyan.copy(alpha = 0.34f) else ReactorOrange.copy(alpha = 0.36f),
                        ReactorOrange.copy(alpha = 0.10f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = auraRadius
                ),
                center = center,
                radius = auraRadius
            )

            // 2. Outer rotating segmented Orange HUD Ring
            val outerRingR = canvasRadius * 0.88f
            rotate(degrees = outerRotation, pivot = center) {
                val segments = 8
                val sweep = 28f
                val step = 360f / segments
                for (i in 0 until segments) {
                    val startAngle = i * step
                    drawArc(
                        color = if (i % 2 == 0) ReactorOrange else ReactorAmber.copy(alpha = 0.72f),
                        startAngle = startAngle,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(center.x - outerRingR, center.y - outerRingR),
                        size = Size(outerRingR * 2, outerRingR * 2),
                        style = Stroke(width = canvasRadius * 0.042f, cap = StrokeCap.Round)
                    )
                }
            }

            // 3. Counter-rotating Electric Cyan Telemetry Ring
            val midRingR = canvasRadius * 0.74f
            rotate(degrees = innerRotation, pivot = center) {
                val cyanArcs = listOf(0f to 68f, 92f to 42f, 165f to 84f, 275f to 56f)
                cyanArcs.forEach { (start, sweep) ->
                    drawArc(
                        color = if (listening) IceCyan else OrbitalBlue.copy(alpha = 0.9f),
                        startAngle = start,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(center.x - midRingR, center.y - midRingR),
                        size = Size(midRingR * 2, midRingR * 2),
                        style = Stroke(width = canvasRadius * 0.036f, cap = StrokeCap.Round)
                    )
                }
            }

            // 4. Precision Dotted Telemetry Track
            val dotRingR = canvasRadius * 0.60f
            val dotCount = 36
            for (d in 0 until dotCount) {
                val angleRad = (d * (360f / dotCount) + outerRotation * 0.35f) * (PI / 180.0)
                val dx = center.x + (dotRingR * cos(angleRad)).toFloat()
                val dy = center.y + (dotRingR * sin(angleRad)).toFloat()
                drawCircle(
                    color = if (d % 3 == 0) IceCyan.copy(alpha = 0.85f) else ReactorAmber.copy(alpha = 0.45f),
                    radius = if (d % 3 == 0) canvasRadius * 0.017f else canvasRadius * 0.011f,
                    center = Offset(dx, dy)
                )
            }

            // 5. Fiery Reactor Core Sphere
            val coreOuterR = canvasRadius * (0.44f * breathe + reactiveBoost * 0.16f).coerceAtMost(0.54f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ReactorCoreWhite,
                        ReactorAmber,
                        ReactorOrange,
                        ReactorOrange.copy(alpha = 0.15f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = coreOuterR
                ),
                center = center,
                radius = coreOuterR
            )

            // 6. Hot White-Gold Nucleus
            val nucleusR = canvasRadius * (0.18f * breathe + reactiveBoost * 0.06f).coerceAtMost(0.24f)
            drawCircle(
                color = ReactorCoreWhite,
                radius = nucleusR,
                center = center
            )
        }
    }
}

@Composable
fun VoiceWaveformBars(
    active: Boolean,
    rmsLevel: Float,
    modifier: Modifier = Modifier,
    barCount: Int = 14
) {
    val infiniteTransition = rememberInfiniteTransition(label = "wave_bars")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing)
        ),
        label = "wave_phase"
    )

    Row(
        modifier = modifier.height(28.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 0 until barCount) {
            val wave = if (active) {
                val base = (sin(phase + i * 0.65f) * 0.5f + 0.5f)
                (0.22f + base * (0.52f + rmsLevel * 0.45f)).coerceIn(0.18f, 1f)
            } else {
                0.18f
            }
            val barColor = if (i % 2 == 0) ReactorOrange else IceCyan
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height((26f * wave).dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(barColor.copy(alpha = if (active) 0.95f else 0.35f))
            )
        }
    }
}
