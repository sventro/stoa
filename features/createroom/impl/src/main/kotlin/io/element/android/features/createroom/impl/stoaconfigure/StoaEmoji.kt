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
 * The bundle is a curated set of Noto flat (2D/png/72) and Noto 3D (3D/png/128) stills, shipped
 * under `assets/emoji/{flat,3d}/`. The picker is data-driven: every emoji here resolves to a real
 * bundled PNG via [StoaEmojiCatalog.assetPath]. See the OFL-1.1 notice shipped alongside the assets
 * in `assets/emoji/LICENSE`.
 */
data class StoaEmoji(val codepoint: String)

/**
 * A picker tab: a stable [name] (mapped to a string resource in the view) plus the emoji it shows.
 */
data class StoaEmojiCategory(val name: String, val emojis: List<StoaEmoji>)

/**
 * The single source of truth for which emoji are bundled and where their PNGs live.
 *
 * Asset provenance: googlefonts/noto-emoji (OFL-1.1) — flat `2D/png/72`, 3D `3D/png/128`. The
 * picker enumerates [CATEGORIES] and nothing else hardcodes a path.
 *
 * The first grid item is not an emoji but a letter-in-a-speech-bubble derived from the Noto 1F4AC
 * base (typing dots stripped, the room name's first letter centred). It ships as 27 generated
 * assets per style — `letter_{A..Z}.png` plus `letter_empty.png` for names whose first char is not
 * A-Z — and doubles as the default avatar when no emoji is selected.
 */
object StoaEmojiCatalog {
    val CATEGORIES: List<StoaEmojiCategory> = listOf(
        StoaEmojiCategory(
            "Symbols",
            emoji(
                "26a1", "2757", "2753", "2049", "203c", "2b50", "2705", "1f4cc", "1f4ac",
                "1f440", "1f4c8", "1f4c9", "1f51e", "2764", "1f495", "1f4a1", "1f5e8",
            ),
        ),
        StoaEmojiCategory(
            "Work",
            emoji(
                "1f4dc", "1f4dd", "1f4da", "1f4c5", "1f4c1", "1f50d", "1f4e3", "1f5a8",
                "1f4bb", "1f4f1", "1f4bc", "1f9ee",
            ),
        ),
        StoaEmojiCategory("Money", emoji("1f48e", "1f4b0", "1f4b8", "1fa99", "1f4b5", "1f4b4", "1f4b3")),
        StoaEmojiCategory(
            "HomeTravel",
            emoji(
                "1f3e0", "1f697", "2708", "1f68b", "1f6f3", "1f3d4", "1f3dd", "1f3d6",
                "26c5", "1f6cd", "1f45b", "1f6d2", "1f6cb", "1f3db",
            ),
        ),
        StoaEmojiCategory(
            "Fun",
            emoji(
                "1f389", "1f3c6", "1f3c1", "1f3ac", "1f3b5", "1f3b6", "1f399", "1f483",
                "1f451", "1f39f", "1f3f4", "1f381", "1f393", "1f3a8", "1f3ad",
                "1f3a9", "1f52e", "1f378", "1f382", "1f4fa", "1f916", "1f3ae",
                "1f384", "1f383",
            ),
        ),
        StoaEmojiCategory("Sports", emoji("26bd", "1f3c0", "1fa96", "1f3c5", "1f94a")),
        StoaEmojiCategory(
            "People",
            emoji(
                "1f600", "1f444", "1f484", "1f460", "1f485", "1f9d8", "1f465", "1f46e",
                "1fa7a", "1f48a", "1f489", "1f9a0", "1f9e0", "1f921", "1f52d", "1f52c",
            ),
        ),
        StoaEmojiCategory(
            "NatureFood",
            emoji(
                "1f984", "1f438", "1f41f", "1f986", "1f415", "1f408", "1f419", "1f989",
                "1f427", "1f98b", "1f353", "1f354", "1f355", "1f37d", "2615", "1f375", "1f9cb",
            ),
        ),
    )

    private fun emoji(vararg codepoints: String): List<StoaEmoji> = codepoints.map(::StoaEmoji)

    val EMOJIS: List<StoaEmoji> = CATEGORIES.flatMap { it.emojis }

    /** The zero-based index of the category containing [codepoint], or null when it is not in the catalog. */
    fun categoryIndexOf(codepoint: String): Int? =
        CATEGORIES.indexOfFirst { category -> category.emojis.any { it.codepoint == codepoint } }
            .takeIf { it >= 0 }

    /** Asset path of the flat (2D) PNG for [codepoint]. */
    fun flatPath(codepoint: String): String = assetPath(codepoint, useThreeD = false)

    /** Asset path of the PNG for [codepoint], flat when [useThreeD] is false, 3D otherwise. */
    fun assetPath(codepoint: String, useThreeD: Boolean): String {
        val dir = if (useThreeD) "3d" else "flat"
        return "emoji/$dir/emoji_u$codepoint.png"
    }

    /**
     * The letter bubble's first char for [name]: the uppercased first character when it is A-Z,
     * else null (the view falls back to the empty bubble via [letterBubblePath]).
     */
    fun defaultLetter(name: String): Char? {
        val first = name.firstOrNull()?.uppercaseChar() ?: return null
        return first.takeIf { it in 'A'..'Z' }
    }

    /** Asset path of the letter bubble for [letter] (A-Z, else the empty bubble). */
    fun letterBubblePath(letter: Char?, useThreeD: Boolean): String {
        val dir = if (useThreeD) "3d" else "flat"
        val name = when (letter) {
            in 'A'..'Z' -> "letter_$letter"
            else -> "letter_empty"
        }
        return "emoji/$dir/$name.png"
    }
}
