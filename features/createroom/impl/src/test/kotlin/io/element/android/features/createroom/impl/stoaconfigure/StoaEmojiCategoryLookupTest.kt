/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.createroom.impl.stoaconfigure

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class StoaEmojiCategoryLookupTest {

    @Test
    fun `a known codepoint resolves to its category index`() {
        // 1f600 is the first People emoji; People is the 7th category (0-based index 6).
        assertThat(StoaEmojiCatalog.categoryIndexOf("1f600")).isEqualTo(6)
    }

    @Test
    fun `an unknown codepoint resolves to null`() {
        assertThat(StoaEmojiCatalog.categoryIndexOf("000000")).isNull()
    }

    @Test
    fun `the section index of a category accounts for the leading default header and cell`() {
        // Sections: [default-header, default-cell, header-0, grid-0, header-1, grid-1, ...].
        assertThat(stoaSectionIndexOf(categoryIndex = 0)).isEqualTo(2)
        assertThat(stoaSectionIndexOf(categoryIndex = 6)).isEqualTo(14)
    }
}
