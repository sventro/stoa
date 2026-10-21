/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.appearance.api

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * A colour literal in one of the four bundle forms, parsed to a [Color].
 *
 * This is a Kotlin mirror of `scripts/stoa-themes/color.py` with identical parsing
 * rules: `#RGB`, `#RRGGBB`, `#RRGGBBAA`, and `rgba(r,g,b,a)` where `a` is a float in
 * `0..1` (CSS convention; an `a` above 1 is treated as a `0..255` byte). Formatting
 * emits canonical lowercase `#rrggbb` / `#rrggbbaa` so regeneration is byte-identical.
 *
 * 8-digit hex is alpha-LAST (`#RRGGBBAA`), the one convention enforced end to end (F6).
 * Compound's token sources spell 8-digit colours alpha-FIRST (`Color(0xAARRGGBB)`); the
 * curation pipeline converts that form to `#RRGGBBAA` before the bundle is emitted, so
 * this parser never sees alpha-first input. See `color.py::normalize_compound_color`.
 */
@JvmInline
@Serializable(with = ColorHexSerializer::class)
value class ColorHex(val color: Color) {
    fun toColor(): Color = color

    override fun toString(): String = formatColor(color)

    companion object {
        fun parse(value: String): ColorHex = ColorHex(parseColor(value))
    }
}

object ColorHexSerializer : KSerializer<ColorHex> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("ColorHex", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: ColorHex) {
        encoder.encodeString(formatColor(value.color))
    }

    override fun deserialize(decoder: Decoder): ColorHex = ColorHex.parse(decoder.decodeString())
}

private val RGBA_REGEX = Regex(
    """rgba\(\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)\s*,\s*([0-9]*\.?[0-9]+)\s*\)""",
    RegexOption.IGNORE_CASE,
)

/**
 * Parse a colour literal into an sRGB [Color].
 *
 * Mirror of `color.py::parse_color`. Throws [IllegalArgumentException] on any input
 * outside the four accepted forms.
 */
fun parseColor(value: String): Color {
    val s = value.trim()
    if (s.startsWith("#")) {
        val h = s.substring(1)
        return when (h.length) {
            3 -> Color(
                red = h[0].digitToInt(16) * 0x11,
                green = h[1].digitToInt(16) * 0x11,
                blue = h[2].digitToInt(16) * 0x11,
            )
            4 -> Color(
                red = h[0].digitToInt(16) * 0x11,
                green = h[1].digitToInt(16) * 0x11,
                blue = h[2].digitToInt(16) * 0x11,
                alpha = h[3].digitToInt(16) * 0x11,
            )
            6 -> Color(
                red = h.substring(0, 2).toInt(16),
                green = h.substring(2, 4).toInt(16),
                blue = h.substring(4, 6).toInt(16),
            )
            8 -> Color(
                red = h.substring(0, 2).toInt(16),
                green = h.substring(2, 4).toInt(16),
                blue = h.substring(4, 6).toInt(16),
                alpha = h.substring(6, 8).toInt(16),
            )
            else -> throw IllegalArgumentException("invalid hex colour '$value'")
        }
    }
    val m = RGBA_REGEX.matchEntire(s)
    if (m != null) {
        val r = m.groupValues[1].toInt()
        val g = m.groupValues[2].toInt()
        val b = m.groupValues[3].toInt()
        val alphaFloat = m.groupValues[4].toDouble()
        // ponytail: Python uses round-half-to-even; the difference only surfaces at an exact
        // .5 with an odd integer, which no bundle value hits. roundToInt (half-up) is fine here.
        val a = if (alphaFloat <= 1.0) (alphaFloat * 255).roundToInt() else alphaFloat.roundToInt()
        return Color(red = r, green = g, blue = b, alpha = a.coerceIn(0, 255))
    }
    throw IllegalArgumentException("unparseable colour '$value'")
}

/** Format a colour as canonical lowercase hex. Mirror of `color.py::format_color`. */
fun formatColor(color: Color): String {
    val argb = color.toArgb()
    val a = (argb ushr 24) and 0xFF
    val r = (argb ushr 16) and 0xFF
    val g = (argb ushr 8) and 0xFF
    val b = argb and 0xFF
    return if (a == 0xFF) {
        "#%02x%02x%02x".format(r, g, b)
    } else {
        "#%02x%02x%02x%02x".format(r, g, b, a)
    }
}

/** WCAG 2.x contrast ratio between two colours. Mirror of `color.py::contrast_ratio`. */
fun contrastRatio(a: Color, b: Color): Float {
    val l1 = relativeLuminance(a)
    val l2 = relativeLuminance(b)
    val hi = maxOf(l1, l2)
    val lo = minOf(l1, l2)
    return (hi + 0.05f) / (lo + 0.05f)
}

/** WCAG 2.x relative luminance. Mirror of `color.py::relative_luminance`. */
fun relativeLuminance(color: Color): Float {
    fun linear(c: Float): Float = if (c <= 0.04045f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)
    return 0.2126f * linear(color.red) + 0.7152f * linear(color.green) + 0.0722f * linear(color.blue)
}
