/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2023-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import io.element.android.compound.theme.ElementTheme
import android.content.ClipData
import android.widget.Toast
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.features.location.api.LiveLocationSharingBanner
import io.element.android.features.messages.api.timeline.voicemessages.composer.VoiceMessageComposerEvent
import io.element.android.features.messages.impl.actionlist.ActionListEvent
import io.element.android.features.messages.impl.actionlist.ActionListView
import io.element.android.features.messages.impl.actionlist.model.TimelineItemAction
import io.element.android.features.messages.impl.crypto.identity.IdentityChangeStateView
import io.element.android.features.messages.impl.link.LinkEvent
import io.element.android.features.messages.impl.link.LinkView
import io.element.android.features.messages.impl.messagecomposer.AttachmentsBottomSheet
import io.element.android.features.messages.impl.messagecomposer.DisabledComposerView
import io.element.android.features.messages.impl.messagecomposer.MessageComposerEvent
import io.element.android.features.messages.impl.messagecomposer.MessageComposerView
import io.element.android.features.messages.impl.messagecomposer.aMessageComposerState
import io.element.android.features.messages.impl.messagecomposer.suggestions.SuggestionsPickerView
import io.element.android.features.messages.impl.pinned.banner.PinnedMessagesBannerState
import io.element.android.features.messages.impl.pinned.banner.PinnedMessagesBannerView
import io.element.android.features.messages.impl.pinned.banner.PinnedMessagesBannerViewDefaults
import io.element.android.features.messages.impl.timeline.FOCUS_ON_PINNED_EVENT_DEBOUNCE_DURATION_IN_MILLIS
import io.element.android.features.messages.impl.timeline.TimelineEvent
import io.element.android.features.messages.impl.timeline.TimelineView
import io.element.android.features.messages.impl.timeline.aGroupedEvents
import io.element.android.features.messages.impl.timeline.aTimelineItemDaySeparator
import io.element.android.features.messages.impl.timeline.aTimelineItemEvent
import io.element.android.features.messages.impl.timeline.aTimelineState
import io.element.android.features.messages.impl.timeline.components.CallMenuItem
import io.element.android.features.messages.impl.timeline.components.customreaction.CustomReactionEvent
import io.element.android.features.messages.impl.timeline.components.reactionsummary.ReactionSummaryEvent
import io.element.android.features.messages.impl.timeline.components.reactionsummary.ReactionSummaryView
import io.element.android.features.messages.impl.timeline.components.receipt.bottomsheet.ReadReceiptBottomSheet
import io.element.android.features.messages.impl.timeline.components.receipt.bottomsheet.ReadReceiptBottomSheetEvent
import io.element.android.features.messages.impl.timeline.model.TimelineItem
import io.element.android.features.messages.impl.timeline.model.TimelineItemGroupPosition
import io.element.android.features.messages.impl.timeline.model.event.aTimelineItemStateEventContent
import io.element.android.features.messages.impl.timeline.model.event.aTimelineItemTextContent
import io.element.android.features.messages.impl.timeline.sendfailure.SendFailureDialogView
import io.element.android.features.messages.impl.topbars.MessagesViewTopBar
import io.element.android.features.messages.impl.topbars.ThreadTopBar
import io.element.android.features.messages.impl.voicemessages.composer.VoiceMessagePermissionRationaleDialog
import io.element.android.features.messages.impl.voicemessages.composer.VoiceMessageSendingFailedDialog
import io.element.android.features.roomcall.api.RoomCallState
import androidx.compose.ui.zIndex
import io.element.android.features.messages.impl.search.RoomSearchEvent
import io.element.android.features.messages.impl.search.RoomSearchState
import io.element.android.features.messages.impl.search.RoomSearchView
import io.element.android.libraries.androidutils.ui.hideKeyboard
import io.element.android.libraries.designsystem.atomic.molecules.ComposerAlertMolecule
import io.element.android.libraries.designsystem.components.ExpandableBottomSheetLayout
import io.element.android.libraries.designsystem.components.ExpandableBottomSheetLayoutState
import io.element.android.libraries.designsystem.components.dialogs.ConfirmationDialog
import io.element.android.libraries.designsystem.components.dialogs.TextFieldDialog
import io.element.android.libraries.designsystem.components.rememberExpandableBottomSheetLayoutState
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.text.toAnnotatedString
import io.element.android.libraries.designsystem.text.toDp
import io.element.android.libraries.designsystem.theme.components.BottomSheetDragHandle
import io.element.android.libraries.designsystem.theme.components.Icon
import io.element.android.libraries.designsystem.theme.components.IconButton
import io.element.android.libraries.designsystem.theme.components.Scaffold
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.designsystem.utils.HideKeyboardWhenDisposed
import io.element.android.libraries.designsystem.utils.KeepScreenOn
import io.element.android.libraries.designsystem.utils.OnLifecycleEvent
import io.element.android.libraries.designsystem.utils.scaffoldScrollableContentInsets
import io.element.android.libraries.designsystem.utils.snackbar.SnackbarHost
import io.element.android.libraries.designsystem.utils.snackbar.rememberSnackbarHostState
import io.element.android.libraries.matrix.api.core.EventId
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.UserId
import io.element.android.libraries.matrix.api.encryption.identity.IdentityState
import io.element.android.libraries.matrix.api.room.tombstone.SuccessorRoom
import io.element.android.libraries.matrix.api.timeline.Timeline
import io.element.android.libraries.matrix.api.timeline.item.event.LocalEventSendState
import io.element.android.features.messages.impl.timeline.model.event.TimelineItemTextBasedContent
import io.element.android.libraries.matrix.api.user.MatrixUser
import io.element.android.libraries.matrix.ui.media.contentvalidation.ContentValidationValue
import io.element.android.libraries.matrix.ui.media.contentvalidation.LocalEventContentValidationState
import io.element.android.libraries.textcomposer.model.TextEditorState
import io.element.android.libraries.textcomposer.model.aTextEditorStateMarkdown
import io.element.android.libraries.ui.common.layout.LocalRoomSwitcherSlot
import io.element.android.libraries.ui.strings.CommonStrings
import io.element.android.wysiwyg.link.Link
import kotlinx.collections.immutable.persistentListOf
import timber.log.Timber
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun MessagesView(
    state: MessagesState,
    onBackClick: () -> Unit,
    onRoomDetailsClick: () -> Unit,
    onEventContentClick: (isLive: Boolean, event: TimelineItem.Event) -> Boolean,
    onGalleryEventItemClick: (isLive: Boolean, event: TimelineItem.Event, index: Int) -> Boolean,
    onUserDataClick: (UserId) -> Unit,
    onLinkClick: (String, Boolean) -> Unit,
    onSendLocationClick: () -> Unit,
    onCreatePollClick: () -> Unit,
    onJoinCallClick: (isAudioCall: Boolean) -> Unit,
    onViewAllPinnedMessagesClick: () -> Unit,
    onThreadsListClick: () -> Unit,
    roomSearchState: RoomSearchState = RoomSearchState(),
    knockRequestsBannerView: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    forceJumpToBottomVisibility: Boolean = false,
    customReactionBottomSheet: @Composable () -> Unit,
) {
    val eventContentValidationState = LocalEventContentValidationState.current

    OnLifecycleEvent { _, event ->
        state.voiceMessageComposerState.eventSink(VoiceMessageComposerEvent.LifecycleEvent(event))
    }

    KeepScreenOn(state.voiceMessageComposerState.keepScreenOn)

    HideKeyboardWhenDisposed()

    val snackbarHostState = rememberSnackbarHostState(snackbarMessage = state.snackbarMessage)

    var maxComposerHeightPx by remember { mutableIntStateOf(120) }

    // This is needed because the composer is inside an AndroidView that can't be affected by the FocusManager in Compose
    val localView = LocalView.current

    fun hidingKeyboard(block: () -> Unit) {
        localView.hideKeyboard()
        block()
    }

    fun onContentClick(event: TimelineItem.Event) {
        Timber.v("onMessageClick= ${event.id}")
        val eventId = event.eventId
        if (eventId != null && eventContentValidationState[eventId].getCurrentOverallState() != ContentValidationValue.Valid) return

        // A quick tap on a text message opens the same action list a long press does: copy, reply,
        // forward, pin, delete, react. Other content types keep their own tap behaviour (opening an
        // image, a file, etc.), which is why this is gated on the content type rather than applied to
        // every event.
        // In selection mode a tap toggles the message instead of opening anything.
        if (state.timelineState.isSelectionMode) {
            if (eventId != null) {
                state.timelineState.eventSink(TimelineEvent.ToggleSelection(eventId))
            }
            return
        }

        if (event.content is TimelineItemTextBasedContent) {
            hidingKeyboard {
                state.actionListState.eventSink(
                    ActionListEvent.ComputeForMessage(
                        event = event,
                        userEventPermissions = state.userEventPermissions,
                    )
                )
            }
            return
        }

        val hideKeyboard = onEventContentClick(state.timelineState.isLive, event)
        if (hideKeyboard) {
            localView.hideKeyboard()
        }
    }

    fun onMessageLongClick(event: TimelineItem.Event) {
        Timber.v("OnMessageLongClicked= ${event.id}")
        // A still long press starts multi-select with this message selected; the action menu
        // moved to a single tap. Holding and dragging still falls through to text selection,
        // which the text composable handles itself.
        val eventId = event.eventId ?: return
        hidingKeyboard {
            state.timelineState.eventSink(TimelineEvent.ToggleSelection(eventId))
        }
    }

    fun onActionSelected(action: TimelineItemAction, event: TimelineItem.Event) {
        state.eventSink(MessagesEvent.HandleAction(action, event))
    }

    fun onEmojiReactionClick(emoji: String, event: TimelineItem.Event) {
        state.eventSink(MessagesEvent.ToggleReaction(emoji, event.eventOrTransactionId))
    }

    fun onEmojiReactionLongClick(emoji: String, event: TimelineItem.Event) {
        if (event.eventId == null) return
        state.reactionSummaryState.eventSink(ReactionSummaryEvent.ShowReactionSummary(event.eventId, event.reactionsState.reactions, emoji))
    }

    fun onMoreReactionsClick(event: TimelineItem.Event) {
        state.customReactionState.eventSink(CustomReactionEvent.ShowCustomReactionSheet(event))
    }

    val selectionContext = LocalContext.current
    val selectionClipboard = LocalClipboard.current
    val selectionScope = rememberCoroutineScope()
    fun copySelectedMessages() {
        val ids = state.timelineState.selectedEventIds
        // timelineItems is newest-first, so reverse before joining: a copied conversation should
        // read oldest to newest, the order it was written in.
        val text = state.timelineState.timelineItems
            .filterIsInstance<TimelineItem.Event>()
            .filter { it.eventId in ids }
            .reversed()
            .mapNotNull { (it.content as? TimelineItemTextBasedContent)?.body }
            .joinToString("\n\n")
        if (text.isBlank()) return
        selectionScope.launch {
            selectionClipboard.setClipEntry(ClipEntry(ClipData.newPlainText(null, text)))
            Toast.makeText(selectionContext, "Copied", Toast.LENGTH_SHORT).show()
        }
    }

    fun selectedEvents(): List<TimelineItem.Event> {
        val ids = state.timelineState.selectedEventIds
        return state.timelineState.timelineItems
            .filterIsInstance<TimelineItem.Event>()
            .filter { it.eventId in ids }
            .reversed()
    }

    fun clearSelection() {
        state.timelineState.eventSink(TimelineEvent.ClearSelection)
    }

    fun dispatchSelectionAction(action: TimelineItemAction) {
        // Forward and redact act on one event: the forwarding flow navigates to a single event and
        // the redaction confirmation holds one id. Batch versions need list-based flows, so for now
        // these are offered only while exactly one message is selected.
        val events = selectedEvents()
        if (events.size != 1) {
            Toast.makeText(selectionContext, "Select a single message for this action", Toast.LENGTH_SHORT).show()
            return
        }
        state.eventSink(MessagesEvent.HandleAction(action, events.first()))
        clearSelection()
    }

    val expandableState = rememberExpandableBottomSheetLayoutState()
    // The session flow's room-switcher slot: the outgoing room's settled composer height seeds
    // this room's bottom sheet so the timeline container's geometry holds across the switch.
    val roomSwitcherSlot = LocalRoomSwitcherSlot.current
    // The full-screen composer overlay is hoisted out of the Scaffold content slot (where it only
    // filled the timeline band) to this root Box, so it covers the whole window — timeline, top bar
    // and composer — as the last child, above everything else.
    Box(modifier = modifier.fillMaxSize()) {
        // Search covers everything while it is open; zIndex keeps it above the sheet and composer
        // without depending on child order in this Box.
        RoomSearchView(
            modifier = Modifier.zIndex(2f),
            state = roomSearchState,
            onResultClick = { eventId ->
                roomSearchState.eventSink(RoomSearchEvent.Hide)
                state.timelineState.eventSink(TimelineEvent.FocusOnEvent(eventId))
            },
        )

        ExpandableBottomSheetLayout(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .systemBarsPadding()
                .onSizeChanged { size ->
                    // Let the composer takes at max half of the available height.
                    // The value will be different if the soft keyboard is displayed
                    // or not.
                    maxComposerHeightPx = (size.height * 0.5f).toInt()
                },
            initialBottomContentHeightPx = roomSwitcherSlot?.composerHeightHintPx,
            onBottomContentHeightSettled = roomSwitcherSlot?.onComposerHeightSettled,
            content = {
                Scaffold(
                    contentWindowInsets = scaffoldScrollableContentInsets,
                    topBar = {
                        if (state.timelineState.isSelectionMode) {
                            SelectionTopBar(
                                count = state.timelineState.selectedEventIds.size,
                                canActOnOne = state.timelineState.selectedEventIds.size == 1,
                                onClose = { state.timelineState.eventSink(TimelineEvent.ClearSelection) },
                                onCopy = ::copySelectedMessages,
                                onForward = { dispatchSelectionAction(TimelineItemAction.Forward) },
                                onDelete = { dispatchSelectionAction(TimelineItemAction.Redact) },
                            )
                        } else if (state.timelineState.timelineMode is Timeline.Mode.Thread) {
                            ThreadTopBar(
                                roomName = state.roomName,
                                roomAvatarData = state.roomAvatar,
                                heroes = state.heroes,
                                isTombstoned = state.isTombstoned,
                                onBackClick = onBackClick,
                            )
                        } else {
                            MessagesViewTopBar(
                                roomName = state.roomName,
                                roomAvatar = state.roomAvatar,
                                isTombstoned = state.isTombstoned,
                                heroes = state.heroes,
                                dmUserIdentityState = state.dmUserVerificationState,
                                sharedHistoryIcon = state.topBarSharedHistoryIcon,
                                isRoomEncrypted = state.isRoomEncrypted,
                                typingNotificationState = state.typingNotificationState,
                                dmUserStatus = state.dmUserStatus,
                                onBackClick = { hidingKeyboard { onBackClick() } },
                                onRoomDetailsClick = { hidingKeyboard { onRoomDetailsClick() } },
                                menuActions = {
                                    MessagesMenuActions(
                                        displayThreads = state.timelineState.timelineMode !is Timeline.Mode.Thread && state.threads.hasThreads,
                                        roomCallState = state.roomCallState,
                                        onJoinCallClick = onJoinCallClick,
                                        onThreadsListClick = onThreadsListClick,
                                        onSearchClick = { roomSearchState.eventSink(RoomSearchEvent.Show) },
                                    )
                                }
                            )
                        }
                    },
                    content = { padding ->
                        Box(
                            modifier = Modifier
                                .padding(padding)
                                .consumeWindowInsets(padding)
                        ) {
                            MessagesViewContent(
                                state = state,
                                onContentClick = ::onContentClick,
                                onGalleryItemClick = { event, index ->
                                    val hideKeyboard = onGalleryEventItemClick(
                                        state.timelineState.isLive,
                                        event,
                                        index,
                                    )
                                    if (hideKeyboard) {
                                        localView.hideKeyboard()
                                    }
                                },
                                onMessageLongClick = ::onMessageLongClick,
                                onUserDataClick = {
                                    hidingKeyboard {
                                        state.eventSink(MessagesEvent.OnUserClicked(it))
                                    }
                                },
                                onLinkClick = { link, customTab ->
                                    if (customTab) {
                                        onLinkClick(link.url, true)
                                        // Do not check those links, they are internal link only
                                    } else {
                                        state.linkState.eventSink(LinkEvent.OnLinkClick(link))
                                    }
                                },
                                onReactionClick = ::onEmojiReactionClick,
                                onReactionLongClick = ::onEmojiReactionLongClick,
                                onMoreReactionsClick = ::onMoreReactionsClick,
                                onReadReceiptClick = { event ->
                                    state.readReceiptBottomSheetState.eventSink(ReadReceiptBottomSheetEvent.EventSelected(event))
                                },
                                onSendLocationClick = onSendLocationClick,
                                onCreatePollClick = onCreatePollClick,
                                onSwipeToReply = { targetEvent ->
                                    state.eventSink(MessagesEvent.HandleAction(TimelineItemAction.Reply, targetEvent))
                                },
                                onJoinCallClick = onJoinCallClick,
                                forceJumpToBottomVisibility = forceJumpToBottomVisibility,
                                onViewAllPinnedMessagesClick = onViewAllPinnedMessagesClick,
                                knockRequestsBannerView = knockRequestsBannerView,
                            )

                            // The suggestion palette is rendered inline only; in the full-screen state the
                            // overlay renders its own picker so it stays above the covering layer.
                            if (!state.composerState.isFullScreen) {
                                SuggestionsPickerView(
                                    modifier = Modifier
                                        .shadow(10.dp)
                                        .background(ElementTheme.colors.bgCanvasDefault)
                                        .align(Alignment.BottomStart)
                                        .heightIn(max = 230.dp),
                                    roomId = state.roomId,
                                    roomName = state.roomName,
                                    roomAvatarData = state.roomAvatar,
                                    suggestions = state.composerState.suggestions,
                                    onSelectSuggestion = {
                                        state.composerState.eventSink(MessageComposerEvent.InsertSuggestion(it))
                                    }
                                )
                            }
                        }
                    },
                    snackbarHost = {
                        SnackbarHost(
                            snackbarHostState,
                            modifier = Modifier.navigationBarsPadding()
                        )
                    },
                )
            },
            bottomSheetContent = {
                // While messages are selected the composer gives way to the actions that make sense on
                // a selection; typing and selecting are separate modes.
                if (state.timelineState.isSelectionMode) {
                    SelectionActionBar(
                        canReply = state.timelineState.selectedEventIds.size == 1,
                        onReply = { dispatchSelectionAction(TimelineItemAction.Reply) },
                        onForward = { dispatchSelectionAction(TimelineItemAction.Forward) },
                    )
                } else if (!state.composerState.isFullScreen) {
                // The inline composer is hidden while the full-screen container is showing, so only one
                // composer (and one TextEditorState instance) is composed at a time.
                    MessagesViewComposerBottomSheetContents(
                        state = state,
                        onLinkClick = { url, customTab -> onLinkClick(url, customTab) },
                        onRoomSuccessorClick = { roomId ->
                            state.timelineState.eventSink(TimelineEvent.NavigateToPredecessorOrSuccessorRoom(roomId = roomId))
                        },
                    )
                }
            },
            sheetDragHandle = @Composable { toggleAction ->
                if (state.composerState.showTextFormatting) {
                    val expandA11yLabel = stringResource(CommonStrings.a11y_expand_message_text_field)
                    val collapseA11yLabel = stringResource(CommonStrings.a11y_collapse_message_text_field)
                    BottomSheetDragHandle(
                        modifier = Modifier.semantics {
                            role = Role.Button
                            // Accessibility action to toggle the bottom sheet state
                            val label = when (expandableState.position) {
                                ExpandableBottomSheetLayoutState.Position.COLLAPSED, ExpandableBottomSheetLayoutState.Position.DRAGGING -> expandA11yLabel
                                ExpandableBottomSheetLayoutState.Position.EXPANDED -> collapseA11yLabel
                            }
                            onClick(label) {
                                toggleAction()
                                true
                            }
                        }
                    )
                } else {
                    LaunchedEffect(Unit) {
                        // Ensure that the bottom sheet is collapsed
                        if (expandableState.position == ExpandableBottomSheetLayoutState.Position.EXPANDED) {
                            toggleAction()
                        }
                    }
                }
            },
            isSwipeGestureEnabled = state.composerState.showTextFormatting,
            state = expandableState,
            sheetShape = if (state.composerState.showTextFormatting || state.composerState.suggestions.isNotEmpty()) {
                MaterialTheme.shapes.large
            } else {
                RectangleShape
            },
            maxBottomSheetContentHeight = maxComposerHeightPx.toDp(),
        )

        if (state.composerState.isFullScreen) {
            FullScreenComposerOverlay(
                state = state,
                onLinkClick = onLinkClick,
                onRoomSuccessorClick = { roomId ->
                    state.timelineState.eventSink(TimelineEvent.NavigateToPredecessorOrSuccessorRoom(roomId = roomId))
                },
            )
        }
    }

    var endPollConfirmingEvent: TimelineItem.Event? by remember { mutableStateOf(null) }

    if (endPollConfirmingEvent != null) {
        ConfirmationDialog(
            content = stringResource(id = CommonStrings.common_poll_end_confirmation),
            onSubmitClick = {
                endPollConfirmingEvent?.let { event ->
                    onActionSelected(TimelineItemAction.EndPoll, event)
                }
                endPollConfirmingEvent = null
            },
            onDismiss = { endPollConfirmingEvent = null },
        )
    }

    ActionListView(
        state = state.actionListState,
        onSelectAction = { action: TimelineItemAction, event: TimelineItem.Event ->
            if (action == TimelineItemAction.EndPoll) {
                endPollConfirmingEvent = event
            } else {
                onActionSelected(action, event)
            }
        },
        onCustomReactionClick = { event ->
            state.customReactionState.eventSink(CustomReactionEvent.ShowCustomReactionSheet(event))
        },
        onEmojiReactionClick = ::onEmojiReactionClick,
        onVerifiedUserSendFailureClick = { event ->
            state.timelineState.eventSink(TimelineEvent.ComputeVerifiedUserSendFailure(event))
        },
    )

    customReactionBottomSheet()

    ReactionSummaryView(state = state.reactionSummaryState)
    ReadReceiptBottomSheet(
        state = state.readReceiptBottomSheetState,
        onUserDataClick = onUserDataClick,
    )
    ReinviteDialog(state = state)
    LinkView(
        onLinkValid = { link ->
            onLinkClick(link.url, false)
        },
        state = state.linkState,
    )

    SendFailureDialogView(
        sendFailureDialogState = state.timelineState.sendFailureDialogState,
        onDismiss = {
            state.timelineState.eventSink(TimelineEvent.HideSendFailureDialog)
        },
        onRetry = { event ->
            state.eventSink(
                MessagesEvent.HandleAction(
                    action = TimelineItemAction.RetrySending,
                    event = event,
                )
            )
            state.timelineState.eventSink(TimelineEvent.HideSendFailureDialog)
        },
        onRemoveMessage = { event ->
            state.eventSink(
                MessagesEvent.HandleAction(
                    action = TimelineItemAction.Redact,
                    event = event,
                )
            )
            state.timelineState.eventSink(TimelineEvent.HideSendFailureDialog)
        },
    )

    if (state.redactEventAction is MessagesState.ConfirmingRedaction) {
        TextFieldDialog(
            title = stringResource(R.string.screen_room_confirm_removal_title),
            placeholder = stringResource(R.string.screen_room_confirm_removal_reason_placeholder),
            supportingText = stringResource(R.string.screen_room_confirm_removal_reason_supporting_text),
            value = null,
            submitText = stringResource(CommonStrings.action_remove),
            destructiveSubmit = true,
            onSubmit = { reason -> state.eventSink(MessagesEvent.ConfirmRedact(reason)) },
            onDismissRequest = { state.eventSink(MessagesEvent.CancelRedact) },
        )
    }
}

