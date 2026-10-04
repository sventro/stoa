/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

@file:OptIn(ExperimentalTestApi::class)

package io.element.android.features.messages.impl

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.AndroidComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEqualTo
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runAndroidComposeUiTest
import androidx.compose.ui.unit.dp
import io.element.android.libraries.testtags.TestTags
import io.element.android.libraries.ui.common.layout.LocalRoomSwitcherSlot
import io.element.android.libraries.ui.common.layout.RoomSwitcherSlot
import io.element.android.tests.testutils.robolectric.RobolectricTest
import io.element.android.tests.testutils.setSafeContent
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * The room-switcher slot is consumed by [MessagesView]: the timeline insets by
 * [RoomSwitcherSlot.timelineStartInset] and the overlay content is rendered inside the timeline
 * container. These tests exercise the real consumption — a slot whose content is never invoked,
 * or whose inset is never applied, would leave the rail overlapping the message text.
 */
class MessagesViewRoomSwitcherSlotTest : RobolectricTest() {
    @Config(qualifiers = "w1000dp-h800dp")
    @Test
    fun `the timeline is inset and the slot content is rendered when a slot is provided`() {
        val inset = 72.dp
        runAndroidComposeUiTest {
            setMessagesViewWithSlot(
                slot = RoomSwitcherSlot(
                    timelineStartInset = inset,
                    content = {
                        Box(
                            modifier = Modifier
                                .width(64.dp)
                                .fillMaxHeight()
                                .background(Color.Red)
                                .testTag(RAIL_PROBE_TAG),
                        )
                    },
                ),
            )

            onNodeWithTag(RAIL_PROBE_TAG, useUnmergedTree = true).assertExists()
            onNodeWithTag(TestTags.timeline.value, useUnmergedTree = true)
                .getBoundsInRoot()
                .left
                .assertIsEqualTo(inset, "timeline start inset")
        }
    }

    @Config(qualifiers = "w1000dp-h800dp")
    @Test
    fun `the timeline is not inset and no overlay is rendered without a slot`() {
        runAndroidComposeUiTest {
            setMessagesViewWithSlot(slot = null)

            onNodeWithTag(RAIL_PROBE_TAG, useUnmergedTree = true).assertDoesNotExist()
            onNodeWithTag(TestTags.timeline.value, useUnmergedTree = true)
                .getBoundsInRoot()
                .left
                .assertIsEqualTo(0.dp, "timeline start inset")
        }
    }
}

private const val RAIL_PROBE_TAG = "room_switcher_rail_probe"

private fun AndroidComposeUiTest<ComponentActivity>.setMessagesViewWithSlot(
    slot: RoomSwitcherSlot?,
) {
    setSafeContent {
        // Cannot use the RichTextEditor, so simulate a LocalInspectionMode
        CompositionLocalProvider(
            LocalInspectionMode provides true,
            LocalRoomSwitcherSlot provides slot,
        ) {
            MessagesView(
                state = aMessagesState(),
                onBackClick = {},
                onRoomDetailsClick = {},
                onEventContentClick = { _, _ -> false },
                onGalleryEventItemClick = { _, _, _ -> false },
                onUserDataClick = {},
                onLinkClick = { _, _ -> },
                onSendLocationClick = {},
                onCreatePollClick = {},
                onJoinCallClick = {},
                onViewAllPinnedMessagesClick = {},
                knockRequestsBannerView = {},
                customReactionBottomSheet = {},
                onThreadsListClick = {},
            )
        }
    }
}
