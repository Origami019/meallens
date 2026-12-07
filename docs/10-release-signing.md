# Release 签名与发布

## 本机签名材料

- Keystore：`%USERPROFILE%\.meallens-release\meallens-release.jks`
- 加密备份：`D:\MealLens-release-backup\meallens-release.jks`
- alias：`meallens`
- 证书 SHA-256：`32e7e910318825341040538e8d31fb500237a2d8c49cd3a703ae32da03c48639`
- 证书指纹用于确认“所有 Release 都是同一把钥匙”。密码只保存在本机
  `credentials.txt`/密码管理器，**不要提交仓库、不要贴到 Issue**。

`keystore.properties` 在仓库根目录，已被 `.gitignore` 忽略：

```properties
storeFile=C:/Users/Origami019/.meallens-release/meallens-release.jks
storePassword=...
keyAlias=meallens
keyPassword=...
```

丢失 keystore 或密码后，已安装用户无法覆盖升级，只能卸载重装（数据丢失）。
至少保留两份离线备份，并把密码存入密码管理器。

## 本地构建

```powershell
.\gradlew.bat :app:assembleRelease
```

产物：`app/build/outputs/apk/release/app-release.apk`。

```powershell
C:\Android\Sdk\build-tools\36.0.0\apksigner.bat verify --print-certs `
  app\build\outputs\apk\release\app-release.apk
```

Debug 与 Release 签名不同；从 Debug 切 Release 必须卸载旧版，旧数据会丢失。

## GitHub Actions 发布

`.github/workflows/release.yml` 在推送 `v*` tag 时：

1. 从四个 secrets 还原 keystore；
2. 跑 lint、单测、JaCoCo 验证、`assembleRelease`；
3. `apksigner verify` 并生成 `app-release.apk.sha256`；
4. 上传 artifact，并用 `softprops/action-gh-release@v2` 发布 GitHub Release。

Secrets：

- `RELEASE_KEYSTORE_BASE64`
- `RELEASE_STORE_PASSWORD`
- `RELEASE_KEY_ALIAS`
- `RELEASE_KEY_PASSWORD`

发布：

```powershell
git tag -a v0.1.0 -m "MealLens v0.1.0"
git push origin v0.1.0
```

Release 页面：<https://github.com/Origami019/meallens/releases/tag/v0.1.0>

Obtainium 选择 GitHub Releases，使用同一签名即可覆盖更新。

## 版本号

- `versionCode` 每次发布递增，不能回退；
- `versionName` 与 tag 对应（如 `0.1.0`）；
- 当前首版 `versionCode 1` / `versionName 0.1.0`。

## 已知限制

- 首版因 AGP 9 + Kotlin 2.2 的 R8 `IllegalAccessError` 暂时关闭 release
  `optimization`；APK 未压缩，后续补 keep rule 并验证后再开启。
- Release workflow 使用 JDK 25 与 Android SDK 预装环境；compileSdk 37 由 Gradle 解析。
- API Key 不入备份；用户需在新安装后重新配置 Qwen/DeepSeek。
