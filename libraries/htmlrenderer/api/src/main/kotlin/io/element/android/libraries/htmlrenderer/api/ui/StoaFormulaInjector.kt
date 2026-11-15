/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.htmlrenderer.api.ui

import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import io.element.android.libraries.htmlrenderer.api.StoaFormulaSpan

/** The LaTeX source of one formula, paired with the placeholder id that renders it. */
internal data class StoaFormulaPlacement(
    val id: String,
    val latex: String,
)

/**
 * Replaces each formula span in [text] with an inline-content placeholder, returning the rewritten
 * string and the ordered placements so the renderer can resolve each placeholder id to a bitmap.
 *
 * Styles, string annotations (links, inline code) and any existing inline content (mentions) are
 * preserved by copying through [AnnotatedString.subSequence], which keeps the annotations and
 * placeholder ids of every range it carries.
 */
internal fun injectFormulas(
    text: AnnotatedString,
    spans: List<StoaFormulaSpan>,
): Pair<AnnotatedString, List<StoaFormulaPlacement>> {
    if (spans.isEmpty()) return text to emptyList()
    val placements = spans.mapIndexed { index, span ->
        StoaFormulaPlacement(id = "$FORMULA_ID_PREFIX$index", latex = span.latex)
    }
    val injected = buildAnnotatedString {
        var cursor = 0
        spans.forEachIndexed { index, span ->
            append(text.subSequence(cursor, span.start))
            appendInlineContent(placements[index].id, span.latex)
            cursor = span.end
        }
        append(text.subSequence(cursor, text.length))
    }.let { built ->
        // A string that is nothing but inline-content placeholders has no text run for Compose to lay
        // out, and the inline content then never draws (Compose falls back to the alternate text).
        // A zero-width space gives the paragraph a text run without changing what is visible.
        if (built.text.all { it == PLACEHOLDER_CHAR }) {
            buildAnnotatedString {
                append(ZERO_WIDTH_SPACE)
                append(built)
            }
        } else {
            built
        }
    }
    return injected to placements
}

private const val FORMULA_ID_PREFIX = "formula_"
private const val PLACEHOLDER_CHAR = '\uFFFC'
private const val ZERO_WIDTH_SPACE = "\u200B"
