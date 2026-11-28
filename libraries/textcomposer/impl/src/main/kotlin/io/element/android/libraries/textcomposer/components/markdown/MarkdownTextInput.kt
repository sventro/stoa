/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2024, 2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.textcomposer.components.markdown

import android.content.ClipData
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.net.Uri
import android.text.Editable
import android.text.InputType
import android.text.Selection
import android.view.Gravity
import android.view.inputmethod.InputMethodManager
import android.view.MotionEvent
import android.view.View
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.text.getSpans
import androidx.core.view.ContentInfoCompat
import androidx.core.view.OnReceiveContentListener
import androidx.core.view.ViewCompat
import androidx.core.view.setPadding
import androidx.core.widget.addTextChangedListener
import io.element.android.compound.theme.ElementTheme
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.androidutils.ui.showKeyboard
import io.element.android.libraries.testtags.TestTags
import io.element.android.libraries.textcomposer.ElementRichTextEditorStyle
import io.element.android.libraries.textcomposer.mentions.LocalMentionSpanUpdater
import io.element.android.libraries.textcomposer.mentions.MentionSpan
import io.element.android.libraries.textcomposer.model.MarkdownTextEditorState
import io.element.android.libraries.textcomposer.model.Suggestion
import io.element.android.libraries.textcomposer.model.SuggestionType
import io.element.android.libraries.textcomposer.model.aMarkdownTextEditorState
import io.element.android.wysiwyg.compose.RichTextEditorStyle
import io.element.android.wysiwyg.compose.internal.applyStyleInCompose
import java.util.concurrent.atomic.AtomicReference
import timber.log.Timber

@Suppress("ModifierMissing")
@Composable
fun MarkdownTextInput(
    state: MarkdownTextEditorState,
    placeholder: String,
    placeholderColor: androidx.compose.ui.graphics.Color,
    onTyping: (Boolean) -> Unit,
    onSendMessage: () -> Unit,
    onReceiveSuggestion: (Suggestion?) -> Unit,
    richTextEditorStyle: RichTextEditorStyle,
    onSelectRichContent: ((Uri) -> Unit)?,
    modifier: Modifier = Modifier,
    topAligned: Boolean = false,
) {
    // Copied from io.element.android.wysiwyg.internal.utils.UriContentListener
    class ReceiveUriContentListener(
        private val onContent: (uri: Uri) -> Unit,
    ) : OnReceiveContentListener {
        override fun onReceiveContent(view: View, payload: ContentInfoCompat): ContentInfoCompat? {
            val split = payload.partition { item -> item.uri != null }
            val uriContent = split.first
            val remaining = split.second

            if (uriContent != null) {
                val clip: ClipData = uriContent.clip
                for (i in 0 until clip.itemCount) {
                    val uri = clip.getItemAt(i).uri
                    // ... app-specific logic to handle the URI ...
                    onContent(uri)
                }
            }
            // Return anything that we didn't handle ourselves. This preserves the default platform
            // behavior for text and anything else for which we are not implementing custom handling.
            return remaining
        }
    }

    val mentionSpanUpdater = LocalMentionSpanUpdater.current
    // The last selection we pushed FROM the state onto the view. Used so a genuinely new state-side
    // selection (draft restore, inserted mention) still reaches the field, while a stale one left
    // over from a late selection-event does not get re-applied and drag the caret backwards.
    val lastSyncedSelection = remember(state) { AtomicReference<IntRange?>(null) }

    AndroidView(
        modifier = Modifier
            .padding(top = 5.dp, bottom = 6.dp)
            .fillMaxWidth()
            .then(modifier),
        factory = { context ->
            MarkdownEditText(context).apply {
                tag = TestTags.plainTextEditor.value // Needed for UI tests
                setPadding(0)
                setBackgroundColor(Color.TRANSPARENT)
                if (topAligned) {
                    // FORK (Stoa): in the expanded composer the draft starts at the top-left of the
                    // field. An EditText left to its own devices keeps its one-line resting geometry,
                    // which is what made the text sit low in a tall empty box.
                    gravity = Gravity.TOP or Gravity.START
                }
                val text = state.text.value()
                setText(text)
                setHint(placeholder)
                setHintTextColor(ColorStateList.valueOf(placeholderColor.toArgb()))
                contentDescription = placeholder
                inputType = InputType.TYPE_CLASS_TEXT or
                    InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or
                    InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                    InputType.TYPE_TEXT_FLAG_AUTO_CORRECT
                val textRange = 0..text.length
                setSelection(state.selection.first.coerceIn(textRange), state.selection.last.coerceIn(textRange))
                setOnFocusChangeListener { _, hasFocus ->
                    state.hasFocus = hasFocus
                }
                addTextChangedListener { editable ->
                    onTyping(!editable.isNullOrEmpty())
                    if (state.lineCount != lineCount) {
                        post { bringPointIntoView(selectionStart) }
                    }
                    state.text.update(editable, false)
                    state.lineCount = lineCount

                    state.currentSuggestion = editable?.checkSuggestionNeeded()
                    onReceiveSuggestion(state.currentSuggestion)
                }
                onSelectionChangeListener = { selStart, selEnd ->
                    state.selection = selStart..selEnd
                    // The view is already where the user put the caret, so record it as synced:
                    // otherwise the next update would treat this as an unapplied state change.
                    lastSyncedSelection.set(state.selection)
                    state.currentSuggestion = editableText.checkSuggestionNeeded()
                    onReceiveSuggestion(state.currentSuggestion)
                }
                if (onSelectRichContent != null) {
                    ViewCompat.setOnReceiveContentListener(
                        this,
                        arrayOf("image/*"),
                        ReceiveUriContentListener { onSelectRichContent(it) }
                    )
                }
                setOnTouchListener { _, event ->
                    // FORK (Stoa): a tap on an already-focused field emits no focus-change event, so a
                    // field whose IME never attached stays dead until the room is rebuilt. Two things
                    // are needed, not one: show() alone is inert when the input connection the IME is
                    // bound to is gone, so tear that connection down and re-create it first, then ask
                    // for the keyboard. Guarded on isAcceptingText, so a healthy keyboard is never
                    // reset mid-word, and NOT gated on hasFocus: if focus sits on another view, that
                    // guard would skip the only code that could fix this.
                    if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                        post {
                            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                            // Healthy path: the IME is already accepting text for this field, so leave
                            // it alone — restarting then would drop the word the IME is composing.
                            // Everything below runs only for the broken state this guard exists for.
                            if (imm?.isAcceptingText != true) {
                                requestFocus()
                                imm?.restartInput(this)
                                showKeyboard()
                            }
                        }
                    }
                    false
                }
                state.requestFocusAction = { this.requestFocus() }
            }
        },
        update = { editText ->
            editText.contentDescription = placeholder
            editText.applyStyleInCompose(richTextEditorStyle)
            editText.onEnterKeyListener = {
                onSendMessage()
                true
            }
            val text = state.text.value()
            mentionSpanUpdater.updateMentionSpans(text)
            if (state.text.needsDisplaying()) {
                editText.updateEditableText(text)
                state.text.update(editText.editableText, false)
            }
            // FORK (Stoa): apply the Compose selection only when the state has issued one we have
            // not applied yet. Re-applying it on every update fights the IME — a selection event
            // that arrives a frame late snaps the caret back to where it used to be while the IME
            // keeps inserting at its composing position, leaving the caret an arbitrary distance
            // from the characters appearing. A genuinely new state-side selection still lands.
            val selectionToApply = state.selection
            if (lastSyncedSelection.get() != selectionToApply) {
                lastSyncedSelection.set(selectionToApply)
                val currentTextRange = 0..editText.editableText.length
                val isNewSelectionValid = selectionToApply.first in currentTextRange && selectionToApply.last in currentTextRange
                val didSelectionChange = editText.selectionStart != selectionToApply.first || editText.selectionEnd != selectionToApply.last
                if (didSelectionChange && isNewSelectionValid) {
                    editText.setSelection(selectionToApply.first, selectionToApply.last)
                }
            }
        }
    )
}

