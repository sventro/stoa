/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.createroom.impl.stoaconfigure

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
}
