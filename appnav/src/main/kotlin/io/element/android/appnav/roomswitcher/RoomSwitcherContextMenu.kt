/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.appnav.roomswitcher

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewParameter
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.features.home.api.model.RoomListRoomSummary
import io.element.android.libraries.designsystem.components.list.ListItemContent
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.theme.components.IconSource
import io.element.android.libraries.designsystem.theme.components.ListItem
import io.element.android.libraries.designsystem.theme.components.ListItemStyle
import io.element.android.libraries.designsystem.theme.components.ModalBottomSheet
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.matrix.api.room.RoomNotificationMode
import io.element.android.libraries.ui.strings.CommonStrings

/**
 * The long-press hold-menu on a rail/sidebar tile. Four items, each with an icon: Pin, Edit room,
 * Mute, and Delete (or Leave when the user cannot kick). The state carries the room summary (which
 * already exposes the favourite and mute flags) plus the two permission bits resolved from the
 * room's power levels before the menu opens.
 *
 * The [room] field is the summary captured at open time. Because Pin and Mute mutate the room, the
 * menu must not render or toggle off that stale snapshot — it must resolve the room's *live*
 * summary from the rail's source each time it composes. See [withLiveRoom].
 */
data class RoomSwitcherContextMenuState(
    val room: RoomListRoomSummary,
    val canEdit: Boolean,
    val canDelete: Boolean,
) {
    val isPinned: Boolean get() = room.isFavorite
    val isMuted: Boolean get() = room.userDefinedNotificationMode == RoomNotificationMode.MUTE

    /**
     * Returns this state with [room] replaced by the matching live summary from [liveRooms], so
     * the menu's Pin/Mute labels and its toggle actions read the room's current state instead of
     * the open-time snapshot. When no matching live summary is found (the room dropped out of the
     * cluster), the snapshot is kept so the menu still renders.
     */
    fun withLiveRoom(liveRooms: List<RoomListRoomSummary>): RoomSwitcherContextMenuState =
        copy(room = liveRooms.firstOrNull { it.roomId == room.roomId } ?: room)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomSwitcherContextMenu(
    state: RoomSwitcherContextMenuState,
    onDismiss: () -> Unit,
    onPinClick: () -> Unit,
    onEditClick: () -> Unit,
    onMuteClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        scrollable = false,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            ListItem(
                content = {
                    Text(
                        text = stringResource(
                            if (state.isPinned) CommonStrings.action_unpin else CommonStrings.action_pin
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                },
                onClick = onPinClick,
                leadingContent = ListItemContent.Icon(
                    iconSource = IconSource.Vector(
                        if (state.isPinned) CompoundIcons.PinSolid() else CompoundIcons.Pin()
                    )
                ),
            )
            ListItem(
                content = {
                    Text(
                        text = stringResource(io.element.android.appnav.R.string.screen_room_switcher_menu_edit),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                },
                onClick = onEditClick,
                enabled = state.canEdit,
                leadingContent = ListItemContent.Icon(
                    iconSource = IconSource.Vector(CompoundIcons.Edit())
                ),
            )
            ListItem(
                content = {
                    Text(
                        text = stringResource(
                            if (state.isMuted) CommonStrings.common_unmute else CommonStrings.common_mute
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                },
                onClick = onMuteClick,
                leadingContent = ListItemContent.Icon(
                    iconSource = IconSource.Vector(
                        vector = if (state.isMuted) CompoundIcons.NotificationsOff() else CompoundIcons.Notifications(),
                        contentDescription = if (state.isMuted) stringResource(CommonStrings.a11y_notifications_muted) else null,
                    )
                ),
            )
            ListItem(
                content = {
                    Text(
                        text = stringResource(
                            if (state.canDelete) CommonStrings.action_delete else CommonStrings.action_leave
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                },
                onClick = onDeleteClick,
                leadingContent = ListItemContent.Icon(
                    iconSource = IconSource.Vector(
                        if (state.canDelete) CompoundIcons.Delete() else CompoundIcons.Leave()
                    )
                ),
                style = ListItemStyle.Destructive,
            )
        }
    }
}

@PreviewsDayNight
@Composable
internal fun RoomSwitcherContextMenuPreview(
    @PreviewParameter(RoomSwitcherContextMenuPreviewParam::class) state: RoomSwitcherContextMenuState,
) = ElementPreview {
    RoomSwitcherContextMenu(
        state = state,
        onDismiss = {},
        onPinClick = {},
        onEditClick = {},
        onMuteClick = {},
        onDeleteClick = {},
    )
}
