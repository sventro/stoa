/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.textcomposer.impl.model

import com.google.common.truth.Truth.assertThat
import io.element.android.libraries.textcomposer.model.hasPassedTwoLines
import org.junit.Test

class ComposerExpandThresholdTest {
    @Test
    fun `two lines trigger the expand affordance`() {
        assertThat(hasPassedTwoLines("first line\nsecond line")).isTrue()
    }

    @Test
    fun `three lines trigger the expand affordance`() {
        assertThat(hasPassedTwoLines("a\nb\nc")).isTrue()
    }

    @Test
    fun `a single line does not trigger the expand affordance`() {
        assertThat(hasPassedTwoLines("just one line")).isFalse()
    }

    @Test
    fun `empty text does not trigger the expand affordance`() {
        assertThat(hasPassedTwoLines("")).isFalse()
    }

    @Test
    fun `a long single line does not trigger the expand affordance`() {
        // A line that only wraps in the editor has zero newlines — it must not count as two lines.
        val longLine = "a".repeat(500)
        assertThat(hasPassedTwoLines(longLine)).isFalse()
    }

    @Test
    fun `a trailing newline counts as a second line`() {
        assertThat(hasPassedTwoLines("first line\n")).isTrue()
    }
}
