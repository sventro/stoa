/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2023-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.matrix.ui.messages

import android.net.Uri
import com.google.common.truth.Truth.assertThat
import io.element.android.libraries.matrix.api.core.UserId
import io.element.android.libraries.matrix.api.permalink.PermalinkData
import io.element.android.libraries.matrix.api.permalink.PermalinkParser
import io.element.android.libraries.matrix.api.timeline.item.event.FormattedBody
import io.element.android.libraries.matrix.api.timeline.item.event.MessageFormat
import io.element.android.libraries.matrix.test.permalink.FakePermalinkParser
import io.element.android.tests.testutils.robolectric.RobolectricTest
import org.junit.Test

class ToHtmlDocumentTest : RobolectricTest() {
    @Test
    fun `toHtmlDocument - keeps data-mx-maths so formulas survive sanitising`() {
        val body = FormattedBody(
            format = MessageFormat.HTML,
            body = """<p>Inline: <span data-mx-maths="e^{i\pi} + 1 = 0">e^{i\pi} + 1 = 0</span> here.</p>""" +
                """<p><div data-mx-maths="\frac{a}{b}">\frac{a}{b}</div></p>"""
        )

        val document = body.toHtmlDocument(permalinkParser = FakePermalinkParser())

        assertThat(document).isNotNull()
        val spans = document!!.select("span[data-mx-maths]")
        val divs = document.select("div[data-mx-maths]")
        assertThat(spans).hasSize(1)
        assertThat(spans.first()?.attr("data-mx-maths")).isEqualTo("e^{i\\pi} + 1 = 0")
        assertThat(divs).hasSize(1)
        assertThat(divs.first()?.attr("data-mx-maths")).isEqualTo("\\frac{a}{b}")
    }

    @Test
    fun `toHtmlDocument - returns null if format is not HTML`() {
        val body = FormattedBody(
            format = MessageFormat.UNKNOWN,
            body = "Hello world"
        )

        val document = body.toHtmlDocument(permalinkParser = FakePermalinkParser())

        assertThat(document).isNull()
    }

    @Test
    fun `toHtmlDocument - returns a Document if the format is HTML`() {
        val body = FormattedBody(
            format = MessageFormat.HTML,
            body = "<p>Hello world</p>"
        )

        val document = body.toHtmlDocument(permalinkParser = FakePermalinkParser())
        assertThat(document).isNotNull()
        assertThat(document?.text()).isEqualTo("Hello world")
    }

    @Test
    fun `toHtmlDocument - returns a Document with a prefix if provided`() {
        val body = FormattedBody(
            format = MessageFormat.HTML,
            body = "<p>Hello world</p>"
        )

        val document = body.toHtmlDocument(
            permalinkParser = FakePermalinkParser(),
            prefix = "@Jorge:"
        )
        assertThat(document).isNotNull()
        assertThat(document?.text()).isEqualTo("@Jorge: Hello world")
    }

    @Test
    fun `toHtmlDocument - if a mention is found without an '@' prefix, it will be added`() {
        val body = FormattedBody(
            format = MessageFormat.HTML,
            body = "Hey <a href='https://matrix.to/#/@alice:matrix.org'>Alice</a>!"
        )

        val document = body.toHtmlDocument(permalinkParser = object : PermalinkParser {
            override fun parse(uriString: String): PermalinkData {
                return PermalinkData.UserLink(UserId("@alice:matrix.org"))
            }
        })
        assertThat(document?.text()).isEqualTo("Hey @Alice!")
    }

    @Test
    fun `toHtmlDocument - if a mention is found with an '@' prefix, nothing will be done`() {
        val body = FormattedBody(
            format = MessageFormat.HTML,
            body = "Hey <a href='https://matrix.to/#/@alice:matrix.org'>@Alice</a>!"
        )

        val document = body.toHtmlDocument(permalinkParser = object : PermalinkParser {
            override fun parse(uriString: String): PermalinkData {
                return PermalinkData.UserLink(UserId("@alice:matrix.org"))
            }
        })
        assertThat(document?.text()).isEqualTo("Hey @Alice!")
    }

    @Test
    fun `toHtmlDocument - if a link is not a mention, nothing will be done for it`() {
        val body = FormattedBody(
            format = MessageFormat.HTML,
            body = "Hey <a href='https://matrix.org'>Alice</a>!"
        )

        val document = body.toHtmlDocument(permalinkParser = object : PermalinkParser {
            override fun parse(uriString: String): PermalinkData {
                return PermalinkData.FallbackLink(uri = Uri.parse("https://matrix.org"))
            }
        })
        assertThat(document?.text()).isEqualTo("Hey Alice!")
    }

    @Test
    fun `toHtmlDocument - returns null if the body only contains unsupported tags`() {
        val body = FormattedBody(
            format = MessageFormat.HTML,
            body = "<img data-mx-emoticon src=\"mxc://matrix.org/anImage\" height=\"32\" width=\"32\" alt=\"\uD83D\uDE1C\" />"
        )

        val document = body.toHtmlDocument(permalinkParser = FakePermalinkParser())

        assertThat(document).isNull()
    }

    @Test
    fun `toHtmlDocument - returns a Document if some text survives next to unsupported tags`() {
        val body = FormattedBody(
            format = MessageFormat.HTML,
            body = "Look at this <img src=\"mxc://matrix.org/anImage\" alt=\"cat\" />!"
        )

        val document = body.toHtmlDocument(permalinkParser = FakePermalinkParser())

        assertThat(document?.text()).isEqualTo("Look at this !")
    }

    @Test
    fun `toHtmlDocument - a table survives sanitisation with its structure and cell attributes`() {
        val body = FormattedBody(
            format = MessageFormat.HTML,
            body = """<table><thead><tr><th align="center">Name</th><th>Age</th></tr></thead>""" +
                """<tbody><tr><td colspan="2">Alice, 30</td></tr></tbody></table>""",
        )

        val document = body.toHtmlDocument(permalinkParser = FakePermalinkParser())

        assertThat(document).isNotNull()
        assertThat(document!!.select("table")).hasSize(1)
        assertThat(document.select("thead")).hasSize(1)
        assertThat(document.select("th")).hasSize(2)
        assertThat(document.select("td")).hasSize(1)
        assertThat(document.select("th")[0].attr("align")).isEqualTo("center")
        assertThat(document.select("td")[0].attr("colspan")).isEqualTo("2")
    }
}
