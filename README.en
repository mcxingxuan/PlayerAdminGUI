
# PlayerAdminGUI 1.2.0 · Minecraft Player Management Plugin

- Supports **Paper / Purpur / Spigot / Folia** 1.21.x-26.3.
- Web UI: dark glass + liquid buttons, fully in Chinese.
- Tested on: Paper 1.21.4 (build 232), Java 21.
- All version numbers are unified as **1.2.0**.

Once your server is up, the hard part is rarely building the world — it's day-to-day management: who's online, who should be kicked, who's banned, who should take a break, how to clear a player's data after they leave, and having to dig through the console just to tweak a playtime limit.

PlayerAdminGUI puts all of that into a single JAR.

Drop `PlayerAdminGUI-1.2.0.jar` into your server's `plugins/` folder and start the server; the console prints the web address and the access token. Open the address in a browser and enter the token, and a dark-glass web admin panel appears right in front of you — no panel software to install, no extra database, and no pile of commands to memorize.

### One web page for every player's status

The player overview refreshes in real time: online status, current session time, total playtime, last online, last IP, join count, ping, level, health and position — all at a glance. Search by player name or UUID, or filter to online players only.

Click any player to open the detail page:

- Kick, ban, unban
- Player-name bans, IP bans
- Add notes to record what's going on with that player
- Delete player data
- View recent activity
- Set a per-player playtime limit

The Ban Center manages player bans and IP bans in one place, with permanent bans or a set number of days, lifted automatically on expiry.

### Wiping data is more than deleting one player folder

Deleting player data also handles vanilla `playerdata`, `advancements`, `stats` and their backup files, clears main-scoreboard scores and team entries, syncs the whitelist and ban records, cleans up this plugin's profile, notes and activity logs, and processes SimpleBot / EasyBot binding data and related configuration.

It isn't "looks deleted" — it clears as much as it reasonably can. The operation is irreversible, so a confirmation flow is kept.

### Playtime limits, managed per player

Off by default, so normal players aren't affected.

When needed, you can set a global rule: kick after a certain number of minutes of continuous playtime, and let the player back after resting for a while. At the limit the player sees "This session's playtime limit has been reached. Please come back after resting for N minutes." Logins during the break are refused, and access is allowed automatically once it ends.

The more useful part is **per-player limits**:

- Set custom minutes and rest time for an individual player
- Everyone else keeps following the global rule
- Per-player limits still apply while the global rule is off
- A player can be set to "unlimited"
- Following the global rule can be restored at any time

The player detail page has "Individual playtime limit", and the console works too:

```
/padmin playtime player <player> <minutes|off|global> [rest minutes]
```

Who needs a break and who can keep playing — clear at a glance.

### Clients built right into the jar

1.2.0 no longer depends on external file-sharing. Both the Windows client and the Android client are packaged inside the plugin jar.

After signing in to the web page, open **Settings and Token → Client Download** to download:

- Windows portable EXE: 64-bit Windows 10 / 11, double-click to run, no installation needed
- Android APK: Android 7.0 and later, install following the system prompts after downloading

The first time the download window opens, the plugin extracts the bundled clients to `plugins/PlayerAdminGUI/clients/`; even if you delete them, opening it again re-extracts them. The download endpoints validate the current login token, and files are served directly from your own server — never through Doubao or third-party file-sharing services.

The clients do not store the server address, login token, cookies or connection records. The desktop client uses an in-memory session and a temporary directory cleaned up on exit; the Android client clears WebStorage, cookies, cache and history on both start and exit, so nothing from the previous connection remains after uninstalling.

### A few more details

- Supports Paper / Purpur / Spigot / Folia 1.21.x, Java 21
- Tested on Paper 1.21.4
- Web port defaults to 8720, server IP detected automatically
- Player cap read from `max-players` in `server.properties`
- Web token rotated on every start, so old sessions stop working
- All pages in Chinese, dark glass + purple starry-sky style
- Console and web page share the same data — what you see is live
- Single-JAR delivery, configuration centralized in `config.yml`

### Who it's for

- Server owners who want a handy admin panel
- Friends playing together who need bans, data wipes and timed breaks
- Anyone who doesn't want to install yet another panel application
- Anyone who wants quick access to the admin panel from both desktop and phone
- Anyone who cares where the client download comes from and doesn't want to rely on external file-sharing

---

## Poster copy

**One JAR to run the whole server.**

Player management · bans and unbans · data wipes · playtime · per-player limits

Windows / Android clients built in, ready when you start the server.

PlayerAdminGUI 1.2.0

---

## Community / social-media copy

> 
> One JAR is all you need to manage your server.
> 
> 
> PlayerAdminGUI 1.2.0: web admin panel, player overview, bans and unbans, data wipes, playtime, per-player limits, and Windows / Android clients all bundled inside the jar.
> 
> 
> No extra panel software to install, no client downloads from external file-sharing. Start the server, open the web page, and you're ready to manage your server.
> 
> 
> One JAR to run the whole server.

Official website：https://dazzlingshadow.rth1.xyz/
