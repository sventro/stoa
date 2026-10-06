/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.createroom.impl

import android.os.Parcelable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.bumble.appyx.core.modality.BuildContext
import com.bumble.appyx.core.node.Node
import com.bumble.appyx.core.plugin.Plugin
import com.bumble.appyx.navmodel.backstack.BackStack
import com.bumble.appyx.navmodel.backstack.operation.replace
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedInject
import io.element.android.annotations.ContributesNode
import io.element.android.features.createroom.api.CreateRoomEntryPoint
import io.element.android.features.createroom.impl.addpeople.AddPeopleNode
import io.element.android.features.createroom.impl.configureroom.ConfigureRoomNode
import io.element.android.features.createroom.impl.stoaconfigure.StoaConfigureRoomNode
import io.element.android.libraries.architecture.BackstackView
import io.element.android.libraries.architecture.BaseFlowNode
import io.element.android.libraries.architecture.NodeInputs
import io.element.android.libraries.architecture.callback
import io.element.android.libraries.architecture.createNode
import io.element.android.libraries.di.SessionScope
import io.element.android.libraries.matrix.api.core.RoomId
import kotlinx.parcelize.Parcelize

@ContributesNode(SessionScope::class)
@AssistedInject
class CreateRoomFlowNode(
    @Assisted buildContext: BuildContext,
    @Assisted plugins: List<Plugin>,
) : BaseFlowNode<CreateRoomFlowNode.NavTarget>(
    backstack = BackStack(
        initialElement = initialElementFromInputs(plugins.filterIsInstance<Inputs>().first()),
        savedStateMap = buildContext.savedStateMap,
    ),
    buildContext = buildContext,
    plugins = plugins
) {
    @Parcelize
    data class Inputs(
        val isSpace: Boolean,
        val parentSpaceId: RoomId?,
        val isStoa: Boolean = false,
        val sourceRoomId: RoomId? = null,
    ) : NodeInputs, Parcelable

    private val inputs: Inputs = plugins.filterIsInstance<Inputs>().first()

    private val callback: CreateRoomEntryPoint.Callback = callback()

    override fun resolve(navTarget: NavTarget, buildContext: BuildContext): Node {
        return when (navTarget) {
            is NavTarget.ConfigureRoom -> {
                if (inputs.isStoa) {
                    val callback = object : StoaConfigureRoomNode.Callback {
                        override fun onCreateRoomSuccess(roomId: RoomId) {
                            backstack.replace(NavTarget.AddPeople(roomId, sourceRoomId = inputs.sourceRoomId, isStoa = true))
                        }
                    }
                    createNode<StoaConfigureRoomNode>(buildContext, plugins = listOf(callback))
                } else {
                    val configureInputs = ConfigureRoomNode.Inputs(isSpace = navTarget.isSpace, parentSpaceId = navTarget.parentSpaceId)
                    val callback = object : ConfigureRoomNode.Callback {
                        override fun onCreateRoomSuccess(roomId: RoomId) {
                            backstack.replace(NavTarget.AddPeople(roomId))
                        }
                    }
                    createNode<ConfigureRoomNode>(buildContext, plugins = listOf(configureInputs, callback))
                }
            }
            is NavTarget.AddPeople -> {
                val addPeopleInputs = AddPeopleNode.Inputs(navTarget.roomId, sourceRoomId = navTarget.sourceRoomId, isStoa = navTarget.isStoa)
                val callback: AddPeopleNode.Callback = object : AddPeopleNode.Callback {
                    override fun onFinish() {
                        callback.onRoomCreated(navTarget.roomId)
                    }
                }
                createNode<AddPeopleNode>(buildContext, plugins = listOf(addPeopleInputs, callback))
            }
        }
    }

    @Composable
    override fun View(modifier: Modifier) {
        BackstackView()
    }

    sealed interface NavTarget : Parcelable {
        @Parcelize
        data class ConfigureRoom(val isSpace: Boolean, val parentSpaceId: RoomId?) : NavTarget

        @Parcelize
        data class AddPeople(val roomId: RoomId, val sourceRoomId: RoomId? = null, val isStoa: Boolean = false) : NavTarget
    }
}

private fun initialElementFromInputs(inputs: CreateRoomFlowNode.Inputs) = CreateRoomFlowNode.NavTarget.ConfigureRoom(
    isSpace = inputs.isSpace,
    parentSpaceId = inputs.parentSpaceId,
)
