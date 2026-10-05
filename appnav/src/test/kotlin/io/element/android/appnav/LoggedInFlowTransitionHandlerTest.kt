/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.appnav

import androidx.compose.animation.core.Transition
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.bumble.appyx.core.navigation.Operation
import com.bumble.appyx.core.navigation.transition.TransitionBounds
import com.bumble.appyx.core.navigation.transition.TransitionDescriptor
import com.bumble.appyx.core.navigation.transition.TransitionParams
import com.bumble.appyx.navmodel.backstack.BackStack
import com.bumble.appyx.navmodel.backstack.operation.Pop
import com.bumble.appyx.navmodel.backstack.operation.Push
import com.bumble.appyx.navmodel.backstack.transitionhandler.BackStackFader
import com.bumble.appyx.navmodel.backstack.transitionhandler.BackStackSlider
import com.google.common.truth.Truth.assertThat
import io.element.android.appnav.LoggedInFlowNode.NavTarget
import io.element.android.appnav.room.RoomNavigationTarget
import io.element.android.libraries.matrix.api.core.EventId
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.toRoomIdOrAlias
import io.mockk.mockk
import org.junit.Test

/**
 * Descriptor-matrix receipts for [LoggedInFlowTransitionHandler.createModifier]: the cut branches
 * return the input modifier unchanged (instant exit), the slider path returns a new instance.
 * Every row of the warm-switch gate matrix is asserted, plus regression guards on the two existing
 * incoming cuts.
 */
class LoggedInFlowTransitionHandlerTest {
    private val roomA = RoomId("!roomA:home.arpa")
    private val roomB = RoomId("!roomB:home.arpa")

    private fun target(roomId: RoomId, eventId: EventId? = null) = NavTarget.Room(
        roomIdOrAlias = roomId.toRoomIdOrAlias(),
        initialElement = if (eventId != null) RoomNavigationTarget.Root(eventId = eventId) else RoomNavigationTarget.Root(),
    )

    private fun handler(isRoomWarm: ((RoomId) -> Boolean)? = null) = LoggedInFlowTransitionHandler(
        backstack = BackStack(NavTarget.Placeholder, savedStateMap = null),
        isRoomWarm = isRoomWarm,
        slider = BackStackSlider(),
        fader = BackStackFader(),
    )

    private val transition: Transition<BackStack.State> = mockk(relaxed = true)

    private fun descriptor(
        operation: Operation<NavTarget, BackStack.State>,
        element: NavTarget,
        from: BackStack.State,
        to: BackStack.State,
    ) = TransitionDescriptor(
        params = TransitionParams(TransitionBounds(width = 0.dp, height = 0.dp)),
        operation = operation,
        element = element,
        fromState = from,
        toState = to,
    )

    private fun modifierFor(
        handler: LoggedInFlowTransitionHandler,
        operation: Operation<NavTarget, BackStack.State>,
        element: NavTarget,
        from: BackStack.State,
        to: BackStack.State,
    ): Modifier {
        val input = Modifier
        return handler.createModifier(input, transition, descriptor(operation, element, from, to))
    }

    @Test
    fun `rail switch outgoing room is hidden at the cut`() {
        // The outgoing ACTIVE room parked below Home by the rail-switch operation. Its finish
        // pipeline (flip -> onTransitionFinished -> element rewrite -> off-screen -> leaves
        // composition) stalls behind the switch's own composition burst for ~250-400ms, and through
        // that window its static presence bleeds through the incoming composer strip's transparent
        // gaps (the "settle" flash). The cut must therefore return a modifier that hides the element
        // (alpha 0) immediately while the normal lifecycle retires it — the returned modifier differs
        // from the input, unlike the incoming cuts which still return the input unchanged.
        val operation = AttachRoomOperation(target(roomB), clearBackstack = true)
        val input = Modifier
        val result = handler().createModifier(
            input,
            transition,
            descriptor(operation, element = target(roomA), from = BackStack.State.ACTIVE, to = BackStack.State.STASHED),
        )
        assertThat(result).isNotSameInstanceAs(input)
    }

    @Test
    fun `incoming rail switch still cuts`() {
        val result = modifierFor(
            handler(),
            operation = AttachRoomOperation(target(roomA), clearBackstack = true),
            element = target(roomA),
            from = BackStack.State.STASHED,
            to = BackStack.State.ACTIVE,
        )
        assertThat(result).isSameInstanceAs(Modifier)
    }

    @Test
    fun `warm created room still cuts`() {
        val result = modifierFor(
            handler(isRoomWarm = { it == roomA }),
            operation = AttachRoomOperation(target(roomA), clearBackstack = true),
            element = target(roomA),
            from = BackStack.State.CREATED,
            to = BackStack.State.ACTIVE,
        )
        assertThat(result).isSameInstanceAs(Modifier)
    }

    @Test
    fun `cold created room still slides`() {
        val result = modifierFor(
            handler(isRoomWarm = { false }),
            operation = AttachRoomOperation(target(roomA), clearBackstack = true),
            element = target(roomA),
            from = BackStack.State.CREATED,
            to = BackStack.State.ACTIVE,
        )
        assertThat(result).isNotSameInstanceAs(Modifier)
    }

    @Test
    fun `back pop outgoing room still slides`() {
        // Pop destroys the active room (ACTIVE->DESTROYED); it must keep upstream's slide.
        val result = modifierFor(
            handler(),
            operation = Pop(),
            element = target(roomA),
            from = BackStack.State.ACTIVE,
            to = BackStack.State.DESTROYED,
        )
        assertThat(result).isNotSameInstanceAs(Modifier)
    }

    @Test
    fun `push outgoing room still slides`() {
        // Push stashes the active room under the new one; it must keep upstream's slide.
        val result = modifierFor(
            handler(),
            operation = Push(target(roomB)),
            element = target(roomA),
            from = BackStack.State.ACTIVE,
            to = BackStack.State.STASHED,
        )
        assertThat(result).isNotSameInstanceAs(Modifier)
    }

    @Test
    fun `open room from room without clearing backstack still slides`() {
        // clearBackstack = false re-opens within the chain; the outgoing room keeps its slide.
        val result = modifierFor(
            handler(),
            operation = AttachRoomOperation(target(roomB), clearBackstack = false),
            element = target(roomA),
            from = BackStack.State.ACTIVE,
            to = BackStack.State.STASHED,
        )
        assertThat(result).isNotSameInstanceAs(Modifier)
    }

    @Test
    fun `permalink open still slides`() {
        // clearBackstack = true but a non-plain target (eventId != null) must keep its slide.
        val result = modifierFor(
            handler(),
            operation = AttachRoomOperation(target(roomB, eventId = EventId("\$event:home.arpa")), clearBackstack = true),
            element = target(roomA),
            from = BackStack.State.ACTIVE,
            to = BackStack.State.STASHED,
        )
        assertThat(result).isNotSameInstanceAs(Modifier)
    }
}
