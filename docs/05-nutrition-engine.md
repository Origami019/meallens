# 05 · 减脂引擎

> 状态：v1.0（2026-10-24）｜适用版本：v0.1｜相关：[01 产品](01-product-design.md)、[04 AI](04-ai-integration.md)、[08 质量](08-quality-and-risks.md)

## 1. 范围

- 仅面向 **18–75 岁、BMI ≥18.5、非孕期/哺乳期、无进食障碍史** 的成年人减脂。
- 输出：BMR、TDEE、每日热量目标、蛋白质/脂肪/碳水/纤维、三餐热量分配、预计速率与达标周数。
- **所有数字由本地代码计算**；AI 只做识别、餐单文案与周复盘解读，不参与目标计算。
- 不是医疗或营养治疗方案；所有页面标注“估算值，非医疗建议”。

## 2. 输入与校验

| 输入 | 范围 | 缺失/非法处理 |
|---|---|---|
| 性别 | FEMALE/MALE | 必填 |
| 出生年 | 18–75 岁 | 超界阻断 |
| 身高 | 120–230 cm | 超界阻断 |
| 当前体重 | 30–250 kg | 超界阻断 |
| 目标体重 | < 当前体重；目标 BMI ≥18.5；减重 ≥1kg | 不满足阻断/警告 |
| 体脂率 | 3–60%，可选；当前引导不输入 | 超界忽略，退回 Mifflin |
| 活动量 | 5 档 | 默认 LIGHT |
| 节奏 | GENTLE/STANDARD/FAST | 默认 STANDARD；BMI 18.5–20 仅 GENTLE |
| 过敏/忌口 | 字符串数组 | 空数组 |
| 三餐比例 | 总和 100%，每餐 20–45% | 默认 [30,40,30] |
| 周调整 | -300–+300 kcal，可选 | 默认 0 |

年龄计算：`age = currentYear - birthYear`（不按生日精确到天）；跨年当天允许 ±1 岁误差，文档接受。

## 3. BMR

默认 **Mifflin-St Jeor**：

```text
male:   BMR = 10*kg + 6.25*cm - 5*age + 5
female: BMR = 10*kg + 6.25*cm - 5*age - 161
```

若提供了有效体脂率，用 **Katch-McArdle**：

```text
LBM = kg * (1 - bodyFatPct/100)
BMR = 370 + 21.6 * LBM
```

> 当前 5 步引导不收集体脂率，正常新档案走 Mifflin；Katch 仅保留给旧档案/未来设置，避免已有数据失效。

结果保留 1 位小数，展示取整到 1 kcal；后续计算用未取整值。

## 4. TDEE

| 活动量 | 系数 | 描述 |
|---|---|---|
| SEDENTARY | 1.2 | 久坐办公，几乎不运动 |
| LIGHT | 1.375 | 每周 1–2 次轻运动/散步 |
| MODERATE | 1.55 | 每周 3–4 次运动 |
| ACTIVE | 1.725 | 每周 5–6 次运动/体力工作 |
| VERY_ACTIVE | 1.9 | 每天高强度训练/重体力 |

```text
TDEE = BMR * PAL
```

## 5. 热量目标

### 5.1 节奏与赤字

| 节奏 | 基础赤字 | 预期速率（70kg 为例） |
|---|---|---|
| GENTLE | 300 kcal/日 | 约 0.27 kg/周 |
| STANDARD | 500 kcal/日 | 约 0.45 kg/周 |
| FAST | 700 kcal/日 | 约 0.64 kg/周 |

```text
deficit = min(paceDeficit, 0.25*TDEE, 0.01*weightKg*7700/7)
target  = TDEE - deficit
```

三个上限同时生效：不超过节奏值、不超过 TDEE 的 25%、不超过体重的 1%/周（`1%*7700/7` kcal/日）。

### 5.2 下限与修正

