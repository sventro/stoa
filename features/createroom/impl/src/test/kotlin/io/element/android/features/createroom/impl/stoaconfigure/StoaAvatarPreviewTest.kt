/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.createroom.impl.stoaconfigure

import androidx.compose.animation.core.Spring
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class StoaAvatarPreviewTest {

    @Test
    fun `preview resolves a flat emoji selection to its flat asset`() {
        assertThat(
            stoaAvatarPreviewAssetPath(
                emojiCodepoint = "1f600",
                emojiUseThreeD = false,
                customUri = null,
                roomName = "Room",
            ),
        ).isEqualTo(StoaEmojiCatalog.assetPath("1f600", useThreeD = false))
    }

    @Test
    fun `preview resolves a 3D emoji selection to its 3D asset`() {
        assertThat(
            stoaAvatarPreviewAssetPath(
                emojiCodepoint = "1f600",
                emojiUseThreeD = true,
                customUri = null,
                roomName = "Room",
            ),
        ).isEqualTo(StoaEmojiCatalog.assetPath("1f600", useThreeD = true))
    }

    @Test
    fun `preview resolves a custom image to no bundled asset`() {
        assertThat(
            stoaAvatarPreviewAssetPath(
                emojiCodepoint = null,
                emojiUseThreeD = false,
                customUri = "content://gallery/photo",
                roomName = "Room",
            ),
        ).isNull()
    }

    @Test
    fun `preview resolves nothing selected to the letter bubble of the room name`() {
        assertThat(
            stoaAvatarPreviewAssetPath(
                emojiCodepoint = null,
                emojiUseThreeD = false,
                customUri = null,
                roomName = "council",
            ),
        ).isEqualTo(StoaEmojiCatalog.letterBubblePath('C', useThreeD = false))
    }

    @Test
    fun `preview letter bubble follows a live name edit`() {
        assertThat(
            stoaAvatarPreviewAssetPath(
                emojiCodepoint = null,
                emojiUseThreeD = false,
                customUri = null,
                roomName = "ToE",
            ),
        ).isEqualTo(StoaEmojiCatalog.letterBubblePath('T', useThreeD = false))
    }

    @Test
    fun `preview letter bubble falls back to the empty bubble for a non-letter first char`() {
        assertThat(
            stoaAvatarPreviewAssetPath(
                emojiCodepoint = null,
                emojiUseThreeD = false,
                customUri = null,
                roomName = "7 wonders",
            ),
        ).isEqualTo(StoaEmojiCatalog.letterBubblePath(null, useThreeD = false))
    }

    @Test
    fun `the animation key is stable when only the room name changes so typing does not re-bounce`() {
        // The key is the selection only — the room name drives the letter-bubble asset but is not
        // part of the selection, so the default bubble updates in place while the name is typed.
        val before = StoaAvatarPreviewSelection(null, useThreeD = false, customUri = null)
        val after = StoaAvatarPreviewSelection(null, useThreeD = false, customUri = null)
        assertThat(before).isEqualTo(after)
    }

    @Test
    fun `the animation key changes when a different emoji is selected`() {
        val flatSmile = StoaAvatarPreviewSelection("1f600", useThreeD = false, customUri = null)
        val flatDino = StoaAvatarPreviewSelection("1f984", useThreeD = false, customUri = null)
        assertThat(flatSmile).isNotEqualTo(flatDino)
    }

    @Test
    fun `the animation key changes when the 3D style toggles`() {
        val flat = StoaAvatarPreviewSelection("1f600", useThreeD = false, customUri = null)
        val threeD = StoaAvatarPreviewSelection("1f600", useThreeD = true, customUri = null)
        assertThat(flat).isNotEqualTo(threeD)
    }

    @Test
    fun `the animation key changes between the letter bubble, an emoji and a custom image`() {
        val letter = StoaAvatarPreviewSelection(null, useThreeD = false, customUri = null)
        val emoji = StoaAvatarPreviewSelection("1f600", useThreeD = false, customUri = null)
        val custom = StoaAvatarPreviewSelection(null, useThreeD = false, customUri = "content://gallery/photo")
        assertThat(letter).isNotEqualTo(emoji)
        assertThat(emoji).isNotEqualTo(custom)
        assertThat(custom).isNotEqualTo(letter)
    }

    @Test
    fun `the preview animation is the exaggerated fade-out and bounce-in the owner asked for`() {
        // Fade-out slower: 300-400ms (up from the original ~150ms).
        assertThat(StoaAvatarPreviewAnimation.FadeOutMillis).isAtLeast(300)
        assertThat(StoaAvatarPreviewAnimation.FadeOutMillis).isAtMost(400)
        // Incoming icon travels further: it starts below half scale before springing past 1.0.
        assertThat(StoaAvatarPreviewAnimation.InitialScale).isAtLeast(0.4f)
        assertThat(StoaAvatarPreviewAnimation.InitialScale).isAtMost(0.5f)
        // Total entrance 350-450ms.
        assertThat(StoaAvatarPreviewAnimation.FadeInMillis).isAtLeast(350)
        assertThat(StoaAvatarPreviewAnimation.FadeInMillis).isAtMost(450)
        // Bigger overshoot: damping ratio below MediumBouncy and a lower stiffness than before.
        assertThat(StoaAvatarPreviewAnimation.SpringDampingRatio).isLessThan(Spring.DampingRatioMediumBouncy)
        assertThat(StoaAvatarPreviewAnimation.SpringStiffness).isLessThan(Spring.StiffnessMediumLow)
    }
}
