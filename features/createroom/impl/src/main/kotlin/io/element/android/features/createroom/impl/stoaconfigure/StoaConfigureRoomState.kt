/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.createroom.impl.stoaconfigure

import io.element.android.libraries.architecture.AsyncAction
import io.element.android.libraries.matrix.api.core.RoomId

/**
 * The avatar a Stoa room will be created with. One of: no avatar, a bundled emoji (flat or 3D),
 * or a gallery-chosen custom image.
 */
sealed interface StoaAvatarSelection {
    data object None : StoaAvatarSelection

    data class Emoji(
        val codepoint: String,
        val useThreeD: Boolean,
    ) : StoaAvatarSelection

    data class Custom(
        val uri: String,
    ) : StoaAvatarSelection
}

data class StoaConfigureRoomState(
    val name: String,
    val description: String,
    val avatar: StoaAvatarSelection,
    val useThreeD: Boolean,
    val createRoomAction: AsyncAction<RoomId>,
    val eventSink: (StoaConfigureRoomEvent) -> Unit,
) {
    val isValid: Boolean = name.isNotEmpty()
}
