/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.createroom.impl.stoaconfigure

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.core.net.toUri
import dev.zacsweers.metro.Inject
import io.element.android.features.createroom.impl.StoaRoomTemplate
import io.element.android.libraries.architecture.AsyncAction
import io.element.android.libraries.architecture.Presenter
import io.element.android.libraries.architecture.runCatchingUpdatingState
import io.element.android.libraries.core.mimetype.MimeTypes
import io.element.android.libraries.matrix.api.MatrixClient
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.mediapickers.api.PickerProvider
import io.element.android.libraries.mediaupload.api.MediaOptimizationConfigProvider
import io.element.android.libraries.mediaupload.api.MediaPreProcessor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Presenter for the Stoa configure screen. It collects a name, a description and an avatar (a
 * bundled flat/3D emoji or a gallery image) and creates a room through [StoaRoomTemplate].
 *
 * Unlike upstream [io.element.android.features.createroom.impl.configureroom.ConfigureRoomPresenter],
 * there are no visibility / join-rule / address controls: the template is fixed by the Oracle spec
 * (`.council/oracle-newroom-spec.md`), so every created room is byte-for-byte identical.
 *
 * The creator-side `m.direct` marking is NOT done here — the spike proved `is_direct=true` creation
 * leaves the creator's `m.direct` unset, and the read-modify-write merge must be keyed by the
 * invitee, who is only known at the AddPeople step. That merge lands with the invite flow.
 */
@Inject
class StoaConfigureRoomPresenter(
    private val matrixClient: MatrixClient,
    private val mediaPickerProvider: PickerProvider,
    private val mediaPreProcessor: MediaPreProcessor,
    private val mediaOptimizationConfigProvider: MediaOptimizationConfigProvider,
    private val emojiRepository: StoaEmojiRepository,
) : Presenter<StoaConfigureRoomState> {

    @Composable
    override fun present(): StoaConfigureRoomState {
        var name by remember { mutableStateOf("") }
        var description by remember { mutableStateOf("") }
        var avatar by remember { mutableStateOf<StoaAvatarSelection>(StoaAvatarSelection.None) }
        var useThreeD by remember { mutableStateOf(false) }
        val createRoomAction = remember { mutableStateOf<AsyncAction<RoomId>>(AsyncAction.Uninitialized) }

        val galleryImagePicker = mediaPickerProvider.registerGalleryImagePicker(
            onResult = { uri -> if (uri != null) avatar = StoaAvatarSelection.Custom(uri.toString()) },
        )

        val localCoroutineScope = rememberCoroutineScope()

        fun createRoom() {
            // Re-entrancy guard: skip while a create is already in flight so a double-tap (or a
            // retry racing a still-loading create) can never create two rooms.
            if (createRoomAction.value.isLoading()) return
            createRoomAction.value = AsyncAction.Uninitialized
            localCoroutineScope.createRoom(name, description, avatar, createRoomAction)
        }

        fun handleEvent(event: StoaConfigureRoomEvent) {
            when (event) {
                is StoaConfigureRoomEvent.NameChanged -> name = event.name
                is StoaConfigureRoomEvent.DescriptionChanged -> description = event.description
                is StoaConfigureRoomEvent.EmojiSelected -> avatar = StoaAvatarSelection.Emoji(event.codepoint, useThreeD)
                StoaConfigureRoomEvent.LetterBubbleSelected -> avatar = StoaAvatarSelection.None
                StoaConfigureRoomEvent.ToggleThreeD -> {
                    useThreeD = !useThreeD
                    (avatar as? StoaAvatarSelection.Emoji)?.let { avatar = it.copy(useThreeD = useThreeD) }
                }
                StoaConfigureRoomEvent.ChoosePhoto -> galleryImagePicker.launch()
                StoaConfigureRoomEvent.CreateRoom -> createRoom()
                StoaConfigureRoomEvent.CancelCreateRoom -> createRoomAction.value = AsyncAction.Uninitialized
            }
        }

        return StoaConfigureRoomState(
            name = name,
            description = description,
            avatar = avatar,
            useThreeD = useThreeD,
            createRoomAction = createRoomAction.value,
            eventSink = ::handleEvent,
        )
    }

    private fun CoroutineScope.createRoom(
        name: String,
        description: String,
        avatar: StoaAvatarSelection,
        createRoomAction: MutableState<AsyncAction<RoomId>>,
    ) = launch {
        suspend {
            val avatarMxc = when (avatar) {
                is StoaAvatarSelection.Emoji -> uploadEmoji(avatar)
                is StoaAvatarSelection.Custom -> uploadCustom(avatar.uri.toUri())
                StoaAvatarSelection.None -> uploadLetterBubble(name)
            }
            val params = StoaRoomTemplate.parameters(
                name = name,
                topic = description.ifEmpty { null },
                avatarMxc = avatarMxc,
            )
            val roomId = matrixClient.createRoom(params).getOrThrow()
            // Best-effort: remember the bundled-emoji origin so a later edit reopens on the right
            // style + category. A lost origin only means the next edit opens flat at the top.
            persistAvatarOrigin(roomId, avatar)
            roomId
        }.runCatchingUpdatingState(createRoomAction)
    }

    private suspend fun persistAvatarOrigin(roomId: RoomId, avatar: StoaAvatarSelection) {
        val origin = when (avatar) {
            is StoaAvatarSelection.Emoji -> StoaAvatarOrigin(avatar.codepoint, avatar.useThreeD)
            else -> null
        }
        writeStoaAvatarOrigin(matrixClient, roomId, origin)
    }

    private suspend fun uploadEmoji(emoji: StoaAvatarSelection.Emoji): String {
        // Raw PNG bytes, not re-encoded — this is what preserves transparency for emoji avatars.
        val bytes = emojiRepository.open(StoaEmojiCatalog.assetPath(emoji.codepoint, emoji.useThreeD))
        return matrixClient.uploadMedia(MimeTypes.Png, bytes).getOrThrow()
    }

    /**
     * The default avatar when no icon is selected: the room name's first letter in a speech bubble,
     * derived from the current [name] at create time (so editing the name live-updates it). Falls
     * back to the empty bubble when the first char isn't A-Z.
     */
    private suspend fun uploadLetterBubble(name: String): String {
        val letter = StoaEmojiCatalog.defaultLetter(name)
        val bytes = emojiRepository.open(StoaEmojiCatalog.letterBubblePath(letter, useThreeD = false))
        return matrixClient.uploadMedia(MimeTypes.Png, bytes).getOrThrow()
    }

    private suspend fun uploadCustom(uri: Uri): String {
        // Gallery picks keep upstream's JPEG preprocess (ConfigureRoomPresenter.uploadAvatar).
        val preprocessed = mediaPreProcessor.process(
            uri = uri,
            mimeType = MimeTypes.Jpeg,
            deleteOriginal = false,
            mediaOptimizationConfig = mediaOptimizationConfigProvider.get(),
        ).getOrThrow()
        return matrixClient.uploadMedia(MimeTypes.Jpeg, preprocessed.file.readBytes()).getOrThrow()
    }
}
