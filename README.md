# 轻刻 MealLens

> 减脂期的拍照记热量与每日三餐规划 Android App。

**v0.1.0 正式发布** · 本地优先 · 自带 AI Key · 可选 WebDAV 同步 · Material 3

[下载 APK](https://github.com/Origami019/meallens/releases/tag/v0.1.0) · [Release 说明](https://github.com/Origami019/meallens/releases) · [使用文档](docs/) · [隐私说明](#隐私与数据)

---

## 轻刻是什么

轻刻是一款只面向**减脂期**的 Android 记录工具：拍一张餐食照片，AI 估算热量与三大宏量；或者手动记录、复用常吃菜品；每天还会按你的档案生成三餐方案。

它不要求注册账号，不把数据上传到开发者服务器，也不卖订阅。AI Key、餐食记录和照片默认都在你自己的手机里；需要多设备时，可以接自己的 WebDAV。

> 轻刻不是医疗器械，不提供诊断、治疗或营养处方建议。所有热量与营养数字都是估算值，不能替代医生或注册营养师的评估。

---

## 功能

### 记录

- **拍照识别**：相机或相册选图；识别结果包含热量区间、置信度和不确定项；菜名、分项、克数都可以改，改完按比例重算。
- **手动记录**：没有 AI Key 也能用；餐次、名称、热量、蛋白质、脂肪、碳水。
- **常吃复用**：最近吃过的菜品一键回填。
- **编辑与撤销**：历史记录可编辑、软删除；误删可撤销。
- **体重**：每日一条，支持公斤 / 斤切换，保留最近值与 7 天趋势。

### 规划

- **每日三餐**：早餐 / 午餐 / 晚餐各给方案，按当天热量与蛋白目标生成。
- **AI 生成**：配置 Qwen 或 DeepSeek 后，优先让 AI 按档案、过敏和忌口生成；失败时回退到内置外卖/食堂示例。
- **换一换**：对某一餐换方案，保留换菜历史。
- **看食材**：只展示食材与克数，不展示制作步骤。
- **就吃这个**：采纳后写入今日记录，但不自动标记为已吃。

### 复盘

- **历史日历**：按月查看，标记有餐食 / 有体重的日期。
- **趋势**：7 / 30 / 90 天体重折线、每日热量柱状图、目标线、蛋白达标率。
- **周复盘**：对比近 7 天与上周均重、记录完整度，识别平台期或掉太快；调整目标前会二次确认。

### 数据

- **本地优先**：Room 数据库，断网也能记录和查看。
- **可选 WebDAV**：加密快照上传到你自己的 WebDAV；打开 App 自动保守合并，只补缺失，不删除本地记录。
- **提醒**：早 / 午 / 晚三条本地通知，独立开关和时间；不联网。
- **主题**：深色模式、动态取色、宽屏 NavigationRail。

---

## 下载与安装

1. 打开 [v0.1.0 Release](https://github.com/Origami019/meallens/releases/tag/v0.1.0)。
2. 下载签名的 APK 和 `.sha256` 校验文件。
3. 在 Android 手机上允许“安装未知来源应用”，安装 APK。
4. 首次启动会先展示使用前说明；确认适合使用后，完成简短档案即可开始。

系统要求：**Android 8.0（API 26）及以上**。

> 安装前可先校验 APK：
>
> ```powershell
> Get-FileHash .\MealLens-0.1.0-release.apk -Algorithm SHA256
> ```
>
> 与 Release 页面提供的 `.sha256` 对比。

---

## 第一次使用

1. **读使用前说明**：确认年龄、孕期/哺乳期、BMI、进食障碍史和就医边界。
2. **填写档案**：性别年龄、身高体重、目标体重与节奏、活动量、过敏/忌口；最后确认档案摘要。
3. **配置 AI（可选）**：我的 → AI 模型 → 选择 Qwen 或 DeepSeek → 填写自己的 API Key → 校验并保存。
4. **记第一餐**：今日页点“手动记录一餐”，或点相机拍照识别。
5. **看三餐**：三餐页会按目标生成方案；没有 Key 时展示内置外卖/食堂示例。

不配置 AI Key 也能完整使用手动记录、历史、体重、趋势、周复盘和提醒；拍照识别与 AI 三餐需要 Key。

---

## AI 模型

轻刻只使用**你自己的 API Key**，不提供共享额度。

| Provider | 默认模型 | Base URL | 说明 |
|---|---|---|---|
| 通义千问 | `qwen3-omni-flash` | `https://dashscope.aliyuncs.com/compatible-mode/v1` | 支持拍照识别与三餐生成 |
| DeepSeek | `deepseek-flash` | `https://api.deepseek.com/v1` | 请求固定带 `thinking: disabled`，避免思考模式吃满输出 |

- 模型 ID 可以在设置页覆盖；以各平台当前可用 ID 为准。
- Key 使用 Android Keystore AES-256-GCM 加密，保存在本机；不写日志、不进入备份。
- 连接测试会区分：可用、仅文字、Key 无效、余额不足、模型不存在、网络错误。
- 所有 AI 调用都会在本地记录用量；不包含 Key 和照片内容。

---

## 隐私与数据

- 没有账号系统，没有广告 SDK，没有分析 SDK。
- 档案、体重、餐食、计划和照片默认只存在应用私有目录。
- 只有你主动使用 AI 识别 / 三餐生成时，相关文字或照片才会发送给你配置的模型服务商。
- 只有你主动开启 WebDAV 同步时，加密快照才会发送到你配置的 WebDAV 服务器。
- WebDAV 快照使用 AES-256-GCM 加密；同步不保存 API Key、AI 调用历史或 WebDAV 密码。
- 设置页提供“清空本机数据”，只清本机，不删除远端快照。

完整隐私说明见 [docs/01-product-design.md](docs/01-product-design.md) 与 [docs/06-webdav-backup.md](docs/06-webdav-backup.md)。

---

## 已验证范围

- **真机**：小米 M2104K10AC，Android 13 / API 33；安装、首次启动、档案、记录、杀进程恢复、同签名覆盖、`versionCode` 升级 / 回滚。
- **模拟器**：API 26（Android 8.0）与 API 36（Android 16）安装、冷启动、首屏。
- **数据**：1000 条历史记录、跨年边界（2025-12-31 / 2026-01-01）。
- **同步**：坚果云 WebDAV 5 步连接、上传、自动合并 `MERGED`。
- **性能**：冷启动 256–371ms、PSS 约 98MB、APK 约 16.3MB（Release）。
- **测试**：173 个本地单测 + 14 个仪器测试；核心域 JaCoCo 覆盖率 86.6%。

### 已知限制

- API 31 与系统时区切换未纳入本轮真机矩阵；跨年边界已按 UTC / 本地双值验证。
- 200% 字体下，今日页体重卡的“记录”与右下相机 FAB 有视觉重叠（P2，不影响功能）。
- WebDAV 上传 / 自动合并已验证；空本地从云端“完整恢复”未单独复测。
- 照片识别受拍摄角度、份量、烹饪方式和遮挡影响，结果需要你确认。

---

## 从源码构建

环境：

- Android Studio 2026.2.1 或更新
- JDK 25（Android Studio 自带 JBR 即可）
- Android SDK 37 / build-tools 36.0.0
- Gradle Wrapper 9.6.0

```powershell
$env:JAVA_HOME = 'C:\Android\Studio\jbr'
.\gradlew.bat :app:assembleDebug
```

产物：

```text
app\build\outputs\apk\debug\app-debug.apk
```

测试与 lint：

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug
```

Release 构建需要自己的签名配置；参考 [docs/10-release-signing.md](docs/10-release-signing.md)。签名文件与密码不进入仓库。

### 技术栈

Kotlin 2.2.10 · Jetpack Compose · Material 3 · Hilt · Room · KSP · CameraX · WorkManager · OkHttp · DataStore

`compileSdk 37` / `targetSdk 36` / `minSdk 26` / `jvmTarget 21`。

### 项目结构

```text
MealLens/
├── app/src/main/java/io/github/origami019/meallens/
│   ├── data/          # Room、DataStore、WebDAV、Repository
│   ├── domain/        # 营养公式、计划解析、AI、备份、复盘
│   ├── ui/            # Compose 页面与主题
│   └── di/            # Hilt
├── app/src/test/       # JVM 单测
├── app/src/androidTest/# Room / UI / 迁移仪器测试
├── docs/               # 产品、UI、架构、AI、营养、备份、发布文档
└── tools/              # 开发辅助脚本
```

---

## 文档

- [产品设计](docs/01-product-design.md)
- [UI 规范](docs/02-ui-spec.md)
- [架构](docs/03-architecture.md)
- [AI 集成](docs/04-ai-integration.md)
- [营养引擎](docs/05-nutrition-engine.md)
- [WebDAV 备份](docs/06-webdav-backup.md)
- [路线图](docs/07-roadmap.md)
- [质量与风险](docs/08-quality-and-risks.md)
- [AI 回归](docs/09-ai-regression.md)
- [Release 签名](docs/10-release-signing.md)
- [真机矩阵](docs/11-m9-05-device-matrix.md)

---

## License

[MIT](LICENSE) © 2026 Origami019

轻刻是个人项目。欢迎提 Issue 反馈问题；涉及医疗、孕期、进食障碍或慢性病的情况，请先咨询专业人士。
