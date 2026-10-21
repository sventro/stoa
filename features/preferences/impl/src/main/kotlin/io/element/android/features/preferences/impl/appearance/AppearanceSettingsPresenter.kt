/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.preferences.impl.appearance

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import dev.zacsweers.metro.Inject
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.theme.Theme
import io.element.android.compound.theme.mapToTheme
import io.element.android.libraries.appearance.api.StoaThemeId
import io.element.android.libraries.appearance.api.StoaThemeRegistry
import io.element.android.libraries.appearance.api.resolveAccentSwatchId
import io.element.android.libraries.appearance.api.resolveMessageSwatchId
import io.element.android.libraries.architecture.Presenter
import io.element.android.libraries.di.annotations.SessionCoroutineScope
import io.element.android.libraries.featureflag.api.FeatureFlagService
import io.element.android.libraries.featureflag.api.FeatureFlags
import io.element.android.libraries.preferences.api.store.AppPreferencesStore
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Drives the Appearance settings screen: the stored Mode preference (untouched by the theme's
 * single-mode coercion) and the three appearance preferences (theme / accent / message colour).
 *
 * Resolution of the selected ids mirrors [io.element.android.libraries.appearance.impl.DefaultStoaAppearanceProvider]
 * but stops at the id level: an unknown theme id resolves to the first bundled theme, and an
 * unknown swatch id resolves to the selected theme's default, so the screen never shows a
 * selection that isn't actually in effect.
 */
@Inject
class AppearanceSettingsPresenter(
    private val appPreferencesStore: AppPreferencesStore,
    private val themeRegistry: StoaThemeRegistry,
    private val featureFlagService: FeatureFlagService,
    @SessionCoroutineScope
    private val sessionCoroutineScope: CoroutineScope,
) : Presenter<AppearanceSettingsState> {
    @Composable
    override fun present(): AppearanceSettingsState {
        val isBlackThemeAllowed by remember {
            featureFlagService.isFeatureEnabledFlow(FeatureFlags.AllowBlackTheme)
        }.collectAsState(initial = false)

        val storedTheme by remember(isBlackThemeAllowed) {
            appPreferencesStore.getThemeFlow().mapToTheme(isBlackThemeAllowed)
        }.collectAsState(initial = Theme.System)

        val themeId by appPreferencesStore.getAppearanceThemeFlow().collectAsState(initial = null)
        val accentId by appPreferencesStore.getAppearanceAccentFlow().collectAsState(initial = null)
        val messageId by appPreferencesStore.getAppearanceMessageColorFlow().collectAsState(initial = null)

        val themes = remember { themeRegistry.themes().toImmutableList() }
        val selectedTheme = remember(themes, themeId) {
            themes.firstOrNull { it.id == themeId } ?: themes.first()
        }
        // F4: resolve the displayed selection through the same per-mode fallback the mapper uses,
        // so a swatch with no side in the current mode shows the id that actually renders. The
        // light/dark side comes from the applied theme (the same source the view filters with).
        val isLight = ElementTheme.isLightTheme
        val selectedAccentId = remember(selectedTheme, accentId, isLight) {
            resolveAccentSwatchId(selectedTheme, accentId, isLight)
        }
        val selectedMessageId = remember(selectedTheme, messageId, isLight) {
            resolveMessageSwatchId(selectedTheme, messageId, isLight)
        }

        val availableModeOptions = remember(isBlackThemeAllowed) {
            (if (isBlackThemeAllowed) {
                ThemeOption.entries
            } else {
                ThemeOption.entries.filterNot { it == ThemeOption.Black }
            }).toImmutableList()
        }

        val mode = remember(storedTheme) {
            when (storedTheme) {
                Theme.System -> ThemeOption.System
                Theme.Dark -> ThemeOption.Dark
                Theme.Black -> ThemeOption.Black
                Theme.Light -> ThemeOption.Light
            }
        }

        fun handleEvent(event: AppearanceSettingsEvent) {
            when (event) {
                is AppearanceSettingsEvent.SetMode -> sessionCoroutineScope.launch {
                    // Writes the STORED mode verbatim, never the single-mode-coerced theme.
                    appPreferencesStore.setTheme(
                        when (event.mode) {
                            ThemeOption.System -> Theme.System.name
                            ThemeOption.Dark -> Theme.Dark.name
                            ThemeOption.Black -> Theme.Black.name
                            ThemeOption.Light -> Theme.Light.name
                        },
                    )
                }
                is AppearanceSettingsEvent.SetTheme -> sessionCoroutineScope.launch {
                    val newTheme = themeRegistry.byId(StoaThemeId(event.themeId)) ?: return@launch
                    appPreferencesStore.setAppearanceTheme(event.themeId)
                    // A swatch scoped to the old theme may not exist in the new one; reset it to
                    // the new theme's default so the selection stays coherent (spec A6).
                    if (accentId != null && newTheme.swatches.none { it.id == accentId }) {
                        appPreferencesStore.setAppearanceAccent(newTheme.defaultAccentSwatch)
                    }
                    if (messageId != null && newTheme.swatches.none { it.id == messageId }) {
                        appPreferencesStore.setAppearanceMessageColor(newTheme.defaultMessageSwatch)
                    }
                }
                is AppearanceSettingsEvent.SetAccent -> sessionCoroutineScope.launch {
                    if (selectedTheme.swatches.any { it.id == event.accentId }) {
                        appPreferencesStore.setAppearanceAccent(event.accentId)
                    } else {
                        Timber.w("Ignoring unknown accent id '%s' for theme '%s'", event.accentId, selectedTheme.id)
                    }
                }
                is AppearanceSettingsEvent.SetMessageColor -> sessionCoroutineScope.launch {
                    if (selectedTheme.swatches.any { it.id == event.messageId }) {
                        appPreferencesStore.setAppearanceMessageColor(event.messageId)
                    } else {
                        Timber.w("Ignoring unknown message id '%s' for theme '%s'", event.messageId, selectedTheme.id)
                    }
                }
            }
        }

        return AppearanceSettingsState(
            mode = mode,
            availableModeOptions = availableModeOptions,
            themes = themes,
            selectedTheme = selectedTheme,
            selectedAccentId = selectedAccentId,
            selectedMessageId = selectedMessageId,
            eventSink = ::handleEvent,
        )
    }
}
