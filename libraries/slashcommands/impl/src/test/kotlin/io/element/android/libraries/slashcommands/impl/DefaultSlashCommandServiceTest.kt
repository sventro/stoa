/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

@file:OptIn(ExperimentalCoroutinesApi::class)

package io.element.android.libraries.slashcommands.impl

import com.google.common.truth.Truth.assertThat
import io.element.android.libraries.featureflag.api.FeatureFlagService
import io.element.android.libraries.featureflag.api.FeatureFlags
import io.element.android.libraries.featureflag.test.FakeFeatureFlagService
import io.element.android.libraries.matrix.api.room.IntentionalMention
import io.element.android.libraries.matrix.api.timeline.MsgType
import io.element.android.libraries.matrix.test.FakeHomeserverCapabilitiesProvider
import io.element.android.libraries.matrix.test.FakeMatrixClient
import io.element.android.libraries.matrix.test.room.FakeBaseRoom
import io.element.android.libraries.matrix.test.room.FakeJoinedRoom
import io.element.android.libraries.matrix.test.timeline.FakeTimeline
import io.element.android.libraries.preferences.api.store.AppPreferencesStore
import io.element.android.libraries.preferences.test.InMemoryAppPreferencesStore
import io.element.android.libraries.slashcommands.api.SlashCommand
import io.element.android.libraries.slashcommands.impl.rainbow.RainbowGenerator
import io.element.android.services.toolbox.api.strings.StringProvider
import io.element.android.services.toolbox.test.strings.FakeStringProvider
import io.element.android.tests.testutils.lambda.lambdaRecorder
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Test

class DefaultSlashCommandServiceTest {
    @Test
    fun `getSuggestions filters by text and maps to suggestions`() = runTest {
        val stringProvider = FakeStringProvider(defaultResult = "desc")
        val prefs = InMemoryAppPreferencesStore(isDeveloperModeEnabled = false)
        val sut = createDefaultSlashCommandService(
            commandParser = CommandParser(
                appPreferencesStore = prefs,
                featureFlagService = FakeFeatureFlagService(
                    initialState = mapOf(
                        FeatureFlags.SlashCommand.key to true,
                    )
                ),
                stringProvider = stringProvider,
            ),
            stringProvider = stringProvider,
            appPreferencesStore = prefs,
        )
        val res = sut.getSuggestions("ra", isInThread = true)
        // Expect commands starting with "/ra" (case-insensitive) and that are allowed in threads
        assertThat(res).isNotEmpty()
        assertThat(res.first().description).isEqualTo("desc")
    }

    @Test
    fun `getSuggestions hides dev commands when developer mode disabled`() = runTest {
        val stringProvider = FakeStringProvider()
        val prefs = InMemoryAppPreferencesStore(isDeveloperModeEnabled = false)
        val sut = createDefaultSlashCommandService(appPreferencesStore = prefs, stringProvider = stringProvider)
        val all = sut.getSuggestions("crash", isInThread = true)
        assertThat(all).isEmpty()
    }

    @Test
    fun `getSuggestions returns empty list when the feature is enabled`() = runTest {
        val sut = createDefaultSlashCommandService(isFeatureEnabled = true)
        val all = sut.getSuggestions("me", isInThread = false)
        assertThat(all).isNotEmpty()
    }

    @Test
    fun `getSuggestions returns empty list when the feature is disabled`() = runTest {
        val sut = createDefaultSlashCommandService(isFeatureEnabled = false)
        val all = sut.getSuggestions("me", isInThread = false)
        assertThat(all).isEmpty()
    }

    @Test
    fun `getSuggestions for aliases`() = runTest {
        val stringProvider = FakeStringProvider()
        val prefs = InMemoryAppPreferencesStore(isDeveloperModeEnabled = false)
        val sut = createDefaultSlashCommandService(appPreferencesStore = prefs, stringProvider = stringProvider)
        val all = sut.getSuggestions("part", isInThread = true)
        assertThat(all).isEmpty()
    }

