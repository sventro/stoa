/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.search

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.compound.theme.ElementTheme
import io.element.android.libraries.designsystem.theme.components.Icon
import io.element.android.libraries.designsystem.theme.components.IconButton
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.designsystem.theme.components.Surface
import io.element.android.libraries.matrix.api.core.EventId
import io.element.android.libraries.matrix.api.search.ServerSearchResult
import io.element.android.libraries.ui.strings.CommonStrings
import io.element.android.libraries.core.coroutine.CoroutineDispatchers
import java.text.DateFormat
import java.util.Date

/**
 * Full-screen search over this room (or every room, toggled in the header).
 *
 * Results are plain rows: who said it, what they said, and when. Tapping one closes the overlay and
 * jumps the timeline to that event.
 */
@Composable
fun RoomSearchView(
    state: RoomSearchState,
    onResultClick: (EventId) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!state.isVisible) return

    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Surface(modifier = modifier.fillMaxSize()) {
        // The overlay replaces the whole screen, so it has to clear the status and navigation bars
        // itself: without this the field sits under the clock and the close button is unreachable.
        Column(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { state.eventSink(RoomSearchEvent.Hide) }) {
                    Icon(
                        imageVector = CompoundIcons.Close(),
                        contentDescription = stringResource(CommonStrings.action_cancel),
                    )
                }
                TextField(
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester),
                    value = state.query,
                    onValueChange = { state.eventSink(RoomSearchEvent.SetQuery(it)) },
                    singleLine = true,
                    placeholder = { Text("Search messages") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = ElementTheme.colors.bgCanvasDefault,
                        unfocusedContainerColor = ElementTheme.colors.bgCanvasDefault,
                    ),
                )
            }

            // Scope: two labelled options, one of them active, rather than a sentence that has to
            // be read to work out which mode you are in.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ScopeOption(
                    modifier = Modifier.weight(1f),
                    label = "This room",
                    selected = state.onlyThisRoom,
                    onClick = { if (!state.onlyThisRoom) state.eventSink(RoomSearchEvent.ToggleScope) },
                )
                ScopeOption(
                    modifier = Modifier.weight(1f),
                    label = "All rooms",
                    selected = !state.onlyThisRoom,
                    onClick = { if (state.onlyThisRoom) state.eventSink(RoomSearchEvent.ToggleScope) },
                )
            }

            // A failure is its own state, not an empty list: the two used to look identical, which
            // sent three rounds of debugging after the wrong cause.
            val status = state.status
            when {
                status is RoomSearchStatus.Error -> {
                    SearchErrorRow(
                        message = status.message,
                        onRetry = { state.eventSink(RoomSearchEvent.Retry) },
                    )
                }
                state.query.length < 2 -> {
                    EmptySearchMessage("Type at least two characters")
                }
                state.results.isEmpty() && status is RoomSearchStatus.Loading -> {
                    EmptySearchMessage("Searching…")
                }
                state.results.isEmpty() -> {
                    EmptySearchMessage("No matches")
                }
                else -> {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(state.results, key = { it.eventId.value }) { result ->
                            SearchResultRow(
                                result = result,
                                senderName = state.senderNames[result.senderId],
                                secondaryLabel = result.senderId.value,
                                roomLabel = if (state.onlyThisRoom) null else state.roomNames[result.roomId],
                                term = state.query,
                                onClick = { onResultClick(result.eventId) },
                            )
                        }
                        if (!state.endReached && !state.isLoading) {
                            item {
                                Text(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { state.eventSink(RoomSearchEvent.LoadMore) }
                                        .padding(16.dp),
                                    text = "Load more",
                                    style = ElementTheme.typography.fontBodyMdMedium,
                                    color = ElementTheme.colors.textActionPrimary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Failure, with the only affordance that helps: try again. */
@Composable
private fun SearchErrorRow(message: String?, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
    ) {
        Text(
            text = "Search failed",
            style = ElementTheme.typography.fontBodyMdMedium,
            color = ElementTheme.colors.textPrimary,
        )
        if (!message.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = message,
                style = ElementTheme.typography.fontBodySmRegular,
                color = ElementTheme.colors.textSecondary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            modifier = Modifier
                .clip(RoundedCornerShape(percent = 50))
                .background(ElementTheme.colors.bgAccentSubtle)
                .clickable(onClick = onRetry)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            text = "Try again",
            style = ElementTheme.typography.fontBodyMdMedium,
            color = ElementTheme.colors.textActionPrimary,
        )
    }
}

@Composable
private fun EmptySearchMessage(text: String) {
    Text(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        text = text,
        style = ElementTheme.typography.fontBodyMdRegular,
        color = ElementTheme.colors.textSecondary,
    )
}

/**
 * Cuts a window of text around the first occurrence of [term] so the row shows the match in
 * context rather than the opening of a long message, which may not mention the term at all.
 */
private fun snippetAround(body: String, term: String, before: Int = 28, after: Int = 80): String {
    if (term.isBlank()) return body.take(before + after)
    val index = body.indexOf(term, ignoreCase = true)
    if (index < 0) return body.take(before + after)
    val start = (index - before).coerceAtLeast(0)
    val end = (index + term.length + after).coerceAtMost(body.length)
    return buildString {
        if (start > 0) append("…")
        append(body.substring(start, end).trim())
        if (end < body.length) append("…")
    }
}

/** Marks every occurrence of [term] inside [text], case-insensitively. */
private fun highlightTerm(text: String, term: String, color: Color): AnnotatedString = buildAnnotatedString {
    if (term.isBlank()) {
        append(text)
        return@buildAnnotatedString
    }
    var cursor = 0
    while (true) {
        val index = text.indexOf(term, startIndex = cursor, ignoreCase = true)
        if (index < 0) {
            append(text.substring(cursor))
            break
        }
        if (index > cursor) append(text.substring(cursor, index))
        withStyle(SpanStyle(color = color, fontWeight = FontWeight.Medium)) {
            append(text.substring(index, index + term.length))
        }
        cursor = index + term.length
    }
}

@Composable
private fun SearchResultRow(
    result: ServerSearchResult,
    senderName: String?,
    secondaryLabel: String,
    roomLabel: String?,
    term: String,
    onClick: () -> Unit,
) {
    val body = result.body.ifBlank { "(not a text message)" }
    val snippet = remember(body, term) { snippetAround(body, term) }
    // Read the colour in composition; ElementTheme.colors is @Composable and cannot be touched
    // from inside remember.
    val highlightColor = ElementTheme.colors.textActionPrimary
    val highlighted = remember(snippet, term, highlightColor) {
        highlightTerm(snippet, term, highlightColor)
    }
    // Shown beside the display name: the room when searching across rooms, otherwise the alias.
    val secondary = secondaryLabel
    val time = remember(result.timestamp) {
        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(result.timestamp))
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                if (senderName != null) {
                    Text(
                        text = senderName,
                        style = ElementTheme.typography.fontBodyMdMedium,
                        color = ElementTheme.colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    modifier = Modifier.weight(1f, fill = false),
                    text = secondary,
                    style = ElementTheme.typography.fontBodySmRegular,
                    color = ElementTheme.colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (roomLabel != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    RoomPill(roomLabel)
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = time,
                style = ElementTheme.typography.fontBodySmRegular,
                color = ElementTheme.colors.textSecondary,
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = highlighted,
            style = ElementTheme.typography.fontBodyMdRegular,
            color = ElementTheme.colors.textSecondary,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}


/**
 * Room a result came from, shown only when searching across rooms. Accent-tinted so it reads as
 * provenance rather than as part of the message.
 */
@Composable
private fun RoomPill(roomName: String) {
    Text(
        modifier = Modifier
            .background(
                color = ElementTheme.colors.bgAccentSubtle,
                shape = RoundedCornerShape(percent = 50),
            )
            .padding(horizontal = 8.dp, vertical = 2.dp),
        text = "Room: $roomName",
        style = ElementTheme.typography.fontBodyXsMedium,
        color = ElementTheme.colors.textActionPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** One option of the scope switch: filled when active, quiet when not. */
@Composable
private fun ScopeOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Text(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (selected) ElementTheme.colors.bgSubtleSecondary else ElementTheme.colors.bgCanvasDefault
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        text = label,
        textAlign = TextAlign.Center,
        style = ElementTheme.typography.fontBodyMdMedium,
        color = if (selected) ElementTheme.colors.textPrimary else ElementTheme.colors.textSecondary,
    )
}

