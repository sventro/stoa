/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.designsystem.components

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import com.google.common.truth.Truth.assertThat
import io.element.android.tests.testutils.robolectric.RobolectricTest
import org.junit.Test

/**
 * FORK (Stoa): a bare (non-`<a href>`) URL used to be dropped whenever the character before it was
 * not whitespace — `(https://…)`, `— https://…` and quoted URLs were never linkified. Only a
 * preceding character that could belong to the same token (a handle like `@user:matrix.org`, a
 * word, a path) still disqualifies the match.
 */
class ClickableLinkTextLinkifyTest : RobolectricTest() {
    private fun AnnotatedString.linkifiedUrls(): List<String> =
        linkify(SpanStyle()).getStringAnnotations(AUTO_LINK_TAG, 0, length).map { it.item }

    @Test
    fun `a bare URL in a sentence is linkified`() {
        val text = AnnotatedString("see https://matrix.org for details")
        assertThat(text.linkifiedUrls()).containsExactly("https://matrix.org")
    }

    @Test
    fun `a bare URL inside brackets is linkified`() {
        val text = AnnotatedString("docs (https://matrix.org/docs) here")
        assertThat(text.linkifiedUrls()).containsExactly("https://matrix.org/docs")
    }

    @Test
    fun `a bare URL after an em dash without a space is linkified`() {
        val text = AnnotatedString("read this—https://matrix.org/docs")
        assertThat(text.linkifiedUrls()).containsExactly("https://matrix.org/docs")
    }

    @Test
    fun `a URL in a quoted string is linkified`() {
        val text = AnnotatedString("open \"https://matrix.org\" now")
        assertThat(text.linkifiedUrls()).containsExactly("https://matrix.org")
    }

    @Test
    fun `a domain inside a user handle is not linkified`() {
        val text = AnnotatedString("@user:matrix.org wrote")
        assertThat(text.linkifiedUrls()).isEmpty()
    }

    @Test
    fun `a domain inside a room handle is not linkified`() {
        val text = AnnotatedString("#room:matrix.org wrote")
        assertThat(text.linkifiedUrls()).isEmpty()
    }
}
