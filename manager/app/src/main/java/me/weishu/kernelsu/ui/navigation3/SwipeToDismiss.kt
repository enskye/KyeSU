package me.weishu.kernelsu.ui.navigation3

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import kotlin.math.abs

@Composable
internal fun Modifier.swipeToDismiss(enabled: Boolean): Modifier {
    if (!enabled) return this
    val dispatcher = LocalNavigationEventDispatcherOwner.current?.navigationEventDispatcher ?: return this
    val input = remember(dispatcher) { DirectNavigationEventInput() }
    val rightToLeft = LocalLayoutDirection.current == LayoutDirection.Rtl
    val direction = if (rightToLeft) -1 else 1
    val edge = if (rightToLeft) NavigationEvent.EDGE_RIGHT else NavigationEvent.EDGE_LEFT

    DisposableEffect(dispatcher, input) {
        dispatcher.addInput(input)
        onDispose { dispatcher.removeInput(input) }
    }

    return pointerInput(input, direction) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val slop = viewConfiguration.touchSlop
            var started = false
            var progress = 0f
            try {
                while (true) {
                    val pass = if (started) PointerEventPass.Initial else PointerEventPass.Final
                    val event = awaitPointerEvent(pass)
                    if (event.changes.any { it.id != down.id && it.pressed }) break
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) {
                        if (started) {
                            change.consume()
                            started = false
                            if (progress >= 0.25f) input.backCompleted() else input.backCancelled()
                        }
                        break
                    }
                    val delta = change.position - down.position
                    val distance = delta.x * direction
                    if (!started) {
                        if (change.isConsumed || abs(delta.y) > slop || distance < -slop) break
                        if (distance <= slop || distance <= abs(delta.y)) continue
                        input.backStarted(NavigationEvent(edge, 0f, down.position.x, down.position.y))
                        started = true
                    }
                    change.consume()
                    progress = ((distance - slop) / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    input.backProgressed(NavigationEvent(edge, progress, change.position.x, change.position.y))
                }
            } finally {
                if (started) input.backCancelled()
            }
        }
    }
}
