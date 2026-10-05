/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.appnav

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.bumble.appyx.core.navigation.transition.ModifierTransitionHandler
import com.bumble.appyx.core.navigation.transition.TransitionDescriptor
import com.bumble.appyx.navmodel.backstack.BackStack
import com.bumble.appyx.navmodel.backstack.transitionhandler.rememberBackstackFader
import com.bumble.appyx.navmodel.backstack.transitionhandler.rememberBackstackSlider
import io.element.android.appnav.room.RoomNavigationTarget
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.RoomIdOrAlias

/**
 * A TransitionHandler that uses fade transition when Placeholder is being removed,
 * and slide transition for all other cases. Rail switches (a room element reactivated
 * from STASHED) render as an instant cut: the reactivated element is keyed by its
 * fromState/toState — element state IS visible to the handler, unlike operation types
 * (the proven-dead approach) — and returns an empty modifier for that transition only.
 */
class LoggedInFlowTransitionHandler(
    private val backstack: BackStack<LoggedInFlowNode.NavTarget>,
    private val isRoomWarm: ((RoomId) -> Boolean)? = null,
    private val slider: ModifierTransitionHandler<LoggedInFlowNode.NavTarget, BackStack.State>,
    private val fader: ModifierTransitionHandler<LoggedInFlowNode.NavTarget, BackStack.State>,
) : ModifierTransitionHandler<LoggedInFlowNode.NavTarget, BackStack.State>() {
    override fun createModifier(
        modifier: Modifier,
        transition: Transition<BackStack.State>,
        descriptor: TransitionDescriptor<LoggedInFlowNode.NavTarget, BackStack.State>
    ): Modifier {
        // Rail switch into a retained room: the element was parked (STASHED) and is now
        // becoming active. Render it as an instant cut — no slide, no fade.
        if (descriptor.fromState == BackStack.State.STASHED &&
            descriptor.toState == BackStack.State.ACTIVE &&
            descriptor.element is LoggedInFlowNode.NavTarget.Room
        ) {
            return modifier
        }
        // Rail switch into a room whose Rust tier is already warm (pre-warmed at rail
        // appearance, or warmed by a previous visit whose Kotlin node was evicted by the
        // budget LRU): the rebuild is cheap and flash-free, so it also renders as an instant
        // cut. Truly cold rooms (first-ever visit) and non-plain entries (permalinks, deep
        // links, sub-screens) keep upstream's slide to signal the heavier load. Keyed on
        // element state + pool warmth, never on operation type (which the descriptor does
        // not carry).
        val element = descriptor.element
        if (descriptor.fromState == BackStack.State.CREATED &&
            descriptor.toState == BackStack.State.ACTIVE &&
            element is LoggedInFlowNode.NavTarget.Room &&
            element.isPlainOpen
        ) {
            val roomId = (element.roomIdOrAlias as? RoomIdOrAlias.Id)?.roomId
            if (roomId != null && isRoomWarm?.invoke(roomId) == true) {
                return modifier
            }
        }
        // Rail switch's OUTGOING room (the ACTIVE room parked below Home by the same
        // AttachRoomOperation that reactivates the target). The incoming room covers it
        // opaquely within one frame, but its finish pipeline (flip -> onTransitionFinished ->
        // element rewrite -> off-screen -> leaves composition) stalls behind the switch's own
        // composition burst for ~250-400ms, and through that window its static presence bleeds
        // through the composer strip's transparent gaps (the "settle" flash). Hide it at the cut:
        // the element stays composed (lifecycle and the retention pool's memory model intact) but
        // renders nothing while the normal pipeline retires it.
        if (descriptor.isOutgoingRailSwitch()) {
            return modifier.graphicsLayer { alpha = 0f }
        }
        val isPlaceholderBeingRemoved = backstack.elements.value.any { element ->
            element.key.navTarget == LoggedInFlowNode.NavTarget.Placeholder &&
                element.targetState != BackStack.State.ACTIVE
        }
        val handler = if (isPlaceholderBeingRemoved) fader else slider
        return handler.createModifier(modifier, transition, descriptor)
    }
}

private val LoggedInFlowNode.NavTarget.Room.isPlainOpen: Boolean
    get() = (initialElement as? RoomNavigationTarget.Root)?.eventId == null

/**
 * A rail switch's OUTGOING room: an ACTIVE room being parked to STASHED by an
 * [AttachRoomOperation] (clearBackstack, plain target). Keyed on the operation, never element
 * state alone — back-pop is also ACTIVE→STASHED but carries a Pop operation and must keep its
 * slide.
 */
private fun TransitionDescriptor<LoggedInFlowNode.NavTarget, BackStack.State>.isOutgoingRailSwitch(): Boolean {
    val attachOperation = operation as? AttachRoomOperation ?: return false
    if (!attachOperation.clearBackstack || !attachOperation.roomTarget.isPlainOpen) return false
    return fromState == BackStack.State.ACTIVE &&
        toState == BackStack.State.STASHED &&
        element is LoggedInFlowNode.NavTarget.Room
}

@Composable
fun rememberLoggedInFlowTransitionHandler(
    backstack: BackStack<LoggedInFlowNode.NavTarget>,
    isRoomWarm: ((RoomId) -> Boolean)? = null,
): ModifierTransitionHandler<LoggedInFlowNode.NavTarget, BackStack.State> {
    val slider = rememberBackstackSlider<LoggedInFlowNode.NavTarget>(
        transitionSpec = { spring(stiffness = Spring.StiffnessMediumLow) },
    )
    val fader = rememberBackstackFader<LoggedInFlowNode.NavTarget>(
        transitionSpec = { spring(stiffness = Spring.StiffnessMediumLow) },
    )
    return remember(backstack, isRoomWarm, slider, fader) {
        LoggedInFlowTransitionHandler(backstack, isRoomWarm, slider, fader)
    }
}
