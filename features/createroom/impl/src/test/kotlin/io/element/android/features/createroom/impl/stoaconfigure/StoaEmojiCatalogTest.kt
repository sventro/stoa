/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.createroom.impl.stoaconfigure

import com.google.common.truth.Truth.assertThat
import io.element.android.tests.testutils.robolectric.RobolectricTest
import org.junit.Test
import org.robolectric.RuntimeEnvironment

/**
 * The emoji catalog is the single source of truth for which emoji are bundled. This test pins two
 * guarantees that a missing-file entry would otherwise violate silently: every catalog entry
 * resolves to a real PNG in both the flat and 3D asset trees, and the categories partition the
 * full list without dropping or duplicating any entry.
 */
class StoaEmojiCatalogTest : RobolectricTest() {

    @Test
    fun `catalog ships 112 emoji, each with a flat and 3d asset on disk`() {
        assertThat(StoaEmojiCatalog.EMOJIS).hasSize(112)

        val assets = RuntimeEnvironment.getApplication().assets
        val flatFiles = assets.list("emoji/flat")!!.toSet()
        val threeDFiles = assets.list("emoji/3d")!!.toSet()

        for (emoji in StoaEmojiCatalog.EMOJIS) {
            val flatName = "emoji_u${emoji.codepoint}.png"
            val threeDName = "emoji_u${emoji.codepoint}.png"
            assertThat(flatFiles).contains(flatName)
            assertThat(threeDFiles).contains(threeDName)
        }
    }

    @Test
    fun `categories partition the catalog without loss or duplication`() {
        val categories = StoaEmojiCatalog.CATEGORIES
        // The eight picker tabs, in display order.
        assertThat(categories.map { it.name }).containsExactly(
            "Symbols", "Work", "Money", "HomeTravel", "Fun", "Sports", "People", "NatureFood",
        ).inOrder()

        // Every category is non-empty.
        categories.forEach { assertThat(it.emojis).isNotEmpty() }

        // No emoji appears twice across categories.
        val codepoints = categories.flatMap { it.emojis }.map { it.codepoint }
        assertThat(codepoints).containsNoDuplicates()

        // And the union is exactly the flat list.
        assertThat(codepoints.toSet()).isEqualTo(StoaEmojiCatalog.EMOJIS.map { it.codepoint }.toSet())
    }

    @Test
    fun `animals total ten and live together in the nature category`() {
        val nature = codepoints("NatureFood")
        val animals = listOf("1f984", "1f438", "1f41f", "1f986", "1f415", "1f408", "1f419", "1f989", "1f427", "1f98b")
        assertThat(nature).containsAtLeastElementsIn(animals)
        assertThat(animals).hasSize(10)
    }

    @Test
    fun `the three miscategorized icons are rehomed`() {
        // couch -> Home (HomeTravel), christmas tree and jack-o'-lantern -> seasonal (Fun).
        assertThat(codepoints("HomeTravel")).contains("1f6cb")
        assertThat(codepoints("Fun")).containsAtLeast("1f384", "1f383")
        assertThat(codepoints("NatureFood")).containsNoneOf("1f6cb", "1f384", "1f383")
    }

    @Test
    fun `other miscategorizations are fixed`() {
        // credit card -> Money, video game -> Fun, boxing glove -> Sports, classical building -> HomeTravel.
        assertThat(codepoints("Money")).contains("1f4b3")
        assertThat(codepoints("Fun")).contains("1f3ae")
        assertThat(codepoints("Sports")).contains("1f94a")
        assertThat(codepoints("HomeTravel")).contains("1f3db")
        assertThat(codepoints("People")).doesNotContain("1f3db")
    }

    private fun codepoints(categoryName: String): List<String> =
        StoaEmojiCatalog.CATEGORIES.first { it.name == categoryName }.emojis.map { it.codepoint }

    @Test
    fun `letter bubble resolves to an asset for A-Z and falls back to the empty bubble`() {
        assertThat(StoaEmojiCatalog.letterBubblePath('A', useThreeD = false)).isEqualTo("emoji/flat/letter_A.png")
        assertThat(StoaEmojiCatalog.letterBubblePath('Z', useThreeD = true)).isEqualTo("emoji/3d/letter_Z.png")
        // A digit or any non-letter first char falls back to the empty bubble, never a missing file.
        assertThat(StoaEmojiCatalog.letterBubblePath('7', useThreeD = false)).isEqualTo("emoji/flat/letter_empty.png")
        assertThat(StoaEmojiCatalog.letterBubblePath(null, useThreeD = true)).isEqualTo("emoji/3d/letter_empty.png")
    }

    @Test
    fun `default letter is the uppercased first char, null when it is not A-Z`() {
        assertThat(StoaEmojiCatalog.defaultLetter("Council")).isEqualTo('C')
        assertThat(StoaEmojiCatalog.defaultLetter("council")).isEqualTo('C')
        assertThat(StoaEmojiCatalog.defaultLetter("7 wonders")).isNull()
        assertThat(StoaEmojiCatalog.defaultLetter("")).isNull()
    }
}
