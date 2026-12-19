/*
 * Copyright (c) 2026 Element Creations Ltd.
 * Copyright 2023-2025 New Vector Ltd.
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
    fun `markdown formatting around a formula is rendered, not escaped`() {
        val html = mathsFormattedBody("**Note** \$\$x\$\$ and *more*")
        assertThat(html).isEqualTo(
            "<p><strong>Note</strong> <span data-mx-maths=\"x\">\$\$x\$\$</span> and <em>more</em></p>"
        )
    }

    @Test
    fun `raw html in the draft passes through as html`() {
        val html = mathsFormattedBody("a <b> & </b> b \$\$x\$\$ c")
        assertThat(html).isEqualTo(
            "<p>a <b> &amp; </b> b <span data-mx-maths=\"x\">\$\$x\$\$</span> c</p>"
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
