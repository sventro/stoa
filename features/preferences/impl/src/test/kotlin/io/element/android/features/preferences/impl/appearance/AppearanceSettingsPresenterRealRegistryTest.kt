/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.preferences.impl.appearance

import com.google.common.truth.Truth.assertThat
import io.element.android.libraries.androidutils.assets.AssetReader
import io.element.android.libraries.androidutils.json.DefaultJsonProvider
import io.element.android.libraries.appearance.impl.BundledStoaThemeRegistry
import io.element.android.libraries.featureflag.test.FakeFeatureFlagService
import io.element.android.libraries.preferences.test.InMemoryAppPreferencesStore
import io.element.android.tests.testutils.WarmUpRule
import io.element.android.tests.testutils.consumeItemsUntilPredicate
import io.element.android.tests.testutils.robolectric.RobolectricTest
import io.element.android.tests.testutils.test
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.robolectric.RuntimeEnvironment

/**
 * F4: the selected accent / message ids must be resolved through the same per-mode fallback the
 * mapper uses, so a swatch that has no side in the current mode (e.g. Catppuccin `green`, which is
 * dark-only) shows the id that actually renders rather than a chip with no selection ring.
 */
class AppearanceSettingsPresenterRealRegistryTest : RobolectricTest() {

    @get:Rule
    val warmUpRule = WarmUpRule()

    private val registry = BundledStoaThemeRegistry(
        assetReader = AssetReader(RuntimeEnvironment.getApplication()),
        jsonProvider = DefaultJsonProvider(),
    )

    @Test
    fun `a dark-only swatch selected in light mode shows the default accent id`() = runTest {
        val store = InMemoryAppPreferencesStore(
            appearanceTheme = "catppuccin-mocha",
            appearanceAccent = "green",
            appearanceMessageColor = "green",
        )
        AppearanceSettingsPresenter(
            appPreferencesStore = store,
            themeRegistry = registry,
            featureFlagService = FakeFeatureFlagService(),
            sessionCoroutineScope = this,
        ).test {
            val state = consumeItemsUntilPredicate { it.selectedTheme.id == "catppuccin-mocha" }.last()
            // green has no light side, so the mapper renders mauve (the default accent).
            assertThat(state.selectedAccentId).isEqualTo("mauve")
            // green has no light message pair either, so it resolves to the default bubble.
            assertThat(state.selectedMessageId).isEqualTo("default")
        }
    }
}
