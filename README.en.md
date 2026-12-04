# PlayerAdminGUI 1.3.0

## One JAR. Whole-server player management.

PlayerAdminGUI is a player management plugin for Minecraft servers. Drop the jar into `plugins/`, restart the server, and you can open the admin panel in a browser or run `/padmin` in-game to open the chest-menu GUI.

No desktop client. No mod required for players. The web panel and the in-game GUI share the same player data, so it works for a solo owner and for a server with several admins.

Supports **Paper / Purpur / Spigot / Folia 1.21.x** on **Java 21**.

---

## What it does

### Player overview

Online status, current session time, total playtime, last seen, last IP, join count, ping, level, health, and location — all on one page. Search by player name or UUID, or filter to online players only.

From any player profile you can:

- Kick, ban, or unban
- Name-ban or IP-ban
- Add private notes
- Review recent activity
- Set a personal playtime limit
- Delete player data

### Ban center

Player bans and IP bans in one place. Permanent or timed, with automatic expiry.

### Playtime limits

This is not a ban. When a player reaches the session limit, they are kicked and must wait out a rest period before joining again. Supports a global rule plus per-player overrides. A per-player rule still applies when the global rule is disabled.

### Six interface languages

Chinese, English, French, Russian, Spanish, and Arabic. The web panel and in-game GUI share one language pack, and the login page has its own switcher. Arabic switches the web panel to RTL automatically. In-game Arabic depends on the client’s font shaping; some clients may show disconnected letters.

### Personalization

Change the web title, brand name, and in-game main-menu title to your server’s name. Accent color for the web panel and border color for the GUI are also editable. Settings are written back to `config.yml` and reloaded immediately — no manual config editing and no restart.

### Precise player-data wipe

A wipe targets the selected player’s UUID, never a name match. Vanilla player data — inventory, experience, ender chest, health and hunger, position, advancements, and statistics — is removed together. Other players are untouched.

Before deletion, files are backed up to `plugins/PlayerAdminGUI/wipe-backup/<timestamp>/`. Files that fail to back up are skipped. After the wipe, a three-pass verification runs and the console prints the candidate UUID and backup directory.

### BOT data cleanup

- **Plugin-folder bots**: scans SimpleBot-style folders and removes only that player’s same-name data files and YAML nodes.
- **Server-root bots**: detects EasyBot / SimpleBot / BotData folders whose names contain “bot” and applies the same rules.
- **Exact BOT database cleanup**: off by default. When enabled, it deletes only that player’s binding rows from a chosen SQLite table — not the database file, and not other players. If the table or column is left blank, it auto-detects a single binding table; if several candidates exist, it stops and lists them for confirmation.

Database deletion backs up the main file plus `-wal/-shm/-journal`, runs inside a transaction, and rolls back on failure. SQLite only. LiteDB and other formats are skipped rather than edited blindly.

---

## Why it holds up on a long-running server

- **One jar, no extra stack**: no separate web service, database, or client.
- **Hard to misfire**: UUID targeting, pre-delete backup, skip-on-failure, post-delete verification.
- **Recoverable**: backups keep relative paths, so a bad wipe can be restored.
- **Multi-admin friendly**: the web panel works remotely; permissions use `padmin.*`.
- **Owner-controlled**: settings are edited in the web panel or in-game GUI and written back to `config.yml`, so there is no command list to memorize.
- **Six-language UI**: players and admins can work in the language they know.

---

## Installation

1. Run **Java 21** and Minecraft 1.21.x.
2. Put `PlayerAdminGUI-1.3.0.jar` into `plugins/`.
3. Start the server normally. The console prints the web address and access token.
4. Open the address in a browser and enter the token; in-game, run `/padmin`.

The default listener is `0.0.0.0:8720`. For public access, open the port in your firewall or security group, and preferably restrict it to your admin IP or reach it over a private network / VPN. Do not share the token with anyone who should not have admin access.

---

## Technical details

| Item | Detail |
|---|---|
| Plugin version | 1.3.0 |
| Server | Paper / Purpur / Spigot / Folia 1.21.x |
| Java | 21 |
| Client | None; web panel + in-game GUI |
| UI languages | ZH / EN / FR / RU / ES / AR |
| Database cleanup | Optional, SQLite only, off by default |
| Web service | JDK built-in HTTP server, no third-party web framework |
| Driver | SQLite JDBC 3.46.1.3 bundled |

---

## In one line

**Player management, bans, playtime, precise wipes, BOT data cleanup, and six languages — all in one JAR.**
