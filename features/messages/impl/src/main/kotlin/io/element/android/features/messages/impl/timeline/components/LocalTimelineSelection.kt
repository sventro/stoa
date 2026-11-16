/*
 * Copyright (c) 2025 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.timeline.components

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import io.element.android.libraries.matrix.api.core.EventId

/**
 * Multi-select state, published once by [io.element.android.features.messages.impl.timeline.TimelineView]
 * so individual rows can draw their own selection affordance without every factory in the chain
 * having to grow a parameter for it.
 */
@Immutable
data class TimelineSelectionState(
    val selectedEventIds: Set<EventId> = emptySet(),
    /** Toggles one event in or out of the selection; provided by the timeline that owns the state. */
    val onToggle: (EventId) -> Unit = {},
    /** True while the timeline is scrolling; a press that turns into a scroll must not select. */
    val isListScrolling: () -> Boolean = { false },
) {
    /**
     * Derived, not stored: a second boolean alongside the set is one more field that can disagree
     * with it, and it only ever meant "the set is not empty".
     */
    val isActive: Boolean get() = selectedEventIds.isNotEmpty()

    fun isSelected(eventId: EventId?): Boolean = eventId != null && eventId in selectedEventIds
}

val LocalTimelineSelection = compositionLocalOf { TimelineSelectionState() }
