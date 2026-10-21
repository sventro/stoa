/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.appearance.impl

import androidx.compose.ui.graphics.Color
import com.google.common.truth.Truth.assertThat
import io.element.android.compound.tokens.generated.compoundColorsDark
import io.element.android.compound.tokens.generated.compoundColorsLight
import io.element.android.libraries.androidutils.assets.AssetReader
import io.element.android.libraries.androidutils.json.DefaultJsonProvider
import io.element.android.libraries.appearance.api.BundledTheme
import io.element.android.libraries.appearance.api.contrastRatio
import io.element.android.libraries.appearance.api.resolveRamp
import io.element.android.tests.testutils.robolectric.RobolectricTest
import org.junit.Test
import org.robolectric.RuntimeEnvironment

/**
 * B6 "verified readable" gates, run over the real bundled assets (the fixtures are the assets
 * themselves). A failing swatch fails the build. The identity theme reads its canvas and
 * text-primary from the untouched Compound colours, since its bundle carries no surface palette.
 */
class ContrastGateTest : RobolectricTest() {

    private val registry = BundledStoaThemeRegistry(
        assetReader = AssetReader(RuntimeEnvironment.getApplication()),
        jsonProvider = DefaultJsonProvider(),
    )

    @Test
    fun `every swatch side passes the B6 gates`() {
        for (theme in registry.themes()) {
            val lightCanvas = canvas(theme, isLight = true)
            val darkCanvas = canvas(theme, isLight = false)
            val lightText = textPrimary(theme, isLight = true)
            val darkText = textPrimary(theme, isLight = false)

            for (swatch in theme.swatches) {
                // accent >= 3:1 vs canvas
                swatch.light?.accent?.let { assertThat(contrastRatio(it.toColor(), lightCanvas)).isAtLeast(3.0f) }
                swatch.dark?.accent?.let { assertThat(contrastRatio(it.toColor(), darkCanvas)).isAtLeast(3.0f) }
                // message fg >= 4.5:1 vs message bg
                swatch.light?.message?.let { assertThat(contrastRatio(it.fg.toColor(), it.bg.toColor())).isAtLeast(4.5f) }
                swatch.dark?.message?.let { assertThat(contrastRatio(it.fg.toColor(), it.bg.toColor())).isAtLeast(4.5f) }
                // textPrimary >= 4.5:1 vs message bg
                swatch.light?.message?.let { assertThat(contrastRatio(lightText, it.bg.toColor())).isAtLeast(4.5f) }
                swatch.dark?.message?.let { assertThat(contrastRatio(darkText, it.bg.toColor())).isAtLeast(4.5f) }
            }

            // textPrimary >= 4.5:1 vs background (canvas)
            assertThat(contrastRatio(lightText, lightCanvas)).isAtLeast(4.5f)
            assertThat(contrastRatio(darkText, darkCanvas)).isAtLeast(4.5f)

            // primaryForeground >= 4.5:1 vs primary (surfaces only; identity theme N/A)
            theme.light?.surfaces?.let { assertThat(contrastRatio(it.primaryForeground.toColor(), it.primary.toColor())).isAtLeast(4.5f) }
            theme.dark?.surfaces?.let { assertThat(contrastRatio(it.primaryForeground.toColor(), it.primary.toColor())).isAtLeast(4.5f) }
        }
    }

    @Test
    fun `derived accent fields keep 3 to 1 against the canvas`() {
        for (theme in registry.themes()) {
            for (isLight in listOf(true, false)) {
                for (sw in theme.swatches) {
                    val side = (if (isLight) sw.light else sw.dark) ?: continue
                    val canvas = canvas(theme, isLight)
                    if (side.accent == null) continue
                    val ramp = resolveRamp(side, canvas, isLight)
                    assertThat(contrastRatio(ramp.iconAccentTertiary, canvas))
                        .isAtLeast(3.0f)
                    assertThat(contrastRatio(ramp.textBadgeAccent, canvas))
                        .isAtLeast(3.0f)
                }
            }
        }
    }

    @Test
    fun `link clears 4 point 5 to 1 against the message background`() {
        for (theme in registry.themes()) {
            theme.light?.let { mode ->
                val link = mode.link?.toColor() ?: mode.surfaces.primary.toColor()
                for (sw in theme.swatches) {
                    sw.light?.message?.let { assertThat(contrastRatio(link, it.bg.toColor())).isAtLeast(4.5f) }
                }
            }
            theme.dark?.let { mode ->
                val link = mode.link?.toColor() ?: mode.surfaces.primary.toColor()
                for (sw in theme.swatches) {
                    sw.dark?.message?.let { assertThat(contrastRatio(link, it.bg.toColor())).isAtLeast(4.5f) }
                }
            }
        }
    }

    @Test
    fun `message foreground clears 4 point 5 to 1 against the incoming bubble background`() {
        // messageFromOtherBackground (ColorAliases.kt): LightColorTokens.colorGray300 / DarkColorTokens.colorGray400.
        val otherLightBg = Color(0xFFF0F2F5)
        val otherDarkBg = Color(0xFF26282D)
        for (theme in registry.themes()) {
            for (sw in theme.swatches) {
                sw.light?.message?.let { assertThat(contrastRatio(it.fg.toColor(), otherLightBg)).isAtLeast(4.5f) }
                sw.dark?.message?.let { assertThat(contrastRatio(it.fg.toColor(), otherDarkBg)).isAtLeast(4.5f) }
            }
        }
    }

    private fun canvas(theme: BundledTheme, isLight: Boolean): Color = if (isLight) {
        theme.light?.surfaces?.background?.toColor() ?: compoundColorsLight.bgCanvasDefault
    } else {
        theme.dark?.surfaces?.background?.toColor() ?: compoundColorsDark.bgCanvasDefault
    }

    private fun textPrimary(theme: BundledTheme, isLight: Boolean): Color = if (isLight) {
        theme.light?.surfaces?.foreground?.toColor() ?: compoundColorsLight.textPrimary
    } else {
        theme.dark?.surfaces?.foreground?.toColor() ?: compoundColorsDark.textPrimary
    }
}
