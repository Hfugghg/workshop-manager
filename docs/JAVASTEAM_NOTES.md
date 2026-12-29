# JavaSteam 1.8.0 实测记录（JAVASTEAM_NOTES）

- 日期：2026-12-22，环境：Windows 11 + Maven 3.10.3（原始记录用系统 Java 26；2026-12-25 起探针统一用 JDK 25 编译和运行），经本机代理
- 更新：2026-12-23（Android 真机验证、fork `1.8.0-wm2`、PICS 游戏列表实验）；2026-12-24（fork 本地签名配置修复、Android 警告清理与真机安装）；2026-12-25（Android 构建与探针升级到 JDK 25）；2026-12-29（fork `1.8.0-wm3`：VZip 缓冲区、下载地区 `cellId`）
- 验证程序：`experiments/javasteam-probe`（`probe.JavaSteamProbe`）
- 依赖：`in.dragonbra:javasteam:1.8.0`、`in.dragonbra:javasteam-depotdownloader:1.8.0`、`bcprov-jdk18on:1.86`、`xz:1.12`、`zstd-jni:1.5.7-26`、`okhttp-jvm:5.3.2`、`console-qrcode:1.0.1`

## 1. 结论

**JavaSteam 1.8.0 可以独立完成"登录 Steam → 下载账号所拥有 App 的工坊物品"**，不需要 Steam 客户端、steamcmd、Box64 或 Termux：

- QR 扫码登录：`beginAuthSessionViaQR` → 用户 Steam App 扫码 → `pollingWaitForResult` 得 `accountName`/`refreshToken`；保存后下次直接 `LogOnDetails(username, accessToken=refreshToken)` 免扫码登录。
- 下载：`PubFileItem(appId, pubFileId, ...)` → `PublishedFile.GetDetails` → `hcontent_file` → `GetDepotManifestRequestCode` → App 许可证检查 → depot key → CDN 节点 → manifest + chunk 下载 → 重建文件。
- 实测：下载结果的 SHA-256 与 steamcmd 完全一致。

## 2. 发现的问题与绕过方式（做 App 时必须处理）

1. **`file_type=0` 物品被静默跳过**
   - 现象：日志 `Published file <id> has unsupported file type First. Skipping file`，任务无输出、下载不开始。
   - 原因：有些 App 的物品 details 不带 `file_type`，取默认 0；JavaSteam 枚举同时有 `First=0` 与 `Community=0`，`from(0)` 返回 `First`，而 `SupportedWorkshopFileTypes` 只含 `Community`。
   - 绕过（验证程序做法）：反射把 `First` 加入 `DepotDownloader.SupportedWorkshopFileTypes`。
   - 正式做法：fork JavaSteam 修复（MIT 许可允许），或在依赖处打补丁并提交上游。
2. **CDN auth token 前导 `?` 未剥离导致 403**
   - 现象：manifest/chunk 请求 URL 为 `...?%3Fauth_key=...`，CDN 返回 `403`（`X-block-reason: no-authkey`），换 3 个 CDN 节点均失败。
   - 原因：Steam 返回的 token 形如 `?auth_key=...`，`Client.buildCommand` 将其当作参数名编码。
   - 绕过（验证程序做法）：在 `SteamConfiguration` 的 `OkHttpClient` 上加拦截器，把 query 中的 `%3F` 去掉（`^%3F` / `&%3F`）。
   - 正式做法：同样应 fork 修复。
3. **`UgcItem` 路径不可用**：`getUGCDetails` 异步任务 10 s 超时（`CancellationException: cancelTimedOutJobs`）。不要走 `UgcItem`，用 `PubFileItem` + 缺陷 1 的修复。
4. **QR 会话时效**：未认证的 CM 连接约 60 s 被踢、challenge URL 会轮换；客户端需支持自动重连重试并刷新二维码（验证程序已用重连循环 + 实时二维码窗口解决）。
5. **HTTP 与 CM 的网络栈不同**：`SteamConfiguration.withHttpClient(OkHttpClient)` 作用于认证 HTTP 请求、目录查询、CDN 下载等 OkHttp 调用（设置 `proxy(...)` 可让这些请求走 HTTP 代理）；但 1.8.0 的 CM WebSocket 由 `WebSocketConnection` 自建 Ktor CIO 客户端（`Dispatchers.IO`），不使用该 `OkHttpClient`，也没有代理/连接超时配置，依赖系统网络或系统级/TUN 代理。
6. **登录结果 `TryAnotherCM`**：认证（扫码或凭证）成功后，`LogOn` 可能返回 `TryAnotherCM / Invalid`，要求换一个 CM 重新登录；客户端应保留 refresh token，断开、重连后继续用同一 token 重试（最多 5 次），不要立即丢弃凭据。登录后若意外断线，同样需要自动重连 + 用 token 重新登录。
7. **Android 系统 `BC` provider 冲突**：`CryptoHelper` 在 Android 上尝试 `Security.insertProviderAt(new BouncyCastleProvider(), 1)` 并令 `SEC_PROV="BC"`，但 Android 自带同名旧版 `BC`，插入被忽略；该 provider 不含 SHA-1 MessageDigest，`DepotManifest` 校验抛 `NoSuchAlgorithmException: no such algorithm: SHA-1 for provider BC`。fork wm2 修复：插入前先 `Security.removeProvider("BC")`（仅当现有 `BC` 不是 `org.bouncycastle...` 时）。
8. **CM WebSocket 无超时/坏候选节点**：CM 候选节点中部分（如 `:27018`）会立即失败或握手卡住（`EOFException: Not enough data available`、长时间无回调）。应用侧加 12 s 连接看门狗：超时强制 `disconnect()` 后重连；失败节点会被 `SmartCMServerList` 标为 BAD 并换下一个候选（实测手机首次连接可能经历 4–11 次断开后成功）。

