/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.messagecomposer

import io.element.android.features.home.api.AgentClusterMembership
import io.element.android.libraries.matrix.api.core.RoomId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeAgentClusterMembership(
    private val isMember: Boolean = false,
) : AgentClusterMembership {
    val membershipState = MutableStateFlow(isMember)

    override fun isClusterMember(roomId: RoomId): Flow<Boolean> = membershipState

    override fun isClusterMemberSnapshot(roomId: RoomId): Boolean = membershipState.value
}
