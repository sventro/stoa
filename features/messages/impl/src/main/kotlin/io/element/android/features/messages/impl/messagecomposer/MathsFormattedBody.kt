/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.messagecomposer

import io.element.android.libraries.htmlrenderer.api.detectFormulas

/**
 * Builds the `formatted_body` for a markdown draft, or `null` when the draft contains no `$$…$$`
 * formula. Returning `null` keeps the send path identical to today for the no-formula case, so
 * callers pass `htmlBody = null` and the overwhelming majority of messages are untouched.
 *
 * This is deliberately NOT a markdown→HTML converter. When a formula is present it emits a single
 * `<p>` whose non-formula text is HTML-escaped literal text (newlines become `<br>`) and whose
 * formulas become `<span data-mx-maths="<escaped LaTeX>">$$<escaped LaTeX>$$</span>` — the inner
 * text is the readable `$$…$$` fallback for clients that ignore the attribute. Only the send path
 * may call this; received content is rendered elsewhere.
 */
fun mathsFormattedBody(markdown: String): String? {
    val spans = detectFormulas(markdown)
    if (spans.isEmpty()) return null

    val out = StringBuilder(markdown.length + 24)
    out.append("<p>")
    var cursor = 0
    for (span in spans) {
        appendEscapedText(out, markdown, cursor, span.start)
        out.append("<span data-mx-maths=\"").append(escapeHtml(span.latex)).append("\">\$\$")
            .append(escapeHtml(span.latex)).append("\$\$</span>")
        cursor = span.end
    }
    appendEscapedText(out, markdown, cursor, markdown.length)
    out.append("</p>")
    return out.toString()
}

/** Appends `text[from]..text[until - 1]` with `&`, `<`, `>` escaped and newlines as `<br>`. */
private fun appendEscapedText(out: StringBuilder, text: String, from: Int, until: Int) {
    for (i in from until until) {
        when (val c = text[i]) {
            '&' -> out.append("&amp;")
            '<' -> out.append("&lt;")
            '>' -> out.append("&gt;")
            '\n' -> out.append("<br>")
            else -> out.append(c)
        }
    }
}

/** Escapes `&`, `<`, `>`, `"` so [text] is safe both inside an attribute value and as text content. */
private fun escapeHtml(text: String): String {
    val out = StringBuilder(text.length)
    for (c in text) {
        when (c) {
            '&' -> out.append("&amp;")
            '<' -> out.append("&lt;")
            '>' -> out.append("&gt;")
            '"' -> out.append("&quot;")
            else -> out.append(c)
        }
    }
    return out.toString()
}
