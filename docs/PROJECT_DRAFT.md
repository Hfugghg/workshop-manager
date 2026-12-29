# Workshop Manager — 项目规划（修订版）

- 文档版本：0.2.4-draft（2026-12-25 同步当前 Android 实现：订阅已验证、客户端可用、目录结构现状）
- 目标平台：Android、Windows、Linux
- 范围：Steam 创意工坊（任意 AppID）
- 详细技术文档见 [README](../README.md) 的文档索引；本文只保留项目层面的规划与结论。

## 1. 项目简介

Workshop Manager 是 Steam Workshop 第三方客户端，以 Steam 创意工坊为首要支持对象，提供资源浏览、搜索、订阅管理、批量下载与本地文件管理。它不是内容渲染/播放器，也不重新实现 Steam 客户端。

核心目标：

- 不要求用户安装 SteamCMD、Termux、PRoot 或 Box64；这些早期候选方案已放弃。
- Android 端完完全全独立：不依赖电脑、常开设备或伴侣服务（允许手机自身开代理）。
- 原生 JVM / Android 运行，Steam 通信、Workshop 业务与 UI 分离。
- 为以后支持其他 AppID 的 Workshop 预留扩展能力。

## 2. 技术选型

| 模块 | 技术 | 说明 |
| --- | --- | --- |
| UI | Compose Multiplatform | Android + Desktop JVM |
| 业务逻辑 | Kotlin | 公共模块 |
| Steam 通信 | JavaSteam 1.8.0（本地 fork `1.8.0-wm3`） | CM 连接、认证、SteamContent、PICS |
| 内容下载 | `javasteam-depotdownloader` 1.8.0（fork `1.8.0-wm3`） | `PubFileItem` 走通工坊下载 |
| Workshop 适配 | 薄封装 + 补丁 | 见 §2.2 |
| 数据库 | SQLite（SQLDelight） | 见 [DATA_MODEL.md](DATA_MODEL.md) |
| 图片加载 | Coil | 预览图 |
| 网络 | OkHttp（认证/CDN/工坊页面） | 代理、CDN token 拦截器；CM WebSocket 用 Ktor CIO，不走该 client |
| 加密 | BouncyCastle / JCA | 平台差异见 §3.2 |

### 2.1 对 JavaSteam 的使用方式

- 依赖本地 fork 构件 `in.dragonbra:javasteam:1.8.0-wm3` 与 `in.dragonbra:javasteam-depotdownloader:1.8.0-wm3`（源码在 `third_party/JavaSteam`，单独仓库 <https://github.com/Hfugghg/JavaSteam>，分支 `workshop-manager`，基于上游 1.8.0）。
- fork 已修复上游 1.8.0 的缺陷（见 §2.3）；`android-app` 直接依赖 wm3；`experiments/javasteam-probe` 的 `pom.xml` 仍固定 wm1，用于保留桌面基线对照。
- 上游 1.8.0 之后 master 已有新改动（如 `PubFileItem.Builder`），但 Maven 上 depotdownloader 只有 1.8.0，不要依赖未发布 API。
- 每次改动 fork 后升版本号（wm1 → wm2 → wm3 → …）并推送 fork 分支，重新 `./gradlew --no-daemon -x test :publishToMavenLocal :javasteam-depotdownloader:publishToMavenLocal`（JDK 17），同时更新 `.github/workflows/build.yml` 固定的 fork commit，避免 Gradle 命中旧缓存或 CI 用到旧代码。

### 2.2 Workshop Adapter 的职责（已按实测收窄）

工坊下载链路已实测跑通：`PublishedFile.GetDetails` → `hcontent_file` → 许可证检查 → depot key → CDN 节点 → manifest → chunk → 重建文件（`PubFileItem` 内部完成）。因此不需要另写 Manifest/CDN 下载器。Workshop 层实际只做：

- 资源元数据与订阅列表查询（`GetPublishedFileDetails` 等）；
- **已拥有游戏/应用列表**：许可证（`LicenseListCallback`）→ PICS 包信息 `appids` → PICS 应用信息（`common.name` / `common.type` / `workshop_visible`），支持名称/AppID 搜索与本地缓存；
- **工坊列表与筛选**：Android 发现页/订阅页走 CM 账号协议 `PublishedFile.QueryFiles` / `GetUserFiles`（关键词、排序、标签、游标分页）；公开 `workshop/browse/` 页面（`appid`、`searchtext`、`browsesort`、`p`）的 HTML 解析目前只用于标签目录（`TagCatalog.kt`），保留为匿名浏览备选；详情用 `GetDetails` / `GetPublishedFileDetails` 按需补全作者/大小/标签；
- 下载进度、取消、重试、完成后校验（SHA-256 / 文件清单）的封装；
- 失败回退策略（例如 `UgcItem` 不可用时坚持用 `PubFileItem`）。

