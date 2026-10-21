/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.preferences.impl.appearance

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.compound.tokens.generated.compoundColorsDark
import io.element.android.libraries.appearance.api.StoaTheme
import io.element.android.libraries.designsystem.components.list.ListItemContent
import io.element.android.libraries.designsystem.components.preferences.PreferenceDropdown
import io.element.android.libraries.designsystem.components.preferences.PreferencePage
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.theme.components.Icon
import io.element.android.libraries.designsystem.theme.components.ListItem
import io.element.android.libraries.designsystem.theme.components.ListSectionHeader
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.testtags.TestTags
import io.element.android.libraries.testtags.testTag
import io.element.android.libraries.ui.strings.CommonStrings

// The selection affordance lives OUTSIDE the swatch so it never covers the colour being judged:
// a 2dp ring drawn at the chip edge, plus a filled check badge in the trailing corner. Both chip
// types enforce a 48dp minimum touch target (F5).
private val SwatchRingWidth = 2.dp
private val SelectionBadgeSize = 14.dp
private val SelectionBadgeIconSize = 10.dp

// Accent swatches are circles; message swatches are bubble pills.
private val AccentSwatchSize = 40.dp
private val MessageBubbleWidth = 56.dp
private val MessageBubbleHeight = 28.dp
private val MessageBubbleShape = RoundedCornerShape(14.dp)

// Minimum interactive touch target for the accent and message chips (F5).
private val MinTouchTargetSize = 48.dp

// Accent chips: 5 per row (48dp). Message pills: 4 per row (64dp) on a 360dp screen.
private const val AccentChipColumns = 5
private const val MessageChipColumns = 4

@Composable
fun AppearanceSettingsView(
    state: AppearanceSettingsState,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PreferencePage(
        modifier = modifier.testTag(TestTags.appearanceScreen),
        onBackClick = onBackClick,
        title = stringResource(CommonStrings.common_appearance),
    ) {
        ModeSection(state)
        ThemeSection(state)
        AccentSection(state)
        MessageSection(state)
    }
}

@Composable
private fun ModeSection(state: AppearanceSettingsState) {
    PreferenceDropdown(
        modifier = Modifier.testTag(TestTags.appearanceMode),
        icon = CompoundIcons.DarkMode(),
        title = stringResource(CommonStrings.screen_appearance_mode),
        selectedOption = state.mode,
        options = state.availableModeOptions,
        onSelectOption = { state.eventSink(AppearanceSettingsEvent.SetMode(it)) },
    )
}

@Composable
private fun ThemeSection(state: AppearanceSettingsState) {
    ListSectionHeader(title = stringResource(CommonStrings.screen_appearance_theme))
    state.themes.forEach { theme ->
        ThemeRow(
            theme = theme,
            selected = theme.id == state.selectedTheme.id,
            onClick = { state.eventSink(AppearanceSettingsEvent.SetTheme(theme.id)) },
        )
    }
}

@Composable
private fun ThemeRow(
    theme: StoaTheme,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val strip = themeStrip(theme)
    ListItem(
        modifier = Modifier
            .testTag(TestTags.appearanceThemeItem(theme.id))
            .then(
                if (selected) {
                    Modifier
                        .background(ElementTheme.colors.bgSubtlePrimary)
                        .border(1.dp, ElementTheme.colors.borderAccentPrimary)
                } else {
                    Modifier
                },
            ),
        content = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = theme.name,
                        style = ElementTheme.typography.fontBodyLgRegular,
                    )
                    Text(
                        text = theme.author,
                        style = ElementTheme.typography.fontBodySmRegular,
                        color = ElementTheme.colors.textSecondary,
                    )
                }
                ThemeStrip(canvas = strip.first, colors = strip.second)
            }
        },
        trailingContent = ListItemContent.RadioButton(selected = selected),
        onClick = onClick,
    )
}

/**
 * The palette preview strip for a theme row: the theme's accent swatches rendered as chips against
 * the theme's own surface colour. The dark side is preferred for the strip (a palette preview, not
 * a live-mode preview, per palette §9); a single-mode light theme falls back to its light side, and
 * an identity theme (stoa) falls back to Compound's dark canvas.
 */
private fun themeStrip(theme: StoaTheme): Pair<Color, List<Color>> {
    val canvas = theme.dark?.surfaces?.background?.toColor()
        ?: theme.light?.surfaces?.background?.toColor()
        ?: compoundColorsDark.bgCanvasDefault
    val chips = theme.swatches.mapNotNull { swatch ->
        swatch.dark?.accent?.toColor() ?: swatch.light?.accent?.toColor()
    }
    return canvas to chips
}

