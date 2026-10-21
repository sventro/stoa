/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.appearance.api

import androidx.compose.ui.graphics.Color
import io.element.android.compound.colors.SemanticColorsLightDark
import io.element.android.compound.theme.Theme
import io.element.android.compound.tokens.generated.SemanticColors
import io.element.android.compound.tokens.generated.compoundColorsDark
import io.element.android.compound.tokens.generated.compoundColorsLight

/**
 * Maps a bundled theme to the resolved [SemanticColorsLightDark] pair (spec B4 + B5).
 *
 * An identity theme (both palettes null — the default `stoa` bundle) returns the untouched
 * Compound colours, so a default install is bit-identical to today. A single-mode theme emits
 * the same palette instance on both sides of the pair (A7 defence in depth: even a transient
 * opposite-mode composition can never render an Ember-light or Atlas-dark shell).
 */
fun mapTheme(theme: BundledTheme, accentId: StoaSwatchId): SemanticColorsLightDark {
    val light = theme.light?.let { mapMode(it, compoundColorsLight, isLight = true, theme, accentId) } ?: compoundColorsLight
    val dark = theme.dark?.let { mapMode(it, compoundColorsDark, isLight = false, theme, accentId) } ?: compoundColorsDark
    return when (theme.modeAvailability) {
        ThemeModeAvailability.Dual -> SemanticColorsLightDark(light, dark)
        ThemeModeAvailability.SingleDark -> SemanticColorsLightDark(dark, dark)
        ThemeModeAvailability.SingleLight -> SemanticColorsLightDark(light, light)
    }
}

/**
 * Coerce a stored mode onto the theme's available side (spec A7). The stored mode is never
 * written, so switching back to a dual-mode theme restores the user's choice verbatim.
 */
fun effectiveTheme(stored: Theme, availability: ThemeModeAvailability): Theme = when (availability) {
    ThemeModeAvailability.Dual -> stored
    ThemeModeAvailability.SingleDark -> Theme.Dark
    ThemeModeAvailability.SingleLight -> Theme.Light
}

/**
 * The own-message bubble pair for [messageId] (spec B3 / A4).
 *
 * The `default` swatch (every theme's [BundledTheme.defaultMessageSwatch]) carries today's
 * neutral bubble, so a default install changes nothing. The curated pairs are contrast-gated
 * at >= 4.5:1 (B6).
 */
fun resolveMessageColors(theme: BundledTheme, messageId: StoaSwatchId): StoaMessageColorsLightDark {
    val default = theme.swatches.firstOrNull { it.id == theme.defaultMessageSwatch }
    val swatch = theme.swatches.firstOrNull { it.id == messageId.value } ?: default

    val lightBg = swatch?.light?.message?.bg?.toColor() ?: default?.light?.message?.bg?.toColor() ?: compoundColorsLight.bgCanvasDefaultLevel1
    val lightFg = swatch?.light?.message?.fg?.toColor() ?: default?.light?.message?.fg?.toColor() ?: compoundColorsLight.textPrimary
    val darkBg = swatch?.dark?.message?.bg?.toColor() ?: default?.dark?.message?.bg?.toColor() ?: compoundColorsDark.bgCanvasDefaultLevel1
    val darkFg = swatch?.dark?.message?.fg?.toColor() ?: default?.dark?.message?.fg?.toColor() ?: compoundColorsDark.textPrimary

    return StoaMessageColorsLightDark(
        fromMeLight = lightBg,
        onFromMeLight = lightFg,
        fromMeDark = darkBg,
        onFromMeDark = darkFg,
    )
}

/**
 * The accent swatch id that actually renders for [accentId] in the given mode, mirroring the
 * mapper's per-mode side fallback (F4): a swatch with no accent side in [isLight]'s mode (e.g. a
 * dark-only Catppuccin hue in light mode) resolves to the theme's default accent, so the
 * selection indicator always points at the swatch that is drawn.
 */
fun resolveAccentSwatchId(theme: BundledTheme, accentId: String?, isLight: Boolean): String {
    val defaultId = theme.defaultAccentSwatch
    val swatch = accentId?.let { id -> theme.swatches.firstOrNull { it.id == id } }
        ?: theme.swatches.firstOrNull { it.id == defaultId }
    return when {
        swatch == null -> defaultId
        (if (isLight) swatch.light else swatch.dark)?.accent != null -> swatch.id
        else -> defaultId
    }
}

