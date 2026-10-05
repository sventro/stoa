/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.createroom.impl.stoaconfigure

import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import io.element.android.libraries.architecture.AsyncAction
import io.element.android.libraries.matrix.api.core.RoomId

class StoaConfigureRoomStatePreviewParam : PreviewParameterProvider<StoaConfigureRoomState> {
    override val values: Sequence<StoaConfigureRoomState> = sequenceOf(
        aStoaConfigureRoomState(),
        aStoaConfigureRoomState(
            name = "Council",
            description = "The council of builders",
            avatar = StoaAvatarSelection.Emoji("1f600", useThreeD = false),
        ),
        aStoaConfigureRoomState(
            name = "Council",
            avatar = StoaAvatarSelection.Emoji("1f600", useThreeD = true),
            useThreeD = true,
        ),
        aStoaConfigureRoomState(
            name = "Council",
            avatar = StoaAvatarSelection.Custom("content://gallery/photo"),
        ),
        aStoaConfigureRoomState(
            name = "Council",
            createRoomAction = AsyncAction.Failure(Exception("Something went wrong")),
        ),
    )
}

fun aStoaConfigureRoomState(
    name: String = "",
    description: String = "",
    avatar: StoaAvatarSelection = StoaAvatarSelection.None,
    useThreeD: Boolean = false,
    createRoomAction: AsyncAction<RoomId> = AsyncAction.Uninitialized,
    eventSink: (StoaConfigureRoomEvent) -> Unit = {},
) = StoaConfigureRoomState(
    name = name,
    description = description,
    avatar = avatar,
    useThreeD = useThreeD,
    createRoomAction = createRoomAction,
    eventSink = eventSink,
)
