/*
 * Copyright (c) 2025 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

@file:OptIn(ExperimentalTestApi::class)

package io.element.android.features.messages.impl.topbars

import androidx.activity.ComponentActivity
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.AndroidComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runAndroidComposeUiTest
import androidx.compose.ui.unit.sp
import io.element.android.features.messages.impl.SharedHistoryIcon
import io.element.android.features.messages.impl.typing.TypingNotificationState
import io.element.android.features.messages.impl.typing.aTypingNotificationState
import io.element.android.features.messages.impl.typing.aTypingRoomMember
import io.element.android.libraries.designsystem.components.avatar.AvatarSize
import io.element.android.libraries.designsystem.components.avatar.anAvatarData
import io.element.android.libraries.designsystem.preview.ROOM_NAME
import io.element.android.libraries.testtags.TestTags
import io.element.android.libraries.ui.strings.CommonStrings
import io.element.android.tests.testutils.EnsureNeverCalled
import io.element.android.tests.testutils.ensureCalledOnce
import io.element.android.tests.testutils.robolectric.RobolectricTest
import io.element.android.tests.testutils.setSafeContent
import kotlinx.collections.immutable.persistentListOf
import org.junit.Test

class MessagesViewTopBarTest : RobolectricTest() {
    @Test
    fun `encryption badge reflects the room's encryption state`() = runAndroidComposeUiTest {
        val isRoomEncrypted = mutableStateOf<Boolean?>(false)
        setTopBar(isRoomEncrypted = isRoomEncrypted)
        val notEncrypted = activity!!.getString(CommonStrings.common_not_encrypted)
        // Robolectric runs in the default (English) locale, so the encrypted badge's description is
        // the literal resource value ("Encrypted"). Hardcoded to dodge a v2 test-API compiler quirk
        // on a second `activity!!.getString(...)` call in the same block.
        val encrypted = "Encrypted"
        onNodeWithContentDescription(notEncrypted).assertExists()
        isRoomEncrypted.value = true
        onNodeWithContentDescription(encrypted).assertExists()
        isRoomEncrypted.value = null
        onNodeWithContentDescription(notEncrypted).assertDoesNotExist()
        onNodeWithContentDescription(encrypted).assertDoesNotExist()
    }

    @Test
    fun `clicking on the title row opens room details`() = runAndroidComposeUiTest {
        ensureCalledOnce { callback ->
            setTopBar(onRoomDetailsClick = callback)
            onNodeWithText(ROOM_NAME, useUnmergedTree = true).performClick()
        }
    }

    @Test
    fun `typing dots are only composed while someone is typing`() = runAndroidComposeUiTest {
        val typingNotificationState = mutableStateOf(
            aTypingNotificationState(
                typingMembers = listOf(aTypingRoomMember(disambiguatedDisplayName = "Bea")),
            ),
        )
        setTopBar(typingNotificationState = typingNotificationState)
        onNodeWithTag(TestTags.typingDots.value, useUnmergedTree = true).assertExists()
        typingNotificationState.value = aTypingNotificationState()
        onNodeWithTag(TestTags.typingDots.value, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `typing subtitle slot keeps a fixed height whether empty or populated`() = runAndroidComposeUiTest {
        val typingNotificationState = mutableStateOf(
            aTypingNotificationState(
                typingMembers = listOf(aTypingRoomMember(disambiguatedDisplayName = "Bea")),
            ),
        )
        setTopBar(typingNotificationState = typingNotificationState)
        val expectedSlotHeight = with(density) { 17.sp.toDp() }
        onNodeWithTag(TestTags.typingSubtitle.value, useUnmergedTree = true).assertHeightIsEqualTo(expectedSlotHeight)
        typingNotificationState.value = aTypingNotificationState()
        onNodeWithTag(TestTags.typingSubtitle.value, useUnmergedTree = true).assertHeightIsEqualTo(expectedSlotHeight)
    }

    private fun AndroidComposeUiTest<ComponentActivity>.setTopBar(
        roomName: String = ROOM_NAME,
        isRoomEncrypted: State<Boolean?> = mutableStateOf(null),
        typingNotificationState: State<TypingNotificationState> = mutableStateOf(aTypingNotificationState()),
        onRoomDetailsClick: () -> Unit = EnsureNeverCalled(),
    ) {
        setSafeContent {
            MessagesViewTopBar(
                roomName = roomName,
                roomAvatar = anAvatarData(name = roomName, size = AvatarSize.TimelineRoom),
                isTombstoned = false,
                heroes = persistentListOf(),
                dmUserIdentityState = null,
                sharedHistoryIcon = SharedHistoryIcon.NONE,
                isRoomEncrypted = isRoomEncrypted.value,
                typingNotificationState = typingNotificationState.value,
                dmUserStatus = null,
                onRoomDetailsClick = onRoomDetailsClick,
                onBackClick = {},
                menuActions = {},
            )
        }
    }
}