/**
 * The message swatch id that actually renders for [messageId] in the given mode (F4). Same
 * per-mode fallback as [resolveAccentSwatchId], but keyed on the message pair.
 */
fun resolveMessageSwatchId(theme: BundledTheme, messageId: String?, isLight: Boolean): String {
    val defaultId = theme.defaultMessageSwatch
    val swatch = messageId?.let { id -> theme.swatches.firstOrNull { it.id == id } }
        ?: theme.swatches.firstOrNull { it.id == defaultId }
    return when {
        swatch == null -> defaultId
        (if (isLight) swatch.light else swatch.dark)?.message != null -> swatch.id
        else -> defaultId
    }
}

/**
 * The 22 accent-family fields for one swatch side (spec B5).
 *
 * Pinned fields in [SwatchSide.rampOverrides] are used verbatim; every other field is derived
 * from the single curated accent. The stoa bundle pins all 22, so the default theme resolves
 * bit-identically to Compound's own ramp.
 */
fun resolveRamp(side: SwatchSide, canvas: Color, isLight: Boolean): AccentRamp {
    val accent = side.accent?.toColor() ?: error("resolveRamp requires a swatch side with an accent")
    val derived = deriveRamp(accent, canvas, isLight)
    val overrides = side.rampOverrides ?: return derived
    fun pinned(name: String, fallback: Color): Color = overrides[name]?.toColor() ?: fallback
    return AccentRamp(
        bgAccentHovered = pinned("bgAccentHovered", derived.bgAccentHovered),
        bgAccentPressed = pinned("bgAccentPressed", derived.bgAccentPressed),
        bgAccentRest = pinned("bgAccentRest", derived.bgAccentRest),
        bgAccentSelected = pinned("bgAccentSelected", derived.bgAccentSelected),
        bgAccentSubtle = pinned("bgAccentSubtle", derived.bgAccentSubtle),
        bgBadgeAccent = pinned("bgBadgeAccent", derived.bgBadgeAccent),
        borderAccentPrimary = pinned("borderAccentPrimary", derived.borderAccentPrimary),
        borderAccentSubtle = pinned("borderAccentSubtle", derived.borderAccentSubtle),
        gradientActionStop1 = pinned("gradientActionStop1", derived.gradientActionStop1),
        gradientActionStop2 = pinned("gradientActionStop2", derived.gradientActionStop2),
        gradientActionStop3 = pinned("gradientActionStop3", derived.gradientActionStop3),
        gradientActionStop4 = pinned("gradientActionStop4", derived.gradientActionStop4),
        gradientSubtleStop1 = pinned("gradientSubtleStop1", derived.gradientSubtleStop1),
        gradientSubtleStop2 = pinned("gradientSubtleStop2", derived.gradientSubtleStop2),
        gradientSubtleStop3 = pinned("gradientSubtleStop3", derived.gradientSubtleStop3),
        gradientSubtleStop4 = pinned("gradientSubtleStop4", derived.gradientSubtleStop4),
        gradientSubtleStop5 = pinned("gradientSubtleStop5", derived.gradientSubtleStop5),
        gradientSubtleStop6 = pinned("gradientSubtleStop6", derived.gradientSubtleStop6),
        iconAccentPrimary = pinned("iconAccentPrimary", derived.iconAccentPrimary),
        iconAccentTertiary = pinned("iconAccentTertiary", derived.iconAccentTertiary),
        textActionAccent = pinned("textActionAccent", derived.textActionAccent),
        textBadgeAccent = pinned("textBadgeAccent", derived.textBadgeAccent),
    )
}

