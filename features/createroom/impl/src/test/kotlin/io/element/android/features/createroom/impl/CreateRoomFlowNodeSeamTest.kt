/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.createroom.impl

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.bumble.appyx.core.modality.AncestryInfo
import com.bumble.appyx.core.modality.BuildContext
import com.bumble.appyx.core.node.Node
import com.bumble.appyx.core.plugin.Plugin
import com.bumble.appyx.navmodel.backstack.activeElement
import com.bumble.appyx.testing.junit4.util.MainDispatcherRule
import com.bumble.appyx.testing.unit.common.helper.parentNodeTestHelper
import com.bumble.appyx.utils.customisations.NodeCustomisationDirectoryImpl
import com.google.common.truth.Truth.assertThat
import io.element.android.features.createroom.api.CreateRoomEntryPoint
import io.element.android.features.createroom.impl.addpeople.AddPeopleNode
import io.element.android.features.createroom.impl.configureroom.ConfigureRoomNode
import io.element.android.features.createroom.impl.configureroom.ConfigureRoomPresenter
import io.element.android.features.createroom.impl.configureroom.CreateRoomConfigStore
import io.element.android.features.createroom.impl.stoaconfigure.StoaConfigureRoomNode
import io.element.android.features.createroom.impl.stoaconfigure.StoaConfigureRoomPresenter
import io.element.android.features.createroom.impl.stoaconfigure.StoaEmojiRepository
import io.element.android.features.enterprise.test.FakeSessionEnterpriseService
import io.element.android.features.invitepeople.api.InvitePeoplePresenter
import io.element.android.features.invitepeople.api.InvitePeopleRenderer
import io.element.android.features.invitepeople.api.InvitePeopleState
import io.element.android.libraries.architecture.AssistedNodeFactory
import io.element.android.libraries.architecture.AsyncAction
import io.element.android.libraries.featureflag.api.FeatureFlags
import io.element.android.libraries.featureflag.test.FakeFeatureFlagService
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.room.JoinedRoom
import io.element.android.libraries.matrix.test.FakeMatrixClient
import io.element.android.libraries.matrix.test.room.alias.FakeRoomAliasHelper
import io.element.android.libraries.mediapickers.test.FakePickerProvider
import io.element.android.libraries.mediaupload.test.FakeMediaOptimizationConfigProvider
import io.element.android.libraries.mediaupload.test.FakeMediaPreProcessor
import io.element.android.libraries.permissions.test.FakePermissionsPresenter
import io.element.android.libraries.permissions.test.FakePermissionsPresenterFactory
import io.element.android.services.analytics.test.FakeAnalyticsService
import io.element.android.tests.testutils.node.FakeNodeFactoriesBindings
import io.element.android.tests.testutils.node.FakeParentNode
import org.junit.Rule
import org.junit.Test

/**
 * The flow-entry seam (F3): threading the Stoa flow identity from [CreateRoomFlowNode]'s inputs,
 * through the created Configure node's callback, into the `NavTarget.AddPeople` it replaces, and
 * out again into the [AddPeopleNode.Inputs] the next node receives.
 *
 * This chain decides whether the AddPeople step merges the created room into the creator's
 * `m.direct` (see `DefaultInvitePeoplePresenter`) — the feature's whole point (rail clustering).
 * A regression that drops `isStoa = true` on the Stoa `AddPeople` replacement, or that stops
 * reading `navTarget.isStoa` into [AddPeopleNode.Inputs], must fail here; before this file it
 * failed nothing at all. The real child nodes are constructed (with fakes) so the seam is the
 * production wiring, not a hand-built stand-in.
 */
class CreateRoomFlowNodeSeamTest {
    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val sourceRoomId = RoomId("!source:home.arpa")
    private val newRoomId = RoomId("!new:home.arpa")

    /** Captures the inputs the flow hands to each AddPeople node it resolves. */
    private val addPeopleInputs = mutableListOf<AddPeopleNode.Inputs>()

    private fun graph() = FakeNodeFactoriesBindings(
        mapOf(
            StoaConfigureRoomNode::class to AssistedNodeFactory { ctx: BuildContext, plugins: List<Plugin> ->
                StoaConfigureRoomNode(ctx, plugins, aStoaPresenter())
            },
            ConfigureRoomNode::class to AssistedNodeFactory { ctx: BuildContext, plugins: List<Plugin> ->
                ConfigureRoomNode(ctx, plugins, anUpstreamPresenterFactory(), FakeAnalyticsService())
            },
            AddPeopleNode::class to AssistedNodeFactory { ctx: BuildContext, plugins: List<Plugin> ->
                addPeopleInputs += plugins.filterIsInstance<AddPeopleNode.Inputs>().first()
                AddPeopleNode(ctx, plugins, anInviteFactory(), anInviteRenderer())
            },
        )
    )

    private fun createFlow(inputs: CreateRoomFlowNode.Inputs): CreateRoomFlowNode {
        val parentNode = FakeParentNode(graph = graph())
        val buildContext = BuildContext(
            ancestryInfo = AncestryInfo.Child(anchor = parentNode),
            savedStateMap = null,
            customisations = NodeCustomisationDirectoryImpl(),
        )
        val entryPointCallback = object : CreateRoomEntryPoint.Callback {
            override fun onRoomCreated(roomId: RoomId) = Unit
        }
        return CreateRoomFlowNode(buildContext = buildContext, plugins = listOf(inputs, entryPointCallback))
    }

