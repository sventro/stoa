/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.appnav.roomswitcher

import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import io.element.android.features.home.api.model.LatestEvent
import io.element.android.features.home.api.model.RoomListRoomSummary
import io.element.android.features.home.api.model.RoomSummaryDisplayType
import io.element.android.libraries.designsystem.components.avatar.AvatarData
import io.element.android.libraries.designsystem.components.avatar.AvatarSize
import io.element.android.libraries.matrix.api.core.RoomId
import kotlinx.collections.immutable.toImmutableList

class RoomSwitcherStatePreviewParam : PreviewParameterProvider<RoomSwitcherState> {
    override val values: Sequence<RoomSwitcherState>
        get() = sequenceOf(
            // The owner's topology: several two-member DMs with the same bot.
            aRoomSwitcherState(
                rooms = listOf(
                    aRailRoom(roomId = "!garden:home.arpa", name = "Garden", unread = 0),
                    aRailRoom(roomId = "!kitchen:home.arpa", name = "Kitchen", unread = 3, highlighted = true),
                    aRailRoom(roomId = "!garage:home.arpa", name = "Garage", unread = 1),
                ),
                currentRoomId = "!garden:home.arpa",
            ),
            // Single room in the cluster, no selection.
            aRoomSwitcherState(
                rooms = listOf(aRailRoom(roomId = "!garden:home.arpa", name = "Garden")),
                currentRoomId = "!kitchen:home.arpa",
            ),
            // Muted room shows a greyed dot, not a highlighted one.
            aRoomSwitcherState(
                rooms = listOf(aRailRoom(roomId = "!quiet:home.arpa", name = "Quiet", muted = true, unread = 2)),
                currentRoomId = "!quiet:home.arpa",
            ),
            // Favourited room shows the pin indicator, muted the bell-off indicator; both at once.
            aRoomSwitcherState(
                rooms = listOf(
                    aRailRoom(roomId = "!garden:home.arpa", name = "Garden", favorite = true),
                    aRailRoom(roomId = "!quiet:home.arpa", name = "Quiet", muted = true, favorite = true),
                ),
                currentRoomId = "!garden:home.arpa",
            ),
        )
}

internal fun aRoomSwitcherState(
    rooms: List<RoomListRoomSummary>,
    currentRoomId: String,
) = RoomSwitcherState(
    currentRoomId = RoomId(currentRoomId),
    rooms = rooms.toImmutableList(),
)

internal fun aRailRoom(
    roomId: String,
    name: String,
    unread: Long = 0,
    highlighted: Boolean = false,
    muted: Boolean = false,
    favorite: Boolean = false,
) = RoomListRoomSummary(
    id = roomId,
    displayType = RoomSummaryDisplayType.ROOM,
    roomId = RoomId(roomId),
    name = name,
    canonicalAlias = null,
    numberOfUnreadMessages = unread,
    numberOfUnreadMentions = if (highlighted) 1 else 0,
    numberOfUnreadNotifications = if (highlighted) unread else 0,
    isMarkedUnread = false,
    timestamp = null,
    latestEventTimestamp = null,
    latestEvent = LatestEvent.None,
    avatarData = AvatarData(id = roomId, name = name, size = AvatarSize.RoomListItem),
    userDefinedNotificationMode = if (muted) io.element.android.libraries.matrix.api.room.RoomNotificationMode.MUTE else null,
    hasRoomCall = false,
    activeCallIntent = null,
    isDirect = true,
    isDm = true,
    joinedMembersCount = 2,
    isFavorite = favorite,
    inviteSender = null,
    isTombstoned = false,
    heroes = listOf(AvatarData(id = "@deckard:home.arpa", name = "Deckard", size = AvatarSize.RoomListItem)).toImmutableList(),
    isSpace = false,
    dmUserStatus = null,
)