```text
floor  = max(BMR*1.1, sex==FEMALE ? 1200 : 1500)
target = max(TDEE - deficit, floor)            // 先夹到安全下限
target = target + calorieAdjustmentKcal        // 周复盘调整作用在当前目标上
target = max(target, floor)
if (target >= TDEE) -> 不生成赤字目标，提示“先增加日常活动”
target = min(target, TDEE)
target = roundTo10(target)
if (target > TDEE) target = (TDEE/10).toInt()*10   // 取整不越过维持
if (target < floor) target = ceilTo10(floor)       // 取整不能跌破安全下限
if (target >= TDEE) -> 不生成赤字目标
```

- 若 `floor >= TDEE`：阻断减脂目标，提示增加活动或咨询专业人士。
- 若 `target` 被下限抬高：显示“已按安全下限调整”，并按实际目标重算速率。
- 周复盘调整 `calorieAdjustmentKcal` 只影响今天及以后；历史 `daily_target` 不变。
- 取整后若 `target` 达到 TDEE（没有安全赤字），同样阻断，不显示“0 赤字”的假目标。

### 5.3 速率与达标周数

```text
effectiveDeficit = TDEE - target
rateKgPerWeek     = effectiveDeficit * 7 / 7700
weeksToGoal       = (currentWeight - targetWeight) / rateKgPerWeek
```

- `rateKgPerWeek ≤ 0` → 阻断。
- 展示：`预计每周约 0.46 kg，约 11 周达到 65 kg`；周数向上取整。
- 实际速率受水分、依从性影响，文案写“预计”。

## 6. 宏量分配

### 6.1 蛋白质

```text
proteinBasis = (BMI >= 30) ? targetWeightKg : currentWeightKg
proteinG = round(1.8 * proteinBasis)
```

- 范围约束：`1.6–2.2 g/kg`；默认 1.8。
- BMI ≥30 用目标体重，避免按当前体重给过高蛋白。
- 训练日不自动加量；用户可在 P1 手动调整。

### 6.2 脂肪

```text
fatG = max(round(target*0.25/9), round(0.6*proteinBasis))
```

- 目标占热量 25%，最低 0.6 g/kg。
- 若因最低脂肪导致热量不足，优先降低蛋白质到 1.6 g/kg，再考虑上调目标热量（见 6.4）。

### 6.3 碳水与纤维

```text
carbG  = round((target - 4*proteinG - 9*fatG) / 4)
fiberG = clamp(round(14 * target / 1000), 25, 35)
```

- 碳水不低于 50g；若低于，按 6.4 处理。
- 纤维 25–35g，展示为整数。

### 6.4 宏量兜底（极低热量）

按顺序：

1. 脂肪降到 `0.6*proteinBasis`。
2. 蛋白质降到 `1.6*proteinBasis`。
3. 重算碳水；仍 <50g → 把 `target` 上调到 `4*protein + 9*fat + 200`，向上取整到 10，并提示“目标过低，已上调到可执行范围”。
4. 上调后若 `target > TDEE` → 阻断，提示增加活动/咨询专业人士。

### 6.5 取整

- 每日目标：取整到 10 kcal；餐次目标：按 1 kcal 取整，避免 30%/40% 的比例丢精度。
- 蛋白质/脂肪/碳水/纤维：整数 g。
- 由于取整，宏量热量和与目标可能差 ±5 kcal；文档接受，不再强行配平。
- 所有数字用 `tnum` 展示，避免跳动。

## 7. 三餐分配

| 预设 | 早餐 | 午餐 | 晚餐 |
|---|---|---|---|
| 均衡（默认） | 30% | 40% | 30% |
| 晚餐轻 | 35% | 40% | 25% |
| 早餐丰 | 35% | 35% | 30% |

```text
mealKcal[i] = round(target * pct[i] / 100)   // 1 kcal
mealKcal[last] += target - sum(mealKcal)     // 差额补到最后一项
```

