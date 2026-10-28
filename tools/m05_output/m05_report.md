# MealLens M0.5 实测报告

- 时间：2026-10-24 15:33:05
- PowerShell：5.1.26100.9711
- 图片：C:\Users\Origami019\Downloads\1792826175814.jpg（4.04 MB）
- 输出目录：C:\Users\Origami019\Documents\deepseek-harness\default-workspace\tools\m05_output

## 汇总

| Provider | Role | Model | OK | HTTP | 延迟ms | 输入tokens | 输出tokens | 备注 |
|---|---|---|---|---|---|---|---|---|
| DeepSeek | text | deepseek-v4.1-flash-1017 | False | 400 | 396 |  |  |  |
| DeepSeek | image | deepseek-v4.1-flash-1017 | False |  | 0 |  |  |  |
| DeepSeek | plan | deepseek-v4.1-flash-1017 | False |  | 0 |  |  |  |
| Qwen | text | qwen3-omni-flash | True | 200 | 518 | 10 | 1 |  |
| Qwen | image | qwen3-omni-flash | True | 200 | 2015 | 1249 | 3 |  |
| Qwen | plan | qwen3-omni-flash | True | 200 | 14454 | 244 | 1048 | JSON raw=True; extracted=False; meals=3; options=2,2,2 |

## 明细

### DeepSeek · text

- OK：False / HTTP：400 / 模型：deepseek-v4.1-flash-1017
- 延迟：396 ms / tokens： → 
- 错误：{"error":{"message":"The supported API model names are deepseek-flash, deepseek-v4-pro, but you passed deepseek-v4.1-flash-1017. (request_id: 48e814a4-8b70-4af6-8ee6-3d67c399f6d8)","type":"invalid_request_error","param":null,"code":"invalid_request_error"}}

### DeepSeek · image

- OK：False / HTTP： / 模型：deepseek-v4.1-flash-1017
- 延迟：0 ms / tokens： → 
- 错误：SKIPPED: 文字测试未通过

### DeepSeek · plan

- OK：False / HTTP： / 模型：deepseek-v4.1-flash-1017
- 延迟：0 ms / tokens： → 
- 错误：SKIPPED: 文字测试未通过

### Qwen · text

- OK：True / HTTP：200 / 模型：qwen3-omni-flash
- 延迟：518 ms / tokens：10 → 1
- 回复预览：

```text
OK
```

### Qwen · image

- OK：True / HTTP：200 / 模型：qwen3-omni-flash
- 延迟：2015 ms / tokens：1249 → 3
- 回复预览：

```text
åç§é¥­
```

### Qwen · plan

- OK：True / HTTP：200 / 模型：qwen3-omni-flash
- 延迟：14454 ms / tokens：244 → 1048
- 备注：JSON raw=True; extracted=False; meals=3; options=2,2,2
- 回复预览：

```text
{"meals":[{"type":"breakfast","options":[{"title":"çéº¦èç½ç¢","kcal":610,"protein_g":43,"fat_g":12,"carb_g":95,"prep_min":15,"ingredients":[{"name":"çéº¦ç","grams":60},{"name":"è±èçå¥¶","grams":250},{"name":"é¸¡è","grams":50},{"name":"èè","grams":80},{"name":"æä»","grams":15}],"steps":["å°çéº¦çä¸çå¥¶æ··åï¼å¾®æ³¢å ç­2åéã","ææ£é¸¡èï¼çæè·åèã","å°èèåæä»éºå¨çéº¦ä¸ã"],"why":"é«èç½ãä½èãå¯å«çº¤ç»´ï¼ç¬¦åç®æ ç­éåè¥å»éæ±ï¼é¿å¼è±çåé¦èã"},{"title":"å¨éº¦åå¸éçæ²¹æé¸¡è","kcal":640,"protein_g":41,"fat_g":22,"carb_g":75,"prep_min":10,"ingredients":[{"name":"å¨éº¦åå¸","grams":80},{"name":"çæ²¹æ","grams":80},{"name":"é¸¡è","grams":50},{"name":"æ©æ¦æ²¹","grams":5}],"ste...
```
