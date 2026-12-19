/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.messagecomposer

import io.element.android.libraries.htmlrenderer.api.detectFormulas
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import org.jsoup.parser.Tag

/**
 * Builds the `formatted_body` for a rich-editor draft: the editor's HTML with every formula found
 * in its text nodes wrapped in `<span data-mx-maths="<escaped LaTeX>">$$…$$</span>`, so a message
 * composed in the rich editor carries the same `data-mx-maths` markup the Markdown composer and the
 * gateway produce, and other Matrix clients render the maths instead of showing the TeX source.
 *
 * Returns `null` when the HTML contains no formula, so callers keep the editor's HTML untouched.
 * Text inside code elements is left alone, as are the attributes of existing elements.
 */
fun richMathsFormattedBody(html: String): String? {
    if (!html.contains('$')) return null
    val document = Jsoup.parseBodyFragment(html)
    document.outputSettings().prettyPrint(false)
    var replacements = 0
    for (node in textNodes(document.body())) {
        val text = node.wholeText
        val spans = detectFormulas(text)
        if (spans.isEmpty()) continue
        val nodes = mutableListOf<Node>()
        var cursor = 0
        for (span in spans) {
            if (span.start > cursor) {
                nodes.add(TextNode(text.substring(cursor, span.start)))
            }
            val element = Element(Tag.valueOf("span"), "")
            element.attr(ATTR_MX_MATHS, span.latex)
            element.appendText(text.substring(span.start, span.end))
            nodes.add(element)
            cursor = span.end
            replacements++
        }
        if (cursor < text.length) {
            nodes.add(TextNode(text.substring(cursor)))
        }
        val first = nodes.first()
        node.replaceWith(first)
        var previous = first
        for (next in nodes.drop(1)) {
            previous.after(next)
            previous = next
        }
    }
    if (replacements == 0) return null
    return document.body().html()
}

/** Every text node under [root] that is not inside an element whose text is not rendered as prose. */
private fun textNodes(root: Element): List<TextNode> {
    val out = mutableListOf<TextNode>()
    fun collect(element: Element) {
        for (child in element.childNodes()) {
            when (child) {
                is TextNode -> out.add(child)
                is Element -> if (child.normalName() !in CODE_TAGS) collect(child)
            }
        }
    }
    collect(root)
    return out
}

private val CODE_TAGS = setOf("code", "pre", "kbd", "samp", "script", "style", "svg")
private const val ATTR_MX_MATHS = "data-mx-maths"
