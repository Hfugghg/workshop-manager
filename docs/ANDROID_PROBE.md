# Android 客户端（android-app）

- 位置：`android-app/`（Kotlin + Jetpack Compose，Material 3）
- 下文的代码路径：除平台相关部分外，源码现位于 `android-app/core/src/jvmShared/kotlin/app/workshopmanager/`，与桌面端共用。
- 版本：`0.1.0`（versionCode 2），minSdk 26 / targetSdk 37 / compileSdk 37.2
- 图标：扳手喷蒸汽（`res/drawable/ic_launcher_wrench.xml`，自适应 + 单色主题图标）；避开 Steam 标志的造型。部分手机按版本号缓存图标，换图标需递增 versionCode
- 依赖：JavaSteam fork `1.8.0-wm2`（`~/.m2` 本地仓库），zstd-jni 1.6.0-3（aar），OkHttp 5.3.2，Ktor 3.3.3，ZXing core 3.5.3，BouncyCastle 1.86；界面用 Compose BOM 2026.12.00、Coil 3.7.0、Haze 1.6.10、Palette 1.1.0；预览用 Telephoto 0.19.0、coil-gif 3.7.0、Media3 1.11.2、Highlights 1.2.0、Commons Compress 1.28.0
- 工具链：JDK 25 + Gradle 9.9.4 + Android SDK；Android 目标字节码仍为 Java 17，设备运行时由 Android 提供。

## 构建与安装

```powershell
$env:JAVA_HOME = '<JDK 25 安装目录>'
cd android-app
gradle assembleDebug
gradle testDebugUnitTest
gradle lintDebug
adb install -r -t app\build\outputs\apk\debug\app-debug.apk
```

首次拉取依赖时如本机需走代理：追加 `-Dhttps.proxyHost=<host> -Dhttps.proxyPort=<port>`。

## 代码质量（2026-12-24）

- `lintDebug`：**0 issues**（清理前 31 条警告）；`compileDebugKotlin` / `compileDebugUnitTestKotlin`：**0 warnings**（清理前测试代码有 1 条 `RECEIVER_NULLABILITY_MISMATCH_BASED_ON_JAVA_ANNOTATIONS`）。
- 修复内容：`SharedPreferences.edit { }`（KTX）、`StorageManager.getAllocatableBytes` 计算可分配空间、`dataExtractionRules` + `fullBackupContent="false"` 明确禁用备份/迁移、移除 targetSdk 37 下多余的 `enableOnBackInvokedCallback`、VIEW intent 显式 `autoVerify="false"`、`EmptyState` 的 `modifier` 移到首个可选参数、`VideoPlayer` 不再以 `null` 作 inflate root、WakeLock 误报精准抑制、`libandroidx.graphics.path.so` 加入 `keepDebugSymbols`。
- `WorkshopPatch` 去掉了 `sun.misc.Unsafe` 反射兜底，只检查 `DepotDownloader.SupportedWorkshopFileTypes` 是否包含 `EWorkshopFileType.First`；已反编译 `~/.m2` 中 `javasteam-depotdownloader-1.8.0-wm2.jar` 确认静态初始化包含 `First`，下载行为不变。
- `testDebugUnitTest`：32 个测试，0 失败，1 个在 Windows 上按设计跳过（重命名仍打开文件的用例）；`lintDebug` 与 `assembleDebug` 均通过。
- `.vscode/settings.json`：Java 扩展关闭 Gradle 导入（android-app / desktop-app 都是 Kotlin 工程，用 Gradle CLI 构建）、排除 `third_party/`、`tools/`、`.local/` 的导入/搜索/监视、`experiments/` 与 `.local/` 排除 SonarLint 独立分析与 Java 诊断；避免 VS Code 启动时误导入 `third_party/JavaSteam`（缺少 GPG keyring 会同步失败）、`OwnedGamesProbe.java` 的 SonarLint 控制台输出告警，以及本地 `.local/kmp` 旧 worktree 触发的 Gradle/Maven 误报。
- 2026-12-24 已将 `app-debug.apk`（0.1.0 / versionCode 2）安装到 Android 真机，`adb` 显示安装成功。

## 界面与功能

首次启动先显示使用须知（`assets/notice.md`，`ui/notice/`），滑到底才能同意，之后可在“我的”里重看。

底部五个入口：发现、游戏库、订阅、下载、我的。底栏（`ui/nav/BottomBar.kt`）为毛玻璃效果，只有选中项显示文字；页面向下滚动时收起，往回滚时复原。

