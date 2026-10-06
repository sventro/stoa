/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.createroom.impl.stoaedit

import io.element.android.libraries.architecture.AsyncAction

/**
 * The room avatar the user has chosen for the edit. [Keep] means "leave the room's current avatar
 * as it is" — the preloaded state, distinct from the create flow's [io.element.android.features.createroom.impl.stoaconfigure.StoaAvatarSelection.None].
 */
sealed interface StoaRoomEditAvatar {
    data object Keep : StoaRoomEditAvatar

    data class Emoji(
        val codepoint: String,
        val useThreeD: Boolean,
    ) : StoaRoomEditAvatar

    data object Letter : StoaRoomEditAvatar

    data class Custom(
        val uri: String,
    ) : StoaRoomEditAvatar
}

data class StoaRoomEditState(
    val name: String,
    val description: String,
    val avatar: StoaRoomEditAvatar,
    val useThreeD: Boolean,
    val saveEnabled: Boolean,
    val saveAction: AsyncAction<Unit>,
    val eventSink: (StoaRoomEditEvent) -> Unit,
)
