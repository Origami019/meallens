# 03 · 技术架构

> 状态：v1.0（2026-10-24）｜适用版本：v0.1｜相关：[01 产品](01-product-design.md)、[04 AI](04-ai-integration.md)、[06 备份](06-webdav-backup.md)

## 1. 目标与约束

- **无后端**：没有账号、服务器、数据库；API Key 由用户提供，直连厂商。
- **本地优先**：Room 是唯一事实来源；AI 是增强，不是依赖；断网时手动记录、离线示例计划可用。
- **单模块**：v0.1 用单个 `:app` 模块 + 按 feature 分包，避免多模块构建开销；边界靠包结构和接口约束。
- **可测试**：公式、解析、校验、备份加密都是纯 Kotlin；网络/时钟/存储可替换。
- **可发布**：无 GMS/Firebase，GitHub Actions 构建，minSdk 26 / targetSdk 36 / compileSdk 37。
- **不做**：自定义模型厂商、实时同步、后台自动识别、云图片存储。

## 2. 技术栈

| 层 | 选型 | 说明 |
|---|---|---|
| 语言 | Kotlin 2.x | `jvmTarget=21` |
| UI | Jetpack Compose + Material 3 | 单 Activity，Navigation Compose |
| 架构 | MVVM + Repository + UseCase | `StateFlow<UiState>`，单向数据流 |
| DI | Hilt | 含 `hilt-work` |
| 本地库 | Room 2.7+（KSP） | 导出 schema，显式迁移 |
| 偏好/密钥 | DataStore Preferences + Keystore | Key 用 AES-GCM 加密后存 DataStore |
| 网络 | OkHttp 5.x + kotlinx.serialization | 不用 Retrofit；动态端点少，手写请求更简单 |
| 图片 | CameraX + Coil 3 + ExifInterface | 相册用 Photo Picker |
| 后台 | WorkManager 2.10+ | 自动备份、提醒；不做后台 AI |
| 构建 | Gradle KTS + Version Catalog | compileSdk 37（Android 17）/ targetSdk 36，minSdk 26；Gradle 运行 JDK 25，jvmTarget 21 |
| 测试 | JUnit4 + Turbine + MockWebServer + Robolectric + Compose UI Test | 见 [08](08-quality-and-risks.md) |
| CI/CD | GitHub Actions | lint + 单测 + assemble；tag 触发 Release |

版本以 M1 创建工程时 Android Studio 模板与稳定版为准；本文只锁 min/target/JDK 与依赖形态。

## 3. 包结构

```text
io.github.origami019.meallens
├── MealLensApp.kt / MainActivity.kt
├── di/                         # Hilt modules
├── core/
│   ├── common/                 # AppResult, Clock, IdGenerator, DateProvider
│   ├── crypto/                 # KeystoreCrypto, SecretStore
│   └── network/                # OkHttp 配置、UserAgent、超时
├── data/
│   ├── local/
│   │   ├── db/                 # AppDatabase, entities, DAOs, migrations
│   │   ├── prefs/              # SettingsDataStore, SecretDataStore
│   │   └── files/              # PhotoStore, StarterPlanSource
│   ├── remote/
│   │   ├── ai/                 # AiClient, OpenAiCompatibleClient, ModelCatalog,
│   │   │                       # DTOs, JsonExtractor, AiErrorMapper, prompts
│   │   └── webdav/             # WebDavClient, WebDavXml, BackupCrypto
│   └── repository/             # Profile/Meal/Plan/Target/Weight/Backup/Ai
├── domain/
│   ├── model/                  # UserProfile, MealEntry, FoodItem, MealPlan,
│   │                           # DailyTarget, WeeklyReview, enums
│   └── usecase/                # ComputeTargets, GeneratePlan, AdoptPlan,
│                               # AnalyzePhoto, WeeklyReview, BackupNow,
│                               # RestoreBackup, ExportCsv
└── ui/
    ├── feature/                # onboarding, today, plan, capture, history,
    │                           # trends, settings, provider, backup, about
    ├── components/             # CalorieRing, MacroBar, MealPlanCard, ...
    └── navigation/             # Destinations, MealLensNavHost
```

