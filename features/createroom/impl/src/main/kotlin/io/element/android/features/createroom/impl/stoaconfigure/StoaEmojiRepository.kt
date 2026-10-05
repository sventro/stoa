/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.createroom.impl.stoaconfigure

import android.content.Context
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import io.element.android.libraries.core.coroutine.CoroutineDispatchers
import io.element.android.libraries.di.annotations.ApplicationContext
import kotlinx.coroutines.withContext

/**
 * Reads a bundled emoji PNG off the asset tree.
 *
 * The bytes are uploaded raw (no re-encode), which is what preserves PNG transparency for emoji
 * avatars — see the Phase 3 notes in `.council/oracle-newroom-spec.md`.
 */
interface StoaEmojiRepository {
    suspend fun open(path: String): ByteArray
}

@ContributesBinding(AppScope::class)
class AssetStoaEmojiRepository(
    @ApplicationContext private val context: Context,
    private val dispatchers: CoroutineDispatchers,
) : StoaEmojiRepository {
    override suspend fun open(path: String): ByteArray = withContext(dispatchers.io) {
        context.assets.open(path).use { it.readBytes() }
    }
}
