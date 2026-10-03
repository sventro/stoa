/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2022-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl.datasource

import dev.zacsweers.metro.ContributesBinding
import io.element.android.features.home.api.RoomSummariesProvider
import io.element.android.features.home.api.model.RoomListRoomSummary
import io.element.android.libraries.di.SessionScope
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow

/**
 * Exposes the home room list's live summaries to other features (the room-switcher rail) without
 * exposing the [RoomListDataSource] itself. The underlying room list is already kept alive by the
 * home room list, so the rail just collects the replayed flow.
 */
@ContributesBinding(SessionScope::class)
class DefaultRoomSummariesProvider(
    private val roomListDataSource: RoomListDataSource,
) : RoomSummariesProvider {
    override val roomSummaries: Flow<ImmutableList<RoomListRoomSummary>> = roomListDataSource.roomSummariesFlow
}
