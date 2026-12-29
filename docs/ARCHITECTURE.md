# 架构设计（ARCHITECTURE）

- 版本：0.2.5-draft（2026-12-26：同步 Kotlin Multiplatform 模块划分与桌面专用页面）
- 适用：Workshop Manager（Kotlin + Compose Multiplatform；代码结构见 [ANDROID_PROBE.md](ANDROID_PROBE.md)）
- 关联：[README](../README.md)、[STEAM_INTEGRATION](STEAM_INTEGRATION.md)、[DATA_MODEL](DATA_MODEL.md)、[ROADMAP](ROADMAP.md)

> **当前实现（2026-12-26）**：`android-app/core` 是 Kotlin Multiplatform 模块。`commonMain` 放领域模型、控制器与契约；`jvmShared`（Android、Windows、Linux 共用）放 Steam 会话、查询、下载、内容读取和全部 Compose 界面。平台能力只有两个接口：`platform/AppPlatform`（目录、配置、密钥、网络状态、下载保活）和 `ui/PlatformUi`（分享、剪贴板、返回、全屏、媒体与网页预览等）。Android 实现在 `android-app/app`，桌面实现在 `desktop-app`；支持新系统只需实现这两个接口中与系统相关的部分。Steam CM 连接在需要代理时改用 `steam/ProxyConnection.kt`（JavaSteam 自带连接不支持代理）。
>
> **桌面专用页面**：宽窗口（≥840dp）下，桌面端可以用自己的页面替换手机页面（`ui/nav/DesktopPages` 接口，实现在 `core/src/desktopMain` 的 `ui/desktop/`），数据和操作仍与手机页面共用（如 `SubscriptionActions`）。目前替换了侧栏和订阅页。
> - §2 的 `repository` 命名、SQLDelight 存储仍是**目标设计**，尚未落地。实现结构见 [ANDROID_PROBE.md](ANDROID_PROBE.md)。
> - §6 / §7 中与当前实现不同的细节（本地目录、任务状态名）已在对应位置注明现状。

## 1. 设计约束

- Android 端必须**完全独立**（无 PC、无常开设备、无必需远程服务）；桌面端 Windows / Linux 使用同一套 Kotlin 代码。
- 下载需要 Steam 账号且账号拥有目标 App。
- 密码不落盘；登录态用 refresh token，存入平台安全存储。
- 下载后端与 UI/业务逻辑解耦，可替换、可扩展（P2 多后端）。

## 2. 总体架构

```text
┌──────────────────────────── 客户端（Kotlin Multiplatform + Compose） ────────────────────────────┐
│                                                                                                │
│  UI 层（commonMain：Compose Multiplatform）                                                     │
│    ├─ 浏览/搜索/标签/排序页                                                                     │
│    ├─ 资源详情页（预览图、描述、作者、大小、状态）                                                │
│    ├─ 下载队列页（进度、暂停/继续/重试）                                                         │
│    ├─ 本地资源库（查看/删除/导出/校验）                                                          │
│    ├─ 订阅管理（Steam 账号侧）与收藏管理（本地）                                                  │
│    └─ 设置与登录页（扫码 / 账号密码 + Steam Guard）                                              │
│                                                                                                │
│  领域/数据层（commonMain）                                                                      │
│    ├─ repository：WorkshopRepository / LibraryRepository / SubscriptionRepository / CollectionRepository │
│    ├─ metadata：公开工坊搜索（HTML 解析） + GetPublishedFileDetails 批量详情                       │
│    ├─ download：DownloadQueue、任务状态机、重试与并发控制、文件校验                                │
│    └─ storage：SQLDelight（SQLite）、文件系统布局、KeyStore/凭据存储                               │
│                                                                                                │
│  平台层（expect/actual）                                                                        │
│    ├─ androidMain：Android KeyStore、通知/前台服务（下载）、存储目录、网络代理                   │
│    └─ desktopMain（JVM）：系统钥匙串/加密文件、下载目录                                          │
└──────────────────────────────────────────┬─────────────────────────────────────────────────────┘
                                           │  DownloadBackend 接口
          ┌────────────────────────────────┬────────────────────────────────┐
          │                                │                                │
  JavaSteamAdapter（唯一后端）       RemoteAdapter（P2 可选）
  JVM/Android 通用                   连接另一台设备（默认关闭）
  in.dragonbra:javasteam:1.8.0-wm3   不得作为 Android 必需项
  + javasteam-depotdownloader
          │
          ▼
  本地资源存储（SQLite + 文件目录）
```

## 3. 下载后端适配器

统一接口（概念）：

