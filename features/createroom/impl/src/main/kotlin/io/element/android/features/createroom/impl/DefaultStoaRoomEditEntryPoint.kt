/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.createroom.impl

import com.bumble.appyx.core.modality.BuildContext
import com.bumble.appyx.core.node.Node
import dev.zacsweers.metro.ContributesBinding
import io.element.android.features.createroom.api.StoaRoomEditEntryPoint
import io.element.android.features.createroom.impl.stoaedit.StoaRoomEditNode
import io.element.android.libraries.architecture.createNode
import io.element.android.libraries.di.SessionScope
import io.element.android.libraries.matrix.api.room.JoinedRoom

@ContributesBinding(SessionScope::class)
class DefaultStoaRoomEditEntryPoint : StoaRoomEditEntryPoint {
    override fun createNode(
        parentNode: Node,
        buildContext: BuildContext,
        room: JoinedRoom,
        callback: StoaRoomEditEntryPoint.Callback,
    ): Node {
        return parentNode.createNode<StoaRoomEditNode>(
            buildContext,
            plugins = listOf(StoaRoomEditNode.Inputs(room), callback),
        )
    }
}
