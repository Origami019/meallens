# 轻刻 MealLens · Android

减脂期的拍照记热量 + 每日三餐规划 App。本目录是 Android 工程；产品/技术文档在 `docs/`。

## 当前进度：M1–M9-04 完成，M9-05 真机矩阵待做

[下载 v0.1.0 Release](https://github.com/Origami019/meallens/releases/tag/v0.1.0) · [Release 签名说明](docs/10-release-signing.md)

已完成：

- Kotlin + Jetpack Compose，单 `:app` 模块
- `compileSdk 37`（Android 17）/ `targetSdk 36` / `minSdk 26`，`jvmTarget 21`
- Material 3 主题：橄榄绿 / 琥珀 fallback、深色、动态取色开关
- 4 个 Tab：今日 / 三餐 / 记录 / 我的；相机 FAB
- 宽屏（≥600dp）自动切换 NavigationRail
- Hilt + Room：11 张表（schema 4）、基础 DAO、1→4 AutoMigration、Hilt DAO providers
- 手动录入/编辑/删除：餐次、名称、热量、三大宏量；点击记录编辑，垃圾桶确认删除
- 常吃复用：新增页显示最近吃过的记录，点 chip 自动回填
- 今日页：真实目标热量环、蛋白/脂肪/碳水进度条、记录列表、空态
- 历史页：月历切换/选日、餐食/体重标记、今天高亮、当日汇总、详情底部弹层、编辑入口、删除撤销
- 7 步引导：免责声明、生理性别、身高体重、围度/体脂（选填）、目标、活动量、饮食方式
- 饮食方式：外食/自己做，条件显示备餐时间与厨艺
- 免责声明：首次启动自动展示；同意后写入版本，再按档案状态进入引导或今日页；用户协议/隐私政策暂缓
- Room 1→4 迁移仪器测试：真机通过（1 test / 0 failures）
- M3 公式引擎：Mifflin-St Jeor / Katch-McArdle、TDEE、赤字、宏量、三餐分配、阻断/警告枚举；20 个黄金算例通过
- M4-01 模型配置：固定 Qwen / DeepSeek 两家 Provider；每家可在设置页填写模型 ID（默认 Qwen `qwen3-omni-flash`、DeepSeek `deepseek-flash`），先校验再保存；DeepSeek 请求固定合并 `thinking: disabled`
- AI 设置页：模型 ID、Key 保存/更换/清除、校验并添加、设为当前；校验错误按 401/404/429/超时/网络分类
- SecretStore：Android Keystore AES-256-GCM + DataStore 密文；Key 不写日志/明文文件；重启后仍可读取
- M4-02 AI 客户端：OpenAI 兼容 Chat 请求、字符串/parts 响应解析、JSON 提取、AppError 错误映射、429/5xx/超时单次重试、每次调用写 `ai_call`
- M4-03 连接测试：文字 + 内置餐食图探针；区分可拍照/仅文字/Key 无效/余额/模型/网络；状态持久化；本月调用次数与输入输出 tokens 用量
- M4-04 拍照/相册：CameraX 预览与拍照、Photo Picker、EXIF 方向校正、1024 上传副本 / 1280 预览 / 320 缩略图、重编码去 EXIF/GPS、64 位 dHash；确认页显示尺寸/大小
- M4-05 vision 识别：vision-v1 提示词、JSON 提取/夹逼/总热量重算、区间与置信度、NotFood/整餐兜底、过敏原提示、需复核问题；确认页选餐次后识别
- M4-06 结果确认：菜名/分项/克数可编辑，按克数比例实时重算热量、宏量与区间；保存为 CONFIRMED/PHOTO 的 meal_entry + food_item，复制照片/缩略图并事务写入；保存后 Snackbar 撤销已真机验证（撤销后记录消失），底层软删除恢复
- M5-01 三餐计划引擎：`plan-v1` 提示词、3 餐×2 方案解析/结构校验、过敏/忌口/医疗词/最近菜名过滤、单餐与 8 组合全天热量区间、失败修复一次后离线回退；25 个 plan 单测通过（暂未接 UI）
- M5-02 离线示例：`assets/starter_plans.json` 7 天 × 3 餐 × 2 方案；按当天目标等比例缩放；8 组合保持在 ±5%；4 个示例测试通过
- M5-03 三餐页：日期条/摘要/餐次筛选、三餐卡、换一换、食材 Sheet、来源标识；离线示例与 AI 结果共用；采纳/撤销已提前接入（M5-04 事务）；真机离线、采纳、撤销通过
- M5-04 采纳/替换：同一餐只保留一条已采纳的计划记录；替换时软删除旧记录并恢复计划状态，撤销可恢复旧记录；真机验证 531→549 kcal 替换后今日 1828，撤销恢复 1810
- M5-05 重新生成：二次确认与费用提示；保留已采纳餐次，只覆盖未采纳计划；生成中禁止重复点击；真机确认/取消通过
- M6-01a 体重记录：今日页体重卡显示今天/最近一次；记录/修改弹窗按日期覆盖同一天；我的页面全局切换公斤/斤，存储始终为 kg；真机验收通过；快捷添加待定
- M6-03a 趋势页：今日页新增“一周体重”条形卡，点卡进入详情；详情支持 7/30/90 天切换、体重折线、每日热量柱状 + 目标线、平均摄入/蛋白达标摘要、空态；3 个趋势模型单测；真机/模拟器验收通过；M6-04 周复盘已完成
- M6-02a 历史日历：记录页月历（周一开始）、切月/回到今天、餐食/体重圆点标记、今天高亮、未来日期禁用、点日期查看当天记录；3 个日历单测；真机验收通过；热力颜色/统计未做
- M6-04 周复盘：近 7 天/上周均重、体重与餐食记录天数、完整度；数据不足/记录不足/掉太快/首次平台观察/连续平台五类；调整目标前确认，写 calorie_adjustment_kcal，明天生效；真机数据不足与平台期调整均验证
- M7-01 备份容器：CLB1 头部、PBKDF2-HMAC-SHA256 210k、AES-256-GCM；ZIP 内 manifest/data JSON（schema 4、含 body_measurement）；dataSha256 校验；错误口令/篡改/截断测试
- M7-02 WebDAV 客户端：5 步测试连接（PROPFIND/MKCOL/PUT/GET/DELETE）、Basic Auth、HTTPS/路径校验、XML multistatus 解析、401/403/404/507/超时映射、MOVE 405 回退直传
- M8-01 设置与关于：档案/外观/单位/AI/同步/关于分组；移除开发占位；关于页含版本、GitHub、隐私说明、开源许可、非医疗声明和清空本机数据（二次确认）
- M8-02 CSV：用户判断不需要，已取消
- M8-03 三餐提醒：早/午/晚三条本地通知，独立开关与时间；AlarmManager 5–10 分钟窗口；通知权限申请/拒绝态；重启/时区/应用更新后自动恢复排期；点击通知打开 App
- M8-04 打磨：首启免责声明 Gate、320dp 今日页日期头两行与 FAB 避让、200% 字体关键页检查、S-06 识别结果返回放弃确认；五状态/48dp 基础核查
- M7-03 S-12：WebDAV 配置、应用密码 Keystore 加密；固定 `MealLensSync/state.clb` 单快照；无独立备份口令（密钥由 WebDAV 应用密码派生）；打开 App 自动保守合并，WorkManager 每日 Wi-Fi 兜底；照片可选。真实坚果云已验证 5 步连接与自动同步/MERGED
- M9-01 测试与覆盖率：167 本地单测 + 10 仪器测试（Room 软删除/计划采纳/体重、迁移、Keystore、图片）；JaCoCo 核心域 8500/9814 = 86.6%；CI 执行覆盖率验证并上传报告
- M9-02 Compose UI：新增 4 个 UI 测试（换一换、模型切换、拍照确认/结果保存）；仪器测试共 14 个；只做可点击控件的无障碍标签自动检查
- M9-03 AI 回归：20 张图视觉（Qwen/DeepSeek 均 20/20）、Qwen 计划 20/20（p95 29.2s，首次 3000 / 解析失败 4000 重试）、DeepSeek 计划 10/10、周复盘 5/5；live 过敏档案未配置，由单测覆盖
- M9-04 签名 Release：独立 release keystore + GitHub Actions tag workflow；`v0.1.0` 已发布签名 APK 与 `.sha256`，证书 SHA-256 `32e7e9…48639`；Release 版已真机安装
- GitHub Actions：CI 绿（JDK 25 + lint + 单测 + JaCoCo 验证 + assembleDebug）；tag 触发 Release workflow

测试：173 个本地单测 + 14 个仪器测试（Room 集成 3、迁移 1、Keystore/DataStore 3、图片处理 2、示例 1、Compose UI 4）。

后续：

- M9-01–M9-04 已完成；仅 M9-05 真机矩阵/升级/恢复/性能待做。M9 全部完成后统一处理仓库状态与收尾。

## 环境

- Android Studio 2026.2.1（`C:\Android\Studio`）
- JDK 25（Android Studio 自带 JBR）
- Android SDK 37（`C:\Android\Sdk`），build-tools 36.0.0
- Gradle Wrapper 9.6.0

## 构建

```powershell
$env:JAVA_HOME = 'C:\Android\Studio\jbr'
.\gradlew.bat :app:assembleDebug
```

APK：

```text
app\build\outputs\apk\debug\app-debug.apk
```

测试与 lint：

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug
```

Room 迁移仪器测试（需真机/模拟器，且已允许 USB 安装）：

```powershell
.\gradlew.bat :app:connectedDebugAndroidTest `
  "-Pandroid.testInstrumentationRunnerArguments.class=io.github.origami019.meallens.data.local.MigrationTest"
```

测试使用独立的 `migration-test.db`，不会动 App 的 `meallens.db`。

## 运行

Android Studio 打开本目录，选一台设备/模拟器，点 Run。

> 当前 Gradle 构建需要写 `C:\Android\.gradle`；如果通过沙箱终端构建，需要给构建命令完整文件访问权限。Android Studio 内构建不受此限制。

## 已知兼容性

- AGP 9.4.1 使用内置 Kotlin；KSP 2.2.10 仍通过 `kotlin.sourceSets` 注册生成源，因此暂时设置 `android.disallowKotlinSourceSets=false`。升级 KSP 后应移除。
- Hilt 必须使用 2.59.2+，2.56.x 的 Gradle 插件不兼容 AGP 9 新 DSL。
- Room schema 输出在 `app/schemas/`，应提交到版本库。