> 不直接使用独立 DepotDownloader（已放弃），只使用 JavaSteam 自带的 `javasteam-depotdownloader` 模块中 `PubFileItem` 已覆盖的协议流程。

### 2.3 JavaSteam 1.8.0 已知缺陷（详见 [JAVASTEAM_NOTES.md](JAVASTEAM_NOTES.md)）

1. **`file_type=0` 被当作 `First` 而跳过**：`SupportedWorkshopFileTypes` 只含 `Community`，不带 `file_type` 的物品被静默忽略。修复：把 `First` 加入集合（反射或 fork）。
2. **CDN auth token 前导 `?` 被编码成 `%3F`**：请求 URL 变成 `?%3Fauth_key=...`，CDN 返回 403 `no-authkey`。修复：在 OkHttp 拦截器剥离 `%3F`，或 fork 修 `Client.buildCommand`。
3. **`UgcItem` 不可用**：`getUGCDetails` 异步任务 10 秒超时，不要走该路径。
4. **未认证 CM 连接约 60 秒被踢、QR challenge URL 会轮换**：客户端需要自动重连重试，并实时刷新二维码（不能用静态图）。
5. **认证成功后 `LogOn` 可能返回 `TryAnotherCM / Invalid`**：Steam 要求换 CM 重新登录；必须保留 refresh token，断开重连后继续用它 `LogOn`（最多 5 次），不要立刻清凭据或退回扫码。
6. **Android 系统 `BC` provider 冲突（已在 fork wm2 修复）**：`CryptoHelper` 插入 BouncyCastle 时因同名 provider 存在而被跳过，系统旧 `BC` 没有 SHA-1，清单校验抛 `NoSuchAlgorithmException: no such algorithm: SHA-1 for provider BC`，下载在开始阶段即失败。修复：插入前先移除系统 `BC`。
7. **CM WebSocket 无连接超时，且部分候选节点会失败（应用侧重试）**：JavaSteam 1.8.0 的 `WebSocketConnection`（Ktor CIO）不读取 `OkHttpClient` 的代理/超时配置；握手卡住时既不回调 `Connected` 也不回调 `Disconnected`。客户端需加约 12 秒看门狗强制断开重试；断线（含登录后）要自动重连并用已保存 token 重新登录。

## 3. Steam 认证

### 3.1 流程

1. 初始化 `SteamClient`（HTTP 请求用带代理与拦截器的 `OkHttpClient`，协议用 WebSocket；CM WebSocket 由 Ktor CIO 直连，依赖系统网络/手机代理 TUN）。
2. 首次：`beginAuthSessionViaQR` → 用户 Steam App 扫码 → `pollingWaitForResult` 得到 `accountName` / `refreshToken`；期间监听 `challengeUrlChanged` 刷新二维码。
3. 后续：用 `LogOnDetails(username, accessToken = refreshToken)` 免扫码登录；若返回 `TryAnotherCM` 则重连后重试同一 token。
4. 密码 + Steam Guard 作为备选登录方式（`beginAuthSessionViaCredentials` + 手机令牌/邮箱验证码对话框 + 手机 App 确认），密码只在内存中使用，不落盘。
5. 连接看门狗：12 秒内未连接成功强制重连；登录后意外断线自动重连并用保存的 token 重新登录。
6. 认证状态与下载任务状态分开管理；凭据失效时重新认证。

### 3.2 凭据存储与平台差异

- **Android**（已实现）：Keystore 生成 AES/GCM/NoPadding 256 位密钥（alias `wm_refresh_token_key`），加密 refresh token 后以 `iv(12) + ciphertext` Base64 存入 SharedPreferences（`session`）；不写日志、不进数据库；密码仅内存、`isSaveEnabled=false`、关闭 autofill。
- **桌面**：系统安全存储或加密文件（密钥由系统凭据管理器保护）。
- **Android 依赖实测**：`zstd-jni` 用 `@aar` 变体（1.6.0-3，需 compileSdk 37）；OkHttp 用 5.3.2（需开启 `android.useAndroidX=true`，并排除 JavaSteam POM 传递的 `okhttp-jvm` 避免与 `okhttp-android` 重复类）；BouncyCastle 用 `bcprov-jdk18on:1.86` 并由 fork wm2 处理系统 `BC` 同名冲突；开启 core library desugaring；minSdk 26、targetSdk 37、compileSdk 37.2、AGP 9.5.3（内置 Kotlin）+ Gradle 9.9.4 + JDK 25（字节码 Java 17）。

## 4. Workshop 资源信息

