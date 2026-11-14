/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.messagecomposer

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class MathsFormattedBodyTest {

    @Test
    fun `no formula returns null so the message takes today's path`() {
        assertThat(mathsFormattedBody("just plain text")).isNull()
        assertThat(mathsFormattedBody("")).isNull()
    }

    @Test
    fun `one formula emits a data-mx-maths span with escaped latex and fallback`() {
        val html = mathsFormattedBody("Solve \$\$x < y\$\$ now")
        assertThat(html).isEqualTo(
            "<p>Solve <span data-mx-maths=\"x &lt; y\">\$\$x &lt; y\$\$</span> now</p>"
        )
    }

    @Test
    fun `two formulas are emitted in order`() {
        val html = mathsFormattedBody("first \$\$a\$\$ second \$\$b\$\$ third")
        assertThat(html).isEqualTo(
            "<p>first <span data-mx-maths=\"a\">\$\$a\$\$</span> second " +
                "<span data-mx-maths=\"b\">\$\$b\$\$</span> third</p>"
        )
    }

    @Test
    fun `markup in surrounding text is escaped not rendered`() {
        val html = mathsFormattedBody("a <b> & </b> b \$\$x\$\$ c")
        assertThat(html).isEqualTo(
            "<p>a &lt;b&gt; &amp; &lt;/b&gt; b <span data-mx-maths=\"x\">\$\$x\$\$</span> c</p>"
        )
    }

    @Test
    fun `an unmatched double dollar takes the no-html path`() {
        assertThat(mathsFormattedBody("it costs \$\$")).isNull()
        assertThat(mathsFormattedBody("\$\$abc")).isNull()
    }

    @Test
    fun `an unmatched double dollar alongside a formula stays literal text`() {
        val html = mathsFormattedBody("\$\$x\$\$ and \$\$")
        assertThat(html).isEqualTo("<p><span data-mx-maths=\"x\">\$\$x\$\$</span> and \$\$</p>")
    }
}
