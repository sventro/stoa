/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.createroom.impl.stoaedit

import androidx.core.net.toUri
import com.google.common.truth.Truth.assertThat
import io.element.android.features.createroom.impl.stoaconfigure.StoaEmojiCatalog
import io.element.android.features.createroom.impl.stoaconfigure.StoaEmojiRepository
import io.element.android.libraries.architecture.AsyncAction
import io.element.android.libraries.core.mimetype.MimeTypes
import io.element.android.libraries.matrix.test.room.FakeBaseRoom
import io.element.android.libraries.matrix.test.room.FakeJoinedRoom
import io.element.android.libraries.matrix.test.room.aRoomInfo
import io.element.android.libraries.mediapickers.api.PickerProvider
import io.element.android.libraries.mediapickers.test.FakePickerProvider
import io.element.android.libraries.mediaupload.api.MediaPreProcessor
import io.element.android.libraries.mediaupload.api.MediaUploadInfo
import io.element.android.libraries.mediaupload.test.FakeMediaOptimizationConfigProvider
import io.element.android.libraries.mediaupload.test.FakeMediaPreProcessor
import io.element.android.tests.testutils.WarmUpRule
import io.element.android.tests.testutils.robolectric.RobolectricTest
import io.element.android.tests.testutils.test
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import java.io.File

class StoaRoomEditPresenterTest : RobolectricTest() {
    @get:Rule
    val warmUpRule = WarmUpRule()

