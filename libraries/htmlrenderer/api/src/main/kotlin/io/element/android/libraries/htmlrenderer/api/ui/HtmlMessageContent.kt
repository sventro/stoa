/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.htmlrenderer.api.ui

import android.content.ClipData
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.hrm.latex.renderer.Latex
import com.hrm.latex.renderer.model.LatexConfig
import com.hrm.latex.renderer.model.LatexTheme
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.element.android.compound.theme.ElementTheme
import io.element.android.libraries.designsystem.components.AUTO_LINK_TAG
import io.element.android.libraries.designsystem.components.linkify
import io.element.android.libraries.designsystem.text.toPx
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.htmlrenderer.api.BlockNode
import io.element.android.libraries.htmlrenderer.api.CodeBlockNode
import io.element.android.libraries.htmlrenderer.api.DocumentNode
import io.element.android.libraries.htmlrenderer.api.HeaderNode
import io.element.android.libraries.htmlrenderer.api.HtmlMessageParser.Companion.INLINE_CODE_ANNOTATION_TAG
import io.element.android.libraries.htmlrenderer.api.HtmlMessageParser.Companion.LINK_ANNOTATION_TAG
import io.element.android.libraries.htmlrenderer.api.ListNode
import io.element.android.libraries.htmlrenderer.api.MentionNodeContent
import io.element.android.libraries.htmlrenderer.api.ParagraphNode
import io.element.android.libraries.htmlrenderer.api.QuoteNode
import io.element.android.libraries.htmlrenderer.api.TableCellNode
import io.element.android.libraries.htmlrenderer.api.TableNode
import io.element.android.libraries.htmlrenderer.api.TableRowNode
import io.element.android.libraries.matrix.api.core.UserId
import io.element.android.libraries.ui.common.layout.ContentAvoidingLayout
import io.element.android.libraries.ui.common.layout.ContentAvoidingLayoutData
import io.element.android.libraries.ui.strings.CommonStrings
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.launch

/**
 * Renders a parsed message tree ([DocumentNode]) as native Compose content.
 *
 * The renderer is stateless: it is driven entirely by [node] and reports interactions
 * through the callbacks. It performs no HTML parsing itself.
 *
 * @param node the root HTML node of the parsed message tree to render.
 * @param modifier the [Modifier] to be applied to the layout.
 * @param currentUserId the current user ID, if known. This can be used to display UI sent by/owned by the current user differently.
 * @param onLinkClick invoked with the target URL when a link is tapped.
 * @param onLinkLongClick invoked with the target URL when a link is long-pressed.
 * @param onMentionClick invoked when a mention pill is tapped.
 * @param onContentLayoutChange invoked with the measured layout of the very last rendered
 * [ParagraphNode], so the timeline can lay out the timestamp around it. It is only wired to that
 * last paragraph, and only when it is not nested inside a [CodeBlockNode] or [QuoteNode] — in which
 * case no measurement is reported.
 */
@Composable
fun HtmlMessageContent(
    node: DocumentNode,
    modifier: Modifier = Modifier,
    currentUserId: UserId? = null,
    onLinkClick: (url: String, text: String) -> Unit = { _, _ -> },
    onLinkLongClick: (url: String, text: String) -> Unit = { _, _ -> },
    onMentionClick: (MentionNodeContent) -> Unit = {},
    onContentLayoutChange: (ContentAvoidingLayoutData) -> Unit = {},
) {
    val measuredParagraph = remember(node) { node.lastBlockNode() }
    val context = remember(
        currentUserId,
        onLinkClick,
        onLinkLongClick,
        onMentionClick,
        measuredParagraph,
        onContentLayoutChange
    ) {
        RenderContext(
            currentUserId = currentUserId,
            onLinkClick = onLinkClick,
            onLinkLongClick = onLinkLongClick,
            onMentionClick = onMentionClick,
            lastBlockNode = measuredParagraph,
            onContentLayoutChange = onContentLayoutChange,
        )
    }
    BlockNodes(nodes = node.children, context = context, modifier = modifier)
}

