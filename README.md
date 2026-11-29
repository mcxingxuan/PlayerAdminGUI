# PlayerAdminGUI

PlayerAdminGUI 1.0.0 · Web‑Based Admin Panel

1. Requires a Minecraft server running Java 21 (Paper / Purpur / Spigot / Folia 1.21.x-26.3).
2. Place PlayerAdminGUI-1.0.0.jar into the server plugins/ folder.
3. Start the server normally. The console automatically prints the local IP, web address and connection token, for example:
   Web admin panel started: http://192.168.1.10:8720/
   Web access token: xxxxxxxx
4. Open the printed address in your browser and enter the token to manage the server (auto‑detected server IP is also shown on the settings page).
   A new token is generated and saved to config.yml on every server restart. Old web sessions will redirect back to the login page; log in again using the new token.

Available console commands:
/padmin web, /padmin token, /padmin info <player>,
/padmin kick|ban|unban <player>, /padmin banip|unbanip <IP>,
/padmin playtime on <minutes> [break‑minutes] / off, /padmin wipe <player> confirm.

Install as Desktop / Mobile App (PWA):
- Chrome / Edge: Open the web page → go to "Settings & Token → Install to Desktop", or click the install icon next to the address bar.
- Android Chrome: Menu → "Install app" / "Add to Home screen".
- iPhone / iPad Safari: Share button → "Add to Home Screen".

Installation prerequisites: Browser requires HTTPS or localhost. Regular HTTP works for management but hides the PWA install button. To enable installation, use Nginx / Caddy as HTTPS reverse proxy pointing to port 8720.
Once installed, it runs in a standalone window without an address bar. The UI and cached snapshot data load offline; live server data requires network connectivity.

Notes:
- Playtime restriction is disabled by default; no automatic player kicks.
- Default web port is 8720. Open this port in firewalls / security groups for public access and restrict access to administrator‑only IP addresses.
- Cloud host / NAT environments may detect internal LAN IP. Use your public IP or domain name for external access.
- Wiping player data is irreversible. Related EasyBot / SimpleBot bindings and config entries will also be cleared.
- See Documentation.md for full details.

PlayerAdminGUI 1.0.0 · 网页管理端

1. 需要 Java 21 的 Minecraft 服务端（Paper / Purpur / Spigot / Folia 1.21.x）。
2. 把 PlayerAdminGUI-1.0.0.jar 放进服务端 plugins/ 文件夹。
3. 正常启动服务器，控制台会自动打印本机 IP、网页地址和连接令牌，例如：
   网页管理端已启动: http://192.168.1.10:8720/
   网页管理令牌: xxxxxxxx
4. 浏览器打开上面的地址，填入令牌即可管理（设置页也会显示自动获取的服务器 IP）。
   每次重启服务端都会生成新令牌并写入 config.yml；旧网页会自动退回登录页，用新令牌重新登录即可。
5. 控制台也能用：/padmin web、/padmin token、/padmin info <玩家>、
   /padmin kick|ban|unban <玩家>、/padmin banip|unbanip <IP>、
   /padmin playtime on <分钟> [休息分钟] / off、/padmin wipe <玩家> confirm。

安装为桌面 / 手机 App（PWA）：
- Chrome / Edge：打开网页后点“设置与令牌 → 安装到桌面”，或地址栏右侧的安装图标。
- Android Chrome：菜单 → “安装应用” / “添加到主屏幕”。
- iPhone / iPad Safari：分享按钮 → “添加到主屏幕”。
- 安装条件：浏览器要求 HTTPS 或 localhost。普通 HTTP 地址仍可正常管理，但不会出现安装入口；需要安装时用 Nginx/Caddy 套 HTTPS 域名反向代理到 8720。
- 已安装后独立窗口运行、无地址栏；断网时仍能打开界面并显示上次数据快照，实时数据需要联网。

注意：
- 默认时间限制是关闭的，不会踢人。
- 网页端口默认 8720；公网访问请在防火墙/安全组放行，并只给管理员 IP。
- 云主机/NAT 后面自动检测到的是内网 IP，跨公网访问请用公网 IP 或域名。
- 删除玩家数据不可恢复，会同时清理 EasyBot / SimpleBot 绑定与配置项。
- 详细说明见 说明文档.md。

其他链接：

https://dazzlingshadow.rth1.xyz