1. **登录**：扫码或账号密码 + Steam Guard；refresh token 经 AndroidKeyStore（AES-GCM）加密保存，启动时自动登录；密码不落盘。
2. **发现**：经 CM 调用 `PublishedFile.QueryFiles`（热门（近一周/月/年或自定义天数）/最新/最多订阅/评分最高/最多赞同/最近更新、好友收藏、好友创建、已关注用户创建、关键词、成人内容过滤、游标分页）；“我的收藏”走 `GetUserFiles`（`myfavorites`）。“投过赞同票”的列表没有找到可用接口。部分游戏的热门榜在 30 天以上返回的前几项相同，网页版也一样。
   - 界面：顶部为自动轮播的热门卡片（每 5 秒切换，可手动滑动），结果以双列瀑布流展示；长按卡片可快速加入下载队列。
   - 成人内容以账号的 Steam 内容偏好为准：`workshop/ContentPreferences.kt` 读取 `Player.GetCommunityPreferences`，查询时带上 `excluded_content_descriptors`；“隐藏成人内容”开关（只在“设置”里）在此之上再排除带性内容标记的物品。游戏自定义的分级标签应用不做任何假设，由用户在“设置 → 屏蔽标签”里按游戏勾选，浏览时一直排除。
   - 标签筛选：分组标签从工坊网页的 `valve-ssr-data` 里读取（`workshop/TagCatalog.kt`，缓存 7 天），对所有游戏通用。同组任选其一（`taggroups`），不同组同时满足，可排除（`excludedtags`）。当前结果里没有任何物品携带的已声明标签会自动隐藏（已选中的仍显示以便取消）；这不是公开接口，读取失败或游戏未声明标签时退回到结果中的常见标签。
3. **详情**：`GetDetails`、订阅状态查询、订阅/取消、投票、分享链接；可从其他应用分享工坊链接进入。
4. **游戏库**：PICS 解析的已拥有游戏，选择后切换发现页（首次使用不预选游戏，之后记住上次选择）。输入名称或 AppID 后可以在全部 Steam 游戏中搜索（商店搜索接口 + 工坊物品计数），只列出当前账号在其工坊里看得到物品的游戏；库外游戏能否下载由 Steam 决定。
5. **下载**：串行队列（进度、暂停/继续、取消、重试、重启后恢复，可限定仅 Wi-Fi）与本地库（浏览、删除、检查更新）。队列有任务时由前台服务（`download/DownloadService.kt`）保活并显示通知；下载后按清单比对 SHA-1（`download/ContentVerifier.kt`），日志中记录 SHA-256。
   - 目录：Android 11+ 为 `下载/WorkshopManager/<标题> (<ID>)/`（应用写自己的文件无需权限）；更早版本及旧版本已下载的物品在应用私有目录。
   - 卸载重装后，应用对之前下载的文件失去所有权；覆盖被拒绝时改存到带 `[2]` 的新文件夹。
6. **订阅**：当前游戏的全部订阅（`GetUserFiles`）。顶部是游戏切换、搜索、排序与条件、批量管理；下面是状态页签、分组标签筛选（与发现页同一个面板，带条目数）和下载缺失/更新。名称、大小、订阅时间、更新时间、我的投票（`GetUserVoteSummary`）也在本地筛选。列表行右侧按状态给出下载、更新、暂停或菜单；长按进入多选，底栏换成下载、暂停、取消订阅和更多（校验修复、复制链接、删除本地、反选）。已失效的物品保留以便取消订阅。
7. **我的**：账号、Steam 账号设置（账户、偏好、语言、通知、资料、隐私、令牌、设备、家庭，均跳转网页）、设置（仅本应用：外观、下载、浏览、代理）、运行日志。
8. **浏览与预览**：详情页或本地库进入。未下载的物品只取清单，预览哪个文件才加载哪个（`content/DepotSource.kt`，缓存上限 1 GB）；旧式单文件物品走 `file_url`。
   - 预览组件：图片 Telephoto + coil-gif，音视频 Media3，代码高亮 Highlights，压缩包 Commons Compress；网页在沙箱 WebView 中运行（只能访问物品自身文件，禁止联网）；不支持或解码失败的格式提示用户用其他应用或专门工具打开。
   - 音视频边下边播：`content/StreamingFile.kt` 按播放位置拉取分块，拖到哪里从哪里取；取齐后落到缓存，才能保存/分享。旧式单文件物品（`file_url`）仍需下载完再播。
   - 播放器（`ui/player/`，控制层自绘）：长按 3 倍速、左右滑调进度、左/右半边上下滑调亮度/音量、双击暂停、倍速菜单、全屏与锁屏。
   - 可保存到手机、分享、用其他应用打开（保存需 Android 10+）；文件浏览页还提供“全部保存到手机”。预览缓存位于 `cacheDir/preview/`，自动限制为 1 GB，按最近使用淘汰（无手动清理界面）。

