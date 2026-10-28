# MealLens M0.5 实测报告

- 时间：2026-10-24 15:43:48
- PowerShell：5.1.26100.9711
- 图片：C:\Users\Origami019\Downloads\1792826175814.jpg（4.04 MB）
- 输出目录：C:\Users\Origami019\Documents\deepseek-harness\default-workspace\tools\m05_output

## 汇总

| Provider | Role | Model | OK | HTTP | 延迟ms | 输入tokens | 输出tokens | 备注 |
|---|---|---|---|---|---|---|---|---|
| DeepSeek | text | deepseek-flash | True | 200 | 8378 | 32 | 5 |  |
| DeepSeek | image | deepseek-flash | True | 200 | 4412 | 1049 | 30 |  |
| DeepSeek | plan | deepseek-flash | True | 200 | 13301 | 252 | 2001 | JSON raw=False; extracted=False; meals=0; options= |

## 明细

### DeepSeek · text

- OK：True / HTTP：200 / 模型：deepseek-flash
- 延迟：8378 ms / tokens：32 → 5

### DeepSeek · image

- OK：True / HTTP：200 / 模型：deepseek-flash
- 延迟：4412 ms / tokens：1049 → 30

### DeepSeek · plan

- OK：True / HTTP：200 / 模型：deepseek-flash
- 延迟：13301 ms / tokens：252 → 2001
- 备注：JSON raw=False; extracted=False; meals=0; options=