```kotlin
interface DownloadBackend {
    val id: String
    val capabilities: BackendCapabilities   // 登录方式、是否支持桌面/Android、并发、恢复等
    suspend fun login(method: LoginMethod): AccountSession   // QR / 凭证 + Steam Guard / 复用 refresh token
    suspend fun fetchDetails(appId: Int, ids: List<Long>): List<WorkshopItem>
    suspend fun fetchSubscriptions(appId: Int): List<Long>   // 未验证是否所有后端都支持
    suspend fun download(request: DownloadRequest, listener: DownloadListener): DownloadResult
    suspend fun cancel(taskId: String)
}
```

### 3.1 JavaSteamAdapter（主实现，Android + Windows + Linux）

- 依赖：本地 fork `in.dragonbra:javasteam:1.8.0-wm3` 与 `in.dragonbra:javasteam-depotdownloader:1.8.0-wm3`（源码 `third_party/JavaSteam`，单独仓库 <https://github.com/Hfugghg/JavaSteam>，MIT，基于上游 1.8.0）；另需 BouncyCastle `bcprov-jdk18on`、`protobuf-java`、XZ For Java、`zstd-jni`（Android 用 aar）、OkHttp、Ktor（CM WebSocket）。
- fork 修复（必须）：`EWorkshopFileType.First` 加入支持类型；CDN auth token 前导 `?` 剥离；Android 先移除系统 `BC` provider 再注册 BouncyCastle（否则 SHA-1 不可用导致下载失败）。
- 下载：用 `PubFileItem(appId, pubFileId, installDirectory)`（不用 `UgcItem`），内部流程：`getPublishedFileDetails` → 集合类型展开子项 → `hcontentFile` 作为 manifest → `downloadApp(..., isUgc = true)`，与 SteamRE/DepotDownloader 同构。
- 权限：源码 `accountHasAccess()` 会查账号许可证列表（匿名账号固定查 license 17906），无权限时抛 `App <appId> is not available from this account.` —— 即必须拥有对应 App 的许可证边界。
- 登录：`SteamAuthentication.beginAuthSessionViaQR(...)`（`QrAuthSession`）扫码登录，或 `beginAuthSessionViaCredentials(...)` + 自定义 `IAuthenticator`（手机令牌/邮箱验证码对话框 + 手机确认）；`AuthPollResult` 返回 `accountName` + `refreshToken`。后续用 `LogOnDetails(username, accessToken = refreshToken, shouldRememberPassword = true)` 免密登录。`TryAnotherCM` 时重连复用 token 重试；断线后自动重连并重新登录；CM WebSocket 无超时，需 12 s 看门狗。
- 已拥有应用：`SteamApps.picsGetProductInfo` 由许可证包解析 `appids`，再查应用 `common.name` / `common.type` / `workshop_visible`；桌面与 Android 均已验证（解析账号已拥有的应用及支持工坊的应用）。
- 优点：纯 JVM/Kotlin，Android arm64 原生运行，无需 Box64/proot/rootfs；与客户端同一语言/进程，可做进度回调、取消、并发；与桌面端完全共享代码。
- 已验证与剩余风险：
  - Android 真机（Android 17）已跑通凭证登录、缓存 token 登录、工坊浏览与工坊物品下载，见 [ANDROID_PROBE.md](ANDROID_PROBE.md)。
  - 部分 CM 候选节点连接失败或握手无响应，首次连接可能耗时数十秒；已加超时看门狗与自动重连。
  - 取消/断点续传、分块校验、失败重试的粒度需查看 `IDownloadListener` 与 `DepotDownloader` 的实际能力再封装。
  - Steam 协议变更可能导致库失效（非官方客户端通用风险）。

### 3.2 SteamCMDAdapter —— 已放弃（仅历史记录）

早期候选方案。Windows 实测曾验证：管理官方 `steamcmd` 子进程执行 `steamcmd +login <账号> +workshop_download_item <appId> <id> +quit`，缓存凭证后可非交互登录，拥有对应 App 即可下载订阅/非订阅物品，文件与 Steam 库一致（SHA-256）。

局限：没有二维码登录；匿名账号不能下载需要所有权的 App 的物品（实测 `failed (No Connection)`）；需分发/引导安装官方 steamcmd（约 180 MB，首次自更新）；Android 不能直接运行（需 Termux/proot + Box64 + Debian rootfs）。

