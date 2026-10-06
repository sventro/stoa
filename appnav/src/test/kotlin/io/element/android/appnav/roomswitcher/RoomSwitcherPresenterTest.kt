/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.appnav.roomswitcher

import com.google.common.truth.Truth.assertThat
import io.element.android.features.home.api.RoomSummariesProvider
import io.element.android.features.home.api.model.LatestEvent
import io.element.android.features.home.api.model.RoomListRoomSummary
import io.element.android.features.home.api.model.RoomSummaryDisplayType
import io.element.android.libraries.designsystem.components.avatar.AvatarData
import io.element.android.libraries.designsystem.components.avatar.AvatarSize
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.tests.testutils.awaitLastSequentialItem
import io.element.android.tests.testutils.test
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Test

class RoomSwitcherPresenterTest {
    @Test
    fun `present - clusters two-member DMs sharing the current room's heroes`() = runTest {
        val deckard = "@deckard:home.arpa"
        val alice = "@alice:home.arpa"
        val topic1 = aRoomSummary(roomId = "!topic1:home.arpa", heroes = listOf(deckard), isDm = true, joinedMembersCount = 2)
        val topic2 = aRoomSummary(roomId = "!topic2:home.arpa", heroes = listOf(deckard), isDm = true, joinedMembersCount = 2)
        val otherBot = aRoomSummary(roomId = "!otherbot:home.arpa", heroes = listOf(alice), isDm = true, joinedMembersCount = 2)
        val bigRoom = aRoomSummary(roomId = "!big:home.arpa", heroes = listOf(deckard), isDm = false, joinedMembersCount = 10)
        val presenter = RoomSwitcherPresenter(
            roomSummariesProvider = fakeRoomSummariesProvider(topic1, topic2, otherBot, bigRoom),
            currentRoomIdFlow = MutableStateFlow(RoomId("!topic1:home.arpa")),
        )
        presenter.test {
            awaitLastSequentialItem().let { state ->
                assertThat(state.rooms.map { it.roomId.value })
                    .containsExactly("!topic1:home.arpa", "!topic2:home.arpa")
            }
        }
    }

    @Test
    fun `present - clusters all two-member DMs when heroes are empty`() = runTest {
        // Named rooms report no heroes from the SDK (heroes are only spec-guaranteed for unnamed
        // rooms), so the rail falls back to clustering every two-member DM.
        val topic1 = aRoomSummary(roomId = "!topic1:home.arpa", heroes = emptyList(), isDm = true, joinedMembersCount = 2)
        val topic2 = aRoomSummary(roomId = "!topic2:home.arpa", heroes = emptyList(), isDm = true, joinedMembersCount = 2)
        val topic3 = aRoomSummary(roomId = "!otherdm:home.arpa", heroes = emptyList(), isDm = true, joinedMembersCount = 2)
        val bigRoom = aRoomSummary(roomId = "!big:home.arpa", heroes = emptyList(), isDm = false, joinedMembersCount = 10)
        val threeMemberDm = aRoomSummary(roomId = "!trio:home.arpa", heroes = emptyList(), isDm = true, joinedMembersCount = 3)
        val presenter = RoomSwitcherPresenter(
            roomSummariesProvider = fakeRoomSummariesProvider(topic1, topic2, topic3, bigRoom, threeMemberDm),
            currentRoomIdFlow = MutableStateFlow(RoomId("!topic1:home.arpa")),
        )
        presenter.test {
            awaitLastSequentialItem().let { state ->
                assertThat(state.rooms.map { it.roomId.value })
                    .containsExactly("!topic1:home.arpa", "!topic2:home.arpa", "!otherdm:home.arpa")
            }
        }
    }

    @Test
    fun `present - rooms are ordered by latest activity, most recent first`() = runTest {
        val oldest = aRoomSummary(roomId = "!oldest:home.arpa", isDm = true, joinedMembersCount = 2, latestEventTimestamp = 100L)
        val newest = aRoomSummary(roomId = "!newest:home.arpa", isDm = true, joinedMembersCount = 2, latestEventTimestamp = 900L)
        val middle = aRoomSummary(roomId = "!middle:home.arpa", isDm = true, joinedMembersCount = 2, latestEventTimestamp = 500L)
        val noEvent = aRoomSummary(roomId = "!noevent:home.arpa", isDm = true, joinedMembersCount = 2, latestEventTimestamp = null)
        // The current room is the oldest; it must not be pinned to the top.
        val presenter = RoomSwitcherPresenter(
            roomSummariesProvider = fakeRoomSummariesProvider(oldest, newest, middle, noEvent),
            currentRoomIdFlow = MutableStateFlow(RoomId("!oldest:home.arpa")),
        )
        presenter.test {
            awaitLastSequentialItem().let { state ->
                assertThat(state.rooms.map { it.roomId.value })
                    .containsExactly("!newest:home.arpa", "!middle:home.arpa", "!oldest:home.arpa", "!noevent:home.arpa")
                    .inOrder()
            }
        }
    }

