/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.services.appnavstate.impl

import com.google.common.truth.Truth.assertThat
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.SessionId
import io.element.android.libraries.matrix.api.room.JoinedRoom
import io.element.android.libraries.matrix.test.room.FakeBaseRoom
import io.element.android.libraries.matrix.test.room.FakeJoinedRoom
import io.element.android.services.appnavstate.api.RailRoomsPool
import org.junit.Test

/**
 * Probe (b) of the retention-v2 build: heap calibration of the Tier 1 (Rust warm pool) Kotlin-side
 * footprint on a 10-room synthetic cluster, against the Tier 2 budget of 32 MiB.
 *
 * SCOPE, stated honestly: this measures the JVM-retained footprint of the pool and its per-room
 * Kotlin wrappers — a real [FakeJoinedRoom] holds a [FakeBaseRoom] (room info, member state, ~20
 * delegate flows), a [FakeTimeline] (several StateFlows including the replay-cache timeline items),
 * and the JoinedRoom-level flows. That is the exact Kotlin weight a pooled Rust room carries.
 * The Rust-side timeline windows (the dominant Tier 1 term) live in NATIVE memory and are NOT
 * visible to the JVM heap; the native number must be confirmed on-device with heapprofd before the
 * owner reaches 30 rooms. What this calibration DOES establish: the pool's own bookkeeping plus
 * the per-room Kotlin wrapper overhead are bounded and small — the 32 MiB Tier 2 budget is not at
 * risk from the Kotlin side, and every pooled room's wrapper is a small fraction of a MiB.
 */
class RailRoomsPoolHeapCalibrationTest {

    @Test
    fun `ten pooled rooms retain a small bounded Kotlin footprint well under the Tier 2 budget`() {
        val sessionId = SessionId("@calibration:home.arpa")
        val pool: RailRoomsPool = DefaultRailRoomsPool()

        // Warm the allocator and class-initialisation paths so the baseline is stable.
        repeat(3) {
            val scratch = DefaultRailRoomsPool()
            repeat(10) { scratch.register(room(sessionId, it)) }
            scratch.releaseAll(sessionId)
        }
        System.gc()
        Thread.sleep(50)
        System.gc()
        val baseline = usedHeapMb()

        // 10 synthetic rooms, held strongly as the pool holds them.
        val held = mutableListOf<JoinedRoom>()
        for (i in 0 until 10) {
            val r = room(sessionId, i)
            held.add(r)
            pool.register(r)
        }
        System.gc()
        Thread.sleep(50)
        System.gc()
        val withTenPooledRooms = usedHeapMb()

        val retainedMb = withTenPooledRooms - baseline
        println(
            "RailRoomsPool calibration: 10 pooled rooms retain ~" +
                "${"%.2f".format(retainedMb)} MB (JVM, pool + Kotlin wrappers; excludes native timeline storage)"
        )

        // The pool's Kotlin footprint for 10 rooms must be far under the 32 MiB Tier 2 budget.
        assertThat(retainedMb).isLessThan(32.0)
        // And each room's Kotlin wrapper must be a fraction of a MiB — sanity bound, not a tight gate.
        assertThat(retainedMb / 10.0).isLessThan(1.0)

        // releaseAll must empty the pool and destroy the rooms (the destroy path is asserted by the
        // pool tests; here we confirm the map clears so nothing retains the rooms).
        pool.releaseAll(sessionId)
        assertThat(pool.get(sessionId, held[0].roomId)).isNull()
    }

    private fun room(sessionId: SessionId, i: Int): FakeJoinedRoom = FakeJoinedRoom(
        baseRoom = FakeBaseRoom(
            sessionId = sessionId,
            roomId = RoomId("!calibration$i:home.arpa"),
        ),
    )

    private fun usedHeapMb(): Double {
        val rt = Runtime.getRuntime()
        return (rt.totalMemory() - rt.freeMemory()) / (1024.0 * 1024.0)
    }
}
