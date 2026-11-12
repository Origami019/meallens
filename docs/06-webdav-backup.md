# 06 · WebDAV 备份与恢复

> 状态：M7-03 简化同步完成（S-12/自动合并/Worker）；用户真机验收通过｜适用版本：v0.1｜相关：[03 架构](03-architecture.md)、[08 质量](08-quality-and-risks.md)

## 0. 当前实现（2026-11-13 简化）

- **不再使用独立备份口令**：备份加密密钥直接由 WebDAV 应用密码派生。
- 远端固定 `MealLensSync/state.clb` + `meta.json`；只保留一个同步快照。
- 打开 App 自动同步；WorkManager 每日仅 Wi-Fi 兜底。
- 合并规则：本地优先，云端只补本地没有的记录；`meal_entry` 按 `updatedAt`/`deletedAt` 取新；不因云端缺失删除本地。
- 不提供备份列表、选文件恢复、每次输入口令。
- 下文 §3–§8 中关于备份口令、备份列表、保留 10 份的流程属于**旧版设计**，以本节为准。

## 1. 目标与非目标

**目标**

- 用户用自己的 WebDAV（坚果云、Nextcloud、群晖等）保存一份**加密**的完整快照，换机/重装可恢复。
- 服务商只能看到密文；App 不持有任何密钥或云端副本。
- 手动备份 + 每日自动备份；失败有明确错误码。

**非目标（v1）**

- 不做实时同步、不做多设备双向合并、不做增量备份。
- 不做云端图片托管；照片是否进备份由用户开关。
- 不提供“找回口令”；密钥随 WebDAV 应用密码变化，换密码后重新同步一次即可。
- 不支持自签名证书绕过（安全优先）。

## 2. 配置

`backup_config` 表 + DataStore 密文：

| 字段 | 说明 |
|---|---|
| url | 仅 `https://`；如 `https://dav.jianguoyun.com/dav/` |
| username | WebDAV 用户名 |
| password | **应用密码**，Keystore 加密存 DataStore |
| remote_path | 固定 `MealLensSync`；不能含 `..` |
| include_photos | 是否打包照片（体积大） |
| auto_enabled | 每日自动备份 |

| last_backup_at / last_status / last_error | 状态 |

- 首次备份要求输入口令两次；自动备份开启时，派生密钥存 Keystore，并在 UI 说明“设备被解锁时可能被读取”。
- 修改口令必须重新备份；旧备份仍需旧口令。
- 不把 WebDAV 密码/口令写入 `backup_config`、日志、CSV 或 Android 自动备份。

## 3. 连接与鉴权

- 仅 HTTPS；`http://` 直接拒绝并提示。
- Basic Auth：`Authorization: Basic base64(user:password)`；密码建议用应用专用密码。
- 证书：使用系统 CA；自签名/过期证书直接失败，不提供“忽略证书”开关。
- 超时：connect 10s，read 60s；大文件上传 read 120s。
- 路径规范化：去掉末尾 `/` 后拼接；对每段做 URL 编码；拒绝 `..`、空段、控制字符。
- 并发：同一时间只允许一个备份/恢复任务。

## 4. 容器格式

### 4.1 二进制布局

```text
偏移   长度   字段
0      4      magic = "CLB1" (43 4C 42 31)
4      1      format version = 1
5      1      kdf id = 1 (PBKDF2-HMAC-SHA256)
6      4      iterations，大端 uint32（默认 210000）
10     16     salt
26     12     nonce
38     ...    AES-256-GCM 密文（末尾 16 字节 GCM tag）
```

- **AAD**：偏移 0–37 的全部头部字节（magic、version、kdf、iterations、salt）。头部被篡改会导致解密失败。
- 密钥：`PBKDF2-HMAC-SHA256(passphrase, salt, iterations, 32 bytes)`。
- 加密：AES-256-GCM，12B 随机 nonce，128-bit tag。
- 每次备份重新生成 salt/nonce；绝不复用。
- 文件扩展名 `.clb`。

### 4.2 明文 ZIP

```text
manifest.json
data.json
photos/            （可选）
  yyyyMMdd/<uuid>.jpg
thumbs/            （可选）
  yyyyMMdd/<uuid>.jpg
```

- JSON 用 DEFLATE level 6；照片/缩略图用 STORE（JPEG 已压缩，再压收益低）。
- 不打包数据库文件本身（避免 Room 版本耦合），只打包 JSON 导出。

### 4.3 manifest.json