/** Interaction callbacks and state threaded through the render tree. */
@Immutable
private data class RenderContext(
    val currentUserId: UserId?,
    val onLinkClick: (url: String, text: String) -> Unit,
    val onLinkLongClick: (url: String, text: String) -> Unit,
    val onMentionClick: (MentionNodeContent) -> Unit,
    // The latest descendant BlockNode of the root DocumentNode
    val lastBlockNode: BlockNode?,
    val onContentLayoutChange: (ContentAvoidingLayoutData) -> Unit,
)

internal fun BlockNode.lastBlockNode(): BlockNode? = when (this) {
    is ParagraphNode -> this
    is DocumentNode -> children.lastOrNull()?.lastBlockNode()
    is ListNode -> this
    is QuoteNode -> this
    is CodeBlockNode -> this
    is HeaderNode -> this
    is TableNode -> this
}

@Composable
private fun BlockNodes(
    nodes: ImmutableList<BlockNode>,
    context: RenderContext,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(BlockSpacing),
    ) {
        nodes.forEach { BlockNodeView(node = it, context = context) }
    }
}

@Composable
private fun BlockNodeView(
    node: BlockNode,
    context: RenderContext,
    modifier: Modifier = Modifier,
) {
    if (node === context.lastBlockNode && node !is ParagraphNode && node !is HeaderNode) {
        SideEffect { context.onContentLayoutChange(ContentAvoidingLayoutData.NotOverlapping) }
    }

    when (node) {
        is DocumentNode -> BlockNodes(nodes = node.children, context = context, modifier = modifier)
        is ParagraphNode -> {
            ParagraphView(node = node, context = context, modifier = modifier)
        }
        is HeaderNode -> HeaderView(node = node, context = context, modifier = modifier)
        is CodeBlockNode -> CodeBlockView(node = node, modifier = modifier)
        is QuoteNode -> QuoteView(node = node, context = context, modifier = modifier)
        is ListNode -> ListView(node = node, context = context, modifier = modifier)
        is TableNode -> TableBlockView(node = node, context = context, modifier = modifier)
    }
}

@Composable
private fun ParagraphView(
    node: ParagraphNode,
    context: RenderContext,
    modifier: Modifier = Modifier,
) {
    // Only the last rendered paragraph (and only when not inside a code block / quote) reports its
    // measured last line to the timeline.
    val measureLastLine = if (node === context.lastBlockNode) {
        ContentAvoidingLayout.measureLastTextLine(onContentLayoutChange = context.onContentLayoutChange)
    } else {
        null
    }
    TextBlock(
        text = node.text,
        inlineContent = node.inlineContent,
        textStyle = LocalTextStyle.current,
        context = context,
        modifier = modifier,
        onTextLayout = { measureLastLine?.invoke(it) },
    )
}

@Composable
private fun HeaderView(
    node: HeaderNode,
    context: RenderContext,
    modifier: Modifier = Modifier,
) {
    // Only the last rendered paragraph (and only when not inside a code block / quote) reports its
    // measured last line to the timeline.
    val measureLastLine = if (node === context.lastBlockNode) {
        ContentAvoidingLayout.measureLastTextLine(onContentLayoutChange = context.onContentLayoutChange)
    } else {
        null
    }
    TextBlock(
        text = node.text,
        inlineContent = node.inlineContent,
        textStyle = headerTextStyle(node.level),
        context = context,
        modifier = modifier,
        onTextLayout = { measureLastLine?.invoke(it) }
    )
}

/**
 * Renders an inline-content block (a paragraph or a header) as a [Text] with [textStyle], applying
 * link styling, the inline-code background boxes, mention/image inline content and link taps.
 */
