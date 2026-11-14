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
    fun `two hard lines trigger the expand affordance`() {
        // "first line\nsecond line" — one hard break, two visible lines.
        assertThat(hasPassedTwoLines(hardLines = 1, visualLines = 2)).isTrue()
    }

    @Test
    fun `three hard lines trigger the expand affordance`() {
        // "a\nb\nc" — two hard breaks, three visible lines.
        assertThat(hasPassedTwoLines(hardLines = 2, visualLines = 3)).isTrue()
    }

    @Test
    fun `a single visual line does not trigger the expand affordance`() {
        assertThat(hasPassedTwoLines(hardLines = 0, visualLines = 1)).isFalse()
    }

    @Test
    fun `empty text does not trigger the expand affordance`() {
        assertThat(hasPassedTwoLines(hardLines = 0, visualLines = 0)).isFalse()
    }

    @Test
    fun `a long single line that wraps to three visual lines triggers the expand affordance`() {
        // Inverted from the previous commit, which asserted the opposite. A 500-character paragraph
        // has zero hard breaks but wraps to many visible lines in the field; that flowing prose is
        // exactly the case the affordance exists for, so it must now trigger.
        assertThat(hasPassedTwoLines(hardLines = 0, visualLines = 3)).isTrue()
    }

    @Test
    fun `a trailing newline counts as a second line`() {
        // "first line\n" — one hard break; the empty second line still counts as a line.
        assertThat(hasPassedTwoLines(hardLines = 1, visualLines = 2)).isTrue()
    }

    @Test
    fun `a hard break triggers even before the editor has measured its wrapping`() {
        // The hard-break signal fires independently of the visual count, so a draft that already
        // contains a newline triggers even if the editor still reports a single laid-out line.
        assertThat(hasPassedTwoLines(hardLines = 1, visualLines = 1)).isTrue()
    }
}
