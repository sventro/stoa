/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.services.appnavstate.impl

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.SingleIn
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.SessionId
import io.element.android.libraries.matrix.api.room.JoinedRoom
import io.element.android.services.appnavstate.api.RailRoomsPool
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap

/**
 * Default [RailRoomsPool]: one map per session, insertion-ordered for recency, deduped by roomId
 * (the first registered instance wins, mirroring DefaultActiveRoomsHolder). Rooms are never
 * evicted while the rail is alive; [release] and [releaseAll] are the only destroy paths.
 */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class DefaultRailRoomsPool : RailRoomsPool {
    private data class Entry(val room: JoinedRoom, var lastTouchedMs: Long)

    private val rooms = ConcurrentHashMap<SessionId, LinkedHashMap<RoomId, Entry>>()

    override fun register(room: JoinedRoom) {
        val roomsForSession = rooms.getOrPut(room.sessionId) { LinkedHashMap() }
        synchronized(roomsForSession) {
            if (roomsForSession.none { it.key == room.roomId }) {
                // We don't want to add the same room multiple times
                roomsForSession[room.roomId] = Entry(room, System.currentTimeMillis())
            } else {
                // Already warm: keep the existing instance (its timeline holds the replay cache)
                // and refresh recency.
                roomsForSession[room.roomId]?.lastTouchedMs = System.currentTimeMillis()
                Timber.d("RailRoomsPool: room ${room.roomId} already warm, keeping existing instance")
            }
        }
    }

    override fun get(sessionId: SessionId, roomId: RoomId): JoinedRoom? {
        val roomsForSession = rooms[sessionId] ?: return null
        return synchronized(roomsForSession) {
            roomsForSession[roomId]?.let { entry ->
                entry.lastTouchedMs = System.currentTimeMillis()
                entry.room
            }
        }
    }

    override fun isWarm(sessionId: SessionId, roomId: RoomId): Boolean {
        return get(sessionId, roomId) != null
    }

    override fun release(sessionId: SessionId, roomId: RoomId) {
        val roomsForSession = rooms[sessionId] ?: return
        val removed = synchronized(roomsForSession) { roomsForSession.remove(roomId) }
        if (removed != null) {
            Timber.d("RailRoomsPool: releasing room $roomId")
            removed.room.destroy()
        }
    }

    override fun releaseAll(sessionId: SessionId) {
        val roomsForSession = rooms.remove(sessionId) ?: return
        synchronized(roomsForSession) {
            for ((roomId, entry) in roomsForSession) {
                Timber.d("RailRoomsPool: releasing room $roomId at session teardown")
                entry.room.destroy()
            }
        }
    }

    override fun releaseUnreferenced(sessionId: SessionId, referencedRoomIds: Set<RoomId>) {
        val roomsForSession = rooms[sessionId] ?: return
        val toRelease = synchronized(roomsForSession) {
            roomsForSession.filterKeys { it !in referencedRoomIds }.keys.toList()
        }
        for (roomId in toRelease) {
            release(sessionId, roomId)
        }
    }

    private val composerHints = ConcurrentHashMap<SessionId, ConcurrentHashMap<RoomId, Int>>()

    override fun composerHeightHintPx(sessionId: SessionId, roomId: RoomId): Int? {
        return composerHints[sessionId]?.get(roomId)
    }

    override fun setComposerHeightHintPx(sessionId: SessionId, roomId: RoomId, heightPx: Int?) {
        val hints = composerHints.getOrPut(sessionId) { ConcurrentHashMap() }
        if (heightPx == null) {
            hints.remove(roomId)
        } else {
            hints[roomId] = heightPx
        }
    }
}