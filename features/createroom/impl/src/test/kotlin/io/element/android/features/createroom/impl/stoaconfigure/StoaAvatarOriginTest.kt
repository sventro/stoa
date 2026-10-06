/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.createroom.impl.stoaconfigure

import com.google.common.truth.Truth.assertThat
import io.element.android.libraries.matrix.api.MatrixClient
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.test.FakeMatrixClient
import io.element.android.tests.testutils.robolectric.RobolectricTest
import kotlinx.coroutines.test.runTest
import org.junit.Test

class StoaAvatarOriginTest : RobolectricTest() {

    @Test
    fun `reading with no account data returns null`() = runTest {
        val client = FakeMatrixClient().apply {
            getAccountDataLambda = { Result.success(null) }
        }
        assertThat(readStoaAvatarOrigin(client, A_ROOM_ID)).isNull()
    }

    @Test
    fun `writing then reading round-trips the codepoint and style`() = runTest {
        val store = InMemoryAccountData()
        val client = FakeMatrixClient().apply {
            getAccountDataLambda = { store.get(it) }
            setAccountDataLambda = { type, content -> store.set(type, content); Result.success(Unit) }
        }
        writeStoaAvatarOrigin(client, A_ROOM_ID, StoaAvatarOrigin("1f600", useThreeD = true))
        assertThat(readStoaAvatarOrigin(client, A_ROOM_ID)).isEqualTo(StoaAvatarOrigin("1f600", useThreeD = true))
    }

    @Test
    fun `writing a second room preserves the first`() = runTest {
        val store = InMemoryAccountData()
        val client = FakeMatrixClient().apply {
            getAccountDataLambda = { store.get(it) }
            setAccountDataLambda = { type, content -> store.set(type, content); Result.success(Unit) }
        }
        writeStoaAvatarOrigin(client, A_ROOM_ID, StoaAvatarOrigin("1f600", useThreeD = false))
        writeStoaAvatarOrigin(client, B_ROOM_ID, StoaAvatarOrigin("26a1", useThreeD = true))
        assertThat(readStoaAvatarOrigin(client, A_ROOM_ID)).isEqualTo(StoaAvatarOrigin("1f600", useThreeD = false))
        assertThat(readStoaAvatarOrigin(client, B_ROOM_ID)).isEqualTo(StoaAvatarOrigin("26a1", useThreeD = true))
    }

    @Test
    fun `clearing a room removes only that room`() = runTest {
        val store = InMemoryAccountData()
        val client = FakeMatrixClient().apply {
            getAccountDataLambda = { store.get(it) }
            setAccountDataLambda = { type, content -> store.set(type, content); Result.success(Unit) }
        }
        writeStoaAvatarOrigin(client, A_ROOM_ID, StoaAvatarOrigin("1f600", useThreeD = false))
        writeStoaAvatarOrigin(client, B_ROOM_ID, StoaAvatarOrigin("26a1", useThreeD = true))
        writeStoaAvatarOrigin(client, A_ROOM_ID, null)
        assertThat(readStoaAvatarOrigin(client, A_ROOM_ID)).isNull()
        assertThat(readStoaAvatarOrigin(client, B_ROOM_ID)).isEqualTo(StoaAvatarOrigin("26a1", useThreeD = true))
    }

    private class InMemoryAccountData {
        private val data = mutableMapOf<String, String>()
        fun get(type: String): Result<String?> = Result.success(data[type])
        fun set(type: String, content: String) {
            data[type] = content
        }
    }

    private companion object {
        val A_ROOM_ID = RoomId("!garden:home.arpa")
        val B_ROOM_ID = RoomId("!kitchen:home.arpa")
    }
}
