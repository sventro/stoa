/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2022-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.api

import io.element.android.features.home.api.model.RoomListRoomSummary
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow

/**
 * Exposes the session's live room summaries so other features (notably the room-switcher rail in
 * appnav) can read room data without depending on the home feature implementation.
 *
 * Implementations must not require callers to drive pagination: the underlying room list is already
 * kept alive by the home room list, so a consumer should simply collect [roomSummaries].
 */
interface RoomSummariesProvider {
    val roomSummaries: Flow<ImmutableList<RoomListRoomSummary>>
}
