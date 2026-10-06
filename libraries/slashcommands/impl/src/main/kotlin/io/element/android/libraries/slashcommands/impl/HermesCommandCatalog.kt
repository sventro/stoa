/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.slashcommands.impl

/**
 * A Hermes gateway command offered in the slash palette, seeded from the gateway's
 * `COMMAND_REGISTRY` (C:/Users/tyrell/AppData/Local/hermes/hermes-agent/hermes_cli/commands.py).
 * Descriptions and args hints are verbatim from that registry.
 */
internal data class HermesCommand(
    /** WITH the leading slash, e.g. "/status" — matches [io.element.android.libraries.slashcommands.api.SlashCommandSuggestion.command]. */
    val command: String,
    /** Usage hint, e.g. "<prompt>", or null when the registry has no args hint. */
    val parameters: String?,
    /** One line, plain language, verbatim from the registry. */
    val description: String,
    val isAllowedInThread: Boolean = true,
)

/**
 * The owner-ruled seed: the 30 gateway commands WITHOUT the rewriter tranche (/plan /learn /review
 * /refine /loop /subgoal — held for v2). `/topic` is deliberately absent: it collides with the
 * client's own `/topic` command (`Command.TOPIC`), which transforms it into an `m.room.topic` state
 * event and never lets it reach the gateway. The no-collision contract is enforced by
 * [HermesCommandCatalogTest] against [Command.entries] aliases.
 *
 * Strings are hardcoded, not resource-backed: the catalog is owner-curated data, not UI chrome.
 */
internal object HermesCommandCatalog {
    val entries: List<HermesCommand> = listOf(
        HermesCommand("/new", "[name]", "Start a new session (fresh session ID + history)"),
        HermesCommand("/status", null, "Show session, model, token, and context info"),
        HermesCommand("/model", "[model] [--provider name] [--global|--session] [--refresh]", "Switch model (session-scoped; --global to persist)"),
        HermesCommand("/sethome", null, "Set this chat as the home channel"),
        HermesCommand("/usage", "[reset [--force]]", "Show token usage and rate limits; `reset` redeems a banked Codex limit reset"),
        HermesCommand("/queue", "<prompt>", "Queue a prompt for the next turn (doesn't interrupt)"),
        HermesCommand("/steer", "<prompt>", "Inject a message after the next tool call without interrupting"),
        HermesCommand(
            "/goal",
            "[text | draft <text> | show | gate add <cmd> | pause | resume | clear | status | wait <pid> | unwait]",
            "Set a standing goal Hermes works on across turns until achieved",
        ),
        HermesCommand("/help", "[skills|<filter>]", "Show available commands (/help skills lists skill commands, /help <text> filters)"),
        HermesCommand("/commands", "[page]", "Browse all commands and skills (paginated)"),
        HermesCommand("/stop", null, "Kill all running background processes"),
        HermesCommand(
            "/context",
            "[all]",
            "Show detailed context window view with usage gauge, category breakdown, compression stats, and throughput",
        ),
        HermesCommand(
            "/compress",
            "[here [N] | focus topic | --preview|--dry-run]",
            "Compress conversation context (add 'here [N]' to keep recent N turns; --preview shows what would happen)",
        ),
        HermesCommand("/resume", "[name]", "Resume a previously-named session"),
        HermesCommand("/title", "[name]", "Set a title for the current session"),
        HermesCommand("/btw", "<question>", "Ask a side question about the current conversation without interrupting it"),
        HermesCommand("/bg", "<prompt>", "Run a prompt in a separate background session"),
        HermesCommand("/agents", null, "Show active agents and running tasks"),
        HermesCommand(
            "/heartbeat",
            "[every <interval> <prompt> | status | pause | resume | clear]",
            "Set a recurring prompt that re-enters this session when idle",
        ),
        HermesCommand("/save", "<json|md|html> [filename] [redact]", "Export the current conversation (bare /save shows usage)"),
        HermesCommand("/retry", null, "Retry the last message (resend to agent)"),
        HermesCommand("/insights", "[days]", "Show usage insights and analytics"),
        HermesCommand("/profile", null, "Show active profile name and home directory"),
        HermesCommand("/reasoning", "[level|show|hide|full|clamp] [--global]", "Manage reasoning effort and display"),
        HermesCommand(
            "/fast",
            "[normal|fast|auto|cold|status] [--global]",
            "Fast mode — OpenAI Priority Processing / Anthropic Fast Mode (normal/fast/auto/cold)",
        ),
        HermesCommand("/memory", "[pending|approve|reject|approval] [id|on|off]", "Review pending memory writes / toggle the approval gate"),
        HermesCommand("/skills", null, "Search, install, inspect, or manage skills"),
        HermesCommand("/verbose", null, "Cycle tool progress display: off -> new -> all -> verbose"),
        HermesCommand("/yolo", null, "Toggle YOLO mode (skip all dangerous command approvals)"),
        HermesCommand("/approvals", "[manual|smart|off]", "Show or set the persistent dangerous-command approval mode"),
    )
}
