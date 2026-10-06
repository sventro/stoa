/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.createroom.impl.stoaedit

import com.google.common.truth.Truth.assertThat
import io.element.android.libraries.matrix.api.core.RoomId
import org.junit.Test

class StoaRoomEditAvatarDataTest {

    @Test
    fun `keep preview renders the room's real current avatar url`() {
        val data = stoaRoomEditKeepAvatarData(
            roomId = RoomId("!council:home.arpa"),
            name = "Council",
            currentAvatarUrl = "mxc://home.arpa/avatar",
        )
        assertThat(data.url).isEqualTo("mxc://home.arpa/avatar")
        assertThat(data.id).isEqualTo("!council:home.arpa")
        assertThat(data.name).isEqualTo("Council")
    }

    @Test
    fun `keep preview falls back to a null avatar url when the room has no icon`() {
        val data = stoaRoomEditKeepAvatarData(
            roomId = RoomId("!council:home.arpa"),
            name = "Council",
            currentAvatarUrl = null,
        )
        assertThat(data.url).isNull()
        assertThat(data.id).isEqualTo("!council:home.arpa")
        assertThat(data.name).isEqualTo("Council")
    }
}
