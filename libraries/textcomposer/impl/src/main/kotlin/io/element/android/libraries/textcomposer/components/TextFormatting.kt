/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2023-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.textcomposer.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.PopupProperties
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.libraries.designsystem.components.dialogs.ListDialog
import io.element.android.libraries.designsystem.components.list.TextFieldListItem
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.theme.components.DropdownMenu
import io.element.android.libraries.designsystem.theme.components.DropdownMenuItem
import io.element.android.libraries.designsystem.theme.components.Icon
import io.element.android.libraries.designsystem.theme.components.IconButton
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.textcomposer.R
import io.element.android.libraries.textcomposer.TextComposerLinkDialog
import io.element.android.libraries.textcomposer.model.aRichTextEditorState
import io.element.android.wysiwyg.compose.RichTextEditorState
import io.element.android.wysiwyg.view.models.InlineFormat
import io.element.android.wysiwyg.view.models.LinkAction
import kotlinx.coroutines.launch
import uniffi.wysiwyg_composer.ActionState
import uniffi.wysiwyg_composer.ComposerAction

@Composable
internal fun TextFormatting(
    state: RichTextEditorState,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()

    fun onInlineFormatClick(inlineFormat: InlineFormat) {
        coroutineScope.launch {
            state.toggleInlineFormat(inlineFormat)
        }
    }

    fun onToggleListClick(ordered: Boolean) {
        coroutineScope.launch {
            state.toggleList(ordered)
        }
    }

    fun onIndentClick() {
        coroutineScope.launch {
            state.indent()
        }
    }

    fun onUnindentClick() {
        coroutineScope.launch {
            state.unindent()
        }
    }

    fun onCodeBlockClick() {
        coroutineScope.launch {
            state.toggleCodeBlock()
        }
    }

    fun onQuoteClick() {
        coroutineScope.launch {
            state.toggleQuote()
        }
    }

    fun onCreateLinkRequest(url: String, text: String) {
        coroutineScope.launch {
            state.insertLink(url, text)
        }
    }

    fun onSaveLinkRequest(url: String) {
        coroutineScope.launch {
            state.setLink(url)
        }
    }

    fun onRemoveLinkRequest() {
        coroutineScope.launch {
            state.removeLink()
        }
    }

    Row(
        modifier = modifier
            .horizontalScroll(scrollState),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        FormattingOption(
            state = state.actions[ComposerAction.BOLD].toButtonState(),
            toggleable = true,
            onClick = { onInlineFormatClick(InlineFormat.Bold) },
            imageVector = CompoundIcons.Bold(),
            contentDescription = stringResource(R.string.rich_text_editor_format_bold)
        )
        FormattingOption(
            state = state.actions[ComposerAction.ITALIC].toButtonState(),
            toggleable = true,
            onClick = { onInlineFormatClick(InlineFormat.Italic) },
            imageVector = CompoundIcons.Italic(),
            contentDescription = stringResource(R.string.rich_text_editor_format_italic)
        )
        FormattingOption(
            state = state.actions[ComposerAction.UNDERLINE].toButtonState(),
            toggleable = true,
            onClick = { onInlineFormatClick(InlineFormat.Underline) },
            imageVector = CompoundIcons.Underline(),
            contentDescription = stringResource(R.string.rich_text_editor_format_underline)
        )
        FormattingOption(
            state = state.actions[ComposerAction.STRIKE_THROUGH].toButtonState(),
            toggleable = true,
            onClick = { onInlineFormatClick(InlineFormat.StrikeThrough) },
            imageVector = CompoundIcons.Strikethrough(),
            contentDescription = stringResource(R.string.rich_text_editor_format_strikethrough)
        )

        var linkDialogAction by remember { mutableStateOf<LinkAction?>(null) }

        linkDialogAction?.let {
            TextComposerLinkDialog(
                onDismissRequest = { linkDialogAction = null },
                onCreateLinkRequest = ::onCreateLinkRequest,
                onSaveLinkRequest = ::onSaveLinkRequest,
                onRemoveLinkRequest = ::onRemoveLinkRequest,
                linkAction = it,
            )
        }

        FormattingOption(
            state = state.actions[ComposerAction.LINK].toButtonState(),
            toggleable = true,
            onClick = { linkDialogAction = state.linkAction },
            imageVector = CompoundIcons.Link(),
            contentDescription = stringResource(R.string.rich_text_editor_link)
        )

        FormattingOption(
            state = state.actions[ComposerAction.UNORDERED_LIST].toButtonState(),
            toggleable = true,
            onClick = { onToggleListClick(ordered = false) },
            imageVector = CompoundIcons.ListBulleted(),
            contentDescription = stringResource(R.string.rich_text_editor_bullet_list)
        )
        FormattingOption(
            state = state.actions[ComposerAction.ORDERED_LIST].toButtonState(),
            toggleable = true,
            onClick = { onToggleListClick(ordered = true) },
            imageVector = CompoundIcons.ListNumbered(),
            contentDescription = stringResource(R.string.rich_text_editor_numbered_list)
        )
        FormattingOption(
            state = state.actions[ComposerAction.INDENT].toButtonState(),
            toggleable = false,
            onClick = { onIndentClick() },
            imageVector = CompoundIcons.IndentIncrease(),
            contentDescription = stringResource(R.string.rich_text_editor_indent)
        )
        FormattingOption(
            state = state.actions[ComposerAction.UNINDENT].toButtonState(),
            toggleable = false,
            onClick = { onUnindentClick() },
            imageVector = CompoundIcons.IndentDecrease(),
            contentDescription = stringResource(R.string.rich_text_editor_unindent)
        )
        FormattingOption(
            state = state.actions[ComposerAction.INLINE_CODE].toButtonState(),
            toggleable = true,
            onClick = { onInlineFormatClick(InlineFormat.InlineCode) },
            imageVector = CompoundIcons.InlineCode(),
            contentDescription = stringResource(R.string.rich_text_editor_inline_code)
        )
        FormattingOption(
            state = state.actions[ComposerAction.CODE_BLOCK].toButtonState(),
            toggleable = true,
            onClick = { onCodeBlockClick() },
            imageVector = CompoundIcons.Code(),
            contentDescription = stringResource(R.string.rich_text_editor_code_block)
        )
        FormattingOption(
            state = state.actions[ComposerAction.QUOTE].toButtonState(),
            toggleable = true,
            onClick = { onQuoteClick() },
            imageVector = CompoundIcons.Quote(),
            contentDescription = stringResource(R.string.rich_text_editor_quote)
        )
    }
}

