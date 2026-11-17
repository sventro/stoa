/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.createroom.impl.stoaconfigure

import android.graphics.BitmapFactory
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.element.android.compound.theme.ElementTheme
import io.element.android.features.createroom.impl.R
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.theme.components.ListSectionHeader
import io.element.android.libraries.designsystem.theme.components.Text
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The Flat | 3D | Custom image style selector, shared by the create-room and room-edit pickers.
 * The Flat/3D toggle applies only to the emoji grid; Custom image opens the gallery picker directly.
 */
@Composable
fun StoaStyleSelector(
    useThreeD: Boolean,
    isCustomSelected: Boolean,
    onFlat: () -> Unit,
    onThreeD: () -> Unit,
    onCustom: () -> Unit,
) {
    Row(
        modifier = Modifier.padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        StoaVariantToggle(
            label = stringResource(R.string.screen_createroom_flat),
            selected = !useThreeD,
            onClick = onFlat,
        )
        StoaVariantToggle(
            label = stringResource(R.string.screen_createroom_3d),
            selected = useThreeD,
            onClick = onThreeD,
        )
        StoaVariantToggle(
            label = stringResource(R.string.screen_createroom_custom_image),
            selected = isCustomSelected,
            onClick = onCustom,
        )
    }
}

/**
 * Resolves the asset path the icon preview renders for a Stoa avatar selection:
 * the picked emoji's PNG (flat or 3D), or — when no emoji/custom image is picked — the
 * letter-bubble default derived from the room name's first letter. Returns null for a custom
 * gallery image, which the preview renders with Coil instead of a bundled asset.
 */
fun stoaAvatarPreviewAssetPath(
    emojiCodepoint: String?,
    emojiUseThreeD: Boolean,
    customUri: String?,
    roomName: String,
): String? = when {
    customUri != null -> null
    emojiCodepoint != null -> StoaEmojiCatalog.assetPath(emojiCodepoint, emojiUseThreeD)
    else -> StoaEmojiCatalog.letterBubblePath(StoaEmojiCatalog.defaultLetter(roomName), useThreeD = false)
}

/**
 * The avatar selection a preview renders, used as the [AnimatedContent] key so that the icon
 * animates (fade-out + bounce-in) whenever the selection changes. The room name is deliberately
 * NOT part of this key: it drives the letter-bubble asset in place, so typing a name updates the
 * default bubble without re-triggering the transition.
 */
data class StoaAvatarPreviewSelection(
    val emojiCodepoint: String?,
    val useThreeD: Boolean,
    val customUri: String?,
)

/**
 * The test tag on the bounded emoji-grid scrollable, so layout tests can assert the grid scrolls
 * independently of the pinned name / selector row above it.
 */
const val StoaAvatarGridTestTag = "stoa-avatar-grid"

/** Test tag on the picker's sticky category headers, so a layout test can assert they stay pinned (anchored) while the grid scrolls. */
const val StoaAvatarHeaderTestTag = "stoa-avatar-header"

/**
 * The index, within the picker's [LazyListScope], of the sticky header section for the category at
 * [categoryIndex]. The list starts with two leading sections — the `default-header` sticky header
 * and the `default-cell` letter bubble — and each category adds a `header-N` sticky header followed
 * by a `grid-N` item, so category `i`'s header sits at `2 + 2*i`.
 */
fun stoaSectionIndexOf(categoryIndex: Int): Int = 2 + 2 * categoryIndex

/**
 * The section index to scroll the picker to so the category containing [codepoint] (or, with no
 * selection, the default letter bubble) is first-visible. Unknown codepoints fall back to the top.
 */
fun stoaSectionScrollIndexFor(codepoint: String?): Int =
    codepoint?.let { StoaEmojiCatalog.categoryIndexOf(it) }?.let(::stoaSectionIndexOf) ?: 0

/**
 * The exaggerated fade-out + bounce-in timing for [StoaAvatarPreview] selection changes, tuned per
 * the owner's request for a slower fade and a bigger, more visible spring. Named constants so the
 * unit test can pin the exact spec values.
 */
object StoaAvatarPreviewAnimation {
    /** Fade-out of the outgoing icon (slower than the original ~150ms). */
    const val FadeOutMillis = 350

    /** Fade-in of the incoming icon — the visible entrance window. */
    const val FadeInMillis = 400

    /** The incoming icon starts below half scale so the spring's travel is obvious. */
    const val InitialScale = 0.45f

    /** Below [Spring.DampingRatioMediumBouncy] for a bigger overshoot. */
    val SpringDampingRatio: Float = Spring.DampingRatioHighBouncy

    /** Lower than [Spring.StiffnessMediumLow] so the bounce is slower and more visible. */
    val SpringStiffness: Float = Spring.StiffnessLow
}

/**
 * The Telegram-like icon preview shown left of the name field at the top of the configure and
 * edit screens: the selected emoji (flat/3D), the custom gallery image, or the room name's
 * letter-bubble default when nothing is picked. Display-only — the picker is always visible
 * inline below, so this is not an entry point.
 *
 * Selection changes animate with an exaggerated fade-out + bounce-in (see [StoaAvatarPreviewAnimation]):
 * the outgoing icon fades out slowly and the incoming icon springs in from below half scale with a
 * big overshoot. The animation keys on [StoaAvatarPreviewSelection], so a live name edit updates
 * the letter-bubble in place without re-animating.
 */
