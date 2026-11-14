/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2024, 2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.textcomposer.model

import androidx.compose.runtime.Immutable
import io.element.android.libraries.matrix.api.permalink.PermalinkBuilder
import io.element.android.wysiwyg.compose.RichTextEditorState

@Immutable
sealed interface TextEditorState {
    data class Markdown(
        val state: MarkdownTextEditorState,
    ) : TextEditorState

    data class Rich(
        val richTextEditorState: RichTextEditorState,
    ) : TextEditorState

    fun messageHtml(): String? = when (this) {
        is Markdown -> null
        is Rich -> richTextEditorState.messageHtml
    }

    fun messageMarkdown(permalinkBuilder: PermalinkBuilder): String = when (this) {
        is Markdown -> state.getMessageMarkdown(permalinkBuilder)
        is Rich -> richTextEditorState.messageMarkdown
    }

    fun hasFocus(): Boolean = when (this) {
        is Markdown -> state.hasFocus
        is Rich -> richTextEditorState.hasFocus
    }

    // Note: for test only
    suspend fun setHtml(html: String) {
        when (this) {
            is Markdown -> Unit
            is Rich -> richTextEditorState.setHtml(html)
        }
    }

    // Note: for test only
    suspend fun setMarkdown(text: String) {
        when (this) {
            is Markdown -> state.text.update(text, true)
            is Rich -> richTextEditorState.setMarkdown(text)
        }
    }

    suspend fun reset() {
        when (this) {
            is Markdown -> {
                state.selection = IntRange.EMPTY
                state.text.update("", true)
            }
            is Rich -> richTextEditorState.setHtml("")
        }
    }

    suspend fun requestFocus() {
        when (this) {
            is Markdown -> state.requestFocusAction()
            is Rich -> richTextEditorState.requestFocus()
        }
    }

    val lineCount: Int get() = when (this) {
        is Markdown -> state.lineCount
        is Rich -> richTextEditorState.lineCount
    }
}

/**
 * True when a composer draft has passed two lines — i.e. it spans at least two visible lines.
 *
 * Pure predicate over the two counts a caller measures from its editor's layout:
 *  - [hardLines]: the number of hard line breaks (newlines) in the draft.
 *  - [visualLines]: the number of visible lines the editor lays out, including soft-wrapped lines.
 *
 * A hard break always produces its own visible line, so either signal independently reaches the
 * threshold; the hard-break branch also keeps a deliberately multi-line draft triggering before an
 * editor has measured its wrapping. Empty text and a single visible line both stay false, so the
 * full-screen expand affordance never appears on an empty composer.
 */
internal fun hasPassedTwoLines(hardLines: Int, visualLines: Int): Boolean =
    hardLines >= 1 || visualLines >= 2
