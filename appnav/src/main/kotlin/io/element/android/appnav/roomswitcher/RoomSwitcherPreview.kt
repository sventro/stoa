/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.appnav.roomswitcher

import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewParameter
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight

@PreviewsDayNight
@Composable
internal fun RoomSwitcherPreview(@PreviewParameter(RoomSwitcherStatePreviewParam::class) state: RoomSwitcherState) = ElementPreview {
    // Render both width modes side by side: the collapsed rail and the expanded sidebar.
    Row {
        RoomSwitcherOverlay(
            state = state,
            selectedRoomId = state.currentRoomId,
            onRoomClick = {},
            onRoomLongClick = {},
            onNewRoomClick = {},
            modifier = Modifier,
        )
    }
}