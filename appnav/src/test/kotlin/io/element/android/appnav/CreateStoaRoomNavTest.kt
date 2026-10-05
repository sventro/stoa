/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.appnav

import com.bumble.appyx.core.navigation.NavKey
import com.bumble.appyx.core.navigation.Operation
import com.bumble.appyx.navmodel.backstack.BackStack
import com.bumble.appyx.navmodel.backstack.BackStackElement
import com.bumble.appyx.navmodel.backstack.BackStackElements
import com.bumble.appyx.navmodel.backstack.operation.Pop
import com.bumble.appyx.navmodel.backstack.operation.Push
import com.google.common.truth.Truth.assertThat
import io.element.android.appnav.LoggedInFlowNode.NavTarget
import io.element.android.appnav.room.RoomNavigationTarget
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.toRoomIdOrAlias
import org.junit.Test

/**
 * Backstack semantics for the Stoa new-room flow: pushing the CreateStoaRoom leaf from either
 * entry point, cancelling it, and the success rewrite (parked rooms + Home + the new room) that
 * Phase 3's onRoomCreated will trigger through AttachRoomOperation(clearBackstack = true).
 */
class CreateStoaRoomNavTest {

    private val roomA = RoomId("!roomA:home.arpa")
    private val roomB = RoomId("!roomB:home.arpa")

    private fun roomTarget(roomId: RoomId) = NavTarget.Room(
        roomIdOrAlias = roomId.toRoomIdOrAlias(),
        initialElement = RoomNavigationTarget.Root(),
    )

    private val dummyOp: Operation<NavTarget, BackStack.State> = Push(NavTarget.Home)

    private fun element(navTarget: NavTarget, from: BackStack.State, to: BackStack.State): BackStackElement<NavTarget> =
        BackStackElement(key = NavKey(navTarget), fromState = from, targetState = to, operation = dummyOp)

    private fun elements(vararg elements: BackStackElement<NavTarget>): BackStackElements<NavTarget> = elements.toList()

    @Test
    fun `pushing CreateStoaRoom from a room stashes the room and activates the flow`() {
        val incoming = elements(
            element(NavTarget.Home, BackStack.State.STASHED, BackStack.State.STASHED),
            element(roomTarget(roomA), BackStack.State.ACTIVE, BackStack.State.ACTIVE),
        )

        val result = Push<NavTarget>(NavTarget.CreateStoaRoom(sourceRoomId = roomA)).invoke(incoming)

        assertThat(result.map { it.key.navTarget::class.simpleName })
            .containsExactly("Home", "Room", "CreateStoaRoom")
            .inOrder()
        assertThat(result[1].targetState).isEqualTo(BackStack.State.STASHED)
        assertThat(result.last().targetState).isEqualTo(BackStack.State.ACTIVE)
    }

    @Test
    fun `pushing CreateStoaRoom from Home stashes Home and activates the flow`() {
        val incoming = elements(
            element(NavTarget.Home, BackStack.State.ACTIVE, BackStack.State.ACTIVE),
        )

        val result = Push<NavTarget>(NavTarget.CreateStoaRoom(sourceRoomId = null)).invoke(incoming)

        assertThat(result.map { it.key.navTarget::class.simpleName })
            .containsExactly("Home", "CreateStoaRoom")
            .inOrder()
        assertThat(result[0].targetState).isEqualTo(BackStack.State.STASHED)
        assertThat(result.last().targetState).isEqualTo(BackStack.State.ACTIVE)
    }

    @Test
    fun `cancelling the flow pops back to the prior room`() {
        val incoming = elements(
            element(NavTarget.Home, BackStack.State.STASHED, BackStack.State.STASHED),
            element(roomTarget(roomA), BackStack.State.STASHED, BackStack.State.STASHED),
            element(NavTarget.CreateStoaRoom(sourceRoomId = roomA), BackStack.State.ACTIVE, BackStack.State.ACTIVE),
        )

        val result = Pop<NavTarget>().invoke(incoming)

        assertThat(result.map { it.targetState })
            .containsExactly(BackStack.State.STASHED, BackStack.State.ACTIVE, BackStack.State.DESTROYED)
            .inOrder()
        val reactivatedRoom = result[1].key.navTarget as NavTarget.Room
        assertThat(reactivatedRoom.roomIdOrAlias).isEqualTo(roomA.toRoomIdOrAlias())
        assertThat(result[1].targetState).isEqualTo(BackStack.State.ACTIVE)
    }

    @Test
    fun `successful creation rewrites to parked room plus Home plus the new room`() {
        // The flow element is active; Phase 3's onRoomCreated attaches the new room with
        // clearBackstack = true. The CreateStoaRoom element is dropped entirely from the result.
        val incoming = elements(
            element(roomTarget(roomA), BackStack.State.STASHED, BackStack.State.STASHED),
            element(NavTarget.Home, BackStack.State.STASHED, BackStack.State.STASHED),
            element(NavTarget.CreateStoaRoom(sourceRoomId = roomA), BackStack.State.ACTIVE, BackStack.State.ACTIVE),
        )

        val result = AttachRoomOperation(roomTarget(roomB), clearBackstack = true).invoke(incoming)

        assertThat(result.map { it.key.navTarget::class.simpleName })
            .containsExactly("Room", "Home", "Room")
            .inOrder()
        assertThat(result.none { it.key.navTarget is NavTarget.CreateStoaRoom }).isTrue()
        assertThat(result[1].key.navTarget).isEqualTo(NavTarget.Home)
        assertThat(result[1].targetState).isEqualTo(BackStack.State.STASHED)
        assertThat(result.last().targetState).isEqualTo(BackStack.State.ACTIVE)
    }

    @Test
    fun `back from the new room promotes Home`() {
        val incoming = elements(
            element(roomTarget(roomA), BackStack.State.STASHED, BackStack.State.STASHED),
            element(NavTarget.Home, BackStack.State.STASHED, BackStack.State.STASHED),
            element(roomTarget(roomB), BackStack.State.ACTIVE, BackStack.State.ACTIVE),
        )

        val result = Pop<NavTarget>().invoke(incoming)

        assertThat(result.map { it.targetState })
            .containsExactly(BackStack.State.STASHED, BackStack.State.ACTIVE, BackStack.State.DESTROYED)
            .inOrder()
        assertThat(result[1].key.navTarget).isEqualTo(NavTarget.Home)
        assertThat(result[1].targetState).isEqualTo(BackStack.State.ACTIVE)
    }
}