@Composable
internal fun RowScope.MessagesMenuActions(
    displayThreads: Boolean,
    roomCallState: RoomCallState,
    onJoinCallClick: (isAudioCall: Boolean) -> Unit,
    onThreadsListClick: () -> Unit,
    onSearchClick: () -> Unit = {},
) {
    Icon(
        modifier = Modifier.clickable(enabled = true, onClick = onSearchClick),
        imageVector = CompoundIcons.Search(),
        contentDescription = stringResource(CommonStrings.action_search),
    )
    Spacer(Modifier.width(8.dp))
    if (displayThreads) {
        Icon(
            modifier = Modifier.clickable(enabled = true, onClick = onThreadsListClick),
            imageVector = CompoundIcons.ThreadsSolid(),
            contentDescription = stringResource(CommonStrings.common_threads),
        )
        Spacer(Modifier.width(8.dp))
    }
    CallMenuItem(
        roomCallState = roomCallState,
        onJoinCallClick = onJoinCallClick,
    )
    Spacer(Modifier.width(8.dp))
}

@Composable
private fun ReinviteDialog(state: MessagesState) {
    if (state.showReinvitePrompt) {
        ConfirmationDialog(
            title = stringResource(id = R.string.screen_room_invite_again_alert_title),
            content = stringResource(id = R.string.screen_room_invite_again_alert_message),
            cancelText = stringResource(id = CommonStrings.action_cancel),
            submitText = stringResource(id = CommonStrings.action_invite),
            onSubmitClick = { state.eventSink(MessagesEvent.InviteDialogDismissed(InviteDialogAction.Invite)) },
            onDismiss = { state.eventSink(MessagesEvent.InviteDialogDismissed(InviteDialogAction.Cancel)) }
        )
    }
}

