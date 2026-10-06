/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2024, 2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.api.model

/**
 * Represents the type of display for a room list item.
 */
enum class RoomSummaryDisplayType {
    PLACEHOLDER,
    ROOM,
    INVITE,
    KNOCKED,
    // Appended LAST: RoomListRoomSummary.contentType() = displayType.ordinal (HomeView.kt), so the
    // ordinal is load-bearing for LazyColumn recycling. Never insert a case before AGENT_GROUP.
    AGENT_GROUP,
}
