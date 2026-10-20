/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.appearance.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Which mode(s) a bundled theme ships.
 *
 * A [Dual] theme carries both a light and a dark palette; the Mode toggle stays
 * enabled. [SingleDark] and [SingleLight] themes ship one palette only, and
 * [effectiveTheme] coerces the stored mode onto that side.
 */
@Serializable
enum class ThemeModeAvailability {
    @SerialName("dual")
    Dual,

    @SerialName("dark")
    SingleDark,

    @SerialName("light")
    SingleLight,
}
