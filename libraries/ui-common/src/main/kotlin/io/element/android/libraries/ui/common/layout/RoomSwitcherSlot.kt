/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.ui.common.layout

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp

/**
 * A slot for a floating overlay that a parent (the session flow) wants to render inside the room
 * screen's timeline area — anchored to the same container as the timeline, so it sits between the
 * room top bar and the message composer and is sized by whatever vertical space that container
 * has. Consumers without a provider render no overlay and apply no inset.
 */
class RoomSwitcherSlot(
    /** The start inset the timeline content should apply so it is not covered by the overlay. */
    val timelineStartInset: Dp,
    /** The overlay content to render inside the timeline container, or null for none. */
    val content: (@Composable () -> Unit)?,
)

/** The room switcher slot; absent by default. */
val LocalRoomSwitcherSlot = staticCompositionLocalOf<RoomSwitcherSlot?> { null }