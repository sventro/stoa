/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.messagecomposer

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class RichMathsFormattedBodyTest {

    @Test
    fun `no formula returns null so the editor html is sent untouched`() {
        assertThat(richMathsFormattedBody("<p>just plain text</p>")).isNull()
        assertThat(richMathsFormattedBody("<p>costs \$5 and \$10</p>")).isNull()
        assertThat(richMathsFormattedBody("")).isNull()
    }

    @Test
    fun `a display formula in rich html is wrapped in a data-mx-maths span`() {
        val html = richMathsFormattedBody("<p>Solve \$\$x &lt; y\$\$ now</p>")
        assertThat(html).isEqualTo(
            "<p>Solve <span data-mx-maths=\"x &lt; y\">\$\$x &lt; y\$\$</span> now</p>"
        )
    }

    @Test
    fun `an inline formula is wrapped keeping its single-dollar fallback`() {
        val html = richMathsFormattedBody("<p>the \$x^2\$ value</p>")
        assertThat(html).isEqualTo(
            "<p>the <span data-mx-maths=\"x^2\">\$x^2\$</span> value</p>"
        )
    }

    @Test
    fun `two formulas in two paragraphs are each wrapped`() {
        val html = richMathsFormattedBody("<p>\$\$a\$\$</p><p>\$\$b\$\$</p>")
        assertThat(html).isEqualTo(
            "<p><span data-mx-maths=\"a\">\$\$a\$\$</span></p>" +
                "<p><span data-mx-maths=\"b\">\$\$b\$\$</span></p>"
        )
    }

    @Test
    fun `a formula inside code stays literal and returns null`() {
        assertThat(richMathsFormattedBody("<p>Use <code>\$\$x\$\$</code> here</p>")).isNull()
        assertThat(richMathsFormattedBody("<pre>\$\$x\$\$</pre>")).isNull()
    }

    @Test
    fun `surrounding rich formatting is preserved`() {
        val html = richMathsFormattedBody("<p><strong>Note</strong> \$\$x\$\$ <em>end</em></p>")
        assertThat(html).isEqualTo(
            "<p><strong>Note</strong> <span data-mx-maths=\"x\">\$\$x\$\$</span> <em>end</em></p>"
        )
    }
}