private fun mapMode(
    palette: ModePalette,
    base: SemanticColors,
    isLight: Boolean,
    theme: BundledTheme,
    accentId: StoaSwatchId,
): SemanticColors {
    val s = palette.surfaces
    val canvas = s.background.toColor()
    val primary = s.primary.toColor()
    val border = s.border.toColor()
    val destructive = s.destructive.toColor()
    val info = palette.info?.toColor() ?: primary
    val link = palette.link?.toColor() ?: primary
    val success = palette.success?.toColor() ?: primary
    val warning = s.warning.toColor()

    val ramp = resolveAccentSide(theme, accentId, isLight)
        ?.takeIf { it.accent != null }
        ?.let { resolveRamp(it, canvas, isLight) }

    val hover = if (isLight) -0.08f else 0.08f
    val press = if (isLight) -0.16f else 0.16f
    val badgeText = if (isLight) -0.20f else 0.20f

    val mapped = base.copy(
        // Canvas and surfaces (B4).
        bgCanvasDefault = canvas,
        bgCanvasDefaultLevel1 = canvas,
        bgSubtlePrimary = s.card.toColor(),
        bgSubtleSecondary = s.muted.toColor(),
        bgSubtleSecondaryLevel0 = s.muted.toColor(),
        bgSubtleTertiary = s.secondary.toColor(),
        textPrimary = s.foreground.toColor(),
        textSecondary = s.mutedForeground.toColor(),
        // Primary actions.
        bgActionPrimaryRest = primary,
        bgActionPrimaryHovered = shiftLightness(primary, hover),
        bgActionPrimaryPressed = shiftLightness(primary, press),
        bgActionPrimaryDisabled = s.muted.toColor(),
        textOnSolidPrimary = s.primaryForeground.toColor(),
        iconOnSolidPrimary = s.primaryForeground.toColor(),
        // Separators and interactive borders.
        separatorPrimary = border,
        separatorSecondary = border,
        borderInteractivePrimary = border,
        borderInteractiveSecondary = blend(canvas, border, 0.5f),
        borderInteractiveHovered = border,
        borderFocused = s.ring.toColor(),
        textLinkExternal = link,
        // Critical family (destructive hue).
        bgCriticalPrimary = destructive,
        bgCriticalSubtle = blend(canvas, destructive, 0.12f),
        bgCriticalHovered = shiftLightness(destructive, hover),
        bgCriticalSubtleHovered = shiftLightness(blend(canvas, destructive, 0.12f), hover),
        borderCriticalPrimary = destructive,
        borderCriticalSubtle = blend(canvas, destructive, 0.5f),
        borderCriticalHovered = shiftLightness(destructive, hover),
        iconCriticalPrimary = destructive,
        textCriticalPrimary = destructive,
        // Info family.
        bgInfoSubtle = blend(canvas, info, 0.12f),
        borderInfoSubtle = blend(canvas, info, 0.5f),
        iconInfoPrimary = info,
        textInfoPrimary = info,
        bgBadgeInfo = blend(canvas, info, 0.6f),
        textBadgeInfo = shiftLightness(info, badgeText),
        // Warning family.
        iconWarningPrimary = warning,
        textWarningPrimary = warning,
        // Success family.
        bgSuccessRest = success,
        bgSuccessHovered = shiftLightness(success, hover),
        bgSuccessPressed = shiftLightness(success, press),
        bgSuccessSubtle = blend(canvas, success, 0.12f),
        borderSuccessPrimary = success,
        borderSuccessSubtle = blend(canvas, success, 0.5f),
        iconSuccessPrimary = success,
        textActionSuccess = success,
        textSuccessPrimary = success,
        isLight = isLight,
    )

    return if (ramp == null) mapped else mapped.copy(
        bgAccentHovered = ramp.bgAccentHovered,
        bgAccentPressed = ramp.bgAccentPressed,
        bgAccentRest = ramp.bgAccentRest,
        bgAccentSelected = ramp.bgAccentSelected,
        bgAccentSubtle = ramp.bgAccentSubtle,
        bgBadgeAccent = ramp.bgBadgeAccent,
        borderAccentPrimary = ramp.borderAccentPrimary,
        borderAccentSubtle = ramp.borderAccentSubtle,
        gradientActionStop1 = ramp.gradientActionStop1,
        gradientActionStop2 = ramp.gradientActionStop2,
        gradientActionStop3 = ramp.gradientActionStop3,
        gradientActionStop4 = ramp.gradientActionStop4,
        gradientSubtleStop1 = ramp.gradientSubtleStop1,
        gradientSubtleStop2 = ramp.gradientSubtleStop2,
        gradientSubtleStop3 = ramp.gradientSubtleStop3,
        gradientSubtleStop4 = ramp.gradientSubtleStop4,
        gradientSubtleStop5 = ramp.gradientSubtleStop5,
        gradientSubtleStop6 = ramp.gradientSubtleStop6,
        iconAccentPrimary = ramp.iconAccentPrimary,
        iconAccentTertiary = ramp.iconAccentTertiary,
        textActionAccent = ramp.textActionAccent,
        textBadgeAccent = ramp.textBadgeAccent,
    )
}

/**
 * Resolve the accent swatch side for one mode, falling back to the theme's default accent when
 * the requested swatch has no side in that mode (e.g. a dark-only Catppuccin hue in light mode).
 */
