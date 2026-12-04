# PlayerAdminGUI 1.3.0 · Usage & Build Guide

A single-jar Minecraft player management plugin with a web dashboard and an in-game chest menu. Supports Paper / Purpur / Spigot / Folia 1.21.x. This package does not include the desktop or Android client.

Version changes are kept separately in `更新记录.en.md`; this file covers installation, usage, data wiping, configuration and building.

## 1. Package contents

| File | Description |
|---|---|
| `PlayerAdminGUI-1.3.0.jar` | Drop into `plugins/`; about 14 MB; the SQLite JDBC driver is bundled |
| `源码.zip` | Full Java source, web frontend and six-language packs |
| `使用说明.md` / `使用说明.en.md` | Chinese and English versions of this guide |
| `更新记录.md` / `更新记录.en.md` | Separately maintained changelog |

## 2. Install and open

1. Use **Java 21** and Minecraft 1.21.x.
2. Put `PlayerAdminGUI-1.3.0.jar` into `plugins/`, then start the server normally. Do not hot-load with `/reload`.
3. The console prints the web address and token, for example:

```text
[PlayerAdminGUI] Web panel started: http://192.168.1.10:8720/
[PlayerAdminGUI] Web token: xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx
```

4. Open the address in a browser and enter the token. In game, run `/padmin` to open the chest menu.

The token is regenerated on every start and written to `config.yml` (`api.token`); the old token becomes invalid immediately. Use `/padmin token` to view the current token and `/padmin web` for the address.

The default bind is `0.0.0.0:8720`. For public access, allow the port in the firewall / security group, preferably restrict it to the administrator's fixed IP or use an intranet / VPN. Never share the token.

## 3. Personalization and six languages

Web: after login, open **Settings → Appearance**.

In game: `/padmin` → main menu slot 41, **Appearance**.

Four settings:

- **Display name**: 1–32 characters; used for the web title, web brand and in-game main menu title.
- **Language**: `zh_cn` / `en_us` / `fr_fr` / `ru_ru` / `es_es` / `ar_sa`; short codes `zh` / `en` / `fr` / `ru` / `es` / `ar` also work.
- **Web accent**: must be `#RRGGBB`; used for buttons, nav highlight and input focus.
- **In-game border**: `blue` / `green` / `purple` / `gold` / `red`; used for the chest GUI glass border.

Saving writes `config.yml` and reloads immediately; no manual edit or restart:

```yaml
appearance:
  language: zh_cn
  display-name: "PlayerAdminGUI"
  web-accent: "#8b5cf6"
  gui-accent: blue
```

Language packs live in `plugins/PlayerAdminGUI/lang/` and are shared by web and GUI:

```text
zh_cn.yml  Chinese (built in)
en_us.yml  English
fr_fr.yml  French
ru_ru.yml  Russian
es_es.yml  Spanish
ar_sa.yml  Arabic
```

- Keys are Chinese source phrases; values are translations. The longest phrase wins and `&` color codes are preserved.
- Missing entries fall back to English, so non-Chinese screens do not show Chinese leftovers.
- The web reads the same packs through unauthenticated `GET /api/lang?code=<code>`, so the login page can switch languages before authentication.
- Arabic sets `dir="rtl"` on the web. In game, Arabic shaping depends on the Minecraft client font; some clients show separated letters. That is client font behavior, not a missing translation.
- Player names, notes, ban reasons and chat records are not translated.

## 4. Web dashboard

The player overview refreshes in real time: online state, current session, total playtime, last seen, last IP, join count, ping, level, health and position. Search by name or UUID, and filter to online players.

Click a player to:

- kick, ban, unban
- name-ban or IP-ban
- add a note
- wipe player data
- view recent actions
- set a per-player time limit

The ban center manages name and IP bans, permanent or limited days, with automatic expiry.

The settings page shows web address / port / token, server and plugin information, time-limit status, appearance and wipe settings.

## 5. Time limits

