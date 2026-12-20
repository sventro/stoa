/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2023-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.appnav

import android.os.Parcelable
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.bumble.appyx.core.composable.PermanentChild
import com.bumble.appyx.core.lifecycle.subscribe
import com.bumble.appyx.core.modality.BuildContext
import com.bumble.appyx.core.navigation.NavElements
import com.bumble.appyx.core.navigation.NavKey
import com.bumble.appyx.core.navigation.model.permanent.PermanentNavModel
import com.bumble.appyx.core.navigation.transition.JumpToEndTransitionHandler
import com.bumble.appyx.core.node.Node
import com.bumble.appyx.core.plugin.Plugin
import com.bumble.appyx.navmodel.backstack.BackStack
import com.bumble.appyx.navmodel.backstack.BackStack.State.ACTIVE
import com.bumble.appyx.navmodel.backstack.BackStack.State.CREATED
import com.bumble.appyx.navmodel.backstack.BackStack.State.STASHED
import com.bumble.appyx.navmodel.backstack.BackStackElement
import com.bumble.appyx.navmodel.backstack.BackStackElements
import com.bumble.appyx.navmodel.backstack.operation.BackStackOperation
import com.bumble.appyx.navmodel.backstack.operation.Push
import com.bumble.appyx.navmodel.backstack.operation.pop
import com.bumble.appyx.navmodel.backstack.operation.push
import com.bumble.appyx.navmodel.backstack.operation.replace
import com.bumble.appyx.navmodel.backstack.operation.singleTop
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedInject
import io.element.android.annotations.ContributesNode
import io.element.android.appnav.R
import io.element.android.appnav.loggedin.LoggedInNode
import io.element.android.appnav.loggedin.MediaPreviewConfigMigration
import io.element.android.appnav.loggedin.SendQueues
import io.element.android.appnav.roomswitcher.RoomSwitcherOverlay
import io.element.android.appnav.roomswitcher.RoomSwitcherPresenter
import io.element.android.appnav.roomswitcher.RoomSwitcherState
import io.element.android.appnav.roomswitcher.canEditStoaRoom
import io.element.android.appnav.roomswitcher.canDeleteStoaRoom
import io.element.android.appnav.roomswitcher.deleteOrLeaveStoaRoom
import io.element.android.appnav.roomswitcher.toggleStoaRoomFavorite
import io.element.android.appnav.roomswitcher.toggleStoaRoomMute
import io.element.android.appnav.roomswitcher.RoomSwitcherContextMenu
import io.element.android.appnav.roomswitcher.RoomSwitcherContextMenuState
import io.element.android.appnav.roomswitcher.PillSpacing
import io.element.android.appnav.roomswitcher.RailWidth
import io.element.android.appnav.roomswitcher.SidebarWidth
import io.element.android.appnav.room.RoomFlowNode
import io.element.android.appnav.room.RoomNavigationTarget
import io.element.android.appnav.room.joined.JoinedRoomLoadedFlowNode
import io.element.android.compound.colors.SemanticColorsLightDark
import io.element.android.features.callnative.api.NativeCallHost
import io.element.android.features.createroom.api.CreateRoomEntryPoint
import io.element.android.features.createroom.api.StoaRoomEditEntryPoint
import io.element.android.features.enterprise.api.EnterpriseService
import io.element.android.features.enterprise.api.SessionEnterpriseService
import io.element.android.features.enterprise.api.remoteconfig.CustomMapTilerConfigProvider
import io.element.android.features.ftue.api.FtueEntryPoint
import io.element.android.features.ftue.api.state.FtueService
import io.element.android.features.ftue.api.state.FtueState
import io.element.android.features.home.api.HomeEntryPoint
import io.element.android.features.home.api.RoomSummariesProvider
import io.element.android.features.home.api.model.RoomListRoomSummary
import io.element.android.features.linknewdevice.api.LinkNewDeviceEntryPoint
import io.element.android.features.location.api.LocalMapTilerConfig
import io.element.android.features.location.api.live.ActiveLiveLocationShareManager
import io.element.android.features.networkmonitor.api.NetworkMonitor
import io.element.android.features.networkmonitor.api.NetworkStatus
import io.element.android.features.networkmonitor.api.ui.ConnectivityIndicatorContainer
import io.element.android.features.preferences.api.PreferencesEntryPoint
import io.element.android.features.roomdirectory.api.RoomDescription
import io.element.android.features.roomdirectory.api.RoomDirectoryEntryPoint
import io.element.android.features.securebackup.api.SecureBackupEntryPoint
import io.element.android.features.share.api.ShareEntryPoint
import io.element.android.features.share.api.ShareIntentData
import io.element.android.features.startchat.api.StartChatEntryPoint
import io.element.android.features.userprofile.api.UserProfileEntryPoint
import io.element.android.features.verifysession.api.IncomingVerificationEntryPoint
import io.element.android.libraries.architecture.BackstackView
import io.element.android.libraries.architecture.BaseFlowNode
import io.element.android.libraries.architecture.callback
import io.element.android.libraries.architecture.createNode
import io.element.android.libraries.architecture.waitForChildAttached
import io.element.android.libraries.architecture.waitForNavTargetAttached
import io.element.android.libraries.core.meta.BuildMeta
import io.element.android.libraries.designsystem.components.dialogs.ConfirmationDialog
import io.element.android.libraries.designsystem.theme.ElementThemeApp
import io.element.android.libraries.designsystem.utils.hasCompactWidthWindowSize
import io.element.android.libraries.designsystem.utils.snackbar.SnackbarDispatcher
import io.element.android.libraries.ui.strings.CommonStrings
import io.element.android.libraries.di.SessionScope
import io.element.android.libraries.di.annotations.SessionCoroutineScope
import io.element.android.libraries.featureflag.api.FeatureFlagService
import io.element.android.libraries.matrix.api.MatrixClient
import io.element.android.libraries.matrix.api.core.EventId
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.RoomIdOrAlias
import io.element.android.libraries.matrix.api.core.UserId
import io.element.android.libraries.matrix.api.core.toRoomIdOrAlias
import io.element.android.libraries.matrix.api.permalink.PermalinkData
import io.element.android.libraries.matrix.api.room.JoinedRoom
import io.element.android.libraries.matrix.api.sync.SyncService
import io.element.android.libraries.matrix.api.verification.VerificationRequest
import io.element.android.libraries.preferences.api.store.AppPreferencesStore
import io.element.android.libraries.push.api.notifications.conversations.NotificationConversationService
import io.element.android.libraries.ui.common.nodes.EmptyState
import io.element.android.libraries.ui.common.nodes.emptyNode
import io.element.android.libraries.ui.common.layout.LocalRoomSwitcherSlot
import io.element.android.libraries.ui.common.layout.RoomSwitcherSlot
import io.element.android.services.analytics.api.AnalyticsLongRunningTransaction
import io.element.android.services.analytics.api.AnalyticsService
import io.element.android.services.analytics.api.watchers.AnalyticsRoomListStateWatcher
import io.element.android.services.appnavstate.api.AppNavigationStateService
import io.element.android.services.appnavstate.api.RailRoomsPool
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.parcelize.Parcelize
import timber.log.Timber
import java.util.Optional
import java.util.UUID
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import im.vector.app.features.analytics.plan.JoinedRoom as JoinedRoomAnalyticsEvent

