/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

@file:OptIn(ExperimentalTestApi::class)

package io.element.android.appnav.roomswitcher

import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.ui.test.AndroidComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runAndroidComposeUiTest
import io.element.android.libraries.ui.strings.CommonStrings
import io.element.android.tests.testutils.EnsureNeverCalled
import io.element.android.tests.testutils.robolectric.RobolectricTest
import io.element.android.tests.testutils.setSafeContent
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * Regression for the mute-icon bug: the menu's Pin row derives its icon from live state, but the
 * Mute row hardcoded the off-bell glyph while only the label read state. The mute icon must reflect
 * [RoomSwitcherContextMenuState.isMuted] exactly as the pin icon reflects [RoomSwitcherContextMenuState.isPinned].
 *
 * The muted bell carries the a11y content description [CommonStrings.a11y_notifications_muted] (the
 * same "Muted" label the rail tile indicator and room list already use for the off-bell), so the
 * icon state is observable to both TalkBack and this test. An unmuted room must NOT expose that
 * description.
 */
class RoomSwitcherContextMenuTest : RobolectricTest() {

    @Test
    @Config(qualifiers = "h1024dp")
    fun `a muted room shows the muted bell icon and an Unmute label`() = runAndroidComposeUiTest {
        setMenu(
            state = RoomSwitcherContextMenuState(
                room = aRailRoom(roomId = "!quiet:home.arpa", name = "Quiet", muted = true),
                canEdit = true,
                canDelete = true,
            ),
        )

        onNodeWithContentDescription(getString(CommonStrings.a11y_notifications_muted)).assertExists()
        onNodeWithText(getString(CommonStrings.common_unmute)).assertExists()
    }

    @Test
    @Config(qualifiers = "h1024dp")
    fun `an unmuted room shows no muted bell icon and a Mute label`() = runAndroidComposeUiTest {
        setMenu(
            state = RoomSwitcherContextMenuState(
                room = aRailRoom(roomId = "!garden:home.arpa", name = "Garden", muted = false),
                canEdit = true,
                canDelete = true,
            ),
        )

        onNodeWithContentDescription(getString(CommonStrings.a11y_notifications_muted)).assertDoesNotExist()
        onNodeWithText(getString(CommonStrings.common_mute)).assertExists()
    }

    private fun AndroidComposeUiTest<ComponentActivity>.getString(@StringRes resId: Int): String {
        return activity!!.getString(resId)
    }
}

private fun AndroidComposeUiTest<ComponentActivity>.setMenu(
    state: RoomSwitcherContextMenuState,
) {
    setSafeContent {
        RoomSwitcherContextMenu(
            state = state,
            onDismiss = EnsureNeverCalled(),
            onPinClick = EnsureNeverCalled(),
            onEditClick = EnsureNeverCalled(),
            onMuteClick = EnsureNeverCalled(),
            onDeleteClick = EnsureNeverCalled(),
        )
    }
}
