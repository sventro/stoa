/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.htmlrenderer.impl

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.google.common.truth.Truth.assertThat
import io.element.android.libraries.htmlrenderer.api.CodeBlockNode
import io.element.android.libraries.htmlrenderer.api.HeaderNode
import io.element.android.libraries.htmlrenderer.api.HtmlMessageParser
import io.element.android.libraries.htmlrenderer.api.ListNode
import io.element.android.libraries.htmlrenderer.api.MentionNodeContent
import io.element.android.libraries.htmlrenderer.api.ParagraphNode
import io.element.android.libraries.htmlrenderer.api.QuoteNode
import io.element.android.libraries.htmlrenderer.api.TableCellNode
import io.element.android.libraries.htmlrenderer.api.TableNode
import io.element.android.libraries.matrix.api.core.EventId
import io.element.android.libraries.matrix.api.core.RoomAlias
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.UserId
import io.element.android.libraries.matrix.api.core.toRoomIdOrAlias
import io.element.android.libraries.matrix.api.permalink.PermalinkData
import io.element.android.libraries.matrix.test.permalink.FakePermalinkParser
import io.element.android.tests.testutils.robolectric.RobolectricTest
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.junit.Test

class DefaultHtmlMessageParserTest : RobolectricTest() {
    @Test
    fun `plain text becomes a single paragraph`() {
        val document = parse("Hello world")
        val paragraph = document.children.single() as ParagraphNode
        assertThat(paragraph.text.text).isEqualTo("Hello world")
        assertThat(paragraph.inlineContent).isEmpty()
    }

    @Test
    fun `inline formatting is encoded as span styles`() {
        val document = parse("Hello <strong>bold</strong> and <em>italic</em>")
        val paragraph = document.children.single() as ParagraphNode
        assertThat(paragraph.text.text).isEqualTo("Hello bold and italic")

        val boldStart = paragraph.text.text.indexOf("bold")
        val bold = paragraph.text.spanStyles.single { it.item.fontWeight == FontWeight.Bold }
        assertThat(bold.start).isEqualTo(boldStart)
        assertThat(bold.end).isEqualTo(boldStart + "bold".length)

        val italicStart = paragraph.text.text.indexOf("italic")
        val italic = paragraph.text.spanStyles.single { it.item.fontStyle == FontStyle.Italic }
        assertThat(italic.start).isEqualTo(italicStart)
        assertThat(italic.end).isEqualTo(italicStart + "italic".length)
    }

    @Test
    fun `unordered list produces a bulleted ListNode`() {
        val document = parse("<ul><li>First</li><li>Second</li></ul>")
        val list = document.children.single() as ListNode
        assertThat(list.ordered).isFalse()
        assertThat(list.startIndex).isEqualTo(1)
        assertThat(list.items).hasSize(2)
        val firstItem = list.items[0].children.single() as ParagraphNode
        assertThat(firstItem.text.text).isEqualTo("First")
    }

    @Test
    fun `ordered list honors the start attribute`() {
        val document = parse("""<ol start="5"><li>Fifth</li></ol>""")
        val list = document.children.single() as ListNode
        assertThat(list.ordered).isTrue()
        assertThat(list.startIndex).isEqualTo(5)
    }

    @Test
    fun `a list nested inside a list item is preserved`() {
        val document = parse("<ul><li>Parent<ul><li>Child</li></ul></li></ul>")
        val outerList = document.children.single() as ListNode
        val outerItem = outerList.items.single()
        // The item holds a paragraph ("Parent") followed by the nested list.
        val paragraph = outerItem.children[0] as ParagraphNode
        assertThat(paragraph.text.text).isEqualTo("Parent")
        val nestedList = outerItem.children[1] as ListNode
        val nestedItem = nestedList.items.single().children.single() as ParagraphNode
        assertThat(nestedItem.text.text).isEqualTo("Child")
    }

