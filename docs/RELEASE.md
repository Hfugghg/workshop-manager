# 发布检查清单

更新：2026-12-28。本文件只保留可执行的步骤和当前状态。

## 1. 版本号

| 位置 | 当前值 | 说明 |
| --- | --- | --- |
| `android-app/gradle.properties` 的 `wm.versionCode` / `wm.versionName` | 4 / `1.0.1` | 每次发布递增 `wm.versionCode`，并更新 `wm.versionName` |
| `desktop-app/gradle.properties` 的 `wm.versionCode` / `wm.versionName` | 4 / `1.0.1` | 独立构建时使用，和 `android-app/gradle.properties` 保持一致 |

## 2. Android 签名与产物

签名材料放在仓库根目录（已被 `.gitignore` 排除，**不要提交**）；`storeFile` 相对仓库根目录解析：

`keystore.properties`
```properties
storeFile=keystore/upload.jks
storePassword=…
keyAlias=upload
keyPassword=…
```

首次生成（由你保管，丢失后无法更新已发布应用）：

```powershell
keytool -genkeypair -keystore keystore\upload.jks -alias upload -keyalg RSA -keysize 4096 -validity 10000
```

构建与验证：

```powershell
cd android-app
.\gradlew :app:assembleRelease
# 产物：仓库根 build\WorkshopManager-release.apk
apksigner verify --print-certs ..\build\WorkshopManager-release.apk
adb install -r ..\build\WorkshopManager-release.apk
```

没有 `keystore.properties` 时 `assembleRelease` 仍会产出未签名 APK，**不能分发**。

## 3. 桌面端

```powershell
cd android-app
.\gradlew :desktop:packageInstaller     # 需要 tools\libmpv\libmpv-2.dll 与 Inno Setup 6+
```

- 产物：`build\WorkshopManager-<version>-setup.exe`、免安装版 `build\Workshop Manager\`。
- 安装包**没有 Authenticode 签名**，需要你提供证书；未签名分发需接受 SmartScreen 拦截。
- 许可证随包：APK `assets/`、免安装版 `licenses/`、安装后 `{app}\licenses\`（LICENSE、THIRD_PARTY_NOTICES、LGPL-2.1、mpv 说明）。

## 4. 发布前必须通过

```powershell
cd android-app
.\gradlew :core:allTests          # 当前 76 个，0 失败
.\gradlew :app:assembleDebug      # 回归
.\gradlew :app:lintDebug          # 当前 0 issues
cd ..\desktop-app
..\android-app\gradlew :desktop:test   # 需本机 libmpv；Windows 缺 libmpv-2.dll 时跳过 3 个播放器用例
```

`desktop-app` 独立根只用于 IDE 导入，正式构建仍走 `android-app`。

## 5. 已落实的安全与合规项（2026-12-28）

- [x] `usesCleartextTraffic=false`（业务地址全部 https；代理地址解析不算明文流量）
- [x] `org.json` 升级到 `20261213`（修复 GHSA-ghc9-756g-vrcv）
- [x] 代理字符串进日志前脱敏（`SteamSession`）
- [x] 许可证与第三方声明随 APK / 免安装版 / 安装包分发
- [x] Gradle wrapper（9.9.4，腾讯镜像 + SHA-256 校验）
- [x] `desktop-app` 独立 `settings.gradle.kts`（IDE 可单独导入）
- [x] 版本单一来源：`android-app/gradle.properties` 的 `wm.versionCode` / `wm.versionName`（`desktop-app` 独立根镜像同值）
- [x] 崩溃落盘：双端 `UncaughtExceptionHandler` 写 `crash/crash-*.txt`，下次启动在运行日志中提示；日志页支持复制
- [x] 下载/登录/游戏库错误文案映射与本地化（新增键已补齐 12 种语言）

## 6. 仍需人工决定

- [ ] 生成并保管 Android upload key；决定是否用 Play App Signing
- [ ] 桌面安装包是否购买代码签名证书
- [ ] `release` 是否开启 minify/资源裁剪（当前关闭，保持与 debug 行为一致）
- [ ] 版本号节奏与产物命名（当前 `WorkshopManager-<version>-setup.exe`）
- [x] GitHub Actions：`.github/workflows/ci.yml` 在 push 到 `main` 和 PR 时调用 `build.yml`（JavaSteam fork 发布到 mavenLocal → Android 测试/lint/APK + Windows 桌面测试/安装包）；推送 `v*` 标签时 `release.yml` 先跑同一套构建，再生成统一格式的中文发布说明并创建 GitHub Release
- [ ] 在仓库 Secrets 配置 Android 签名（`ANDROID_KEYSTORE_BASE64` = `base64 keystore/upload.jks`，以及 `ANDROID_KEYSTORE_PASSWORD`、`ANDROID_KEY_ALIAS`、`ANDROID_KEY_PASSWORD`）。发布必须包含签名 APK，可在推送标签前手动运行 CI 并启用 `sign_android` 验证。
- [ ] CI 尚未构建 Linux 安装包（deb/rpm），需要时再补
- [ ] 第三方许可版本核对（每次依赖升级后重跑）
- [ ] 第三方许可证合规检查：核对 `THIRD_PARTY_NOTICES.md` 与实际依赖、版本及许可证一致；确认 libmpv 的具体构建版本及 LGPL-2.1 适用范围；随发布包提供许可证全文、版权声明及对应源码获取方式，并确认 Android 分发方式满足 LGPL-2.1 第 6 条的适用要求。记录审核结果及所采用的合规方案。

## 7. 发布说明格式

推送 `v*` 标签时，`release.yml` 优先使用仓库中的 `docs/releases/<标签>.md` 作为 GitHub Release 正文。首发 `v1.0.0` 使用审核过的说明，包含项目简介和下载安装指引。没有对应文件时，工作流用 `scripts/release-notes.mjs` 根据上一个 `v*` 标签到当前标签的非合并提交自动生成中文说明。应用内更新弹窗会原样拉取并渲染正文。

提交标题按 Conventional Commits 前缀归类，展示时去掉 `type(scope):`，只保留描述：

| 提交标题 | 分区 | 示例 |
| --- | --- | --- |
| `feat:` / `feat(scope):` | 新功能 | `feat(update): 应用内多线程下载更新` |
| `fix:` / `fix(scope):` | 问题修复 | `fix(android): 修复未知来源权限跳转` |
| `perf:` / `perf(scope):` | 性能优化 | `perf(download): 提高并行分块速度` |
| 任意类型加 `!`，如 `feat!:` | 破坏性变更 | `feat!: 移除旧版设置存储` |
| 其他前缀或无前缀 | 其他 | `docs: 补充发布说明` |

- `feature`、`bugfix`、`hotfix` 分别等同于 `feat`、`fix`、`fix`；中文全角冒号也可以识别。
- 空分区不会输出；文末固定附 `**完整变更**` 链接（已有上一标签时为 compare 链接，首次发布时为该标签的提交列表）。
- 输出示例：

  ```markdown
  ## 新功能

  - 应用内多线程下载更新

  ## 问题修复

  - 修复未知来源权限跳转

  **完整变更**：[v1.0.0...v1.1.0](https://github.com/Hfugghg/workshop-manager/compare/v1.0.0...v1.1.0)
  ```

本地预览（标签需已存在）：

```powershell
node scripts/release-notes.mjs --tag v0.2.0 --repo Hfugghg/workshop-manager
```

没有前缀的提交会归入「其他」。请按上表前缀写提交标题。
