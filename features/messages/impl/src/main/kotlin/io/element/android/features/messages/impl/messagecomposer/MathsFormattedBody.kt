/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.messagecomposer

import io.element.android.libraries.htmlrenderer.api.detectFormulas
import org.commonmark.parser.Parser
import org.commonmark.renderer.html.HtmlRenderer

/**
 * Builds the `formatted_body` for a markdown draft, or `null` when the draft contains no `$$…$$`
 * formula. Returning `null` keeps the send path identical to the no-formula case — the SDK turns
 * the markdown into HTML itself — so the overwhelming majority of messages are untouched.
 *
 * When a formula is present the markdown is rendered to HTML with CommonMark (so bold, lists,
 * links and the rest of the markdown survive) and the formula text in that HTML is then wrapped
 * in `<span data-mx-maths="<escaped LaTeX>">$$…$$</span>` spans by [richMathsFormattedBody] — the
 * same shape the rich editor and the gateway produce, so other clients render the maths instead
 * of showing the TeX source. Only the send path may call this; received content is rendered
 * elsewhere.
 */
fun mathsFormattedBody(markdown: String): String? {
    if (detectFormulas(markdown).isEmpty()) return null
    val html = htmlRenderer.render(markdownParser.parse(markdown)).trimEnd('\n')
    return richMathsFormattedBody(html) ?: html
}

private val markdownParser: Parser = Parser.builder().build()
private val htmlRenderer: HtmlRenderer = HtmlRenderer.builder().build()