```json
{
  "format": "CLB1",
  "formatVersion": 1,
  "schemaVersion": 4,
  "appVersion": "0.1.0",
  "deviceId": "0f3c...",
  "deviceShort": "0f3c",
  "createdAt": "2026-10-24T08:00:00+08:00",
  "counts": {
    "user_profile": 1,
    "weight_log": 12,
    "daily_target": 7,
    "meal_entry": 42,
    "food_item": 88,
    "meal_plan": 6,
    "dish_cache": 3,
    "body_measurement": 1
  },
  "includesPhotos": true,
  "photoCount": 12,
  "dataSha256": "64hex..."
}
```

### 4.4 data.json

```json
{
  "schemaVersion": 4,
  "exportedAt": "2026-10-24T08:00:00+08:00",
  "tables": {
    "user_profile": [],
    "weight_log": [],
    "daily_target": [],
    "meal_entry": [],
    "food_item": [],
    "meal_plan": [],
    "dish_cache": [],
    "body_measurement": []
  }
}
```

- **不包含**：API Key、WebDAV 密码、备份口令、`ai_call` 用量日志、`app_meta`（设备 ID、维护标记、周复盘缓存等）、`backup_config`。
- 照片路径：`include_photos=true` 时保留相对路径；`false` 时把 `photo_path`/`thumb_path` 置 null。
- JSON 字段名与 Room 列名一致；枚举存字符串；时间存 epoch millis；日期存 `YYYY-MM-DD`。
- `dataSha256` 是 `data.json` 原始字节的 SHA-256；解密后校验。

## 5. 远端目录与保留

```text
{remotePath}/
├── backups/
│   └── 2026/10/20261024-080000-0f3c.clb
├── latest.json
└── .probe            （测试连接后删除）
```

- `latest.json`：

```json
{
  "file": "backups/2026/10/20261024-080000-0f3c.clb",
  "createdAt": "2026-10-24T08:00:00+08:00",
  "size": 123456,
  "sha256": "64hex..."
}
```

- 保留最近 **10** 份；上传成功并更新 latest 后，删除最旧。
- 上传先写 `*.clb.tmp`，验证大小后 MOVE 为最终名；服务器不支持 MOVE（405）时直接 PUT 最终名，并保留上一份直到成功。
- 失败不更新 latest；不删除旧备份。

## 6. 测试连接（S-12）

一次点击依次执行，UI 展示 5 步结果：

1. **连接**：`PROPFIND {base}/`，`Depth: 0`，期望 207/200。
2. **目录**：逐级 `MKCOL`（`remotePath` 含多级时按段创建），最后 `.../backups`，期望 201 或 405（已存在）。
3. **写入**：`PUT {base}/{remotePath}/.probe`，内容 `meallens-probe`，期望 201/204。
4. **读取**：`GET {base}/{remotePath}/.probe`，校验内容一致。
5. **删除**：`DELETE {base}/{remotePath}/.probe`，期望 204/200；失败不阻塞。

- 每步失败即停止，返回具体步骤 + HTTP 码。
- 测试只写一个 16 字节文件，不创建备份。

### 6.1 客户端实现（M7-02）

- `WebDavConfig`：仅接受 `https://`；`remotePath` 拒绝 `.`、`..`、控制字符；`toString()` 隐藏密码。
- `WebDavClient.testConnection()`：按上述 5 步顺序执行，失败即停止并返回步骤、HTTP 码、中文错误；DELETE 失败只记 WARN，不影响成功。
- 鉴权：Basic Auth；请求统一带 `User-Agent: MealLens/0.1 (Android)`。
- 错误映射：401 认证、403 权限、404 目录、405 方法、409 冲突、423 锁定、507 空间、413 过大、5xx 服务端、SSL/IO 网络、超时。
- `WebDavClient.uploadFile()`：先 PUT `*.tmp`，再 MOVE 到最终路径；MOVE 返回 405 时直接 PUT 最终路径。
- `WebDavXml.parseMultiStatus()`：解析 `href`、`getcontentlength`、`getlastmodified`；禁用 DOCTYPE/外部实体；解析失败统一异常。

## 7. 备份流程

1. 校验配置、口令、网络、维护状态。
2. 在 Room 事务中读取快照（避免写入过程中数据变化）。
3. 生成 manifest/data JSON；`dataSha256`。
4. 可选：复制照片/缩略图到临时目录；统计 `photoCount`。
5. 打包 ZIP 到 `cache/backup/`。
6. 生成 salt/nonce，派生密钥，加密；写 header + ciphertext。
7. 上传：
   - PUT `.clb.tmp`；
   - PROPFIND/HEAD 校验大小；
   - MOVE 到最终名；405 则直接 PUT 最终名。
