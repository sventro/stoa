/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.htmlrenderer.api.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.element.android.compound.theme.ElementTheme
import io.element.android.libraries.htmlrenderer.api.HtmlMessageParser.Companion.INLINE_CODE_ANNOTATION_TAG
import io.element.android.libraries.htmlrenderer.api.StoaFormulaSpan
import io.element.android.libraries.htmlrenderer.api.detectFormulas
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.toImmutableMap
import ru.noties.jlatexmath.JLatexMathDrawable
import kotlin.math.roundToInt

/** The rewritten text plus the resolved inline content for every formula that rendered. */
internal data class FormulaContent(
    val text: AnnotatedString,
    val inlineContent: ImmutableMap<String, InlineTextContent>,
)

// ponytail: the bitmap cache is keyed on the LaTeX source only (as required), but the bitmaps are
// rendered at the surrounding text's size. A font-scale/density change mid-session can therefore
// return a bitmap at the previous size. Acceptable for v1: the cache exists to stop per-recomposition
// re-parsing in a long timeline, not to survive configuration changes.
private const val FORMULA_TEXT_COLOR = 0xFF000000.toInt() // black; tinted to the theme colour at draw time

private val formulaBitmapCache = object : LruCache<String, Bitmap>(4 * 1024 * 1024) {
    override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
}

/**
 * Detects the `$$…$$` formulas in [text], renders each to a bitmap (cached), and returns the text
 * with placeholders inserted plus the matching [InlineTextContent] map — or `null` when there are
 * no formulas (or none render), so callers keep the untouched fast path.
 */
@Composable
internal fun rememberFormulaContent(text: AnnotatedString, textStyle: TextStyle): FormulaContent? {
    val spans = remember(text) { detectFormulas(text.text, text.inlineCodeRanges()) }
    if (spans.isEmpty()) return null

    val density = LocalDensity.current
    val textColor = ElementTheme.colors.textPrimary
    val fontSize = if (textStyle.fontSize == TextUnit.Unspecified) FORMULA_DEFAULT_TEXT_SIZE else textStyle.fontSize
    val baseSizePx = with(density) { fontSize.toPx() }
    val maxWidthPx = with(density) { FORMULA_MAX_WIDTH.toPx() }.roundToInt()
    val maxHeightPx = with(density) { FORMULA_MAX_HEIGHT.toPx() }.roundToInt()

    val rendered = remember(spans, baseSizePx, maxWidthPx, maxHeightPx) {
        spans.mapNotNull { span ->
            renderFormulaBitmap(span.latex, baseSizePx, maxWidthPx, maxHeightPx)?.let { span to it }
        }
    }
    if (rendered.isEmpty()) return null

    val successfulSpans = rendered.map { it.first }
    val (injectedText, placements) = remember(text, successfulSpans) {
        injectFormulas(text, successfulSpans)
    }

    val inlineContent = placements.mapIndexed { index, placement ->
        val bitmap = rendered[index].second
        val width = with(density) { bitmap.width.toDp() }
        val height = with(density) { bitmap.height.toDp() }
        placement.id to InlineTextContent(
            placeholder = Placeholder(
                width = with(density) { width.toSp() },
                height = with(density) { height.toSp() },
                placeholderVerticalAlign = PlaceholderVerticalAlign.Center,
            ),
        ) {
            FormulaView(bitmap = bitmap, tint = textColor)
        }
    }.toMap().toImmutableMap()

    return FormulaContent(text = injectedText, inlineContent = inlineContent)
}

/**
 * Renders [latex] to a bitmap capped to [maxWidthPx]×[maxHeightPx], or `null` when the source is
 * not valid LaTeX (the caller then leaves the text literal). Synchronous; the [formulaBitmapCache]
 * avoids re-parsing the same source on every recomposition.
 */
private fun renderFormulaBitmap(latex: String, baseSizePx: Float, maxWidthPx: Int, maxHeightPx: Int): Bitmap? {
    formulaBitmapCache.get(latex)?.let { return it }
    val bitmap = try {
        val drawable = JLatexMathDrawable.builder(latex)
            .textSize(baseSizePx)
            .color(FORMULA_TEXT_COLOR)
            .build()
        val intrinsicWidth = drawable.intrinsicWidth
        val intrinsicHeight = drawable.intrinsicHeight
        if (intrinsicWidth <= 0 || intrinsicHeight <= 0) {
            null
        } else {
            val scale = minOf(1f, maxWidthPx / intrinsicWidth.toFloat(), maxHeightPx / intrinsicHeight.toFloat())
            val targetWidth = (intrinsicWidth * scale).roundToInt().coerceAtLeast(1)
            val targetHeight = (intrinsicHeight * scale).roundToInt().coerceAtLeast(1)
            val rendered = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
            drawable.setBounds(0, 0, targetWidth, targetHeight)
            drawable.draw(Canvas(rendered))
            rendered
        }
    } catch (_: Exception) {
        null
    }
    if (bitmap != null) formulaBitmapCache.put(latex, bitmap)
    return bitmap
}

@Composable
private fun FormulaView(bitmap: Bitmap, tint: Color) {
    Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = null,
        colorFilter = ColorFilter.tint(tint),
        contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxSize(),
    )
}

private fun AnnotatedString.inlineCodeRanges(): List<IntRange> =
    getStringAnnotations(INLINE_CODE_ANNOTATION_TAG, 0, length).map { it.start..(it.end - 1) }

private val FORMULA_DEFAULT_TEXT_SIZE = 16.sp
private val FORMULA_MAX_WIDTH = 280.dp
private val FORMULA_MAX_HEIGHT = 96.dp
