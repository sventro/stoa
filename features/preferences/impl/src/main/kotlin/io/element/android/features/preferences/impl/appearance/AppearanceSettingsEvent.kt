/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.preferences.impl.appearance

sealed interface AppearanceSettingsEvent {
    data class SetMode(val mode: ThemeOption) : AppearanceSettingsEvent

    data class SetTheme(val themeId: String) : AppearanceSettingsEvent

    data class SetAccent(val accentId: String) : AppearanceSettingsEvent

    data class SetMessageColor(val messageId: String) : AppearanceSettingsEvent
}
