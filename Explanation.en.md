# PlayerAdminGUI — User Guide (English)

> Version: **1.5.1** (`pom.xml` / `plugin.yml`)
> Server: Paper / Purpur **26.4** (Minecraft: Java Edition 26.4 "Deep Freeze"), running on **Java 25**; older 1.21.x is no longer regression-tested
> Note: `README.md`, `Explanation.md` and `Explanation.en.md` in the repository are synced to 1.5.1; if an in-page version label still says 1.3.0, `plugin.yml` (1.5.1) is authoritative.
>
> `plugin.yml` descriptions (plugin, command, permissions) are bilingual: Chinese first, English after a `|`.

---

## Contents

1. [Five-minute start](#1-five-minute-start)
2. [Feature overview](#2-feature-overview)
3. [Install, upgrade, uninstall](#3-install-upgrade-uninstall)
4. [Web admin panel](#4-web-admin-panel)
5. [In-game GUI](#5-in-game-gui)
6. [Command reference](#6-command-reference)
7. [Permission reference](#7-permission-reference)
8. [Configuration reference](#8-configuration-reference)
9. [Data wipe (read this first)](#9-data-wipe-read-this-first)
10. [Playtime limit](#10-playtime-limit)
11. [Player activity log](#11-player-activity-log)
12. [BungeeCord sync](#12-bungeecord-sync)
13. [Languages and personalization](#13-languages-and-personalization)
14. [Data files, backup, migration](#14-data-files-backup-migration)
15. [HTTP API](#15-http-api)
16. [Troubleshooting](#16-troubleshooting)
17. [Security notes and known limits](#17-security-notes-and-known-limits)
18. [Build and development](#18-build-and-development)
19. [Update check (repository version scan)](#19-update-check-repository-version-scan)

---

## 1. Five-minute start

1. Make sure the server runs **Java 21** and Minecraft **1.21.x**.
2. Drop `PlayerAdminGUI-1.5.1.jar` into `plugins/`.
3. Start the server normally — **do not use `/reload`** to hot-load plugins.
4. The console prints two key lines:

   ```text
   [PlayerAdminGUI] 网页管理端已启动: http://192.168.1.10:8720/
   [PlayerAdminGUI] 网页管理令牌: xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx
   ```

5. Open that URL in a browser and enter the token on the login page. In game, run `/padmin` to open the chest GUI.
6. On first run, do three things:
   - Set your server name and accent colour under **Settings & Token → Personalization**;
   - Confirm **Backup before wipe** is on under **Settings & Token → Wipe settings**;
   - If AuthMe is installed, read the command-log warning in [section 9](#9-data-wipe-read-this-first) and [section 17](#17-security-notes-and-known-limits).

> Default listener is `0.0.0.0:8720`. **A new token is generated on every start**, so old web sessions die immediately. Read [section 17](#17-security-notes-and-known-limits) before exposing this to the internet.

---

## 2. Feature overview

| Capability | Web | In-game GUI | Console command |
|---|---|---|---|
| Player list / search / online filter | ✅ | ✅ | `/padmin info` |
| Player detail (level, health, ping, coords, IP, activity) | ✅ | ✅ | ✅ (partial) |
| Kick / ban / unban / name ban | ✅ | ✅ | ✅ |
| IP ban / unban, auto-expiry | ✅ | ✅ (ban page) | ✅ |
| Whitelist add / remove | API only, no UI entry | ✅ | ✅ |
| Playtime limit (global + per player) | ✅ | ✅ | ✅ |
| Precise data wipe (vanilla / plugins / bots / databases) | ✅ | ✅ | ✅ |
| Activity log (chat, commands, blocks, deaths, advancements, world change) | ✅ | ✅ | — |
| Six UI languages, RTL | ✅ | ✅ | — |
| Personalization (title, brand, accent, border) | ✅ | ✅ | — |
| Cross-server ban/kick/wipe sync | config only | — | — |
| Client download (disabled and no files bundled in this build) | ✅ ("not provided") | — | — |

Design intent: **one jar, no desktop client, no third-party web framework, no external database**. The web panel and the in-game GUI read and write the same player profiles.

---

## 3. Install, upgrade, uninstall

### 3.1 Requirements

| Item | Requirement |
|---|---|
| Server | Paper / Purpur 26.4 (MC Java 26.4, Java 25 required); `api-version: '1.21'` is still accepted and `folia-supported: true` is kept |
| Java | 25 (compiled with `release=21`, so the bytecode still runs on 21+) |
| Optional | AuthMe (`softdepend`; if present, `/unregister` is hooked automatically) |
| Port | TCP `8720` by default (`api.port`) |
| Disk | ~14 MB for the jar (bundles SQLite JDBC and native libs), plus room for `wipe-backup` |

### 3.2 Install

1. Stop the server (or at least make sure nothing else holds `plugins/PlayerAdminGUI`).
2. Put the jar into `plugins/`.
3. Start the server and wait for the URL and token lines.
4. Open `http://<server-ip>:8720/` and enter the token.
5. Adjust `config.yml` as needed, then `/padmin reload` (port and bind changes require a restart).

### 3.3 Upgrade

1. Stop the server.
2. Back up the whole `plugins/PlayerAdminGUI/` folder (`config.yml`, `players/`, `playtime.yml`, `wipe-backup/`).
3. Replace the jar.
4. After start, check the console for config warnings. New versions may add keys; missing keys fall back to code defaults.

> Upgrades do not migrate `config.yml` structure. If behaviour looks wrong, back up the old file, delete it so the plugin regenerates it, then port your custom values one by one using [section 8](#8-configuration-reference).

### 3.4 Uninstall

1. Stop the server.
2. Delete `plugins/PlayerAdminGUI-1.5.1.jar`.
3. Delete `plugins/PlayerAdminGUI/` if you no longer need the data; otherwise keep it for a later restore.
4. The plugin never touches the server jar, but the wipe feature does modify `whitelist.json`, `banned-players.json`, `banned-ips.json` and each world's `playerdata` — verify those are in the state you expect before uninstalling.

---

## 4. Web admin panel

### 4.1 Login and token

- Token source, in order: `api.token` in `config.yml`; if empty the plugin generates one and writes it back.
- With `api.rotate-token-on-start: true` (default), **every start produces a new token** printed to the console; the old one stops working immediately.
- `/padmin token` (in game or console) shows it again (needs `padmin.manage`).
- The browser keeps the token in `localStorage`, so a refresh does not re-prompt; **Log out** clears it.
- After a wrong token or a server restart, the page shows "server restarted, token updated" and returns to login.

### 4.2 Page structure

Three top-level pages only:

1. **Players** — search box (name or UUID prefix), "online only" toggle, player table (player, status, session time, total time, last seen, ban state, last IP). Click a row to open the detail panel on the right.
2. **Bans** — two tables, player bans and IP bans, with reason, created, expires. Add (switch target between name and IP) and remove; expiry is swept every minute server-side.
3. **Settings & Token** — connection info, server info, playtime limit, personalization, wipe settings, client download, usage notes.

### 4.3 Actions in the player detail panel

| Action | Notes |
|---|---|
| Kick | Player must be online; reason optional |
| Ban / unban | Permanent or N days (0 = permanent, max 36500) |
| Note | Up to 200 chars, stored in the profile |
| Playtime | Per-player minutes / rest minutes, or back to following the global rule |
| Wipe data | Type the player name to confirm; runs the full wipe pipeline |
| Recent activity | Last events for that player (30 by default, adjustable) |

> The detail panel has **no** whitelist toggle and **no** IP-ban button: IP bans are added from the **Bans** page by switching the target type to IP. Whitelist is only reachable via console commands, the in-game GUI, or the HTTP API.

### 4.4 Offline mode

The page is a PWA; the Service Worker caches the shell, while `/api/` requests are **never** cached. Offline you can still open the UI and see the last snapshot from `localStorage` (player list, online count), but no write action works.

### 4.5 Access recommendations

- Local: `http://127.0.0.1:8720/`.
- LAN: open firewall port `8720`, restrict to the admin subnet.
- Internet: **do not expose 8720 directly.** Use an Nginx / Caddy reverse proxy with HTTPS and source-IP allow-listing, or an SSH tunnel / VPN. See [section 17](#17-security-notes-and-known-limits).

---

## 5. In-game GUI

### 5.1 Opening it

- `/padmin` with no arguments opens a 54-slot main menu; requires `padmin.use`.
- From the console, `/padmin` only prints help.
- Aliases: `/pgui`, `/pmgr`, `/pmanage`.

### 5.2 Main menu (54 slots)

| Slot | Entry | Notes |
|---|---|---|
| 4 | Server overview | Online count, TPS, memory, profiles, bans, whitelist size |
| 19 | Online players | Online only |
| 20 | All players | Includes offline, sorted by last active |
| 21 | Bans | Player bans + IP bans |
| 22 | Whitelist | View, add, remove |
| 23 | Activity | Recent events server-wide |
| 24 | Search player | Type the name in chat |
| 40 | Wipe settings | Vanilla / backup / precise mode / bots / database toggles (needs `padmin.wipe`) |
| 41 | Personalization | Display name, language, accent, border colour |
| 45 | Close | Closes the GUI |
| 49 | Help | Short usage hints |
| 53 | Reload config | Same as `/padmin reload` (needs `padmin.reload`) |

### 5.3 Player detail page (54 slots)

| Slot | Action | Notes |
|---|---|---|
| 9 | Teleport | Online players only |
| 10 | Kick | Needs `padmin.manage` |
| 11 | Ban | Opens reason / duration selection |
| 12 | Unban | Greyed out when not banned |
| 13 | Whitelist toggle | — |
| 14 | OP toggle | Needs `padmin.manage` |
| 15 | Game mode | Cycles |
| 16 | Clear inventory | Inventory, armour, ender chest; keeps XP and progression |
| 17 | Wipe data | Needs `padmin.wipe`; confirm page, irreversible |
| 27 | Recent activity | This player's events |
| 28 | Note | Typed in chat (viewed on the web panel) |
| 36 | Refresh | Re-read |
| 45 | Back | — |

### 5.4 Chat input

Ban reason, ban days, search keyword and note close the inventory and prompt in chat; typing `cancel` aborts. Input is not written to the activity log (the plugin intercepts it first).

---

## 6. Command reference

Main command `/padmin`, aliases `pgui`, `pmgr`, `pmanage`. In-game use is gated by `padmin.use`; the console is unrestricted.

| Command | Description | Permission |
|---|---|---|
| `/padmin` | Open the GUI in game; print help in console | `padmin.use` |
| `/padmin info <player>` | Show the profile (name, UUID, state, total time, first join, last seen, ban, whitelist) | `padmin.use` |
| `/padmin kick <player> [reason]` | Kick an online player | `padmin.manage` |
| `/padmin ban <player> [days] [reason]` | Ban; `0` or omitted = permanent | `padmin.manage` |
| `/padmin unban <player>` | Unban (clears name and UUID records) | `padmin.manage` |
| `/padmin banip <ip> [days] [reason]` | Ban an IP | `padmin.manage` |
| `/padmin unbanip <ip>` | Unban an IP | `padmin.manage` |
| `/padmin whitelist <add\|remove> <player>` | Whitelist add / remove (`/padmin wl` works too) | `padmin.manage` |
| `/padmin playtime` | Show current limit state and usage | `padmin.manage` |
| `/padmin playtime on <minutes> [rest]` | Enable the global limit | `padmin.manage` |
| `/padmin playtime off` | Disable the global limit and clear rest state of players following it | `padmin.manage` |
| `/padmin playtime player <player> <minutes\|off\|global> [rest]` | Per-player rule; `off` = unlimited, `global` = follow global | `padmin.manage` |
| `/padmin wipe <player> confirm` | Wipe all player data; `confirm` is mandatory | `padmin.wipe` |
| `/padmin reload` | Reload `config.yml` and language packs | `padmin.reload` |
| `/padmin web` | Show the web admin URL | `padmin.manage` |
| `/padmin token` | Show the current token | `padmin.manage` |

Notes:

- `/padmin playtime` also answers to `/padmin time`.
- `/padmin reload` reloads token, language and playtime config; it does **not** restart the HTTP server, so `api.port` / `api.bind` changes still need a restart.
- Ban duration is capped at 36500 days; the reason is written into the server ban list.
- `/padmin wipe` from the console still requires `padmin.wipe` (the console holds all permissions by default).

---

## 7. Permission reference

| Permission | Default | Purpose |
|---|---|---|
| `padmin.use` | op | Use `/padmin`, open the GUI, view profiles |
| `padmin.manage` | op | Kick, ban, unban, IP ban, whitelist, playtime, view URL and token |
| `padmin.wipe` | op | Wipe data and change wipe settings |
| `padmin.reload` | op | Reload config |
| `padmin.playtime.bypass` | **false** | Bypass the playtime limit; must be **granted explicitly**, OP is not exempt |

Recommendations:

- Normal admins: `padmin.use` + `padmin.manage`, never `padmin.wipe`.
- `padmin.wipe` belongs to the owner only; wipes are irreversible (backups exist but need manual restore).
- The web panel is a **single-token model** with no per-user permissions: whoever holds the token has all of the above (see section 17).

---

## 8. Configuration reference

File: `plugins/PlayerAdminGUI/config.yml`. Use `/padmin reload` after edits; changes to `api.port`, `api.bind` or `bungeecord.*` should be followed by a restart.

### 8.1 `settings`

| Key | Default | Notes |
|---|---|---|
| `prefix` | `&8[&6玩家管理&8] &r` | Chat prefix, supports `&` colour codes |
| `max-events-per-player` | `120` | Events kept per player; oldest dropped. Code floor 10 |
| `autosave-minutes` | `3` | Autosave interval for dirty profiles, floor 1 |
| `debug` | `false` | Verbose logs, e.g. cross-server messages |

### 8.2 `appearance`

| Key | Default | Notes |
|---|---|---|
| `language` | `zh_cn` | `zh_cn` / `en_us` / `fr_fr` / `ru_ru` / `es_es` / `ar_sa`; also accepts `zh/en/fr/ru/es/ar` |
| `display-name` | `PlayerAdminGUI` | Web title and brand, GUI main-menu title; 1–32 chars |
| `web-accent` | `#8b5cf6` | Accent for the classic theme, must be `#RRGGBB`; light/dark are switched in the web UI |
| `gui-accent` | `blue` | Chest border colour: `blue/green/purple/gold/red` |

### 8.3 `log`

| Key | Default | Records |
|---|---|---|
| `chat` | `true` | Player chat (<= 100 chars) |
| `commands` | `true` | Commands players run (**login commands leak passwords, see section 17**) |
| `blocks` | `true` | Block break / place (type + world coords) |
| `deaths` | `true` | Deaths and cause |
| `advancements` | `true` | Advancements (`recipes/` progress excluded) |
| `world-change` | `true` | World switches |

Turning items off cuts log volume and disk writes.

### 8.4 `wipe`

| Key | Default | Notes |
|---|---|---|
| `vanilla-files` | `true` | Delete vanilla `playerdata`, `advancements`, `stats`, etc. |
| `name-match` | `false` | Allow matching **full player name** in plugin data dirs; `false` = UUID only. Vanilla dirs are always UUID-only |
| `backup` | `true` | Back up to `plugins/PlayerAdminGUI/wipe-backup/<time>/` first; files that fail to back up are skipped |
| `whitelist` | `true` | Remove from whitelist and sync `whitelist.json` |
| `unban` | `true` | Remove from plugin bans, vanilla name bans and the recorded last-IP ban |
| `authme` | `true` | Call the AuthMe API to unregister; fall back to `authme unregister` |
| `on-player-unregister` | `true` | When a player self-unregisters in AuthMe, run the same wipe |
| `login-commands` | `[]` | Unregister commands for other login plugins (nLogin / LibreLogin), placeholders supported |
| `simplebot.auto` | `true` | Scan SimpleBot-like folders under `plugins/` |
| `simplebot.scan-root` | `true` | Scan root folders whose name contains `bot` (EasyBot / SimpleBot / BotData) |
| `simplebot.folders` | `["SimpleBot","SimpleBots"]` | Plugin folder name prefixes |
| `simplebot.files` | `[]` | Extra whole-file templates (**do not list a shared `bots.yml`**) |
| `easybot.unbind-commands` | `[]` | EasyBot console unbind commands, `{player}` substituted; empty = no unbind |
| `easybot.auto-detect` | `true` | Detect EasyBot path, version and database type |
| `easybot.auto-delete` | **`true`** | When EasyBot is detected, delete the player row in its `Player` table (FK cascade clears bindings) |
| `easybot.path` | `""` | Optional EasyBot data dir; empty = scan root and `plugins/` |
| `bot-database.enabled` | `false` | Generic precise BOT SQLite row deletion (experimental) |
| `bot-database.files` | `[]` | DB paths relative to server root, `*` wildcard, e.g. `EasyBot/appdata/*.db` |
| `bot-database.table` | `""` | Table name; empty = auto-detect the single candidate |
| `bot-database.player-column` | `""` | Player-name column |
| `bot-database.uuid-column` | `""` | UUID column |
| `extra-files` | `[]` | Extra whole files to delete, relative to server root, `{player}` / `{uuid}` |
| `extra-yaml-keys` | `[]` | Extra YAML keys, `path#key.path`, e.g. `plugins/SimpleBot/bots.yml#bots.{player}` |
| `extra-commands` | `[]` | Commands run as console after the wipe, placeholders supported |

> **Note**: `easybot.auto-delete` defaults to `true`. If you do not want the plugin touching EasyBot's database, set it to `false` yourself. `bot-database.enabled` is the generic cleaner and is off by default.

### 8.5 `bungeecord`

| Key | Default | Notes |
|---|---|---|
| `enabled` | `false` | Enable cross-server sync (install on **backend servers**, not the proxy) |
| `server-name` | `""` | Unique id for this server; empty = `server-<port>` |
| `sync-ban` | `true` | Sync bans / unbans |
| `sync-kick` | `true` | Sync kicks |
| `sync-wipe` | `false` | Sync wipes (deletes the same player everywhere; enable with care) |

### 8.6 `playtime`

| Key | Default | Notes |
|---|---|---|
| `enabled` | `false` | Enable the global limit |
| `limit-minutes` | `0` | Continuous online cap; `0` = unlimited |
| `rest-minutes` | `10` | Rest after hitting the cap, floor 1 |
| `check-seconds` | `5` | Check interval, clamped to 5–10 s |
| `kick-message` | `&e本次游戏时间已到上限…` | Supports `{rest}`, `{limit}`, `{player}` |

> Changes made from the web panel or GUI go to `plugins/PlayerAdminGUI/playtime.yml`, not `config.yml`; `playtime.yml` wins.

### 8.7 `api`

| Key | Default | Notes |
|---|---|---|
| `enabled` | `true` | Start the web panel |
| `bind` | `0.0.0.0` | Listener address; `127.0.0.1` for local-only |
| `port` | `8720` | Listener port |
| `token` | `""` | Shared token; empty = generated |
| `rotate-token-on-start` | `true` | New token each start; on a proxy network set `false` and use the same token everywhere |

### 8.8 `client-download`

| Key | Default | Notes |
|---|---|---|
| `enabled` | `false` | No client is bundled in this build; when off the API answers "not provided" |

To enable: place `PlayerAdminGUI-Client-1.3.0.exe` / `PlayerAdminGUI-Android-1.3.0.apk` in `plugins/PlayerAdminGUI/clients/` (or `plugins/clients/`, or `clients/` at server root) with **exact** file names, then set `enabled: true`. Downloads support HTTP Range.

### 8.9 `update`

| Key | Default | Description |
|---|---|---|
| `enabled` | `true` | Master switch for the update check |
| `interval-minutes` | `360` | Check interval in minutes; values below 5 are clamped to 5 |
| `notify-ops` | `true` | Also warn admins when they join (once per version per player) |
| `sources` | see below | Version sources, requested in order; the highest parsed version wins |

Default sources (four):

```yaml
update:
  enabled: true
  interval-minutes: 360
  notify-ops: true
  sources:
  - https://raw.githubusercontent.com/mcxingxuan/PlayerAdminGUI/main/pom.xml
  - https://gitee.com/mcxingxuan/player-admin-gui/raw/master/pom.xml
  - https://raw.githubusercontent.com/mcxingxuan/PlayerAdminGUI/main/src/main/resources/plugin.yml
  - https://gitee.com/mcxingxuan/player-admin-gui/raw/master/src/main/resources/plugin.yml
```

Parsing: `<version>` from `pom.xml` first, then `version:` from `plugin.yml`. Comparison is numeric segment by segment, so `1.5.1` > `1.5.1` > `1.5.9`. A source that times out, returns HTML, or has no parsable number is skipped silently and does not affect the others.

---

## 9. Data wipe (read this first)

### 9.1 Design rules

- **UUID first**: candidate UUIDs come only from the selected player; no guessing of older accounts from `usercache.json`.
- **Backup before delete**: files are copied to `plugins/PlayerAdminGUI/wipe-backup/<yyyyMMdd-HHmmss>/` keeping paths relative to the server root; files that fail to back up are skipped.
- **No brute force**: non-SQLite databases, unexpected tables, backup failures and locked files are skipped and reported.
- **Verify afterwards**: residual files are counted and up to two extra cleanup rounds run.

### 9.2 Pipeline

1. Resolve the player and its UUID (reading `usercache.json` names only, never expanding UUIDs).
2. Mark the UUID as "wiping"; logins are refused for 20 s so old data cannot be reloaded.
3. If online: `saveData()`, then forced kick.
4. Remove from whitelist per config (API + direct `whitelist.json` edit + `reloadWhitelist`).
5. Unban per config: plugin bans, vanilla name bans, last-IP ban.
6. Clear main-scoreboard scores and team entries.
7. Async: create the backup directory (failure **aborts the wipe**).
8. Wait for the player to truly disconnect and flush (up to ~3 s + 1 s buffer).
9. Delete vanilla data files (see 9.3).
10. Delete other plugins' player data (see 9.3).
11. Unregister AuthMe (API first, command as fallback).
12. Clean BOT folders: same-name files and YAML keys (see 9.4).
13. Precise BOT SQLite row deletion if enabled (see 9.5).
14. Detect and handle EasyBot (see 9.6).
15. Run `extra-files`, `extra-yaml-keys`, `login-commands`, `easybot.unbind-commands`, `extra-commands`.
16. **Second pass** to catch late writes during disconnect.
17. **Verification**: count residuals, up to two more rounds 1 s apart.
18. Run remaining commands as console, delete this plugin's profile, broadcast the wipe if configured, call back with the result.

The result is returned step by step to the web panel / GUI / console; the console also prints a colour-stripped copy.

### 9.3 Scope

| Scope | Location | Matching |
|---|---|---|
| Vanilla player data | each world's `playerdata/`, `players/` | UUID (with/without dashes), `.dat`, `.dat_old` etc. |
| Advancements | each world's `advancements/` | UUID |
| Stats | each world's `stats/`, `statistics/` | UUID |
| Common plugins | `plugins/Essentials/userdata`, `plugins/CMI/playerdata`, `plugins/AuthMe/playerdata`, `plugins/PerWorldInventory/playerdata` | recursive scan of `playerdata`/`userdata`/`players` under `plugins` (depth <= 4); name matching only if `wipe.name-match` |
| This plugin's profile | `plugins/PlayerAdminGUI/players/<uuid>.yml` | UUID, through `PlayerStore`'s write queue so a stale snapshot cannot revive it |
| Whitelist | `whitelist.json` | UUID plus name fallback |
| Bans | `banned-players.json`, `banned-ips.json`, plugin bans | UUID / name / last IP |
| Scoreboard | main scoreboard | player name |
| AuthMe | AuthMe API / `authme unregister` | player name |

World folders come from `Bukkit.getWorlds()` plus any folder under the world container that has a `playerdata/` subfolder.

### 9.4 BOT folder cleanup

Scan targets:

1. Folders under `plugins/` starting with a `simplebot.folders` prefix;
2. With `simplebot.scan-root: true`, root folders whose name contains `bot` (EasyBot, SimpleBot, BotData…).

Rules:

- Recursion depth <= 6; skips `.git`, `node_modules`, `logs`, `cache`, `backup`, `jre`, `lib`, `temp`.
- **Database files are always skipped** (`.db`, `.sqlite`, `.sqlite3`, `.mv.db`, `.h2.db`, `-wal/-shm/-journal`, `.mdb`, `.ldb`) so a whole DB is never corrupted.
- Only files whose base name equals the player name or UUID (with/without dashes) are deleted, and only with `.yml/.yaml/.json/.dat/.txt/.properties/.toml/.conf/.cfg`.
- Protected base names are never deleted wholesale: `config/settings/data/messages/cache/plugin/storage/database/main/default/bot/bots/player/players/user/users/bans/whitelist/ops/usercache/server/bukkit/spigot/paper/start/stop/run`.
- For every YAML file these keys are attempted: `<name>`, `bots.<name>`, `players.<name>`, `data.<name>`, `bot.<name>`, `bind.<name>`, `binds.<name>`, `binding.<name>`, `bindings.<name>`, `link.<name>`, `links.<name>`, `users.<name>`.
- YAML files larger than 4 MB are skipped to avoid damaging big configs.

### 9.5 Precise BOT SQLite deletion (generic, off by default)

With `wipe.bot-database.enabled`:

1. Verify the header is `SQLite format 3`; LiteDB and others are skipped.
2. Back up the main DB and `-wal/-shm/-journal`; any failure skips that DB.
3. Table selection:
   - `table` set → delete only there; missing table is an error listing available tables.
   - empty → find tables having the player-name column or UUID column; proceed only when there is exactly one candidate, otherwise list candidates and stop.
4. SQL: `DELETE FROM "<table>" WHERE "<player>" COLLATE NOCASE = ? OR "<uuid>" = ?` via PreparedStatement, identifiers double-quoted.
5. Runs in a transaction, rolls back on error, `busy_timeout=3000ms`.

### 9.6 EasyBot detection and cleanup

Detection:

- The folder given by `wipe.easybot.path` (relative to server root or absolute);
- Folders under server root and `plugins/` whose name contains `easybot` / `easy-bot`.

Version is taken from, in order: folder name, parent folder name, release package name in the same or root folder, a `version` file, an explicit version in config or logs. Dependency versions inside the program are never used, so a .NET dependency version is not mistaken for EasyBot's.

Rules:

- Only EasyBot's `Player` table, **no fallback to generic table picking** (that could hit shared tables like `SocialAccount`).
- Opens with `PRAGMA foreign_keys = ON`; deleting the `Player` row cascades to `PlayerSocialAccount` / `PlayerServerInfo`.
- Player column `Name`, UUID column `Uuid`; UUID matched with and without dashes.
- SQLite only; LiteDB (`.ldb`) is skipped.
- Backs up the main DB and sidecars; `busy_timeout=5000ms`, may skip when EasyBot holds the lock.
- With `easybot.auto-delete: false` only detection happens, no data is changed.

### 9.7 Restoring deleted data

1. **Stop the server** so nothing writes to disk.
2. Open `plugins/PlayerAdminGUI/wipe-backup/` and find the timestamped folder.
3. Paths inside mirror the server root:

   ```text
   wipe-backup/20261208-120000/world/playerdata/<uuid>.dat
   wipe-backup/20261208-120000/plugins/Essentials/userdata/<uuid>.yml
   ```

4. Copy them back to the same relative paths.
5. Database files must be restored together with `-wal/-shm/-journal`; stop the server and the bot program first.
6. A deleted `plugins/PlayerAdminGUI/players/<uuid>.yml` can also be restored if it was inside the backup; otherwise the profile is recreated the next time the player joins.

> `extra-files` and `extra-yaml-keys` deletions **skip the backup step** — those cannot be recovered from `wipe-backup`. Back them up yourself before enabling.

### 9.8 Caveats

- Wipes are irreversible; rehearse on a test server.
- The 20 s login guard is fixed; with big databases or slow backups it can expire before the wipe finishes, creating a race where the player logs in and writes old data back. Watch the verification output and rerun if needed.
- `whitelist.json` cleanup falls back to name matching; a reused name can lose someone else's entry.
- BOT folder scanning matches on name equality, so same-named files can be removed; keep `wipe.backup: true`.
- SQLite only; LiteDB, MySQL, H2 are skipped.
- `easybot.auto-delete` is on by default and really modifies EasyBot's database; turn it off if unwanted.
- Files locked by other processes may survive; the result then says "N files not deleted".

---

## 10. Playtime limit

### 10.1 Concept

This is not a ban. After continuous play reaches the cap the player is kicked and enters a rest period; logins are refused until it ends, then allowed automatically.

### 10.2 Precedence

| Player state | Effective cap | Effective rest |
|---|---|---|
| No per-player rule | global `limit-minutes` | global `rest-minutes` |
| Per-player `custom=true`, minutes > 0 | that many minutes | its rest (0 = follow global) |
| Per-player `off` (0 minutes) | unlimited | — |
| `padmin.playtime.bypass` | unlimited | — |

**Per-player rules beat the global one**: even with the global limit off, a player with a rule is still kicked and rested.

### 10.3 How to set it

- Web: Settings & Token → Playtime → change the limit; per player on the detail panel.
- In game: `/padmin` → player detail → playtime; or `/padmin playtime ...`.
- Persistence: `plugins/PlayerAdminGUI/playtime.yml`; per-player rules and `restUntil` live in the player profile.

### 10.4 Timing details

- The timer starts when the player joins and is cleared on quit.
- Check interval is clamped to 5–10 s, so the kick can lag by up to one interval.
- After a reload, or for players already online before the plugin enabled, timing restarts at the next check.
- `padmin.playtime.bypass` must be granted explicitly; OP is not exempt (code checks `isPermissionSet && hasPermission`).

---

## 11. Player activity log

| Event | Recorded | Toggle |
|---|---|---|
| Join / quit | enter/leave; last coordinates on quit | always |
| Chat | message (<= 100 chars) | `log.chat` |
| Commands | the full command | `log.commands` |
| Break / place | block type + world coords | `log.blocks` |
| Death | death message / cause | `log.deaths` |
| Kill | killer and victim | always |
| Advancement | key (skips `recipes/`) | `log.advancements` |
| World change | from → to | `log.world-change` |
| Admin actions | ban/unban/kick/whitelist/playtime/wipe | always |

Storage and display:

- Stored in the `events` list of `players/<uuid>.yml`, newest first, capped by `max-events-per-player`.
- Each entry is truncated at 100 chars; `|` becomes `/`, newlines become spaces.
- At most one disk write per player every 1.5 s, so block spam cannot hammer the disk.
- The web detail shows 30 by default (`events` param 1–200); the global feed shows 50 (max 300).

> **Privacy**: `log.commands` records every command. With AuthMe, `/login <password>` and `/register <password>` land in the profile in plain text and appear on the web panel. See section 17.

---

## 12. BungeeCord sync

### 12.1 How it works

Bans, unbans, kicks and wipes are broadcast to all backend servers over the proxy's `BungeeCord` plugin channel (`Forward` / `ALL`). Each message carries an `HMAC-SHA256` signature keyed by `api.token`. The proxy needs no plugin.

### 12.2 Setup

1. Install this plugin on every backend server.
2. Give all backends the **identical** `api.token` and set `api.rotate-token-on-start: false` (otherwise a new token each start invalidates every message).
3. Set a unique `bungeecord.server-name` per backend (defaults to `server-<port>`).
4. Enable `sync-ban`, `sync-kick`, `sync-wipe` as needed.
5. Restart all backends (after changing the token, `/padmin reload` does not fix sync — see 12.4).

### 12.3 Message format

`PADM1|TYPE|SERVER|UUID|NAME|REASON|EXPIRE|SIG`

- Signature mismatch, version mismatch, invalid UUID, or same source server → dropped with a warning.
- TYPES: `BAN`, `UNBAN`, `KICK`, `WIPE`.
- `WIPE` with `sync-wipe: true` runs the full wipe locally.

### 12.4 Limits

- Backend servers only; do not install into BungeeCord / Velocity itself.
- Sending requires at least one online player as a carrier; with none, sync is skipped (a BungeeCord channel limitation).
- `BungeeSync` reads the token once at enable; later `api.token` edits plus `/padmin reload` keep signing with the old token until a restart.
- Messages carry no timestamp or replay protection; security rests on the proxy network.
- `sync-wipe` deletes the same player everywhere — highest risk, off by default.

---

## 13. Languages and personalization

### 13.1 Languages

- Supported: `zh_cn`, `en_us`, `fr_fr`, `ru_ru`, `es_es`, `ar_sa`.
- Chinese is compiled into the source — there is no `zh_cn.yml` file. The five other packs ship inside the jar and are extracted to `plugins/PlayerAdminGUI/lang/<code>.yml` on first load; edit them freely.
- The web panel and the GUI share the same packs; the login page has its own language switch.
- Arabic flips the web panel to RTL; in game it depends on client font shaping, so some clients show isolated letters.
- Pack keys are Chinese source fragments; translation resolution runs "exact key hit → longest fragment replacement", with `en_us` as the fallback language.

### 13.2 Whole-sentence entries (`msg.*`, reserved)

Fragment replacement knows words, not grammar: it splits a sentence into pieces and French, Russian and Arabic come out with wrong word order and inflection. The packs therefore carry 24 whole-sentence entries keyed `msg.<name>`, with `{0}` / `{1}` placeholders:

```yaml
"msg.ban.ok": "&a已封禁 &f{0} &a，原因：&f{1}"
```

To be accurate about the current state: **`Lang` in 1.5.1 still has only two levels — exact hit, then longest-fragment replacement**. These 24 `msg.*` entries are a reserved layer; no `Lang.m(...)`-style call site reads them yet, so fragment replacement is what actually runs. Long sentences can therefore still be misordered in French, Russian or Arabic — that is the next planned change, and it does not affect short labels or noun-phrase text.

More details:

- Colour codes (`&a`, `&f`) live inside the entries and survive translation; `Text.color` renders them.
- Non-Chinese languages fall back to `en_us`: `Lang.load()` reads the English pack first and overlays the target language, so a missing key never leaves Chinese behind.
- Chinese has no pack file (its text is in the source); the dictionary only applies to non-Chinese languages, and text without Chinese (plain English, numbers, names) is never replaced.
- Edit `lang/<code>.yml` in the data folder and `/padmin reload` to apply.

The web panel does the same for 20 dialog titles, bodies and toasts through `T("Chinese source", args…)`; `/api/lang` returns the same dictionary.

### 13.3 Personalization

| Item | Range | Where it applies |
|---|---|---|
| Display name | 1–32 chars | Web title, brand, GUI main-menu title |
| UI language | 6 options | Web + GUI |
| Web theme | classic / dark / light | Whole site, remembered per browser |
| Web accent | `#RRGGBB` | Buttons, nav highlight, focus ring under the classic theme |
| GUI border | `blue/green/purple/gold/red` | Chest GUI glass border |

Changes are written to `config.yml` and reloaded immediately; no restart needed.

Three built-in themes, all derived from the original purple-on-black palette (source default `#8b5cf6`) by changing lightness only, never hue:

| Theme | Look | Accent |
| --- | --- | --- |
| Classic (default) | Purple-on-black exactly like your source, purple highlights | Follows `web-accent` in `config.yml` (default `#8b5cf6`) |
| Dark | One stop darker than Classic: near-black background, deeper cards, slightly dimmer text | `#a78bfa` (brighter purple for dark backgrounds) |
| Light | White background, pale purple outlined cards, deep purple highlights | `#7c3aed` |

- Switch from **Settings → Personalization → Web theme** (three buttons) or the top-right button cycling Classic → Dark → Light.
- All three share one hue; only lightness changes, so online green, ban red and rest amber stay identical.
- The choice is stored in browser `localStorage` under `padmin_theme`, per browser; unset means Classic.
- Picking Dark or Light makes **Web accent** follow that theme and greys it out; manually setting a colour returns to Classic.
- `web-accent` only affects Classic; Dark and Light use their built-in accents.

---

## 14. Data files, backup, migration

### 14.1 Layout

```text
plugins/PlayerAdminGUI/
├── config.yml                 # main config (includes api.token)
├── playtime.yml               # playtime limit (written by web/GUI)
├── players/
│   └── <uuid>.yml             # one profile per player: name, time, IP, coords, note, events
├── wipe-backup/
│   └── <yyyyMMdd-HHmmss>/     # wipe backups, paths relative to server root
├── lang/
│   └── <code>.yml             # non-Chinese packs, extracted from the jar
└── clients/                   # optional client download files
```

### 14.2 Backup advice

- Back up the whole `plugins/PlayerAdminGUI/` regularly (at least `players/`, `config.yml`, `playtime.yml`).
- `wipe-backup` is never pruned automatically; on long-running servers it grows. Delete old timestamp folders once rollback is no longer needed.
- On large servers, include `plugins/PlayerAdminGUI` in your snapshot strategy (snapshots/Restic) rather than backing up only `players/`.

### 14.3 Migrating to a new server

1. Stop the old server.
2. Copy `plugins/PlayerAdminGUI/` to the same place on the new one.
3. On first start the token follows `rotate-token-on-start`; on a proxy network keep `api.token` identical everywhere.
4. Vanilla player data lives in the world folders, not here, so migrate the world directories separately.

---

## 15. HTTP API

### 15.1 Authentication

- Every `/api/*` endpoint except `lang` needs the token.
- Prefer the header `X-Token: <token>`; `?token=<token>` also works (handy for download links, but it lands in browser history and logs).
- Failure returns `401 {"ok":false,"error":"无效或缺失令牌"}`.
- All responses are JSON; `/api/lang` is unauthenticated so the login page can load a pack.

### 15.2 Endpoints

| action | Method | Params | Notes |
|---|---|---|---|
| `ping` | GET | — | Plugin name and version |
| `status` | GET | — | Server version, online count, TPS, bans, toggles, online list |
| `lang` | GET | `code` | Language pack (no auth) |
| `update` | GET | — | Update result: `enabled`/`notifyOps`/`intervalMinutes`/`current`/`latest`/`newer`/`url`/`checkedAt` |
| `update/check` | GET | — | Run a check now and return the fresh result |
| `setupdate` | GET | `enabled`, `notifyOps` | Toggle the update check and the join notice (written back to `config.yml`) |
| `client/info` | GET | — | Client file availability |
| `client/download` | GET | `platform=windows\|android` | Download (Range supported) |
| `players` | GET | `online`, `q`, `limit`(1–1000, default 300), `offset` | Player list |
| `player` | GET | `name` or `uuid`, `events`(1–200, default 30) | Detail + recent events |
| `events` | GET | `limit`(1–300, default 50), `name`, `uuid` | Global feed |
| `bans` | GET | — | Player bans + IP bans |
| `whitelist` | GET | — | Whitelist |
| `whitelist` | GET | `name`/`uuid` + `add=1\|0` | Add / remove |
| `kick` | GET | `name`/`uuid`, `reason` | Kick |
| `ban` | GET | `name`/`uuid`, `reason`, `days`(0–36500) | Ban (0 = permanent) |
| `unban` | GET | `name`/`uuid` | Unban |
| `banip` | GET | `ip`(<= 64), `reason`, `days` | IP ban |
| `unbanip` | GET | `ip` | IP unban |
| `playtime` | GET | — | Session time and rest left for online players |
| `setplaytime` | GET | `enabled`(1/true), `limit`(0–1440), `rest`(1–1440, default 10) | Change the global limit |
| `playertime` | GET | `name`/`uuid` | Read a per-player rule |
| `setplayertime` | GET | `name`/`uuid`, `custom`, `limit`(0–1440), `rest`(0–1440) | Change a per-player rule |
| `setwipe` | GET | `vanilla`, `nameMatch`, `backup`, `wipeOnUnregister`, `simpleBotAuto`, `simpleBotScanRoot`, `botDbEnabled`, `botDbTable`, `botDbPlayerColumn`, `botDbUuidColumn`, `easyBotAutoDelete`, `easyBotPath`, `easybotCommand` | Change wipe settings (written back to `config.yml`) |
| `setappearance` | GET | `language`, `displayName`(1–32), `webAccent`(#RRGGBB), `guiAccent` | Change personalization (written back to `config.yml`) |
| `wipe` | GET | `name`/`uuid`, `confirm=<player name>` | Wipe, double confirmation, waits up to 40 s |
| `note` | GET | `name`/`uuid`, `note`(<= 200) | Save a note |

Transactional notes:

- Every write is a **GET with query params**; there is no POST and no CSRF protection. This is a known design flaw — see section 17.
- Execution endpoints run on the main thread; on Folia some player-state access may fail.

### 15.3 Examples

```bash
# status (header is recommended)
curl -H "X-Token: <token>" "http://127.0.0.1:8720/api/status"

# online players
curl -H "X-Token: <token>" "http://127.0.0.1:8720/api/players?online=1&limit=50"

# ban for 7 days
curl -H "X-Token: <token>" \
  "http://127.0.0.1:8720/api/ban?name=Steve&days=7&reason=cheating"
```

> These endpoints are the web panel's private protocol and may change between versions; do not treat action names as a stable public API contract.

---

## 16. Troubleshooting

| Symptom | Likely cause | Fix |
|---|---|---|
| Browser cannot open the page | Port blocked / `api.enabled: false` / bound to `127.0.0.1` but accessed remotely | Check `api.bind`, firewall, security group; use `127.0.0.1` locally |
| Login says "token updated" | Token rotated on restart | `/padmin token` on the console |
| No token line at startup | `api.enabled: false` or generation failed | Check config and console warnings |
| `/padmin` does nothing | Missing `padmin.use` | Grant it or use the console |
| `/padmin token` says no permission | Missing `padmin.manage` | Grant it |
| Page loads but all API calls 401 | Cached old token / stray whitespace | Log out and back in; verify the full token |
| Wiped data reappears | After the guard expires the player wrote old data back / file locked / restored from backup | Read the wipe steps and verification output; wipe again with the server stopped; find the lock |
| Wipe says "N files not deleted" | Files held by the server or a plugin | Retry with the server stopped; check other processes reading `playerdata` |
| BOT database cleanup fails | DB locked by the bot / not SQLite / wrong table | Stop the bot and retry; review `wipe.bot-database` |
| EasyBot not detected | Folder name lacks `easybot` / Docker mount outside root | Set `wipe.easybot.path` |
| AuthMe unregister not hooked | AuthMe too old for the event class / not installed | Check startup log; confirm `softdepend` |
| Whitelist not synced | Server cache not refreshed | Check `whitelist.json`; run `/whitelist reload` |
| Some operations fail on Folia | Cross-region thread access | See section 17; run critical work in the player's region |
| Client download 404 | No client bundled / name mismatch | Put files in `clients/` and set `client-download.enabled: true`; names must match |
| Console: "signature mismatch" | `api.token` differs between backends / changed without restart | Unify the token and restart all backends |
| Chinese fine, other languages mixed | Pack missing keys | Add them to `plugins/PlayerAdminGUI/lang/<code>.yml` |
| Slow start / stop | Many profiles: full read on start, full write on stop | Reduce profiles or accept the delay; faster disk |

---

## 17. Security notes and known limits

Read this before deploying. These findings come from inspecting the 1.5.1 source, not from assumptions.

### 17.1 The token equals console power

- One shared token, no users, no per-person permissions, no action audit.
- `setwipe` can write `easybot.unbind-commands`, and those run **as console** during a wipe (`dispatchCommand` in `DataWipeManager`). Anyone with the token can therefore not only delete data but also run arbitrary console commands.
- The token can be passed in the URL (`?token=`), which easily ends up in browser history, proxy logs and screenshots.
- Responses carry `Access-Control-Allow-Origin: *`, so any web page can in theory send cross-origin requests (still needing the token).

**Recommendations**

1. Set `api.bind` to `127.0.0.1` and expose it only through a reverse proxy with HTTPS.
2. Allow only fixed admin IPs in the firewall / security group; prefer VPN or LAN.
3. Never post the token in chat, screenshots or tickets; if leaked, restart to rotate.
4. Do not configure `easybot.unbind-commands` in production unless you know exactly what it runs.
5. Run sensitive operations (wipe, ban) from the console so they are logged.

### 17.2 Command logging can capture passwords

`log.commands: true` stores every command in the profile and shows it on the web panel. AuthMe's `/login <password>`, `/register <password>`, `/changepassword` are written in plain text.

**Recommendations**

- With a login plugin, set `log.commands: false`;
- Or implement sensitive-command filtering yourself (no config option exists yet);
- If profiles already contain passwords, remove those events from `players/<uuid>.yml` and change the affected passwords.

### 17.3 Wipe guard window and path issues

- The `WIPING` login guard is a fixed 20 s, while a wipe (disconnect wait + big backups + EasyBot scan + two verification rounds) can take longer; once it expires the player can log in and write old data back.
- `extra-files` / `extra-yaml-keys` paths are not constrained to the server root — `../` escapes — and these deletions are **not backed up**, contradicting the "skip on backup failure" promise.
- `whitelist.json` cleanup falls back to name matching, so a reused name can remove someone else's entry.

**Recommendations**

- Watch the verification output after a wipe and rerun with the server stopped if needed;
- Only use trusted paths in `extra-files`, never `..`;
- Back up the whole server, or at least `plugins/PlayerAdminGUI`, before wiping.

### 17.4 Transport and frontend

- The panel speaks plain **HTTP**; token and player data (IP, coordinates, chat) travel unencrypted.
- The token and the last player snapshot (with last IP) sit in `localStorage`, readable by whoever uses a shared machine next.
- All dynamic content goes through `esc()`, and no obvious XSS was found; but there are no CSP or `X-Frame-Options` headers.

### 17.5 Functional and platform limits

- **Folia**: advertised as supported, but `PlayerTracker`'s session map is a plain `HashMap`, which races across region threads; the API reads player state and kicks from the main/global region thread, which can throw on Folia. Validate at small scale first.
- **Databases**: SQLite only; LiteDB, MySQL, H2 are skipped; EasyBot may lock its DB while running.
- **BOT scanning**: matches by file/key name equality, so same-named files can be removed; backups are the safety net.
- **Proxy networks**: a message needs an online player carrier; token changes after `reload` do not apply until a restart.
- **Backups**: `wipe-backup` is never pruned; large servers accumulate disk usage.
- **Performance**: full YAML read on start, full write on stop, and `flushDirty` serialising on the main thread — many profiles cause lag.
- **Engineering**: no unit tests; `build.yml` sits at the repo root instead of `.github/workflows/`, so GitHub Actions never runs it; the `oss.sonatype.org` repository in `pom.xml` was shut down with Sonatype OSS and can slow builds.

---

## 18. Build and development

### 18.1 Build

```bash
# needs JDK 25 and Maven (paper-api 26.4 class files are 69.0, which JDK 21 cannot read)
mvn -B clean package
# output
target/PlayerAdminGUI-1.5.1.jar
```

Dependencies:

- `io.papermc.paper:paper-api:26.4.build.58-alpha` (provided, not bundled; `repo.papermc.io` added to `pom.xml`)
- `sqlite-jdbc 3.46.1.3` (compile, shaded into the jar)

Notes:

- `sqlite-jdbc` is not relocated and `DriverManager` is JVM-global, so another plugin that also shades sqlite can cause driver mix-ups.
- Most of the jar size is SQLite's per-platform native libraries.

### 18.2 Source layout

```text
src/main/java/com/padmin/
├── PlayerAdminPlugin.java     # lifecycle and wiring
├── Settings.java              # config snapshot
├── command/AdminCommand.java  # /padmin
├── gui/                       # 13 chest menus + GuiListener
├── api/                       # ApiServer (JDK HttpServer) + Json
├── data/                      # PlayerStore, PlayerProfileData, EventRecord
├── manager/                   # Bans, Punish, Playtime, DataWipe, EasyBotDetector
├── listener/                  # PlayerTracker, AuthMeUnregisterHook
├── util/                      # Sched (Bukkit/Folia), Lang, Text, Hmac
└── bungee/BungeeSync.java     # cross-server sync
src/main/resources/
├── plugin.yml, config.yml
├── lang/*.yml                 # language packs (zh_cn holds msg.* templates)
└── web/                       # single-file frontend + PWA
```

### 18.3 Suggested next steps

- Filter login commands in `PlayerTracker`'s command logger first.
- Turn HTTP writes into POST with a body, plus rate limiting and an audit trail.
- Release the `WIPING` guard when the wipe completes, and constrain `extra-files` to the server root with backups.
- Add three test sets: wipe path templates, whitelist removal, SQLite table selection.
- Move `build.yml` to `.github/workflows/` and restore CI.

---

## 19. Update check (repository version scan)

### 19.1 What it does

After startup a daemon thread polls the sources listed in `update.sources`, compares the highest parsed version against the running `plugin.yml` version, and when a newer one appears:

1. Prints one console line: `发现新版本 X（当前 Y），来源: URL`, plus a second line telling you to read the repo notes first.
2. Messages online players holding `padmin.manage`.
3. Shows a purple bar at the top of the web panel: `New version available vX (current Y)`, with a "View" link and a close button. Closing it is remembered per version in the browser.
4. Exposes the same result through `/api/update` and the `updateAvailable` / `updateLatest` fields of `/api/status`.

It only notifies. It never downloads, replaces the jar, or touches any data.

### 19.2 When it runs

- First check 30 seconds after startup, then every `interval-minutes` (minimum 5).
- On admin join, if that version has not been announced to this player yet.
- `/padmin reload` restarts the checker, so config edits apply immediately.

### 19.3 The three repositories in practice

| Repo | Usable source | Note |
|---|---|---|
| GitHub | `raw.githubusercontent.com/.../pom.xml`, `plugin.yml` | Enabled by default, returns 200 |
| Gitee | `gitee.com/.../raw/master/pom.xml`, `plugin.yml` | Enabled by default, 302 then serves the file |
| CNB | `cnb.cool/.../-/raw/...` | Returns the web app, not raw source; API needs login — **not usable as a source**, only as a link to open manually |

That is why only the GitHub and Gitee URLs are in the default `sources`. Keeping a CNB entry there would just waste one request per cycle (failures are skipped quietly).

### 19.4 Toggles (web switches or config)

The "Settings and token" page now has an **Update notice** card. Both switches apply immediately, no restart:

- **Update check** — master switch. Off means no polling, no web bar, no join notice; identical to `update.enabled: false`.
- **Join notice** — only controls the in-game message when an admin joins; the web bar still appears. Identical to `update.notify-ops: false`.
- **Check now** — runs a scan immediately and prints the result in the status line (`Up to date (version) · time` or `New version X (current Y)`).

Same thing in `config.yml`:

```yaml
update:
  enabled: true      # master switch
  notify-ops: true   # also tell admins on join
```

API: `/api/setupdate?enabled=1|0&notifyOps=1|0` writes the config and restarts the checker; `/api/update/check` runs a check immediately.

Polling too often gets you rate-limited by GitHub; six hours is plenty. Use 5 only while debugging.

### 19.5 Known limits

- Reads numbers from `pom.xml` / `plugin.yml` only; ignores Releases, tags and commits.
- Comparison is numeric per segment; suffixes such as `-beta` are not ordered semantically (the `beta` part is ignored).
- Servers behind a firewall or proxy may not reach GitHub; Gitee then acts as fallback, and if both fail nothing is shown.

## Appendix A — defaults at a glance

| Item | Value |
|---|---|
| Web URL | `http://<bind>:8720/` |
| Token | `config.yml` → `api.token`; console `/padmin token` |
| Player profiles | `plugins/PlayerAdminGUI/players/<uuid>.yml` |
| Playtime | `plugins/PlayerAdminGUI/playtime.yml` |
| Wipe backups | `plugins/PlayerAdminGUI/wipe-backup/<time>/` |
| Language packs | `plugins/PlayerAdminGUI/lang/<code>.yml` |
| Clients (optional) | `plugins/PlayerAdminGUI/clients/` |

## Appendix B — common wipe result lines

| Message | Meaning |
|---|---|
| `✔ 已删除原版数据文件 N 个` | Vanilla files removed |
| `✘ 找到 N 个原版数据文件，但一个都没删掉` | Locked or insufficient permissions |
| `✔ 已清理其他插件的玩家数据 N 个` | Essentials/CMI/AuthMe folders cleaned |
| `✔ AuthMe 账号已注销` | Login record removed |
| `· AuthMe 中未找到该账号` | Account probably gone already |
| `✔ 已清理 BOT 中该玩家的数据 N 项` | BOT files / YAML keys removed |
| `· 有多个候选表，未自动删除；候选: …` | Set `wipe.bot-database.table` manually |
| `· 不是 SQLite（可能是 LiteDB），已跳过` | Non-SQLite DB left untouched |
| `✘ 仍有 N 个玩家数据文件未能删除` | Residue left; retry with the server stopped |
| `✔ 已复核：未发现残留的玩家数据文件` | Wipe complete |

---

*Written against the PlayerAdminGUI 1.5.1 source and default configuration. If in-game output disagrees, trust the actual build.*
