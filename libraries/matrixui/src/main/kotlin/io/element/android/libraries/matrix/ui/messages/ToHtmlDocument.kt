/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2023-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.matrix.ui.messages

import io.element.android.libraries.matrix.api.permalink.PermalinkData
import io.element.android.libraries.matrix.api.permalink.PermalinkParser
import io.element.android.libraries.matrix.api.timeline.item.event.FormattedBody
import io.element.android.libraries.matrix.api.timeline.item.event.MessageFormat
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Document.OutputSettings
import org.jsoup.safety.Safelist

/**
 * Converts the HTML string [FormattedBody.body] to a [Document] by parsing it.
 * If the message is not formatted, the format is not [MessageFormat.HTML], or nothing renderable is left once the
 * unsupported tags have been removed, we return `null` so that the plain text body is used instead.
 *
 * This will also make sure mentions are prefixed with `@`.
 *
 * @param permalinkParser the parser to use to parse the mentions.
 * @param prefix if not null, the prefix will be inserted at the beginning of the message.
 */
fun FormattedBody.toHtmlDocument(
    permalinkParser: PermalinkParser,
    prefix: String? = null,
): Document? {
    return takeIf { it.format == MessageFormat.HTML }?.body
        // Trim whitespace at the end to avoid having wrong rendering of the message.
        // We don't trim the start in case it's used as indentation.
        ?.trimEnd()
        ?.let { formattedBody ->
            val dom = if (prefix != null) {
                CustomHtmlToDomParser.document("$prefix $formattedBody")
            } else {
                CustomHtmlToDomParser.document(formattedBody)
            }

            // Prepend `@` to mentions
            fixMentions(dom, permalinkParser)

            dom.takeIf { it.text().isNotBlank() }
        }
}

private fun fixMentions(
    dom: Document,
    permalinkParser: PermalinkParser,
) {
    val links = dom.getElementsByTag("a")
    links.forEach {
        if (it.hasAttr("href")) {
            val link = permalinkParser.parse(it.attr("href"))
            if (link is PermalinkData.UserLink && !it.text().startsWith("@")) {
                it.prependText("@")
            }
        }
    }
}

/** Custom Html to DOM parser, based on the one included in the rich text editor library. */
private object CustomHtmlToDomParser {
    fun document(html: String): Document {
        val outputSettings = OutputSettings().prettyPrint(false).indentAmount(0)
        val cleanHtml = Jsoup.clean(html, "", safeList, outputSettings)
        return Jsoup.parse(cleanHtml)
    }

    private val safeList = Safelist()
        .addTags(
            "a",
            "b",
            "strong",
            "i",
            "em",
            "u",
            "del",
            "code",
            "ul",
            "ol",
            "li",
            "pre",
            "blockquote",
            "p",
            "br",
            "h1",
            "h2",
            "h3",
            "h4",
            "h5",
            "h6",
            // Inline and block wrappers carrying maths. Without these the sanitiser unwraps the
            // element and drops the attribute, leaving only the bare TeX children — which then
            // matches no formula detector, so agent-sent formulas render as source.
            "span",
            "div",
            // Tables (#25): allow the read path to render them instead of dropping the structure.
            "table",
            "thead",
            "tbody",
            "tfoot",
            "tr",
            "th",
            "td",
            // Add custom `mx-reply` tag, even if it's just to remove its contents from the plain text version of the message
            "mx-reply"
        )
        .addAttributes("a", "href", "data-mention-type", "contenteditable")
        // Maths markup: the source of truth for a formula, consumed by the HTML renderer parser.
        .addAttributes("span", "data-mx-maths")
        .addAttributes("div", "data-mx-maths")
        .addAttributes("ol", "start")
        .addAttributes("th", "align", "colspan", "rowspan")
        .addAttributes("td", "align", "colspan", "rowspan")
}
