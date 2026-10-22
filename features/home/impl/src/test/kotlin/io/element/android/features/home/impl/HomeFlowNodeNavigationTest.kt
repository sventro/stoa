/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

@file:OptIn(ExperimentalTestApi::class)

package io.element.android.features.home.impl

import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runAndroidComposeUiTest
import androidx.lifecycle.Lifecycle
import com.bumble.appyx.core.modality.BuildContext
import com.bumble.appyx.core.node.build
import com.google.common.truth.Truth.assertThat
import io.element.android.features.home.api.HomeEntryPoint
import io.element.android.features.invite.test.declineandblock.FakeDeclineInviteAndBlockEntryPoint
import io.element.android.libraries.matrix.api.MatrixClient
import io.element.android.libraries.matrix.api.core.EventId
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.room.JoinedRoom
import io.element.android.libraries.matrix.test.FakeMatrixClient
import io.element.android.services.analytics.test.FakeAnalyticsService
import io.element.android.tests.testutils.lambda.lambdaError
import io.element.android.tests.testutils.robolectric.RobolectricTest
import io.element.android.tests.testutils.setSafeContent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import org.junit.Test

class HomeFlowNodeNavigationTest : RobolectricTest() {
    /**
     * A client whose [MatrixClient.getJoinedRoom] suspends forever and records every call. On the
     * plain tile-tap path this must never be called; if the old resolve-before-navigate behaviour
     * regresses, the navigation never fires (the coroutine awaits forever).
     */
    private class NeverResolvingMatrixClient(
        private val delegate: FakeMatrixClient = FakeMatrixClient(),
    ) : MatrixClient by delegate {
        var getJoinedRoomCalls = 0

        override suspend fun getJoinedRoom(roomId: RoomId): JoinedRoom? {
            getJoinedRoomCalls++
            awaitCancellation()
            return null
        }
    }

    @Test
    fun `tapping a room navigates immediately without awaiting getJoinedRoom`() = runAndroidComposeUiTest {
        val matrixClient = NeverResolvingMatrixClient()
        val navigatedRoomIds = mutableListOf<RoomId>()
        val navigatedJoinedRooms = mutableListOf<JoinedRoom?>()

        val callback = object : HomeEntryPoint.Callback {
            override fun navigateToRoom(roomId: RoomId, eventId: EventId?, joinedRoom: JoinedRoom?) {
                navigatedRoomIds += roomId
                navigatedJoinedRooms += joinedRoom
            }

            override fun navigateToCreateRoom() = lambdaError()
            override fun navigateToCreateSpace() = lambdaError()
            override fun navigateToSettings() = lambdaError()
            override fun navigateToSetUpRecovery() = lambdaError()
            override fun navigateToEnterRecoveryKey() = lambdaError()
            override fun navigateToRoomSettings(roomId: RoomId) = lambdaError()
            override fun navigateToBugReport() = lambdaError()
        }

        val node = HomeFlowNode(
            buildContext = BuildContext.root(savedStateMap = null),
            plugins = listOf(callback),
            matrixClient = matrixClient,
            presenter = createHomePresenter(),
            inviteFriendsUseCase = { lambdaError() },
            analyticsService = FakeAnalyticsService(),
            acceptDeclineInviteView = { _, _, _, _ -> },
            reportRoomEntryPoint = { _, _, _ -> lambdaError() },
            declineInviteAndBlockUserEntryPoint = FakeDeclineInviteAndBlockEntryPoint(),
            changeRoomMemberRolesEntryPoint = { _, _, _, _ -> lambdaError() },
            leaveRoomRenderer = { _, _, _ -> },
            sessionCoroutineScope = CoroutineScope(Dispatchers.Main),
        )
        node.build()
        node.updateLifecycleState(Lifecycle.State.RESUMED)

        setSafeContent {
            node.Compose(modifier = Modifier)
        }

        onNodeWithText("Room").performClick()

        assertThat(navigatedRoomIds).containsExactly(RoomId("!roomId5:domain"))
        assertThat(navigatedJoinedRooms).containsExactly(null)
        assertThat(matrixClient.getJoinedRoomCalls).isEqualTo(0)
    }
}
