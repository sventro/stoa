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
 * The owner-ruled seed: the 40 gateway commands WITHOUT the rewriter tranche (/plan /learn /review
 * /refine /loop /subgoal — held for v2). `/topic` is deliberately absent: it collides with the
 * client's own `/topic` command (`Command.TOPIC`), which transforms it into an `m.room.topic` state
 * event and never lets it reach the gateway. The no-collision contract is enforced by
 * [HermesCommandCatalogTest] against [Command.entries] aliases.
 *
 * Strings are hardcoded, not resource-backed: the catalog is owner-curated data, not UI chrome.
 */
internal object HermesCommandCatalog {
    /**
     * Curated default ordering, applied before any usage history exists. The owner named the front
     * four ("help new stop and status up first"); the rest are ordered by usefulness — the
     * conversational essentials before the niche session/tuning machinery.
     */
    val entries: List<HermesCommand> = listOf(
        HermesCommand("/help", "[skills|<filter>]", "Show available commands (/help skills lists skill commands, /help <text> filters)"),
        HermesCommand("/new", "[name]", "Start a new session (fresh session ID + history)"),
        HermesCommand("/stop", null, "Kill all running background processes"),
        HermesCommand("/status", null, "Show session, model, token, and context info"),
        HermesCommand("/voice", "[on|off|tts|status]", "Toggle voice mode"),
        HermesCommand("/approve", "[session|always]", "Approve a pending dangerous command"),
        HermesCommand("/deny", "[all] [reason]", "Deny a pending dangerous command (optionally with a reason)"),
        HermesCommand("/pause", "[reason | off]", "Pause new work globally (emergency stop); '/pause off' resumes"),
        HermesCommand("/restart", null, "Gracefully restart the gateway after draining active runs"),
        HermesCommand("/commands", "[page]", "Browse all commands and skills (paginated)"),
        HermesCommand("/queue", "<prompt>", "Queue a prompt for the next turn (doesn't interrupt)"),
        HermesCommand("/steer", "<prompt>", "Inject a message after the next tool call without interrupting"),
        HermesCommand("/btw", "<question>", "Ask a side question about the current conversation without interrupting it"),
        HermesCommand("/bg", "<prompt>", "Run a prompt in a separate background session"),
        HermesCommand("/retry", null, "Retry the last message (resend to agent)"),
        HermesCommand("/resume", "[name]", "Resume a previously-named session"),
        HermesCommand("/undo", "[N]", "Back up N user turns and re-prompt (default 1)"),
        HermesCommand("/branch", "[--here] [name]", "Branch the current session (new thread on Discord/Telegram/Slack/Matrix; --here stays here)"),
        HermesCommand("/sessions", null, "Browse and resume previous sessions"),
        HermesCommand("/title", "[name]", "Set a title for the current session"),
        HermesCommand("/model", "[model] [--provider name] [--global|--session] [--refresh]", "Switch model (session-scoped; --global to persist)"),
        HermesCommand("/reasoning", "[level|show|hide|full|clamp] [--global]", "Manage reasoning effort and display"),
        HermesCommand(
            "/fast",
            "[normal|fast|auto|cold|status] [--global]",
            "Fast mode — OpenAI Priority Processing / Anthropic Fast Mode (normal/fast/auto/cold)",
        ),
        HermesCommand("/context", "[all]", "Show detailed context window view with usage gauge, category breakdown, compression stats, and throughput"),
        HermesCommand(
            "/compress",
            "[here [N] | focus topic | --preview|--dry-run]",
            "Compress conversation context (add 'here [N]' to keep recent N turns; --preview shows what would happen)",
        ),
        HermesCommand("/usage", "[reset [--force]]", "Show token usage and rate limits; `reset` redeems a banked Codex limit reset"),
        HermesCommand("/agents", null, "Show active agents and running tasks"),
        HermesCommand(
            "/goal",
            "[text | draft <text> | show | gate add <cmd> | pause | resume | clear | status | wait <pid> | unwait]",
            "Set a standing goal Hermes works on across turns until achieved",
        ),
        HermesCommand(
            "/heartbeat",
            "[every <interval> <prompt> | status | pause | resume | clear]",
            "Set a recurring prompt that re-enters this session when idle",
        ),
        HermesCommand("/memory", "[pending|approve|reject|approval] [id|on|off]", "Review pending memory writes / toggle the approval gate"),
        HermesCommand("/skills", null, "Search, install, inspect, or manage skills"),
        HermesCommand("/sethome", null, "Set this chat as the home channel"),
        HermesCommand("/save", "<json|md|html> [filename] [redact]", "Export the current conversation (bare /save shows usage)"),
        HermesCommand("/insights", "[days]", "Show usage insights and analytics"),
        HermesCommand("/profile", null, "Show active profile name and home directory"),
        HermesCommand("/whoami", null, "Show your slash command access (admin / user)"),
        HermesCommand("/version", null, "Show Hermes Agent version"),
        HermesCommand("/verbose", null, "Cycle tool progress display: off -> new -> all -> verbose"),
        HermesCommand("/yolo", null, "Toggle YOLO mode (skip all dangerous command approvals)"),
        HermesCommand("/approvals", "[manual|smart|off]", "Show or set the persistent dangerous-command approval mode"),
    )

    /** Index of [command] in the curated list, or [Int.MAX_VALUE] for a command not in the catalog. */
    fun defaultPriority(command: String): Int =
        entries.indexOfFirst { it.command.equals(command, ignoreCase = true) }.let { if (it == -1) Int.MAX_VALUE else it }
}
