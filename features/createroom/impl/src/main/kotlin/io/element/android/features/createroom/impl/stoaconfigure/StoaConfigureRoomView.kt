/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.createroom.impl.stoaconfigure

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import io.element.android.compound.theme.ElementTheme
import io.element.android.features.createroom.impl.R
import io.element.android.libraries.designsystem.components.async.AsyncActionView
import io.element.android.libraries.designsystem.components.async.AsyncActionViewDefaults
import io.element.android.libraries.designsystem.components.button.BackButton
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.theme.components.ListSectionHeader
import io.element.android.libraries.designsystem.theme.components.Scaffold
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.designsystem.theme.components.TextButton
import io.element.android.libraries.designsystem.theme.components.TextField
import io.element.android.libraries.designsystem.theme.components.TopAppBar
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.ui.strings.CommonStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
                .verticalScroll(rememberScrollState())
                .fillMaxWidth(),
        ) {
            TextField(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                label = stringResource(CommonStrings.common_name),
                value = state.name,
                placeholder = stringResource(R.string.screen_createroom_name_placeholder),
                singleLine = true,
                onValueChange = { state.eventSink(StoaConfigureRoomEvent.NameChanged(it)) },
            )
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
            Spacer(modifier = Modifier.height(16.dp))
            AvatarPicker(
                state = state,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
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

@Composable
private fun AvatarPicker(
    state: StoaConfigureRoomState,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        ListSectionHeader(title = stringResource(R.string.screen_createroom_avatar_section_title))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            VariantToggle(
                label = stringResource(R.string.screen_createroom_flat),
                selected = !state.useThreeD,
                onClick = { state.eventSink(StoaConfigureRoomEvent.ToggleThreeD) },
            )
            VariantToggle(
                label = stringResource(R.string.screen_createroom_3d),
                selected = state.useThreeD,
                onClick = { state.eventSink(StoaConfigureRoomEvent.ToggleThreeD) },
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        StoaEmojiGrid(
            useThreeD = state.useThreeD,
            selectedCodepoint = (state.avatar as? StoaAvatarSelection.Emoji)?.codepoint,
            onEmojiSelected = { state.eventSink(StoaConfigureRoomEvent.EmojiSelected(it)) },
        )
        Spacer(modifier = Modifier.height(8.dp))
        TextButton(
            text = stringResource(R.string.screen_createroom_choose_photo),
            onClick = { state.eventSink(StoaConfigureRoomEvent.ChoosePhoto) },
        )
    }
}

@Composable
private fun VariantToggle(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = CircleShape
    Text(
        text = label,
        style = ElementTheme.typography.fontBodyMdMedium,
        color = if (selected) ElementTheme.colors.textActionAccent else ElementTheme.colors.textSecondary,
        modifier = Modifier
            .clip(shape)
            .border(
                width = 1.dp,
                color = if (selected) ElementTheme.colors.borderInteractivePrimary else ElementTheme.colors.borderInteractiveSecondary,
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
private fun StoaEmojiGrid(
    useThreeD: Boolean,
    selectedCodepoint: String?,
    onEmojiSelected: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        StoaEmojiCatalog.EMOJIS.chunked(8).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { emoji ->
                    StoaEmojiCell(
                        codepoint = emoji.codepoint,
                        useThreeD = useThreeD,
                        selected = emoji.codepoint == selectedCodepoint,
                        onClick = { onEmojiSelected(emoji.codepoint) },
                        modifier = Modifier.weight(1f),
                    )
                }
                // Pad the last row so cells keep a consistent size.
                repeat(8 - row.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun StoaEmojiCell(
    codepoint: String,
    useThreeD: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null, codepoint, useThreeD) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open(StoaEmojiCatalog.assetPath(codepoint, useThreeD)).use { stream ->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()
                }
            }.getOrNull()
        }
    }
    val borderColor = if (selected) ElementTheme.colors.borderInteractivePrimary else ElementTheme.colors.borderInteractiveSecondary
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(CircleShape)
            .border(width = if (selected) 2.dp else 1.dp, color = borderColor, shape = CircleShape)
            .clickable(onClick = onClick)
            .padding(4.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap!!,
                contentDescription = null,
                modifier = Modifier.fillMaxWidth(),
                contentScale = ContentScale.Fit,
            )
        }
    }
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
