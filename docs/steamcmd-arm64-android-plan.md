# 手机端独立下载 Steam 创意工坊内容：基于 steamcmd-arm64 的方案文档（历史附录）

- 日期：2026-12-22
- 状态：**已放弃（仅历史附录）** —— 早期候选路线调研 + 方案设计，未在 Android 真机验证；JavaSteam 路线已在 Windows JVM 与 Android 真机跑通并成为唯一下载后端，本文档的 steamcmd/Box64/Termux/proot 方案不再采用、不再验证。
- **2026-12-22 更新**：后续核对到 JavaSteam 1.8.0（MIT，纯 JVM，含 `javasteam-depotdownloader` 模块）已支持 `PubFileItem`/`UgcItem` 下载与二维码登录，可在 Android 上原生运行，不需要 Box64/proot/rootfs。因此本文档的 steamcmd+Box64 路线改为**备选**；总体架构与最新结论见 [ARCHITECTURE.md](ARCHITECTURE.md) 与 [STEAM_INTEGRATION.md](STEAM_INTEGRATION.md)。
- **2026-12-23 更新**：JavaSteam 路线（fork `1.8.0-wm2` + `android-app`）已在 Android 真机上完成登录、浏览与工坊物品下载。真机结果见 [ANDROID_PROBE.md](ANDROID_PROBE.md)。
- **2026-12-25 更新**：steamcmd/Box64/Termux/proot 候选路线正式**放弃**，文档仅作历史附录；JavaSteam 是唯一下载后端。
- 关联仓库：<https://github.com/sonroyaalmerol/steamcmd-arm64>
- 本地验证目录：`tools\steamcmd`、`tools\DepotDownloader`（已 gitignore）

---

## 1. 目标与硬性约束

| 项 | 要求 |
| --- | --- |
| 运行设备 | Android 手机 / 平板 |
| 独立性 | **完完全全独立运行，不依赖电脑、不依赖任何常开设备/伴侣服务** |
| 网络 | 手机自身可开代理（Clash 等），允许 |
| 登录 | 用 Steam 账号登录（拥有对应 App） |
| 核心能力 | 浏览工坊（搜索/标签/详情/预览）+ 下载工坊物品到手机本地 + 本地播放 |
| 官方限制 | 官方没有提供移动端的工坊下载接口，所以本方案是**非官方**实现 |

### 1.1 前期已验证的事实（沿用）

- 匿名浏览可用：`steamcommunity.com/workshop/browse/?appid=<appId>` 可搜索/翻页/按标签筛选；`POST api.steampowered.com/ISteamRemoteStorage/GetPublishedFileDetails/v1/` 免 key 可取标题、作者、预览图、标签、文件大小；预览图 CDN 可直连。
- 工坊文件**没有公开下载 URL**：`file_url` 为空；`QueryFiles`、`GetUGCFileDetails` 需要 Web API key 且不提供下载地址；`ISteamUGC::DownloadItem` 只能在该 App 自身上下文 + Steam 客户端内调用，手机独立 App 用不了。
- 结论：要下载工坊文件，只能走 **Steam 账号协议（CM 登录 + UGC/depot 下载）**，即 steamcmd / DepotDownloader(SteamKit2) 走的路。
- Windows 上 `steamcmd +login <账号> +workshop_download_item <appId> <id>` 实测成功：无需订阅，拥有对应 App 即可下载；下载文件与 Steam 库中的副本逐字节一致（SHA-256 相同）；缓存凭证后可非交互登录。
- 物品里若含视频，手机端要考虑 faststart 重封装、HEVC/VP9 兼容和高码率 4K 的解码上限。

---

## 2. steamcmd-arm64 仓库到底提供了什么

### 2.1 定位（已核对仓库源码、Dockerfile、workflows）

它**不是 Android 应用，也不是 Android 可执行文件**，而是一个 **ARM64 Linux 的 Docker 镜像**：