    @Test
    fun `blockquote wraps its block children`() {
        val document = parse("<blockquote><p>Quoted</p></blockquote>")
        val quote = document.children.single() as QuoteNode
        val paragraph = quote.children.single() as ParagraphNode
        assertThat(paragraph.text.text).isEqualTo("Quoted")
    }

    @Test
    fun `blockquotes can nest`() {
        val document = parse("<blockquote><blockquote><p>Deep</p></blockquote></blockquote>")
        val outer = document.children.single() as QuoteNode
        val inner = outer.children.single() as QuoteNode
        val paragraph = inner.children.single() as ParagraphNode
        assertThat(paragraph.text.text).isEqualTo("Deep")
    }

    @Test
    fun `inline code is monospaced and annotated`() {
        val document = parse("Run <code>git status</code> now")
        val paragraph = document.children.single() as ParagraphNode
        assertThat(paragraph.text.text).isEqualTo("Run git status now")

        val start = paragraph.text.text.indexOf("git status")
        val end = start + "git status".length
        val monospace = paragraph.text.spanStyles.single { it.item.fontFamily == FontFamily.Monospace }
        assertThat(monospace.start).isEqualTo(start)
        assertThat(monospace.end).isEqualTo(end)

        val codeAnnotations = paragraph.text.getStringAnnotations(HtmlMessageParser.INLINE_CODE_ANNOTATION_TAG, start, end)
        assertThat(codeAnnotations).hasSize(1)
    }

    @Test
    fun `pre becomes a code block with raw text, and its inner code is not treated as inline code`() {
        val document = parse("<pre><code>val x = 1\nval y = 2</code></pre>")
        val codeBlock = document.children.single() as CodeBlockNode
        assertThat(codeBlock.code).isEqualTo("val x = 1\nval y = 2")
    }

    @Test
    fun `a regular link is styled and annotated with its url`() {
        val permalinkParser = FakePermalinkParser { PermalinkData.FallbackLink(android.net.Uri.parse(it)) }
        val document = parse("""Visit <a href="https://element.io">the site</a>""", permalinkParser)
        val paragraph = document.children.single() as ParagraphNode
        assertThat(paragraph.inlineContent).isEmpty()

        val linkStart = paragraph.text.text.indexOf("the site")
        val annotations = paragraph.text.getStringAnnotations(
            tag = HtmlMessageParser.LINK_ANNOTATION_TAG,
            start = linkStart,
            end = linkStart + "the site".length,
        )
        assertThat(annotations.single().item).isEqualTo("https://element.io")
    }

    @Test
    fun `a user link becomes a mention pill`() {
        val userId = UserId("@alice:example.org")
        val permalinkParser = FakePermalinkParser { PermalinkData.UserLink(userId) }
        val document = parse("""Hi <a href="https://matrix.to/#/@alice:example.org">Alice</a>""", permalinkParser)
        val paragraph = document.children.single() as ParagraphNode

        val mention = paragraph.inlineContent.values.single()
        assertThat(mention).isEqualTo(MentionNodeContent.User(displayText = "Alice", userId = userId))
        // The placeholder id in the text matches the map key.
        val placeholderId = paragraph.inlineContent.keys.single()
        val annotations = paragraph.text.getStringAnnotations(0, paragraph.text.length)
        assertThat(annotations.any { it.item == placeholderId }).isTrue()
    }

    @Test
    fun `a room link becomes a room mention pill`() {
        val roomIdOrAlias = RoomAlias("#room:example.org").toRoomIdOrAlias()
        val permalinkParser = FakePermalinkParser {
            PermalinkData.RoomLink(roomIdOrAlias = roomIdOrAlias)
        }
        val document = parse("""See <a href="https://matrix.to/#/#room:example.org">the room</a>""", permalinkParser)
        val paragraph = document.children.single() as ParagraphNode
        val mention = paragraph.inlineContent.values.single()
        assertThat(mention).isEqualTo(
            MentionNodeContent.Room(displayText = "the room", roomIdOrAlias = roomIdOrAlias)
        )
    }