@Composable
private fun MessagesViewContent(
    state: MessagesState,
    onContentClick: (TimelineItem.Event) -> Unit,
    onUserDataClick: (MatrixUser) -> Unit,
    onLinkClick: (Link, Boolean) -> Unit,
    onReactionClick: (key: String, TimelineItem.Event) -> Unit,
    onReactionLongClick: (key: String, TimelineItem.Event) -> Unit,
    onMoreReactionsClick: (TimelineItem.Event) -> Unit,
    onReadReceiptClick: (TimelineItem.Event) -> Unit,
    onMessageLongClick: (TimelineItem.Event) -> Unit,
    onGalleryItemClick: ((TimelineItem.Event, Int) -> Unit),
    onSendLocationClick: () -> Unit,
    onCreatePollClick: () -> Unit,
    onViewAllPinnedMessagesClick: () -> Unit,
    onJoinCallClick: (isAudioCall: Boolean) -> Unit,
    roomSearchState: RoomSearchState = RoomSearchState(),
    forceJumpToBottomVisibility: Boolean,
    onSwipeToReply: (TimelineItem.Event) -> Unit,
    modifier: Modifier = Modifier,
    knockRequestsBannerView: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        AttachmentsBottomSheet(
            state = state.composerState,
            onSendLocationClick = onSendLocationClick,
            onCreatePollClick = onCreatePollClick,
            enableTextFormatting = state.enableTextFormatting,
        )

        if (state.voiceMessageComposerState.showPermissionRationaleDialog) {
            VoiceMessagePermissionRationaleDialog(
                onContinue = {
                    state.voiceMessageComposerState.eventSink(VoiceMessageComposerEvent.AcceptPermissionRationale)
                },
                onDismiss = {
                    state.voiceMessageComposerState.eventSink(VoiceMessageComposerEvent.DismissPermissionsRationale)
                },
                appName = state.appName
            )
        }
        if (state.voiceMessageComposerState.showSendFailureDialog) {
            VoiceMessageSendingFailedDialog(
                onDismiss = { state.voiceMessageComposerState.eventSink(VoiceMessageComposerEvent.DismissSendFailureDialog) },
            )
        }

        Box {
            val scrollBehavior = PinnedMessagesBannerViewDefaults.rememberScrollBehavior(
                pinnedMessagesCount = (state.pinnedMessagesBannerState as? PinnedMessagesBannerState.Visible)?.pinnedMessagesCount() ?: 0,
            )
            val density = LocalDensity.current
            // Combined height of the banners overlaid above the timeline. Drives the floating
            // date badge offset so the badge sits below whichever banners are currently showing.
            var topBannersHeightDp by remember { mutableStateOf(0.dp) }

            // The session flow's floating room switcher, if any: the pill renders anchored to
            // this timeline container, and the timeline insets so text is not cut off behind it.
            val roomSwitcherSlot = LocalRoomSwitcherSlot.current

            TimelineView(
                state = state.timelineState,
                timelineProtectionState = state.timelineProtectionState,
                onUserDataClick = onUserDataClick,
                onLinkClick = { link -> onLinkClick(link, false) },
                onContentClick = onContentClick,
                onGalleryItemClick = onGalleryItemClick,
                onMessageLongClick = onMessageLongClick,
                onSwipeToReply = onSwipeToReply,
                onReactionClick = onReactionClick,
                onReactionLongClick = onReactionLongClick,
                onMoreReactionsClick = onMoreReactionsClick,
                onReadReceiptClick = onReadReceiptClick,
                onJoinCallClick = onJoinCallClick,
                forceJumpToBottomVisibility = forceJumpToBottomVisibility,
                nestedScrollConnection = scrollBehavior.nestedScrollConnection,
                floatingDateTopOffset = topBannersHeightDp,
                modifier = Modifier
                    .then(
                        if (roomSwitcherSlot != null) {
                            Modifier.padding(start = roomSwitcherSlot.timelineStartInset)
                        } else {
                            Modifier
                        }
                    ),
            )
            roomSwitcherSlot?.content?.invoke()

            if (state.timelineState.timelineMode !is Timeline.Mode.Thread) {
                Column(
                    modifier = Modifier.onSizeChanged { topBannersHeightDp = with(density) { it.height.toDp() } },
                ) {
                    AnimatedVisibility(
                        visible = state.pinnedMessagesBannerState is PinnedMessagesBannerState.Visible && scrollBehavior.isVisible,
                        enter = expandVertically(),
                        exit = shrinkVertically(),
                    ) {
                        fun focusOnPinnedEvent(eventId: EventId) {
                            state.timelineState.eventSink(
                                TimelineEvent.FocusOnEvent(eventId = eventId, debounce = FOCUS_ON_PINNED_EVENT_DEBOUNCE_DURATION_IN_MILLIS.milliseconds)
                            )
                        }
                        PinnedMessagesBannerView(
                            state = state.pinnedMessagesBannerState,
                            onClick = ::focusOnPinnedEvent,
                            onViewAllClick = onViewAllPinnedMessagesClick,
                        )
                    }
                    if (state.showLiveLocationShareBanner) {
                        LiveLocationSharingBanner(
                            onClick = { state.eventSink(MessagesEvent.ShowLiveLocationShare) },
                            onStopClick = { state.eventSink(MessagesEvent.StopLiveLocationShare) }
                        )
                    }
                }
            }

            knockRequestsBannerView()
        }
    }
}

