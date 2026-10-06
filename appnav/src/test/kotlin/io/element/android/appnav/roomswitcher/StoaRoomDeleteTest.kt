/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.appnav.roomswitcher

import com.google.common.truth.Truth.assertThat
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.UserId
import io.element.android.libraries.matrix.api.room.RoomMembersState
import io.element.android.libraries.matrix.test.room.FakeBaseRoom
import io.element.android.libraries.matrix.test.room.FakeJoinedRoom
import io.element.android.libraries.matrix.test.room.aRoomMember
import io.element.android.libraries.matrix.test.room.powerlevels.FakeRoomPermissions
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * The hold-menu's Delete action. Matrix has no server-side room deletion, so "Delete" is the
 * owner-intent equivalent: kick every other joined member (the bot, in cluster rooms), then leave.
 * These tests assert the real kick and leave calls reach the room — nothing is mocked away.
 */
class StoaRoomDeleteTest {

    private val me = UserId("@me:home.arpa")
    private val bot = UserId("@bot:home.arpa")
    private val other = UserId("@other:home.arpa")

    @Test
    fun `canDeleteStoaRoom is true when the user can kick`() = runTest {
        val room = FakeJoinedRoom(
            baseRoom = FakeBaseRoom(roomPermissions = FakeRoomPermissions(canKick = true)),
        )
        assertThat(room.canDeleteStoaRoom()).isTrue()
    }

    @Test
    fun `canDeleteStoaRoom is false when the user cannot kick`() = runTest {
        val room = FakeJoinedRoom(
            baseRoom = FakeBaseRoom(roomPermissions = FakeRoomPermissions(canKick = false)),
        )
        assertThat(room.canDeleteStoaRoom()).isFalse()
    }

    @Test
    fun `deleteOrLeaveStoaRoom kicks every other joined member then leaves`() = runTest {
        val kicked = mutableListOf<UserId>()
        var left = false
        val baseRoom = FakeBaseRoom(
            roomId = RoomId("!room:home.arpa"),
            sessionId = me,
            roomPermissions = FakeRoomPermissions(canKick = true),
        )
        baseRoom.givenRoomMembersState(
            RoomMembersState.Ready(persistentListOf(aRoomMember(me), aRoomMember(bot), aRoomMember(other)))
        )
        baseRoom.givenLeaveRoomResult { left = true; Result.success(Unit) }
        val room = FakeJoinedRoom(
            baseRoom = baseRoom,
            kickUserResult = { userId, _ -> kicked.add(userId); Result.success(Unit) },
        )

        val result = room.deleteOrLeaveStoaRoom()

        assertThat(result.isSuccess).isTrue()
        assertThat(kicked).containsExactly(bot, other).inOrder()
        assertThat(left).isTrue()
    }

    @Test
    fun `deleteOrLeaveStoaRoom only leaves when the user cannot kick`() = runTest {
        val kicked = mutableListOf<UserId>()
        var left = false
        val baseRoom = FakeBaseRoom(
            roomId = RoomId("!room:home.arpa"),
            sessionId = me,
            roomPermissions = FakeRoomPermissions(canKick = false),
        )
        baseRoom.givenRoomMembersState(
            RoomMembersState.Ready(persistentListOf(aRoomMember(me), aRoomMember(bot)))
        )
        baseRoom.givenLeaveRoomResult { left = true; Result.success(Unit) }
        val room = FakeJoinedRoom(
            baseRoom = baseRoom,
            kickUserResult = { userId, _ -> kicked.add(userId); Result.success(Unit) },
        )

        val result = room.deleteOrLeaveStoaRoom()

        assertThat(result.isSuccess).isTrue()
        assertThat(kicked).isEmpty()
        assertThat(left).isTrue()
    }
}
