/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2023-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.testtags

@JvmInline
value class TestTag internal constructor(val value: String)

object TestTags {
    /**
     * OnBoarding screen.
     */
    val onBoardingSignIn = TestTag("onboarding-sign_in")

    /**
     * Login screen.
     */
    val loginChangeServer = TestTag("login-change_server")
    val loginEmailUsername = TestTag("login-email_username")
    val loginPassword = TestTag("login-password")
    val loginContinue = TestTag("login-continue")

    /**
     * Verification screen.
     */
    val recoveryKey = TestTag("verification-recovery_key")
    val customRecoveryPassphrase = TestTag("verification-custom_recovery_passphrase")
    val customRecoveryPassphraseConfirm = TestTag("verification-custom_recovery_passphrase_confirm")

    /**
     * Sign out screen.
     */
    val signOut = TestTag("sign-out-submit")

    /**
     * Change server screen.
     */
    val changeServerServer = TestTag("change_server-server")

    /**
     * Room list / Home screen.
     */
    val homeScreenSettings = TestTag("home_screen-settings")
    val homeScreenClearFilters = TestTag("home_screen-clear_filters")

    /**
     * Settings screen.
     */
    val settingsUserProfile = TestTag("settings-user_profile")

    /**
     * Appearance settings screen.
     */
    val appearanceScreen = TestTag("appearance-screen")
    val appearanceMode = TestTag("appearance-mode")
    val appearanceThemeItem = TestTag("appearance-theme_item")
    fun appearanceThemeItem(id: String) = TestTag("appearance-theme_item-$id")
    val appearanceAccentChip = TestTag("appearance-accent_chip")
    fun appearanceAccentChip(id: String) = TestTag("appearance-accent_chip-$id")
    val appearanceMessageChip = TestTag("appearance-message_chip")
    fun appearanceMessageChip(id: String) = TestTag("appearance-message_chip-$id")

    /**
     * Room detail screen.
     */
    val roomDetailAvatar = TestTag("room_detail-avatar")

    /**
     * Room member screen.
     */
    val memberDetailAvatar = TestTag("member_detail-avatar")

    /**
     * Edit avatar.
     */
    val editAvatar = TestTag("edit-avatar")

    /**
     * Welcome screen.
     */
    val welcomeScreenTitle = TestTag("welcome_screen-title")

    /**
     * TextEditor.
     */
    val textEditor = TestTag("text_editor")

    /**
     * EditText inside the MarkdownTextInput.
     */
    val plainTextEditor = TestTag("plain_text_editor")

    /**
     * Message bubble.
     */
    val messageBubble = TestTag("message_bubble")

    /**
     * Message Read Receipts.
     */
    val messageReadReceipts = TestTag("message_read_receipts")

    /**
     * Dialogs.
     */
    val dialogPositive = TestTag("dialog-positive")
    val dialogNegative = TestTag("dialog-negative")
    val dialogNeutral = TestTag("dialog-neutral")

    /**
     * Floating Action Button.
     */
    val floatingActionButton = TestTag("floating-action-button")

    /**
     * Timeline jump-to-position buttons (long-press exposes "Mark as read").
     */
    val jumpToUnreadButton = TestTag("jump-to-unread-button")
    val jumpToBottomButton = TestTag("jump-to-bottom-button")

    /**
     * Timeline.
     */
    val timeline = TestTag("timeline")

    /**
     * Timeline item.
     */
    val timelineItemSenderAvatar = TestTag("timeline_item-sender_avatar")
    val timelineItemSenderName = TestTag("timeline_item-sender_name")

    /**
     * Messages top bar: the typing subtitle slot and the animated typing dots.
     */
    val typingSubtitle = TestTag("typing_subtitle")
    val typingDots = TestTag("typing_dots")

    /**
     * Search field.
     */
    val searchTextField = TestTag("search_text_field")

    /**
     * Generic call to action.
     */
    val callToAction = TestTag("call_to_action")

    /**
     * Room address field.
     *
     */
    val roomAddressField = TestTag("room_address_field")

    val confirmInviteUnknown = TestTag("confirm_invite_unknown")
}
