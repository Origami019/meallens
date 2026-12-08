# M9-03 AI 回归报告

- 日期：2026-12-06
- 设备：M2104K10AC（1080×2400），Debug App `0.1.0`
- 模型：Qwen `qwen3.8-omni-flash`、DeepSeek `deepseek-flash`
- Prompt：`vision-v1` / `plan-v2.1` / `plan-meal-v1`
- 数据：20 张图；`manifest.json` 为评估用标准份量，不是医疗建议；来源与许可见 `sources.json`
- 方式：androidTest 直接调用 App 的 Hilt `VisionAnalyzer` / `PlanGenerator`；不打开相机、不读手机相册

## 1. 视觉识别

| 指标 | Qwen | DeepSeek | 门槛 |
|---|---:|---:|---:|
| 可解析成功率 | 首轮 19/20，重跑后 20/20 | 20/20 | ≥98% |
| 食物样本 | 18 | 18 | — |
| 非食物误判 | 0/2 | 0/2 | 0 |
| 绝对误差中位数 | 20.6% | 22.5% | ≤25% |
| 平均 signed bias | -3.6% | -1.9% | ±10% |
| p95 延迟 | 10.4s | 2.9s | <25s |

- Qwen 首轮唯一失败：`02_fried_rice` 返回 `InvalidResponse`；重跑成功，复跑后 20/20。
- Qwen 的最慢单次为 11.3s，`02_fried_rice` 重跑后无 46s 级长尾；DeepSeek 最慢 2.9s。
- 误差最大样本集中在份量/烹饪油估计：宫保鸡丁、薯片、可乐、麻婆豆腐、炒饭；JSON 结构不是主要问题。
- 真值是标准份量估算，不是称重；结论只用于回归，不作为营养建议。

## 2. 三餐计划

### Qwen

| 指标 | 结果 | 门槛 |
|---|---:|---:|
| 成功生成 | 20/20（两批各 10 次） | 100% |
| 三餐 ×2 方案 | 20/20 | 100% |
| 8 组合最大偏差 | 1.96% | ±5% |
| 延迟中位数 | 25.3s | — |
| p90 | 26.7s | — |
| p95 | 29.2s | <40s |

- 首次 `planMaxTokens` 用 3000，`PlanGenerator` 首次 `InvalidResponse` 用 4000 token 重试一次；这是当前生产配置。
- 两批各 10 次，合计 20/20 success；20 次延迟 23.9–31.7s，无 40s 以上长尾。
- 计划 p95 已达到文档的 40s 门槛。

### DeepSeek

| 指标 | 结果 | 门槛 |
|---|---:|---:|
| 成功生成 | 10/10 | 100% |
| 三餐 ×2 方案 | 10/10 | 100% |
| 8 组合最大偏差 | 1.96% | ±5% |
| 8 组合平均偏差 | 1.57% | — |
| 平均延迟 | 7.8s | — |
| p95 延迟 | 11.1s | <40s |
| 标题重复 | 0/60 | 0 |

- 测试档案的过敏/忌口为空，因此 live 回归未触发过敏过滤；该路径仍由单元测试覆盖，不能算 live 通过。

## 3. 周复盘（5 次）

`WeeklyReviewCalculator` 为纯本地确定性逻辑，不调用 AI。

| # | 场景 | 状态 | 关键结果 |
|---:|---|---|---|
| 1 | 正常下降 | `ON_TRACK` | 69.7 vs 70.0 kg，-0.3 kg，adherence 100% |
| 2 | 下降过快 | `TOO_FAST` | 68.8 vs 70.0 kg，-1.2 kg，建议 +100 kcal |
| 3 | 首次平台 | `PLATEAU_WATCH` | 70.4 vs 70.5 kg，-0.1 kg，先观察一周 |
| 4 | 连续平台 | `PLATEAU` | 70.4 vs 70.5 kg，-0.1 kg，建议 -100 kcal |
| 5 | 数据不足 | `INSUFFICIENT_DATA` | 本周 3 天、上周 2 天，不调整 |

- 5/5 通过数字一致性断言（均重、delta、adherence）。
- 5/5 未出现“治疗/诊断/处方/药物/疾病/就医”等医疗词。
- `PLATEAU` 仍保留“减热量或增加步数，选一个”的两个备选；是否算“单一动作”需产品确认。
- 结果由 `WeeklyReviewEvalTest` 固化，5 个测试全部通过。

## 4. 结论

通过：
- 视觉 JSON、非食物误判、误差中位数、signed bias、延迟。
- DeepSeek 三餐质量、组合偏差、重复控制、延迟。
- Qwen 三餐功能成功率、组合偏差、延迟（3000 token 首次，p95 29.2s）。
- 周复盘 5 个场景。
- 人工通读 20 组、81 个唯一标题：结构清楚、份量可执行，可读性 4/5。

未完全通过 / 发布前注意：
1. 过敏/忌口 live 回归缺少含过敏档案；目前只有单测覆盖。
2. `PLATEAU` 的“减热量或增加步数，选一个”文案是否算单一动作，需产品确认。

## 5. 文件

- `manifest.json`、`images/`、`sources.json`、`contact_final.jpg`
- `m903_vision_results_qwen20.json`
- `m903_vision_results_deepseek20.json`
- `m903_vision_results_rerun.json`
- `m903_plan_results_qwen_20_3000.json`（第一批 10 次）
- `m903_plan_results_qwen_20_3000_b.json`（第二批 10 次）
- `m903_plan_results_deepseek.json`
- `app/src/test/java/io/github/origami019/meallens/domain/review/WeeklyReviewEvalTest.kt`

原始 JSON / 图片在本地 `artifacts/m903_eval/`（评估产物，不随仓库提交）；本报告随 M9-03 提交。
