/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2024, 2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.licenses.impl

import com.google.common.truth.Truth.assertThat
import io.element.android.features.licenses.impl.model.DependencyLicenseItem
import io.element.android.features.licenses.impl.model.License
import io.element.android.features.licenses.impl.model.Scm
import org.junit.Test

class BundledAssetLicensesTest {
    private fun aGeneratedItem(name: String = "Some dependency") = DependencyLicenseItem(
        groupId = "org.some.group",
        artifactId = "a-dependency",
        version = "1.0.0",
        name = name,
        licenses = listOf(License(identifier = "Apache-2.0", name = "Apache 2.0", url = null)),
        unknownLicenses = emptyList(),
        scm = Scm(url = "https://example.com"),
    )

    @Test
    fun `bundled asset licenses list the Noto emoji under the OFL`() {
        // Completeness contract: the bundled Noto emoji (shipped in features/createroom/impl assets)
        // must be represented in the third-party screen. Its license is the SIL OFL-1.1.
        val noto = bundledAssetLicenses.single { it.artifactId == "noto-emoji" }
        assertThat(noto.name).isEqualTo("Noto Emoji")
        assertThat(noto.licenses.orEmpty().map { it.identifier }).containsExactly("OFL-1.1")
    }

    @Test
    fun `mergeBundledLicenses appends bundled assets and sorts by safe name`() {
        val generated = listOf(aGeneratedItem("A dependency"))
        val merged = mergeBundledLicenses(generated)

        // The generated item survives and the Noto entry is appended.
        assertThat(merged.map { it.safeName }).containsExactly("A dependency", "Noto Emoji")
        // Sorted by display name, so the list stays deterministic for the screen.
        assertThat(merged.map { it.safeName }).isEqualTo(merged.map { it.safeName }.sorted())
    }
}
