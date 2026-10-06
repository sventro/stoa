/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2024, 2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.licenses.impl

import android.content.Context
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import io.element.android.features.licenses.impl.model.DependencyLicenseItem
import io.element.android.features.licenses.impl.model.License
import io.element.android.features.licenses.impl.model.Scm
import io.element.android.libraries.core.coroutine.CoroutineDispatchers
import io.element.android.libraries.di.annotations.ApplicationContext
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream

interface LicensesProvider {
    suspend fun provides(): List<DependencyLicenseItem>
}

/**
 * Bundled assets that ship their own license but are not Gradle dependencies, so `licensee` never
 * reports them. Each entry is appended to the generated `licensee-artifacts.json` list so the
 * third-party screen is complete.
 */
internal val bundledAssetLicenses: List<DependencyLicenseItem> = listOf(
    DependencyLicenseItem(
        groupId = "googlefonts",
        artifactId = "noto-emoji",
        version = "flat 2D/png/72 + 3D/png/128 (bundled)",
        licenses = listOf(
            License(
                identifier = "OFL-1.1",
                name = "SIL Open Font License 1.1",
                url = "https://scripts.sil.org/OFL",
            ),
        ),
        unknownLicenses = emptyList(),
        name = "Noto Emoji",
        scm = Scm(url = "https://github.com/googlefonts/noto-emoji"),
    ),
)

/**
 * Appends the bundled-asset licenses to the generated dependency list and sorts by display name,
 * so the Noto emoji (and any future bundled asset) always appears in the third-party screen.
 */
internal fun mergeBundledLicenses(generated: List<DependencyLicenseItem>): List<DependencyLicenseItem> {
    return (generated + bundledAssetLicenses).sortedBy { it.safeName.lowercase() }
}

@ContributesBinding(AppScope::class)
class AssetLicensesProvider(
    @ApplicationContext private val context: Context,
    private val dispatchers: CoroutineDispatchers,
) : LicensesProvider {
    @OptIn(ExperimentalSerializationApi::class)
    override suspend fun provides(): List<DependencyLicenseItem> {
        return withContext(dispatchers.io) {
            context.assets.open("licensee-artifacts.json").use { inputStream ->
                val json = Json {
                    ignoreUnknownKeys = true
                    explicitNulls = false
                }
                mergeBundledLicenses(json.decodeFromStream<List<DependencyLicenseItem>>(inputStream))
            }
        }
    }
}
