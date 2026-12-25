package com.tony.appbooster.presentation.screen.shizuku

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.tony.appbooster.R
import com.tony.appbooster.domain.model.shizuku.ShizukuState
import com.tony.appbooster.presentation.tools.shizukuStartCommand
import com.tony.appbooster.presentation.ui.components.ExpressiveScreen
import com.tony.appbooster.presentation.ui.components.PrimaryButton
import com.tony.appbooster.presentation.ui.components.RocketPhase
import com.tony.appbooster.presentation.ui.components.RoundIconButton
import com.tony.appbooster.presentation.ui.components.ScreenHeader
import com.tony.appbooster.presentation.ui.theme.AppBoosterTheme
import com.tony.appbooster.presentation.viewmodel.shizuku.ShizukuSetupStep
import com.tony.appbooster.presentation.viewmodel.shizuku.ShizukuSetupUiModel
import com.tony.appbooster.presentation.viewmodel.shizuku.ShizukuSetupViewModel
import kotlinx.coroutines.delay

private val SceneSize = 294.dp
private val CompactSceneSize = 224.dp

/**
 * First-run setup: install Shizuku, start it and allow OptiDroid, one step at a time. The rocket
 * gains a part at each step.
 *
 * @param viewModel ViewModel providing UI state and event callbacks.
 * @param onSetupComplete Called once all Shizuku prerequisites are satisfied.
 */
@Composable
fun ShizukuSetupScreen(
    viewModel: ShizukuSetupViewModel = hiltViewModel(),
    onSetupComplete: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current

    // Refresh state whenever the screen becomes visible again
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            viewModel.onResumed()
        }
    }

    LaunchedEffect(uiState.shizukuState) {
        if (uiState.shizukuState == ShizukuState.Ready) {
            delay(uiState.completionDelayMillis)
            onSetupComplete()
        }
    }

    ShizukuSetupContent(
        uiState = uiState,
        onInstallClicked = viewModel::onInstallShizukuClicked,
        onOpenShizukuClicked = viewModel::onOpenShizukuClicked,
        onRequestPermissionClicked = viewModel::onRequestPermissionClicked,
        onRefreshClicked = viewModel::refreshState
    )
}

@Composable
private fun ShizukuSetupContent(
    uiState: ShizukuSetupUiModel,
    onInstallClicked: () -> Unit,
    onOpenShizukuClicked: () -> Unit,
    onRequestPermissionClicked: () -> Unit,
    onRefreshClicked: () -> Unit
) {
    val step = uiState.step
    val error = (uiState.shizukuState as? ShizukuState.Error)?.takeIf { step == ShizukuSetupStep.GRANT_PERMISSION }
    val phase = when (step) {
        ShizukuSetupStep.INSTALL_SHIZUKU -> RocketPhase.SETUP_INSTALL
        ShizukuSetupStep.START_SERVICE -> RocketPhase.SETUP_START
        ShizukuSetupStep.GRANT_PERMISSION -> RocketPhase.SETUP_ALLOW
        ShizukuSetupStep.CHECK_STATUS, ShizukuSetupStep.READY -> RocketPhase.READY
    }

    ExpressiveScreen(
        phase = phase,
        sceneSize = if (step == ShizukuSetupStep.START_SERVICE) CompactSceneSize else SceneSize,
        header = {
            ScreenHeader(
                title = stringResource(R.string.app_name),
                trailing = {
                    RoundIconButton(Icons.Rounded.Refresh, stringResource(R.string.setup_refresh), onRefreshClicked)
                }
            )
        },
        actions = {
            when {
                error != null -> PrimaryButton(stringResource(R.string.setup_error_action), onRefreshClicked)
                step == ShizukuSetupStep.INSTALL_SHIZUKU ->
                    PrimaryButton(stringResource(R.string.setup_install_action), onInstallClicked)
                step == ShizukuSetupStep.START_SERVICE ->
                    PrimaryButton(stringResource(R.string.setup_start_action), onOpenShizukuClicked)
                step == ShizukuSetupStep.GRANT_PERMISSION ->
                    PrimaryButton(stringResource(R.string.setup_allow_action), onRequestPermissionClicked)
            }
        }
    ) {
        when {
            error != null -> StepTexts(stringResource(R.string.setup_error_title), error.message)
            step == ShizukuSetupStep.INSTALL_SHIZUKU -> {
                StepSegments(current = 0)
                StepTexts(stringResource(R.string.setup_install_title), stringResource(R.string.setup_install_body))
            }
            step == ShizukuSetupStep.START_SERVICE -> {
                StepSegments(current = 1)
                StepTexts(stringResource(R.string.setup_start_title), stringResource(R.string.setup_start_body))
                val packageManager = LocalContext.current.packageManager
                CommandCard(remember(packageManager) { shizukuStartCommand(packageManager) })
            }
            step == ShizukuSetupStep.GRANT_PERMISSION -> {
                StepSegments(current = 2)
                StepTexts(stringResource(R.string.setup_allow_title), stringResource(R.string.setup_allow_body))
            }
        }
    }
}

