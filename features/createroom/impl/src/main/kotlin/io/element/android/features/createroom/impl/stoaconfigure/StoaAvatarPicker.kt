/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.createroom.impl.stoaconfigure

import android.graphics.BitmapFactory
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.element.android.compound.theme.ElementTheme
import io.element.android.features.createroom.impl.R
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
    stickyHeader(key = "default-header") {
        ListSectionHeader(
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
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null, assetPath) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open(assetPath).use { stream ->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()
                }
            }.getOrNull()
        }
    }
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
                bitmap = bitmap!!,
                contentDescription = null,
                modifier = Modifier.fillMaxWidth(),
                contentScale = ContentScale.Fit,
            )
        }
    }
}
