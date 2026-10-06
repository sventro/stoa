/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.slashcommands.impl

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import io.element.android.libraries.preferences.api.store.PreferenceDataStoreFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * An in-memory [PreferenceDataStoreFactory] that reuses one [DataStore] per name, so stores created
 * over the same name share state (persistence across store recreation) without touching the
 * AndroidX disk DataStore — whose Windows rename path is broken on this host.
 */
internal class InMemoryPreferenceDataStoreFactory : PreferenceDataStoreFactory {
    private val stores = mutableMapOf<String, DataStore<Preferences>>()
    override fun create(name: String): DataStore<Preferences> =
        stores.getOrPut(name) { InMemoryPreferenceDataStore() }
}

private class InMemoryPreferenceDataStore : DataStore<Preferences> {
    private val state = MutableStateFlow(emptyPreferences())
    override val data: Flow<Preferences> = state
    override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences {
        val result = transform(state.value)
        state.value = result
        return result
    }
}
