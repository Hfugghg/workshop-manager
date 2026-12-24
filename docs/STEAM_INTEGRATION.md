# Steam 接入与权限边界（STEAM_INTEGRATION）

- 版本：0.2.4-draft（2026-12-25 同步订阅列表、QueryFiles 现状）
- 记录日期：2026-12-22（2026-12-23 更新 Android 真机、PICS 游戏列表）
- 所有"已验证"条目均在本机实测或核对公开源码/官方文档；标注"未验证"的条目不得当作结论使用。
- **已放弃的候选方案**：steamcmd、Box64/Termux/proot/steamcmd-arm64、独立 DepotDownloader 以及 Steamworks `ISteamUGC` 均不再采用；相关条目仅作为历史实测记录保留，JavaSteam 是唯一的下载后端。

## 1. 能力矩阵

| 能力 | 是否需要登录 | 状态 | 说明 |
| --- | --- | --- | --- |
| 工坊搜索/标签/排序/分页 | 否 | ✅ 已验证（桌面 + Android） | `GET https://steamcommunity.com/workshop/browse/?appid=<appId>&browsesort=trend&section=readthedocs&searchtext=<词>&p=<页>`（HTML，约 29–30 条/页；支持 `searchtext` 搜索与 `p` 翻页）；从 `sharedfiles/filedetails/?id=` 链接 + `img alt/src` 解析标题/ID/预览图；无工坊应用返回 HTTP 500，空结果返回 200 无条目；注意限频 |
| 已拥有游戏/应用列表 | 是 | ✅ 已验证（桌面 + Android，2026-12-23） | 许可证列表（`LicenseListCallback`）→ `SteamApps.picsGetProductInfo` 包信息（`appids`）→ 应用信息（`common.name` / `common.type` / `workshop_visible`）；解析出账号已拥有的 `game`/`application` 及其中 `workshop_visible=1` 的应用；桌面约 12 s、Android 约 8 s；部分应用未知/需 token |
| 资源批量详情 | 否 | ✅ 已验证 | `POST https://api.steampowered.com/ISteamRemoteStorage/GetPublishedFileDetails/v1/`（免 key，批量 `publishedfileids[0..n]`） |
| 预览图下载 | 否 | ✅ 已验证 | `images.steamusercontent.com` 直连可用 |
| 下载工坊文件 URL | — | ❌ 不存在 | 详情接口 `file_url` 为空（`hcontent_file` 有值，但只是 UGC 句柄，需要账号协议换取内容） |
| Steam 身份验证 | 是 | ✅ 流程可用 | OpenID 302 → 登录页；只返回 SteamID64，不提供下载授权 |
| 用户订阅列表 | 是 | ✅ 已验证（Android 已实现，2026-12-23） | 账号协议 `PublishedFile.GetUserFiles`（`WorkshopApi.kt`）；未登录的 `myworkshopfiles?browsefilter=mysubscriptions` 页面仍 302 → 登录页，不使用 |
| 账号协议下载工坊物品（steamcmd） | 是 | ✅ 实测通过（历史记录，已放弃该方案） | 需拥有对应 App；订阅与否均可下载；结果与 Steam 库一致 |
| 匿名账号下载工坊物品 | 匿名 | ❌ 实测失败（历史记录） | 两次 `Download item ... failed (No Connection)` |
| JavaSteam 账号协议下载（JVM/Android） | 是 | ✅ 实测通过（Windows JVM 2026-12-22；Android 真机 2026-12-23） | fork `1.8.0-wm2` 修复 3 个上游缺陷（文件类型、CDN token、Android BC provider）。桌面：QR 登录 + `PubFileItem` 下载，SHA-256 与 steamcmd 一致。Android 真机（Android 17）：凭证登录、缓存 token 登录、工坊列表、下载（`file_size` 与 Steam API 一致），见 [JAVASTEAM_NOTES.md](JAVASTEAM_NOTES.md)、[ANDROID_PROBE.md](ANDROID_PROBE.md) |
| `IPublishedFileService/QueryFiles`（Web API） | key | ❌ 不用 | 无 key 返回 403；需要 Web API key；不提供文件下载。应用改用 CM 账号协议的 `PublishedFile.QueryFiles`（免 key、需登录，见 `JAVASTEAM_FEATURES.md`） |
| `ISteamRemoteStorage/GetUGCFileDetails` | key | ❌ 不可用 | 无 key 403；不适用于工坊文件内容下载 |
| `ISteamUGC`（Steamworks SDK） | 是 + Steam 客户端 | ❌ 不可用于第三方独立客户端 | `DownloadItem` 绑定运行中的 App 上下文与 Steam 客户端；`SteamAPI_Init` 要求本机客户端与拥有许可 |

