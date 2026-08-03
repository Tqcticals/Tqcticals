# Minecraft Client Monitor

A Discord bot plus a client-side Fabric mod that let **you** watch **your own** Minecraft client from
Discord: status, chat, location, inventory, and optional screenshots of the game window.

Two independent Gradle projects:

| Directory | What it is | Artifact |
|---|---|---|
| `discord-bot/` | JDA 5 bot + embedded WebSocket server | `mcmonitor-bot-1.0.0.jar` (fat jar) |
| `fabric-mod/` | Client-side Fabric mod | `mcmonitor-1.0.0.jar` |

**Build target:** Minecraft **26.1.2**, Fabric Loader 0.19.3, Fabric API 0.155.2+26.1.2,
Java **25**, JDA 5.3.0, Gradle 9.6.1.

> **Minecraft 26.x is a different build world.** The 26.x jars ship **deobfuscated** — real names
> are already in the jar — so none of the usual mapping sets exist for them: Yarn was retired after
> 1.21.11, Mojang publishes no mappings file, and Fabric's intermediary is the identity mapping
> `0.0.0`. The mod is therefore written against **Mojang names** and the build synthesises the
> identity mapping Loom expects. See [Changing Minecraft version](#changing-minecraft-version).

---

## Scope and intent

This is a tool for monitoring a machine and account you own. It is built so that misuse is
structurally awkward, not just discouraged:

* **Monitoring is off by default** and must be switched on explicitly from Discord.
* **A visible on-screen indicator** is shown whenever monitoring is active, and it *cannot be
  hidden* while it is on. The config flag that positions it is ignored in that state.
* **In-game chat messages** announce connection, pairing, monitoring changes, and every screenshot.
* **Screenshots read Minecraft's own framebuffer**, the same pixels as pressing F2. There is no
  desktop-capture code anywhere in this project, so nothing outside the game window can be captured.
* **The client is the final authority on privacy.** Privacy switches exist on both sides and are
  combined with a logical AND — Discord can restrict what is shared, never expand it.
* **Nothing is read outside the game.** No files, no browser data, no other processes, no keyboard
  input, no session tokens, no authentication files.
* **No command executes anything.** There is no shell command, no file read, no download, no input
  injection. The client answers a fixed vocabulary of queries and nothing else.

---

## Table of contents

1. [Quick start](#quick-start)
2. [Discord bot setup](#discord-bot-setup)
3. [Mod installation](#mod-installation)
4. [Pairing](#pairing)
5. [Enabling TLS](#enabling-tls)
6. [Permission setup](#permission-setup)
7. [Commands](#commands)
8. [Status updates and chat filtering](#status-updates-and-chat-filtering)
9. [Configuration reference](#configuration-reference)
10. [Build commands](#build-commands)
11. [Changing Minecraft version](#changing-minecraft-version)
12. [Troubleshooting](#troubleshooting)
13. [Architecture](ARCHITECTURE.md) — why WebSockets, the wire protocol, and every class explained
14. [Security model](#security-model)

---

## Quick start

```bash
# 1. Build both halves (needs JDK 25 -- Minecraft 26.1.2 requires it -- and internet access)
cd discord-bot && ./gradlew build && cd ..
cd fabric-mod  && ./gradlew build && cd ..

# 2. Configure and run the bot
mkdir -p ~/mcmonitor && cd ~/mcmonitor
cp /path/to/discord-bot/build/libs/mcmonitor-bot-1.0.0.jar .
export DISCORD_BOT_TOKEN='your-bot-token'
java -jar mcmonitor-bot-1.0.0.jar          # writes config/config.json, then exits
$EDITOR config/config.json                 # set discord.ownerUserId
java -jar mcmonitor-bot-1.0.0.jar          # now it starts

# 3. Install the mod
cp fabric-mod/build/libs/mcmonitor-1.0.0.jar ~/.minecraft/mods/

# 4. Pair (in Discord)     /pair new
#    Pair (in Minecraft)   /mcmonitor connect ws://127.0.0.1:8467
#                          /mcmonitor pair XXXX-XXXX
# 5. Turn it on (in Discord)
#                          /setchannel channel:#minecraft-status
#                          /monitoring enable
```

---

## Discord bot setup

### 1. Create the application

1. Go to <https://discord.com/developers/applications> and click **New Application**.
2. Open the **Bot** tab → **Reset Token** → copy the token. This is the only time it is shown.
3. Under **Privileged Gateway Intents**, enable **Server Members Intent**.
   This is needed so role-based permissions work. Do **not** enable Message Content Intent —
   the bot does not read Discord conversations and does not ask for that access.

### 2. Invite it to your server

**OAuth2 → URL Generator**:

* Scopes: `bot`, `applications.commands`
* Bot permissions: `View Channels`, `Send Messages`, `Embed Links`, `Attach Files`,
  `Read Message History`

Open the generated URL and add the bot to a server **you own**.

### 3. Provide the token

The token is read from an environment variable and is never written to any file by this project.

```bash
export DISCORD_BOT_TOKEN='your-token-here'
```

To make it persistent, put it in a file only you can read:

```bash
mkdir -p ~/mcmonitor && printf 'DISCORD_BOT_TOKEN=%s\n' 'your-token' > ~/mcmonitor/.env
chmod 600 ~/mcmonitor/.env
set -a; . ~/mcmonitor/.env; set +a
```

There is an `discord-bot/.env.example` you can copy. Never commit a real token.

### 4. First run

```bash
java -jar mcmonitor-bot-1.0.0.jar
```

The first run writes `config/config.json` and stops with:

```
=== mcmonitor could not start ===
  discord.ownerUserId is not set in .../config/config.json.
```

Get your user id: Discord **Settings → Advanced → Developer Mode**, then right-click your own name
→ **Copy User ID**. Paste it into `discord.ownerUserId` and start again.

Also set `discord.commandGuildIds` to your server's id — guild-scoped commands appear within
seconds, whereas global commands can take up to an hour.

### 5. Running it as a service (optional)

`discord-bot/mcmonitor-bot.service.example` is a systemd unit. Install it with:

```bash
sudo cp mcmonitor-bot.service.example /etc/systemd/system/mcmonitor-bot.service
sudo $EDITOR /etc/systemd/system/mcmonitor-bot.service     # set User=, WorkingDirectory=, EnvironmentFile=
sudo systemctl daemon-reload && sudo systemctl enable --now mcmonitor-bot
journalctl -u mcmonitor-bot -f
```

---

## Mod installation

1. Install **Fabric Loader 0.19.3+** for Minecraft 26.1.2 from <https://fabricmc.net/use/installer/>.
2. Download **Fabric API 0.155.2+26.1.2** and put it in `mods/`.
3. Put `mcmonitor-1.0.0.jar` in `mods/`.
4. Launch Minecraft once. The mod writes `config/mcmonitor.json` and logs
   `Minecraft client monitor loaded`.

The mods folder lives at:

| OS | Path |
|---|---|
| Windows | `%APPDATA%\.minecraft\mods` |
| macOS | `~/Library/Application Support/minecraft/mods` |
| Linux | `~/.minecraft/mods` |

This is a **client-side** mod (`"environment": "client"`). It does not need to be installed on any
Minecraft server, and it never sends anything to the Minecraft server you are playing on.

---

## Pairing

Pairing exchanges a short, single-use code for a permanent 256-bit key. The code is what you type;
the key is what is actually used, and it never crosses the wire again after this one exchange.

### Step 1 — generate a code (Discord)

```
/pair new
```

The reply is **always ephemeral** (only you can see it), regardless of other settings, because it
contains a live secret. It looks like:

```
Pairing code: K7QM-3XBD
Valid for 5 minutes, single use.
```

### Step 2 — redeem it (Minecraft)

```
/mcmonitor connect ws://127.0.0.1:8467        (or wss://your-host:8467)
/mcmonitor pair K7QM-3XBD
```

`/mcmonitor` is a **client command**: Brigadier handles it locally, so the code is never transmitted
to the Minecraft server you are playing on.

You should see:

```
[Monitor] Paired successfully as mc_8fJd....
[Monitor] Connected to the Discord bot — monitoring is off.
```

### Step 3 — turn monitoring on (Discord)

```
/setchannel channel:#minecraft-status
/monitoring enable
```

The in-game indicator appears immediately and a chat line confirms it.

### Properties of the pairing exchange

| Property | How |
|---|---|
| Single use | The code is deleted the moment it is redeemed, successfully or not |
| Expiring | Default 5 minutes (`server.pairingCodeTtlSeconds`) |
| Brute-force resistant | 5 attempts total per code, plus a 10-per-10-minutes global limit, plus constant-time comparison |
| Superseding | Generating a new code invalidates your previous unredeemed one |
| Revocable | `/revoke client client_id:mc_...` destroys the key and drops the connection immediately |

### Unpairing

* From Discord: `/revoke client client_id:mc_...` — permanent, the key is destroyed.
* From Minecraft: `/mcmonitor unpair` — deletes the local credential file.

---

## Enabling TLS

The bot **refuses to start** without TLS if `server.bindHost` is anything other than a loopback
address. If the bot and Minecraft are on the same machine, leave `bindHost` at `127.0.0.1` and skip
this section — the traffic never touches a network interface.

For anything else, generate a certificate:

```bash
keytool -genkeypair \
  -alias mcmonitor \
  -keyalg RSA -keysize 4096 -validity 3650 \
  -storetype PKCS12 \
  -keystore config/mcmonitor-keystore.p12 \
  -dname "CN=mcmonitor" \
  -ext "SAN=dns:your-host.example.com,ip:203.0.113.5"
```

Put the SAN values that match how the mod will address the bot. Then:

```bash
export MCMONITOR_KEYSTORE_PASSWORD='the-password-you-chose'
chmod 600 config/mcmonitor-keystore.p12
```

Set in `config.json`:

```json
"server": { "bindHost": "0.0.0.0", "port": 8467, "tlsEnabled": true }
```

On startup the bot prints the certificate fingerprint:

```
TLS enabled. Certificate SHA-256 fingerprint:
    A1:B2:C3:...
```

Put that value in the mod's `serverFingerprintSha256`, and use `wss://` in the URL. The mod will
then accept **exactly** that certificate and nothing else — which is stronger than ordinary CA
validation for a server you own.

There is deliberately **no "trust any certificate" option**. Pinning is offered instead.

---

## Permission setup

Authorisation lives entirely in `config.json`. Three tiers:

| Tier | Who | Can do |
|---|---|---|
| **Owner** | `discord.ownerUserId` — exactly one user | Everything, including `/pair` and `/revoke`. Cannot be locked out by a bad config. |
| **Manager** | `managerRoleIds` + `managerUserIds` | `/screenshot`, `/monitoring`, `/setchannel`, `/setscreenshotinterval`, `/privacy`, `/disconnect`, `/clients` |
| **Viewer** | `viewerRoleIds` + `viewerUserIds` | `/clientstatus`, `/location`, `/serverinfo`, `/inventory`, `/chatlog`, `/help` |

Rules:

* If the viewer lists are **empty**, read access is managers-only. Viewers are opt-in.
* If `allowedGuildIds` is non-empty, commands from any other server are refused. Adding the bot to
  someone else's server therefore grants them nothing.
* Direct messages are owner-only.
* A command with no tier entry defaults to **owner** — a new command fails closed, not open.

To get a role id: enable Developer Mode, then **Server Settings → Roles → right-click a role → Copy
Role ID**.

```json
"discord": {
  "ownerUserId": "123456789012345678",
  "allowedGuildIds": ["987654321098765432"],
  "managerRoleIds": ["111111111111111111"],
  "viewerRoleIds":  ["222222222222222222"]
}
```

Optionally also hide the commands from the picker for everyone else: **Server Settings →
Integrations → (your bot) → Manage** and restrict per command. That is cosmetic; the checks above
are what actually enforce access.

Every command — allowed or denied — is written to `logs/audit.log`, and to `discord.auditChannelId`
if you set one.

---

## Commands

### Discord

| Command | Tier | What it does |
|---|---|---|
| `/clientstatus [refresh]` | Viewer | Full status card. `refresh:true` asks the client instead of using the cache |
| `/location` | Viewer | World, dimension and coordinates (if location sharing is on) |
| `/serverinfo` | Viewer | Server address, ping, connection state |
| `/inventory [refresh]` | Viewer | Text inventory summary grouped by hotbar / main / armor / offhand |
| `/chatlog [count] [important_only]` | Viewer | Recent chat from the in-memory buffer |
| `/help` | Viewer | Command list plus the current setup at a glance |
| `/screenshot` | Manager | Request one screenshot of the Minecraft window |
| `/monitoring enable\|disable\|status` | Manager | The master switch |
| `/setchannel channel: [audit_channel:]` | Manager | Where updates are posted |
| `/setscreenshotinterval seconds:` | Manager | Cadence; `0` disables screenshots entirely |
| `/privacy view\|set\|reset` | Manager | What may be shared |
| `/disconnect [client]` | Manager | Drop the connection (credentials stay valid) |
| `/clients` | Manager | List paired clients and their state |
| `/pair new\|cancel` | **Owner** | One-time pairing code |
| `/revoke client\|purge` | **Owner** | Destroy credentials |

### In game

| Command | What it does |
|---|---|
| `/mcmonitor status` | Connection state, monitoring state, what is shared |
| `/mcmonitor connect <url>` | Set the bot URL and connect |
| `/mcmonitor pair <code>` | Redeem a pairing code |
| `/mcmonitor unpair` | Delete the stored credentials |
| `/mcmonitor reconnect` / `disconnect` | Manual connection control |
| `/mcmonitor privacy` | Show local privacy switches |
| `/mcmonitor privacy <key> <true\|false>` | Change one, locally and authoritatively |
| `/mcmonitor screenshots on\|off` | The local screenshot switch Discord cannot override |
| `/mcmonitor reload` | Re-read `mcmonitor.json` after hand-editing |

---

## Status updates and chat filtering

Automatic updates, each with its own on/off flag under `notifications`:

`clientConnected`, `clientDisconnected`, `joinedServer`, `leftServer`, `dimensionChanged`,
`death`, `respawn`, `lowHealth`, `screenshotInterval`, `importantChat`.

Nothing is posted at all while `/monitoring` is disabled.

### Keeping chat from flooding the channel

By default only **important** chat is relayed. Four layers, in order:

1. **Drop** — `ignoredSenders` and `mutedSubstrings` never appear anywhere, not even in `/chatlog`.
2. **Classify** — a line is important if it matches `keywords`, matches a `regexes` entry, looks
   like a whisper (`matchWhispers`), or mentions your own username (`matchOwnUsername`).
3. **Deduplicate** — an identical line repeated within `duplicateSuppressSeconds` is suppressed.
4. **Throttle** — at most `maxChatMessagesPerMinute` lines are posted. The rest are counted and
   reported as `… 37 further chat line(s) were filtered or throttled.` — throttling is visible,
   never silent.

Everything except layer 1 is still stored in the in-memory buffer, so `/chatlog` shows what was
filtered out.

To relay everything (usually a bad idea on a busy server):

```json
"notifications": { "relayAllChat": true }
```

---

## Configuration reference

### Bot — `config/config.json`

See `discord-bot/config.example.json` for a fully populated file. Nothing secret is stored here;
the Discord token and the keystore password come from environment variables.

| Section | Notable keys |
|---|---|
| `discord` | `ownerUserId` **(required)**, `allowedGuildIds`, `commandGuildIds`, `managerRoleIds`, `viewerRoleIds`, `statusChannelId`, `auditChannelId`, `ephemeralReplies` |
| `server` | `bindHost`, `port`, `tlsEnabled`, `keystorePath`, `keystorePasswordEnv`, `maxClients`, `pairingCodeTtlSeconds` |
| `monitoring` | `enabled`, `statusIntervalSeconds`, `screenshotsEnabled`, `screenshotIntervalSeconds`, `minScreenshotIntervalSeconds` |
| `notifications` | one boolean per event, plus `lowHealthThreshold` and `lowHealthCooldownSeconds` |
| `chatFilter` | `keywords`, `regexes`, `ignoredSenders`, `mutedSubstrings`, `maxChatMessagesPerMinute`, `duplicateSuppressSeconds`, `historySize` |
| `limits` | `clientMessagesPer10s`, `commandsPerUserPerMinute`, `screenshotsPer10Minutes`, `pairAttemptsPer10Minutes`, `maxScreenshotBytes`, `commandTimeoutSeconds` |
| `privacy` | 13 booleans, one per shareable field |

Every numeric value is clamped to a sane range on load, so a typo cannot produce a 0-second
screenshot interval or a 2 GB upload limit.

Files written by the bot:

| Path | Contents | Permissions |
|---|---|---|
| `config/config.json` | Settings. No secrets. | normal |
| `config/clients.json` | Paired clients **including API keys** | `0600` inside a `0700` directory |
| `logs/audit.log` | Command and security audit trail, secrets scrubbed | normal |

### Mod — `.minecraft/config/mcmonitor.json`

See `fabric-mod/mcmonitor.example.json`.

| Key | Meaning |
|---|---|
| `serverUrl` | **CUSTOMISE.** `wss://host:8467` (or `ws://127.0.0.1:8467` same-machine only) |
| `serverFingerprintSha256` | **CUSTOMISE** for a self-signed certificate. Empty = normal CA validation |
| `allowScreenshots` | Local off-switch. While `false`, nothing is ever captured |
| `maxScreenshotDimension` / `maxScreenshotBytes` / `jpegQuality` | Downscale and encoding limits |
| `showHudIndicator` / `hudPosition` | Indicator placement. Ignored (forced on) while monitoring is active |
| `privacy.*` | The authoritative 13 switches |
| `importantChatKeywords` | Extra keywords, on top of the bot's list |

Credentials live in a **separate** file, `config/mcmonitor-credentials.json`, created `0600`. That
means you can share `mcmonitor.json` in a bug report without leaking anything.

---

## Build commands

Both projects use the Gradle wrapper if you generate one, or a system Gradle 8.x.

Both projects ship a Gradle wrapper (9.6.1), so only a **JDK 25** installation is required.
Loom checks the JVM Gradle itself runs on, so `JAVA_HOME` must point at JDK 25 — targeting it
through a toolchain is not enough.

```bash
export JAVA_HOME=/path/to/jdk-25
```

```bash
# Discord bot
cd discord-bot
./gradlew build                 # compile, test, and produce the fat jar
./gradlew test                  # tests only (23 tests, no network needed)
./gradlew run                   # run straight from source
ls build/libs/mcmonitor-bot-1.0.0.jar

# Fabric mod
cd fabric-mod
./gradlew build                 # produces the remapped mod jar
./gradlew runClient             # launch a dev Minecraft client with the mod loaded
ls build/libs/mcmonitor-1.0.0.jar
```

On Windows use `gradlew.bat` instead of `./gradlew`.

The first `fabric-mod` build downloads and remaps Minecraft, which takes a few minutes. Later builds
are seconds.

Note: `build/libs/` also contains `mcmonitor-bot-1.0.0-thin.jar` — that is the un-shaded jar and is
**not** runnable on its own. Run the one without the `-thin` suffix.

---

## Changing Minecraft version

Edit **only** `fabric-mod/gradle.properties`. Get a matching set from <https://fabricmc.net/develop/>:

```properties
minecraft_version=26.1.2
loader_version=0.19.3
fabric_version=0.155.2+26.1.2
java_version=25
```

### Why there is no `yarn_mappings` line

Minecraft 26.x ships **deobfuscated**: open the client jar and you find
`net/minecraft/client/Minecraft.class`, not `net/minecraft/class_310.class`. Three consequences
follow, and all three are load-bearing for this build:

| | |
|---|---|
| Yarn | Retired. The newest Yarn build is `1.21.11+build.6`; there is none for any 26.x version |
| Mojang mappings | Not published — the 26.1.2 version manifest has `client`/`server` downloads and no `client_mappings` |
| Fabric intermediary | The identity mapping `net.fabricmc:intermediary:0.0.0`, an empty tiny file |

Loom still insists on a mappings artifact that declares a `named` namespace, and the identity
intermediary declares only `official`/`intermediary`. So `build.gradle` generates the one-line tiny
v2 file Loom wants — `official`, `intermediary`, `named`, no entries, i.e. all three namespaces are
the identity. That is exactly correct for an already-named jar, and it is generated at build time
rather than committed so there is no opaque binary in the repository.

### Toolchain constraints

* **Gradle itself must run on JDK 25**, not merely target it — Loom checks the Gradle JVM and
  refuses with *"Minecraft 26.1.2 requires Java 25 but Gradle is using 21"*. Set `JAVA_HOME` to a
  JDK 25 before invoking the wrapper.
* **Gradle 9.5+** is required by Loom 1.17.17; both wrappers are pinned to 9.6.1.
* The bot is pinned to Java 25 too, purely so one JDK builds both halves. It needs only 17+.

### Going back to a 1.21.x version

Possible, but it is not a one-line change: 1.21.x is obfuscated and Yarn-mapped, so you would add
`yarn_mappings` back, switch `mappings` in `build.gradle` to
`"net.fabricmc:yarn:${yarn_mappings}:v2"`, and rename every Minecraft symbol in the mod from Mojang
to Yarn (`Minecraft`→`MinecraftClient`, `Component`→`Text`, `getHoverName()`→`getName()`, …). The
protocol, config, networking and privacy code is pure Java and needs no changes at all — only the
eight classes that touch Minecraft directly.

### API surface that moved in 26.x

These are the calls that changed versus 1.21.x, all verified against the real 26.1.2 jar:

| What | 1.21.x (Yarn) | 26.1.2 (Mojang) |
|---|---|---|
| HUD hook | `HudRenderCallback.EVENT` | **Removed.** `HudElementRegistry.addLast(id, HudElement)` |
| HUD draw surface | `DrawContext` | `GuiGraphicsExtractor`; `drawTextWithShadow` → `text`, `getScaledWindowWidth` → `guiWidth` |
| Screenshot | `ScreenshotRecorder.takeScreenshot(fb)` returns `NativeImage` | `Screenshot.takeScreenshot(target, Consumer<NativeImage>)` — callback-based |
| Screenshot bytes | `NativeImage.getBytes()` | Gone; the mod copies `makePixelArray()` into a `BufferedImage` |
| Client commands | `ClientCommandManager` | `ClientCommands` |
| Game profile | `getName()` / `getId()` | It is a record: `name()` / `id()` |
| Chat output | `inGameHud.getChatHud().addMessage` | `gui.getChat().addClientSystemMessage` |
| Text | `Text`, `Formatting`, `.formatted()` | `Component`, `ChatFormatting`, `.withStyle()` |
| Dimension id | `world.getRegistryKey().getValue()` | `level.dimension().identifier()` |
| Server entry | `getCurrentServerEntry()`, `.address` | `getCurrentServer()`, `.ip` |
| Frame rate | `getCurrentFps()` | `getFps()` |

## Troubleshooting

### The bot will not start

| Message | Fix |
|---|---|
| `discord.ownerUserId is not set` | Developer Mode → right-click yourself → Copy User ID → paste into `config.json` |
| `The DISCORD_BOT_TOKEN environment variable is not set` | `export DISCORD_BOT_TOKEN='...'` in the same shell that runs the jar. Under systemd use `EnvironmentFile=` |
| `server.tlsEnabled is false but server.bindHost is '0.0.0.0'` | Either bind to `127.0.0.1`, or [enable TLS](#enabling-tls). This is intentional and cannot be overridden |
| `Could not start the WebSocket listener … Address already in use` | Another copy is running (`pgrep -af mcmonitor-bot`), or change `server.port` |
| `TLS setup failed: … keystore is missing` | Path in `server.keystorePath` is relative to the working directory. Use an absolute path if unsure |

### Slash commands do not appear

* Set `discord.commandGuildIds` to your server id and restart — global commands take up to an hour.
* Confirm the bot was invited with the `applications.commands` scope. If not, re-invite it; adding
  the scope requires a fresh authorisation.
* Check the startup log for `Registered N slash command(s) in '<server>'`.

### "You are not authorised to use this bot"

* You are not the owner and not in any manager/viewer list. Add your role id to
  `discord.managerRoleIds`, or your user id to `managerUserIds`, and restart.
* If `allowedGuildIds` is set, make sure it contains the server you are typing in.
* The owner check is by user **id**, not username. Re-copy it with Developer Mode.

### The mod never connects

Run `/mcmonitor status` in game — it prints the state and the last error.

| Symptom | Cause |
|---|---|
| `No bot URL configured` | Run `/mcmonitor connect wss://host:8467` |
| `Connection refused` | The bot is not running, or it is bound to `127.0.0.1` while Minecraft is on a different machine |
| `TLS certificate check failed … does not match the pinned fingerprint` | The bot's certificate changed. Copy the new fingerprint from its startup log into `serverFingerprintSha256`. If it did *not* change, stop and investigate — something is intercepting the connection |
| `This client is not paired yet` | Run `/pair new` in Discord, then `/mcmonitor pair <code>` |
| `credentials were revoked` | Expected after `/revoke`. Pair again |
| `Refusing to connect: ws:// is unencrypted and <host> is not this machine` | Use `wss://`. Plain `ws://` is only allowed to `127.0.0.1` |

### Pairing fails

* `unknown or expired pairing code` — codes last 5 minutes and are single-use. Generate a new one.
  Note that running `/pair new` twice invalidates the first code.
* `too many pairing attempts` — the global limit of 10 per 10 minutes was hit. Wait, then retry.
* Codes are case-insensitive and the dash is optional: `k7qm3xbd` works.

### Commands time out

`The Minecraft client did not answer in time.`

* Minecraft is minimised on some systems and stops ticking — bring the window to the foreground.
* The world is still loading. `/clientstatus` without `refresh:true` uses the cached snapshot and
  works regardless.
* Raise `limits.commandTimeoutSeconds` if you are on a slow link.

### Screenshots do not arrive

Every one of these must be true:

1. `/monitoring status` shows enabled;
2. `monitoring.screenshotsEnabled` is true — set it with `/setscreenshotinterval seconds:60`;
3. `privacy.shareScreenshots` is true — check `/privacy view`;
4. `allowScreenshots` is `true` in `mcmonitor.json` — this is the **local** switch and Discord
   cannot change it. Set it with `/mcmonitor screenshots on`;
5. at least `minScreenshotIntervalSeconds` have passed since the last one.

If the reply says *too large to send even after downscaling*, lower `maxScreenshotDimension`.

If screenshots arrive with the red and blue channels swapped, the pixel order returned by
`NativeImage.makePixelArray()` differs from what `ScreenshotService` assumes — change
`BufferedImage.TYPE_INT_RGB` handling in `ScreenshotService.encode` to swap them. This is the one
part of the 26.x port that cannot be verified without running the game.

If the bot logs *Refusing to upload a screenshot of N bytes*, raise `limits.maxScreenshotBytes`
(capped at 8 MiB) or lower the mod's `maxScreenshotBytes`.

### Chat is not relayed / too much chat

* Nothing at all: check `privacy.shareChat`, and that `notifications.importantChat` is true.
* Only some lines: that is the filter working. `/chatlog` shows everything that was captured,
  including lines that were not posted.
* Too much: lower `chatFilter.maxChatMessagesPerMinute`, or add `mutedSubstrings` entries.

### Values show as *hidden*

That is a privacy switch, not a bug. `/privacy view` shows the bot's copy; `/mcmonitor privacy`
shows the client's. A field is shared only if **both** allow it — if they disagree, the client wins.

### The HUD indicator will not go away

By design. It can only be hidden while monitoring is off (`/monitoring disable`).

### The mod will not build

| Message | Fix |
|---|---|
| `Minecraft 26.1.2 requires Java 25 but Gradle is using 21` | Loom checks the JVM **Gradle** runs on, not the toolchain. `export JAVA_HOME=/path/to/jdk-25` and rerun the wrapper |
| `Could not resolve net.fabricmc:fabric-loom:1.17.17` … `plugin.api-version '9.5.0'` | Loom 1.17+ needs Gradle 9.5+. The wrapper is pinned to 9.6.1; if you replaced it, put it back |
| `Failed to find official mojang mappings for 26.1.2` | Expected — Mojang publishes none for 26.x. Do not set `mappings loom.officialMojangMappings()`; the build generates an identity mapping instead |
| `Could not find namespace "named" in provided tiny tree` | Something replaced the generated identity mapping with `net.fabricmc:intermediary:0.0.0`, which declares no `named` namespace. Restore the `identityMappingsJar` block in `build.gradle` |
| `You can't map a property that does not exist: mainClassName` | The Shadow plugin predates Gradle 9. Use `com.gradleup.shadow` 9.x |
| Java errors like `package net.minecraft.text does not exist` | The source was reverted to Yarn names. 26.x uses Mojang names — see the API table above |

### Mod does not load

* Check `logs/latest.log` for `Minecraft client monitor loaded`.
* `Incompatible mods found` — the `minecraft`, `fabricloader` and `java` requirements in
  `fabric.mod.json` are generated from `gradle.properties`. Rebuild against your actual version.
* `requires java 25 or above` — Minecraft 26.x needs a Java 25 runtime. Point your launcher's
  Java installation at JDK 25.
* Fabric API must be present in `mods/`.

---

## Security model

| Requirement | Implementation |
|---|---|
| Authenticated connection | TLS (`wss://`) plus per-message HMAC-SHA256 on every frame in both directions |
| Unique pairing code / API key | Server-generated: 38-bit single-use expiring code exchanged for a 256-bit key |
| Secure token storage | Discord token and keystore password from env vars only; client keys in a `0600` file inside a `0700` directory, written atomically |
| Rate limiting | Per-client frames, per-user commands, global screenshots, global pairing attempts — all token buckets |
| Permission checks | Three tiers, owner-fallback-closed, guild allowlist, checked on every invocation |
| Replay protection | Per-message UUID in a TTL cache + ±120 s timestamp window + per-connection challenge nonce |
| Input validation | Type tokens regex-constrained, string fields length-capped, client ids pattern-matched, privacy keys from a closed set, all numeric config clamped |
| Safe file handling | Atomic temp-file + move everywhere; unparseable config quarantined not deleted; no user-controlled path is ever opened |
| Screenshot limits | Local dimension cap, local byte cap, server byte cap, PNG/JPEG magic-number check, upload rate limit |
| Log scrubbing | Every log line and audit entry passes through `Redaction.scrub` |
| Revocation | `/revoke` destroys the key, drops the live connection, and forgets cached data — checked per frame, not per connection |
| Command auditing | Every command, allowed or denied, to `logs/audit.log` and optionally a Discord channel |
| No hardcoded secrets | Grep the source: there is no token, key, or password literal anywhere |

Discord-side output safety deserves its own note: Minecraft chat is written by **other players**, so
it is treated as hostile. `DiscordText` defangs `@everyone`/`@here`/id mentions, escapes markdown,
strips control and bidirectional-override characters, breaks code-fence sequences, and length-caps
everything — and `setAllowedMentions(List.of())` is set on every send as a second line of defence.

### What this project deliberately does not have

No credential or token access. No keylogging or input capture of any kind. No desktop, window or
webcam capture. No remote code execution, shell commands, file browsing or downloads. No input
injection. No hidden mode, no anti-detection, no way to suppress the indicator while active. No
bypass of any Minecraft or Discord security control — the mod uses only public client APIs and the
bot uses only the documented Discord API with the minimum intents.

### Residual risks, stated plainly

* **Client keys are stored in plaintext** in `clients.json`, because HMAC challenge-response needs
  the raw key on both sides. Filesystem permissions are the protection; anyone with root on the bot
  host, or with your Minecraft user account, can read them. Use `/revoke` if a machine is lost.
* **The bot host sees everything the client shares.** Run it somewhere you control.
* **Screenshots capture whatever the game is rendering**, which can include chat you are typing.
  They are off by default and gated by four independent switches for that reason.

---

## Licence

MIT. See `LICENSE`.