    /**
     * Resolves the Configure step, fires its create callback, and returns the `AddPeople` target the
     * flow replaced itself with — i.e. the exact nav target whose `isStoa` the AddPeople step reads.
     */
    private fun createdAddPeopleTarget(flow: CreateRoomFlowNode, isStoa: Boolean): CreateRoomFlowNode.NavTarget {
        val configureNode = flow.resolve(requireNotNull(flow.backstack.activeElement), BuildContext.root(null))
        if (isStoa) {
            configureNode.plugins.filterIsInstance(StoaConfigureRoomNode.Callback::class.java).first()
                .onCreateRoomSuccess(newRoomId)
        } else {
            configureNode.plugins.filterIsInstance(ConfigureRoomNode.Callback::class.java).first()
                .onCreateRoomSuccess(newRoomId)
        }
        return requireNotNull(flow.backstack.activeElement)
    }

    @Test
    fun `the Stoa flow hands isStoa true and the source room to the AddPeople step`() {
        val flow = createFlow(
            CreateRoomFlowNode.Inputs(isSpace = false, parentSpaceId = null, isStoa = true, sourceRoomId = sourceRoomId),
        )
        flow.parentNodeTestHelper()

        val addPeopleTarget = createdAddPeopleTarget(flow, isStoa = true)
        assertThat(addPeopleTarget).isEqualTo(
            CreateRoomFlowNode.NavTarget.AddPeople(roomId = newRoomId, sourceRoomId = sourceRoomId, isStoa = true),
        )

        flow.resolve(addPeopleTarget, BuildContext.root(null))

        // Every resolution of the AddPeople step must see isStoa = true (the node may be resolved
        // more than once by the backstack; the assertion is over the distinct input shapes).
        assertThat(addPeopleInputs.toSet()).containsExactly(
            AddPeopleNode.Inputs(roomId = newRoomId, sourceRoomId = sourceRoomId, isStoa = true),
        )
    }

    @Test
    fun `the upstream flow hands isStoa false to the AddPeople step`() {
        val flow = createFlow(
            CreateRoomFlowNode.Inputs(isSpace = false, parentSpaceId = null, isStoa = false, sourceRoomId = null),
        )
        flow.parentNodeTestHelper()

        val addPeopleTarget = createdAddPeopleTarget(flow, isStoa = false)
        assertThat(addPeopleTarget).isEqualTo(
            CreateRoomFlowNode.NavTarget.AddPeople(roomId = newRoomId, sourceRoomId = null, isStoa = false),
        )

        flow.resolve(addPeopleTarget, BuildContext.root(null))

        // The upstream flow must hand isStoa = false — a regression here would silently merge
        // ordinary rooms into m.direct.
        assertThat(addPeopleInputs.toSet()).containsExactly(
            AddPeopleNode.Inputs(roomId = newRoomId, sourceRoomId = null, isStoa = false),
        )
    }

    // --- Real child nodes, constructed with fakes (the seam is their production wiring) ---------

    private fun aStoaPresenter() = StoaConfigureRoomPresenter(
        matrixClient = FakeMatrixClient(),
        mediaPickerProvider = FakePickerProvider(),
        mediaPreProcessor = FakeMediaPreProcessor(),
        mediaOptimizationConfigProvider = FakeMediaOptimizationConfigProvider(),
        emojiRepository = object : StoaEmojiRepository {
            override suspend fun open(path: String): ByteArray = ByteArray(0)
        },
    )

    private fun anUpstreamPresenterFactory() = object : ConfigureRoomPresenter.Factory {
        override fun create(isSpace: Boolean, initialParentSpaceId: RoomId?) = ConfigureRoomPresenter(
            isSpace = isSpace,
            initialParentSpaceId = initialParentSpaceId,
            dataStore = CreateRoomConfigStore(FakeRoomAliasHelper()),
            matrixClient = FakeMatrixClient(),
            mediaPickerProvider = FakePickerProvider(),
            mediaPreProcessor = FakeMediaPreProcessor(),
            analyticsService = FakeAnalyticsService(),
            permissionsPresenterFactory = FakePermissionsPresenterFactory(FakePermissionsPresenter()),
            featureFlagService = FakeFeatureFlagService(mapOf(FeatureFlags.Knock.key to true)),
            roomAliasHelper = FakeRoomAliasHelper(),
            mediaOptimizationConfigProvider = FakeMediaOptimizationConfigProvider(),
            sessionEnterpriseService = FakeSessionEnterpriseService(isEncryptionDisabledResult = { false }),
        )
    }

    private fun anInviteFactory() = object : InvitePeoplePresenter.Factory {
        override fun create(
            joinedRoom: JoinedRoom?,
            roomId: RoomId,
            sourceRoomId: RoomId?,
            isStoa: Boolean,
        ) = object : InvitePeoplePresenter {
            @Composable
            override fun present(): InvitePeopleState = object : InvitePeopleState {
                override val canInvite = false
                override val isSearchActive = false
                override val sendInvitesAction = AsyncAction.Uninitialized as AsyncAction<Unit>
                override val createRoomFromDmAction = AsyncAction.Uninitialized as AsyncAction<RoomId>
                override val eventSink: (io.element.android.features.invitepeople.api.InvitePeopleEvent) -> Unit = {}
            }
        }
    }

    private fun anInviteRenderer() = object : InvitePeopleRenderer {
        @Composable
        override fun Render(state: InvitePeopleState, modifier: Modifier) = Unit
    }
}
