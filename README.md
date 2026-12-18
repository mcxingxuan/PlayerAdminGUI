# PlayerAdminGUI

## One JAR. Whole-server player management.

PlayerAdminGUI is a player management plugin for Minecraft servers. Drop the jar into `plugins/`, restart the server, and you can open the admin panel in a browser or run `/padmin` in-game to open the chest-menu GUI.

No desktop client. No mod required for players. The web panel and the in-game GUI share the same player data, so it works for a solo owner and for a server with several admins.

Supports the whole Bukkit family on **1.20.4 – 26.4** and **Java 17+**: Paper, Purpur, Spigot, CraftBukkit, Folia (verified), plus Paper forks like Pufferfish, Leaves, Leaf, Gale, Airplane, PandaSpigot and hybrids like Mohist / Arclight / Cardboard.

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

### Update check

The plugin polls your own repository sources on a schedule and compares the published version with the running build. When a newer release exists it prints one console line, messages online admins in game, and shows a dismissible bar in the web panel. It never downloads or replaces the jar — it only tells you there is something to read. Sources live in `update.sources` in `config.yml`, and the latency-tolerant parser accepts either `pom.xml` (`<version>`) or `plugin.yml` (`version:`). Unreachable or HTML sources are skipped silently. Both the check itself and the join notice can be toggled from the settings page, and the page also has a "Check now" button.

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

1. Run **Java 17+** on Minecraft 1.20.4 – 26.4.
2. Put `PlayerAdminGUI-1.4.1.jar` into `plugins/`.
3. Start the server normally. The console prints the web address and access token.
4. Open the address in a browser and enter the token; in-game, run `/padmin`.

The default listener is `0.0.0.0:8720`. For public access, open the port in your firewall or security group, and preferably restrict it to your admin IP or reach it over a private network / VPN. Do not share the token with anyone who should not have admin access.

---

## Technical details

| Item | Detail |
|---|---|
| Plugin version | 1.6.0 |
| Server | Paper / Purpur / Spigot 1.20.4 – 26.4 |
| Java | 17+ |
| Client | None; web panel + in-game GUI |
| UI languages | ZH / EN / FR / RU / ES / AR |
| Database cleanup | Optional, SQLite only, off by default |
| Web service | JDK built-in HTTP server, no third-party web framework |
| Driver | SQLite JDBC 3.46.1.3 bundled |

---

# PlayerAdminGUI

## 一个 JAR，管好整个 Minecraft 服务器

PlayerAdminGUI 是一个面向 Minecraft 服务端的玩家管理插件。把 jar 放进 `plugins/`，重启服务器，就能用浏览器打开管理后台，也可以在游戏内输入 `/padmin` 打开箱子菜单。

它不依赖桌面客户端，也不要求玩家安装 Mod。网页端和游戏内 GUI 共用同一份玩家数据，适合单人服主，也适合有多个管理员的服务器。

支持 Bukkit 系全家桶，版本 **1.20.4 – 26.4**、运行环境 **Java 17+**：Paper、Purpur、Spigot、CraftBukkit、Folia（均已实测），以及 Pufferfish、Leaves、Leaf、Gale、Airplane、PandaSpigot 等 Paper 衍生与 Mohist / Arclight / Cardboard 等混合端。

---

## 它能做什么

### 玩家总览

在线状态、本次在线时长、累计在线、最后在线、最后 IP、进服次数、延迟、等级、生命、位置，一页看完。支持按玩家名或 UUID 搜索，也可以只看在线玩家。

点开任意玩家可以：

- 踢出、封禁、解封
- 玩家名封禁、IP 封禁
- 添加备注
- 查看最近行为
- 设置单独时间限制
- 删除玩家数据

### 封禁中心

玩家封禁和 IP 封禁统一管理，支持永久或指定天数，到期自动解封。

### 时间限制

不是封禁。玩家连续在线达到上限后踢出，进入休息时间，休息结束自动放行。支持全局规则和单玩家单独规则，单独规则优先，全局关闭时仍然生效。

### 六种界面语言

