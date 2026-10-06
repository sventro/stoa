/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.createroom.impl.stoaedit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import io.element.android.features.createroom.impl.R
import io.element.android.features.createroom.impl.stoaconfigure.StoaAvatarGridTestTag
import io.element.android.features.createroom.impl.stoaconfigure.StoaAvatarPreview
import io.element.android.features.createroom.impl.stoaconfigure.StoaStyleSelector
import io.element.android.features.createroom.impl.stoaconfigure.stoaAvatarSections
import io.element.android.features.createroom.impl.stoaconfigure.stoaSectionScrollIndexFor
import io.element.android.libraries.designsystem.components.async.AsyncActionView
import io.element.android.libraries.designsystem.components.async.AsyncActionViewDefaults
import io.element.android.libraries.designsystem.components.avatar.Avatar
import io.element.android.libraries.designsystem.components.avatar.AvatarType
import io.element.android.libraries.designsystem.components.button.BackButton
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.theme.components.ListSectionHeader
import io.element.android.libraries.designsystem.theme.components.Scaffold
import io.element.android.libraries.designsystem.theme.components.TextButton
import io.element.android.libraries.designsystem.theme.components.TextField
import io.element.android.libraries.designsystem.theme.components.TopAppBar
import io.element.android.libraries.ui.strings.CommonStrings

@Composable
fun StoaRoomEditView(
    state: StoaRoomEditState,
    onBackClick: () -> Unit,
    onSaved: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                titleStr = stringResource(R.string.screen_createroom_edit_room_title),
                navigationIcon = { BackButton(onClick = onBackClick) },
                actions = {
                    TextButton(
                        text = stringResource(CommonStrings.action_save),
                        enabled = state.saveEnabled,
                        onClick = { state.eventSink(StoaRoomEditEvent.Save) },
                    )
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .imePadding()
                .fillMaxSize(),
        ) {
            // Name + icon preview — pinned above the scroll area.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when (val avatar = state.avatar) {
                    // Keep renders the room's real current avatar (or the name's initial when there
                    // is none), via the same Avatar/mxc path the rail uses — not the letter bubble.
                    StoaRoomEditAvatar.Keep -> Avatar(
                        avatarData = stoaRoomEditKeepAvatarData(
                            roomId = state.roomId,
                            name = state.name,
                            currentAvatarUrl = state.currentAvatarUrl,
                        ),
                        avatarType = AvatarType.Room(),
                    )
                    is StoaRoomEditAvatar.Emoji -> StoaAvatarPreview(
                        emojiCodepoint = avatar.codepoint,
                        emojiUseThreeD = avatar.useThreeD,
                        customUri = null,
                        roomName = state.name,
                    )
                    is StoaRoomEditAvatar.Custom -> StoaAvatarPreview(
                        emojiCodepoint = null,
                        emojiUseThreeD = false,
                        customUri = avatar.uri,
                        roomName = state.name,
                    )
                    // Letter = the name's letter-bubble default.
                    StoaRoomEditAvatar.Letter -> StoaAvatarPreview(
                        emojiCodepoint = null,
                        emojiUseThreeD = false,
                        customUri = null,
                        roomName = state.name,
                    )
                }
                TextField(
                    modifier = Modifier.weight(1f),
                    label = stringResource(R.string.screen_createroom_name_and_icon_label),
                    value = state.name,
                    placeholder = stringResource(R.string.screen_createroom_name_placeholder),
                    singleLine = true,
                    onValueChange = { state.eventSink(StoaRoomEditEvent.NameChanged(it)) },
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            TextField(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                label = stringResource(R.string.screen_createroom_description_label),
                value = state.description,
                placeholder = stringResource(R.string.screen_createroom_description_placeholder),
                maxLines = 3,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                onValueChange = { state.eventSink(StoaRoomEditEvent.DescriptionChanged(it)) },
            )
            // The Flat | 3D | Custom selector row — pinned, never scrolls away.
            Spacer(modifier = Modifier.height(16.dp))
            ListSectionHeader(title = stringResource(R.string.screen_createroom_avatar_section_title))
            StoaStyleSelector(
                useThreeD = state.useThreeD,
                isCustomSelected = state.avatar is StoaRoomEditAvatar.Custom,
                onFlat = { state.eventSink(StoaRoomEditEvent.ToggleThreeD) },
                onThreeD = { state.eventSink(StoaRoomEditEvent.ToggleThreeD) },
                onCustom = { state.eventSink(StoaRoomEditEvent.ChoosePhoto) },
            )
            // Only the emoji grid scrolls, inside its own bounded area.
            val gridState = rememberLazyListState()
            // Scroll to the category the room's icon came from, so re-entering the picker starts on
            // the remembered flat/3D origin's category instead of the top. Runs once on first open.
            LaunchedEffect(state.initialEmojiCodepoint) {
                if (state.initialEmojiCodepoint != null) {
                    gridState.scrollToItem(stoaSectionScrollIndexFor(state.initialEmojiCodepoint))
                }
            }
            LazyColumn(
                state = gridState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .semantics { testTag = StoaAvatarGridTestTag },
            ) {
                stoaAvatarSections(
                    useThreeD = state.useThreeD,
                    roomName = state.name,
                    isLetterSelected = state.avatar is StoaRoomEditAvatar.Letter,
                    selectedCodepoint = (state.avatar as? StoaRoomEditAvatar.Emoji)?.codepoint,
                    onLetterBubbleSelected = { state.eventSink(StoaRoomEditEvent.LetterBubbleSelected) },
                    onEmojiSelected = { state.eventSink(StoaRoomEditEvent.EmojiSelected(it)) },
                )
            }
        }
    }

    AsyncActionView(
        async = state.saveAction,
        progressDialog = {
            AsyncActionViewDefaults.ProgressDialog(
                progressText = stringResource(R.string.screen_createroom_updating_room),
            )
        },
        onSuccess = { onSaved() },
        errorMessage = { stringResource(R.string.screen_createroom_error) },
        onRetry = { state.eventSink(StoaRoomEditEvent.Save) },
        onErrorDismiss = { state.eventSink(StoaRoomEditEvent.CancelSave) },
    )
}

@PreviewsDayNight
@Composable
internal fun StoaRoomEditViewPreview(@PreviewParameter(StoaRoomEditStatePreviewParam::class) state: StoaRoomEditState) =
    ElementPreview {
        StoaRoomEditView(
            state = state,
            onBackClick = {},
            onSaved = {},
        )
    }