// The maximum number of room nodes that should be kept in the backstack at the same time.
// Having 5 rooms in the backstack seems reasonable and shouldn't grow the saved state size too much.
private const val MAX_ROOM_NODE_COUNT = 5

// Tier 2 of the two-tier room pool: a memory-budgeted LRU over the parked Kotlin room nodes.
// The 32 MiB budget replaces the fixed MAX_ROOM_NODE_COUNT cap for rail switches (the cap guessed
// at saved-state size; the budget prices the actual cost). The floor stops A-B-C cycling from
// thrashing; the ceiling is a backstop against pathological per-room measurements.
internal const val PARKED_ROOMS_MEMORY_BUDGET_BYTES = 32L * 1024 * 1024
internal const val PARKED_ROOMS_LRU_FLOOR = 3
internal const val PARKED_ROOMS_LRU_CEILING = 12

// Rough, deliberately conservative per-room Kotlin footprint (Metro graph + presenters + node
// fields + saveable state). Calibration: logged at eviction; measure with a 10-room warm pool
// and adjust this constant and the budget before the owner reaches 30 rooms.
internal const val ESTIMATED_ROOM_NODE_BYTES = 256L * 1024

/**
 * Picks which parked room elements survive a rail switch, LRU-first, under the memory budget:
 * keep the [PARKED_ROOMS_LRU_FLOOR] most recent rooms unconditionally, then keep more while the
 * cumulative estimate stays under [PARKED_ROOMS_MEMORY_BUDGET_BYTES], never exceeding
 * [PARKED_ROOMS_LRU_CEILING]. Evicted rooms lose only their Kotlin node — the Rust tier (room,
 * timeline, replay cache) stays warm in the rail pool, so re-entry is a cheap rebuild.
 */
internal fun parkRoomsByBudget(
    candidates: List<BackStackElement<LoggedInFlowNode.NavTarget>>,
    bytesPerRoom: Long = ESTIMATED_ROOM_NODE_BYTES,
): List<BackStackElement<LoggedInFlowNode.NavTarget>> {
    val capped = candidates.takeLast(PARKED_ROOMS_LRU_CEILING)
    if (capped.size <= PARKED_ROOMS_LRU_FLOOR) return capped
    // Walk most recent first, keeping the floor unconditionally then budgeting the rest.
    val keptMostRecentFirst = ArrayList<BackStackElement<LoggedInFlowNode.NavTarget>>(capped.size)
    var cumulative = 0L
    for (element in capped.asReversed()) {
        val wouldTotal = cumulative + bytesPerRoom
        if (keptMostRecentFirst.size < PARKED_ROOMS_LRU_FLOOR || wouldTotal <= PARKED_ROOMS_MEMORY_BUDGET_BYTES) {
            cumulative = wouldTotal
            keptMostRecentFirst.add(element)
        }
    }
    // Restore backstack order (oldest parked first).
    val result = keptMostRecentFirst.asReversed()
    val evicted = candidates.size - result.size
    if (evicted > 0) {
        Timber.d("Rail LRU: parked ${result.size} room(s), evicted $evicted (budget $PARKED_ROOMS_MEMORY_BUDGET_BYTES bytes, ~$bytesPerRoom/room)")
    }
    return result
}

