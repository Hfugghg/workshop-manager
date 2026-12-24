# 数据模型（DATA_MODEL）

- 版本：0.2.4-draft（2026-12-25：标注目标设计 vs 当前实现）
- 存储：SQLite（KMP 推荐 SQLDelight；表结构同样适用于 Room）
- 原则：**远端元数据**与**本地文件状态**分离；**Steam 订阅**与**本地收藏**分离；**凭证**不落库。

> **当前实现说明（2026-12-24）**：本表结构是 KMP/桌面版的目标设计。当前 `android-app/` 尚未引入 SQLite/SQLDelight，实际存储为：
> - 下载任务与本地库：`download/DownloadStore.kt` 的 JSON 文件；任务状态枚举见 `DownloadTask.kt`（`Queued`/`Running`/`Paused`/`Done`/`Failed`/`Cancelled`），不是下文 3.1 的状态名；
> - 应用设置：SharedPreferences（`data/SettingsStore.kt`）；
> - 已拥有应用缓存：`files/games.json`（`steam/GamesCache.kt`，按账号校验），对应下文 `owned_app`；
> - 令牌：AndroidKeyStore 加密后存 SharedPreferences（`steam/TokenVault.kt`）；
> - 本地下载目录见 §4 的现状说明。

## 1. 实体关系

```text
workshop_item (app_id, published_file_id)  ──1:0..1── local_install (app_id, published_file_id)
        │ 1:N                                                  ▲
        ├── download_task (task_id PK) ────────────────────────┘ (完成后写入 local_install)
        ├── collection_item ──N:1── collection
        └── steam_subscription (按 account_key 区分)

backend_config (backend_id PK) ──1:N── account_session (account_key PK) ──1:N── owned_app (account_key, app_id)
app_setting (key PK)
```

## 2. 表结构（DDL 草案）

