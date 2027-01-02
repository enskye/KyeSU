package me.weishu.kernelsu.ui.component.material

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

internal class CardAction(
    val label: String,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
    val onLongClick: (() -> Unit)? = null,
    val icon: @Composable () -> Unit,
)

@Composable
internal fun ConnectedActions(first: CardAction, second: CardAction) {
    ButtonGroup(
        overflowIndicator = { ButtonGroupDefaults.OverflowIndicator(it) },
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        listOf(first, second).forEachIndexed { index, action ->
            customItem(
                buttonGroupContent = {
                    val source = remember { MutableInteractionSource() }
                    val colors = MaterialTheme.colorScheme
                    Surface(
                        modifier = Modifier.animateWidth(source).minimumInteractiveComponentSize(),
                        shape = if (index == 0) ButtonGroupDefaults.connectedLeadingButtonShape
                            else ButtonGroupDefaults.connectedTrailingButtonShape,
                        color = if (action.enabled) colors.secondaryContainer else colors.onSurface.copy(alpha = 0.12f),
                        contentColor = if (action.enabled) colors.onSecondaryContainer else colors.onSurface.copy(alpha = 0.38f),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp, ButtonDefaults.MinHeight)
                                .semantics { contentDescription = action.label }
                                .combinedClickable(
                                    interactionSource = source,
                                    enabled = action.enabled,
                                    role = Role.Button,
                                    onLongClick = action.onLongClick,
                                    onClick = action.onClick,
                                ),
                            contentAlignment = Alignment.Center,
                        ) { action.icon() }
                    }
                },
                menuContent = { menu ->
                    Row(
                        modifier = Modifier.combinedClickable(
                            enabled = action.enabled,
                            role = Role.Button,
                            onClick = { menu.dismiss(); action.onClick() },
                            onLongClick = action.onLongClick?.let { shortcut ->
                                { menu.dismiss(); shortcut() }
                            },
                        ).padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        action.icon()
                        Text(action.label)
                    }
                },
            )
        }
    }
}
