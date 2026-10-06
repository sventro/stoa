/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.createroom.impl.stoaedit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.core.net.toUri
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import io.element.android.features.createroom.impl.stoaconfigure.StoaAvatarOrigin
import io.element.android.features.createroom.impl.stoaconfigure.StoaEmojiCatalog
import io.element.android.features.createroom.impl.stoaconfigure.StoaEmojiRepository
import io.element.android.features.createroom.impl.stoaconfigure.readStoaAvatarOrigin
import io.element.android.features.createroom.impl.stoaconfigure.writeStoaAvatarOrigin
import io.element.android.libraries.architecture.AsyncAction
import io.element.android.libraries.architecture.Presenter
import io.element.android.libraries.architecture.runCatchingUpdatingState
import io.element.android.libraries.core.mimetype.MimeTypes
import io.element.android.libraries.matrix.api.MatrixClient
import io.element.android.libraries.matrix.api.room.JoinedRoom
import io.element.android.libraries.mediapickers.api.PickerProvider
import io.element.android.libraries.mediaupload.api.MediaOptimizationConfigProvider
import io.element.android.libraries.mediaupload.api.MediaPreProcessor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Presenter for the Stoa room-edit screen. It reuses the create flow's bundled-emoji picker and the
 * raw-PNG / JPEG upload paths, but points them at the room's own state updates ([JoinedRoom.setName],
 * [JoinedRoom.setTopic], [JoinedRoom.updateAvatar]) instead of [MatrixClient.createRoom].
 *
 * Preloaded with the room's current name, topic and avatar (represented as [StoaRoomEditAvatar.Keep]).
 *
 * A room avatar is a raw-uploaded PNG, so its bundled-emoji origin (codepoint + flat/3D) is not
 * recoverable from the mxc URL. It is remembered per-room in global account data
 * (see [readStoaAvatarOrigin] / [writeStoaAvatarOrigin]); reopening the editor seeds the style
 * toggle and the picker's initial category from that origin, and a save rewrites it.
 */
