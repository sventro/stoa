/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

@file:OptIn(ExperimentalCoroutinesApi::class)

package io.element.android.libraries.slashcommands.impl

import com.google.common.truth.Truth.assertThat
import io.element.android.libraries.preferences.api.store.PreferenceDataStoreFactory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Test

class CommandUsageStoreTest {
    @Test
    fun `count is zero before the mirror is loaded`() = runTest {
        val sut = createStore()
        assertThat(sut.count("/status")).isEqualTo(0)
    }

    @Test
    fun `recordUsage bumps the in-memory mirror synchronously`() = runTest {
        val sut = createStore()
        sut.recordUsage("/status")
        sut.recordUsage("/status")
        sut.recordUsage("/model")
        // The mirror is updated synchronously, before any disk write is flushed.
        assertThat(sut.count("/status")).isEqualTo(2)
        assertThat(sut.count("/model")).isEqualTo(1)
        assertThat(sut.count("/unknown")).isEqualTo(0)
        sut.flush()
    }

    @Test
    fun `counts survive store recreation`() = runTest {
        val factory = InMemoryPreferenceDataStoreFactory()
        val first = createStore(factory)
        first.recordUsage("/status")
        first.recordUsage("/model")
        first.flush()

        // A fresh store over the same backing store re-reads the persisted counts.
        val second = createStore(factory)
        second.ensureLoaded()
        assertThat(second.count("/status")).isEqualTo(1)
        assertThat(second.count("/model")).isEqualTo(1)
    }

    @Test
    fun `ensureLoaded is idempotent and does not clobber fresh bumps`() = runTest {
        val factory = InMemoryPreferenceDataStoreFactory()
        val first = createStore(factory)
        first.recordUsage("/status")
        first.flush()

        val second = createStore(factory)
        second.ensureLoaded()
        assertThat(second.count("/status")).isEqualTo(1)
        second.recordUsage("/status")
        second.ensureLoaded() // no-op: must not reset the mirror
        assertThat(second.count("/status")).isEqualTo(2)
        second.flush()
    }

    private fun kotlinx.coroutines.test.TestScope.createStore(
        factory: PreferenceDataStoreFactory = InMemoryPreferenceDataStoreFactory(),
    ) = CommandUsageStore(
        preferenceDataStoreFactory = factory,
        appCoroutineScope = this,
    )
}
