package com.tony.appbooster.presentation.screen.dashboard.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tony.appbooster.R
import com.tony.appbooster.domain.model.common.OptimizationProgress
import com.tony.appbooster.domain.model.thermal.ThermalLevel
import com.tony.appbooster.presentation.tools.appLabel
import com.tony.appbooster.presentation.ui.components.RoundIconButton
import com.tony.appbooster.presentation.ui.components.WavyProgress
import com.tony.appbooster.presentation.viewmodel.main.MainUiModel
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private const val TIP_INTERVAL_MS = 20_000L
private const val MS_PER_MINUTE = 60_000L
private val Outer = 24.dp
private val Inner = 8.dp
private val Gap = 3.dp

/**
 * Progress of a run that is starting, compiling or paused for heat.
 *
 * @param model State of the run.
 * @param tipIndex Index of the curiosity on screen; any non-negative number.
 * @param onNextTip Called by the arrow and by the timer.
 */
@Composable
internal fun LiveContent(model: MainUiModel, tipIndex: Int, onNextTip: () -> Unit) {
    // While a run is starting the progress still describes the previous one.
    val progress = model.optimizationProgress.takeIf { it.isRunning } ?: OptimizationProgress()
    val paused = progress.isCoolingDown
    val total = progress.totalCount
    val fraction = if (total > 0) progress.processedCount.toFloat() / total else 0f

    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            stringResource(R.string.dash_percent, (fraction * 100).roundToInt()),
            Modifier.alignByBaseline(),
            style = MaterialTheme.typography.displaySmall
        )
        if (total > 0) {
            Text(
                pluralStringResource(R.plurals.dash_count_of_apps, total, progress.processedCount, total),
                Modifier.alignByBaseline(),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    WavyProgress(
        progress = fraction,
        modifier = Modifier.padding(bottom = 4.dp),
        moving = !paused,
        color = if (paused) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.primary
    )
    NowCard(progress.currentAppPackage, paused)
    TimeAndTemperature(progress, model.thermalLevel)
    Tip(tipIndex, onNextTip)
}

@Composable
private fun NowCard(packageName: String, paused: Boolean) {
    val context = LocalContext.current
    // The package stays as a placeholder until the name has been read off the main thread.
    val label by produceState(packageName to packageName, packageName) {
        value = packageName to withContext(Dispatchers.IO) { context.appLabel(packageName) }
    }
    val title = when {
        paused -> stringResource(R.string.dash_cooling_title)
        packageName.isBlank() -> stringResource(R.string.dash_preparing_title)
        label.first == packageName -> label.second
        else -> packageName
    }
    val subtitle = stringResource(
        when {
            paused -> R.string.dash_cooling_body
            packageName.isBlank() -> R.string.dash_preparing_body
            else -> R.string.dash_compiling_now
        }
    )
    Surface(
        modifier = Modifier.fillMaxWidth().heightIn(min = 68.dp),
        shape = RoundedCornerShape(topStart = Outer, topEnd = Outer, bottomStart = Inner, bottomEnd = Inner),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
    ) {
        Column(Modifier.semantics(mergeDescendants = true) {}.padding(horizontal = 18.dp, vertical = 11.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun TimeAndTemperature(progress: OptimizationProgress, thermal: ThermalLevel) {
    val remaining = progress.estimatedRemainingMs
    val time = if (remaining == null) {
        stringResource(R.string.dash_time_estimating)
    } else {
        val minutes = ((remaining + MS_PER_MINUTE - 1) / MS_PER_MINUTE).toInt().coerceAtLeast(1)
        stringResource(R.string.dash_time_about, minutes)
    }
    val temperature = when {
        thermal == ThermalLevel.UNAVAILABLE -> null
        progress.isCoolingDown -> R.string.dash_temp_paused
        thermal == ThermalLevel.NORMAL -> R.string.dash_temp_normal
        thermal == ThermalLevel.HOT -> R.string.dash_temp_hot
        else -> R.string.dash_temp_warm
    }
    val single = temperature == null
    Row(
        Modifier.fillMaxWidth().padding(top = Gap).height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(Gap)
    ) {
        InfoTile(
            time, stringResource(R.string.dash_time_left),
            RoundedCornerShape(Inner, Inner, if (single) Outer else Inner, Outer),
            Modifier.weight(1f)
        )
        if (temperature != null) {
            InfoTile(
                stringResource(temperature), stringResource(R.string.dash_temperature),
                RoundedCornerShape(Inner, Inner, Outer, Inner),
                Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun InfoTile(value: String, label: String, shape: Shape, modifier: Modifier) {
    Surface(modifier.fillMaxHeight(), shape = shape, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.semantics(mergeDescendants = true) {}.padding(horizontal = 18.dp, vertical = 11.dp)) {
            Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
            Text(
                label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun Tip(index: Int, onNext: () -> Unit) {
    val tips = stringArrayResource(R.array.dash_tips)
    val next by rememberUpdatedState(onNext)
    // Restarts with every tip, so a manual change gets the full reading time.
    LaunchedEffect(index) {
        delay(TIP_INTERVAL_MS)
        next()
    }
    Row(
        Modifier.fillMaxWidth().padding(start = 18.dp, top = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(Modifier.weight(1f).heightIn(min = 60.dp)) {
            Text(
                stringResource(R.string.dash_tip_title),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                tips[index % tips.size],
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyMedium
            )
        }
        RoundIconButton(
            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            stringResource(R.string.dash_next_tip),
            onNext
        )
    }
}
