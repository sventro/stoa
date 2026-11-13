/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.htmlrenderer.api

/**
 * A `$$…$$` display-math span found in plain message text.
 *
 * [start] and [end] are offsets (half-open, `start until end`) into the source string, covering
 * both `$$` delimiters. [latex] is the source between them, exactly as written, so the caller
 * never has to re-parse the string to recover it.
 */
data class StoaFormulaSpan(
    val start: Int,
    val end: Int,
    val latex: String,
)

/**
 * Finds `$$…$$` display-math spans in [text].
 *
 * Rules:
 *  - Only `$$…$$` is math. A single `$` is never math, so `$HOME` and `$5` survive untouched.
 *  - An unmatched opening `$$` is literal text and produces no span, so it cannot swallow the
 *    rest of the message.
 *  - `$$$$` (empty content) is not a formula.
 *  - A `$$` inside a fenced code block (` ``` `) or inline code span (` `` `) is literal, as is
 *    any range listed in [excludedRanges] (the HTML renderer passes the `<code>` ranges it has
 *    already identified, which carry no backticks in the flattened text).
 */
fun detectFormulas(text: String, excludedRanges: List<IntRange> = emptyList()): List<StoaFormulaSpan> {
    if (text.isEmpty()) return emptyList()
    val mask = codeMask(text, excludedRanges)
    val spans = mutableListOf<StoaFormulaSpan>()
    var i = 0
    while (i < text.length - 1) {
        if (text[i] == '$' && text[i + 1] == '$' && !mask[i] && !mask[i + 1]) {
            val close = findClosingDelimiter(text, i + 2, mask)
            if (close != -1) {
                val latex = text.substring(i + 2, close)
                if (latex.isNotEmpty()) {
                    spans.add(StoaFormulaSpan(start = i, end = close + 2, latex = latex))
                    i = close + 2
                    continue
                }
            }
        }
        i++
    }
    return spans
}

/** Returns the index of the closing `$$`, or `-1` if none is found outside a code region. */
private fun findClosingDelimiter(text: String, from: Int, mask: BooleanArray): Int {
    var j = from
    while (j < text.length - 1) {
        if (text[j] == '$' && text[j + 1] == '$' && !mask[j] && !mask[j + 1]) {
            return j
        }
        j++
    }
    return -1
}

/**
 * Marks every character that sits inside a code region, so formula detection can skip it.
 * Code regions come from Markdown backtick syntax in [text] itself (fences and inline code)
 * plus any [excludedRanges] supplied by the caller.
 */
private fun codeMask(text: String, excludedRanges: List<IntRange>): BooleanArray {
    val mask = BooleanArray(text.length)
    for (range in excludedRanges) {
        for (k in range.first.coerceAtLeast(0)..range.last.coerceAtMost(text.length - 1)) {
            mask[k] = true
        }
    }
    var i = 0
    while (i < text.length) {
        if (text[i] == '`') {
            var j = i
            while (j < text.length && text[j] == '`') j++
            val run = j - i
            if (run >= 3) {
                // Fenced code block: everything up to the closing fence is code.
                val close = findFenceClose(text, j)
                val contentEnd = if (close != -1) close else text.length
                for (k in i until contentEnd) mask[k] = true
                i = if (close != -1) runEnd(text, close) else text.length
            } else {
                // Inline code: everything up to the matching backtick run is code.
                val close = findBacktickRun(text, j, run)
                if (close != -1) {
                    for (k in i until close + run) mask[k] = true
                    i = close + run
                } else {
                    i = j
                }
            }
        } else {
            i++
        }
    }
    return mask
}

/** Index of the next backtick run of at least three, or `-1` when there is none. */
private fun findFenceClose(text: String, from: Int): Int {
    var i = from
    while (i < text.length) {
        if (text[i] == '`') {
            var j = i
            while (j < text.length && text[j] == '`') j++
            if (j - i >= 3) return i
            i = j
        } else {
            i++
        }
    }
    return -1
}

/** Index of the next backtick run of exactly [run] characters, or `-1` when there is none. */
private fun findBacktickRun(text: String, from: Int, run: Int): Int {
    var i = from
    while (i < text.length) {
        if (text[i] == '`') {
            var j = i
            while (j < text.length && text[j] == '`') j++
            if (j - i == run) return i
            i = j
        } else {
            i++
        }
    }
    return -1
}

/** Offset just past the backtick run starting at [from]. */
private fun runEnd(text: String, from: Int): Int {
    var end = from
    while (end < text.length && text[end] == '`') end++
    return end
}
