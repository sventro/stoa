"""Who wrote m.direct, and what do the member events look like in a topic room?

The topic rooms were created with plain private_chat + invite:[@deckard] (no is_direct),
yet they appear in m.direct under @deckard. Possible writers: the homeserver itself on
invite (Conduit/Tuwunel marks invited DMs), or the bot (Matrix SDK auto-marks DMs on
invite). Determine which by checking the member events' content in a topic room."""
import json
import pathlib
import urllib.parse
import urllib.request

BASE = "http://127.0.0.1:8008"
SVEN = "J97VUVZMEWdObEtLcT2jca1RFzc8J8Mm"
HERMES = "WqOu94xSi5y2tpOC5XppFQm3PPUi8YUn"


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

# 1. Member events in ToE — is_direct flag on the invite?
enc = urllib.parse.quote("!q71huEktkew7S1B864:home.arpa", safe="")
st, members = call("GET", f"/_matrix/client/v3/rooms/{enc}/state/m.room.member/%40deckard%3Ahome.arpa")
out["toe_deckard_member"] = {"status": st, "content": members}
st, members_sven = call("GET", f"/_matrix/client/v3/rooms/{enc}/state/m.room.member/%40sven%3Ahome.arpa")
out["toe_sven_member"] = {"status": st, "content": members_sven}

# 2. Does @hermes (the old bot) have m.direct too? (as the bot sees it)
st, h_mdirect = call("GET", "/_matrix/client/v3/user/%40hermes%3Ahome.arpa/account_data/m.direct", token=HERMES)
out["hermes_m_direct"] = {"status": st, "content": h_mdirect}

# 3. m.direct set-mark API check: is there a "mark as direct" endpoint the client could use?
#    (m.direct is global account data — PUT by the client normally)
st, who = call("GET", "/_matrix/client/v3/account/whoami", token=HERMES)
out["hermes_whoami"] = who

dest = pathlib.Path(__file__).with_name("oracle-mdirect-evidence.json")
prev = json.loads(dest.read_text()) if dest.exists() else {}
prev.update(out)
dest.write_text(json.dumps(prev, indent=1, sort_keys=True))
print("WROTE", dest)
print("ToE @deckard member event:", json.dumps(out["toe_deckard_member"], indent=1))
print("ToE @sven member event:", json.dumps(out["toe_sven_member"], indent=1))
print("hermes m.direct:", json.dumps(out["hermes_m_direct"], indent=1)[:600])