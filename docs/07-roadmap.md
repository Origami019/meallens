# 07 · 路线图与任务清单

> 状态：v1.0（2026-10-24）｜适用版本：v0.1｜相关：[01 产品](01-product-design.md)、[03 架构](03-architecture.md)、[08 质量](08-quality-and-risks.md)

## 1. 估算假设

- 单人开发 + AI 辅助；每天 4–6 小时有效时间；周末可多投入。
- 不含等待模型/服务器/商店审核；不含设计稿返工。
- 机器当前**没有** JDK / Android Studio / Android SDK，构建依赖 GitHub Actions 或后装的本地环境。
- 总量 **19 人日**，加 20% 缓冲约 **23 人日**；预计 4–5 周（业余），全职约 3 周。

## 2. 里程碑

| 里程碑 | 目标 | 人日 | 依赖 | 完成标志 |
|---|---|---|---|---|
| M0 | 文档包 | 0.5 | — | 9 个文件、交叉一致 |
| M0.5 | 两家模型实测 | 0.5 | 两个 Key | ✅ 2026-10-24 完成；两家通过，DeepSeek 需 thinking disabled |
| M1 | 工程骨架 + CI | 1.5 | M0.5 | ✅ 完成：构建/单测/lint/模拟器通过；GitHub Actions 已绿 |
| M2 | 本地数据 + 手动记录 + 今日 | 2.0 | M1 | ✅ 2026-10-28 完成；真机 1→2 迁移测试通过 |
| M3 | 引导 + 减脂目标 | 1.5 | M2 | ✅ 2026-10-29 完成：5 步引导、免责声明、真实目标 |
| M4 | 模型配置 + 相机 + 识别 | 3.0 | M3 | ✅ M4-01 ~ M4-06 完成；真实 Qwen 识别→编辑→保存→Snackbar 撤销通过 |
| M5 | 三餐推荐 + 离线 + 采纳 | 2.5 | M4 | ✅ M5 全部完成 |
| M6 | 历史/趋势/周复盘 | 2.0 | M5 | 🚧 M6-04 完成；01b/02b 可选未做 |
| M7 | WebDAV 备份/恢复 | 1.5 | M6 | ✅ 简化同步完成；用户真机验收通过 |
| M8 | 设置/导出/提醒/打磨 | 1.5 | M7 | ✅ M8-01/M8-03/M8-04 完成；M8-02 取消 |
| M9 | 测试/无障碍/v0.1 发布 | 2.5 | M8 | 🚧 M9-01–M9-05 主体验收完成；WebDAV 上传/合并已实测；仅 API31/跨时区等扩展矩阵未覆盖 |

## 3. 任务清单

> 每个任务 ≤1 人日；完成后勾选，并在 PR/提交里写验收证据（截图、测试名、日志）。

### M0 · 文档（0.5）

| ID | 任务 | 人日 | 验收 |
|---|---|---|---|
| M0-01 | 完成 README + docs 01–08 | 0.5 | 链接全通；表名/公式/页面号/里程碑号一致；无真实 Key |

> 自检（相对链接、表名、公式、页面号、未处理的待定标记）已包含在 M0-01 内；M0 合计 0.5。

### M0.5 · API 实测（0.5）

| ID | 任务 | 人日 | 验收 |
|---|---|---|---|
| M0.5-01 | DeepSeek 文字 + 图片 + 三餐 JSON | 0.25 | ✅ `deepseek-flash` + `thinking:disabled`；三项均通过，记录见 04 §14 |
| M0.5-02 | 通义千问文字 + 图片 + 三餐 JSON | 0.25 | ✅ `qwen3-omni-flash`；无需业务空间；三项均通过 |
| M0.5-03 | 决策并更新 `ModelCatalog` 默认值 | — | ✅ 04/README/03 已与实际一致 |

**门禁（已通过）**：两家均可作为 v0.1 预设；M4 必须把 DeepSeek 的 `thinking: {"type":"disabled"}` 合并进请求体，否则 content 为空。

### M1 · 工程骨架（1.5）

