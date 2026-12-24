# JavaSteam 功能清单

## 范围和标记

- 基于 [third_party/JavaSteam](../third_party/JavaSteam) 的本地 fork；对照 `android-app/app/src/main` 的当前代码，而不是桌面实验程序。
- [x] 表示应用代码直接调用，或已沿 JavaSteam 封装确认在应用调用路径中使用；有些只在特定条件下执行。它不代表本次已经在真机验证。
- [ ] 表示未发现应用直接调用或尚未确认间接使用，并不证明运行时绝不会经过该功能。列表不包含 SDK 内部所有传递调用。
- 协议定义或 SDK 有方法不等于 Steam 服务器当前允许调用；具体功能可能要求登录、所有权、权限、API Key，或已发生变化。`Client`、`Notify` 等名称可能是通知，不应视作普通请求。
- 附录覆盖 fork 中 34 个 protobuf service 的全部 RPC 定义，以及手写 Steam handler 的主要公开方法；protobuf 消息字段、枚举、回调类型和任意 Web API 名称不逐项展开。

## 当前 Android 应用已使用

- [x] CM 目录及连接、WebSocket、连接状态回调与断线重连：[steam/CmServers.kt](../android-app/app/src/main/java/app/workshopmanager/steam/CmServers.kt)、[steam/SteamSession.kt](../android-app/app/src/main/java/app/workshopmanager/steam/SteamSession.kt)。
- [x] 账号密码与二维码认证、Steam Guard 设备/邮箱验证码或手机确认、认证状态轮询、令牌登录及退出：[steam/CredLogin.kt](../android-app/app/src/main/java/app/workshopmanager/steam/CredLogin.kt)、[steam/QrLogin.kt](../android-app/app/src/main/java/app/workshopmanager/steam/QrLogin.kt)、[steam/GuardAuthenticator.kt](../android-app/app/src/main/java/app/workshopmanager/steam/GuardAuthenticator.kt)、[steam/SteamSession.kt](../android-app/app/src/main/java/app/workshopmanager/steam/SteamSession.kt)。令牌安全存储由应用自行实现。
- [x] 接收账户信息和许可证；通过 PICS 查询包和应用信息，推导已拥有游戏及工坊支持：[steam/SteamSession.kt](../android-app/app/src/main/java/app/workshopmanager/steam/SteamSession.kt)、[steam/OwnedGames.kt](../android-app/app/src/main/java/app/workshopmanager/steam/OwnedGames.kt)。这里不是调用 `Player.GetOwnedGames`。
- [x] 工坊查询、搜索/过滤、详情、订阅列表、订阅状态、订阅/取消订阅及投票：[workshop/WorkshopApi.kt](../android-app/app/src/main/java/app/workshopmanager/workshop/WorkshopApi.kt)。
- [x] 读取 Steam 社区内容偏好：[workshop/ContentPreferences.kt](../android-app/app/src/main/java/app/workshopmanager/workshop/ContentPreferences.kt)。
- [x] 使用 DepotDownloader 的 PubFileItem 下载工坊物品，监听失败和进度：[download/DownloadJob.kt](../android-app/app/src/main/java/app/workshopmanager/download/DownloadJob.kt)。
- [x] 获取 depot 密钥、服务器、manifest 请求码、按需 CDN 令牌，下载 manifest/内容块并处理内容块：[content/DepotSource.kt](../android-app/app/src/main/java/app/workshopmanager/content/DepotSource.kt)。
- [x] 创建统一消息服务，以及使用 JavaSteam 日志接口：[steam/SteamSession.kt](../android-app/app/src/main/java/app/workshopmanager/steam/SteamSession.kt)、`App.kt`。
- [ ] 工坊标签网页抓取由应用自己的 HTTP 客户端实现，不应计为 JavaSteam 的社区网页接口：[workshop/TagCatalog.kt](../android-app/app/src/main/java/app/workshopmanager/workshop/TagCatalog.kt)。

## 按功能分类

### 登录与账号
- [x] 账号密码、二维码登录；Steam Guard 邮箱/设备验证码或手机确认；认证状态轮询。
- [x] 通过保存的令牌登录、Steam 会话登出和断线重连。
- [ ] 以刷新令牌生成访问令牌；枚举或撤销令牌、查询认证会话。
- [ ] 验证器绑定/移除和时间查询（TwoFactor 协议）。
- [ ] 钱包详情、账户地区、账户关联状态、好友邀请令牌。

### 社区、好友与聊天
- [x] 获取社区内容偏好并据此筛选工坊内容。
- [ ] 修改社区偏好、查询文本过滤词、公告与隐私设置。
- [ ] 好友列表、资料和在线/游戏状态；添加、删除、屏蔽好友及设置昵称。
- [ ] 好友私信、离线消息、消息历史、已读回执和表情回应。
- [ ] 创建/加入群聊，房间和成员管理、邀请链接、群角色、语音和消息。
- [ ] Steam 群组资料及群组聊天室；评论、物品和离线消息通知。
- [ ] 玩家资料背景、头像框、动态头像、个人资料主题和徽章；发布/删除状态。

### 创意工坊
- [x] 查询、搜索、排序和标签过滤；获取文件详情和用户订阅列表。
- [x] 查询订阅状态、订阅、取消订阅及点赞/点踩。
- [ ] 发布、修改和删除作品；读取历史、内容描述符和变更信息。
- [ ] 维护合集子项、应用关联和从合集设置订阅列表。
- [ ] 游戏内工坊物品使用时间跟踪、投票摘要和投票队列。

