/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.appearance.impl

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import io.element.android.compound.theme.Theme
import io.element.android.libraries.appearance.api.BundledSwatch
import io.element.android.libraries.appearance.api.StoaAppearance
import io.element.android.libraries.appearance.api.StoaAppearanceProvider
import io.element.android.libraries.appearance.api.StoaSwatchId
import io.element.android.libraries.appearance.api.StoaTheme
import io.element.android.libraries.appearance.api.StoaThemeId
import io.element.android.libraries.appearance.api.StoaThemeRegistry
import io.element.android.libraries.appearance.api.effectiveTheme
import io.element.android.libraries.appearance.api.mapTheme
import io.element.android.libraries.appearance.api.resolveMessageColors
import io.element.android.libraries.preferences.api.store.AppPreferencesStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import timber.log.Timber

private const val DEFAULT_THEME_ID = "stoa"

/**
 * Combines the three appearance preferences with the registry into a single resolved
 * [StoaAppearance] flow.
 *
 * Unknown or stale ids (a theme that is no longer bundled, a swatch that is no longer offered)
 * fall back to the theme's defaults and log via Timber, with no write-back — absent keys are the
 * migration (spec A5).
 *
 * App-scoped, mirroring [AppPreferencesStore]'s `@ContributesBinding(AppScope::class)` scope:
 * the provider feeds `MainActivity`, not a session.
 */
@ContributesBinding(AppScope::class)
class DefaultStoaAppearanceProvider(
    private val appPreferencesStore: AppPreferencesStore,
    private val registry: StoaThemeRegistry,
) : StoaAppearanceProvider {

    override fun appearance(): Flow<StoaAppearance> = combine(
        appPreferencesStore.getAppearanceThemeFlow(),
        appPreferencesStore.getAppearanceAccentFlow(),
        appPreferencesStore.getAppearanceMessageColorFlow(),
    ) { themeId, accentId, messageId ->
        resolve(themeId, accentId, messageId)
    }

    override fun effectiveThemeFlow(): Flow<Theme> = combine(
        appPreferencesStore.getThemeFlow(),
        appearance(),
    ) { stored, resolved ->
        val theme = when (stored) {
            null -> Theme.System
            else -> Theme.valueOf(stored)
        }
        effectiveTheme(theme, resolved.modeAvailability)
    }

    private fun resolve(themeId: String?, accentId: String?, messageId: String?): StoaAppearance {
        val theme = resolveTheme(themeId)
        val accent = resolveSwatch(theme, accentId, theme.defaultAccentSwatch, "accent")
        val message = resolveSwatch(theme, messageId, theme.defaultMessageSwatch, "message")
        return StoaAppearance(
            theme = theme,
            accentSwatch = accent,
            messageSwatch = message,
            colors = mapTheme(theme, StoaSwatchId(accent.id)),
            messageColors = resolveMessageColors(theme, StoaSwatchId(message.id)),
            modeAvailability = theme.modeAvailability,
        )
    }

    private fun resolveTheme(themeId: String?): StoaTheme {
        if (themeId != null) {
            registry.byId(StoaThemeId(themeId))?.let { return it }
            Timber.w("Unknown Stoa theme id '%s'; falling back to the default theme", themeId)
        }
        return registry.byId(StoaThemeId(DEFAULT_THEME_ID))
            ?: registry.themes().firstOrNull()
            ?: error("No bundled Stoa themes available")
    }

    private fun resolveSwatch(theme: StoaTheme, id: String?, defaultId: String, kind: String): BundledSwatch {
        val swatch = id?.let { sid -> theme.swatches.firstOrNull { it.id == sid } }
        if (swatch == null) {
            if (id != null) {
                Timber.w("Unknown Stoa %s swatch id '%s' for theme '%s'; falling back to default", kind, id, theme.id)
            }
            return theme.swatches.firstOrNull { it.id == defaultId } ?: theme.swatches.first()
        }
        return swatch
    }
}