- 字段：`publishedFileId`、`appId`、`title`、`creator`、`description`、`previewUrl`、`fileSize`、`updateTime`、`tags`、`visibility`、`subscriptionState`。
- 公开接口免登录可取标题/作者/预览/标签/大小，但 `file_url` 为空——**不能**用它下载。
- **已拥有游戏/应用列表**（已实现，桌面 + Android 实测）：登录拿到许可证 → 按每批 100 个包请求 `picsGetProductInfo` 取 `appids`（去重）→ 按每批 200 个应用取 `common.name` / `common.type` / `workshop_visible`：解析出账号已拥有且支持创意工坊的应用；结果按账号缓存为 JSON（`games.json`；SQLite `owned_app` 为 KMP 迁移后的目标设计）。注意 `common.type` 大小写不统一（`Game` / `game`），需要忽略大小写；部分应用 PICS 返回 `missingToken`/未知。
- **工坊列表与筛选**（已实现）：Android 发现页/订阅页走登录后的 CM 账号协议 `PublishedFile.QueryFiles` / `GetUserFiles`（搜索、排序、标签、分页游标）；网页 `workshop/browse/?appid=...`（免登录，约 29–30 条/页）的 HTML 解析目前只用于标签目录（`workshop/TagCatalog.kt`），匿名解析能力仍作为桌面/无登录场景的备选。
- 资源查询与文件下载分离；需要账号权限的资源使用已认证会话。
- 订阅列表获取已确定走账号协议 `PublishedFile.GetUserFiles`（Android 已实现）。

## 5. 下载引擎

Adapter 设计：`DownloadManager` → `WorkshopDownloadAdapter` → JavaSteam（`PubFileItem`）→ 补丁/拦截器 → 文件校验与整理。

功能：单资源下载、批量下载、任务队列、并发控制、暂停/恢复、失败重试、重复识别、完成后校验、更新检测。

实测基线：
- Windows JVM（2026-12-22）：下载结果 SHA-256 与 steamcmd 完全一致。
- Android 真机（Android 17 / arm64-v8a，2026-12-23，`android-app`）：账号密码 + Steam 手机确认登录 → 加载已拥有应用 → 工坊列表 → 下载成功，`file_size` 与 Steam Web API `GetPublishedFileDetails` 一致；缓存 refresh token（AndroidKeyStore）多次免密登录成功。详见 [ANDROID_PROBE.md](ANDROID_PROBE.md)。

## 6. 订阅与收藏

- Steam 订阅列表（账号侧）与应用内收藏/分类/标签（本地侧）分离存储、分开管理。
- Steam 订阅列表读取已验证（`PublishedFile.GetUserFiles`，Android 订阅页已实现）；应用内本地收藏夹/自定义分类尚未做（Steam“我的收藏”查看已在浏览页提供）。

## 7. 多平台

- **Android**：原生单 App，JavaSteam 直接集成，私有存储 + Keystore，后台任务管理下载，支持 ARM64，不用 Termux/Box64/SteamCMD。
- **Windows / Linux**：JVM 桌面运行（x86-64；Linux ARM64 可直接用 ARM64 JVM），共享同一套下载逻辑。
- Termux 不属于正式架构；CLI 调试工具如需要可另行提供。

## 8. 数据库

按 [DATA_MODEL.md](DATA_MODEL.md) 实现：`workshop_item`（远端元数据）、`local_install`（本地安装）、`download_task`（任务状态机）、`account_session`、`backend_config`、`steam_subscription`、`collection` / `collection_item`、`app_setting`。

原则：远端元数据与本地安装分离；不在 SQLite 存任何 token 或密码。

## 9. 目录结构

当前实际结构（单一 Android 工程，详见 [ANDROID_PROBE.md](ANDROID_PROBE.md)）：

```text
workshop-manager/
├── docs/
├── android-app/                 # Android 客户端（Kotlin + Jetpack Compose）
│   └── app/src/main/java/app/workshopmanager/
│       ├── steam/  workshop/  download/  content/  data/  ui/
├── third_party/JavaSteam/       # JavaSteam fork（1.8.0-wm2，单独仓库）
├── experiments/                 # 桌面验证程序
└── tools/                       # 构建工具与 steamcmd 等（gitignore）
```

规划中的 Kotlin Multiplatform 拆分（KMP + 桌面端尚未开始，见 [ROADMAP.md](ROADMAP.md) 阶段 1）：

```text
composeApp/            # Compose Multiplatform UI
core/
  ├── model/  database/  repository/  download/  account/
steam/
  ├── auth/  client/  patch/  workshop/
platform/
  ├── android/  desktop/
tests/
```

迁移时下载逻辑放入公共模块（`steam/` 与 `core/download/`），平台层只处理存储路径、安全存储与生命周期。

## 10. 开发路线

### 阶段 0：下载链路验证（核心门槛已通过）

