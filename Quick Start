# PlayerAdminGUI 1.2.0 · 玩家管理中心

一个 jar 就能用的 Minecraft 服务端玩家管理工具：把 jar 丢进 `plugins/`，启动服务器后直接打开网页管理，也可以继续在控制台执行命令管理。Windows / Android 客户端是可选的独立程序，已经内置在插件 jar 中；网页设置里可直接下载，不经过豆包或第三方网盘。

- 支持 **Paper / Purpur / Spigot / Folia** 1.21.x-26.3。
- 网页界面：深色玻璃 + 液态按钮，全中文。
- 实测环境：Paper 1.21.4（build 232），Java 21。
- 所有版本号统一为 **1.2.0**。

---

## 一、安装与打开

1. 服务器需要 **Java 21**，当前支持 Minecraft Java **1.21.x**（Paper / Purpur / Spigot / Folia）。
2. 把 `PlayerAdminGUI-1.2.0.jar` 放进服务端的 `plugins/` 文件夹。
3. 正常启动服务器（不要用 `/reload` 热载）。
4. 控制台会打印网页地址和连接令牌，例如：

```text
[PlayerAdminGUI] 网页管理端已启动: http://192.168.1.10:8720/
[PlayerAdminGUI] 网页管理令牌: xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx
```

5. 浏览器打开控制台打印的地址（会自动检测本机 IPv4，如 `http://192.168.1.10:8720/`），填入令牌即可进入。云主机/NAT 环境请改用公网 IP 或域名。

令牌默认**每次启动都会重新生成**并写入 `plugins/PlayerAdminGUI/config.yml` 的 `api.token`，旧令牌立即失效；服务器重启后网页会提示令牌已更新，填入控制台新打印的令牌即可。控制台输入 `/padmin token` 可查看当前令牌，输入 `/padmin web` 查看地址。

**远程访问提醒**：默认监听 `0.0.0.0:8720`。公网使用请在防火墙放行 8720，最好只放行管理员的固定 IP，或通过内网 / VPN 访问。不要把令牌发给无关人员。

---

## 二、网页管理端

### 玩家总览

- 玩家列表：玩家名、在线状态、**本次在线时长**、累计在线、最后在线、封禁状态、最后 IP。
- 支持搜索玩家名 / UUID，支持“只看在线”。
- 数据每 2 秒自动刷新，网页和控制台看到的是同一份实时数据。
- 点击玩家打开右侧详情：UUID、首次进入、进服次数、本次在线、累计在线、休息状态、最后位置、等级/生命、延迟、备注、最近行为记录。
- 操作按钮：**踢出、封禁、解禁、备注、删除数据**。

### 封禁中心

- 玩家封禁列表：玩家、原因、到期时间、解除。
- IP 封禁列表：IP、原因、到期时间、解除。
- “新增封禁”可封玩家名或 IP，支持 **0 = 永久** 或指定天数；到期后自动解封。
- 封禁原因会显示给被踢下线的玩家；解禁可随时手动执行。

### 设置与令牌

- 显示网页地址、端口、连接令牌，支持复制令牌。
- 服务端信息：服务端类型、Minecraft 版本、插件版本、在线/上限（上限读取 `server.properties` 的 `max-players`，改文件后自动更新）、记录玩家数、封禁总数。
- 时间限制状态与“修改时间限制”按钮。
- 使用说明与控制台命令速查。

### 删除玩家数据

在玩家详情点“删除数据”，必须输入玩家名确认，随后清理：

- 原版 `playerdata`、`advancements`、`stats` 及其备份文件（背包、经验、末影箱、生命/饥饿、坐标、进度、统计）
- 主记分板中的分数和队伍条目
- 白名单（同时直接同步 `whitelist.json`）、封禁记录（含原版 ban）
- 本插件玩家档案、备注、行为日志
- **SimpleBot / EasyBot 的绑定数据和相关配置项**（目录名支持前缀匹配）
- 额外自定义文件、YAML 配置项和控制台命令（见 config.yml 的 `wipe` 段）

此操作不可恢复，建议先备份。

---

## 三、时间限制（休息机制，不是封禁）

默认 **关闭**，不会影响玩家进入。

在网页“时间限制”弹窗或控制台开启：

```text
/padmin playtime on 60 10
```

含义：单次连续在线 60 分钟后自动踢出，并要求休息 10 分钟：

- 到点踢出时提示“本次游戏时间已到上限，请休息 N 分钟后再回来”。
- 休息期间登录会被拒绝，并显示剩余休息时间。
- 休息结束后自动允许进入。
- 关闭限制（`/padmin playtime off`）会立即清空所有休息状态，玩家可以马上进入。
- 这是“休息”，不是 ban；不会写入封禁列表，也不会显示为封禁。
- 到点后最多 10 秒内踢出（内部每 5~10 秒检查一次）。
- 只有显式授予 `padmin.playtime.bypass` 权限的玩家才不受限制；该权限默认不授予 OP，避免管理员测试时误以为限制失效。

设置写入 `plugins/PlayerAdminGUI/playtime.yml`，网页修改后立即生效。

**对单个玩家单独限制**

在玩家详情点“单独限制”，或控制台执行：

```text
/padmin playtime player <玩家> <分钟> [休息分钟]
/padmin playtime player <玩家> off
/padmin playtime player <玩家> global
```

- 单独设置优先于全局，且**全局关闭时单独限制仍然生效**
- 分钟填 `0` 或 `off` = 该玩家单独不限
- 休息分钟填 `0` = 跟随全局休息时间
- `global` = 取消单独设置，恢复跟随全局
- 设置保存在该玩家的 `plugins/PlayerAdminGUI/players/<uuid>.yml`

