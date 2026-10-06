/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.createroom.impl.stoaconfigure

import io.element.android.libraries.matrix.api.MatrixClient
import io.element.android.libraries.matrix.api.core.RoomId
import org.json.JSONObject

/**
 * The global account-data event that remembers, per room, which bundled emoji (codepoint + flat/3D)
 * a room's avatar came from. A room avatar is a raw-uploaded PNG (see [StoaEmojiRepository]), so the
 * origin is not recoverable from the mxc URL — it must be persisted client-side to reopen the editor
 * with the same style toggle and picker category. Same read-modify-write account-data path as
 * `m.direct` (see `DefaultInvitePeoplePresenter.mergeMDirectAccountData`).
 */
const val STOA_AVATAR_ORIGIN_EVENT_TYPE = "io.element.stoa.avatar_origin"

/** The bundled-emoji origin of a room avatar: which codepoint, in which style. */
data class StoaAvatarOrigin(
    val codepoint: String,
    val useThreeD: Boolean,
)

private const val KEY_CODEPOINT = "codepoint"
private const val KEY_THREE_D = "three_d"

/** Reads the persisted emoji origin for [roomId], or null when the room's avatar was not set from a bundled emoji. */
suspend fun readStoaAvatarOrigin(client: MatrixClient, roomId: RoomId): StoaAvatarOrigin? {
    // The real client returns Result; test fakes may throw. Account-data reads are best-effort, so
    // any failure (throw or Result.failure) is treated as "no origin".
    val raw = runCatching { client.getAccountData(STOA_AVATAR_ORIGIN_EVENT_TYPE) }.getOrNull()?.getOrNull() ?: return null
    val root = runCatching { JSONObject(raw) }.getOrNull() ?: return null
    val entry = root.optJSONObject(roomId.value) ?: return null
    val codepoint = entry.optString(KEY_CODEPOINT)
    if (codepoint.isEmpty()) return null
    return StoaAvatarOrigin(
        codepoint = codepoint,
        useThreeD = entry.optBoolean(KEY_THREE_D, false),
    )
}

/**
 * Persists (or, when [origin] is null, clears) the emoji origin for [roomId]. Failures are ignored —
 * the avatar is already uploaded; a lost origin only means the next edit opens with the default
 * style rather than the room's. Never throws, for the same reason as [readStoaAvatarOrigin]: the real
 * client returns [Result] but test fakes throw, and [Error]s (e.g. an [AssertionError] from a
 * `lambdaError()` fake) are not caught by `runCatchingExceptions`, so we swallow them here explicitly.
 */
suspend fun writeStoaAvatarOrigin(client: MatrixClient, roomId: RoomId, origin: StoaAvatarOrigin?) {
    val existing = runCatching { client.getAccountData(STOA_AVATAR_ORIGIN_EVENT_TYPE) }.getOrNull()?.getOrNull()
    val root = existing?.let { runCatching { JSONObject(it) }.getOrNull() } ?: JSONObject()
    if (origin == null) {
        root.remove(roomId.value)
    } else {
        root.put(
            roomId.value,
            JSONObject()
                .put(KEY_CODEPOINT, origin.codepoint)
                .put(KEY_THREE_D, origin.useThreeD),
        )
    }
    runCatching { client.setAccountData(STOA_AVATAR_ORIGIN_EVENT_TYPE, root.toString()) }
}