- [x] 免登录浏览、详情（`GetPublishedFileDetails/v1`）、预览图。
- [x] steamcmd 桌面实测（已登录账号下载，哈希一致；匿名失败）。—— 历史验证记录，该候选路线已放弃。
- [x] JavaSteam 桌面 JVM 实测：QR 登录 + `PubFileItem` 下载成功，哈希与 steamcmd 一致。
- [x] JavaSteam Android 可行性：Android 工程 `android-app`（AGP 9.5.3 + Gradle 9.9.4 + JDK 25 + compileSdk 37.2）真机运行通过（凭证登录、缓存 token 登录、PICS 游戏列表、工坊浏览、工坊下载）。
- [~] Android 真机端到端：凭证登录 → 加载已拥有应用（含支持工坊的应用）→ 工坊列表 → 下载成功（大小与 Steam API 一致）。待补：扫码登录完整端到端（含 `TryAnotherCM` 重试）、工坊内搜索/加载更多/列表行下载的真机界面回归、同一物品与桌面逐文件 SHA-256 对比、内存/发热记录。
- [x] 已拥有游戏/应用解析（许可证 → PICS）与工坊列表/筛选（Android 走 CM `PublishedFile.QueryFiles` / `GetUserFiles`；网页解析用于标签目录），桌面与 Android 均已跑通。
- [x] 订阅列表获取验证：账号协议 `PublishedFile.GetUserFiles`，Android 已实现。
- [~] 批量下载已实现（待真机完整验证）；重复下载与更新后旧文件清理行为待验证。
- [ ] 下载结果能被对应应用正常识别（实际加载未测）。

工具链：已就绪（JDK 25（App 与探针）、JDK 17（JavaSteam fork）、Gradle 8.14.3（fork）与 9.9.4（App）、Android SDK platforms 35/37.2、build-tools；`android-app/local.properties` 指向 SDK）。

### 阶段 1：最小可用客户端

- [ ] 搭建 Kotlin Multiplatform + Compose Multiplatform 工程（当前为单 Android 工程 `android-app`）。
- [x] 资源 ID / URL 解析、详情页（Android 已实现）。
- [~] 下载后端接口 + JavaSteamAdapter（Android 已实现登录、下载、进度、取消；尚未抽成公共接口）。
- [~] 下载队列（串行、状态机、重试、恢复）+ 本地资源库（Android 已实现；本地库页单独的校验入口未做）。
- [x] 登录页（扫码与凭证 + Steam Guard）与安全令牌存储（Android 已实现）。

### 阶段 2：浏览与订阅

搜索/排序/分页/标签筛选、预览图缓存、Steam 订阅同步、更新检查已在 Android 实现（部分待真机验证，详见 [ROADMAP.md](ROADMAP.md) 与 [TODO.md](TODO.md)）；应用内本地收藏夹与自定义分类尚未做。

### 阶段 3：跨平台完善

Windows/Linux 桌面打包（桌面端同样使用 JavaSteam，不设 SteamCMDAdapter；steamcmd/Box64 等候选已放弃）、RemoteAdapter（P2 可选，默认关闭，不得成为必需项）。

## 11. 风险表

| 问题 | 状态 |
| --- | --- |
| JavaSteam 桌面认证与下载 | ✅ 已验证（2026-12-22） |
| JavaSteam 库缺陷 | ✅ 已 fork 修复（`1.8.0-wm2`：文件类型、CDN token、Android BC provider）；客户端看门狗/重连已补齐（§2.3） |
| Android 运行（依赖、JNI、代理、KeyStore） | ✅ 真机已验证（2026-12-23，见 [ANDROID_PROBE.md](ANDROID_PROBE.md)） |
| 已拥有游戏列表与工坊浏览 | ✅ 已验证（许可证 → PICS 解析已拥有应用；Android 发现页走 CM `QueryFiles`，标签目录读网页；Android 列表已显示） |
| CM 连接稳定性 | ⚠️ 部分候选节点失败/握手可能卡住；已加 12 s 看门狗 + 自动重连，首次连接可能耗时数十秒 |
| 同一物品 Android 与桌面逐文件 SHA-256 对比 | ⏳ 未做（Android 文件大小与 Steam API 一致；桌面基线已与 steamcmd 一致） |
| 订阅列表同步 | ✅ 已验证（`PublishedFile.GetUserFiles`，Android 已实现） |
| 多种物品类型与批量稳定性 | ⏳ 未验证 |
| ARM64 Linux | 理论可行（ARM64 JVM），待测；steamcmd/Box64 路线已放弃 |

## 12. 开发原则

- 优先复用 JavaSteam；协议缺陷以上游修复为主，补丁集中管理。
- 不依赖 SteamCMD、Box64、Termux、PRoot。
- Workshop 业务与下载实现解耦；不在配置文件、日志、数据库中保存敏感凭据。
- 不把非公开接口当作稳定 API；涉及 API key 的能力不引入。
- 先验证下载链路，再开发完整 UI；尊重创作者版权与 Steam 平台规则。