Off by default and does not affect normal players. A time limit only writes a rest state: the player is kicked at the limit and allowed back after the rest. It is **not a ban**.

```text
/padmin playtime on 60 10
```

Kick after 60 continuous minutes, rest for 10. Turning it off clears rest states:

```text
/padmin playtime off
```

Per-player settings override the global rule and still apply when the global rule is off:

```text
/padmin playtime player <player> <minutes> [rest]
/padmin playtime player <player> off
/padmin playtime player <player> global
```

Minutes `0` or `off` = unlimited for that player; rest `0` = follow global; `global` = remove the per-player setting. Data lives in `playtime.yml` and player profiles.

## 6. Data wipe: precise, reversible, optional BOT database cleanup

On the web player detail click **Wipe data** and type the player name to confirm; the console command is `/padmin wipe <player> confirm`.

What is cleaned:

- Vanilla `playerdata / advancements / stats / statistics` and their backups (inventory, experience, ender chest, health / hunger, position, advancements, statistics)
- Main scoreboard scores and team entries
- Whitelist and ban records (including vanilla bans)
- This plugin's profile, notes and action logs
- Optional extra files, YAML keys and console commands

Precision rules:

- Only the selected player's UUID is used; vanilla folders never match by name, so `Steve.dat` is not touched for another player.
- Plugin folders also use UUID by default (`wipe.name-match: false`); even when enabled, a full exact name is required, so `Steve2.yml` does not match.
- Before deletion, files are backed up to `plugins/PlayerAdminGUI/wipe-backup/<time>/`; files whose backup fails are skipped.
- Three verification passes run after deletion; the console prints candidate UUIDs and the backup directory.

### BOT data

Wipe settings has three layers, editable on the web **Settings → Wipe settings** or in the in-game **Wipe settings**:

1. **Plugin-directory BOT**: scans the SimpleBot / SimpleBots folders listed in `wipe.simplebot.folders`; deletes only the player's same-name data files and YAML nodes.
2. **Server-root BOT scan**: auto-detects root folders whose name contains bot (EasyBot / SimpleBot / BotData, etc.); same deletion rule; `.db / .sqlite` databases are skipped by default.
3. **Precise BOT database cleanup**: off by default. When enabled, deletes only this player's binding rows in the selected SQLite table; **the database file is not deleted and other players are untouched**.

Database cleanup rules:

- SQLite only; the file header is checked first. LiteDB and other formats are skipped.
- Table / player column / UUID column can be set on the web or in the in-game **Database table / columns** item. Leave them empty to auto-detect the **single** binding table.
- If multiple candidate tables exist, cleanup stops and lists them; set the exact table / columns before retrying.
- Before deletion, the main database and `-wal / -shm / -journal` are backed up; if backup fails, that database is skipped.
- Deletion uses a prepared statement and a transaction; failures roll back.

EasyBot bindings live mainly in its own `appdata` database, not `plugins/EasyBot`. Root scanning detects the EasyBot folder but does not delete databases by default; if it is SQLite, enable the cleanup above. Only if your EasyBot build provides a console unbind command, fill `wipe.easybot.unbind-commands`; `{player}` / `{uuid}` are supported.

## 7. Commands and permissions

| Command | Purpose |
|---|---|
| `/padmin` | Console help / open the in-game GUI |
| `/padmin web` | Show the web address |
| `/padmin token` | Show the connection token |
| `/padmin info <player>` | View a player profile |
| `/padmin kick <player> [reason]` | Kick a player |
| `/padmin ban <player> [days] [reason]` | Ban a player; 0 or omitted = permanent |
| `/padmin unban <player>` | Remove a name ban |
| `/padmin banip <IP> [days] [reason]` | Ban an IP |
| `/padmin unbanip <IP>` | Remove an IP ban |
| `/padmin playtime on <minutes> [rest]` | Enable the time limit |
| `/padmin playtime off` | Disable and clear rest states |
| `/padmin wipe <player> confirm` | Wipe all player data |
| `/padmin reload` | Reload configuration |

