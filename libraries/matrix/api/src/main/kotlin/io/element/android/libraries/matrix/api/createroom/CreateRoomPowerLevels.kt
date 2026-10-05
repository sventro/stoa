/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.matrix.api.createroom

/**
 * The power levels content to send as `power_level_content_override` when creating a room.
 *
 * This is the API-module mirror of the Rust SDK's `PowerLevels` (the API module must not leak
 * `matrix-rust-sdk` types). Every field is nullable/empty by default so an override may set a
 * single key (e.g. `invite = 0`) and leave the server to merge the rest over the preset. Empty
 * `users`/`events` maps serialise away (ruma skips empty maps), which is exactly what preserves
 * the preset's user and event keys — see `.council/oracle-newroom-spec.md` Appendix.
 *
 * @property usersDefault the default power level required to send `m.room.message`-style events.
 * @property eventsDefault the default power level required to send non-state events.
 * @property stateDefault the default power level required to send state events.
 * @property ban the level required to ban a user.
 * @property kick the level required to kick a user.
 * @property redact the level required to redact an event.
 * @property invite the level required to invite a user.
 * @property users per-user power levels (keys are raw user IDs).
 * @property events per-event-type power levels (keys are raw event types).
 */
data class CreateRoomPowerLevels(
    val usersDefault: Int? = null,
    val eventsDefault: Int? = null,
    val stateDefault: Int? = null,
    val ban: Int? = null,
    val kick: Int? = null,
    val redact: Int? = null,
    val invite: Int? = null,
    val users: Map<String, Int> = emptyMap(),
    val events: Map<String, Int> = emptyMap(),
)
