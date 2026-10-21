/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.topbars

import androidx.compose.animation.core.InfiniteRepeatableSpec
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.features.messages.impl.MessagesMenuActions
import io.element.android.features.messages.impl.R
import io.element.android.features.messages.impl.SharedHistoryIcon
import io.element.android.features.messages.impl.typing.TypingNotificationState
import io.element.android.features.messages.impl.typing.TypingRoomMember
import io.element.android.features.messages.impl.typing.aTypingNotificationState
import io.element.android.features.messages.impl.typing.aTypingRoomMember
import io.element.android.features.roomcall.api.RoomCallState
import io.element.android.features.roomcall.api.aStandByCallState
import io.element.android.features.roomcall.api.anOngoingCallState
import io.element.android.libraries.designsystem.components.avatar.Avatar
import io.element.android.libraries.designsystem.components.avatar.AvatarData
import io.element.android.libraries.designsystem.components.avatar.AvatarSize
import io.element.android.libraries.designsystem.components.avatar.AvatarType
import io.element.android.libraries.designsystem.components.avatar.anAvatarData
import io.element.android.libraries.designsystem.components.button.BackButton
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.preview.ROOM_NAME
import io.element.android.libraries.designsystem.theme.components.HorizontalDivider
import io.element.android.libraries.designsystem.theme.components.Icon
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.designsystem.theme.components.TopAppBar
import io.element.android.libraries.matrix.api.encryption.identity.IdentityState
import io.element.android.libraries.matrix.api.user.DisplayedStatus
import io.element.android.libraries.matrix.ui.components.DisplayNameWithStatus
import io.element.android.libraries.matrix.ui.components.aMatrixUserList
import io.element.android.libraries.matrix.ui.model.getAvatarData
import io.element.android.libraries.testtags.TestTags
import io.element.android.libraries.testtags.testTag
import io.element.android.libraries.ui.strings.CommonStrings
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

@Composable
internal fun MessagesViewTopBar(
    roomName: String?,
    roomAvatar: AvatarData,
    isTombstoned: Boolean,
    heroes: ImmutableList<AvatarData>,
    dmUserIdentityState: IdentityState?,
    sharedHistoryIcon: SharedHistoryIcon,
    isRoomEncrypted: Boolean?,
    typingNotificationState: TypingNotificationState,
    dmUserStatus: DisplayedStatus?,
    onRoomDetailsClick: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    menuActions: @Composable RowScope.() -> Unit,
) {
    TopAppBar(
        modifier = modifier.padding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal).asPaddingValues()),
        navigationIcon = {
            BackButton(onClick = onBackClick)
        },
        title = {
            val roundedCornerShape = RoundedCornerShape(8.dp)
            Row(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(roundedCornerShape)
                    .clickable { onRoomDetailsClick() }
                    .semantics { heading() },
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val titleModifier = Modifier.weight(1f, fill = false)
                RoomAvatarAndNameRow(
                    roomName = roomName,
                    roomAvatar = roomAvatar,
                    isTombstoned = isTombstoned,
                    heroes = heroes,
                    dmUserStatus = dmUserStatus,
                    isRoomEncrypted = isRoomEncrypted,
                    typingNotificationState = typingNotificationState,
                    modifier = titleModifier
                )

                val iconModifier = Modifier.size(16.dp)

                when (dmUserIdentityState) {
                    IdentityState.Verified -> {
                        Icon(
                            modifier = iconModifier,
                            imageVector = CompoundIcons.Verified(),
                            tint = ElementTheme.colors.iconSuccessPrimary,
                            contentDescription = null,
                        )
                    }
                    IdentityState.VerificationViolation -> {
                        Icon(
                            modifier = iconModifier,
                            imageVector = CompoundIcons.ErrorSolid(),
                            tint = ElementTheme.colors.iconCriticalPrimary,
                            contentDescription = null,
                        )
                    }
                    else -> Unit
                }

                when (sharedHistoryIcon) {
                    SharedHistoryIcon.NONE -> Unit
                    SharedHistoryIcon.SHARED -> Icon(
                        modifier = iconModifier,
                        imageVector = CompoundIcons.History(),
                        tint = ElementTheme.colors.iconInfoPrimary,
                        contentDescription = stringResource(CommonStrings.common_shared_history),
                    )
                    SharedHistoryIcon.WORLD_READABLE -> Icon(
                        modifier = iconModifier,
                        imageVector = CompoundIcons.UserProfileSolid(),
                        tint = ElementTheme.colors.iconInfoPrimary,
                        contentDescription = stringResource(CommonStrings.common_world_readable_history),
                    )
                }
            }
        },
        actions = menuActions,
        windowInsets = WindowInsets(0.dp)
    )
}