```sql
-- 2.1 远端工坊元数据（来自公开接口，可随时重建）
CREATE TABLE workshop_item (
    app_id             INTEGER NOT NULL,
    published_file_id  TEXT    NOT NULL,          -- 十进制字符串，避免 JS/JSON 精度问题
    title              TEXT    NOT NULL DEFAULT '',
    description        TEXT    NOT NULL DEFAULT '',
    creator_steam_id   TEXT,                      -- creator
    preview_url        TEXT,
    hcontent_file      TEXT,                      -- 句柄，仅作信息展示/校验
    file_size          INTEGER NOT NULL DEFAULT 0,
    file_type          TEXT    NOT NULL DEFAULT 'UNKNOWN', -- ITEM / COLLECTION / OTHER
    visibility         INTEGER NOT NULL DEFAULT 0,
    time_created       INTEGER,                   -- Unix 秒
    time_updated       INTEGER,                   -- 用于更新检测
    tags_json          TEXT    NOT NULL DEFAULT '[]',
    subscriptions      INTEGER NOT NULL DEFAULT 0,
    favorited          INTEGER NOT NULL DEFAULT 0,
    raw_json           TEXT,                      -- 原始接口返回，便于扩展字段
    detail_fetched_at  INTEGER NOT NULL,
    PRIMARY KEY (app_id, published_file_id)
);

-- 2.2 本地安装状态（本地文件的事实来源）
CREATE TABLE local_install (
    app_id             INTEGER NOT NULL,
    published_file_id  TEXT    NOT NULL,
    install_path       TEXT    NOT NULL,          -- 相对 downloadRoot 的路径，形如 "<appId>/<publishedFileId>"
    state              TEXT    NOT NULL DEFAULT 'INSTALLED', -- INSTALLED / OUTDATED / CORRUPT / MISSING
    manifest_id        TEXT,                      -- 下载时的 manifest（hcontent_file）
    backend_id         TEXT    NOT NULL,
    total_bytes        INTEGER NOT NULL DEFAULT 0,
    file_count         INTEGER NOT NULL DEFAULT 0,
    files_json         TEXT    NOT NULL DEFAULT '[]', -- [{path, size, sha256}] 用于校验/导出
    source_updated_at  INTEGER,                   -- 下载时 workshop_item.time_updated
    installed_at       INTEGER NOT NULL,
    verified_at        INTEGER,
    PRIMARY KEY (app_id, published_file_id)
);

-- 2.3 下载任务
CREATE TABLE download_task (
    task_id            TEXT    PRIMARY KEY,       -- UUID
    app_id             INTEGER NOT NULL,
    published_file_id  TEXT    NOT NULL,
    backend_id         TEXT    NOT NULL,
    status             TEXT    NOT NULL DEFAULT 'PENDING',
    priority           INTEGER NOT NULL DEFAULT 0,
    progress           REAL    NOT NULL DEFAULT 0.0,  -- 0..1
    downloaded_bytes   INTEGER NOT NULL DEFAULT 0,
    total_bytes        INTEGER NOT NULL DEFAULT 0,
    attempt            INTEGER NOT NULL DEFAULT 0,
    max_attempts       INTEGER NOT NULL DEFAULT 3,
    error_code         TEXT,
    error_message      TEXT,
    created_at         INTEGER NOT NULL,
    updated_at         INTEGER NOT NULL,
    started_at         INTEGER,
    finished_at        INTEGER
);
CREATE INDEX idx_task_status ON download_task(status, priority, created_at);
CREATE INDEX idx_task_item   ON download_task(app_id, published_file_id);

-- 2.4 下载后端配置（不含密钥）
CREATE TABLE backend_config (
    backend_id   TEXT PRIMARY KEY,                -- "javasteam" / "remote:<id>"（steamcmd 已放弃，不设适配器）
    type         TEXT NOT NULL,                   -- JAVASTEAM / REMOTE
    display_name TEXT NOT NULL,
    enabled      INTEGER NOT NULL DEFAULT 1,
    config_json  TEXT NOT NULL DEFAULT '{}',      -- 非敏感配置：下载目录、并发数等
    updated_at   INTEGER NOT NULL
);

-- 2.5 账号会话（令牌本体存系统安全存储，这里只存引用）
CREATE TABLE account_session (
    account_key       TEXT PRIMARY KEY,           -- backend_id + ":" + account_name
    backend_id        TEXT NOT NULL,
    account_name      TEXT NOT NULL,
    steam_id64        TEXT,
    display_name      TEXT,
    token_ref         TEXT NOT NULL,              -- KeyStore/钥匙串中的键名，不是令牌本身
    state             TEXT NOT NULL DEFAULT 'ACTIVE', -- ACTIVE / EXPIRED / LOGGED_OUT
    last_login_at     INTEGER,
    last_validated_at INTEGER,
    created_at        INTEGER NOT NULL,
    FOREIGN KEY (backend_id) REFERENCES backend_config(backend_id)
);

-- 2.6 Steam 账号侧订阅（只读同步，不代表本地收藏）
CREATE TABLE steam_subscription (
    account_key        TEXT    NOT NULL,
    app_id             INTEGER NOT NULL,
    published_file_id  TEXT    NOT NULL,
    subscribed_at      INTEGER,
    last_synced_at     INTEGER NOT NULL,
    PRIMARY KEY (account_key, app_id, published_file_id)
);

-- 2.7 本地收藏夹（应用内部管理，完全独立于 Steam 订阅）
CREATE TABLE collection (
    collection_id TEXT PRIMARY KEY,
    name          TEXT NOT NULL,
    description   TEXT NOT NULL DEFAULT '',
    sort_order    INTEGER NOT NULL DEFAULT 0,
    created_at    INTEGER NOT NULL,
    updated_at    INTEGER NOT NULL
);

CREATE TABLE collection_item (
    collection_id      TEXT    NOT NULL,
    app_id             INTEGER NOT NULL,
    published_file_id  TEXT    NOT NULL,
    added_at           INTEGER NOT NULL,
    note               TEXT    NOT NULL DEFAULT '',
    tags_json          TEXT    NOT NULL DEFAULT '[]',
    PRIMARY KEY (collection_id, app_id, published_file_id),
    FOREIGN KEY (collection_id) REFERENCES collection(collection_id) ON DELETE CASCADE
);

-- 2.8 应用设置
CREATE TABLE app_setting (
    key   TEXT PRIMARY KEY,
    value TEXT NOT NULL
);

-- 2.9 账号拥有的游戏/应用（许可证 → PICS 解析结果，可重建缓存）
CREATE TABLE owned_app (
    account_key   TEXT    NOT NULL,
    app_id        INTEGER NOT NULL,
    name          TEXT    NOT NULL DEFAULT '',
    app_type      TEXT    NOT NULL DEFAULT '',     -- common.type 原值（小写归一化）
    has_workshop  INTEGER NOT NULL DEFAULT 0,      -- workshop_visible = 1
    fetched_at    INTEGER NOT NULL,
    PRIMARY KEY (account_key, app_id)
);
```

## 3. 状态机

### 3.1 DownloadTask.status

> 目标设计；当前 Android 端实现的状态枚举见文首「当前实现说明」。

```text
PENDING ──▶ RUNNING ──▶ COMPLETED
   ▲           │ ├──▶ FAILED ──(自动/手动重试)──▶ PENDING
   │           │ ├──▶ CANCELED
   │           │ └──▶ WAITING_AUTH ──(重新登录)──▶ PENDING
   │           └──▶ PAUSED（若后端支持；否则暂停=取消后重新排队）
   └───(App 重启时把遗留的 RUNNING 重置为 PENDING)
```