结论：JavaSteam 已在 Windows JVM 与 Android 真机完成登录、浏览与下载，统一作为唯一下载后端。**不实现 SteamCMDAdapter**，`steamcmd-arm64` / Box64 / Termux / proot 与独立 DepotDownloader 等候选路线一并放弃；本文档只保留其历史验证结论，详见 [STEAM_INTEGRATION.md](STEAM_INTEGRATION.md) 与 [steamcmd-arm64-android-plan.md](steamcmd-arm64-android-plan.md)（历史附录）。

### 3.3 SteamworksAdapter —— 已否决

初稿计划研究 `ISteamUGC` 实现下载与订阅。核对官方文档与接口语义后确认：

- `ISteamUGC::DownloadItem()` 无 appid 参数，依赖**运行中的 Steam 客户端上下文**（当前运行的 AppID、登录用户、许可证）；`DownloadItemResult_t` 还带有 AppID 供比对。
- `SteamAPI_Init()` 需要 `steam_appid.txt` 与本机 Steam 客户端；第三方独立 App 无法把自身伪装成目标 App 去调用该 App 的 UGC 接口。
- `GetUGCFileDetails`、`QueryFiles` 需要 Web API key，且不提供下载文件本身。

结论：不设该适配器，相关调研结论沉淀在 [STEAM_INTEGRATION.md](STEAM_INTEGRATION.md)。

### 3.4 RemoteAdapter（P2 可选）

- 允许客户端连接另一台设备上的下载服务（例如 Linux NAS、家里的 Linux/Windows 主机），共享下载目录。
- 仅作为高级用户选项，**默认关闭**；Android 端的全部功能必须在无远程服务时完整可用。

## 4. 登录与会话

| 项 | 方案 |
| --- | --- |
| 首选登录 | JavaSteam QR 登录：`beginAuthSessionViaQR` 获取二维码/URL → 用户用手机 Steam App 扫码确认 → `pollingWaitForResult()` 得 refreshToken |
| 备选登录 | 账号名 + 密码（RSA 公钥加密传输）+ Steam Guard（邮箱/手机令牌/确认） |
| 会话持久化 | 保存 `accountName` + `refreshToken`（+ `steamId64` 展示用）；Android 存 Android KeyStore 加密项，桌面存系统钥匙串或本地加密文件；数据库只存引用键 |
| 密码 | 仅在登录流程内存中使用，绝不写入数据库/磁盘/日志 |
| 失效处理 | 令牌失效 → 标记会话过期 → 引导重新扫码/登录；下载任务进入 `WAITING_AUTH` 而不是直接失败丢弃 |
| 多账号 | 预留：以 `accountKey` 区分会话与订阅；同一时刻下载后端只激活一个会话 |
| 代理 | Android 端走系统网络或代理应用 TUN（已在 Android 真机验证）；应用内 OkHttp 代理只作用于认证 HTTP/CDN/页面请求；JavaSteam 1.8.0 的 CM WebSocket 使用 Ktor CIO，不走 OkHttp 代理 |
| 连接与重试 | 12 s 连接看门狗；未认证断线/坏 CM 节点自动重试；`TryAnotherCM` 重连后复用 token 重试（≤5 次）；登录后意外断线自动重连并重新登录 |

## 5. 浏览与元数据

- 搜索/标签/分页：设计上解析 `https://steamcommunity.com/workshop/browse/?appid=<appId>&browsesort=trend&section=readthedocs&searchtext=...&p=N` 的 HTML（桌面与 Android 均可用；每页约 29–30 条；正则提取物品 ID/标题/预览图并解码 HTML 实体；无工坊应用返回 500；注意反爬与限频）。**现状**：Android 发现页的搜索/排序/标签筛选改走登录后的 CM 账号协议 `PublishedFile.QueryFiles`（以及“我的收藏”的 `GetUserFiles`），网页解析只用于标签目录（`workshop/TagCatalog.kt`）；匿名 HTML 能力仅作为匿名/无登录场景的参考方案保留。
- 已拥有游戏/应用：登录后经许可证 → PICS 批量查询（包 100/批、应用 200/批），过滤 `game`/`application`（忽略大小写），用 `workshop_visible=1` 标识支持工坊的应用；原型缓存在私有 `files/games.json`（按账号校验），正式版入 SQLite `owned_app`。
- 批量详情：`POST https://api.steampowered.com/ISteamRemoteStorage/GetPublishedFileDetails/v1/`（免 key，一次可批量传多个 `publishedfileids[0..n]`；已验证返回标题、作者、预览图、标签、文件大小、`time_updated`、`hcontent_file` 等；`file_url` 为空）。
- 预览图：`images.steamusercontent.com` 直连可用，客户端做磁盘缓存。
- 限频对策：详情页 HTML 实测会 429，业务上只走批量 API + 本地缓存，退避重试，不在短时间内抓取单个详情页。
- 元数据缓存策略：列表按搜索条件缓存短 TTL；详情按 `(appId, publishedFileId)` 缓存，`time_updated` 变化或手动刷新时更新。