@Composable
private fun RoomAvatarAndNameRow(
    roomName: String?,
    roomAvatar: AvatarData,
    heroes: ImmutableList<AvatarData>,
    isTombstoned: Boolean,
    dmUserStatus: DisplayedStatus?,
    isRoomEncrypted: Boolean?,
    typingNotificationState: TypingNotificationState,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        RoomAvatarWithEncryptionBadge(
            roomAvatar = roomAvatar,
            heroes = heroes,
            isTombstoned = isTombstoned,
            isRoomEncrypted = isRoomEncrypted,
        )
        Column(modifier = Modifier.padding(start = 8.dp)) {
            DisplayNameWithStatus(
                name = roomName ?: stringResource(CommonStrings.common_no_room_name),
                status = dmUserStatus,
                style = ElementTheme.typography.fontBodyLgMedium,
                nameColor = ElementTheme.colors.textPrimary,
                nameFontStyle = FontStyle.Italic.takeIf { roomName == null },
            )
            TypingSubtitle(state = typingNotificationState)
        }
    }
}

@Composable
private fun RoomAvatarWithEncryptionBadge(
    roomAvatar: AvatarData,
    heroes: ImmutableList<AvatarData>,
    isTombstoned: Boolean,
    isRoomEncrypted: Boolean?,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        Avatar(
            avatarData = roomAvatar,
            avatarType = AvatarType.Room(
                heroes = heroes,
                isTombstoned = isTombstoned,
            ),
        )
        if (isRoomEncrypted != null) {
            RoomEncryptionBadge(
                isRoomEncrypted = isRoomEncrypted,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = (-2).dp, y = (-2).dp),
            )
        }
    }
}

@Composable
private fun RoomEncryptionBadge(
    isRoomEncrypted: Boolean,
    modifier: Modifier = Modifier,
) {
    // Fixed, theme-independent colours (palette §7): the padlock does not follow the accent or the
    // selected theme — only the light/dark mode picks the variant. The glyph reflects the state.
    val isLight = ElementTheme.colors.isLight
    val discColor: Color
    val glyphColor: Color
    val glyph: ImageVector
    val description: String
    if (isRoomEncrypted) {
        discColor = if (isLight) Color(0xFFE2F7EE) else Color(0xFF0E2E23)
        glyphColor = if (isLight) Color(0xFF1E6B52) else Color(0xFFB7EFDA)
        glyph = CompoundIcons.Lock()
        description = stringResource(CommonStrings.common_encrypted)
    } else {
        discColor = if (isLight) Color(0xFFFBE6D8) else Color(0xFF3A1C0C)
        glyphColor = if (isLight) Color(0xFF7A3A16) else Color(0xFFF0B894)
        glyph = CompoundIcons.LockOff()
        description = stringResource(CommonStrings.common_not_encrypted)
    }
    Box(
        modifier = modifier
            .size(16.dp)
            .border(2.dp, ElementTheme.colors.bgCanvasDefault, CircleShape)
            .background(discColor, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            modifier = Modifier.size(11.dp),
            imageVector = glyph,
            tint = glyphColor,
            contentDescription = description,
        )
    }
}

@Composable
private fun TypingSubtitle(
    state: TypingNotificationState,
    modifier: Modifier = Modifier,
) {
    // fontBodySmRegular lineHeight, converted at the current density/font scale so the slot grows
    // exactly as the text would under user font-scale settings, and stays constant empty or full.
    val subtitleSlotHeight = with(LocalDensity.current) { 17.sp.toDp() }
    Box(
        modifier = modifier
            .height(subtitleSlotHeight)
            .testTag(TestTags.typingSubtitle),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (state.renderTypingNotifications && state.typingMembers.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = computeTypingNotificationText(state.typingMembers),
                    style = ElementTheme.typography.fontBodySmRegular,
                    color = ElementTheme.colors.textActionAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(4.dp))
                TypingDots()
            }
        }
    }
}

