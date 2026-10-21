/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

@file:OptIn(ExperimentalTestApi::class)

package io.element.android.features.preferences.impl.appearance

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.AndroidComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.assertTouchWidthIsEqualTo
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runAndroidComposeUiTest
import androidx.compose.ui.unit.dp
import io.element.android.libraries.testtags.TestTags
import io.element.android.tests.testutils.robolectric.RobolectricTest
import io.element.android.tests.testutils.setSafeContent
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * F5: the accent and message chips enforce a 48dp touch target and announce selection through
 * `Role.RadioButton` semantics, so TalkBack reads the selected state and the hit area is usable.
 */
class AppearanceSettingsViewTest : RobolectricTest() {

    @Test
    @Config(qualifiers = "h1024dp")
    fun `accent chips have a 48dp touch target and announce selection`() = runAndroidComposeUiTest {
        setAppearanceView(aCatppuccinAppearanceState())
        onNodeWithTag(TestTags.appearanceAccentChip("mauve").value)
            .assertTouchWidthIsEqualTo(48.dp)
            .assertTouchHeightIsEqualTo(48.dp)
            .assertIsSelected()
        onNodeWithTag(TestTags.appearanceAccentChip("red").value)
            .assertIsNotSelected()
    }

    @Test
    @Config(qualifiers = "h1024dp")
    fun `message chips meet the 48dp touch target and announce selection`() = runAndroidComposeUiTest {
        setAppearanceView(aCatppuccinAppearanceState())
        onNodeWithTag(TestTags.appearanceMessageChip("default").value)
            .assertTouchHeightIsEqualTo(48.dp)
            .assertIsSelected()
    }
}

private fun AndroidComposeUiTest<ComponentActivity>.setAppearanceView(state: AppearanceSettingsState) {
    setSafeContent {
        AppearanceSettingsView(state = state, onBackClick = {})
    }
}
