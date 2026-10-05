# Stoa Room Creation Flow — Oracle Spec

Date: 2026-10-05. Author: Oracle. Status: spec ready for Architekton.
Base: elementx-fork@stoa @ 01d6e7054b (retention v2). Nothing from stoa-flash-archive is assumed.

Evidence receipts (all on disk under `.council/`):
- `oracle-template-evidence.json` — full state reads of all 7 rooms @sven has joined on home.arpa, plus server capabilities.
- `oracle-mdirect-evidence.json` — m.direct account data + member-event probes.
- `oracle-probe-rooms.py`, `oracle-probe-mdirect*.py`, `oracle-probe-media.py` — the read-only probe scripts (rerunnable).

ID correction for the record: the brief's room IDs are stale after the post-wedge rebuild. `!vAMU09HEihAGhATN8W` is now "Weekly Update"; the real "Calliope Management" is `!wqReUnQoOw92FuVjC5`. All seven joined rooms were probed; every owner room shares identical creation parameters, so the template derivation is unaffected. The admin room `!XHNxC28cHlz5QrFt2x` (conduit-created: guest forbidden, all-0 power levels) is excluded from the template — it is not one of "our rooms".

The template is defined by its END STATE — the state events a created room must carry — not by the literal request body. The acceptance test compares against the evidence table, which keeps the template auditable even if the wire mechanics change.

---

## Template Definition

Name: **Stoa Topic Room Template v1**.

### Observed end state (evidence, five topic rooms: ToE, Sitrep, Calliope Management, Weekly Update, Council)

| State event | Observed content (identical across all five) |
|---|---|
| `m.room.create` | `{"room_version": "11"}` — nothing else (no creation_content, no m.federate) |
| `m.room.join_rules` | `{"join_rule": "invite"}` |
| `m.room.history_visibility` | `{"history_visibility": "shared"}` |
| `m.room.guest_access` | `{"guest_access": "can_join"}` |
| `m.room.encryption` | absent (404) — no encryption event |
| `m.room.power_levels` | ban=50, kick=50, redact=50, invite=**0**, events_default=0, state_default=50, users_default=0, notifications.room=50, users={creator:100} only, events={m.poll.response:0, org.matrix.msc3381.poll.response:0, m.room.encryption:100, m.room.history_visibility:100, m.room.power_levels:100, m.room.server_acl:100, m.room.tombstone:100} — **no m.call.member keys** |
| `m.room.name` / `m.room.topic` | set (user content) |
| `m.room.avatar` | mxc pointing at a raw-uploaded PNG |
| members | exactly 2: creator + @deckard (bot) |
| account data | all five in the creator's `m.direct` under `@deckard:home.arpa` |

DM-room divergence, noted deliberately: the "Deckard" DM (`!6UdZ0eFyDWh8OE1hIN`) was created `trusted_private_chat` and shows `users={@sven:100, @hermes:100}` (the old bot at 100). The template follows the five topic rooms — that is what the owner called "our rooms". See Open Question 3.

### Template parameters (what the client sends)

```kotlin
fun parameters(name: String, topic: String?, avatarMxc: String?): CreateRoomParameters =
    CreateRoomParameters(
        name = name,
        topic = topic,                    // UI labels it "Description"; Matrix field is topic
        isEncrypted = false,              // stack runs E2EE-off; evidence has no encryption event
        isDirect = true,                  // m.direct marking -> rail isDm predicate (see below)
        visibility = RoomVisibility.Private,
        preset = RoomPreset.PRIVATE_CHAT,  // matches the five topic rooms
        invite = null,                    // invites happen at AddPeople, after user confirms
        avatar = avatarMxc,               // mxc from the raw PNG upload
        joinRuleOverride = null,          // preset gives "invite" — evidence agrees
        historyVisibilityOverride = null, // server default lands at "shared" — DO NOT send
                                          // upstream's Invited override here (see divergence 1)
        roomAliasName = Optional.empty(),
        isSpace = false,
        powerLevelContentOverride = STOA_POWER_LEVELS,  // new additive param (Phase 1)
    )

val STOA_POWER_LEVELS = PowerLevels(invite = 0, /* everything else null/empty */)
```

### Why each value

