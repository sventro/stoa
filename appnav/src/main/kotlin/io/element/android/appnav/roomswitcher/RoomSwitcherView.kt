/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.appnav.roomswitcher

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.element.android.appnav.R
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.features.home.api.model.RoomListRoomSummary
import io.element.android.libraries.designsystem.atomic.atoms.UnreadIndicatorAtom
import io.element.android.libraries.designsystem.components.avatar.Avatar
import io.element.android.libraries.designsystem.components.avatar.AvatarType
import io.element.android.libraries.designsystem.theme.components.Icon
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.designsystem.theme.unreadIndicator
import io.element.android.libraries.designsystem.utils.hasCompactWidthWindowSize
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.room.RoomNotificationMode
import io.element.android.libraries.ui.strings.CommonStrings
import kotlinx.collections.immutable.ImmutableList

/** Width of the collapsed, avatar-only rail shown on compact-width windows (phones). */
internal val RailWidth = 64.dp

/** Width of the expanded, named sidebar shown on medium-width windows and wider (tablets). */
internal val SidebarWidth = 300.dp

/** Corner radius of the floating rail/sidebar pill. */
private val PillShape = RoundedCornerShape(20.dp)

/**
 * Uniform spacing S: the pill keeps S of breathing room on all sides (below the room top bar,
 * above the composer, from the left screen edge), and the timeline keeps S between itself and the
 * pill's right edge.
 */
internal val PillSpacing = 4.dp

/**
 * A persistent room-switcher rendered alongside the room content. It lists the two-member DMs
 * sharing the current room's hero set ("topics with this bot").
 *
 * It is anchored inside the timeline's container, so it floats between the room's top bar and the
 * message composer and is sized by the vertical space that container has — it shrinks dynamically
 * when the soft keyboard opens, with the LazyColumn scrolling within whatever height remains. On
 * compact-width windows it is a slim avatar rail; at medium width and wider it expands to a named
 * sidebar. It renders nothing when the cluster is empty.
 */
@Composable
internal fun RoomSwitcherOverlay(
    state: RoomSwitcherState,
    selectedRoomId: RoomId?,
    onRoomClick: (RoomListRoomSummary) -> Unit,
    onRoomLongClick: (RoomListRoomSummary) -> Unit,
    onNewRoomClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state.rooms.isEmpty()) return
    val isCompact = hasCompactWidthWindowSize()
    Box(
        modifier = modifier
            // Uniform breathing room on all sides of the pill: below the room top bar, above the
            // composer, and from the left screen edge.
            .padding(PillSpacing)
            .fillMaxHeight()
            .width(if (isCompact) RailWidth else SidebarWidth)
            .shadow(elevation = 6.dp, shape = PillShape)
            .background(ElementTheme.colors.bgSubtlePrimary, PillShape)
            .clip(PillShape)
            .semantics { contentDescription = "Room switcher" },
    ) {
        if (isCompact) {
            RoomSwitcherRail(
                state = state,
                selectedRoomId = selectedRoomId,
                onRoomClick = onRoomClick,
                onRoomLongClick = onRoomLongClick,
                onNewRoomClick = onNewRoomClick,
            )
        } else {
            RoomSwitcherSidebar(
                state = state,
                selectedRoomId = selectedRoomId,
                onRoomClick = onRoomClick,
                onRoomLongClick = onRoomLongClick,
                onNewRoomClick = onNewRoomClick,
            )
        }
    }
}

@Composable
private fun RoomSwitcherRail(
    state: RoomSwitcherState,
    selectedRoomId: RoomId?,
    onRoomClick: (RoomListRoomSummary) -> Unit,
    onRoomLongClick: (RoomListRoomSummary) -> Unit,
    onNewRoomClick: () -> Unit,
) {
    val listState = rememberLazyListState()
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 4.dp),
    ) {
        item(key = "new-room") {
            RailNewRoomTile(onClick = onNewRoomClick)
        }
        items(
            count = state.rooms.size,
            key = { index -> state.rooms[index].roomId.value },
        ) { index ->
            val room = state.rooms[index]
            RailAvatar(
                room = room,
                isSelected = room.roomId == selectedRoomId,
                onClick = { onRoomClick(room) },
                onLongClick = { onRoomLongClick(room) },
            )
        }
    }
}

