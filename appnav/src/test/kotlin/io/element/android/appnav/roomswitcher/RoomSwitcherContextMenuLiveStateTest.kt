/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.appnav.roomswitcher

import com.google.common.truth.Truth.assertThat
import io.element.android.libraries.matrix.test.notificationsettings.FakeNotificationSettingsService
import io.element.android.libraries.matrix.test.room.FakeBaseRoom
import io.element.android.libraries.matrix.test.room.FakeJoinedRoom
import io.element.android.libraries.matrix.test.room.aRoomInfo
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * Regression for the hold-menu stale-state bug: the menu was built from a snapshot of the room at
 * open time, so its labels froze and a second tap on Pin/Mute toggled off the *stale* value and
 * landed back on the same state. The toggle must read the live room summary (the same source the
 * rail re-sorts from), never the open-time snapshot.
 */
class RoomSwitcherContextMenuLiveStateTest {

    @Test
    fun `the pin action toggles from the live room's favourite flag, not the open-time snapshot`() = runTest {
        // The menu opened while the room was unpinned (snapshot isFavorite=false). The first tap
        // pinned it, so the live rail summary now reports isFavorite=true. The second tap must
        // UNPIN — setIsFavorite(false). Reading the stale snapshot would pin *again*
        // (setIsFavorite(true)) and the owner's repro — "click it again and it doesn't unpin" —
        // would persist.
        val staleSnapshot = RoomSwitcherContextMenuState(
            room = aRailRoom(roomId = "!garden:home.arpa", name = "Garden", favorite = false),
            canEdit = true,
            canDelete = true,
        )
        val liveRooms = listOf(
            aRailRoom(roomId = "!garden:home.arpa", name = "Garden", favorite = true),
        )

        val calls = mutableListOf<Boolean>()
        val room = FakeJoinedRoom(
            baseRoom = FakeBaseRoom(
                setIsFavoriteResult = { isFavorite -> calls.add(isFavorite); Result.success(Unit) },
            ),
        )

        val liveState = staleSnapshot.withLiveRoom(liveRooms)
        toggleStoaRoomFavorite(room = room, currentlyFavorite = liveState.isPinned)

        assertThat(calls).containsExactly(false)
    }

    @Test
    fun `the mute action toggles from the live room's mute state, not the open-time snapshot`() = runTest {
        // The menu opened while the room was unmuted (snapshot muted=false). The first tap muted
        // it, so the live rail summary now reports muted. The second tap must UNMUTE (restore
        // default). Reading the stale snapshot would mute *again*, leaving the room muted.
        val staleSnapshot = RoomSwitcherContextMenuState(
            room = aRailRoom(roomId = "!quiet:home.arpa", name = "Quiet", muted = false),
            canEdit = true,
            canDelete = true,
        )
        val liveRooms = listOf(
            aRailRoom(roomId = "!quiet:home.arpa", name = "Quiet", muted = true),
        )

        val service = FakeNotificationSettingsService()
        val room = FakeJoinedRoom(baseRoom = FakeBaseRoom(initialRoomInfo = aRoomInfo(isDm = true)))

        val liveState = staleSnapshot.withLiveRoom(liveRooms)
        toggleStoaRoomMute(room = room, currentlyMuted = liveState.isMuted, notificationSettingsService = service)

        val settings = service.getRoomNotificationSettings(room.roomId, isEncrypted = false, isOneToOne = true).getOrThrow()
        assertThat(settings.isDefault).isTrue()
    }
}
