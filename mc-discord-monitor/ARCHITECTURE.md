# Architecture

How the two halves fit together, why the transport was chosen, the exact wire protocol, and what
every class is for.

---

## 1. Shape of the system

```
   Minecraft (your PC)                              Bot host (yours)                Discord
┌──────────────────────────┐                 ┌──────────────────────────┐      ┌──────────────┐
│  Fabric mod              │                 │  mcmonitor-bot           │      │              │
│                          │                 │                          │      │              │
│  StatusCollector ─┐      │                 │   ┌─ MonitorServer       │      │              │
│  InventoryCollector      │   wss:// +      │   │   (WebSocket)        │      │              │
│  ScreenshotService┼──────┼── HMAC ─────────┼───┤                      │      │              │
│  EventTracker     │      │   (mod dials    │   ├─ MonitorService      │      │              │
│  ChatRelay       ─┘      │    outward)     │   │   (application)      │      │              │
│                          │                 │   │                      │◄────►│  Slash       │
│  MonitorConnection ──────┼─────────────────┼───┘   CommandHandler ────┼─────►│  commands    │
│  (JDK WebSocket client)  │                 │       EventPublisher ────┼─────►│  + channel   │
│                          │                 │                          │      │              │
│  MonitorHud (indicator)  │                 │   PairingManager         │      │              │
│  Notifier (chat)         │                 │   PermissionManager      │      │              │
└──────────────────────────┘                 │   AuditLogger            │      │              │
                                             └──────────────────────────┘      └──────────────┘
```

Three layers on the bot side, with strictly one-way knowledge:

* `ws/` — transport. Knows about sockets, signatures, replay and rate limits. **Knows nothing about
  Discord.**
* `MonitorService` — application. Turns validated frames into Discord activity and slash commands
  into client requests. The only class that touches both sides.
* `discord/` — presentation. JDA, embeds, permissions, audit. **Knows nothing about WebSockets.**

That separation is enforced by `ClientEventListener`: the transport hands up authenticated sessions
and validated envelopes through an interface, and could be swapped for a different transport without
touching a line of Discord code.

---

## 2. Why WebSockets

The requirement is a persistent, bidirectional, authenticated link between a program on a home
gaming PC and a bot on a host you control.

**The mod has to be the one that dials out.** A gaming PC sits behind NAT with no forwarded ports.
Making the *mod* the server would mean asking every user to configure port forwarding on their
router and expose a listening socket on their gaming machine — worse ergonomics and a worse security
posture. WebSocket is a client-initiated upgrade over an ordinary HTTP(S) connection, so the mod
reaches the bot from anywhere with no network configuration at all.

**Both directions need to push.** `/screenshot` requires the bot to ask the client for something
*right now*; status events require the client to push without being asked. The alternatives are
worse in one direction or the other:

| Alternative | Why not |
|---|---|
| HTTP polling | The client would have to poll for pending commands. Low poll rate → `/screenshot` feels broken; high poll rate → constant traffic for nothing. No way to push events promptly either. |
| Long polling / SSE | SSE is server→client only, so a second channel is needed for client→server. Long polling is a hand-rolled, worse WebSocket with more edge cases. |
| Raw TCP | Needs a hand-written framing layer. Screenshots are megabytes, so that means length prefixes, partial reads, and a reassembly buffer — all easy to get subtly wrong and a classic source of memory-exhaustion bugs. WebSocket gives fragmentation, reassembly and size caps for free. |
| gRPC | Solves it, but pulls a large dependency into a Fabric mod where every extra library risks clashing with another mod's copy. |
| A message broker | An entire extra service to run and secure for a link with exactly two endpoints. |

**Liveness is built in.** WebSocket ping/pong control frames detect a half-open connection — laptop
lid closed, Wi-Fi dropped — within seconds. That is what drives the "client disconnected"
notification and the mod's reconnect loop, with no application-level heartbeat to write.