- 每餐比例限制 20–45%，总和必须 100%，否则拒绝保存。
- 加餐（SNACK）：允许记录，计入当日总摄入，但**不单独分配目标**；因此当天三餐目标仍按 100% 分配，剩余热量会被加餐自然吃掉。
- 蛋白质按日目标展示；餐单生成时每餐蛋白目标 = `round(proteinG/3)`，仅用于提示，不做硬性校验。

## 8. 周复盘

### 8.1 数据要求

- 最近 7 天体重记录 ≥4 条；前 7 天 ≥4 条；否则“数据不足”。
- 最近 7 天至少 3 天有餐食记录，否则只提示记录，不给调整建议。
- 用 7 天平均体重，不用单日；避免水分波动。

### 8.2 计算

```text
avgLast = mean(weight in last 7 days)
avgPrev = mean(weight in previous 7 days)
delta   = avgLast - avgPrev          // 负数=下降
lossPct = -delta / avgLast * 100

loggingDays   = days with >=2 meal entries / 7
adherenceDays = days with |totalIntake - target| <= 10% target / 7
adherence     = adherenceDays / 7
expectedRate  = rateKgPerWeek
```

### 8.3 结论规则（按顺序，命中即停）

| 条件 | 结论 | 建议 |
|---|---|---|
| 体重数据不足 | 数据不足 | 再记录几天 |
| `adherence < 0.7` | 先稳定记录 | 不调热量；目标是把记录天数提到 5 天/周 |
| `delta < -0.01*weight` | 掉得过快 | +100~150 kcal/日，或减少有氧 |
| `delta > -0.2` 且上周也 plateau | 平台期 | -100~150 kcal/日，或 +1500 步/日 |
| 其他 | 按计划进行 | 保持 |

- **平台期判定**：本周 `delta > -0.2kg` 且 `app_meta.last_weekly_review.plateau=true`；即连续两周。首次平台只记录，不改建议。
- 调整建议必须夹逼：新目标 ≥ floor 且 ≤ TDEE；若无法再降，建议增加活动而不是继续减热量。
- 周复盘结论写入 `app_meta.last_weekly_review`（JSON：date、delta、adherence、plateau、suggestion）。
- 用户点“调整目标”才写 `user_profile.calorie_adjustment_kcal`；点“保持”不变。
- AI 只写 2–3 句解读；数字与结论以本地为准。

### 8.4 文案示例

- “本周均重 69.8 kg，比上周 -0.4 kg，节奏正好。记录 6 天，继续保持。”
- “连续两周变化 <0.2 kg，记录率 86%。可以把每天热量降 100 kcal，或每天多走 1500 步；选一个就行。”
- “本周 -0.9 kg，超过体重 1%。建议每天加 100–150 kcal，避免掉肌肉。”

## 9. 安全门槛

| 条件 | 处理 |
|---|---|
| 年龄 <18 或 >75 | 阻断，提示咨询专业人士 |
| BMI <18.5 | 阻断减脂目标 |
| BMI 18.5–20 | 仅允许 GENTLE，提示偏瘦 |
| 目标 BMI <18.5 | 阻断，要求提高目标体重 |
| 目标体重 ≥ 当前体重 | 阻断（本 App 只做减脂） |
| 孕期/哺乳期 | 阻断，提示咨询医生 |
| 有进食障碍史/正在治疗 | 阻断，给求助资源文案 |
| `floor >= TDEE` | 阻断，提示增加活动 |
| 目标热量 < 下限 | 自动抬到下限并提示 |
| 速率 >1% 体重/周 | 自动降档并提示 |

阻断页统一包含：“本 App 不提供医疗建议。如有需要，请咨询医生或注册营养师。”不展示具体疾病建议。

## 10. 算例

### 10.1 算例 A（标准男性）

输入：男，25 岁，175cm，70kg，目标 65kg，MODERATE，STANDARD，无体脂率。

