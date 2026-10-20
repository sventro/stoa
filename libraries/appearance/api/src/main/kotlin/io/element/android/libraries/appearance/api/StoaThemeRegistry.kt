/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.appearance.api

/** Read-only access to the bundled Stoa themes. */
interface StoaThemeRegistry {
    /** All bundled themes. */
    fun themes(): List<StoaTheme>

    /** The theme with [id], or `null` when it is not bundled (never throws). */
    fun byId(id: StoaThemeId): StoaTheme?
}