8. PUT `latest.json`。
9. 清理超过 10 份的旧备份。
10. 更新 `backup_config`（时间/状态）；删除临时文件。

**自动备份（WorkManager）**

- 唯一任务 `backup-daily`，`ExistingWorkPolicy.KEEP`。
- 约束：`NetworkType.UNMETERED` + `requiresCharging=true`（用户可在设置关掉充电要求）。
- 周期 24h，失败指数退避（30s 起，最多 1 天）。
- 通知：仅失败时发（用户开启提醒后）；成功不打扰。
- 不做后台恢复；恢复必须前台确认。

## 8. 恢复流程

1. 列出备份：`PROPFIND {base}/{remotePath}/backups/`，`Depth: infinity`（服务器不支持则递归按年/月）；解析 `getcontentlength`、`getlastmodified`；按时间倒序；分页 20。
2. 用户选择 + 输入口令（若自动备份密钥可用，可勾选“使用本机保存的密钥”）。
3. 下载到 `cache/restore/`，限制最大 200MB；显示进度；可取消。
4. 读取 header，校验 magic/version/kdf/iterations；派生密钥；AES-GCM 解密。
5. 解压到临时目录；读 manifest；校验 `dataSha256`；校验 schemaVersion。
6. 预览：备份时间、设备短 ID、各表条数、是否含照片、App 版本。
7. 选择：
   - **覆盖**（默认）：先做本地安全快照（复制当前 DB + 照片到 `files/pre-restore/`），再清空业务表/照片，导入。
   - **合并**：按 §8.3 规则 upsert；统计新增/更新/冲突。
8. 恢复照片；缺失的照片把路径置 null 并计数。
9. 设置 `app_meta.last_restore_at`；清除维护标记；提示“恢复完成，建议重启”。
10. 清理临时文件；失败则回滚到安全快照。

### 8.1 schema 版本

- 备份 `schemaVersion > app` → 拒绝：“备份来自更新版本，请升级 App”。
- `schemaVersion < app` → 用导入迁移器逐版升级；不支持跨 2 个以上大版本时拒绝。
- 当前 App Room schemaVersion=4；`formatVersion=1` 是容器格式，`schemaVersion=4` 是数据库结构；迁移器先留接口。

### 8.2 冲突与合并规则

| 表 | 键 | 规则 |
|---|---|---|
| user_profile | id=1 | `updated_at` 新者胜 |
| weight_log | date | `created_at` 新者胜 |
| daily_target | date | `created_at` 新者胜 |
| meal_entry | id (UUID) | `updated_at` 新者胜；软删除状态也参与 |
| food_item | entry_id + 本地重插 | 以合并后的 entry 为准，先删后插 |
| meal_plan | (date, meal_type, option_index) | `created_at` 新者胜 |
| dish_cache | normalized_name | `use_count` 相加，`correction_factor` 取新，`last_used_at` 取大 |

- 合并前统计冲突数，预览页展示。
- 合并后若 `meal_plan.adopted_entry_id` 指向不存在的 entry → 置 null。
- 不合并 `ai_call`、`app_meta`（除 last_restore_at）、密钥。

### 8.3 安全快照

- 覆盖前复制 `databases/meallens.db`、`files/photos/`、`files/thumbs/` 到 `files/pre-restore/<timestamp>/`。
- 只在本地；保留最近 1 份；恢复成功后用户可删除。
- 安全快照**不加密**（应用私有目录），文档提示占用空间。

## 9. 错误处理

| HTTP/异常 | 含义 | UI 文案 | 建议 |
|---|---|---|---|
| 401 | 认证失败 | 用户名或应用密码不正确 | 重新输入应用密码 |
| 403 | 无权限 | 服务器拒绝访问该目录 | 检查目录权限 |
| 404 | 路径不存在 | 远端目录不存在 | 先测试连接创建目录 |
| 405 | 方法不允许 | 服务器不支持 MOVE | App 自动改为直接 PUT；若仍失败，换服务器/路径 |
| 409 | 冲突/父目录不存在 | 目录冲突 | 检查 remotePath |
| 423 | 锁定 | 文件被锁定 | 稍后重试 |
| 507 | 空间不足 | 服务器空间不足 | 清理旧备份/关闭照片 |
| 413 | 文件过大 | 备份文件超过服务器限制 | 关闭照片/减少份数/调大服务器限制 |
| SSL | 证书错误 | 证书无效或过期 | 检查服务器证书；App 不绕过 |
| timeout | 超时 | 连接超时 | 检查网络/地址 |
| AEADBadTag | 口令错/文件损坏 | 口令错误或备份损坏 | 重试口令；换备份 |
| checksum | 校验失败 | 备份校验失败 | 重新下载/换备份 |
| schema newer | 版本过新 | 备份来自更新版本 | 升级 App |
| disk full | 本地空间不足 | 手机存储不足 | 清理空间/关闭照片 |

