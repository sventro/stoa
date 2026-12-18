# Stoa

Stoa is a private fork of [Element X Android](https://github.com/element-hq/element-x-android), the next-generation Matrix client, rebuilt for one purpose: **a Telegram-style experience for homeserver-owning families whose agents live in Matrix rooms.**

The reason for the fork is a workflow gap no existing Android Matrix client covers: the owner's Hermes agent (@deckard) communicates through a cluster of topic rooms on a private homeserver (Tuwunel, self-hosted, non-federated), and hopping between 30 threads should feel like Telegram — one tap, sidebar right there — not like re-opening a room from a list every time. Element X is the cleanest Matrix client on Android (the owner surveyed five before forking it); these are the changes that make it home.

## What Stoa changes

- **The room rail** — a persistent, floating sidebar inside any room showing every room you share with the current room's members, ordered by latest activity. One tap to switch rooms, no navigation ceremony. A "+" tile at the top of the rail creates a new room.
- **Room creation, the way Telegram does it** — name + icon in one screen: a bundled Noto emoji picker (flat and 3D stills, category headers, ten animals), a custom-image option, a live icon preview that animates between selections, and a letter-bubble speech default. Every new room uses a fixed preset template so the setup is predictable from the first room.
- **Hold-to-edit** — long-press any room tile: a four-item menu (Pin / Edit / Mute / Delete) with live state, pin and mute indicators on the tiles, and pinned rooms sorting first under the "+".
- **Agent-clustered home page** — every room you share with one counterpart (an agent or a person) collapses into a single home entry: their avatar and name, the latest room's name with a message snippet, a summed unread badge. Tap lands in the latest room with the rail showing the cluster. Works for any counterpart — multiple family agents each get their own entry.
- **The command palette** — typing `/` in the composer pops an autocomplete of the Hermes gateway's 30 commands, each with a plain-language description of what it does. A hamburger menu (agent-cluster rooms only) shows the same catalog frequency-sorted with a curated default order (`/help`, `/new`, `/stop`, `/status` first). Unknown `/commands` pass through to the gateway instead of being swallowed by the client.
- **Push via self-hosted ntfy** — pairs with an ntfy/UnifiedPush server beside your homeserver, so notifications work with the app closed and nothing routes through third-party gateways.

Open items and future work are tracked in the [issues](https://github.com/sventro/stoa/issues).

## Why fork instead of contribute upstream

These changes target a personal-workflow the upstream client intentionally doesn't serve: single-user families-of-agents on private homeservers, no federation, no public-facing posture. Several features (the rail, the home clustering, the agent-only gating) depend on assumptions upstream can't make for general Matrix users. The fork stays private until polished; upstream remains `origin`, so upstream changes can be pulled and merged alongside.

## Building

Same toolchain as upstream (JDK 21, Android SDK). The fork ships release builds signed with an owner-held keystore:

```
./gradlew :app:assembleFdroidRelease
```

Debug builds work as upstream: `./gradlew :app:assembleFdroidDebug`.

Pre-built release APKs are attached to [Releases](https://github.com/sventro/stoa/releases). For the server side — homeserver, push gateway and client setup — see [docs/stoa-server-setup.md](docs/stoa-server-setup.md) and [docs/push-notifications-runbook.md](docs/push-notifications-runbook.md).

## Upstream

Element X Android is the next-generation [Matrix](https://matrix.org/) client provided by [Element](https://element.io/), a total rewrite using the [Matrix Rust SDK](https://github.com/matrix-org/matrix-rust-sdk), Jetpack Compose, and [Appyx](https://github.com/bumble-tech/appyx) navigation, targeting Android 7+.

- [Screenshots](#screenshots), [translations](https://localazy.com/p/element), and upstream documentation live in the upstream repository.
- Upstream issues and contributions belong there, not here.

## Copyright and License

Same as upstream — see the [LICENSE](./LICENSE) file. All fork changes carry the same license.