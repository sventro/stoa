"""Stoa Phase 0 template spike: nail the three wire-shape unknowns before building.

Read-only against @sven — every room here is created under the throwaway test
account @stoa-spike and named `stoa-spike-*` so the owner can purge them. Nothing
touches @sven's account data or existing rooms.

Unknowns (spec §Phase 0):
  (a) power_level_content_override merge end-state — does invite=0 land, do the
      private_chat preset's event keys survive, do call-member keys stay absent?
  (b) does isDirect=true at creation mark the CREATOR's m.direct account data
      without any client action?  (decides the setAccountData fallback)
  (c) history visibility lands "shared" when no override is sent.

The registration token is read from the server config on disk (docker-compose.yml),
never from memory.
"""
import json
import pathlib
import time
import urllib.parse
import urllib.request

BASE = "http://127.0.0.1:8008"
COMPOSE = pathlib.Path("C:/Users/tyrell/AppData/Local/hermes/tuwunel/docker-compose.yml")
HERE = pathlib.Path(__file__).parent
TOKEN_CACHE = HERE / "stoa-spike-token.json"
RESULTS = HERE / "oracle-spike-results.json"

# The five topic rooms' power_levels end state, straight from the evidence file.
EVIDENCE_PL = {
    "ban": 50,
    "kick": 50,
    "redact": 50,
    "invite": 0,
    "events_default": 0,
    "state_default": 50,
    "users_default": 0,
    "notifications": {"room": 50},
    "events": {
        "m.poll.response": 0,
        "org.matrix.msc3381.poll.response": 0,
        "m.room.encryption": 100,
        "m.room.history_visibility": 100,
        "m.room.power_levels": 100,
        "m.room.server_acl": 100,
        "m.room.tombstone": 100,
    },
}
CALL_MEMBER_KEYS = ["m.call.member", "org.matrix.msc3401.call.member"]


def read_reg_token():
    for line in COMPOSE.read_text().splitlines():
        line = line.strip()
        if line.startswith("TUWUNEL_REGISTRATION_TOKEN:"):
            return line.split(":", 1)[1].strip().strip('"')
    raise RuntimeError("registration token not found in docker-compose.yml")


def call(method, path, token, data=None):
    url = BASE + path
    body = json.dumps(data).encode() if data is not None else None
    req = urllib.request.Request(url, data=body, method=method)
    req.add_header("Authorization", "Bearer " + token)
    if body is not None:
        req.add_header("Content-Type", "application/json")
    try:
        with urllib.request.urlopen(req, timeout=20) as r:
            payload = r.read().decode()
            return r.status, (json.loads(payload) if payload.strip() else {})
    except urllib.error.HTTPError as e:
        return e.code, json.loads(e.read().decode() or "{}")


def register_spike(reg_token):
    if TOKEN_CACHE.exists():
        cached = json.loads(TOKEN_CACHE.read_text())
        st, who = call("GET", "/_matrix/client/v3/account/whoami", cached["access_token"])
        if st == 200:
            return cached["access_token"]
    st, r = call("POST", "/_matrix/client/v3/register", None, data={
        "username": "stoa-spike",
        "password": "spike-pw-120424",
        "auth": {"type": "m.login.registration_token", "token": reg_token},
    })
    if st != 200:
        raise RuntimeError(f"register stoa-spike failed: {st} {r}")
    TOKEN_CACHE.write_text(json.dumps(r, indent=1))
    return r["access_token"]


def create_room(token, name, body):
    st, r = call("POST", "/_matrix/client/v3/createRoom", token, data=body)
    return st, r


def read_state(token, room_id):
    enc = urllib.parse.quote(room_id, safe="")
    state = {}
    for key in ["m.room.create", "m.room.join_rules", "m.room.history_visibility",
                "m.room.guest_access", "m.room.power_levels", "m.room.encryption",
                "m.room.name"]:
        st, body = call("GET", f"/_matrix/client/v3/rooms/{enc}/state/{key}", token)
        state[key] = {"status": st, "content": body}
    # member events
    st, members = call("GET", f"/_matrix/client/v3/rooms/{enc}/joined_members", token)
    state["joined_members"] = {"status": st, "joined": sorted(members.get("joined", {})) if st == 200 else str(members)[:80]}
    return state


def read_mdirect(token, user_id):
    enc = urllib.parse.quote(user_id, safe="")
    st, body = call("GET", f"/_matrix/client/v3/user/{enc}/account_data/m.direct", token)
    return {"status": st, "content": body}