    @Test
    fun `a link to an event is a regular link, not a mention`() {
        val permalinkParser = FakePermalinkParser {
            PermalinkData.RoomLink(
                roomIdOrAlias = RoomId("!room:example.org").toRoomIdOrAlias(),
                eventId = EventId("\$Rqnc-F-dvnEYJTyHq_iKxU2bZ1CI92-kuZq3a5lr5Zg"),
            )
        }
        val document = parse("""Look <a href="https://matrix.to/#/!room:example.org/event">here</a>""", permalinkParser)
        val paragraph = document.children.single() as ParagraphNode
        assertThat(paragraph.inlineContent).isEmpty()
    }

    @Test
    fun `mx-reply content is stripped`() {
        val document = parse("<mx-reply>In reply to something</mx-reply>Actual message")
        val paragraph = document.children.single() as ParagraphNode
        assertThat(paragraph.text.text).isEqualTo("Actual message")
    }

    @Test
    fun `headers become HeaderNodes with their level and inline content`() {
        val document = parse("<h1>Title</h1><h3>Subtitle with <strong>bold</strong></h3><h6>Small</h6>")
        assertThat(document.children).hasSize(3)

        val h1 = document.children[0] as HeaderNode
        assertThat(h1.level).isEqualTo(1)
        assertThat(h1.text.text).isEqualTo("Title")

        val h3 = document.children[1] as HeaderNode
        assertThat(h3.level).isEqualTo(3)
        assertThat(h3.text.text).isEqualTo("Subtitle with bold")

        val h6 = document.children[2] as HeaderNode
        assertThat(h6.level).isEqualTo(6)
        assertThat(h6.text.text).isEqualTo("Small")
    }

    @Test
    fun `blank input produces an empty document`() {
        val document = parse("   ")
        assertThat(document.children).isEmpty()
    }

    @Test
    fun `span with data-mx-maths renders the attribute value as a formula, not its children`() {
        val document = parse("""Before <span data-mx-maths="\sin(x)">fallback text</span> after""")
        val paragraph = document.children.single() as ParagraphNode
        assertThat(paragraph.text.text).isEqualTo("Before \$\$\\sin(x)\$\$ after")
    }

    @Test
    fun `div with data-mx-maths produces a block-level formula paragraph`() {
        val document = parse("""<div data-mx-maths="\sin(x)">fallback text</div>""")
        val paragraph = document.children.single() as ParagraphNode
        assertThat(paragraph.text.text).isEqualTo("""$$\sin(x)$$""")
    }

    @Test
    fun `span without data-mx-maths parses its children as before`() {
        val document = parse("""Before <span>inline <strong>bold</strong> text</span> after""")
        val paragraph = document.children.single() as ParagraphNode
        assertThat(paragraph.text.text).isEqualTo("Before inline bold text after")
    }

    @Test
    fun `span with empty data-mx-maths is ignored`() {
        val document = parse("""Before <span data-mx-maths="">fallback text</span> after""")
        val paragraph = document.children.single() as ParagraphNode
        assertThat(paragraph.text.text).isEqualTo("Before fallback text after")
    }

    @Test
    fun `html entities in data-mx-maths are decoded`() {
        val document = parse("""<span data-mx-maths="a &amp; b">x</span>""")
        val paragraph = document.children.single() as ParagraphNode
        assertThat(paragraph.text.text).isEqualTo("\$\$" + "a & b" + "\$\$")
    }

    @Test
    fun `a maths div inside a paragraph renders the attribute value`() {
        val document = parseParagraphWithMathsDiv("x^2") { text("x^2") }
        val paragraph = document.children.single() as ParagraphNode
        assertThat(paragraph.text.text).isEqualTo("\$\$x^2\$\$")
    }

