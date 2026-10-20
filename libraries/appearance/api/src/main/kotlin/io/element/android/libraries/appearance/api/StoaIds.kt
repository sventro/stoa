/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.appearance.api

/** Identifier of a bundled Stoa theme (e.g. `"stoa"`, `"github-dark-colorblind"`). */
@JvmInline
value class StoaThemeId(val value: String)

/** Identifier of a swatch scoped to a theme (e.g. `"green"`, `"blue"`, `"default"`). */
@JvmInline
value class StoaSwatchId(val value: String)
