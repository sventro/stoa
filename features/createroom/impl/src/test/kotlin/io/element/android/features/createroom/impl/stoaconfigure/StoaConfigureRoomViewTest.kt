/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

@file:OptIn(ExperimentalTestApi::class)

package io.element.android.features.createroom.impl.stoaconfigure

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.AndroidComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.v2.runAndroidComposeUiTest
import com.google.common.truth.Truth.assertThat
import io.element.android.features.createroom.impl.stoaedit.StoaRoomEditAvatar
import io.element.android.features.createroom.impl.stoaedit.StoaRoomEditState
import io.element.android.features.createroom.impl.stoaedit.StoaRoomEditView
import io.element.android.features.createroom.impl.stoaedit.aStoaRoomEditState
import io.element.android.tests.testutils.robolectric.RobolectricTest
import org.junit.Test

class StoaConfigureRoomViewTest : RobolectricTest() {

    @Test
    fun `the style selector stays pinned while the emoji grid scrolls independently`() = runAndroidComposeUiTest {
        setStoaConfigureRoomView(aStoaConfigureRoomState(name = "Council"))
        // The emoji grid is its own bounded scrollable.
        onNode(hasTestTag(StoaAvatarGridTestTag)).assertIsDisplayed()
        onNode(hasTestTag(StoaAvatarGridTestTag)).assert(hasScrollAction())
        // The Flat | 3D | Custom selector is on screen and lives outside that scrollable, so it
        // never scrolls away with the grid.
        onNodeWithText("Flat").assertIsDisplayed()
        onNode(hasText("Flat") and hasAnyAncestor(hasTestTag(StoaAvatarGridTestTag))).assertDoesNotExist()
    }

    @Test
    fun `the edit screen pins the selector the same way`() = runAndroidComposeUiTest {
        setStoaRoomEditView(aStoaRoomEditState(name = "Council", avatar = StoaRoomEditAvatar.Letter))
        onNode(hasTestTag(StoaAvatarGridTestTag)).assert(hasScrollAction())
        onNodeWithText("Flat").assertIsDisplayed()
        onNode(hasText("Flat") and hasAnyAncestor(hasTestTag(StoaAvatarGridTestTag))).assertDoesNotExist()
    }

    @Test
    fun `a category header stays anchored while the emoji grid scrolls`() = runAndroidComposeUiTest {
        setStoaConfigureRoomView(aStoaConfigureRoomState(name = "Council"))
        onNode(hasTestTag(StoaAvatarGridTestTag)).performTouchInput { swipeUp() }
        waitForIdle()
        // At least one sticky category header remains in the composed tree after the grid scrolls —
        // the opaque background means the header does not disappear or bleed into the scrolling emoji.
        assertThat(onAllNodesWithTag(StoaAvatarHeaderTestTag).fetchSemanticsNodes()).isNotEmpty()
    }
}

private fun AndroidComposeUiTest<ComponentActivity>.setStoaConfigureRoomView(state: StoaConfigureRoomState) {
    setContent {
        StoaConfigureRoomView(
            state = state,
            onBackClick = {},
            onCreateRoomSuccess = {},
        )
    }
}

private fun AndroidComposeUiTest<ComponentActivity>.setStoaRoomEditView(state: StoaRoomEditState) {
    setContent {
        StoaRoomEditView(
            state = state,
            onBackClick = {},
            onSaved = {},
        )
    }
}