@Composable
private fun TypingDots() {
    val transition = rememberInfiniteTransition(label = "TypingDots")
    val alphas = (0..2).map { index ->
        transition.animateFloat(
            initialValue = 1f,
            targetValue = 1f,  // final keyframe below defines the frozen frame
            animationSpec = InfiniteRepeatableSpec(
                animation = keyframes {
                    durationMillis = 1_200
                    1f at 0
                    0.3f at 360
                    1f at 720
                },
                repeatMode = RepeatMode.Restart,
                initialStartOffset = StartOffset(offsetMillis = index * 400),
            ),
            label = "TypingDot${index}Alpha",
        )
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier
            // Decoration only: the dots carry no semantics of their own, so there is nothing for
            // TalkBack to announce — the subtitle text (with names) is the state carrier.
            .testTag(TestTags.typingDots),
    ) {
        alphas.forEach { alpha ->
            Box(
                Modifier
                    .size(4.dp)
                    .alpha(alpha.value)
                    .background(ElementTheme.colors.iconAccentTertiary, CircleShape),
            )
        }
    }
}

@Composable
private fun computeTypingNotificationText(typingMembers: ImmutableList<TypingRoomMember>): AnnotatedString {
    // Remember the last value to avoid empty typing messages while animating
    var result by remember { mutableStateOf(AnnotatedString("")) }
    if (typingMembers.isNotEmpty()) {
        val names = when (typingMembers.size) {
            0 -> "" // Cannot happen
            1 -> typingMembers[0].disambiguatedDisplayName
            2 -> stringResource(
                id = R.string.screen_room_typing_two_members,
                typingMembers[0].disambiguatedDisplayName,
                typingMembers[1].disambiguatedDisplayName,
            )
            else -> pluralStringResource(
                id = R.plurals.screen_room_typing_many_members,
                count = typingMembers.size - 2,
                typingMembers[0].disambiguatedDisplayName,
                typingMembers[1].disambiguatedDisplayName,
                typingMembers.size - 2,
            )
        }
        // Get the translated string with a fake pattern
        val tmpString = pluralStringResource(
            id = R.plurals.screen_room_typing_notification,
            count = typingMembers.size,
            "<>",
        )
        // Split the string in 3 parts
        val parts = tmpString.split("<>")
        // And rebuild the string with the names
        result = buildAnnotatedString {
            append(parts[0])
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                append(names)
            }
            append(parts[1])
        }
    }
    return result
}