- 基础镜像：`arm64v8/debian:trixie-slim`（或 bookworm），**glibc 用户态**。
- 核心思路：官方 `steamcmd` 是 **x86 32 位 ELF**，Valve 不提供 ARM64 版本；该镜像用 **Box64 / Box32**（x86_64 / x86 32 位用户态模拟器，MIT 许可）在 ARM64 上运行官方 `steamcmd_linux.tar.gz`。
- 镜像里做的事情：
  - 从 `ryanfortner.github.io/box64-debs` 安装多个 CPU 目标的 Box64 变体（generic、rk3588、sd888、sdoryon1、m1、tegra 等），脚本 `box64.sh` 根据环境变量 `ARM64_DEVICE` 选择二进制。
  - `ARM64_DEVICE=android` 对应 `box64-android` 包 —— 它是 **Box64 用 `-DBAD_SIGNAL=ON` 编译的变体**（用于对信号处理不友好的环境），**仍然运行在 Debian/glibc 用户态里**，并不是给 Android bionic 直接用的 APK/原生库。
  - 安装 armhf/arm64 运行库，设置 `BOX64_LD_LIBRARY_PATH=/usr/lib/box64-x86_64-linux-gnu:/usr/lib/box64-i386-linux-gnu`、`BOX64_LD_PRELOAD=libpthread.so.0`、`STEAM_RUNTIME=1`、`STEAMOS=1`，并在 `/etc/box64.box64rc` 写入 `[steamcmd]` 优化项（`DYNAREC_BIGBLOCK=3`、`CALLRET=2`、`STRONGMEM=1`）。
  - 下载官方 steamcmd 到 `/home/steam/steamcmd` 并首次运行自更新，把 `linux32/steamclient.so` 软链到 `/usr/lib/i386-linux-gnu/` 和 `/usr/lib/box64-i386-linux-gnu/`，把 `linux64/steamclient.so` 软链到 x86_64 对应目录。
- 许可：仓库自身 MIT；Box64 MIT；`steamcmd` 为 Valve 官方闭源二进制。
- 体积：Docker Hub 上 arm64 压缩镜像约 **262 MiB**（`root-bookworm-2026-07-19` 标签的 arm64 层 275,296,823 字节）；解压后 + steamcmd 自更新后预计 **800 MB ~ 1 GB+**。镜像每周自动重建（跟随 Box64 更新）。
- 历史说明：2024-07-07 之后的镜像移除了 QEMU user static（issue #7）；官方建议 32 位兼容有问题的宿主改用同作者的姊妹项目 `sonroyaalmerol/steam-depot-downloader`（基于 DepotDownloader）。

### 2.2 结论：能借它做什么、不能做什么

**能借用（真正有价值的部分）：**

1. 已验证的组件组合：`Box64(Box32) + 官方 steamcmd(x86 32 位) + 特定环境变量/软链/box64rc 调优`，这是 steamcmd 在 ARM64 上跑起来的关键配方。
2. `box64-android`（BAD_SIGNAL 构建）二进制本身。
3. 这些配置可直接搬进 Android 上的 Debian 用户态环境（Termux proot-distro 等）。

**不能直接拿它当 App：**

- Android 普通应用环境里没有 Docker，也没有 glibc；`steamcmd`、`box64-android` 都不能直接在 bionic 下当 App 进程运行。
- 要独立跑起来，必须在 Android 里带一套 **ARM64 Debian rootfs + proot（root 无关的用户态 chroot） + Box64 + steamcmd**，即把 Docker 镜像里的「用户态」抽出来放进 APK。
- 已有社区先例说明这条链路可行但偏折腾：
  - `ahshalaby/SteamCMD-on-Termux`：Termux + proot-distro Debian + box86/box64 + steamcmd（无 root）。
  - `TheKingFireS/TermuxDepotDownloader`：Termux + proot Debian + DepotDownloader（.NET，跑在 arm64 上，不需要 box）。
  - 已知问题：box86/box64 下 `steamcmd` 自更新后偶发 `steamconsole.so` dlopen 失败、`futex robust_list not initialized by pthreads`；proot 下无硬件加速、首次启动慢。

---

## 3. 可选路线对比

