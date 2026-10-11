/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl.datasource

import dev.zacsweers.metro.ContributesBinding
import io.element.android.features.home.api.AgentClusterRefreshSignal
import io.element.android.libraries.di.SessionScope
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

/**
 * Default session-scope [AgentClusterRefreshSignal]. Requests are emitted on a [MutableSharedFlow]
 * with a single-slot buffer (DROP_OLDEST) so a signal fired before the index's collector is ready
 * is still delivered once, and a burst of signals cannot grow the buffer unboundedly.
 */
@ContributesBinding(SessionScope::class)
class DefaultAgentClusterRefreshSignal : AgentClusterRefreshSignal {
    private val _refreshes = MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    override val refreshes: SharedFlow<Unit> = _refreshes

    override fun requestRefresh() {
        _refreshes.tryEmit(Unit)
    }
}
