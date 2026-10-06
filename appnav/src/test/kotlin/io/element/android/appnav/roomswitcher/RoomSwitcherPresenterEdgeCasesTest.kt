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
import io.element.android.tests.testutils.consumeItemsUntilTimeout
import io.element.android.tests.testutils.test
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * Edge cases for the rail's cluster predicate and its transient-state holding, beyond the
 * happy paths already covered by [RoomSwitcherPresenterTest].
 */
class RoomSwitcherPresenterEdgeCasesTest {
    @Test
    fun `heroes-match is symmetric - a room whose extra hero differs is excluded`() = runTest {
        val deckard = "@deckard:home.arpa"
        val alice = "@alice:home.arpa"
        val exact = anEdgeRoomSummary(roomId = "!exact:home.arpa", heroes = listOf(deckard))
        val superset = anEdgeRoomSummary(roomId = "!superset:home.arpa", heroes = listOf(deckard, alice))
        val subset = anEdgeRoomSummary(roomId = "!subset:home.arpa", heroes = emptyList())
        val presenter = RoomSwitcherPresenter(
            roomSummariesProvider = anEdgeProvider(exact, superset, subset),
            currentRoomIdFlow = MutableStateFlow(RoomId("!exact:home.arpa")),
        )
        presenter.test {
            awaitLastSequentialItem().let { state ->
                // A non-empty anchor requires an exact hero-set match; empty heroes must not
                // sneak in via the "empty anchor" fallback branch.
                assertThat(state.rooms.map { it.roomId.value })
                    .containsExactly("!exact:home.arpa")
            }
        }
    }

    @Test
    fun `a single-joined-member room is not clustered - the rail waits for the invitee`() = runTest {
        // A freshly-created Stoa room has exactly one joined member (the creator) until the
        // invitee accepts; the rail must show no cluster yet — the room "only clusters at 2
        // joined members". A room with two is present to prove the emptiness is the one-member
        // exclusion, not an empty summary flow.
        val justCreated = anEdgeRoomSummary(roomId = "!new:home.arpa", isDm = true, joinedMembersCount = 1)
        val withInvitee = anEdgeRoomSummary(roomId = "!paired:home.arpa", isDm = true, joinedMembersCount = 2)
        val presenter = RoomSwitcherPresenter(
            roomSummariesProvider = anEdgeProvider(justCreated, withInvitee),
            currentRoomIdFlow = MutableStateFlow(RoomId("!new:home.arpa")),
        )
        presenter.test {
            awaitLastSequentialItem().let { state ->
                assertThat(state.rooms).isEmpty()
                assertThat(state.currentRoomId?.value).isEqualTo("!new:home.arpa")
            }
        }
    }

    @Test
    fun `the current room is included in its own cluster`() = runTest {
        val presenter = RoomSwitcherPresenter(
            roomSummariesProvider = anEdgeProvider(
                anEdgeRoomSummary(roomId = "!a:home.arpa", heroes = emptyList()),
                anEdgeRoomSummary(roomId = "!b:home.arpa", heroes = emptyList()),
            ),
            currentRoomIdFlow = MutableStateFlow(RoomId("!a:home.arpa")),
        )
        presenter.test {
            awaitLastSequentialItem().let { state ->
                assertThat(state.rooms.map { it.roomId.value }).contains("!a:home.arpa")
                assertThat(state.currentRoomId?.value).isEqualTo("!a:home.arpa")
            }
        }
    }

    @Test
    fun `the current room is reported even when it cannot be clustered`() = runTest {
        // Not a two-member DM -> no cluster, but currentRoomId must still be non-null so the
        // timeline inset / selection logic has a value to work with.
        val presenter = RoomSwitcherPresenter(
            roomSummariesProvider = anEdgeProvider(
                anEdgeRoomSummary(roomId = "!big:home.arpa", isDm = false, joinedMembersCount = 12),
                anEdgeRoomSummary(roomId = "!dm:home.arpa", isDm = true, joinedMembersCount = 2),
            ),
            currentRoomIdFlow = MutableStateFlow(RoomId("!big:home.arpa")),
        )
        presenter.test {
            awaitLastSequentialItem().let { state ->
                assertThat(state.rooms).isEmpty()
                assertThat(state.currentRoomId?.value).isEqualTo("!big:home.arpa")
            }
        }
    }

    @Test
    fun `an empty summaries flow produces an empty cluster`() = runTest {
        val presenter = RoomSwitcherPresenter(
            roomSummariesProvider = anEdgeProvider(),
            currentRoomIdFlow = MutableStateFlow(RoomId("!a:home.arpa")),
        )
        presenter.test {
            awaitLastSequentialItem().let { state ->
                assertThat(state.rooms).isEmpty()
            }
        }
    }

