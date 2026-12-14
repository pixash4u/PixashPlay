package com.example.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Velocity

/**
 * Coordinates horizontal touch gestures between child carousels/chips/sliders
 * and the top-level Audio/Video mode HorizontalPager.
 */
@Stable
class HorizontalChildSwipeGuard {
    private var activePointerCount by mutableIntStateOf(0)

    val isChildTouchActive: Boolean
        get() = activePointerCount > 0

    fun incrementActive() {
        activePointerCount++
    }

    fun decrementActive() {
        if (activePointerCount > 0) {
            activePointerCount--
        }
    }

    fun reset() {
        activePointerCount = 0
    }
}

val LocalHorizontalChildSwipeGuard = compositionLocalOf<HorizontalChildSwipeGuard?> { null }

/**
 * Consumes leftover horizontal scroll/fling from a horizontally scrollable child (like LazyRow or
 * a chip row) so hitting the start or end bound never leaks into the parent mode HorizontalPager,
 * while leaving vertical scroll untouched.
 */
private object ConsumeResidualHorizontalConnection : NestedScrollConnection {
    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource
    ): Offset = Offset(x = available.x, y = 0f)

    override suspend fun onPostFling(
        consumed: Velocity,
        available: Velocity
    ): Velocity = Velocity(x = available.x, y = 0f)
}

@Composable
fun rememberHorizontalChildSwipeGuard(): HorizontalChildSwipeGuard =
    remember { HorizontalChildSwipeGuard() }

/**
 * Marks a child composable (carousel, chip row, banner, seek slider, or segmented switch) as
 * owning horizontal drags first so parent Audio/Video mode swipe does not intercept it.
 */
fun Modifier.blockParentModeSwipe(): Modifier = composed {
    val guard = LocalHorizontalChildSwipeGuard.current
    val nestedModifier = Modifier.nestedScroll(ConsumeResidualHorizontalConnection)
    if (guard == null) {
        nestedModifier
    } else {
        nestedModifier.pointerInput(guard) {
            awaitPointerEventScope {
                var wasHoldingPointer = false
                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val anyPressed = event.changes.any { it.pressed }
                        if (anyPressed && !wasHoldingPointer) {
                            wasHoldingPointer = true
                            guard.incrementActive()
                        } else if (!anyPressed && wasHoldingPointer) {
                            wasHoldingPointer = false
                            guard.decrementActive()
                        }
                    }
                } finally {
                    if (wasHoldingPointer) {
                        guard.decrementActive()
                    }
                }
            }
        }
    }
}
