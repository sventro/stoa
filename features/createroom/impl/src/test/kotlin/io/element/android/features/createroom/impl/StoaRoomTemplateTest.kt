/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.createroom.impl

import com.google.common.truth.Truth.assertThat
import io.element.android.libraries.matrix.api.createroom.RoomPreset
import io.element.android.libraries.matrix.api.roomdirectory.RoomVisibility
import java.util.Optional
import org.junit.Test

class StoaRoomTemplateTest {
    @Test
    fun `STOA_POWER_LEVELS invites at zero with everything else untouched`() {
        // The frozen shape from the Phase 0 spike: invite at 0, empty user/event maps (which ruma
        // serialises away), every other level left null so the private_chat preset's keys survive.
        assertThat(StoaRoomTemplate.STOA_POWER_LEVELS.invite).isEqualTo(0)
        assertThat(StoaRoomTemplate.STOA_POWER_LEVELS.users).isEmpty()
        assertThat(StoaRoomTemplate.STOA_POWER_LEVELS.events).isEmpty()
        assertThat(StoaRoomTemplate.STOA_POWER_LEVELS.ban).isNull()
        assertThat(StoaRoomTemplate.STOA_POWER_LEVELS.kick).isNull()
        assertThat(StoaRoomTemplate.STOA_POWER_LEVELS.redact).isNull()
        assertThat(StoaRoomTemplate.STOA_POWER_LEVELS.usersDefault).isNull()
        assertThat(StoaRoomTemplate.STOA_POWER_LEVELS.eventsDefault).isNull()
        assertThat(StoaRoomTemplate.STOA_POWER_LEVELS.stateDefault).isNull()
    }

    @Test
    fun `parameters maps every field one at a time`() {
        val params = StoaRoomTemplate.parameters(
            name = "ToE",
            topic = "The frequency-and-entropy framework",
            avatarMxc = "mxc://home.arpa/Q8fmH1qrV0nmPP1AmCB0O19b5fh26ckA",
        )

        assertThat(params.name).isEqualTo("ToE")
        assertThat(params.topic).isEqualTo("The frequency-and-entropy framework")
        assertThat(params.isEncrypted).isFalse()
        assertThat(params.isDirect).isTrue()
        assertThat(params.visibility).isEqualTo(RoomVisibility.Private)
        assertThat(params.preset).isEqualTo(RoomPreset.PRIVATE_CHAT)
        assertThat(params.invite).isNull()
        assertThat(params.avatar).isEqualTo("mxc://home.arpa/Q8fmH1qrV0nmPP1AmCB0O19b5fh26ckA")
        assertThat(params.joinRuleOverride).isNull()
        assertThat(params.historyVisibilityOverride).isNull()
        assertThat(params.roomAliasName).isEqualTo(Optional.empty<String>())
        assertThat(params.isSpace).isFalse()
        assertThat(params.powerLevelContentOverride).isEqualTo(StoaRoomTemplate.STOA_POWER_LEVELS)
    }
}