中文、英语、法语、俄语、西班牙语、阿拉伯语。网页端和游戏内 GUI 共用同一套语言包，登录页也能切换。阿拉伯语网页自动 RTL；游戏内阿拉伯语受客户端字体连写能力限制，部分客户端可能显示分离字母。

### 个性化

网页标题、网页品牌名、游戏内主菜单标题可以改成自己的服务器名；网页强调色、GUI 边框色也能改。保存后写入 `config.yml` 并立即重载，不需要手改配置，也不需要重启。

### 更新检查

插件按间隔轮询你自己的仓库地址，把发布版本和当前运行的版本做数字比较。发现更高版本时，控制台打印一行提示、给在线的管理员发一条聊天消息、网页顶栏弹出一条可关闭的提示条。它只负责提醒，不会自动下载或替换 jar。来源在 `config.yml` 的 `update.sources`，`pom.xml` 的 `<version>` 和 `plugin.yml` 的 `version:` 都能解析，连不上或返回网页的来源会被安静跳过。检查本身和进服提示都能在网页设置页开关，页面上还有「立即检查」按钮。

### 精准删档

删档只使用选中玩家的 UUID，不按名字匹配。原版存档里的背包、经验、末影箱、生命饥饿、坐标、进度、统计会一起清理，其他玩家不受影响。

删除前自动备份到 `plugins/PlayerAdminGUI/wipe-backup/<时间>/`，备份失败的文件跳过删除。删完还会做三轮复核，控制台打印候选 UUID 和备份目录。

### BOT 数据也能处理

- **插件目录 BOT**：扫描 SimpleBot 等目录，只删该玩家同名数据文件和 YAML 节点。
- **服务端根目录 BOT**：自动识别 EasyBot / SimpleBot / BotData 等名称含 bot 的文件夹，规则同上。
- **BOT 数据库精确清理**：默认关闭。开启后只删除指定 SQLite 表中该玩家的绑定行，不删数据库文件、不影响其他玩家；表名或列名留空时会自动识别唯一的绑定表，多个候选表会停下来列出表名，确认后再填。

数据库删除前会备份主库和 `-wal/-shm/-journal`，使用事务，失败回滚。只支持 SQLite；LiteDB 等其他格式会跳过，不会硬改。

---

## 为什么适合长期开服

- **一个 jar 就能用**：不需要额外装网页服务、数据库或客户端。
- **不误删**：精准 UUID、删除前备份、失败跳过、删后复核。
- **可回退**：备份保留相对路径，出问题能找回。
- **多管理员友好**：网页后台可以远程使用，权限按 `padmin.*` 分配。
- **服主自己掌控**：设置通过网页或游戏内 GUI 修改，写回 `config.yml`，不需要记一堆命令。
- **六语界面**：玩家和管理员都能用自己熟悉的语言。

---

## 安装

1. 服务端使用 **Java 17+**，Minecraft 1.20.4 – 26.4。
2. 把 `PlayerAdminGUI-1.4.1.jar` 放进 `plugins/`。
3. 正常启动服务器，控制台会打印网页地址和连接令牌。
4. 浏览器打开地址，填入令牌；游戏内输入 `/padmin`。

默认监听 `0.0.0.0:8720`。公网使用请在防火墙或安全组放行端口，最好只允许管理员固定 IP，或者走内网 / VPN。不要把令牌发给无关人员。

---

## 技术信息

| 项目 | 说明 |
|---|---|
| 插件版本 | 1.4.1 |
| 服务端 | Paper / Purpur / Spigot 1.20.4 – 26.4 |
| Java | 17+ |
| 客户端 | 无；网页 + 游戏内 GUI |
| 界面语言 | 中 / 英 / 法 / 俄 / 西 / 阿 |
| 数据库清理 | 可选，仅 SQLite，默认关闭 |
| 网页服务 | JDK 自带 HTTP Server，无第三方 Web 框架 |
| 驱动 | SQLite JDBC 3.46.1.3 已内置 |

---

https://dazzlingshadow.rth1.xyz