资源：`assets/starter_plans.json`（7 天离线计划）、`assets/test_meal.jpg`（256px 图片测试）。

## 4. 分层与状态

```text
Compose Screen ──events──▶ ViewModel ──▶ UseCase ──▶ Repository ──▶ Room / DataStore / Files
      ▲                      │                         │
      └──── UiState ◀────────┘                         └──▶ AiClient / WebDavClient
```

- **Screen**：只渲染 `UiState`，不直接访问 Repository；事件用 sealed `UiEvent`。
- **ViewModel**：组合 UseCase，暴露 `StateFlow<UiState>`；一次性事件用 `Channel<UiEffect>`（Snackbar/导航）。
- **UseCase**：纯业务，不依赖 Android（除 Clock/Id 接口）；可单测。
- **Repository**：Room Flow 为单一事实来源；网络结果写库后由 Flow 驱动 UI。
- **错误**：Repository 返回 `AppResult<T>`；ViewModel 映射为 `UiState.Error` 或 `UiEffect.ShowError`。

## 5. 数据模型（Room，11 张表）

> 所有时间戳为 epoch millis（UTC）；`local_date` 为用户时区下的 `YYYY-MM-DD`，用于按天聚合。

### 5.1 `user_profile`（单行）

| 列 | 类型 | 说明 |
|---|---|---|
| id | INTEGER PK | 固定 1 |
| sex | TEXT | `FEMALE` / `MALE` |
| birth_year | INTEGER | 18–75 校验 |
| height_cm | REAL | 统一公制 |
| current_weight_kg | REAL | 最近一次确认体重 |
| target_weight_kg | REAL | 目标 BMI ≥18.5 |
| body_fat_pct | REAL? | 可选，触发 Katch-McArdle |
| activity_level | TEXT | `SEDENTARY/LIGHT/MODERATE/ACTIVE/VERY_ACTIVE` |
| pace | TEXT | `GENTLE/STANDARD/FAST` |
| allergies | TEXT | JSON 数组，如 `["花生","海鲜"]` |
| dislikes | TEXT | JSON 数组 |
| max_prep_min | INTEGER | 默认 30 |
| cooking_skill | TEXT | `BEGINNER/INTERMEDIATE` |
| meal_split | TEXT | JSON `[30,40,30]`，总和 100 |
| units | TEXT | `METRIC/IMPERIAL` |
| calorie_adjustment_kcal | INTEGER | 周复盘建议，默认 0 |
| day_start_hour | INTEGER | 默认 0（午夜） |
| created_at / updated_at | INTEGER | |

### 5.2 `weight_log`

| 列 | 类型 | 说明 |
|---|---|---|
| id | INTEGER PK AUTOINCREMENT | |
| date | TEXT | `YYYY-MM-DD`，UNIQUE |
| weight_kg | REAL | 30–250 |
| note | TEXT? | |
| created_at | INTEGER | |

### 5.3 `daily_target`（按日快照）

| 列 | 类型 | 说明 |
|---|---|---|
| date | TEXT PK | `YYYY-MM-DD` |
| bmr / tdee | REAL | |
| deficit_kcal | REAL | 实际赤字（含下限/上限修正） |
| kcal_target | INTEGER | 取整到 10 |
| protein_g / fat_g / carb_g / fiber_g | INTEGER | |
| split_json | TEXT | 三餐比例 |
| rate_kg_week | REAL | 预计速率 |
| formula_version | TEXT | `1.0` |
| source | TEXT | `PROFILE/WEEKLY_REVIEW/MANUAL` |
| created_at | INTEGER | |

> 历史日期不重算；档案变更只影响今天及以后，保证趋势不跳变。

### 5.4 `meal_entry`