下载由前台服务保活；Android 15+ 对 `dataSync` 服务有后台时长上限，超时后任务转为暂停。

## 代码结构（`app/src/main/java/app/workshopmanager/`）

| 目录 | 职责 |
| --- | --- |
| `steam/` | CM 连接与重连、登录（扫码/凭证/Steam Guard）、令牌存储、游戏库 |
| `workshop/` | 工坊接口、数据模型、链接解析 |
| `download/` | 下载任务、队列、持久化、目录规则、哈希报告 |
| `content/` | 物品文件来源（本地 / 云端按需 / 流式）、类型识别、导出 |
| `data/` | 全局对象图、设置、发现页分页状态（`FeedController`）、订阅页状态（`SubscriptionsController`） |
| `ui/` | 按页面分目录：`discover` `detail` `browse` `preview` `player` `library` `downloads` `subscriptions` `settings` `me` `login` `notice`，以及 `nav` `components` `theme` |

## 预览与播放的真机验证（2026-12-23）

- 已验证：本地与云端文件列表；GIF、JSON、视频预览；长按 3 倍速、进出全屏；26.5 MB 未下载视频边下边播；下载到 `下载/WorkshopManager/`；保存与分享；须知页滑到底解锁。
- 未验证：网页/音频/压缩包/不支持格式的预览；左右与上下滑动手势、倍速菜单、锁屏、横版视频转横屏。

## 依赖踩坑记录

- `SteamClient.connect()` 首次会同步拉取服务器列表，**不能在主线程调用**（`NetworkOnMainThreadException`）。
- Steam 目录返回的 270xx 端口 CM 节点在部分代理下 WebSocket 握手失败（`EOFException: Not enough data available`，每个耗时约 5 秒）；`steam/CmServers.kt` 只保留 443 端口节点。
- 连接超时定时器必须按“每次连接尝试”区分，否则旧定时器会掐断新连接。
- `DepotDownloader` 下载失败或被关闭时不会结束其 completion future，需调用方 `completeExceptionally` / `cancel`。
- AGP 9.5.3 内置 Kotlin，不再应用 `org.jetbrains.kotlin.android`；`android.useAndroidX=true` 必须开启（okhttp-android 传递依赖 androidx）。
- JavaSteam POM 会带入 `okhttp-jvm`，与 OKHttp 5 的 `okhttp-android` 重复类：全局 `exclude group="com.squareup.okhttp3", module="okhttp-jvm"`，显式依赖 `okhttp:5.3.2`。
- Kotlin 引用 `in.dragonbra...` 包名必须用反引号（`in` 是关键字）。
- `zstd-jni` 使用 `@aar` 变体；`packaging.jniLibs.keepDebugSymbols` 同时包含 `libzstd-jni-*.so` 与 `libandroidx.graphics.path.so`，消除无 NDK strip 工具时的警告。
- targetSdk 37 强制 edge-to-edge：需在 `decorView` 上用 `WindowInsets` 设置上下内边距。
- Kotlin 编译 JVM 17（`compileOptions`），并开启 `coreLibraryDesugaring`。

## 真机验证记录（2026-12-23，Android 17 / arm64-v8a）

- 账号密码登录 + Steam 手机 App 确认：成功，拿到账号许可证列表。密码不落盘。
- 缓存 refresh token（AndroidKeyStore）重新登录：多次成功，无需密码/扫码。
- 我的游戏：解析出账号已拥有的游戏/应用，以及其中支持创意工坊的应用；按名称和 AppID 搜索正常；缓存读取正常（显示“缓存”）。
- 创意工坊：选中游戏后解析出第 1 页（标题/物品 ID/预览图已解析）。
- 下载（修复 BouncyCastle 后）：成功，总大小与 Steam Web API `GetPublishedFileDetails` 的 `file_size` 一致。
- 已知问题/待补测：
  - 部分 CM WebSocket 候选节点会失败；限定 443 端口后三次冷启动均一次连上（约 1 秒），看门狗仍保留重试。
  - 工坊关键词搜索、“加载更多”、从列表行点“下载”在真机界面上的完整点击流程未逐项回归（解析与参数已在桌面验证）。
  - 同一物品在 Android 与桌面逐文件 SHA-256 对比未做（桌面基线见 `JAVASTEAM_NOTES.md`）。
  - 扫码登录在真机已能完成认证（`开始AuthSessionViaQR` + 扫码），但引入 `TryAnotherCM` 重试后的完整扫码端到端尚未复测。
