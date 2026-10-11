# LAN Push Notifications Runbook — Stoa/Element X + Self-Hosted ntfy + Tuwunel

Complete setup guide and postmortem for Matrix push notifications that never
leave the local network. Written to be executable by another agent with no
prior context. Everything here was verified live on 2026-10-12; the final
architecture is owner-confirmed working.

## Architecture (final, working)

```
Message event → Tuwunel (Matrix homeserver)
  → pushes to http://<LAN-IP>:8448/_matrix/push/v1/notify   (ntfy's native
    Matrix push gateway — NOT the public matrix.gateway.unifiedpush.org relay)
  → ntfy container publishes to the device's topic
  → ntfy Android app (UnifiedPush distributor, subscribed to that topic)
  → Stoa / Element X displays the notification
```

No public services anywhere in the chain. No ntfy.sh. No rate limits.

## The three walls (read this before anything else)

Three independent mechanisms each silently break this architecture, and each
failure mode looks like a different problem. All three were hit in one day:

**Wall 1 — Client cleartext block.** Element X / Stoa's
`app/src/main/res/xml/network_security_config.xml` (and
`network_security_config_element.xml`) sets `cleartextTrafficPermitted="false"`
with an allowlist. The pusher registration flow PROBES the distributor
endpoint's server first — `GET <base>/_matrix/push/v1/notify`, expecting
`{"unifiedpush":{"gateway":"matrix"}}`. A cleartext `http://` probe to a bare
LAN IP is blocked by Android unless the IP is in the allowlist (IP literals
work in `<domain>` entries — upstream ships 127.0.0.1 and 10.0.2.2). On probe
failure the client falls back to the public relay
`https://matrix.gateway.unifiedpush.org`, which can NEVER deliver to a private
address: it rejects the pushkey, the homeserver removes the pusher, and the
troubleshooter shows "pusher has rejected request".

