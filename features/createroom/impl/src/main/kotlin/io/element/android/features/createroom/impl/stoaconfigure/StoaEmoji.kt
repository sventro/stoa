/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.createroom.impl.stoaconfigure

/**
 * A bundled Noto emoji, identified by its Unicode codepoint (hex, no `U+` prefix).
 *
 * The v1 bundle is a curated starter subset of Noto flat (2D/png/72) and Noto 3D (3D/png/128)
 * stills, shipped under `assets/emoji/{flat,3d}/`. The picker is data-driven: every emoji here
 * resolves to a real bundled PNG via [StoaEmojiCatalog.assetPath]. See the OFL-1.1 notice shipped
 * alongside the assets in `assets/emoji/LICENSE`.
 */
data class StoaEmoji(val codepoint: String)

/**
 * The single source of truth for which emoji are bundled and where their PNGs live.
 *
 * Asset provenance: googlefonts/noto-emoji (OFL-1.1) — flat `2D/png/72`, 3D `3D/png/128`. The
 * curated v1 subset keeps the APK payload small; the full set can follow without any code change
 * (the picker enumerates [EMOJIS] and nothing else hardcodes a path).
 */
object StoaEmojiCatalog {
    val EMOJIS: List<StoaEmoji> = listOf(
        "1f600", "1f601", "1f603", "1f604", "1f605", "1f606", "1f607", "1f60a",
        "1f60d", "1f60e", "1f61c", "1f929", "1f981", "1f98a", "1f431", "1f436",
        "1f438", "1f43b", "1f43c", "1f419", "1f49c", "1f4a1", "1f525", "1f30a",
        "1f31f", "1f319", "1f308", "1f338", "1f340", "1f384", "1f389", "1f3af",
        "1f3b5", "1f355", "1f369", "1f680", "2728", "2764", "2b50", "2600",
        "2615", "26a0", "26a1", "2705",
    ).map(::StoaEmoji)

    /** Asset path of the flat (2D) PNG for [codepoint]. */
    fun flatPath(codepoint: String): String = assetPath(codepoint, useThreeD = false)

    /** Asset path of the PNG for [codepoint], flat when [useThreeD] is false, 3D otherwise. */
    fun assetPath(codepoint: String, useThreeD: Boolean): String {
        val dir = if (useThreeD) "3d" else "flat"
        return "emoji/$dir/emoji_u$codepoint.png"
    }
}