private fun ActionState?.toButtonState(): FormattingOptionState =
    when (this) {
        ActionState.ENABLED -> FormattingOptionState.Default
        ActionState.REVERSED -> FormattingOptionState.Selected
        ActionState.DISABLED, null -> FormattingOptionState.Disabled
    }

@PreviewsDayNight
@Composable
internal fun TextFormattingPreview() = ElementPreview {
    TextFormatting(state = aRichTextEditorState())
}

/**
 * FORK (Stoa): the formatting toolbar for the expanded composer. Instead of a flat row of a dozen
 * icons it shows three group buttons — style, lists/quotes, code — each opening a popup menu of
 * its members, plus a Link button and a TeX button that appends a display formula (`$$…$$`).
 */
@Composable
internal fun GroupedTextFormatting(
    state: RichTextEditorState,
    modifier: Modifier = Modifier,
) {
    val coroutineScope = rememberCoroutineScope()
    val latexLabel = stringResource(R.string.rich_text_editor_insert_latex)

    fun run(block: suspend () -> Unit) {
        coroutineScope.launch { block() }
    }

    var linkDialogAction by remember { mutableStateOf<LinkAction?>(null) }
    var showLatexDialog by remember { mutableStateOf(false) }

    linkDialogAction?.let {
        TextComposerLinkDialog(
            onDismissRequest = { linkDialogAction = null },
            onCreateLinkRequest = { url, text -> run { state.insertLink(url, text) } },
            onSaveLinkRequest = { url -> run { state.setLink(url) } },
            onRemoveLinkRequest = { run { state.removeLink() } },
            linkAction = it,
        )
    }
    if (showLatexDialog) {
        LatexFormulaDialog(
            onDismissRequest = { showLatexDialog = false },
            onConfirm = { latex ->
                showLatexDialog = false
                run {
                    val markdown = state.messageMarkdown.trimEnd('\n')
                    val formula = "\$\$${latex.trim()}\$\$"
                    state.setMarkdown(if (markdown.isEmpty()) formula else "$markdown\n\n$formula")
                }
            },
        )
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        FormattingGroup(
            icon = CompoundIcons.TextFormatting(),
            contentDescription = stringResource(R.string.rich_text_editor_group_style),
        ) { close ->
            FormattingMenuMember(stringResource(R.string.rich_text_editor_format_bold), CompoundIcons.Bold()) {
                close()
                run { state.toggleInlineFormat(InlineFormat.Bold) }
            }
            FormattingMenuMember(stringResource(R.string.rich_text_editor_format_italic), CompoundIcons.Italic()) {
                close()
                run { state.toggleInlineFormat(InlineFormat.Italic) }
            }
            FormattingMenuMember(stringResource(R.string.rich_text_editor_format_underline), CompoundIcons.Underline()) {
                close()
                run { state.toggleInlineFormat(InlineFormat.Underline) }
            }
            FormattingMenuMember(stringResource(R.string.rich_text_editor_format_strikethrough), CompoundIcons.Strikethrough()) {
                close()
                run { state.toggleInlineFormat(InlineFormat.StrikeThrough) }
            }
        }
        FormattingGroup(
            icon = CompoundIcons.ListBulleted(),
            contentDescription = stringResource(R.string.rich_text_editor_group_lists),
        ) { close ->
            FormattingMenuMember(stringResource(R.string.rich_text_editor_bullet_list), CompoundIcons.ListBulleted()) {
                close()
                run { state.toggleList(ordered = false) }
            }
            FormattingMenuMember(stringResource(R.string.rich_text_editor_numbered_list), CompoundIcons.ListNumbered()) {
                close()
                run { state.toggleList(ordered = true) }
            }
            FormattingMenuMember(stringResource(R.string.rich_text_editor_indent), CompoundIcons.IndentIncrease()) {
                close()
                run { state.indent() }
            }
            FormattingMenuMember(stringResource(R.string.rich_text_editor_unindent), CompoundIcons.IndentDecrease()) {
                close()
                run { state.unindent() }
            }
            FormattingMenuMember(stringResource(R.string.rich_text_editor_quote), CompoundIcons.Quote()) {
                close()
                run { state.toggleQuote() }
            }
        }
        FormattingGroup(
            icon = CompoundIcons.Code(),
            contentDescription = stringResource(R.string.rich_text_editor_group_code),
        ) { close ->
            FormattingMenuMember(stringResource(R.string.rich_text_editor_inline_code), CompoundIcons.InlineCode()) {
                close()
                run { state.toggleInlineFormat(InlineFormat.InlineCode) }
            }
            FormattingMenuMember(stringResource(R.string.rich_text_editor_code_block), CompoundIcons.Code()) {
                close()
                run { state.toggleCodeBlock() }
            }
        }
        IconButton(
            modifier = Modifier.size(40.dp),
            onClick = { linkDialogAction = state.linkAction },
        ) {
            Icon(
                modifier = Modifier.size(22.dp),
                imageVector = CompoundIcons.Link(),
                contentDescription = stringResource(R.string.rich_text_editor_link),
            )
        }
        IconButton(
            modifier = Modifier.size(40.dp),
            onClick = { showLatexDialog = true },
        ) {
            Text(
                text = "TeX",
                modifier = Modifier.clearAndSetSemantics { contentDescription = latexLabel },
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = FontFamily.Serif,
                    fontStyle = FontStyle.Italic,
                    fontWeight = FontWeight.Normal,
                    fontSize = 16.sp,
                ),
            )
        }
    }
}