- **Room version 11 — NOT set by the client.** The server pins it: `tuwunel.toml` has `default_room_version = "11"` (v12 rooms wedge with "no forward extremities" on 1.9.3, reproduced twice, 2026-10-02/03), and capabilities confirm default=11 with 10/11/12 stable. The Kotlin SDK has no room-version field at all. Omitting it is both the only option and the correct one: if the server's pin ever changes, Stoa follows without a client release. Nothing server-specific is hardcoded client-side.
- **History visibility shared — by omission.** The creation scripts that built the owner's rooms sent no `history_visibility`; the server default under private_chat landed at `shared`. Upstream's `ConfigureRoomPresenter` private path sends `RoomHistoryVisibility.Invited` (ConfigureRoomPresenter.kt:264) — that would diverge from every existing room. The Stoa builder must not send it.
- **Power levels — the one forced fork change.** `RustMatrixClient.createRoom` unconditionally sends `power_level_content_override` from `defaultRoomCreationPowerLevels` (RustMatrixClient.kt:435, :997-1016): for a private non-space room that is `invite=50` plus `m.call.member:0` / `org.matrix.msc3401.call.member:0` event keys. Evidence rooms have `invite=0` and no call-member keys — i.e. the evidence rooms carry the *plain private_chat preset* power levels, and the SDK's default override is the only thing that would diverge. Fix: add `powerLevelContentOverride: PowerLevels? = null` to `CreateRoomParameters` (api) and honor it in `RustMatrixClient.createRoom` (impl) when non-null. Default null = upstream behavior unchanged. Stoa passes `invite=0, rest null/empty`; the server merges the override over the preset per-key (the SDK's own `users={}` / `events={...}` override demonstrably merges — existing rooms created through it kept the preset's users and event keys), so the preset's keys survive and the call-member keys never appear. Phase 0 spike verifies the merge end-state byte-for-byte before the object is frozen.
- **Encryption off.** `MATRIX_E2EE_MODE=off` for the stack; no `m.room.encryption` event in any evidence room. Hardcoded `false` — not derived from `sessionEnterpriseService` (upstream derives it there; on this server it would also resolve false, but the template is fixed by ruling).
- **isDirect=true.** The rail's cluster predicate is `isDm && joinedMembersCount == 2` (RoomSwitcherPresenter.kt:74), and `isDm` in the SDK comes from the room's presence in the creator's `m.direct`. Evidence: all six owner rooms — including the five created *without* is_direct by the rebuild scripts — are in @sven's m.direct under @deckard. Who marked the five topic rooms is unpinned (the creation scripts don't write it; the Hermes gateway writes only the bot's own account data, adapter.py `_on_invite` marks the *invitee* side). The design does not depend on the answer: create with `isDirect=true`, and Phase 0 determines whether the creator-side m.direct lands from creation alone. If it does not, the Stoa presenter does an explicit read-modify-write merge via `MatrixClient.getAccountData("m.direct")` / `setAccountData` (MatrixClient.kt:449/457) after creation — deterministic, needs no server cooperation. Either way the marking happens inside the flow, before the rail needs it.
- **Join rule / guest access — by preset.** private_chat yields `invite` + `can_join`, matching evidence. No overrides.
- **Members = 2.** The cluster shape. Invites are collected at AddPeople and sent post-create (ruling 4: pre-selection only, user can deselect — so invites cannot be baked into createRoom or deselection could not be honored cleanly).

### Where the constants live

One object: `features/createroom/impl/src/main/kotlin/io/element/android/features/createroom/impl/StoaRoomTemplate.kt`. Both entry points and any future caller funnel through `StoaRoomTemplate.parameters(...)`; a unit test asserts the mapping field-by-field; the Phase 0/5 live test asserts the created room's state against the evidence table. The object's KDoc cites `.council/oracle-template-evidence.json` as its provenance. One source, one test, auditable by name.

---

## Architecture

### Nav placement — recommendation: a new leaf NavTarget on the LoggedIn backstack

That depends on what the flow must survive, and only one placement does:

