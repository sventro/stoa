/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.slashcommands.impl

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class HermesCommandCatalogTest {
    @Test
    fun `seed is exactly the ruled set by name, never asserted as a bare count`() {
        val expected = setOf(
            "/new", "/status", "/model", "/sethome", "/usage", "/queue", "/steer", "/goal", "/help", "/commands",
            "/stop", "/context", "/compress", "/resume", "/title", "/btw", "/bg", "/agents", "/heartbeat", "/save",
            "/retry", "/insights", "/profile", "/reasoning", "/fast", "/memory", "/skills", "/verbose", "/yolo", "/approvals",
            "/voice", "/approve", "/deny", "/pause", "/restart", "/undo", "/branch", "/sessions", "/whoami", "/version",
        )
        assertThat(HermesCommandCatalog.entries.map { it.command }.toSet()).isEqualTo(expected)
    }

    @Test
    fun `no catalog entry name collides with a client Command alias`() {
        val clientAliases = Command.entries.flatMap { it.allAliases }.toSet()
        val collisions = HermesCommandCatalog.entries
            .map { it.command }
            .filter { command -> clientAliases.any { alias -> alias.equals(command, ignoreCase = true) } }
        assertThat(collisions).isEmpty()
    }

    @Test
    fun `every entry has a non-blank description`() {
        for (entry in HermesCommandCatalog.entries) {
            assertThat(entry.description.trim()).isNotEmpty()
        }
    }

    @Test
    fun `the curated default order puts the owner-named four first`() {
        val names = HermesCommandCatalog.entries.map { it.command }
        assertThat(names.subList(0, 4)).containsExactly("/help", "/new", "/stop", "/status").inOrder()
    }
}
