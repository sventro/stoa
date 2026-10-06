/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.createroom.impl.stoaconfigure

sealed interface StoaConfigureRoomEvent {
    data class NameChanged(val name: String) : StoaConfigureRoomEvent
    data class DescriptionChanged(val description: String) : StoaConfigureRoomEvent
    data class EmojiSelected(val codepoint: String) : StoaConfigureRoomEvent
    data object LetterBubbleSelected : StoaConfigureRoomEvent
    data object ToggleThreeD : StoaConfigureRoomEvent
    data object ChoosePhoto : StoaConfigureRoomEvent
    data object CreateRoom : StoaConfigureRoomEvent
    data object CancelCreateRoom : StoaConfigureRoomEvent
}