| 列 | 类型 | 说明 |
|---|---|---|
| id | TEXT PK | UUID |
| eaten_at | INTEGER | |
| local_date | TEXT | 索引 |
| meal_type | TEXT | `BREAKFAST/LUNCH/DINNER/SNACK` |
| source | TEXT | `PHOTO/MANUAL/PLAN/BARCODE` |
| status | TEXT | `DRAFT/ANALYZING/NEEDS_REVIEW/CONFIRMED/FAILED` |
| photo_path / thumb_path | TEXT? | 应用私有相对路径 |
| title | TEXT | 菜名或“手动记录” |
| kcal / kcal_low / kcal_high | INTEGER | |
| protein_g / fat_g / carb_g | REAL | |
| confidence | REAL | 0–1 |
| plan_id | INTEGER? | 关联 `meal_plan.id` |
| ai_call_id | INTEGER? | |
| note | TEXT? | |
| created_at / updated_at | INTEGER | |
| deleted_at | INTEGER? | 软删除，撤销窗口；7 天后清理 |

索引：`(local_date, deleted_at)`、`meal_type`、`plan_id`。

### 5.5 `food_item`

| 列 | 类型 | 说明 |
|---|---|---|
| id | INTEGER PK AUTOINCREMENT | |
| entry_id | TEXT FK → meal_entry.id CASCADE | 索引 |
| name | TEXT | |
| grams | REAL | 0–2000 |
| kcal / protein_g / fat_g / carb_g | REAL | |
| confidence | REAL? | |
| source | TEXT | `AI/USER/BARCODE` |
| sort_order | INTEGER | |

### 5.6 `meal_plan`

| 列 | 类型 | 说明 |
|---|---|---|
| id | INTEGER PK AUTOINCREMENT | |
| date | TEXT | `YYYY-MM-DD` |
| meal_type | TEXT | 仅三餐 |
| option_index | INTEGER | 0/1 |
| title | TEXT | |
| kcal / protein_g / fat_g / carb_g | | |
| prep_min | INTEGER | |
| ingredients_json | TEXT | `[{"name","grams"}]` |
| steps_json | TEXT | 字符串数组，1–5 步 |
| why | TEXT | 推荐理由 |
| source | TEXT | `AI/OFFLINE` |
| model | TEXT? | |
| prompt_version | TEXT? | |
| adopted_entry_id | TEXT? | 采纳后的记录 |
| created_at | INTEGER | |

唯一索引：`(date, meal_type, option_index)`。

### 5.7 `dish_cache`

| 列 | 类型 | 说明 |
|---|---|---|
| id | INTEGER PK AUTOINCREMENT | |
| normalized_name | TEXT UNIQUE | 去空格/大小写/常见后缀 |
| display_name | TEXT | |
| aliases | TEXT | JSON 数组 |
| per100g_json | TEXT | kcal/蛋白/脂肪/碳水 |
| default_grams | REAL | |
| correction_factor | REAL | 用户修正累计，默认 1.0，范围 0.5–2.0 |
| use_count | INTEGER | |
| last_used_at | INTEGER | |

### 5.8 `ai_call`

| 列 | 类型 | 说明 |
|---|---|---|
| id | INTEGER PK AUTOINCREMENT | |
| role | TEXT | `VISION/PLAN/REVIEW/TEST` |
| provider | TEXT | `QWEN/DEEPSEEK` |
| model | TEXT | 实际模型 ID |
| prompt_version | TEXT | 如 `vision-v1` |
| tokens_in / tokens_out | INTEGER? | usage 缺失时 null |
| latency_ms | INTEGER | |
| status | TEXT | `OK/ERROR` |
| error_code | TEXT? | 见 §10 |
| entry_id / plan_date | TEXT? | 关联 |
| created_at | INTEGER | |

### 5.9 `backup_config`（单行）

