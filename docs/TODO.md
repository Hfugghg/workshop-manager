# 待办清单（TODO）

- 整理日期：2026-12-23；更新：2026-12-24（警告清理、构建与真机安装、VS Code 配置）
- 依据：[JAVASTEAM_FEATURES.md](JAVASTEAM_FEATURES.md)、[ROADMAP.md](ROADMAP.md)、[ANDROID_PROBE.md](ANDROID_PROBE.md) 和之前讨论中提过但没做的想法。
- 标记：`[x]` 已完成；`[~]` 做了一部分，或已实现但还没在真机验证完；`[ ]` 未做。
- **工作量** 小 / 中 / 大是粗略判断。`接口` 是 JavaSteam 里可能用到的方法，未完成条目里的接口大多**尚未实际调用过**，能否使用要先验证。

## 0. 需要你决定的事

- [x] **开源许可证**：已采用 MIT License（[LICENSE](../LICENSE)），第三方组件汇总见 [THIRD_PARTY_NOTICES.md](../THIRD_PARTY_NOTICES.md)（2026-12-25）。
- [ ] **筛选里的“排除”**：A 只保留勾选（推荐）/ B 默认全勾、取消即排除 / C 保持现状。
- [ ] **同组标签的匹配方式**：现在是“任一”，是否给每组加“任一 / 全部”开关。
- [ ] **范围**：是否做第 4 节的账号、社交功能。建议先不做，保持“工坊工具”的定位。
- [~] **桌面端**：Kotlin Multiplatform + Compose Multiplatform，界面与业务代码已和 Android 共用。待办：Windows 上登录后的功能逐项验证；安装包打包；内置视频播放器的格式覆盖验证、网页预览；桌面端界面按桌面习惯重做；Linux 密钥环（Secret Service）与运行验证。

## 1. 优先做：稳定性和发布准备

| 事项 | 说明 | 工作量 |
| --- | --- | --- |
| [x] 清理后初始化 git | 已完成；公开仓库：<https://github.com/Hfugghg/workshop-manager>；JavaSteam fork 单独仓库：<https://github.com/Hfugghg/JavaSteam> | 小 |
| [x] 警告清理与代码规范整理 | 2026-12-24：Android Lint 31 → 0 warnings；Kotlin 主代码/测试编译 0 warnings；KTX `SharedPreferences.edit`、`StorageManager.getAllocatableBytes`、`dataExtractionRules`、Compose `modifier` 参数顺序、非空 inflate parent 等；`WorkshopPatch` 去掉 Unsafe 反射，仅检查 fork 是否支持 `EWorkshopFileType.First`（本地 wm2 jar 已确认支持） | 小 |
| [x] 构建与真机安装验证 | 2026-12-24：`assembleDebug` 成功，`testDebugUnitTest` 32 个测试 0 失败（1 个 Windows 跳过），debug 包（0.1.0 / versionCode 2）已安装到 Android 真机 | 小 |
| [x] VS Code 工作区配置 | `.vscode/settings.json`：Java 扩展不导入 Gradle 项目；`third_party/`、`tools/` 排除导入与搜索；`experiments/` 排除 SonarLint 独立分析。JavaSteam fork 签名配置改为仅在提供 `signing.keyId` 时启用，Gradle 9.7.1 `tasks --all` 不再报 `secring.gpg` 缺失（已在 fork 仓库提交） | 小 |
| [~] 前台下载服务 + 通知进度 | 已实现；真机确认服务与下载正常，切后台/划掉应用后是否继续待测 | 中 |
| [~] 断点续传验证、暂停/继续 | 暂停/继续（含队列全部暂停、继续、清空）已实现，续传依赖下载器逐块校验；待真机验证 | 中 |
| [~] 仅 Wi-Fi 下载 | 已实现（设置页），待真机验证 | 小 |
| [x] 下载完整性校验 | 下载后按清单比对 SHA-1，不一致时重新校验分块并重下一次 | 中 |
| [~] 卸载重装后的旧文件 | 写入被拒绝时改存到新文件夹；待真机验证 | 中 |
| [~] 记住上次连通的 CM 节点 | 已实现，待真机验证 | 小 |
| [~] 单元测试 | 已覆盖链接与标签解析、内容读取、完整性校验、任务存储、订阅管理逻辑；2026-12-24 复核 32 个测试 0 失败（1 个在 Windows 上跳过）；下载队列、前台服务、Steam 连接和界面未覆盖 | 中 |
| [ ] 正式签名的 release 包 | 现在装的是 debug 包；签名密钥需要由你生成和保管 | 小 |

## 2. 创意工坊功能（核心，按建议顺序）

订阅管理是核心功能：已提为底部“订阅”标签，支持搜索、状态筛选、排序、多选批量下载/取消订阅/删除本地、一键更新、已失效物品清理。搜索、筛选、排序、多选和批量下载确认框已在真机验证；取消订阅、删除本地、更新待验证。目前按游戏查看，跨游戏总览未做。

