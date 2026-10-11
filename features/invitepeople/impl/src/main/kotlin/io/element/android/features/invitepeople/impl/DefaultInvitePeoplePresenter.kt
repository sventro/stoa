/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2023-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.invitepeople.impl

import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesBinding
import io.element.android.features.home.api.AgentClusterRefreshSignal
import io.element.android.features.invitepeople.api.InvitePeopleEvent
import io.element.android.features.invitepeople.api.InvitePeoplePresenter
import io.element.android.features.invitepeople.api.InvitePeopleState
import io.element.android.libraries.architecture.AsyncAction
import io.element.android.libraries.architecture.AsyncData
import io.element.android.libraries.architecture.map
import io.element.android.libraries.architecture.runCatchingUpdatingState
import io.element.android.libraries.architecture.runUpdatingState
import io.element.android.libraries.core.coroutine.CoroutineDispatchers
import io.element.android.libraries.designsystem.theme.components.SearchBarResultState
import io.element.android.libraries.di.SessionScope
import io.element.android.libraries.di.annotations.SessionCoroutineScope
import io.element.android.libraries.matrix.api.MatrixClient
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.UserId
import io.element.android.libraries.matrix.api.createroom.CreateRoomParameters
import io.element.android.libraries.matrix.api.createroom.RoomPreset
import io.element.android.libraries.matrix.api.encryption.identity.IdentityState
import io.element.android.libraries.matrix.api.room.JoinedRoom
import io.element.android.libraries.matrix.api.room.RoomMember
import io.element.android.libraries.matrix.api.room.RoomMembershipState
import io.element.android.libraries.matrix.api.room.filterMembers
import io.element.android.libraries.matrix.api.room.toMatrixUser
import io.element.android.libraries.matrix.api.room.history.RoomHistoryVisibility
import io.element.android.libraries.matrix.api.room.join.JoinRule
import io.element.android.libraries.matrix.api.room.recent.getRecentDirectRooms
import io.element.android.libraries.matrix.api.roomdirectory.RoomVisibility
import io.element.android.libraries.matrix.api.user.MatrixUser
import io.element.android.libraries.ui.strings.CommonStrings
import io.element.android.libraries.usersearch.api.UserRepository
import io.element.android.services.apperror.api.AppErrorStateService
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import timber.log.Timber

private const val MAX_SUGGESTIONS_COUNT = 5
private const val M_DIRECT_EVENT_TYPE = "m.direct"