```text
BMR  = 10*70 + 6.25*175 - 5*25 + 5 = 1673.75
TDEE = 1673.75 * 1.55          = 2594.31
deficit = min(500, 648.58, 770) = 500
target  = 2594.31 - 500         = 2094.31
floor   = max(1841.13, 1500)    = 1841.13
target  = 2090（取整到 10）
rate    = (2594.31-2090)*7/7700 = 0.4585 kg/周
protein = round(1.8*70)         = 126 g
fat     = max(round(2090*0.25/9), round(0.6*70)) = max(58, 42) = 58 g
carb    = round((2090 - 504 - 522)/4) = 266 g
fiber   = clamp(round(14*2.09),25,35) = 29 g
三餐 30/40/30 = 627 / 836 / 627
达标周数 = 5 / 0.4585 = 10.9 → 11 周
```

### 10.2 算例 B（触发下限的女性）

输入：女，30 岁，165cm，65kg，目标 58kg，LIGHT，STANDARD。

```text
BMR  = 10*65 + 6.25*165 - 5*30 - 161 = 1370.25
TDEE = 1370.25 * 1.375               = 1884.09
deficit = min(500, 471.02, 500.5)    = 471.02
target  = 1413.07 → floor 1507.28 → 1510
rate    = (1884.09-1510)*7/7700      = 0.3401 kg/周
protein = 117 g
fat     = 42 g
carb    = round((1510 - 468 - 378)/4) = 166 g
fiber   = 25 g
三餐 30/40/30 = 453 / 604 / 453
达标周数 = 7 / 0.3401 = 20.6 → 21 周
提示：已按安全下限调整，实际速率低于标准节奏。
```

### 10.3 算例 C（BMI≥30，用目标体重算蛋白）

输入：男，40 岁，180cm，100kg，目标 90kg，SEDENTARY，STANDARD。

```text
BMI  = 30.86
BMR  = 1000 + 1125 - 200 + 5 = 1930
TDEE = 1930 * 1.2            = 2316
deficit = min(500, 579, 1000) = 500
target  = 1816 → floor max(2123,1500) → 2130
rate    = (2316-2130)*7/7700 = 0.1691 → 0.17 kg/周（很慢）
protein = round(1.8*90) = 162 g
fat     = 59 g
carb    = round((2130 - 648 - 531)/4) = 238 g
fiber   = 30 g
三餐 639 / 852 / 639
建议：优先增加日常活动，而不是继续压低热量。
```

### 10.4 算例 D（体脂率触发 Katch）

输入：男，30 岁，175cm，70kg，体脂 20%，MODERATE，STANDARD。

```text
LBM  = 70*(1-0.20) = 56
BMR  = 370 + 21.6*56 = 1579.6
TDEE = 2448.38
target = 1948.38 → 1950
rate = 0.453 kg/周
protein = 126；fat = 54；carb = 240；fiber = 27
三餐 585 / 780 / 585
```

## 11. 边界与异常

| 场景 | 处理 |
|---|---|
| 用户改体重 | 不自动重算；今日页提示“体重变化较大，可重新计算目标” |
| 用户改活动量/目标 | 保存后确认，重算今天起的目标；历史不变 |
| 目标只差 <1kg | 允许，提示“接近目标，可考虑维持阶段（P1）” |
| 体脂率非法 | 忽略，退回 Mifflin |
| 公制/英制 | 存储公制；输入/展示转换；1 in=2.54cm，1 lb=0.45359237kg |
| 单日体重波动 | 周复盘用 7 天均值；不因单日调整 |
| 时区/跨天 | v1 `day_start_hour=0`；按本地时区；跨时区旅行可能重复/漏一天，P1 处理 |
| 加餐 | 计入总摄入，不分配目标 |
| 酒精 | 正常计入热量；不做特殊建议 |
| 训练日 | 不自动加餐；餐单 `daily_note` 可建议训练日加主食 |
| 数据迁移 | `formula_version` 变更不重算历史；新目标用新版本 |

## 12. 黄金测试表

> 输入均为公制；期望值容差：热量 ±10 kcal，宏量 ±1g，速率 ±0.01。`BLOCK` 表示应阻断。