**TLS is the same TLS.** `wss://` is HTTPS underneath, so certificate handling and modern cipher
suites come from the JDK.

**Zero mod dependencies.** Java 11+ ships `java.net.http.WebSocket` (the mod runs on 25), so it needs no bundled
WebSocket library at all — no jar-in-jar, nothing to clash with another mod. The bot uses
Java-WebSocket (140 KB, no transitive dependencies) purely because the JDK ships a client but not a
server.

---

## 3. Wire protocol

### Envelope

Every frame is one JSON object:

```json
{
  "v": 1,
  "type": "status_update",
  "id": "9f1c...-uuid",
  "ts": 1754212800000,
  "clientId": "mc_8fJd...",
  "corr": null,
  "sig": "base64url-hmac",
  "data": { }
}
```

| Field | Purpose |
|---|---|
| `v` | Protocol version. A mismatch closes the connection with a clear message |
| `type` | Message type; validated against `^[a-z_]+$` and capped at 48 chars |
| `id` | Unique per message. Doubles as the replay nonce |
| `ts` | Sender's epoch millis. Must be within ±120 s of the receiver's clock |
| `clientId` | Which paired client this is. A client may only ever speak for itself |
| `corr` | Correlation: a response echoes the request's `id` |
| `sig` | HMAC-SHA256 over the canonical form |
| `data` | Always a JSON object, never a bare value |

### Canonical signing form

```
v \n type \n id \n ts \n clientId-or-empty \n corr-or-empty \n compactJson(data)
```

HMAC-SHA256 with the client's 256-bit API key, base64url without padding.

`data` is re-serialised by the receiver with the same shared Gson configuration, so the canonical
bytes are reproduced exactly without needing the original raw text. Both sides therefore must use
the identical Gson settings — that is why `Envelope.GSON` is a single shared constant and why the
protocol files are duplicated verbatim rather than reimplemented.

Signing on top of TLS buys three things TLS alone does not:

1. the API key never crosses the wire after pairing — auth is challenge/response, not a bearer token
   that could end up in a proxy log;
2. a TLS-terminating middlebox cannot forge or alter a command;
3. combined with `id` + `ts`, replayed frames are detectable.

### Handshake

```
mod                                             bot
 │                                               │
 │──────────── TCP + TLS ────────────────────────►│
 │                                               │
 │◄──── challenge {nonce, serverTime, v} ─────────│   unsigned
 │                                               │
 │  (only when not yet paired)                   │
 │──── pair_request {pairingCode, clientName} ───►│   unsigned
 │◄──── pair_result {clientId, apiKey} ───────────│   unsigned, the one moment the key is on the wire
 │                                               │
 │──── auth {clientId, proof} ───────────────────►│   proof = HMAC(key, nonce|clientId)
 │◄──── auth_ok {monitoring, privacy, ...} ───────│   signed
 │                                               │
 │◄══════ every frame signed both ways ═════════►│
```

The challenge nonce is fresh per connection, so a captured `auth` proof is worthless on any later
connection.

### Message types

**mod → bot:** `pair_request`, `auth`, `status_update`, `chat`, `event`, `screenshot`,
`cmd_response`, `bye`

**bot → mod:** `challenge`, `pair_result`, `auth_ok`, `cmd_request`, `config_push`, `error`

`cmd_request.data.command` is a closed set: `get_status`, `get_inventory`, `take_screenshot`,
`get_location`, `get_server_info`, `set_monitoring`, `set_screenshot_interval`, `set_privacy`,
`get_privacy`, `disconnect`, `revoke`. Anything else is answered with an error. There is no
general-purpose verb, and no command carries a path, a URL, or anything that gets executed.

### Validation applied to every authenticated frame

In order, cheapest first — any failure closes the connection:

1. protocol version matches;
2. rate limit not exceeded (token bucket, per client);
3. timestamp within ±120 s;
4. `id` not seen before (TTL cache, 300 s — deliberately longer than the skew window, which is what
   makes the pair of checks airtight);
