/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.appnav.roomswitcher

import com.google.common.truth.Truth.assertThat
import io.element.android.libraries.matrix.api.room.RoomNotificationMode
import io.element.android.libraries.matrix.test.notificationsettings.FakeNotificationSettingsService
import io.element.android.libraries.matrix.test.room.FakeBaseRoom
import io.element.android.libraries.matrix.test.room.FakeJoinedRoom
import io.element.android.libraries.matrix.test.room.aRoomInfo
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * The hold-menu's Pin and Mute actions. Pin toggles the Matrix favourite flag; Mute toggles the
 * room's notification mode between default and muted via the session's notification settings.
 */
class StoaRoomActionsTest {

    @Test
    fun `toggleStoaRoomFavorite sets the inverse of the current favourite state`() = runTest {
        val calls = mutableListOf<Boolean>()
        val baseRoom = FakeBaseRoom(
            setIsFavoriteResult = { isFavorite -> calls.add(isFavorite); Result.success(Unit) },
        )
        val room = FakeJoinedRoom(baseRoom = baseRoom)

        val result = toggleStoaRoomFavorite(room, currentlyFavorite = false)

        assertThat(result.isSuccess).isTrue()
        assertThat(calls).containsExactly(true)
    }

    @Test
    fun `toggleStoaRoomFavorite clears the favourite when already favourited`() = runTest {
        val calls = mutableListOf<Boolean>()
        val baseRoom = FakeBaseRoom(
            setIsFavoriteResult = { isFavorite -> calls.add(isFavorite); Result.success(Unit) },
        )
        val room = FakeJoinedRoom(baseRoom = baseRoom)

        val result = toggleStoaRoomFavorite(room, currentlyFavorite = true)

        assertThat(result.isSuccess).isTrue()
        assertThat(calls).containsExactly(false)
    }

    @Test
    fun `toggleStoaRoomMute mutes the room when not currently muted`() = runTest {
        val service = FakeNotificationSettingsService()
        val room = FakeJoinedRoom(baseRoom = FakeBaseRoom(initialRoomInfo = aRoomInfo(isDm = true)))

        val result = toggleStoaRoomMute(room, currentlyMuted = false, service)

        assertThat(result.isSuccess).isTrue()
        val settings = service.getRoomNotificationSettings(room.roomId, isEncrypted = false, isOneToOne = true).getOrThrow()
        assertThat(settings.isDefault).isFalse()
        assertThat(settings.mode).isEqualTo(RoomNotificationMode.MUTE)
    }

    @Test
    fun `toggleStoaRoomMute restores the default when currently muted`() = runTest {
        val service = FakeNotificationSettingsService()
        val room = FakeJoinedRoom(baseRoom = FakeBaseRoom(initialRoomInfo = aRoomInfo(isDm = true)))
        service.muteRoom(room.roomId)

        val result = toggleStoaRoomMute(room, currentlyMuted = true, service)

        assertThat(result.isSuccess).isTrue()
        val settings = service.getRoomNotificationSettings(room.roomId, isEncrypted = false, isOneToOne = true).getOrThrow()
        assertThat(settings.isDefault).isTrue()
    }
}