## 3. 验证程序用法

桌面探针使用 JDK 25 编译和运行。将 `JAVA_HOME` 指向 JDK 25 并将其 `bin` 加入 `PATH`；下面命令以 Windows 命令提示符为例。

```bat
set "JAVA_HOME=<JDK 25 安装目录>"
set "PATH=%JAVA_HOME%\bin;%PATH%"
cd experiments\javasteam-probe
mvn -DskipTests package
rem 首次：扫码登录（会生成 token\refresh_token.txt 和 qr_url.txt）；配合 qr_viewer.py 显示实时二维码
java -cp "target\classes;target\lib\*" probe.JavaSteamProbe --app <appId> --item <publishedFileId> [--proxy http://127.0.0.1:<port>] [--out out] [--debug]
```

- 如本机需要 HTTP 代理，使用自己的 Maven settings（`mvn -s <settings.xml> -DskipTests package`），不要提交带本机代理配置的 settings 文件。

- `token\refresh_token.txt` 含账号 refresh token，属于敏感文件，不提交、不分享。
- `out\.DepotDownloader\` 为下载器缓存/清单，正式 App 需放到应用私有目录并做好清理。
- 游戏列表实验：`probe.OwnedGamesProbe [--proxy http://127.0.0.1:<port>]`（复用缓存 token，登录后请求 PICS 包/应用信息并打印统计）。

## 4. Android 真机验证（2026-12-23，`android-app`）

- 设备：Android 17 / arm64-v8a；网络走系统级代理（TUN）；debug APK 约 15.4 MB。
- 已验证：账号密码 + Steam 手机确认登录、AndroidKeyStore 缓存 refresh token 免密登录、连接看门狗/断线重连（首次连接因坏候选节点约 12–40 s 重试后成功）、PICS 已拥有应用（含支持工坊的应用）、工坊列表、DepotDownloader 下载（`file_size` 与 Steam API 一致）。
- `TryAnotherCM` 重试：早期真机 QR 扫码认证后曾出现 `TryAnotherCM / Invalid`；重试逻辑（重连后复用 token）已实现，但尚未在真机上再次遇到并验证成功路径。
- 依赖要点：`zstd-jni` 用 AAR；排除 `okhttp-jvm`；`android.useAndroidX=true`；BouncyCastle 1.86 + fork wm2 的 BC 替换修复。
- 尚未完成：扫码登录带重试的完整端到端、工坊搜索/加载更多/列表行下载的界面点击回归、与桌面同一物品逐文件 SHA-256 对比、长时间稳定性/内存/发热。
- 详见 [ANDROID_PROBE.md](ANDROID_PROBE.md)。

## 5. 自维护 fork（Workshop Manager）

- 位置：`third_party/JavaSteam`（单独仓库：<https://github.com/Hfugghg/JavaSteam>，分支 `workshop-manager`，基于上游 tag `1.8.0` / commit `7ead3b7`）。
- 补丁（fork 分支 `workshop-manager`）：
  1. `javasteam-depotdownloader/.../DepotDownloader.kt`：`SupportedWorkshopFileTypes` 加入 `EWorkshopFileType.First`。
  2. `src/.../steam/cdn/Client.kt`：`buildCommand` 对 CDN auth token 去掉前导 `?`（并跳过空参数名）。
  3. 版本号随 fork 发布递增（wm1、wm2，当前 `1.8.0-wm3`），与官方 1.8.0 区分。
  4. `src/.../util/crypto/CryptoHelper.java`：Android 自带同名 `BC` provider（旧版 BouncyCastle 子集，无 SHA-1 MessageDigest），`Security.insertProviderAt` 对重名无效；改为先 `removeProvider("BC")` 再插入 BouncyCastle，否则清单校验报 `NoSuchAlgorithmException: no such algorithm: SHA-1 for provider BC`。
  5. `src/.../util/VZipUtil.kt`：去掉按线程保留的 8MB 缓冲。它被当作 `LZMAInputStream` 的第 5 个参数（实为预置字典），没有复用作用，多线程下载时会耗尽 Android 堆。
  6. `javasteam-depotdownloader/.../DepotDownloader.kt`、`CDNClientPool.kt`：新增可选参数 `cellId`，用于设置里的“下载地区”。
- 构建与发布（JDK 17 + fork 自带的 Gradle wrapper，当前 JDK 26 会让 dokka 生成 javadoc 失败）：
  `JAVA_HOME=<JDK 17> ./gradlew --no-daemon -x test :publishToMavenLocal :javasteam-depotdownloader:publishToMavenLocal`
  产物安装到 `~/.m2/repository/in/dragonbra/<name>/<version>/`（当前 `1.8.0-wm3`），由 Gradle 生成 POM 与 module metadata（depotdownloader 对 javasteam 的依赖指向同版本），与 CI 的 `build.yml` 做法一致。CI 按 `.github/workflows/build.yml` 里固定的 fork commit 自行构建，改 fork 后必须推送新 commit 并更新该 ref。
- 验证（2026-12-29，wm3）：`DepotDownloader` 10 参构造函数（末尾 `Integer cellId`）已用 `javap` 核对；探针实测自动地区走国内 CDN，东京（cell 32）只走 `tyo3` 节点，两种方式下载的 mp4 SHA-256 一致。
- 验证（桌面，wm1）：`experiments/javasteam-probe` 关闭 `%3F` 拦截器并确认 `WorkshopPatch` 走了 "fork already supports First" 分支（未打反射补丁），下载仍成功，SHA-256 与 1.8.0 + 绕过时一致。（桌面 probe 的 `pom.xml` 仍指向 wm1。）
- 验证（Android 真机，wm2）：`android-app` 下载工坊物品成功，`file_size` 与 Steam Web API 一致（见 `ANDROID_PROBE.md`）。
- 本地构建 / IDE 兼容（2026-12-24，已在 fork 仓库提交）：
  - 根目录与 `javasteam-depotdownloader` 的 `build.gradle.kts` 改为仅在 `signing.keyId` 非空时才配置 `signing { sign(publishing.publications["mavenJava"]) }`；`JavaSteam` 的 `gradle.properties` 清空 `signing.secretKeyRingFile`（原先指向不存在的 `~/.gnupg/secring.gpg`）。
  - 原因：Gradle 9.7.1 的 Kotlin 插件 `checkSigningConfiguration` 任务在签名配置缺失时会报 `Unable to retrieve secret key ... secring.gpg`，导致 VS Code Java/Gradle 同步每次都失败。修复后 `./gradlew --no-daemon --offline tasks --all` 成功。
  - 已核对本地 `~/.m2` 的 `javasteam-depotdownloader-1.8.0-wm2.jar`：`DepotDownloader.SupportedWorkshopFileTypes` 静态初始化包含 `EWorkshopFileType.First`；Android 端 `WorkshopPatch` 因此只做检查、不再用 Unsafe 反射打补丁。
- 验证程序已拆分为小类：`ProbeOptions`、`HttpClients`、`QrDisplay`、`TokenStore`、`LoginFlow`、`DownloadRunner`、`WorkshopPatch`、`FileHasher`、`JavaSteamProbe`（主流程）。
- 注意：fork 的 Gradle 构建产物目录 `build/` 与 `.omc/` 不入库（见根 `.gitignore`）；`third_party/JavaSteam` 自带 `.git`。

## 6. 读取其他账号的工坊作品（2026-12-28，作者页）

- `PublishedFile.GetUserFiles`，`steamid` 填对方、`type=myfiles`，能读到公开作品；标签、内容描述符的排除参数有效。
- `appid=0` 表示全部游戏；`return_apps=true` 返回对方发布过的游戏（appid 和名称，不带作品数）。需要至少取 1 条物品，`totalonly` 请求里这个列表为空。
- 各游戏作品数用 `totalonly` 逐个游戏查询。
- `creationorder`、`subscriptions` 两种 `sortmethod` 返回顺序看起来相同，所以应用取完列表后在本地排序。
- 作者名称和头像：`Player.GetPlayerLinkDetails`。