@AssistedInject
class DefaultInvitePeoplePresenter(
    @Assisted private val joinedRoom: JoinedRoom?,
    @Assisted private val roomId: RoomId,
    @Assisted private val sourceRoomId: RoomId?,
    @Assisted private val isStoa: Boolean,
    private val userRepository: UserRepository,
    private val coroutineDispatchers: CoroutineDispatchers,
    @SessionCoroutineScope private val sessionCoroutineScope: CoroutineScope,
    private val appErrorStateService: AppErrorStateService,
    private val matrixClient: MatrixClient,
    private val agentClusterRefreshSignal: AgentClusterRefreshSignal,
) : InvitePeoplePresenter {
    @AssistedFactory
    @ContributesBinding(SessionScope::class)
    interface Factory : InvitePeoplePresenter.Factory {
        override fun create(
            joinedRoom: JoinedRoom?,
            roomId: RoomId,
            sourceRoomId: RoomId?,
            isStoa: Boolean,
        ): DefaultInvitePeoplePresenter
    }

    @Composable
    override fun present(): InvitePeopleState {
        val roomMembers = remember { mutableStateOf<AsyncData<ImmutableList<RoomMember>>>(AsyncData.Loading()) }
        val selectedUsers = remember { mutableStateOf<ImmutableList<MatrixUser>>(persistentListOf()) }
        val searchResults = remember { mutableStateOf<SearchBarResultState<ImmutableList<InvitableUser>>>(SearchBarResultState.Initial) }
        val queryState = rememberTextFieldState()
        var searchActive by rememberSaveable { mutableStateOf(false) }
        val showSearchLoader = rememberSaveable { mutableStateOf(false) }
        val sendInvitesAction = remember { mutableStateOf<AsyncAction<Unit>>(AsyncAction.Uninitialized) }
        val createRoomFromDmAction = remember { mutableStateOf<AsyncAction<RoomId>>(AsyncAction.Uninitialized) }

        val recentDirectRooms by produceState(emptyList(), roomMembers.value) {
            if (roomMembers.value.isSuccess()) {
                val activeMemberIds = roomMembers.value.dataOrNull().orEmpty()
                    .filter { it.membership.isActive() }
                    .mapTo(mutableSetOf()) { it.userId }

                value = matrixClient.getRecentDirectRooms()
                    .filterNot { it.matrixUser.userId in activeMemberIds }
                    .take(MAX_SUGGESTIONS_COUNT)
                    .toList()
            }
        }

        // Convert recent direct rooms to InvitableUser for display
        val suggestions by remember {
            derivedStateOf {
                recentDirectRooms.map { recentDirectRoom ->
                    InvitableUser(
                        matrixUser = recentDirectRoom.matrixUser,
                        isSelected = recentDirectRoom.matrixUser in selectedUsers.value,
                        isAlreadyJoined = false,
                        isAlreadyInvited = false,
                        isUnresolved = false,
                    )
                }.toImmutableList()
            }
        }

        val room by produceState(if (joinedRoom != null) AsyncData.Success(joinedRoom) else AsyncData.Loading()) {
            if (joinedRoom == null) {
                val result = matrixClient.getJoinedRoom(roomId)
                value = if (result == null) {
                    AsyncData.Failure(Exception("Room not found"))
                } else {
                    AsyncData.Success(result)
                }
            }
        }

        // Seed pre-selection from the source room's active members minus self. The Stoa rail "+"
        // entry passes the room the flow was started from; the Home entry passes null and seeds
        // nothing. One-shot: it only runs when the selection is still empty, so the user's later
        // toggles are never overwritten.
        LaunchedEffect(sourceRoomId) {
            val source = sourceRoomId ?: return@LaunchedEffect
            if (selectedUsers.value.isNotEmpty()) return@LaunchedEffect
            val members = matrixClient.getJoinedRoom(source)
                ?.getMembers(limit = 100)
                ?.getOrNull()
                .orEmpty()
            val seed = members
                .filter { it.membership.isActive() }
                .filterNot { it.userId == matrixClient.sessionId }
                .map { it.toMatrixUser() }
            if (seed.isNotEmpty()) {
                selectedUsers.value = seed.toImmutableList()
            }
        }

        val selectedUserIdentities = produceState(
            emptyMap<MatrixUser, IdentityState?>().toImmutableMap(),
            selectedUsers.value,
        ) {
            val selected = selectedUsers.value

            val cached = value
                .filterKeys { it in selected }

            val uncached = selected
                .filterNot(cached::containsKey)
                .associateWith { user ->
                    matrixClient.encryptionService
                        .getUserIdentity(user.userId, fallbackToServer = false)
                        .getOrNull()
                }

            value = (cached + uncached).toImmutableMap()
        }

        val unknownUsers by remember {
            derivedStateOf {
                selectedUserIdentities.value
                    .filterValues { it == null }
                    .keys
                    .toImmutableList()
            }
        }

        LaunchedEffect(room.isSuccess()) {
            room.dataOrNull()?.let {
                fetchMembers(it, roomMembers)
            }
        }
        val searchQuery = queryState.text.toString()
        LaunchedEffect(searchQuery, roomMembers) {
            performSearch(
                searchResults = searchResults,
                roomMembers = roomMembers,
                selectedUsers = selectedUsers,
                showSearchLoader = showSearchLoader,
                searchQuery = searchQuery
            )
        }

        fun handleEvent(event: InvitePeopleEvent) {
            when (event) {
                // Dedicated `when` for exhaustivity.
                is DefaultInvitePeopleEvent -> when (event) {
                    is DefaultInvitePeopleEvent.OnSearchActiveChanged -> {
                        searchActive = event.active
                        if (!event.active) {
                            queryState.clearText()
                        }
                    }

                    is DefaultInvitePeopleEvent.ToggleUser -> {
                        selectedUsers.toggleUser(event.user)
                        searchResults.toggleUser(event.user)
                        // suggestions will automatically update via derivedStateOf when selectedUsers changes
                    }
                    is DefaultInvitePeopleEvent.DismissUnknownUsersModal -> {
                        sendInvitesAction.value = AsyncAction.Uninitialized
                    }
                    is DefaultInvitePeopleEvent.RemoveUnknownUsers -> {
                        val usersToRemove = selectedUsers.value.filter { it in unknownUsers }
                        usersToRemove.forEach { user ->
                            selectedUsers.toggleUser(user)
                            searchResults.toggleUser(user)
                        }
                        sendInvitesAction.value = AsyncAction.Uninitialized
                    }
                }
                is InvitePeopleEvent.SendInvites -> {
                    if (unknownUsers.isNotEmpty() && sendInvitesAction.value !is ConfirmingUnknownUserInvitation) {
                        sendInvitesAction.value = ConfirmingUnknownUserInvitation(
                            unknownUsers
                        )
                    } else {
                        room.dataOrNull()?.let {
                            sessionCoroutineScope.launch {
                                if (it.isDm()) {
                                    createRoomFromDm(it, selectedUsers.value, createRoomFromDmAction)
                                } else {
                                    sendInvites(it, selectedUsers.value, sendInvitesAction)
                                }
                            }
                        }
                    }
                }
                is InvitePeopleEvent.CloseSearch -> {
                    searchActive = false
                    queryState.clearText()
                }
                is InvitePeopleEvent.ClearError -> {
                    sendInvitesAction.value = AsyncAction.Uninitialized
                    createRoomFromDmAction.value = AsyncAction.Uninitialized
                }
            }
        }

        return DefaultInvitePeopleState(
            room = room.map { },
            canInvite = selectedUsers.value.isNotEmpty() && !sendInvitesAction.value.isLoading(),
            selectedUsers = selectedUsers.value,
            searchQuery = queryState,
            isSearchActive = searchActive,
            searchResults = searchResults.value,
            showSearchLoader = showSearchLoader.value,
            sendInvitesAction = sendInvitesAction.value,
            createRoomFromDmAction = createRoomFromDmAction.value,
            suggestions = suggestions,
            eventSink = ::handleEvent,
        )
    }

    private fun CoroutineScope.sendInvites(
        room: JoinedRoom,
        selectedUsers: List<MatrixUser>,
        sendInvitesAction: MutableState<AsyncAction<Unit>>,
    ) = launch {
        sendInvitesAction.runUpdatingState {
            val anyInviteFailed = selectedUsers
                .map { room.inviteUserById(it.userId) }
                .any { it.isFailure }

            if (anyInviteFailed) {
                appErrorStateService.showError(
                    titleRes = CommonStrings.common_unable_to_invite_title,
                    bodyRes = CommonStrings.common_unable_to_invite_message,
                )
            }

            // Stoa rooms are created is_direct, but the spike proved that does not mark the
            // creator's `m.direct` account data — that key is written by the creator only, and
            // keyed by the invitee. Do the read-modify-write merge after inviting so the rail's
            // isDm cluster predicate picks the room up once the invitee joins.
            // Guard on the flow identity (isStoa), NOT room.info().isDirect: the SDK leaves a
            // freshly-created Stoa room's m.direct unwritten (is_direct create only marks the room
            // when invitees are present at create-time, and Stoa invites at AddPeople), so
            // isDirect is false precisely because this merge has not run yet. See F1 ruling.
            if (isStoa) {
                var wroteDirect = false
                selectedUsers.forEach { user ->
                    wroteDirect = mergeMDirectAccountData(room.roomId, user.userId) || wroteDirect
                }
                if (wroteDirect) {
                    agentClusterRefreshSignal.requestRefresh()
                }
            }

            Result.success(Unit)
        }
    }

    /**
     * Merges [roomId] into the `m.direct` account-data map under [invitee], preserving any existing
     * entries. The event is keyed by the other user, matching the server evidence
     * (`{"@deckard:home.arpa": ["!roomId"]}`), and must be a global account-data read-modify-write.
     *
     * Returns true when the write succeeded. A failure is logged (never thrown), so the invite
     * coroutine is not killed and the caller can skip signalling a refresh — the room is already
     * created; a failed marker only delays clustering.
     */
    private suspend fun mergeMDirectAccountData(roomId: RoomId, invitee: UserId): Boolean {
        val existingJson = matrixClient.getAccountData(M_DIRECT_EVENT_TYPE).getOrNull()
        val current = existingJson
            ?.let { runCatching { Json.parseToJsonElement(it) }.getOrNull() as? JsonObject }
            ?: JsonObject(emptyMap())
        val roomIds = current[invitee.value]
            ?.let { runCatching { it as JsonArray }.getOrNull() }
            ?.mapNotNull { element -> (element as? JsonPrimitive)?.contentOrNull }
            ?.toMutableList()
            ?: mutableListOf()
        if (roomIds.none { it == roomId.value }) {
            roomIds.add(roomId.value)
        }
        val merged = buildJsonObject {
            current.forEach { (key, value) ->
                if (key == invitee.value) {
                    put(key, JsonArray(roomIds.map { JsonPrimitive(it) }))
                } else {
                    put(key, value)
                }
            }
            if (!current.containsKey(invitee.value)) {
                put(invitee.value, JsonArray(roomIds.map { JsonPrimitive(it) }))
            }
        }
        return matrixClient.setAccountData(M_DIRECT_EVENT_TYPE, merged.toString())
            .onFailure { error ->
                Timber.e(error, "Failed to update m.direct for invitee %s", invitee.value)
            }
            .isSuccess
    }

    private fun CoroutineScope.createRoomFromDm(
        currentRoom: JoinedRoom,
        selectedUsers: List<MatrixUser>,
        createRoomFromDmAction: MutableState<AsyncAction<RoomId>>,
    ) = launch {
        createRoomFromDmAction.runUpdatingState {
            val currentUsers = currentRoom.getMembers(limit = 100).getOrNull().orEmpty()
                .filter { it.membership.isActive() }
            val invitees = (currentUsers.map { it.userId } + selectedUsers.map { it.userId })
                .filter { it != matrixClient.sessionId }
                .distinct()
            matrixClient.createRoom(
                CreateRoomParameters(
                    name = null,
                    topic = null,
                    isEncrypted = true,
                    isDirect = false,
                    visibility = RoomVisibility.Private,
                    preset = RoomPreset.PRIVATE_CHAT,
                    invite = invitees,
                    avatar = null,
                    joinRuleOverride = JoinRule.Invite,
                    historyVisibilityOverride = RoomHistoryVisibility.Invited,
                    isSpace = false,
                )
            )
        }
    }

    @JvmName("toggleUserInSelectedUsers")
    private fun MutableState<ImmutableList<MatrixUser>>.toggleUser(user: MatrixUser) {
        value = if (value.contains(user)) {
            value.filterNot { it.userId == user.userId }
        } else {
            value + user
        }.toImmutableList()
    }

    @JvmName("toggleUserInSearchResults")
    private fun MutableState<SearchBarResultState<ImmutableList<InvitableUser>>>.toggleUser(user: MatrixUser) {
        val existingResults = value
        if (existingResults is SearchBarResultState.Results) {
            value = SearchBarResultState.Results(
                existingResults.results.map { iu ->
                    if (iu.matrixUser == user) {
                        iu.copy(isSelected = !iu.isSelected)
                    } else {
                        iu
                    }
                }.toImmutableList()
            )
        }
    }

    private suspend fun performSearch(
        searchResults: MutableState<SearchBarResultState<ImmutableList<InvitableUser>>>,
        roomMembers: MutableState<AsyncData<ImmutableList<RoomMember>>>,
        selectedUsers: MutableState<ImmutableList<MatrixUser>>,
        showSearchLoader: MutableState<Boolean>,
        searchQuery: String,
    ) = withContext(coroutineDispatchers.io) {
        searchResults.value = SearchBarResultState.Initial
        showSearchLoader.value = false
        val joinedMembers = roomMembers.value.dataOrNull().orEmpty()

        userRepository.search(searchQuery).onEach { state ->
            showSearchLoader.value = state.isSearching
            searchResults.value = when {
                state.results.isEmpty() && state.isSearching -> SearchBarResultState.Initial
                state.results.isEmpty() && !state.isSearching -> SearchBarResultState.NoResultsFound
                else -> SearchBarResultState.Results(state.results.map { result ->
                    val existingMembership = joinedMembers.firstOrNull { j -> j.userId == result.matrixUser.userId }?.membership
                    val isJoined = existingMembership == RoomMembershipState.JOIN
                    val isInvited = existingMembership == RoomMembershipState.INVITE
                    InvitableUser(
                        matrixUser = result.matrixUser,
                        isSelected = selectedUsers.value.contains(result.matrixUser),
                        isAlreadyJoined = isJoined,
                        isAlreadyInvited = isInvited,
                        isUnresolved = result.isUnresolved,
                    )
                }.toImmutableList())
            }
        }.launchIn(this)
    }

    private suspend fun fetchMembers(
        room: JoinedRoom,
        roomMembers: MutableState<AsyncData<ImmutableList<RoomMember>>>
    ) {
        suspend {
            room.filterMembers("", coroutineDispatchers.io).toImmutableList()
        }.runCatchingUpdatingState(roomMembers)
    }
}