### 游戏、内容与其他
- [x] 许可证和 PICS 应用/包信息、完整工坊下载、清单与文件块按需读取。
- [ ] 游戏所有权票据、免费许可证请求、测试分支口令及产品变化查询。
- [ ] 云存档及 UGC 文件枚举、上传、下载、共享、删除和同步。
- [ ] 当前玩家数、排行榜、统计与成就接口。
- [ ] 游戏服务器登录/状态和服务器查询；匹配大厅创建、查询、加入和邀请。
- [ ] 家庭组、共享游戏库、购买请求和家长控制。
- [ ] 库存道具查询、交换、消耗及购买流程。
- [ ] 远程客户端游戏安装/卸载/启动、下载控制及 Remote Play 协议。
- [ ] 截图登记、游戏协调器消息、网络证书和客户端指标。

## 其他模块和通用功能

- [x] `SteamClient` / `SteamConfiguration`：连接配置、handler、回调和异步任务；应用使用 WebSocket。
- [x] `SteamDirectory.load`：通过 Web API 获取 CM 服务器。通用 `WebAPI.call` 能按名称请求 Web API，不意味着所有服务都有专用封装。
- [x] CDN `Client.downloadManifest`、`Client.downloadDepotChunk`、`DepotChunk.process`。
- [x] `SteamAuthentication.beginAuthSessionViaQR`、`beginAuthSessionViaCredentials`、`AuthSession.pollingWaitForResult`、`IAuthenticator`。
- [ ] `SteamAuthentication.generateAccessTokenForApp`：提供按刷新令牌生成访问令牌的方法，未发现应用直接调用。
- [x] DepotDownloader：`PubFileItem`、入队、开始/等待、取消及进度/失败监听。
- [ ] DepotDownloader：`UgcItem`、`AppItem`、分支/平台/架构/语言筛选和仅下载清单；存在接口，不代表每个组合都已验证。`verify` 字段在源码中标有 TODO，不应视为完整校验功能。
- [ ] `javasteam-cs`、`javasteam-dota2`、`javasteam-tf`、`javasteam-deadlock`：各游戏协调器协议定义；Android 构建未引入这些模块。
- [ ] JavaSteam samples：示例程序，不是 Android 客户端功能。

## 手写 Steam Handler 方法

以下按方法名列出；同名重载合并。以应用直接调用为勾选依据，下载器等内部传递调用未全面逐条标记。`handle...` 消息处理实现、属性和回调数据类未展开。

### SteamApps — 应用、许可证、Depot 与 PICS 产品信息

源码：[SteamApps.kt](../third_party/JavaSteam/src/main/java/in/dragonbra/javasteam/steam/handlers/steamapps/SteamApps.kt)

- [ ] `getAppOwnershipTicket`
- [x] `getDepotDecryptionKey`
- [ ] `requestEncryptedAppTicket`
- [ ] `picsGetAccessTokens`
- [ ] `picsGetChangesSince`
- [x] `picsGetProductInfo`
- [ ] `requestFreeLicense`
- [ ] `checkAppBetaPassword`
- [ ] `getLegacyGameKey`
- [ ] `picsGetPrivateBeta`
- [ ] `sendClientAppUsageEvent`
- [ ] `notifyGamesPlayed`

### SteamAuthTicket — 游戏及 Web API 身份票据

源码：[SteamAuthTicket.kt](../third_party/JavaSteam/src/main/java/in/dragonbra/javasteam/steam/handlers/steamauthticket/SteamAuthTicket.kt)

- [ ] `getAuthSessionTicket`
- [ ] `getAuthTicketForWebApi`

### SteamClientCommunication — 远程客户端应用管理与启动

源码：[SteamClientCommunication.kt](../third_party/JavaSteam/src/main/java/in/dragonbra/javasteam/steam/handlers/steamclientcommunication/SteamClientCommunication.kt)

- [ ] `getAllClientLogonInfo`
- [ ] `getClientAppList`
- [ ] `installClientApp`
- [ ] `setClientAppUpdateState`
- [ ] `uninstallClientApp`
- [ ] `enableOrDisableDownloads`
- [ ] `launchClientApp`
- [ ] `getClientLogonInfo`
- [ ] `getClientInfo`

### SteamCloud — 云文件、UGC 文件信息、上传与同步

源码：[SteamCloud.kt](../third_party/JavaSteam/src/main/java/in/dragonbra/javasteam/steam/handlers/steamcloud/SteamCloud.kt)

- [ ] `requestUGCDetails`
- [ ] `getSingleFileInfo`
- [ ] `shareFile`
- [ ] `getAppFileListChange`
- [ ] `clientFileDownload`
- [ ] `beginAppUploadBatch`
- [ ] `beginFileUpload`
- [ ] `commitFileUpload`
- [ ] `completeAppUploadBatch`
- [ ] `appCloudSyncStats`
- [ ] `signalAppLaunchIntent`
- [ ] `signalAppExitSyncDone`
- [ ] `externalStorageTransferReport`

### SteamContent — 内容服务器、清单请求码、CDN 令牌与补丁信息

源码：[SteamContent.kt](../third_party/JavaSteam/src/main/java/in/dragonbra/javasteam/steam/handlers/steamcontent/SteamContent.kt)

- [x] `getServersForSteamPipe`
- [ ] `getDepotPatchInfo`
- [x] `getManifestRequestCode`
- [x] `getCDNAuthToken`
- [ ] `requestPeerContentServer`
- [ ] `getPeerContentInfo`

### SteamFriends — 好友、群组、聊天、资料与昵称

源码：[SteamFriends.kt](../third_party/JavaSteam/src/main/java/in/dragonbra/javasteam/steam/handlers/steamfriends/SteamFriends.kt)

