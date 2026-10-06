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
 * Backstack semantics for the long-press room edit: pushing the StoaRoomEdit leaf stashes the
 * current room (the tap-to-switch path is untouched — it still goes through attachRoom), and
 * popping it restores the prior room.
 */
class StoaRoomEditNavTest {

    private val roomA = RoomId("!roomA:home.arpa")

    private fun roomTarget(roomId: RoomId) = NavTarget.Room(
        roomIdOrAlias = roomId.toRoomIdOrAlias(),
        initialElement = RoomNavigationTarget.Root(),
    )

    private val dummyOp: Operation<NavTarget, BackStack.State> = Push(NavTarget.Home)

    private fun element(navTarget: NavTarget, from: BackStack.State, to: BackStack.State): BackStackElement<NavTarget> =
        BackStackElement(key = NavKey(navTarget), fromState = from, targetState = to, operation = dummyOp)

    private fun elements(vararg elements: BackStackElement<NavTarget>): BackStackElements<NavTarget> = elements.toList()

    @Test
    fun `long-press pushes the edit screen and stashes the current room`() {
        val incoming = elements(
            element(NavTarget.Home, BackStack.State.STASHED, BackStack.State.STASHED),
            element(roomTarget(roomA), BackStack.State.ACTIVE, BackStack.State.ACTIVE),
        )

        val result = Push<NavTarget>(NavTarget.StoaRoomEdit(roomId = roomA)).invoke(incoming)

        assertThat(result.map { it.key.navTarget::class.simpleName })
            .containsExactly("Home", "Room", "StoaRoomEdit")
            .inOrder()
        assertThat(result[1].targetState).isEqualTo(BackStack.State.STASHED)
        val edit = result.last().key.navTarget as NavTarget.StoaRoomEdit
        assertThat(edit.roomId).isEqualTo(roomA)
        assertThat(result.last().targetState).isEqualTo(BackStack.State.ACTIVE)
    }

    @Test
    fun `saving or backing out of the editor pops back to the prior room`() {
        val incoming = elements(
            element(NavTarget.Home, BackStack.State.STASHED, BackStack.State.STASHED),
            element(roomTarget(roomA), BackStack.State.STASHED, BackStack.State.STASHED),
            element(NavTarget.StoaRoomEdit(roomId = roomA), BackStack.State.ACTIVE, BackStack.State.ACTIVE),
        )

        val result = Pop<NavTarget>().invoke(incoming)

        assertThat(result.map { it.targetState })
            .containsExactly(BackStack.State.STASHED, BackStack.State.ACTIVE, BackStack.State.DESTROYED)
            .inOrder()
        val reactivatedRoom = result[1].key.navTarget as NavTarget.Room
        assertThat(reactivatedRoom.roomIdOrAlias).isEqualTo(roomA.toRoomIdOrAlias())
        assertThat(result[1].targetState).isEqualTo(BackStack.State.ACTIVE)
    }
}
