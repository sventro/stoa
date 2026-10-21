/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.preferences.impl.appearance

import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import io.element.android.libraries.appearance.api.BundledSwatch
import io.element.android.libraries.appearance.api.ColorHex
import io.element.android.libraries.appearance.api.MessagePair
import io.element.android.libraries.appearance.api.StoaTheme
import io.element.android.libraries.appearance.api.SwatchSide
import io.element.android.libraries.appearance.api.ThemeModeAvailability
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * Preview states for the Appearance screen. The four launch themes are built inline from the
 * palette's dark-side values so the previews render without an Android asset context; the real
 * bundles (with per-mode light/dark palettes) are loaded at runtime by the registry.
 */
open class AppearanceSettingsStatePreviewParam : PreviewParameterProvider<AppearanceSettingsState> {
    override val values: Sequence<AppearanceSettingsState>
        get() = sequenceOf(aAppearanceSettingsState())
}

fun aAppearanceSettingsState(
    mode: ThemeOption = ThemeOption.System,
    availableModeOptions: List<ThemeOption> = ThemeOption.entries.filterNot { it == ThemeOption.Black },
    themes: List<StoaTheme> = previewThemes,
    selectedTheme: StoaTheme = themes.first(),
    selectedAccentId: String = selectedTheme.defaultAccentSwatch,
    selectedMessageId: String = selectedTheme.defaultMessageSwatch,
    eventSink: (AppearanceSettingsEvent) -> Unit = {},
) = AppearanceSettingsState(
    mode = mode,
    availableModeOptions = availableModeOptions.toImmutableList(),
    themes = themes.toImmutableList(),
    selectedTheme = selectedTheme,
    selectedAccentId = selectedAccentId,
    selectedMessageId = selectedMessageId,
    eventSink = eventSink,
)

fun aCatppuccinAppearanceState() = aAppearanceSettingsState(
    selectedTheme = previewThemeById("catppuccin-mocha"),
    selectedAccentId = "mauve",
    selectedMessageId = "default",
)

private val previewThemes: List<StoaTheme> = listOf(
    aTheme(
        id = "stoa",
        name = "Stoa",
        author = "Element",
        modeAvailability = ThemeModeAvailability.Dual,
        defaultAccentSwatch = "green",
        defaultBg = "#323539",
        defaultFg = "#ebeef2",
        accents = listOf(accent("green", "Green", "#129a78", "#002e1b", "#72d5ae")),
    ),
    aTheme(
        id = "github-dark-colorblind",
        name = "GitHub Dark Colorblind",
        author = "GitHub (primer/github-vscode-theme)",
        modeAvailability = ThemeModeAvailability.Dual,
        defaultAccentSwatch = "blue",
        defaultBg = "#21262d",
        defaultFg = "#e6edf3",
        accents = listOf(
            accent("blue", "Blue", "#2f81f7", "#0e1b2e", "#79c0ff"),
            accent("red", "Red", "#ff7b72", "#1e1315", "#ffa198"),
            accent("green", "Green", "#3fb950", "#0d1c12", "#56d364"),
            accent("yellow", "Yellow", "#d29922", "#1e1a0d", "#e3b341"),
            accent("magenta", "Magenta", "#bc8cff", "#1a1226", "#d2a8ff"),
            accent("cyan", "Cyan", "#39c5cf", "#0b1c1f", "#56d4dd"),
        ),
    ),
    aTheme(
        id = "catppuccin-mocha",
        name = "Catppuccin Mocha",
        author = "Catppuccin",
        modeAvailability = ThemeModeAvailability.Dual,
        defaultAccentSwatch = "mauve",
        defaultBg = "#313244",
        defaultFg = "#cdd6f4",
        accents = listOf(
            accent("mauve", "Mauve", "#cba6f7", "#2b2738", "#cba6f7"),
            accent("red", "Red", "#f38ba8", "#3a2830", "#f38ba8"),
            accent("green", "Green", "#a6e3a1", "#1e2f1a", "#a6e3a1"),
            accent("yellow", "Yellow", "#f9e2af", "#2f2b1b", "#f9e2af"),
            accent("blue", "Blue", "#89b4fa", "#202a3b", "#89b4fa"),
            accent("pink", "Pink", "#f5c2e7", "#31242f", "#f5c2e7"),
            accent("cyan", "Teal", "#89dceb", "#1b2c32", "#89dceb"),
        ),
    ),
    aTheme(
        id = "one-dark-pro",
        name = "One Dark Pro",
        author = "Atom",
        modeAvailability = ThemeModeAvailability.Dual,
        defaultAccentSwatch = "blue",
        defaultBg = "#3e4451",
        defaultFg = "#abb2bf",
        accents = listOf(
            accent("blue", "Blue", "#61afef", "#232e3d", "#61afef"),
            accent("red", "Red", "#e06c75", "#2b1e22", "#e06c75"),
            accent("green", "Green", "#98c379", "#1f2c1c", "#98c379"),
            accent("yellow", "Yellow", "#e5c07b", "#2c281a", "#e5c07b"),
            accent("magenta", "Magenta", "#c678dd", "#29202f", "#c678dd"),
            accent("cyan", "Cyan", "#56b6c2", "#1a272b", "#56b6c2"),
        ),
    ),
)

private fun previewThemeById(id: String): StoaTheme = previewThemes.first { it.id == id }

private data class AccentSpec(val id: String, val name: String, val accent: String, val bg: String, val fg: String)

private fun accent(id: String, name: String, accent: String, bg: String, fg: String) = AccentSpec(id, name, accent, bg, fg)

private fun aTheme(
    id: String,
    name: String,
    author: String,
    modeAvailability: ThemeModeAvailability,
    defaultAccentSwatch: String,
    defaultBg: String,
    defaultFg: String,
    accents: List<AccentSpec>,
): StoaTheme = StoaTheme(
    id = id,
    name = name,
    author = author,
    modeAvailability = modeAvailability,
    defaultAccentSwatch = defaultAccentSwatch,
    defaultMessageSwatch = "default",
    swatches = listOf(
        BundledSwatch(
            id = "default",
            name = "Default",
            light = SwatchSide(message = MessagePair(ColorHex.parse(defaultBg), ColorHex.parse(defaultFg))),
            dark = SwatchSide(message = MessagePair(ColorHex.parse(defaultBg), ColorHex.parse(defaultFg))),
        ),
    ) + accents.map {
        BundledSwatch(
            id = it.id,
            name = it.name,
            light = SwatchSide(
                accent = ColorHex.parse(it.accent),
                message = MessagePair(ColorHex.parse(it.bg), ColorHex.parse(it.fg)),
            ),
            dark = SwatchSide(
                accent = ColorHex.parse(it.accent),
                message = MessagePair(ColorHex.parse(it.bg), ColorHex.parse(it.fg)),
            ),
        )
    },
)