**Fix:** add to the cleartext allowlist in BOTH config variants:
```xml
<domain includeSubdomains="true">192.168.1.115</domain>
```
(substitute your server's LAN IP). Rebuild, install.

**Wall 2 — Homeserver SSRF denylist.** Tuwunel (and Conduwuit) refuse to
register or push to "forbidden remote addresses": the config option
`ip_range_denylist` defaults to all RFC1918 ranges including
`192.168.0.0/16`. Symptom at registration: `M_INVALID_PARAM: HTTP pusher URL
is a forbidden remote address`. Symptom at delivery: push transactions fail
silently or with warnings, and Tuwunel eventually logs `Push gateway rejected
the pushkey; removing the pusher`.

**Fix:** in `tuwunel.toml`, override the denylist with the complete upstream
default MINUS your LAN range (keep loopback, CGNAT, link-local, multicast,
test-net protections). For a single-user, LAN-only, non-federated homeserver
this is proportionate; revisit if federation or a public endpoint is added:
```toml
ip_range_denylist = [
  "127.0.0.0/8", "0.0.0.0/8", "10.0.0.0/8", "172.16.0.0/12",
  "100.64.0.0/10", "192.0.0.0/24", "169.254.0.0/16",
  "192.88.99.0/24", "198.18.0.0/15", "192.0.2.0/24", "198.51.100.0/24",
  "203.0.113.0/24", "224.0.0.0/4", "::1/128", "::/128", "fe80::/10",
  "fc00::/7", "2001:db8::/32", "ff00::/8", "fec0::/10",
]
```
Restart the homeserver.

**Wall 3 — The pushkey scheme rule.** ntfy's Matrix gateway rejects any
pushkey that does not prefix-match `--base-url` INCLUDING THE SCHEME. The
server listens on cleartext HTTP, so base-url and pushkey must both be
`http://`, not `https://`. Symptom: every pushkey rejected, no useful server
log. The ntfy app's default server field must be exactly
`http://<LAN-IP>:8448` — colon before the port, no trailing slash, no path.
A slash instead of a colon (`http://IP/8448`) silently mints pushkeys
pointing at port 80.

## Fresh setup, in order

### 1. ntfy server (Docker)

```yaml
# docker-compose.yml (alongside the homeserver)
  ntfy:
    image: binwiederhier/ntfy:2.29.0   # PIN THE VERSION — :latest moved 2.28→2.29
    container_name: ntfy               # on a routine stack restart once
    restart: unless-stopped
    command: serve --cache-file /var/cache/ntfy/cache.db --attachment-cache-dir /var/cache/ntfy/attachments --base-url "http://192.168.1.115:8448"
    ports:
      - "8448:80"
    volumes:
      - ntfy-cache:/var/cache/ntfy
volumes:
  ntfy-cache:
```

- `--base-url` must match the phone-visible address exactly, including scheme.
- **Windows firewall:** every published Docker port needs an explicit inbound
  allow rule or the LAN silently drops it (Docker's automatic rules are
  Public-profile-only; the LAN is usually Private-profile — localhost answers
  200 while the phone gets connection-refused):
  `netsh advfirewall firewall add rule name="ntfy push (8448)" dir=in action=allow protocol=TCP localport=8448`
  (admin elevation required).

### 2. Verify the gateway before touching any phone

```sh
# Discovery probe — must return {"unifiedpush":{"gateway":"matrix"}}
curl http://192.168.1.115:8448/_matrix/push/v1/notify

# Spec-format push test — note the pushkey lives in a DEVICES ARRAY, not at
# the top level (top-level pushkey returns 40019 "Matrix JSON invalid"):
curl -X POST http://192.168.1.115:8448/_matrix/push/v1/notify \
  -H "Content-Type: application/json" \
  -d '{"notification":{"event_id":"$t1","room_id":"!probe:home.arpa",
  "type":"m.room.message","sender":"@probe:home.arpa",
  "content":{"msgtype":"m.text","body":"probe"},
  "counts":{"unread":1},
  "devices":[{"pushkey":"http://192.168.1.115:8448/testprobe123?up=1"}]}}'
# Expect: {"rejected":[]}
```

### 3. Homeserver (Tuwunel)

Apply the Wall 2 denylist override (above), restart, and check the startup
log for config errors (a bad CIDR fails startup; parse errors are loud).

### 4. Phone

1. Install the ntfy app. Settings → **Default server** → `http://192.168.1.115:8448`
   (exact string; see Wall 3). This setting mints future pushkeys — changing it
   later does NOT move existing registrations; the distributor must be
   re-selected to re-register.
2. Stoa/Element X → Settings → Notifications → select **ntfy** as the
   UnifiedPush push provider. Registration happens here: the app probes the
   server (Wall 1), derives the native gateway URL, and uploads the pusher
   (Wall 2).

### 5. Verify end to end

- On the phone: Settings → Notifications → **Run troubleshoot tests**. All
  green. (The loopback test exercises client → gateway → phone directly.)
- Server-side (the only trace of SUCCESSFUL pushes — see Instruments below):
  poll the topic cache after sending a message and confirm the real event
  appears as a push.
- Final display test: **close the app entirely** (clients suppress
  notifications for the room you're actively viewing — an open chat showing
  no notification is correct behavior, not a bug), send a message from
  another device, confirm the buzz.

## Verification instruments (and their limits)

| Instrument | What it proves | Limit |
|---|---|---|
| Discovery probe curl | gateway alive + serves the matrix marker | — |
| Spec-format notify POST | gateway accepts pushes for a pushkey | — |
| ntfy topic cache poll | **real homeserver pushes fired** — the key server-side evidence | messages expire from cache (~12h) |
| Homeserver logs | push FAILURES (429s, rejections, "forbidden remote address") | successes are silent — absence of errors is NOT proof |
| On-phone troubleshooter | client → gateway → phone leg works | does NOT exercise the homeserver pusher leg |

Topic cache poll (substitute the topic from the registered pushkey):
```sh
curl "http://192.168.1.115:8448/<topic>/json?poll=1"
```
A working pusher produces entries with real event IDs from real rooms, plus
`unread:0` read-clearing pushes. Test pushes (`A_FAKE_SECRET`,
`THIS_IS_A_FAKE_EVENT_ID`) come from the troubleshooter, not the homeserver.

**ntfy logs no individual HTTP requests** regardless of `--debug` or
`--log-level debug` flags (verified on 2.29 — flags parse, no effect on
request logging). Do not chase per-request traces in ntfy logs.

## Triage: "notifications are late or dead"

Work top-down; each layer's failure signature is distinct:

1. **Delayed, arriving in bursts (hours late, ~48-event floods):** pusher is
   on public ntfy.sh (or any public gateway) hitting rate limits — the homeserver
   log shows `429 Too Many Requests` against `https://ntfy.sh/...`. Fix:
   re-point the ntfy app default server, re-select the distributor.
2. **"Pusher has rejected request" in the troubleshooter:** registration took
   the public-relay fallback path — the probe to your server failed (Wall 1:
   cleartext allowlist missing in the installed build, or the server was down
   at registration time — re-register while it's up). Check the pushkey host
   in the homeserver log to confirm which gateway is registered.
3. **`M_INVALID_PARAM: forbidden remote address` at registration:** Wall 2 —
   homeserver denylist. Apply the override, restart, re-select distributor.
4. **Everything green, but no visible notifications:** is the app closed?
   Open-room suppression is by design. If closed and still nothing: phone
   display layer (notification channel, Android policy) — diagnose via
   `adb logcat`.
5. **All green, no pushes in the topic cache:** the pusher never registered
   after a homeserver fix — the failed registration was never retried.
   Re-select the distributor. (Green troubleshooter tests do NOT prove the
   homeserver leg.)

## Postmortem note (the honest history)

The "original working setup" never existed: push notifications had been
running through public ntfy.sh natively all along, rate-limited under load —
which presented as hour-plus delays and one-day-late bursts. Two premature
"fixed" declarations were made during the repair: one mistook a quiet-window
ntfy.sh delivery for a LAN delivery; one mistook green client-side
troubleshooter tests for a working homeserver leg. Both errors share the same
lesson: verify the thing itself (the topic cache and the homeserver log are
the only server-side instruments), not a proxy for it.