@Composable
private fun TextBlock(
    text: AnnotatedString,
    inlineContent: ImmutableMap<String, MentionNodeContent>,
    textStyle: TextStyle,
    context: RenderContext,
    modifier: Modifier = Modifier,
    onTextLayout: (TextLayoutResult) -> Unit = {},
) {
    val linkColor = ElementTheme.colors.textLinkExternal
    val codeBackgroundColor = ElementTheme.colors.bgSubtleSecondary
    val codeBorderColor = ElementTheme.colors.borderInteractiveSecondary

    // A lone `$$…$$` block deliberately takes the SAME path as inline maths below rather than the
    // library's standalone composable. The standalone path draws the LaTeX source when its internal
    // state is not ready, which is what made formula-only messages show raw TeX while ordinary
    // messages — where the formula sits in a paragraph — rendered correctly.
    val styledText = remember(text, linkColor) {
        text.linkify(SpanStyle(color = linkColor))
            .applyLinkStyles(linkColor = linkColor)
            // Authored `<a href>` arrives as a Compose LinkAnnotation.Url, and Text opens those
            // itself before any tap handler we attach can see them. Rewriting them into the same
            // string annotation the detected values use puts every link on one code path, which is
            // what makes tap-to-copy apply to both.
            .asCopyableLinks()
    }
    val formulaContent = rememberFormulaContent(styledText, textStyle)
    val resolvedInlineContent = rememberMentionInlineContent(inlineContent, context)
    val finalText = formulaContent?.text ?: styledText
    val finalInlineContent = if (formulaContent == null) {
        resolvedInlineContent
    } else {
        (resolvedInlineContent + formulaContent.inlineContent).toImmutableMap()
    }
    val layoutResult = remember { mutableStateOf<TextLayoutResult?>(null) }
    val clipboard = LocalClipboard.current
    val coroutineScope = rememberCoroutineScope()
    val androidContext = LocalContext.current
    val copyLabel = stringResource(CommonStrings.action_copy_to_clipboard)
    Text(
        text = finalText,
        modifier = modifier
            .drawInlineCodeBackgrounds(finalText, layoutResult, codeBackgroundColor, codeBorderColor, LocalDensity.current)
            .linkTapHandler(
                finalText,
                layoutResult,
                context,
                onCopy = { value ->
                    coroutineScope.launch {
                        clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(copyLabel, value)))
                    }
                    Toast.makeText(androidContext, value, Toast.LENGTH_SHORT).show()
                },
            ),
        style = textStyle,
        color = ElementTheme.colors.textPrimary,
        inlineContent = finalInlineContent,
        onTextLayout = { result ->
            layoutResult.value = result
            onTextLayout(result)
        },
    )
}

/** Maps an `<h1>`–`<h6>` [level] to a Compound typography style, largest first. */
@Composable
private fun headerTextStyle(level: Int): TextStyle = when (level) {
    // For safety reasons, use the same style for H1 and H2, to avoid people using H1 for 'shouting' spam that fills the timeline with huge text
    1, 2 -> ElementTheme.typography.fontHeadingLgBold
    3 -> ElementTheme.typography.fontHeadingMdBold
    4 -> ElementTheme.typography.fontHeadingSmMedium
    5 -> ElementTheme.typography.fontBodyLgMedium
    else -> ElementTheme.typography.fontBodyMdMedium
}

@Composable
private fun CodeBlockView(
    node: CodeBlockNode,
    modifier: Modifier = Modifier,
) {
    val coroutineScope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val localClipboard = LocalClipboard.current
    val clipDataLabel = stringResource(CommonStrings.common_code_block)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .border(width = 1.dp, color = ElementTheme.colors.borderInteractiveSecondary, shape = RoundedCornerShape(8.dp))
            .background(ElementTheme.colors.bgSubtleSecondary)
            .height(IntrinsicSize.Min)
            .combinedClickable(
                onClick = {},
                onLongClick = {
                    coroutineScope.launch {
                        localClipboard.setClipEntry(ClipEntry(ClipData.newPlainText(clipDataLabel, node.code)))
                    }
                },
                onLongClickLabel = stringResource(CommonStrings.action_copy_to_clipboard),
            ),
    ) {
        Text(
            modifier = Modifier.horizontalScroll(scrollState).padding(horizontal = 12.dp, vertical = 8.dp),
            text = node.code,
            style = ElementTheme.typography.fontBodySmRegular.copy(fontFamily = FontFamily.Monospace),
            color = ElementTheme.colors.textPrimary,
            softWrap = false,
        )

        // Previews and screenshots can't render the fading edge gradients properly, everything is obscured by them, so we skip them in the preview mode.
        if (LocalInspectionMode.current.not() && (scrollState.canScrollForward || scrollState.canScrollBackward)) {
            val progress by remember {
                derivedStateOf {
                    scrollState.value.toFloat() / scrollState.maxValue
                }
            }

            val alpha by animateFloatAsState(targetValue = progress, label = "CodeBlockViewScrollAlpha")

            // Draw a fading edge gradient at the left and right of the code block, to hint that it is horizontally scrollable.
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        brush = Brush.horizontalGradient(
                            colors = listOf(ElementTheme.colors.bgSubtleTertiary.copy(alpha = alpha), Color.Transparent),
                            startX = 0f,
                            endX = CodeBlockFadingEdgeWidth.toPx(),
                        )
                    )
            )

            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, ElementTheme.colors.bgSubtleTertiary.copy(alpha = 1f - alpha)),
                            startX = scrollState.viewportSize - CodeBlockFadingEdgeWidth.toPx(),
                            endX = scrollState.viewportSize.toFloat(),
                        )
                    )
            )
        }
    }
}