| 状态 | 含义 |
| --- | --- |
| `PENDING` | 等待队列调度 |
| `RUNNING` | 正在下载 |
| `PAUSED` | 暂停（依赖后端断点能力；不支持时不出现） |
| `WAITING_AUTH` | 登录失效/需要 Steam Guard，等待用户处理 |
| `COMPLETED` | 下载并校验成功，已写入 `local_install` |
| `FAILED` | 达到重试上限或不可重试错误（如无许可证） |
| `CANCELED` | 用户取消 |

### 3.2 LocalInstall.state

| 状态 | 含义 |
| --- | --- |
| `INSTALLED` | 文件完整且对应最新已知 `time_updated` |
| `OUTDATED` | 远端 `time_updated` / `hcontent_file` 与 `source_updated_at` / `manifest_id` 不一致，可更新 |
| `CORRUPT` | 校验失败（大小/哈希不符） |
| `MISSING` | 目录或关键文件不存在 |

### 3.3 AccountSession.state

`ACTIVE`（可用）→ `EXPIRED`（令牌失效，需要重新扫码/登录）→ 登录成功后回 `ACTIVE`；用户登出 → `LOGGED_OUT`（清除安全存储中的令牌）。

## 4. 本地文件布局

```text
<downloadRoot>/
└── <appId>/
    └── <publishedFileId>/
        ├── <物品自带的文件，结构由游戏决定>
        └── .workshop-manager.json    # 本应用写的元数据（下载后生成）
```

`.workshop-manager.json` 示例：

```json
{
  "schema": 1,
  "appId": 0,
  "publishedFileId": "<publishedFileId>",
  "manifestId": "<manifestId>",
  "backend": "javasteam",
  "sourceUpdatedAt": 0,
  "installedAt": 0,
  "files": [
    {"path": "<相对路径>", "size": 1234, "sha256": "…"}
  ]
}
```

- 下载中写入 `<downloadRoot>/.tmp/<taskId>/`，校验完成后原子重命名到目标目录。
- 与 Steam 客户端的 `steamapps/workshop/content/<appId>/<id>/` 结构一致，便于互通与导出。
- **Android 现状（2026-12-24）**：Android 11+ 实际保存在公共目录 `下载/WorkshopManager/<标题> (<ID>)/`（`download/DownloadFolders.kt`）；遇到重装后不可覆盖的文件时改存 `<标题> [2] (<ID>)/`，旧版本下载的物品留在私有目录 `files/workshop/<appId>/<id>/`。当前不写 `.workshop-manager.json`；本地库以 `download/DownloadStore.kt` 的 JSON 记录任务、标题、大小、更新时间、进度与目录名，不保存逐文件清单/哈希。

## 5. 数据一致性与保留策略

- `workshop_item` 是可重建缓存：详情超过 TTL（如 24h）或用户手动刷新时重新拉取；列表页可先展示已有缓存。
- `owned_app` 是可重建缓存：登录并拿到许可证后按需刷新（PICS 批量查询，约 12 s）；当前 Android 客户端以 `files/games.json`（按账号校验）存储，KMP 版本迁移到本表按 `account_key` 区分。- 更新检测：定期（或进入资源库时）批量拉取本地已有物品的 `GetPublishedFileDetails`，比较 `time_updated` / `hcontent_file`，不一致则把 `local_install.state` 置为 `OUTDATED` 并提供更新任务。
- 删除本地资源：删除目录与 `local_install`；`workshop_item` 保留（可重新下载）。
- 事务：任务完成时在同一事务内更新 `download_task` 与 `local_install`；删除集合时级联删 `collection_item`。
- 迁移：SQLDelight `.sqm` 版本迁移；`.workshop-manager.json` 带 `schema` 字段。

## 6. 安全与隐私

- 密码：只在登录流程内存使用，绝不入库/落盘/写日志。
- refresh token：Android 用 Android KeyStore 加密后保存（Android 已实现：`AES/GCM/NoPadding` 256 位，`iv(12) + ciphertext` Base64 存 SharedPreferences），桌面用系统钥匙串/受保护文件；`account_session.token_ref` 仅存键名。密码仅内存使用（应用关闭 `isSaveEnabled` 与 autofill）。
- 可选：数据库开启 SQLCipher（若后续决定加），或至少放在应用私有目录并禁止备份（`android:allowBackup="false"` 或排除规则）。
- 日志脱敏：SteamID64/账号名可保留；token、密码、Cookie、API key 一律打码。
