# Stoa server setup — homeserver, push and client for a household

A complete recipe for standing up the Matrix/Stoa stack for one household: Tuwunel (homeserver),
ntfy (native Matrix push gateway) behind `tailscale serve`, the Hermes gateway, and the Stoa client.
Verified end to end on a Windows host. Replace every `<...>` placeholder with your own value.

## What you are building

One Windows host runs two Docker containers and one Tailscale client:

1. **Tuwunel** (Matrix homeserver, non-federated) on `127.0.0.1:8008` — loopback only, never on the LAN.
2. **ntfy** (native Matrix push gateway) on host port 8448 → container 80.
3. **Tailscale on the same Windows host**, in the household's own tailnet, with two `tailscale serve`
   mappings — these terminate TLS with real Let's Encrypt certificates for `https://<host>.<tailnet>.ts.net`:
   - `:8443` → `http://127.0.0.1:8008`  (the homeserver; the phone's login URL)
   - `:8446` → `http://127.0.0.1:8448`  (the ntfy push gateway; the phone's ntfy app URL)

Plus, on the same host, the **Hermes gateway** talking to the homeserver over `http://127.0.0.1:8008`.

There is **no nginx, no mkcert, no user CA install on the phone, no inbound firewall rules, no port
forwarding, nothing public**. `tailscale serve` is tailnet-only (not Funnel); federation is off; E2EE is off.

## 0. Values you choose once

| What | Placeholder | Notes |
|---|---|---|
| Matrix server name | `<server-name>` | a domain you own; **permanent** once the database exists; never needs to resolve |
| Tailnet | `https://<host>.<tailnet>.ts.net` | your own tailnet; do not share a tailnet between households |
| Client login URL | `https://<host>.<tailnet>.ts.net:8443` | the Stoa login URL |
| Push URL (ntfy `--base-url`) | `https://<host>.<tailnet>.ts.net:8446` | the phone's ntfy default server |
| Owner / bot accounts | `@<owner>:<server-name>`, `@<bot>:<server-name>` | first registered is server admin |

The server name is a Matrix identifier only — it never needs to resolve, and the client URL's host is
different from it by design. Decide it before the first container starts: it cannot be changed later
without a new database and new accounts.

If you run several households, each needs its own tailnet, its own domain / server name, its own
Tuwunel instance and its own registration token — never share them.

## 1. Tailscale on the Windows host — first, because it owns the certificates

1. Install Tailscale on the Windows host and sign in to the household's tailnet.
2. In the Tailscale admin console: enable **MagicDNS** and **HTTPS certificates**. (No HTTPS toggle → no
   certificate to fetch, and the failure reads like a network fault.)
3. **Disable key expiry** on the host node.
4. Check what is already served, then publish both services:

```bash
tailscale serve status                     # confirm 8443 and 8446 are free
tailscale serve --bg --https=8443 http://127.0.0.1:8008
tailscale serve --bg --https=8446 http://127.0.0.1:8448
tailscale serve status
```

Expected:

```
https://<host>.<tailnet>.ts.net:8443 (tailnet only)
|-- / proxy http://127.0.0.1:8008
https://<host>.<tailnet>.ts.net:8446 (tailnet only)
|-- / proxy http://127.0.0.1:8448
```

Do **not** map anything onto bare `:443` — it takes over the node's identity (`serve` hijacks the node
name) and can leave a phantom cached service on a phone.

Verify the certificate is real and trusted:

```bash
curl -s -o /dev/null -w '%{http_code}\n' https://<host>.<tailnet>.ts.net:8443/_matrix/client/versions   # expect 200
echo | openssl s_client -connect <host>.<tailnet>.ts.net:8443 2>/dev/null | openssl x509 -noout -issuer -dates
# expect issuer = Let's Encrypt, dates covering today
```

## 2. Tuwunel container

`docker-compose.yml` (tuwunel service — image pinned by digest; read the digest off the image with
`docker image inspect <ref> --format '{{json .RepoDigests}}'`, not off the container):

```yaml
services:
  tuwunel:
    image: ghcr.io/matrix-construct/tuwunel@sha256:0e86c6164d6c9f5b60291938eb61ad8395021c37fe58d47a963ea7edddbedaec
    container_name: tuwunel
    restart: unless-stopped
    ports:
      - "127.0.0.1:8008:8008"        # loopback only — must not answer on the LAN
    volumes:
      - tuwunel-data:/data
      - ./tuwunel.toml:/data/tuwunel.toml:ro
    environment:
      TUWUNEL_CONFIG: "/data/tuwunel.toml"
      TUWUNEL_SERVER_NAME: "<server-name>"
      TUWUNEL_DATABASE_PATH: "/data/conduwuit.db"
      TUWUNEL_PORT: 8008
      TUWUNEL_ADDRESS: "0.0.0.0"
      TUWUNEL_ALLOW_REGISTRATION: "true"
      TUWUNEL_REGISTRATION_TOKEN: "<openssl rand -hex 24>"
      TUWUNEL_MAX_REQUEST_SIZE: "20000000"
      TUWUNEL_NEW_USER_DISPLAYNAME_SUFFIX: ""
      TUWUNEL_ALLOW_FEDERATION: "false"
    logging:
      driver: json-file
      options: { max-size: "10m", max-file: "3" }
```

`tuwunel.toml` — copy this whole file (the denylist carve-outs are load-bearing; do not regenerate it
from the upstream example):

```toml
# Room version 11 pinned: v12 rooms wedge with "no forward extremities" on 1.9.x.
# compose env coercion turns "11" into an integer, which the server rejects — the
# TOML file keeps it a string.
default_room_version = "11"

# Outbound CIDR denylist. Tuwunel's upstream default includes all private ranges
# and refuses to register a pusher whose URL resolves into one ("forbidden remote
# address"). The pusher URL here is the tailnet MagicDNS name, which resolves into
# 100.64.0.0/10, so that range AND 192.168.0.0/16 are carved out. Acceptable only
# on a single-household, non-federated, tailnet-only server — revisit before ever
# adding federation or a public endpoint.
ip_range_denylist = [
  "127.0.0.0/8", "0.0.0.0/8", "10.0.0.0/8", "172.16.0.0/12",
  "192.0.0.0/24", "169.254.0.0/16",
  "192.88.99.0/24", "198.18.0.0/15", "192.0.2.0/24", "198.51.100.0/24",
  "203.0.113.0/24", "224.0.0.0/4", "::1/128", "::/128", "fe80::/10",
  "fc00::/7", "2001:db8::/32", "ff00::/8", "fec0::/10",
]
```

## 3. ntfy container (the push gateway)

```yaml
  ntfy:
    # 2.36.0, pinned by digest. The tag `2.36.0` does not exist upstream (their tags carry
    # a v prefix) — `up` silently failed to recreate the container when it was used.
    image: binwiederhier/ntfy@sha256:fb48c413eb11d50339962b5d62cddce0f800e7f77c626d638a7c20cb7e9c4465
    container_name: ntfy
    restart: unless-stopped
    command: serve --cache-file /var/cache/ntfy/cache.db --attachment-cache-dir /var/cache/ntfy/attachments --base-url "https://<host>.<tailnet>.ts.net:8446"
    ports:
      - "8448:80"
    volumes:
      - ntfy-cache:/var/cache/ntfy
    logging:
      driver: json-file
      options: { max-size: "10m", max-file: "3" }

volumes:
  tuwunel-data:
  ntfy-cache:
```

**`--base-url` must be exactly the URL the phone will use, scheme and port included.**
The phone's ntfy app default server must equal it; the pushkey is minted at distributor-selection time
and changing the default later does not move an existing registration. A mismatch produces silent
rejections while every server-side health check stays green.

Prove the gateway before touching the phone:

```bash
B=https://<host>.<tailnet>.ts.net:8446
curl -s $B/v1/health                      # -> {"healthy":true,"role":"active"}
curl -s $B/_matrix/push/v1/notify        # -> {"unifiedpush":{"gateway":"matrix"}}
# Matrix notify payload probe -> {"rejected":[...]} with HTTP 200 is the HEALTHY parse result.
curl -s -X POST -H 'Content-Type: application/json' \
  -d '{"notification":{"event_id":"$test","room_id":"!test:example","counts":{"unread":1},"devices":[{"app_id":"app.stoa.android","pushkey":"https://ntfy.example.invalid/topic","pushkey_ts":1700000000,"data":{}}]}}' \
  $B/_matrix/push/v1/notify
```

Also verify the path Tuwunel itself uses — the container must reach the `ts.net` name (this is the one
leg that has no phone involved):

```bash
docker run --rm --network <project>_default alpine sh -c 'wget -qO- https://<host>.<tailnet>.ts.net:8446/v1/health'
```

## 4. Bring up, register, wire the gateway

```bash
docker compose up -d --wait
curl -s -o /dev/null -w 'loopback %{http_code}\n' http://127.0.0.1:8008/_matrix/client/versions  # 200
curl -s -o /dev/null -w 'LAN      %{http_code}\n' http://<lan-ip>:8008/_matrix/client/versions    # 000
docker logs tuwunel 2>&1 | grep -o 'server_name=[a-z.]*'
```

**Registration order matters:** the **first** account registered becomes the server admin —
register `<owner>` first, then the bot (`<bot>`). Registration uses the token from the compose env
(`m.login.registration_token`). Set display names with
`PUT /_matrix/client/v3/profile/<userId>/displayname` (PUT, not POST — POST returns 405).

Hermes gateway `.env` (the gateway on the same host talks to loopback, never through 8443):

```
MATRIX_HOMESERVER=http://127.0.0.1:8008
MATRIX_USER_ID=@<bot>:<server-name>
MATRIX_ACCESS_TOKEN=<token from login>
MATRIX_ALLOWED_USERS=@<owner>:<server-name>
MATRIX_E2EE_MODE=off
MATRIX_HOME_ROOM=!<first room id>:<server-name>      # after the first room exists
```

The gateway restart is the owner's act. Rooms: the owner creates them from Stoa (the client invites the
bot automatically via the fixed room template); the bot accepts the invite. A room with ≤2 members is
auto-classified as a DM by the adapter — a room the bot should answer in without an @mention needs
`m.direct` set for both accounts (`PUT /_matrix/client/v3/user/<mxid>/account_data/m.direct`).

