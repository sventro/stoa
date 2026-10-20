/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.appearance.api

import io.element.android.compound.colors.SemanticColorsLightDark

/**
 * The resolved appearance selection for the current preferences: which theme is active, which
 * accent and message swatches were resolved (after any fallback), and the derived colour pairs.
 */
data class StoaAppearance(
    val theme: StoaTheme,
    val accentSwatch: BundledSwatch,
    val messageSwatch: BundledSwatch,
    val colors: SemanticColorsLightDark,
    val messageColors: StoaMessageColorsLightDark,
    val modeAvailability: ThemeModeAvailability,
)