| 列 | 类型 | 说明 |
|---|---|---|
| id | INTEGER PK | 固定 1 |
| url | TEXT | 仅 https |
| username | TEXT | |
| remote_path | TEXT | 默认 `MealLens` |
| include_photos | INTEGER | 0/1 |
| auto_enabled | INTEGER | 0/1 |
| last_backup_at | INTEGER? | |
| last_status | TEXT? | `SUCCESS/FAILED` |
| last_error | TEXT? | 错误码 + 简述 |
| created_at / updated_at | INTEGER | |

密码与备份口令**不在此表**，见 §5.11。

### 5.10 `app_meta`

| 列 | 类型 | 说明 |
|---|---|---|
| key | TEXT PK | |
| value | TEXT | |

键：`schema_version`、`device_id`（UUID，备份用短 ID）、`installed_at`、`last_restore_at`、`onboarding_done`、`selected_provider`、`last_weekly_review`（JSON）、`photo_hashes`（最近 50 条）、`maintenance`。

### 5.11 非 Room 存储

**DataStore Preferences（普通）**：主题模式、动态色开关、提醒开关/时间、上次查看日期、onboarding 草稿。

**DataStore + Keystore（密文）**：
- `qwen_api_key_enc`、`deepseek_api_key_enc`
- `webdav_password_enc`
- `backup_key_enc`（由口令派生的密钥，仅自动备份需要）
- `qwen_model_override`、`deepseek_model_override`
- `qwen_image_ok`、`deepseek_image_ok`、`*_last_test_at/status`

**文件**：
- `files/photos/yyyyMMdd/<uuid>.jpg`（1280px）
- `files/thumbs/yyyyMMdd/<uuid>.jpg`（320px）
- `cache/ai/`（上传压缩图，分析后删除）
- `files/exports/`（CSV，用户分享后可删）

## 6. 枚举

```kotlin
enum class Sex { FEMALE, MALE }
enum class ActivityLevel { SEDENTARY, LIGHT, MODERATE, ACTIVE, VERY_ACTIVE }
enum class Pace { GENTLE, STANDARD, FAST }
enum class MealType { BREAKFAST, LUNCH, DINNER, SNACK }
enum class EntrySource { PHOTO, MANUAL, PLAN, BARCODE }
enum class EntryStatus { DRAFT, ANALYZING, NEEDS_REVIEW, CONFIRMED, FAILED }
enum class PlanSource { AI, OFFLINE }
enum class AiProvider { QWEN, DEEPSEEK }
enum class AiRole { VISION, PLAN, REVIEW, TEST }
```

## 7. 关键流程

### 7.1 引导与目标

```text
S-01 → ProfileRepository.save(draft → profile)
     → ComputeTargets(profile)  // 纯函数，见 05
     → DailyTargetRepository.upsert(today)
     → 完成页展示 → S-02
```

- 目标计算失败（BMI<18.5、年龄等）在保存前拦截，不写 profile。
- 修改档案：保存后弹确认“重新计算今日起的目标”；历史 `daily_target` 不变。
- 体重变化不自动重算；周复盘或用户点“重新计算”才更新。

### 7.2 模型配置与测试

```text
S-11 输入 Key → SecretStore.encrypt + DataStore
              → ConnectionTestRunner（通过 AiClient）
                 ├─ 文字 ping（max_tokens=5）
                 └─ 图片 ping（assets/test_meal.jpg，max_tokens=20）
              → 写 image_ok / last_test_at / last_test_status
              → 设为当前（app_meta.selected_provider）
```

- 测试的每次 AiClient 尝试都写一条 `role=TEST` 的 `ai_call`（重试各一条）；测试调用计入本月用量，但不计入业务调用上限。
- 切模型只改选中项，不追溯历史记录。

### 7.3 拍照分析

```text
S-04 拍照 → MealImageProcessor.process(上传 1024px/JPEG82，去 EXIF)
         → MealRepository.createDraft(status=ANALYZING)
         → AiClient.analyzeFood()
         → FoodAnalysisParser + 校验
         → 成功：写 items + totals，status=NEEDS_REVIEW
         → 失败：status=FAILED，保留照片；UI 可重试/手动
S-06 用户改份量 → MealRepository.confirm(entry, items) → status=CONFIRMED
```

