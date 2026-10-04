/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.appnav

import com.bumble.appyx.core.navigation.NavElements
import com.bumble.appyx.core.navigation.NavKey
import com.bumble.appyx.core.navigation.Operation
import com.bumble.appyx.navmodel.backstack.BackStack
import com.bumble.appyx.navmodel.backstack.BackStackElement
import com.bumble.appyx.navmodel.backstack.BackStackElements
import com.bumble.appyx.navmodel.backstack.operation.Push
import com.google.common.truth.Truth.assertThat
import io.element.android.appnav.LoggedInFlowNode.NavTarget
import io.element.android.appnav.room.RoomNavigationTarget
import io.element.android.libraries.matrix.api.core.EventId
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.toRoomIdOrAlias
import org.junit.Test

/**
 * Rail-switch retention semantics (Alternative A): switching rooms via the rail must reactivate
 * the target's existing element when one is parked (keeping its NavKey, and therefore its child
 * node and saveable state) instead of recreating it, park the outgoing room below Home so back
 * always promotes Home, and drop any other room elements. A small companion operation releases
 * the parked pool once Home is on screen so back at Home exits instead of resurrecting a room.
 */
class RailSwitchRetentionTest {

    private val roomA = RoomId("!roomA:home.arpa")
    private val roomB = RoomId("!roomB:home.arpa")
    private val roomC = RoomId("!roomC:home.arpa")

    private fun target(roomId: RoomId, eventId: EventId? = null) = NavTarget.Room(
        roomIdOrAlias = roomId.toRoomIdOrAlias(),
        initialElement = if (eventId != null) RoomNavigationTarget.Root(eventId = eventId) else RoomNavigationTarget.Root(),
    )

    private val dummyOp: Operation<NavTarget, BackStack.State> = Push(target(roomA))

    private fun element(navTarget: NavTarget, from: BackStack.State, to: BackStack.State): BackStackElement<NavTarget> =
        BackStackElement(key = NavKey(navTarget), fromState = from, targetState = to, operation = dummyOp)

    private fun elements(vararg elements: BackStackElement<NavTarget>): BackStackElements<NavTarget> = elements.toList()

    @Test
    fun `reactivation must report fromState STASHED via an explicit element, not transitionTo`() {
        // Probe of the library behaviour the transition handler keys on. Appyx's transitionTo
        // PRESERVES the element's original fromState (the state it was created with), so an
        // element stashed after being active still reports fromState == ACTIVE when
        // transitioned. The handler's STASHED→ACTIVE instant-cut signal therefore requires the
        // reactivated element to be constructed explicitly with fromState = STASHED — which is
        // exactly what AttachRoomOperation.reactivatedElement does.
        val parked = element(target(roomA), from = BackStack.State.ACTIVE, to = BackStack.State.STASHED)
        val viaTransitionTo = parked.transitionTo(BackStack.State.ACTIVE, dummyOp)
        assertThat(viaTransitionTo.fromState).isEqualTo(BackStack.State.ACTIVE)
        assertThat(viaTransitionTo.targetState).isEqualTo(BackStack.State.ACTIVE)
        // The explicit construction the operation uses reports the stash it came from.
        val viaExplicit = BackStackElement(key = parked.key, fromState = BackStack.State.STASHED, targetState = BackStack.State.ACTIVE, operation = dummyOp)
        assertThat(viaExplicit.fromState).isEqualTo(BackStack.State.STASHED)
        assertThat(viaExplicit.targetState).isEqualTo(BackStack.State.ACTIVE)
        // Retention: both keep the same NavKey, so the child node and its saveable state survive.
        assertThat(viaExplicit.key).isEqualTo(parked.key)
    }

    @Test
    fun `rail switch reactivates a parked room keeping its key`() {
        val parkedB = element(target(roomB), from = BackStack.State.ACTIVE, to = BackStack.State.STASHED)
        val incoming = elements(
            parkedB,
            element(NavTarget.Home, BackStack.State.STASHED, BackStack.State.STASHED),
            element(target(roomA), BackStack.State.ACTIVE, BackStack.State.ACTIVE),
        )

        val result = AttachRoomOperation(target(roomB), clearBackstack = true).invoke(incoming)

        // Home stays the back target, the outgoing room is parked below it, and the target is ACTIVE.
        assertThat(result.map { it.key.navTarget::class.simpleName }).containsExactly("Room", "Home", "Room").inOrder()
        assertThat(result.last().key).isEqualTo(parkedB.key)
        assertThat(result.last().targetState).isEqualTo(BackStack.State.ACTIVE)
        assertThat(result.last().fromState).isEqualTo(BackStack.State.STASHED)
        // The outgoing room is parked (stashed), not destroyed.
        val outgoing = result.first { (it.key.navTarget as NavTarget.Room).roomIdOrAlias == roomA.toRoomIdOrAlias() }
        assertThat(outgoing.targetState).isEqualTo(BackStack.State.STASHED)
        // Home remains stashed between the pool and the active room.
        val home = result.first { it.key.navTarget is NavTarget.Home }
        assertThat(home.targetState).isEqualTo(BackStack.State.STASHED)
        assertThat(result.indexOf(home)).isEqualTo(result.size - 2)
    }

