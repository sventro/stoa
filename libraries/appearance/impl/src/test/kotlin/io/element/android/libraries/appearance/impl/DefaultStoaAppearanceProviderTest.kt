/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.appearance.impl

import com.google.common.truth.Truth.assertThat
import io.element.android.compound.tokens.generated.compoundColorsDark
import io.element.android.compound.tokens.generated.compoundColorsLight
import io.element.android.libraries.androidutils.assets.AssetReader
import io.element.android.libraries.androidutils.json.DefaultJsonProvider
import io.element.android.libraries.preferences.api.store.AppPreferencesStore
import io.element.android.tests.testutils.robolectric.RobolectricTest
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.robolectric.RuntimeEnvironment

class DefaultStoaAppearanceProviderTest : RobolectricTest() {

    private val registry = BundledStoaThemeRegistry(
        assetReader = AssetReader(RuntimeEnvironment.getApplication()),
        jsonProvider = DefaultJsonProvider(),
    )

    @Test
    fun `unknown theme id falls back to the default theme without crashing`() = runTest {
        val store = mockk<AppPreferencesStore> {
            every { getAppearanceThemeFlow() } returns flowOf("nonexistent")
            every { getAppearanceAccentFlow() } returns flowOf(null)
            every { getAppearanceMessageColorFlow() } returns flowOf(null)
        }
        val appearance = DefaultStoaAppearanceProvider(store, registry).appearance().first()
        assertThat(appearance.theme.id).isEqualTo("stoa")
    }

    @Test
    fun `stale swatch ids fall back to the theme defaults`() = runTest {
        val store = mockk<AppPreferencesStore> {
            every { getAppearanceThemeFlow() } returns flowOf("stoa")
            every { getAppearanceAccentFlow() } returns flowOf("stale-accent")
            every { getAppearanceMessageColorFlow() } returns flowOf("stale-message")
        }
        val appearance = DefaultStoaAppearanceProvider(store, registry).appearance().first()
        assertThat(appearance.accentSwatch.id).isEqualTo("green")
        assertThat(appearance.messageSwatch.id).isEqualTo("default")
    }

    @Test
    fun `absent preferences resolve the identity theme bit-for-bit`() = runTest {
        val store = mockk<AppPreferencesStore> {
            every { getAppearanceThemeFlow() } returns flowOf(null)
            every { getAppearanceAccentFlow() } returns flowOf(null)
            every { getAppearanceMessageColorFlow() } returns flowOf(null)
        }
        val appearance = DefaultStoaAppearanceProvider(store, registry).appearance().first()
        assertThat(appearance.theme.id).isEqualTo("stoa")
        assertThat(appearance.colors.light).isEqualTo(compoundColorsLight)
        assertThat(appearance.colors.dark).isEqualTo(compoundColorsDark)
    }
}
