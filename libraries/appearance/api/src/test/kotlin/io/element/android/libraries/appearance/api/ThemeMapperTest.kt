/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.appearance.api

import androidx.compose.ui.graphics.Color
import com.google.common.truth.Truth.assertThat
import io.element.android.compound.theme.Theme
import io.element.android.compound.tokens.generated.compoundColorsDark
import io.element.android.compound.tokens.generated.compoundColorsLight
import org.junit.Test

class ThemeMapperTest {

    @Test
    fun `effectiveTheme dual passes through`() {
        assertThat(effectiveTheme(Theme.System, ThemeModeAvailability.Dual)).isEqualTo(Theme.System)
        assertThat(effectiveTheme(Theme.Dark, ThemeModeAvailability.Dual)).isEqualTo(Theme.Dark)
        assertThat(effectiveTheme(Theme.Light, ThemeModeAvailability.Dual)).isEqualTo(Theme.Light)
    }

    @Test
    fun `effectiveTheme single dark forces dark`() {
        assertThat(effectiveTheme(Theme.System, ThemeModeAvailability.SingleDark)).isEqualTo(Theme.Dark)
        assertThat(effectiveTheme(Theme.Black, ThemeModeAvailability.SingleDark)).isEqualTo(Theme.Dark)
        assertThat(effectiveTheme(Theme.Light, ThemeModeAvailability.SingleDark)).isEqualTo(Theme.Dark)
    }

    @Test
    fun `effectiveTheme single light forces light`() {
        assertThat(effectiveTheme(Theme.System, ThemeModeAvailability.SingleLight)).isEqualTo(Theme.Light)
        assertThat(effectiveTheme(Theme.Dark, ThemeModeAvailability.SingleLight)).isEqualTo(Theme.Light)
    }

    @Test
    fun `identity theme returns compound colours`() {
        val theme = BundledTheme(
            id = "stoa",
            name = "Stoa",
            author = "Element",
            modeAvailability = ThemeModeAvailability.Dual,
            light = null,
            dark = null,
            swatches = listOf(
                BundledSwatch("default", "Default"),
                BundledSwatch(
                    "green",
                    "Green",
                    light = SwatchSide(accent = ColorHex(Color(0, 122, 97))),
                    dark = SwatchSide(accent = ColorHex(Color(18, 154, 120))),
                ),
            ),
            defaultAccentSwatch = "green",
            defaultMessageSwatch = "default",
        )
        val resolved = mapTheme(theme, StoaSwatchId("green"))
        assertThat(resolved.light).isEqualTo(compoundColorsLight)
        assertThat(resolved.dark).isEqualTo(compoundColorsDark)
    }

    @Test
    fun `resolveRamp applies overrides and derives the rest`() {
        val side = SwatchSide(
            accent = ColorHex(Color(0, 122, 97)),
            rampOverrides = mapOf(
                "bgAccentRest" to ColorHex(Color(1, 2, 3)),
                "textActionAccent" to ColorHex(Color(4, 5, 6)),
            ),
        )
        val ramp = resolveRamp(side, Color.White, isLight = true)
        assertThat(ramp.bgAccentRest).isEqualTo(Color(1, 2, 3))
        assertThat(ramp.textActionAccent).isEqualTo(Color(4, 5, 6))
        // Unpinned fields derive from the accent (rest defaults to the accent hue).
        assertThat(ramp.iconAccentPrimary).isEqualTo(Color(0, 122, 97))
        assertThat(ramp.bgAccentHovered).isNotEqualTo(ramp.bgAccentRest)
    }
}