- [ ] `getCachedUsers`
- [ ] `getCachedClans`
- [ ] `isLocalUser`
- [ ] `getFriendSteamID`
- [ ] `getClanSteamID`
- [ ] `getPersonaName`
- [ ] `getPersonaAvatar`
- [ ] `setPersonaName`
- [ ] `getPersonaState`
- [ ] `setPersonaState`
- [ ] `resetPersonaStateFlag`
- [ ] `setPersonaStateFlag`
- [ ] `getFriendCount`
- [ ] `getFriendByIndex`
- [ ] `getFriendPersonaName`
- [ ] `getFriendPersonaState`
- [ ] `getFriendRelationship`
- [ ] `getFriendGamePlayedName`
- [ ] `getFriendGamePlayed`
- [ ] `getFriendAvatar`
- [ ] `getFriendPersonaStateFlags`
- [ ] `getFriendGameAppId`
- [ ] `getClanCount`
- [ ] `getClanByIndex`
- [ ] `getClanName`
- [ ] `getClanRelationship`
- [ ] `getClanAvatar`
- [ ] `sendChatMessage`
- [ ] `addFriend`
- [ ] `removeFriend`
- [ ] `joinChat`
- [ ] `leaveChat`
- [ ] `sendChatRoomMessage`
- [ ] `inviteUserToChat`
- [ ] `kickChatMember`
- [ ] `banChatMember`
- [ ] `unbanChatMember`
- [ ] `requestFriendInfo`
- [ ] `ignoreFriend`
- [ ] `requestProfileInfo`
- [ ] `requestMessageHistory`
- [ ] `requestOfflineMessages`
- [ ] `setFriendNickname`
- [ ] `requestAliasHistory`

### SteamGameCoordinator — 游戏协调器消息

源码：[SteamGameCoordinator.kt](../third_party/JavaSteam/src/main/java/in/dragonbra/javasteam/steam/handlers/steamgamecoordinator/SteamGameCoordinator.kt)

- [ ] `send`

### SteamGameServer — 游戏服务器登录与状态

源码：[SteamGameServer.kt](../third_party/JavaSteam/src/main/java/in/dragonbra/javasteam/steam/handlers/steamgameserver/SteamGameServer.kt)

- [ ] `logOn`
- [ ] `logOnAnonymous`
- [ ] `logOff`
- [ ] `sendStatus`

### SteamMasterServer — 游戏服务器查询

源码：[SteamMasterServer.kt](../third_party/JavaSteam/src/main/java/in/dragonbra/javasteam/steam/handlers/steammasterserver/SteamMasterServer.kt)

- [ ] `serverQuery`

### SteamMatchmaking — 大厅创建、查询、加入、邀请和元数据

源码：[SteamMatchmaking.kt](../third_party/JavaSteam/src/main/java/in/dragonbra/javasteam/steam/handlers/steammatchmaking/SteamMatchmaking.kt)

- [ ] `createLobby`
- [ ] `setLobbyData`
- [ ] `setLobbyMemberData`
- [ ] `setLobbyOwner`
- [ ] `getLobbyList`
- [ ] `joinLobby`
- [ ] `leaveLobby`
- [ ] `getLobbyData`
- [ ] `inviteToLobby`
- [ ] `getLobby`

### SteamNetworking — 网络证书请求

源码：[SteamNetworking.kt](../third_party/JavaSteam/src/main/java/in/dragonbra/javasteam/steam/handlers/steamnetworking/SteamNetworking.kt)

- [ ] `requestNetworkingCertificate`

### SteamNotifications — 评论、物品和离线消息通知

源码：[SteamNotifications.kt](../third_party/JavaSteam/src/main/java/in/dragonbra/javasteam/steam/handlers/steamnotifications/SteamNotifications.kt)

- [ ] `requestCommentNotifications`
- [ ] `requestItemAnnouncements`
- [ ] `requestOfflineMessageCount`

### SteamScreenshots — 截图登记

源码：[SteamScreenshots.kt](../third_party/JavaSteam/src/main/java/in/dragonbra/javasteam/steam/handlers/steamscreenshots/SteamScreenshots.kt)

- [ ] `addScreenshot`

### SteamUnifiedMessages — 统一消息服务和通知

源码：[SteamUnifiedMessages.kt](../third_party/JavaSteam/src/main/java/in/dragonbra/javasteam/steam/handlers/steamunifiedmessages/SteamUnifiedMessages.kt)

- [x] `createService`
- [ ] `removeService`
- [ ] `sendMessage`
- [ ] `sendNotification`

### SteamUser — 客户端登录、匿名登录和登出

源码：[SteamUser.kt](../third_party/JavaSteam/src/main/java/in/dragonbra/javasteam/steam/handlers/steamuser/SteamUser.kt)

- [x] `logOn`
- [ ] `logOnAnonymous`
- [x] `logOff`
- [ ] `kickPlayingSession`

### SteamUserStats — 玩家数量、排行榜与用户统计

源码：[SteamUserStats.kt](../third_party/JavaSteam/src/main/java/in/dragonbra/javasteam/steam/handlers/steamuserstats/SteamUserStats.kt)

- [ ] `getNumberOfCurrentPlayers`
- [ ] `findLeaderBoard`
- [ ] `createLeaderboard`
- [ ] `getLeaderboardEntries`
- [ ] `getUserStats`

### SteamWorkshop — 按用户操作枚举发布文件的旧接口

源码：[SteamWorkshop.kt](../third_party/JavaSteam/src/main/java/in/dragonbra/javasteam/steam/handlers/steamworkshop/SteamWorkshop.kt)

