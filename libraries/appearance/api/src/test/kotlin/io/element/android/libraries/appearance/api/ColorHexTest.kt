/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.appearance.api

import androidx.compose.ui.graphics.Color
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ColorHexTest {

    @Test
    fun `rgb shorthand`() {
        assertThat(parseColor("#f00")).isEqualTo(Color(255, 0, 0))
        assertThat(parseColor("#0af")).isEqualTo(Color(0, 170, 255))
    }

    @Test
    fun `rrggbb`() {
        assertThat(parseColor("#ff0000")).isEqualTo(Color(255, 0, 0))
        assertThat(parseColor("#0d1117")).isEqualTo(Color(13, 17, 23))
    }

    @Test
    fun `rrggbbaa`() {
        assertThat(parseColor("#ff000080")).isEqualTo(Color(255, 0, 0, 128))
        assertThat(parseColor("#1c00b85c")).isEqualTo(Color(28, 0, 184, 92))
    }

    @Test
    fun `rgba`() {
        assertThat(parseColor("rgba(255, 0, 0, 0.5)")).isEqualTo(Color(255, 0, 0, 128))
        assertThat(parseColor("rgba(97, 175, 239, 0.2)")).isEqualTo(Color(97, 175, 239, 51))
        assertThat(parseColor("rgba(62, 68, 81, 0.6)")).isEqualTo(Color(62, 68, 81, 153))
    }

    @Test
    fun `normalise is canonical lowercase`() {
        assertThat(formatColor(parseColor("#f00"))).isEqualTo("#ff0000")
        assertThat(formatColor(parseColor("#ff000080"))).isEqualTo("#ff000080")
        assertThat(formatColor(parseColor("rgba(97,175,239,0.2)"))).isEqualTo("#61afef33")
        assertThat(formatColor(parseColor("#1c00b85c"))).isEqualTo("#1c00b85c")
    }

    @Test
    fun `alpha round trip`() {
        for (h in listOf("#1c00b85c", "#ff002412", "#00000000", "#6904b96a", "#3b07b661")) {
            assertThat(formatColor(parseColor(h))).isEqualTo(h)
        }
    }

    @Test
    fun `invalid input rejected`() {
        for (bad in listOf("#12", "#12345", "red", "rgb(1,2,3)", "", "#gggggg")) {
            assertThat(runCatching { parseColor(bad) }.isFailure).isTrue()
        }
    }

    @Test
    fun `known contrast ratio`() {
        assertThat(contrastRatio(parseColor("#ffffff"), parseColor("#000000"))).isWithin(0.1f).of(21.0f)
        assertThat(contrastRatio(parseColor("#2f81f7"), parseColor("#2f81f7"))).isWithin(0.001f).of(1.0f)
    }
}
