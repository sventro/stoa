/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.appnav.roomswitcher

import io.element.android.features.home.api.model.RoomListRoomSummary
import io.element.android.libraries.matrix.api.core.RoomId
import kotlinx.collections.immutable.ImmutableList

data class RoomSwitcherState(
    val currentRoomId: RoomId?,
    val rooms: ImmutableList<RoomListRoomSummary>,
)