private fun Editable.checkSuggestionNeeded(): Suggestion? {
    if (this.isEmpty()) return null
    var start = Selection.getSelectionStart(this)
    var end = Selection.getSelectionEnd(this)
    val range = 0..this.length

    if (start !in range || end !in range) {
        Timber.tag("checkSuggestionNeeded").e("Selection indices are out of bounds: start=$start, end=$end, text length=${this.length}")
        return null
    }

    // Make sure the selection order is correct, if not swap them: sometimes we can get the end before the start
    val tempEnd = end
    end = maxOf(start, end)
    start = minOf(start, tempEnd)

    var startOfWord = start
    while ((startOfWord > 0 || startOfWord == length) && !this[startOfWord - 1].isWhitespace()) {
        startOfWord--
    }
    if (startOfWord !in indices) return null
    val firstChar = this[startOfWord]

    // If a mention span already exists we don't need suggestions
    if (getSpans<MentionSpan>(startOfWord, startOfWord + 1).isNotEmpty()) return null

    return if (firstChar in listOf('@', '#', '/', ':')) {
        var endOfWord = end
        while (endOfWord < this.length && !this[endOfWord].isWhitespace()) {
            endOfWord++
        }
        if (startOfWord + 1 > endOfWord) {
            Timber.tag("checkSuggestionNeeded").e("No need to show suggestions for an invalid range (${startOfWord + 1}..$endOfWord)")
            return null
        }

        val text = this.subSequence(startOfWord + 1, endOfWord).toString()
        val suggestionType = when (firstChar) {
            '@' -> SuggestionType.Mention
            '#' -> SuggestionType.Room
            '/' -> SuggestionType.Command
            ':' -> SuggestionType.Emoji
            else -> error("Unknown suggestion type. This should never happen.")
        }
        Suggestion(startOfWord, endOfWord, suggestionType, text)
    } else {
        null
    }
}

@PreviewsDayNight
@Composable
internal fun MarkdownTextInputPreview() {
    ElementPreview {
        val style = ElementRichTextEditorStyle.composerStyle(hasFocus = true)
        MarkdownTextInput(
            state = aMarkdownTextEditorState(initialText = "Hello, World!"),
            placeholder = "Placeholder",
            placeholderColor = ElementTheme.colors.textSecondary,
            onTyping = {},
            onSendMessage = {},
            onReceiveSuggestion = {},
            richTextEditorStyle = style,
            onSelectRichContent = {},
        )
    }
}
