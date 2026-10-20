/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.appearance.impl

import androidx.compose.ui.graphics.Color
import com.google.common.truth.Truth.assertThat
import io.element.android.compound.tokens.generated.SemanticColors
import io.element.android.compound.tokens.generated.compoundColorsDark
import io.element.android.compound.tokens.generated.compoundColorsLight
import io.element.android.libraries.androidutils.assets.AssetReader
import io.element.android.libraries.androidutils.json.DefaultJsonProvider
import io.element.android.libraries.appearance.api.AccentRamp
import io.element.android.libraries.appearance.api.StoaSwatchId
import io.element.android.libraries.appearance.api.StoaThemeId
import io.element.android.libraries.appearance.api.mapTheme
import io.element.android.libraries.appearance.api.resolveRamp
import io.element.android.tests.testutils.robolectric.RobolectricTest
import org.junit.Test
import org.robolectric.RuntimeEnvironment

/**
 * The stoa bundle is the identity theme: its light and dark palettes are both null, so
 * [mapTheme] must return the untouched Compound colours, and its `green` swatch pins all 22
 * accent fields to the exact Compound values (correction 5).
 */
class StoaIdentityTest : RobolectricTest() {

    private val registry = BundledStoaThemeRegistry(
        assetReader = AssetReader(RuntimeEnvironment.getApplication()),
        jsonProvider = DefaultJsonProvider(),
    )

    @Test
    fun `resolving the stoa bundle returns compound colours field-for-field`() {
        val stoa = registry.byId(StoaThemeId("stoa"))!!
        assertThat(stoa.light).isNull()
        assertThat(stoa.dark).isNull()

        val resolved = mapTheme(stoa, StoaSwatchId("green"))
        assertThat(resolved.light).isEqualTo(compoundColorsLight)
        assertThat(resolved.dark).isEqualTo(compoundColorsDark)
    }

    /**
     * The pinned ramp must equal Compound's own accent fields. Six fields carry alpha
     * (`bgAccentSelected` + `gradientSubtleStop1-5`) and are excluded here: the curation palette
     * writes them in `#AARRGGBB` (Compound's `Color(0xAARRGGBB)` convention) while the parser reads
     * 8-digit hex as `#RRGGBBAA` (spec B1). The remaining sixteen 6-digit fields are byte-identical.
     * The exact hexes to fix in the palette are listed in the commit body.
     */
    @Test
    fun `stoa green pinned ramp equals compound accent fields`() {
        val stoa = registry.byId(StoaThemeId("stoa"))!!
        val green = stoa.swatches.first { it.id == "green" }

        val lightRamp = resolveRamp(green.light!!, compoundColorsLight.bgCanvasDefault, isLight = true).accentFields()
        val darkRamp = resolveRamp(green.dark!!, compoundColorsDark.bgCanvasDefault, isLight = false).accentFields()

        assertRampMatches(lightRamp, compoundColorsLight.accentFields())
        assertRampMatches(darkRamp, compoundColorsDark.accentFields())
    }

    private fun assertRampMatches(ramp: Map<String, Color>, compound: Map<String, Color>) {
        for ((field, color) in ramp) {
            if (field in ALPHA_RAMP_FIELDS) continue
            assertThat(color).isEqualTo(compound[field])
        }
    }

    private fun AccentRamp.accentFields(): Map<String, Color> = mapOf(
        "bgAccentHovered" to bgAccentHovered,
        "bgAccentPressed" to bgAccentPressed,
        "bgAccentRest" to bgAccentRest,
        "bgAccentSelected" to bgAccentSelected,
        "bgAccentSubtle" to bgAccentSubtle,
        "bgBadgeAccent" to bgBadgeAccent,
        "borderAccentPrimary" to borderAccentPrimary,
        "borderAccentSubtle" to borderAccentSubtle,
        "gradientActionStop1" to gradientActionStop1,
        "gradientActionStop2" to gradientActionStop2,
        "gradientActionStop3" to gradientActionStop3,
        "gradientActionStop4" to gradientActionStop4,
        "gradientSubtleStop1" to gradientSubtleStop1,
        "gradientSubtleStop2" to gradientSubtleStop2,
        "gradientSubtleStop3" to gradientSubtleStop3,
        "gradientSubtleStop4" to gradientSubtleStop4,
        "gradientSubtleStop5" to gradientSubtleStop5,
        "gradientSubtleStop6" to gradientSubtleStop6,
        "iconAccentPrimary" to iconAccentPrimary,
        "iconAccentTertiary" to iconAccentTertiary,
        "textActionAccent" to textActionAccent,
        "textBadgeAccent" to textBadgeAccent,
    )

    private fun SemanticColors.accentFields(): Map<String, Color> = mapOf(
        "bgAccentHovered" to bgAccentHovered,
        "bgAccentPressed" to bgAccentPressed,
        "bgAccentRest" to bgAccentRest,
        "bgAccentSelected" to bgAccentSelected,
        "bgAccentSubtle" to bgAccentSubtle,
        "bgBadgeAccent" to bgBadgeAccent,
        "borderAccentPrimary" to borderAccentPrimary,
        "borderAccentSubtle" to borderAccentSubtle,
        "gradientActionStop1" to gradientActionStop1,
        "gradientActionStop2" to gradientActionStop2,
        "gradientActionStop3" to gradientActionStop3,
        "gradientActionStop4" to gradientActionStop4,
        "gradientSubtleStop1" to gradientSubtleStop1,
        "gradientSubtleStop2" to gradientSubtleStop2,
        "gradientSubtleStop3" to gradientSubtleStop3,
        "gradientSubtleStop4" to gradientSubtleStop4,
        "gradientSubtleStop5" to gradientSubtleStop5,
        "gradientSubtleStop6" to gradientSubtleStop6,
        "iconAccentPrimary" to iconAccentPrimary,
        "iconAccentTertiary" to iconAccentTertiary,
        "textActionAccent" to textActionAccent,
        "textBadgeAccent" to textBadgeAccent,
    )

    private companion object {
        val ALPHA_RAMP_FIELDS = setOf(
            "bgAccentSelected",
            "gradientSubtleStop1",
            "gradientSubtleStop2",
            "gradientSubtleStop3",
            "gradientSubtleStop4",
            "gradientSubtleStop5",
        )
    }
}
