package me.weishu.kernelsu.ui.component.bottombar

import me.weishu.kernelsu.ui.component.material.SymbolIcon
import me.weishu.kernelsu.ui.component.material.RoundedSymbol
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import me.weishu.kernelsu.ui.component.material.LocalBarSource
import me.weishu.kernelsu.ui.component.material.glassActionTint
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import me.weishu.kernelsu.Natives
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.LocalMainPagerState

@Composable
fun BottomBarMaterial(navigationBadge: NavigationBadgeState, modifier: Modifier = Modifier) {
    val fullFeatured = Natives.isFullFeatured()
    if (!fullFeatured) return

    val mainPagerState = LocalMainPagerState.current

    val items = listOf(
        R.string.home to RoundedSymbol.Home,
        R.string.superuser to RoundedSymbol.Shield,
        R.string.module to RoundedSymbol.Extension,
        R.string.settings to RoundedSymbol.Settings
    )

    val colors = MaterialTheme.colorScheme
    val labelStyle = MaterialTheme.typography.labelLargeEmphasized
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val barPadding = 8.dp
    val itemSpacing = 4.dp
    val iconSlotWidth = 52.dp
    val labelEndPadding = 14.dp
    val barInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(barInsets)
            .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        val maxLabelWidth = (maxWidth - barPadding * 2 - itemSpacing * (items.size - 1) -
                iconSlotWidth * items.size).coerceAtLeast(0.dp)

        Surface(
            modifier = Modifier.height(64.dp),
            shape = CircleShape,
            color = Color.Transparent,
            shadowElevation = 8.dp,
        ) {
            Row(
                modifier = Modifier
                    .hazeEffect(LocalBarSource.current) {
                        backgroundColor = colors.surfaceContainer
                        blurRadius = 20.dp
                        noiseFactor = 0f
                        tints = listOf(HazeTint(colors.surfaceContainerHigh.copy(alpha = 0.68f)))
                    }
                    .padding(horizontal = barPadding)
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(itemSpacing),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEachIndexed { index, (labelRes, symbol) ->
                    val label = stringResource(labelRes)
                    val selected = mainPagerState.selectedPage == index
                    val badge = badgeFor(index, navigationBadge)
                    val expandedWidth = (with(density) {
                        textMeasurer.measure(label, style = labelStyle, maxLines = 1).size.width.toDp()
                    } + labelEndPadding).coerceAtMost(maxLabelWidth)
                    // Use a non-overshooting spec so shrinking labels never get a negative width.
                    val labelWidth by animateDpAsState(
                        targetValue = if (selected) expandedWidth else 0.dp,
                        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                        label = "navigation label width",
                    )
                    val background by animateColorAsState(
                        if (selected) glassActionTint() else Color.Transparent,
                        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                        label = "navigation item background",
                    )
                    val foreground by animateColorAsState(
                        if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant,
                        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                        label = "navigation item foreground",
                    )
                    Surface(
                        modifier = Modifier.height(48.dp),
                        shape = CircleShape,
                        color = background,
                        contentColor = foreground,
                    ) {
                        Row(
                            modifier = Modifier
                                .selectable(
                                    selected = selected,
                                    role = Role.Tab,
                                    onClick = { mainPagerState.animateToPage(index) },
                                )
                                .semantics {
                                    contentDescription = if (badge == null) label else "$label, ${badge.count}"
                                },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier.width(iconSlotWidth).clearAndSetSemantics {},
                                contentAlignment = Alignment.Center,
                            ) {
                                NavigationIconWithBadge(
                                    icon = symbol,
                                    selected = selected,
                                    contentDescription = null,
                                    badge = badge,
                                )
                            }
                            if (labelWidth > 0.dp && expandedWidth > labelEndPadding) {
                                Box(Modifier.width(labelWidth).clipToBounds()) {
                                    Text(
                                        text = label,
                                        color = foreground,
                                        modifier = Modifier
                                            .wrapContentWidth(Alignment.Start, unbounded = true)
                                            .width(expandedWidth)
                                            .padding(end = labelEndPadding)
                                            .clearAndSetSemantics {},
                                        style = labelStyle,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun NavigationIconWithBadge(
    icon: RoundedSymbol,
    selected: Boolean,
    contentDescription: String?,
    badge: NavBadge?,
) {
    val progress = animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "navigation symbol fill",
    )
    if (badge != null) {
        BadgedBox(
            badge = {
                when (badge.tone) {
                    BadgeTone.Alert -> Badge {
                        Text(badge.count.toString())
                    }

                    BadgeTone.Accent -> Badge(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ) {
                        Text(badge.count.toString())
                    }
                }
            }
        ) {
            SymbolIcon(icon, contentDescription, selection = progress)
        }
    } else {
        SymbolIcon(icon, contentDescription, selection = progress)
    }
}
