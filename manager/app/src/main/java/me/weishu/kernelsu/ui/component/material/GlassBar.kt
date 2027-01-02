package me.weishu.kernelsu.ui.component.material

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.IconButton
import androidx.compose.ui.graphics.Shape
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

internal val LocalBarSource = staticCompositionLocalOf<HazeState?> { null }

// Keep side and bottom insets outside the scroll viewport. The top inset scrolls with the content.
internal fun PaddingValues.withoutTop() = object : PaddingValues by this {
    override fun calculateTopPadding() = 0.dp
}

@Composable
@OptIn(ExperimentalHazeApi::class)
internal fun Modifier.glassBar(): Modifier {
    val source = LocalBarSource.current ?: return this
    val surface = MaterialTheme.colorScheme.surfaceContainer
    val gradient = remember {
        HazeProgressive.verticalGradient(startIntensity = 1f, endIntensity = 0f, preferPerformance = true)
    }
    return hazeEffect(source) {
        backgroundColor = surface
        blurRadius = 22.dp
        noiseFactor = 0f
        inputScale = HazeInputScale.Fixed(0.5f)
        progressive = gradient
        tints = listOf(HazeTint(surface.copy(alpha = 0.62f)))
    }
}

@Composable
internal fun glassActionTint() = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.86f)

@Composable
internal fun GlassActions(content: @Composable RowScope.() -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(
            LocalContentColor provides MaterialTheme.colorScheme.onSecondaryContainer,
            LocalSymbolWeight provides 500,
        ) { content() }
    }
}

@Composable
internal fun GlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    content: @Composable () -> Unit,
) {
    val source = LocalBarSource.current
    val colors = MaterialTheme.colorScheme
    val tint = glassActionTint()
    IconButton(
        onClick = onClick,
        shape = shape,
        modifier = modifier.size(48.dp).clip(shape).hazeEffect(source) {
            backgroundColor = colors.surfaceContainer
            blurRadius = 16.dp
            noiseFactor = 0f
            tints = listOf(HazeTint(tint))
        },
        content = content,
    )
}