    @Test
    fun `getSuggestions shows dev commands when developer mode enabled`() = runTest {
        val stringProvider = FakeStringProvider()
        val prefs = InMemoryAppPreferencesStore(isDeveloperModeEnabled = true)
        val sut = createDefaultSlashCommandService(appPreferencesStore = prefs, stringProvider = stringProvider)
        val all = sut.getSuggestions("crash", isInThread = true)
        assertThat(all).isNotEmpty()
        assertThat(all.first().command).isEqualTo("/crash")
    }

    @Test
    fun `parse delegates to commandParser`() = runTest {
        val sut = createDefaultSlashCommandService()
        val res = sut.parse("test", null, false)
        assertThat(res).isEqualTo(SlashCommand.NotACommand)
    }

    @Test
    fun `proceedSendMessage delegate to commandExecutor`() = runTest {
        val sendMessage = lambdaRecorder { _: String, _: String?, _: List<IntentionalMention>, _: MsgType, _: Boolean ->
            Result.success(Unit)
        }
        val sut = createDefaultSlashCommandService()
        val sendRes = sut.proceedSendMessage(
            slashCommand = SlashCommand.SendPlainText("hi"),
            timeline = FakeTimeline().apply {
                sendMessageLambda = sendMessage
            },
        )
        assertThat(sendRes.isSuccess).isTrue()
        sendMessage.assertions().isCalledOnce()
    }

    @Test
    fun `canChangeDisplayName is respected in suggestions`() = runTest {
        var result = false
        val capabilitiesProvider = FakeHomeserverCapabilitiesProvider(
            canChangeDisplayName = { Result.success(result) },
        )
        val sut = createDefaultSlashCommandService(capabilitiesProvider = capabilitiesProvider)

        // Initially, with a disabled capability, the change display name command should not be in the suggestions
        var changeNameCommand = sut.getSuggestions("", isInThread = false)
            .find { it.command == Command.CHANGE_DISPLAY_NAME.command }
        assertThat(changeNameCommand).isNull()

        // When the capability is true, the command should be included in the suggestions
        result = true
        changeNameCommand = sut.getSuggestions("", isInThread = false)
            .find { it.command == Command.CHANGE_DISPLAY_NAME.command }
        assertThat(changeNameCommand).isNotNull()
    }

    @Test
    fun `proceedAdmin delegates to commandExecutor`() = runTest {
        val leaveRoomLambda = lambdaRecorder<Result<Unit>> {
            Result.success(Unit)
        }
        val sut = createDefaultSlashCommandService(
            commandExecutor = CommandExecutor(
                matrixClient = FakeMatrixClient(),
                joinedRoom = FakeJoinedRoom(
                    baseRoom = FakeBaseRoom(
                        leaveRoomLambda = leaveRoomLambda
                    ),
                ),
                rainbowGenerator = RainbowGenerator(),
                stringProvider = FakeStringProvider(),
            ),
        )
        val adminRes = sut.proceedAdmin(SlashCommand.LeaveRoom)
        assertThat(adminRes.isSuccess).isTrue()
        leaveRoomLambda.assertions().isCalledOnce()
    }

    @Test
    fun `getSuggestions merges the Hermes catalog after the upstream commands`() = runTest {
        val sut = createDefaultSlashCommandService()
        // Full catalog (text="") contains both the upstream /me and the Hermes /status.
        val all = sut.getSuggestions("", isInThread = false)
        val commands = all.map { it.command }
        assertThat(commands).contains("/me") // upstream, still mixed in (ruling 4)
        assertThat(commands).contains("/status") // Hermes catalog entry
        // /topic is NOT asserted absent here: it is the upstream client Command.TOPIC (ruling 4 —
        // local commands stay mixed in). The catalog's own /topic omission is proven by the
        // HermesCommandCatalogTest no-collision assertion.
    }

    @Test
    fun `getSuggestions prefix-filters the Hermes catalog`() = runTest {
        val sut = createDefaultSlashCommandService()
        val filtered = sut.getSuggestions("st", isInThread = false).map { it.command }
        assertThat(filtered).contains("/status")
        assertThat(filtered).contains("/steer")
        assertThat(filtered).contains("/stop")
        assertThat(filtered).doesNotContain("/model")
    }

