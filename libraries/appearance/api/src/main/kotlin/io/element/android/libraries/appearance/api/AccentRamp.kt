/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.appearance.api

import androidx.compose.ui.graphics.Color

/**
 * The 22 accent-family fields of a [io.element.android.compound.tokens.generated.SemanticColors],
 * produced by [resolveRamp] (either derived from a single curated accent, or pinned via
 * `rampOverrides`).
 */
data class AccentRamp(
    val bgAccentHovered: Color,
    val bgAccentPressed: Color,
    val bgAccentRest: Color,
    val bgAccentSelected: Color,
    val bgAccentSubtle: Color,
    val bgBadgeAccent: Color,
    val borderAccentPrimary: Color,
    val borderAccentSubtle: Color,
    val gradientActionStop1: Color,
    val gradientActionStop2: Color,
    val gradientActionStop3: Color,
    val gradientActionStop4: Color,
    val gradientSubtleStop1: Color,
    val gradientSubtleStop2: Color,
    val gradientSubtleStop3: Color,
    val gradientSubtleStop4: Color,
    val gradientSubtleStop5: Color,
    val gradientSubtleStop6: Color,
    val iconAccentPrimary: Color,
    val iconAccentTertiary: Color,
    val textActionAccent: Color,
    val textBadgeAccent: Color,
)
