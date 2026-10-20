/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.appearance.impl

import com.google.common.truth.Truth.assertThat
import io.element.android.libraries.androidutils.assets.AssetReader
import io.element.android.libraries.androidutils.json.DefaultJsonProvider
import io.element.android.libraries.appearance.api.StoaThemeId
import io.element.android.tests.testutils.robolectric.RobolectricTest
import org.junit.Test
import org.robolectric.RuntimeEnvironment

class BundledStoaThemeRegistryTest : RobolectricTest() {

    private val registry = BundledStoaThemeRegistry(
        assetReader = AssetReader(RuntimeEnvironment.getApplication()),
        jsonProvider = DefaultJsonProvider(),
    )

    @Test
    fun `all four themes are present`() {
        assertThat(registry.themes().map { it.id }).containsExactly(
            "stoa",
            "github-dark-colorblind",
            "catppuccin-mocha",
            "one-dark-pro",
        )
    }

    @Test
    fun `swatch counts match the palette`() {
        val byId = registry.themes().associateBy { it.id }
        assertThat(byId.getValue("stoa").swatches).hasSize(2)
        assertThat(byId.getValue("github-dark-colorblind").swatches).hasSize(7)
        assertThat(byId.getValue("catppuccin-mocha").swatches).hasSize(8)
        assertThat(byId.getValue("one-dark-pro").swatches).hasSize(7)
    }

    @Test
    fun `every bundle deserialises with the expected identity fields`() {
        for (theme in registry.themes()) {
            assertThat(theme.name).isNotEmpty()
            assertThat(theme.author).isNotEmpty()
            assertThat(theme.defaultAccentSwatch).isNotEmpty()
            assertThat(theme.defaultMessageSwatch).isNotEmpty()
            assertThat(theme.swatches).isNotEmpty()
        }
    }

    @Test
    fun `unknown id returns null and never throws`() {
        assertThat(registry.byId(StoaThemeId("nonexistent"))).isNull()
    }
}