---

## 四、控制台命令

控制台不需要进游戏，直接输入：

| 命令 | 作用 |
|---|---|
| `/padmin` | 控制台帮助 |
| `/padmin web` | 显示网页地址 |
| `/padmin token` | 显示连接令牌 |
| `/padmin info <玩家>` | 查看玩家档案 |
| `/padmin kick <玩家> [原因]` | 踢出玩家 |
| `/padmin ban <玩家> [天数] [原因]` | 封禁玩家，0 或省略天数 = 永久 |
| `/padmin unban <玩家>` | 解除玩家封禁 |
| `/padmin banip <IP> [天数] [原因]` | 封禁 IP |
| `/padmin unbanip <IP>` | 解除 IP 封禁 |
| `/padmin playtime on <分钟> [休息分钟]` | 启用时间限制 |
| `/padmin playtime off` | 关闭时间限制并清空休息 |
| `/padmin wipe <玩家> confirm` | 删除玩家全部数据 |
| `/padmin reload` | 重载配置 |

游戏内输入 `/padmin` 仍可打开箱子管理界面；不习惯网页时也能用。

---

## 五、配置文件

`plugins/PlayerAdminGUI/config.yml` 主要段落：

```yaml
api:
  enabled: true          # 是否开启网页管理端
  bind: "0.0.0.0"        # 监听地址
  port: 8720             # 网页端口
  token: ""              # 当前令牌
  rotate-token-on-start: true   # 每次启动更新令牌；群组服共用令牌时改 false

client-download:
  enabled: true          # 登录网页后显示客户端下载窗口

playtime:
  enabled: false         # 默认不限制
  limit-minutes: 0       # 单次在线上限，0 = 不限制
  rest-minutes: 10       # 休息分钟
  check-seconds: 30      # 检查间隔
  kick-message: "&e本次游戏时间已到上限，请休息 {rest} 分钟后再回来。"

wipe:
  easybot:
    auto: true
    folders: ["EasyBot", "EasyBots"]
    yaml-keys:
      - "plugins/EasyBot/bindings.yml#bindings.{player}"
      - "plugins/EasyBot/bindings.yml#bindings.{uuid}"
      - "plugins/EasyBot/config.yml#bind.{player}"
```

修改端口 / 令牌后执行 `/padmin reload` 并重启服务器。网页静态页在 jar 内，替换 jar 后需重启。

---

## 六、权限

| 权限 | 默认 | 作用 |
|---|---|---|
| `padmin.use` | OP | 使用管理命令 / 游戏内界面 |
| `padmin.manage` | OP | 踢出、封禁、解禁等 |
| `padmin.wipe` | OP | 删除玩家数据 |
| `padmin.reload` | OP | 重载配置 |
| `padmin.playtime.bypass` | 无 | 不受时间限制 |

---

## 七、客户端下载（内置在 jar 中）

Windows / Android 客户端已经打进插件 jar，**不放在单独的客户端 zip 里，也不从豆包或其他外部网盘下载**。第一次打开下载窗口时，插件会自动把内置文件释放到：

```text
plugins/PlayerAdminGUI/clients/
├── PlayerAdminGUI-Client-1.2.0.exe
└── PlayerAdminGUI-Android-1.2.0.apk
```

登录网页后打开 **设置与令牌 → 客户端下载**，即可看到 Windows / Android 两个下载入口。下载请求会校验当前登录令牌，由插件从服务端本地直接流式输出，支持断点续传。

- **Windows**：64 位 Windows 10 / 11，下载后双击运行，无需安装；未签名，SmartScreen 提示时点“更多信息 → 仍要运行”。
- **Android**：Android 7.0 及以上，下载 APK 后按系统提示安装；需要在系统设置中允许“安装未知应用”。
- 客户端只是网页外壳，不保存玩家数据；服务端仍必须运行本插件 jar，电脑/手机必须能访问服务端 8720 端口。
- **不留连接记录**：Windows / Android 客户端都不持久化服务器地址、登录令牌、Cookie 或网页缓存；关闭程序/卸载后不会自动填回上次连接，桌面端临时会话目录也会清理。
- 如果手动删除了 `plugins/PlayerAdminGUI/clients/`，重新打开下载窗口会自动从 jar 再解压出来。

> 因为客户端内置，1.2.0 的 jar 约 80 MB；这是离线可用、不依赖外部网盘的代价。

---

## 八、数据与备份

插件数据目录：`plugins/PlayerAdminGUI/`

- `config.yml`：网页端口、令牌、清理规则
- `playtime.yml`：时间限制开关与时长
- `players/<uuid>.yml`：玩家档案、累计在线、备注、行为记录

升级或删档前建议备份整个 `plugins/PlayerAdminGUI/` 和世界文件夹。

---

## 九、常见问题

**网页打不开？**
确认服务端已完全启动、控制台出现“网页管理端已启动”，防火墙放行 8720；云服务器还要检查安全组。

**提示令牌错误？**
服务端每次启动都会换新令牌，请用 `/padmin token` 重新复制当前令牌；注意不要带空格。

**玩家到点被踢，是封禁吗？**
不是。时间限制只写入休息状态，休息结束自动放行；封禁才会出现在封禁中心。

**移动 jar 后图标变了？**
现在只交付 jar，不再有 exe 图标问题。网页界面不依赖任何本地程序。

---

界面预览见 `界面预览/` 文件夹；源码见 `源码/` 文件夹。
