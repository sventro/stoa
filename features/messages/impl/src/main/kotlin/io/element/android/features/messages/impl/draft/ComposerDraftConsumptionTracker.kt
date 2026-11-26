/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.draft

import dev.zacsweers.metro.Inject
import io.element.android.libraries.matrix.api.core.RoomId
import java.util.concurrent.ConcurrentHashMap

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
@Inject
class ComposerDraftConsumptionTracker {
    private val consumedRooms = ConcurrentHashMap.newKeySet<String>()

    fun markConsumed(roomId: RoomId) {
        consumedRooms.add(roomId.value)
    }

    /**
     * Returns true once per mark, so the composer clears exactly once and a later resume is inert.
     */
    fun consume(roomId: RoomId): Boolean = consumedRooms.remove(roomId.value)
}
