/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.slashcommands.impl

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.element.android.libraries.di.annotations.AppCoroutineScope
import io.element.android.libraries.preferences.api.store.PreferenceDataStoreFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

private val usageMapKey = stringPreferencesKey("command_usage_map")

/**
 * How many times each command has been inserted, persisted as a single delimiter-encoded string so
 * both the autocomplete and the menu share one frequency source without N DataStore reads per
 * keystroke.
 *
 * The canonical counts live in an in-memory mirror ([count] reads it synchronously — never suspends,
 * so the per-keystroke suggestion merge stays on the cheap path). [recordUsage] bumps the mirror
 * immediately and writes through on a background coroutine, so a menu tap never awaits disk.
 * [ensureLoaded] seeds the mirror from disk exactly once (idempotent); [flush] joins any in-flight
 * write and exists for tests and a graceful shutdown path.
 *
 * ponytail: counts are encoded "command\u001fcount" joined by "\n" — a single stringPreferencesKey, no
 * JSON/serialization dependency in this module. Counters are disposable (a corrupt/unknown entry is
 * ignored, not migrated).
 */
@Inject
@SingleIn(AppScope::class)
class CommandUsageStore(
    preferenceDataStoreFactory: PreferenceDataStoreFactory,
    @AppCoroutineScope private val appCoroutineScope: CoroutineScope,
) {
    private val store = preferenceDataStoreFactory.create("command_usage")

    private val counts = mutableMapOf<String, Int>()
    private val loaded = AtomicBoolean(false)
    private val writeJob = AtomicReference<Job?>(null)

    /** Idempotent one-shot seed from disk; a no-op after the first call. */
    suspend fun ensureLoaded() {
        if (!loaded.compareAndSet(false, true)) return
        val raw = store.data.first()[usageMapKey] ?: return
        counts.putAll(decode(raw))
    }

    /** The current count for [command], or 0 — synchronous, no disk access. */
    fun count(command: String): Int = counts[command] ?: 0

    /** Bumps the in-memory mirror and schedules a non-blocking write-through. */
    fun recordUsage(command: String) {
        counts[command] = (counts[command] ?: 0) + 1
        writeJob.set(appCoroutineScope.launch { persist() })
    }

    /** Joins any in-flight write; used at shutdown and in tests. */
    suspend fun flush() {
        writeJob.get()?.join()
    }

    private suspend fun persist() {
        val snapshot = encode(counts)
        store.edit { prefs -> prefs[usageMapKey] = snapshot }
    }

    private fun encode(map: Map<String, Int>): String =
        map.entries.joinToString("\n") { (command, count) -> "$command\u001f$count" }

    private fun decode(raw: String): Map<String, Int> {
        val result = mutableMapOf<String, Int>()
        for (entry in raw.split("\n")) {
            val parts = entry.split("\u001f")
            if (parts.size != 2) continue
            val count = parts[1].toIntOrNull() ?: continue
            result[parts[0]] = count
        }
        return result
    }
}
