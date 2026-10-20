/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.appearance.api

import kotlinx.coroutines.flow.Flow

/**
 * Emits the resolved appearance whenever a preference changes.
 *
 * App-scoped: it feeds `MainActivity` (and, in Phase 2, `DefaultEnterpriseService`), so it must
 * be a singleton at [dev.zacsweers.metro.AppScope], not per-session.
 */
interface StoaAppearanceProvider {
    fun appearance(): Flow<StoaAppearance>
}