## 10. 服务商适配

### 坚果云

- URL：`https://dav.jianguoyun.com/dav/`。
- 用户名：账号邮箱；密码：**应用密码**（网页端生成），不是登录密码。
- 限速：避免并发；请求间隔 ≥1s；大量小文件（照片）建议关闭照片或分批。
- 可能返回 507；保留份数建议 5。
- 路径示例：`MealLens/backups/...`。

### Nextcloud

- URL：`https://cloud.example.com/remote.php/dav/files/<username>/`。
- 使用应用密码；支持 MOVE；建议 remotePath `MealLens`。
- 大文件上传可能受 `client_max_body_size` 限制；失败提示 413（App 映射为“文件过大”）。

### 群晖 Synology

- 安装 WebDAV Server 套件；URL 常见 `https://host:5006/`。
- 默认自签名证书会被 App 拒绝；需受信任证书或反向代理。
- 支持 MOVE；注意 DSM 的路径大小写。

### 通用

- 不假设服务器支持 `Depth: infinity`；失败则按年/月逐级 PROPFIND。
- 不假设支持 `MOVE`；405 时直接 PUT。
- XML 解析用 `XmlPullParser`，不引入重型库；只取 `href`、`getcontentlength`、`getlastmodified`、`resourcetype`。

## 11. 威胁模型与限制

| 项 | 说明 |
|---|---|
| 服务商可见 | 文件名、大小、时间、密文；不可见内容 |
| 口令强度 | 弱口令可离线暴力破解；PBKDF2 210k 只是提高成本 |
| 自动备份密钥 | 存 Keystore；设备解锁时可被应用读取；不防 Root |
| 口令丢失 | 不可恢复；UI 必须明确 |
| 备份损坏 | 校验失败；保留上一份 |
| 多设备 | v1 不合并；两台设备各自备份，恢复时覆盖会丢另一台新数据 |
| 删除 | App 只清理超过 10 份的旧备份；用户可在 WebDAV 侧删除 |
| 照片 | 开启后备份体积可能数百 MB；默认关闭 |
| 周复盘状态 | `app_meta` 不随备份恢复，连续平台计数会重新累计 |

## 12. CSV 导出（不是备份）

- 设置 → 导出 CSV：`meal_entry` + `food_item` + `weight_log` 宽表。
- UTF-8 with BOM；逗号分隔；含引号转义；文件名 `meallens-export-YYYYMMDD.csv`。
- 通过 `FileProvider` 分享；不自动上传；不含 Key/口令/照片。
- 用途：Excel 分析、迁移到其他工具；不能替代备份（无计划/设置/照片）。

## 13. 测试用例

**加密**

- [ ] 同一明文 + 不同 salt/nonce → 密文不同。
- [ ] 正确口令 roundtrip。
- [ ] 错误口令 → AEADBadTag，UI 提示。
- [ ] 篡改 header（iterations/salt）→ 解密失败。
- [ ] 截断文件 → 失败。
- [ ] 超大 ZIP（含照片）流式处理不 OOM。

**WebDAV（MockWebServer/Fake）**

- [ ] 测试连接 5 步全通过。
- [ ] 401/403/404/507/timeout 分别映射。
- [ ] MOVE 405 → 直接 PUT 成功。
- [ ] latest.json 缺失 → 仍能列目录恢复。
- [ ] 上传中断 → `.tmp` 残留，下次清理。
- [ ] 保留 10 份，删除最旧。

**恢复**

- [ ] 覆盖恢复后数据/照片一致。
- [ ] 合并恢复按规则更新，冲突计数正确。
- [ ] schemaVersion 更新 → 拒绝。
- [ ] `dataSha256` 不匹配 → 拒绝。
- [ ] 照片缺失 → 路径置 null，计数提示。
- [ ] 恢复失败 → 回滚安全快照。
- [ ] 恢复期间禁止写入。

**自动备份**

- [ ] 仅 Wi-Fi + 充电触发。
- [ ] 失败退避。
- [ ] 成功不通知，失败通知（若开启）。
- [ ] 与手动备份互斥。

## 14. 未来（P2）

- 多设备双向同步（需要记录级版本向量/冲突 UI）。
- 增量备份（只传变化的照片/记录）。
- 备份口令指纹，减少重复输入。
- 支持 S3/本地文件夹（非 WebDAV）。
- 备份加密使用 Argon2id（需引入原生库，v1 不引入）。
