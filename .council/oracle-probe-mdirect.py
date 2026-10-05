"""Probe m.direct account data + create-event full content — how do the owner's
non-DM-created topic rooms become DMs (the rail clusters on isDm && 2 members)?"""
import json
import pathlib
import urllib.parse
import urllib.request

BASE = "http://127.0.0.1:8008"
SVEN = "J97VUVZMEWdObEtLcT2jca1RFzc8J8Mm"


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


out = {}

# m.direct account data for @sven
st, mdirect = call("GET", "/_matrix/client/v3/user/%40sven%3Ahome.arpa/account_data/m.direct")
out["sven_m_direct"] = {"status": st, "content": mdirect}

# Full m.room.create content of one topic room (is_direct flag? m.federate?)
for label, rid in [("ToE", "!q71huEktkew7S1B864:home.arpa"), ("DeckardDM", "!6UdZ0eFyDWh8OE1hIN:home.arpa")]:
    enc = urllib.parse.quote(rid, safe="")
    st, create = call("GET", f"/_matrix/client/v3/rooms/{enc}/state/m.room.create")
    out[f"create_{label}"] = {"status": st, "content": create}
    # also room account data? (per-room m.direct is global; check m.federate/is_direct)
    st, pl = call("GET", f"/_matrix/client/v3/rooms/{enc}/state/m.room.member/%40sven%3Ahome.arpa")
    out[f"sven_member_{label}"] = {"status": st, "content": pl}

dest = pathlib.Path(__file__).with_name("oracle-mdirect-evidence.json")
dest.write_text(json.dumps(out, indent=1, sort_keys=True))
print("WROTE", dest)
print("m.direct:", json.dumps(out["sven_m_direct"], indent=1)[:1500])
print("create ToE:", json.dumps(out["create_ToE"]))
print("create DeckardDM:", json.dumps(out["create_DeckardDM"]))