    @Test
    fun `a maths div inside a paragraph prefers the attribute over its fallback text`() {
        val document = parseParagraphWithMathsDiv("a+b") { text("WRONG") }
        val paragraph = document.children.single() as ParagraphNode
        assertThat(paragraph.text.text).isEqualTo("\$\$a+b\$\$")
        assertThat(paragraph.text.text).doesNotContain("WRONG")
    }

    @Test
    fun `a maths span inside a paragraph still renders the attribute value`() {
        val document = parse("""<p><span data-mx-maths="x^2">x^2</span></p>""")
        val paragraph = document.children.single() as ParagraphNode
        assertThat(paragraph.text.text).isEqualTo("\$\$x^2\$\$")
    }

    @Test
    fun `a plain div inside a paragraph still flattens its text`() {
        val document = parseParagraphWithMathsDiv(null) { text("plain") }
        val paragraph = document.children.single() as ParagraphNode
        assertThat(paragraph.text.text).isEqualTo("plain")
    }

    @Test
    fun `a maths div containing a nested span does not duplicate its content`() {
        val document = parseParagraphWithMathsDiv("x^2") { appendElement("span").text("x^2") }
        val paragraph = document.children.single() as ParagraphNode
        assertThat(paragraph.text.text).isEqualTo("\$\$x^2\$\$")
    }

    @Test
    fun `a well-formed table becomes a TableNode with header and body rows`() {
        val document = parse(
            """
            <table>
              <thead><tr><th>Name</th><th>Age</th></tr></thead>
              <tbody><tr><td>Alice</td><td>30</td></tr></tbody>
            </table>
            """.trimIndent(),
        )
        val table = document.children.single() as TableNode
        assertThat(table.hasHeaderRow).isTrue()
        assertThat(table.rows).hasSize(2)
        assertThat(table.columnAlignments).containsExactly(TextAlign.Start, TextAlign.Start)

        val headerRow = table.rows[0]
        assertThat(headerRow.cells).hasSize(2)
        assertThat(headerRow.cells[0].isHeader).isTrue()
        assertThat(headerRow.cells[1].isHeader).isTrue()
        assertThat(headerRow.cells[0].paragraphText()).isEqualTo("Name")

        val bodyRow = table.rows[1]
        assertThat(bodyRow.cells).hasSize(2)
        assertThat(bodyRow.cells[0].isHeader).isFalse()
        assertThat(bodyRow.cells[0].paragraphText()).isEqualTo("Alice")
        assertThat(bodyRow.cells[1].paragraphText()).isEqualTo("30")
    }

    @Test
    fun `a table without a tbody element is parsed`() {
        // Build a table whose rows sit directly under `<table>` (an implied body), which the HTML
        // parser never produces — it always inserts a `<tbody>` — so construct it by hand.
        val document = Jsoup.parse("<table></table>")
        val table = document.select("table").first()!!
        table.appendElement("tr").also { row ->
            row.appendElement("td").text("a")
            row.appendElement("td").text("b")
        }
        val parsed = DefaultHtmlMessageParser(FakePermalinkParser()).parse(document)
        val tableNode = parsed.children.single() as TableNode
        assertThat(tableNode.rows).hasSize(1)
        assertThat(tableNode.rows[0].cells).hasSize(2)
        assertThat(tableNode.rows[0].cells[0].paragraphText()).isEqualTo("a")
        assertThat(tableNode.rows[0].cells[1].paragraphText()).isEqualTo("b")
    }

    @Test
    fun `the align attribute maps to column alignment`() {
        val document = parse("""<table><tr><th align="center">A</th><th align="right">B</th></tr><tr><td>1</td><td>2</td></tr></table>""")
        val table = document.children.single() as TableNode
        assertThat(table.columnAlignments).containsExactly(TextAlign.Center, TextAlign.End)
    }

