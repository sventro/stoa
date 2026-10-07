# Stoa Backlog — Open Issues

Live issues for the Stoa fork, ordered by discovery. Anything fixed gets struck through with its commit.

## 1. Rooms created solo then filled by a post-creation invite never join a cluster
- **Discovered:** 2026-10-08, by the owner (the "Octopus" test room)
- **Mechanism:** the m.direct cluster merge runs at ROOM CREATION time (in the create flow's people step). A room created with only the creator, then given a member via a post-creation invite, misses that merge — the room stays a standalone home row and never appears in the counterpart's cluster sidebar, even after the invited member joins.
- **Expected (per the 2026-10-08 owner ruling that created rooms should join the counterpart's cluster regardless of path):** once a post-creation invite is accepted and the room becomes a 2-member DM, it should merge m.direct under the counterpart and cluster like any other.
- **Repro:** create a room from home (or rail) with NO other members -> after creation, invite the agent -> room remains standalone on the home page.
- **The fix seam (from Architekton's 2026-10-08 diagnosis):** the merge/refresh logic — either the invite-accepted path triggers the same m.direct read-modify-write the create flow runs, or AgentClusterIndex's refresh catches it (Skeptikos F-2 territory: maybeRefresh on the newly-2-member room). Write the failing test first. NOTE her warning from the closed round: do NOT gate the merge on "2 joined members at creation time" — invites don't force joins; that variant was proven a regression.
- **Status:** open. Not dispatched — discovered, recorded, parked by the owner's word.

## 2. Message-content search
- **Discovered:** 2026-10-07, owner: "One thing thats missing I hadn't considered cause it's so standard for chat apps these days is a search button."
- **Clarified:** MESSAGE-CONTENT search (find which room/message a phrase lives in), not room-list filtering (which upstream already has). Upstream Element X has been building message search behind feature flags — the first move when this is picked up is an investigation round into what exists in our fork's base (possibly dark machinery, like the command palette was).
- **Status:** open, deliberately parked by the owner.

## 3. Rewriter command tranche (second palette tranche)
- **Discovered:** 2026-10-06 ruling (the palette seed list): `/plan`, `/learn`, `/review`, `/refine`, `/loop`, `/subgoal` held for v2.
- **Status:** open, deferred by ruling.

## 4. Animated room icons
- **Discovered:** 2026-10-06: no open-licensed animated Noto bundle exists; v1 ships flat + 3D stills.
- **Status:** open, deferred; zero architecture change needed later (same raw-bytes upload path).

## 5. Cluster "mark all read" on the group entry
- **Discovered:** 2026-10-06 owner ruling: "mark all read would be handy but not urgent" (the summed unread badge was the priority and shipped).
- **Status:** open, v1 nice-to-have.

---
*Fixed/closed items get recorded in git history with their commits; this file carries the live ones.*