| Permission | Default | Purpose |
|---|---|---|
| `padmin.use` | OP | Commands / in-game GUI / appearance |
| `padmin.manage` | OP | Kick, ban, unban |
| `padmin.wipe` | OP | Wipe player data |
| `padmin.reload` | OP | Reload configuration |
| `padmin.playtime.bypass` | none | Bypass time limits |

## 8. Configuration and data

Plugin data directory: `plugins/PlayerAdminGUI/`.

- `config.yml`: port, token, appearance, wipe rules
- `playtime.yml`: time limits
- `players/<uuid>.yml`: profiles, total playtime, notes, actions
- `lang/*.yml`: six language packs
- `wipe-backup/<time>/`: pre-wipe backups

Main `config.yml` sections:

```yaml
appearance:
  language: zh_cn
  display-name: "PlayerAdminGUI"
  web-accent: "#8b5cf6"
  gui-accent: blue

api:
  enabled: true
  bind: "0.0.0.0"
  port: 8720
  token: ""
  rotate-token-on-start: true

client-download:
  enabled: false

playtime:
  enabled: false
  limit-minutes: 0
  rest-minutes: 10
  check-seconds: 30

wipe:
  vanilla-files: true
  name-match: false
  backup: true
  simplebot:
    auto: true
    scan-root: true
  easybot:
    unbind-commands: []
  bot-database:
    enabled: false
    files: []
    table: ""
    player-column: ""
    uuid-column: ""
```

After changing the port / token, run `/padmin reload` and restart. The web static page is inside the jar; replacing the jar requires a restart. Back up the whole `plugins/PlayerAdminGUI/` and the world folders before upgrading or wiping.

## 9. Building

Build environment: **JDK 21**, Maven 3.9+ (optional).

Maven:

```bash
mvn clean package
```

Output: `target/PlayerAdminGUI-1.3.0.jar`.

Extract `源码.zip` and enter `源码/` first. javac only (requires a local `spigot-api 1.21.1`):

```bash
rm -rf .build && mkdir .build
javac -encoding UTF-8 --release 21 \
  -cp spigot-api-1.21.1-R0.1-SNAPSHOT.jar \
  -d .build $(find src/main/java -name '*.java')
cp -r src/main/resources/* .build/
jar cf PlayerAdminGUI-1.3.0.jar -C .build .
```

`src/main/resources/` must be packed too: `plugin.yml`, `config.yml`, `lang/*.yml`, `web/index.html`. `plugin.yml` `version` must be `1.3.0`.

The SQLite driver is bundled in this jar. If you rebuild and want to keep BOT database cleanup:

1. Download `sqlite-jdbc 3.46.1.3`.
2. Extract it into the class output directory, excluding `META-INF/MANIFEST.MF` so the plugin manifest is not overwritten.
3. Pack `org/sqlite`, `sqlite-jdbc.properties` and the service declaration into the jar.

Language pack format: one key-value per line, Chinese source as key, target language as value:

```yaml
"玩家总览": "Vue d'ensemble"
"设置与令牌": "Paramètres et jeton"
```

- `&` color codes are supported.
- `en_us.yml` is always the fallback; missing target entries show English.
- Do not leave an unescaped `:` in the value; quote the whole line if it contains a colon.
- Rebuild after editing, or place the file in `plugins/PlayerAdminGUI/lang/` and run `/padmin reload`.

This package has no Windows / Android client; the `client-download` feature remains. To enable it, put a self-built client into `plugins/PlayerAdminGUI/clients/` and set `client-download.enabled: true`.

## 10. 1.3.0 fixes and changes

### Six UI languages

- Added `com/padmin/util/Lang.java`: normalized language codes, short-code support, invalid values fall back to Chinese.
- Language packs live in `plugins/PlayerAdminGUI/lang/<code>.yml`; longest phrase wins and color codes are preserved.
- `Text.color / Text.duration / Text.ago` now go through the language layer; GUI titles, item names, lore, chat messages and kick messages share it.
- Player-authored content is never machine-translated.

