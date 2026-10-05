"""Oracle evidence probe v2: read live state of the owner's rooms on home.arpa.

Read-only. Uses the live @sven token (rebuilt-rooms.json). Dumps every
load-bearing state event for the owner's joined rooms plus server capabilities,
so the Stoa room template can be derived from evidence, not guesswork.
Output: oracle-template-evidence.json (next to this script).
"""
import json
import pathlib
import urllib.parse
import urllib.request

BASE = "http://127.0.0.1:8008"
SVEN = "J97VUVZMEWdObEtLcT2jca1RFzc8J8Mm"  # @sven (owner, room creator)

BRIEF_ROOMS = {
    "ToE": "!q71huEktkew7S1B864:home.arpa",
    "Sitrep": "!T1qOGYtqGCfe5NWIWq:home.arpa",
    "Calliope Management": "!vAMU09HEihAGhATN8W:home.arpa",
}

STATE_KEYS = [
    "m.room.create", "m.room.name", "m.room.topic", "m.room.avatar",
    "m.room.join_rules", "m.room.history_visibility", "m.room.guest_access",
    "m.room.power_levels", "m.room.encryption", "m.room.canonical_alias",
]


def call(method, path, token=SVEN, data=None):
    url = BASE + path
    body = json.dumps(data).encode() if data is not None else None
    req = urllib.request.Request(url, data=body, method=method)
    req.add_header("Authorization", "Bearer " + token)
    if body is not None:
        req.add_header("Content-Type", "application/json")
    try:
        with urllib.request.urlopen(req, timeout=15) as r:
            payload = r.read().decode()
            return r.status, (json.loads(payload) if payload.strip() else {})
    except urllib.error.HTTPError as e:
        return e.code, json.loads(e.read().decode() or "{}")


out = {"server": {}, "rooms": {}, "full_state_counts": {}}

# Server capabilities: default/supported room versions
st, caps = call("GET", "/_matrix/client/v3/capabilities")
out["server"]["capabilities"] = {"status": st, "body": caps}
# Media upload config — informs the avatar picker scope
st, media_cfg = call("GET", "/_matrix/media/v3/config")
out["server"]["media_config"] = {"status": st, "body": media_cfg}
st, who = call("GET", "/_matrix/client/v3/account/whoami")
out["server"]["whoami_sven"] = {"status": st, "user": who}

# Resolve the owner's actual joined rooms
st, joined = call("GET", "/_matrix/client/v3/joined_rooms")
joined_ids = sorted(joined.get("joined_rooms", [])) if st == 200 else []
out["server"]["joined_rooms_sven"] = joined_ids
print("joined_rooms:", json.dumps(joined_ids))

# Probe every joined room (usually ~7), labelling the three from the brief
id_to_label = {v: k for k, v in BRIEF_ROOMS.items()}
targets = {}
for rid in joined_ids:
    label = id_to_label.get(rid, rid.split(":")[0].lstrip("!")[:12])
    targets[label] = rid
# Make sure the brief's three are present even if not in joined_rooms
for label, rid in BRIEF_ROOMS.items():
    if rid not in joined_ids:
        targets[label + " (not in joined_rooms)"] = rid

for label, room_id in targets.items():
    enc = urllib.parse.quote(room_id, safe="")
    room = {"room_id": room_id, "state": {}}
    for key in STATE_KEYS:
        st, body = call("GET", f"/_matrix/client/v3/rooms/{enc}/state/{key}")
        room["state"][key] = {"status": st, "content": body}
    st, full = call("GET", f"/_matrix/client/v3/rooms/{enc}/state")
    if st == 200:
        types = {}
        for ev in full:
            types[ev["type"]] = types.get(ev["type"], 0) + 1
        out["full_state_counts"][label] = types
    st, members = call("GET", f"/_matrix/client/v3/rooms/{enc}/joined_members")
    room["joined_members"] = {
        "status": st,
        "total": members.get("total", "?") if st == 200 else "?",
        "joined": sorted(members.get("joined", {}).keys()) if st == 200 else str(members)[:80],
    }
    out["rooms"][label] = room

dest = pathlib.Path(__file__).with_name("oracle-template-evidence.json")
dest.write_text(json.dumps(out, indent=1, sort_keys=True))
print("WROTE", dest)
print("\ncapabilities.m.room_versions:", json.dumps(
    out["server"]["capabilities"]["body"].get("capabilities", {}).get("m.room_versions", {}), indent=1)[:600])
print("media_config:", json.dumps(out["server"]["media_config"])[:300])
for label, room in out["rooms"].items():
    s = room["state"]
    print(f"\n== {label} ({room['room_id']}) members={room['joined_members']['total']}")
    print("  create:", json.dumps(s["m.room.create"]["content"]))
    print("  join_rules:", json.dumps(s["m.room.join_rules"]["content"]))
    print("  history_visibility:", json.dumps(s["m.room.history_visibility"]["content"]))
    print("  guest_access:", s["m.room.guest_access"]["status"], json.dumps(s["m.room.guest_access"]["content"]))
    print("  encryption:", s["m.room.encryption"]["status"], json.dumps(s["m.room.encryption"]["content"])[:80])
    print("  power_levels:", json.dumps(s["m.room.power_levels"]["content"])[:400])
    print("  avatar:", json.dumps(s["m.room.avatar"]["content"]))
    print("  name:", json.dumps(s["m.room.name"]["content"]))
    print("  full_state:", json.dumps(out["full_state_counts"].get(label, {})))