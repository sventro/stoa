/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.push.impl.workmanager

import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.workDataOf
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesBinding
import io.element.android.libraries.matrix.api.core.EventId
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.SessionId
import io.element.android.libraries.workmanager.api.WorkManagerRequestBuilder
import io.element.android.libraries.workmanager.api.WorkManagerRequestWrapper
import io.element.android.libraries.workmanager.api.WorkManagerRequestType
import io.element.android.libraries.workmanager.api.WorkManagerWorkerType
import io.element.android.libraries.workmanager.api.workManagerTag
import java.util.concurrent.TimeUnit

/**
 * FORK (Stoa): schedules the delayed re-resolution of a message notification. A streamed message is
 * posted as an opening fragment and then edited; the push only covers the first event, so the
 * notification is refreshed a few times to let it catch up with the final text.
 */
interface RefreshStreamedNotificationRequestBuilder : WorkManagerRequestBuilder {
    fun interface Factory {
        fun create(sessionId: SessionId, roomId: RoomId, eventId: EventId, round: Int): RefreshStreamedNotificationRequestBuilder
    }

    companion object {
        const val SESSION_ID = "session_id"
        const val ROOM_ID = "room_id"
        const val EVENT_ID = "event_id"
        const val ROUND = "round"
        const val DELAY_SECONDS = 6L
        const val MAX_ROUNDS = 6
    }
}

@AssistedInject
class DefaultRefreshStreamedNotificationRequestBuilder(
    @Assisted private val sessionId: SessionId,
    @Assisted private val roomId: RoomId,
    @Assisted private val eventId: EventId,
    @Assisted private val round: Int,
) : RefreshStreamedNotificationRequestBuilder {
    @AssistedFactory
    @ContributesBinding(AppScope::class)
    interface Factory : RefreshStreamedNotificationRequestBuilder.Factory {
        override fun create(
            sessionId: SessionId,
            roomId: RoomId,
            eventId: EventId,
            round: Int,
        ): DefaultRefreshStreamedNotificationRequestBuilder
    }

    override suspend fun build(): Result<List<WorkManagerRequestWrapper>> {
        val request = OneTimeWorkRequestBuilder<RefreshStreamedNotificationWorker>()
            .setInputData(
                workDataOf(
                    RefreshStreamedNotificationRequestBuilder.SESSION_ID to sessionId.value,
                    RefreshStreamedNotificationRequestBuilder.ROOM_ID to roomId.value,
                    RefreshStreamedNotificationRequestBuilder.EVENT_ID to eventId.value,
                    RefreshStreamedNotificationRequestBuilder.ROUND to round,
                )
            )
            .setInitialDelay(RefreshStreamedNotificationRequestBuilder.DELAY_SECONDS, TimeUnit.SECONDS)
            .setTraceTag(workManagerTag(sessionId, WorkManagerRequestType.NOTIFICATION_REFRESH))
            .build()
        val type = WorkManagerWorkerType.Unique(
            name = "notification-refresh-${sessionId.value}-${eventId.value}-$round",
            policy = ExistingWorkPolicy.KEEP,
        )
        return Result.success(listOf(WorkManagerRequestWrapper(request, type)))
    }
}
