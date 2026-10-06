/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.appnav.roomswitcher

import com.google.common.truth.Truth.assertThat
import io.element.android.libraries.matrix.api.room.StateEventType
import io.element.android.libraries.matrix.test.room.FakeBaseRoom
import io.element.android.libraries.matrix.test.room.FakeJoinedRoom
import io.element.android.libraries.matrix.test.room.powerlevels.FakeRoomPermissions
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * The gate for the long-press edit action: the room is editable only when the user's power level
 * allows sending at least one of the name, topic or avatar state events.
 */
class RoomEditPermissionTest {
    @Test
    fun `editable when the user can send the topic state event`() = runTest {
        val room = FakeJoinedRoom(
            baseRoom = FakeBaseRoom(
                roomPermissions = FakeRoomPermissions(canSendState = { it == StateEventType.RoomTopic }),
            ),
        )
        assertThat(room.canEditStoaRoom()).isTrue()
    }

    @Test
    fun `editable when the user can send the avatar state event`() = runTest {
        val room = FakeJoinedRoom(
            baseRoom = FakeBaseRoom(
                roomPermissions = FakeRoomPermissions(canSendState = { it == StateEventType.RoomAvatar }),
            ),
        )
        assertThat(room.canEditStoaRoom()).isTrue()
    }

    @Test
    fun `not editable when the user can send none of name, topic or avatar`() = runTest {
        val room = FakeJoinedRoom(
            baseRoom = FakeBaseRoom(
                roomPermissions = FakeRoomPermissions(canSendState = { false }),
            ),
        )
        assertThat(room.canEditStoaRoom()).isFalse()
    }
}