@AssistedInject
class StoaRoomEditPresenter(
    @Assisted private val room: JoinedRoom,
    private val matrixClient: MatrixClient,
    private val mediaPickerProvider: PickerProvider,
    private val mediaPreProcessor: MediaPreProcessor,
    private val mediaOptimizationConfigProvider: MediaOptimizationConfigProvider,
    private val emojiRepository: StoaEmojiRepository,
) : Presenter<StoaRoomEditState> {
    @AssistedFactory
    interface Factory {
        fun create(room: JoinedRoom): StoaRoomEditPresenter
    }

    @Composable
    override fun present(): StoaRoomEditState {
        val initialRoomInfo = room.info()
        val initialName = initialRoomInfo.rawName.orEmpty()
        val initialDescription = initialRoomInfo.topic.orEmpty()
        val initialAvatarUrl = initialRoomInfo.avatarUrl

        var name by remember { mutableStateOf(initialName) }
        var description by remember { mutableStateOf(initialDescription) }
        var avatar by remember { mutableStateOf<StoaRoomEditAvatar>(StoaRoomEditAvatar.Keep) }
        var useThreeD by remember { mutableStateOf(false) }
        // The codepoint the picker scrolls to on first open: the room's remembered emoji origin, so
        // re-entering the editor lands on the category the icon came from. Null when none.
        var initialEmojiCodepoint by remember { mutableStateOf<String?>(null) }
        val saveAction = remember { mutableStateOf<AsyncAction<Unit>>(AsyncAction.Uninitialized) }

        LaunchedEffect(Unit) {
            val origin = readStoaAvatarOrigin(matrixClient, room.roomId)
            if (origin != null) {
                useThreeD = origin.useThreeD
                initialEmojiCodepoint = origin.codepoint
            }
        }

        val galleryImagePicker = mediaPickerProvider.registerGalleryImagePicker(
            onResult = { uri -> if (uri != null) avatar = StoaRoomEditAvatar.Custom(uri.toString()) },
        )

        val localCoroutineScope = rememberCoroutineScope()

        val saveEnabled = name != initialName || description != initialDescription || avatar != StoaRoomEditAvatar.Keep

        fun save() {
            if (saveAction.value.isLoading()) return
            saveAction.value = AsyncAction.Uninitialized
            localCoroutineScope.saveChanges(name, description, avatar, initialName, initialDescription, saveAction)
        }

        fun handleEvent(event: StoaRoomEditEvent) {
            when (event) {
                is StoaRoomEditEvent.NameChanged -> name = event.name
                is StoaRoomEditEvent.DescriptionChanged -> description = event.description
                is StoaRoomEditEvent.EmojiSelected -> avatar = StoaRoomEditAvatar.Emoji(event.codepoint, useThreeD)
                StoaRoomEditEvent.LetterBubbleSelected -> avatar = StoaRoomEditAvatar.Letter
                StoaRoomEditEvent.ToggleThreeD -> {
                    useThreeD = !useThreeD
                    (avatar as? StoaRoomEditAvatar.Emoji)?.let { avatar = it.copy(useThreeD = useThreeD) }
                }
                StoaRoomEditEvent.ChoosePhoto -> galleryImagePicker.launch()
                StoaRoomEditEvent.Save -> save()
                StoaRoomEditEvent.CancelSave -> saveAction.value = AsyncAction.Uninitialized
            }
        }

        return StoaRoomEditState(
            name = name,
            description = description,
            avatar = avatar,
            useThreeD = useThreeD,
            saveEnabled = saveEnabled,
            saveAction = saveAction.value,
            roomId = room.roomId,
            currentAvatarUrl = initialAvatarUrl,
            initialEmojiCodepoint = initialEmojiCodepoint,
            eventSink = ::handleEvent,
        )
    }

    private fun CoroutineScope.saveChanges(
        name: String,
        description: String,
        avatar: StoaRoomEditAvatar,
        initialName: String,
        initialDescription: String,
        saveAction: MutableState<AsyncAction<Unit>>,
    ) = launch {
        suspend {
            val results = mutableListOf<Result<Unit>>()
            if (name != initialName) {
                results.add(room.setName(name))
            }
            if (description != initialDescription) {
                results.add(room.setTopic(description))
            }
            when (avatar) {
                is StoaRoomEditAvatar.Emoji -> results.add(updateAvatar(avatar))
                StoaRoomEditAvatar.Letter -> results.add(updateAvatarWithLetter(name))
                is StoaRoomEditAvatar.Custom -> results.add(updateAvatar(avatar))
                StoaRoomEditAvatar.Keep -> Unit
            }
            if (results.all { it.isSuccess }) {
                persistAvatarOrigin(avatar)
                Unit
            } else {
                results.first { it.isFailure }.getOrThrow()
            }
        }.runCatchingUpdatingState(saveAction)
    }

    /** Best-effort: remember or clear the bundled-emoji origin so the next edit opens on the right style + category. */
    private suspend fun persistAvatarOrigin(avatar: StoaRoomEditAvatar) {
        val origin = when (avatar) {
            is StoaRoomEditAvatar.Emoji -> StoaAvatarOrigin(avatar.codepoint, avatar.useThreeD)
            else -> null
        }
        writeStoaAvatarOrigin(matrixClient, room.roomId, origin)
    }

    private suspend fun updateAvatar(emoji: StoaRoomEditAvatar.Emoji): Result<Unit> {
        // Raw PNG bytes, not re-encoded — preserves transparency (same path as create flow).
        val bytes = emojiRepository.open(StoaEmojiCatalog.assetPath(emoji.codepoint, emoji.useThreeD))
        return room.updateAvatar(MimeTypes.Png, bytes)
    }

    private suspend fun updateAvatarWithLetter(name: String): Result<Unit> {
        val letter = StoaEmojiCatalog.defaultLetter(name)
        val bytes = emojiRepository.open(StoaEmojiCatalog.letterBubblePath(letter, useThreeD = false))
        return room.updateAvatar(MimeTypes.Png, bytes)
    }

    private suspend fun updateAvatar(custom: StoaRoomEditAvatar.Custom): Result<Unit> {
        val preprocessed = mediaPreProcessor.process(
            uri = custom.uri.toUri(),
            mimeType = MimeTypes.Jpeg,
            deleteOriginal = false,
            mediaOptimizationConfig = mediaOptimizationConfigProvider.get(),
        ).getOrThrow()
        return room.updateAvatar(MimeTypes.Jpeg, preprocessed.file.readBytes())
    }
}
