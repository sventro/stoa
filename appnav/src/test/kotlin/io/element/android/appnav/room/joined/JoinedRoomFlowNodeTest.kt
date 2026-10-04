/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.appnav.room.joined

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import com.bumble.appyx.core.modality.BuildContext
import com.bumble.appyx.core.plugin.Plugin
import com.bumble.appyx.navmodel.backstack.activeElement
import com.google.common.truth.Truth.assertThat
import io.element.android.appnav.room.RoomNavigationTarget
import io.element.android.libraries.matrix.api.room.JoinedRoom
import io.element.android.libraries.matrix.test.room.FakeJoinedRoom
import io.element.android.libraries.matrix.ui.room.LoadingRoomStateFlowFactory
import io.element.android.services.analytics.test.FakeAnalyticsService
import io.element.android.tests.testutils.robolectric.RobolectricTest
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

/**
 * The loading-frame kill: when the pooled (pre-built) [JoinedRoom] is provided in the inputs, the
 * flow node's backstack starts at [JoinedRoomFlowNode.NavTarget.Loaded] — a rebuilt (LRU-evicted)
 * room screen must render its timeline on the first frame with no Loading choreography. A room
 * entered the upstream way (no pre-built room) keeps the Loading start.
 */
class JoinedRoomFlowNodeTest : RobolectricTest() {
    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private fun TestScope.createJoinedRoomFlowNode(
        plugins: List<Plugin>,
        matrixClient: io.element.android.libraries.matrix.test.FakeMatrixClient =
            io.element.android.libraries.matrix.test.FakeMatrixClient(),
    ) = JoinedRoomFlowNode(
        buildContext = BuildContext.root(savedStateMap = null),
        plugins = plugins,
        loadingRoomStateFlowFactory = LoadingRoomStateFlowFactory(matrixClient),
        analyticsService = FakeAnalyticsService(),
    )

    @Test
    fun `a pooled room starts at Loaded — no Loading frame`() = runTest {
        // GIVEN a pooled room (the rail pool's warm instance)
        val room = FakeJoinedRoom()
        val inputs = JoinedRoomFlowNode.Inputs(
            roomId = room.roomId,
            joinedRoom = room,
            initialElement = RoomNavigationTarget.Root(joinedRoom = room),
        )
        // WHEN the node is built (an LRU-evicted room being rebuilt)
        val node = createJoinedRoomFlowNode(plugins = listOf(inputs))
        // THEN the backstack starts at Loaded: the room screen resolves immediately, no Loading frame
        assertThat(node.backstack.activeElement).isEqualTo(JoinedRoomFlowNode.NavTarget.Loaded)
    }

    @Test
    fun `a room entered without a pooled instance keeps upstream's Loading start`() = runTest {
        // GIVEN no pre-built room (upstream entry: room list, permalink to an unbuilt room)
        val room = FakeJoinedRoom()
        val inputs = JoinedRoomFlowNode.Inputs(
            roomId = room.roomId,
            joinedRoom = null,
            initialElement = RoomNavigationTarget.Root(),
        )
        // WHEN the node is built
        val node = createJoinedRoomFlowNode(plugins = listOf(inputs))
        // THEN the backstack starts at Loading, exactly as upstream
        assertThat(node.backstack.activeElement).isEqualTo(JoinedRoomFlowNode.NavTarget.Loading)
    }
}