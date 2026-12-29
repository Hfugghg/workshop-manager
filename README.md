# Workshop Manager

**Steam Workshop 第三方浏览、下载与资源管理工具**

| 项目 | 说明 |
| --- | --- |
| 当前版本 | [v1.0.0](https://github.com/Hfugghg/workshop-manager/releases/tag/v1.0.0)（2026-12-28） |
| 支持平台 | Android、Windows x64（Linux 仅预留平台实现入口，尚未实现） |
| 范围 | Steam 创意工坊（任意 AppID，由用户从自己的游戏库里选择） |
| 项目状态 | Android 端可日常使用；Windows 桌面端与 Android 共用业务代码和大部分界面，交互仍在逐项验证（细节见 [docs/ANDROID_PROBE.md](docs/ANDROID_PROBE.md)） |
| 文档版本 | 1.0.0（2026-12-29） |

## 下载安装

从 [Releases](https://github.com/Hfugghg/workshop-manager/releases) 下载最新版本：

- **Android**：`WorkshopManager-1.0.0.apk`（签名版）。如曾安装使用不同签名的测试版，Android 会要求先卸载；卸载会清除应用私有数据。
- **Windows x64**：`WorkshopManager-1.0.0-setup.exe`（安装版，中英文界面，可选桌面图标，默认装给当前用户）或 `WorkshopManager-1.0.0-windows-x64-portable.zip`（免安装版，解压后运行）。安装包未做代码签名，安全软件可能拦截提示。

## 1. 项目简介

Workshop Manager 是一个面向 Steam Workshop 的第三方客户端，提供比 Steam 客户端更灵活的创意工坊资源浏览、下载和本地管理体验，支持不同 AppID 的创意工坊内容。

它不打算重新实现 Steam 客户端，也不运行工坊内容（只提供常见文件格式的预览），专注于：

- 浏览和检索 Workshop 资源（搜索、分类、排序）。
- 查看资源详情、预览图、作者信息。
- 作者主页：查看作者的全部可见作品，按游戏切换、排序。
- 管理用户订阅的资源列表（Steam 账号侧）与本地收藏夹（应用侧，分开存储）。
- 批量下载、更新、校验 Workshop 内容。
- 管理本地已下载资源。
- 目标：在 Android、Windows 与 Linux 上提供一致的使用体验。

### 界面预览

**Android** · 模拟器实拍，使用未登录且未选择游戏的初始界面。

| 发现 | 下载 | 设置 |
| :---: | :---: | :---: |
| <img src="docs/ui/android-discover.png" width="240" alt="Android 发现页，中央可打开游戏库，底部可切换页面"> | <img src="docs/ui/android-downloads.png" width="240" alt="Android 下载页，顶部可在下载队列和已下载内容之间切换"> | <img src="docs/ui/android-settings.png" width="240" alt="Android 设置页，外观区可选择跟随系统、白天或黑夜模式"> |

**Windows** · 宽窗口下的订阅管理结构示意。左侧切换游戏和页面，中间筛选或多选订阅，选中条目后在右侧查看预览和操作。图中使用虚构条目及占位图。

![Windows 订阅管理结构图，左侧导航、中间订阅列表、右侧所选物品详情](docs/ui/windows-subscriptions.svg)

### Android 端现有功能

**账号与游戏库**

- 扫码或账号密码登录（支持 Steam Guard）。
- 游戏库：读取账号已拥有的游戏/应用，也可按名称或 AppID 在全部 Steam 游戏中搜索工坊可见且有物品的游戏；首次使用不预选游戏，之后记住上次选择。

**浏览与检索**

- 按游戏浏览工坊：顶部自动轮播热门卡片；排序支持热门（可选时间范围）、最新、订阅数、评分、赞同数；来源包含我的收藏、好友收藏与创建、已关注用户创建。
- 支持搜索、分组标签筛选、按游戏屏蔽标签；标签目录中整个工坊都没有物品携带的声明标签会自动隐藏（按整个工坊计算，不是按当前搜索/筛选结果）。
- 成人内容跟随账号的 Steam 内容偏好；长按卡片可快速加入下载队列。

**详情与链接**

- 查看资源详情、预览图、作者信息与作者主页（按游戏切换、排序）。
- 订阅/取消订阅、点赞点踩、分享链接。
- 可从其他应用分享工坊链接或直接点击工坊链接进入（`/sharedfiles/filedetails` 与 `/workshop/filedetails` 两种路径，纯 ID 也行）。

**文件预览**

- 不必整包下载即可预览物品内的图片、音视频（边下边播）、文本、网页、压缩包。
- 支持全部保存到手机、分享或用其他应用打开。

**订阅与下载管理**

- 订阅管理：状态页签、分组标签筛选、搜索、大小/时间/我的投票条件与排序、单项菜单与多选批量操作、下载缺失/全部更新。
- 下载队列与本地库：前台服务与通知、暂停/继续、清单物品的 SHA-1 完整性校验、检查更新；旧式单文件物品没有清单，不做校验。
- 下载与设置：仅 Wi-Fi 下载、动态取色、HTTP 代理、Steam 账号设置网页入口与运行日志。
- 保存位置：Android 11+ 保存到手机的 `下载/WorkshopManager/`；卸载重装后遇到不可覆盖文件会另存新文件夹。

**自动更新**

- 自动检查 GitHub Release（设置中可关闭）。
- 发现新版本时显示 Markdown 发布说明，在应用内按下载线程数并行下载，下载完成后交给系统安装（Android 需允许安装未知应用，Windows 启动安装程序）；暂不更新则跳过该版本。

**界面与其他**

- 底部导航栏为毛玻璃效果，只有选中项显示文字；向下浏览时收起，往回滑时复原。
- 首次启动显示使用须知与免责声明（[全文](android-app/core/src/jvmShared/resources/notice.md)）。
- 代码质量（2026-12-28）：81 个 JVM 单元测试 0 失败、0 跳过（`core` 76 + `desktop-app` 5），`lintDebug` 0 issues，debug 包构建通过；尚有 3 个 Compose 弃用警告（`Slider` 与新式 `SliderState`、桌面播放器 2 处）。订阅页与底栏在 Android 模拟器上回归测试（2026-12-26）。

### 桌面端（Windows）

与 Android 共用业务代码。宽窗口下左侧是侧栏（当前游戏、页面、账号），订阅页是桌面专用布局（状态页签、列表、右侧详情面板、多选与右键菜单），其余页面暂时沿用手机页面的宽屏排版。与手机版的差异：

- 登录凭据用 Windows DPAPI 加密；应用数据在 `%LOCALAPPDATA%\WorkshopManager\`，下载内容在“下载”文件夹的 `WorkshopManager\`。
- 代理：设置里留空时跟随系统代理。
- 视频和音频用内置播放器，支持边下边播（放不了的文件可交给系统播放器）；GIF 会动；暂不支持网页预览；工坊内容里的可执行文件和脚本只能在文件夹中查看，应用不会打开它们。
- Esc 返回上一页。
- Linux：目录已按 XDG 规范区分，但还没有系统密钥环实现，登录只在本次运行内有效，未做过运行验证。
- 打包：见下方「下载安装」与「构建」。

界面支持简体中文、繁體中文、English、日本語、한국어、Русский、Español、Português (Brasil)、Français、Deutsch、Italiano、Polski、Türkçe，默认跟随系统，设置页可切换；工坊标签页按同一语言请求，Valve 声明的标签由 Steam 返回本地化名（见 [docs/I18N.md](docs/I18N.md)）。

**尚未实现**：合集、前置依赖、更新记录、评论区、自定义下载目录、搜索历史、本地库搜索/排序/分组、自由标签的机翻兜底、首次启动须知的英文版等，详见 [docs/TODO.md](docs/TODO.md)。

### 构建

```powershell
$env:JAVA_HOME = '<JDK 25 安装目录>'
cd android-app             # Gradle 根目录，包含 :core（共享）、:app（Android）、:desktop（桌面）
gradle :app:assembleDebug
gradle :core:allTests :desktop:test   # 单元测试（JVM，不需要设备）
gradle :app:lintDebug
adb install -r ..\build\WorkshopManager-debug.apk
gradle :desktop:run        # 运行桌面端
gradle :desktop:packageInstaller   # Windows 安装程序；只要免安装版用 createReleaseDistributable
```

打好的 APK、安装包和免安装版文件夹（`Workshop Manager\`）统一收在仓库根目录的 `build\`。

桌面端播放视频和音频用 libmpv。Windows 构建前从 [zhongfly/mpv-winbuild](https://github.com/zhongfly/mpv-winbuild/releases) 下载 `mpv-dev-lgpl-x86_64-*.7z`，把其中的 `libmpv-2.dll` 解压到 `tools\libmpv\`（或用环境变量 `LIBMPV` 指向它）；Linux 运行时需要系统安装 libmpv（如 `libmpv2`）。

生成安装程序需要 [Inno Setup](https://jrsoftware.org/isinfo.php) 6 或更高版本：解压安装到 `tools\innosetup\`，或用环境变量 `ISCC` 指向 `ISCC.exe`。发布版只用 ProGuard 裁剪图标库（规则见 `desktop-app/packaging/proguard-rules.pro`）。

Gradle 需 9.9.4 或兼容版本；Android SDK 路径通过 `android-app/local.properties` 或 `ANDROID_HOME` 指定。

构建使用 JDK 25；Android 应用仍以 Java 17 字节码为目标，并由设备自带的 Android 运行时执行。依赖本地 Maven 仓库中的 JavaSteam fork（`1.8.0-wm2`，单独仓库：<https://github.com/Hfugghg/JavaSteam>，分支 `workshop-manager`；克隆到 `third_party/JavaSteam` 后按 [docs/JAVASTEAM_NOTES.md](docs/JAVASTEAM_NOTES.md) §5 构建并安装）。VS Code 工作区已配置（`.vscode/settings.json`）：Java 扩展不导入 Gradle 项目，`third_party/`、`tools/`、`.local/` 排除导入/编辑/搜索，`experiments/` 与 `.local/` 排除 SonarLint 独立分析与 Java 诊断。

本项目采用 [MIT License](LICENSE)；用到的第三方开源组件及许可证见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。本项目为非官方客户端，与 Valve 及任何游戏开发商无关。

## 2. 硬性约束

1. **Android 端完完全全独立**：不依赖电脑、不依赖任何常开设备或伴侣服务；允许手机自身开代理。
2. 通过 Steam 账号登录下载；**下载目标内容要求账号拥有对应 App**，不绕过付费/权限限制。
3. 不在客户端保存明文 Steam 密码；凭证、刷新令牌只存系统安全存储，不进入日志与代码仓库。
4. 桌面端与 Android 端尽量共用业务代码与下载逻辑。
5. 尊重创作者版权、Steam 平台规则。

## 3. 关键技术结论（已验证 / 已核对）

| 结论 | 状态 | 证据 |
| --- | --- | --- |
| 免登录浏览、搜索、分页、标签筛选工坊 | ✅ 已验证 | `steamcommunity.com/workshop/browse/?appid=<appId>` 可访问；`GetPublishedFileDetails/v1` 免 key 可取标题/作者/预览/标签/大小，但 `file_url` 为空 |
| 存在公开的工坊文件下载 URL | ❌ 不存在 | `file_url` 为空；`QueryFiles` / `GetUGCFileDetails` 需要 API key 且不提供下载地址 |
| 登录后列出账号拥有的游戏/应用 | ✅ 已验证 | 许可证列表 → PICS 包信息（`appids`）→ PICS 应用信息（`common.name` / `common.type` / `workshop_visible`）：解析出账号已拥有的 `game`/`application`，以及其中支持创意工坊的应用；桌面与 Android 真机均验证通过；支持名称/AppID 搜索与本地缓存 |
| 官方 `ISteamUGC::DownloadItem()` 可用于独立三方客户端 | ❌ 不可行 | 依赖运行中的 Steam 客户端与 App 自身上下文（已核对 Steamworks 文档） |
| `steamcmd` 用已登录账号下载工坊物品 | ✅ 实测通过（仅历史记录） | 已登录账号可下载订阅与非订阅物品；下载结果与 Steam 库文件 SHA-256 一致。早期候选方案，现已放弃 |
| 匿名 `steamcmd` 下载工坊物品 | ❌ 实测失败（仅历史记录） | 匿名连接成功，但两次均报 `Download item ... failed (No Connection)`；需要拥有该 App |
| 纯 JVM/Kotlin 实现账号登录 + 工坊下载（可在 Android 运行） | ✅ 桌面已验证；✅ Android 真机下载已通过 | **JavaSteam 1.8.0 自维护 fork `1.8.0-wm2`**（单独仓库 <https://github.com/Hfugghg/JavaSteam>，克隆到 `third_party/JavaSteam`；修复 3 个上游缺陷：`EWorkshopFileType.First`、CDN token 前导 `?`、Android 系统 `BC` provider 替换）：桌面 `PubFileItem` 下载结果的 SHA-256 与 steamcmd 一致；Android 真机（Android 17）凭证登录、缓存 token 登录、解析已拥有应用与支持工坊的应用、浏览工坊列表、下载成功（`file_size` 与 Steam API 一致）。详见 [docs/ANDROID_PROBE.md](docs/ANDROID_PROBE.md) |
| steamcmd 在 ARM64 上经 Box64/Box32 运行 | ❌ 已放弃（仅历史记录） | `sonroyaalmerol/steamcmd-arm64` 为 ARM64 Debian Docker 镜像 + Box64/Box32 + 官方 x86 32 位 steamcmd；Android 需自带 rootfs + proot，体积大、复杂度高，未实测也不再采用 |

**当前路线**：客户端 Kotlin + Compose Multiplatform；下载引擎统一使用 **JavaSteam（JVM/Android 通用）**。早期候选方案 Steamworks 适配器、steamcmd（含 Box64/Termux/proot/rootfs 与 steamcmd-arm64）、独立 DepotDownloader 均已放弃，文档中只保留实测记录；Remote 适配器仅作为可选的 P2 扩展，不得成为任何功能的必要前提。

## 4. 文档索引

| 文档 | 内容 |
| --- | --- |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | 总体架构、客户端模块划分、下载后端适配器、平台矩阵、关键决策 |
| [docs/STEAM_INTEGRATION.md](docs/STEAM_INTEGRATION.md) | Steam 接口能力矩阵、权限边界、实测记录、对初稿的勘误、未验证事项 |
| [docs/DATA_MODEL.md](docs/DATA_MODEL.md) | SQLite 数据结构、状态机、本地目录布局、凭证存储 |
| [docs/ROADMAP.md](docs/ROADMAP.md) | 分阶段路线、验收门槛、待验证问题 |
| [docs/JAVASTEAM_NOTES.md](docs/JAVASTEAM_NOTES.md) | JavaSteam 1.8.0 实测记录、自维护 fork（1.8.0-wm2）、库缺陷与修复、实测数据与哈希 |
| [docs/JAVASTEAM_FEATURES.md](docs/JAVASTEAM_FEATURES.md) | JavaSteam 功能及 RPC 清单，标记 Android 客户端的使用情况 |
| [docs/ANDROID_PROBE.md](docs/ANDROID_PROBE.md) | Android 客户端（`android-app`）：构建方式、功能、代码结构、依赖踩坑、警告清理、真机验证记录 |
| [docs/TODO.md](docs/TODO.md) | 待办清单：已完成、进行中与未开始事项 |
| [docs/I18N.md](docs/I18N.md) | 本地化机制、支持语言、词表维护脚本、Steam 标签本地化与机翻评估 |
| [docs/RELEASE.md](docs/RELEASE.md) | 发布检查清单：签名、产物、合规、测试门槛 |
| [docs/releases/v1.0.0.md](docs/releases/v1.0.0.md) | 1.0.0 发布说明（与 GitHub Release 正文一致） |
| [docs/PROJECT_DRAFT.md](docs/PROJECT_DRAFT.md) | 项目规划修订版：整合实测后的技术选型、缺陷清单、路线与风险（已按当前实现同步） |
| [docs/steamcmd-arm64-android-plan.md](docs/steamcmd-arm64-android-plan.md) | 历史附录（已放弃）：`sonroyaalmerol/steamcmd-arm64` 仓库分析、Termux/proot 验证步骤、内嵌 rootfs 方案细节 |
| [LICENSE](LICENSE) / [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) | 项目 MIT 许可证；第三方开源组件、版本与许可证汇总 |

## 5. 当前仓库内容

```text
workshop-manager/
├── README.md
├── LICENSE                       # MIT License
├── THIRD_PARTY_NOTICES.md        # 第三方开源组件与许可证汇总
├── .gitignore
├── .github/workflows/            # CI：构建、测试、发布
├── .vscode/settings.json         # VS Code 工作区配置
├── docs/
│   ├── TODO.md
│   ├── ARCHITECTURE.md
│   ├── DATA_MODEL.md
│   ├── ROADMAP.md
│   ├── STEAM_INTEGRATION.md
│   ├── JAVASTEAM_NOTES.md
│   ├── JAVASTEAM_FEATURES.md
│   ├── ANDROID_PROBE.md
│   ├── PROJECT_DRAFT.md
│   ├── I18N.md
│   ├── RELEASE.md
│   ├── releases/
│   │   └── v1.0.0.md             # 1.0.0 发布说明
│   └── steamcmd-arm64-android-plan.md
├── android-app/                  # Gradle 根目录（:core 共享、:app Android、:desktop 桌面）
│   ├── app/                      # Android 平台实现（Keystore、前台服务、播放器、WebView）
│   └── core/                     # Kotlin Multiplatform 共享模块（Steam 会话、下载、内容读取、界面）
├── desktop-app/                  # 桌面平台实现（Windows；Linux 预留），也可作为独立 Gradle 工程导入
├── experiments/
│   ├── javasteam-probe/          # JavaSteam 最小验证程序（Maven 工程；含 qr_viewer.py）+ OwnedGamesProbe
│   └── android-qr-mirror.py      # 桌面镜像手机二维码的小工具（可选，仅调试用）
├── licenses/                     # LGPL-2.1 与 mpv 声明
├── scripts/                      # i18n 检查/提取脚本与发布说明脚本
├── third_party/                  # 本地依赖源码，已 gitignore
│   └── JavaSteam/                # JavaSteam fork（单独仓库 https://github.com/Hfugghg/JavaSteam，分支 workshop-manager，版本 1.8.0-wm2）
└── tools/                        # 验证用工具，不属于 App 源码（已 gitignore）
    ├── jdk17/  jdk25/  gradle-8.14.3/  gradle-9.9.4/  android-sdk/  maven/    # 构建工具链（JDK 17 和 Gradle 8.14.3 用于构建 fork）
    ├── downloads/                # 工具压缩包下载缓存
    ├── steamcmd/                 # 早期候选方案验证用，已放弃
    └── DepotDownloader/          # 早期候选方案，未运行，已放弃
```

> ⚠️ **敏感文件**：`tools/`、探针的 `token/` 与 `out*/` 等本地目录已在 `.gitignore` 中，可能包含登录凭证与下载内容，切勿强制加入版本控制或分享。

## 6. 与初稿（0.1.0）的主要差异

<details>
<summary>展开查看历史规划差异</summary>

1. **下载后端**：初稿把 Steamworks Adapter 列为规划项；实测与文档核对后确认 `ISteamUGC::DownloadItem()` 不能在独立客户端中使用，改为**已否决**。新增 **JavaSteam Adapter** 作为 Android / 桌面统一的下载实现；SteamCMD 适配器最终未采用（已放弃，仅留实测记录）。
2. **ARM64 方案**：初稿列出 FEX-Emu；FEX 面向 x86_64，而官方 steamcmd 是 x86 32 位，需要 Box64 的 Box32 / box86 而非 FEX。采用 JavaSteam 后 Android 端不需要任何 x86 模拟层，`steamcmd-arm64` 路线已放弃。
3. **匿名下载**：初稿待验证的问题已有结论——匿名可浏览，但不能下载需要所有权的 App 的工坊物品。
4. **Remote Adapter**：保留为 P2 可选扩展；按硬性约束，Android 端必须独立完成下载，不能依赖远程服务。
5. **数据模型**：补充远端元数据与本地安装分离、账号会话、订阅与收藏分离、下载任务状态机等细节。

</details>
