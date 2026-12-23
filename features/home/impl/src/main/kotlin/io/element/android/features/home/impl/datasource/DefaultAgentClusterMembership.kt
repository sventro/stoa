/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl.datasource

import dev.zacsweers.metro.ContributesBinding
import io.element.android.features.home.api.AgentClusterMembership
import io.element.android.libraries.di.SessionScope
import io.element.android.libraries.matrix.api.core.RoomId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Adapts the session's [AgentClusterIndex] to the cross-feature [AgentClusterMembership] contract,
 * so the message composer can gate the slash-command menu on real cluster membership without
 * depending on the home feature implementation.
 */
@ContributesBinding(SessionScope::class)
class DefaultAgentClusterMembership(
    private val agentClusterIndex: AgentClusterIndex,
) : AgentClusterMembership {
    override fun isClusterMember(roomId: RoomId): Flow<Boolean> =
        agentClusterIndex.clusters.map { clusters ->
            clusters.any { roomId in it.memberRoomIds }
        }

    override fun isClusterMemberSnapshot(roomId: RoomId): Boolean =
        agentClusterIndex.clusters.value.any { roomId in it.memberRoomIds }
}