## 2. 实测记录

### 2.1 公开接口（匿名）

- 搜索/标签/翻页：`browse/?appid=<appId>` 返回 200，可分页、按标签和搜索词筛选；2026-12-23 复核 `searchtext=4k` 返回 27 条、`browsesort=mostrecent` 30 条、`p=2` 为下一页；页面为 SSR 新样式，物品锚点形如 `<a href="https://steamcommunity.com/sharedfiles/filedetails/?id=<id>"><img src="..." alt="标题">`，每个物品出现两次链接需去重；非工坊应用（如 480）返回 500。（这是免登录网页能力；Android 发现页实际走登录后的 CM `PublishedFile.QueryFiles`，网页解析目前只用于标签目录 `workshop/TagCatalog.kt`。）
- `GetPublishedFileDetails` 返回字段：
  `creator`、`creator_app_id`、`consumer_app_id`、`filename`、`file_size`、`file_url`（常为空）、`hcontent_file`、`preview_url`、`title`、`description`、`time_created`、`time_updated`、`subscriptions`、`favorited`、`tags`（游戏自定义的标签）。
- 物品详情 HTML 连续访问会 429；`myworkshopfiles?browsefilter=mysubscriptions` 302 → 登录页。

### 2.2 steamcmd（Windows 本机，历史记录，已放弃）

- 安装：官方 `steamcdn-a.akamaihd.net/client/installer/steamcmd.zip`；首次登录需经代理（CM 协议不走系统代理，也无 `-proxy` 参数）。
- **已登录账号下载**：
  - `steamcmd +login <user> +workshop_download_item <appId> <id> +quit` → 成功，目录与 Steam 库中已订阅物品逐字节一致（SHA-256）。
  - 未订阅、不在本地库的物品同样成功。结论：只要账号拥有对应 App，按 ID 下载不要求先订阅。
  - 缓存凭证后可以非交互执行；凭证位于 `config/config.vdf`（含 refresh token，敏感文件）。
- **匿名账号**：
  - `steamcmd +login anonymous +quit` → `Connecting anonymously to Steam Public...OK`。
  - `+login anonymous +workshop_download_item <appId> <id> +quit` → 连续两次 `ERROR! Download item ... failed (No Connection)`。结论：匿名只能做目录层操作，无法下载需要所有权的 App 的物品。
- 下载目录：`steamapps/workshop/content/<appId>/<publishedFileId>/`；目录内容由各游戏决定。

### 2.3 JavaSteam 1.8.0（源码核对 + 实测，2026-12-22）

- 仓库：<https://github.com/Longi94/JavaSteam>，MIT；Maven Central：`in.dragonbra:javasteam:1.8.0`、`in.dragonbra:javasteam-depotdownloader:1.8.0`（1.8.0 tag 发布于 2025-12-24）。
- 依赖：BouncyCastle `bcprov-jdk18on`、`protobuf-java`（直接用 protobuf builder 时）、XZ For Java、`zstd-jni`（Android 使用 aar）。
- 下载 API（`javasteam-depotdownloader`）：
  - `PubFileItem(appId, pubFile, installDirectory)`：按 PublishedFileId 下载（正是本项目的场景）；
  - `UgcItem(appId, ugcId, installDirectory)`：按 UGC 句柄下载（匿名账号无法查询 UGC 详情）；
  - `AppItem`：按 App/Depot 下载；
  - 进度/错误通过 `IDownloadListener` 回调；`DepotDownloader.add(...)` / `awaitCompletion()`。