| | A. Termux 验证路线 | B. 独立 APK（内嵌 rootfs）路线 | C. 原生 .NET/SteamKit2 路线 |
| --- | --- | --- | --- |
| 做法 | 手机装 Termux → proot-distro Debian → Box64(android) + 官方 steamcmd → `workshop_download_item <appId> <id>` | 自研 APK 内嵌精简 Debian rootfs + proot + Box64 + steamcmd，App 启动子进程执行 | 自研 APK（.NET for Android 或 Kotlin+JNI 不适用），内嵌 SteamKit2（LGPL），用 CM 协议登录并实现 UGC/depot 下载（参考 DepotDownloader 的 `-app <appId> -pubfile <id>`） |
| 独立性 | 需装 Termux，不是单一 App | 完全独立 | 完全独立 |
| 体积 | Termux ~100 MB + rootfs ~1 GB | APK/资源 500 MB ~ 1.2 GB | 约 30–80 MB |
| 性能 | steamcmd 经 Box32 转译，启动慢（数十秒级），下载本身是网络 IO 为主，可接受 | 同 A，加上 rootfs 首启解压 | 原生 .NET，无模拟，最快最稳 |
| 登录体验 | steamcmd 只有控制台账号密码/令牌交互，**没有二维码登录**，需在 App UI 里用管道模拟控制台问答 | 同 A（或改进为委托 steamcmd 登录流程） | DepotDownloader 支持 `-qr`（手机 Steam App 扫码），也支持密码 + Steam Guard |
| 主要障碍 | 不是产品形态；Box64 兼容性随机 | Android 10+ 限制从应用可写目录 `execve`（W^X）；proot 需 ptrace/用户命名空间；SELinux；需把可执行文件/rootfs 作为 native 库或 assets 打包；体积大；后续维护重 | 需要自己实现/嵌入下载逻辑；Steam 私有协议变更风险；GPL 传染需注意（DepotDownloader 是 GPL-2.0，只参考流程、直接用 LGPL 的 SteamKit2 自写下载逻辑更干净） |
| 许可 | 自用无妨 | 自用无妨；公开发布要满足 Box64/SteamKit2 等许可证、且不得捆绑再分发闭源 steamcmd 的方式需谨慎 | SteamKit2 LGPL-2.1；自写代码可控 |

**建议：**

- 若目标是**尽快用 `steamcmd-arm64` 这套东西验证「手机自己就能登录并下载工坊内容」**：先走 **路线 A**（在真机上用 Termux 完成，最快、零打包工作），把 Box64+steamcmd 配方跑通、量出耗时和体积，再决定是否值得做 B。
- 若目标是**最终交付一个真正独立、轻量、体验好的 App**：**路线 C** 是技术上更优的终态（同作者姊妹仓库 `steam-depot-downloader` 正是因为在 ARM64 上跑 DepotDownloader 比跑 steamcmd 省心才存在）。**进一步核对发现 JavaSteam 1.8.0（Java/Kotlin 版 SteamKit，MIT）自带 DepotDownloader 模块（`PubFileItem`/`UgcItem`）与二维码登录，可直接在 Android 的 JVM 运行时原生运行** —— 与客户端 Kotlin 技术栈一致，因此路线 C 具体化为 `JavaSteamAdapter`（见 [ARCHITECTURE.md](ARCHITECTURE.md) 3.1）。B 路线仅在「必须原样复用 steamcmd」且 JavaSteam 实测失败时启动。
- 两条路线并不冲突：A 的验证结果（哪些工坊物品能下、下载速度、账号风控）对 C 同样适用。

---

## 4. 路线 A：在 Android 上验证 Box64 + steamcmd（第一步要做的）

### 4.1 前置条件

- 一台 Android 手机/平板（arm64-v8a，建议 Android 10+，至少 4 GB 可用存储）。
- 手机能通过 USB 调试连接本机 `adb`（当前 `adb devices` 为空，需要连接设备），或直接在手机上操作 Termux。
- 手机上有可用的网络代理（Clash 等），因为 `steamcommunity.com` / CM 登录直连可能不稳定。

### 4.2 步骤

1. 从 F-Droid 或 GitHub Releases 安装 Termux（不要用 Google Play 的旧版）。
2. 在 Termux 中：
   ```bash
   pkg update && pkg upgrade -y
   pkg install proot-distro -y
   proot-distro install debian
   proot-distro login debian
   ```