5. HMAC signature verifies;
6. `clientId` matches the authenticated session;
7. client is still paired and not revoked — re-checked per frame, so `/revoke` takes effect
   immediately rather than at next connect.

### Fragmentation

Outgoing text is split into 16 KiB fragments; incoming fragments are reassembled with a hard 12 MiB
cap. Screenshots are the only payload large enough to need it.

---

## 4. Classes — Discord bot

### Entry and configuration

| Class | Responsibility |
|---|---|
| **`Main`** | Wiring and startup order: load config → validate → load paired clients → start the WebSocket listener (so an already-running mod can reconnect at once) → connect to Discord. Refuses to start on an unsafe config, with a message that states the fix rather than a stack trace. Installs the shutdown hook and the 60 s housekeeping timer. |
| **`BotConfig`** | The shape of `config.json`, as a plain POJO so Gson round-trips it and `/setchannel` can edit one field. `applyDefaults()` fills in missing keys (self-healing across upgrades) and **clamps every numeric value**, so a typo cannot produce a 0-second interval or a 2 GB upload cap. Holds no secrets. |
| **`ConfigStore`** | Load/save with atomic temp-file + move, so a crash while persisting cannot truncate the config. `update(Consumer)` mutates and persists in one step. |
| **`MonitorService`** | The application layer. Implements `ClientEventListener`; turns validated frames into Discord activity, derives transitions by diffing consecutive status snapshots, and exposes `ask`/`askFor`/`requestScreenshot` for commands. Owns screenshot validation (size, base64, PNG/JPEG magic number). |

### Protocol

| Class | Responsibility |
|---|---|
| **`Protocol`** | Constants: version, message types, command verbs, error codes, size and timing limits. Duplicated verbatim in the mod. |
| **`Envelope`** | The frame. `parse()` does structural validation only — type token regex, id length, `data` must be an object — and throws `ProtocolException` rather than returning something half-built. Owns the two shared Gson instances. |
| **`Signer`** | The canonical form, HMAC signing, constant-time verification, and the nonce-bound auth proof. |
| **`Payloads`** | Typed views of each `data` object. **Every field is nullable on purpose**: null means "privacy suppressed this", and rendering prints *hidden* rather than inventing a zero. |
| **`ProtocolException`** | Carries a wire-safe error code plus a local-only message. |

### Transport (`ws/`)

| Class | Responsibility |
|---|---|
| **`MonitorServer`** | The WebSocket endpoint. Runs the handshake, applies the seven-step validation above, enforces one live connection per client (a second displaces the first, so a stale half-open socket cannot swallow commands), and hands validated frames to the listener. Wraps every listener call so a bug upstream cannot kill a socket worker thread. |
| **`ClientSession`** | Per-connection state: challenge nonce, key, authenticated flag, its own nonce cache, and the pending-request map that correlates `cmd_request` → `cmd_response` via `CompletableFuture`. `failAllPending` guarantees no command hangs forever when a socket dies. |
| **`ClientEventListener`** | The interface that keeps the transport ignorant of Discord. |
| **`NonceCache`** | Replay protection: TTL cache of message ids plus the timestamp window check. Bounded, with purge-on-pressure. |
| **`RateLimiter`** | Token bucket keyed by an arbitrary string. Buckets allow a short burst (three `/clientstatus` in a row is normal) while bounding the sustained rate, and refill continuously so there is no edge-of-window doubling. |
| **`TlsFactory`** | Builds the server `SSLContext` from a PKCS#12 keystore, password from an env var. Prints the certificate fingerprint for pinning. `isLoopback` backs the refuse-to-start rule. |

### Pairing

| Class | Responsibility |
|---|---|
| **`PairingManager`** | Issues codes, redeems them for new clients, persists `clients.json`, revokes. Counts an attempt against *every* outstanding code so guessing burns the budget, compares in constant time, and burns a matched code whether or not the rest succeeds. Revocation **overwrites the stored key** so the file no longer holds a usable secret, and keeps the record so the audit trail still explains what that id was. |
| **`PairedClient`** | One record in `clients.json`. |