@Composable
private fun MessagesViewComposerBottomSheetContents(
    state: MessagesState,
    onRoomSuccessorClick: (RoomId) -> Unit,
    onLinkClick: (String, Boolean) -> Unit,
    fillAvailableHeight: Boolean = false,
) {
    val contentPadding = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal).asPaddingValues()
    // Slightly lighter than the surface it sits on, so the composer's top edge stays visible.
    val separatorColor = ElementTheme.colors.borderInteractiveSecondary
    when {
        state.successorRoom != null -> {
            SuccessorRoomBanner(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(contentPadding),
                roomSuccessor = state.successorRoom,
                onRoomSuccessorClick = onRoomSuccessorClick
            )
        }
        state.userEventPermissions.canSendMessage -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (fillAvailableHeight) Modifier.fillMaxHeight() else Modifier)
                    .then(
                        // Inline composer: rounded top corners and a slightly translucent surface so
                        // it reads as a card over the timeline rather than a full-width slab, with a
                        // hairline along the top edge to separate it from the messages behind.
                        if (fillAvailableHeight) {
                            Modifier
                        } else {
                            Modifier
                                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                                .background(ElementTheme.colors.bgCanvasDefault.copy(alpha = 0.96f))
                                .drawBehind {
                                    // Trace the cap: up the left side, around both top corners and down
                                    // the right, so the edge follows the curves instead of cutting
                                    // straight across them. The bottom is left open because it meets
                                    // the composer's own boundary.
                                    val stroke = 1.5.dp.toPx()
                                    val radius = 20.dp.toPx()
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
                                    drawPath(path = path, color = separatorColor, style = Stroke(width = stroke))
                                }
                        }
                    )
                    .padding(contentPadding)
            ) {
                // Do not show the identity change if user is composing a Rich message or is seeing suggestion(s).
                if (state.composerState.suggestions.isEmpty() &&
                    state.composerState.textEditorState is TextEditorState.Markdown) {
                    IdentityChangeStateView(
                        state = state.identityChangeState,
                        onLinkClick = onLinkClick,
                    )
                }
                val verificationViolation = state.identityChangeState.roomMemberIdentityStateChanges.firstOrNull {
                    it.identityState == IdentityState.VerificationViolation
                }
                if (verificationViolation != null) {
                    DisabledComposerView(modifier = Modifier.fillMaxWidth())
                } else {
                    MessageComposerView(
                        state = state.composerState,
                        voiceMessageState = state.voiceMessageComposerState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (fillAvailableHeight) Modifier.weight(1f) else Modifier),
                        fillAvailableHeight = fillAvailableHeight,
                    )
                }
            }
        }
        else -> {
            CantSendMessageBanner(Modifier.padding(contentPadding))
        }
    }
}

