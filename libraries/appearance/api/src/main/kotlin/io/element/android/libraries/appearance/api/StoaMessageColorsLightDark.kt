/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.appearance.api

import androidx.compose.ui.graphics.Color

/**
 * The own-message bubble background + foreground pair, per mode.
 *
 * Consumed in Phase 2 by `ColorAliases` via `LocalStoaMessageColors`; the two values are a
 * curated pair, contrast-gated at >= 4.5:1 (B6) so a saturated bubble stays readable.
 */
data class StoaMessageColorsLightDark(
    val fromMeLight: Color,
    val onFromMeLight: Color,
    val fromMeDark: Color,
    val onFromMeDark: Color,
)
