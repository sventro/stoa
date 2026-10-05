"""Check @deckard's m.direct and whether the server auto-marks DMs.

Evidence so far: @sven's m.direct lists all 6 rooms under @deckard; @hermes has none.
If the server auto-marks invited rooms, @deckard should ALSO have m.direct listing
all rooms under @sven. If only @sven has it, the writer was @sven's own client
(the python probe scripts or the gateway), and the Stoa client must do the marking
itself for the rail cluster predicate (isDm) to match."""
import json
import urllib.request

BASE = "http://127.0.0.1:8008"
TOKENS = {
    "sven": "J97VUVZMEWdObEtLcT2jca1RFzc8J8Mm",
    "hermes": "WqOu94xSi5y2tpOC5XppFQm3PPUi8YUn",
}


def call(method, path, token):
    req = urllib.request.Request(BASE + path)
    req.add_header("Authorization", "Bearer " + token)
    try:
        with urllib.request.urlopen(req, timeout=10) as r:
            return r.status, json.loads(r.read().decode() or "{}")
    except urllib.error.HTTPError as e:
        return e.code, json.loads(e.read().decode() or "{}")


# whoami for hermes token (is it @hermes or @deckard?)
st, who = call("GET", "/_matrix/client/v3/account/whoami", TOKENS["hermes"])
print("hermes-token user:", who)

for user in ["sven", "hermes", "deckard", "bea"]:
    st, md = call("GET", f"/_matrix/client/v3/user/%40{user}%3Ahome.arpa/account_data/m.direct", TOKENS["sven"])
    print(f"@{user} m.direct ->", st, json.dumps(md)[:400])