/** The pinned "+" tile at the top of the compact rail: opens the new-room flow. */
@Composable
private fun RailNewRoomTile(onClick: () -> Unit) {
    val label = stringResource(R.string.a11y_new_room)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
                .size(44.dp)
                .background(color = ElementTheme.colors.bgSubtleSecondary, shape = RoundedCornerShape(percent = 50)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = CompoundIcons.Plus(),
                contentDescription = label,
            )
        }
        Text(
            text = label,
            style = ElementTheme.typography.fontBodySmMedium,
            color = ElementTheme.colors.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(horizontal = 6.dp, vertical = 2.dp)
                .fillMaxWidth(),
        )
    }
}

@Composable
private fun RailAvatar(
    room: RoomListRoomSummary,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val selectionBarColor = ElementTheme.colors.textActionAccent
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isSelected) {
                    // The selection bar drawn in the tile's own coordinate space: exactly as tall
                    // as the tile's real measured size, flush left, fully rounded ends. No
                    // separate coordinates (cannot drift), no constrained child (cannot collapse).
                    // Same token as the selected label, so bar and text stay identical under any
                    // future accent-colour setting.
                    Modifier.drawBehind {
                        drawRoundRect(
                            color = selectionBarColor,
                            topLeft = Offset(x = 0f, y = 0f),
                            size = Size(width = 3.dp.toPx(), height = size.height),
                            cornerRadius = CornerRadius(x = 1.5.dp.toPx(), y = 1.5.dp.toPx()),
                        )
                    }
                } else {
                    Modifier
                }
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
                indication = ripple(),
                interactionSource = remember { MutableInteractionSource() },
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            Avatar(
                avatarData = room.avatarData,
                avatarType = AvatarType.Room(
                    heroes = room.heroes,
                    isTombstoned = room.isTombstoned,
                ),
                modifier = Modifier
                    .padding(top = 6.dp)
                    .size(44.dp)
                    .then(
                        if (isSelected) {
                            Modifier.background(
                                color = ElementTheme.colors.bgAccentSelected,
                                shape = RoundedCornerShape(percent = 50),
                            )
                        } else {
                            Modifier
                        }
                    ),
            )
            RoomStateIndicators(room = room)
            if (room.hasNewContent) {
                UnreadIndicatorAtom(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(14.dp),
                    count = railUnreadCount(room),
                    color = if (railIsHighlighted(room)) {
                        ElementTheme.colors.unreadIndicator
                    } else {
                        ElementTheme.colors.iconQuaternary
                    },
                )
            }
        }
        Text(
            text = room.name ?: room.roomId.value,
            style = ElementTheme.typography.fontBodySmMedium,
            color = if (isSelected) ElementTheme.colors.textActionAccent else ElementTheme.colors.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(horizontal = 6.dp, vertical = 2.dp)
                .fillMaxWidth(),
        )
    }
}

/**
 * Whether the rail tile should show a highlighted unread badge. Mirrors [RoomListRoomSummary.isHighlighted]
 * semantics without recomputing from the raw fields.
 */
private fun railIsHighlighted(room: RoomListRoomSummary): Boolean = room.isHighlighted

/**
 * Computes the unread count shown on a rail avatar, mirroring the room list's badge rule
 * (RoomSummaryRow.unreadIndicatorCount) but always showing a dot rather than a number, since the
 * collapsed rail has no room for digits. Returns null when there is nothing to show.
 */
internal fun railUnreadCount(room: RoomListRoomSummary): Long? {
    val isMuted = room.userDefinedNotificationMode == RoomNotificationMode.MUTE
    return when {
        !isMuted && room.numberOfUnreadNotifications > 0 -> 0
        room.numberOfUnreadMessages > 0 -> 0
        room.isMarkedUnread -> 0
        else -> null
    }
}

/**
 * The pin/mute status marks overlaid on a rail tile's avatar: a small pin glyph in the top-left
 * corner when the room is favourited, and a bell-off glyph in the bottom-left corner when muted.
 * Both are decorative status indicators — not interactive — shown only when the state is on, in the
 * secondary icon colour.
 */
