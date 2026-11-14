/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.htmlrenderer.api.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hrm.latex.renderer.measure.LatexMeasurerState
import com.hrm.latex.renderer.measure.rememberLatexMeasurer
import com.hrm.latex.renderer.model.LatexConfig
import com.hrm.latex.renderer.model.LatexTheme
import io.element.android.compound.theme.ElementTheme
import io.element.android.libraries.htmlrenderer.api.HtmlMessageParser.Companion.INLINE_CODE_ANNOTATION_TAG
import io.element.android.libraries.htmlrenderer.api.detectFormulas
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.toImmutableMap

/** The rewritten text plus the resolved inline content for every formula that rendered. */
internal data class FormulaContent(
    val text: AnnotatedString,
    val inlineContent: ImmutableMap<String, InlineTextContent>,
)

/**
 * Detects the `$$…$$` formulas in [text], renders each to a vector [InlineTextContent] via
 * `io.github.huarangmeng:latex-renderer`, and returns the text with placeholders inserted plus the
 * matching [InlineTextContent] map — or `null` when there are no formulas (or none render), so
 * callers keep the untouched fast path.
 */
@Composable
internal fun rememberFormulaContent(text: AnnotatedString, textStyle: TextStyle): FormulaContent? {
    val spans = remember(text) { detectFormulas(text.text, text.inlineCodeRanges()) }
    if (spans.isEmpty()) return null

    val textColor = ElementTheme.colors.textPrimary
    val fontSize = if (textStyle.fontSize == TextUnit.Unspecified) FORMULA_DEFAULT_TEXT_SIZE else textStyle.fontSize
    val config = remember(textColor, fontSize) {
        LatexConfig(
            fontSize = fontSize,
            theme = LatexTheme.light(color = textColor, backgroundColor = Color.Transparent),
        )
    }
    val measurer = rememberLatexMeasurer(config)
    val isDarkTheme = isSystemInDarkTheme()
    val density = LocalDensity.current
    val maxWidthPx = with(density) { FORMULA_MAX_WIDTH.toPx() }
    val maxHeightPx = with(density) { FORMULA_MAX_HEIGHT.toPx() }

    val rendered = remember(spans, config, isDarkTheme, maxWidthPx, maxHeightPx) {
        spans.mapNotNull { span ->
            measurer.inlineContentCapped(span.latex, config, isDarkTheme, maxWidthPx, maxHeightPx)
                ?.let { span to it }
        }
    }
    if (rendered.isEmpty()) return null

    val successfulSpans = rendered.map { it.first }
    val (injectedText, placements) = remember(text, successfulSpans) {
        injectFormulas(text, successfulSpans)
    }

    val inlineContent = placements.mapIndexed { index, placement ->
        placement.id to rendered[index].second
    }.toMap().toImmutableMap()

    return FormulaContent(text = injectedText, inlineContent = inlineContent)
}

/**
 * Renders [latex] to an [InlineTextContent], capped to `maxWidthPx`×`maxHeightPx` by scaling the
 * font size down when the natural content exceeds the cap (the LaTeX way to shrink a formula:
 * equivalent to `\small`, rather than scaling raster pixels as the old bitmap path did). Returns
 * `null` when the source does not parse/measure, so the caller leaves the text literal.
 *
 * The renderer caches parsed and measured results internally, so the pre-measure + render pair is
 * cheap on recomposition and needs no [android.util.LruCache] of our own.
 */
private fun LatexMeasurerState.inlineContentCapped(
    latex: String,
    config: LatexConfig,
    isDarkTheme: Boolean,
    maxWidthPx: Float,
    maxHeightPx: Float,
): InlineTextContent? {
    val natural = measure(latex, config, isDarkTheme) ?: return null
    val scale = minOf(1f, maxWidthPx / natural.contentWidthPx, maxHeightPx / natural.contentHeightPx)
    val effective = if (scale < 1f) config.copy(fontSize = config.fontSize * scale) else config
    return inlineContent(latex, effective, isDarkTheme)
}

private fun AnnotatedString.inlineCodeRanges(): List<IntRange> =
    getStringAnnotations(INLINE_CODE_ANNOTATION_TAG, 0, length).map { it.start..(it.end - 1) }

private val FORMULA_DEFAULT_TEXT_SIZE = 16.sp
private val FORMULA_MAX_WIDTH = 280.dp
private val FORMULA_MAX_HEIGHT = 96.dp
