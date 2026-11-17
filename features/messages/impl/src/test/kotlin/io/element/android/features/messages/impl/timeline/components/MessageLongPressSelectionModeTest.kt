/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.timeline.components

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runAndroidComposeUiTest
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import io.element.android.features.messages.impl.timeline.aTimelineRoomInfo
import io.element.android.features.messages.impl.timeline.model.TimelineItemGroupPosition
import io.element.android.features.messages.impl.timeline.model.bubble.BubbleState
import io.element.android.libraries.matrix.api.core.EventId
import io.element.android.libraries.testtags.TestTags
import io.element.android.libraries.testtags.testTag
import io.element.android.tests.testutils.robolectric.RobolectricTest
import org.junit.Test

/**
 * What a long press means depends on whether a selection is already running.
 *
 * From idle it means "pick this message". Once something is selected it must NOT mean that any
 * more: the release would toggle the message back out, which uninstalls the SelectionContainer
 * that had just highlighted the word under the finger, so a single-word selection vanished before
 * the copy toolbar could appear. Pinned here because the two meanings share one gesture.
 */
@OptIn(ExperimentalTestApi::class)
class MessageLongPressSelectionModeTest : RobolectricTest() {
    @Composable
    private fun TestBubble(onLongClick: () -> Unit) {
        MessageEventBubble(
            state = BubbleState(
                groupPosition = TimelineItemGroupPosition.Middle,
                isMine = false,
                timelineRoomInfo = aTimelineRoomInfo(),
            ),
            interactionSource = remember { MutableInteractionSource() },
            onClick = {},
            onLongClick = onLongClick,
            modifier = Modifier.size(220.dp),
        ) {
            BasicText("a single word")
        }
    }

    @Test
    fun `a hold on an unselected message opens the menu`() = runAndroidComposeUiTest<ComponentActivity> {
        var menuCalls = 0
        setContent { TestBubble(onLongClick = { menuCalls += 1 }) }

        onNodeWithTag(TestTags.messageBubble.value).performTouchInput { longClick() }

        assertThat(menuCalls).isEqualTo(1)
    }

    @Test
    fun `a hold on a message that is already selected does not toggle it`() = runAndroidComposeUiTest<ComponentActivity> {
        // The regression: holding over one word to select it deselected the message instead.
        var menuCalls = 0
        val selection = TimelineSelectionState(selectedEventIds = setOf(EventId("\$event")))
        setContent {
            CompositionLocalProvider(LocalTimelineSelection provides selection) {
                TestBubble(onLongClick = { menuCalls += 1 })
            }
        }

        onNodeWithTag(TestTags.messageBubble.value).performTouchInput { longClick() }

        assertThat(menuCalls).isEqualTo(0)
    }
}
