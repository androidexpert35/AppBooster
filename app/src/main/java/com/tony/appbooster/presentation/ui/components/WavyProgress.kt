package com.tony.appbooster.presentation.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.sin

/**
 * Determinate progress bar whose filled part ripples while work is going on.
 *
 * @param progress Completed fraction, 0..1.
 * @param modifier Modifier for the bar; it fills the available width.
 * @param moving False flattens the wave, e.g. while paused.
 * @param color Colour of the filled part.
 */
@Composable
fun WavyProgress(
    progress: Float,
    modifier: Modifier = Modifier,
    moving: Boolean = true,
    color: Color = MaterialTheme.colorScheme.primary
) {
    val target = progress.coerceIn(0f, 1f)
    val shown = animateFloatAsState(target, tween(400), label = "progress")
    val wave = animateFloatAsState(if (moving) 1f else 0f, tween(500), label = "wave")
    val time = rememberSceneTime(rememberAnimationsEnabled() && moving)
    val track = MaterialTheme.colorScheme.outlineVariant
    val path = remember { Path() }
    val current by rememberUpdatedState(target)

    Canvas(
        modifier
            .fillMaxWidth()
            .height(24.dp)
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(current, 0f..1f) }
    ) {
        val stroke = 7.dp.toPx()
        val start = stroke / 2f
        val end = size.width - stroke / 2f
        val filled = start + (end - start) * shown.value
        val middle = size.height / 2f
        val gap = 14.dp.toPx()

        if (filled + gap < end) {
            drawLine(track, Offset(filled + gap, middle), Offset(end, middle), stroke, StrokeCap.Round)
        }

        val amplitude = 4.5.dp.toPx() * wave.value
        val wavelength = 7.5.dp.toPx()
        val step = 3.dp.toPx()
        path.rewind()
        path.moveTo(start, middle + sin(start / wavelength - time.value * 5f) * amplitude)
        var x = start
        while (x < filled) {
            x = (x + step).coerceAtMost(filled)
            path.lineTo(x, middle + sin(x / wavelength - time.value * 5f) * amplitude)
        }
        if (shown.value > 0f) drawPath(path, color, style = Stroke(stroke, cap = StrokeCap.Round))
    }
}
