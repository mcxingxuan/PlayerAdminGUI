# PlayerAdminGUI 使用帮助文档

> 适用版本：**1.5.2**（`pom.xml` / `plugin.yml`）
> 适用服务端：**Paper / Purpur / Spigot 1.20.4 – 26.4**（含 1.20.x、1.21.x、26.x 全系列），运行时 **Java 17 及以上**；26.4 与 1.21.1、1.20.4 均已实机验证
> 说明：仓库内 `README.md`、`Explanation.md`、`Explanation.en.md` 已同步为 1.5.2；网页内如仍见到 1.3.0 字样的版本文案，以 `plugin.yml` 的 1.5.2 为准。
>
> `plugin.yml` 的插件描述、命令说明与权限说明为中英双语（中文在前，`|` 后为英文），方便在英文环境下辨认。

---

## 目录

1. [五分钟上手](#一五分钟上手)
2. [功能总览](#二功能总览)
3. [安装、升级与卸载](#三安装升级与卸载)
4. [网页管理端](#四网页管理端)
5. [游戏内管理界面](#五游戏内管理界面)
6. [命令参考](#六命令参考)
7. [权限参考](#七权限参考)
8. [配置文件详解](#八配置文件详解)
9. [删档机制（重点）](#九删档机制重点)
10. [游戏时间限制](#十游戏时间限制)
11. [玩家行为记录](#十一玩家行为记录)
12. [群组服（BungeeCord）同步](#十二群组服bungeecord同步)
13. [多语言与个性化](#十三多语言与个性化)
14. [数据文件、备份与迁移](#十四数据文件备份与迁移)
15. [HTTP 接口](#十五http-接口)
16. [故障排查](#十六故障排查)
17. [安全须知与已知限制](#十七安全须知与已知限制)
18. [构建与二次开发](#十八构建与二次开发)
19. [更新检查（仓库版本扫描）](#十九更新检查仓库版本扫描)

---

## 一、五分钟上手

1. 服务端确认使用 **Java 17 及以上**、Minecraft **1.20.4 – 26.4**（Paper / Purpur / Spigot 均可）。
2. 把 `PlayerAdminGUI-1.5.2.jar` 放入服务端 `plugins/` 目录。
3. 正常启动服务器（**不要用 `/reload` 热载插件**）。
4. 控制台会输出两行关键信息：

   ```text
   [PlayerAdminGUI] 网页管理端已启动: http://192.168.1.10:8720/
   [PlayerAdminGUI] 网页管理令牌: xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx
   ```

5. 浏览器打开上面的地址，在登录页填入令牌；游戏内输入 `/padmin` 打开箱子菜单。
6. 首次进入建议先做三件事：
   - 在「设置与令牌 → 个性化设置」里改成自己的服务器名与配色；
   - 在「设置与令牌 → 删档设置」里确认「删除前备份」处于开启状态；
   - 如果装了 AuthMe，先阅读[第九节](#九删档机制重点)与[第十七节](#十七安全须知与已知限制)中关于命令日志的提醒。

> 默认监听 `0.0.0.0:8720`，**每次启动都会重新生成令牌**，旧网页会话会立即失效。公网使用务必先看[第十七节](#十七安全须知与已知限制)。

---

## 二、功能总览

| 能力 | 网页端 | 游戏内 GUI | 控制台命令 |
|---|---|---|---|
| 玩家总览 / 搜索 / 筛选在线 | ✅ | ✅ | `/padmin info` |
| 玩家详情（等级、血量、延迟、坐标、IP、动态） | ✅ | ✅ | ✅（部分） |
| 踢出 / 封禁 / 解封 / 名称封禁 | ✅ | ✅ | ✅ |
| IP 封禁 / 解封、到期自动解除 | ✅ | ✅（封禁页） | ✅ |
| 白名单增删 | 接口可用，界面无入口 | ✅ | ✅ |
| 游戏时间限制（全局 + 单玩家） | ✅ | ✅ | ✅ |
| 精准删档（含原版 / 插件 / BOT / 数据库） | ✅ | ✅ | ✅ |
| 行为日志（聊天、命令、方块、死亡、成就、换世界） | ✅ | ✅ | — |
| 六种界面语言、RTL | ✅ | ✅ | — |
| 个性化（标题、品牌名、强调色、边框色） | ✅ | ✅ | — |
| 跨服封禁/踢出/删档同步 | 配置项 | — | — |

设计取向：**一个 jar、无桌面客户端、无第三方 Web 框架、无外部数据库**。网页端与游戏内 GUI 读写同一份玩家档案。

---

## 三、安装、升级与卸载

### 3.1 环境要求

| 项目 | 要求 |
|---|---|
| 服务端 | Bukkit 系全家桶 **1.20.4 – 26.4**：Paper、Purpur、Spigot、CraftBukkit、Folia，以及 Pufferfish、Leaves、Leaf、Gale、Airplane、PandaSpigot 等 Paper 衍生；`api-version: '1.20'`，`folia-supported: true` |
| Java | **17 及以上**（编译 `release=17`，字节码 61，17/21/25 均可运行） |
| 可选依赖 | AuthMe（`softdepend`，装了就自动接入 `/unregister` 联动） |
| 端口 | 默认 TCP `8720`（`api.port`） |
| 磁盘 | 插件本体约十几 MB（内含 SQLite JDBC 与各平台原生库）；另需预留 `wipe-backup` 空间 |

#### 3.1.1 平台兼容矩阵

| 平台 | 状态 | 说明 |
|---|---|---|
| Paper 1.20.4 / 1.21.1 / 26.4 | 已实测 | 三个版本均正常加载，接口返回对应 `minecraft` 版本 |
| Purpur 1.21.1 | 已实测 | 正常加载，TPS 取自 Purpur 的 `getTPS` |
| Folia 1.21.11 | 已实测 | `folia-supported: true`，调度全部走 `GlobalRegionScheduler` / `AsyncScheduler` / `EntityScheduler`，踢人走玩家区域线程 |
| Spigot / CraftBukkit 1.20.4 | 已实测 | 用 BuildTools 同源构建，正常加载；无 `getTPS` 时 TPS 走降级值 |
| Pufferfish / Leaves / Leaf / Gale / Airplane / PandaSpigot | 理论兼容 | 均为 Paper 衍生，继承同一套 Bukkit/Paper API，插件未绑定任何平台专有方法 |
| Mohist / Arclight / Cardboard（Forge/Fabric 混合端） | 理论兼容 | 只调用 Bukkit API，不做 NMS 反射；混合端插件层由服务端实现，通常可加载 |
| BungeeCord / Waterfall / Velocity | 不适用 | 本插件是**服务端插件**，不安装在代理端；代理与子服的联动由 `BungeeSync` 的 plugin message 完成 |
| Geyser / Floodgate（基岩桥接） | 间接可用 | 基岩玩家最终落在 Java 服务端，插件按 Java 玩家处理 |

> 所有平台共用**同一个 jar**，不需要按端分别打包。

### 3.2 安装步骤

1. 关闭服务器（或至少确认没有其他进程占用 `plugins/PlayerAdminGUI`）。
2. 将 jar 放入 `plugins/`。
3. 启动服务器，等待控制台打印网页地址与令牌。
4. 浏览器访问 `http://<服务器IP>:8720/`，输入令牌。
5. 按需在 `config.yml` 调整配置，执行 `/padmin reload`（端口、监听地址变更需要重启）。

### 3.3 升级

1. 停服。
2. 备份整个 `plugins/PlayerAdminGUI/` 目录（含 `config.yml`、`players/`、`playtime.yml`、`wipe-backup/`）。
3. 替换 jar。
4. 启动后检查控制台是否有配置项告警；新版本可能新增配置键，旧 `config.yml` 中缺失的键会使用代码内默认值。

> 升级不会自动迁移 `config.yml` 的结构；如遇行为异常，可先备份旧配置，删除 `config.yml` 让插件重新生成，再逐项对照[第八节](#八配置文件详解)迁移自定义项。

### 3.4 卸载

1. 停服。
2. 删除 `plugins/PlayerAdminGUI-1.5.2.jar`。
3. 如不再需要数据，删除 `plugins/PlayerAdminGUI/`；否则保留该目录以便以后恢复。
4. 插件不会改动服务端 jar；但删档功能会改动 `whitelist.json`、`banned-players.json`、`banned-ips.json` 与各世界 `playerdata`，卸载前请确认这些数据的状态符合预期。

---

## 四、网页管理端

### 4.1 登录与令牌

- 令牌来源优先级：`config.yml` 的 `api.token`；为空时插件自动生成并写回。
- `api.rotate-token-on-start: true`（默认）时，**每次启动都会生成新令牌**并打印到控制台，旧令牌立即失效。
- 游戏内 `/padmin token`、控制台 `/padmin token` 可再次查看（需要 `padmin.manage`）。
- 网页端把令牌保存在浏览器 `localStorage`，刷新页面免登录；点击「退出」会清除。
- 令牌错误或服务端重启后，网页会提示「服务器已重启，令牌已更新」并退回登录页。

### 4.2 页面结构

网页端只有三个一级页面：

1. **玩家总览**：搜索框（玩家名 / UUID 前缀）、「只看在线」开关、玩家列表（玩家、状态、本次在线、累计在线、最后在线、封禁状态、最后 IP）。点击任意玩家进入右侧详情面板。
2. **封禁中心**：玩家封禁与 IP 封禁两张表，显示原因、创建时间、到期时间；支持新增（可切换玩家名/IP 两种目标）、解除；到期由服务端每分钟自动清理。
3. **设置与令牌**：连接信息、服务端信息、时间限制、个性化设置、删档设置、更新提示、使用说明。

### 4.3 玩家详情可执行的操作

| 操作 | 说明 |
|---|---|
| 踢出 | 需玩家在线；可填原因 |
| 封禁 / 解封 | 支持永久或指定天数（0 = 永久，最大 36500 天） |
| 备注 | 最多 200 字符，保存在玩家档案 |
| 时间限制 | 单独限制分钟数 / 休息分钟，或恢复跟随全局 |
| 删除数据 | 必须输入玩家名二次确认，走完整删档流程 |
| 最近动态 | 展示该玩家最近的行为记录（默认 30 条，可调） |

> 网页详情面板**没有**白名单切换与 IP 封禁按钮：IP 封禁在「封禁中心」新增时把目标类型切换为 IP；白名单目前只能通过控制台命令、游戏内 GUI 或 HTTP 接口操作。

### 4.4 离线模式

网页是 PWA，Service Worker 会缓存页面外壳；`/api/` 请求**从不缓存**。断网时仍可打开界面，并显示 `localStorage` 中上一次的状态快照（玩家列表、在线人数等），但不能执行任何写操作。

### 4.5 访问方式建议

- 本机使用：`http://127.0.0.1:8720/`。
- 局域网使用：放行防火墙 `8720`，只允许管理员网段。
- 公网使用：**不要直接把 8720 暴露到公网**。推荐 Nginx / Caddy 反向代理 + HTTPS，并限制来源 IP；或通过 SSH 隧道 / VPN 访问。原因见[第十七节](#十七安全须知与已知限制)。

---

## 五、游戏内管理界面

### 5.1 打开方式

- 玩家执行 `/padmin`（无参数）打开 54 格主菜单，需要权限 `padmin.use`。
- 控制台执行 `/padmin` 只打印命令帮助。
- 别名：`/pgui`、`/pmgr`、`/pmanage`。

### 5.2 主菜单结构（54 格）

| 槽位 | 入口 | 说明 |
|---|---|---|
| 4 | 服务器概况 | 在线人数、TPS、内存、档案数、封禁数、白名单数 |
| 19 | 在线玩家 | 只列出在线玩家 |
| 20 | 全部玩家 | 含离线玩家，按最近活跃排序 |
| 21 | 封禁管理 | 玩家封禁 + IP 封禁列表 |
| 22 | 白名单 | 白名单查看与增删 |
| 23 | 玩家动态 | 全服最近行为记录 |
| 24 | 搜索玩家 | 聊天栏输入名字搜索 |
| 40 | 删档设置 | 原版/备份/精准模式/BOT/数据库等开关（需 `padmin.wipe`） |
| 41 | 个性化设置 | 显示名、语言、强调色、边框色 |
| 45 | 关闭 | 关闭界面 |
| 49 | 使用说明 | 简要操作提示 |
| 53 | 重载配置 | 等价 `/padmin reload`（需 `padmin.reload`） |

### 5.3 玩家详情页（54 格）

| 槽位 | 操作 | 备注 |
|---|---|---|
| 9 | 传送 | 仅在线玩家 |
| 10 | 踢出 | 需 `padmin.manage` |
| 11 | 封禁 | 进入原因/时长选择 |
| 12 | 解除封禁 | 未封禁时置灰 |
| 13 | 白名单切换 | — |
| 14 | OP 切换 | 需 `padmin.manage` |
| 15 | 游戏模式切换 | 循环切换 |
| 16 | 清空背包 | 清背包/装备/末影箱，保留经验与进度 |
| 17 | 删除数据 | 需 `padmin.wipe`，进入确认页后点确认（不可恢复） |
| 27 | 最近动态 | 该玩家行为记录 |
| 28 | 备注 | 聊天栏输入（内容只在网页端查看） |
| 36 | 刷新 | 重新读取 |
| 45 | 返回 | — |

### 5.4 聊天栏输入

封禁原因、封禁天数、搜索关键词、备注等需要文本的步骤会关闭背包并提示在聊天栏输入；输入 `cancel` 可取消。输入内容不会进入行为日志（插件会先行拦截）。

---

## 六、命令参考

主命令 `/padmin`，别名 `pgui`、`pmgr`、`pmanage`。命令本身受 `padmin.use` 限制，控制台不受限。

| 命令 | 说明 | 所需权限 |
|---|---|---|
| `/padmin` | 游戏内打开主菜单；控制台打印帮助 | `padmin.use` |
| `/padmin info <玩家>` | 查看玩家档案（名称、UUID、状态、累计在线、首次加入、最后在线、封禁、白名单） | `padmin.use` |
| `/padmin kick <玩家> [原因]` | 踢出在线玩家 | `padmin.manage` |
| `/padmin ban <玩家> [天数] [原因]` | 封禁；天数 `0` 或省略 = 永久 | `padmin.manage` |
| `/padmin unban <玩家>` | 解除封禁（同时清名称与 UUID 记录） | `padmin.manage` |
| `/padmin banip <IP> [天数] [原因]` | IP 封禁 | `padmin.manage` |
| `/padmin unbanip <IP>` | 解除 IP 封禁 | `padmin.manage` |
| `/padmin whitelist <add\|remove> <玩家>` | 白名单增删（`/padmin wl` 同义） | `padmin.manage` |
| `/padmin playtime` | 查看当前时间限制状态与用法 | `padmin.manage` |
| `/padmin playtime on <分钟> [休息分钟]` | 启用全局时间限制 | `padmin.manage` |
| `/padmin playtime off` | 关闭全局限制，并清除「跟随全局」玩家的休息状态 | `padmin.manage` |
| `/padmin playtime player <玩家> <分钟\|off\|global> [休息分钟]` | 单玩家规则；`off` = 单独不限，`global` = 恢复跟随全局 | `padmin.manage` |
| `/padmin wipe <玩家> confirm` | 彻底删除玩家数据，必须带 `confirm` | `padmin.wipe` |
| `/padmin reload` | 重载 `config.yml` 与语言包 | `padmin.reload` |
| `/padmin web` | 显示网页管理地址 | `padmin.manage` |
| `/padmin token` | 显示当前连接令牌 | `padmin.manage` |

补充说明：

- `/padmin playtime` 也可写作 `/padmin time`。
- `/padmin reload` 会重载令牌、语言、时间限制等配置；**不会重启 HTTP 服务**，修改 `api.port` / `api.bind` 仍需重启服务器。
- 所有封禁天数上限为 36500 天；理由会写入服务端封禁列表。
- `/padmin wipe` 在控制台执行同样需要 `padmin.wipe`（控制台默认拥有全部权限）。

---

## 七、权限参考

| 权限 | 默认 | 作用 |
|---|---|---|
| `padmin.use` | op | 使用 `/padmin`、打开游戏内 GUI、查看玩家档案 |
| `padmin.manage` | op | 踢出、封禁、解封、IP 封禁、白名单、时间限制、查看网页地址与令牌 |
| `padmin.wipe` | op | 删档与修改删档设置 |
| `padmin.reload` | op | 重载配置 |
| `padmin.playtime.bypass` | **false** | 不受游戏时间限制；必须**显式授予**，OP 不会自动豁免 |

建议：

- 给普通管理员 `padmin.use` + `padmin.manage`，不要给 `padmin.wipe`。
- `padmin.wipe` 只给服主本人；删档不可撤销（有备份但需人工恢复）。
- 网页端目前是**单令牌模型**，没有按人权限；能拿到令牌的人等价于拥有上述全部权限（详见第十七节）。

---

## 八、配置文件详解

配置文件位置：`plugins/PlayerAdminGUI/config.yml`。修改后优先用 `/padmin reload`；涉及 `api.port`、`api.bind`、`bungeecord.*` 的改动建议重启。

### 8.1 `settings`

| 键 | 默认 | 说明 |
|---|---|---|
| `prefix` | `&8[&6玩家管理&8] &r` | 聊天提示前缀，支持 `&` 颜色代码 |
| `max-events-per-player` | `120` | 每个玩家保留的行为记录条数，超出丢弃最旧；代码下限 10 |
| `autosave-minutes` | `3` | 脏档案自动落盘间隔，下限 1 |
| `debug` | `false` | 输出跨服消息等调试日志 |

### 8.2 `appearance`

| 键 | 默认 | 说明 |
|---|---|---|
| `language` | `zh_cn` | `zh_cn` / `en_us` / `fr_fr` / `ru_ru` / `es_es` / `ar_sa`；也接受 `zh/en/fr/ru/es/ar` |
| `display-name` | `PlayerAdminGUI` | 网页标题/品牌名、游戏内主菜单标题；1–32 字符 |
| `web-accent` | `#8b5cf6` | 原版主题的强调色，必须 `#RRGGBB`；浅色主题在网页端一键切换 |
| `gui-accent` | `blue` | 游戏内边框色：`blue/green/purple/gold/red` |

### 8.3 `log`

| 键 | 默认 | 记录内容 |
|---|---|---|
| `chat` | `true` | 玩家聊天（100 字符内） |
| `commands` | `true` | 玩家执行的命令（**注意登录类命令会包含密码，见第十七节**） |
| `blocks` | `true` | 破坏/放置方块（方块类型 + 世界坐标） |
| `deaths` | `true` | 玩家死亡与死因 |
| `advancements` | `true` | 达成成就（`recipes/` 配方进度不记录） |
| `world-change` | `true` | 切换世界 |

关掉对应项可降低日志量与磁盘写入。

### 8.4 `wipe`

| 键 | 默认 | 说明 |
|---|---|---|
| `vanilla-files` | `true` | 删除原版 `playerdata`、`advancements`、`stats` 等 |
| `name-match` | `false` | 插件数据目录是否允许按**完整玩家名**匹配；`false` = 只认 UUID。原版目录永远只认 UUID |
| `backup` | `true` | 删除前备份到 `plugins/PlayerAdminGUI/wipe-backup/<时间>/`；备份失败的文件跳过删除 |
| `whitelist` | `true` | 从白名单移除并同步 `whitelist.json` |
| `unban` | `true` | 从插件封禁、原版名称封禁、记录的最后 IP 封禁中移除 |
| `authme` | `true` | 调用 AuthMe API 注销账号；失败则执行 `authme unregister` |
| `on-player-unregister` | `true` | 玩家在 AuthMe 中自助 `/unregister` 成功后，自动执行同一套删档 |
| `login-commands` | `[]` | 其他登录插件（nLogin / LibreLogin 等）的注销命令，支持占位符 |
| `simplebot.auto` | `true` | 扫描 `plugins/` 下 SimpleBot 类目录 |
| `simplebot.scan-root` | `true` | 扫描服务端根目录中名称含 `bot` 的文件夹（EasyBot / SimpleBot / BotData 等） |
| `simplebot.folders` | `["SimpleBot","SimpleBots"]` | 插件目录名前缀匹配列表 |
| `simplebot.files` | `[]` | 额外整份删除的数据文件模板（**不要填全员共用的 `bots.yml`**） |
| `easybot.unbind-commands` | `[]` | EasyBot 控制台解绑命令，`{player}` 会被替换；留空 = 不解绑 |
| `easybot.auto-detect` | `true` | 自动识别 EasyBot 安装目录、版本、数据库类型 |
| `easybot.auto-delete` | **`true`** | 识别到 EasyBot 后，自动删除 SQLite `Player` 表中该玩家行（外键级联清绑定） |
| `easybot.path` | `""` | 可选 EasyBot 数据目录；留空自动扫描根目录与 `plugins/` |
| `bot-database.enabled` | `false` | 通用 BOT SQLite 精确删行（实验性） |
| `bot-database.files` | `[]` | 相对服务器根目录的库文件，支持 `*` 后缀通配，如 `EasyBot/appdata/*.db` |
| `bot-database.table` | `""` | 表名；留空自动识别唯一候选表 |
| `bot-database.player-column` | `""` | 玩家名列 |
| `bot-database.uuid-column` | `""` | UUID 列 |
| `extra-files` | `[]` | 额外整份删除的文件，相对服务器根目录，支持 `{player}`、`{uuid}` |
| `extra-yaml-keys` | `[]` | 额外删除的 YAML 键，格式 `文件路径#配置路径`，如 `plugins/SimpleBot/bots.yml#bots.{player}` |
| `extra-commands` | `[]` | 删档完成后以控制台身份执行的命令，支持占位符 |

> **注意**：`easybot.auto-delete` 默认为 `true`。如果你不想让插件自动改 EasyBot 数据库，务必手动改为 `false`；`bot-database.enabled` 才是默认关闭的通用数据库清理。

### 8.5 `bungeecord`

| 键 | 默认 | 说明 |
|---|---|---|
| `enabled` | `false` | 是否启用跨服同步（插件装在**子服**，不要装进代理） |
| `server-name` | `""` | 本服唯一标识；留空用 `server-<端口>` |
| `sync-ban` | `true` | 同步封禁/解封 |
| `sync-kick` | `true` | 同步踢出 |
| `sync-wipe` | `false` | 同步删档（会在所有子服删同一玩家数据，谨慎开启） |

### 8.6 `playtime`

| 键 | 默认 | 说明 |
|---|---|---|
| `enabled` | `false` | 是否启用全局时间限制 |
| `limit-minutes` | `0` | 连续在线上限；`0` 视为不限制 |
| `rest-minutes` | `10` | 达到上限后的休息分钟（下限 1） |
| `check-seconds` | `5` | 检查间隔，实际被限制在 5–10 秒 |
| `kick-message` | `&e本次游戏时间已到上限…` | 支持 `{rest}`、`{limit}`、`{player}` |

> 网页端与 GUI 修改时间限制时写入的是 `plugins/PlayerAdminGUI/playtime.yml`，不是 `config.yml`；`playtime.yml` 优先级更高。

### 8.7 `api`

| 键 | 默认 | 说明 |
|---|---|---|
| `enabled` | `true` | 是否启动网页管理端 |
| `bind` | `0.0.0.0` | 监听地址；仅本机使用建议改 `127.0.0.1` |
| `port` | `8720` | 监听端口 |
| `token` | `""` | 连接令牌；空则自动生成 |
| `rotate-token-on-start` | `true` | 每次启动换令牌；群组服需设为 `false` 并统一各服 `token` |

### 8.8 `update`

| 键 | 默认 | 说明 |
|---|---|---|
| `enabled` | `true` | 更新检查总开关 |
| `interval-minutes` | `360` | 检查间隔（分钟），小于 5 按 5 处理 |
| `notify-ops` | `true` | 管理员进服时再提示一次（每个版本、每人只提示一次） |
| `sources` | 见下 | 版本号来源地址列表，按顺序请求，取解析到的最高版本 |

默认来源只有一条 GitHub 的 `pom.xml`：

```yaml
update:
  enabled: true
  interval-minutes: 360
  notify-ops: true
  sources:
  - https://raw.githubusercontent.com/mcxingxuan/PlayerAdminGUI/main/pom.xml
```

解析规则：先按 `pom.xml` 的 `<version>`，再按 `plugin.yml` 的 `version:`；只做数字逐段比较，`1.5.2` > `1.5.2`，`1.5.2` > `1.5.9`。任一来源超时、返回网页、解析不出数字都会被静默跳过，不影响其余来源。

---

## 九、删档机制（重点）

### 9.1 设计原则

- **UUID 优先**：候选 UUID 只有当前选中的玩家，不再从 `usercache.json` 推测历史同名账号。
- **先备份再删**：默认把待删文件复制到 `plugins/PlayerAdminGUI/wipe-backup/<yyyyMMdd-HHmmss>/`，保留相对服务器根目录的路径；备份失败的文件跳过。
- **失败不硬来**：数据库不是 SQLite、不是预期表、备份失败、文件被占用，都会跳过并在结果里说明。
- **删后复核**：清理完成后统计残留文件，必要时再清理两轮。

### 9.2 执行流程

1. 解析目标玩家，确定 UUID（必要时从 `usercache.json` 只读取名字，不扩展 UUID）。
2. 标记该 UUID 为"删档中"，20 秒内拒绝其登录（防止旧数据被重新加载）。
3. 若玩家在线：先 `saveData()`，再强制踢出。
4. 按配置从白名单移除（API + 直接改 `whitelist.json` + `reloadWhitelist`）。
5. 按配置解封：插件封禁、原版名称封禁、该玩家最后 IP 的封禁。
6. 清理主记分板分数与队伍条目。
7. 异步执行：创建备份目录（失败则**中止删除**）。
8. 等待在线玩家真正退出并写盘（最多约 3 秒 + 1 秒缓冲）。
9. 清理原版数据文件（见 9.3）。
10. 清理其他插件的玩家数据目录（见 9.3）。
11. 调用 AuthMe 注销（API 优先，失败回退命令）。
12. 清理 BOT 目录中的同名文件与 YAML 节点（见 9.4）。
13. 按配置精确清理 BOT SQLite 数据库（见 9.5）。
14. 识别并处理 EasyBot（见 9.6）。
15. 执行 `extra-files`、`extra-yaml-keys`、`login-commands`、`easybot.unbind-commands`、`extra-commands`。
16. **二次清理**，兜住退出过程中迟到的写盘。
17. **三次复核**：统计残留，最多再清理 2 轮（每轮间隔 1 秒）。
18. 以控制台执行剩余命令、删除本插件档案、按需广播跨服删档、回调结果。

结果会以逐条步骤返回网页/GUI/控制台，控制台同时打印一份去色日志。

### 9.3 清理范围

| 范围 | 位置 | 匹配方式 |
|---|---|---|
| 原版玩家数据 | 各世界 `playerdata/`、`players/` | UUID（带/不带连字符），覆盖 `.dat`、`.dat_old` 等后缀 |
| 进度 | 各世界 `advancements/` | UUID |
| 统计 | 各世界 `stats/`、`statistics/` | UUID |
| 常见插件 | `plugins/Essentials/userdata`、`plugins/CMI/playerdata`、`plugins/AuthMe/playerdata`、`plugins/PerWorldInventory/playerdata` | 递归扫描 `plugins` 下 `playerdata`/`userdata`/`players` 目录（深度 ≤ 4）；是否允许按名字由 `wipe.name-match` 控制 |
| 本插件档案 | `plugins/PlayerAdminGUI/players/<uuid>.yml` | UUID，走 `PlayerStore` 写队列删除，避免旧快照把档案"复活" |
| 白名单 | `whitelist.json` | UUID + 玩家名兜底 |
| 封禁 | `banned-players.json`、`banned-ips.json`、插件封禁 | UUID / 名称 / 最后 IP |
| 记分板 | 主记分板 | 玩家名 |
| AuthMe | AuthMe API / `authme unregister` | 玩家名 |

世界目录来源：`Bukkit.getWorlds()` 的世界文件夹，以及世界容器下任意含 `playerdata/` 子目录的文件夹。

### 9.4 BOT 目录清理

扫描目标：

1. `plugins/` 下名称以 `simplebot.folders` 前缀开头的目录；
2. `simplebot.scan-root: true` 时，服务端根目录下名称含 `bot` 的文件夹（EasyBot、SimpleBot、BotData 等）。

规则：

- 递归深度 ≤ 6；跳过 `.git`、`node_modules`、`logs`、`cache`、`backup`、`jre`、`lib`、`temp` 等目录。
- **数据库文件一律跳过**（`.db`、`.sqlite`、`.sqlite3`、`.mv.db`、`.h2.db`、`-wal/-shm/-journal`、`.mdb`、`.ldb`），避免整库损坏。
- 只删文件名（去扩展名）等于玩家名、UUID（带/不带连字符）的数据文件，且扩展名限于 `.yml/.yaml/.json/.dat/.txt/.properties/.toml/.conf/.cfg`。
- 保护名单 `config/settings/data/messages/cache/plugin/storage/database/main/default/bot/bots/player/players/user/users/bans/whitelist/ops/usercache/server/bukkit/spigot/paper/start/stop/run` 不会被整份删除。
- 对所有 YAML 文件，尝试删除这些键：`<玩家名>`、`bots.<玩家名>`、`players.<玩家名>`、`data.<玩家名>`、`bot.<玩家名>`、`bind.<玩家名>`、`binds.<玩家名>`、`binding.<玩家名>`、`bindings.<玩家名>`、`link.<玩家名>`、`links.<玩家名>`、`users.<玩家名>`。
- 文件大于 4 MB 的 YAML 直接跳过，避免误伤大配置。

### 9.5 BOT SQLite 精确删行（通用，默认关闭）

开启 `wipe.bot-database.enabled` 后：

1. 先校验文件头必须是 `SQLite format 3`，LiteDB 等格式跳过。
2. 备份主库及 `-wal/-shm/-journal`；任一备份失败则跳过该库。
3. 选表：
   - 填了 `table` → 只在该表中删；表不存在则报错并列出可用表。
   - 没填 → 自动寻找"含玩家名列或 UUID 列"的表；只有唯一候选才继续，多个候选会停下来列出表名。
4. 删行 SQL：`DELETE FROM "表" WHERE "玩家列" COLLATE NOCASE = ? OR "UUID列" = ?`，使用 PreparedStatement，表名/列名双引号转义。
5. 事务执行，失败回滚；设置 `busy_timeout=3000ms`。

### 9.6 EasyBot（易栈）识别与清理

识别范围：

- `wipe.easybot.path` 指定目录（支持相对服务器根目录或绝对路径）；
- 服务器根目录与 `plugins/` 下名称含 `easybot` / `easy-bot` 的目录。

版本来源依次为：目录名、上级目录名、同目录/服务器根目录发行包名、`version` 文件、配置或日志中的显式版本；不读取程序集内部依赖版本，避免把 .NET 依赖版本误认成 EasyBot。

清理规则：

- 只认 EasyBot 的 `Player` 表，**不回退到通用选表**（避免误删含 `Name/Uuid` 的 `SocialAccount` 等共享表）。
- 打开 `PRAGMA foreign_keys = ON`，删除 `Player` 行后 `PlayerSocialAccount` / `PlayerServerInfo` 随外键级联清理。
- 玩家名列 `Name`、UUID 列 `Uuid`；UUID 同时匹配带连字符与不带连字符两种写法。
- 只支持 SQLite；LiteDB（`.ldb`）跳过。
- 删除前备份主库与 sidecar 文件；`busy_timeout=5000ms`，EasyBot 运行中锁库时可能失败并跳过。
- `easybot.auto-delete: false` 时只识别版本与数据库类型，不改数据。

### 9.7 恢复被删数据

1. **停服**，避免服务端继续写盘。
2. 打开 `plugins/PlayerAdminGUI/wipe-backup/`，找到对应时间戳目录。
3. 备份目录内的路径与服务器根目录一致，例如：

   ```text
   wipe-backup/20261208-120000/world/playerdata/<uuid>.dat
   wipe-backup/20261208-120000/plugins/Essentials/userdata/<uuid>.yml
   ```

4. 按相同相对路径复制回服务器根目录。
5. 数据库文件需要连同 `-wal/-shm/-journal` 一起恢复；恢复前先确认服务端与 BOT 程序都已停止。
6. 若玩家档案已被删除，`plugins/PlayerAdminGUI/players/<uuid>.yml` 也可以从备份中恢复（如果它在备份范围内）；否则玩家下次进服会重新建档。

> `extra-files` 与 `extra-yaml-keys` 的删除**不经过备份流程**，这两类数据无法从 `wipe-backup` 找回，使用前请自行备份。

### 9.8 删档注意事项

- 删档不可撤销；先在测试服演练。
- 20 秒登录保护窗是固定值；数据库较大、备份较慢时可能先于删除完成而解除，存在"玩家重新登录把旧数据写回"的竞态。删档后建议观察控制台的复核结果，必要时再执行一次。
- `whitelist.json` 的兜底清理会按玩家名匹配；名字被复用时可能误删他人白名单条目。
- BOT 目录扫描按"文件名/键名等于玩家名"匹配，存在同名文件被误删的可能；保持 `wipe.backup: true`。
- 只支持 SQLite；LiteDB、MySQL、H2 等格式会被跳过。
- `easybot.auto-delete` 默认开启，删档会实际修改 EasyBot 数据库；不需要时请关闭。
- 玩家数据文件被其他进程占用时可能删不掉，结果会提示"仍有 N 个文件未删除"。

---

## 十、游戏时间限制

### 10.1 概念

这不是封禁。玩家连续在线达到上限后被踢出，并进入休息时间；休息结束前登录会被拒绝，结束后自动放行。

### 10.2 规则优先级

| 玩家状态 | 生效上限 | 生效休息 |
|---|---|---|
| 未设置单独规则 | 全局 `limit-minutes` | 全局 `rest-minutes` |
| 单独规则 `custom=true` 且分钟数 > 0 | 单独分钟数 | 单独休息分钟（为 0 时跟随全局） |
| 单独规则 `off`（分钟数 0） | 不限制 | — |
| `padmin.playtime.bypass` | 不限制 | — |

**单独规则优先于全局**：即使全局关闭，单独限制的玩家仍会按自己的规则被踢出与休息。

### 10.3 配置方式

- 网页：设置与令牌 → 时间限制 → 修改时间限制；单玩家在玩家详情页设置。
- 游戏内：`/padmin` → 玩家详情 → 时间限制；或命令 `/padmin playtime ...`。
- 持久化：写入 `plugins/PlayerAdminGUI/playtime.yml`；玩家的单独规则与 `restUntil` 存在玩家档案里。

### 10.4 计时细节

- 玩家进服时开始计时；退出清除本次会话计时。
- 检查间隔被限制在 5–10 秒，到点后最多延迟一个检查周期踢出。
- 插件重载或玩家在插件启用前已在线时，从下一次检查开始重新计时。
- `padmin.playtime.bypass` 必须显式授予，OP 不会自动豁免（代码判断 `isPermissionSet && hasPermission`）。

---

## 十一、玩家行为记录

| 事件 | 记录内容 | 开关 |
|---|---|---|
| 登录 / 退出 | 进入/离开服务器；退出时记录最后坐标 | 无开关 |
| 聊天 | 聊天正文（100 字符内） | `log.chat` |
| 命令 | 玩家执行的完整命令 | `log.commands` |
| 破坏 / 放置 | 方块类型 + 世界坐标 | `log.blocks` |
| 死亡 | 死亡消息/死因 | `log.deaths` |
| 击杀 | 击杀者与被击杀者 | 无开关 |
| 成就 | 成就 key（跳过 `recipes/`） | `log.advancements` |
| 换世界 | 来源世界 → 目标世界 | `log.world-change` |
| 管理动作 | 封禁/解禁/踢出/白名单/时间限制/删档等 | 无开关 |

存储与展示：

- 存在 `players/<uuid>.yml` 的 `events` 列表，按时间倒序，最多 `max-events-per-player` 条。
- 单条详情截断 100 字符；`|` 会被替换为 `/`，换行替换为空格。
- 同一玩家最多 1.5 秒落盘一次，避免高频方块事件打爆磁盘。
- 网页玩家详情默认展示 30 条，可用 `events` 参数调整到 1–200；全局动态默认 50 条，最大 300。

> **隐私提醒**：`log.commands` 会记录玩家输入的所有命令。若服务器使用 AuthMe，`/login <密码>`、`/register <密码>` 会以明文进入档案并显示在网页端。详见第十七节。

---

## 十二、群组服（BungeeCord）同步

### 12.1 原理

通过代理自带的 `BungeeCord` 插件消息通道（`Forward` / `ALL`）把封禁、解禁、踢出、删档广播到所有子服；每条消息带 `HMAC-SHA256` 签名，密钥就是 `api.token`。代理端不需要安装任何插件。

### 12.2 配置步骤

1. 每个子服都安装本插件。
2. 所有子服的 `api.token` 设为**完全相同**的一串，并把 `api.rotate-token-on-start` 改为 `false`（否则每次启动都会换令牌，消息全部被丢弃）。
3. 每个子服设置唯一的 `bungeecord.server-name`（不填则用 `server-<端口>`）。
4. 按需开启 `sync-ban`、`sync-kick`、`sync-wipe`。
5. 重启所有子服（修改令牌后仅 `/padmin reload` 对跨服同步无效，见 12.4）。

### 12.3 消息格式与校验

`PADM1|TYPE|SERVER|UUID|NAME|REASON|EXPIRE|SIG`

- 签名不匹配、版本不匹配、UUID 非法、来源服与自身相同，都会被丢弃并打印警告。
- 支持的 TYPE：`BAN`、`UNBAN`、`KICK`、`WIPE`。
- 收到 `WIPE` 且 `sync-wipe: true` 时，会在本服执行同一套删档。

### 12.4 限制与注意事项

- 插件只能装在子服，不能装进 BungeeCord / Velocity 代理本身。
- 发送消息需要至少一个在线玩家作为载体；没有在线玩家时同步会被跳过（BungeeCord 通道的固有限制）。
- `BungeeSync` 在插件启用时读取一次令牌；之后修改 `api.token` 并 `/padmin reload`，跨服签名仍用旧令牌，直到重启子服。
- 消息没有时间戳/重放保护，依赖代理网络本身的可信度。
- `sync-wipe` 会在所有子服删除同一玩家数据，风险最高，默认关闭。

---

## 十三、多语言与个性化

### 13.1 语言

- 支持：`zh_cn`（中文）、`en_us`、`fr_fr`、`ru_ru`、`es_es`、`ar_sa`（阿拉伯语）。
- 中文是源码内置文案，**没有 `zh_cn.yml` 文件**；其他语言包在 jar 内，首次使用/加载时释放到 `plugins/PlayerAdminGUI/lang/<code>.yml`，可自行改词。
- 网页端与游戏内 GUI 共用同一套语言包；登录页也有语言切换。
- 阿拉伯语网页自动切换 RTL；游戏内阿拉伯语受客户端字体连写能力限制，部分客户端可能显示分离字母。
- 语言包键是中文原文片段，翻译按"精确命中 → 最长片段替换"进行；非中文语言以 `en_us` 兜底。

### 13.2 整句词条（msg.*，预留层）

片段替换只认识词、不懂语法：一句话被拆成几段拼出来，法语、俄语、阿拉伯语的语序和变位就会出错。为此语言包里为**完整的提示句**单独建了 24 条词条，键统一为 `msg.<名字>`，句中参数用 `{0}`、`{1}` 占位：

```yaml
"msg.ban.ok": "&a已封禁 &f{0} &a，原因：&f{1}"
```

需要如实说明现状：**1.5.2 的 `Lang` 仍然只有"精确命中 → 最长片段替换"两级**，`msg.*` 这 24 条词条属于预留，代码里还没有按 id 取整句（`Lang.m(...)` 形式）的调用，运行时生效的仍是片段替换。因此长句在法/俄/阿语仍可能出现语序问题——这是下一步要做的改造，不影响短标签与名词短语类文案的正确性。

补充：

- 颜色码（`&a`、`&f` 等）写在词条里，翻译时保留，由 `Text.color` 统一渲染。
- 非中文语言以 `en_us` 作为兜底：`Lang.load()` 先读 `en_us`，再用目标语言覆盖，缺少的键自动落回英文，不会出现中文残留。
- 中文没有语言包文件（中文文案在源码里），字典只对非中文语言生效；纯英文/数字/玩家名等不含中文的文本不参与替换。
- 想改文案直接改数据目录下的 `lang/<code>.yml`，`/padmin reload` 生效。

网页端：弹窗标题、正文、toast 共 20 条走前端 `T("中文原句", 参数…)`，键是中文原句、值里用 `{0}` 占位；`/api/lang` 返回同一份字典，中文模式下直接拼原句，其他语言取译文再填参数。

### 13.3 个性化

| 项目 | 范围 | 生效位置 |
|---|---|---|
| 显示名 | 1–32 字符 | 网页标题、品牌名、游戏内主菜单标题 |
| 界面语言 | 6 种 | 网页 + GUI |
| 网页主题 | 原版/深色/浅色 | 整站配色，按浏览器记忆 |
| 网页强调色 | `#RRGGBB` | 原版主题下的按钮、导航高亮、焦点框 |
| 游戏内边框 | `blue/green/purple/gold/red` | 箱子 GUI 玻璃边框 |

修改后写入 `config.yml` 并立即重载，不需要重启。

网页内置**三套主题**，都在原有紫黑配色（源码默认 `#8b5cf6`）的基础上做深浅变化，不改变色相：

| 主题 | 视觉 | 强调色 |
| --- | --- | --- |
| 原版（默认） | 与你源码一致的紫黑底 + 紫色高亮 | 跟随 `config.yml` 的 `web-accent`（默认 `#8b5cf6`） |
| 深色 | 在「原版」基础上压暗一档：底色近黑，卡片更深，文字略降亮度 | `#a78bfa`（更亮的紫，保证暗底可读） |
| 浅色 | 白底 + 浅紫描边卡片 + 深紫高亮 | `#7c3aed` |

- 切换位置：设置页「个性页设置 → 网页主题」三个按钮，或顶栏右上角按钮循环切换（原版 → 深色 → 浅色）。
- 三套主题共用同一套色相，只是明度不同，切换后图表里的在线绿、封禁红、休息琥珀都不变。
- 选择存在浏览器 `localStorage`（键名 `padmin_theme`），按浏览器记忆；未选择时一律用「原版」。
- 选中「深色」或「浅色」时，「网页强调色」自动跟随该主题并置灰；手动调色会自动切回「原版」。
- `config.yml` 的 `web-accent` 只作用于「原版」；深色、浅色用各自内置的紫色强调色。---

## 十四、数据文件、备份与迁移

### 14.1 目录结构

```text
plugins/PlayerAdminGUI/
├── config.yml                 # 主配置（含 api.token）
├── playtime.yml               # 时间限制（网页/GUI 修改后写入这里）
├── players/
│   └── <uuid>.yml             # 每个玩家一个档案：名称、时长、IP、坐标、备注、事件
├── wipe-backup/
│   └── <yyyyMMdd-HHmmss>/     # 删档备份，保留相对服务器根目录的路径
└── lang/
    └── <code>.yml             # 非中文语言包，按需从 jar 释放
```

### 14.2 备份建议

- 定期备份整个 `plugins/PlayerAdminGUI/`（至少包含 `players/`、`config.yml`、`playtime.yml`）。
- `wipe-backup` 不会自动清理，长期运行会持续占用磁盘；确认无需回滚后可按时间目录手工清理。
- 大型服务器建议把 `plugins/PlayerAdminGUI` 纳入整体备份策略（快照/Restic 等），而不是只备份 `players/`。

### 14.3 迁移到新服务器

1. 停旧服。
2. 复制 `plugins/PlayerAdminGUI/` 到新服相同位置。
3. 新服启动后，令牌会按 `rotate-token-on-start` 决定是否更换；群组服记得统一 `api.token`。
4. 玩家原版数据在各自世界目录中，不在本插件目录内，需要单独迁移世界文件夹。

---

## 十五、HTTP 接口

### 15.1 认证

- 所有 `/api/*`（除 `lang`）都需要令牌。
- 优先用请求头 `X-Token: <token>`；也接受 `?token=<token>`（便于下载链接，但会进入浏览器历史/日志，不建议常规使用）。
- 失败返回 `401 {"ok":false,"error":"无效或缺失令牌"}`。
- 响应统一为 JSON；`/api/lang` 无需认证，供登录页加载语言包。

### 15.2 接口列表

| action | 方法 | 参数 | 说明 |
|---|---|---|---|
| `ping` | GET | — | 插件名与版本 |
| `status` | GET | — | 服务端版本、在线人数、TPS、封禁数、各开关状态、在线名单 |
| `lang` | GET | `code` | 语言包（无需认证） |
| `update` | GET | — | 更新检查结果：`enabled`/`notifyOps`/`intervalMinutes`/`current`/`latest`/`newer`/`url`（仓库主页）/`source`（raw 原始地址）/`checkedAt` |
| `update/check` | GET | — | 立即执行一次检查并返回最新结果 |
| `setupdate` | GET | `enabled`、`notifyOps` | 开关更新检查与进服提示（写回 `config.yml`） |
| `players` | GET | `online`、`q`、`limit`(1–1000,默认300)、`offset` | 玩家列表 |
| `player` | GET | `name` 或 `uuid`、`events`(1–200,默认30) | 玩家详情 + 最近动态 |
| `events` | GET | `limit`(1–300,默认50)、`name`、`uuid` | 全局动态 |
| `bans` | GET | — | 玩家封禁 + IP 封禁 |
| `whitelist` | GET | — | 白名单列表 |
| `whitelist` | GET | `name`/`uuid` + `add=1\|0` | 加入/移出白名单 |
| `kick` | GET | `name`/`uuid`、`reason` | 踢出在线玩家 |
| `ban` | GET | `name`/`uuid`、`reason`、`days`(0–36500) | 封禁（0=永久） |
| `unban` | GET | `name`/`uuid` | 解封 |
| `banip` | GET | `ip`(≤64)、`reason`、`days` | IP 封禁 |
| `unbanip` | GET | `ip` | 解除 IP 封禁 |
| `playtime` | GET | — | 在线玩家的本次时长与休息剩余 |
| `setplaytime` | GET | `enabled`(1/true)、`limit`(0–1440)、`rest`(1–1440,默认10) | 修改全局时间限制 |
| `playertime` | GET | `name`/`uuid` | 查询单玩家规则 |
| `setplayertime` | GET | `name`/`uuid`、`custom`、`limit`(0–1440)、`rest`(0–1440) | 修改单玩家规则 |
| `setwipe` | GET | `vanilla`、`nameMatch`、`backup`、`wipeOnUnregister`、`simpleBotAuto`、`simpleBotScanRoot`、`botDbEnabled`、`botDbTable`、`botDbPlayerColumn`、`botDbUuidColumn`、`easyBotAutoDelete`、`easyBotPath`、`easybotCommand` | 修改删档设置（写回 `config.yml`） |
| `setappearance` | GET | `language`、`displayName`(1–32)、`webAccent`(#RRGGBB)、`guiAccent` | 修改个性化（写回 `config.yml`） |
| `wipe` | GET | `name`/`uuid`、`confirm=<玩家名>` | 删档，必须二次确认；最长等待 40 秒 |
| `note` | GET | `name`/`uuid`、`note`(≤200) | 保存备注 |

事务性说明：

- 所有写操作目前都通过 **GET + query 参数**完成，没有 POST/CSRF 机制；这是已知设计缺陷，见第十七节。
- 执行类接口会在服务器主线程执行；Folia 上部分玩家状态访问可能失败。

### 15.3 调用示例

```bash
# 查询状态（推荐把令牌放请求头）
curl -H "X-Token: <token>" "http://127.0.0.1:8720/api/status"

# 查询在线玩家
curl -H "X-Token: <token>" "http://127.0.0.1:8720/api/players?online=1&limit=50"

# 封禁 7 天
curl -H "X-Token: <token>" \
  "http://127.0.0.1:8720/api/ban?name=Steve&days=7&reason=cheating"
```

> 这些接口是网页内部协议，随版本可能变化；不要把 action 名称当成稳定的公开 API 契约。

---

## 十六、故障排查

| 现象 | 可能原因 | 处理 |
|---|---|---|
| 浏览器打不开网页 | 端口未放行 / `api.enabled: false` / 绑定到 `127.0.0.1` 却从别的机器访问 | 检查 `api.bind`、防火墙、安全组；本机访问用 `127.0.0.1` |
| 登录提示"令牌已更新" | 服务端重启后令牌轮换 | 控制台 `/padmin token` 取新令牌 |
| 启动日志没有令牌 | `api.enabled: false` 或令牌生成失败 | 确认配置；检查控制台警告 |
| `/padmin` 没反应 | 没有 `padmin.use` | 给权限或用控制台 |
| `/padmin token` 提示没权限 | 缺 `padmin.manage` | 补权限 |
| 网页能开但接口全 401 | 浏览器缓存了旧令牌 / 复制带空格 | 退出重登；检查令牌是否完整 |
| 删档后数据又出现 | 保护窗到期后玩家登录写回 / 文件被其他进程占用 / 备份恢复过 | 查看删档步骤与复核结果；停服后再删一次；排查占用 |
| 删档提示"仍有 N 个文件未删除" | 文件被服务端或插件占用 | 停服后重试；检查是否有其他进程读取 `playerdata` |
| BOT 数据库清理失败 | 数据库被 BOT 程序锁定 / 不是 SQLite / 表名不对 | 关闭 BOT 程序后重试；核对 `wipe.bot-database` 配置 |
| EasyBot 没被识别 | 目录名不含 `easybot` / Docker 挂载在根目录外 | 填 `wipe.easybot.path` |
| AuthMe 注销不联动 | AuthMe 版本没有该事件类 / 未安装 | 查看启动日志；确认 `softdepend` 生效 |
| 白名单没同步 | 服务端缓存未刷新 | 检查 `whitelist.json`；执行 `/whitelist reload` |
| Folia 上部分操作报错 | 跨区域线程访问玩家 | 见第十七节；关键操作在玩家所在区域执行 |
| 控制台出现"跨服消息签名不匹配" | 各子服 `api.token` 不一致 / 有人改了令牌未重启 | 统一令牌并重启所有子服 |
| 中文正常、其他语言夹杂中文 | 语言包缺少对应键 | 在 `plugins/PlayerAdminGUI/lang/<code>.yml` 补键 |
| 开服/关服卡顿 | 玩家档案多，启动全量读、关闭全量写 | 减少档案数量或接受延迟；升级硬件磁盘 |

---

## 十七、安全须知与已知限制

这一节是部署前必须读的部分。以下问题来自对 1.5.2 源码的实际检查，不是假设。

### 17.1 令牌等于服务器控制台权限

- 网页端只有一个共享令牌，没有多用户、没有按人权限、没有操作审计。
- `setwipe` 可以写入 `easybot.unbind-commands`，删档时这些内容会以**控制台身份**执行（`DataWipeManager` 中的 `dispatchCommand`）。因此拿到令牌的人不仅能删玩家数据，还能间接执行任意控制台命令。
- 令牌还允许通过 URL query 传递（`?token=`），容易进入浏览器历史、代理日志、截图。
- 接口返回 `Access-Control-Allow-Origin: *`，任意网页理论上都能发起跨域请求（仍需令牌）。

**建议**：

1. `api.bind` 改为 `127.0.0.1`，对外只通过反向代理 + HTTPS 暴露。
2. 防火墙/安全组只允许管理员固定 IP；优先 VPN/内网。
3. 不要把令牌发到群里、截图里、工单里；怀疑泄露立即重启换令牌。
4. 生产环境不要给网页端配置 `easybot.unbind-commands`，除非你明确知道它执行什么。
5. 重要操作（删档、封禁）尽量在控制台执行并留痕。

### 17.2 命令日志可能记录登录密码

`log.commands: true` 会把玩家执行的每条命令写入档案并在网页展示。AuthMe 的 `/login <密码>`、`/register <密码>`、`/changepassword` 等会以明文落盘。

**建议**：

- 使用 AuthMe 等登录插件时，把 `log.commands` 设为 `false`；
- 或等待/自行实现敏感命令过滤（当前版本没有该配置项）；
- 已产生的档案里如含密码，清理 `players/<uuid>.yml` 中对应事件并更换相关账号密码。

### 17.3 删档保护窗与路径问题

- `WIPING` 登录保护固定 20 秒，删档流程（等退出 + 备份大库 + EasyBot 扫描 + 两轮复核）可能超过 20 秒，保护解除后玩家可登录并把旧数据写回。
- `extra-files` / `extra-yaml-keys` 的路径模板没有强制限制在服务器根目录内，填 `../` 可以越界；且这两类删除**不备份**，与"备份失败即跳过"的承诺不一致。
- `whitelist.json` 清理会按玩家名兜底匹配，名字复用时可能误删他人条目。

**建议**：

- 删档后观察控制台复核结果，必要时停服再执行一次；
- `extra-files` 只填可信路径，不要使用 `..`；
- 删档前手动备份整个服务端或至少 `plugins/PlayerAdminGUI`。

### 17.4 传输与前端

- 网页默认是 **HTTP 明文**，令牌与玩家数据（IP、坐标、聊天记录）都在明文链路中传输。
- 令牌、玩家快照（含最后 IP）会存在浏览器 `localStorage`；共用电脑上可能被后续使用者读取。
- 网页端对所有动态内容使用 `esc()` 转义，未发现明显 XSS；但缺少 CSP、X-Frame-Options 等响应头。

### 17.5 功能与平台限制

- **Folia**：广告支持，但 `PlayerTracker` 的会话表是普通 `HashMap`，多区域线程下存在竞争；API 在主线程/全局区域线程直接读取玩家状态、踢人，Folia 上可能跨线程报错。Folia 服建议先小规模验证。
- **数据库**：只支持 SQLite；LiteDB、MySQL、H2 一律跳过；EasyBot 运行中可能锁库。
- **BOT 扫描**：按"文件名/键名等于玩家名"匹配，存在同名文件误删可能；备份可兜底。
- **群组服**：需要在线玩家作为消息载体；`reload` 后令牌变更不生效，必须重启。
- **备份**：`wipe-backup` 不会自动清理；大服长期运行会占用大量磁盘。
- **性能**：启动时全量读取玩家 YAML、关闭时全量写盘、定时 `flushDirty` 在主线程做序列化，档案很多时会造成卡顿。
- **工程**：仓库没有单元测试；`build.yml` 放在仓库根目录而不是 `.github/workflows/`，GitHub Actions 不会执行；`pom.xml` 中的 `oss.sonatype.org` 仓库已随 Sonatype OSS 关停，可能拖慢构建。

---

## 十八、构建与二次开发

### 18.1 构建

> 跨版本策略：以 **1.20.4 Spigot API** 为编译基线、`release=17`、`api-version: '1.20'`，代码只调用 1.20.4 及更早就有的 Bukkit API；TPS 走反射（Spigot 没 `getTPS` 也不会抛错），Folia 用类探测自动分支。这样**一个 jar** 同时覆盖 1.20.4 到 26.4。

```bash
# 需要 JDK 17+ 与 Maven（用 1.20.4 Spigot API 编译，release=17，产物通吃 1.20.4–26.4）
mvn -B clean package
# 产物
target/PlayerAdminGUI-1.5.2.jar
```

依赖：

- `org.spigotmc:spigot-api:1.20.4-R0.1-SNAPSHOT`（provided，不打进 jar；用最低版本 API 编译，避免绑定新版专有方法）
- `sqlite-jdbc 3.46.1.3`（compile，shade 进 jar）

注意：

- `sqlite-jdbc` 没有 relocate，`DriverManager` 是 JVM 全局注册，与其他同样打包 sqlite 的插件同服时存在驱动错配风险。
- jar 体积主要来自 SQLite 各平台原生库。

### 18.2 源码结构

```text
src/main/java/com/padmin/
├── PlayerAdminPlugin.java     # 生命周期与装配
├── Settings.java              # 配置快照
├── command/AdminCommand.java  # /padmin
├── gui/                       # 13 个箱子菜单 + GuiListener
├── api/                       # ApiServer（JDK HttpServer）+ Json
├── data/                      # PlayerStore、PlayerProfileData、EventRecord
├── manager/                   # Bans、Punish、Playtime、DataWipe、EasyBotDetector
├── listener/                  # PlayerTracker、AuthMeUnregisterHook
├── util/                      # Sched（Bukkit/Folia 适配）、Lang、Text、Hmac
└── bungee/BungeeSync.java     # 跨服同步
src/main/resources/
├── plugin.yml、config.yml
├── lang/*.yml                 # 5 个外语包（中文内置）
└── web/                       # 单文件前端 + PWA
```

### 18.3 开发建议

- 先修 `PlayerTracker` 的命令日志过滤（登录类命令脱敏）。
- 把 HTTP 写操作改为 POST + 请求体，并增加速率限制与审计。
- 将 `WIPING` 保护改为删档完成即释放，并给 `extra-files` 加根目录约束与备份。
- 补三类测试：删档路径模板、白名单删除、SQLite 选表。
- 把 `build.yml` 移到 `.github/workflows/`，恢复 CI。

---

## 十九、更新检查（仓库版本扫描）

### 19.1 它做什么

插件启动后起一个守护线程，按 `update.interval-minutes` 定期去你配置的仓库地址取版本号，跟当前 `plugin.yml` 的版本比大小。发现更高版本时：

1. 控制台打印一行：`发现新版本 X（当前 Y），来源: URL`，再跟一行提示去仓库看改动说明。
2. 在线且有 `padmin.manage` 权限的玩家会收到一条聊天提示。
3. 网页端顶栏出现一条紫色提示条：`发现新版本 vX（当前 Y）`，带"查看"链接和关闭按钮；关闭后按版本号记在浏览器本地，同一版本不再弹。
4. `/api/update` 与 `/api/status` 的 `updateAvailable` / `updateLatest` 字段同步给出结果。

提示条上的「查看」只打开一个地址：命中来源所属的**仓库主页**（GitHub / Gitee / CNB），不是 raw 文件本身，所以点开看到的是仓库首页而不是一屏 XML。控制台日志与 `/api/update` 的 `source` 字段仍保留原始 raw 地址，方便排查。

它只做"提示"，不会自动下载或替换 jar，也不会改动任何数据。

### 19.2 触发时机

- 启动后等 30 秒做第一次检查，之后按间隔循环（最小 5 分钟）。
- 管理员进服时，如果当前版本还没提示过，会单独提示一次。
- `/padmin reload` 会重启检查线程，配置立即生效。

### 19.3 三个仓库的实际情况

| 仓库 | 可用的版本源 | 说明 |
|---|---|---|
| GitHub | `raw.githubusercontent.com/.../pom.xml`、`plugin.yml` | 默认只启用 `pom.xml` 这一条，实测返回 200 |
| Gitee | `gitee.com/.../raw/master/pom.xml`、`plugin.yml` | 可用，但默认不启用；要加自行写进 `sources`，会 302 跳转后返回文件 |
| CNB | `cnb.cool/.../-/raw/...` | 直链返回的是网页不是源码，接口还需登录，**不能当版本源**；只适合人工打开查看 |

所以默认 `sources` 只有一条 GitHub 的 `pom.xml`。想加备用源（例如 Gitee）时直接追加到列表即可，按顺序尝试、取找到的最高版本；连不上或返回网页的会被跳过，不影响其他源。

### 19.4 开关（网页可点，也可以改配置）

网页「设置与令牌」页新增「更新提示」卡片，两个开关写完立即生效，不需要重启：

- **更新检查**：总开关。关掉后不再扫描仓库、网页不再弹条、进服也不再提示，等同于 `update.enabled: false`。
- **进服提示**：只控制"管理员进服时那一条"，网页提示条仍会出现，等同于 `update.notify-ops: false`。
- **立即检查**：点一下马上扫一遍，结果直接显示在「当前状态」里（`已是最新（版本） · 时间` 或 `发现新版本 X（当前 Y）`）。

等同的 `config.yml` 写法：

```yaml
update:
  enabled: true      # 更新检查总开关
  notify-ops: true   # 管理员进服时也提示一次
```

接口层：`/api/setupdate?enabled=1|0&notifyOps=1|0` 写回配置并重启检查线程；`/api/update/check` 立即检查。

检查太勤会被 GitHub 限流，默认 6 小时一次足够；调试时可改 5。

### 19.5 已知限制

- 只认 `pom.xml` / `plugin.yml` 里的数字，不读 Release、Tag、Commit。
- 版本比较是逐段数字，不处理 `1.5.2-beta` 这类后缀的排序语义（`beta` 段不参与比较）。
- 有代理/内网受限的服务器可能连不上 GitHub，此时以 Gitee 为准；两边都失败就安静地不提示。

## 附录 A：默认端口与路径速查

| 项目 | 值 |
|---|---|
| 网页地址 | `http://<bind>:8720/` |
| 令牌 | `config.yml` → `api.token`；控制台 `/padmin token` |
| 玩家档案 | `plugins/PlayerAdminGUI/players/<uuid>.yml` |
| 时间限制 | `plugins/PlayerAdminGUI/playtime.yml` |
| 删档备份 | `plugins/PlayerAdminGUI/wipe-backup/<时间>/` |
| 语言包 | `plugins/PlayerAdminGUI/lang/<code>.yml` |

## 附录 B：删档结果常见文案

| 文案 | 含义 |
|---|---|
| `✔ 已删除原版数据文件 N 个` | 原版存档清理成功 |
| `✘ 找到 N 个原版数据文件，但一个都没删掉` | 文件被占用或权限不足 |
| `✔ 已清理其他插件的玩家数据 N 个` | Essentials/CMI/AuthMe 等目录清理成功 |
| `✔ AuthMe 账号已注销` | 登录数据已删除 |
| `· AuthMe 中未找到该账号` | 账号可能已不存在 |
| `✔ 已清理 BOT 中该玩家的数据 N 项` | BOT 文件/YAML 节点清理成功 |
| `· 有多个候选表，未自动删除；候选: …` | 需要手动指定 `wipe.bot-database.table` |
| `· 不是 SQLite（可能是 LiteDB），已跳过` | 非 SQLite 数据库不会被修改 |
| `✘ 仍有 N 个玩家数据文件未能删除` | 存在残留，需要停服后重试 |
| `✔ 已复核：未发现残留的玩家数据文件` | 删档完成 |

---

*本文根据 PlayerAdminGUI 1.5.2 源码与默认配置编写；如与游戏内提示不一致，以实际版本代码为准。*
