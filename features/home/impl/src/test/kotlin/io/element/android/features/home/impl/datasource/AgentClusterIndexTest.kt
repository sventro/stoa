/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl.datasource

import com.google.common.truth.Truth.assertThat
import io.element.android.features.home.api.AgentClusterRefreshSignal
import io.element.android.features.home.api.RoomSummariesProvider
import io.element.android.features.home.api.model.RoomListRoomSummary
import io.element.android.features.home.api.model.RoomSummaryDisplayType
import io.element.android.features.home.impl.model.aRoomListRoomSummary
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.UserId
import io.element.android.libraries.matrix.test.FakeMatrixClient
import io.element.android.libraries.matrix.test.room.FakeBaseRoom
import io.element.android.libraries.matrix.test.room.aRoomMember
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AgentClusterIndexTest {
    private val deckard = UserId("@deckard:home.arpa")

    private fun aTwoMemberDm(id: String): RoomListRoomSummary = aRoomListRoomSummary(
        id = id,
        name = id,
        isDm = true,
        joinedMembersCount = 2,
        displayType = RoomSummaryDisplayType.ROOM,
    )

    private class FakeRoomSummariesProvider : RoomSummariesProvider {
        override val roomSummaries = MutableStateFlow<ImmutableList<RoomListRoomSummary>>(persistentListOf())
    }

    // The index's init{} launches a never-completing collect loop in the injected scope. For a
    // deterministic unit test we inject backgroundScope (so runTest auto-cancels that loop at teardown,
    // avoiding UncompletedCoroutinesError) and drive refresh()/maybeRefresh() directly — the two
    // internal suspend functions — rather than relying on the background scheduler to run the loop.
    private fun TestScope.indexFor(
        client: FakeMatrixClient,
        provider: FakeRoomSummariesProvider = FakeRoomSummariesProvider(),
        refreshSignal: AgentClusterRefreshSignal = DefaultAgentClusterRefreshSignal(),
    ) = AgentClusterIndex(
        matrixClient = client,
        roomSummariesProvider = provider,
        refreshSignal = refreshSignal,
        sessionCoroutineScope = backgroundScope,
    )

    @Test
    fun `null m direct produces an empty cluster list`() = runTest {
        var fetchCount = 0
        val client = FakeMatrixClient().apply { getAccountDataLambda = { fetchCount++; Result.success(null) } }
        val index = indexFor(client)
        index.refresh()
        assertThat(fetchCount).isEqualTo(1)
        assertThat(index.clusters.value).isEmpty()
    }

    @Test
    fun `a single room key produces no cluster`() = runTest {
        var fetchCount = 0
        val client = FakeMatrixClient().apply {
            getAccountDataLambda = { fetchCount++; Result.success("""{"@deckard:home.arpa":["!only:home.arpa"]}""") }
        }
        val index = indexFor(client)
        index.refresh()
        assertThat(fetchCount).isEqualTo(1)
        assertThat(index.clusters.value).isEmpty()
    }

    @Test
    fun `a multi room key produces one cluster with resolved identity`() = runTest {
        val dmRoom = RoomId("!dm:home.arpa")
        val topicRoom = RoomId("!topic:home.arpa")
        val mDirect = """{"@deckard:home.arpa":["!dm:home.arpa","!topic:home.arpa"]}"""
        val member = aRoomMember(userId = deckard, displayName = "Deckard", avatarUrl = "mxc://deckard")
        val client = FakeMatrixClient().apply {
            getAccountDataLambda = { Result.success(mDirect) }
            givenGetRoomResult(dmRoom, FakeBaseRoom(roomId = dmRoom, getDirectRoomMemberResult = { member }))
            givenGetRoomResult(topicRoom, FakeBaseRoom(roomId = topicRoom))
        }
        val index = indexFor(client)
        index.refresh()
        val clusters = index.clusters.value
        assertThat(clusters).hasSize(1)
        assertThat(clusters.single().userId).isEqualTo(deckard)
        assertThat(clusters.single().memberRoomIds).containsExactly(dmRoom, topicRoom)
        assertThat(clusters.single().identity?.displayName).isEqualTo("Deckard")
    }

    @Test
    fun `identity is null when the direct member is not resolvable`() = runTest {
        val dmRoom = RoomId("!dm:home.arpa")
        val topicRoom = RoomId("!topic:home.arpa")
        val mDirect = """{"@deckard:home.arpa":["!dm:home.arpa","!topic:home.arpa"]}"""
        val client = FakeMatrixClient().apply {
            getAccountDataLambda = { Result.success(mDirect) }
            givenGetRoomResult(dmRoom, FakeBaseRoom(roomId = dmRoom, getDirectRoomMemberResult = { null }))
            givenGetRoomResult(topicRoom, FakeBaseRoom(roomId = topicRoom, getDirectRoomMemberResult = { null }))
        }
        val index = indexFor(client)
        index.refresh()
        assertThat(index.clusters.value.single().identity).isNull()
    }

    @Test
    fun `a visible 2 member DM not covered by the snapshot triggers a re fetch`() = runTest {
        val mDirect = """{"@deckard:home.arpa":["!dm:home.arpa","!topic:home.arpa"]}"""
        var fetchCount = 0
        val client = FakeMatrixClient().apply {
            getAccountDataLambda = { fetchCount++; Result.success(mDirect) }
        }
        val index = indexFor(client)
        index.refresh()
        assertThat(fetchCount).isEqualTo(1)
        // A genuinely new 2-member DM appears in the visible list, uncovered by the snapshot.
        index.maybeRefresh(
            listOf(
                aTwoMemberDm("!dm:home.arpa"),
                aTwoMemberDm("!topic:home.arpa"),
                aTwoMemberDm("!topic2:home.arpa"),
            )
        )
        assertThat(fetchCount).isEqualTo(2)
    }

    @Test
    fun `a visible 2 member DM already covered does not trigger a re fetch`() = runTest {
        val mDirect = """{"@deckard:home.arpa":["!dm:home.arpa","!topic:home.arpa"]}"""
        var fetchCount = 0
        val client = FakeMatrixClient().apply {
            getAccountDataLambda = { fetchCount++; Result.success(mDirect) }
        }
        val index = indexFor(client)
        index.refresh()
        assertThat(fetchCount).isEqualTo(1)
        index.maybeRefresh(
            listOf(
                aTwoMemberDm("!dm:home.arpa"),
                aTwoMemberDm("!topic:home.arpa"),
            )
        )
        assertThat(fetchCount).isEqualTo(1)
    }

    @Test
    fun `a refresh signal re reads m direct and picks up a newly written room without restart`() = runTest {
        val refreshSignal = DefaultAgentClusterRefreshSignal()
        val dmRoom = RoomId("!dm:home.arpa")
        val topicRoom = RoomId("!topic:home.arpa")
        val newRoom = RoomId("!new:home.arpa")
        var mDirect = """{"@deckard:home.arpa":["!dm:home.arpa","!topic:home.arpa"]}"""
        val client = FakeMatrixClient().apply {
            getAccountDataLambda = { Result.success(mDirect) }
        }
        // An unconfined dispatcher runs the init{} collectors eagerly and resumes them synchronously
        // on requestRefresh(), so the never-completing collect loop can be exercised deterministically
        // (the injected backgroundScope is deliberately never driven by the foreground scheduler).
        val index = AgentClusterIndex(
            matrixClient = client,
            roomSummariesProvider = FakeRoomSummariesProvider(),
            refreshSignal = refreshSignal,
            sessionCoroutineScope = CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
        )
        // The init{} refresh() has already run eagerly on the unconfined dispatcher.
        assertThat(index.clusters.value.single().memberRoomIds).containsExactly(dmRoom, topicRoom)

        // The Stoa flow writes a new room into m.direct for the agent, then signals the index to
        // re-read. No app restart — the session-scope signal is the re-keyed trigger.
        mDirect = """{"@deckard:home.arpa":["!dm:home.arpa","!topic:home.arpa","!new:home.arpa"]}"""
        refreshSignal.requestRefresh()

        assertThat(index.clusters.value.single().memberRoomIds).containsExactly(dmRoom, topicRoom, newRoom)
    }
}
