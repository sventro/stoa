/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.createroom.impl.stoaedit

import io.element.android.libraries.architecture.AsyncAction
import io.element.android.libraries.designsystem.components.avatar.AvatarData
import io.element.android.libraries.designsystem.components.avatar.AvatarSize
import io.element.android.libraries.matrix.api.core.RoomId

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

/**
 * The [AvatarData] the edit screen's icon preview renders when the avatar is [StoaRoomEditAvatar.Keep]:
 * the room's real current avatar URL when one exists, so the preview shows the existing icon rather
 * than the letter-bubble default. Rendered through the same `Avatar`/mxc path the rail uses.
 */
fun stoaRoomEditKeepAvatarData(
    roomId: RoomId,
    name: String,
    currentAvatarUrl: String?,
): AvatarData = AvatarData(
    id = roomId.value,
    name = name,
    url = currentAvatarUrl,
    size = AvatarSize.EditRoomDetails,
)

data class StoaRoomEditState(
    val name: String,
    val description: String,
    val avatar: StoaRoomEditAvatar,
    val useThreeD: Boolean,
    val saveEnabled: Boolean,
    val saveAction: AsyncAction<Unit>,
    val roomId: RoomId,
    val currentAvatarUrl: String?,
    /**
     * The codepoint the picker scrolls to on first open — the room's remembered emoji origin, so
     * re-entering the editor lands on the category the icon came from. Null when none.
     */
    val initialEmojiCodepoint: String?,
    val eventSink: (StoaRoomEditEvent) -> Unit,
)
