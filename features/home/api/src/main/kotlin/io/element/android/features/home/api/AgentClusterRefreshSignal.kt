/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.api

import kotlinx.coroutines.flow.SharedFlow

/**
 * Session-scope signal the Stoa invite flow uses to tell the agent-cluster index that `m.direct`
 * account data just changed and should be re-read.
 *
 * This exists because the index's old re-fetch trigger (a visible 2-member DM not covered by the
 * current snapshot) was circular: a freshly-created Stoa room only "looks like a DM" once `m.direct`
 * has been read, but that read is exactly what the trigger was waiting for. The invite flow — the
 * sole writer of `m.direct` — instead signals directly after a successful write, so the index
 * re-reads without needing the room to first pass a DM-shape check.
 */
interface AgentClusterRefreshSignal {
    /** Emits each time a re-read of `m.direct` is requested. */
    val refreshes: SharedFlow<Unit>

    /** Request the agent-cluster index to re-read `m.direct` account data. */
    fun requestRefresh()
}