| 事项 | 说明 | 接口 | 工作量 |
| --- | --- | --- | --- |
| [ ] 合集 | 查看合集内容、整包下载、一键订阅整个合集 | `PublishedFile.GetDetails`（带子项）、`SetSubscriptionListFromCollection` | 中 |
| [ ] 前置依赖物品 | 详情页列出依赖项，下载时提示一起下 | `GetDetails`（带子项） | 中 |
| [ ] 作者页 | 看同一作者的其他作品、显示作者名 | `GetUserFiles`、`Player.GetPlayerLinkDetails` | 中 |
| [ ] 粘贴链接 / ID 直达 | 已支持从其他应用分享含链接或纯 ID 的文字、以及点击工坊链接直接打开并进入详情（`MainActivity` → `WorkshopLinks`）；应用内粘贴/输入链接或 ID 的界面未做 | 已有 `WorkshopLinks` | 小 |
| [ ] 更新记录 | 详情页查看作者的更新日志 | `GetChangeHistory` | 小 |
| [~] 一键全部更新、后台定期检查 | 一键全部更新已实现，待真机验证；后台定期检查未做。更新后旧文件是否清理需验证 | `GetDetails` | 中 |
| [~] 多选批量操作 | 订阅页“批量管理”（顶部按钮或长按）支持下载/更新、校验修复、暂停、复制链接、删除本地、取消订阅（操作本身待真机验证）；批量订阅未做 | `Subscribe`、`Unsubscribe` | 中 |
| [x] 订阅列表筛选与排序 | 按下载状态、标签、大小、订阅/更新时间、我的投票筛选；按订阅时间、评分等排序，可倒序 | `GetUserFiles`、`GetUserVoteSummary` | 小 |
| [~] 收藏 | 浏览页可看“我的收藏”（接口已验证，界面待验证）；添加/取消收藏、本地分组未做 | `GetUserFiles` | 中 |
| [~] 浏览方式补齐 | 热门时间范围、最多赞同、好友收藏、好友创建、已关注用户创建已实现，界面待验证；“投过赞同票”没有找到可用接口 | `QueryFiles` | 中 |
| [~] 搜索全部商店游戏 | 游戏库输入名称或 AppID，通过 Steam 商店搜索 + 工坊物品计数筛选出当前账号工坊可见的游戏；库外游戏能否下载由 Steam 决定（已实现，待真机验证） | 商店搜索、`QueryFiles` 计数 | 小 |
| [~] 隐藏无物品的声明标签 | 标签目录中当前结果里没有任何物品携带的标签自动隐藏；已选中的标签仍保留以便取消（已实现，待真机验证） | 标签目录 + 结果标签统计 | 小 |
| [ ] 我发布的、我投过票的 | 放在“我的”里 | `GetUserFiles`、`GetUserVoteSummary` | 小 |
| [ ] 订阅前检查 | 不可订阅时说明原因 | `CanSubscribe` | 小 |
| [ ] 评论区 | 清单里的工坊接口没有评论，需要另找网页或社区接口 | 待调研 | 中 |

## 3. 界面和体验

- [x] 应用设置页（“我的 > 设置”）：外观（动态取色）、下载（仅 Wi-Fi、系统通知设置）、浏览（隐藏成人内容、按游戏屏蔽标签）、代理
- [x] 发现页顶部自动轮播热门卡片 + 长按卡片快速下载
- [x] 文件浏览页“全部保存到手机”，预览支持保存/分享/用其他应用打开
- [~] Steam 账号设置页：账户、偏好、语言、通知、资料、隐私、令牌、设备、家庭的网页入口；链接尚未逐个登录验证
- [ ] 平板 / 横屏双栏布局（中）
- [ ] 自定义下载目录（中）
- [ ] 搜索历史（小）
- [ ] 存储管理：查看和手动清理预览缓存（预览缓存已自动限制为 1 GB，按最近使用淘汰；界面未做）（小）
- [ ] 本地库搜索、排序、按游戏分组（目前本地库按完成时间倒序展示，带检查更新；搜索/排序/分组未做）（小）
- [ ] 旧式单文件物品也支持边下边播（目前只有清单物品 `DepotSource` 支持边下边播；旧式 `WebSource` 需下载完再播）（中）
- [ ] 多语言（中）

## 4. 可选：账号与社交（超出工坊范围）

| 事项 | 接口 | 工作量 |
| --- | --- | --- |
| [ ] 个人资料、钱包余额、地区 | `SteamFriends.requestProfileInfo`、`UserAccount.GetClientWalletDetails` | 小 |
| [ ] 游戏时长（游戏库按常玩排序） | `Player.GetOwnedGames` | 小 |
| [ ] 成就与统计（只读） | `SteamUserStats.getUserStats`、`Player.GetGameAchievements` | 中 |
| [ ] 云存档浏览和下载（先只读） | `Cloud.EnumerateUserFiles` / `GetFileDetails` | 中 |
| [ ] 好友列表与在线状态 | `SteamFriends` | 中 |
| [ ] 私聊和通知 | `FriendMessages`，需要后台保活 | 大 |
| [ ] 家庭共享库 | `FamilyGroups.GetSharedLibraryApps` | 中 |

## 5. 不建议做

- 游戏服务器、服务器查询、匹配大厅、游戏协调器、认证票据：给游戏和服务器用的，和工坊工具无关，部分有账号风险。
- 验证器绑定/移除、令牌撤销、购买流程、库存交易：出错代价高。
- 远程安装/启动游戏、Remote Play、群聊语音：工作量大，Steam 官方应用已提供其中多数功能。
- 发布、修改、删除工坊作品：需要电脑上的制作工具配合，手机上用处小。

## 6. 还没测过的现有功能

- [ ] 网页、音频、压缩包、不支持格式的预览
- [ ] 播放器：滑动调进度/亮度/音量、倍速菜单、锁屏、横版全屏
- [ ] 首次使用的选游戏界面
- [ ] 扫码登录完整流程、投票
- [ ] 搜索、加载更多、长按快速下载、检查更新、删除
- [ ] 超过 500 MB 的大物品下载、长时间断线重连、内存和发热