- **Dialog/bottom-sheet over the room — rejected.** The flow has two screens with their own back semantics (configure → add people), and the room screen's timeline container already hosts the rail overlay (via `LocalRoomSwitcherSlot`) and the composer-height geometry. Nesting a multi-screen sheet in there is more diff, not less, and it re-opens the composer-height/zero-frame class of bugs this fork just fixed.
- **A flow attached to the rail — rejected.** The rail is an overlay CompositionLocal (`RoomSwitcherSlot`, libraries/ui-common/.../RoomSwitcherSlot.kt), not a nav target; it has no backstack and no lifecycle of its own.
- **Chosen: `NavTarget.CreateStoaRoom(sourceRoomId: RoomId?)` pushed on LoggedInFlowNode's backstack** — the exact pattern upstream already uses for `NavTarget.CreateSpace` (LoggedInFlowNode.kt:584-600).

Back-stack semantics, which the owner's "back = Home always" ruling constrains:

- **Cancel:** `backstack.pop()` → returns to the prior state (the room stays ACTIVE, or Home). Nothing else touched.
- **Success:** `onRoomCreated(roomId)` → `attachRoom(roomIdOrAlias, clearBackstack = true)` → `AttachRoomOperation.invokeRailSwitch` (LoggedInFlowNode.kt:1071-1103) rewrites the stack to `parked rooms + Home(STASHED) + new Room(ACTIVE)`. The flow's element is dropped from the result entirely (it is neither a Room nor Home). Back from the new room promotes Home. The invariant holds by construction, and the existing retention tests keep pinning it.

### The two entry points — one flow, two triggers

**1. Rail top tile (new, small).** In `RoomSwitcherView.kt`, a pinned "+" tile as the first item of both LazyColumns — the compact rail (items at :128) and the sidebar (items at :266). Tile anatomy copies `RailAvatar`: 44dp avatar-shaped placeholder carrying a Compound add icon instead of a room avatar, same padding/shape, a string label + `contentDescription` for a11y. The selection bar machinery is not involved (the tile is never selected — it is not a room). Threading: `RoomSwitcherOverlay(state, selectedRoomId, onRoomClick, onNewRoomClick)` → both rail and sidebar → tile; `RoomSwitcherState.roomSwitcherSlot(...)` (LoggedInFlowNode.kt:944-969) gains the `onNewRoomClick` param; LoggedInFlowNode wires it to `backstack.push(NavTarget.CreateStoaRoom(sourceRoomId = railState.currentRoomId))`.

Caveat inherited from the rail's design: the overlay renders only when a cluster exists (`roomSwitcherSlot` returns null when `rooms.isEmpty()`, :950), so in a non-cluster room there is no rail and no tile — the Home FAB is the only entry there. Open Question 1.

**2. Home FAB repoint (one line).** The FAB already exists (`HomeFloatingActionButton` in HomeView, wired via `onStartChatClick = callback::navigateToCreateRoom`, HomeFlowNode.kt:224). Change only the callback body in LoggedInFlowNode (:407-409): push `NavTarget.CreateStoaRoom(sourceRoomId = null)` instead of `NavTarget.CreateRoom`. Ruling 2 satisfied — the FAB opens the creation flow directly, no StartChat menu in between, from the very first room for any user. No pre-selection on this path (there is no current room at Home).

### Reused vs new

**Reused as-is:**
- `CreateRoomFlowNode` — the ConfigureRoom → AddPeople → callback shell (features/createroom/impl/CreateRoomFlowNode.kt). The Stoa Configure screen replaces only the ConfigureRoom *resolution* inside its `resolve()`; the AddPeople branch is untouched.
- `AddPeopleNode` + the whole `InvitePeople` renderer/presenter machinery (search, suggestions, unknown-user modal, `sendInvites` via `room.inviteUserById`).
- `Avatar` component, `AsyncAction` patterns, gallery image picking (`AvatarAction.ChoosePhoto`), Compound tokens.
- `attachRoom` + the retention v2 rail-switch landing path — untouched.

**Modified (additive; upstream behavior preserved):**
- `CreateRoomParameters` + `RustMatrixClient.createRoom`: `powerLevelContentOverride: PowerLevels? = null` (Phase 1).
- `CreateRoomFlowNode.Inputs` / `NavTarget.AddPeople` / `AddPeopleNode.Inputs`: additive `sourceRoomId: RoomId? = null` threading (defaults keep every upstream call site compiling).
- `InvitePeoplePresenter.Factory.create(...)`: additive `sourceRoomId: RoomId? = null`.
- `HomeEntryPoint.Callback.navigateToCreateRoom` body (the one-line repoint).

