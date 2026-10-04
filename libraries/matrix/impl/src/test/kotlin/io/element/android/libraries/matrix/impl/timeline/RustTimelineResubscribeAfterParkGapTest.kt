/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

@file:OptIn(ExperimentalCoroutinesApi::class)

package io.element.android.libraries.matrix.impl.timeline

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import io.element.android.libraries.matrix.api.room.JoinedRoom
import io.element.android.libraries.matrix.api.timeline.MatrixTimelineItem
import io.element.android.libraries.matrix.api.timeline.Timeline
import io.element.android.libraries.matrix.impl.fixtures.fakes.FakeFfiRoomListService
import io.element.android.libraries.matrix.impl.fixtures.fakes.FakeFfiTimelineItem
import io.element.android.libraries.matrix.impl.room.RoomContentForwarder
import io.element.android.libraries.matrix.test.room.FakeJoinedRoom
import io.element.android.libraries.matrix.test.room.aRoomInfo
import io.element.android.services.toolbox.test.systemclock.FakeSystemClock
import io.element.android.tests.testutils.testCoroutineDispatchers
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.matrix.rustcomponents.sdk.NoHandle
import org.matrix.rustcomponents.sdk.PaginationStatusListener
import org.matrix.rustcomponents.sdk.TaskHandle
import org.matrix.rustcomponents.sdk.TimelineDiff
import org.matrix.rustcomponents.sdk.TimelineItem
import org.matrix.rustcomponents.sdk.TimelineListener
import org.matrix.rustcomponents.sdk.Timeline as InnerTimeline

/**
 * Probe (a) of the retention-v2 build. When a room is parked, its Kotlin diff collector dies with
 * the composition (TimelineItemsSubscriber's refcount hits zero and the listener's TaskHandle is
 * dropped) while the Rust timeline keeps processing sync internally. On reactivation the flow is
 * re-collected. The properties that make retention work:
 *
 * 1. The FIRST re-collect emission is the replay cache's last-known list — the frozen frame-1
 *    render. It must be non-empty: an empty first emission is the cold-flash bug returning.
 * 2. The SDK pushes a Reset with the CURRENT store to the new listener, so the list converges to
 *    current within one diff cycle — the room does not stay stale.
 *
 * [StoreResettingFfiTimeline] mirrors the real SDK listener contract: addListener immediately
 * pushes a Reset of the current store, and destroying the handle detaches the listener (so a
 * parked room processes no diffs).
 */
class RustTimelineResubscribeAfterParkGapTest {

    @Test
    fun `re-collecting timelineItems after a park gap renders frame-1 content and converges to current`() = runTest {
        // The Rust-side store: 2 items when the room is first visited and parked; 3 by the time
        // it is reactivated (sync moved on during the park gap).
        val inner = StoreResettingFfiTimeline(initialStore = listOf(FakeFfiTimelineItem(), FakeFfiTimelineItem()))
        val sut = createRustTimeline(inner = inner, coroutineScope = backgroundScope)

        // First visit: collect, receive the initial Reset (2 items), then park — the collect is
        // cancelled exactly as the room's composition is disposed when its element is stashed.
        val firstVisit = launch { sut.timelineItems.collect {} }
        runCurrent()
        // The park gap: the store moves on with NO Kotlin collector alive.
        inner.store = listOf(FakeFfiTimelineItem(), FakeFfiTimelineItem(), FakeFfiTimelineItem())

        // Second visit: re-collect.
        sut.timelineItems.test {
            // Frame 1 comes from the replay cache: the last list the room saw. The post-processors
            // decorate it with the standard virtuals (backward loading indicator, typing
            // notification), so count the room's own items: exactly 2, non-empty — the frozen-
            // timeline first render retention ships. An empty or absent first emission is the
            // cold-flash bug.
            val frameOne = awaitItem()
            assertThat(frameOne.count { it !is MatrixTimelineItem.Virtual }).isEqualTo(2)
            // The SDK pushes a Reset of the current store to the new listener: the list
            // converges to current (3 room items) within one diff cycle — never stale.
            val converged = awaitItem()
            assertThat(converged.count { it !is MatrixTimelineItem.Virtual }).isEqualTo(3)
            cancelAndIgnoreRemainingEvents()
        }
        firstVisit.cancel()
    }

    @Test
    fun `a parked timeline processes no diffs — the listener detaches with the handle`() = runTest {
        val inner = StoreResettingFfiTimeline(initialStore = emptyList())
        val sut = createRustTimeline(inner = inner, coroutineScope = backgroundScope)

        val collector = launch { sut.timelineItems.collect {} }
        runCurrent()
        assertThat(inner.hasListener).isTrue()
        collector.cancel()
        runCurrent()
        // The subscriber's refcount dropped to zero: the handle was destroyed and the listener
        // detached. A parked room holds no live diff path (bounded memory for the parked tier).
        assertThat(inner.hasListener).isFalse()
        // Store mutation with no listener is a no-op on the Kotlin side — it cannot crash or
        // resurrect processing.
        inner.store = listOf(FakeFfiTimelineItem())
    }
}

/**
 * A fake uniffi timeline with the real SDK's listener semantics: the store is the Rust-side
 * item storage; [addListener] immediately pushes a [TimelineDiff.Reset] of the current store to
 * the new listener, and destroying the returned handle detaches the listener.
 */
private class StoreResettingFfiTimeline(
    initialStore: List<TimelineItem>,
) : InnerTimeline(NoHandle) {
    var store: List<TimelineItem> = initialStore
        set(value) {
            field = value
            listener?.onUpdate(listOf(TimelineDiff.Reset(value)))
        }

    var listener: TimelineListener? = null
        private set

    val hasListener: Boolean get() = listener != null

    override suspend fun addListener(listener: TimelineListener): TaskHandle {
        this.listener = listener
        // The real SDK sends the full current list to a new listener.
        listener.onUpdate(listOf(TimelineDiff.Reset(store)))
        return DetachingTaskHandle { if (this.listener === listener) this.listener = null }
    }

    private var paginationStatusListener: PaginationStatusListener? = null

    override suspend fun subscribeToBackPaginationStatus(listener: PaginationStatusListener): TaskHandle {
        this.paginationStatusListener = listener
        return DetachingTaskHandle { if (this.paginationStatusListener === listener) this.paginationStatusListener = null }
    }

    override suspend fun paginateBackwards(numEvents: UShort): Boolean = true

    override suspend fun fetchMembers() = Unit
}

private class DetachingTaskHandle(private val onDetach: () -> Unit) : TaskHandle(NoHandle) {
    override fun cancel() = Unit
    override fun destroy() = onDetach()
}

private fun TestScope.createRustTimeline(
    inner: InnerTimeline,
    mode: Timeline.Mode = Timeline.Mode.Live,
    joinedRoom: JoinedRoom = FakeJoinedRoom().apply { givenRoomInfo(aRoomInfo()) },
    coroutineScope: CoroutineScope = backgroundScope,
    dispatcher: CoroutineDispatcher = testCoroutineDispatchers().io,
    roomContentForwarder: RoomContentForwarder = RoomContentForwarder(FakeFfiRoomListService()),
): RustTimeline {
    return RustTimeline(
        inner = inner,
        mode = mode,
        systemClock = FakeSystemClock(),
        joinedRoom = joinedRoom,
        coroutineScope = coroutineScope,
        dispatcher = dispatcher,
        roomContentForwarder = roomContentForwarder,
    )
}