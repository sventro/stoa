/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.search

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

            when {
                state.query.length < 2 -> {
                    EmptySearchMessage("Type at least two characters")
                }
                state.results.isEmpty() && state.isLoading -> {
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

@Composable
private fun SearchResultRow(
    result: ServerSearchResult,
    senderName: String?,
    onClick: () -> Unit,
) {
    val body = result.body.ifBlank { "(not a text message)" }
    // Fall back to the id until the profile lookup lands.
    val sender = senderName ?: result.senderId.value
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
            Text(
                modifier = Modifier.weight(1f),
                text = sender,
                style = ElementTheme.typography.fontBodyMdMedium,
                color = ElementTheme.colors.textPrimary,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = time,
                style = ElementTheme.typography.fontBodySmRegular,
                color = ElementTheme.colors.textSecondary,
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = body,
            style = ElementTheme.typography.fontBodyMdRegular,
            color = ElementTheme.colors.textSecondary,
            maxLines = 3,
        )
    }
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