@Composable
private fun QuoteView(
    node: QuoteNode,
    context: RenderContext,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.height(IntrinsicSize.Min)) {
        Box(
            modifier = Modifier
                .width(2.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(1.dp))
                .background(ElementTheme.colors.borderInteractiveSecondary),
        )
        Spacer(modifier = Modifier.width(8.dp))
        BlockNodes(nodes = node.children, context = context)
    }
}

@Composable
private fun ListView(
    node: ListNode,
    context: RenderContext,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(ListItemSpacing),
    ) {
        node.items.forEachIndexed { index, item ->
            Row {
                Text(
                    text = if (node.ordered) "${node.startIndex + index}." else "•",
                    style = ElementTheme.typography.fontBodyMdRegular,
                    color = ElementTheme.colors.textPrimary,
                    modifier = Modifier.widthIn(min = ListMarkerWidth),
                    textAlign = if (node.ordered) TextAlign.Start else TextAlign.Center,
                )
                BlockNodes(nodes = item.children, context = context)
            }
        }
    }
}

@Composable
private fun TableBlockView(
    node: TableNode,
    context: RenderContext,
    modifier: Modifier = Modifier,
) {
    val borderColor = ElementTheme.colors.borderInteractiveSecondary
    val headerBackground = ElementTheme.colors.bgSubtleSecondary
    val bodyTextStyle = ElementTheme.typography.fontBodyMdRegular
    val headerTextStyle = ElementTheme.typography.fontBodyMdMedium
    val scrollState = rememberScrollState()
    val rowCount = node.rows.size
    val columnCount = node.columnAlignments.size

    BoxWithConstraints(
        modifier = modifier
            .semantics { contentDescription = "Table, $rowCount rows by $columnCount columns" }
            .clip(RoundedCornerShape(TableCornerRadius))
            .border(1.dp, borderColor, RoundedCornerShape(TableCornerRadius)),
    ) {
        val tableAvailableWidth = maxWidth
        Box(Modifier.horizontalScroll(scrollState)) {
            TableLayout(
                node = node,
                context = context,
                borderColor = borderColor,
                headerBackground = headerBackground,
                bodyTextStyle = bodyTextStyle,
                headerTextStyle = headerTextStyle,
                availableWidth = tableAvailableWidth,
            )
        }
    }
}

