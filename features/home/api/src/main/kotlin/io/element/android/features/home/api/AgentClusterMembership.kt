/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.api

import io.element.android.libraries.matrix.api.core.RoomId
import kotlinx.coroutines.flow.Flow

/**
 * Whether a room belongs to one of the user's agent clusters, exposed across feature boundaries the
 * way [RoomSummariesProvider] exposes the summary list. Consumed by the message composer to gate the
 * slash-command menu to agent-cluster rooms only (a human 1:1 DM shows nothing).
 */
interface AgentClusterMembership {
    /** Emits true once [roomId] is known to be a member of an agent cluster. */
    fun isClusterMember(roomId: RoomId): Flow<Boolean>

    /**
     * Synchronous current-value snapshot of [isClusterMember], for the first composition of a
     * screen: a collectAsState(initial = false) starts at false on every fresh composition, so
     * gated UI (the composer's command-menu button) vanished for a frame on each room switch
     * before the flow emitted.
     */
    fun isClusterMemberSnapshot(roomId: RoomId): Boolean
}
