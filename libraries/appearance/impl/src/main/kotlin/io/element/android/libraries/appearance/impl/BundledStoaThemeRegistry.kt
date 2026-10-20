/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.appearance.impl

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import io.element.android.libraries.androidutils.assets.AssetReader
import io.element.android.libraries.androidutils.json.JsonProvider
import io.element.android.libraries.appearance.api.BundledTheme
import io.element.android.libraries.appearance.api.StoaTheme
import io.element.android.libraries.appearance.api.StoaThemeId
import io.element.android.libraries.appearance.api.StoaThemeRegistry
import kotlinx.serialization.decodeFromString
import timber.log.Timber

private const val ASSET_PREFIX = "stoa/themes/"

/**
 * The launch-set theme ids, mirroring `scripts/stoa-themes/curate.py` `LAUNCH_IDS`. A bundle
 * dropped upstream (e.g. on a licence ruling) is skipped gracefully rather than breaking the
 * registry; the unknown-id path then falls back to the default theme at read time.
 */
private val THEME_IDS = listOf(
    "stoa",
    "github-dark-colorblind",
    "catppuccin-mocha",
    "one-dark-pro",
)

/**
 * Parses the bundled theme JSON files under `assets/stoa/themes/` lazily on first access, via the
 * repo's [JsonProvider] + [AssetReader]. [byId] returns null for an unknown id and never throws.
 */
@ContributesBinding(AppScope::class)
class BundledStoaThemeRegistry(
    private val assetReader: AssetReader,
    private val jsonProvider: JsonProvider,
) : StoaThemeRegistry {

    private val themes: List<StoaTheme> by lazy { loadThemes() }

    override fun themes(): List<StoaTheme> = themes

    override fun byId(id: StoaThemeId): StoaTheme? = themes.firstOrNull { it.id == id.value }

    private fun loadThemes(): List<StoaTheme> = THEME_IDS.mapNotNull { id ->
        val json = assetReader.readAssetFile(ASSET_PREFIX + id + ".json")
        if (json == null) {
            Timber.w("Stoa theme asset missing for '%s'; skipping", id)
            return@mapNotNull null
        }
        runCatching { jsonProvider().decodeFromString<BundledTheme>(json) }
            .onFailure { Timber.w(it, "Stoa theme bundle '%s' failed to parse; skipping", id) }
            .getOrNull()
    }
}