## 5. Phone — order matters

1. **Tailscale** app → sign in to the same tailnet. Allow it to run in the background (Android battery
   optimisation off for Tailscale). In its split-tunnel settings include **both Stoa and the ntfy app**
   — the ntfy app is the UnifiedPush distributor and its delivery runs on its own connection;
   tunnelling only Stoa gives a working app and silently dead notifications off-LAN.
2. **ntfy** app → default server = `https://<host>.<tailnet>.ts.net:8446` (exactly `--base-url`).
3. **Stoa APK** — a release APK signed with the Stoa release key (every future update must be signed
   with the same key or Android refuses the upgrade). No cert install needed.
4. **Stoa** → log in with homeserver URL `https://<host>.<tailnet>.ts.net:8443`, account `<owner>`.
5. **Stoa → Settings → Notifications → ntfy** as the UnifiedPush distributor (only after step 2).

## 6. Verify — never trust one notification

- Off-LAN (phone on mobile data, Tailscale on): Stoa syncs and a message from the bot produces a
  notification with the app closed. A phone **on the home LAN does not use the tailnet subnet route** —
  it reaches services directly, which is why testing from off-LAN is the real test.
- Server side: `GET /_matrix/client/v3/pushers` (owner token) → `data.url` must equal
  `<push-url>/<topic>` — NOT `matrix.gateway.unifiedpush.org` (the public relay a failed probe falls
  back to, sticky until the distributor is re-selected).
