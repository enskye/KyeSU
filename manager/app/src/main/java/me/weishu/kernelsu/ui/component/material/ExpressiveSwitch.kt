package me.weishu.kernelsu.ui.component.material

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

@Composable
fun ExpressiveSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    thumbContent: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    colors: SwitchColors = expressiveSwitchColors(),
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    showThumbIcon: Boolean = true,
    rowHandlesTap: Boolean = false,
) {
    val pressed by interactionSource.collectIsPressedAsState()
    val change by rememberUpdatedState(onCheckedChange)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    var drag by remember(checked, enabled, rtl) { mutableStateOf<Float?>(null) }
    val motion = MaterialTheme.motionScheme
    val position by animateFloatAsState(
        targetValue = drag ?: if (checked) 1f else 0f,
        animationSpec = if (drag != null) snap() else motion.fastSpatialSpec(),
        label = "Switch position",
    )
    val fraction = position.coerceIn(0f, 1f)
    val hasIcon = thumbContent != null || (showThumbIcon && (checked || enabled))
    val diameter by animateFloatAsState(
        targetValue = when {
            enabled && (pressed || drag != null) -> 28f
            checked || hasIcon -> 24f
            else -> 16f
        },
        animationSpec = motion.fastSpatialSpec(),
        label = "Switch thumb size",
    )
    fun tint(off: Color, on: Color, disabledOff: Color, disabledOn: Color) =
        if (enabled) lerp(off, on, fraction) else if (checked) disabledOn else disabledOff

    val track = tint(colors.uncheckedTrackColor, colors.checkedTrackColor,
        colors.disabledUncheckedTrackColor, colors.disabledCheckedTrackColor)
    val outline = tint(colors.uncheckedBorderColor, colors.checkedBorderColor,
        colors.disabledUncheckedBorderColor, colors.disabledCheckedBorderColor)
    val thumb = tint(colors.uncheckedThumbColor, colors.checkedThumbColor,
        colors.disabledUncheckedThumbColor, colors.disabledCheckedThumbColor)
    val icon = tint(colors.uncheckedIconColor, colors.checkedIconColor,
        colors.disabledUncheckedIconColor, colors.disabledCheckedIconColor)
    val tap = if (rowHandlesTap) Modifier else Modifier.toggleable(
        value = checked,
        interactionSource = interactionSource,
        indication = ripple(bounded = false, radius = 20.dp),
        enabled = enabled,
        role = Role.Switch,
        onValueChange = onCheckedChange,
    )
    Box(
        modifier.then(tap).pointerInput(checked, enabled, rtl) {
            if (!enabled) return@pointerInput
            val travel = 20.dp.toPx()
            try {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { event, _ ->
                        event.consume()
                        val offset = (event.position.x - size.width / 2f) / travel
                        drag = (0.5f + if (rtl) -offset else offset).coerceIn(0f, 1f)
                    },
                    onDragCancel = { drag = null },
                    onDragEnd = {
                        val next = drag?.let { it >= 0.5f }
                        drag = null
                        if (next != null && next != checked) change(next)
                    },
                )
            } finally {
                drag = null
            }
        }.minimumInteractiveComponentSize()
            .size(52.dp, 32.dp)
            .background(track, CircleShape)
            .border(2.dp, outline, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.offset(x = ((fraction - 0.5f) * 20f).dp)
                .size(diameter.dp).background(thumb, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            CompositionLocalProvider(LocalContentColor provides icon) {
                if (thumbContent != null) thumbContent() else if (hasIcon) {
                    Icon(
                        imageVector = if (fraction >= 0.5f) Icons.Filled.Check else Icons.Filled.Close,
                        contentDescription = null,
                        modifier = Modifier.size(SwitchDefaults.IconSize),
                    )
                }
            }
        }
    }
}

@Composable
fun expressiveSwitchColors(
    checkedIconColor: Color = MaterialTheme.colorScheme.primary,
    uncheckedIconColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    disabledCheckedThumbColor: Color = MaterialTheme.colorScheme.surface.copy(alpha = 0.38f),
    disabledCheckedTrackColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
    disabledCheckedIconColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
    disabledUncheckedThumbColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.38f),
    disabledUncheckedTrackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.12f),
    disabledUncheckedBorderColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
    disabledUncheckedIconColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
): SwitchColors = SwitchDefaults.colors(
    checkedIconColor = checkedIconColor,
    uncheckedIconColor = uncheckedIconColor,
    disabledCheckedThumbColor = disabledCheckedThumbColor,
    disabledCheckedTrackColor = disabledCheckedTrackColor,
    disabledCheckedIconColor = disabledCheckedIconColor,
    disabledUncheckedThumbColor = disabledUncheckedThumbColor,
    disabledUncheckedTrackColor = disabledUncheckedTrackColor,
    disabledUncheckedBorderColor = disabledUncheckedBorderColor,
    disabledUncheckedIconColor = disabledUncheckedIconColor,
)