### Appearance

- `Settings` gained `language / displayName / webAccent / guiAccent`, read from `appearance`.
- Added the in-game appearance GUI, the web appearance panel, and language selectors on the login page and top bar.
- Saving writes `config.yml` and calls `reloadPlugin()`; web and GUI pick it up on the next refresh.
- Arabic web uses RTL; the other languages share the responsive layout.

### Web language API

- Added unauthenticated `GET /api/lang?code=<code>`, returning only phrase mappings and the RTL flag; no token, player data or server information.
- `status` now includes `language / displayName / webAccent / guiAccent`.
- Language codes pass through `Lang.normalize` to avoid path traversal.

### Compile fix

- `AppearanceGui` had a private `reopen()` colliding with `Menu.public reopen()`, causing a compile failure; renamed to `reopenSelf()`.
- Full compilation passes with only the existing deprecation note.

### Wipe and BOT database

- Added optional `wipe.bot-database` (off by default) for precise SQLite row deletion; empty table/columns auto-detect the single candidate table, multiple candidates are skipped and listed.
- Backs up the main database and `-wal/-shm/-journal` first; failures roll back; the database file and other players are not touched.
- LiteDB and other non-SQLite formats are skipped; the optional EasyBot unbind command remains.
- The jar bundles SQLite JDBC 3.46.1.3.

### 1.2.3 precise wipe (retained)

- Candidate UUIDs come only from `target.getUniqueId()`; no derivation from `usercache.json` or offline UUID algorithms.
- Vanilla folders never match by name; plugin folders use UUID by default.
- Backups run before deletion; files whose backup fails are skipped; three verification passes follow.

### 1.2.1 logic fixes (retained)

Player-list name-search index offset, stale snapshot writing the profile back after a wipe, stale snapshot overwriting data on shutdown, action-log concurrency, IP ban reporting success on failure, UUID-only bans showing “not banned”, whitelist GET implicitly adding, missing wipe confirmation, log detail `|` rewriting, offline ban using a null name, cross-server signature affected by default locale, and event dispatch returning to the main thread per player.

## 11. Verification and compatibility

Verification:

- `javac --release 21` passes; `plugin.yml` version is `1.3.0`.
- All six language YAML files parse: `en_us` 394 entries; `fr_fr / ru_ru / es_es / ar_sa` 181 each; `zh_cn` is built in.
- The web script passes `node --check`.
- SQLite test: in table `bindings`, one row was deleted by name / UUID and the other player remained; auto table detection passed; the bundled driver loads.
- No full Paper + EasyBot runtime regression; test on a copied database first.

Compatibility:

- Data formats are unchanged; safe to overwrite-upgrade from 1.2.x.
- Old `config.yml` without an `appearance` section uses defaults; saving once in the GUI / web writes it.
- `/api/whitelist` still requires `add`; `/api/wipe` still requires `confirm=<player name>`.

Known limits:

- In-game Arabic depends on Minecraft client font shaping; some clients show separated letters. Web RTL is unaffected.
- The six packs focus on core UI; some long-tail text in `fr / ru / es / ar` falls back to English.
- `saveConfig()` rewrites `config.yml` through Bukkit YAML; existing comments may be compacted, values are unchanged.
- LiteDB and other non-SQLite databases cannot be cleaned precisely and are skipped.

## 12. Quick troubleshooting

**Web page does not open?** Confirm the server fully started and the console printed “web panel started”; allow port 8720 in the firewall / security group.

**Token error?** The token changes on every start; copy it again with `/padmin token`, without spaces.

**Player kicked at the limit — is that a ban?** No. The time limit writes a rest state and lets the player back after it; bans appear in the ban center.

**Some text is still English after switching language?** Missing target entries fall back to English; add keys in `lang/<code>.yml`.

**BOT binding remains after a wipe?** Check whether the BOT database is SQLite, then enable **Precise BOT database cleanup** and set the correct table / columns; LiteDB is not handled.
