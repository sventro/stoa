/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.services.appnavstate.test

import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.SessionId
import io.element.android.libraries.matrix.api.room.JoinedRoom
import io.element.android.services.appnavstate.api.RailRoomsPool

class FakeRailRoomsPool : RailRoomsPool {
    val registeredRooms = mutableListOf<JoinedRoom>()
    val releasedRooms = mutableListOf<RoomId>()
    val releasedSessions = mutableListOf<SessionId>()
    private val composerHints = mutableMapOf<Pair<SessionId, RoomId>, Int?>()

    override fun register(room: JoinedRoom) {
        if (registeredRooms.none { it.roomId == room.roomId && it.sessionId == room.sessionId }) {
            registeredRooms.add(room)
        }
    }

    override fun get(sessionId: SessionId, roomId: RoomId): JoinedRoom? {
        return registeredRooms.firstOrNull { it.sessionId == sessionId && it.roomId == roomId }
    }

    override fun isWarm(sessionId: SessionId, roomId: RoomId): Boolean {
        return get(sessionId, roomId) != null
    }

    override fun release(sessionId: SessionId, roomId: RoomId) {
        releasedRooms.add(roomId)
        registeredRooms.removeAll { it.sessionId == sessionId && it.roomId == roomId }
    }

    override fun releaseAll(sessionId: SessionId) {
        releasedSessions.add(sessionId)
        registeredRooms.removeAll { it.sessionId == sessionId }
    }

    override fun releaseUnreferenced(sessionId: SessionId, referencedRoomIds: Set<RoomId>) {
        registeredRooms
            .filter { it.sessionId == sessionId && it.roomId !in referencedRoomIds }
            .forEach { release(sessionId, it.roomId) }
    }

    override fun composerHeightHintPx(sessionId: SessionId, roomId: RoomId): Int? {
        return composerHints[sessionId to roomId]
    }

    override fun setComposerHeightHintPx(sessionId: SessionId, roomId: RoomId, heightPx: Int?) {
        composerHints[sessionId to roomId] = heightPx
    }
}