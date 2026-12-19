/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.htmlrenderer.impl

import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import io.element.android.libraries.htmlrenderer.api.BlockNode
import io.element.android.libraries.htmlrenderer.api.CodeBlockNode
import io.element.android.libraries.htmlrenderer.api.DocumentNode
import io.element.android.libraries.htmlrenderer.api.HeaderNode
import io.element.android.libraries.htmlrenderer.api.HtmlMessageParser
import io.element.android.libraries.htmlrenderer.api.HtmlMessageParser.Companion.INLINE_CODE_ANNOTATION_TAG
import io.element.android.libraries.htmlrenderer.api.HtmlMessageParser.Companion.LINK_ANNOTATION_TAG
import io.element.android.libraries.htmlrenderer.api.ListItemNode
import io.element.android.libraries.htmlrenderer.api.ListNode
import io.element.android.libraries.htmlrenderer.api.MentionNodeContent
import io.element.android.libraries.htmlrenderer.api.ParagraphNode
import io.element.android.libraries.htmlrenderer.api.QuoteNode
import io.element.android.libraries.htmlrenderer.api.TableCellNode
import io.element.android.libraries.htmlrenderer.api.TableNode
import io.element.android.libraries.htmlrenderer.api.TableRowNode
import io.element.android.libraries.htmlrenderer.api.spans.InlineCodeSpanStyle
import io.element.android.libraries.matrix.api.permalink.PermalinkData
import io.element.android.libraries.matrix.api.permalink.PermalinkParser
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

/**
 * Recursive-descent [HtmlMessageParser] over a (sanitized) jsoup [Document].
 *
 * Block-level elements become their matching [BlockNode]; consecutive inline nodes are
 * coalesced into a single [ParagraphNode] whose text is an [AnnotatedString].
 */