| ID | 任务 | 人日 | 验收 |
|---|---|---|---|
| M1-01 | 创建 Compose 工程、Version Catalog、Hilt、Room 空库、compileSdk 37/target 36/JDK 25 | 0.5 | ✅ `assembleDebug` 成功；包名/版本/compile 37/target 36/min 26 已用 aapt 校验 |
| M1-02 | M3 主题、颜色/字体 tokens、深色/动态色 | 0.5 | ✅ 浅/深色与动态色开关模拟器截图通过 |
| M1-03 | 导航壳（4 Tab + S-01/S-04 占位）、自适应导航（compact 底栏 / ≥600dp NavigationRail）、CI workflow | 0.5 | ✅ 四 Tab/FAB/宽屏 Rail 模拟器通过；构建/单测/lint 绿；GitHub Actions 已绿 |

### M2 · 本地数据（2.0）

| ID | 任务 | 人日 | 验收 |
|---|---|---|---|
| M2-01 | 10 张表 Entity/DAO/迁移、schema 导出 | 0.5 | ✅ 真机 1→2 迁移测试通过：1 test / 0 failures；旧 app_meta 保留，weight_log 可写 |
| M2-02 | 手动录入 + 常吃复用 + 列表 | 0.5 | ✅ 新增/编辑/删除/今日列表/最近记录复用已实测；复用来源为最近记录，不是频次统计 |
| M2-03 | 今日聚合、热量环、宏量、空态 | 0.5 | ✅ 今日总热量/热量环/宏量进度条/空态已实测；目标暂用示意 2000/120/60/250，M3 替换 |
| M2-04 | 历史列表/日历、详情、删除撤销 | 0.5 | ✅ 按日切换/详情弹层/编辑入口/删除撤销（Long Snackbar）已实测；日期导航不是月历 |

### M3 · 引导与目标（1.5）

| ID | 任务 | 人日 | 验收 |
|---|---|---|---|
| M3-01 | S-01 五步 UI、校验、草稿、跳过 | 0.5 | ✅ 免责声明 + 5 步（身份/身体/目标/活动/饮食偏好+摘要）、inline 错误、SavedState 草稿、编辑预填；真机走通 |
| M3-02 | `NutritionCalculator` + N-01…N-20 单测 | 0.5 | ✅ 20/20 黄金算例通过；阻断/警告枚举齐全 |
| M3-03 | 档案/目标设置、重算确认、今日快照 | 0.5 | ✅ 今日页真实目标、无档案 CTA、引导完成回今日、跨天自动生成；真机验证 |

### M4 · 模型与拍照（3.0）

| ID | 任务 | 人日 | 验收 |
|---|---|---|---|
| M4-01 | `ModelCatalog`、SecretStore/Keystore、DataStore 加密 | 0.5 | ✅ 两家固定 Provider；每家模型 ID 可填写并校验后保存；Keystore AES-GCM + DataStore 密文；重启后 Key/模型可读；日志/明文文件无 Key；单测 38、仪器测试 3 通过 |
| M4-02 | `AiClient` + DTO + `JsonExtractor` + 错误映射 + `ai_call` | 0.5 | ✅ 合并 `extraBody`；Mock 200/401/402/404/429/500/空 content/坏 JSON；59 单测通过 |
| M4-03 | S-11 两张卡片、Key、测试连接、高级 ID、用量 | 0.5 | ✅ 文字+内置图片探针、状态/图片能力持久化、错误分类、本月调用/tokens；64 单测通过 |
| M4-04 | CameraX/相册、压缩、EXIF、缩略图、dHash | 0.5 | ✅ CameraX + Photo Picker；1024/82 上传、1280/88 预览、320/85 缩略图；重编码无 EXIF/GPS；dHash 稳定；2 个图片仪器测试通过 |
| M4-05 | `vision-v1` 提示词、Schema、校验、修复 | 0.5 | ✅ `VisionPrompt`/`VisionParser`/`VisionAnalyzer`；NotFood/整餐兜底、夹逼、总热量重算、区间/置信度、过敏原、需复核；15 个识别单测；Qwen3.8-Flash 真机识别鸡肉图 680 kcal（区间 600–800，置信度 65%，需复核） |
| M4-06 | S-06 结果编辑、重算、保存/撤销、失败兜底 | 0.5 | ✅ 菜名/分项/克数可编辑，按比例重算热量/宏量/区间；保存 CONFIRMED/PHOTO + food_item + 照片；保存后今日显示 731 kcal；Snackbar 撤销已真机验证，撤销后总额回到 1279 kcal、记录消失 |

