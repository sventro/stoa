# Push notifications runbook — Stoa/Element X + self-hosted ntfy + Tuwunel

Complete setup guide for Matrix push notifications that never leave a private network.
Written to be executable by another agent with no prior context. Verified live on a Windows
host running Tailscale + Docker (Tuwunel + ntfy), Android client Stoa.

The **current** architecture serves ntfy behind `tailscale serve` (real Let's Encrypt TLS, tailnet-only).
An earlier LAN-HTTP variant is documented as "Option A" below because the client still carries a
cleartext exemption for it; new deployments should use the tailnet-HTTPS shape.

## Architecture (working)

```
Message event → Tuwunel (Matrix homeserver, loopback :8008)
  → pushes to https://<host>.<tailnet>.ts.net:8446/_matrix/push/v1/notify
    (ntfy's native Matrix push gateway, fronted by `tailscale serve`
     :8446 → 127.0.0.1:8448 — NOT the public matrix.gateway.unifiedpush.org relay)
  → ntfy container publishes to the device's topic
  → ntfy Android app (UnifiedPush distributor, subscribed to that topic)
  → Stoa / Element X displays the notification
```

The homeserver itself is fronted by `tailscale serve` on `:8443` → `127.0.0.1:8008`. No public
services anywhere in the chain. No ntfy.sh. No rate limits. No inbound firewall rules (both services
are reached on the tailnet interface, which `serve` owns).

## The three walls (read this before anything else)

Three independent mechanisms each silently break this architecture, and each failure mode looks like
a different problem.

**Wall 1 — Client cleartext block (Option A, LAN HTTP only).** Element X / Stoa's
`app/src/main/res/xml/network_security_config.xml` (and `network_security_config_element.xml`) sets
`cleartextTrafficPermitted="false"` with an allowlist. The pusher-registration flow PROBES the
distributor endpoint's server first — `GET <base>/_matrix/push/v1/notify`, expecting
`{"unifiedpush":{"gateway":"matrix"}}`. A cleartext `http://` probe to a bare LAN IP is blocked by
Android unless the IP is in the allowlist (IP literals work in `<domain>` entries — upstream ships
127.0.0.1 and 10.0.2.2). On probe failure the client falls back to the public relay
`https://matrix.gateway.unifiedpush.org`, which can NEVER deliver to a private address: it rejects the
pushkey, the homeserver removes the pusher, and the troubleshooter shows "pusher has rejected request".

With the tailnet-HTTPS shape this wall does not exist: the ntfy URL is `https://…ts.net:8446` with a
real Let's Encrypt certificate, so the probe needs no exemption and one APK works for any household.
(The fork's allowlist still carries a LAN address for the legacy Option A path — harmless for HTTPS.)

**Wall 2 — Homeserver SSRF denylist.** Tuwunel refuses to register or push to "forbidden remote
addresses": the config option `ip_range_denylist` defaults to all RFC1918 ranges AND CGNAT
(`100.64.0.0/10`). Symptom at registration: `M_INVALID_PARAM: HTTP pusher URL is a forbidden remote
address`. Symptom at delivery: push transactions fail silently or with warnings, and Tuwunel
eventually logs `Push gateway rejected the pushkey; removing the pusher`.

**Fix:** in `tuwunel.toml`, override the denylist with the complete upstream default MINUS your
network's range(s). For the tailnet-HTTPS shape that means carving out **both** `100.64.0.0/10`
(the tailnet MagicDNS name resolves into it) and `192.168.0.0/16` (the LAN). Keep loopback, RFC1918
except LAN, link-local, multicast and test-net protections. For a single-household, non-federated,
tailnet-only homeserver this is proportionate; revisit if federation or a public endpoint is added:

```toml
ip_range_denylist = [
  "127.0.0.0/8", "0.0.0.0/8", "10.0.0.0/8", "172.16.0.0/12",
  "192.0.0.0/24", "169.254.0.0/16",
  "192.88.99.0/24", "198.18.0.0/15", "192.0.2.0/24", "198.51.100.0/24",
  "203.0.113.0/24", "224.0.0.0/4", "::1/128", "::/128", "fe80::/10",
  "fc00::/7", "2001:db8::/32", "ff00::/8", "fec0::/10",
]
```

Restart the homeserver (note: `docker compose up -d` does not re-read a bind-mounted toml — use
`docker compose up -d --force-recreate tuwunel`).

**Wall 3 — The pushkey scheme rule.** ntfy's Matrix gateway rejects any pushkey that does not
prefix-match `--base-url` INCLUDING THE SCHEME. With `tailscale serve` the server speaks HTTPS, so
base-url and pushkey are both `https://…:8446`; on the legacy LAN path they are both `http://<LAN-IP>:8448`.
Symptom: every pushkey rejected, no useful server log. The ntfy app's default server field must be
exactly `--base-url` — no trailing slash, no path, and the colon before the port (a slash instead of
a colon silently mints pushkeys pointing at port 80).

## Fresh setup, in order

### 0. Tailscale on the host

Admin console: enable MagicDNS and HTTPS certificates, disable key expiry on the host node. Then:

```bash
tailscale serve --bg --https=8443 http://127.0.0.1:8008
tailscale serve --bg --https=8446 http://127.0.0.1:8448
tailscale serve status
```

Do not map anything onto bare `:443` — it hijacks the node's identity and can leave a cached service
on a phone.

### 1. ntfy server (Docker)

```yaml
# docker-compose.yml (alongside the homeserver)
  ntfy:
    # 2.36.0 pinned by digest — the tag `2.36.0` does not exist upstream (tags carry a v prefix)
    image: binwiederhier/ntfy@sha256:fb48c413eb11d50339962b5d62cddce0f800e7f77c626d638a7c20cb7e9c4465
    container_name: ntfy
    restart: unless-stopped
    command: serve --cache-file /var/cache/ntfy/cache.db --attachment-cache-dir /var/cache/ntfy/attachments --base-url "https://<host>.<tailnet>.ts.net:8446"
    ports:
      - "8448:80"
    volumes:
      - ntfy-cache:/var/cache/ntfy
volumes:
  ntfy-cache:
```

- `--base-url` must match the phone-visible address exactly, including scheme and port.
- Verify the effective value from the running container, not the file:
  `docker inspect ntfy --format '{{json .Config.Cmd}}'` (`/v1/config` reports the config-file value
  only and shows `base_url: ""` on a flag-configured server).
- No inbound firewall rule is needed on the tailnet-HTTPS path. (Legacy Option A — `http://<LAN-IP>:8448`
  — needed explicit rules for port 8448 on every adapter the packets can arrive on: Tailscale, LAN,
  and `vEthernet (WSL (Hyper-V firewall))`, because Docker's automatic rules are Public-profile only
  while the LAN is usually Private-profile.)

### 2. Verify the gateway before touching any phone

```sh
B=https://<host>.<tailnet>.ts.net:8446

# 1. health
curl -s $B/v1/health                     # -> {"healthy":true,"role":"active"}

# 2. Discovery probe — the probe the phone runs when selecting the distributor —
#    must return {"unifiedpush":{"gateway":"matrix"}}
curl -s $B/_matrix/push/v1/notify

# 3. Spec-format push test — note the pushkey lives in a DEVICES ARRAY, not at
#    the top level (top-level pushkey returns 40019 "Matrix JSON invalid").
#    {"rejected":[...]} with HTTP 200 is the HEALTHY parse result for an
#    unknown topic; a delivered push returns {}.
curl -s -X POST "$B/_matrix/push/v1/notify" \
  -H "Content-Type: application/json" \
  -d '{"notification":{"event_id":"$t1","room_id":"!probe:example",
  "type":"m.room.message","sender":"@probe:example",
  "content":{"msgtype":"m.text","body":"probe"},
  "counts":{"unread":1},
  "devices":[{"pushkey":"https://ntfy.example.invalid/testprobe123?up=1"}]}}'

# 4. the path Tuwunel's container itself uses
docker run --rm --network <project>_default alpine sh -c \
  'wget -qO- https://<host>.<tailnet>.ts.net:8446/v1/health'
```

### 3. Homeserver (Tuwunel)

Apply the Wall 2 denylist override, recreate the container, and check the startup log for config
errors (a bad CIDR fails startup; parse errors are loud). Keep the room version pinned to 11.

### 4. Phone

1. **Tailscale** app on the phone → same tailnet, background unrestricted; split tunnelling must
   include **the ntfy app alongside Stoa** (the distributor delivers on its own connection).
2. Install the **ntfy** app. Settings → **Default server** → `https://<host>.<tailnet>.ts.net:8446`
   (exact string; see Wall 3). This setting mints future pushkeys — changing it later does NOT move
   existing registrations; the distributor must be re-selected to re-register.
3. Stoa/Element X → Settings → Notifications → select **ntfy** as the UnifiedPush push provider.
   Registration happens here: the app probes the server, derives the native gateway URL, and uploads
   the pusher.

### 5. Verify end to end

- On the phone: Settings → Notifications → **Run troubleshoot tests**. All green. (The loopback test
  exercises client → gateway → phone directly; it does NOT prove the homeserver leg.)
- Server-side: `GET /_matrix/client/v3/pushers` (owner token) → `data.url` must equal
  `<push-url>/<topic>`. Then send a message from the bot and poll the topic cache:
  `curl -s "$B/<topic>/json?poll=1&since=<unix-ts>"` — expect the Matrix notify payload with
  `event_id`, `room_id`, `counts`.
- Final display test: **close the app entirely** (clients suppress notifications for the room you are
  actively viewing — an open chat showing no notification is correct behavior), send a message from
  another device, confirm the buzz.

## Verification instruments (and their limits)

| Instrument | What it proves | Limit |
|---|---|---|
| Discovery probe curl | gateway alive + serves the matrix marker | — |
| Spec-format notify POST | gateway accepts pushes for a pushkey | — |
| ntfy topic cache poll | **real homeserver pushes fired** — the key server-side evidence | messages expire from cache (~12h) |
| Homeserver logs | push FAILURES (429s, rejections, "forbidden remote address") | successes are silent — absence of errors is NOT proof |
| `GET /pushers` | which gateway and pushkey are actually registered | needs the owner's token; pushers are per user |
| On-phone troubleshooter | client → gateway → phone leg works | does NOT exercise the homeserver pusher leg |

Topic cache poll (substitute the topic from the registered pushkey):

```sh
curl "$B/<topic>/json?poll=1&since=<unix-ts>"
```

A working pusher produces entries with real event IDs from real rooms, plus `unread:0` read-clearing
pushes. Test pushes (`A_FAKE_SECRET`, `THIS_IS_A_FAKE_EVENT_ID`) come from the troubleshooter, not
the homeserver.

Notes that cost time:

- **`messages_published` in the ntfy stats line is a 60-second sample, not a live counter** — reading
  it seconds apart returns the same line. Poll the topic or read `/pushers`.
- **ntfy logs no individual HTTP requests** regardless of `--debug` / `--log-level debug`.
- **`--base-url` is invisible in `/v1/config`** — read it from `docker inspect ntfy --format '{{json .Config.Cmd}}'`.
- **A tag without upstream's `v` prefix does not exist** — `docker compose up` errors and leaves the
  previous container serving; pin by digest to the image actually running.

## Triage: "notifications are late or dead"

Work top-down; each layer's failure signature is distinct:

1. **Delayed, arriving in bursts (hours late, ~48-event floods):** pusher is on public ntfy.sh (or any
   public gateway) hitting rate limits — the homeserver log shows `429 Too Many Requests` against
   `https://ntfy.sh/...`. Fix: re-point the ntfy app default server, re-select the distributor.
2. **"Pusher has rejected request" in the troubleshooter:** registration took the public-relay
   fallback path — the probe to your server failed (cleartext allowlist missing in the installed
   build on Option A, or the server was down at registration time — re-register while it's up).
   Check the pushkey host in `GET /pushers` or the homeserver log to confirm which gateway is
   registered. **The fallback is sticky** — fixing the network is not enough; re-select the distributor.
3. **`M_INVALID_PARAM: forbidden remote address` at registration:** Wall 2 — homeserver denylist.
   Apply the override, recreate the container, re-select the distributor.
4. **Everything green, but no visible notifications:** is the app closed? Open-room suppression is by
   design. If closed and still nothing: phone display layer (notification channel, Android policy) —
   diagnose via `adb logcat`.
5. **All green, no pushes in the topic cache:** the pusher never registered after a homeserver fix —
   the failed registration was never retried. Re-select the distributor. (Green troubleshooter tests
   do NOT prove the homeserver leg.)
6. **A rejected pushkey is not repaired automatically:** Tuwunel deletes the pusher when a gateway
   rejects it and logs nothing further. Silence in the push log means "no pusher registered".

## Postmortem note (the honest history)

The "original working setup" never existed: push notifications had been running through public
ntfy.sh natively all along, rate-limited under load — which presented as hour-plus delays and
one-day-late bursts. Two premature "fixed" declarations were made during the repair: one mistook a
quiet-window ntfy.sh delivery for a LAN delivery; one mistook green client-side troubleshooter tests
for a working homeserver leg. Both errors share the same lesson: verify the thing itself (the topic
cache, `/pushers` and the homeserver log are the only server-side instruments), not a proxy for it.

A second round moved ntfy behind `tailscale serve` (`:8446` → `127.0.0.1:8448`): that removed the
cleartext allowlist dependency, the per-household LAN IP in the client build, and the three-adapter
inbound firewall rulework in one step.