    @Test
    fun `present - preloads the room name, description and a keep avatar, disabled save`() = runTest {
        val room = FakeJoinedRoom(
            baseRoom = FakeBaseRoom(
                initialRoomInfo = aRoomInfo(rawName = "Council", topic = "The builders"),
            ),
        )
        val presenter = createPresenter(room)
        presenter.test {
            val state = awaitItem()
            assertThat(state.name).isEqualTo("Council")
            assertThat(state.description).isEqualTo("The builders")
            assertThat(state.avatar).isEqualTo(StoaRoomEditAvatar.Keep)
            assertThat(state.saveEnabled).isFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `present - surfaces the room's real current avatar url and id for the keep preview`() = runTest {
        val room = FakeJoinedRoom(
            baseRoom = FakeBaseRoom(
                initialRoomInfo = aRoomInfo(rawName = "Council", avatarUrl = "mxc://home.arpa/avatar"),
            ),
        )
        val presenter = createPresenter(room)
        presenter.test {
            val state = awaitItem()
            assertThat(state.currentAvatarUrl).isEqualTo("mxc://home.arpa/avatar")
            assertThat(state.roomId).isEqualTo(room.roomId)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `present - save reaches the room object with name, topic and avatar, not mocked away`() = runTest {
        val setNameCalls = mutableListOf<String>()
        val setTopicCalls = mutableListOf<String>()
        val updateAvatarCalls = mutableListOf<Pair<String, ByteArray>>()
        val room = FakeJoinedRoom(
            baseRoom = FakeBaseRoom(initialRoomInfo = aRoomInfo(rawName = "Old", topic = "Old topic")),
            setNameResult = { name -> setNameCalls.add(name); Result.success(Unit) },
            setTopicResult = { topic -> setTopicCalls.add(topic); Result.success(Unit) },
            updateAvatarResult = { mime, data -> updateAvatarCalls.add(mime to data); Result.success(Unit) },
        )
        val presenter = createPresenter(room, emojiRepository = FakeStoaEmojiRepository())
        presenter.test {
            val initialState = awaitItem()
            initialState.eventSink(StoaRoomEditEvent.NameChanged("New"))
            awaitItem()
            initialState.eventSink(StoaRoomEditEvent.DescriptionChanged("New topic"))
            awaitItem()
            initialState.eventSink(StoaRoomEditEvent.EmojiSelected(EMOJI_CODEPOINT))
            awaitItem().eventSink(StoaRoomEditEvent.Save)

            assertThat(awaitItem().saveAction.isLoading()).isTrue()
            assertThat(awaitItem().saveAction.isSuccess()).isTrue()

            assertThat(setNameCalls).containsExactly("New")
            assertThat(setTopicCalls).containsExactly("New topic")
            assertThat(updateAvatarCalls.map { it.first }).containsExactly(MimeTypes.Png)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `present - save skips fields that were not changed`() = runTest {
        val setNameCalls = mutableListOf<String>()
        val setTopicCalls = mutableListOf<String>()
        val updateAvatarCalls = mutableListOf<Pair<String, ByteArray>>()
        val room = FakeJoinedRoom(
            baseRoom = FakeBaseRoom(initialRoomInfo = aRoomInfo(rawName = "Old", topic = "Old topic")),
            setNameResult = { name -> setNameCalls.add(name); Result.success(Unit) },
            setTopicResult = { topic -> setTopicCalls.add(topic); Result.success(Unit) },
            updateAvatarResult = { mime, data -> updateAvatarCalls.add(mime to data); Result.success(Unit) },
        )
        val presenter = createPresenter(room)
        presenter.test {
            val initialState = awaitItem()
            // Only the name changes; description and avatar stay untouched.
            initialState.eventSink(StoaRoomEditEvent.NameChanged("New"))
            awaitItem().eventSink(StoaRoomEditEvent.Save)

            assertThat(awaitItem().saveAction.isLoading()).isTrue()
            assertThat(awaitItem().saveAction.isSuccess()).isTrue()

            assertThat(setNameCalls).containsExactly("New")
            assertThat(setTopicCalls).isEmpty()
            assertThat(updateAvatarCalls).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `present - emoji avatar uploads raw PNG bytes and never touches the gallery preprocessor`() = runTest {
        val mediaPreProcessor = FakeMediaPreProcessor()
        val updateAvatarCalls = mutableListOf<Pair<String, ByteArray>>()
        val repo = FakeStoaEmojiRepository()
        val room = FakeJoinedRoom(
            baseRoom = FakeBaseRoom(initialRoomInfo = aRoomInfo(rawName = "Room")),
            updateAvatarResult = { mime, data -> updateAvatarCalls.add(mime to data); Result.success(Unit) },
        )
        val presenter = createPresenter(room, mediaPreProcessor = mediaPreProcessor, emojiRepository = repo)
        presenter.test {
            val initialState = awaitItem()
            initialState.eventSink(StoaRoomEditEvent.EmojiSelected(EMOJI_CODEPOINT))
            awaitItem().eventSink(StoaRoomEditEvent.Save)

            assertThat(awaitItem().saveAction.isLoading()).isTrue()
            assertThat(awaitItem().saveAction.isSuccess()).isTrue()

            assertThat(repo.openedPath).isEqualTo(StoaEmojiCatalog.flatPath(EMOJI_CODEPOINT))
            assertThat(updateAvatarCalls.map { it.first }).containsExactly(MimeTypes.Png)
            assertThat(mediaPreProcessor.processCallCount).isEqualTo(0)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `present - custom gallery avatar goes through the JPEG preprocessor`() = runTest {
        val mediaPreProcessor = FakeMediaPreProcessor()
        val picker = FakePickerProvider()
        val updateAvatarCalls = mutableListOf<Pair<String, ByteArray>>()
        val room = FakeJoinedRoom(
            baseRoom = FakeBaseRoom(initialRoomInfo = aRoomInfo(rawName = "Room")),
            updateAvatarResult = { mime, data -> updateAvatarCalls.add(mime to data); Result.success(Unit) },
        )
        val presenter = createPresenter(room, pickerProvider = picker, mediaPreProcessor = mediaPreProcessor)
        val file = File.createTempFile("stoa-edit", "jpg")
        try {
            mediaPreProcessor.givenResult(Result.success(MediaUploadInfo.Image(file, mockk(), mockk())))
            presenter.test {
                val initialState = awaitItem()
                picker.givenResult(AN_URI.toUri())
                initialState.eventSink(StoaRoomEditEvent.ChoosePhoto)
                val avatarChosen = awaitItem()
                assertThat(avatarChosen.avatar).isInstanceOf(StoaRoomEditAvatar.Custom::class.java)
                avatarChosen.eventSink(StoaRoomEditEvent.Save)

                assertThat(awaitItem().saveAction.isLoading()).isTrue()
                assertThat(awaitItem().saveAction.isSuccess()).isTrue()

                assertThat(mediaPreProcessor.processCallCount).isEqualTo(1)
                assertThat(updateAvatarCalls.map { it.first }).containsExactly(MimeTypes.Jpeg)
                cancelAndIgnoreRemainingEvents()
            }
        } finally {
            file.delete()
        }
    }

    @Test
    fun `present - selecting the letter bubble uploads the name's first letter as a raw PNG`() = runTest {
        val repo = FakeStoaEmojiRepository()
        val updateAvatarCalls = mutableListOf<Pair<String, ByteArray>>()
        val room = FakeJoinedRoom(
            baseRoom = FakeBaseRoom(initialRoomInfo = aRoomInfo(rawName = "council")),
            updateAvatarResult = { mime, data -> updateAvatarCalls.add(mime to data); Result.success(Unit) },
        )
        val presenter = createPresenter(room, emojiRepository = repo)
        presenter.test {
            val initialState = awaitItem()
            initialState.eventSink(StoaRoomEditEvent.LetterBubbleSelected)
            awaitItem().eventSink(StoaRoomEditEvent.Save)

            assertThat(awaitItem().saveAction.isLoading()).isTrue()
            assertThat(awaitItem().saveAction.isSuccess()).isTrue()

            assertThat(repo.openedPath).isEqualTo(StoaEmojiCatalog.letterBubblePath('C', useThreeD = false))
            assertThat(updateAvatarCalls.map { it.first }).containsExactly(MimeTypes.Png)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `present - a failed save surfaces the error state`() = runTest {
        val room = FakeJoinedRoom(
            baseRoom = FakeBaseRoom(initialRoomInfo = aRoomInfo(rawName = "Old")),
            setNameResult = { Result.failure(AN_EXCEPTION) },
        )
        val presenter = createPresenter(room)
        presenter.test {
            val initialState = awaitItem()
            initialState.eventSink(StoaRoomEditEvent.NameChanged("New"))
            awaitItem().eventSink(StoaRoomEditEvent.Save)

            assertThat(awaitItem().saveAction.isLoading()).isTrue()
            assertThat(awaitItem().saveAction).isInstanceOf(AsyncAction.Failure::class.java)
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun createPresenter(
        room: FakeJoinedRoom,
        pickerProvider: PickerProvider = FakePickerProvider(),
        mediaPreProcessor: MediaPreProcessor = FakeMediaPreProcessor(),
        emojiRepository: StoaEmojiRepository = FakeStoaEmojiRepository(),
    ): StoaRoomEditPresenter = StoaRoomEditPresenter(
        room = room,
        mediaPickerProvider = pickerProvider,
        mediaPreProcessor = mediaPreProcessor,
        mediaOptimizationConfigProvider = FakeMediaOptimizationConfigProvider(),
        emojiRepository = emojiRepository,
    )

    private class FakeStoaEmojiRepository(
        private val openResult: (String) -> ByteArray = { byteArrayOf(1, 2, 3) },
    ) : StoaEmojiRepository {
        var openedPath: String? = null
            private set

        override suspend fun open(path: String): ByteArray {
            openedPath = path
            return openResult(path)
        }
    }

    private companion object {
        const val EMOJI_CODEPOINT = "1f600"
        const val AN_URI = "content://uri_from_gallery"
        val AN_EXCEPTION = IllegalStateException("boom")
    }
}