@ContributesBinding(AppScope::class)
class DefaultHtmlMessageParser(
    private val permalinkParser: PermalinkParser,
) : HtmlMessageParser {
    override fun parse(document: Document): DocumentNode {
        return DocumentNode(children = parseBlocks(document.body()))
    }

    /**
     * Walks the children of [parent], emitting a block node for each block-level element and
     * buffering runs of inline content into [ParagraphNode]s in between.
     */
    private fun parseBlocks(parent: Element): ImmutableList<BlockNode> {
        val blocks = mutableListOf<BlockNode>()
        val inlineBuffer = mutableListOf<Node>()

        fun flushInline() {
            if (inlineBuffer.isNotEmpty()) {
                buildParagraph(inlineBuffer)?.let(blocks::add)
                inlineBuffer.clear()
            }
        }

        for (node in parent.childNodes()) {
            when (node) {
                // The fallback reply content is never rendered.
                is Element if node.tagName() == TAG_MX_REPLY -> Unit
                is Element if node.isBlockLevel() -> {
                    flushInline()
                    parseBlock(node)?.let(blocks::add)
                }
                else -> inlineBuffer.add(node)
            }
        }
        flushInline()
        return blocks.toImmutableList()
    }

    private fun parseBlock(element: Element): BlockNode? = when (val tag = element.tagName()) {
        TAG_P -> buildParagraph(element.childNodes())
        TAG_PRE -> CodeBlockNode(code = element.wholeText().trimEnd('\n'))
        TAG_BLOCKQUOTE -> QuoteNode(children = parseBlocks(element))
        TAG_UL -> buildList(element, ordered = false)
        TAG_OL -> buildList(element, ordered = true)
        in HEADER_TAGS -> buildHeader(element, level = tag.removePrefix("h").toInt())
        TAG_DIV -> {
            val maths = element.attr(ATTR_MX_MATHS)
            if (maths.isNotEmpty()) ParagraphNode(text = AnnotatedString("$$" + maths + "$$")) else null
        }
        TAG_TABLE -> buildTable(element)
        else -> null
    }

    private fun buildList(element: Element, ordered: Boolean): ListNode {
        val startIndex = if (ordered) element.attr("start").toIntOrNull() ?: 1 else 1
        val items = element.childNodes()
            .filterIsInstance<Element>()
            .filter { it.tagName() == TAG_LI }
            .map { ListItemNode(children = parseBlocks(it)) }
            .toImmutableList()
        return ListNode(ordered = ordered, startIndex = startIndex, items = items)
    }

    /**
     * Builds a [TableNode] from a `<table>` element, or `null` when it holds no rows (in which case
     * [parseBlock] falls through and the table's text content degrades to the usual run-together
     * paragraph — today's behaviour, not a regression).
     *
     * Rows are collected from `<tr>` children whether they sit directly under `<table>` or inside a
     * `<thead>`/`<tbody>`/`<tfoot>` wrapper, so an implied body (no `<tbody>`) parses identically to
     * an explicit one. `colspan`/`rowspan` are recorded on the cell but not laid out.
     */
    private fun buildTable(element: Element): BlockNode? {
        val rows = mutableListOf<TableRowNode>()
        var firstRowAlignments: List<TextAlign> = emptyList()
        var hasHeaderRow = false
        var isFirstRow = true

        fun buildRow(tr: Element): TableRowNode {
            val cells = mutableListOf<TableCellNode>()
            val alignments = mutableListOf<TextAlign>()
            for (child in tr.childNodes()) {
                if (child !is Element) continue
                val isHeader = child.tagName() == TAG_TH
                if (!isHeader && child.tagName() != TAG_TD) continue
                alignments.add(cellAlignment(child))
                cells.add(
                    TableCellNode(
                        blocks = parseBlocks(child),
                        isHeader = isHeader,
                        colSpan = child.attr(ATTR_COLSPAN).toIntOrNull() ?: 1,
                        rowSpan = child.attr(ATTR_ROWSPAN).toIntOrNull() ?: 1,
                    ),
                )
            }
            if (isFirstRow) {
                isFirstRow = false
                firstRowAlignments = alignments
                hasHeaderRow = cells.any { it.isHeader }
            }
            return TableRowNode(cells = cells.toImmutableList())
        }

        for (child in element.childNodes()) {
            if (child !is Element) continue
            when (child.tagName()) {
                TAG_THEAD, TAG_TBODY, TAG_TFOOT -> child.childNodes()
                    .filterIsInstance<Element>()
                    .filter { it.tagName() == TAG_TR }
                    .forEach { rows.add(buildRow(it)) }
                TAG_TR -> rows.add(buildRow(child))
                // caption, colgroup, whitespace: ignored
            }
        }

        if (rows.isEmpty()) {
            // Degrade to the table's flattened text content — today's behaviour, not a regression.
            return buildParagraph(element.childNodes())
        }

        val columnCount = rows.maxOf { it.cells.size }
        val columnAlignments = (0 until columnCount).map { column ->
            firstRowAlignments.getOrNull(column) ?: TextAlign.Start
        }.toImmutableList()
        return TableNode(
            rows = rows.toImmutableList(),
            hasHeaderRow = hasHeaderRow,
            columnAlignments = columnAlignments,
        )
    }

    /**
     * Maps a cell's `align` attribute (or a `style="text-align: …"` declaration) to a [TextAlign],
     * defaulting to [TextAlign.Start]. The gateway strips both attributes on the wire, so this is
     * defensive: it only kicks in for senders that emit them.
     */
    private fun cellAlignment(cell: Element): TextAlign {
        val align = cell.attr("align").trim().lowercase()
        val style = cell.attr("style").filterNot(Char::isWhitespace).lowercase()
        return when {
            align == "center" || style.contains("text-align:center") -> TextAlign.Center
            align == "right" || style.contains("text-align:right") -> TextAlign.End
            else -> TextAlign.Start
        }
    }

    /** Builds a [ParagraphNode] from a run of inline [nodes], or `null` if it holds no content. */
    private fun buildParagraph(nodes: List<Node>): ParagraphNode? {
        return buildInlineContent(nodes)?.let { ParagraphNode(text = it.text, inlineContent = it.inlineContent) }
    }

    /** Builds a [HeaderNode] of the given [level] from the inline content of [element], or `null` if empty. */
    private fun buildHeader(element: Element, level: Int): HeaderNode? {
        return buildInlineContent(element.childNodes())?.let {
            HeaderNode(level = level, text = it.text, inlineContent = it.inlineContent)
        }
    }

    private fun buildInlineContent(nodes: List<Node>): InlineContentBuilder.Result? {
        val builder = InlineContentBuilder()
        nodes.forEach { builder.append(it) }
        return builder.build()
    }

    /**
     * Accumulates inline nodes into an [AnnotatedString] plus a map of mention placeholders.
     * A fresh instance is used for each paragraph so placeholder ids stay local to it.
     */
    private inner class InlineContentBuilder {
        private val builder = AnnotatedString.Builder()
        private val mentions = mutableMapOf<String, MentionNodeContent>()
        private var mentionCount = 0

        fun append(node: Node) {
            when (node) {
                is TextNode -> builder.append(node.text())
                is Element -> appendElement(node)
                else -> Unit
            }
        }

        private fun appendElement(element: Element) {
            // A `<span>` or `<div>` carrying `data-mx-maths` renders the attribute as a `$$…$$` formula
            // and drops its fallback children. Checked before tag dispatch so a maths `<div>` nested
            // inside a `<p>` (the gateway's wire shape) is handled identically to an inline `<span>`.
            val maths = element.attr(ATTR_MX_MATHS)
            if (maths.isNotEmpty()) {
                // FORK (Stoa): a `<span data-mx-maths="x">` used to emit `$x$`, which the inline
                // detector's price-protection rule (content must contain `\`, `^` or `_`) then
                // rejected for a bare variable — the formula rendered as literal text. Both span
                // and div now emit `$$…$$`, which the display rules always accept. The Compose
                // renderer draws an inline-content formula the same way for both, so nothing
                // else changes.
                builder.append("$$" + maths + "$$")
                return
            }
            when (element.tagName()) {
                TAG_BR -> builder.append("\n")
                TAG_B, TAG_STRONG -> withStyle(SpanStyle(fontWeight = FontWeight.Bold), element)
                TAG_I, TAG_EM -> withStyle(SpanStyle(fontStyle = FontStyle.Italic), element)
                TAG_U -> withStyle(SpanStyle(textDecoration = TextDecoration.Underline), element)
                TAG_DEL, TAG_STRIKE_SHORT, TAG_STRIKE -> withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough), element)
                TAG_CODE -> appendInlineCode(element)
                TAG_A -> appendLink(element)
                TAG_MX_REPLY -> Unit
                // Unknown inline wrapper: keep its text so nothing is dropped.
                else -> appendChildren(element)
            }
        }

        private fun appendChildren(element: Element) {
            element.childNodes().forEach { append(it) }
        }

        private fun withStyle(style: SpanStyle, element: Element) {
            val start = builder.length
            appendChildren(element)
            builder.addStyle(style, start, builder.length)
        }

        /**
         * Renders an inline `<code>` as monospaced text and annotates the range so the renderer can
         * apply a code background. A `<code>` inside a `<pre>` never reaches here: the `<pre>` is
         * turned into a [CodeBlockNode] from its raw text.
         */
        private fun appendInlineCode(element: Element) {
            val start = builder.length
            appendChildren(element)
            if (builder.length > start) {
                builder.addStyle(InlineCodeSpanStyle, start, builder.length)
                builder.addStringAnnotation(INLINE_CODE_ANNOTATION_TAG, "", start, builder.length)
            }
        }

        private fun appendLink(element: Element) {
            val href = element.attr("href")
            val mention = href.takeIf { it.isNotEmpty() }?.let { resolveMention(element, it) }
            if (mention != null) {
                val id = "$MENTION_ID_PREFIX${mentionCount++}"
                mentions[id] = mention
                builder.appendInlineContent(id, mention.displayText)
                return
            }
            // Only the link range is annotated; the visual style (color, ...) is applied by the renderer.
            val start = builder.length
            appendChildren(element)
            if (href.isNotEmpty() && builder.length > start) {
                builder.addStringAnnotation(LINK_ANNOTATION_TAG, href, start, builder.length)
            }
        }

        private fun resolveMention(element: Element, href: String): MentionNodeContent? {
            return when (val permalink = permalinkParser.parse(href)) {
                is PermalinkData.UserLink -> MentionNodeContent.User(
                    displayText = element.text(),
                    userId = permalink.userId,
                )
                is PermalinkData.RoomLink -> if (permalink.eventId == null) {
                    MentionNodeContent.Room(
                        displayText = element.text(),
                        roomIdOrAlias = permalink.roomIdOrAlias,
                    )
                } else {
                    // A link to a specific event is a regular link, not a mention pill.
                    null
                }
                else -> null
            }
        }

        fun build(): Result? {
            val text = builder.toAnnotatedString()
            if (text.isBlank() && mentions.isEmpty()) return null
            return Result(
                text = text,
                inlineContent = mentions.toImmutableMap(),
            )
        }

        /** The flattened inline content of a block: styled text plus its inline-content placeholders. */
        inner class Result(
            val text: AnnotatedString,
            val inlineContent: ImmutableMap<String, MentionNodeContent>,
        )
    }
}

