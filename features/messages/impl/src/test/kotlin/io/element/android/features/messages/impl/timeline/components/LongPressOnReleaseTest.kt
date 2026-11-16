/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.timeline.components

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.v2.runAndroidComposeUiTest
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import io.element.android.tests.testutils.robolectric.RobolectricTest
import org.junit.Test

/**
 * The gesture that decides what a press on a message means: menu, scroll, or text selection.
 *
 * `longPressOnRelease` waits out the long-press timeout, tracks the pointer against half the
 * platform touch slop, and only fires when the press was a stationary hold that ended by lifting.
 * Every message interaction rides on it, and nothing else in the range was hand-tuned this finely,
 * so the behaviours below are pinned rather than trusted.
 */
@OptIn(ExperimentalTestApi::class)
class LongPressOnReleaseTest : RobolectricTest() {
    private val tag = "press-target"

    @Test
    fun `a stationary hold fires when released`() = runAndroidComposeUiTest<ComponentActivity> {
        var longPresses = 0
        setContent {
            Box(
                modifier = Modifier
                    .size(200.dp)
                    .testTag(tag)
                    .longPressOnRelease(onLongPress = { longPresses += 1 })
            )
        }

        onNodeWithTag(tag).performTouchInput { longClick() }

        assertThat(longPresses).isEqualTo(1)
    }

    @Test
    fun `a quick tap does not fire`() = runAndroidComposeUiTest<ComponentActivity> {
        var longPresses = 0
        setContent {
            Box(
                modifier = Modifier
                    .size(200.dp)
                    .testTag(tag)
                    .longPressOnRelease(onLongPress = { longPresses += 1 })
            )
        }

        onNodeWithTag(tag).performTouchInput { click() }

        assertThat(longPresses).isEqualTo(0)
    }

    @Test
    fun `a press that turns into a scroll does not fire`() = runAndroidComposeUiTest<ComponentActivity> {
        // The regression this guards: scrolling the timeline selected a message on the way past,
        // because a moving press was still treated as a hold.
        var longPresses = 0
        setContent {
            Box(
                modifier = Modifier
                    .size(200.dp)
                    .testTag(tag)
                    .longPressOnRelease(onLongPress = { longPresses += 1 })
            )
        }

        onNodeWithTag(tag).performTouchInput { swipeLeft() }
        waitForIdle()

        assertThat(longPresses).isEqualTo(0)
    }
}
