/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.services.appnavstate.api

import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.SessionId
import io.element.android.libraries.matrix.api.room.JoinedRoom

/**
 * Tier 1 of the two-tier room pool: the sole owner of the Rust-side [JoinedRoom] instances for
 * rooms offered by the room-switcher rail.
 *
 * The room screen no longer destroys its room ([JoinedRoomLoadedFlowNode] dereferences only): a
 * Kotlin (Tier 2) LRU eviction must not tear down the Rust room, live timeline, and replay cache
 * that make re-entry cheap. This pool owns that lifetime instead: rooms are registered once
 * (deduped by roomId, mirroring [ActiveRoomsHolder]), are never evicted while the rail is alive,
 * and are destroyed only at session teardown or explicit release.
 *
 * The pool never calls [JoinedRoom.subscribeToSync]: sync subscriptions stay bound to the ACTIVE
 * room only, as upstream intends.
 */
interface RailRoomsPool {
    /**
     * Registers a room. Idempotent per roomId: a room already registered is kept (the first
     * instance wins) and re-registration refreshes its recency. Must NOT call subscribeToSync.
     */
    fun register(room: JoinedRoom)

    /** Returns the pooled room for roomId, or null when it is not warm. */
    fun get(sessionId: SessionId, roomId: RoomId): JoinedRoom?

    /** Whether the Rust tier is warm for this room — the instant-cut extension keys on this. */
    fun isWarm(sessionId: SessionId, roomId: RoomId): Boolean

    /**
     * Releases the pooled room for roomId: destroys the Rust room and removes it from the pool.
     * Used when the rail disappears (rooms held only because of the rail) and at session teardown.
     */
    fun release(sessionId: SessionId, roomId: RoomId)

    /** Releases and destroys every pooled room for the session. */
    fun releaseAll(sessionId: SessionId)

    /**
     * Releases and destroys every pooled room whose roomId is NOT in [referencedRoomIds] — used
     * when the rail flow exits (Home active): rooms whose Kotlin elements are gone must not keep
     * a warm Rust tier alive, but rooms still referenced by remaining elements must survive.
     */
    fun releaseUnreferenced(sessionId: SessionId, referencedRoomIds: Set<RoomId>)

    /**
     * The last-known settled composer height for a room, in pixels, published by the room screen
     * so an evicted-and-rebuilt room can seed its composer geometry and avoid a layout pop.
     */
    fun composerHeightHintPx(sessionId: SessionId, roomId: RoomId): Int?

    /** Records the settled composer height for a room. */
    fun setComposerHeightHintPx(sessionId: SessionId, roomId: RoomId, heightPx: Int?)
}