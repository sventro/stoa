/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.push.impl.workmanager

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.binding
import io.element.android.libraries.di.annotations.ApplicationContext
import io.element.android.libraries.matrix.api.core.EventId
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.SessionId
import io.element.android.libraries.push.impl.db.PushRequest
import io.element.android.libraries.push.impl.history.PushHistoryService
import io.element.android.libraries.push.impl.notifications.ActiveNotificationsProvider
import io.element.android.libraries.push.impl.push.PushRequestStatus
import io.element.android.libraries.workmanager.api.WorkManagerScheduler
import io.element.android.libraries.workmanager.api.di.MetroWorkerFactory
import io.element.android.libraries.workmanager.api.di.WorkerKey
import io.element.android.services.toolbox.api.systemclock.SystemClock
import timber.log.Timber

/**
 * FORK (Stoa): re-resolves a message notification a few seconds after it was shown, so a streamed
 * message that is still being edited (Hermes posts an opening fragment and then edits it) gets the
 * displayed text updated. Each run re-queues the push request as pending and triggers the regular
 * notification sync; the resolver picks up the newest edit and the drawer replaces the body in place.
 */
@AssistedInject
class RefreshStreamedNotificationWorker(
    @Assisted private val params: WorkerParameters,
    @ApplicationContext private val context: Context,
    private val activeNotificationsProvider: ActiveNotificationsProvider,
    private val pushHistoryService: PushHistoryService,
    private val systemClock: SystemClock,
    private val workManagerScheduler: WorkManagerScheduler,
    private val syncPendingNotificationsRequestBuilderFactory: SyncPendingNotificationsRequestBuilder.Factory,
    private val refreshStreamedNotificationRequestBuilderFactory: RefreshStreamedNotificationRequestBuilder.Factory,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val sessionId = inputData.getString(RefreshStreamedNotificationRequestBuilder.SESSION_ID)?.let(::SessionId) ?: return Result.success()
        val roomId = inputData.getString(RefreshStreamedNotificationRequestBuilder.ROOM_ID)?.let(::RoomId) ?: return Result.success()
        val eventId = inputData.getString(RefreshStreamedNotificationRequestBuilder.EVENT_ID)?.let(::EventId) ?: return Result.success()
        val round = inputData.getInt(RefreshStreamedNotificationRequestBuilder.ROUND, 1)

        // The notification has been read or dismissed: nothing left to update.
        val isNotificationDisplayed = activeNotificationsProvider.getAllMessageNotificationsForRoom(sessionId, roomId).isNotEmpty()
        if (!isNotificationDisplayed) {
            Timber.d("RefreshStreamedNotificationWorker: no notification for $roomId, stopping")
            return Result.success()
        }

        Timber.d("RefreshStreamedNotificationWorker: refreshing $eventId round $round")
        pushHistoryService.insertOrUpdatePushRequest(
            PushRequest(
                pushDate = systemClock.epochMillis(),
                providerInfo = PROVIDER_INFO,
                eventId = eventId.value,
                roomId = roomId.value,
                sessionId = sessionId.value,
                status = PushRequestStatus.PENDING.value,
                retries = 0L,
            )
        ).onFailure { Timber.e(it, "RefreshStreamedNotificationWorker: could not re-queue $eventId") }

        workManagerScheduler.submit(syncPendingNotificationsRequestBuilderFactory.create(sessionId))

        if (round < RefreshStreamedNotificationRequestBuilder.MAX_ROUNDS) {
            workManagerScheduler.submit(
                refreshStreamedNotificationRequestBuilderFactory.create(
                    sessionId = sessionId,
                    roomId = roomId,
                    eventId = eventId,
                    round = round + 1,
                )
            )
        }
        return Result.success()
    }

    @ContributesIntoMap(AppScope::class, binding = binding<MetroWorkerFactory.WorkerInstanceFactory<*>>())
    @WorkerKey(RefreshStreamedNotificationWorker::class)
    @AssistedFactory
    interface Factory : MetroWorkerFactory.WorkerInstanceFactory<RefreshStreamedNotificationWorker>

    companion object {
        private const val PROVIDER_INFO = "streamed-edit-refresh"
    }
}
