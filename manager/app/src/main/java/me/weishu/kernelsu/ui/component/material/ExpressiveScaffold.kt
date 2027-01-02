package me.weishu.kernelsu.ui.component.material

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.lerp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.FabPosition
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

@Composable
fun ExpressiveScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    floatingActionButtonPosition: FabPosition = FabPosition.End,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    contentColor: Color = contentColorFor(containerColor),
    contentWindowInsets: WindowInsets = ScaffoldDefaults.contentWindowInsets,
    content: @Composable (PaddingValues) -> Unit,
) {
    val source = rememberHazeState()
    Scaffold(
        modifier = modifier,
        topBar = { CompositionLocalProvider(LocalBarSource provides source, content = topBar) },
        bottomBar = bottomBar,
        snackbarHost = snackbarHost,
        floatingActionButton = {
            CompositionLocalProvider(LocalSymbolWeight provides 500, content = floatingActionButton)
        },
        floatingActionButtonPosition = floatingActionButtonPosition,
        containerColor = containerColor,
        contentColor = contentColor,
        contentWindowInsets = contentWindowInsets,
        content = { padding -> Box(Modifier.hazeSource(source)) { content(padding) } },
    )
}

@Composable
fun ExpressiveTopAppBar(
    title: @Composable () -> Unit,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    windowInsets: WindowInsets = TopAppBarDefaults.windowInsets,
    scrollBehavior: TopAppBarScrollBehavior? = null,
    titleIcon: (@Composable () -> Unit)? = null,
) {
    // Let Material handle dragging and snapping, but keep one title outside its clipped rows.
    val collapsed = 64.dp
    val expanded = 136.dp
    val progress = 1f - (scrollBehavior?.state?.collapsedFraction ?: 0f)
    val typography = MaterialTheme.typography
    Box(Modifier.glassBar().windowInsetsPadding(windowInsets)) {
        MediumFlexibleTopAppBar(
            title = {},
            collapsedHeight = collapsed,
            expandedHeight = expanded,
            windowInsets = WindowInsets(0, 0, 0, 0),
            scrollBehavior = scrollBehavior,
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                scrolledContainerColor = Color.Transparent,
            ),
        )
        Layout(
            modifier = Modifier.matchParentSize(),
            content = {
                GlassActions { navigationIcon() }
                GlassActions(actions)
                Box { titleIcon?.invoke() }
                Box {
                    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                        ProvideTextStyle(lerp(typography.titleLarge, typography.headlineMedium, progress), title)
                    }
                }
            },
        ) { children, constraints ->
            val width = constraints.maxWidth
            val height = constraints.maxHeight
            val edge = 16.dp.roundToPx()
            val gap = 12.dp.roundToPx()
            val row = collapsed.roundToPx()
            val loose = constraints.copy(minWidth = 0, minHeight = 0)
            val leading = children[0].measure(loose)
            val trailing = children[1].measure(loose)
            val icon = children[2].measure(loose)
            // Move horizontally only once the label is below the buttons.
            val down = ((height - row).toFloat() / (expanded - collapsed).toPx()).coerceIn(0f, 1f)
            val clear = ((down - 0.65f) / 0.35f).coerceIn(0f, 1f)
            val start = edge + if (leading.width == 0) 0 else ((leading.width + gap) * (1f - clear)).roundToInt()
            val end = edge + if (trailing.width == 0) 0 else ((trailing.width + gap) * (1f - clear)).roundToInt()
            val iconSpace = if (icon.width == 0) 0 else ((icon.width + gap) * clear).roundToInt()
            val label = children[3].measure(loose.copy(maxWidth = (width - start - end - iconSpace).coerceAtLeast(0)))
            val center = (row / 2 + (height - row) * 0.94f).roundToInt()
            layout(width, height) {
                leading.placeRelative(edge, (row - leading.height) / 2)
                trailing.placeRelative(width - edge - trailing.width, (row - trailing.height) / 2)
                if (clear > 0f && icon.width > 0) {
                    icon.placeRelativeWithLayer(start - (icon.width * (1f - clear) / 2).roundToInt(), center - icon.height / 2) {
                        alpha = clear
                        scaleX = clear
                        scaleY = clear
                    }
                }
                label.placeRelative(start + iconSpace, (center - label.height / 2).coerceIn(0, height - label.height))
            }
        }
    }
}