    @Test
    fun `a text-align style maps to column alignment`() {
        val document = parse(
            """<table><tr><th style="text-align: center">A</th><th style="text-align:right">B</th></tr><tr><td>1</td><td>2</td></tr></table>""",
        )
        val table = document.children.single() as TableNode
        assertThat(table.columnAlignments).containsExactly(TextAlign.Center, TextAlign.End)
    }

    @Test
    fun `a cell containing a paragraph keeps its inline formatting`() {
        val document = parse("<table><tr><td><p>Hello <strong>bold</strong></p></td></tr></table>")
        val cell = (document.children.single() as TableNode).rows[0].cells[0]
        val paragraph = cell.blocks.single() as ParagraphNode
        assertThat(paragraph.text.text).isEqualTo("Hello bold")
        assertThat(paragraph.text.spanStyles.any { it.item.fontWeight == FontWeight.Bold }).isTrue()
    }

    @Test
    fun `a cell containing a formula renders its data-mx-maths value`() {
        val document = parse("""<table><tr><td><span data-mx-maths="\sin(x)">fallback</span></td></tr></table>""")
        val cell = (document.children.single() as TableNode).rows[0].cells[0]
        val paragraph = cell.blocks.single() as ParagraphNode
        assertThat(paragraph.text.text).isEqualTo("\$\$\\sin(x)\$\$")
    }

    @Test
    fun `ragged rows are tolerated`() {
        val document = parse("<table><tr><td>a</td><td>b</td><td>c</td></tr><tr><td>d</td></tr></table>")
        val table = document.children.single() as TableNode
        assertThat(table.rows).hasSize(2)
        assertThat(table.rows[0].cells).hasSize(3)
        assertThat(table.rows[1].cells).hasSize(1)
        assertThat(table.columnAlignments).hasSize(3)
    }

    @Test
    fun `an unclosed cell is tolerated`() {
        val document = parse("<table><tr><td>a<td>b</tr></table>")
        val table = document.children.single() as TableNode
        assertThat(table.rows).hasSize(1)
        assertThat(table.rows[0].cells).hasSize(2)
        assertThat(table.rows[0].cells[0].paragraphText()).isEqualTo("a")
        assertThat(table.rows[0].cells[1].paragraphText()).isEqualTo("b")
    }

    @Test
    fun `colspan and rowspan are recorded but ignored by the layout`() {
        val document = parse("""<table><tr><td colspan="2" rowspan="3">x</td></tr></table>""")
        val cell = (document.children.single() as TableNode).rows[0].cells[0]
        assertThat(cell.colSpan).isEqualTo(2)
        assertThat(cell.rowSpan).isEqualTo(3)
    }

    @Test
    fun `a table with no rows degrades to its text content`() {
        val document = parse("<table><caption>Just a caption</caption></table>")
        val paragraph = document.children.single() as ParagraphNode
        assertThat(paragraph.text.text).isEqualTo("Just a caption")
    }

    private fun TableCellNode.paragraphText(): String =
        (blocks.single() as ParagraphNode).text.text

    /**
     * Builds a `<p>` holding a `<div data-mx-maths="…">…</div>` by hand. jsoup's HTML parser
     * auto-closes a `<p>` when it meets a block-level `<div>`, so the gateway's wire shape — a maths
     * `<div>` nested inside a paragraph — can only be reproduced by appending the div directly.
     */
    private fun parseParagraphWithMathsDiv(
        maths: String?,
        configure: Element.() -> Unit,
    ) = DefaultHtmlMessageParser(FakePermalinkParser()).parse(
        Jsoup.parse("<p></p>").apply {
            val div = selectFirst("p")!!.appendElement("div")
            if (maths != null) div.attr("data-mx-maths", maths)
            div.configure()
        },
    )

    private fun parse(
        html: String,
        permalinkParser: FakePermalinkParser = FakePermalinkParser(),
    ) = DefaultHtmlMessageParser(permalinkParser).parse(Jsoup.parse(html))
}