**New:**
- `StoaRoomTemplate.kt` (Phase 1).
- The Stoa Configure screen, per the repo's file-per-screen conventions: `StoaConfigureRoomNode/Presenter/State/Event/View/PreviewParam.kt`. Fields: name, description, avatar picker, create button, error state. Upstream `ConfigureRoomView`'s visibility/join-rule/address controls are deliberately absent — the template is fixed; that is the product requirement.
- Emoji asset bundle + picker grid composable (scope below).
- Rail "+" tile composable.

**Deliberately NOT reused:** `ConfigureRoomPresenter.createRoom` (sends `historyVisibilityOverride=Invited` and derives encryption — both diverge; the Stoa presenter builds parameters from `StoaRoomTemplate` instead), and `uploadAvatar`'s JPEG preprocess *for emoji assets* (ConfigureRoomPresenter.kt:302-311 re-encodes to JPEG, which destroys PNG transparency; the emoji path uploads raw PNG bytes — matching how the owner's own room icons were made, create_rooms.py raw PNG → media upload → m.room.avatar). Gallery-picked custom images keep the upstream preprocess path.

### Member pre-selection

- Rail entry: `sourceRoomId = railState.currentRoomId`. Home entry: null → no pre-selection.
- Mechanism: presenter-side seeding in `DefaultInvitePeoplePresenter` (it already injects `matrixClient`). In `present()`, a one-shot `produceState`: if `sourceRoomId != null` and `selectedUsers` is still empty → `matrixClient.getJoinedRoom(sourceRoomId)?.getMembers(limit = 100)` → filter `membership.isActive()` → exclude own session id → map `RoomMember` → `MatrixUser` → seed `selectedUsers` once. Precedent for the member collection: `createRoomFromDm` (DefaultInvitePeoplePresenter.kt:280-284). The fetch is async — never `runBlocking`; seeding lands in existing Compose state and the picker updates when it arrives. If the source room is gone (left mid-flow), pre-selection is silently empty.
- The user can deselect anything via the existing toggle — ruling 4 honored by leaving the picker's semantics untouched.
- Invites fire only at AddPeople confirmation, via upstream's `sendInvites` — not baked into createRoom (deselection could not be honored otherwise).

### Avatar / emoji picker — scope stated honestly

