# PlayerAdminGUI 1.3.0 · 使用与构建说明

一个 JAR 就能用的 Minecraft 玩家管理插件：网页后台 + 游戏内箱子菜单，支持 Paper / Purpur / Spigot / Folia 1.21.x。本包不含桌面 / 安卓客户端。

版本变化单独见 `更新记录.md`，本文集中说明安装、使用、删档、配置和构建。

## 一、包内容

| 文件 | 说明 |
|---|---|
| `PlayerAdminGUI-1.3.0.jar` | 放进 `plugins/` 的插件，约 14 MB，已内置 SQLite JDBC 驱动 |
| `源码.zip` | 完整 Java 源码、网页前端、六语语言包 |
| `使用说明.md` / `使用说明.en.md` | 本文件的中英文版 |
| `更新记录.md` / `更新记录.en.md` | 单独维护的版本变化记录 |

## 二、安装与打开

1. 服务端使用 **Java 21**，Minecraft 1.21.x。
2. 把 `PlayerAdminGUI-1.3.0.jar` 放进服务端 `plugins/`，正常启动，不要用 `/reload` 热载。
3. 控制台会打印网页地址和连接令牌，例如：

```text
[PlayerAdminGUI] 网页管理端已启动: http://192.168.1.10:8720/
[PlayerAdminGUI] 网页管理令牌: xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx
```

4. 浏览器打开地址，填入令牌。游戏内输入 `/padmin` 打开箱子菜单。

令牌默认每次启动重新生成并写入 `config.yml` 的 `api.token`，旧令牌立即失效。`/padmin token` 查看当前令牌，`/padmin web` 查看地址。

默认监听 `0.0.0.0:8720`。公网使用请在防火墙 / 安全组放行端口，最好只允许管理员固定 IP 或走内网 / VPN；不要把令牌发给无关人员。

## 三、个性化与六种语言

网页端：登录后打开 **设置 → 个性化设置**。

游戏内：`/padmin` → 主菜单第 41 格 **个性化设置**。

可改四项：

- **显示名**：1–32 个字符，用于网页标题、网页品牌名、游戏内主菜单标题。
- **界面语言**：`zh_cn` / `en_us` / `fr_fr` / `ru_ru` / `es_es` / `ar_sa`，也接受 `zh` / `en` / `fr` / `ru` / `es` / `ar`。
- **网页强调色**：必须是 `#RRGGBB`，用于按钮、导航高亮、输入框焦点。
- **游戏内边框**：`blue` / `green` / `purple` / `gold` / `red`，用于箱子 GUI 的玻璃边框。

保存后写入 `config.yml` 并立即重载，不需要手改配置，也不需要重启：

```yaml
appearance:
  language: zh_cn
  display-name: "PlayerAdminGUI"
  web-accent: "#8b5cf6"
  gui-accent: blue
```

语言包在 `plugins/PlayerAdminGUI/lang/`，网页和 GUI 共用：

```text
zh_cn.yml  中文（内置）
en_us.yml  英语
fr_fr.yml  法语
ru_ru.yml  俄语
es_es.yml  西班牙语
ar_sa.yml  阿拉伯语
```

- 键是中文原文短语，值是目标语言；插件用最长短语优先替换，保留 `&` 颜色代码。
- 缺失条目回退英语，避免非中文界面出现中文残留。
- 网页端通过未鉴权的 `GET /api/lang?code=<代码>` 读取同一套语言包，登录页也能切换语言。
- 网页阿拉伯语自动 `dir="rtl"`；游戏内阿拉伯语受 Minecraft 客户端字体连写能力限制，部分客户端可能显示分离字母，这是客户端字体行为，不是语言包缺失。
- 玩家名、备注、封禁原因、聊天记录等玩家数据不翻译，避免误改数据。

## 四、网页管理端

玩家总览实时刷新：在线状态、本次在线时长、累计在线、最后在线、最后 IP、进服次数、延迟、等级、生命、位置。支持按玩家名或 UUID 搜索，也可以只看在线玩家。

点开任意玩家：

- 踢出、封禁、解封
- 玩家名封禁、IP 封禁
- 添加备注
- 删除玩家数据
- 查看最近行为
- 设置单独时间限制

