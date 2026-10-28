# M0.5 测试输出说明

最终有效结果是：

- [m05_report_deepseek_probe.md](m05_report_deepseek_probe.md)
- [probe-plan.json](probe-plan.json)（DeepSeek 最终三餐 JSON）
- [probe-flash-thinking-disabled.raw.json](probe-flash-thinking-disabled.raw.json)（原始响应）

前两次是失败尝试，仅作历史：

- `m05_report.md`：第一次，DeepSeek 用了旧模型 ID `deepseek-v4.1-flash-1017`，返回 400；Qwen 三项通过，但 PowerShell 5.1 把 UTF-8 响应解码坏了。
- `m05_report_deepseek.md`：第二次，DeepSeek 未关闭思考模式，HTTP 200 但 `content` 为空、输出 tokens 打满。

结论与文档回填见：

- [../../docs/04-ai-integration.md](../../docs/04-ai-integration.md) §14
- [../../docs/08-quality-and-risks.md](../../docs/08-quality-and-risks.md) §6.4

> 所有报告都不包含 API Key。
