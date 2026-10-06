/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.createroom.impl.stoaconfigure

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import io.element.android.features.createroom.impl.R
import io.element.android.libraries.designsystem.components.async.AsyncActionView
import io.element.android.libraries.designsystem.components.async.AsyncActionViewDefaults
import io.element.android.libraries.designsystem.components.button.BackButton
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.theme.components.ListSectionHeader
import io.element.android.libraries.designsystem.theme.components.Scaffold
import io.element.android.libraries.designsystem.theme.components.TextButton
import io.element.android.libraries.designsystem.theme.components.TextField
import io.element.android.libraries.designsystem.theme.components.TopAppBar
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.ui.strings.CommonStrings

@Composable
fun StoaConfigureRoomView(
    state: StoaConfigureRoomState,
    onBackClick: () -> Unit,
    onCreateRoomSuccess: (RoomId) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                titleStr = stringResource(R.string.screen_createroom_title),
                navigationIcon = { BackButton(onClick = onBackClick) },
                actions = {
                    TextButton(
                        text = stringResource(CommonStrings.action_create),
                        enabled = state.isValid,
                        onClick = { state.eventSink(StoaConfigureRoomEvent.CreateRoom) },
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
            val (emojiCodepoint, emojiUseThreeD, customUri) = when (val avatar = state.avatar) {
                is StoaAvatarSelection.Emoji -> Triple(avatar.codepoint, avatar.useThreeD, null)
                is StoaAvatarSelection.Custom -> Triple(null, false, avatar.uri)
                StoaAvatarSelection.None -> Triple(null, false, null)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StoaAvatarPreview(
                    emojiCodepoint = emojiCodepoint,
                    emojiUseThreeD = emojiUseThreeD,
                    customUri = customUri,
                    roomName = state.name,
                )
                TextField(
                    modifier = Modifier.weight(1f),
                    label = stringResource(R.string.screen_createroom_name_and_icon_label),
                    value = state.name,
                    placeholder = stringResource(R.string.screen_createroom_name_placeholder),
                    singleLine = true,
                    onValueChange = { state.eventSink(StoaConfigureRoomEvent.NameChanged(it)) },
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
                onValueChange = { state.eventSink(StoaConfigureRoomEvent.DescriptionChanged(it)) },
            )
            // The Flat | 3D | Custom selector row — pinned, never scrolls away.
            Spacer(modifier = Modifier.height(16.dp))
            ListSectionHeader(title = stringResource(R.string.screen_createroom_avatar_section_title))
            StoaStyleSelector(
                useThreeD = state.useThreeD,
                isCustomSelected = state.avatar is StoaAvatarSelection.Custom,
                onFlat = { state.eventSink(StoaConfigureRoomEvent.ToggleThreeD) },
                onThreeD = { state.eventSink(StoaConfigureRoomEvent.ToggleThreeD) },
                onCustom = { state.eventSink(StoaConfigureRoomEvent.ChoosePhoto) },
            )
            // Only the emoji grid scrolls, inside its own bounded area.
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .semantics { testTag = StoaAvatarGridTestTag },
            ) {
                stoaAvatarSections(
                    useThreeD = state.useThreeD,
                    roomName = state.name,
                    isLetterSelected = state.avatar is StoaAvatarSelection.None,
                    selectedCodepoint = (state.avatar as? StoaAvatarSelection.Emoji)?.codepoint,
                    onLetterBubbleSelected = { state.eventSink(StoaConfigureRoomEvent.LetterBubbleSelected) },
                    onEmojiSelected = { state.eventSink(StoaConfigureRoomEvent.EmojiSelected(it)) },
                )
            }
        }
    }

    AsyncActionView(
        async = state.createRoomAction,
        progressDialog = {
            AsyncActionViewDefaults.ProgressDialog(
                progressText = stringResource(CommonStrings.common_creating_room),
            )
        },
        onSuccess = { onCreateRoomSuccess(it) },
        errorMessage = { stringResource(R.string.screen_createroom_error) },
        onRetry = { state.eventSink(StoaConfigureRoomEvent.CreateRoom) },
        onErrorDismiss = { state.eventSink(StoaConfigureRoomEvent.CancelCreateRoom) },
    )
}

@PreviewsDayNight
@Composable
internal fun StoaConfigureRoomViewPreview(@PreviewParameter(StoaConfigureRoomStatePreviewParam::class) state: StoaConfigureRoomState) =
    ElementPreview {
        StoaConfigureRoomView(
            state = state,
            onBackClick = {},
            onCreateRoomSuccess = {},
        )
    }
