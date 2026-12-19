# Stoa

Stoa is an Android Matrix client for **talking to AI agents that live in Matrix rooms** — a fork of
[Element X Android](https://github.com/element-hq/element-x-android) rebuilt around the way a household
actually uses a private homeserver: one family, one agent per person, and many topic rooms that should
switch like Telegram threads instead of being reopened from a room list every time.

It is built to pair with a small self-hosted stack: [Tuwunel](https://github.com/matrix-construct/tuwunel)
as the (non-federated) homeserver, [ntfy](https://ntfy.sh) as the UnifiedPush push gateway, and a
[Hermes](https://hermes-agent.nousresearch.com/docs) agent gateway on the other side of the rooms.

## Why a fork

Element X is the cleanest Android Matrix client (the owner surveyed five before forking it), and it
handles federation, E2EE and the general Matrix room list well. What it does not have — what no
mainstream client has — is the workflow of an agent household: one agent account, thirty topic rooms
shared with it, and a home screen that should show *the agent*, not the room list. Hopping between
thirty threads should feel like Telegram: one tap, sidebar right there, no navigation ceremony.

Several things Stoa does depend on assumptions upstream cannot make for general Matrix users:

- the **agent-cluster** model (rooms grouped by the counterpart you share them with, a bot-gated
  composer menu, a fixed room template for rooms created from the app);
- a **room rail** that overlays whichever room is open rather than living in a navigation pane;
- **push through a self-hosted ntfy** gateway beside a private homeserver instead of a public relay.

So it is a fork, kept as close to upstream as possible: features attach through the existing seams
(overlay view, presenter/state, DI bindings), upstream stays the `origin` remote, and the fork is
rebased on upstream CalVer tags periodically. Upstream issues and contributions belong upstream.

## What Stoa adds

- **The room rail** — a persistent, floating sidebar inside any room listing every room you share
  with the current room's members, ordered by latest activity; one tap switches rooms with no rebuild
  flash (recently used rooms are kept warm and reused). A "+" tile at the top creates a new room. On
  tablets and wide layouts the rail expands to a named sidebar.
- **Room creation, the way Telegram does it** — name + icon on one screen: a bundled Noto emoji picker
  (flat and 3D), a custom-image option, live icon preview, and a letter-bubble default. Every room
  created from the app uses a fixed preset template (room version 11, private chat, shared history, no
  encryption) and pre-selects the source room's members so the setup is predictable from the first room.
- **Hold-to-edit room tiles** — long-press any tile for Pin / Edit / Mute / Delete, with live state;
  pinned rooms sort first under the "+".
- **Agent-clustered home page** — every room you share with one counterpart (an agent or a person)
  collapses into a single home entry: avatar and name, the latest room's name with a message snippet,
  a summed unread badge. Tapping lands in the latest room with the rail showing the cluster. Works for
  any counterpart — multiple family agents each get their own entry.
- **The Hermes command palette** — typing `/` in the composer pops an autocomplete of the Hermes
  gateway's commands, each with a plain-language description. A menu (in agent-cluster rooms) shows
  the same catalog frequency-sorted with a curated default order (`/help`, `/new`, `/stop`, `/status`
  first). Unknown `/commands` pass through to the gateway instead of being swallowed by the client.
- **Rich message rendering** — tables and LaTeX maths draw natively on the Compose timeline
  (`data-mx-maths` from other clients, inline and display), with a bundled permissive LaTeX renderer.
- **Text selection and message actions** — text selection in the Compose renderer, multi-select
  messages with an action bar, a quick tap opening the message action list, tap-to-copy for detected
  links, phone numbers and email addresses, and message search through the homeserver.
- **Full-screen composer** — expand the composer into a full-window overlay for long drafts.
- **Appearance and theming** — theme bundles curated from open palettes (Catppuccin, GitHub,
  One Dark/Light, Primer and more) selectable in Settings → Appearance, with bubble-forward message
  colours; the app icon, status-bar mark and splash are rebranded (the owl).
- **Push via self-hosted ntfy** — pairs with an ntfy/UnifiedPush server beside your homeserver, so
  notifications work with the app closed and nothing routes through a third-party gateway. The fork
  renders the Matrix push payload without Google services (the F-Droid flavour).

## Screenshots

Demo data on a local test homeserver — light mode on the left, dark mode on the right. Click any image to open the full-size PNG.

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

Pre-built release APKs are attached to [Releases](https://github.com/sventro/stoa/releases)
(arm64-v8a, Android 7+; sideload the APK and allow installation from unknown sources). Releases are
signed with the Stoa release key — every future release is signed with the same key and installs as
an update over this one.

## Building

Same toolchain as upstream: JDK 21 and the Android SDK.

```
./gradlew :app:assembleFdroidRelease      # release APK (needs the release signing secrets, see below)
./gradlew :app:assembleFdroidDebug        # debug build, no signing secrets needed
```

The release build type signs with a release key held **outside** the repository. It reads the
passwords from the environment (`STOA_RELEASE_STORE_PASSWORD`, `STOA_RELEASE_KEY_PASSWORD`) or from
`~/.gradle/gradle.properties` (`signing.stoaRelease.storePassword` / `keyPassword`), with the keystore
at `~/.keystores/stoa-release.keystore` (alias `stoa`); a release build without them fails with a
message naming the missing setting. The keystore itself is never committed.

## Server side

- [docs/stoa-server-setup.md](docs/stoa-server-setup.md) — standing up the homeserver, push gateway
  and client for a household: Tuwunel + ntfy behind `tailscale serve`, the gateway wiring, and the
  phone steps.
- [docs/push-notifications-runbook.md](docs/push-notifications-runbook.md) — push notification
  troubleshooting: the three silent failure modes, the verification instruments, and triage.

## Upstream

Element X Android is the next-generation [Matrix](https://matrix.org/) client provided by
[Element](https://element.io/), a total rewrite using the [Matrix Rust SDK](https://github.com/matrix-org/matrix-rust-sdk),
Jetpack Compose, and [Appyx](https://github.com/bumble-tech/appyx) navigation, targeting Android 7+.

- Upstream screenshots, translations and documentation live in the upstream repository.
- Upstream issues and contributions belong there, not here.

## Copyright and License

Same as upstream — see the [LICENSE](./LICENSE) file. Stoa's changes carry the same license: AGPL-3.0
(upstream offers a commercial alternative; see [LICENSE-COMMERCIAL](./LICENSE-COMMERCIAL)). Source for
each release is this repository at the corresponding tag.