@PreviewsDayNight
@Composable
internal fun MessagesViewTopBarPreview() = ElementPreview {
    @Composable
    fun AMessagesViewTopBar(
        roomName: String? = ROOM_NAME,
        roomAvatar: AvatarData = anAvatarData(
            name = ROOM_NAME,
            size = AvatarSize.TimelineRoom,
        ),
        isTombstoned: Boolean = false,
        heroes: ImmutableList<AvatarData> = persistentListOf(),
        roomCallState: RoomCallState = RoomCallState.Unavailable,
        dmUserIdentityState: IdentityState? = null,
        sharedHistoryIcon: SharedHistoryIcon = SharedHistoryIcon.NONE,
        isRoomEncrypted: Boolean? = null,
        typingNotificationState: TypingNotificationState = aTypingNotificationState(),
        dmUserStatus: DisplayedStatus? = null,
        displayThreads: Boolean = false,
    ) = MessagesViewTopBar(
        roomName = roomName,
        roomAvatar = roomAvatar,
        isTombstoned = isTombstoned,
        heroes = heroes,
        dmUserIdentityState = dmUserIdentityState,
        sharedHistoryIcon = sharedHistoryIcon,
        isRoomEncrypted = isRoomEncrypted,
        typingNotificationState = typingNotificationState,
        dmUserStatus = dmUserStatus,
        onRoomDetailsClick = {},
        onBackClick = {},
        menuActions = {
            MessagesMenuActions(
                roomCallState = roomCallState,
                displayThreads = displayThreads,
                onJoinCallClick = {},
                onThreadsListClick = {},
            )
        }
    )
    Column {
        AMessagesViewTopBar()
        HorizontalDivider()
        AMessagesViewTopBar(
            heroes = aMatrixUserList().map { it.getAvatarData(AvatarSize.TimelineRoom) }.toImmutableList(),
            roomCallState = anOngoingCallState(),
        )
        HorizontalDivider()
        AMessagesViewTopBar(
            roomName = null,
            roomCallState = anOngoingCallState(canJoinCall = false),
        )
        HorizontalDivider()
        AMessagesViewTopBar(
            roomName = "A DM with a very very very long name",
            roomAvatar = anAvatarData(
                size = AvatarSize.TimelineRoom,
                url = "https://some-avatar.jpg"
            ),
            roomCallState = aStandByCallState(canStartCall = false),
            dmUserIdentityState = IdentityState.Verified
        )
        HorizontalDivider()
        AMessagesViewTopBar(
            roomName = "A DM with a very very very long name",
            isTombstoned = true,
            dmUserIdentityState = IdentityState.VerificationViolation
        )
        HorizontalDivider()
        AMessagesViewTopBar(
            roomName = "A DM with shared history",
            dmUserIdentityState = IdentityState.Verified,
            sharedHistoryIcon = SharedHistoryIcon.SHARED,
        )
        HorizontalDivider()
        AMessagesViewTopBar(
            roomName = "A room with world_readable history",
            sharedHistoryIcon = SharedHistoryIcon.WORLD_READABLE,
        )
        HorizontalDivider()
        AMessagesViewTopBar(
            displayThreads = true,
        )
        HorizontalDivider()
        AMessagesViewTopBar(
            roomName = "A DM with a very very very long name",
            dmUserIdentityState = IdentityState.Verified,
            dmUserStatus = DisplayedStatus.InCall(0L)
        )
        HorizontalDivider()
        AMessagesViewTopBar(
            roomName = "An unencrypted room",
            isRoomEncrypted = false,
        )
        HorizontalDivider()
        AMessagesViewTopBar(
            roomName = "A room",
            typingNotificationState = aTypingNotificationState(
                typingMembers = listOf(aTypingRoomMember(disambiguatedDisplayName = "Bea")),
            ),
        )
        HorizontalDivider()
        AMessagesViewTopBar(
            roomName = "A room",
            typingNotificationState = aTypingNotificationState(
                typingMembers = listOf(
                    aTypingRoomMember(disambiguatedDisplayName = "Bea"),
                    aTypingRoomMember(disambiguatedDisplayName = "Sam"),
                ),
            ),
        )
        HorizontalDivider()
        AMessagesViewTopBar(
            roomName = "A room",
            typingNotificationState = aTypingNotificationState(
                typingMembers = listOf(
                    aTypingRoomMember(disambiguatedDisplayName = "Bea"),
                    aTypingRoomMember(disambiguatedDisplayName = "Sam"),
                    aTypingRoomMember(disambiguatedDisplayName = "Charlie"),
                ),
            ),
        )
        HorizontalDivider()
        AMessagesViewTopBar(
            roomName = "A room",
            typingNotificationState = aTypingNotificationState(
                typingMembers = listOf(
                    aTypingRoomMember(
                        disambiguatedDisplayName = "A member with a very long display name which should be truncated",
                    ),
                ),
            ),
        )
        HorizontalDivider()
        AMessagesViewTopBar(
            roomName = "An unencrypted room with typing",
            isRoomEncrypted = false,
            typingNotificationState = aTypingNotificationState(
                typingMembers = listOf(aTypingRoomMember(disambiguatedDisplayName = "Bea")),
            ),
        )
        HorizontalDivider()
        AMessagesViewTopBar(
            roomName = "Bea",
            isRoomEncrypted = false,
            typingNotificationState = aTypingNotificationState(
                typingMembers = listOf(aTypingRoomMember(disambiguatedDisplayName = "Bea")),
            ),
        )
        HorizontalDivider()
        AMessagesViewTopBar(
            roomName = "An encrypted room",
            isRoomEncrypted = true,
        )
    }
}