**Real in v1:**
- Bundled stills: Noto flat (72px PNGs; SVG sources also available in-repo) + Noto 3D (128px PNGs; `3D/png/{512,128,72,32}` verified live, ~1000 emoji per size). License verified: OFL-1.1 (repo root and `3D/fonts/LICENSE` both) — APK bundling explicitly permitted; ship the OFL notice in the third-party screen. Payload is measured at bundle time; if the full 3D@128 set is too heavy, ship a curated starter subset and let the full set follow — the picker is data-driven either way.
- Custom image: the existing gallery path (JPEG preprocess, upstream behavior).
- Upload: emoji → raw PNG bytes → `matrixClient.uploadMedia(MimeTypes.Png, bytes)` → mxc → `avatar` param of createRoom (ends in `m.room.avatar`, same as the evidence rooms' post-create state PUT).
- Render: nothing to build. The session ImageLoader already registers `SvgDecoder` + `AnimatedImageDecoder` (GIF and animated WebP, API 28+) with `GifDecoder` fallback below (ImageLoaderFactories.kt:54-60). mxc avatars render in rail, Home, and room today.
- Search: shortcode/name lookup over a small bundled name map (source: noto-emoji's `emoji_annotations.txt` / googlefonts/emoji-metadata).

**Deferred, and why (the owner asked for "the 3d and animated ones by default" — this is the fact he needs):** there is no open, redistributable bundle of Google's animated Noto emoji. `google/animated-emoji` and `googlefonts/animated-emoji` do not exist; the noto-emoji repo (2D/3D/colrv1/images, 15 branches) contains no animated asset directory. What animates in Google's own products is not published under an open license. So v1 ships the 3D stills (real) and defers animation — an asset-availability fact, not a design choice. The pipeline is animation-ready: raw-bytes upload preserves animation, and `AnimatedImageDecoder` already renders GIF/animated-WebP avatars everywhere. When open animated assets appear (or the owner supplies GIF/WebP files), they drop into the same bundle → upload → render path with zero architecture change.

### Instant rail landing

Success: `onRoomCreated` → `attachRoom(clearBackstack = true)` → the stack becomes `parked + Home(STASHED) + new Room(ACTIVE)`; the flow element drops out. No navigation ceremony.

The new room's Rust tier already exists — `RustMatrixClient.createRoom` awaits the room back from sync as JOINED for up to 30s (RustMatrixClient.kt:464-469). The rail's pre-warm `LaunchedEffect(railState.rooms)` (LoggedInFlowNode.kt:798-813) registers the room into `RailRoomsPool` and primes its timeline replay cache once the cluster updates — the existing mechanism, no changes.

Cluster timing, honestly: the room enters the rail when it is `isDm` (m.direct marked — done inside the flow) AND `joinedMembersCount == 2` (the invitee has joined). Until the invitee joins, the room has one joined member and does not match `clusterRooms`. On this LAN server the bot auto-joins within seconds (the gateway auto-joins invites from authorized users), so the tile appears without ceremony — but not frame-instant. Tests assert eventual appearance with a generous timeout (30s), not frame timing. Consequence, stated: a room whose invitee never joins, or with 3+ joined members, does not cluster — existing rail semantics (Open Question 8).

---

## Build Order

Base: stoa @ 01d6e7054b only. One phase = one commit, sentence-style titles, ≤500 production additions per commit (repo conventions, AGENTS.md). Read-only constraint on the server: Phase 0 creates throwaway rooms under a registered test account (e.g. `@stoa-spike`, registration token exists) — never under `@sven`, so the owner's account data and room list stay clean.

### Phase 0 — Template spike (decides the wire shape before anything is built)
- Extend the `.council/oracle-probe-rooms.py` pattern: create candidate rooms against 127.0.0.1:8008 under the test account; read back full state; diff against `oracle-template-evidence.json`.
- Nail three unknowns: (a) the `power_level_content_override` merge end-state — `invite=0` lands, the preset's event keys (poll/encryption/history/power/acl/tombstone) survive, no call-member keys appear; (b) whether `isDirect=true` creation marks the *creator's* m.direct without client action — decides the explicit `setAccountData` fallback; (c) history visibility lands `shared` with no override sent.
- Deliverables: spike script + results file in `.council/`; the frozen `STOA_POWER_LEVELS` shape; the m.direct decision recorded in this spec's appendix.
- Acceptance: a created room's state events match the evidence table (all rows); the m.direct answer is documented; throwaway rooms are left named `stoa-spike-*` for the owner to purge.

### Phase 1 — SDK param + template object
- `libraries/matrix/api/.../CreateRoomParameters.kt`: + `powerLevelContentOverride: PowerLevels? = null`.
- `libraries/matrix/impl/.../RustMatrixClient.kt` `createRoom` (:432-471): use the parameter's override when non-null, else the existing `defaultRoomCreationPowerLevels` path.
- `features/createroom/impl/.../StoaRoomTemplate.kt`: `parameters(...)` + `STOA_POWER_LEVELS` + KDoc citing the evidence file.
- Acceptance: unit tests — template field mapping asserted one field at a time; `FakeFfiClient` receives the override; every existing matrix/createroom test green (null default = upstream behavior unchanged).

### Phase 2 — Nav target + both entries
- `LoggedInFlowNode.kt`: `@Parcelize data class CreateStoaRoom(val sourceRoomId: RoomId?) : NavTarget`; `resolve()` branch modeled on the CreateSpace branch (:584-600) building `CreateRoomFlowNode` with `Inputs(isSpace=false, parentSpaceId=null, sourceRoomId=...)`; `onRoomCreated` → `attachRoom(roomIdOrAlias, clearBackstack = true)`.
- FAB repoint: `navigateToCreateRoom` body (:407-409) pushes `CreateStoaRoom(null)`.
- Rail tile: `RoomSwitcherView.kt` — pinned first item in both LazyColumns; param threading through `RoomSwitcherOverlay`, `RoomSwitcherState.roomSwitcherSlot`; a11y label.
- Acceptance: backstack unit tests — push from room and from Home; cancel pops to the prior state; success rewrites to `parked + Home + room`; back from the new room is Home; the full retention suite green; tile previews in compact and expanded width modes.

### Phase 3 — Stoa Configure screen
- `StoaConfigureRoom{Node,Presenter,State,Event,View,PreviewParam}.kt`, resolved from `CreateRoomFlowNode`'s ConfigureRoom branch.
- Screen: name field, description field, avatar picker (emoji grid over bundled assets + gallery custom image), create button, error state. Create: upload avatar (raw PNG for emoji / preprocess for gallery) → `StoaRoomTemplate.parameters(...)` → `matrixClient.createRoom` → m.direct fallback per Phase 0 → `backstack.replace(NavTarget.AddPeople(roomId, sourceRoomId))`.
- Strings: `temporary.xml`, en-GB, `screen_createroom_*` naming; previews in `ElementPreview`; Record-Screenshots label on the PR.
- Acceptance: presenter tests (Turbine) — happy path asserts the exact template parameters reach the client (not a mock-away); error path; avatar selection state; the m.direct fallback is exercised on the real flow (canonical constraint: a hook nothing passes is dead code).

### Phase 4 — AddPeople pre-selection
- Threading: `CreateRoomFlowNode.NavTarget.AddPeople` gains `sourceRoomId`; `AddPeopleNode.Inputs` gains it; `InvitePeoplePresenter.Factory.create` gains it; presenter seeds per the Architecture section.
- Acceptance: presenter tests with `FakeMatrixClient` — from a room: the source room's active members minus self arrive preselected; deselect works; from Home: empty selection; the invite-send path is exercised through `sendInvites`.

### Phase 5 — Landing E2E + polish
- Live-server E2E under the test account: entry → create with an emoji avatar → invite → bot joins → room appears in the rail (timeout-bounded) → back = Home → prior room still parked and warm.
- Device verification on the owner's OnePlus — the owner's device is the arbiter, per the flash-hunt precedent.
- Acceptance: the global criteria sweep below.

### Global acceptance criteria
1. Both entries open the same flow; the Home FAB opens it directly (no StartChat menu).
2. A room created through the flow matches the evidence table on the server: v11, join_rule invite, history shared, guest can_join, no encryption event, PL invite=0 with the preset's event keys and no call-member keys (probe-verified, not inferred).
3. Both entries produce identical parameters — single `StoaRoomTemplate` object, one test.
4. Rail entry pre-selects the source room's active members minus self; Home entry pre-selects nothing; deselection works in both.
5. Post-create: the creator's m.direct contains the room; the rail shows it once it has 2 joined members; back from it is Home; the prior room stays parked warm.
6. Emoji avatars upload as PNG with transparency preserved and render correctly in rail, Home, and room.
7. Every spec'd behavior is implemented and exercised by a test asserting the real flow — no unused hooks, no mock-only greens (canonical constraint, source council-constraint).

---

## Open Questions for the Owner

1. **Rail tile when no cluster exists.** The rail renders only when a cluster exists (`roomSwitcherSlot` returns null otherwise), so in a non-cluster room there is no rail tile and the Home FAB is the only entry. Want a standalone "+" rail (just the tile) for that case? Recommendation: no — minimal diff; the FAB covers it.
2. **`NavTarget.CreateRoom` (upstream StartChat menu) becomes unreachable** after the FAB repoint. Keep the branch (zero runtime cost, upstream-merge comfort) or delete it? Recommendation: keep; revisit at the next upstream merge. Elenchos call.
3. **Template preset — confirm the reference set.** Evidence splits: the five topic rooms are `private_chat` (bot ends at power level 0); the Deckard DM is `trusted_private_chat` (bot at 100). The template follows the topic rooms. Confirm "our rooms" means the topic rooms, not the DM.
4. **PL override mechanics.** Reproducing `invite=0` requires the small additive fork param in libraries/matrix (`powerLevelContentOverride`). The alternative is accepting upstream's `invite=50` divergence. Recommendation: do the override — the template's whole point is that a probed room matches, auditable.
5. **Family + bot.** The Hermes gateway auto-joins only for `MATRIX_ALLOWED_USERS` (currently `@sven` only). If Bea or your dad invite @deckard from their Stoa, the bot will not join unless the allow-list is extended — that is server-side config, not a client change. Their rail clusters still work for any two-member direct rooms they create with each other. Decide whether to extend the list.
6. **Animated emoji deferral.** Confirmed by live asset search: no open, redistributable animated Noto bundle exists (`google/animated-emoji` and `googlefonts/animated-emoji` absent; noto-emoji has no animated asset directory). v1 ships flat + 3D stills; animated assets drop in later with zero architecture change (raw-bytes upload preserves animation; `AnimatedImageDecoder` already renders GIF/animated-WebP). Confirm the deferral.
7. **Who wrote @sven's m.direct for the topic rooms is unpinned** — the creation scripts did not, and the gateway writes only the bot's own account data. It does not block the design (isDirect at creation + explicit merge fallback covers both cases), but Phase 0 answers it, and the answer lands in the spec appendix for audit.
8. **Cluster shape.** Rooms with 3+ joined members — or an invitee who never joins — do not appear in the rail (existing `clusterRooms` semantics: `isDm && joinedMembersCount == 2`). Inviting more than one person takes the room out of the rail shape. Confirm acceptable; it matches today's behavior, and the flow does not change it.

---

### Appendix (filled at Phase 0)

Architekton ran the spike on 2026-10-06 under throwaway account `@stoa-spike` (registration token read from the server config on disk, not memory). Probe scripts: `.council/oracle-spike-rooms.py` (main) and `.council/oracle-spike-mdirect.py` (follow-up). Results: `.council/oracle-spike-results.json`. Throwaway rooms are named `stoa-spike-*` for the owner to purge.

**Three answers, decided:**

**(a) `power_level_content_override` merge end-state — MATCHES the template with a minimal override.** Sending `{"invite": 0}` (nothing else) lands exactly the evidence table: `invite=0`, the private_chat preset's event keys survive (`m.poll.response:0`, `org.matrix.msc3381.poll.response:0`, `m.room.encryption/history_visibility/power_levels/server_acl/tombstone:100`), no call-member keys appear, creator `@stoa-spike` at 100, bot absent from `users`. Verified byte-for-byte against `.council/oracle-template-evidence.json` (room `stoa-spike-c-pl-minimal`).

**(b) `is_direct=true` does NOT mark the creator's `m.direct`.** The created room's creator member event carries `is_direct: true`, but the creator's `m.direct` account data stays `M_NOT_FOUND` after creation (checked before and after). → **The explicit `setAccountData` fallback is REQUIRED** (spec line 68 plan B): read-modify-write merge via `MatrixClient.getAccountData("m.direct")` / `setAccountData` after create.

**(c) History visibility lands `shared` with no override sent** — confirmed (`{"history_visibility":"shared"}`).

**Serialization fact that pins the frozen `STOA_POWER_LEVELS` shape.** Ruma's `RoomPowerLevelsEventContent` declares `#[serde(skip_serializing_if = "BTreeMap::is_empty")]` on BOTH `users` and `events`. The Rust SDK therefore *omits* empty maps when serializing; `PowerLevels(users = emptyMap(), events = emptyMap(), invite = 0)` goes over the wire as `{"invite": 0}`. Sending literal `"users": {}` (raw JSON, which the SDK never emits) drops the creator to power 0 and the server rejects the create with `M_FORBIDDEN: ... sender does not have enough power (Int(0)) for m.room.join_rules (50)` — this was an artifact of the spike's raw-JSON negative controls (`b_pl_full`, `d_sdkdefault`), not of the SDK. Frozen shape: `PowerLevels(invite = 0, users = emptyMap(), events = emptyMap(), everything else null)`.

**Implication for Phase 1 (deviation from spec line 66):** the spec's claim that the SDK's `users = {}` override "demonstrably merges" is only half right — it merges *because the SDK serializes the empty map away*, which preserves the preset's `users`/`events`. The override param must therefore carry a `PowerLevels` whose `users`/`events` are empty maps (not null), and the api-level type must express that faithfully. See Phase 1 for the api/impl type split.