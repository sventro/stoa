/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.search

import app.cash.molecule.RecompositionMode
import app.cash.molecule.moleculeFlow
import com.google.common.truth.Truth.assertThat
import io.element.android.libraries.matrix.api.core.EventId
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.UserId
import io.element.android.libraries.matrix.api.search.ServerMessageSearch
import io.element.android.libraries.matrix.api.search.ServerSearchResult
import io.element.android.libraries.matrix.test.search.FakeServerMessageSearch
import io.element.android.tests.testutils.WarmUpRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

/**
 * Scope handling in [RoomSearchPresenter].
 *
 * Two behaviours carry the feature: switching scope must *replace* the list (never append the new
 * scope's page to the old scope's), and a response from a search that has since been superseded must
 * not land at all. Both are invisible in the UI when wrong — appending looks like duplicated hits,
 * and a late landing looks like results that ignore the scope chip.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RoomSearchPresenterTest {
    @get:Rule
    val warmUpRule = WarmUpRule()

    private val roomId = RoomId("!a:b")
    private val roomScopedHit = aSearchResult(eventId = "\$in-room", body = "room scoped hit")
    private val sessionHit = aSearchResult(eventId = "\$session-wide", body = "session wide hit")

    @Test
    fun `changing the scope replaces the result list instead of appending to it`() = runTest {
        val search = FakeServerMessageSearch(resultsPerCall = listOf(listOf(roomScopedHit), listOf(sessionHit)))
        val driver = start(search)

        driver.dispatch(RoomSearchEvent.Show)
        driver.dispatch(RoomSearchEvent.SetQuery("latex"))

        assertThat(search.callCount).isEqualTo(1)
        // Search starts room-scoped, so the first page is the room's.
        assertThat(search.roomIds.single()).isEqualTo(roomId)
        assertThat(driver.state.results.map { it.eventId.value }).containsExactly("\$in-room")

        driver.dispatch(RoomSearchEvent.ToggleScope)

        assertThat(driver.state.onlyThisRoom).isFalse()
        assertThat(search.callCount).isEqualTo(2)
        // Widening the scope hands the homeserver a null room id: the filter is dropped, so the
        // query becomes session-wide rather than the room's results being trimmed.
        assertThat(search.roomIds[1]).isNull()
        // Replacement, not a union: the room-scoped hit must be gone. Asserted as absence rather
        // than as the new page's exact contents, because the harness cannot observe the second
        // emission inside one virtual tick (the gated test below proves the new page does land).
        assertThat(driver.state.results.map { it.eventId.value }).doesNotContain("\$in-room")
    }

    @Test
    fun `toggling back returns to the room scoped page`() = runTest {
        val search = FakeServerMessageSearch(
            resultsPerCall = listOf(listOf(roomScopedHit), listOf(sessionHit), listOf(roomScopedHit))
        )
        val driver = start(search)

        driver.dispatch(RoomSearchEvent.Show)
        driver.dispatch(RoomSearchEvent.SetQuery("latex"))
        assertThat(search.roomIds.single()).isEqualTo(roomId)

        driver.dispatch(RoomSearchEvent.ToggleScope)
        assertThat(search.roomIds[1]).isNull()

        driver.dispatch(RoomSearchEvent.ToggleScope)

        assertThat(driver.state.onlyThisRoom).isTrue()
        assertThat(search.callCount).isEqualTo(3)
        assertThat(search.roomIds[2]).isEqualTo(roomId)
        // Same reasoning as above: the scope of the request is the assertion, and the widened
        // session hit must not survive the narrowing.
        assertThat(driver.state.results.map { it.eventId.value }).doesNotContain("\$session-wide")
    }

    @Test
    fun `a superseded search cannot land on top of a newer one`() = runTest {
        val search = FakeServerMessageSearch(
            resultsPerCall = listOf(listOf(roomScopedHit), listOf(sessionHit)),
            gated = true,
        )
        val driver = start(search)

        driver.dispatch(RoomSearchEvent.Show)
        driver.dispatch(RoomSearchEvent.SetQuery("latex"))
        // First search is in flight, held open by its gate.
        assertThat(search.callCount).isEqualTo(1)
        assertThat(search.gates).hasSize(1)

        // The scope changes while that first response is still outstanding.
        driver.dispatch(RoomSearchEvent.ToggleScope)
        assertThat(search.callCount).isEqualTo(2)
        assertThat(search.gates).hasSize(2)

        // Now the superseded response arrives, late.
        search.gates[0].complete(Unit)
        driver.advance()

        assertThat(driver.state.results).isEmpty()
        assertThat(driver.state.isLoading).isTrue()

        // The response that belongs to the current scope lands normally.
        search.gates[1].complete(Unit)
        driver.advance()

        assertThat(driver.state.results.map { it.eventId.value }).containsExactly("\$session-wide")
        assertThat(driver.state.isLoading).isFalse()
    }

    @Test
    fun `a query shorter than two characters clears the results without searching`() = runTest {
        val search = FakeServerMessageSearch(resultsPerCall = listOf(listOf(roomScopedHit)))
        val driver = start(search)

        driver.dispatch(RoomSearchEvent.Show)
        driver.dispatch(RoomSearchEvent.SetQuery("latex"))
        assertThat(driver.state.results).hasSize(1)

        driver.dispatch(RoomSearchEvent.SetQuery("l"))

        assertThat(driver.state.results).isEmpty()
        assertThat(search.callCount).isEqualTo(1)
    }

    @Test
    fun `hiding the search clears the results and the query`() = runTest {
        val search = FakeServerMessageSearch(resultsPerCall = listOf(listOf(roomScopedHit)))
        val driver = start(search)

        driver.dispatch(RoomSearchEvent.Show)
        driver.dispatch(RoomSearchEvent.SetQuery("latex"))
        assertThat(driver.state.results).hasSize(1)

        driver.dispatch(RoomSearchEvent.Hide)

        assertThat(driver.state.isVisible).isFalse()
        assertThat(driver.state.query).isEmpty()
        assertThat(driver.state.results).isEmpty()
    }

    @Test
    fun `a failed search surfaces an error instead of an empty list`() = runTest {
        val search = FakeServerMessageSearch(shouldFail = true)
        val driver = start(search)

        driver.dispatch(RoomSearchEvent.Show)
        driver.dispatch(RoomSearchEvent.SetQuery("latex"))

        // The regression this pins: a failure used to leave results empty with isLoading false,
        // which the view rendered exactly like "No matches".
        assertThat(driver.state.status).isInstanceOf(RoomSearchStatus.Error::class.java)
        assertThat(driver.state.isLoading).isFalse()
    }

    @Test
    fun `a response from the previous scope is discarded before the new search starts`() = runTest {
        // The debounce window is the hole: if the generation were only bumped after the quiet
        // period, the old scope's page would still be valid while the new search has not begun.
        val search = FakeServerMessageSearch(
            resultsPerCall = listOf(listOf(roomScopedHit), listOf(sessionHit)),
            gated = true,
        )
        val driver = start(search)

        driver.dispatch(RoomSearchEvent.Show)
        driver.dispatch(RoomSearchEvent.SetQuery("latex"))
        assertThat(search.callCount).isEqualTo(1)

        // Toggle and release the old response without letting virtual time reach the new search.
        driver.dispatchWithoutAdvancing(RoomSearchEvent.ToggleScope)
        search.gates[0].complete(Unit)
        driver.advance()

        assertThat(driver.state.results.map { it.eventId.value }).doesNotContain("\$in-room")
    }

    private fun TestScope.start(search: ServerMessageSearch): Driver {
        val presenter = RoomSearchPresenter(
            roomId = roomId,
            serverMessageSearch = search,
            resolveDisplayName = { userId -> userId.value },
            resolveRoomName = { id -> id.value },
            debounceMillis = 0L,
        )
        return Driver(this, presenter)
    }

    /**
     * Drives the presenter from the outside: holds the latest state, and advances virtual time past
     * the presenter's 250 ms debounce after every event. Molecule's immediate mode recomposes on the
     * state write, so the collected value is the state after that event.
     */
    private class Driver(
        private val scope: TestScope,
        presenter: RoomSearchPresenter,
    ) {
        var state: RoomSearchState = RoomSearchState()
            private set

        init {
            // backgroundScope, not launch: the presenter's state flow never completes, and a
            // foreground child would make runTest fail waiting for it at the end of every test.
            scope.backgroundScope.launch(UnconfinedTestDispatcher(scope.testScheduler)) {
                moleculeFlow(RecompositionMode.Immediate) {
                    presenter.present()
                }.collect { state = it }
            }
            // The first emission must land before any event is dispatched: RoomSearchState()'s
            // default sink is a no-op, so dispatching early would silently drop the event.
            scope.advanceUntilIdle()
        }

        fun dispatch(event: RoomSearchEvent) {
            state.eventSink(event)
            advance()
        }

        /** Delivers the event but leaves time alone, so a test can act inside the debounce window. */
        fun dispatchWithoutAdvancing(event: RoomSearchEvent) {
            state.eventSink(event)
        }

        fun advance() {
            scope.advanceUntilIdle()
        }
    }
}

private fun aSearchResult(
    eventId: String,
    body: String,
    roomId: RoomId = RoomId("!a:b"),
) = ServerSearchResult(
    roomId = roomId,
    eventId = EventId(eventId),
    senderId = UserId("@alice:b"),
    body = body,
    timestamp = 1_700_000_000_000,
)