封禁中心统一管理玩家封禁和 IP 封禁，支持永久或指定天数，到期自动解封。

设置页包含网页地址 / 端口 / 令牌、服务端与插件信息、时间限制状态、个性化设置、删档设置。

## 五、时间限制

默认关闭，不影响正常玩家。时间限制只写休息状态，到点踢出，休息结束自动放行，**不是封禁**。

```text
/padmin playtime on 60 10
```

连续在线 60 分钟踢出，休息 10 分钟。关闭限制会清空休息状态：

```text
/padmin playtime off
```

单玩家设置优先于全局，全局关闭时仍然生效：

```text
/padmin playtime player <玩家> <分钟> [休息分钟]
/padmin playtime player <玩家> off
/padmin playtime player <玩家> global
```

分钟 `0` 或 `off` = 单独不限；休息 `0` = 跟随全局；`global` = 取消单独设置。数据在 `playtime.yml` 和玩家档案里。

## 六、删档：精准、可回退、可选清 BOT 库

在网页玩家详情点「删除数据」，必须输入玩家名确认；也可以用 `/padmin wipe <玩家> confirm`。

清理范围：

- 原版 `playerdata / advancements / stats / statistics` 及其备份（背包、经验、末影箱、生命 / 饥饿、坐标、进度、统计）
- 主记分板分数和队伍条目
- 白名单、封禁记录（含原版 ban）
- 本插件档案、备注、行为日志
- 可选：额外文件、YAML 配置项、控制台解绑命令

精准规则：

- 只按选中玩家 UUID 删除；原版目录不按名字匹配，`Steve.dat` 这类同名文件不会被误删。
- 插件目录默认也只认 UUID（`wipe.name-match: false`）；即使打开，也要求完整全名，`Steve2.yml` 不会命中。
- 删除前备份到 `plugins/PlayerAdminGUI/wipe-backup/<时间>/`；备份失败的文件跳过删除。
- 删除后三轮复核，控制台打印候选 UUID 与备份目录。

### BOT 数据

删档设置分三层，均可在网页「设置 → 删档设置」或游戏内「删档设置」修改：

1. **插件目录 BOT**：扫描 `wipe.simplebot.folders` 指定的 SimpleBot / SimpleBots，只删该玩家同名数据文件与 YAML 节点。
2. **扫描服务端根目录 BOT**：自动识别根目录名称含 bot 的文件夹（EasyBot / SimpleBot / BotData 等），规则同上；`.db / .sqlite` 数据库默认跳过。
3. **BOT 数据库精确清理**：默认关闭。开启后只删除指定 SQLite 表中该玩家的绑定行，**不删数据库文件、不动其他玩家**。

数据库清理规则：

- 只支持 SQLite；先校验文件头，LiteDB 或其他格式会跳过。
- 表名 / 玩家列 / UUID 列可在网页或游戏内「数据库表 / 列」填写；留空时只自动识别**唯一**的玩家绑定表。
- 出现多个候选表会自动停止并列出表名，确认后需填准确表名 / 列名再删。
- 删除前备份主库及 `-wal / -shm / -journal`；备份失败则跳过该库。
- 删除使用参数化语句和事务，失败回滚。

EasyBot（易栈）的绑定数据主要在它自己的 `appdata` 数据库，不在 `plugins/EasyBot`。根目录扫描会识别 EasyBot 文件夹，但默认不删数据库；若它是 SQLite，可开启上面的数据库清理。只有你的 EasyBot 版本提供控制台解绑命令时，才在删档设置里填 `wipe.easybot.unbind-commands`，支持 `{player}` / `{uuid}`。

## 七、命令与权限

| 命令 | 作用 |
|---|---|
| `/padmin` | 控制台帮助 / 游戏内打开 GUI |
| `/padmin web` | 显示网页地址 |
| `/padmin token` | 显示连接令牌 |
| `/padmin info <玩家>` | 查看玩家档案 |
| `/padmin kick <玩家> [原因]` | 踢出玩家 |
| `/padmin ban <玩家> [天数] [原因]` | 封禁玩家，0 或省略 = 永久 |
| `/padmin unban <玩家>` | 解除玩家封禁 |
| `/padmin banip <IP> [天数] [原因]` | 封禁 IP |
| `/padmin unbanip <IP>` | 解除 IP 封禁 |
| `/padmin playtime on <分钟> [休息分钟]` | 启用时间限制 |
| `/padmin playtime off` | 关闭时间限制并清空休息 |
| `/padmin wipe <玩家> confirm` | 删除玩家全部数据 |
| `/padmin reload` | 重载配置 |