@Composable
private fun FullScreenComposerOverlay(
    state: MessagesState,
    onLinkClick: (String, Boolean) -> Unit,
    onRoomSuccessorClick: (RoomId) -> Unit,
) {
    // Resolve the insets to concrete dp rather than handing the PaddingValues to the modifier: the
    // PaddingValues form reported the right numbers at composition time and applied none of them.
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    val bottomInsetDp = insets.calculateBottomPadding()
    val topInsetDp = insets.calculateTopPadding()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ElementTheme.colors.bgCanvasDefault)
            // safeDrawing is the combined status bar / navigation bar / IME inset.
            .padding(top = topInsetDp, bottom = bottomInsetDp),
    ) {
        // Top bar: the back arrow collapses to the inline composer (draft + cursor intact). Padding
        // rather than an explicit height keeps this a real bar without hard-coding a size that
        // fights font scaling.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = { state.composerState.eventSink(MessageComposerEvent.ToggleFullScreenState) },
            ) {
                Icon(
                    imageVector = CompoundIcons.ArrowLeft(),
                    contentDescription = stringResource(CommonStrings.a11y_collapse_message_text_field),
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            MessagesViewComposerBottomSheetContents(
                state = state,
                onLinkClick = onLinkClick,
                onRoomSuccessorClick = onRoomSuccessorClick,
                fillAvailableHeight = true,
            )
            // The / @ # : suggestion palette and the command menu fill this picker. It floats above
            // the composer's bottom control cluster so it stays reachable while the field is expanded.
            SuggestionsPickerView(
                modifier = Modifier
                    .shadow(10.dp)
                    .background(ElementTheme.colors.bgCanvasDefault)
                    .align(Alignment.BottomStart)
                    // ponytail: the bottom cluster (send button) is ~52dp tall; float the picker just
                    // above it. If that cluster height changes, this offset must be updated too.
                    .padding(bottom = 52.dp)
                    .heightIn(max = 230.dp),
                roomId = state.roomId,
                roomName = state.roomName,
                roomAvatarData = state.roomAvatar,
                suggestions = state.composerState.suggestions,
                onSelectSuggestion = {
                    state.composerState.eventSink(MessageComposerEvent.InsertSuggestion(it))
                }
            )
        }
        // Control bar: attachment on the left, send on the right. It is drawn here, by the overlay,
        // rather than inside the composer — the composer's surface extends past its allotted height
        // in full screen, so any bar it owns gets pushed under the keyboard and never shows.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = { state.composerState.eventSink(MessageComposerEvent.AddAttachment) },
            ) {
                Icon(
                    imageVector = CompoundIcons.Plus(),
                    contentDescription = stringResource(io.element.android.libraries.textcomposer.R.string.rich_text_editor_a11y_add_attachment),
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            IconButton(
                onClick = { state.composerState.eventSink(MessageComposerEvent.SendMessage) },
            ) {
                Icon(
                    imageVector = CompoundIcons.Send(),
                    contentDescription = stringResource(CommonStrings.action_send_message),
                )
            }
        }
    }
}

