/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.appnav.roomswitcher

import io.element.android.libraries.matrix.api.notificationsettings.NotificationSettingsService
import io.element.android.libraries.matrix.api.room.JoinedRoom

/**
 * The hold-menu's Pin action: toggles the Matrix favourite flag to the inverse of its current state.
 */
suspend fun toggleStoaRoomFavorite(room: JoinedRoom, currentlyFavorite: Boolean): Result<Unit> =
    room.setIsFavorite(isFavorite = !currentlyFavorite)

/**
 * The hold-menu's Mute action: mutes the room when not currently muted, or restores the default
 * notification mode when it is. Reads and writes the account-wide push rules through the session's
 * [NotificationSettingsService], so a change is visible on the user's other devices.
 */
suspend fun toggleStoaRoomMute(
    room: JoinedRoom,
    currentlyMuted: Boolean,
    notificationSettingsService: NotificationSettingsService,
): Result<Unit> =
    if (currentlyMuted) {
        notificationSettingsService.restoreDefaultRoomNotificationMode(room.roomId)
    } else {
        notificationSettingsService.muteRoom(room.roomId)
    }