### Discord (`discord/`)

| Class | Responsibility |
|---|---|
| **`DiscordBot`** | JDA lifecycle. Token from the environment only. Requests **only** `GUILD_MEMBERS` — Message Content is deliberately not requested, so the bot cannot read your Discord conversations. Registers guild commands (instant) or global (up to an hour). |
| **`SlashCommands`** | Declarative command definitions plus the name→tier map. `tierFor` defaults to **OWNER**, so an unclassified new command fails closed. |
| **`CommandHandler`** | One shape for every command: rate-limit → authorise → `deferReply` → work → audit. Wraps every body so an exception becomes a polite message plus a log entry. `friendly(Throwable)` converts async failures into sentences a human can act on, never raw exception text. |
| **`PermissionManager`** | The three tiers, guild allowlist, DM restriction. The owner is checked *before* the guild allowlist so a misconfigured allowlist is always recoverable. |
| **`AuditLogger`** | Append-only file plus optional channel. Everything passes through `Redaction.scrub`; argument values whose option name contains "code" or "token" are recorded as `[redacted]` regardless. |
| **`Embeds`** | All rendering. Enforces two invariants everywhere: null → *hidden*, and every game-originated string is sanitised. |

### Notification (`notify/`)

| Class | Responsibility |
|---|---|
| **`EventPublisher`** | The single place anything reaches the status channel. Three gates: monitoring enabled, channel configured, event flag on. Sends via JDA's rate-limiter-aware `queue()` so a Discord outage never stalls the WebSocket thread. Also holds the low-health cooldown. |
| **`NotifyEvent`** | The closed set of automatic updates and the config flag gating each. Adding an event is one constant plus one field, and it is impossible to add one with no off-switch. |
| **`ChatFilter`** | The four-layer filter: drop → classify → deduplicate → throttle. Held-back lines are counted, not silently lost. Regexes are compiled lazily and a bad pattern is logged once and skipped rather than throwing per chat line. |

### State and utilities

| Class | Responsibility |
|---|---|
| **`ClientStateCache`** | Last-known status/inventory plus a bounded chat ring buffer, **in memory only, never written to disk**. Lets `/clientstatus` show a stale snapshot with an explicit age instead of just failing. `forget()` wipes a client on revoke. |
| **`DiscordText`** | Treats game text as hostile: defangs mentions, escapes markdown, strips control/zero-width/bidi characters and Minecraft colour codes, breaks code fences, length-caps everything. |
| **`Redaction`** | Scrubs Discord tokens, webhook URLs, JSON secret fields, `key=value` secrets and bearer headers out of anything heading for a log. |
| **`Secrets`** | All randomness from `SecureRandom`. Creates secret-bearing files `0600` *before* writing, via atomic temp + move. Pairing codes use a vowel-free 28-symbol alphabet so they cannot spell anything or be misread. |

---

## 5. Classes — Fabric mod

