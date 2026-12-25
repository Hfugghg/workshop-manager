# 开发路线（ROADMAP）

- 版本：0.2.4-draft（2026-12-25：标记 steamcmd 等候选方案已放弃、同步订阅/实现现状；2026-12-24：同步 Android 代码现状、警告清理；2026-12-23：Android Compose 客户端、文件预览与使用须知）
- 首要任务：**先验证下载链路（含 Android 独立下载），再开发完整 UI。**
- 图例：`[x]` 已完成并验证；`[~]` 部分完成/源码已核对但未运行；`[ ]` 未开始。
- 当前进度：`android-app`（Jetpack Compose，见 [ANDROID_PROBE.md](ANDROID_PROBE.md)）继续提供现有 Android 功能；`android-app/core` 的 KMP Android/JVM 共享模块现含 Feed/订阅控制器与领域契约，`desktop-app` 有 Compose Desktop 外壳和 Windows/Linux 打包目标。屏幕共享、Steam 会话、数据源接入和平台服务迁移仍未完成。

## 下一步（Android）

具体待办、优先级和需要决定的事项见 [TODO.md](TODO.md)。

## 阶段 0：下载链路验证（进行中，Android 端下载已打通）

### 0.1 公开数据（免登录）

- [x] 工坊浏览 URL、搜索、标签、分页（`browse/?appid=<appId>`）；2026-12-23 复核 `searchtext`/`browsesort`/`p` 参数、HTML 物品锚点解析与无工坊应用 500 行为。
- [x] 批量详情 `ISteamRemoteStorage/GetPublishedFileDetails/v1`（免 key），确认 `file_url` 为空。
- [x] 已拥有游戏/应用解析（许可证 → PICS 包/应用信息，识别 `workshop_visible`），桌面与 Android 真机已验证。
- [x] 预览图 CDN 可获取。
- [x] 订阅列表页未登录会跳转登录（`myworkshopfiles?browsefilter=mysubscriptions`）。

### 0.2 steamcmd（Windows 实测，历史记录 —— 已放弃）

> JavaSteam 路线跑通后，steamcmd（以及 Box64/Termux/proot/steamcmd-arm64、独立 DepotDownloader）不再作为候选方案；以下只保留已完成的实测结论，未完成条目不再执行。

- [x] 安装官方 steamcmd 并登录一次。
- [x] 下载已订阅物品 → 与 Steam 库 SHA-256 一致。
- [x] 下载未订阅物品 → 成功，拥有对应 App 即可。
- [x] 匿名登录测试 → 可连接，但下载需要所有权的物品报 `failed (No Connection)`。

### 0.3 Android 独立下载验证（**Go / No-Go 门槛**）

- [x] **JavaSteam 桌面 JVM 验证**（2026-12-22）：`experiments/javasteam-probe` 用 QR 登录 + `PubFileItem` 下载成功，文件 SHA-256 与 steamcmd 一致（需 2 个缺陷绕过，见 [JAVASTEAM_NOTES.md](JAVASTEAM_NOTES.md)）。
- [x] **JavaSteam Android 可行性验证**（2026-12-23）：最小 Android 工程 `android-app` 真机运行通过（凭证登录、缓存 token 登录、PICS 游戏列表、工坊浏览、DepotDownloader 下载工坊物品），修复见 [ANDROID_PROBE.md](ANDROID_PROBE.md)。
- [~] **Android 真机端到端验证**：凭证登录 + Steam Guard 确认 → 加载已拥有应用（含支持工坊的应用）→ 工坊第 1 页 29 项 → 下载成功（`file_size` 与 Steam API 一致）；待补：扫码登录完整端到端、工坊内搜索/加载更多/列表行下载的界面回归、同一物品与桌面逐文件 SHA-256 对比、长时间断线重连与内存/发热记录。
- [x] 订阅列表获取验证：账号协议 `PublishedFile.GetUserFiles` 可行。
- ~~对比方案~~（已废弃，不再需要）：Termux + proot-distro Debian + Box64/Box32 + steamcmd（步骤见 [steamcmd-arm64-android-plan.md](steamcmd-arm64-android-plan.md)）；ARM64 Docker 镜像方案。

**阶段 0 通过标准**：在一台 Android 手机上，不依赖任何 PC/常开设备，完成 ①二维码或凭证登录 ②按 ID 下载工坊物品 ③下载文件与 steamcmd/Steam 库一致。

## 阶段 1：最小可用客户端（MVP）

