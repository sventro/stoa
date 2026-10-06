/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.createroom.impl.stoaedit

sealed interface StoaRoomEditEvent {
    data class NameChanged(val name: String) : StoaRoomEditEvent
    data class DescriptionChanged(val description: String) : StoaRoomEditEvent
    data class EmojiSelected(val codepoint: String) : StoaRoomEditEvent
    data object LetterBubbleSelected : StoaRoomEditEvent
    data object ToggleThreeD : StoaRoomEditEvent
    data object ChoosePhoto : StoaRoomEditEvent
    data object Save : StoaRoomEditEvent
    data object CancelSave : StoaRoomEditEvent
}