## 6. 本地存储

- 元数据与文件状态分离：`workshop_item`（远端元数据） vs `local_install`（本地文件状态/路径/校验信息）——详见 [DATA_MODEL.md](DATA_MODEL.md)。
- 文件目录建议：`<downloadRoot>/<appId>/<publishedFileId>/`，保留原始结构，另写 `.workshop-manager.json` 记录 manifestId、后端、下载时间、校验值。**现状**：Android 端 Android 11+ 实际使用公共下载目录 `下载/WorkshopManager/<标题> (<ID>)/`（重名/重装不可覆盖时另存 `<标题> [2] (<ID>)/`），更早版本留在私有目录 `files/workshop/`；目前不写 `.workshop-manager.json`，任务信息由 `download/DownloadStore.kt` 以 JSON 持久化。
- 下载临时目录与最终目录同分区，完成后原子移动；校验失败标记损坏并允许重下。
- 导出：打包目录为 zip（或导出原目录）；删除只删本地文件与 `local_install`，保留/可选删除元数据缓存。

## 7. 下载队列

- 顺序队列 + 可配置并发（默认 1–2；JavaSteam 单会话/CDN 并发需压测）。
- 状态机：`PENDING → RUNNING → (COMPLETED | FAILED | CANCELED)`，`FAILED → PENDING`（重试，指数退避），`WAITING_AUTH` 用于登录失效，`PAUSED` 为可选（取决于 JavaSteam 是否支持暂停/断点续传；否则暂停=取消 + 重新排队重下）。**现状**：Android 端 `DownloadTask.kt` 实际枚举为 `Queued` / `Running` / `Paused` / `Done` / `Failed` / `Cancelled`，没有单独的 `WAITING_AUTH`。
- 进度：已下载字节 / 总字节（来自 manifest/文件大小），节流写库 + 事件推送 UI。
- 去重：`(appId, publishedFileId)` 唯一；重复添加时合并任务或提示已存在。
- 启动恢复：App 重启时把 `RUNNING` 任务改回 `PENDING`（或按后端恢复策略）。
- Android 后台：前台服务 + 通知（Android 14+ 需声明 foreground service type）；Doze/省电策略影响需实测。

## 8. 平台矩阵

| 能力 | Android | Windows 桌面 | Linux 桌面 |
| --- | --- | --- | --- |
| UI | Compose Multiplatform | Compose Multiplatform (JVM) | Compose Multiplatform (JVM) |
| 浏览/详情 | 公开接口，同一代码 | 同左 | 同左 |
| 主下载后端 | JavaSteam（JVM） | JavaSteam（JVM） | JavaSteam（JVM） |
| 其他下载后端 | 无（steamcmd/Box64/Termux 等候选已放弃） | 同左 | 同左 |
| 凭据存储 | Android KeyStore | 系统凭据库/加密文件 | 系统凭据库/加密文件 |
| 目录 | 应用外部/内部存储 + SAF | 用户可选目录 | 用户可选目录 |

## 9. 关键决策与待定项

- **ADR-001**：Android 独立下载采用 JVM 原生方案（JavaSteam），不采用 steamcmd + 模拟层；`steamcmd-arm64`、Box64、Termux、proot 与独立 DepotDownloader 等候选路线已放弃，仅保留历史记录。
- **ADR-002**：否决 Steamworks `ISteamUGC` 适配器。
- **ADR-003**：Remote Adapter 降级为 P2 可选，默认关闭。
- **ADR-004**：自维护 JavaSteam fork（当前 `1.8.0-wm3`），上游缺陷由 fork 修复，不依赖反射/拦截器绕过。
- 已关闭待定项：JavaSteam Android 真机端到端下载已通过（截止 2026-12-23，详见 [ANDROID_PROBE.md](ANDROID_PROBE.md)）。
- 已关闭待定项：订阅列表获取方式已确定为账号协议 `PublishedFile.GetUserFiles`（Android 已实现，2026-12-23）。
- 待定：
  - 同一物品 Android 与桌面逐文件 SHA-256 对比、工坊内搜索/分页/列表行下载的界面点击回归；
  - 暂停/断点续传能力边界；
  - 下载目录默认位置与 Android 分区存储（SAF）交互；
  - 是否内嵌 ffmpeg 做重封装/转码（若后续加入播放能力；当前项目定位非播放器，可后置）。
