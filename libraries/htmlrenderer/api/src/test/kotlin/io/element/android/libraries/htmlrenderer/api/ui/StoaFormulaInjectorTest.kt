/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.htmlrenderer.api.ui

import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.google.common.truth.Truth.assertThat
import io.element.android.libraries.htmlrenderer.api.detectFormulas
import org.junit.Test

class StoaFormulaInjectorTest {

    @Test
    fun `a formula becomes a placeholder and the placement carries the source`() {
        val text = buildAnnotatedString { append("hello \$\$x^2\$\$ world") }
        val (injected, placements) = injectFormulas(text, detectFormulas(text.text))

        assertThat(placements).hasSize(1)
        assertThat(placements.single().id).isEqualTo("formula_0")
        assertThat(placements.single().latex).isEqualTo("x^2")
        // The formula's alternate text (its LaTeX source) replaces the `$$…$$` delimiters.
        assertThat(injected.text).isEqualTo("hello x^2 world")
        assertThat(injected.inlineContentIds()).containsExactly("formula_0")
    }

    @Test
    fun `two formulas produce two placeholders in order`() {
        val text = buildAnnotatedString { append("a \$\$x\$\$ b \$\$y\$\$ c") }
        val (injected, placements) = injectFormulas(text, detectFormulas(text.text))

        assertThat(placements.map { it.id }).containsExactly("formula_0", "formula_1").inOrder()
        assertThat(injected.text).isEqualTo("a x b y c")
    }

    @Test
    fun `a span style after a formula is shifted by the placeholder collapse`() {
        val text = buildAnnotatedString {
            append("\$\$x\$\$ tail")
            addStyle(SpanStyle(fontWeight = FontWeight.Bold), 6, 10)
        }
        val span = detectFormulas(text.text).single()
        assertThat(span.start to span.end).isEqualTo(0 to 5)

        val (injected, _) = injectFormulas(text, listOf(span))
        val bold = injected.spanStyles.single { it.item.fontWeight == FontWeight.Bold }
        assertThat(bold.start).isEqualTo(2)
        assertThat(bold.end).isEqualTo(6)
    }

    @Test
    fun `existing inline content placeholders are preserved`() {
        val text = buildAnnotatedString {
            append("hi ")
            appendInlineContent("mention_0", "@alice")
            append(" \$\$x\$\$")
        }
        val (injected, _) = injectFormulas(text, detectFormulas(text.text))

        assertThat(injected.text).isEqualTo("hi @alice x")
        assertThat(injected.inlineContentIds()).containsExactly("mention_0", "formula_0")
    }
}

private const val INLINE_CONTENT_TAG = "androidx.compose.foundation.text.inlineContent"

private fun AnnotatedString.inlineContentIds(): List<String> =
    getStringAnnotations(INLINE_CONTENT_TAG, 0, length).map { it.item }