@Composable
private fun TableLayout(
    node: TableNode,
    context: RenderContext,
    borderColor: Color,
    headerBackground: Color,
    bodyTextStyle: TextStyle,
    headerTextStyle: TextStyle,
    availableWidth: Dp,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val maxColumnWidthPx = with(density) { MaxColumnWidth.roundToPx() }
    val availableWidthPx = with(density) { availableWidth.roundToPx() }

    SubcomposeLayout(modifier = modifier) { constraints ->
        val rowCount = node.rows.size
        val columnCount = node.columnAlignments.size
        if (rowCount == 0 || columnCount == 0) {
            // A table can arrive with rows that hold no cells (e.g. <table><tr></tr></table>). There is
            // nothing to lay out, and columnWidths[columnCount - 1] below would be index -1.
            return@SubcomposeLayout layout(0, 0) { }
        }

        // Measure each cell's max intrinsic width (its unbroken content width) once.
        val intrinsicWidths = Array(rowCount) { row ->
            IntArray(columnCount) { column ->
                val cell = node.rows.getOrNull(row)?.cells?.getOrNull(column)
                if (cell == null) {
                    0
                } else {
                    val measurable = subcompose("cell-$row-$column") {
                        TableCell(
                            cell = cell,
                            align = node.columnAlignments.getOrElse(column) { TextAlign.Start },
                            isHeaderRow = node.hasHeaderRow && row == 0,
                            borderColor = borderColor,
                            headerBackground = headerBackground,
                            bodyTextStyle = bodyTextStyle,
                            headerTextStyle = headerTextStyle,
                            context = context,
                        )
                    }.first()
                    measurable.maxIntrinsicWidth(Constraints.Infinity)
                }
            }
        }

        // A column is its widest cell, capped so one long cell can't dwarf the table.
        val naturalWidths = IntArray(columnCount) { column ->
            val contentMax = (0 until rowCount).maxOfOrNull { intrinsicWidths[it][column] } ?: 0
            contentMax.coerceAtMost(maxColumnWidthPx)
        }
        val totalNatural = naturalWidths.sum()

        val columnWidths: IntArray
        val tableWidth: Int
        if (availableWidth != Dp.Infinity && totalNatural < availableWidthPx) {
            // A narrow table fills the bubble: distribute the leftover width proportionally.
            val remainder = availableWidthPx - totalNatural
            columnWidths = IntArray(columnCount) { column ->
                naturalWidths[column] + remainder * naturalWidths[column] / totalNatural.coerceAtLeast(1)
            }
            columnWidths[columnCount - 1] += availableWidthPx - columnWidths.sum()
            tableWidth = availableWidthPx
        } else {
            // Too wide for the bubble: keep content widths and scroll horizontally.
            columnWidths = naturalWidths
            tableWidth = totalNatural
        }

        val columnWidthsDp = columnWidths.map { with(density) { it.toDp() } }

        val rowPlaceables = (0 until rowCount).map { row ->
            subcompose("row-$row") {
                TableRow(
                    row = node.rows[row],
                    columnWidths = columnWidthsDp,
                    isHeaderRow = node.hasHeaderRow && row == 0,
                    alignments = node.columnAlignments,
                    borderColor = borderColor,
                    headerBackground = headerBackground,
                    bodyTextStyle = bodyTextStyle,
                    headerTextStyle = headerTextStyle,
                    context = context,
                )
            }.first().measure(Constraints(minWidth = tableWidth, maxWidth = tableWidth))
        }
        val totalHeight = rowPlaceables.sumOf { it.height }

        layout(tableWidth, totalHeight) {
            var y = 0
            rowPlaceables.forEach { placeable ->
                placeable.place(0, y)
                y += placeable.height
            }
        }
    }
}

@Composable
private fun TableRow(
    row: TableRowNode,
    columnWidths: List<Dp>,
    isHeaderRow: Boolean,
    alignments: ImmutableList<TextAlign>,
    borderColor: Color,
    headerBackground: Color,
    bodyTextStyle: TextStyle,
    headerTextStyle: TextStyle,
    context: RenderContext,
) {
    Row(modifier = Modifier.height(IntrinsicSize.Min)) {
        columnWidths.forEachIndexed { column, width ->
            val cell = row.cells.getOrNull(column)
            val align = alignments.getOrElse(column) { TextAlign.Start }
            if (cell == null) {
                // A ragged row shorter than the table: an empty cell keeps the grid intact.
                Box(
                    modifier = Modifier
                        .width(width)
                        .fillMaxHeight()
                        .background(if (isHeaderRow) headerBackground else Color.Transparent)
                        .border(1.dp, borderColor),
                )
            } else {
                TableCell(
                    cell = cell,
                    align = align,
                    isHeaderRow = isHeaderRow,
                    borderColor = borderColor,
                    headerBackground = headerBackground,
                    bodyTextStyle = bodyTextStyle,
                    headerTextStyle = headerTextStyle,
                    context = context,
                    modifier = Modifier
                        .width(width)
                        .fillMaxHeight(),
                )
            }
        }
    }
}

