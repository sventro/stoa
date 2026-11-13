/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.htmlrenderer.api

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class StoaFormulaDetectorTest {

    @Test
    fun `a display math span is detected`() {
        val spans = detectFormulas("\$\$x^2\$\$")
        assertThat(spans).hasSize(1)
        assertThat(spans[0].start).isEqualTo(0)
        assertThat(spans[0].end).isEqualTo(7)
        assertThat(spans[0].latex).isEqualTo("x^2")
    }

    @Test
    fun `a single dollar is never math`() {
        assertThat(detectFormulas("\$HOME")).isEmpty()
        assertThat(detectFormulas("cost \$5 today")).isEmpty()
    }

    @Test
    fun `a lone double dollar is left literal`() {
        assertThat(detectFormulas("it costs \$\$")).isEmpty()
    }

    @Test
    fun `an unmatched opening delimiter is left literal`() {
        assertThat(detectFormulas("\$\$abc")).isEmpty()
    }

    @Test
    fun `a formula inside a fenced code block is left literal`() {
        assertThat(detectFormulas("```\n\$\$x\$\$\n```")).isEmpty()
    }

    @Test
    fun `a formula inside inline code is left literal`() {
        assertThat(detectFormulas("see `\$\$x\$\$` here")).isEmpty()
    }

    @Test
    fun `two formulas in one paragraph produce two spans`() {
        val spans = detectFormulas("left \$\$a\$\$ and \$\$b\$\$ right")
        assertThat(spans).hasSize(2)
        assertThat(spans[0].latex).isEqualTo("a")
        assertThat(spans[1].latex).isEqualTo("b")
    }

    @Test
    fun `formulas at the start and end of a paragraph are detected`() {
        val spans = detectFormulas("\$\$first\$\$ middle \$\$last\$\$")
        assertThat(spans).hasSize(2)
        assertThat(spans[0].start).isEqualTo(0)
        assertThat(spans[0].latex).isEqualTo("first")
        assertThat(spans[1].latex).isEqualTo("last")
    }

    @Test
    fun `empty double dollars are not a formula`() {
        assertThat(detectFormulas("\$\$\$\$")).isEmpty()
    }

    @Test
    fun `excluded ranges are skipped`() {
        // <code>$$x$$</code> reaches the detector as plain "$$x$$" with the code range excluded.
        val input = "see \$\$x\$\$ here"
        val start = input.indexOf("\$\$")
        assertThat(detectFormulas(input, excludedRanges = listOf(start..(start + 4)))).isEmpty()
    }
}