### M5 · 三餐（2.5）

| ID | 任务 | 人日 | 验收 |
|---|---|---|---|
| M5-01 | AI 优先日计划 + 单餐方案、解析、校验、过敏过滤 | 0.5 | ✅ `plan-v2.1` + `plan-meal-v1`；3×2、过敏/忌口/医疗/重复过滤、单餐与 8 组合区间；无 Key/失败才 offline |
| M5-02 | `starter_plans.json` 7 天 × 3 餐 × 2 方案 | 0.25 | ✅ 全部改为外卖/食堂点单；7 天 × 3 餐 × 2 方案；按目标缩放；8 组合 ±5%；4 个示例测试通过 |
| M5-03 | S-03 页面、餐卡、换一换/看上一个、食材 Sheet | 1.0 | ✅ 日期条/摘要/餐次筛选/三餐卡；“换一换”请求 AI 生成该餐 2 个新方案并追加、自动避开菜名；看上一个回退；AI 自动生成、连换两次、看上一个真机通过 |
| M5-04 | “就吃这个”采纳事务、计划状态、替换 | 0.5 | ✅ 同一餐单条计划记录；替换软删除旧记录、计划状态迁移；撤销恢复旧记录；真机 531→549→撤销通过 |
| M5-05 | 重新生成确认、错误/离线回退、成本提示 | 0.25 | ✅ 二次确认（含费用提示）；已采纳餐次保留，只覆盖未采纳计划；生成中禁止重复点击；失败回退示例 |

### M6 · 趋势与复盘（2.0）

| ID | 任务 | 人日 | 验收 |
|---|---|---|---|
| M6-01 | 体重记录、快捷添加、单位换算 | 0.5 | 🚧 M6-01a 完成（今日卡/最近一次/一天一条；我的页面全局公斤/斤切换；真机验证）；快捷添加待定 |
| M6-02 | 历史日历热力、月度切换 | 0.5 | 🚧 M6-02a 完成（月历/切月/选日/餐食与体重标记/今天高亮/未来禁用；3 单测；真机验证）；热力颜色/统计待做 |
| M6-03 | 趋势页折线/柱状/蛋白达标 | 0.5 | ✅ M6-03a 完成（7/30/90 天、体重折线、热量柱状+目标线、平均/蛋白摘要、空态；3 单测；真机/模拟器验收） |
| M6-04 | 周复盘算法、卡片、调整目标 | 0.5 | ✅ 数据不足/记录不足/掉太快/首次平台观察/连续平台五类；确认后才写 calorie_adjustment_kcal；6 个算法单测；真机验证 |

### M7 · 备份（1.5）

| ID | 任务 | 人日 | 验收 |
|---|---|---|---|
| M7-01 | `BackupCrypto`、CLB1 容器、manifest/data | 0.5 | ✅ 12 个备份单测通过（roundtrip/错口令/篡改/截断/schema 4/body_measurement） |
| M7-02 | `WebDavClient`、5 步测试连接、XML 解析 | 0.5 | ✅ 5 步探测、401/507/超时映射、MOVE 405 回退、XML 测试通过 |
| M7-03 | S-12 配置/同步/自动 Worker | 0.5 | ✅ 简化同步：固定 MealLensSync、打开自动合并、每日 Wi-Fi Worker；用户真机验收通过 |

### M8 · 设置与打磨（1.5）

| ID | 任务 | 人日 | 验收 |
|---|---|---|---|
| M8-01 | 设置分组、关于/隐私/开源许可 | 0.5 | ✅ 档案/外观/单位/AI/同步/关于分组；关于页含版本、GitHub、隐私、开源许可、非医疗声明、清空本机数据 |
| M8-02 | CSV 导出（宽表、BOM、分享） | 0.25 | ⏭️ 用户判断不需要，取消 |
| M8-03 | 早/午/晚提醒、通知权限 | 0.25 | ✅ 三条固定提醒、独立开关/时间、5–10 分钟窗口、拒绝权限不崩溃、重启恢复；通知已手动触发验证 |
| M8-04 | 单位、主题、动态色、空/错状态统一 | 0.5 | ✅ 320dp 日期头/FAB 避让、200% 字体、S-06 返回确认；首启免责声明 Gate |