    @Test
    fun `getSuggestions sorts by frequency desc then alphabetically`() = runTest {
        val store = createCommandUsageStore()
        store.recordUsage("/status")
        store.recordUsage("/status")
        store.recordUsage("/model")
        val sut = createDefaultSlashCommandService(commandUsageStore = store)
        val all = sut.getSuggestions("", isInThread = false).map { it.command }
        val statusIndex = all.indexOf("/status")
        val modelIndex = all.indexOf("/model")
        assertThat(statusIndex).isAtLeast(0)
        assertThat(modelIndex).isAtLeast(0)
        assertThat(statusIndex).isLessThan(modelIndex)
    }

    @Test
    fun `getSuggestions returns the full catalog for an empty text`() = runTest {
        val sut = createDefaultSlashCommandService()
        val all = sut.getSuggestions("", isInThread = false).map { it.command }
        for (entry in HermesCommandCatalog.entries) {
            assertThat(all).contains(entry.command)
        }
    }

    @Test
    fun `getSuggestions with zero usage renders the curated default order first`() = runTest {
        val sut = createDefaultSlashCommandService()
        val catalogCommands = sut.getSuggestions("", isInThread = false)
            .map { it.command }
            .filter { it in HermesCommandCatalog.entries.map(HermesCommand::command) }
        assertThat(catalogCommands.subList(0, 4)).containsExactly("/help", "/new", "/stop", "/status").inOrder()
    }

    @Test
    fun `getSuggestions lifts a used command above its default position`() = runTest {
        val store = createCommandUsageStore()
        // /verbose is near the END of the curated default order; using it must lift it above /help.
        store.recordUsage("/verbose")
        val sut = createDefaultSlashCommandService(commandUsageStore = store)
        val catalogCommands = sut.getSuggestions("", isInThread = false)
            .map { it.command }
            .filter { it in HermesCommandCatalog.entries.map(HermesCommand::command) }
        assertThat(catalogCommands.first()).isEqualTo("/verbose")
    }

    @Test
    fun `getSuggestions breaks a usage tie by default priority then alphabetical`() = runTest {
        val store = createCommandUsageStore()
        // Two commands with the SAME count: default priority must order them before alphabetical.
        store.recordUsage("/status")
        store.recordUsage("/stop")
        val sut = createDefaultSlashCommandService(commandUsageStore = store)
        val catalogCommands = sut.getSuggestions("", isInThread = false)
            .map { it.command }
            .filter { it in HermesCommandCatalog.entries.map(HermesCommand::command) }
        // /status and /stop both count=1; curated order ranks /stop before /status (they are the front pair).
        val statusIndex = catalogCommands.indexOf("/status")
        val stopIndex = catalogCommands.indexOf("/stop")
        assertThat(statusIndex).isAtLeast(0)
        assertThat(stopIndex).isAtLeast(0)
        assertThat(stopIndex).isLessThan(statusIndex)
    }

    private fun TestScope.createDefaultSlashCommandService(
        isFeatureEnabled: Boolean = true,
        featureFlagService: FeatureFlagService = FakeFeatureFlagService(
            initialState = mapOf(
                FeatureFlags.SlashCommand.key to isFeatureEnabled,
            ),
        ),
        appPreferencesStore: AppPreferencesStore = InMemoryAppPreferencesStore(),
        stringProvider: StringProvider = FakeStringProvider(),
        commandParser: CommandParser = createCommandParser(
            featureFlagService = featureFlagService,
            appPreferencesStore = appPreferencesStore,
            stringProvider = stringProvider,
        ),
        commandExecutor: CommandExecutor = createCommandExecutor(
            stringProvider = stringProvider,
        ),
        capabilitiesProvider: FakeHomeserverCapabilitiesProvider = FakeHomeserverCapabilitiesProvider(),
        commandUsageStore: CommandUsageStore = createCommandUsageStore(),
    ) = DefaultSlashCommandService(
        commandParser = commandParser,
        commandExecutor = commandExecutor,
        stringProvider = stringProvider,
        appPreferencesStore = appPreferencesStore,
        featureFlagService = featureFlagService,
        capabilitiesProvider = capabilitiesProvider,
        commandUsageStore = commandUsageStore,
    )

    private fun TestScope.createCommandUsageStore(): CommandUsageStore = CommandUsageStore(
        preferenceDataStoreFactory = InMemoryPreferenceDataStoreFactory(),
        appCoroutineScope = this,
    )
}
