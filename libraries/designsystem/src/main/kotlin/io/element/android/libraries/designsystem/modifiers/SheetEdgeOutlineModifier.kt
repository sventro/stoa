/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.designsystem.modifiers

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Hairline along the top of a surface with rounded top corners.
 *
 * A plain rectangle drawn across the top stops short of the corners or cuts through them, which
 * reads as a line floating above a rounded panel rather than as the panel's edge. This traces the
 * cap instead: up the left side, around both corners, across, and down the right. The bottom is
 * left open because these surfaces meet the window edge or another surface there.
 *
 * The path is inset by half the stroke so the line sits inside the silhouette rather than straddling
 * its boundary.
 */
fun Modifier.sheetEdgeOutline(
    color: Color,
    cornerRadius: Dp = 20.dp,
    strokeWidth: Dp = 1.5.dp,
): Modifier = drawBehind {
    val stroke = strokeWidth.toPx()
    val radius = cornerRadius.toPx()
    if (size.width <= radius * 2f || size.height <= 0f) return@drawBehind
    val half = stroke / 2f
    val path = Path().apply {
        moveTo(half, size.height)
        lineTo(half, radius)
        arcTo(
            rect = Rect(half, half, radius * 2 - half, radius * 2 - half),
            startAngleDegrees = 180f,
            sweepAngleDegrees = 90f,
            forceMoveTo = false,
        )
        lineTo(size.width - radius, half)
        arcTo(
            rect = Rect(size.width - radius * 2 + half, half, size.width - half, radius * 2 - half),
            startAngleDegrees = 270f,
            sweepAngleDegrees = 90f,
            forceMoveTo = false,
        )
        lineTo(size.width - half, size.height)
    }
    drawPath(path = path, color = color, style = Stroke(width = stroke))
}
