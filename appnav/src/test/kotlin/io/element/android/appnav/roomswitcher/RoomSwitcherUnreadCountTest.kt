/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.appnav.roomswitcher

import com.google.common.truth.Truth.assertThat
import io.element.android.features.home.api.model.LatestEvent
import io.element.android.features.home.api.model.RoomListRoomSummary
import io.element.android.features.home.api.model.RoomSummaryDisplayType
import io.element.android.libraries.designsystem.components.avatar.AvatarData
import io.element.android.libraries.designsystem.components.avatar.AvatarSize
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.room.RoomNotificationMode
import kotlinx.collections.immutable.persistentListOf
import org.junit.Test

class RoomSwitcherUnreadCountTest {
    @Test
    fun `unmuted room with unread notifications shows a dot`() {
        val room = aRailRoomSummary(
            numberOfUnreadNotifications = 3,
            numberOfUnreadMessages = 5,
        )
        assertThat(railUnreadCount(room)).isEqualTo(0)
    }

    @Test
    fun `room with only unread messages still shows a dot`() {
        val room = aRailRoomSummary(
            numberOfUnreadNotifications = 0,
            numberOfUnreadMessages = 5,
        )
        assertThat(railUnreadCount(room)).isEqualTo(0)
    }

    @Test
    fun `room with no unread activity shows nothing`() {
        val room = aRailRoomSummary()
        assertThat(railUnreadCount(room)).isNull()
    }

    @Test
    fun `muted room with unread messages shows a dot`() {
        val room = aRailRoomSummary(
            userDefinedNotificationMode = RoomNotificationMode.MUTE,
            numberOfUnreadMessages = 5,
        )
        assertThat(railUnreadCount(room)).isEqualTo(0)
    }

    @Test
    fun `muted room with no unread messages shows nothing`() {
        val room = aRailRoomSummary(
            userDefinedNotificationMode = RoomNotificationMode.MUTE,
        )
        assertThat(railUnreadCount(room)).isNull()
    }

    @Test
    fun `marked-unread room shows a dot`() {
        val room = aRailRoomSummary(isMarkedUnread = true)
        assertThat(railUnreadCount(room)).isEqualTo(0)
    }
}

private fun aRailRoomSummary(
    numberOfUnreadNotifications: Long = 0,
    numberOfUnreadMessages: Long = 0,
    isMarkedUnread: Boolean = false,
    userDefinedNotificationMode: RoomNotificationMode? = null,
) = RoomListRoomSummary(
    id = "!room:home.arpa",
    displayType = RoomSummaryDisplayType.ROOM,
    roomId = RoomId("!room:home.arpa"),
    name = "Room",
    canonicalAlias = null,
    numberOfUnreadMessages = numberOfUnreadMessages,
    numberOfUnreadMentions = 0,
    numberOfUnreadNotifications = numberOfUnreadNotifications,
    isMarkedUnread = isMarkedUnread,
    timestamp = null,
    latestEventTimestamp = null,
    latestEvent = LatestEvent.None,
    avatarData = AvatarData(id = "!room:home.arpa", name = "Room", size = AvatarSize.RoomListItem),
    userDefinedNotificationMode = userDefinedNotificationMode,
    hasRoomCall = false,
    activeCallIntent = null,
    isDirect = true,
    isDm = true,
    joinedMembersCount = 2,
    isFavorite = false,
    inviteSender = null,
    isTombstoned = false,
    heroes = persistentListOf(),
    isSpace = false,
    dmUserStatus = null,
)