- `downloadPubFile` 流程：`getPublishedFileDetails` → 若为 `Collection` 递归展开子项 → `file_url` 非空走 Web 下载；否则用 `hcontent_file` 作为 manifest ID 走 `downloadApp(..., isUgc = true)`（与 SteamRE/DepotDownloader 的 `-pubfile` 流程一致）。
- 权限检查：`accountHasAccess(appId, depotId)` 基于账号许可证（匿名固定查 license 17906），不通过则尝试免费许可，再失败则抛 `App <id> (<name>) is not available from this account.`。
- 登录：`SteamAuthentication.beginAuthSessionViaQR(...)` → `QrAuthSession`（扫码）与 `beginAuthSessionViaCredentials(...)`（账号密码 + 认证器回调）；`AuthPollResult` 提供 `accountName` 与 `refreshToken`；sample 023 使用 `LogOnDetails(username, accessToken = refreshToken, shouldRememberPassword = true)` 免密登录。
- **实测结果（Windows JVM，见 [JAVASTEAM_NOTES.md](JAVASTEAM_NOTES.md)）**：
  - QR 扫码登录成功（保存 refreshToken；之后可免扫码登录）；登录后拿到账号许可证列表。
  - `PubFileItem` 下载成功，各文件的 SHA-256 与 steamcmd 下载结果完全一致。
  - 需要绕过 JavaSteam 1.8.0 的三个缺陷：① `EWorkshopFileType.from(0)` 返回 `First` 而支持的集合只有 `Community`，导致不带 `file_type` 的物品被静默跳过；② CDN auth token 以 `?` 开头未剥离，URL 变成 `?%3Fauth_key=...`，CDN 返回 403；③ Android 系统同名 `BC` provider 导致 SHA-1 不可用（fork wm2 修复）。另：`UgcItem` 路径调用 `getUGCDetails` 会在 10 s 后超时，不可用。
  - 协议行为补充：认证成功后 `LogOn` 可能返回 `TryAnotherCM / Invalid`，需重连后复用 token 重试；CM WebSocket（Ktor CIO）不经由配置的 OkHttpClient（HTTP 代理只作用于认证 HTTP/CDN 等 OkHttp 请求），且没有连接超时，应用侧需加看门狗；部分 CM 候选节点失败，`SmartCMServerList` 会标 BAD 并轮换。

### 2.4 已拥有游戏/应用与 Android 真机（2026-12-23）

- PICS 游戏列表（桌面 `OwnedGamesProbe` 与 Android `android-app` 实测）：许可证 `packageID` 每批 100 个请求包信息，提取 `appids` 去重 → 每批 200 个请求应用信息；`common.type` 包含 `Game`/`game`、DLC、Tool、Config、Demo、Application、Music 及少量未知；过滤 `game`/`application` 后递归查找 `workshop_visible=1`（支持工坊的应用 KV 含 `workshop=1`、`workshop_visible=1`、`workshopdepot`）。桌面总耗时约 12 s（包 2.6 s + 应用 9.2 s）。
- Android 真机（Android 17，系统级代理 TUN）：凭证登录 + Steam 手机确认成功；AndroidKeyStore AES-GCM 缓存 refresh token 后免密登录多次成功；首次 CM 连接因候选节点失败重试约 12–40 s 后连上；下载成功，`file_size` 与 `GetPublishedFileDetails` 一致。详情见 [ANDROID_PROBE.md](ANDROID_PROBE.md)。

### 2.5 Steamworks 文档结论

- `ISteamUGC::DownloadItem()` 确实存在，但无 appid 参数；`DownloadItemResult_t` 的 `m_nAppID` 说明其上下文是"正在运行的 App"。独立第三方 App 无法以此下载其他 App 的内容。
- `SteamAPI_Init()` 依赖 `steam_appid.txt` 与本机 Steam 客户端/许可；`GetUGCFileDetails`、`QueryFiles` 为需要发布者 API key 的 Web API。均不适用于"手机独立 App 下载工坊文件"。

## 3. 对初稿（0.1.0）的勘误

| 初稿内容 | 更正 |
| --- | --- |
| "Steamworks Adapter：研究通过 Steamworks SDK 的 ISteamUGC 接口实现下载和订阅管理"（虽已注明有限制） | 结论明确：**独立第三方客户端不可行**，不列为下载后端。 |
| 待验证问题 2："匿名登录是否能够满足常见下载需求？" | 已实测：匿名可浏览元数据，但**不能下载需要所有权的 App 的物品**（steamcmd 报 `failed (No Connection)`）；下载必须登录且拥有对应 App。 |
| 待验证问题 6："是否存在比 SteamCMD 更合适的官方 UGC 接入方式？" | 已确认没有官方可用的独立客户端下载接口；**非官方但更合适的是 JavaSteam**（纯 JVM，Android 可直接用）或 SteamKit2/DepotDownloader（.NET）。 |
| 第 4.3 节 FEX-Emu | FEX 面向 x86_64；官方 steamcmd 是 **x86 32 位**，应使用 Box64 的 Box32 或 box86（`steamcmd-arm64` 用的就是 Box64/Box32），FEX 不适用。 |
| "跨设备同步 / Remote Adapter"（P2） | 保留为可选项；按硬性约束，Android 端必须能完全独立工作，远程服务不得是必需组件。 |
| "优先使用官方接口" | 浏览可用公开接口；下载没有官方独立客户端接口，需在文档中明确使用非官方账号协议（JavaSteam / steamcmd）并提示风险。 |
| 数据模型只有 `WorkshopItem`/`DownloadTask`/`Collection` | 补充：远端元数据与本地安装分离、账号会话/令牌、Steam 订阅与本地收藏分表、状态机与唯一约束（见 [DATA_MODEL.md](DATA_MODEL.md)）。 |