@Composable
private fun CantSendMessageBanner(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(ElementTheme.colors.bgSubtleSecondary)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Text(
            text = stringResource(id = R.string.screen_room_timeline_no_permission_to_post),
            color = ElementTheme.colors.textSecondary,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            fontStyle = FontStyle.Italic,
        )
    }
}

@Composable
private fun SuccessorRoomBanner(
    roomSuccessor: SuccessorRoom,
    onRoomSuccessorClick: (RoomId) -> Unit,
    modifier: Modifier = Modifier,
) {
    ComposerAlertMolecule(
        avatar = null,
        content = stringResource(R.string.screen_room_timeline_tombstoned_room_message).toAnnotatedString(),
        onSubmitClick = { onRoomSuccessorClick(roomSuccessor.roomId) },
        modifier = modifier,
        submitText = stringResource(R.string.screen_room_timeline_tombstoned_room_action)
    )
}

@PreviewsDayNight
@Composable
internal fun MessagesViewPreview(@PreviewParameter(MessagesStatePreviewParam::class) state: MessagesState) = ElementPreview {
    MessagesView(
        state = state,
        onBackClick = {},
        onRoomDetailsClick = {},
        onEventContentClick = { _, _ -> false },
        onGalleryEventItemClick = { _, _, _ -> false },
        onUserDataClick = {},
        onLinkClick = { _, _ -> },
        onSendLocationClick = {},
        onCreatePollClick = {},
        onJoinCallClick = {},
        onViewAllPinnedMessagesClick = { },
        forceJumpToBottomVisibility = true,
        knockRequestsBannerView = {},
        customReactionBottomSheet = {},
        onThreadsListClick = {},
    )
}