    @Test
    fun `present - favourited rooms sort first, then by recency`() = runTest {
        // Pinned (favourite-tagged) rooms cluster at the top of the rail, keeping their own
        // recency order; unpinned rooms follow below in recency order regardless of activity.
        val favOld = aRoomSummary(roomId = "!favOld:home.arpa", isDm = true, joinedMembersCount = 2, latestEventTimestamp = 100L, isFavorite = true)
        val favNew = aRoomSummary(roomId = "!favNew:home.arpa", isDm = true, joinedMembersCount = 2, latestEventTimestamp = 900L, isFavorite = true)
        val hotUnpinned = aRoomSummary(roomId = "!hot:home.arpa", isDm = true, joinedMembersCount = 2, latestEventTimestamp = 5000L, isFavorite = false)
        val plain = aRoomSummary(roomId = "!plain:home.arpa", isDm = true, joinedMembersCount = 2, latestEventTimestamp = 500L, isFavorite = false)
        val presenter = RoomSwitcherPresenter(
            roomSummariesProvider = fakeRoomSummariesProvider(hotUnpinned, favOld, plain, favNew),
            currentRoomIdFlow = MutableStateFlow(RoomId("!favOld:home.arpa")),
        )
        presenter.test {
            awaitLastSequentialItem().let { state ->
                assertThat(state.rooms.map { it.roomId.value })
                    .containsExactly("!favNew:home.arpa", "!favOld:home.arpa", "!hot:home.arpa", "!plain:home.arpa")
                    .inOrder()
            }
        }
    }

    @Test
    fun `present - empty cluster when the current room is not a two-member DM`() = runTest {
        val deckard = "@deckard:home.arpa"
        val bigRoom = aRoomSummary(roomId = "!big:home.arpa", heroes = listOf(deckard), isDm = false, joinedMembersCount = 10)
        val topic1 = aRoomSummary(roomId = "!topic1:home.arpa", heroes = listOf(deckard), isDm = true, joinedMembersCount = 2)
        val presenter = RoomSwitcherPresenter(
            roomSummariesProvider = fakeRoomSummariesProvider(bigRoom, topic1),
            currentRoomIdFlow = MutableStateFlow(RoomId("!big:home.arpa")),
        )
        presenter.test {
            awaitLastSequentialItem().let { state ->
                assertThat(state.rooms).isEmpty()
            }
        }
    }

    @Test
    fun `present - empty cluster when the current room is unknown`() = runTest {
        val presenter = RoomSwitcherPresenter(
            roomSummariesProvider = fakeRoomSummariesProvider(
                aRoomSummary(roomId = "!topic1:home.arpa", isDm = true, joinedMembersCount = 2),
            ),
            currentRoomIdFlow = MutableStateFlow(RoomId("!missing:home.arpa")),
        )
        presenter.test {
            awaitLastSequentialItem().let { state ->
                assertThat(state.rooms).isEmpty()
            }
        }
    }
}

private fun fakeRoomSummariesProvider(vararg rooms: RoomListRoomSummary) = object : RoomSummariesProvider {
    override val roomSummaries: Flow<ImmutableList<RoomListRoomSummary>> = MutableStateFlow(rooms.toList().toImmutableList())
}

private fun aRoomSummary(
    roomId: String,
    heroes: List<String> = emptyList(),
    isDm: Boolean = false,
    joinedMembersCount: Long = 1,
    latestEventTimestamp: Long? = null,
    isFavorite: Boolean = false,
) = RoomListRoomSummary(
    id = roomId,
    displayType = RoomSummaryDisplayType.ROOM,
    roomId = RoomId(roomId),
    name = roomId,
    canonicalAlias = null,
    numberOfUnreadMessages = 0,
    numberOfUnreadMentions = 0,
    numberOfUnreadNotifications = 0,
    isMarkedUnread = false,
    timestamp = null,
    latestEventTimestamp = latestEventTimestamp,
    latestEvent = LatestEvent.None,
    avatarData = AvatarData(id = roomId, name = roomId, size = AvatarSize.RoomListItem),
    userDefinedNotificationMode = null,
    hasRoomCall = false,
    activeCallIntent = null,
    isDirect = false,
    isDm = isDm,
    joinedMembersCount = joinedMembersCount,
    isFavorite = isFavorite,
    inviteSender = null,
    isTombstoned = false,
    heroes = heroes.map { AvatarData(id = it, name = it, size = AvatarSize.RoomListItem) }.toImmutableList(),
    isSpace = false,
    dmUserStatus = null,
)
