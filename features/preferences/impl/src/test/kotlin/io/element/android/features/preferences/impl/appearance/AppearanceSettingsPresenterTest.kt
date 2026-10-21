/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.preferences.impl.appearance

import com.google.common.truth.Truth.assertThat
import io.element.android.compound.theme.Theme
import io.element.android.libraries.appearance.api.BundledSwatch
import io.element.android.libraries.appearance.api.ColorHex
import io.element.android.libraries.appearance.api.MessagePair
import io.element.android.libraries.appearance.api.StoaTheme
import io.element.android.libraries.appearance.api.StoaThemeId
import io.element.android.libraries.appearance.api.StoaThemeRegistry
import io.element.android.libraries.appearance.api.SwatchSide
import io.element.android.libraries.appearance.api.ThemeModeAvailability
import io.element.android.libraries.featureflag.api.FeatureFlagService
import io.element.android.libraries.featureflag.api.FeatureFlags
import io.element.android.libraries.featureflag.test.FakeFeatureFlagService
import io.element.android.libraries.preferences.api.store.AppPreferencesStore
import io.element.android.libraries.preferences.test.InMemoryAppPreferencesStore
import io.element.android.tests.testutils.WarmUpRule
import io.element.android.tests.testutils.consumeItemsUntilPredicate
import io.element.android.tests.testutils.test
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

class AppearanceSettingsPresenterTest {
    @get:Rule
    val warmUpRule = WarmUpRule()

    @Test
    fun `present - initial state resolves the first theme`() = runTest {
        createPresenter().test {
            val state = awaitItem()
            assertThat(state.mode).isEqualTo(ThemeOption.System)
            assertThat(state.availableModeOptions).containsExactly(ThemeOption.System, ThemeOption.Light, ThemeOption.Dark).inOrder()
            assertThat(state.themes.map { it.id }).containsExactly("stoa", "one", "two").inOrder()
            assertThat(state.selectedTheme.id).isEqualTo("stoa")
            assertThat(state.selectedAccentId).isEqualTo("green")
            assertThat(state.selectedMessageId).isEqualTo("default")
        }
    }