## 4. 登录方式与凭证安全

| 方式 | 支持方 | 说明 |
| --- | --- | --- |
| 二维码扫码（推荐） | JavaSteam `beginAuthSessionViaQR` | 手机 Steam App 扫码确认，客户端不接触密码；适合手机端。（独立 DepotDownloader 3.4.0 的 `-qr` 仅下载到本地工具目录，未运行、未集成，已放弃） |
| 账号名 + 密码 + Steam Guard | JavaSteam（steamcmd 仅历史验证用） | 密码只在内存中用于登录；Steam Guard 需要 UI 输入验证码或确认推送 |
| refresh token 复用 | JavaSteam（`LogOnDetails.accessToken`） | 加密存于 Android KeyStore / 桌面系统钥匙串；失效后重新登录 |
| 匿名 | JavaSteam（历史实测 steamcmd 同结论） | 只能浏览，不能下载需要所有权的物品 |

- 任何日志、崩溃报告、数据库都不得记录密码、refresh token、API key。
- 本地验证工具缓存（如 steamcmd 的 `config.vdf`）可能含测试账号的 refresh token，属于敏感文件，不提交、不分享。

## 5. 风险与合规边界

1. **非官方客户端**：JavaSteam、SteamKit2/DepotDownloader、steamcmd 均非 Valve 认可的移动端接入方式；存在账号风控、协议变更、登录页/接口反爬调整导致失效的可能。应用内应明示"非官方工具，风险自担"。
2. **不绕过权限**：仅下载当前登录账号有权访问的工坊内容；不实现盗版/共享账号/绕过付费或私密内容限制。不搭建内容镜像站，不未经授权再分发创作者作品。
3. **许可证**：
   - JavaSteam：MIT（可商用/闭源使用，保留版权声明）。
   - SteamKit2：LGPL-2.1；DepotDownloader：GPL-2.0（不直接并入代码，只参考流程）。
   - steamcmd：Valve 闭源二进制（已放弃采用，仅作历史验证工具，不随应用分发）。
   - Box64：MIT；`steamcmd-arm64` 仓库：MIT（相关路线已放弃，仅存档）。
4. **接口限频**：`steamcommunity.com` HTML 页面会 429；浏览与详情应优先走批量 API + 缓存 + 退避，控制请求频率。

## 6. 初稿"当前需要验证的关键问题"答复

1. **SteamCMD 是否能够稳定下载 创意工坊的公开资源？** 历史记录：已验证单个物品可稳定下载（订阅与非订阅各一例，哈希一致）；steamcmd 路线已放弃，不再补测。
2. **匿名登录是否能够满足常见下载需求？** 不能。匿名只能浏览；下载必须登录且拥有对应 App。
3. **登录账号后，能否可靠获取用户自己的订阅资源列表？** 已验证：账号协议 `PublishedFile.GetUserFiles` 可行，Android 订阅页已使用；带登录态 Cookie 的网页路线（`myworkshopfiles?browsefilter=mysubscriptions`）未采用。另通过 PICS 列出账号拥有的游戏/应用（见 2.4）。
4. **SteamCMD 下载结果是否能够直接用于对应应用？** 历史记录：下载目录结构与 Steam 客户端一致，文件与 Steam 库字节一致（实际加载未测）；steamcmd 路线已放弃。当前 Android 端保存到 `下载/WorkshopManager/<标题> (<ID>)/`。
5. **FEX 和 Box64 在目标 ARM64 设备上的兼容性如何？** 若采用 JavaSteam，Android 端不再需要任何 x86 兼容层；`steamcmd-arm64` 方案已放弃，仅作为历史附录保留，详见 [steamcmd-arm64-android-plan.md](steamcmd-arm64-android-plan.md)。
6. **是否存在比 SteamCMD 更合适的官方 UGC 接入方式？** 没有官方方案；社区实现中 JavaSteam 最贴合本项目（纯 JVM、二维码登录、内置 DepotDownloader 模块）。
7. **是否需要独立的远程下载服务？** 不需要，也不应作为必需项；仅保留可选 Remote Adapter。
