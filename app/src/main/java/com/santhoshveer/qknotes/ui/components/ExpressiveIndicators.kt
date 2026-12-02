package com.santhoshveer.qknotes.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ExpressiveLoadingIndicator(
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contained: Boolean = false,
    contentDescriptionText: String = "Loading"
) {
    val transition = rememberInfiniteTransition(label = "m3_expressive_loading_indicator")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "morph_rotation"
    )
    val morphPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "morph_phase"
    )

    val shapePath = remember { Path() }

    val canvasContent: @Composable (Modifier) -> Unit = { canvasModifier ->
        Canvas(
            modifier = canvasModifier.semantics {
                this.contentDescription = contentDescriptionText
                this.progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
            }
        ) {
            val cx = this.size.width * 0.5f
            val cy = this.size.height * 0.5f
            val baseRadius = this.size.minDimension * 0.36f

            val phase = morphPhase % 3f
            val lobesA: Float
            val ampA: Float
            val lobesB: Float
            val ampB: Float
            val t: Float
            when {
                phase < 1f -> {
                    lobesA = 4f; ampA = 0.22f
                    lobesB = 6f; ampB = 0.16f
                    t = phase
                }
                phase < 2f -> {
                    lobesA = 6f; ampA = 0.16f
                    lobesB = 8f; ampB = 0.11f
                    t = phase - 1f
                }
                else -> {
                    lobesA = 8f; ampA = 0.11f
                    lobesB = 4f; ampB = 0.22f
                    t = phase - 2f
                }
            }

            shapePath.reset()
            val samples = 64
            val twoPi = (2.0 * PI).toFloat()
            val oneMinusT = 1f - t
            for (i in 0..samples) {
                val theta = (i.toFloat() / samples) * twoPi
                val rA = 1f + ampA * cos(lobesA * theta)
                val rB = 1f + ampB * cos(lobesB * theta)
                val r = baseRadius * (rA * oneMinusT + rB * t)
                val x = cx + r * cos(theta)
                val y = cy + r * sin(theta)
                if (i == 0) shapePath.moveTo(x, y) else shapePath.lineTo(x, y)
            }
            shapePath.close()

            rotate(degrees = rotation, pivot = Offset(cx, cy)) {
                drawPath(path = shapePath, color = color)
            }
        }
    }

    if (contained) {
        Surface(
            modifier = modifier.size(size),
            shape = CircleShape,
            color = containerColor
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                canvasContent(Modifier.size(size * 0.76f))
            }
        }
    } else {
        canvasContent(modifier.size(size))
    }
}

@Composable
fun ExpressiveWavyLinearProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    height: Dp = 10.dp,
    animateWave: Boolean = false,
    contentDescriptionText: String = "Progress"
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "det_wavy_progress"
    )

    val wavePhase = if (animateWave) {
        val transition = rememberInfiniteTransition(label = "m3_det_wave_phase")
        val phase by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "det_wave_shift"
        )
        phase
    } else {
        0f
    }

    val wavePath = remember { Path() }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .semantics {
                this.contentDescription = contentDescriptionText
                this.progressBarRangeInfo = ProgressBarRangeInfo(animatedProgress, 0f..1f)
            }
    ) {
        val strokeWidth = (size.height * 0.38f).coerceAtLeast(3.dp.toPx())
        val centerY = size.height * 0.5f
        val padX = strokeWidth * 0.5f
        val usableWidth = (size.width - strokeWidth).coerceAtLeast(1f)
        val activeEndX = padX + usableWidth * animatedProgress
        val gapPx = 5.dp.toPx()

        val trackStartX = if (animatedProgress > 0.01f) {
            (activeEndX + gapPx).coerceAtMost(size.width - padX)
        } else {
            padX
        }
        if (size.width - padX - trackStartX > 1f) {
            drawLine(
                color = trackColor,
                start = Offset(trackStartX, centerY),
                end = Offset(size.width - padX, centerY),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
            drawCircle(
                color = activeColor,
                radius = strokeWidth * 0.48f,
                center = Offset(size.width - padX, centerY)
            )
        }

        if (animatedProgress > 0.005f && activeEndX - padX > 1f) {
            if (!animateWave || animatedProgress >= 0.995f) {
                drawLine(
                    color = activeColor,
                    start = Offset(padX, centerY),
                    end = Offset(activeEndX, centerY),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round
                )
            } else {
                val amplitude = (size.height - strokeWidth) * 0.34f
                val wavelength = 22.dp.toPx().coerceAtLeast(14f)
                val twoPi = (2.0 * PI).toFloat()
                wavePath.reset()
                val segments = ((activeEndX - padX) / 4f).toInt().coerceIn(8, 100)
                val step = (activeEndX - padX) / segments
                for (i in 0..segments) {
                    val x = padX + i * step
                    val angle = (x / wavelength) * twoPi - wavePhase
                    val y = centerY + amplitude * sin(angle)
                    if (i == 0) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
                }
                drawPath(
                    path = wavePath,
                    color = activeColor,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }
        }
    }
}

@Composable
fun ExpressiveWavyLoadingBar(
    modifier: Modifier = Modifier,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    height: Dp = 10.dp,
    contentDescriptionText: String = "Loading"
) {
    val transition = rememberInfiniteTransition(label = "m3_wavy_loading")

    val wavePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    val sweep by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1350, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "loading_sweep"
    )

    val wavePath = remember { Path() }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .semantics {
                this.contentDescription = contentDescriptionText
                this.progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
            }
    ) {
        val strokeWidth = (size.height * 0.36f).coerceAtLeast(3.dp.toPx())
        val centerY = size.height * 0.5f
        val amplitude = (size.height - strokeWidth) * 0.36f
        val wavelength = 22.dp.toPx().coerceAtLeast(14f)
        val padX = strokeWidth * 0.5f
        val usableWidth = (size.width - strokeWidth).coerceAtLeast(1f)

        drawLine(
            color = trackColor,
            start = Offset(padX, centerY),
            end = Offset(size.width - padX, centerY),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )

        val startFrac = ((sweep - 0.38f) * 1.4f).coerceIn(0f, 1f)
        val endFrac = (sweep * 1.4f).coerceIn(0f, 1f)
        val startX = padX + usableWidth * startFrac
        val endX = padX + usableWidth * endFrac
        if (endX - startX <= 1f) return@Canvas

        wavePath.reset()
        val twoPi = (2.0 * PI).toFloat()
        val segments = ((endX - startX) / 4f).toInt().coerceIn(8, 100)
        val step = (endX - startX) / segments
        for (i in 0..segments) {
            val x = startX + i * step
            val angle = (x / wavelength) * twoPi - wavePhase
            val y = centerY + amplitude * sin(angle)
            if (i == 0) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
        }
        drawPath(
            path = wavePath,
            color = activeColor,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )
    }
}