| 权限 | 默认 | 作用 |
|---|---|---|
| `padmin.use` | OP | 管理命令 / 游戏内界面 / 个性化设置 |
| `padmin.manage` | OP | 踢出、封禁、解禁 |
| `padmin.wipe` | OP | 删除玩家数据 |
| `padmin.reload` | OP | 重载配置 |
| `padmin.playtime.bypass` | 无 | 不受时间限制 |

## 八、配置与数据目录

插件数据目录：`plugins/PlayerAdminGUI/`。

- `config.yml`：端口、令牌、个性化、清理规则
- `playtime.yml`：时间限制
- `players/<uuid>.yml`：玩家档案、累计在线、备注、行为记录
- `lang/*.yml`：六语语言包
- `wipe-backup/<时间>/`：删档前备份

`config.yml` 主要段落：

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

修改端口 / 令牌后执行 `/padmin reload` 并重启。网页静态页在 jar 内，替换 jar 后需重启。升级或删档前建议备份整个 `plugins/PlayerAdminGUI/` 和世界文件夹。

## 九、构建

构建环境：**JDK 21**，Maven 3.9+（可选）。

Maven：

```bash
mvn clean package
```

产物 `target/PlayerAdminGUI-1.3.0.jar`。

先解压 `源码.zip`，进入 `源码/`。只用 javac（需要本地 `spigot-api 1.21.1`）：

```bash
rm -rf .build && mkdir .build
javac -encoding UTF-8 --release 21 \
  -cp spigot-api-1.21.1-R0.1-SNAPSHOT.jar \
  -d .build $(find src/main/java -name '*.java')
cp -r src/main/resources/* .build/
jar cf PlayerAdminGUI-1.3.0.jar -C .build .
```

`src/main/resources/` 必须一起打包：`plugin.yml`、`config.yml`、`lang/*.yml`、`web/index.html`。`plugin.yml` 的 `version` 必须是 `1.3.0`。

SQLite 驱动已打进本包 jar。自行重建时，若要保留 BOT 数据库清理：

1. 下载 `sqlite-jdbc 3.46.1.3`。
2. 解压到 class 输出目录，排除 `META-INF/MANIFEST.MF`，避免覆盖插件 manifest。
3. 连同 `org/sqlite`、`sqlite-jdbc.properties` 和服务声明一起打进 jar。

语言包格式：每行一个键值，键是中文原文，值是目标语言：

```yaml
"玩家总览": "Vue d'ensemble"
"设置与令牌": "Paramètres et jeton"
```

- 支持 `&` 颜色代码。
- 英文 `en_us.yml` 始终作为兜底；目标语言缺条目时显示英语。
- 不要在值里写未转义的 `:`；含冒号请用双引号包住整行。
- 修改后重新打包，或把文件放到 `plugins/PlayerAdminGUI/lang/` 后 `/padmin reload`。

本包不含 Windows / Android 客户端；插件仍保留 `client-download`。需要时把自行构建的客户端放进 `plugins/PlayerAdminGUI/clients/`，再把 `client-download.enabled` 改为 `true`。

## 十、1.3.0 修复与改动

### 六种界面语言

- 新增 `com/padmin/util/Lang.java`：统一语言代码，支持短代码，非法值回退中文。
- 语言包放在 `plugins/PlayerAdminGUI/lang/<代码>.yml`；最长短语优先替换，保留颜色代码。
- `Text.color / Text.duration / Text.ago` 接入语言层，GUI 标题、物品名、lore、聊天提示、踢出消息共用。
- 玩家自定义内容不翻译。

### 个性化

- `Settings` 新增 `language / displayName / webAccent / guiAccent`，读取 `appearance` 段。
- 游戏内新增个性化 GUI；网页新增个性化面板；登录页和顶栏都有语言选择。
- 保存写入 `config.yml` 并 `reloadPlugin()`，网页和 GUI 下一次刷新即生效。
- 网页阿拉伯语 RTL；其余语言共用响应式布局。