@Preview
@Composable
internal fun MessagesViewA11yPreview() = ElementPreview {
    val content = aTimelineItemTextContent(
        body = "A message content"
    )
    MessagesView(
        state = aMessagesState(
            roomName = "A DM with a very looong name",
            dmUserVerificationState = IdentityState.VerificationViolation,
            timelineState = aTimelineState(
                timelineItems = persistentListOf(
                    // 1 items with isMine = false
                    aTimelineItemEvent(
                        isMine = false,
                        content = content,
                        groupPosition = TimelineItemGroupPosition.None,
                        sendState = LocalEventSendState.Failed.Unknown("Message failed to send"),
                    ),
                    // A state event on top of it
                    aTimelineItemEvent(
                        isMine = false,
                        content = aTimelineItemStateEventContent(),
                        groupPosition = TimelineItemGroupPosition.None
                    ),
                    // 1 item with isMine = true
                    aTimelineItemEvent(
                        isMine = true,
                        content = content,
                        groupPosition = TimelineItemGroupPosition.None
                    ),
                    // A grouped event on top of it
                    aGroupedEvents(),
                    // A day separator
                    aTimelineItemDaySeparator(),
                ),
                // Render a focused event for an event with sender information displayed
                focusedEventIndex = 2,
            )
        ),
        onBackClick = {},
        onRoomDetailsClick = {},
        onEventContentClick = { _, _ -> false },
        onGalleryEventItemClick = { _, _, _ -> false },
        onUserDataClick = {},
        onLinkClick = { _, _ -> },
        onSendLocationClick = {},
        onCreatePollClick = {},
        onJoinCallClick = {},
        onViewAllPinnedMessagesClick = {},
        onThreadsListClick = {},
        forceJumpToBottomVisibility = true,
        knockRequestsBannerView = {},
        customReactionBottomSheet = {},
    )
}

