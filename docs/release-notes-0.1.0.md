# 轻刻 MealLens v0.1.0

首个可安装的 Release 版本，面向 Android 8.0（API 26）及以上。

## 包含功能

- 减脂档案与真实热量目标：Mifflin/Katch、活动量、节奏、安全下限、三餐分配。
- 拍照识别：本地压缩/去 EXIF 后调用自己的 Qwen 密钥；可编辑菜名、分项和克数，保存到今日。
- 三餐规划：本地示例或 DeepSeek/Qwen 生成，每天三套目标、每餐两套方案；可换一换、看食材、采纳。
- 手动记录、历史月历、体重记录、7/30/90 天趋势、周复盘。
- 可选 WebDAV 加密同步；API Key 仅保存在本机 Android Keystore。
- 本版本签名使用 MealLens 专用 release key，后续版本必须使用同一把 key 才能覆盖升级。

## 安装

下载 `app-release.apk` 并安装；首次打开需阅读使用前说明。与 Debug 版签名不同，安装 Release 前需要卸载旧的 Debug 版，旧 Debug 数据会丢失。

## 说明

- 热量和营养数据为估算值，不构成医疗或营养建议；18 岁以下、孕期/哺乳期、有进食障碍史或 BMI 低于 18.5 的情况请先咨询专业人士。
- WebDAV 地址要求 HTTPS；Qwen/DeepSeek API Key 由用户自行配置，费用由用户承担。
- 同步默认只补缺失记录，不删除本地数据；远端数据不包含 API Key、AI 调用历史或 WebDAV 密码。

## 构建

- `versionCode 1` / `versionName 0.1.0`
- 发布标签：`v0.1.0`
- APK 由 `.github/workflows/release.yml` 在 tag 推送时构建，并附带 SHA-256 校验文件。