/**
 * Tags that start a new block-level node. A `<div>` carrying `data-mx-maths` is display math and is
 * also block-level (it becomes a formula paragraph); anything else is treated as inline content.
 */
private fun Element.isBlockLevel(): Boolean =
    tagName() in BLOCK_TAGS || (tagName() == TAG_DIV && attr(ATTR_MX_MATHS).isNotEmpty())

private val HEADER_TAGS = setOf("h1", "h2", "h3", "h4", "h5", "h6")

private val BLOCK_TAGS = setOf(TAG_P, TAG_PRE, TAG_BLOCKQUOTE, TAG_UL, TAG_OL, TAG_TABLE) + HEADER_TAGS

private const val TAG_P = "p"
private const val TAG_PRE = "pre"
private const val TAG_BLOCKQUOTE = "blockquote"
private const val TAG_UL = "ul"
private const val TAG_OL = "ol"
private const val TAG_LI = "li"
private const val TAG_TABLE = "table"
private const val TAG_THEAD = "thead"
private const val TAG_TBODY = "tbody"
private const val TAG_TFOOT = "tfoot"
private const val TAG_TR = "tr"
private const val TAG_TH = "th"
private const val TAG_TD = "td"
private const val TAG_BR = "br"
private const val TAG_SPAN = "span"
private const val TAG_B = "b"
private const val TAG_STRONG = "strong"
private const val TAG_I = "i"
private const val TAG_EM = "em"
private const val TAG_U = "u"
private const val TAG_DEL = "del"
private const val TAG_STRIKE_SHORT = "s"
private const val TAG_STRIKE = "strike"
private const val TAG_CODE = "code"
private const val TAG_A = "a"
private const val TAG_DIV = "div"
private const val TAG_MX_REPLY = "mx-reply"
private const val ATTR_MX_MATHS = "data-mx-maths"
private const val ATTR_COLSPAN = "colspan"
private const val ATTR_ROWSPAN = "rowspan"

private const val MENTION_ID_PREFIX = "mention_"