### M9 · 测试与发布（2.5）

| ID | 任务 | 人日 | 验收 |
|---|---|---|---|
| M9-01 | 单元 + 集成测试补齐（Room/AI/备份） | 0.75 | ✅ 167 单测 + 10 仪器测试；核心域 86.6%（8500/9814）；CI 接 JaCoCo 验证 |
| M9-02 | Compose UI 测试 + 无障碍扫描 | 0.5 | ✅ 4 个 Compose UI 测试；拍照→保存、换一换、模型切换；仪器测试 14/0；仅做无障碍标签自动检查 |
| M9-03 | AI 回归 20 图 + 10 次三餐 | 0.5 | ✅ 20 图视觉 20/20；Qwen 计划 20/20（p95 29.2s）、DeepSeek 10/10；周复盘 5/5；live 过敏档案未配置，由单测覆盖 |
| M9-04 | 签名、Release workflow、Release notes | 0.5 | ✅ v0.1.0 tag 触发 GitHub Release；APK + sha256；证书 SHA-256 `32e7e9…48639`；Obtainium 可识别 |
| M9-05 | 真机矩阵/升级/恢复/性能 | 0.25 | 🚧 主体验收完成：API33 真机安装/引导/记录/杀进程/升级/回滚/性能；API26/36 模拟器安装/启动；1000 条/跨年边界；WebDAV 上传/自动合并已在坚果云实测（MERGED）；API31、跨时区切换未覆盖；见 `docs/11-m9-05-device-matrix.md` |

## 4. GitHub 仓库与发布

### 4.1 仓库初始化

```bash
git init
git add .
git commit -m "docs: v0.1 product and technical design"
gh repo create meallens --public --source=. --push
```

- 仓库名 `meallens`；描述“减脂期的拍照记热量 + 三餐规划 Android App”。
- License：MIT（M1 添加 `LICENSE`）。
- `.gitignore`：

```text
*.iml
.gradle/
.idea/
build/
local.properties
*.jks
*.keystore
keystore.properties
secrets.properties
```

- Topics：`android`, `compose`, `material3`, `calorie-tracker`, `meal-planning`, `byok`。

### 4.2 CI

`.github/workflows/android.yml`：

```yaml
name: android
on:
  push:
    branches: [main]
  pull_request:

jobs:
  build:
    runs-on: ubuntu-latest
    timeout-minutes: 30
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '25'
      - uses: gradle/actions/setup-gradle@v4
      - run: chmod +x gradlew
      - run: ./gradlew lintDebug testDebugUnitTest assembleDebug
      - uses: actions/upload-artifact@v4
        with:
          name: app-debug
          path: app/build/outputs/apk/debug/*.apk
```

### 4.3 签名与 Release

生成 keystore（只做一次，离线备份）：

```bash
keytool -genkeypair -v \
  -keystore meallens-release.jks \
  -keyalg RSA -keysize 4096 -validity 10000 \
  -alias meallens
base64 -w0 meallens-release.jks > meallens-release.jks.b64
```

GitHub Secrets：`KEYSTORE_BASE64`、`KEYSTORE_PASSWORD`、`KEY_ALIAS`、`KEY_PASSWORD`。
`app/build.gradle.kts` 从环境变量读取；没有 secrets 时只构建 debug。

`release.yml`（tag `v*`）要点：

```yaml
on:
  push:
    tags: ['v*']
permissions:
  contents: write
steps:
  - checkout
  - setup-java 21
  - echo "$KEYSTORE_BASE64" | base64 -d > release.jks
  - ./gradlew assembleRelease
  - sha256sum app/build/outputs/apk/release/*.apk > SHA256SUMS.txt
  - uses: softprops/action-gh-release@v2
    with:
      files: |
        app/build/outputs/apk/release/*.apk
        SHA256SUMS.txt
```

- `versionCode` 每次发布 +1；`versionName` 与 tag 一致（`0.1.0`）。
- Release notes：新增/修复/已知问题/隐私说明。
- 不把 keystore/密码提交仓库；丢失 keystore 将无法覆盖升级（只能卸载重装）。