### 网页语言接口

- 新增未鉴权 `GET /api/lang?code=<代码>`，只返回短语映射和 RTL 标记，不含令牌、玩家数据或服务器信息。
- `status` 增加 `language / displayName / webAccent / guiAccent`。
- 语言代码统一经过 `Lang.normalize`，避免路径穿越。

### 编译修复

- `AppearanceGui` 的私有 `reopen()` 与 `Menu.public reopen()` 同名导致编译失败；改名为 `reopenSelf()`。
- 全量编译通过，仅保留原有 deprecated 提示。

### 删档与 BOT 数据库

- 新增可选 `wipe.bot-database`（默认关闭），只对 SQLite 精确删行；表/列留空自动识别唯一候选表，多候选跳过并列出表名。
- 先备份主库及 `-wal/-shm/-journal`，失败回滚；不删数据库文件、不影响其他玩家。
- LiteDB 等非 SQLite 格式跳过；EasyBot 可选解绑命令仍保留。
- jar 内置 SQLite JDBC 3.46.1.3。

### 1.2.3 精准删档（保留）

- 候选 UUID 只放 `target.getUniqueId()`，不再按 `usercache.json` 或离线 UUID 算法推算其他 UUID。
- 原版目录永不按名字匹配；插件目录默认也只认 UUID。
- 删除前备份，备份失败跳过；删除后三轮复核。

### 1.2.1 逻辑修复（保留）

玩家列表搜索索引错位、删档后旧快照写回、关服旧快照覆盖新数据、行为日志并发异常、IP 封禁失败仍返回成功、仅 UUID 封禁显示错误、白名单隐式加入、删档接口缺少二次确认、日志 detail 中的 `|` 被改写、离线玩家封禁使用 null 名字、跨服签名受默认 locale 影响、事件接口逐个玩家回主线程。

## 十一、验证与兼容性

验证情况：

- `javac --release 21` 全量编译通过，`plugin.yml` 版本为 `1.3.0`。
- 6 个语言 YAML 均通过解析：`en_us` 394 条、`fr_fr / ru_ru / es_es / ar_sa` 各 181 条；`zh_cn` 内置。
- 网页脚本通过 `node --check` 语法检查。
- SQLite 实测：表 `bindings` 中按玩家名 / UUID 删除 1 行，另一个玩家保留；自动识别唯一绑定表通过；打包后的驱动可加载。
- 未在真实 Paper + EasyBot 环境做全流程回归，建议先在测试服复制数据库试删。

兼容性：

- 数据文件格式不变，可从 1.2.x 直接覆盖升级。
- 旧 `config.yml` 没有 `appearance` 段时使用默认值；在 GUI / 网页保存一次即写入。
- `/api/whitelist` 必须带 `add`，`/api/wipe` 必须带 `confirm=玩家名`。

已知限制：

- 游戏内阿拉伯语依赖 Minecraft 客户端字体连写；部分客户端显示分离字母，网页 RTL 不受影响。
- 六语语言包以核心界面为主；`fr / ru / es / ar` 少数长尾文案回退英语。
- `saveConfig()` 会按 Bukkit YAML 方式重写 `config.yml`，原有注释可能被压缩，值不受影响。
- LiteDB 等非 SQLite 数据库不支持精确删行，会跳过。

## 十二、快速排查

**网页打不开？** 确认服务端完全启动、控制台出现“网页管理端已启动”，防火墙 / 安全组放行 8720。

**提示令牌错误？** 每次启动会换新令牌，用 `/padmin token` 重新复制；不要带空格。

**玩家到点被踢，是封禁吗？** 不是。时间限制只写休息状态，结束自动放行；封禁才出现在封禁中心。

**切换语言后部分文字还是英文？** 目标语言缺条目时回退英语；可在 `lang/<代码>.yml` 补键值。

**删档后 BOT 绑定还在？** 先确认 BOT 数据库是不是 SQLite，再开启「BOT 数据库精确清理」并填对表 / 列；LiteDB 不会处理。