    @Test
    fun `the cluster is empty when there is no current room`() = runTest {
        val presenter = RoomSwitcherPresenter(
            roomSummariesProvider = anEdgeProvider(
                anEdgeRoomSummary(roomId = "!a:home.arpa", heroes = emptyList()),
            ),
            currentRoomIdFlow = MutableStateFlow(null),
        )
        presenter.test {
            awaitLastSequentialItem().let { state ->
                assertThat(state.rooms).isEmpty()
                assertThat(state.currentRoomId).isNull()
            }
        }
    }

    @Test
    fun `a cluster reorders when a member's latest event advances`() = runTest {
        val first = anEdgeRoomSummary(roomId = "!first:home.arpa", heroes = emptyList(), latestEventTimestamp = 900L)
        val second = anEdgeRoomSummary(roomId = "!second:home.arpa", heroes = emptyList(), latestEventTimestamp = 100L)
        val summaries = MutableStateFlow(listOf(first, second).toImmutableList())
        val presenter = RoomSwitcherPresenter(
            roomSummariesProvider = anEdgeProviderOf(summaries),
            currentRoomIdFlow = MutableStateFlow(RoomId("!first:home.arpa")),
        )
        presenter.test {
            assertThat(awaitLastSequentialItem().rooms.map { it.roomId.value })
                .containsExactly("!first:home.arpa", "!second:home.arpa").inOrder()

            // A newer event lands in the second room: it must move to the front mid-emission.
            summaries.value = listOf(
                second.copy(latestEventTimestamp = 1000L),
                first,
            ).toImmutableList()

            assertThat(awaitLastSequentialItem().rooms.map { it.roomId.value })
                .containsExactly("!second:home.arpa", "!first:home.arpa").inOrder()
        }
    }

    @Test
    fun `the last good cluster survives a transiently empty summary list`() = runTest {
        // Regression guard for the rail flash: the old room deactivates before the new one is
        // active, so the summary flow can briefly report nothing for the current room. The rail
        // must not unmount during that window.
        val garden = anEdgeRoomSummary(roomId = "!garden:home.arpa", heroes = emptyList())
        val kitchen = anEdgeRoomSummary(roomId = "!kitchen:home.arpa", heroes = emptyList())
        val summaries = MutableStateFlow(listOf(garden, kitchen).toImmutableList())
        val currentRoomId = MutableStateFlow<RoomId?>(RoomId("!garden:home.arpa"))
        val presenter = RoomSwitcherPresenter(
            roomSummariesProvider = anEdgeProviderOf(summaries),
            currentRoomIdFlow = currentRoomId,
        )
        presenter.test {
            assertThat(awaitLastSequentialItem().rooms.map { it.roomId.value })
                .containsExactly("!garden:home.arpa", "!kitchen:home.arpa")

            // Mid-switch: nothing is current yet. The scan collapses to the previous state, so
            // no new value is emitted at all — the strongest proof that the rail kept its
            // cluster rather than unmounting.
            currentRoomId.value = null
            assertThat(consumeItemsUntilTimeout()).isEmpty()

            // Settled on the other room: the cluster updates.
            currentRoomId.value = RoomId("!kitchen:home.arpa")
            assertThat(awaitLastSequentialItem().currentRoomId?.value).isEqualTo("!kitchen:home.arpa")
        }
    }
}

private fun anEdgeProvider(vararg rooms: RoomListRoomSummary) = anEdgeProviderOf(MutableStateFlow(rooms.toList().toImmutableList()))

private fun anEdgeProviderOf(flow: MutableStateFlow<ImmutableList<RoomListRoomSummary>>) = object : RoomSummariesProvider {
    override val roomSummaries: Flow<ImmutableList<RoomListRoomSummary>> = flow
}

private fun anEdgeRoomSummary(
    roomId: String,
    heroes: List<String> = emptyList(),
    isDm: Boolean = true,
    joinedMembersCount: Long = 2,
    latestEventTimestamp: Long? = null,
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
    isDirect = isDm,
    isDm = isDm,
    joinedMembersCount = joinedMembersCount,
    isFavorite = false,
    inviteSender = null,
    isTombstoned = false,
    heroes = heroes.map { AvatarData(id = it, name = it, size = AvatarSize.RoomListItem) }.toImmutableList(),
    isSpace = false,
    dmUserStatus = null,
)