3. 在 Debian 中（与 steamcmd-arm64 的 Dockerfile 等价的操作）：
   ```bash
   dpkg --add-architecture armhf
   apt update
   apt install -y wget gnupg curl ca-certificates \
     libc6:armhf libstdc++6:armhf libcurl4t64:armhf libnuma1:armhf \
     libglib2.0-0t64:armhf libncurses6:armhf libbz2-1.0:armhf \
     libcurl3t64-gnutls:armhf libssl3t64:armhf zlib1g:armhf \
     liblzma5:armhf libsqlite3-0:armhf libgcc-s1:armhf libudev1:armhf libdbus-1-3:armhf
   # Box64 源
   wget -qO- https://ryanfortner.github.io/box64-debs/box64.list -O /etc/apt/sources.list.d/box64.list
   wget -qO- https://ryanfortner.github.io/box64-debs/KEY.gpg | gpg --dearmor -o /etc/apt/trusted.gpg.d/box64-debs-archive-keyring.gpg
   apt update && apt install -y box64-android
   ```
   > 注：在 proot 下是否需要 `box64-android`（BAD_SIGNAL）还是 `box64` 通用包，需要实测；仓库 README 的 `ARM64_DEVICE=android` 指向的就是前者。
4. 按 steamcmd-arm64 Dockerfile 配置环境与软链，解压官方 steamcmd：
   ```bash
   export BOX64_LD_LIBRARY_PATH=/usr/lib/box64-x86_64-linux-gnu:/usr/lib/box64-i386-linux-gnu
   export BOX64_LD_PRELOAD=libpthread.so.0
   export STEAM_RUNTIME=1 STEAMOS=1
   mkdir -p /home/steam/steamcmd && cd /home/steam/steamcmd
   curl -fsSL https://steamcdn-a.akamaihd.net/client/installer/steamcmd_linux.tar.gz | tar xvzf -
   ln -sf linux32/steamclient.so /usr/lib/i386-linux-gnu/steamclient.so
   ln -sf linux32/steamclient.so /usr/lib/box64-i386-linux-gnu/steamclient.so
   ln -sf linux64/steamclient.so /usr/lib/x86_64-linux-gnu/steamclient.so
   ln -sf linux64/steamclient.so /usr/lib/box64-x86_64-linux-gnu/steamclient.so
   ```
5. 运行并登录下载（交互式，输入账号密码与 Steam Guard 码；注意代理）：
   ```bash
   box64 ./steamcmd.sh +login <账号>    +workshop_download_item <appId> <id> +quit
   ```
6. 验证：对比下载目录 `steamapps/workshop/content/<appId>/<id>/` 与 Windows 上已下载同物品的 SHA-256；记录启动耗时、下载耗时、峰值内存、目录体积。

### 4.3 验收标准

- [ ] Termux + proot Debian 下 `box64 ./steamcmd.sh +quit` 能正常启动不崩溃；
- [ ] `+login` 走完 Steam Guard，`Logged in OK`；
- [ ] `workshop_download_item <appId> <id>` 成功，文件哈希与 Windows 端一致；
- [ ] 记录上述指标，确认手机端独立可行（无任何 PC/常开设备参与）。

---

## 5. 后续产品化（路线 B/C 共用）架构

无论下载器走 B（内嵌 rootfs+steamcmd）还是 C（SteamKit2），App 其余部分相同：

```
┌────────────────────────── Android App ──────────────────────────┐
│ UI (Kotlin/Compose 或 .NET MAUI)                                │
│  ├─ 浏览页：steamcommunity 工坊浏览 HTML 解析 / 公开详情 API      │
│  ├─ 搜索/标签/分页、预览图（星图缓存）                            │
│  ├─ 详情页：订阅数、标签、文件大小、预览、本地下载状态             │
│  ├─ 登录页：账号密码 + Steam Guard / 二维码（取决于下载器）       │
│  ├─ 下载管理：队列、进度、断点、校验                             │
│  └─ 本地库/播放页                                               │
│ 下载引擎                                                        │
│  ├─ B：proot + Box64 + 官方 steamcmd（子进程、stdin/stdout 管道）│
│  └─ C：内嵌 SteamKit2 的 .NET 库/进程（DepotDownloader 流程）    │
│ 播放引擎                                                        │
│  ├─ 直接播放：Media3/ExoPlayer（H.264/AAC MP4）                  │
│  ├─ 重封装：ffmpeg-kit（`-c copy -movflags +faststart`）         │
│  └─ 转码：HEVC/VP9/mpeg4/超高码率降级（按机型能力档位）           │
│ 内容展示                                                        │
│  └─ 视频类内容可在应用内播放或交由系统处理                     │
└─────────────────────────────────────────────────────────────────┘
```

