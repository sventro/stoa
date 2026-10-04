/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

@file:OptIn(ExperimentalTestApi::class)

package io.element.android.libraries.designsystem.components

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.AndroidComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runAndroidComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import io.element.android.tests.testutils.robolectric.RobolectricTest
import io.element.android.tests.testutils.setSafeContent
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * The composer-height seed (retention v2, issue 1): a room screen rebuilt over a warm Rust tier
 * seeds [ExpandableBottomSheetLayout] with the outgoing room's settled composer height
 * ([initialBottomContentHeightPx]). The seeded sheet must settle at that height on its first
 * measure — clamped to the content's real geometry — so the timeline container does not pop as
 * the composer measures its raw minimum. Without the seed, the first settle is the raw minimum
 * and the composer window pops down a frame later.
 *
 * The settled height is observed through [ExpandableBottomSheetLayout]'s
 * onBottomContentHeightSettled callback — the same channel the room switcher's pool uses to
 * record the geometry for the next rebuild.
 */
class ExpandableBottomSheetLayoutSeedTest : RobolectricTest() {
    @Config(qualifiers = "w1000dp-h800dp")
    @Test
    fun `a seeded sheet settles at the seeded height, not the raw minimum`() {
        runAndroidComposeUiTest {
            val settled = mutableListOf<Int>()

            // The seed (180dp — the outgoing room's settled composer) is LARGER than the incoming
            // content's intrinsic minimum (120dp): the seeded sheet must hold the 180dp geometry
            // on its first settle instead of snapping down to the raw 120dp minimum. This is the
            // discriminating case: an unseeded sheet settles at 120dp (see the test below).
            val seedPx = with(density) { 180.dp.roundToPx() }
            setContentWithSheet(
                bottomContentHeight = 120.dp,
                initialBottomContentHeightPx = seedPx,
                onBottomContentHeightSettled = { settled.add(it) },
            )

            // The first settled height is the seed (clamped into [minIntrinsic, max] — 180dp is
            // inside), and the pool-visible callback reports it for the next rebuild.
            assertThat(settled.first()).isEqualTo(seedPx)
        }
    }

    @Config(qualifiers = "w1000dp-h800dp")
    @Test
    fun `an unseeded sheet settles at its raw minimum as before`() {
        runAndroidComposeUiTest {
            val settled = mutableListOf<Int>()

            setContentWithSheet(
                bottomContentHeight = 120.dp,
                initialBottomContentHeightPx = null,
                onBottomContentHeightSettled = { settled.add(it) },
            )

            // Upstream behaviour unchanged: the sheet settles at its true minimum.
            assertThat(settled.first()).isEqualTo(with(density) { 120.dp.roundToPx() })
        }
    }
}

private fun AndroidComposeUiTest<ComponentActivity>.setContentWithSheet(
    bottomContentHeight: Dp,
    initialBottomContentHeightPx: Int?,
    onBottomContentHeightSettled: ((Int) -> Unit)?,
) {
    setSafeContent {
        CompositionLocalProvider(LocalInspectionMode provides true) {
            ExpandableBottomSheetLayout(
                sheetDragHandle = {},
                bottomSheetContent = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(bottomContentHeight),
                    ) {
                        Text("Composer")
                    }
                },
                state = rememberExpandableBottomSheetLayoutState(),
                maxBottomSheetContentHeight = 400.dp,
                isSwipeGestureEnabled = false,
                initialBottomContentHeightPx = initialBottomContentHeightPx,
                onBottomContentHeightSettled = onBottomContentHeightSettled,
                content = {
                    Box(Modifier.size(100.dp)) { Text("Timeline") }
                },
            )
        }
    }
}