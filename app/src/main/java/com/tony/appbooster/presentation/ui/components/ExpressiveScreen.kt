package com.tony.appbooster.presentation.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import kotlin.math.cos

/**
 * Layout shared by setup and dashboard: header, rocket scene, content and actions pinned at the
 * bottom.
 *
 * On phones everything is stacked and scrolls when it does not fit. From 600 dp of width the scene
 * moves to the left and the rest to the right. The scene keeps its state across both layouts.
 *
 * @param phase What the rocket is doing.
 * @param sceneSize Side of the scene on phones; changes are animated. Design values: 266 home,
 *        246 running, 288 done, 294 setup, 224 setup with the command visible.
 * @param header Usually a [ScreenHeader].
 * @param actions Buttons kept at the bottom.
 * @param content Texts and tiles between scene and actions.
 */
@Composable
fun ExpressiveScreen(
    phase: RocketPhase,
    sceneSize: Dp,
    header: @Composable () -> Unit,
    actions: @Composable ColumnScope.() -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val currentPhase by rememberUpdatedState(phase)
    val scene = remember { movableContentOf<Modifier> { RocketScene(currentPhase, it) } }

    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        BoxWithConstraints(Modifier.windowInsetsPadding(WindowInsets.safeDrawing).fillMaxSize()) {
            val viewport = maxHeight
            if (maxWidth >= 600.dp) {
                Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 8.dp)) {
                    header()
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                            scene(Modifier.size(min(420.dp, viewport - 80.dp).coerceAtLeast(120.dp)))
                        }
                        Column(
                            Modifier.weight(1f).widthIn(max = 460.dp).verticalScroll(rememberScrollState()).padding(vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(28.dp)
                        ) {
                            Column(content = content)
                            Column(content = actions)
                        }
                    }
                }
            } else {
                val side = animateDpAsState(sceneSize, spring(0.75f, Spring.StiffnessMediumLow), label = "scene")
                Column(
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .heightIn(min = viewport)
                        .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        header()
                        scene(Modifier.align(Alignment.CenterHorizontally).squareOf(side))
                        content()
                    }
                    Column(Modifier.padding(top = 16.dp), content = actions)
                }
            }
        }
    }
}

/** Square whose side is read while measuring, so animating it does not recompose the screen. */
private fun Modifier.squareOf(side: State<Dp>) = layout { measurable, constraints ->
    val px = side.value.roundToPx().coerceIn(0, constraints.maxWidth)
    val placeable = measurable.measure(Constraints.fixed(px, px))
    layout(px, px) { placeable.place(0, 0) }
}

/**
 * Top row of a screen.
 *
 * @param title App name or screen title.
 * @param style `titleLarge` for the app name, `headlineMedium` for secondary screens.
 * @param leading Optional button before the title, e.g. back.
 * @param trailing Optional button at the end, e.g. settings.
 */
@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.titleLarge,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        leading?.invoke()
        Text(title, Modifier.weight(1f).semantics { heading() }, style = style)
        trailing?.invoke()
    }
}

/**
 * Icon on a scalloped background.
 *
 * @param icon Decorative icon; describe its meaning in the text next to it.
 * @param side Side of the badge: 84 in the heat sheet, 56 in settings.
 */
@Composable
fun ScallopBadge(icon: ImageVector, side: Dp, container: Color, content: Color, modifier: Modifier = Modifier) {
    val path = remember { Path() }
    Box(modifier.size(side), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val unit = size.minDimension / 320f
            path.setLobed(Offset(size.width / 2f, size.height / 2f)) { (142f + 11f * cos(9 * it)) * unit }
            drawPath(path, container)
        }
        Icon(icon, null, Modifier.size(side * 0.46f), tint = content)
    }
}