@Composable
private fun BoxScope.RoomStateIndicators(room: RoomListRoomSummary) {
    if (room.isFavorite) {
        Icon(
            imageVector = CompoundIcons.PinSolid(),
            contentDescription = stringResource(CommonStrings.common_favourited),
            modifier = Modifier
                .align(Alignment.TopStart)
                .size(12.dp),
            tint = ElementTheme.colors.iconSecondary,
        )
    }
    if (room.userDefinedNotificationMode == RoomNotificationMode.MUTE) {
        Icon(
            imageVector = CompoundIcons.NotificationsOff(),
            contentDescription = stringResource(CommonStrings.a11y_notifications_muted),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .size(12.dp),
            tint = ElementTheme.colors.iconSecondary,
        )
    }
}

@Composable
private fun RoomSwitcherSidebar(
    state: RoomSwitcherState,
    selectedRoomId: RoomId?,
    onRoomClick: (RoomListRoomSummary) -> Unit,
    onRoomLongClick: (RoomListRoomSummary) -> Unit,
    onNewRoomClick: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxHeight(),
    ) {
        Text(
            text = stringResource(R.string.screen_room_switcher_title),
            style = ElementTheme.typography.fontHeadingMdBold,
            color = ElementTheme.colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        )
        Box {
            LazyColumn(
                modifier = Modifier.fillMaxHeight(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 4.dp),
            ) {
                item(key = "new-room") {
                    SidebarNewRoomRow(onClick = onNewRoomClick)
                }
                items(
                    count = state.rooms.size,
                    key = { index -> state.rooms[index].roomId.value },
                ) { index ->
                    val room = state.rooms[index]
                    SidebarRow(
                        room = room,
                        isSelected = room.roomId == selectedRoomId,
                        onClick = { onRoomClick(room) },
                        onLongClick = { onRoomLongClick(room) },
                    )
                }
            }
        }
    }
}

/** The pinned "+" row at the top of the expanded sidebar: opens the new-room flow. */
@Composable
private fun SidebarNewRoomRow(onClick: () -> Unit) {
    val label = stringResource(R.string.a11y_new_room)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(color = ElementTheme.colors.bgSubtleSecondary, shape = RoundedCornerShape(percent = 50)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = CompoundIcons.Plus(),
                contentDescription = label,
            )
        }
        Text(
            text = label,
            style = ElementTheme.typography.fontBodyMdMedium,
            color = ElementTheme.colors.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun SidebarRow(
    room: RoomListRoomSummary,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val selectionBarColor = ElementTheme.colors.textActionAccent
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .then(
                if (isSelected) {
                    // The selection bar drawn in the row's own coordinate space: exactly as tall
                    // as the row's real measured size, flush left, fully rounded ends. Same token
                    // as the selected label, so bar and text stay identical under any future
                    // accent-colour setting.
                    Modifier.drawBehind {
                        drawRoundRect(
                            color = selectionBarColor,
                            topLeft = Offset(x = 0f, y = 0f),
                            size = Size(width = 3.dp.toPx(), height = size.height),
                            cornerRadius = CornerRadius(x = 1.5.dp.toPx(), y = 1.5.dp.toPx()),
                        )
                    }
                } else {
                    Modifier
                }
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
                indication = ripple(),
                interactionSource = remember { MutableInteractionSource() }
            )
            .padding(horizontal = 16.dp)
            .then(
                if (isSelected) {
                    Modifier.background(ElementTheme.colors.bgAccentSelected)
                } else {
                    Modifier
                }
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box {
            Avatar(
                avatarData = room.avatarData,
                avatarType = AvatarType.Room(
                    heroes = room.heroes,
                    isTombstoned = room.isTombstoned,
                ),
            )
            RoomStateIndicators(room = room)
        }
        Text(
            text = room.name ?: room.roomId.value,
            style = ElementTheme.typography.fontBodyMdMedium,
            color = if (isSelected) ElementTheme.colors.textActionAccent else ElementTheme.colors.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        if (room.hasNewContent) {
            UnreadIndicatorAtom(
                count = railUnreadCount(room),
                color = if (room.isHighlighted) {
                    ElementTheme.colors.unreadIndicator
                } else {
                    ElementTheme.colors.iconQuaternary
                },
            )
        }
    }
}