- Delivery proof: poll the topic, don't watch counters —
  `curl -s "$B/<topic>/json?poll=1&since=$SINCE"` returns the Matrix notify payload.

## 7. The silent-failure list (each one cost time)

- **Tailscale on the router alone is not enough.** `tailscale serve` only exists on the node that owns
  the `.ts.net` name — the Windows host. A router subnet route reaches LAN IPs, which puts you back on
  mkcert + nginx. Put Tailscale on the host first.
- **The denylist carve-outs** (`100.64.0.0/10` and `192.168.0.0/16`) — without them pusher registration
  is refused with `M_INVALID_PARAM "HTTP pusher URL is a forbidden remote address"`.
- **`--base-url` must equal the phone's ntfy server exactly** (scheme, host, port).
- **Room version 11 pinned** — v12 wedges ("no forward extremities").
- **The probe fallback is sticky**: one failed distributor probe stores the public relay; fixing the
  network is not enough, re-select the distributor afterwards.
- **A rejected pushkey is deleted, not repaired**: silence in the push log means "no pusher", not "ok".
- **Docker Desktop's port rule is Public-profile only** — if you ever add an inbound port rule, it needs
  to be added per adapter. (With both services behind `tailscale serve`, no inbound port rules are needed.)
- **A container started before an edit keeps the old command/config** — `docker compose up -d` compares
  service definitions, not bind-mounted file contents; use `--force-recreate` after a toml edit.

## 8. Optional: the router as a subnet router

GL.iNet Flint 2 (GL-MT6000) has built-in Tailscale (firmware ≥ v4.2, beta) under
**APPLICATIONS → Tailscale**. Join it to the same tailnet, enable **Advertise LAN Subnets**
(older firmware: "Allow Remote Access LAN"), and approve the route in the admin console
(Machines → router → Edit route settings). That gives access to the rest of the LAN (NAS, router UI)
when away — it is **not** what serves the homeserver or ntfy; the Windows host's `tailscale serve` is.
Caveats: the router's Tailscale conflicts with WireGuard/OpenVPN client, ZeroTier and GoodCloud
site-to-site if enabled; disable key expiry on the router node too.

## 9. Deliberately excluded

- Federation (private network only; the server name never needs to resolve).
- E2EE (comes with federation; unnecessary on a private household stack). Messages are plaintext on
  the server — the server is the household's own Windows machine.
- Any public internet exposure — everything is tailnet-only.

## 10. Close out (do these once everyone is enrolled)

- Turn registration off and move the registration token out of the tracked compose file.
- Cold-back-up the Tuwunel volume (stop the container first — RocksDB is not safe to copy live).
- Keep the tailnet separate from any other household's: no device sharing.