@Composable
private fun TableCell(
    cell: TableCellNode,
    align: TextAlign,
    isHeaderRow: Boolean,
    borderColor: Color,
    headerBackground: Color,
    bodyTextStyle: TextStyle,
    headerTextStyle: TextStyle,
    context: RenderContext,
    modifier: Modifier = Modifier,
) {
    val textStyle = if (cell.isHeader) headerTextStyle else bodyTextStyle
    Box(
        modifier = modifier
            .background(if (isHeaderRow) headerBackground else Color.Transparent)
            .border(1.dp, borderColor)
            .padding(horizontal = TableCellHorizontalPadding, vertical = TableCellVerticalPadding),
    ) {
        CompositionLocalProvider(LocalTextStyle provides textStyle.copy(textAlign = align)) {
            Column(modifier = Modifier.fillMaxWidth()) {
                cell.blocks.forEach { block ->
                    BlockNodeView(node = block, context = context, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun MentionPill(
    mention: MentionNodeContent,
    isCurrentUser: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val backgroundColor = if (isCurrentUser) ElementTheme.colors.bgBadgeAccent else ElementTheme.colors.bgBadgePrimary
    val textColor = if (isCurrentUser) ElementTheme.colors.textBadgeAccent else ElementTheme.colors.textOnSolidPrimary
    Box(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(percent = 50))
            .background(backgroundColor)
            .clickable(onClick = onClick)
            .padding(horizontal = PillPaddingHorizontal, vertical = PillPaddingVertical),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = mention.displayText,
            style = ElementTheme.typography.fontBodyLgMedium,
            color = textColor,
            maxLines = 1,
        )
    }
}

/**
 * Builds an [InlineTextContent] entry for each mention placeholder. Each pill is measured so
 * the placeholder reserves exactly the space the pill needs.
 */
@Composable
private fun rememberMentionInlineContent(
    mentions: ImmutableMap<String, MentionNodeContent>,
    context: RenderContext,
): ImmutableMap<String, InlineTextContent> {
    if (mentions.isEmpty()) return persistentMapOf()
    val textMeasurer = rememberTextMeasurer()
    val pillTextStyle = ElementTheme.typography.fontBodyLgMedium
    val density = LocalDensity.current
    return mentions.mapValues { (_, mention) ->
        val measured = textMeasurer.measure(mention.displayText, pillTextStyle)
        val width = with(density) { measured.size.width.toDp() + PillPaddingHorizontal * 2 }
        val height = with(density) { measured.size.height.toDp() + PillPaddingVertical * 2 }
        InlineTextContent(
            placeholder = Placeholder(
                width = with(density) { width.toSp() },
                height = with(density) { height.toSp() },
                placeholderVerticalAlign = PlaceholderVerticalAlign.Center,
            ),
        ) {
            MentionPill(
                mention = mention,
                isCurrentUser = mention is MentionNodeContent.User && mention.userId == context.currentUserId,
                onClick = { context.onMentionClick(mention) },
            )
        }
    }.toImmutableMap()
}

/** Overlays the theme-dependent link color onto the link-annotated ranges. */
private fun AnnotatedString.applyLinkStyles(linkColor: Color): AnnotatedString {
    val linkRanges = getStringAnnotations(LINK_ANNOTATION_TAG, 0, length)
    if (linkRanges.isEmpty()) return this
    return buildAnnotatedString {
        append(this@applyLinkStyles)
        linkRanges.forEach { linkRange ->
            val containsColorSpan =
                spanStyles.any { colorRange -> colorRange.start == linkRange.start && colorRange.end == linkRange.end && colorRange.item.color == linkColor }
            if (!containsColorSpan) {
                addStyle(SpanStyle(color = linkColor), linkRange.start, linkRange.end)
            }
        }
    }
}

/**
 * Draws a rounded, bordered box behind each inline code ([INLINE_CODE_ANNOTATION_TAG]) range, so
 * inline code matches the look of [CodeBlockView] but only covers the annotated text. A range that
 * wraps across several lines gets one box per line.
 */
private fun Modifier.drawInlineCodeBackgrounds(
    text: AnnotatedString,
    layoutResult: State<TextLayoutResult?>,
    backgroundColor: Color,
    borderColor: Color,
    density: Density,
): Modifier = drawBehind {
    val layout = layoutResult.value ?: return@drawBehind
    val codeRanges = text.getStringAnnotations(INLINE_CODE_ANNOTATION_TAG, 0, text.length)
    if (codeRanges.isEmpty()) return@drawBehind
    val strokeWidth = InlineCodeBorderWidth.toPx()
    val horizontalPadding = InlineCodeHorizontalPadding.toPx()
    codeRanges.forEach { range ->
        val firstLine = layout.getLineForOffset(range.start)
        val lastLine = layout.getLineForOffset(range.end)
        for (line in firstLine..lastLine) {
            val lineStart = maxOf(range.start, layout.getLineStart(line))
            val lineEnd = minOf(range.end, layout.getLineEnd(line, visibleEnd = true))
            if (lineEnd <= lineStart) continue
            // FORK (Stoa): getHorizontalPosition(offset) picks the line by that offset, and an
            // offset equal to a line's end resolves to the NEXT line — so using it for lineEnd
            // collapsed every non-final line of a wrapped code span to the next line's left edge
            // (a sliver box, or a box over the text before the code). Ask for the bounding boxes
            // of the first and last characters of this line's segment instead.
            val startX = layout.getBoundingBox(lineStart).left
            val endX = layout.getBoundingBox(lineEnd - 1).right
            val left = minOf(startX, endX) - horizontalPadding
            val right = maxOf(startX, endX) + horizontalPadding
            val topLeft = Offset(left, layout.getLineTop(line))
            val size = Size(right - left, layout.getLineBottom(line) - layout.getLineTop(line))

            val shape = RoundedCornerShape(
                topStart = if (line == firstLine) InlineCodeCornerRadius else 0.dp,
                topEnd = if (line == lastLine) InlineCodeCornerRadius else 0.dp,
                bottomStart = if (line == firstLine) InlineCodeCornerRadius else 0.dp,
                bottomEnd = if (line == lastLine) InlineCodeCornerRadius else 0.dp,
            )

            val outline = shape.createOutline(
                size = size,
                layoutDirection = layoutDirection,
                density = density,
            )

            translate(topLeft.x, topLeft.y) {
                drawOutline(outline = outline, color = backgroundColor, style = Fill)
                drawOutline(outline = outline, color = borderColor, style = Stroke(width = strokeWidth))
            }
        }
    }
}

/**
 * Detects taps and long presses on link-annotated ranges ([LINK_ANNOTATION_TAG]) without consuming the touch events if none are detected, and invokes the
 * appropriate callbacks in [context].
 */
private fun Modifier.linkTapHandler(
    text: AnnotatedString,
    layoutResult: State<TextLayoutResult?>,
    context: RenderContext,
    onCopy: (value: String) -> Unit,
): Modifier = pointerInput(text) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = true)
        val hit = layoutResult.value?.urlAt(down.position, text) ?: return@awaitEachGesture
        down.consume()

        val longPressTimeout = viewConfiguration.longPressTimeoutMillis

        // Try detecting a long press by waiting for the long press timeout and checking if we received an up event before that.
        // If we did, it's a tap, otherwise it's a long press.
        // This warning is a false positive.
        @Suppress("KotlinConstantConditions")
        val isLongPress = try {
            withTimeout(longPressTimeout) {
                var receivedUp = false
                while (!receivedUp) {
                    val event = awaitPointerEvent()
                    val up = event.changes.firstOrNull { it.id == down.id && it.changedToUp() }
                    if (up != null) {
                        receivedUp = true
                        up.consume()
                    }
                }

                !receivedUp
            }
        } catch (_: PointerEventTimeoutCancellationException) {
            true
        }

        if (isLongPress) {
            context.onLinkLongClick(hit.url, hit.text)
        } else {
            // Every link copies on tap, whether it was authored as <a href> or detected in plain
            // text. A tap in the timeline now opens the message menu, so opening a browser from a
            // stray tap is the wrong outcome; the URL still reaches the clipboard, and a long press
            // copies the raw URL.
            onCopy(hit.text)
        }
    }
}

private fun TextLayoutResult.urlAt(offset: Offset, text: AnnotatedString): LinkHit? {
    val position = getOffsetForPosition(offset)
    text.getStringAnnotations(LINK_ANNOTATION_TAG, position, position).firstOrNull()?.let {
        return LinkHit(url = it.item, text = text.substring(it.start, it.end), isAutoDetected = false)
    }
    text.getStringAnnotations(AUTO_LINK_TAG, position, position).firstOrNull()?.let {
        return LinkHit(url = it.item, text = text.substring(it.start, it.end), isAutoDetected = true)
    }
    return null
}

/** A link range under the finger, and whether it was detected in plain text or authored as `<a>`. */
private data class LinkHit(
    val url: String,
    val text: String,
    val isAutoDetected: Boolean,
)

private val BlockSpacing: Dp = 8.dp
private val ListItemSpacing: Dp = 4.dp
private val ListMarkerWidth: Dp = 24.dp
private val PillPaddingHorizontal: Dp = 6.dp
private val PillPaddingVertical: Dp = 0.dp

// Table rendering (#25). `MaxColumnWidth` caps any single column so one long cell can't dwarf the
// table; long content wraps inside the cap and the table scrolls horizontally when it still overflows.
private val TableCornerRadius: Dp = 8.dp
private val MaxColumnWidth: Dp = 200.dp
private val TableCellHorizontalPadding: Dp = 8.dp
private val TableCellVerticalPadding: Dp = 6.dp

/** Rounded, bordered box drawn behind inline code. */
private val InlineCodeCornerRadius: Dp = 6.dp
private val InlineCodeBorderWidth: Dp = 1.dp
private val InlineCodeHorizontalPadding: Dp = 2.dp

/** The width of the fading edge gradient drawn at the left and right of a [CodeBlockView]. */
private val CodeBlockFadingEdgeWidth: Dp = 32.dp

/** Returns the LaTeX source when the whole block is exactly one `$$…$$` formula, else null. */
private fun String.soloFormulaLatex(): String? {
    val trimmed = trim()
    if (trimmed.length < 5 || !trimmed.startsWith("$$") || !trimmed.endsWith("$$")) return null
    val inner = trimmed.substring(2, trimmed.length - 2).trim()
    if (inner.isEmpty() || inner.contains('$')) return null
    return inner
}

private val FORMULA_FALLBACK_TEXT_SIZE = 16.sp

/**
 * Rebuilds the string with Compose link annotations converted into [LINK_ANNOTATION_TAG] ranges.
 *
 * The rebuild is deliberate rather than an in-place edit: annotations cannot be removed from an
 * [AnnotatedString], and a builder cannot copy an existing one without carrying the link
 * annotations across. Starting from the raw text and re-adding only the styles and string
 * annotations leaves no LinkAnnotation for `Text` to act on.
 */
private fun AnnotatedString.asCopyableLinks(): AnnotatedString {
    val links = getLinkAnnotations(0, length)
    if (links.isEmpty()) return this
    val builder = AnnotatedString.Builder(text)
    spanStyles.forEach { builder.addStyle(it.item, it.start, it.end) }
    paragraphStyles.forEach { builder.addStyle(it.item, it.start, it.end) }
    getStringAnnotations(0, length).forEach { builder.addStringAnnotation(it.tag, it.item, it.start, it.end) }
    links.forEach { range ->
        val item = range.item
        if (item is LinkAnnotation.Url) {
            builder.addStringAnnotation(LINK_ANNOTATION_TAG, item.url, range.start, range.end)
        }
    }
    return builder.toAnnotatedString()
}