@Composable
private fun ThemeStrip(
    canvas: Color,
    colors: List<Color>,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(canvas)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        colors.forEach { color ->
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

@Composable
private fun AccentSection(state: AppearanceSettingsState) {
    val isLight = ElementTheme.isLightTheme
    val swatches = state.selectedTheme.swatches.mapNotNull { swatch ->
        val side = if (isLight) swatch.light else swatch.dark
        side?.accent?.toColor()?.let { AccentSwatch(id = swatch.id, name = swatch.name, color = it) }
    }
    // A single accent is not a choice; omit the section (palette §3.1).
    if (swatches.size <= 1) return
    ListSectionHeader(title = stringResource(CommonStrings.screen_appearance_accent))
    SwatchGrid(columns = AccentChipColumns, count = swatches.size) { index ->
        val swatch = swatches[index]
        AccentChip(
            color = swatch.color,
            name = swatch.name,
            selected = swatch.id == state.selectedAccentId,
            onClick = { state.eventSink(AppearanceSettingsEvent.SetAccent(swatch.id)) },
            modifier = Modifier.testTag(TestTags.appearanceAccentChip(swatch.id)),
        )
    }
}

@Composable
private fun MessageSection(state: AppearanceSettingsState) {
    val isLight = ElementTheme.isLightTheme
    val swatches = state.selectedTheme.swatches.mapNotNull { swatch ->
        val side = if (isLight) swatch.light else swatch.dark
        side?.message?.let { MessageSwatch(id = swatch.id, name = swatch.name, background = it.bg.toColor(), foreground = it.fg.toColor()) }
    }
    ListSectionHeader(title = stringResource(CommonStrings.screen_appearance_message_color))
    SwatchGrid(columns = MessageChipColumns, count = swatches.size) { index ->
        val swatch = swatches[index]
        MessageChip(
            background = swatch.background,
            foreground = swatch.foreground,
            name = swatch.name,
            selected = swatch.id == state.selectedMessageId,
            onClick = { state.eventSink(AppearanceSettingsEvent.SetMessageColor(swatch.id)) },
            modifier = Modifier.testTag(TestTags.appearanceMessageChip(swatch.id)),
        )
    }
}

@Composable
private fun AccentChip(
    color: Color,
    name: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .sizeIn(minWidth = MinTouchTargetSize, minHeight = MinTouchTargetSize)
            .semantics { contentDescription = name }
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(AccentSwatchSize)
                .clip(CircleShape)
                .background(color)
                .border(1.dp, ElementTheme.colors.borderInteractiveSecondary, CircleShape),
        )
        if (selected) {
            SelectionRing(shape = CircleShape, modifier = Modifier.matchParentSize())
            SelectionBadge(modifier = Modifier.align(Alignment.BottomEnd))
        }
    }
}

@Composable
private fun MessageChip(
    background: Color,
    foreground: Color,
    name: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .sizeIn(minWidth = MinTouchTargetSize, minHeight = MinTouchTargetSize)
            .semantics { contentDescription = name }
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(MessageBubbleWidth, MessageBubbleHeight)
                .clip(MessageBubbleShape)
                .background(background)
                .border(1.dp, ElementTheme.colors.borderInteractiveSecondary, MessageBubbleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Aa",
                style = ElementTheme.typography.fontBodyMdMedium,
                color = foreground,
            )
        }
        if (selected) {
            SelectionRing(shape = MessageBubbleShape, modifier = Modifier.matchParentSize())
            SelectionBadge(modifier = Modifier.align(Alignment.BottomEnd))
        }
    }
}

@Composable
private fun SwatchGrid(
    columns: Int,
    count: Int,
    item: @Composable (Int) -> Unit,
) {
    Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        (0 until count).toList().chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { index -> item(index) }
            }
        }
    }
}

/**
 * The selection ring drawn around a selected swatch, offset outside the fill so the colour being
 * judged is never covered. [textPrimary] at 80% keeps the ring distinguishable in grayscale in both
 * light and dark modes, independent of the swatch colour.
 */
@Composable
private fun SelectionRing(
    shape: Shape,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(shape)
            .border(SwatchRingWidth, selectionRingColor(), shape),
    )
}

@Composable
private fun selectionRingColor(): Color = ElementTheme.colors.textPrimary.copy(alpha = 0.8f)

/**
 * The filled check badge for a selected swatch: a small accent-filled circle with a check punched in
 * the screen-background colour, so it reads as a badge resting on the screen rather than on the
 * swatch.
 */
@Composable
private fun SelectionBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(SelectionBadgeSize)
            .clip(CircleShape)
            .background(ElementTheme.colors.bgAccentRest),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = CompoundIcons.Check(),
            contentDescription = null,
            tint = ElementTheme.colors.bgCanvasDefault,
            modifier = Modifier.size(SelectionBadgeIconSize),
        )
    }
}

private data class AccentSwatch(val id: String, val name: String, val color: Color)

private data class MessageSwatch(val id: String, val name: String, val background: Color, val foreground: Color)

@PreviewsDayNight
@Composable
internal fun AppearanceSettingsViewDefaultPreview(@PreviewParameter(AppearanceSettingsStatePreviewParam::class) state: AppearanceSettingsState) =
    ElementPreview { AppearanceSettingsView(state = state, onBackClick = {}) }

@PreviewsDayNight
@Composable
internal fun AppearanceSettingsViewCatppuccinPreview() =
    ElementPreview { AppearanceSettingsView(state = aCatppuccinAppearanceState(), onBackClick = {}) }
