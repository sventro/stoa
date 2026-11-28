/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.draft

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.element.android.libraries.di.RoomScope
import io.element.android.libraries.matrix.api.core.RoomId
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * FORK (Stoa): the one-shot signal that a room's composer draft was taken as an attachment caption
 * and the attachment has actually been sent.
 *
 * Clearing the stored draft is not enough on its own: the room composer keeps its editor state in
 * memory while the attachment preview sits on top of it, and nothing re-reads the draft when the
 * preview pops. So the attachment screen marks the room here on a successful send, and the composer
 * clears the text it is still holding the next time it resumes.
 *
 * In-memory and one-shot by design: a mark that is never consumed (the room element was torn down
 * instead of resumed) would otherwise clear a draft the user later typed into that room.
 */
// [SingleIn] is LOAD-BEARING: without it Metro hands every injection site its own instance, so the
// preview marks one object, the composer reads another, and the clear silently never happens. A test
// that passes its own tracker cannot catch that — it supplies the shared instance the graph was
// supposed to provide.
@SingleIn(RoomScope::class)
@Inject
class ComposerDraftConsumptionTracker {
    private val markedAt = ConcurrentHashMap<String, TimeSource.Monotonic.ValueTimeMark>()
    private val timeSource = TimeSource.Monotonic

    fun markConsumed(roomId: RoomId, now: TimeSource.Monotonic.ValueTimeMark = timeSource.markNow()) {
        markedAt[roomId.value] = now
    }

    /**
     * Returns true once per unexpired mark, so the composer clears exactly once and a later resume is
     * inert. Marks expire because a mark that outlived its send would clear text the user typed
     * afterwards, and losing the user's draft is worse than never clearing it.
     */
    fun consume(roomId: RoomId, maxAge: Duration = 60.seconds): Boolean {
        val mark = markedAt.remove(roomId.value) ?: return false
        return mark.elapsedNow() <= maxAge
    }
}
