package me.priyanshu.vetrowave.desktop.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.IconButton
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Clean macOS-style dropdown selector (`Label ⌃⌄`) opening a rounded theme-matched menu
 * with a checkmark on the currently selected option. Replaces crowded pill rows across the app.
 */
@Composable
fun <T> VetroDropdown(
    selected: T,
    options: List<T>,
    labelFor: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    swatchFor: ((T) -> Color?)? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    val dark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
    val triggerBg = if (dark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)
    val triggerBorder = if (dark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.12f)
    val menuBg = if (dark) Color(0xFF1F1F22) else Color(0xFFF6F6F8)

    Box(modifier = modifier) {
        Surface(
            color = triggerBg,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(0.75.dp, triggerBorder),
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable { expanded = true },
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            ) {
                swatchFor?.invoke(selected)?.let { swatch ->
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(swatch)
                            .border(0.6.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                    )
                }
                Text(
                    text = labelFor(selected),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(if (dark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)),
                ) {
                    Icon(
                        Icons.Rounded.UnfoldMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(14.dp),
            containerColor = menuBg,
            tonalElevation = 0.dp,
            shadowElevation = 10.dp,
            border = BorderStroke(0.75.dp, triggerBorder),
        ) {
            val sepColor = if (dark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f)
            options.forEachIndexed { idx, option ->
                if (idx > 0) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = sepColor,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
                val isSelected = option == selected
                DropdownMenuItem(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                    modifier = Modifier.height(34.dp),
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(modifier = Modifier.width(14.dp), contentAlignment = Alignment.Center) {
                                if (isSelected) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                            swatchFor?.invoke(option)?.let { swatch ->
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(swatch)
                                        .border(0.6.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                                )
                            }
                            Text(
                                text = labelFor(option),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    },
                )
            }
        }
    }
}

/**
 * Compact multi-select dropdown (`English, Hindi ⌃⌄`) with crisp separators and checkmarks.
 * Toggling an item keeps the menu open so users can select multiple languages easily.
 */
@Composable
fun <T> VetroMultiDropdown(
    selected: Set<T>,
    options: List<T>,
    summaryText: String,
    labelFor: (T) -> String,
    onToggle: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val dark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
    val triggerBg = if (dark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)
    val triggerBorder = if (dark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.12f)
    val menuBg = if (dark) Color(0xFF1F1F22) else Color(0xFFF6F6F8)
    val sepColor = if (dark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f)

    Box(modifier = modifier) {
        Surface(
            color = triggerBg,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(0.75.dp, triggerBorder),
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable { expanded = true },
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            ) {
                Text(
                    text = summaryText,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(if (dark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)),
                ) {
                    Icon(
                        Icons.Rounded.UnfoldMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(14.dp),
            containerColor = menuBg,
            tonalElevation = 0.dp,
            shadowElevation = 10.dp,
            border = BorderStroke(0.75.dp, triggerBorder),
        ) {
            options.forEachIndexed { idx, option ->
                if (idx > 0) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = sepColor,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
                val isSelected = option in selected
                DropdownMenuItem(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                    modifier = Modifier.height(34.dp),
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(modifier = Modifier.width(14.dp), contentAlignment = Alignment.Center) {
                                if (isSelected) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                            Text(
                                text = labelFor(option),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    onClick = { onToggle(option) },
                )
            }
        }
    }
}

/**
 * Clean capsule slider matching VetroWave Mobile's `CupertinoSlider` geometry
 * (`6.dp` pill track, `40.dp × 24.dp` capsule thumb) using the selected theme colors.
 * No iOS 27 glass effect yet — ready to swap to liquid glass when desktop glass is added.
 */
@Composable
fun VetroSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    enabled: Boolean = true,
) {
    val dark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
    val activeColor = MaterialTheme.colorScheme.primary
    val inactiveColor = if (dark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.14f)
    val thumbColor = if (dark) Color(0xFFF5F5F7) else Color.White
    val thumbBorder = if (dark) Color.White.copy(alpha = 0.20f) else Color.Black.copy(alpha = 0.10f)

    val span = (valueRange.endInclusive - valueRange.start).takeIf { it > 0f } ?: 1f
    val clamped = value.coerceIn(valueRange)
    val fraction = ((clamped - valueRange.start) / span).coerceIn(0f, 1f)

    val currentOnChange by rememberUpdatedState(onValueChange)
    val currentOnFinished by rememberUpdatedState(onValueChangeFinished)
    val thumbWidth = 40.dp
    val thumbHeight = 24.dp
    val trackHeight = 6.dp
    val density = LocalDensity.current

    fun snapValue(rawFraction: Float): Float {
        val f = rawFraction.coerceIn(0f, 1f)
        val snappedF = if (steps > 0) {
            val intervals = steps + 1
            (f * intervals).roundToInt().toFloat() / intervals
        } else f
        return valueRange.start + snappedF * span
    }

    BoxWithConstraints(
        modifier = modifier
            .height(30.dp)
            .clip(RoundedCornerShape(15.dp))
            .then(
                if (enabled) {
                    Modifier
                        .pointerInput(valueRange, steps) {
                            detectTapGestures { offset ->
                                val thumbPx = with(density) { thumbWidth.toPx() }
                                val usable = (size.width - thumbPx).coerceAtLeast(1f)
                                val f = ((offset.x - thumbPx / 2f) / usable).coerceIn(0f, 1f)
                                currentOnChange(snapValue(f))
                                currentOnFinished?.invoke()
                            }
                        }
                        .pointerInput(valueRange, steps) {
                            detectHorizontalDragGestures(
                                onDragEnd = { currentOnFinished?.invoke() },
                                onDragCancel = { currentOnFinished?.invoke() },
                            ) { change, _ ->
                                change.consume()
                                val thumbPx = with(density) { thumbWidth.toPx() }
                                val usable = (size.width - thumbPx).coerceAtLeast(1f)
                                val f = ((change.position.x - thumbPx / 2f) / usable).coerceIn(0f, 1f)
                                currentOnChange(snapValue(f))
                            }
                        }
                } else Modifier,
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        val totalWidthPx = with(density) { maxWidth.toPx() }
        val thumbWidthPx = with(density) { thumbWidth.toPx() }
        val travelPx = (totalWidthPx - thumbWidthPx).coerceAtLeast(0f)
        val thumbOffsetX = (travelPx * fraction).roundToInt()

        // Inactive track
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(trackHeight)
                .clip(CircleShape)
                .background(inactiveColor),
        )
        // Active track
        Box(
            modifier = Modifier
                .width(with(density) { (thumbOffsetX + thumbWidthPx / 2f).toDp() })
                .height(trackHeight)
                .clip(CircleShape)
                .background(activeColor),
        )
        // Capsule pill thumb (phone CupertinoSlider shape, theme-matched solid surface)
        Box(
            modifier = Modifier
                .offset { IntOffset(thumbOffsetX, 0) }
                .size(thumbWidth, thumbHeight)
                .shadow(elevation = 4.dp, shape = CircleShape)
                .clip(CircleShape)
                .background(thumbColor)
                .border(0.75.dp, thumbBorder, CircleShape),
        )
    }
}

/**
 * Phone-style segmented pill control: one big rounded container holding equal side-by-side
 * segments inside, with a crisp highlighted pill on the selected item (no verbose descriptions).
 */
@Composable
fun <T> VetroSegmentedControl(
    selected: T,
    options: List<T>,
    labelFor: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
    val trackBg = if (dark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)
    val selectedBg = if (dark) Color.White.copy(alpha = 0.20f) else Color.White
    val border = if (dark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)
    Surface(
        color = trackBg,
        shape = CircleShape,
        border = BorderStroke(0.75.dp, border),
        modifier = modifier.fillMaxWidth().height(38.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(32.dp)
                        .clip(CircleShape)
                        .then(
                            if (isSelected) Modifier.shadow(2.dp, CircleShape).background(selectedBg, CircleShape)
                            else Modifier,
                        )
                        .clickable { onSelect(option) }
                        .padding(horizontal = 8.dp),
                ) {
                    Text(
                        text = labelFor(option),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Compact capsule segmented pill matching `[ (Dark)  System  Light ]` with a darker
 * floating inner pill on the active item over a soft translucent track.
 */
@Composable
fun <T> VetroCompactSegmentedPill(
    selected: T,
    options: List<T>,
    labelFor: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
    val trackBg = if (dark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f)
    val selectedBg = if (dark) Color(0xFF1A1A1C) else Color.White
    val selectedFg = if (dark) Color.White else Color(0xFF141416)
    val unselectedFg = if (dark) Color.White.copy(alpha = 0.72f) else Color(0xFF141416).copy(alpha = 0.65f)
    Box(
        modifier = modifier
            .height(34.dp)
            .clip(CircleShape)
            .background(trackBg)
            .padding(3.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .height(28.dp)
                        .clip(CircleShape)
                        .then(
                            if (isSelected) Modifier.shadow(1.5.dp, CircleShape).background(selectedBg, CircleShape)
                            else Modifier,
                        )
                        .clickable { onSelect(option) }
                        .padding(horizontal = 13.dp),
                ) {
                    Text(
                        text = labelFor(option),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isSelected) selectedFg else unselectedFg,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

/**
 * Compact Karaoke (Vocal Reduction) button with floating control popover.
 * Includes a crisp `×` close button so the panel can always be hidden while Karaoke stays active.
 */
@Composable
fun DesktopKaraokeControl(
    enabled: Boolean,
    reduction: Float,
    onToggle: (Boolean) -> Unit,
    onReductionChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    val dark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
    val popupBg = if (dark) Color(0xFF1F1F22) else Color(0xFFF6F6F8)
    val popupBorder = if (dark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.12f)

    Box(modifier = modifier) {
        IconButton(
            onClick = {
                if (!enabled) {
                    onToggle(true)
                    open = true
                } else {
                    open = !open
                }
            },
            modifier = Modifier.size(34.dp),
        ) {
            Icon(
                Icons.Rounded.Mic,
                contentDescription = "Karaoke Vocal Reduction",
                tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(19.dp),
            )
        }
        if (open) {
            Popup(
                alignment = Alignment.TopCenter,
                offset = IntOffset(0, -140),
                onDismissRequest = { open = false },
                properties = PopupProperties(focusable = false),
            ) {
                Surface(
                    color = popupBg,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(0.75.dp, popupBorder),
                    shadowElevation = 12.dp,
                    modifier = Modifier.width(248.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                "Karaoke · ${(reduction * 100).toInt()}%",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    if (enabled) "Off" else "On",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable {
                                            val next = !enabled
                                            onToggle(next)
                                            if (!next) open = false
                                        }
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Close Karaoke controls",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .clickable { open = false },
                                )
                            }
                        }
                        VetroSlider(
                            value = reduction,
                            onValueChange = onReductionChange,
                            valueRange = 0f..1f,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}