@PreviewsDayNight
@Composable
internal fun MessagesViewFullScreenComposerPreview() = ElementPreview {
    // The expanded state: the field fills the whole window (minus system bars / IME), top-aligned,
    // text starting at the top-left and flowing across the full width.
    MessagesView(
        state = aMessagesState(
            composerState = aMessageComposerState(
                textEditorState = aTextEditorStateMarkdown(
                    initialText = "A long draft\nthat spans several lines\nand fills the full width of the screen\nwhen expanded",
                    initialFocus = true,
                ),
                isFullScreen = true,
            ),
        ),
        onBackClick = {},
        onRoomDetailsClick = {},
        onEventContentClick = { _, _ -> false },
        onGalleryEventItemClick = { _, _, _ -> false },
        onUserDataClick = {},
        onLinkClick = { _, _ -> },
        onSendLocationClick = {},
        onCreatePollClick = {},
        onJoinCallClick = {},
        onViewAllPinnedMessagesClick = { },
        forceJumpToBottomVisibility = true,
        knockRequestsBannerView = {},
        customReactionBottomSheet = {},
        onThreadsListClick = {},
    )
}


/**
 * Header shown while messages are multi-selected. It replaces the room top bar, so the call
 * and room-menu actions cannot be hit by accident in the middle of a selection.
 */
@Composable
private fun SelectionTopBar(
    count: Int,
    canActOnOne: Boolean,
    onClose: () -> Unit,
    onCopy: () -> Unit,
    onForward: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(ElementTheme.colors.bgCanvasDefault),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onClose) {
            Icon(
                imageVector = CompoundIcons.Close(),
                contentDescription = stringResource(CommonStrings.action_cancel),
            )
        }
        Text(
            modifier = Modifier.weight(1f),
            text = "$count selected",
            style = ElementTheme.typography.fontBodyLgMedium,
            color = ElementTheme.colors.textPrimary,
        )
        // Ordered most-used to most-dangerous, left to right: copy, forward, delete.
        IconButton(onClick = onCopy) {
            Icon(
                imageVector = CompoundIcons.Copy(),
                contentDescription = stringResource(CommonStrings.action_copy),
            )
        }
        IconButton(onClick = onForward, enabled = canActOnOne) {
            Icon(
                imageVector = CompoundIcons.Forward(),
                contentDescription = stringResource(CommonStrings.action_forward),
            )
        }
        IconButton(onClick = onDelete, enabled = canActOnOne) {
            Icon(
                imageVector = CompoundIcons.Delete(),
                contentDescription = stringResource(CommonStrings.action_remove),
                tint = ElementTheme.colors.iconCriticalPrimary,
            )
        }
    }
}

/**
 * Stands in for the composer while messages are selected: reply on the left, forward on the right,
 * each taking half the width. Reply needs a single message, so with several selected its half is
 * left empty rather than letting forward slide across.
 */
@Composable
private fun SelectionActionBar(
    canReply: Boolean,
    onReply: () -> Unit,
    onForward: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(ElementTheme.colors.bgCanvasDefault),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.weight(1f)) {
            if (canReply) {
                SelectionBarAction(
                    modifier = Modifier.fillMaxWidth(),
                    icon = CompoundIcons.Reply(),
                    label = stringResource(CommonStrings.action_reply),
                    onClick = onReply,
                )
            }
        }
        SelectionBarAction(
            modifier = Modifier.weight(1f),
            icon = CompoundIcons.Forward(),
            label = stringResource(CommonStrings.action_forward),
            onClick = onForward,
        )
    }
}

/** One half of [SelectionActionBar]: icon and label centred in the available width. */
@Composable
private fun SelectionBarAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxHeight()
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            modifier = Modifier.size(20.dp),
            imageVector = icon,
            contentDescription = null,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = ElementTheme.typography.fontBodyMdMedium,
            color = ElementTheme.colors.textPrimary,
        )
    }
}
