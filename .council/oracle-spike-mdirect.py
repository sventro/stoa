"""Focused m.direct probe: does isDirect=true creation mark the CREATOR's m.direct?

The first spike's only is_direct=True room failed (raw-JSON `users:{}` dropped the
creator to power 0 — an artifact the Rust SDK never emits, since ruma skips empty
users/events maps). Re-run with a successful is_direct=True create, then read the
creator's m.direct. Also answers: does the SDK-default override (invite=50 + call-member
events) actually diverge, as the spec's line 66 claims.
"""
import json
import pathlib
import time
import urllib.parse
import urllib.request

BASE = "http://127.0.0.1:8008"
HERE = pathlib.Path(__file__).parent
TOKEN_CACHE = HERE / "stoa-spike-token.json"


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


token = json.loads(TOKEN_CACHE.read_text())["access_token"]

# m.direct BEFORE
st, before = call("GET", "/_matrix/client/v3/user/%40stoa-spike%3Ahome.arpa/account_data/m.direct", token)
print("m.direct BEFORE:", st, json.dumps(before))

# is_direct=True, minimal override (matches template; creator stays at 100)
st, r = call("POST", "/_matrix/client/v3/createRoom", token, data={
    "preset": "private_chat", "name": "stoa-spike-e-isdirect", "is_direct": True,
    "invite": ["@deckard:home.arpa"],
    "power_level_content_override": {"invite": 0},
})
print("create is_direct=True:", st, json.dumps(r)[:200])
room_id = r.get("room_id")
time.sleep(1)

# m.direct AFTER
st, after = call("GET", "/_matrix/client/v3/user/%40stoa-spike%3Ahome.arpa/account_data/m.direct", token)
print("m.direct AFTER :", st, json.dumps(after))

if room_id:
    enc = urllib.parse.quote(room_id, safe="")
    st, member = call("GET", f"/_matrix/client/v3/rooms/{enc}/state/m.room.member/%40stoa-spike%3Ahome.arpa", token)
    print("creator member event (is_direct flag?):", st, json.dumps(member))
    st, pl = call("GET", f"/_matrix/client/v3/rooms/{enc}/state/m.room.power_levels", token)
    print("PL invite:", pl.get("invite"), "call-member keys:", [k for k in pl.get("events", {}) if "call.member" in k])

if room_id and (not after or after.get("content") is None or room_id not in str(after.get("content"))):
    print("\nANSWER: is_direct=True did NOT mark creator m.direct -> explicit setAccountData fallback REQUIRED")
elif room_id:
    print("\nANSWER: is_direct=True DID mark creator m.direct -> no fallback needed")