- 分析在 `viewModelScope` 执行；用户离开时任务继续到页面销毁；被杀进程后 `ANALYZING` 在下次启动标记为 `FAILED`，可重试。
- 同一张照片用感知哈希（dHash 64bit）去重：24h 内相同哈希提示“这张好像记过了”。

### 7.4 三餐生成与采纳

```text
S-03 → PlanRepository.get(date)
     ├─ 有 6 条 → 展示
     └─ 无 → AiClient.planDay(PlanRequest)
             → PlanValidator（日计划 3×2 / 单餐 2 项、热量、过敏、字段）
             ├─ 通过 → 事务插入 6 条 source=AI
             └─ 失败 → 修复 1 次；仍失败 → 插入离线示例 source=OFFLINE
“就吃这个” → 事务：insert meal_entry(source=PLAN) + optional food_item
          + update meal_plan.adopted_entry_id
```

- 生成并发用 `Mutex`（key=date），防双击重复计费。
- 重新生成：删除当天未采纳的 AI 计划 → 重新调用；已采纳保留。

### 7.5 周复盘

```text
WeightRepository.last14Days + MealRepository.last7Days
→ WeeklyReviewCalculator（纯函数，见 05）
→ WeeklyReviewCard
→ 用户确认 → ProfileRepository.setAdjustment(kcal)
            → DailyTargetRepository.upsert(tomorrow)
```

- AI 解读可选：`AiClient.weeklyReview()` 失败只用本地模板，不阻塞。

### 7.6 备份/恢复

见 [06](06-webdav-backup.md)。架构约束：
- `BackupWorker` 唯一任务名 `backup-daily`，约束“非计费网络 + 充电”。
- 备份期间读数据库快照（Room 事务），不阻塞 UI。
- 恢复期间进入维护状态，禁止写入；完成后重启进程（`ProcessPhoenix` 或简单 `Intent` 重建）。

### 7.7 CSV 导出

- 导出 `meal_entry` + `food_item` + `weight_log` 为三个 CSV 或一个宽表；v1 用一个宽表（每条 food_item 一行，带 entry 信息）。
- UTF-8 with BOM；逗号分隔；字段含逗号/换行时加引号；文件名 `meallens-export-YYYYMMDD.csv`。
- 通过 `FileProvider` + `ACTION_SEND` 分享，不申请存储权限。

## 8. AI 客户端设计

```kotlin
interface AiClient {
    suspend fun complete(request: AiRequest): AiCompletion
}
```

`AiRequest` 携带 provider、用户配置的 modelId、role/promptVersion、messages、max_tokens/temperature；`AiCompletion` 返回文本、usage token、延迟与 finish_reason。Vision/plan/review 的提示词和 JSON 校验建在这个通用传输层之上，M4-02 不把具体业务塞进客户端。

- `ModelCatalog`：

```kotlin
enum class ModelCatalog(
    val provider: AiProvider,
    val displayName: String,
    val baseUrl: String,
    val defaultModelId: String,
    val keyUrl: String,
    val extraBodyJson: String,
    val visionMaxTokens: Int,
    val planMaxTokens: Int,
) {
    QWEN(
        AiProvider.QWEN,
        "通义千问",
        "https://dashscope.aliyuncs.com/compatible-mode/v1",
        "qwen3-omni-flash",
        "https://bailian.console.aliyun.com/",
        """{"enable_thinking":false}""",
        800,
        3000,
    ),
    DEEPSEEK(
        AiProvider.DEEPSEEK,
        "DeepSeek",
        "https://api.deepseek.com/v1",
        "deepseek-flash",
        "https://platform.deepseek.com/api_keys",
        """{"thinking":{"type":"disabled"}}""",
        800,
        4000,
    ),
}
```