@Composable
fun StoaAvatarPreview(
    emojiCodepoint: String?,
    emojiUseThreeD: Boolean,
    customUri: String?,
    roomName: String,
    modifier: Modifier = Modifier,
) {
    val selection = StoaAvatarPreviewSelection(
        emojiCodepoint = emojiCodepoint,
        useThreeD = emojiUseThreeD,
        customUri = customUri,
    )
    // A snapshot renders whichever frame the animation is on, so a preview of this surface used to
    // differ between runs. Inspection mode renders the settled icon instead: goldens then describe
    // the design rather than a moment in a transition.
    if (LocalInspectionMode.current) {
        StoaAvatarIcon(
            selection = selection,
            roomName = roomName,
            modifier = modifier.size(48.dp),
        )
        return
    }

    AnimatedContent(
        targetState = selection,
        contentKey = { it },
        transitionSpec = {
            // Fade the old icon out slowly, then spring the new one in with a big overshoot.
            (scaleIn(
                initialScale = StoaAvatarPreviewAnimation.InitialScale,
                animationSpec = spring(
                    dampingRatio = StoaAvatarPreviewAnimation.SpringDampingRatio,
                    stiffness = StoaAvatarPreviewAnimation.SpringStiffness,
                ),
            ) + fadeIn(animationSpec = tween(durationMillis = StoaAvatarPreviewAnimation.FadeInMillis)))
                .togetherWith(fadeOut(animationSpec = tween(durationMillis = StoaAvatarPreviewAnimation.FadeOutMillis)))
        },
        modifier = modifier.size(48.dp),
        label = "avatar preview",
    ) { current ->
        StoaAvatarIcon(
            selection = current,
            roomName = roomName,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/** The icon itself, independent of how it is introduced on screen. */
@Composable
private fun StoaAvatarIcon(
    selection: StoaAvatarPreviewSelection,
    roomName: String,
    modifier: Modifier = Modifier,
) {
    val assetPath = stoaAvatarPreviewAssetPath(
        emojiCodepoint = selection.emojiCodepoint,
        emojiUseThreeD = selection.useThreeD,
        customUri = selection.customUri,
        roomName = roomName,
    )
    Box(
        modifier = modifier.clip(CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (assetPath != null) {
            val bitmap = rememberAssetBitmap(assetPath)
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                )
            }
        } else if (selection.customUri != null) {
            AsyncImage(
                model = selection.customUri,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

@Composable
private fun rememberAssetBitmap(assetPath: String): ImageBitmap? {
    val context = LocalContext.current
    // A snapshot must not race a coroutine: produceState starts null and fills on IO, so the
    // renderer could capture the frame before the emoji arrived, which made the two previews
    // that show a picked icon differ between runs. Inspection mode decodes inline instead.
    if (LocalInspectionMode.current) {
        return remember(assetPath) {
            runCatching {
                context.assets.open(assetPath).use { stream ->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()
                }
            }.getOrNull()
        }
    }
    val bitmap by produceState<ImageBitmap?>(initialValue = null, assetPath) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open(assetPath).use { stream ->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()
                }
            }.getOrNull()
        }
    }
    return bitmap
}

/**
 * Emits the letter-bubble default section and every emoji category as sticky-header sections into
 * [this] lazy list, so the picker renders as one continuous vertical scroll with category headers
 * acting as spacers (Telegram's flow, no tabs).
 */
fun LazyListScope.stoaAvatarSections(
    useThreeD: Boolean,
    roomName: String,
    isLetterSelected: Boolean,
    selectedCodepoint: String?,
    onLetterBubbleSelected: () -> Unit,
    onEmojiSelected: (String) -> Unit,
) {
    // The sticky headers need an opaque canvas so emoji scrolling underneath cannot bleed through
    // the translucent header and read as "labels overlapping the emoji" (the owner's scroll bug).
    // bgCanvasDefault is a @Composable getter, so the modifier is built inside each header lambda.
    stickyHeader(key = "default-header") {
        ListSectionHeader(
            modifier = Modifier
                .background(ElementTheme.colors.bgCanvasDefault)
                .semantics { testTag = StoaAvatarHeaderTestTag },
            title = stringResource(R.string.screen_createroom_category_default),
            hasDivider = false,
        )
    }
    item(key = "default-cell") {
        StoaLetterBubbleCell(
            useThreeD = useThreeD,
            roomName = roomName,
            isSelected = isLetterSelected,
            onClick = onLetterBubbleSelected,
        )
    }
    StoaEmojiCatalog.CATEGORIES.forEach { category ->
        stickyHeader(key = "header-${category.name}") {
            ListSectionHeader(
                modifier = Modifier
                    .background(ElementTheme.colors.bgCanvasDefault)
                    .semantics { testTag = StoaAvatarHeaderTestTag },
                title = stringResource(stoaCategoryTitle(category.name)),
                hasDivider = false,
            )
        }
        item(key = "grid-${category.name}") {
            StoaEmojiGrid(
                useThreeD = useThreeD,
                emojis = category.emojis,
                selectedCodepoint = selectedCodepoint,
                onEmojiSelected = onEmojiSelected,
            )
        }
    }
}

@StringRes
private fun stoaCategoryTitle(categoryName: String): Int = when (categoryName) {
    "Symbols" -> R.string.screen_createroom_category_symbols
    "Work" -> R.string.screen_createroom_category_work
    "Money" -> R.string.screen_createroom_category_money
    "HomeTravel" -> R.string.screen_createroom_category_home_travel
    "Fun" -> R.string.screen_createroom_category_fun
    "Sports" -> R.string.screen_createroom_category_sports
    "People" -> R.string.screen_createroom_category_people
    "NatureFood" -> R.string.screen_createroom_category_nature_food
    else -> error("Unknown emoji category: $categoryName")
}

@Composable
private fun StoaVariantToggle(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = CircleShape
    Text(
        text = label,
        style = ElementTheme.typography.fontBodyMdMedium,
        color = if (selected) ElementTheme.colors.textActionAccent else ElementTheme.colors.textSecondary,
        modifier = Modifier
            .clip(shape)
            .border(
                width = 1.dp,
                color = if (selected) ElementTheme.colors.borderInteractivePrimary else ElementTheme.colors.borderInteractiveSecondary,
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
private fun StoaLetterBubbleCell(
    useThreeD: Boolean,
    roomName: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val letter = StoaEmojiCatalog.defaultLetter(roomName)
    Row(
        modifier = Modifier.padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        StoaAssetCell(
            assetPath = StoaEmojiCatalog.letterBubblePath(letter, useThreeD),
            selected = isSelected,
            onClick = onClick,
            modifier = Modifier.weight(1f),
        )
        repeat(7) { Spacer(modifier = Modifier.weight(1f)) }
    }
}

@Composable
private fun StoaEmojiGrid(
    useThreeD: Boolean,
    emojis: List<StoaEmoji>,
    selectedCodepoint: String?,
    onEmojiSelected: (String) -> Unit,
) {
    Column(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        emojis.map { it.codepoint }.chunked(8).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { codepoint ->
                    StoaAssetCell(
                        assetPath = StoaEmojiCatalog.assetPath(codepoint, useThreeD),
                        selected = codepoint == selectedCodepoint,
                        onClick = { onEmojiSelected(codepoint) },
                        modifier = Modifier.weight(1f),
                    )
                }
                // Pad the last row so cells keep a consistent size.
                repeat(8 - row.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun StoaAssetCell(
    assetPath: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bitmap = rememberAssetBitmap(assetPath)
    val borderColor = if (selected) ElementTheme.colors.borderInteractivePrimary else ElementTheme.colors.borderInteractiveSecondary
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(CircleShape)
            .border(width = if (selected) 2.dp else 1.dp, color = borderColor, shape = CircleShape)
            .clickable(onClick = onClick)
            .padding(4.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                modifier = Modifier.fillMaxWidth(),
                contentScale = ContentScale.Fit,
            )
        }
    }
}

@PreviewsDayNight
@Composable
internal fun StoaStyleSelectorPreview() = ElementPreview {
    Column(
        modifier = Modifier.padding(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // The three states the selector can be in, so a golden shows the accent moving between them.
        StoaStyleSelector(useThreeD = false, isCustomSelected = false, onFlat = {}, onThreeD = {}, onCustom = {})
        StoaStyleSelector(useThreeD = true, isCustomSelected = false, onFlat = {}, onThreeD = {}, onCustom = {})
        StoaStyleSelector(useThreeD = false, isCustomSelected = true, onFlat = {}, onThreeD = {}, onCustom = {})
    }
}

@PreviewsDayNight
@Composable
internal fun StoaAvatarPreviewStatesPreview() = ElementPreview {
    Row(
        modifier = Modifier.padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // No emoji picked: the letter bubble derived from the room name.
        StoaAvatarPreview(emojiCodepoint = null, emojiUseThreeD = false, customUri = null, roomName = "Stoa")
        // A picked emoji, both variants.
        StoaAvatarPreview(emojiCodepoint = "1f353", emojiUseThreeD = false, customUri = null, roomName = "Stoa")
        StoaAvatarPreview(emojiCodepoint = "1f353", emojiUseThreeD = true, customUri = null, roomName = "Stoa")
    }
}

@PreviewsDayNight
@Composable
internal fun StoaAvatarPickerRowsPreview() = ElementPreview {
    Column(
        modifier = Modifier.padding(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        StoaLetterBubbleCell(useThreeD = false, roomName = "Capekong", isSelected = true, onClick = {})
        StoaEmojiGrid(
            useThreeD = false,
            emojis = StoaEmojiCatalog.CATEGORIES.first().emojis,
            selectedCodepoint = "1f353",
            onEmojiSelected = {},
        )
    }
}
