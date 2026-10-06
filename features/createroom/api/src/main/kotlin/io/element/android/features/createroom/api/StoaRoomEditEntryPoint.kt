/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.createroom.api

import com.bumble.appyx.core.modality.BuildContext
import com.bumble.appyx.core.node.Node
import com.bumble.appyx.core.plugin.Plugin
import io.element.android.libraries.architecture.FeatureEntryPoint
import io.element.android.libraries.matrix.api.room.JoinedRoom

/**
 * Entry point for the Stoa room-edit screen: rename, retopic and re-avatar an existing room with
 * the same bundled-emoji picker as the create flow, pointed at the room's state updates instead of
 * [io.element.android.libraries.matrix.api.MatrixClient.createRoom].
 */
interface StoaRoomEditEntryPoint : FeatureEntryPoint {
    fun createNode(
        parentNode: Node,
        buildContext: BuildContext,
        room: JoinedRoom,
        callback: Callback,
    ): Node

    interface Callback : Plugin {
        fun onDone()
    }
}