### 4.4 分发

- GitHub Releases 提供签名 APK。
- [Obtainium](https://github.com/ImranR98/Obtainium)：添加仓库 URL，订阅 Releases；同一签名才能覆盖安装。
- F-Droid：v0.1 后再评估；无 GMS/Firebase，代码 FOSS，满足基本条件；需要 metadata 与可复现构建。
- 不做 Play/国内商店（用户暂不需要）。

## 5. 本地环境（可选）

> 当前机器没有 JDK/Android Studio/SDK；可以先只用 GitHub Actions 出 APK。要真机调试时按本节安装。

1. 安装 Android Studio（最新稳定版，自带 JDK 25）；项目 `jvmTarget=21`，不需要单独装 JDK 21。
2. SDK Manager 安装：Platform 37（Android 17）、Build-Tools 36（若 AGP 要求则补 37）、Platform-Tools、Emulator（可选）。
3. `local.properties`：

```properties
sdk.dir=C\:\\Users\\<you>\\AppData\\Local\\Android\\Sdk
```

4. 国内镜像（`settings.gradle.kts`）：

```kotlin
pluginManagement {
    repositories {
        maven("https://maven.aliyun.com/repository/gradle-plugin")
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositories {
        maven("https://maven.aliyun.com/repository/google")
        maven("https://maven.aliyun.com/repository/public")
        google()
        mavenCentral()
    }
}
```

5. `gradle/wrapper/gradle-wrapper.properties` 可换腾讯/阿里镜像分发地址（以可用为准）。
6. 构建/安装：

```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

7. 没有本地 SDK：push 后在 Actions 的 `app-debug` artifact 下载安装。

## 6. 发布检查单（v0.1）

- [ ] `./gradlew lintDebug testDebugUnitTest assembleDebug` 本地/CI 绿。
- [ ] 版本号、CHANGELOG、Release notes。
- [ ] 签名 APK + `SHA256SUMS.txt`。
- [ ] 干净安装 + 覆盖安装（同签名）。
- [ ] 引导 90 秒内完成；跳过 Key 仍可手动记录。
- [ ] 两家模型至少一家通过文字/图片测试；另一家失败有明确提示。
- [ ] 拍照→保存→今日汇总→历史→趋势全链路。
- [ ] 三餐 AI 3×2、AI 换一换、看食材、采纳、无 Key/失败离线示例。
- [ ] WebDAV 备份→卸载→重装→恢复；错误口令提示正确。
- [ ] 深色/动态色/200% 字体/横屏/低端机。
- [ ] 隐私说明、非医疗声明、开源许可可打开。
- [ ] README 截图、安装步骤、已知问题。

## 7. 延期与风险

| 风险 | 影响 | 应对 |
|---|---|---|
| DeepSeek 未带 thinking disabled → content 空 | M4 图片/三餐失败 | 请求体固定合并 `{"thinking":{"type":"disabled"}}`；200 空 content 归为错误 |
| Qwen 业务空间（已排除） | — | M0.5 验证标准兼容端点即可，无需字段 |
| 模型改版导致 thinking 参数失效 | 请求 400/空 content | 高级模型 ID 覆盖；切换另一家；必要时发版更新 `ModelCatalog` |
| WebDAV 服务商差异 | M7 延期 | 先 Nextcloud 自测，再坚果云；MOVE 405 回退 |
| 没有本地 SDK | 调试慢 | 先靠 CI + 真机安装；需要时再装 Android Studio |
| 范围膨胀 | 延期 | 严格 P0；P1/P2 记入 08 backlog，不插入 v0.1 |
| AI 费用 | 心理压力 | 日限额；开发期用离线示例/Fake；M0.5 只跑几次 |
| 单人精力 | 中途停摆 | 每个里程碑可发布；M4 后即可日常自用 |

## 8. v0.1 之后（P1/P2）

- **P1**：条形码/包装营养表、内置食物库、模糊检测、多图、计划 vs 实际 adherence、小组件、英文、周计划/购物清单。
- **P2**：自适应 TDEE、多设备同步、语音、穿戴、社区菜品库、维持期、iOS。
- 每个 P1 功能先写一页设计，再进 backlog；不直接插队。
