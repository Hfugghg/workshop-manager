# Workshop Manager

[![最新版本](https://img.shields.io/github/v/release/Hfugghg/workshop-manager?logo=github&label=Release&color=2563eb)](https://github.com/Hfugghg/workshop-manager/releases/latest)
[![累计下载量](https://img.shields.io/github/downloads/Hfugghg/workshop-manager/total?label=Downloads&color=0d9488)](https://github.com/Hfugghg/workshop-manager/releases)
[![构建与测试](https://github.com/Hfugghg/workshop-manager/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/Hfugghg/workshop-manager/actions/workflows/ci.yml)
[![MIT 许可证](https://img.shields.io/badge/License-MIT-7953b8)](LICENSE)

在 Android 和 Windows 上浏览 Steam 创意工坊、管理订阅、预览文件和批量下载物品。手机可以独立连接 Steam，电脑关机后也能下载。

[下载最新版](https://github.com/Hfugghg/workshop-manager/releases/latest) · [历次更新](https://github.com/Hfugghg/workshop-manager/releases) · [界面预览](#界面预览) · [常见问题](#常见问题) · [从源码构建](#从源码构建)

## 下载安装

| 平台 | 文件（点击下载） | 安装方式 |
| --- | --- | --- |
| Android 8.0 及以上 | [WorkshopManager-1.0.1.apk](https://github.com/Hfugghg/workshop-manager/releases/download/v1.0.1/WorkshopManager-1.0.1.apk) | 下载签名版 APK，按系统提示安装 |
| Windows x64 | [WorkshopManager-1.0.1-setup.exe](https://github.com/Hfugghg/workshop-manager/releases/download/v1.0.1/WorkshopManager-1.0.1-setup.exe) | 运行安装程序，默认安装到当前用户目录 |
| Windows x64 免安装版 | [WorkshopManager-1.0.1-windows-x64-portable.zip](https://github.com/Hfugghg/workshop-manager/releases/download/v1.0.1/WorkshopManager-1.0.1-windows-x64-portable.zip) | 完整解压后运行 Workshop Manager |

Android 测试版与正式版的签名可能不同。若系统要求先卸载，请先备份要保留的应用私有数据。Windows 安装包尚未签名，系统可能显示安全提示。Linux 仅预留了平台接口，暂无发行包。

## 快速开始

1. **登录 Steam**。打开「我的」，点击顶部账号卡片，使用二维码或账号密码登录，按提示完成 Steam Guard 验证。
2. **选择游戏**。在「发现」打开游戏库，从已有游戏中选择，也可以按名称或 AppID 搜索。下载需要当前账号拥有对应应用并具备访问权限。
3. **预览或下载**。打开物品详情，进入文件列表即可查看图片、阅读文本或在线播放音视频。长按物品卡片可直接加入下载队列。
4. **管理本地内容**。在「下载」查看进度、暂停或继续任务，在「已下载」中管理文件。需要批量补齐或更新时，打开「订阅」选择相应物品。

## 界面预览

### Android

模拟器截图展示首次使用时的发现页、下载队列和外观设置。

| 发现 | 下载 | 设置 |
| :---: | :---: | :---: |
| <img src="docs/ui/android-discover.png" width="240" alt="发现页的游戏库入口和底部导航"> | <img src="docs/ui/android-downloads.png" width="240" alt="下载队列与已下载内容切换入口"> | <img src="docs/ui/android-settings.png" width="240" alt="跟随系统、浅色和深色主题选项"> |

### Windows

宽窗口下，左侧栏用于切换游戏和页面。订阅页中间可以筛选、多选或右键操作，右侧同步显示所选物品的详情。按 `Esc` 返回上一页。

![Windows 订阅页布局示意，使用虚构物品和占位图](docs/ui/windows-subscriptions.svg)

## 主要功能

| 功能 | 可以做什么 |
| --- | --- |
| 发现与搜索 | 按热度、发布时间、订阅数或评分排序，按分组标签筛选，为不同游戏设置屏蔽标签 |
| 物品与作者 | 浏览作者的公开作品，订阅、投票和分享物品，按游戏切换作者作品列表 |
| 文件预览 | 按需读取图片、音视频、文本和压缩包，无需先下载整个物品。Android 还支持网页预览和分享文件 |
| 订阅管理 | 按状态、大小、时间和投票筛选，多选后批量操作，下载缺失内容或检查更新 |
| 下载与校验 | 调整并发线程数和下载地区，暂停或继续任务。有清单的物品支持 SHA-1 校验，旧式单文件物品无法进行清单校验 |
| 外观与语言 | 选择跟随系统、浅色或深色主题，切换 13 种界面语言。Android 还可跟随壁纸取色 |
| 应用更新 | 自动检查 GitHub Releases，查看发布说明并下载更新。可在设置中关闭自动检查 |

## 常见问题

### 切换 Steam 账号会删除下载的文件吗？

已下载的文件会保留。点击「我的」顶部账号卡片即可添加、切换或移除账号。有正在下载或排队的任务时，应用会先提示。确认切换后，未完成的任务会暂停，游戏库和订阅会按新账号重新加载。

应用不保存明文 Steam 密码。Android 使用 Keystore，Windows 使用 DPAPI 保护登录凭据。

### 文件保存在哪里？

- **Android 11 及以上**保存到手机的 `Download/WorkshopManager/`。重装后若无法覆盖原文件，应用会另建文件夹。
- **Windows** 默认保存到系统「下载」文件夹下的 `WorkshopManager\`。应用配置位于 `%LOCALAPPDATA%\WorkshopManager\`。

### 能登录，为什么文件列表打不开或下载速度很低？

登录、社区标签和文件下载使用不同的 Steam 服务。登录成功后，内容服务器仍可能连接超时。可以按以下顺序排查。

1. 打开「我的 → 运行日志」，查看失败的是社区标签、文件清单还是下载分块。
2. 在「我的 → 设置 → 下载地区」先试「自动」。如果当前节点持续超时，可切换预设地区或填写 Steam cell ID。**下次打开文件列表或开始下载时生效**。
3. 检查系统代理和应用内 HTTP 代理。修改 Steam 连接的代理设置后，重新登录再试。

「下载线程数」是同时请求分块的上限。节点响应慢或频繁重试时，增加线程数未必能提速。

## 从源码构建

项目使用 Kotlin 和 Compose Multiplatform。`android-app/core` 共享 Steam 会话、下载、预览和界面逻辑，`android-app/app` 和 `desktop-app` 分别提供 Android 与桌面平台实现。

以下 PowerShell 命令从仓库根目录开始执行。将 JDK 路径替换为本机安装目录，并通过 `ANDROID_HOME` 或 `android-app/local.properties` 设置 Android SDK 路径。当前构建使用 Android SDK Platform 37.2 和 Build Tools 37.0.0。

### 1. 安装 JavaSteam 依赖

使用 JDK 17 将 JavaSteam 分支的两个模块发布到本地 Maven 仓库。下面的提交对应 [CI 使用的版本](.github/workflows/build.yml) `1.8.0-wm3`。

```powershell
$env:JAVA_HOME = 'C:\Java\jdk-17'
git clone https://github.com/Hfugghg/JavaSteam.git third_party/JavaSteam
Push-Location third_party/JavaSteam
git checkout f4011eefa30cb0d9a0ad2fa7554fd452726c0a38
.\gradlew.bat -x test :publishToMavenLocal :javasteam-depotdownloader:publishToMavenLocal
Pop-Location
```

### 2. 构建应用

切换到 JDK 25，使用仓库自带的 Gradle Wrapper。按目标平台选择任务。

```powershell
$env:JAVA_HOME = 'C:\Java\jdk-25'
Set-Location android-app
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :core:allTests :desktop:test
.\gradlew.bat :app:lintDebug
```

Android 调试包输出到仓库根目录的 `build/WorkshopManager-debug.apk`。

Windows 播放器需要 [mpv 的 LGPL x64 开发包](https://github.com/zhongfly/mpv-winbuild/releases)。将 `libmpv-2.dll` 放到仓库根目录的 `tools/libmpv/`，或用 `LIBMPV` 指向该文件。生成安装包还需要 [Inno Setup 6](https://jrsoftware.org/isinfo.php) 或更高版本，可用 `ISCC` 指向 `ISCC.exe`。

```powershell
# 在 android-app 目录下执行
.\gradlew.bat :desktop:run
.\gradlew.bat :desktop:createReleaseDistributable
.\gradlew.bat :desktop:packageInstaller
```

## 开发文档

- [架构设计](docs/ARCHITECTURE.md) · [数据模型](docs/DATA_MODEL.md) · [Android 构建与验证](docs/ANDROID_PROBE.md)
- [Steam 接口与权限](docs/STEAM_INTEGRATION.md) · [JavaSteam 实测记录](docs/JAVASTEAM_NOTES.md) · [接口清单](docs/JAVASTEAM_FEATURES.md)
- [本地化](docs/I18N.md) · [待办事项](docs/TODO.md) · [路线图](docs/ROADMAP.md) · [发布流程](docs/RELEASE.md)
- [v1.0.1 发布说明](docs/releases/v1.0.1.md) · [v1.0.0 发布说明](docs/releases/v1.0.0.md)

## 许可与声明

© 2026 Hfugghg · [MIT License](LICENSE) · [第三方组件与许可证](THIRD_PARTY_NOTICES.md)

Workshop Manager 是非官方客户端，与 Valve 及游戏开发商无关联。请遵守 Steam 平台规则和创作者的授权条件。详见[使用须知与免责声明](android-app/core/src/jvmShared/resources/notice.md)。
