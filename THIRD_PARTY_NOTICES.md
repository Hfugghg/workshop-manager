# 第三方开源组件与许可证汇总（THIRD_PARTY_NOTICES）

- 更新日期：2026-12-28
- 本项目自身采用 [MIT License](LICENSE)。
- 本文件汇总仓库中用到的第三方开源组件及其许可证，按用途分为：Android 应用运行时依赖、仅测试依赖、构建/验证工具与脚本。具体版本以 `android-app/core/build.gradle.kts`、`android-app/app/build.gradle.kts`、`desktop-app/build.gradle.kts`、`experiments/javasteam-probe/pom.xml` 和实际构建解析结果为准；各组件 jar/aar 内自带的 `LICENSE` / `NOTICE` 文件同时保留。
- 本项目是非官方客户端，与 Valve Corporation、Steam 平台及任何游戏开发商、发行商无隶属、合作、授权或认可关系。

## 1. Android 应用运行时依赖（随 APK 分发）

| 组件 | 版本 | 许可证 | 用途 / 说明 |
| --- | --- | --- | --- |
| [JavaSteam](https://github.com/Longi94/JavaSteam)（含 `javasteam-depotdownloader`） | 1.8.0-wm2（上游 1.8.0 的 [Workshop Manager fork](https://github.com/Hfugghg/JavaSteam)） | MIT | Steam CM 连接、登录、工坊查询与 depot 下载；上游 Copyright (c) 2018 Long Tran，fork 修改 Copyright (c) 2026 Hfugghg |
| [Bouncy Castle](https://www.bouncycastle.org/) `bcprov-jdk18on` | 1.86 | MIT（Bouncy Castle Licence） | RSA / AES / 摘要等加密能力，含 Android `BC` provider 替换 |
| [XZ for Java](https://tukaani.org/xz/java.html) `org.tukaani:xz` | 1.12 | 0BSD | xz 解压（depot 清单/数据块） |
| [zstd-jni](https://github.com/luben/zstd-jni) | 1.6.0-3 | BSD-2-Clause（内含 Zstandard，BSD-3-Clause） | zstd 解压 |
| [OkHttp](https://square.github.io/okhttp/) / [Okio](https://square.github.io/okio/) | 5.3.2 / 3.16.0 | Apache-2.0 | HTTP 客户端、认证与 CDN 请求、图片加载网络层 |
| [Ktor Client](https://ktor.io/)（`core` / `cio` / `websockets`） | 3.3.3 | Apache-2.0 | JavaSteam 的 CM WebSocket 连接（经 `okhttp` 等方式接入） |
| [Kotlin](https://kotlinlang.org/) 标准库 | 2.4.21 | Apache-2.0 | Kotlin 运行时 |
| [kotlinx.coroutines](https://github.com/Kotlin/kotlinx.coroutines) | 1.10.2 | Apache-2.0 | 异步与协程 |
| [kotlinx.serialization](https://github.com/Kotlin/kotlinx.serialization) | 1.9.0 | Apache-2.0 | JSON 序列化 |
| [kotlinx-io](https://github.com/Kotlin/kotlinx-io) / [kotlinx-collections-immutable](https://github.com/Kotlin/kotlinx.collections.immutable) | 0.8.0 / 0.4.0 | Apache-2.0 | 由 Ktor 等传递引入 |
| [Protocol Buffers](https://protobuf.dev/) `protobuf-java` | 4.31.1 | BSD-3-Clause | Steam 协议消息 |
| [Apache Commons](https://commons.apache.org/)（Lang / Compress / IO / Codec） | 3.20.0 / 1.28.0 / 2.20.0 / 1.19.0 | Apache-2.0 | 字符串工具、压缩包预览解码等 |
| [ZXing](https://github.com/zxing/zxing) `core` | 3.5.3 | Apache-2.0 | 二维码生成 |
| [AndroidX](https://developer.android.com/jetpack/androidx)（Activity、Lifecycle、Compose、Material3、Media3、Palette、Core、SavedState 等） | Compose BOM 2026.12.00；Media3 1.11.2 等 | Apache-2.0 | Android 界面、媒体播放与生命周期组件 |
| [Jetpack Compose](https://developer.android.com/compose) / [Compose Multiplatform 运行时](https://github.com/JetBrains/compose-multiplatform) | Compose 1.13.1 / 1.13.0 | Apache-2.0 | 声明式 UI 运行时与动画 |
| [Coil](https://github.com/coil-kt/coil) | 3.7.0 | Apache-2.0 | 图片加载与 GIF |
| [Haze](https://github.com/chrisbanes/haze) | 1.6.10 | Apache-2.0 | 模糊/材质效果 |
| [Telephoto](https://github.com/saket/telephoto) | 0.19.0 | Apache-2.0 | 图片缩放预览 |
| [Media3](https://github.com/androidx/media) | 1.11.2 | Apache-2.0 | 音频/视频播放 |
| [Highlights](https://github.com/SnipMeDev/Highlights) | 1.2.0 | Apache-2.0 | 代码语法高亮 |
| [JetBrains Markdown](https://github.com/JetBrains/markdown) `org.jetbrains:markdown` | 0.7.18 | Apache-2.0 | 解析更新提示中的 Markdown 发布说明 |
| [Accompanist DrawablePainter](https://github.com/google/accompanist) | 0.37.3 | Apache-2.0 | 由 Coil 等传递引入 |
| [Guava](https://github.com/google/guava) / failureaccess / listenablefuture | 33.3.1-android / 1.0.2 / 9999.0-empty | Apache-2.0 | 由 Media3 等传递引入 |
| [SLF4J](https://www.slf4j.org/) | 2.0.17 | MIT | 日志门面（Ktor 等） |
| [jspecify](https://jspecify.dev/) / [poko-annotations](https://github.com/drewhamilton/Poko) / org.jetbrains annotations | 1.0.0 / 0.18.7 / 23.0.0 | Apache-2.0 | 编译期/运行时注解 |
| [desugar_jdk_libs](https://github.com/google/desugar_jdk_libs) | 2.1.5 | GPL-2.0 WITH Classpath-exception-2.0 | Java 8+ API 脱糖（支持 minSdk 26） |

> 说明：AndroidX / Compose 等 Apache-2.0 组件数量较多，上表按组件族汇总；完整传递依赖列表可通过 `gradle app:dependencies --configuration debugRuntimeClasspath` 查看。`desugar_jdk_libs` 采用 GPL-2.0 + Classpath Exception，作为独立库链接进 APK 使用；如重新分发请保留其许可证与版权声明。

## 桌面端额外依赖（随桌面端分发）

桌面端同样使用上表中的 JavaSteam、Compose Multiplatform、OkHttp、Ktor、Coil、Haze 等组件，另有：

| 组件 | 版本 | 许可证 | 用途 / 说明 |
| --- | --- | --- | --- |
| [Compose Multiplatform Desktop](https://github.com/JetBrains/compose-multiplatform)（含 [Skiko](https://github.com/JetBrains/skiko) / Skia） | 1.13.0 | Apache-2.0（Skia 为 BSD-3-Clause） | 桌面界面与渲染 |
| [mpv / libmpv](https://github.com/mpv-player/mpv)（Windows 安装包内的 `libmpv-2.dll`，含静态链接的 [FFmpeg](https://ffmpeg.org) 等库） | 2026-12-26 `b7b815eabe` | LGPL-2.1+（使用 [zhongfly/mpv-winbuild](https://github.com/zhongfly/mpv-winbuild) 的 LGPL 构建） | 视频和音频播放；作为独立 DLL 动态加载，可用兼容版本替换，源码见上述仓库。Linux 使用系统的 libmpv，不随包分发 |
| [JNA](https://github.com/java-native-access/jna)（`jna` / `jna-platform`） | 5.x | Apache-2.0 或 LGPL-2.1+（本项目按 Apache-2.0 使用） | 调用 libmpv、Windows DPAPI、标题栏等原生接口 |
| [Telephoto](https://github.com/saket/telephoto) `zoomable` | 0.19.0 | Apache-2.0 | 图片缩放预览 |
| [org.json](https://github.com/stleary/JSON-java) | 20261213 | Public Domain（POM 标注） | JSON 读写 |

## 2. 仅测试依赖（不随 APK 分发）

| 组件 | 版本 | 许可证 | 说明 |
| --- | --- | --- | --- |
| [JUnit 4](https://junit.org/junit4/) | 4.13.2 | EPL-1.0 | JVM 单元测试 |
| [Hamcrest](https://hamcrest.org/) | 1.3（传递） | BSD-3-Clause | JUnit 匹配器 |
| [kotlinx-coroutines-test](https://github.com/Kotlin/kotlinx.coroutines) | 1.10.2 | Apache-2.0 | 协程测试 |
| [org.json](https://github.com/stleary/JSON-java) | 20261213 | Public Domain（POM 标注） | 单元测试中的 JSON 实现 |

## 3. 构建、探针与开发脚本（不随 APK 分发）

| 工具 / 组件 | 版本 | 许可证 | 用途 |
| --- | --- | --- | --- |
| [Gradle](https://gradle.org/) | 9.9.4（App）/ 8.14.3（JavaSteam fork） | Apache-2.0 | 构建系统 |
| [Android Gradle Plugin](https://developer.android.com/build) | 9.5.3 | Apache-2.0 | Android 构建插件 |
| [Kotlin Gradle Plugin](https://kotlinlang.org/) | 2.4.21 | Apache-2.0 | Kotlin/Compose 编译 |
| [Apache Maven](https://maven.apache.org/) | 3.10.3 | Apache-2.0 | `experiments/javasteam-probe` 构建 |
| Microsoft Build of OpenJDK / OpenJDK | 25（探针与 App 构建）、17（fork 构建） | GPL-2.0 WITH Classpath-exception-2.0 | 构建工具链 |
| Android SDK / Build-Tools / Platform-Tools | 35 / 37.2 等 | Android SDK License（非开源） | 仅作为构建与调试工具 |
| [console-qrcode](https://github.com/leaco/console-qrcode) | 1.0.1 | MIT | 探针终端二维码显示 |
| [Pillow](https://python-pillow.org/) | 13.0.0 | MIT-CMU（HPND 类） | `experiments/android-qr-mirror.py` 截图处理 |
| [qrcode](https://github.com/lincolnloop/python-qrcode) | 8.3.1 | BSD-3-Clause | `experiments/javasteam-probe/qr_viewer.py` 显示二维码 |
| Tcl/Tk（tkinter） | 随 Python 发行 | BSD 风格 | 探针与镜像工具窗口 |

> 探针 `pom.xml` 还直接使用 BouncyCastle、XZ for Java、zstd-jni、OkHttp 等与上表运行时相同的组件，版本见该文件。早期验证用的 `steamcmd`、Box64、Termux/proot、独立 DepotDownloader 均已放弃且不随项目分发，详见 `docs/STEAM_INTEGRATION.md` 与 `docs/steamcmd-arm64-android-plan.md`。

## 4. MIT / BSD 许可组件版权声明摘录

以下组件使用 MIT、BSD 或等价的宽松许可证；完整条款见各上游仓库或许可证文件：

- **JavaSteam** — Copyright (c) 2018 Long Tran，MIT License（<https://github.com/Longi94/JavaSteam>）。Workshop Manager fork 的修改部分 Copyright (c) 2026 Hfugghg（<https://github.com/Hfugghg/JavaSteam>）。
- **Bouncy Castle** — Copyright (c) 2000-2026 The Legion of the Bouncy Castle Inc.，MIT License / Bouncy Castle Licence（<https://www.bouncycastle.org/licence.html>）。
- **SLF4J** — Copyright (c) 2004-2022 QOS.ch Sarl，MIT License（<https://www.slf4j.org/license.html>）。
- **console-qrcode** — MIT License（<https://github.com/leaco/console-qrcode>）。
- **XZ for Java** — 0BSD（Public Domain 式许可，<https://tukaani.org/xz/java.html>）。
- **zstd-jni / Zstandard** — BSD-2-Clause / BSD-3-Clause，Copyright (c) Meta Platforms, Inc. and affiliates / Luben Karavelov。
- **Protocol Buffers** — BSD-3-Clause，Copyright (c) Google Inc.。
- **JUnit / Hamcrest** — EPL-1.0 / BSD-3-Clause。
- **qrcode / Pillow** — BSD-3-Clause / MIT-CMU。

Apache-2.0 组件（AndroidX、Compose、OkHttp、Ktor、Kotlin、Guava、Coil、Media3、Haze、Telephoto 等）的版权归各自作者所有，许可证全文见 <https://www.apache.org/licenses/LICENSE-2.0>。
