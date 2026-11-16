/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.designsystem.modifiers

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.io.File

/**
 * A structure test, deliberately: the failure it guards against is a *second copy* of the sheet
 * outline, and a second copy of a `drawBehind` path is not observable through a rendered pixel
 * without a golden image (the recorder is broken — issues #16, #24 — and recording rewrites ~29
 * committed images, so goldens are not an option here).
 *
 * What is checked is the completeness contract, not a shape: exactly one definition of the modifier
 * exists in the repository, both surfaces call it, and neither surface still carries the path maths.
 */
class SheetEdgeOutlineSourceTest {
    private val root: File = repoRoot()

    @Test
    fun `the outline modifier is defined exactly once in the repository`() {
        val definitions = mainKotlinSources().filter { it.readText().contains("fun Modifier.sheetEdgeOutline(") }

        assertThat(definitions.map { it.relativeTo(root).invariantSeparatorsPath }).containsExactly(
            "libraries/designsystem/src/main/kotlin/io/element/android/libraries/designsystem/modifiers/SheetEdgeOutlineModifier.kt"
        )
    }

    @Test
    fun `the composer draws its cap with the shared modifier`() {
        val composer = messagesViewSource()

        assertThat(composer.readText()).contains(".sheetEdgeOutline(")
    }

    @Test
    fun `the message action sheet draws its cap with the shared modifier`() {
        val sheet = actionListViewSource()

        assertThat(sheet.readText()).contains(".sheetEdgeOutline(")
    }

    @Test
    fun `neither call site carries its own copy of the outline path`() {
        // The regression this guards: two implementations that drift. The path maths is `arcTo` +
        // `drawPath`; their presence at a call site means the shared modifier was bypassed.
        val callSites = listOf(messagesViewSource(), actionListViewSource())

        for (file in callSites) {
            val source = file.readText()
            val name = file.relativeTo(root).invariantSeparatorsPath
            assertThat(name).isNotEmpty()
            assertThat(source).doesNotContain("arcTo(")
            assertThat(source).doesNotContain("drawPath(")
            // The first version of this test stopped here and reported green while six imports from
            // the removed block were still in MessagesView. An import of the drawing primitives is
            // the residue of a bypassed refactor, so it is part of the same contract.
            // Path and Stroke only ever existed here for the cap maths; drawBehind, Offset and Size
            // are deliberately excluded because these files use them for other drawing (a gradient
            // fade in the action list), and banning those would fail on legitimate code.
            for (primitive in listOf(
                "import androidx.compose.ui.graphics.Path",
                "import androidx.compose.ui.graphics.drawscope.Stroke",
                "import androidx.compose.ui.geometry.Rect",
            )) {
                assertThat(source).doesNotContain(primitive)
            }
        }
    }

    private fun messagesViewSource(): File = root.resolve(
        "features/messages/impl/src/main/kotlin/io/element/android/features/messages/impl/MessagesView.kt"
    ).also { assertThat(it.exists()).isTrue() }

    private fun actionListViewSource(): File = root.resolve(
        "features/messages/impl/src/main/kotlin/io/element/android/features/messages/impl/actionlist/ActionListView.kt"
    ).also { assertThat(it.exists()).isTrue() }

    /** Every `.kt` file under a `src/main` directory, skipping build output and Gradle caches. */
    private fun mainKotlinSources(): List<File> = root.walkTopDown()
        .onEnter { it.name != "build" && it.name != ".gradle" && it.name != ".git" }
        .filter { it.isFile && it.extension == "kt" && it.invariantSeparatorsPath.contains("/src/main/") }
        .toList()
}

/**
 * Walks up from the working directory until `settings.gradle.kts` is found, so the test works from
 * the module directory Gradle runs it in and from an IDE that runs it from the repository root.
 */
private fun repoRoot(): File {
    var candidate: File? = File("").absoluteFile
    while (candidate != null) {
        if (File(candidate, "settings.gradle.kts").exists()) return candidate
        candidate = candidate.parentFile
    }
    error("Could not locate the repository root (no settings.gradle.kts above ${File("").absolutePath})")
}