| Class | Responsibility |
|---|---|
| **`McMonitorClient`** | The entry point and the only class that knows about both Minecraft and the network. Drives the status interval and screenshot interval from the client tick, translates Fabric events into protocol messages, and answers `cmd_request`. Holds `applySettings`/`mergePrivacy` — the AND-merge that makes the local config authoritative. |
| **`MonitorConnection`** | The JDK WebSocket client. Handshake, signing, per-frame validation of what the *bot* sends (signature, freshness, replay — the same checks in reverse), fragmentation, and reconnect with exponential backoff plus jitter. Two conditions stop retrying permanently: revoked credentials and a certificate-pin mismatch, because retrying either is pointless and, for the pin, actively wrong. |
| **`PinnedTrust`** | Client `SSLContext`. Either normal CA validation or exact SHA-256 certificate pinning. **There is no trust-all option** — pinning is offered instead, which is strictly stronger than CA validation for a server you own. |
| **`ConnectionListener`** | Callback surface, so `MonitorConnection` knows nothing about Minecraft. |
| **`ConfigManager`** | Two files: readable settings, and credentials created `0600`. Both written atomically. An unparseable config is renamed `.broken` rather than deleted. |
| **`ModConfig`** | The settings POJO. `applyDefaults` clamps everything, and defaults a **missing** privacy flag to *off* — the safe reading of an absent switch. |
| **`Credentials`** | Client id and key, in their own file so `mcmonitor.json` can be shared in a bug report safely. |
| **`StatusCollector`** | Builds the status snapshot. **The privacy enforcement point**: a field whose switch is off is left null — never collected, never sent. Everything it reads is client-side state the player can already see. |
| **`InventoryCollector`** | Text-only inventory. Display name, count, durability. **Never touches item NBT/component data** — it is player-controlled, large, and unnecessary. Entry count is capped. |
| **`ScreenshotService`** | Reads Minecraft's render target via the callback-based `Screenshot.takeScreenshot`, copies the pixels out immediately, then scales and encodes on a worker so no frame is dropped. PNG first, JPEG fallback, then one halved retry, then a clear refusal. Four independent gates before any capture happens. Pixels are copied rather than written with `NativeImage.writeToFile`, so a screenshot never touches disk. |
| **`EventTracker`** | Derives dimension change, death, respawn and low-health crossings by diffing every 5 ticks. Tracks world presence even while monitoring is off so switching it on mid-session does not fire a spurious transition. |
| **`MonitorHud`** | The on-screen indicator. A `HudElement` registered *last* in the HUD element list, so no vanilla element can cover it; **cannot be hidden while monitoring is active** — the config flag is ignored in that state. (Minecraft 26.x removed Fabric's old `HudRenderCallback`; overlays are now registered elements that draw onto a `GuiGraphicsExtractor`.) |
| **`Notifier`** | In-game chat lines for every transition. Client-side only; nothing is ever sent to the Minecraft server, and the mod never speaks as the player. |
| **`McMonitorCommand`** | The `/mcmonitor` client command. Brigadier handles it locally, so a pairing code typed here never reaches the Minecraft server's log. |
| **`Versions`** | Mod and Minecraft versions from the Fabric loader, with a safe fallback. |

---

## 6. Error handling and reconnection

**Mod side.** Any drop that is not a deliberate shutdown schedules a retry: 5 s, 10 s, 20 s, 40 s,
then 60 s, each with up to 25 % jitter so several clients coming back after an outage do not
synchronise. The attempt counter resets on a successful auth. `fatal()` stops retrying and tells the
user — used for a version mismatch, revoked credentials, and a certificate-pin failure.

**Bot side.** Every listener callback and every command body is wrapped: an exception becomes a log
entry and a polite Discord message, never a dead thread. Discord sends use `queue()` with an error
callback, so an outage cannot block the WebSocket thread. Every parked request has a timeout, and
`failAllPending` completes anything still waiting when a socket dies.

**Both sides.** Config and credential writes are atomic temp-file + move; a crash mid-write cannot
corrupt either file.

---

## 7. Testing

`discord-bot/src/test/java` — 23 tests, no network required:

* **`HandshakeIntegrationTest`** drives the real `MonitorServer` over a real loopback WebSocket using
  the same `java.net.http.WebSocket` client the mod uses, so it exercises the actual wire protocol.
  Covers: full pair → auth → signed data flow; single-use codes; unsigned frames refused;
  byte-identical replay refused; revoked clients refused; data before auth refused.
* **`SecurityUnitTest`** covers signing and per-field tamper detection, nonce-bound auth proofs,
  malformed-frame rejection, replay and timestamp windows, rate limiting, pairing-code uniqueness
  and normalisation, log redaction, Discord output safety, the four chat-filter layers, and config
  clamping.

```bash
cd discord-bot && ./gradlew test
```
