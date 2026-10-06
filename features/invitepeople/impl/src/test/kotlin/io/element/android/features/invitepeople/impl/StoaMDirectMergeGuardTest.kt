/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.invitepeople.impl

import com.google.common.truth.Truth.assertThat
import io.element.android.features.invitepeople.api.InvitePeopleEvent
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.UserId
import io.element.android.libraries.matrix.api.encryption.identity.IdentityState
import io.element.android.libraries.matrix.api.room.RoomMembershipState
import io.element.android.libraries.matrix.test.A_ROOM_ID
import io.element.android.libraries.matrix.test.A_USER_ID
import io.element.android.libraries.matrix.test.FakeMatrixClient
import io.element.android.libraries.matrix.test.encryption.FakeEncryptionService
import io.element.android.libraries.matrix.test.room.FakeBaseRoom
import io.element.android.libraries.matrix.test.room.FakeJoinedRoom
import io.element.android.libraries.matrix.test.room.aRoomInfo
import io.element.android.libraries.matrix.test.room.aRoomMember
import io.element.android.libraries.matrix.ui.components.aMatrixUser
import io.element.android.tests.testutils.awaitLastSequentialItem
import io.element.android.tests.testutils.test
import io.element.android.tests.testutils.testCoroutineDispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * Guards for the two seams the D5 remediation touched on the invite step:
 *
 *  1. The `m.direct` merge decision must follow the FLOW IDENTITY (`isStoa`) alone — never the SDK
 *     `RoomInfo.isDirect` / `isDm` flags. Architekton's ruling (F1): a freshly-created Stoa room has
 *     `isDirect == false` (the SDK leaves `m.direct` unwritten until invites exist), so guarding the
 *     merge on `isDirect` was a self-defeating no-op; and `isDm` is a stricter refinement of
 *     `isDirect` (`isDm => isDirect`), so neither SDK field can stand in for the flow identity.
 *     The predicate here is a completeness contract over the whole 2x2 of (isStoa, isDirect):
 *     merge runs IFF `isStoa`, whatever the SDK reports.
 *
 *  2. The pre-selection boundaries: a source room that has gone missing mid-flow seeds nothing and
 *     does not crash, and a source room larger than the 100-member fetch cap seeds exactly the
 *     first 100 members (the truncation is silent — reported separately).
 */
internal class StoaMDirectMergeGuardTest {

    @Test
    fun `present - the m direct merge follows the Stoa flow identity alone, in every isDirect combination`() = runTest {
        val bob = aMatrixUser("@bob:server.org", displayName = "Bob")
        // The merge must be a pure function of isStoa: enumerate the full 2x2 against the SDK flag.
        for (isStoa in listOf(false, true)) {
            for (isDirect in listOf(false, true)) {
                var setAccountDataCalls = 0
                val matrixClient = FakeMatrixClient(
                    encryptionService = FakeEncryptionService(
                        getUserIdentityResult = { _ -> Result.success(IdentityState.Pinned) },
                    ),
                    getAccountDataLambda = { Result.success("{\"@carol:server.org\":[\"!existing:server.org\"]}") },
                    setAccountDataLambda = { _, _ ->
                        setAccountDataCalls++
                        Result.success(Unit)
                    },
                ).apply {
                    givenGetRoomResult(
                        A_ROOM_ID,
                        FakeJoinedRoom(
                            baseRoom = FakeBaseRoom(initialRoomInfo = aRoomInfo(isDirect = isDirect)),
                            inviteUserResult = { Result.success(Unit) },
                        ),
                    )
                }
                val presenter = createDefaultInvitePeoplePresenter(
                    joinedRoom = null,
                    roomId = A_ROOM_ID,
                    sourceRoomId = null,
                    isStoa = isStoa,
                    matrixClient = matrixClient,
                    coroutineDispatchers = testCoroutineDispatchers(useUnconfinedTestDispatcher = true),
                )
                presenter.test {
                    val initialState = awaitItem()
                    skipItems(1)
                    initialState.eventSink(DefaultInvitePeopleEvent.ToggleUser(bob))
                    delay(100)
                    awaitItem() /* the toggled state */.eventSink(InvitePeopleEvent.SendInvites)
                    delay(1_000)

                    // merge IFF isStoa: the SDK isDirect flag must not influence the decision either way.
                    assertThat(setAccountDataCalls)
                        .isEqualTo(if (isStoa) 1 else 0)
                    cancelAndIgnoreRemainingEvents()
                }
            }
        }
    }

    @Test
    fun `present - a source room that has gone missing mid-flow seeds nothing and does not crash`() = runTest {
        val sourceRoomId = RoomId("!source:server.org")
        val matrixClient = FakeMatrixClient(
            encryptionService = FakeEncryptionService(
                getUserIdentityResult = { _ -> Result.success(IdentityState.Pinned) },
            ),
        ).apply {
            // The room the flow was launched from no longer resolves (left / forgotten mid-flow).
            givenGetRoomResult(sourceRoomId, null)
            givenGetRoomResult(A_ROOM_ID, FakeJoinedRoom())
        }
        val presenter = createDefaultInvitePeoplePresenter(
            joinedRoom = null,
            roomId = A_ROOM_ID,
            sourceRoomId = sourceRoomId,
            matrixClient = matrixClient,
            coroutineDispatchers = testCoroutineDispatchers(useUnconfinedTestDispatcher = true),
        )
        presenter.test {
            delay(100)
            val state = awaitLastSequentialItem() as DefaultInvitePeopleState
            // Silently empty, exactly like the Home entry: no seed, no error surfaced.
            assertThat(state.selectedUsers).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `present - a source room larger than 100 members is seeded from the first 100 only`() = runTest {
        val self = A_USER_ID
        val sourceRoomId = RoomId("!source:server.org")
        var requestedLimit = -1
        val sourceRoom = FakeJoinedRoom(
            baseRoom = FakeBaseRoom(
                roomId = sourceRoomId,
                getMembersResult = { limit ->
                    requestedLimit = limit
                    Result.success(
                        (1..limit).map { i ->
                            aRoomMember(
                                userId = if (i == 1) self else UserId("@member$i:server.org"),
                                membership = RoomMembershipState.JOIN,
                            )
                        }
                    )
                },
            ),
        )
        val matrixClient = FakeMatrixClient(
            sessionId = self,
            encryptionService = FakeEncryptionService(
                getUserIdentityResult = { _ -> Result.success(IdentityState.Pinned) },
            ),
        ).apply {
            givenGetRoomResult(sourceRoomId, sourceRoom)
            givenGetRoomResult(A_ROOM_ID, FakeJoinedRoom())
        }
        val presenter = createDefaultInvitePeoplePresenter(
            joinedRoom = null,
            roomId = A_ROOM_ID,
            sourceRoomId = sourceRoomId,
            matrixClient = matrixClient,
            coroutineDispatchers = testCoroutineDispatchers(useUnconfinedTestDispatcher = true),
        )
        presenter.test {
            delay(100)
            val state = awaitLastSequentialItem() as DefaultInvitePeopleState
            // The presenter fetches with limit = 100; the seed is exactly the 100 the SDK returned,
            // minus self. Members beyond 100 are dropped silently (documented, not asserted as fixed).
            assertThat(requestedLimit).isEqualTo(100)
            assertThat(state.selectedUsers).hasSize(99)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
