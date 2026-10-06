/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.createroom.impl.stoaedit

import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import io.element.android.libraries.architecture.AsyncAction

class StoaRoomEditStatePreviewParam : PreviewParameterProvider<StoaRoomEditState> {
    override val values: Sequence<StoaRoomEditState> = sequenceOf(
        aStoaRoomEditState(),
        aStoaRoomEditState(
            name = "Council",
            description = "The council of builders",
            avatar = StoaRoomEditAvatar.Emoji("1f600", useThreeD = false),
        ),
        aStoaRoomEditState(
            name = "Council",
            avatar = StoaRoomEditAvatar.Emoji("1f600", useThreeD = true),
            useThreeD = true,
        ),
        aStoaRoomEditState(
            name = "Council",
            avatar = StoaRoomEditAvatar.Custom("content://gallery/photo"),
        ),
        aStoaRoomEditState(
            name = "Council",
            avatar = StoaRoomEditAvatar.Letter,
        ),
        aStoaRoomEditState(
            name = "Council",
            saveAction = AsyncAction.Failure(Exception("Something went wrong")),
        ),
    )
}

fun aStoaRoomEditState(
    name: String = "",
    description: String = "",
    avatar: StoaRoomEditAvatar = StoaRoomEditAvatar.Keep,
    useThreeD: Boolean = false,
    saveEnabled: Boolean = true,
    saveAction: AsyncAction<Unit> = AsyncAction.Uninitialized,
    eventSink: (StoaRoomEditEvent) -> Unit = {},
) = StoaRoomEditState(
    name = name,
    description = description,
    avatar = avatar,
    useThreeD = useThreeD,
    saveEnabled = saveEnabled,
    saveAction = saveAction,
    eventSink = eventSink,
)