> **模型 ID 覆盖**：`ModelCatalog.defaultModelId` 只是默认值；设置页允许在 Provider 内填写任意模型 ID，保存到 `app_meta` 的 `model_id_qwen/deepseek`，并记录 `model_validated_at_qwen/deepseek`。只有通过真实 `/chat/completions` 小请求校验后才会写入；校验失败不覆盖旧配置。Provider 和 Base URL 仍然固定。

> **注意**：`OpenAiCompatibleClient` 必须把 `extraBodyJson` 合并进请求体。DeepSeek 不合并 `thinking.disabled` 时，思考内容会吃满 `max_tokens`，`content` 为空（2026-10-24 M0.5 实测）。

- `OpenAiCompatibleClient`：OkHttp `Call` + `withContext(IO)`；connect 10s / read 60s / call 90s；`User-Agent: MealLens/0.1 (Android)`。429/5xx/超时最多重试 1 次，遵守 ≤30s 的 `Retry-After`，退避 1s/2s + 0–300ms 抖动；401/402/404/400 不重试。
- 请求体手写 DTO（`data/ai/AiDtos.kt`），支持 `content` 为字符串或 parts 数组；响应取 `choices[0].message.content`，兼容 parts 数组；`usage` 缺失时 token 为 null。
- `JsonExtractor`：去 ```json 围栏 → 截取首个 `{` 到最后一个 `}`；解析失败返回 `InvalidResponse`；数字接受 number 或 numeric string。
- `PromptCatalog`：`vision-v1`、`plan-v2.1`、`plan-meal-v1`、`review-v1`；文案见 [04](04-ai-integration.md)。
- `VisionPrompt`/`VisionParser`/`VisionAnalyzer`：vision-v1 只允许严格 JSON；解析后夹逼克数/热量/宏量/置信度并重算总热量，空 items 但有总热量时合成“整餐”，低置信/有 questions/异常热量标 `NEEDS_REVIEW`。
- `VisionDraft`：M4-06 的可编辑结果；改克数按参考克数比例重算分项与总量，区间按原始区间比例缩放并保证 `low < total < high`；整餐兜底项固定不缩放。
- 保存照片餐：`MealRepository.addPhotoMeal` 在 `MealLensDatabase.withTransaction` 内 upsert `meal_entry`（`status=CONFIRMED`、`source=PHOTO`、`photoPath/thumbPath`）并替换 `food_item`；照片/缩略图从 cache 复制到 `filesDir/meal_photos/`。失败保留 draft 并清理新文件；保存后 Snackbar 撤销调用 `deleteMeal` 软删除，恢复今日总额。
- `AiCallLogger`：每次调用写 `ai_call`（成功/失败都写，重试的每次尝试各写一条；`tokens` 可空）。
- `AiErrorMapper`：HTTP/网络/解析 → `AppError`，UI 文案见 §10。

## 9. 媒体管线

1. CameraX 输出 JPEG（或 Photo Picker URI）。
2. `MealImageProcessor.process`：采样解码 → 按 EXIF 旋转/镜像 → 生成上传副本（长边 1024、JPEG 82）、预览（1280、JPEG 88）、缩略图（320、JPEG 85），全部重新编码，不保留 EXIF/GPS。
3. 文件写入 `cacheDir/meal_images/`；确认页读取 preview；完成/重拍后清理临时文件。
4. dHash：9×8 灰度 → 64bit；确认页展示，后续用于重复餐食提示（M4-05/M4-06）。
5. AI 请求只读取上传副本，按 base64 data URL 发送。
6. 保存照片餐时把 preview/thumb 复制到 `filesDir/meal_photos/{entryId}_photo.jpg` / `_thumb.jpg`，与 `meal_entry`、`food_item` 同一事务写入。
7. 删除记录：删照片/缩略图；软删除 7 天后清理孤儿文件（启动时扫描）。

## 10. 错误模型

```kotlin
sealed class AppError : Exception() {
    data object NoNetwork : AppError()
    data object Timeout : AppError()
    data class Auth(val provider: AiProvider) : AppError()
    data object InsufficientBalance : AppError()
    data class ModelNotFound(val model: String) : AppError()
    data object ImageUnsupported : AppError()
    data class RateLimited(val retryAfterSec: Int?) : AppError()
    data class ProviderServer(val code: Int) : AppError()
    data class InvalidResponse(val reason: String) : AppError()
    data class WebDav(val httpCode: Int?, val reason: String) : AppError()
    data class Storage(val reason: String) : AppError()
    data object Unknown : AppError()
}
```

| 错误 | 触发 | UI 文案 | 动作 |
|---|---|---|---|
| `NoNetwork` | 无连接/DNS | 网络不可用，已保存到本地 | 重试/手动 |
| `Timeout` | 读超时 | 模型响应超时 | 重试/切换模型 |
| `Auth` | 401 | Key 无效或已过期 | 检查 Key |
| `InsufficientBalance` | 402 | 账户余额不足 | 去充值 |
| `ModelNotFound` | 404 | 模型可能已下线 | 切换另一家/高级 ID |
| `ImageUnsupported` | 400 含 image 相关 | 该模型不能看图 | 切换另一家/手动 |
| `RateLimited` | 429 | 请求太频繁 | 等待 N 秒/明天再试 |
| `ProviderServer` | 5xx | 厂商服务异常 | 稍后重试 |
| `InvalidResponse` | JSON 解析/校验失败 | 模型返回格式异常 | 重试/手动 |
| `WebDav` | 401/403/404/507 等 | 见 06 | 检查配置 |
| `Storage` | 磁盘满/写入失败 | 存储空间不足 | 清理空间 |

## 11. 并发与一致性

- Room 写操作走 `@Transaction`；计划插入 6 条、采纳（entry + item + plan）必须原子。
- `PlanRepository.generate(date)` 用 `Mutex` 按 date 串行；UI 按钮同时禁用。
- `DailyTarget` 以 date 为主键 upsert；同一天多次重算覆盖，但保留 `source`。
- 自动备份与手动备份互斥（`Mutex`），WorkManager `ExistingWorkPolicy.KEEP`。
- 恢复时设置 `app_meta.maintenance=1`，所有 Repository 写入前检查；恢复完成清除并重启。
- `Clock` 注入，便于测试跨天/时区；`local_date` 由 `ZoneId.systemDefault()` + `day_start_hour` 计算。

## 12. 安全与隐私

### 12.1 密钥

- `KeystoreCrypto`：AndroidKeyStore alias `meallens.secrets`，AES/GCM/NoPadding，256-bit，随机 12B nonce，128-bit tag；存储 `Base64(nonce || ciphertext)`。
- 不做 `setUserAuthenticationRequired`（否则后台备份/自动流程会被阻塞）；威胁模型见下表。
- Key 只在发起请求时解密到内存；不写日志、不写文件、不进备份。

### 12.2 应用加固

- `android:allowBackup="false"` + `dataExtractionRules` 排除全部数据（健康数据交给 WebDAV 加密备份）。
- `android:usesCleartextTraffic="false"`；network security config 仅信任系统 CA。
- S-11/S-12 设置 `FLAG_SECURE`，防截图/最近任务预览；可选全局隐私模式（P1）。
- 只导出 `MainActivity`（launcher）；无多余 exported 组件；无 deep link（P1 再加）。
- Release 不开 `HttpLoggingInterceptor`；Debug 也只打印方法/URL/状态码，不打印 header/body。
- 崩溃日志：v1 不接第三方；本地 `files/logs/` 仅记录错误码，不含 Key/照片/正文。

### 12.3 威胁模型

| 威胁 | 影响 | 缓解 |
|---|---|---|
| 手机丢失且已解锁 | 本地数据/Key 可读 | 依赖系统 FBE + 锁屏；敏感页 FLAG_SECURE；文档提示 |
| Root/恶意 App | 可读 Keystore 使用中的应用数据 | 无法完全防护；不承诺 |
| 模型厂商 | 收到照片/计划偏好 | 首启告知；只发必要字段；不发光身高等 |
| WebDAV 服务商 | 看到密文 | AES-256-GCM；口令不在服务端 |
| 备份文件泄露 | 离线暴力破解 | PBKDF2 210k + 强口令提示；口令丢失不可恢复 |
| 日志/截图 | Key 泄露 | 脱敏、FLAG_SECURE、release 无 body 日志 |
| 剪贴板 | Key 被其他 App 读取 | 不自动复制 Key；粘贴后不清空剪贴板（系统限制），文档提示 |

## 13. 依赖注入

- `AppModule`：Clock、IdGenerator、Json、OkHttpClient、Room、DataStore。
- `RepositoryModule`：绑定接口到实现。
- `AiModule`：`AiClient`、`PromptCatalog`、`AiCallLogger`。
- `WorkerModule`：`@HiltWorker` + `HiltWorkerFactory`；`Configuration.Provider` 在 Application 设置。
- `BackupModule`：`WebDavClient`、`BackupCrypto`。

## 14. 可测试性

- `Clock`、`IdGenerator`、`AiClient`、`WebDavClient`、`SecretStore`、`PhotoStore` 都是接口，测试用 Fake。
- 纯函数：`NutritionCalculator`、`PlanValidator`、`WeeklyReviewCalculator`、`JsonExtractor`、`BackupCrypto`（JVM 可测）。
- Room 测试用 in-memory DB + Robolectric；网络用 MockWebServer。
- Compose 测试用 `createAndroidComposeRule`；AI 用 Fake 返回固定 JSON。

## 15. 构建与配置

- `applicationId` / `namespace`：`io.github.origami019.meallens`（可改）。
- `versionCode 1`、`versionName "0.1.0"`。
- `compileSdk 37`（Android 17，稳定版）、`targetSdk 36`、`minSdk 26`、`jvmTarget 21`；Gradle 运行在 Android Studio 自带 JDK 25 上。
- R8 release + kotlinx.serialization keep rules；APK 目标 <35MB。
- 不引入 GMS/Firebase；不引入广告/统计 SDK。
- GitHub Actions 见 [07](07-roadmap.md)。

## 16. ADR（架构决策记录）

| ID | 决策 | 理由 | 备选（未采用） |
|---|---|---|---|
| ADR-001 | 单 `:app` 模块 + feature 包 | 个人项目，构建快，边界靠约定 | 多模块 |
| ADR-002 | OkHttp 手写请求，不用 Retrofit | 只有两个端点、两种请求，动态字段多 | Retrofit + 动态 baseUrl |
| ADR-003 | 热量目标本地公式计算 | 可测试、离线、避免 LLM 算术错误 | 让 AI 算 TDEE |
| ADR-004 | 固定两家 Provider，模型 ID 由用户配置并校验 | Provider 只保留 Qwen/DeepSeek，避免自定义 Base URL；模型 ID 在 Provider 内可换，保存前用真实请求校验 | 自定义厂商/模型市场；写死单一模型 |
| ADR-005 | WebDAV 只做备份，不做同步 | 冲突合并复杂，v1 无多设备需求 | 实时同步 |
| ADR-006 | 无后端、BYO Key | 零服务器成本、隐私、开源可分发 | 自建代理 |
| ADR-007 | Material 3 + 动态色 | 用户明确要求 Google 风格 | 自定义设计系统 |
| ADR-008 | 照片存应用私有 + 去 EXIF | 隐私、避免媒体库权限 | 存公共 Pictures |
| ADR-009 | 非流式、不依赖 JSON mode | 两家兼容性更稳，解析可控 | SSE/JSON mode |
| ADR-010 | `daily_target` 按日快照 | 历史趋势稳定，目标变更不追溯 | 每次实时算 |
| ADR-011 | DeepSeek 请求固定带 `thinking: {"type":"disabled"}` | 不关闭时思考内容吃满输出，`content` 为空（M0.5 实测） | 增大 max_tokens / 改用 Pro |
