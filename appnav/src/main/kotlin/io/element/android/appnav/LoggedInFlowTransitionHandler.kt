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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.bumble.appyx.core.navigation.transition.ModifierTransitionHandler
import com.bumble.appyx.core.navigation.transition.TransitionDescriptor
import com.bumble.appyx.navmodel.backstack.BackStack
import com.bumble.appyx.navmodel.backstack.transitionhandler.rememberBackstackFader
import com.bumble.appyx.navmodel.backstack.transitionhandler.rememberBackstackSlider
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * A TransitionHandler that uses fade transition when Placeholder is being removed,
 * and slide transition for all other cases.
 *
 * While [suppressTransitions] is set, all transitions resolve to an empty modifier: the incoming
 * child renders at its final state instantly. Used by the room-switcher rail so switching rooms
 * updates the room in place instead of sliding the whole room screen.
 */
class LoggedInFlowTransitionHandler(
    private val backstack: BackStack<LoggedInFlowNode.NavTarget>,
    private val slider: ModifierTransitionHandler<LoggedInFlowNode.NavTarget, BackStack.State>,
    private val fader: ModifierTransitionHandler<LoggedInFlowNode.NavTarget, BackStack.State>,
) : ModifierTransitionHandler<LoggedInFlowNode.NavTarget, BackStack.State>() {
    /** When true, no transition modifier is applied: children swap instantly. */
    var suppressTransitions: Boolean = false

    override fun createModifier(
        modifier: Modifier,
        transition: Transition<BackStack.State>,
        descriptor: TransitionDescriptor<LoggedInFlowNode.NavTarget, BackStack.State>
    ): Modifier {
        if (suppressTransitions) return modifier
        val isPlaceholderBeingRemoved = backstack.elements.value.any { element ->
            element.key.navTarget == LoggedInFlowNode.NavTarget.Placeholder &&
                element.targetState != BackStack.State.ACTIVE
        }
        val handler = if (isPlaceholderBeingRemoved) fader else slider
        return handler.createModifier(modifier, transition, descriptor)
    }
}

@Composable
fun rememberLoggedInFlowTransitionHandler(
    backstack: BackStack<LoggedInFlowNode.NavTarget>,
): LoggedInFlowTransitionHandler {
    val slider = rememberBackstackSlider<LoggedInFlowNode.NavTarget>(
        transitionSpec = { spring(stiffness = Spring.StiffnessMediumLow) },
    )
    val fader = rememberBackstackFader<LoggedInFlowNode.NavTarget>(
        transitionSpec = { spring(stiffness = Spring.StiffnessMediumLow) },
    )
    val handler = remember(backstack, slider, fader) {
        LoggedInFlowTransitionHandler(backstack, slider, fader)
    }
    // Clear the suppression once the backstack settles: the outgoing room has left the screen and
    // the incoming one is active, so normal animations resume for subsequent navigation.
    androidx.compose.runtime.LaunchedEffect(handler, backstack) {
        backstack.elements
            .map { elements -> elements.any { it.targetState != BackStack.State.ACTIVE && it.targetState != BackStack.State.STASHED } }
            .distinctUntilChanged()
            .collect { hasTransitioningElements ->
                if (!hasTransitioningElements && handler.suppressTransitions) {
                    handler.suppressTransitions = false
                }
            }
    }
    return handler
}