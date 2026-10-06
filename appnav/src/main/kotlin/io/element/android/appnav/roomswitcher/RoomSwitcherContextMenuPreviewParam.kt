/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.appnav.roomswitcher

import androidx.compose.ui.tooling.preview.PreviewParameterProvider

class RoomSwitcherContextMenuPreviewParam : PreviewParameterProvider<RoomSwitcherContextMenuState> {
    override val values: Sequence<RoomSwitcherContextMenuState>
        get() = sequenceOf(
            // Editable, kick-able (creator), not pinned, not muted.
            RoomSwitcherContextMenuState(
                room = aRailRoom(roomId = "!garden:home.arpa", name = "Garden"),
                canEdit = true,
                canDelete = true,
            ),
            // Pinned and muted, no kick rights → shows Unpin / Unmute / Leave.
            RoomSwitcherContextMenuState(
                room = aRailRoom(roomId = "!quiet:home.arpa", name = "Quiet", muted = true).let {
                    it.copy(isFavorite = true)
                },
                canEdit = true,
                canDelete = false,
            ),
            // Not editable, not kick-able.
            RoomSwitcherContextMenuState(
                room = aRailRoom(roomId = "!garage:home.arpa", name = "Garage"),
                canEdit = false,
                canDelete = false,
            ),
        )
}