/**
 * Install / Start / Allow progress: finished steps are ticked, the current one is a pill.
 *
 * @param current Index of the step the user is on.
 */
@Composable
private fun StepSegments(current: Int) {
    val names = listOf(R.string.setup_step_install, R.string.setup_step_start, R.string.setup_step_allow)
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        names.forEachIndexed { index, name ->
            val done = index < current
            val now = index == current
            val scheme = MaterialTheme.colorScheme
            val container by animateColorAsState(
                when {
                    now -> scheme.tertiaryContainer
                    done -> scheme.secondaryContainer
                    else -> scheme.surfaceContainer
                },
                label = "segment"
            )
            val radius by animateDpAsState(
                if (now) 22.dp else 12.dp,
                spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow),
                label = "segmentCorner"
            )
            val state = stringResource(
                when {
                    done -> R.string.setup_step_done_state
                    now -> R.string.setup_step_current_state
                    else -> R.string.setup_step_next_state
                }
            )
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .heightIn(min = 44.dp)
                    .semantics(mergeDescendants = true) { stateDescription = state },
                shape = RoundedCornerShape(radius.coerceAtLeast(0.dp)),
                color = container,
                contentColor = when {
                    now -> scheme.onTertiaryContainer
                    done -> scheme.onSecondaryContainer
                    else -> scheme.onSurfaceVariant
                }
            ) {
                Row(
                    Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (done) Icon(Icons.Rounded.Check, null, Modifier.size(16.dp))
                    Text(stringResource(name), style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.StepTexts(title: String, body: String) {
    Text(
        title,
        Modifier.padding(top = 22.dp).semantics { heading() },
        style = MaterialTheme.typography.headlineLarge
    )
    Text(
        body,
        Modifier.padding(top = 8.dp),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** The adb command with a button that copies it. */
@Composable
private fun CommandCard(command: String) {
    val context = LocalContext.current
    var copied by rememberSaveable { mutableStateOf(false) }
    Surface(
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 4.dp)) {
            Text(
                command,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, lineHeight = 20.sp)
            )
            TextButton(
                onClick = {
                    context.getSystemService(ClipboardManager::class.java)
                        .setPrimaryClip(ClipData.newPlainText("adb", command))
                    copied = true
                },
                // The explicit width replaces the default one, which would push the text off the left edge.
                modifier = Modifier.defaultMinSize(minWidth = 1.dp, minHeight = 48.dp),
                contentPadding = PaddingValues(0.dp)
            ) {
                Text(
                    stringResource(if (copied) R.string.setup_copied else R.string.setup_copy),
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}

@Composable
private fun SetupPreview(state: ShizukuState, darkTheme: Boolean = true) = AppBoosterTheme(darkTheme = darkTheme) {
    ShizukuSetupContent(
        uiState = ShizukuSetupUiModel(shizukuState = state, isFirstCheckDone = true),
        onInstallClicked = {},
        onOpenShizukuClicked = {},
        onRequestPermissionClicked = {},
        onRefreshClicked = {}
    )
}

@Preview(name = "Install, dark", widthDp = 390, heightDp = 844)
@Composable
private fun InstallPreview() = SetupPreview(ShizukuState.NotInstalled)

@Preview(name = "Start, dark", widthDp = 390, heightDp = 844)
@Composable
private fun StartPreview() = SetupPreview(ShizukuState.NotRunning)

@Preview(name = "Allow, dark", widthDp = 390, heightDp = 844)
@Composable
private fun AllowPreview() = SetupPreview(ShizukuState.PermissionRequired)

@Preview(name = "Allow, light", widthDp = 390, heightDp = 844)
@Composable
private fun AllowLightPreview() = SetupPreview(ShizukuState.PermissionRequired, darkTheme = false)

@Preview(name = "Start, short screen", widthDp = 390, heightDp = 600)
@Composable
private fun StartShortPreview() = SetupPreview(ShizukuState.NotRunning)