@Composable
private fun FormattingGroup(
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.(close: () -> Unit) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    // FORK (Stoa): the popup must not take window focus — a focusable popup steals focus from the
    // rich text editor, which makes the IME close every time a formatting group is opened.
    BackHandler(enabled = expanded) { expanded = false }
    Box(modifier = modifier) {
        IconButton(
            modifier = Modifier.size(40.dp),
            onClick = { expanded = true },
        ) {
            Icon(
                modifier = Modifier.size(22.dp),
                imageVector = icon,
                contentDescription = contentDescription,
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            properties = PopupProperties(focusable = false),
        ) {
            content { expanded = false }
        }
    }
}

@Composable
private fun FormattingMenuMember(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = { Text(label) },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = ElementTheme.colors.iconSecondary,
            )
        },
        onClick = onClick,
    )
}

@Composable
private fun LatexFormulaDialog(
    onDismissRequest: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var latex by remember { mutableStateOf("") }
    ListDialog(
        onDismissRequest = onDismissRequest,
        onSubmit = { onConfirm(latex) },
        title = stringResource(R.string.rich_text_editor_latex_title),
        enabled = latex.isNotBlank(),
    ) {
        item {
            TextFieldListItem(
                placeholder = stringResource(R.string.rich_text_editor_latex_placeholder),
                text = latex,
                onTextChange = { latex = it },
            )
        }
    }
}

@PreviewsDayNight
@Composable
internal fun GroupedTextFormattingPreview() = ElementPreview {
    GroupedTextFormatting(state = aRichTextEditorState())
}
