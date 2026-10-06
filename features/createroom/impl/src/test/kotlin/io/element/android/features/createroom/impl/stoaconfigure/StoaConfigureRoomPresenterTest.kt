/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.createroom.impl.stoaconfigure

import androidx.core.net.toUri
import com.google.common.truth.Truth.assertThat
import io.element.android.features.createroom.impl.StoaRoomTemplate
import io.element.android.libraries.architecture.AsyncAction
import io.element.android.libraries.matrix.api.MatrixClient
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.createroom.CreateRoomParameters
import io.element.android.libraries.matrix.test.AN_EXCEPTION
import io.element.android.libraries.matrix.test.FakeMatrixClient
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

class StoaConfigureRoomPresenterTest : RobolectricTest() {
    @get:Rule
    val warmUpRule = WarmUpRule()

    @Test
    fun `present - initial state is empty, with no avatar and no create action`() = runTest {
        val presenter = createPresenter()
        presenter.test {
            val state = awaitItem()
            assertThat(state.name).isEmpty()
            assertThat(state.description).isEmpty()
            assertThat(state.avatar).isEqualTo(StoaAvatarSelection.None)
            assertThat(state.useThreeD).isFalse()
            assertThat(state.createRoomAction).isInstanceOf(AsyncAction.Uninitialized::class.java)
            assertThat(state.isValid).isFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `present - selecting an emoji updates the avatar selection`() = runTest {
        val presenter = createPresenter()
        presenter.test {
            val initialState = awaitItem()
            initialState.eventSink(StoaConfigureRoomEvent.EmojiSelected(EMOJI_CODEPOINT))
            val updated = awaitItem()
            assertThat(updated.avatar).isEqualTo(StoaAvatarSelection.Emoji(EMOJI_CODEPOINT, useThreeD = false))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `present - toggling 3D then selecting an emoji keeps the 3D variant`() = runTest {
        val presenter = createPresenter()
        presenter.test {
            val initialState = awaitItem()
            initialState.eventSink(StoaConfigureRoomEvent.ToggleThreeD)
            val afterToggle = awaitItem()
            assertThat(afterToggle.useThreeD).isTrue()
            afterToggle.eventSink(StoaConfigureRoomEvent.EmojiSelected(EMOJI_CODEPOINT))
            val afterEmoji = awaitItem()
            assertThat(afterEmoji.avatar).isEqualTo(StoaAvatarSelection.Emoji(EMOJI_CODEPOINT, useThreeD = true))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `present - choosing a gallery photo sets a custom avatar`() = runTest {
        val picker = FakePickerProvider()
        val presenter = createPresenter(pickerProvider = picker)
        presenter.test {
            val initialState = awaitItem()
            picker.givenResult(AN_URI.toUri())
            initialState.eventSink(StoaConfigureRoomEvent.ChoosePhoto)
            val updated = awaitItem()
            assertThat(updated.avatar).isEqualTo(StoaAvatarSelection.Custom(AN_URI))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `present - a name makes the room valid`() = runTest {
        val presenter = createPresenter()
        presenter.test {
            val initialState = awaitItem()
            initialState.eventSink(StoaConfigureRoomEvent.NameChanged("ToE"))
            val named = awaitItem()
            assertThat(named.isValid).isTrue()
            named.eventSink(StoaConfigureRoomEvent.NameChanged(""))
            val cleared = awaitItem()
            assertThat(cleared.isValid).isFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `present - create sends the exact Stoa template parameters, not mocked away`() = runTest {
        var capturedParams: CreateRoomParameters? = null
        val matrixClient = FakeMatrixClient().apply {
            createRoomResult = { params ->
                capturedParams = params
                Result.success(A_ROOM_ID)
            }
            givenUploadMediaResult(Result.success(AN_AVATAR_MXC))
        }
        val presenter = createPresenter(matrixClient = matrixClient, emojiRepository = FakeStoaEmojiRepository())
        presenter.test {
            val initialState = awaitItem()
            initialState.eventSink(StoaConfigureRoomEvent.NameChanged("ToE"))
            val named = awaitItem()
            named.eventSink(StoaConfigureRoomEvent.DescriptionChanged("The framework"))
            val described = awaitItem()
            described.eventSink(StoaConfigureRoomEvent.EmojiSelected(EMOJI_CODEPOINT))
            val avatarChosen = awaitItem()
            avatarChosen.eventSink(StoaConfigureRoomEvent.CreateRoom)

            assertThat(awaitItem().createRoomAction.isLoading()).isTrue()
            assertThat(awaitItem().createRoomAction.isSuccess()).isTrue()

            assertThat(capturedParams).isEqualTo(StoaRoomTemplate.parameters("ToE", "The framework", AN_AVATAR_MXC))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `present - emoji avatar uploads raw bytes with no preprocess, preserving transparency`() = runTest {
        val mediaPreProcessor = FakeMediaPreProcessor()
        val matrixClient = FakeMatrixClient().apply {
            givenUploadMediaResult(Result.success(AN_AVATAR_MXC))
        }
        val repo = FakeStoaEmojiRepository()
        val presenter = createPresenter(
            matrixClient = matrixClient,
            mediaPreProcessor = mediaPreProcessor,
            emojiRepository = repo,
        )
        presenter.test {
            val initialState = awaitItem()
            initialState.eventSink(StoaConfigureRoomEvent.NameChanged("Room"))
            val named = awaitItem()
            named.eventSink(StoaConfigureRoomEvent.EmojiSelected(EMOJI_CODEPOINT))
            val avatarChosen = awaitItem()
            avatarChosen.eventSink(StoaConfigureRoomEvent.CreateRoom)
            assertThat(awaitItem().createRoomAction.isLoading()).isTrue()
            assertThat(awaitItem().createRoomAction.isSuccess()).isTrue()

            // Emoji path reads the flat PNG raw and never touches the gallery preprocessor.
            assertThat(repo.openedPath).isEqualTo(StoaEmojiCatalog.flatPath(EMOJI_CODEPOINT))
            assertThat(mediaPreProcessor.processCallCount).isEqualTo(0)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `present - gallery avatar goes through the JPEG preprocessor`() = runTest {
        val mediaPreProcessor = FakeMediaPreProcessor()
        val picker = FakePickerProvider()
        val matrixClient = FakeMatrixClient().apply {
            givenUploadMediaResult(Result.success(AN_AVATAR_MXC))
        }
        val presenter = createPresenter(
            matrixClient = matrixClient,
            pickerProvider = picker,
            mediaPreProcessor = mediaPreProcessor,
        )
        val file = File.createTempFile("stoa", "jpg")
        try {
            mediaPreProcessor.givenResult(Result.success(MediaUploadInfo.Image(file, mockk(), mockk())))
            presenter.test {
                val initialState = awaitItem()
                initialState.eventSink(StoaConfigureRoomEvent.NameChanged("Room"))
                val named = awaitItem()
                picker.givenResult(AN_URI.toUri())
                named.eventSink(StoaConfigureRoomEvent.ChoosePhoto)
                val avatarChosen = awaitItem()
                assertThat(avatarChosen.avatar).isInstanceOf(StoaAvatarSelection.Custom::class.java)
                avatarChosen.eventSink(StoaConfigureRoomEvent.CreateRoom)
                assertThat(awaitItem().createRoomAction.isLoading()).isTrue()
                assertThat(awaitItem().createRoomAction.isSuccess()).isTrue()

                assertThat(mediaPreProcessor.processCallCount).isEqualTo(1)
                cancelAndIgnoreRemainingEvents()
            }
        } finally {
            file.delete()
        }
    }

    @Test
    fun `present - create failure surfaces the error state`() = runTest {
        val matrixClient = FakeMatrixClient().apply {
            givenCreateRoomResult(Result.failure(AN_EXCEPTION))
        }
        val presenter = createPresenter(matrixClient = matrixClient)
        presenter.test {
            val initialState = awaitItem()
            initialState.eventSink(StoaConfigureRoomEvent.NameChanged("Room"))
            val named = awaitItem()
            named.eventSink(StoaConfigureRoomEvent.CreateRoom)
            assertThat(awaitItem().createRoomAction.isLoading()).isTrue()
            val result = awaitItem()
            assertThat(result.createRoomAction).isInstanceOf(AsyncAction.Failure::class.java)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `present - create is ignored while a create is already in flight`() = runTest {
        var createRoomCalls = 0
        val matrixClient = FakeMatrixClient().apply {
            createRoomResult = {
                createRoomCalls++
                Result.success(A_ROOM_ID)
            }
            givenUploadMediaResult(Result.success(AN_AVATAR_MXC))
        }
        val presenter = createPresenter(matrixClient = matrixClient, emojiRepository = FakeStoaEmojiRepository())
        presenter.test {
            val initialState = awaitItem()
            initialState.eventSink(StoaConfigureRoomEvent.NameChanged("Room"))
            val named = awaitItem()
            named.eventSink(StoaConfigureRoomEvent.EmojiSelected(EMOJI_CODEPOINT))
            val avatarChosen = awaitItem()

            // Dispatch CreateRoom twice before the first completes: the second must be a no-op.
            avatarChosen.eventSink(StoaConfigureRoomEvent.CreateRoom)
            assertThat(awaitItem().createRoomAction.isLoading()).isTrue()
            avatarChosen.eventSink(StoaConfigureRoomEvent.CreateRoom)

            // Wait for the single in-flight create to finish.
            assertThat(awaitItem().createRoomAction.isSuccess()).isTrue()

            assertThat(createRoomCalls).isEqualTo(1)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `present - a room created without an icon uploads the name's letter bubble as its avatar`() = runTest {
        val matrixClient = FakeMatrixClient().apply {
            givenUploadMediaResult(Result.success(AN_AVATAR_MXC))
        }
        val repo = FakeStoaEmojiRepository()
        val presenter = createPresenter(matrixClient = matrixClient, emojiRepository = repo)
        presenter.test {
            val initialState = awaitItem()
            initialState.eventSink(StoaConfigureRoomEvent.NameChanged("ToE"))
            val named = awaitItem()
            // No emoji or photo selected — the default letter bubble (first letter "T") applies.
            named.eventSink(StoaConfigureRoomEvent.CreateRoom)
            assertThat(awaitItem().createRoomAction.isLoading()).isTrue()
            assertThat(awaitItem().createRoomAction.isSuccess()).isTrue()

            assertThat(repo.openedPath).isEqualTo(StoaEmojiCatalog.letterBubblePath('T', useThreeD = false))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `present - the default letter bubble follows the room name's first letter, even when edited`() = runTest {
        val matrixClient = FakeMatrixClient().apply {
            givenUploadMediaResult(Result.success(AN_AVATAR_MXC))
        }
        val repo = FakeStoaEmojiRepository()
        val presenter = createPresenter(matrixClient = matrixClient, emojiRepository = repo)
        presenter.test {
            val initialState = awaitItem()
            initialState.eventSink(StoaConfigureRoomEvent.NameChanged("council"))
            val named = awaitItem()
            // The first letter is uppercased: "council" -> "C".
            named.eventSink(StoaConfigureRoomEvent.CreateRoom)
            assertThat(awaitItem().createRoomAction.isLoading()).isTrue()
            assertThat(awaitItem().createRoomAction.isSuccess()).isTrue()
            assertThat(repo.openedPath).isEqualTo(StoaEmojiCatalog.letterBubblePath('C', useThreeD = false))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `present - a name with a non-letter first char falls back to the empty letter bubble`() = runTest {
        val matrixClient = FakeMatrixClient().apply {
            givenUploadMediaResult(Result.success(AN_AVATAR_MXC))
        }
        val repo = FakeStoaEmojiRepository()
        val presenter = createPresenter(matrixClient = matrixClient, emojiRepository = repo)
        presenter.test {
            val initialState = awaitItem()
            initialState.eventSink(StoaConfigureRoomEvent.NameChanged("7 wonders"))
            val named = awaitItem()
            named.eventSink(StoaConfigureRoomEvent.CreateRoom)
            assertThat(awaitItem().createRoomAction.isLoading()).isTrue()
            assertThat(awaitItem().createRoomAction.isSuccess()).isTrue()
            assertThat(repo.openedPath).isEqualTo(StoaEmojiCatalog.letterBubblePath(null, useThreeD = false))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `present - selecting the letter bubble clears an emoji back to the default avatar`() = runTest {
        val presenter = createPresenter()
        presenter.test {
            val initialState = awaitItem()
            initialState.eventSink(StoaConfigureRoomEvent.EmojiSelected(EMOJI_CODEPOINT))
            val emojiChosen = awaitItem()
            assertThat(emojiChosen.avatar).isEqualTo(StoaAvatarSelection.Emoji(EMOJI_CODEPOINT, useThreeD = false))

            emojiChosen.eventSink(StoaConfigureRoomEvent.LetterBubbleSelected)
            val bubbleChosen = awaitItem()
            assertThat(bubbleChosen.avatar).isEqualTo(StoaAvatarSelection.None)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `present - create remembers the emoji origin so a later edit reopens on the same style and category`() = runTest {
        val accountData = InMemoryAccountData()
        val matrixClient = FakeMatrixClient().apply {
            createRoomResult = { Result.success(A_ROOM_ID) }
            getAccountDataLambda = { accountData.get(it) }
            setAccountDataLambda = { type, content -> accountData.set(type, content); Result.success(Unit) }
            givenUploadMediaResult(Result.success(AN_AVATAR_MXC))
        }
        val presenter = createPresenter(matrixClient = matrixClient, emojiRepository = FakeStoaEmojiRepository())
        presenter.test {
            val initialState = awaitItem()
            initialState.eventSink(StoaConfigureRoomEvent.NameChanged("Room"))
            val named = awaitItem()
            named.eventSink(StoaConfigureRoomEvent.ToggleThreeD)
            val toggled = awaitItem()
            toggled.eventSink(StoaConfigureRoomEvent.EmojiSelected(EMOJI_CODEPOINT))
            val avatarChosen = awaitItem()
            avatarChosen.eventSink(StoaConfigureRoomEvent.CreateRoom)
            assertThat(awaitItem().createRoomAction.isLoading()).isTrue()
            assertThat(awaitItem().createRoomAction.isSuccess()).isTrue()

            assertThat(readStoaAvatarOrigin(matrixClient, A_ROOM_ID)).isEqualTo(StoaAvatarOrigin(EMOJI_CODEPOINT, useThreeD = true))
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun createPresenter(
        matrixClient: MatrixClient = FakeMatrixClient(),
        pickerProvider: PickerProvider = FakePickerProvider(),
        mediaPreProcessor: MediaPreProcessor = FakeMediaPreProcessor(),
        emojiRepository: StoaEmojiRepository = FakeStoaEmojiRepository(),
    ): StoaConfigureRoomPresenter = StoaConfigureRoomPresenter(
        matrixClient = matrixClient,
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

    private class InMemoryAccountData {
        private val data = mutableMapOf<String, String>()
        fun get(type: String): Result<String?> = Result.success(data[type])
        fun set(type: String, content: String) {
            data[type] = content
        }
    }

    private companion object {
        const val EMOJI_CODEPOINT = "1f600"
        const val AN_URI = "content://uri_from_gallery"
        const val AN_AVATAR_MXC = "mxc://home.arpa/avatar"
        val A_ROOM_ID = RoomId("!stoa:home.arpa")
    }
}