def pl_verdict(label, pl):
    """Compare a created room's power_levels against the evidence template."""
    if pl.get("status") != 200:
        return f"{label}: PL read failed ({pl.get('status')})"
    c = pl["content"]
    diffs = []
    for k in ["ban", "kick", "redact", "invite", "events_default", "state_default", "users_default"]:
        if c.get(k) != EVIDENCE_PL[k]:
            diffs.append(f"{k}: got {c.get(k)!r} want {EVIDENCE_PL[k]!r}")
    if c.get("notifications") != EVIDENCE_PL["notifications"]:
        diffs.append(f"notifications: got {c.get('notifications')!r}")
    ev = c.get("events", {})
    missing = [k for k in EVIDENCE_PL["events"] if k not in ev]
    extra = [k for k in ev if k not in EVIDENCE_PL["events"]]
    callmember = [k for k in CALL_MEMBER_KEYS if k in ev]
    if missing:
        diffs.append(f"events missing preset keys: {missing}")
    if extra:
        diffs.append(f"events has extra keys: {extra}")
    if callmember:
        diffs.append(f"events has call-member keys (DIVERGENCE): {callmember}")
    # users: creator must be at 100, bot (if invited) should NOT be 100
    users = c.get("users", {})
    if users.get("@stoa-spike:home.arpa") != 100:
        diffs.append(f"users: creator not at 100 -> {users}")
    if not diffs:
        return f"{label}: MATCHES evidence template"
    return f"{label}: DIVERGES -> {'; '.join(diffs)}"


def main():
    reg_token = read_reg_token()
    token = register_spike(reg_token)
    st, who = call("GET", "/_matrix/client/v3/account/whoami", token)
    print("spike account:", who)

    rooms = {}

    # (c) + baseline: plain private_chat, invite bot, NO history override, NO PL override.
    st, r = create_room(token, "stoa-spike-a-plain", {
        "preset": "private_chat", "name": "stoa-spike-a-plain", "invite": ["@deckard:home.arpa"],
    })
    rooms["a_plain"] = {"create": {"status": st, "body": r}}

    # (a) full override: invite=0 + explicit empty users/events maps.
    st, r = create_room(token, "stoa-spike-b-pl-full", {
        "preset": "private_chat", "name": "stoa-spike-b-pl-full", "is_direct": True,
        "invite": ["@deckard:home.arpa"],
        "power_level_content_override": {"invite": 0, "users": {}, "events": {}},
    })
    rooms["b_pl_full"] = {"create": {"status": st, "body": r}}

    # (a) minimal override: invite=0 only, everything else omitted.
    st, r = create_room(token, "stoa-spike-c-pl-minimal", {
        "preset": "private_chat", "name": "stoa-spike-c-pl-minimal", "invite": ["@deckard:home.arpa"],
        "power_level_content_override": {"invite": 0},
    })
    rooms["c_pl_minimal"] = {"create": {"status": st, "body": r}}

    # Negative control: reproduce the SDK default override (invite=50 + call-member events).
    st, r = create_room(token, "stoa-spike-d-sdkdefault", {
        "preset": "private_chat", "name": "stoa-spike-d-sdkdefault", "invite": ["@deckard:home.arpa"],
        "power_level_content_override": {
            "invite": 50,
            "users": {},
            "events": {"m.call.member": 0, "org.matrix.msc3401.call.member": 0},
        },
    })
    rooms["d_sdkdefault"] = {"create": {"status": st, "body": r}}

    time.sleep(2)  # let creates settle

    for key in list(rooms):
        body = rooms[key]["create"]["body"]
        if rooms[key]["create"]["status"] != 200 or "room_id" not in body:
            rooms[key]["error"] = "create failed"
            continue
        room_id = body["room_id"]
        rooms[key]["room_id"] = room_id
        rooms[key]["state"] = read_state(token, room_id)
        rooms[key]["creator_m_direct"] = read_mdirect(token, "@stoa-spike:home.arpa")
        time.sleep(1)

    RESULTS.write_text(json.dumps(rooms, indent=1, sort_keys=True))

    # Verdicts
    print("\n=== SPIKE VERDICTS ===")
    for key in ["a_plain", "b_pl_full", "c_pl_minimal", "d_sdkdefault"]:
        room = rooms.get(key, {})
        if "state" not in room:
            print(f"{key}: NO STATE (create failed: {room.get('error', room.get('create'))})")
            continue
        pl = room["state"]["m.room.power_levels"]
        print(pl_verdict(key, pl))
        hv = room["state"]["m.room.history_visibility"]
        print(f"  history_visibility: status={hv['status']} content={json.dumps(hv['content'])}")
        create = room["state"]["m.room.create"]
        print(f"  create: {json.dumps(create['content'])}")
        print(f"  joined: {json.dumps(room['state']['joined_members'].get('joined'))}")

    # (b) is_direct answer: creator's m.direct after creating b_pl_full (is_direct=True).
    md = rooms.get("b_pl_full", {}).get("creator_m_direct", {})
    print("\n=== (b) m.direct-from-creation ===")
    print("creator m.direct after is_direct=True create:", json.dumps(md))
    if md.get("status") == 200 and md.get("content"):
        print("ANSWER: is_direct=True DID mark the creator's m.direct -> no fallback needed")
    else:
        print("ANSWER: is_direct=True did NOT mark the creator's m.direct -> explicit setAccountData fallback REQUIRED")

    print("\nWROTE", RESULTS)


if __name__ == "__main__":
    main()