    @Test
    fun `rail switch to a fresh room parks the outgoing room below Home`() {
        val incoming = elements(
            element(NavTarget.Home, BackStack.State.STASHED, BackStack.State.STASHED),
            element(target(roomA), BackStack.State.ACTIVE, BackStack.State.ACTIVE),
        )

        val result = AttachRoomOperation(target(roomB), clearBackstack = true).invoke(incoming)

        assertThat(result.map { it.key.navTarget::class.simpleName }).containsExactly("Room", "Home", "Room").inOrder()
        assertThat(result.first().targetState).isEqualTo(BackStack.State.STASHED)
        assertThat(result.last().fromState).isEqualTo(BackStack.State.CREATED)
        assertThat(result.last().targetState).isEqualTo(BackStack.State.ACTIVE)
    }

    @Test
    fun `rail switch caps the parked pool at four rooms`() {
        val parked = (1..4).map { i ->
            element(target(RoomId("!parked$i:home.arpa")), BackStack.State.STASHED, BackStack.State.STASHED)
        }
        val incoming = elements(
            element(target(roomC), BackStack.State.STASHED, BackStack.State.STASHED),
            parked[0],
            parked[1],
            parked[2],
            parked[3],
            element(NavTarget.Home, BackStack.State.STASHED, BackStack.State.STASHED),
            element(target(roomA), BackStack.State.ACTIVE, BackStack.State.ACTIVE),
        )

        val result = AttachRoomOperation(target(roomB), clearBackstack = true).invoke(incoming)

        // 4 parked + Home + active target = 6 elements; the two oldest parked rooms are dropped.
        assertThat(result).hasSize(6)
        val stashedRooms = result.filter { it.key.navTarget is NavTarget.Room && it.targetState == BackStack.State.STASHED }
        assertThat(stashedRooms).hasSize(4)
        assertThat(result.map { it.key.navTarget::class.simpleName }.count { it == "Room" }).isEqualTo(5)
    }

    @Test
    fun `rail switch to the current room is a no-op`() {
        val active = element(target(roomA), BackStack.State.ACTIVE, BackStack.State.ACTIVE)
        val incoming = elements(
            element(NavTarget.Home, BackStack.State.STASHED, BackStack.State.STASHED),
            active,
        )

        val result = AttachRoomOperation(target(roomA), clearBackstack = true).invoke(incoming)

        assertThat(result).isEqualTo(incoming)
    }

    @Test
    fun `non-plain open keeps upstream replace behaviour`() {
        // A permalink (eventId != null) must not retain or park: upstream destroys everything
        // but Home and appends a fresh element.
        val incoming = elements(
            element(NavTarget.Home, BackStack.State.STASHED, BackStack.State.STASHED),
            element(target(roomA), BackStack.State.ACTIVE, BackStack.State.ACTIVE),
        )

        val result = AttachRoomOperation(target(roomB, eventId = EventId("\$event:home.arpa")), clearBackstack = true).invoke(incoming)

        assertThat(result.map { it.key.navTarget::class.simpleName }).containsExactly("Home", "Room").inOrder()
        assertThat(result.last().fromState).isEqualTo(BackStack.State.CREATED)
        assertThat(result.last().targetState).isEqualTo(BackStack.State.ACTIVE)
    }

    @Test
    fun `room list re-open reactivates a stashed room instead of recreating it`() {
        // Alternative A for the clearBackstack = false branch: a plain re-open of a room that is
        // already stashed in the chain reactivates it (keeping its key) instead of dropping it
        // and appending a new element.
        val stashedA = element(target(roomA), BackStack.State.STASHED, BackStack.State.STASHED)
        val incoming = elements(
            element(NavTarget.Home, BackStack.State.STASHED, BackStack.State.STASHED),
            stashedA,
            element(target(roomB), BackStack.State.ACTIVE, BackStack.State.ACTIVE),
        )

        val result = AttachRoomOperation(target(roomA), clearBackstack = false).invoke(incoming)

        assertThat(result.last().key).isEqualTo(stashedA.key)
        assertThat(result.last().targetState).isEqualTo(BackStack.State.ACTIVE)
        assertThat(result.last().fromState).isEqualTo(BackStack.State.STASHED)
        // The previously active room is stashed, not destroyed — the chain upstream keeps.
        assertThat(result.first { (it.key.navTarget as? NavTarget.Room)?.roomIdOrAlias == roomB.toRoomIdOrAlias() }
            .targetState).isEqualTo(BackStack.State.STASHED)
    }

    @Test
    fun `clear parked rooms drops stashed rooms below an active Home`() {
        val home = element(NavTarget.Home, BackStack.State.STASHED, BackStack.State.ACTIVE)
        val incoming = elements(
            element(target(roomA), BackStack.State.STASHED, BackStack.State.STASHED),
            home,
        )

        val result = ClearParkedRoomsOperation().invoke(incoming)

        assertThat(result.map { it.key.navTarget::class.simpleName }).containsExactly("Home")
    }

    @Test
    fun `clear parked rooms leaves a room-active stack untouched`() {
        val incoming = elements(
            element(target(roomA), BackStack.State.STASHED, BackStack.State.STASHED),
            element(NavTarget.Home, BackStack.State.STASHED, BackStack.State.STASHED),
            element(target(roomB), BackStack.State.ACTIVE, BackStack.State.ACTIVE),
        )

        val result = ClearParkedRoomsOperation().invoke(incoming)

        assertThat(result).isEqualTo(incoming)
    }
}