- [ ] `enumeratePublishedFilesByUserAction`

## 统一消息 RPC 完整清单

共 34 个 service、374 个 RPC；名称取自本地 `.proto`。`无返回` 仅说明声明的响应为 `NoResponse`，不判定通知方向。
勾选仅包含应用直接调用以及已核实的认证/内容服务器封装调用；未勾选项还可能被其他库内部路径间接使用。

### Authentication — 登录会话与令牌（15）

定义：[steammessages_auth.steamclient.proto:405](../third_party/JavaSteam/src/main/proto/in/dragonbra/javasteam/protobufs/steamclient/steammessages_auth.steamclient.proto#L405)

- [x] `GetPasswordRSAPublicKey`
- [x] `BeginAuthSessionViaQR`
- [x] `BeginAuthSessionViaCredentials`
- [x] `PollAuthSessionStatus`
- [ ] `GetAuthSessionInfo`
- [ ] `GetAuthSessionRiskInfo`
- [ ] `NotifyRiskQuizResults`（无返回）
- [ ] `UpdateAuthSessionWithMobileConfirmation`
- [x] `UpdateAuthSessionWithSteamGuardCode`
- [ ] `GenerateAccessTokenForApp`
- [ ] `EnumerateTokens`
- [ ] `GetAuthSessionsForAccount`
- [ ] `MigrateMobileSession`
- [ ] `RevokeToken`
- [ ] `RevokeRefreshToken`

### AuthenticationSupport — 认证支持接口（5）

定义：[steammessages_auth.steamclient.proto:423](../third_party/JavaSteam/src/main/proto/in/dragonbra/javasteam/protobufs/steamclient/steammessages_auth.steamclient.proto#L423)

- [ ] `QueryRefreshTokensByAccount`
- [ ] `QueryRefreshTokenByID`
- [ ] `RevokeToken`
- [ ] `GetTokenHistory`
- [ ] `MarkTokenCompromised`

### CloudGaming — 云游戏会话（2）

定义：[steammessages_auth.steamclient.proto:431](../third_party/JavaSteam/src/main/proto/in/dragonbra/javasteam/protobufs/steamclient/steammessages_auth.steamclient.proto#L431)

- [ ] `CreateNonce`
- [ ] `GetTimeRemaining`

### Chat — 好友状态（1）

定义：[steammessages_chat.steamclient.proto:980](../third_party/JavaSteam/src/main/proto/in/dragonbra/javasteam/protobufs/steamclient/steammessages_chat.steamclient.proto#L980)

- [ ] `RequestFriendPersonaStates`

### ChatRoom — 聊天群、房间、消息、语音与成员（52）

定义：[steammessages_chat.steamclient.proto:984](../third_party/JavaSteam/src/main/proto/in/dragonbra/javasteam/protobufs/steamclient/steammessages_chat.steamclient.proto#L984)

- [ ] `CreateChatRoomGroup`
- [ ] `SaveChatRoomGroup`
- [ ] `RenameChatRoomGroup`
- [ ] `SetChatRoomGroupTagline`
- [ ] `SetChatRoomGroupAvatar`
- [ ] `SetChatRoomGroupWatchingBroadcast`
- [ ] `JoinMiniGameForChatRoomGroup`
- [ ] `EndMiniGameForChatRoomGroup`
- [ ] `MuteUserInGroup`
- [ ] `KickUserFromGroup`
- [ ] `SetUserBanState`
- [ ] `RevokeInviteToGroup`
- [ ] `CreateRole`
- [ ] `GetRoles`
- [ ] `RenameRole`
- [ ] `ReorderRole`
- [ ] `DeleteRole`
- [ ] `GetRoleActions`
- [ ] `ReplaceRoleActions`
- [ ] `AddRoleToUser`
- [ ] `GetRolesForUser`
- [ ] `DeleteRoleFromUser`
- [ ] `JoinChatRoomGroup`
- [ ] `InviteFriendToChatRoomGroup`
- [ ] `LeaveChatRoomGroup`
- [ ] `CreateChatRoom`
- [ ] `DeleteChatRoom`
- [ ] `RenameChatRoom`
- [ ] `ReorderChatRoom`
- [ ] `SendChatMessage`
- [ ] `JoinVoiceChat`
- [ ] `LeaveVoiceChat`
- [ ] `GetMessageHistory`
- [ ] `GetMyChatRoomGroups`
- [ ] `GetChatRoomGroupState`
- [ ] `SetAppChatRoomGroupForceActive`
- [ ] `SetAppChatRoomGroupStopForceActive`（无返回）
- [ ] `AckChatMessage`（无返回）
- [ ] `CreateInviteLink`
- [ ] `GetInviteLinkInfo`
- [ ] `GetInviteInfo`
- [ ] `GetInviteLinksForGroup`
- [ ] `GetBanList`
- [ ] `GetInviteList`
- [ ] `DeleteInviteLink`
- [ ] `SetSessionActiveChatRoomGroups`
- [ ] `SetUserChatGroupPreferences`
- [ ] `DeleteChatMessages`
- [ ] `UpdateMemberListView`（无返回）
- [ ] `SearchMembers`
- [ ] `UpdateMessageReaction`
- [ ] `GetMessageReactionReactors`

### ClanChatRooms — Steam 群组聊天室（2）

定义：[steammessages_chat.steamclient.proto:1039](../third_party/JavaSteam/src/main/proto/in/dragonbra/javasteam/protobufs/steamclient/steammessages_chat.steamclient.proto#L1039)

- [ ] `GetClanChatRoomInfo`
- [ ] `SetClanChatRoomPrivate`

### ChatRoomClient — 聊天客户端通知（11）

定义：[steammessages_chat.steamclient.proto:1044](../third_party/JavaSteam/src/main/proto/in/dragonbra/javasteam/protobufs/steamclient/steammessages_chat.steamclient.proto#L1044)

- [ ] `NotifyIncomingChatMessage`（无返回）
- [ ] `NotifyChatMessageModified`（无返回）
- [ ] `NotifyMemberStateChange`（无返回）
- [ ] `NotifyChatRoomHeaderStateChange`（无返回）
- [ ] `NotifyChatRoomGroupRoomsChange`（无返回）
- [ ] `NotifyShouldRejoinChatRoomVoiceChat`（无返回）
- [ ] `NotifyChatGroupUserStateChanged`（无返回）
- [ ] `NotifyAckChatMessageEcho`（无返回）
- [ ] `NotifyChatRoomDisconnect`（无返回）
- [ ] `NotifyMemberListViewUpdated`（无返回）
- [ ] `NotifyMessageReaction`（无返回）

### ChatUsability — 聊天可用性指标（1）

定义：[steammessages_chat.steamclient.proto:1060](../third_party/JavaSteam/src/main/proto/in/dragonbra/javasteam/protobufs/steamclient/steammessages_chat.steamclient.proto#L1060)

- [ ] `NotifyClientUsabilityMetrics`（无返回）

### ChatUsabilityClient — 聊天可用性客户端通知（1）

定义：[steammessages_chat.steamclient.proto:1064](../third_party/JavaSteam/src/main/proto/in/dragonbra/javasteam/protobufs/steamclient/steammessages_chat.steamclient.proto#L1064)

- [ ] `NotifyRequestClientUsabilityMetrics`（无返回）

### ClientMetrics — 客户端指标（17）

定义：[steammessages_clientmetrics.steamclient.proto:271](../third_party/JavaSteam/src/main/proto/in/dragonbra/javasteam/protobufs/steamclient/steammessages_clientmetrics.steamclient.proto#L271)

- [ ] `ClientAppInterfaceStatsReport`（无返回）
- [ ] `ClientIPv6ConnectivityReport`（无返回）
- [ ] `SteamPipeWorkStatsReport`（无返回）
- [ ] `ReportReactUsage`（无返回）
- [ ] `ReportClientError`（无返回）
- [ ] `ClientBootstrapReport`（无返回）
- [ ] `ClientDownloadRatesReport`（无返回）
- [ ] `ClientContentValidationReport`（无返回）
- [ ] `ClientCloudAppSyncStats`（无返回）
- [ ] `ClientDownloadResponseCodeCounts`（无返回）
- [ ] `ReportClientArgs`（无返回）
- [ ] `ReportLinuxStats`（无返回）
- [ ] `ReportAccessibilitySettings`（无返回）
- [ ] `ReportClipShare`（无返回）
- [ ] `ReportClipRange`（无返回）
- [ ] `ReportEndGameRecording`（无返回）
- [ ] `ReportGamePerformance`（无返回）

### Cloud — 云存档与文件（26）

定义：[steammessages_cloud.steamclient.proto:371](../third_party/JavaSteam/src/main/proto/in/dragonbra/javasteam/protobufs/steamclient/steammessages_cloud.steamclient.proto#L371)

- [ ] `ClientLogUploadCheck`（无返回）
- [ ] `ClientLogUploadComplete`（无返回）
- [ ] `BeginHTTPUpload`
- [ ] `CommitHTTPUpload`
- [ ] `BeginUGCUpload`
- [ ] `CommitUGCUpload`
- [ ] `GetFileDetails`
- [ ] `EnumerateUserFiles`
- [ ] `Delete`
- [ ] `GetClientEncryptionKey`
- [ ] `CDNReport`（无返回）
- [ ] `ExternalStorageTransferReport`（无返回）
- [ ] `BeginAppUploadBatch`
- [ ] `CompleteAppUploadBatch`（无返回）
- [ ] `CompleteAppUploadBatchBlocking`
- [ ] `ClientBeginFileUpload`
- [ ] `ClientCommitFileUpload`
- [ ] `ClientFileDownload`
- [ ] `ClientDeleteFile`
- [ ] `ClientConflictResolution`（无返回）
- [ ] `GetAppFileChangelist`
- [ ] `SuspendAppSession`
- [ ] `ResumeAppSession`
- [ ] `SignalAppLaunchIntent`
- [ ] `SignalAppExitSyncDone`（无返回）
- [ ] `ClientGetAppQuotaUsage`

### CloudClient — 云存档客户端通知（2）

定义：[steammessages_cloud.steamclient.proto:400](../third_party/JavaSteam/src/main/proto/in/dragonbra/javasteam/protobufs/steamclient/steammessages_cloud.steamclient.proto#L400)

- [ ] `NotifyAppStateChange`（无返回）
- [ ] `ClientLogUploadRequest`（无返回）

### ContentServerDirectory — SteamPipe 内容服务器与清单（7）

定义：[steammessages_contentsystem.steamclient.proto:166](../third_party/JavaSteam/src/main/proto/in/dragonbra/javasteam/protobufs/steamclient/steammessages_contentsystem.steamclient.proto#L166)

- [x] `GetServersForSteamPipe`
- [ ] `GetDepotPatchInfo`
- [ ] `GetClientUpdateHosts`
- [x] `GetManifestRequestCode`
- [x] `GetCDNAuthToken`
- [ ] `RequestPeerContentServer`
- [ ] `GetPeerContentInfo`

### DepotContentDetection — 本地 Depot 内容检测（2）

定义：[steammessages_contentsystem.steamclient.proto:176](../third_party/JavaSteam/src/main/proto/in/dragonbra/javasteam/protobufs/steamclient/steammessages_contentsystem.steamclient.proto#L176)

- [ ] `GetAllDetectedAppContent`
- [ ] `GetDetectedContentSingleApp`

### FamilyGroups — 家庭组、共享库和购买请求（26）

定义：[steammessages_familygroups.steamclient.proto:442](../third_party/JavaSteam/src/main/proto/in/dragonbra/javasteam/protobufs/steamclient/steammessages_familygroups.steamclient.proto#L442)

- [ ] `CreateFamilyGroup`
- [ ] `GetFamilyGroup`
- [ ] `GetFamilyGroupForUser`
- [ ] `ModifyFamilyGroupDetails`
- [ ] `InviteToFamilyGroup`
- [ ] `ConfirmInviteToFamilyGroup`
- [ ] `ResendInvitationToFamilyGroup`
- [ ] `JoinFamilyGroup`
- [ ] `ConfirmJoinFamilyGroup`
- [ ] `RemoveFromFamilyGroup`
- [ ] `CancelFamilyGroupInvite`
- [ ] `GetUsersSharingDevice`
- [ ] `DeleteFamilyGroup`
- [ ] `UndeleteFamilyGroup`
- [ ] `GetPlaytimeSummary`
- [ ] `RequestPurchase`
- [ ] `GetPurchaseRequests`
- [ ] `RespondToRequestedPurchase`
- [ ] `GetChangeLog`
- [ ] `SetFamilyCooldownOverrides`
- [ ] `GetSharedLibraryApps`
- [ ] `SetPreferredLender`
- [ ] `GetPreferredLenders`
- [ ] `ForceAcceptInvite`
- [ ] `GetInviteCheckResults`
- [ ] `ClearCooldownSkip`

### FamilyGroupsClient — 家庭组客户端通知（3）

定义：[steammessages_familygroups.steamclient.proto:471](../third_party/JavaSteam/src/main/proto/in/dragonbra/javasteam/protobufs/steamclient/steammessages_familygroups.steamclient.proto#L471)

- [ ] `NotifyRunningApps`（无返回）
- [ ] `NotifyInviteStatus`（无返回）
- [ ] `NotifyGroupChanged`（无返回）

### FriendMessages — 好友消息与回应（6）

定义：[steammessages_friendmessages.steamclient.proto:128](../third_party/JavaSteam/src/main/proto/in/dragonbra/javasteam/protobufs/steamclient/steammessages_friendmessages.steamclient.proto#L128)

- [ ] `GetRecentMessages`
- [ ] `GetActiveMessageSessions`
- [ ] `SendMessage`
- [ ] `AckMessage`（无返回）
- [ ] `IsInFriendsUIBeta`
- [ ] `UpdateMessageReaction`

### FriendMessagesClient — 好友消息客户端通知（3）

定义：[steammessages_friendmessages.steamclient.proto:137](../third_party/JavaSteam/src/main/proto/in/dragonbra/javasteam/protobufs/steamclient/steammessages_friendmessages.steamclient.proto#L137)

- [ ] `IncomingMessage`（无返回）
- [ ] `NotifyAckMessageEcho`（无返回）
- [ ] `MessageReaction`（无返回）

### GameNotifications — 游戏通知和会话（6）

定义：[steammessages_gamenotifications.steamclient.proto:120](../third_party/JavaSteam/src/main/proto/in/dragonbra/javasteam/protobufs/steamclient/steammessages_gamenotifications.steamclient.proto#L120)

- [ ] `UserCreateSession`
- [ ] `UserDeleteSession`
- [ ] `UserUpdateSession`
- [ ] `EnumerateSessions`
- [ ] `GetSessionDetails`
- [ ] `UpdateNotificationSettings`

### GameNotificationsClient — 游戏通知客户端回调（2）

定义：[steammessages_gamenotifications.steamclient.proto:129](../third_party/JavaSteam/src/main/proto/in/dragonbra/javasteam/protobufs/steamclient/steammessages_gamenotifications.steamclient.proto#L129)

- [ ] `OnNotificationsRequested`（无返回）
- [ ] `OnUserStatusChanged`（无返回）

### Inventory — 库存、道具操作和购买（16）

定义：[steammessages_inventory.steamclient.proto:153](../third_party/JavaSteam/src/main/proto/in/dragonbra/javasteam/protobufs/steamclient/steammessages_inventory.steamclient.proto#L153)

- [ ] `GetInventory`
- [ ] `ExchangeItem`
- [ ] `GetEligiblePromoItemDefIDs`
- [ ] `AddPromoItem`
- [ ] `SafeModifyItems`
- [ ] `ConsumePlaytime`
- [ ] `ConsumeItem`
- [ ] `DevGenerateItem`
- [ ] `DevSetNextDrop`
- [ ] `SplitItemStack`
- [ ] `CombineItemStacks`
- [ ] `GetItemDefMeta`
- [ ] `GetUserPurchaseInfo`
- [ ] `PurchaseInit`
- [ ] `PurchaseFinalize`
- [ ] `InspectItem`

### InventoryClient — 库存客户端通知（1）

定义：[steammessages_inventory.steamclient.proto:172](../third_party/JavaSteam/src/main/proto/in/dragonbra/javasteam/protobufs/steamclient/steammessages_inventory.steamclient.proto#L172)

- [ ] `NotifyNewItems`（无返回）

### Parental — 家长控制与游戏时间（16）

定义：[steammessages_parental.steamclient.proto:175](../third_party/JavaSteam/src/main/proto/in/dragonbra/javasteam/protobufs/steamclient/steammessages_parental.steamclient.proto#L175)

- [ ] `EnableParentalSettings`
- [ ] `DisableParentalSettings`
- [ ] `GetParentalSettings`
- [ ] `GetSignedParentalSettings`
- [ ] `SetParentalSettings`
- [ ] `ValidateToken`
- [ ] `ValidatePassword`
- [ ] `LockClient`
- [ ] `RequestRecoveryCode`
- [ ] `DisableWithRecoveryCode`
- [ ] `RequestFeatureAccess`
- [ ] `ApproveFeatureAccess`
- [ ] `RequestPlaytime`
- [ ] `ApprovePlaytime`
- [ ] `GetRequests`
- [ ] `ReportPlaytimeAndNotify`

### ParentalClient — 家长控制客户端通知（4）

定义：[steammessages_parental.steamclient.proto:194](../third_party/JavaSteam/src/main/proto/in/dragonbra/javasteam/protobufs/steamclient/steammessages_parental.steamclient.proto#L194)

- [ ] `NotifySettingsChange`（无返回）
- [ ] `NotifyUnlock`（无返回）
- [ ] `NotifyLock`（无返回）
- [ ] `NotifyPlaytimeUsed`（无返回）

### Player — 玩家资料、好友、游戏、成就和社区偏好（53）

定义：[steammessages_player.steamclient.proto:858](../third_party/JavaSteam/src/main/proto/in/dragonbra/javasteam/protobufs/steamclient/steammessages_player.steamclient.proto#L858)

- [ ] `GetRecentPlaytimeSessionsForChild`
- [ ] `GetPlayerLinkDetails`
- [ ] `GetMutualFriendsForIncomingInvites`
- [ ] `GetOwnedGames`
- [ ] `GetPlayNext`
- [ ] `GetFriendsGameplayInfo`
- [ ] `GetGameBadgeLevels`
- [ ] `GetProfileBackground`
- [ ] `SetProfileBackground`
- [ ] `GetMiniProfileBackground`
- [ ] `SetMiniProfileBackground`
- [ ] `GetAvatarFrame`
- [ ] `SetAvatarFrame`
- [ ] `GetAnimatedAvatar`
- [ ] `SetAnimatedAvatar`
- [ ] `GetSteamDeckKeyboardSkin`
- [ ] `SetSteamDeckKeyboardSkin`
- [ ] `GetProfileItemsOwned`
- [ ] `GetProfileItemsEquipped`
- [ ] `SetEquippedProfileItemFlags`
- [ ] `GetEmoticonList`
- [ ] `GetCommunityBadgeProgress`
- [ ] `GetTopAchievementsForGames`
- [ ] `GetAchievementsProgress`
- [ ] `GetGameAchievements`
- [ ] `GetFavoriteBadge`
- [ ] `SetFavoriteBadge`
- [ ] `GetProfileCustomization`
- [ ] `GetPurchasedProfileCustomizations`
- [ ] `GetPurchasedAndUpgradedProfileCustomizations`
- [ ] `GetProfileThemesAvailable`
- [ ] `SetProfileTheme`
- [ ] `SetProfilePreferences`
- [ ] `PostStatusToFriends`
- [ ] `GetPostedStatus`
- [ ] `DeletePostedStatus`
- [ ] `ClientGetLastPlayedTimes`
- [ ] `GetTimeSSAAccepted`
- [ ] `AcceptSSA`
- [ ] `GetNicknameList`
- [ ] `GetPerFriendPreferences`
- [ ] `SetPerFriendPreferences`
- [ ] `AddFriend`
- [ ] `RemoveFriend`
- [ ] `IgnoreFriend`
- [x] `GetCommunityPreferences`
- [ ] `SetCommunityPreferences`
- [ ] `GetTextFilterWords`
- [ ] `GetNewSteamAnnouncementState`
- [ ] `UpdateSteamAnnouncementLastRead`
- [ ] `GetPrivacySettings`
- [ ] `GetDurationControl`
- [ ] `RecordDisconnectedPlaytime`

### PlayerClient — 玩家状态客户端通知（8）

定义：[steammessages_player.steamclient.proto:914](../third_party/JavaSteam/src/main/proto/in/dragonbra/javasteam/protobufs/steamclient/steammessages_player.steamclient.proto#L914)

- [ ] `NotifyLastPlayedTimes`（无返回）
- [ ] `NotifyFriendNicknameChanged`（无返回）
- [ ] `NotifyFriendEquippedProfileItemsChanged`（无返回）
- [ ] `NotifyNewSteamAnnouncementState`（无返回）
- [ ] `NotifyCommunityPreferencesChanged`（无返回）
- [ ] `NotifyTextFilterWordsChanged`（无返回）
- [ ] `NotifyPerFriendPreferencesChanged`（无返回）
- [ ] `NotifyPrivacyPrivacySettingsChanged`（无返回）

### PublishedFile — 创意工坊文件和合集（33）

定义：[steammessages_publishedfile.steamclient.proto:725](../third_party/JavaSteam/src/main/proto/in/dragonbra/javasteam/protobufs/steamclient/steammessages_publishedfile.steamclient.proto#L725)

- [x] `Vote`
- [x] `Subscribe`
- [x] `Unsubscribe`
- [ ] `CanSubscribe`
- [ ] `GetSubSectionData`
- [ ] `Publish`
- [x] `GetDetails`
- [ ] `GetItemInfo`
- [x] `GetUserFiles`
- [ ] `GetUserFileCount`
- [x] `AreFilesInSubscriptionList`
- [ ] `Update`
- [ ] `Delete`
- [ ] `GetChangeHistoryEntry`
- [ ] `GetChangeHistory`
- [ ] `RefreshVotingQueue`
- [x] `QueryFiles`
- [ ] `AddAppRelationship`
- [ ] `RemoveAppRelationship`
- [ ] `GetAppRelationships`
- [ ] `GetAppRelationshipsBatched`
- [ ] `StartPlaytimeTracking`
- [ ] `StopPlaytimeTracking`
- [ ] `StopPlaytimeTrackingForAllAppItems`
- [ ] `SetPlaytimeForControllerConfigs`
- [ ] `AddChild`
- [ ] `RemoveChild`
- [ ] `SetCollectionChildren`
- [ ] `SetSubscriptionListFromCollection`
- [ ] `GetUserVoteSummary`
- [ ] `GetItemChanges`
- [ ] `GetContentDescriptors`
- [ ] `UpdateContentDescriptors`

### PublishedFileClient — 创意工坊客户端通知（3）

定义：[steammessages_publishedfile.steamclient.proto:761](../third_party/JavaSteam/src/main/proto/in/dragonbra/javasteam/protobufs/steamclient/steammessages_publishedfile.steamclient.proto#L761)

- [ ] `NotifyFileSubscribed`（无返回）
- [ ] `NotifyFileUnsubscribed`（无返回）
- [ ] `NotifyFileDeleted`（无返回）

### RemoteClient — 远程客户端与 Remote Play（14）

定义：[steammessages_remoteclient_service.steamclient.proto:10](../third_party/JavaSteam/src/main/proto/in/dragonbra/javasteam/protobufs/steamclient/steammessages_remoteclient_service.steamclient.proto#L10)

- [ ] `GetPairingInfo`
- [ ] `NotifyOnline`（无返回）
- [ ] `GetRecentClients`
- [ ] `MarkTaskComplete`
- [ ] `NotifyReplyPacket`（无返回）
- [ ] `AllocateRelayServer`
- [ ] `AllocateSDR`
- [ ] `SendSteamBroadcastPacket`（无返回）
- [ ] `SendSteamToSteamPacket`（无返回）
- [ ] `SendRemotePlaySessionStarted`
- [ ] `SendRemotePlaySessionStopped`（无返回）
- [ ] `SendRemotePlayTogetherPacket`（无返回）
- [ ] `CreateRemotePlayTogetherInvitation`
- [ ] `DeleteRemotePlayTogetherInvitation`

### RemoteClientSteamClient — 远程客户端通知（7）

定义：[steammessages_remoteclient_service.steamclient.proto:27](../third_party/JavaSteam/src/main/proto/in/dragonbra/javasteam/protobufs/steamclient/steammessages_remoteclient_service.steamclient.proto#L27)

- [ ] `NotifyRegisterStatusUpdate`（无返回）
- [ ] `NotifyUnregisterStatusUpdate`（无返回）
- [ ] `NotifyRemotePacket`（无返回）
- [ ] `NotifySteamBroadcastPacket`（无返回）
- [ ] `NotifySteamToSteamPacket`（无返回）
- [ ] `NotifyRemotePlayTogetherPacket`（无返回）
- [ ] `NotifyTaskList`（无返回）

### TwoFactor — 双重验证器管理（8）

定义：[steammessages_twofactor.steamclient.proto:163](../third_party/JavaSteam/src/main/proto/in/dragonbra/javasteam/protobufs/steamclient/steammessages_twofactor.steamclient.proto#L163)

- [ ] `QueryTime`
- [ ] `QueryStatus`
- [ ] `AddAuthenticator`
- [ ] `FinalizeAddAuthenticator`
- [ ] `UpdateTokenVersion`
- [ ] `RemoveAuthenticator`
- [ ] `RemoveAuthenticatorViaChallengeStart`
- [ ] `RemoveAuthenticatorViaChallengeContinue`

### UserAccount — 账户、钱包、地区和好友邀请（11）

定义：[steammessages_useraccount.steamclient.proto:155](../third_party/JavaSteam/src/main/proto/in/dragonbra/javasteam/protobufs/steamclient/steammessages_useraccount.steamclient.proto#L155)

- [ ] `GetAvailableValveDiscountPromotions`
- [ ] `GetClientWalletDetails`
- [ ] `GetAccountLinkStatus`
- [ ] `CancelLicenseForApp`
- [ ] `GetUserCountry`
- [ ] `CreateFriendInviteToken`
- [ ] `GetFriendInviteTokens`
- [ ] `ViewFriendInviteToken`
- [ ] `RedeemFriendInviteToken`
- [ ] `RevokeFriendInviteToken`
- [ ] `RegisterCompatTool`

### EmbeddedClient — 嵌入式客户端设备授权（1）

定义：[steammessages_useraccount.steamclient.proto:169](../third_party/JavaSteam/src/main/proto/in/dragonbra/javasteam/protobufs/steamclient/steammessages_useraccount.steamclient.proto#L169)

- [ ] `AuthorizeCurrentDevice`

### ClientComm — 客户端应用远程管理（9）

定义：[service_clientcomm.proto:156](../third_party/JavaSteam/src/main/proto/in/dragonbra/javasteam/protobufs/webui/service_clientcomm.proto#L156)

- [ ] `EnableOrDisableDownloads`
- [ ] `GetAllClientLogonInfo`
- [ ] `GetClientAppList`
- [ ] `GetClientInfo`
- [ ] `GetClientLogonInfo`
- [ ] `InstallClientApp`
- [ ] `LaunchClientApp`
- [ ] `SetClientAppUpdateState`
- [ ] `UninstallClientApp`