- [~] 搭建 Kotlin Multiplatform + Compose Multiplatform 工程（Android + Desktop JVM）：KMP 核心模块和桌面外壳已建立；现有 Android 屏幕、Steam 工作流与平台服务尚未迁移。
  - 工具链已就绪（JDK 25（App 与探针）、JDK 17（JavaSteam fork）、Gradle 8.14.3/9.9.4、Android SDK platforms 35/37.2、build-tools）。
  - 可复用 `android-app`：令牌存储、登录、工坊查询、下载与 Compose 界面已实现，需要迁移到公共模块。
- [ ] 公共模块：模型、SQLDelight 数据库（按 [DATA_MODEL.md](DATA_MODEL.md)，含 `owned_app`）、设置存储。
- [x] 资源 ID / URL 解析（Android：`WorkshopLinks.parseItemId` 支持 `?id=`、`sharedfiles/filedetails/?id=`、`workshop/filedetails` 与纯数字 ID，含单元测试；`MainActivity` 处理分享与 VIEW 链接）。
- [x] 资源详情页（Android）。
- [~] 下载后端接口 + JavaSteamAdapter（Android 已实现登录、下载、进度、取消；尚未抽成公共接口）。
- [x] 下载任务队列（Android：串行、重试、持久化恢复）。
- [~] 本地资源库（Android：列表、删除、文件浏览、导出；下载后按清单 SHA-1 自动校验，订阅页批量管理提供“校验修复”；本地库页单独的校验入口未做）。
- [x] 登录页（扫码与凭证 + Steam Guard）与安全令牌存储（Android）。

## 阶段 2：浏览与订阅

- [x] 资源搜索（关键词、排序、分页）与分组标签筛选（Android：查询走 CM，标签目录读网页并缓存，自动隐藏当前没有物品的声明标签；发现页顶部有自动轮播的热门卡片）。
- [~] 游戏库搜索全部 Steam 游戏（Android：名称/AppID → 商店搜索 + 工坊计数，过滤出工坊可见的游戏；待真机验证）。
- [x] 预览图磁盘缓存（Coil）。
- [~] Steam 订阅列表同步（Android 已实现订阅列表查看、搜索/状态/标签/大小/时间/我的投票筛选与排序、批量下载/校验修复/暂停/复制链接/删除本地/取消订阅；取消订阅、删除本地、更新待真机验证；跨游戏总览未做）。
- [ ] 本地收藏夹与自定义分类/标签（独立于 Steam 订阅）。
- [~] 更新检查（Android 比较 `timeUpdated`，订阅页有“全部更新”与缺失下载，本地库支持检查更新；待真机验证，更新后旧文件清理待验证）。

## 阶段 3：多平台与可选项（P1/P2）

- [~] Windows 桌面端构建/打包目标已配置，功能尚未迁移或验证。
- [~] Linux（x86_64）DEB/RPM 打包目标已配置，功能尚未迁移或验证；Linux ARM64 可选支持。
- ~~SteamCMDAdapter（桌面备选后端）~~ —— 已放弃：桌面端同样使用 JavaSteam，不封装 steamcmd。
- [ ] （P2，可选）RemoteAdapter：连接另一台设备上的下载服务；默认关闭，不得成为任何平台必需项。
- [ ] （P2）跨设备同步资源列表与任务（可选）。

## 关键决策点

1. **阶段 0.3 通过前不开始大规模 UI 开发。**
2. ~~若 JavaSteam 在 Android 上不可行~~（未发生，以下方案已废弃）：
   - 方案 B1（已放弃）：Android 端内嵌精简 Debian rootfs + proot + Box64 + steamcmd；
   - 方案 B2（仅历史备选）：改用其他原生协议实现或调整技术栈。
3. 下载目录默认位于应用可管理的外部存储目录，允许用户通过 SAF 选择自定义目录（阶段 1 实现前确认 Android 分区存储限制）。

## 阶段 0 遗留问题清单（对应初稿第 10 节）

| # | 问题 | 现状 |
| --- | --- | --- |
| 1 | steamcmd 能否稳定下载公开资源 | 历史记录：已验证单物品；该路线已放弃，不再补测 |
| 2 | 匿名能否满足下载 | 不能（已实测失败） |
| 3 | 登录后能否获取订阅列表 | 能（`PublishedFile.GetUserFiles`，Android 已实现） |
| 4 | steamcmd 结果能否被对应应用识别 | 历史记录：目录结构与文件一致（已验证）；该路线已放弃 |
| 5 | FEX / Box64 在目标 ARM64 设备兼容性 | 采用 JavaSteam 后不需要，相关路线已放弃 |
| 6 | 是否有更合适的官方 UGC 方式 | 无官方独立客户端方案；JavaSteam 为社区最优候选 |
| 7 | 是否需要远程下载服务 | 不需要（仅 P2 可选） |
| 8 | 已拥有游戏/应用列表 | 已验证（许可证 → PICS；桌面与 Android 真机均通过） |
