# PlayerAdminGUI 1.0.0 · Player Management Center

A Minecraft server player-management tool that fits in a single jar: drop the jar into `plugins/`, start the server, then open the web page in a browser to manage players — or keep using console commands. No separate desktop application and no client-side mod required.

- Supports **Paper / Purpur / Spigot / Folia** 1.21.x, Java 21.
- Web UI: dark glass + liquid buttons, fully in Chinese.
- Tested on: Paper 1.21.4 (build 232), Java 21.
- All version numbers are unified as **1.0.0**.

---

## 1. Installation and Access

1. The server needs **Java 21**; Minecraft Java **1.21.x** is currently supported (Paper / Purpur / Spigot / Folia).
2. Place `PlayerAdminGUI-1.0.0.jar` into the server's `plugins/` folder.
3. Start the server normally (do not hot-reload with `/reload`).
4. The console prints the web address and the access token, for example:

```text
[PlayerAdminGUI] Web admin panel started: http://192.168.1.10:8720/
[PlayerAdminGUI] Web admin token: xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx
```

5. Open the address printed in the console in a browser (the plugin auto-detects the local IPv4 address, e.g. `http://192.168.1.10:8720/`) and enter the token to sign in. On cloud hosts or behind NAT, use the public IP or domain name instead.

By default the token is **regenerated on every start** and written to `api.token` in `plugins/PlayerAdminGUI/config.yml`; the old token becomes invalid immediately. After a server restart the web page reports that the token has changed — enter the new token printed in the console. Type `/padmin token` in the console to view the current token, and `/padmin web` to view the address.

**Remote access warning**: the default listener is `0.0.0.0:8720`. For public use, open port 8720 in the firewall — ideally only for the administrator's fixed IP — or access it over a private network / VPN. Never share the token with anyone who does not need it.

---

## 2. Web Admin Panel

### Player Overview

- Player list: player name, online status, **current session online time**, total online time, last online, ban status, last IP.
- Supports searching by player name / UUID and an "online only" filter.
- Data refreshes automatically every 2 seconds; the web page and console always show the same live data.
- Click a player to open the detail panel on the right: UUID, first join, join count, current session online time, total online time, rest status, last location, level/health, ping, notes, recent activity log.
- Action buttons: **Kick, Ban, Unban, Note, Delete Data**.

### Ban Center

- Player ban list: player, reason, expiry time, unban.
- IP ban list: IP, reason, expiry time, unban.
- "Add ban" can ban a player name or an IP, supports **0 = permanent** or a number of days; bans are lifted automatically on expiry.
- The ban reason is shown to the kicked player; bans can also be lifted manually at any time.

### Settings and Token

- Shows the web address, port and access token, with a copy-token button.
- Server information: server type, Minecraft version, plugin version, online/max players (the limit is read from `max-players` in `server.properties` and updates automatically when the file changes), number of recorded players, total ban count.
- Playtime limit status and a "Change playtime limit" button.
- Usage notes and a console command cheat sheet.

### Deleting Player Data

Click "Delete Data" in the player detail panel and confirm by typing the player name; the following is then cleared:

- Vanilla `playerdata`, `advancements`, `stats` (inventory, experience, advancements, statistics)
- Login plugin data (AuthMe and similar)
- Whitelist and ban records
- This plugin's player profile, notes and activity logs
- **SimpleBot / EasyBot binding data and related configuration entries** (directory names support prefix matching)
- Additional custom files, YAML configuration keys and console commands (see the `wipe` section of config.yml)

This operation cannot be undone; back up first.

---

## 3. Playtime Limit (a rest mechanic, not a ban)

Disabled by **default**, so it never affects players joining.

Enable it in the "Playtime Limit" dialog on the web page or from the console:

```text
/padmin playtime on 60 10
```

Meaning: after 60 minutes of continuous online time the player is kicked automatically and required to rest for 10 minutes:

- When kicked at the limit, the player sees "This session's playtime limit has been reached. Please come back after resting for N minutes."
- Logging in during the rest period is refused and the remaining rest time is displayed.
- Once the rest period ends, the player is allowed in automatically.
- Disabling the limit (`/padmin playtime off`) immediately clears all rest states, so players can join again right away.
- This is a "rest", not a ban; it is not written to the ban list and never displayed as a ban.
- Players with the `padmin.playtime.bypass` permission are exempt.

Settings are stored in `plugins/PlayerAdminGUI/playtime.yml` and take effect immediately when changed in the web UI.

---

## 4. Console Commands

No need to be in-game — type these directly in the console:

| Command | Description |
|---|---|
| `/padmin` | Console help |
| `/padmin web` | Show the web address |
| `/padmin token` | Show the access token |
| `/padmin info <player>` | Show a player's profile |
| `/padmin kick <player> [reason]` | Kick a player |
| `/padmin ban <player> [days] [reason]` | Ban a player; 0 or omitting days = permanent |
| `/padmin unban <player>` | Lift a player ban |
| `/padmin banip <IP> [days] [reason]` | Ban an IP |
| `/padmin unbanip <IP>` | Lift an IP ban |
| `/padmin playtime on <minutes> [rest minutes]` | Enable the playtime limit |
| `/padmin playtime off` | Disable the playtime limit and clear all rests |
| `/padmin wipe <player> confirm` | Delete all data for a player |
| `/padmin reload` | Reload the configuration |

Typing `/padmin` in-game still opens the chest-based management GUI, for administrators who prefer not to use the web page.

---

## 5. Configuration File

Main sections of `plugins/PlayerAdminGUI/config.yml`:

```yaml
api:
  enabled: true          # Whether the web admin panel is enabled
  bind: "0.0.0.0"        # Listen address
  port: 8720             # Web port
  token: ""              # Current token
  rotate-token-on-start: true   # Regenerate the token on every start; set to false when servers in a network share one token

playtime:
  enabled: false         # Unlimited by default
  limit-minutes: 0       # Per-session online limit, 0 = unlimited
  rest-minutes: 10       # Rest minutes
  check-seconds: 30      # Check interval
  kick-message: "&eThis session's playtime limit has been reached. Please come back after resting for {rest} minutes."

wipe:
  easybot:
    auto: true
    folders: ["EasyBot", "EasyBots"]
    yaml-keys:
      - "plugins/EasyBot/bindings.yml#bindings.{player}"
      - "plugins/EasyBot/bindings.yml#bindings.{uuid}"
      - "plugins/EasyBot/config.yml#bind.{player}"
```

After changing the port or token, run `/padmin reload` and restart the server. The web page's static files live inside the jar, so replacing the jar requires a server restart.

---

## 6. Permissions

| Permission | Default | Description |
|---|---|---|
| `padmin.use` | OP | Use admin commands / the in-game GUI |
| `padmin.manage` | OP | Kick, ban, unban, etc. |
| `padmin.wipe` | OP | Delete player data |
| `padmin.reload` | OP | Reload the configuration |
| `padmin.playtime.bypass` | None | Exempt from the playtime limit |

---

## 7. Installing as a Desktop / Mobile App (PWA)

The web page supports PWA, so it can be installed to a desktop or a phone's home screen and run in its own window, full screen, without an address bar.

- **Chrome / Edge (desktop)**: open the page and click the "Install" icon at the right end of the address bar; or open "Settings and Token → Install to Desktop (PWA)" and click "Install to Desktop".
- **Android Chrome**: top-right menu → "Install app" / "Add to Home screen".
- **iPhone / iPad Safari**: Share button at the bottom → "Add to Home Screen".

Installation requirements: browsers require **HTTPS** or **localhost**. When accessing over plain HTTP such as `http://server-ip:8720/`, the install option does not appear, but the web page works fully. To install it on a phone or desktop, put an HTTPS domain in front of the admin panel (Nginx/Caddy reverse proxy to 8720 with a certificate).

The PWA caches the UI and icons, so the page still opens offline and shows the last data snapshot; live player data requires a connection. After replacing the jar and restarting the server, open the page once while online to refresh the cached UI.

---

## 8. Data and Backups

Plugin data directory: `plugins/PlayerAdminGUI/`

- `config.yml`: web port, token, wipe rules
- `playtime.yml`: playtime limit switch and durations
- `players/<uuid>.yml`: player profile, total online time, notes, activity log

Before upgrading or wiping data, back up the entire `plugins/PlayerAdminGUI/` folder and your world folders.

---

## 9. FAQ

**The web page won't open?**
Make sure the server has fully started and the console shows "Web admin panel started", and that port 8720 is open in the firewall; on cloud servers also check the security group.

**It says the token is wrong?**
The server issues a new token on every start, so copy the current token again with `/padmin token`; make sure no spaces are included.

**A player was kicked at the limit — is that a ban?**
No. The playtime limit only records a rest state, and the player is allowed back automatically when the rest ends. Only actual bans appear in the Ban Center.

**The icon changed after moving the jar?**
Only the jar is shipped now, so the old exe icon issue no longer exists. The web UI does not depend on any local program.

---

See the `界面预览/` (UI previews) folder for interface screenshots and the `源码/` (source) folder for the source code.