private fun resolveAccentSide(theme: BundledTheme, accentId: StoaSwatchId, isLight: Boolean): SwatchSide? {
    val defaultId = theme.defaultAccentSwatch
    val swatch = theme.swatches.firstOrNull { it.id == accentId.value }
        ?: theme.swatches.firstOrNull { it.id == defaultId }
    val side = swatch?.let { if (isLight) it.light else it.dark }
    if (side != null) return side
    return theme.swatches.firstOrNull { it.id == defaultId }?.let { if (isLight) it.light else it.dark }
}

/*
 * Derivation (spec B5). These transforms are deterministic approximations of Compound's own
 * hand-tuned accent ramp (Green200..Green1100); the exact values only matter for the stoa
 * bundle, which pins all 22 fields via `rampOverrides` and never reaches this path. Ceiling:
 * `bgAccentSelected` uses B5's "30% alpha" (Compound's `colorAlphaGreen300` is a ~11% alpha of
 * a different hue); `bgAccentSubtle`/`bgBadgeAccent` are linear sRGB mixes ("mix into canvas"),
 * which do not reproduce Compound's non-linear token steps. Upgrade path: add per-field pinned
 * hexes to the bundle, exactly as stoa does.
 */
private fun deriveRamp(accent: Color, canvas: Color, isLight: Boolean): AccentRamp {
    val hover = if (isLight) -0.08f else 0.08f
    val press = if (isLight) -0.16f else 0.16f
    val badgeText = if (isLight) -0.20f else 0.20f
    // F2: tertiary moves away from the canvas in BOTH modes. In light mode a +0.08 shift moves
    // the accent toward the white canvas and drops the unread/typing dot (iconAccentTertiary)
    // below its own 3:1 floor; -0.08 (darker) clears it. Dark mode already used -0.08.
    val tertiary = -0.08f
    return AccentRamp(
        bgAccentHovered = shiftLightness(accent, hover),
        bgAccentPressed = shiftLightness(accent, press),
        bgAccentRest = accent,
        bgAccentSelected = accent.copy(alpha = 0.30f),
        bgAccentSubtle = blend(canvas, accent, 0.12f),
        bgBadgeAccent = blend(canvas, accent, 0.60f),
        borderAccentPrimary = accent,
        borderAccentSubtle = blend(canvas, accent, 0.50f),
        gradientActionStop1 = shiftLightness(accent, 0.16f),
        gradientActionStop2 = shiftLightness(accent, 0.08f),
        gradientActionStop3 = accent,
        gradientActionStop4 = shiftLightness(accent, -0.16f),
        gradientSubtleStop1 = accent.copy(alpha = 0.5f),
        gradientSubtleStop2 = accent.copy(alpha = 0.4f),
        gradientSubtleStop3 = accent.copy(alpha = 0.3f),
        gradientSubtleStop4 = accent.copy(alpha = 0.2f),
        gradientSubtleStop5 = accent.copy(alpha = 0.1f),
        gradientSubtleStop6 = accent.copy(alpha = 0f),
        iconAccentPrimary = accent,
        iconAccentTertiary = shiftLightness(accent, tertiary),
        textActionAccent = accent,
        textBadgeAccent = shiftLightness(accent, badgeText),
    )
}

/** Linear sRGB channel mix: `a` blended `t` of the way toward `b` (0 = a, 1 = b). */
private fun blend(a: Color, b: Color, t: Float): Color {
    val alpha = a.alpha + (b.alpha - a.alpha) * t
    val red = a.red + (b.red - a.red) * t
    val green = a.green + (b.green - a.green) * t
    val blue = a.blue + (b.blue - a.blue) * t
    return Color(red, green, blue, alpha)
}

/** Shift a colour's HSL lightness by [deltaL] (in -1..1), preserving hue/saturation/alpha. */
private fun shiftLightness(color: Color, deltaL: Float): Color {
    val (h, s, l) = color.toHsl()
    val newL = (l + deltaL).coerceIn(0f, 1f)
    return Color.hsl(h, s, newL, color.alpha)
}

private fun Color.toHsl(): Triple<Float, Float, Float> {
    val r = red
    val g = green
    val b = blue
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val l = (max + min) / 2f
    if (max == min) return Triple(0f, 0f, l)
    val d = max - min
    val s = if (l > 0.5f) d / (2f - max - min) else d / (max + min)
    val h = when (max) {
        r -> (g - b) / d + (if (g < b) 6f else 0f)
        g -> (b - r) / d + 2f
        else -> (r - g) / d + 4f
    } * 60f
    return Triple(h, s, l)
}