@ContributesNode(SessionScope::class)
@AssistedInject
class LoggedInFlowNode(
    @Assisted buildContext: BuildContext,
    @Assisted plugins: List<Plugin>,
    private val homeEntryPoint: HomeEntryPoint,
    private val preferencesEntryPoint: PreferencesEntryPoint,
    private val startChatEntryPoint: StartChatEntryPoint,
    private val roomSummariesProvider: RoomSummariesProvider,
    private val appNavigationStateService: AppNavigationStateService,
    private val secureBackupEntryPoint: SecureBackupEntryPoint,
    private val userProfileEntryPoint: UserProfileEntryPoint,
    private val ftueEntryPoint: FtueEntryPoint,
    private val linkNewDeviceEntryPoint: LinkNewDeviceEntryPoint,
    @SessionCoroutineScope
    private val sessionCoroutineScope: CoroutineScope,
    private val ftueService: FtueService,
    private val roomDirectoryEntryPoint: RoomDirectoryEntryPoint,
    private val shareEntryPoint: ShareEntryPoint,
    private val matrixClient: MatrixClient,
    private val sendingQueue: SendQueues,
    private val nativeCallHost: NativeCallHost,
    private val incomingVerificationEntryPoint: IncomingVerificationEntryPoint,
    private val mediaPreviewConfigMigration: MediaPreviewConfigMigration,
    private val sessionEnterpriseService: SessionEnterpriseService,
    private val networkMonitor: NetworkMonitor,
    private val notificationConversationService: NotificationConversationService,
    private val syncService: SyncService,
    private val enterpriseService: EnterpriseService,
    private val appPreferencesStore: AppPreferencesStore,
    private val featureFlagService: FeatureFlagService,
    private val buildMeta: BuildMeta,
    snackbarDispatcher: SnackbarDispatcher,
    private val analyticsService: AnalyticsService,
    private val analyticsRoomListStateWatcher: AnalyticsRoomListStateWatcher,
    private val createRoomEntryPoint: CreateRoomEntryPoint,
    private val stoaRoomEditEntryPoint: StoaRoomEditEntryPoint,
    private val activeLiveLocationShareManager: ActiveLiveLocationShareManager,
    private val customMapTilerConfigProvider: CustomMapTilerConfigProvider,
    private val railRoomsPool: RailRoomsPool,
) : BaseFlowNode<LoggedInFlowNode.NavTarget>(
    backstack = BackStack(
        initialElement = NavTarget.Placeholder,
        savedStateMap = buildContext.savedStateMap,
    ),
    permanentNavModel = PermanentNavModel(
        navTargets = setOf(NavTarget.LoggedInPermanent),
        savedStateMap = buildContext.savedStateMap,
    ),
    buildContext = buildContext,
    plugins = plugins
) {
    interface Callback : Plugin {
        fun navigateToBugReport()
        fun navigateToAddAccount()
    }

    private val callback: Callback = callback()
    private val loggedInFlowProcessor = LoggedInEventProcessor(
        snackbarDispatcher = snackbarDispatcher,
        roomMembershipObserver = matrixClient.roomMembershipObserver,
    )

    /**
     * Display the incoming verification request, the app is expected to be in foreground.
     */
    fun onIncomingVerificationRequest(verificationRequest: VerificationRequest.Incoming) {
        lifecycleScope.launch {
            // Wait for the RoomList UI to be ready so the incoming verification screen can be displayed on top of it
            // Otherwise, the RoomList UI may be incorrectly displayed on top
            withTimeout(5.seconds) {
                backstack.elements.first { elements ->
                    elements.any { it.key.navTarget == NavTarget.Home }
                }
            }

            backstack.singleTop(NavTarget.IncomingVerificationRequest(verificationRequest))
        }
    }

    override fun onBuilt() {
        super.onBuilt()
        lifecycleScope.launch {
            sessionEnterpriseService.init()
            activeLiveLocationShareManager.setup()
        }
        lifecycle.subscribe(
            onCreate = {
                analyticsRoomListStateWatcher.start()
                appNavigationStateService.onNavigateToSession(id, matrixClient.sessionId)
                loggedInFlowProcessor.observeEvents(sessionCoroutineScope)
                mediaPreviewConfigMigration()
                sessionCoroutineScope.launch {
                    // Wait for the network to be connected before pre-fetching the max file upload size
                    networkMonitor.connectivity.first { networkStatus -> networkStatus == NetworkStatus.Connected }
                    matrixClient.getMaxFileUploadSize()
                }

                analyticsService.startLongRunningTransaction(AnalyticsLongRunningTransaction.FirstRoomsDisplayed)

                ftueService.state
                    .onEach { ftueState ->
                        when (ftueState) {
                            is FtueState.Unknown -> Unit // Nothing to do
                            is FtueState.Incomplete -> backstack.safeRoot(NavTarget.Ftue)
                            is FtueState.Complete -> backstack.safeRoot(NavTarget.Home)
                        }
                    }
                    .launchIn(lifecycleScope)
            },
            onResume = {
                lifecycleScope.launch {
                    val availableRoomIds = matrixClient.getJoinedRoomIds().getOrNull() ?: return@launch
                    notificationConversationService.onAvailableRoomsChanged(sessionId = matrixClient.sessionId, roomIds = availableRoomIds)
                }
            },
            onDestroy = {
                appNavigationStateService.onLeavingSession(id)
                loggedInFlowProcessor.stopObserving()
                analyticsRoomListStateWatcher.stop()
            }
        )
        setupSendingQueue()
    }

    private fun setupSendingQueue() {
        sendingQueue.launchIn(lifecycleScope)
    }

    sealed interface NavTarget : Parcelable {
        @Parcelize
        data object Placeholder : NavTarget

        @Parcelize
        data object LoggedInPermanent : NavTarget

        @Parcelize
        data object Home : NavTarget

        @Parcelize
        data class Room(
            val roomIdOrAlias: RoomIdOrAlias,
            val serverNames: List<String> = emptyList(),
            val trigger: JoinedRoomAnalyticsEvent.Trigger? = null,
            val roomDescription: RoomDescription? = null,
            val initialElement: RoomNavigationTarget = RoomNavigationTarget.Root(),
            val targetId: UUID = UUID.randomUUID(),
        ) : NavTarget

        @Parcelize
        data class UserProfile(
            val userId: UserId,
        ) : NavTarget

        @Parcelize
        data class Settings(
            val initialElement: PreferencesEntryPoint.InitialTarget = PreferencesEntryPoint.InitialTarget.Root
        ) : NavTarget

        @Parcelize
        data object CreateRoom : NavTarget

        @Parcelize
        data object CreateSpace : NavTarget

        @Parcelize
        data class CreateStoaRoom(
            val sourceRoomId: RoomId?,
        ) : NavTarget

        @Parcelize
        data class StoaRoomEdit(
            val roomId: RoomId,
        ) : NavTarget

        @Parcelize
        data class SecureBackup(
            val initialElement: SecureBackupEntryPoint.InitialTarget = SecureBackupEntryPoint.InitialTarget.Root
        ) : NavTarget

        @Parcelize
        data object Ftue : NavTarget

        @Parcelize
        data object LinkNewDevice : NavTarget

        @Parcelize
        data object RoomDirectory : NavTarget

        @Parcelize
        data class IncomingShare(val shareIntentData: ShareIntentData) : NavTarget

        @Parcelize
        data class IncomingVerificationRequest(val data: VerificationRequest.Incoming) : NavTarget
    }

    override fun resolve(navTarget: NavTarget, buildContext: BuildContext): Node {
        return when (navTarget) {
            // Rendered while the FtueState is Unknown. Render a loading state rather than nothing at all,
            // since there is no guarantee that this state will be left.
            NavTarget.Placeholder -> emptyNode(buildContext, state = EmptyState(delayBeforeShowingContent = 500.milliseconds))
            NavTarget.LoggedInPermanent -> {
                val callback = object : LoggedInNode.Callback {
                    override fun navigateToNotificationTroubleshoot() {
                        backstack.push(NavTarget.Settings(PreferencesEntryPoint.InitialTarget.NotificationTroubleshoot))
                    }
                }
                createNode<LoggedInNode>(buildContext, listOf(callback))
            }
            NavTarget.Home -> {
                val callback = object : HomeEntryPoint.Callback {
                    override fun navigateToRoom(roomId: RoomId, eventId: EventId?, joinedRoom: JoinedRoom?) {
                        lifecycleScope.launch {
                            attachRoom(
                                roomIdOrAlias = roomId.toRoomIdOrAlias(),
                                initialElement = RoomNavigationTarget.Root(joinedRoom = joinedRoom, eventId = eventId),
                                clearBackstack = false,
                            )
                        }
                    }

                    override fun navigateToSettings() {
                        backstack.push(NavTarget.Settings())
                    }

                    override fun navigateToCreateRoom() {
                        backstack.push(NavTarget.CreateStoaRoom(sourceRoomId = null))
                    }

                    override fun navigateToCreateSpace() {
                        backstack.push(NavTarget.CreateSpace)
                    }

                    override fun navigateToSetUpRecovery() {
                        backstack.push(NavTarget.SecureBackup(initialElement = SecureBackupEntryPoint.InitialTarget.Root))
                    }

                    override fun navigateToEnterRecoveryKey() {
                        backstack.push(NavTarget.SecureBackup(initialElement = SecureBackupEntryPoint.InitialTarget.EnterRecoveryKey))
                    }

                    override fun navigateToRoomSettings(roomId: RoomId) {
                        lifecycleScope.launch {
                            attachRoom(
                                roomIdOrAlias = roomId.toRoomIdOrAlias(),
                                initialElement = RoomNavigationTarget.Details,
                                clearBackstack = false
                            )
                        }
                    }

                    override fun navigateToBugReport() {
                        callback.navigateToBugReport()
                    }
                }
                homeEntryPoint.createNode(
                    parentNode = this,
                    buildContext = buildContext,
                    callback = callback,
                )
            }
            is NavTarget.Room -> {
                val joinedRoomCallback = object : JoinedRoomLoadedFlowNode.Callback {
                    override fun onDone() {
                        backstack.pop()
                    }

                    override fun navigateToRoom(roomId: RoomId, serverNames: List<String>, clearBackStack: Boolean) {
                        lifecycleScope.launch {
                            attachRoom(roomIdOrAlias = roomId.toRoomIdOrAlias(), serverNames = serverNames, clearBackstack = clearBackStack)
                        }
                    }

                    override fun handlePermalinkClick(data: PermalinkData, pushToBackstack: Boolean) {
                        when (data) {
                            is PermalinkData.UserLink -> {
                                // Should not happen (handled by MessagesNode)
                                Timber.e("User link clicked: ${data.userId}.")
                            }
                            is PermalinkData.RoomLink -> {
                                if (pushToBackstack) {
                                    lifecycleScope.launch {
                                        attachRoom(
                                            roomIdOrAlias = data.roomIdOrAlias,
                                            serverNames = data.viaParameters,
                                            trigger = JoinedRoomAnalyticsEvent.Trigger.Timeline,
                                            initialElement = RoomNavigationTarget.Root(data.eventId),
                                            clearBackstack = false
                                        )
                                    }
                                } else {
                                    backstack.replace(
                                        NavTarget.Room(
                                            roomIdOrAlias = data.roomIdOrAlias,
                                            serverNames = data.viaParameters,
                                            trigger = JoinedRoomAnalyticsEvent.Trigger.Timeline,
                                            initialElement = RoomNavigationTarget.Root(data.eventId),
                                        )
                                    )
                                }
                            }
                            is PermalinkData.FallbackLink,
                            is PermalinkData.RoomEmailInviteLink -> {
                                // Should not happen (handled by MessagesNode)
                            }
                        }
                    }

                    override fun navigateToGlobalNotificationSettings() {
                        backstack.push(NavTarget.Settings(PreferencesEntryPoint.InitialTarget.NotificationSettings))
                    }

                    override fun navigateToDeveloperSettings() {
                        backstack.push(NavTarget.Settings(PreferencesEntryPoint.InitialTarget.DeveloperSettings))
                    }
                }
                val inputs = RoomFlowNode.Inputs(
                    roomIdOrAlias = navTarget.roomIdOrAlias,
                    roomDescription = Optional.ofNullable(navTarget.roomDescription),
                    serverNames = navTarget.serverNames,
                    trigger = Optional.ofNullable(navTarget.trigger),
                    initialElement = navTarget.initialElement
                )
                createNode<RoomFlowNode>(buildContext, plugins = listOf(inputs, joinedRoomCallback))
            }
            is NavTarget.UserProfile -> {
                val callback = object : UserProfileEntryPoint.Callback {
                    override fun navigateToRoom(roomId: RoomId) {
                        lifecycleScope.launch {
                            attachRoom(roomIdOrAlias = roomId.toRoomIdOrAlias(), clearBackstack = false)
                        }
                    }
                }
                userProfileEntryPoint.createNode(
                    parentNode = this,
                    buildContext = buildContext,
                    params = UserProfileEntryPoint.Params(userId = navTarget.userId),
                    callback = callback,
                )
            }
            is NavTarget.Settings -> {
                val callback = object : PreferencesEntryPoint.Callback {
                    override fun navigateToAddAccount() {
                        callback.navigateToAddAccount()
                    }

                    override fun navigateToLinkNewDevice() {
                        backstack.push(NavTarget.LinkNewDevice)
                    }

                    override fun navigateToBugReport() {
                        callback.navigateToBugReport()
                    }

                    override fun navigateToSecureBackup() {
                        backstack.push(NavTarget.SecureBackup())
                    }

                    override fun navigateToRoomNotificationSettings(roomId: RoomId) {
                        lifecycleScope.launch {
                            attachRoom(
                                roomIdOrAlias = roomId.toRoomIdOrAlias(),
                                initialElement = RoomNavigationTarget.NotificationSettings,
                            )
                        }
                    }

                    override fun navigateToEvent(roomId: RoomId, eventId: EventId) {
                        lifecycleScope.launch {
                            attachRoom(
                                roomIdOrAlias = roomId.toRoomIdOrAlias(),
                                initialElement = RoomNavigationTarget.Root(eventId),
                                clearBackstack = false
                            )
                        }
                    }
                }
                val inputs = PreferencesEntryPoint.Params(navTarget.initialElement)
                preferencesEntryPoint.createNode(
                    parentNode = this,
                    buildContext = buildContext,
                    params = inputs,
                    callback = callback,
                )
            }
            NavTarget.CreateRoom -> {
                val callback = object : StartChatEntryPoint.Callback {
                    override fun onRoomCreated(roomIdOrAlias: RoomIdOrAlias, serverNames: List<String>) {
                        backstack.replace(NavTarget.Room(roomIdOrAlias = roomIdOrAlias, serverNames = serverNames))
                    }

                    override fun navigateToRoomDirectory() {
                        backstack.push(NavTarget.RoomDirectory)
                    }
                }

                startChatEntryPoint.createNode(
                    parentNode = this,
                    buildContext = buildContext,
                    callback = callback,
                )
            }
            is NavTarget.CreateSpace -> {
                val callback = object : CreateRoomEntryPoint.Callback {
                    override fun onRoomCreated(roomId: RoomId) {
                        lifecycleScope.launch {
                            attachRoom(
                                roomIdOrAlias = roomId.toRoomIdOrAlias(),
                                serverNames = emptyList(),
                                clearBackstack = false,
                            )
                        }
                    }
                }
                createRoomEntryPoint
                    .builder(parentNode = this, buildContext = buildContext, callback = callback)
                    .setIsSpace(true)
                    .build()
            }
            is NavTarget.CreateStoaRoom -> {
                val callback = object : CreateRoomEntryPoint.Callback {
                    override fun onRoomCreated(roomId: RoomId) {
                        lifecycleScope.launch {
                            attachRoom(
                                roomIdOrAlias = roomId.toRoomIdOrAlias(),
                                clearBackstack = true,
                            )
                        }
                    }
                }
                createRoomEntryPoint
                    .builder(parentNode = this, buildContext = buildContext, callback = callback)
                    .setStoaRoom(sourceRoomId = navTarget.sourceRoomId)
                    .build()
            }
            is NavTarget.StoaRoomEdit -> {
                val room = railRoomsPool.get(matrixClient.sessionId, navTarget.roomId)
                if (room == null) {
                    emptyNode(buildContext)
                } else {
                    stoaRoomEditEntryPoint.createNode(
                        parentNode = this,
                        buildContext = buildContext,
                        room = room,
                        callback = object : StoaRoomEditEntryPoint.Callback {
                            override fun onDone() {
                                backstack.pop()
                            }
                        },
                    )
                }
            }
            is NavTarget.SecureBackup -> {
                secureBackupEntryPoint.createNode(
                    parentNode = this,
                    buildContext = buildContext,
                    params = SecureBackupEntryPoint.Params(initialElement = navTarget.initialElement),
                    callback = object : SecureBackupEntryPoint.Callback {
                        override fun onDone() {
                            backstack.pop()
                        }
                    },
                )
            }
            NavTarget.Ftue -> {
                ftueEntryPoint.createNode(this, buildContext)
            }
            NavTarget.LinkNewDevice -> {
                val callback = object : LinkNewDeviceEntryPoint.Callback {
                    override fun onDone() {
                        backstack.pop()
                    }
                }
                linkNewDeviceEntryPoint.createNode(this, buildContext, callback)
            }
            NavTarget.RoomDirectory -> {
                roomDirectoryEntryPoint.createNode(
                    parentNode = this,
                    buildContext = buildContext,
                    callback = object : RoomDirectoryEntryPoint.Callback {
                        override fun navigateToRoom(roomDescription: RoomDescription) {
                            lifecycleScope.launch {
                                attachRoom(
                                    roomIdOrAlias = roomDescription.roomId.toRoomIdOrAlias(),
                                    roomDescription = roomDescription,
                                    trigger = JoinedRoomAnalyticsEvent.Trigger.RoomDirectory,
                                )
                            }
                        }
                    },
                )
            }
            is NavTarget.IncomingShare -> {
                shareEntryPoint.createNode(
                    parentNode = this,
                    buildContext = buildContext,
                    params = ShareEntryPoint.Params(shareIntentData = navTarget.shareIntentData),
                    callback = object : ShareEntryPoint.Callback {
                        override fun onDone(roomIds: List<RoomId>) {
                            // Remove the incoming share screen
                            backstack.pop()

                            // Navigate to the room if the text/media was shared to a single one
                            roomIds.singleOrNull()?.let { roomId ->
                                lifecycleScope.launch {
                                    // Wait until the incoming share screen is removed
                                    backstack.elements.first { it.lastOrNull()?.key?.navTarget !is NavTarget.IncomingShare }

                                    // Then attach the room
                                    attachRoom(roomId.toRoomIdOrAlias(), clearBackstack = false)
                                }
                            }
                        }
                    },
                )
            }
            is NavTarget.IncomingVerificationRequest -> {
                incomingVerificationEntryPoint.createNode(
                    parentNode = this,
                    buildContext = buildContext,
                    params = IncomingVerificationEntryPoint.Params(navTarget.data),
                    callback = object : IncomingVerificationEntryPoint.Callback {
                        override fun onDone() {
                            backstack.pop()
                        }
                    },
                )
            }
        }
    }

    suspend fun attachRoom(
        roomIdOrAlias: RoomIdOrAlias,
        serverNames: List<String> = emptyList(),
        trigger: JoinedRoomAnalyticsEvent.Trigger? = null,
        roomDescription: RoomDescription? = null,
        initialElement: RoomNavigationTarget = RoomNavigationTarget.Root(),
        clearBackstack: Boolean = false,
    ): RoomFlowNode {
        waitForNavTargetAttached { navTarget ->
            navTarget is NavTarget.Home
        }
        // Pooled entry: a plain open of a room with no resident element (a rail tap into an
        // LRU-evicted room, or any first visit after pre-warm) attaches the pool's warm
        // JoinedRoom through the initial element, so the room screen is built over the existing
        // Rust room and its primed replay cache — no second FFI construction, no Loading frame.
        // A room with a resident element keeps the plain Root() (reactivation must match the
        // resident element's initial element or waitForChildAttached would never settle), and
        // non-plain opens (permalinks, deep links) keep upstream semantics untouched.
        val isPlainRootOpen = (initialElement as? RoomNavigationTarget.Root)?.eventId == null
        val hasResidentElement = backstack.elements.value.any { element ->
            (element.key.navTarget as? NavTarget.Room)?.roomIdOrAlias == roomIdOrAlias
        }
        val effectiveInitialElement = if (isPlainRootOpen && !hasResidentElement && roomIdOrAlias is RoomIdOrAlias.Id) {
            val pooledRoom = railRoomsPool.get(matrixClient.sessionId, roomIdOrAlias.roomId)
            if (pooledRoom != null && initialElement is RoomNavigationTarget.Root) {
                initialElement.copy(joinedRoom = pooledRoom)
            } else {
                initialElement
            }
        } else {
            initialElement
        }
        attachChild<RoomFlowNode> {
            val roomNavTarget = NavTarget.Room(
                roomIdOrAlias = roomIdOrAlias,
                serverNames = serverNames,
                roomDescription = roomDescription,
                trigger = trigger,
                initialElement = effectiveInitialElement,
            )
            backstack.accept(AttachRoomOperation(roomNavTarget, clearBackstack))
        }

        // If we don't do this check, we might be returning while a previous node with the same type is still displayed
        // This means we may attach some new nodes to that one, which will be quickly replaced by the one instantiated above
        return waitForChildAttached<RoomFlowNode, NavTarget> {
            it is NavTarget.Room &&
                it.roomIdOrAlias == roomIdOrAlias &&
                it.initialElement == effectiveInitialElement
        }
    }

    suspend fun attachUser(userId: UserId) {
        waitForNavTargetAttached { navTarget ->
            navTarget is NavTarget.Home
        }
        attachChild<Node> {
            backstack.push(
                NavTarget.UserProfile(
                    userId = userId,
                )
            )
        }
    }

    internal suspend fun attachIncomingShare(shareIntentData: ShareIntentData) {
        waitForNavTargetAttached { navTarget ->
            navTarget is NavTarget.Home
        }
        attachChild<Node> {
            backstack.push(
                NavTarget.IncomingShare(shareIntentData)
            )
        }
    }

    @Composable
    override fun View(modifier: Modifier) {
        val colors by remember {
            enterpriseService.semanticColorsFlow(sessionId = matrixClient.sessionId)
        }.collectAsState(SemanticColorsLightDark.default)

        val currentMapTilerConfig = LocalMapTilerConfig.current
        val updatedMapTilerConfig by produceState(currentMapTilerConfig) {
            value = customMapTilerConfigProvider.get().getOrNull() ?: currentMapTilerConfig
        }

        ElementThemeApp(
            appPreferencesStore = appPreferencesStore,
            featureFlagService = featureFlagService,
            compoundLight = colors.light,
            compoundDark = colors.dark,
            buildMeta = buildMeta,
        ) {
            CompositionLocalProvider(LocalMapTilerConfig provides updatedMapTilerConfig) {
                val isOnline by syncService.isOnline.collectAsState()
                // Outside the connectivity indicator so the two strips stack rather than fight: an
                // offline banner during a call belongs under the call bar, not over it.
                nativeCallHost.Render(modifier = modifier) { callContentModifier ->
                    ConnectivityIndicatorContainer(
                        isOnline = isOnline,
                        modifier = callContentModifier,
                    ) { contentModifier ->
                        Box(modifier = contentModifier) {
                            val ftueState by ftueService.state.collectAsState()
                            // The rail state, provided to the room screen via a CompositionLocal:
                            // the pill renders inside the timeline's container (between the room
                            // top bar and the composer) and the timeline insets by the slot's value.
                            val railState = rememberRoomSwitcherState(
                                roomSummariesProvider = roomSummariesProvider,
                                backstack = backstack,
                            )
                            // Pre-warm the rail cluster's Rust tier (Tier 1) at rail appearance:
                            // for each cluster room not already warm, build the JoinedRoom (the
                            // expensive FFI construction) and prime the timeline's replay cache
                            // with one collect. No Kotlin nodes are created — Appyx resolves a
                            // stashed element's child lazily on first activation — and the pool
                            // never subscribes the room to sync (that stays ACTIVE-room-only).
                            LaunchedEffect(railState.rooms) {
                                val warmRoomIds = mutableSetOf<RoomId>()
                                for (room in railState.rooms) {
                                    if (warmRoomIds.add(room.roomId) && !railRoomsPool.isWarm(matrixClient.sessionId, room.roomId)) {
                                        // getJoinedRoom returns the room or null (not a Result) and constructs a
                                        // fresh JoinedRoom each call — register into the pool, never call blind.
                                        val joinedRoom = matrixClient.getJoinedRoom(room.roomId) ?: continue
                                        railRoomsPool.register(joinedRoom)
                                        // One-shot collect primes the replay=1 cache so a first
                                        // activation renders timeline items on frame one.
                                        withTimeoutOrNull(10.seconds) {
                                            joinedRoom.liveTimeline.timelineItems.first()
                                        }
                                    }
                                }
                            }
                            // The transition handler renders rail switches into retained rooms as
                            // instant cuts; everything else keeps upstream's slide/fade behaviour.
                            // The warm-room lookup lets a CREATED→ACTIVE rebuild over a warm Rust
                            // tier (pre-warmed, or evicted-then-re-entered) render as an instant
                            // cut too — a map hit, synchronous.
                            val isRoomWarm = remember(railRoomsPool) {
                                { roomId: RoomId -> railRoomsPool.isWarm(matrixClient.sessionId, roomId) }
                            }
                            val transitionHandler = rememberLoggedInFlowTransitionHandler(backstack, isRoomWarm)
                            var pendingRoomId by remember { mutableStateOf<RoomId?>(null) }
                            // The long-press hold-menu target (rail/sidebar tile), resolved from the
                            // pooled room's power levels before the sheet is shown.
                            var contextMenu by remember { mutableStateOf<RoomSwitcherContextMenuState?>(null) }
                            // The Delete confirmation target — separate from the menu so the sheet
                            // can close while the confirm dialog takes over.
                            var deleteConfirm by remember { mutableStateOf<RoomSwitcherContextMenuState?>(null) }
                            // Captured outside the tap callback: reading a CompositionLocal inside
                            // a non-composable lambda is not allowed.
                            val keyboardController = LocalSoftwareKeyboardController.current
                            // FORK (Stoa): the outgoing room is parked in the backstack pool, not
                            // disposed, so its rich text editor kept Android focus — returning to
                            // that room (and often the new one) re-attached the IME. Clear focus on
                            // the way out in addition to hiding the keyboard.
                            val focusManager = LocalFocusManager.current
                            val rootView = LocalView.current
                            // The last-known settled composer height for the current room, so a
                            // rebuilt (LRU-evicted) room screen seeds its composer geometry and
                            // the timeline container does not pop on the switch.
                            val composerHeightHintPx = railState.currentRoomId?.let { roomId ->
                                railRoomsPool.composerHeightHintPx(matrixClient.sessionId, roomId)
                            }
                            val railSlot = railState.roomSwitcherSlot(
                                onRoomClick = { room ->
                                    // Hide the keyboard at tap time, not at dispose: the outgoing
                                    // room's HideKeyboardWhenDisposed would otherwise fire at the
                                    // cut and animate the ime inset across the incoming room.
                                    keyboardController?.hide()
                                    // FORK (Stoa): the parked room keeps its composed editor, so its
                                    // focus must be cleared too — otherwise the next switch back
                                    // (or into another pooled room) re-opens the keyboard.
                                    focusManager.clearFocus(force = true)
                                    rootView.clearFocus()
                                    // Optimistic selection: the bar targets the tapped room from
                                    // frame one, then the settled backstack confirms (or corrects) it.
                                    pendingRoomId = room.roomId
                                    lifecycleScope.launch {
                                        attachRoom(
                                            roomIdOrAlias = room.roomId.toRoomIdOrAlias(),
                                            clearBackstack = true,
                                        )
                                    }
                                },
                                onNewRoomClick = {
                                    backstack.push(NavTarget.CreateStoaRoom(sourceRoomId = railState.currentRoomId))
                                },
                                onRoomLongClick = { room ->
                                    // Hold-select: resolve the room's edit/kick permissions from the
                                    // pooled JoinedRoom, then show the four-item hold-menu.
                                    lifecycleScope.launch {
                                        val joinedRoom = railRoomsPool.get(matrixClient.sessionId, room.roomId)
                                        contextMenu = RoomSwitcherContextMenuState(
                                            room = room,
                                            canEdit = joinedRoom?.canEditStoaRoom() == true,
                                            canDelete = joinedRoom?.canDeleteStoaRoom() == true,
                                        )
                                    }
                                },
                                pendingRoomId = pendingRoomId,
                                composerHeightHintPx = composerHeightHintPx,
                                onComposerHeightSettled = { heightPx ->
                                    railState.currentRoomId?.let { roomId ->
                                        railRoomsPool.setComposerHeightHintPx(matrixClient.sessionId, roomId, heightPx)
                                    }
                                },
                            )
                            LaunchedEffect(railState.currentRoomId) {
                                // The switch has settled and the state agrees with the optimistic
                                // pick (or a new room arrived): release the optimistic override.
                                if (railState.currentRoomId != null && railState.currentRoomId == pendingRoomId) {
                                    pendingRoomId = null
                                }
                            }
                            // Release the rail's parked room pool once Home is on screen: back at
                            // Home must exit the flow, never resurrect a parked room. The pool only
                            // exists below Home (the rail switch's invariant), so upstream's
                            // room chain above Home is untouched. The Rust warm tier follows: rooms
                            // whose Kotlin elements are gone are released; rooms still referenced
                            // (upstream chain) stay warm.
                            LaunchedEffect(backstack) {
                                backstack.elements.collect { elements ->
                                    val homeIndex = elements.indexOfFirst { it.key.navTarget is NavTarget.Home }
                                    val homeIsActive = homeIndex != -1 && elements[homeIndex].targetState == ACTIVE
                                    val hasParkedRooms = elements.take(homeIndex.coerceAtLeast(0)).any { it.key.navTarget is NavTarget.Room }
                                    if (homeIsActive && hasParkedRooms) {
                                        backstack.accept(ClearParkedRoomsOperation())
                                        // Rooms still in the backstack (upstream's chain above Home)
                                        // keep their warm Rust tier; the parked pool's rooms do not.
                                        val stillReferencedRoomIds = elements
                                            .mapNotNull { (it.key.navTarget as? NavTarget.Room)?.roomIdOrAlias }
                                            .filterIsInstance<RoomIdOrAlias.Id>()
                                            .map { it.roomId }
                                            .toSet()
                                        railRoomsPool.releaseUnreferenced(
                                            sessionId = matrixClient.sessionId,
                                            referencedRoomIds = stillReferencedRoomIds,
                                        )
                                    }
                                }
                            }
                            CompositionLocalProvider(LocalRoomSwitcherSlot provides railSlot) {
                                BackstackView(transitionHandler = transitionHandler)
                                if (ftueState is FtueState.Complete) {
                                    PermanentChild(permanentNavModel = permanentNavModel, navTarget = NavTarget.LoggedInPermanent)
                                }
                            }
                            // The long-press hold-menu: Pin / Edit / Mute / Delete (or Leave).
                            contextMenu?.let { menu ->
                                // Resolve the menu's room against the live rail summaries so both
                                // the labels and the toggle actions read the room's CURRENT state
                                // (pin/mute mutate the room), never the open-time snapshot.
                                val liveMenu = menu.withLiveRoom(railState.rooms)
                                RoomSwitcherContextMenu(
                                    state = liveMenu,
                                    onDismiss = { contextMenu = null },
                                    onPinClick = {
                                        lifecycleScope.launch {
                                            val joinedRoom = railRoomsPool.get(matrixClient.sessionId, liveMenu.room.roomId)
                                            joinedRoom?.let {
                                                toggleStoaRoomFavorite(room = it, currentlyFavorite = liveMenu.isPinned)
                                            }
                                        }
                                    },
                                    onEditClick = {
                                        contextMenu = null
                                        backstack.push(NavTarget.StoaRoomEdit(liveMenu.room.roomId))
                                    },
                                    onMuteClick = {
                                        lifecycleScope.launch {
                                            val joinedRoom = railRoomsPool.get(matrixClient.sessionId, liveMenu.room.roomId)
                                            joinedRoom?.let {
                                                toggleStoaRoomMute(
                                                    room = it,
                                                    currentlyMuted = liveMenu.isMuted,
                                                    notificationSettingsService = matrixClient.notificationSettingsService,
                                                )
                                            }
                                        }
                                    },
                                    onDeleteClick = {
                                        contextMenu = null
                                        deleteConfirm = liveMenu
                                    },
                                )
                            }
                            // The Delete confirmation: kick+leave (or plain leave without kick rights).
                            deleteConfirm?.let { target ->
                                ConfirmationDialog(
                                    title = stringResource(R.string.screen_room_switcher_delete_room_title),
                                    content = stringResource(R.string.screen_room_switcher_delete_room_content),
                                    submitText = stringResource(
                                        if (target.canDelete) CommonStrings.action_delete
                                        else CommonStrings.action_leave
                                    ),
                                    destructiveSubmit = true,
                                    onSubmitClick = {
                                        deleteConfirm = null
                                        lifecycleScope.launch {
                                            val joinedRoom = railRoomsPool.get(matrixClient.sessionId, target.room.roomId)
                                            joinedRoom?.deleteOrLeaveStoaRoom()
                                        }
                                    },
                                    onDismiss = { deleteConfirm = null },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberRoomSwitcherState(
    roomSummariesProvider: RoomSummariesProvider,
    backstack: BackStack<LoggedInFlowNode.NavTarget>,
): RoomSwitcherState {
    // Derive the current room from the last Room element in the backstack — during a rail switch
    // the old room deactivates before the new one is active, so requiring ACTIVE would transiently
    // produce null and unmount the rail. The last Room element is stable across the switch, and
    // the last non-null value is remembered through any remaining transient frames.
    val currentRoomIdFlow = remember(backstack) {
        backstack.elements
            .map { elements ->
                elements.lastOrNull { it.key.navTarget is LoggedInFlowNode.NavTarget.Room }
                    ?.key?.navTarget
                    ?.let { it as? LoggedInFlowNode.NavTarget.Room }
                    ?.roomIdOrAlias
                    ?.let { it as? RoomIdOrAlias.Id }
                    ?.roomId
            }
            // Hold the last non-null room id across transient backstack states (a rail switch
            // briefly has no Room element at all) so the rail never unmounts mid-switch.
            .scan<RoomId?, RoomId?>(null) { last, current -> current ?: last }
    }
    val currentRoomId by currentRoomIdFlow.collectAsState(initial = null)
    Timber.d("StoaRail: currentRoomId=$currentRoomId")
    val presenter = remember(roomSummariesProvider, currentRoomIdFlow) {
        RoomSwitcherPresenter(
            roomSummariesProvider = roomSummariesProvider,
            currentRoomIdFlow = currentRoomIdFlow,
        )
    }
    return presenter.present()
}

/**
 * Builds the CompositionLocal slot consumed by the room screen: the timeline start inset (pill
 * margin S + pill width + 1.5 x S gap) and the pill content, or null when the rail is hidden.
 */
@Composable
private fun RoomSwitcherState.roomSwitcherSlot(
    onRoomClick: (RoomListRoomSummary) -> Unit,
    onRoomLongClick: (RoomListRoomSummary) -> Unit,
    onNewRoomClick: () -> Unit,
    pendingRoomId: RoomId?,
    composerHeightHintPx: Int? = null,
    onComposerHeightSettled: ((Int) -> Unit)? = null,
): RoomSwitcherSlot? {
    if (rooms.isEmpty()) return null
    val isCompact = hasCompactWidthWindowSize()
    val pillWidth = if (isCompact) RailWidth else SidebarWidth
    val timelineStartInset = PillSpacing + pillWidth + PillSpacing
    // Optimistic selection: the tapped room is selected from the moment it is tapped, so the
    // accent bar glides to it immediately instead of lagging the switch.
    val selectedRoomId = pendingRoomId ?: currentRoomId
    return RoomSwitcherSlot(
        timelineStartInset = timelineStartInset,
        composerHeightHintPx = composerHeightHintPx,
        onComposerHeightSettled = onComposerHeightSettled,
        content = {
            RoomSwitcherOverlay(
                state = this,
                selectedRoomId = selectedRoomId,
                onRoomClick = onRoomClick,
                onRoomLongClick = onRoomLongClick,
                onNewRoomClick = onNewRoomClick,
            )
        },
    )
}

@Parcelize
internal class AttachRoomOperation(
    val roomTarget: LoggedInFlowNode.NavTarget.Room,
    val clearBackstack: Boolean,
) : BackStackOperation<LoggedInFlowNode.NavTarget> {
    /**
     * Returns a list containing last [count] elements that match [predicate] while preserving other elements.
     */
    private fun <T> List<T>.keepingLast(count: Int, predicate: (T) -> Boolean): List<T> {
        val matchingIndices = indices.filter { predicate(this[it]) }
        val indicesToRemove = matchingIndices.dropLast(count).toSet()
        return filterIndexed { index, _ -> index !in indicesToRemove }
    }

    /**
     * Whether this operation is a plain open of the room's root screen — no focused event and no
     * sub-screen. Plain opens retain their room's element; everything else (permalinks, deep
     * links to an event, settings sub-screens) keeps upstream's create-new-element behaviour.
     */
    private val isPlainOpen: Boolean
        get() = (roomTarget.initialElement as? RoomNavigationTarget.Root)?.eventId == null

    override fun isApplicable(elements: NavElements<LoggedInFlowNode.NavTarget, BackStack.State>) = true

    override fun invoke(elements: BackStackElements<LoggedInFlowNode.NavTarget>): BackStackElements<LoggedInFlowNode.NavTarget> {
        return if (clearBackstack) {
            if (isPlainOpen) {
                invokeRailSwitch(elements)
            } else {
                // Upstream behaviour: makes sure the room list target is alone in the backstack and stashed
                elements.mapNotNull { element ->
                    if (element.key.navTarget == LoggedInFlowNode.NavTarget.Home) {
                        element.transitionTo(STASHED, this)
                    } else {
                        null
                    }
                } + BackStackElement(
                    key = NavKey(roomTarget),
                    fromState = CREATED,
                    targetState = ACTIVE,
                    operation = this,
                )
            }
        } else {
            val existingRoomElement = elements.find {
                val roomNavTarget = it.key.navTarget as? LoggedInFlowNode.NavTarget.Room
                roomNavTarget?.roomIdOrAlias == roomTarget.roomIdOrAlias
            }

            // Make sure the backstack of rooms can't grow indefinitely when opening permalinks.
            val roomElementCount = elements.count { it.key.navTarget is LoggedInFlowNode.NavTarget.Room }

            Timber.d("Current room nodes: $roomElementCount/$MAX_ROOM_NODE_COUNT")
            // Crate a new list keeping all the elements, but for Room ones just keep the last MAX_ROOM_NODE_COUNT
            val currentElements = elements.keepingLast(MAX_ROOM_NODE_COUNT) { element ->
                element.key.navTarget is LoggedInFlowNode.NavTarget.Room
            }

            // If the room already existed, remove it from the stack and add a new node at the end
            if (existingRoomElement != null) {
                if (isPlainOpen) {
                    // Plain re-open of a room already in the chain: reactivate its element (keeping its
                    // NavKey, so its child node and saveable state survive) instead of recreating it.
                    currentElements.mapNotNull { element ->
                        if (element === existingRoomElement) {
                            null
                        } else {
                            element.transitionTo(STASHED, this)
                        }
                    } + reactivatedElement(existingRoomElement)
                } else {
                    currentElements.mapNotNull { element ->
                        if (element === existingRoomElement) {
                            null
                        } else {
                            element.transitionTo(STASHED, this)
                        }
                    } + // Always create a new element, otherwise we wouldn't be navigating to the target event id or child node
                        BackStackElement(
                            key = NavKey(roomTarget),
                            fromState = CREATED,
                            targetState = ACTIVE,
                            operation = this,
                        )
                }
            } else {
                // Otherwise, just push the new node to the end of the backstack
                Push<LoggedInFlowNode.NavTarget>(roomTarget).invoke(currentElements)
            }
        }
    }

    /**
     * A rail switch (a plain open with clearBackstack): the resulting backstack is the parked pool
     * of recently visited rooms, Home, and the target room — nothing else. The outgoing room is
     * parked below Home so back always promotes Home (the rail is one agent's rooms; back is back
     * home), the pool is capped so at most [MAX_ROOM_NODE_COUNT] room nodes stay alive, and the
     * target reuses its parked element when one exists so its child node and saveable state
     * survive the switch.
     */
    private fun invokeRailSwitch(elements: BackStackElements<LoggedInFlowNode.NavTarget>): BackStackElements<LoggedInFlowNode.NavTarget> {
        val homeElement = elements.firstOrNull { it.key.navTarget == LoggedInFlowNode.NavTarget.Home }
        val existingRoomElement = elements.find { element ->
            (element.key.navTarget as? LoggedInFlowNode.NavTarget.Room)?.roomIdOrAlias == roomTarget.roomIdOrAlias
        }
        // Switching to the room that is already on screen: nothing to do.
        if (existingRoomElement?.targetState == ACTIVE) return elements

        // Park the outgoing room together with the rest of the pool, below Home.
        val outgoingRoomElement = elements.lastOrNull { element ->
            element.key.navTarget is LoggedInFlowNode.NavTarget.Room && element.targetState == ACTIVE
        }
        val parkedRooms = parkRoomsByBudget(
            elements.filter { element ->
                element.key.navTarget is LoggedInFlowNode.NavTarget.Room &&
                    element !== existingRoomElement &&
                    element.targetState == STASHED
            } + listOfNotNull(outgoingRoomElement?.transitionTo(STASHED, this))
        )
        Timber.d("Rail switch to ${roomTarget.roomIdOrAlias}: parking ${parkedRooms.size} room(s) below Home")

        val targetElement = if (existingRoomElement != null) {
            reactivatedElement(existingRoomElement)
        } else {
            BackStackElement(
                key = NavKey(roomTarget),
                fromState = CREATED,
                targetState = ACTIVE,
                operation = this,
            )
        }
        return parkedRooms + listOfNotNull(homeElement?.transitionTo(STASHED, this)) + targetElement
    }

    /**
     * The reactivated element keeps the existing element's [NavKey] — which is what preserves the
     * child node and its saveable state — and reports STASHED as its origin state, which the
     * logged-in transition handler keys on to render the switch as an instant cut.
     */
    private fun reactivatedElement(
        existingRoomElement: BackStackElement<LoggedInFlowNode.NavTarget>,
    ): BackStackElement<LoggedInFlowNode.NavTarget> = BackStackElement(
        key = existingRoomElement.key,
        fromState = STASHED,
        targetState = ACTIVE,
        operation = this,
    )
}

/**
 * Releases the rail's parked room pool once Home is on screen: back at Home must leave the flow
 * (or hand control up to the session flow), never resurrect a parked room. Only rooms parked
 * BELOW Home — the pool's invariant location, set by AttachRoomOperation's rail switch — are
 * released; any rooms above Home are upstream's chain and stay untouched.
 */
@Parcelize
internal class ClearParkedRoomsOperation : BackStackOperation<LoggedInFlowNode.NavTarget> {
    override fun isApplicable(elements: NavElements<LoggedInFlowNode.NavTarget, BackStack.State>) = true

    override fun invoke(elements: BackStackElements<LoggedInFlowNode.NavTarget>): BackStackElements<LoggedInFlowNode.NavTarget> {
        val homeIndex = elements.indexOfFirst { it.key.navTarget == LoggedInFlowNode.NavTarget.Home && it.targetState == ACTIVE }
        if (homeIndex == -1) return elements
        return elements.filterIndexed { index, element ->
            !(index < homeIndex && element.key.navTarget is LoggedInFlowNode.NavTarget.Room)
        }
    }
}
