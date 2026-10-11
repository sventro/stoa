/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl.datasource

import com.google.common.truth.Truth.assertThat
import io.element.android.features.home.api.model.RoomListRoomSummary
import io.element.android.features.home.api.RoomSummariesProvider
import io.element.android.features.home.api.model.RoomSummaryDisplayType
import io.element.android.features.home.impl.model.aRoomListRoomSummary
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.UserId
import io.element.android.libraries.matrix.test.FakeMatrixClient
import io.element.android.libraries.matrix.test.room.FakeBaseRoom
import io.element.android.libraries.matrix.test.room.aRoomMember
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultAgentClusterMembershipTest {
    private val deckard = UserId("@deckard:home.arpa")

    private class FakeRoomSummariesProvider : RoomSummariesProvider {
        override val roomSummaries = MutableStateFlow<ImmutableList<RoomListRoomSummary>>(persistentListOf())
    }

    private fun TestScope.indexFor(client: FakeMatrixClient): AgentClusterIndex = AgentClusterIndex(
        matrixClient = client,
        roomSummariesProvider = FakeRoomSummariesProvider(),
        refreshSignal = DefaultAgentClusterRefreshSignal(),
        sessionCoroutineScope = backgroundScope,
    )

    private fun aTwoMemberDm(id: String): RoomListRoomSummary = aRoomListRoomSummary(
        id = id,
        name = id,
        isDm = true,
        joinedMembersCount = 2,
        displayType = RoomSummaryDisplayType.ROOM,
    )

    @Test
    fun `a room in a cluster is reported as a member`() = runTest {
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

        val membership = DefaultAgentClusterMembership(index)
        assertThat(membership.isClusterMember(dmRoom).first()).isTrue()
        assertThat(membership.isClusterMember(topicRoom).first()).isTrue()
    }

    @Test
    fun `a human 1 1 DM that is not in any cluster is reported as not a member`() = runTest {
        val agentRoom = RoomId("!dm:home.arpa")
        val humanRoom = RoomId("!human:home.arpa") // NOT in m.direct
        val mDirect = """{"@deckard:home.arpa":["!dm:home.arpa"]}"""
        // A single room id maps to < 2 rooms -> no cluster (matches AgentClusterIndex behaviour).
        val client = FakeMatrixClient().apply {
            getAccountDataLambda = { Result.success(mDirect) }
            givenGetRoomResult(agentRoom, FakeBaseRoom(roomId = agentRoom, getDirectRoomMemberResult = { aRoomMember(userId = deckard) }))
        }
        val index = indexFor(client)
        index.refresh()

        val membership = DefaultAgentClusterMembership(index)
        assertThat(membership.isClusterMember(humanRoom).first()).isFalse()
        assertThat(membership.isClusterMember(agentRoom).first()).isFalse() // < 2 rooms, no cluster
    }
}