- 工坊下载目录结构直接复用 Steam 的 `<id>/` 原始内容，便于和现有资源通用。
- 登录凭证必须只存应用私有目录（Android Keystore 加密），不可明文导出。
- 手机端视频处理：优先直接播放，必要时重封装或转码；注意 4K/高码率在手机上的解码上限。

---

## 6. 风险与合规

1. **非官方客户端风险**：steamcmd / SteamKit2 属社区/第三方登录方式，Valve 未授权在移动 App 中分发；存在账号风控、协议变更导致失效的可能，务必提示用户仅用自己的账号、自担风险，且不要将 Steam 密码/令牌写入日志或提交到代码库。
2. **许可证**：
   - steamcmd-arm64：MIT；Box64：MIT；SteamKit2：LGPL-2.1；DepotDownloader：GPL-2.0（不可把其代码直接并入闭源/公开分发的 App，除非整个 App 按 GPL 开源；只参考流程并直接用 SteamKit2 自写实现更稳妥）。
   - `steamcmd` 是 Valve 闭源二进制：自用/侧载问题不大；上架应用商店或公开分发时需谨慎，且 Play Store 对下载并执行外部可执行代码有政策限制。
3. **Android 平台限制**：Android 10+ 的 W^X / 应用数据目录禁止 `execve`，proot 的 ptrace、`/proc` 访问、SELinux 均可能因机型而异；内嵌 rootfs 的 App 需做充分兼容测试（参考 Termux 采用较低 targetSdk + 可执行文件放在 native lib 目录的做法）。
4. **体积/性能**：路线 B 的首启解压与 APK 体积代价大；路线 C 明显更优。
5. **法律/条款**：官方 Android 版受「技术和法律限制」不提供工坊访问；个人自用工具风险较低，但不应公开传播绕过的下载能力或再分发工坊内容。

---

## 7. 历史环境记录（2026-12-22，已过时）

> 以下为撰写本文档时的环境快照与当时待办，仅作历史记录。相关待办已被 JavaSteam 主路线取代，不再执行；最终采用 JavaSteam fork + 单 Android 工程 `android-app`（见 [ANDROID_PROBE.md](ANDROID_PROBE.md)）。

当时本机（2026-12-22）：

- `adb devices` 无已连接设备；本机没有 Docker、没有 WSL（`wsl --install` 未装发行版），因此无法在本机直接运行 arm64 Docker 镜像做验证。
- 已安装：.NET SDK 10.0.404、Java 26、Node、Python 3.14/3.12、ffmpeg/ffprobe、SteamCMD 与 DepotDownloader 3.4.0（位于本地工具目录，不入库；DepotDownloader 未运行）。
- MAUI/Android workload、完整 Android SDK 尚未安装（只有一个 `adb`）。

当时列出但已废弃的待办：路线 A（Termux + Box64 + steamcmd）或路线 C（.NET Android + SteamKit2）二选一、运行 DepotDownloader 验证、连接测试机执行路线 A、按结果再搭建 Android 工程。

---

## 8. 参考来源

- steamcmd-arm64：<https://github.com/sonroyaalmerol/steamcmd-arm64>（`README.md`、`trixie/Dockerfile`、`box64.sh`、`.github/workflows/trixie.yml`、`LICENSE`）
- 姊妹项目 steam-depot-downloader：<https://github.com/sonroyaalmerol/steam-depot-downloader>
- Box64：<https://github.com/ptitSeb/box64>；box64-debs 包说明（`box64-android` = `-DBAD_SIGNAL=ON`）：<https://github.com/ryanfortner/box64-debs>
- SteamCMD-on-Termux（Termux+proot+box86/64+steamcmd 先例）：<https://github.com/ahshalaby/SteamCMD-on-Termux>
- TermuxDepotDownloader：<https://github.com/TheKingFireS/TermuxDepotDownloader>
- DepotDownloader：<https://github.com/SteamRE/DepotDownloader>
- 官方移动端说明见官方帮助文档（该路线已放弃，仅作历史参考）。
- 本地实测数据：Steam 客户端与 steamcmd 的下载结果。
