/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.preferences.impl.appearance

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.res.stringResource
import io.element.android.features.preferences.impl.R
import io.element.android.libraries.appearance.api.StoaTheme
import io.element.android.libraries.designsystem.components.preferences.DropdownOption
import kotlinx.collections.immutable.ImmutableList

/**
 * The resolved Appearance settings screen: the stored mode, the bundled themes, the selected
 * theme, and the resolved accent / message swatch ids that are actually in effect.
 */
data class AppearanceSettingsState(
    val mode: ThemeOption,
    val availableModeOptions: ImmutableList<ThemeOption>,
    val themes: ImmutableList<StoaTheme>,
    val selectedTheme: StoaTheme,
    val selectedAccentId: String,
    val selectedMessageId: String,
    val eventSink: (AppearanceSettingsEvent) -> Unit,
)

/**
 * The selectable mode options, mirroring the [io.element.android.compound.theme.Theme] enum.
 * Moved here from the preferences root screen, where it powered the now-relocated Mode dropdown.
 */
enum class ThemeOption : DropdownOption {
    System {
        @Composable
        @ReadOnlyComposable
        override fun getText(): String = stringResource(R.string.theme_system)
    },

    Light {
        @Composable
        @ReadOnlyComposable
        override fun getText(): String = stringResource(R.string.theme_light)
    },

    Dark {
        @Composable
        @ReadOnlyComposable
        override fun getText(): String = stringResource(R.string.theme_dark)
    },

    Black {
        @Composable
        @ReadOnlyComposable
        override fun getText(): String = stringResource(R.string.theme_black)
    },
}