| ID | 输入 | 期望 |
|---|---|---|
| N-01 | 男 25/175/70，MODERATE，STANDARD，目标 65 | BMR 1674，TDEE 2594，target 2090，rate 0.46，P126/F58/C266/Fib29，餐 627/836/627 |
| N-02 | 女 30/165/65，LIGHT，STANDARD，目标 58 | BMR 1370，TDEE 1884，target 1510，rate 0.34，P117/F42/C166/Fib25，餐 453/604/453 |
| N-03 | 男 40/180/100，SEDENTARY，STANDARD，目标 90 | target 2130，rate 0.17，P162/F59/C238/Fib30 |
| N-04 | 男 30/175/70，体脂 20%，MODERATE，STANDARD | BMR 1580，TDEE 2448，target 1950，P126/F54/C240/Fib27 |
| N-05 | 男 25/175/70，MODERATE，FAST | target 1950（700 被 25% TDEE 夹到 648.58），rate 0.59 |
| N-06 | 女 22/160/45，SEDENTARY | BLOCK（BMI 17.58） |
| N-07 | 男 17/175/70 | BLOCK（年龄） |
| N-08 | 女 30/165/65，孕期 | BLOCK |
| N-09 | 女 70/150/40，SEDENTARY | BLOCK（floor 1200 > TDEE 992） |
| N-10 | 女 25/165/52，SEDENTARY，STANDARD | 拒绝 STANDARD，要求改 GENTLE；GENTLE 下 target 1400，rate 0.11 |
| N-11 | 目标体重 72 > 当前 70 | BLOCK |
| N-12 | 目标体重 50，当前 65，身高 165（目标 BMI 18.37） | BLOCK |
| N-13 | 男 25/175/70，比例 40/40/20 | 餐 836/836/418（最后一项补差） |
| N-14 | 男 25/175/70，比例 50/30/20 | 拒绝（单餐 >45%） |
| N-15 | 5'9"/154lb，男 25，MODERATE，STANDARD | 与 N-01 基本一致（±10 kcal） |
| N-16 | 周调整 -100，其余同 N-01 | target 1990，宏量重算，floor 仍 1841 |
| N-17 | 周调整 +300，其余同 N-02 | target 1810（不超过 TDEE 1884），rate 0.07 |
| N-18 | 体脂率 70%（非法） | 忽略体脂，退回 Mifflin |
| N-19 | 加餐 200 kcal，三餐目标不变 | 当日剩余减少 200；三餐目标不重分配 |
| N-20 | 公式版本升级 | 历史 `daily_target` 不变；新日期用新版本 |

## 13. 测试实现建议

- `NutritionCalculator` 纯函数：输入 `ProfileSnapshot`，输出 `TargetResult`（含 warning list）。
- 边界用 `BigDecimal` 还是 `Double`？用 `Double` + 明确 `roundToInt`；测试用容差，不做字符串比较。
- `roundTo10(x) = ((x + 5) / 10).toInt() * 10`（正数）；注意 Kotlin `roundToInt` 的 .5 行为。
- `ceilTo10(x) = ceil(x / 10.0).toInt() * 10`；用于“取整后不能低于 floor”的修正。
- 断言 warning code，而不是文案；文案在 UI 层。
- 所有阻断返回 `BlockReason` 枚举，便于 UI 与测试复用。

## 14. 未来（P2）

- 自适应 TDEE：用 14–28 天摄入与体重变化反推，作为“参考值”展示，不自动改目标。
- 训练日碳水循环、蛋白质分配优化。
- 生理周期体重噪声处理。
- 维持期（当前产品范围外）。

## 15. 参考

- [Photograph-Based AI Features in Calorie-Tracking Apps Underestimate Energy Content of Meals](https://www.sciencedirect.com/science/article/pii/S2475299126011030)：照片估热量普遍偏低的依据之一，产品因此采用区间/置信度/可修正设计。
