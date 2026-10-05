/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.createroom.impl

import io.element.android.libraries.matrix.api.createroom.CreateRoomParameters
import io.element.android.libraries.matrix.api.createroom.CreateRoomPowerLevels
import io.element.android.libraries.matrix.api.createroom.RoomPreset
import io.element.android.libraries.matrix.api.roomdirectory.RoomVisibility
import java.util.Optional

/**
 * The single source of truth for how Stoa builds a new topic room.
 *
 * Both entry points (the Home FAB and the rail "+" tile) funnel through [parameters] so a room
 * created through either is byte-for-byte identical. The parameter choices are fixed by the live
 * owner-room evidence — see `.council/oracle-newroom-spec.md` (Oracle, 2026-10-05) and its Phase 0
 * appendix, with the raw state reads in `.council/oracle-template-evidence.json`.
 *
 * The one forced fork from upstream is [STOA_POWER_LEVELS]: upstream's default override sends
 * `invite=50` plus `m.call.member` event keys, which diverges from every existing room. The Phase 0
 * spike verified that a minimal `{"invite": 0}` override lands the evidence table exactly — the
 * private_chat preset's event keys survive and no call-member keys appear. Empty `users`/`events`
 * maps are skipped by ruma on serialisation, so they preserve (rather than clobber) the preset.
 */
object StoaRoomTemplate {
    /**
     * The frozen `power_level_content_override`: invite at 0, everything else left to the
     * private_chat preset. Proven against the evidence table by the Phase 0 spike
     * (`.council/oracle-spike-results.json`, room `stoa-spike-c-pl-minimal`).
     */
    val STOA_POWER_LEVELS = CreateRoomPowerLevels(invite = 0)

    fun parameters(name: String, topic: String?, avatarMxc: String?): CreateRoomParameters =
        CreateRoomParameters(
            name = name,
            topic = topic,
            isEncrypted = false, // the stack runs E2EE-off; no encryption event in any evidence room
            isDirect = true, // m.direct marking drives the rail's isDm cluster predicate
            visibility = RoomVisibility.Private,
            preset = RoomPreset.PRIVATE_CHAT, // matches the five topic rooms
            invite = null, // invites happen at AddPeople, after the user confirms
            avatar = avatarMxc, // mxc from the raw PNG upload
            joinRuleOverride = null, // preset gives "invite"
            historyVisibilityOverride = null, // server default lands "shared" — do not send
            roomAliasName = Optional.empty(),
            isSpace = false,
            powerLevelContentOverride = STOA_POWER_LEVELS,
        )
}