    @Test
    fun `present - black theme option shown when the feature flag is enabled`() = runTest {
        createPresenter(
            featureFlagService = FakeFeatureFlagService().apply { setFeatureEnabled(FeatureFlags.AllowBlackTheme, true) },
        ).test {
            val state = consumeItemsUntilPredicate { it.availableModeOptions.contains(ThemeOption.Black) }.last()
            assertThat(state.availableModeOptions).isEqualTo(ThemeOption.entries.toImmutableList())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `present - the mode setter writes the stored mode, not the coerced one`() = runTest {
        val appPreferencesStore = InMemoryAppPreferencesStore()
        createPresenter(appPreferencesStore = appPreferencesStore).test {
            val state = awaitItem()
            state.eventSink(AppearanceSettingsEvent.SetMode(ThemeOption.Dark))
            consumeItemsUntilPredicate { it.mode == ThemeOption.Dark }
        }
        assertThat(appPreferencesStore.getThemeFlow().first()).isEqualTo(Theme.Dark.name)
    }

    @Test
    fun `present - theme selection resets stale accent and message ids`() = runTest {
        val appPreferencesStore = InMemoryAppPreferencesStore(
            appearanceTheme = "one",
            appearanceAccent = "magenta",
            appearanceMessageColor = "magenta",
        )
        createPresenter(appPreferencesStore = appPreferencesStore).test {
            val state = consumeItemsUntilPredicate { it.selectedTheme.id == "one" }.last()
            state.eventSink(AppearanceSettingsEvent.SetTheme("two"))
            consumeItemsUntilPredicate { it.selectedTheme.id == "two" }
            cancelAndIgnoreRemainingEvents()
        }
        assertThat(appPreferencesStore.getAppearanceThemeFlow().first()).isEqualTo("two")
        assertThat(appPreferencesStore.getAppearanceAccentFlow().first()).isEqualTo("blue")
        assertThat(appPreferencesStore.getAppearanceMessageColorFlow().first()).isEqualTo("default")
    }

    @Test
    fun `present - theme selection keeps accent and message ids that exist in the new theme`() = runTest {
        val appPreferencesStore = InMemoryAppPreferencesStore(
            appearanceTheme = "one",
            appearanceAccent = "blue",
            appearanceMessageColor = "blue",
        )
        createPresenter(appPreferencesStore = appPreferencesStore).test {
            val state = consumeItemsUntilPredicate { it.selectedTheme.id == "one" }.last()
            state.eventSink(AppearanceSettingsEvent.SetTheme("two"))
            consumeItemsUntilPredicate { it.selectedTheme.id == "two" }
            cancelAndIgnoreRemainingEvents()
        }
        assertThat(appPreferencesStore.getAppearanceAccentFlow().first()).isEqualTo("blue")
        assertThat(appPreferencesStore.getAppearanceMessageColorFlow().first()).isEqualTo("blue")
    }

    @Test
    fun `present - accent selection persists the key`() = runTest {
        val appPreferencesStore = InMemoryAppPreferencesStore(appearanceTheme = "one")
        createPresenter(appPreferencesStore = appPreferencesStore).test {
            val state = consumeItemsUntilPredicate { it.selectedTheme.id == "one" }.last()
            state.eventSink(AppearanceSettingsEvent.SetAccent("magenta"))
            consumeItemsUntilPredicate { it.selectedAccentId == "magenta" }
            cancelAndIgnoreRemainingEvents()
        }
        assertThat(appPreferencesStore.getAppearanceAccentFlow().first()).isEqualTo("magenta")
    }

    @Test
    fun `present - message selection persists the key`() = runTest {
        val appPreferencesStore = InMemoryAppPreferencesStore(appearanceTheme = "one")
        createPresenter(appPreferencesStore = appPreferencesStore).test {
            val state = consumeItemsUntilPredicate { it.selectedTheme.id == "one" }.last()
            state.eventSink(AppearanceSettingsEvent.SetMessageColor("default"))
            consumeItemsUntilPredicate { it.selectedMessageId == "default" }
            cancelAndIgnoreRemainingEvents()
        }
        assertThat(appPreferencesStore.getAppearanceMessageColorFlow().first()).isEqualTo("default")
    }

    @Test
    fun `present - an unknown accent id is ignored, not persisted`() = runTest {
        val appPreferencesStore = InMemoryAppPreferencesStore(appearanceTheme = "one")
        createPresenter(appPreferencesStore = appPreferencesStore).test {
            val state = consumeItemsUntilPredicate { it.selectedTheme.id == "one" }.last()
            state.eventSink(AppearanceSettingsEvent.SetAccent("nonexistent"))
            cancelAndIgnoreRemainingEvents()
        }
        assertThat(appPreferencesStore.getAppearanceAccentFlow().first()).isNull()
    }

    @Test
    fun `present - an unknown theme id resolves to the first theme without crashing`() = runTest {
        val appPreferencesStore = InMemoryAppPreferencesStore(appearanceTheme = "not-a-theme")
        createPresenter(appPreferencesStore = appPreferencesStore).test {
            val state = consumeItemsUntilPredicate { it.selectedTheme.id == "stoa" }.last()
            assertThat(state.selectedAccentId).isEqualTo("green")
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun CoroutineScope.createPresenter(
        appPreferencesStore: AppPreferencesStore = InMemoryAppPreferencesStore(),
        featureFlagService: FeatureFlagService = FakeFeatureFlagService(),
        registry: StoaThemeRegistry = FakeStoaThemeRegistry(listOf(stoaTheme, oneTheme, twoTheme)),
    ) = AppearanceSettingsPresenter(
        appPreferencesStore = appPreferencesStore,
        themeRegistry = registry,
        featureFlagService = featureFlagService,
        sessionCoroutineScope = this,
    )
}

private class FakeStoaThemeRegistry(private val themes: List<StoaTheme>) : StoaThemeRegistry {
    override fun themes(): List<StoaTheme> = themes

    override fun byId(id: StoaThemeId): StoaTheme? = themes.firstOrNull { it.id == id.value }
}

private val stoaTheme = aTestTheme("stoa", listOf("default", "green"), "green")
private val oneTheme = aTestTheme("one", listOf("default", "blue", "magenta"), "blue")
private val twoTheme = aTestTheme("two", listOf("default", "blue"), "blue")

private fun aTestTheme(
    id: String,
    swatchIds: List<String>,
    defaultAccent: String,
    defaultMessage: String = "default",
    modeAvailability: ThemeModeAvailability = ThemeModeAvailability.Dual,
): StoaTheme = StoaTheme(
    id = id,
    name = id,
    author = "test",
    modeAvailability = modeAvailability,
    defaultAccentSwatch = defaultAccent,
    defaultMessageSwatch = defaultMessage,
    swatches = swatchIds.map { sid ->
        // Give every swatch a light and dark side so the per-mode fallback (F4) can resolve
        // them; the `default` swatch carries no accent, matching the real bundles.
        val isDefault = sid == "default"
        BundledSwatch(
            id = sid,
            name = sid,
            light = SwatchSide(
                accent = if (isDefault) null else ColorHex.parse("#4078f2"),
                message = MessagePair(ColorHex.parse("#e1e6ec"), ColorHex.parse("#1b1d22")),
            ),
            dark = SwatchSide(
                accent = if (isDefault) null else ColorHex.parse("#61afef"),
                message = MessagePair(ColorHex.parse("#323539"), ColorHex.parse("#ebeef2")),
            ),
        )
    },
)
