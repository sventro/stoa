<p align="center">
  <img src="https://raw.githubusercontent.com/sventro/stoa/stoa/docs/images/stoa-logo.png" width="140" alt="Stoa">
</p>

# Stoa

Stoa is an Android Matrix client for **talking to AI agents that live in Matrix rooms**. It is a fork
of [Element X Android](https://github.com/element-hq/element-x-android) rebuilt around a household
talking to its agents on a private homeserver: one agent per person, many topic rooms, and a rail
that switches between them like Telegram threads.

It pairs with a small self-hosted stack: [Tuwunel](https://github.com/matrix-construct/tuwunel) as the
(non-federated) homeserver, [ntfy](https://ntfy.sh) for UnifiedPush, and a
[Hermes](https://hermes-agent.nousresearch.com/docs) gateway on the other side of the rooms.

## Why a fork

Element X handles federation, E2EE and the general Matrix room list well. What it — like every
mainstream client — does not do is the agent-household workflow: one agent account shared with thirty
topic rooms, and a home screen that should show *the agent*, not the room list.

Three assumptions Stoa makes that upstream cannot:

- the **agent-cluster** model — rooms grouped by counterpart, a bot-gated composer menu, a fixed room
  template for rooms created from the app;
- a **room rail** that overlays the open room instead of living in a navigation pane;
- **push through a self-hosted ntfy** beside a private homeserver, not a public relay.

So it is a fork kept as close to upstream as possible: upstream stays the `origin` remote, fork
changes attach at existing extension points, and the fork rebases on upstream CalVer tags. Upstream
issues and contributions belong there.

## What Stoa adds

- **Room rail** — a floating sidebar in any room listing every room you share with the current room's
  members, most recent first; tap to switch with no reload flash. A **+** tile creates a room. Widens
  to a named sidebar on tablets.
- **Room creation, the Telegram way** — name and icon on one screen: Noto emoji picker (flat and 3D),
  custom image, live preview, letter-bubble default. Rooms created from the app use a preset (version
  11, private, shared history, unencrypted) and inherit the source room's members.
- **Hold-to-edit room tiles** — long-press any tile for Pin / Edit / Mute / Delete. Pinned rooms sort
  first.
- **Agent-clustered home** — rooms shared with one counterpart collapse into one entry: avatar, name,
  latest room's name and snippet, summed unread badge. Tapping opens the latest room with the rail
  showing the cluster.
- **Hermes command palette** — typing `/` in the composer autocompletes the gateway's commands with
  plain-language descriptions; a menu in agent-cluster rooms shows the same catalogue with curated
  defaults (`/help`, `/new`, `/stop`, `/status`). Unknown `/commands` pass through to the gateway.
- **Rich message rendering** — tables and LaTeX maths (inline and display) render natively on the
  Compose timeline.
- **Message selection and actions** — text selection in the Compose renderer, multi-select with an
  action bar, tap for the message action list, tap-to-copy for links, phone numbers and email
  addresses, and message search through the homeserver.
- **Full-screen composer** — expand the draft to a full-window overlay.
- **Appearance and theming** — theme bundles from open palettes (Catppuccin, GitHub, One Dark/Light,
  Primer and more) in Settings → Appearance, bubble-forward message colours, and the owl app icon,
  status-bar mark and splash.
- **Push via self-hosted ntfy** — notifications with the app closed, nothing routed through a
  third-party gateway; the F-Droid flavour renders the Matrix push payload without Google services.

## Screenshots

Light mode on the left, dark mode on the right; click an image for full size. Taken with demo data on
a local test homeserver.

**Chats — agent-clustered home**

[![Chats home screen, light and dark mode side by side](https://raw.githubusercontent.com/sventro/stoa/stoa/docs/images/screenshots/home.png)](https://raw.githubusercontent.com/sventro/stoa/stoa/docs/images/screenshots/home.png)

**Room rail**

[![A room open with the room rail on the left, light and dark mode side by side](https://raw.githubusercontent.com/sventro/stoa/stoa/docs/images/screenshots/room-rail.png)](https://raw.githubusercontent.com/sventro/stoa/stoa/docs/images/screenshots/room-rail.png)

**Appearance settings**

[![Appearance settings screen, light and dark mode side by side](https://raw.githubusercontent.com/sventro/stoa/stoa/docs/images/screenshots/appearance.png)](https://raw.githubusercontent.com/sventro/stoa/stoa/docs/images/screenshots/appearance.png)

**Command palette and new room**

[![The Hermes command palette popup](https://raw.githubusercontent.com/sventro/stoa/stoa/docs/images/screenshots/palette.png)](https://raw.githubusercontent.com/sventro/stoa/stoa/docs/images/screenshots/palette.png)
[![New room screen with name field, avatar style and emoji picker](https://raw.githubusercontent.com/sventro/stoa/stoa/docs/images/screenshots/new-room.png)](https://raw.githubusercontent.com/sventro/stoa/stoa/docs/images/screenshots/new-room.png)

## Install

Pre-built APKs (arm64-v8a, Android 7+) are in [Releases](https://github.com/sventro/stoa/releases).
Sideload and allow installation from unknown sources.

## Building

Same toolchain as upstream — JDK 21 and the Android SDK.

```
./gradlew :app:assembleFdroidDebug
```

Release builds are signed with a key held outside the repository; maintainer notes are in
[docs/release-signing.md](docs/release-signing.md).

## Server side

- [docs/stoa-server-setup.md](docs/stoa-server-setup.md) — homeserver, push gateway and client for a
  household: Tuwunel + ntfy behind `tailscale serve`, gateway wiring, phone steps.
- [docs/push-notifications-runbook.md](docs/push-notifications-runbook.md) — push troubleshooting:
  the three silent failure modes, verification, triage.

## Upstream

Element X Android is Element's next-generation Matrix client — a total rewrite on the
[Matrix Rust SDK](https://github.com/matrix-org/matrix-rust-sdk), Jetpack Compose and
[Appyx](https://github.com/bumble-tech/appyx), Android 7+. Upstream issues and contributions belong
upstream, not here.

## License

AGPL-3.0, same as upstream — see [LICENSE](./LICENSE). Upstream offers a commercial licence
([LICENSE-COMMERCIAL](./LICENSE-COMMERCIAL)). Each release's source is this repository at its tag.
