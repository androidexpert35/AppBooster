package com.tony.appbooster.presentation.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.tony.appbooster.presentation.ui.theme.AppBoosterTheme

private val Outer = 24.dp
private val Inner = 8.dp

/** Space between surfaces that belong to the same group. */
val GroupGap = 3.dp

/**
 * Shape of the item at [index] in a vertical group of [count]: wide corners outside, tight inside.
 */
fun groupShape(index: Int, count: Int): Shape {
    val top = if (index == 0) Outer else Inner
    val bottom = if (index == count - 1) Outer else Inner
    return RoundedCornerShape(top, top, bottom, bottom)
}

/**
 * One figure in a [TileRow].
 *
 * @property value Large text.
 * @property label Caption under it.
 */
data class Tile(val value: String, val label: String)

/**
 * Figures side by side, drawn as one connected group.
 *
 * @param tiles Two or three figures.
 * @param shapeAt Shape of each tile; override it when the row continues another group.
 */
@Composable
fun TileRow(
    tiles: List<Tile>,
    modifier: Modifier = Modifier,
    shapeAt: (Int) -> Shape = { index ->
        val start = if (index == 0) Outer else Inner
        val end = if (index == tiles.lastIndex) Outer else Inner
        RoundedCornerShape(topStart = start, bottomStart = start, topEnd = end, bottomEnd = end)
    }
) {
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(GroupGap)) {
        tiles.forEachIndexed { index, tile ->
            Surface(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                shape = shapeAt(index),
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(Modifier.semantics(mergeDescendants = true) {}.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text(tile.value, style = MaterialTheme.typography.titleLarge)
                    Text(
                        tile.label,
                        // Long words break at a syllable when text is enlarged.
                        style = MaterialTheme.typography.bodySmall.copy(hyphens = Hyphens.Auto, lineBreak = LineBreak.Paragraph),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/** Title above a group of rows. */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier.padding(start = 18.dp, top = 26.dp, bottom = 10.dp).semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary
    )
}

/** Row with a switch; the whole row toggles it. */
@Composable
fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    shape: Shape,
    modifier: Modifier = Modifier
) {
    GroupRow(shape, modifier, Modifier.toggleable(checked, role = Role.Switch, onValueChange = onCheckedChange)) {
        RowTexts(title, subtitle, Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                uncheckedTrackColor = Color.Transparent,
                uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        )
    }
}

/** Row with a radio button. Wrap the group in `Modifier.selectableGroup()`. */
@Composable
fun ChoiceRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onSelect: () -> Unit,
    shape: Shape,
    modifier: Modifier = Modifier
) {
    GroupRow(shape, modifier, Modifier.selectable(selected, role = Role.RadioButton, onClick = onSelect)) {
        RowTexts(title, subtitle, Modifier.weight(1f))
        RadioButton(selected = selected, onClick = null)
    }
}

/** Question that opens to show its answer. */
@Composable
fun ExpandRow(
    title: String,
    body: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    shape: Shape,
    modifier: Modifier = Modifier
) {
    val angle by animateFloatAsState(if (expanded) 180f else 0f, label = "arrow")
    Surface(modifier.fillMaxWidth(), shape = shape, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(
            Modifier
                .semantics {
                    // Announced as expanded or collapsed rather than checked.
                    if (expanded) collapse { onToggle(); true } else expand { onToggle(); true }
                }
                .clickable(role = Role.Button, onClick = onToggle)
        ) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 58.dp).padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Icon(Icons.Rounded.KeyboardArrowDown, null, Modifier.rotate(angle))
            }
            AnimatedVisibility(expanded) {
                Text(
                    body,
                    Modifier.padding(start = 18.dp, end = 18.dp, bottom = 18.dp),
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = MaterialTheme.typography.titleMedium.lineHeight),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Row that opens something, or only shows a [value] when [onClick] is null.
 *
 * @param icon Trailing icon; defaults to an arrow for clickable rows.
 */
@Composable
fun LinkRow(
    title: String,
    shape: Shape,
    modifier: Modifier = Modifier,
    value: String? = null,
    icon: ImageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
    onClick: (() -> Unit)? = null
) {
    GroupRow(shape, modifier, if (onClick == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onClick), 58) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        value?.let {
            Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (onClick != null) Icon(icon, null, Modifier.size(22.dp))
    }
}

/**
 * Two or more exclusive options in one pill.
 *
 * @param options Labels, in order.
 * @param selected Index of the current option.
 */
@Composable
fun ModeToggle(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(Modifier.padding(4.dp).height(IntrinsicSize.Min).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            options.forEachIndexed { index, label ->
                val active = index == selected
                val container by animateColorAsState(
                    if (active) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent, label = "mode"
                )
                Surface(
                    modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp),
                    shape = RoundedCornerShape(24.dp),
                    color = container,
                    contentColor = if (active) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface
                ) {
                    Row(
                        Modifier
                            .selectable(active, role = Role.RadioButton) { onSelect(index) }
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) { Text(label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center) }
                }
            }
        }
    }
}

@Composable
private fun GroupRow(
    shape: Shape,
    modifier: Modifier,
    interaction: Modifier,
    minHeight: Int = 72,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit
) {
    Surface(modifier.fillMaxWidth(), shape = shape, color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            interaction.heightIn(min = minHeight.dp).padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            content = content
        )
    }
}

@Composable
private fun RowTexts(title: String, subtitle: String, modifier: Modifier) {
    Column(modifier) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Preview(widthDp = 390)
@Composable
private fun GroupsPreview() = AppBoosterTheme(darkTheme = true) {
    Surface {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(GroupGap)) {
            TileRow(listOf(Tile("96", "To do"), Tile("37", "Optimized"), Tile("9", "Rarely used")))
            SectionTitle("Section")
            SwitchRow("Pause if hot", "Carries on once it cools", true, {}, groupShape(0, 4))
            ChoiceRow("Full", "Compiles everything", true, {}, groupShape(1, 4))
            ExpandRow("Why?", "Because.", true, {}, groupShape(2, 4))
            LinkRow("Version", groupShape(3, 4), value = "1.7.0")
            ModeToggle(listOf("Speed profile", "Full"), 0, {}, Modifier.padding(top = 20.dp))
        }
    }
}
