/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.appearance.api

import kotlinx.serialization.Serializable

/**
 * A bundled Stoa theme: the runtime model the asset JSON deserialises into (spec B3).
 *
 * An identity theme (the default `stoa` bundle) has `light` and `dark` both `null`; the
 * mapper returns the untouched Compound colours for it.
 */
@Serializable
data class BundledTheme(
    val id: String,
    val name: String,
    val author: String,
    val license: String? = null,
    val sourceUrl: String? = null,
    val modeAvailability: ThemeModeAvailability,
    val light: ModePalette? = null,
    val dark: ModePalette? = null,
    val swatches: List<BundledSwatch> = emptyList(),
    val defaultAccentSwatch: String,
    val defaultMessageSwatch: String,
)

/** The registry-facing name for [BundledTheme]; one type, two names (spec B3 / brief). */
typealias StoaTheme = BundledTheme

@Serializable
data class ModePalette(
    val surfaces: SurfacePalette,
    val accentSource: String = "primary",
    val success: ColorHex? = null,
    val info: ColorHex? = null,
    val link: ColorHex? = null,
)

@Serializable
data class SurfacePalette(
    val background: ColorHex,
    val foreground: ColorHex,
    val card: ColorHex,
    val popover: ColorHex,
    val secondary: ColorHex,
    val muted: ColorHex,
    val mutedForeground: ColorHex,
    val primary: ColorHex,
    val primaryForeground: ColorHex,
    val destructive: ColorHex,
    val destructiveForeground: ColorHex,
    val warning: ColorHex,
    val warningForeground: ColorHex,
    val border: ColorHex,
    val ring: ColorHex,
)

@Serializable
data class BundledSwatch(
    val id: String,
    val name: String,
    val light: SwatchSide? = null,
    val dark: SwatchSide? = null,
)

@Serializable
data class SwatchSide(
    val accent: ColorHex? = null,
    val message: MessagePair? = null,
    val rampOverrides: Map<String, ColorHex>? = null,
)

@Serializable
data class MessagePair(
    val bg: ColorHex,
    val fg: ColorHex,
)
