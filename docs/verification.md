# v0.17.5 的构建验证

验证日期：2026-12-24。对象：`0.17.5`（`versionCode 48`）源代码与随交付
保存的签名 release 资产。

## 环境与范围

- 通用 x86_64 Windows 开发机；JDK 17.0.13；Gradle 8.11.1（与 wrapper 一致）；
  AGP 8.10.1；Kotlin 2.0.21；Android SDK Platform 36 / Build-Tools 35.0.0。
- 在独立的 ASCII 路径副本上运行
  `testDebugUnitTest lintDebug lintRelease assembleRelease`。
- 这是项目自检记录，不是第三方审计、应用商店审核或所有设备兼容性结论。

## 构建结果

| 检查 | 结果 |
|---|---|
| JVM 单元测试 | 32 个测试套件，202 个测试，202 通过；0 失败、0 错误、0 跳过 |
| lintDebug / lintRelease | 各 0 errors、18 warnings；任务成功 |
| assembleRelease | 成功；未签名 APK 为 24,721,698 字节 |
| 发布成品 | `HEARt-0.17.5-release.apk`，24,806,273 字节；SHA-256 `78677D7A3D09DE7186F434F62D9B12475DC89F0718A3861467302841DB0943A6` |

lint 的 18 个 warning 包括 `UseKtx`、`InlinedApi`、`OldTargetApi`、
`UnusedAttribute`、`WakelockTimeout` 与 `ObsoleteSdkInt`，不是“零警告”。
Release 使用 Android Build-Tools 的 `zipalign` 与 `apksigner`：RSA 4096、
APK Signature Scheme v3、证书 SHA-256
`D70D4921B9A773340F7985F196365F9681E91159A3647D48DD67C67D779678D8`；
`apksigner verify` 与 `zipalign -c 4` 均通过。`aapt dump badging` 显示
`com.tingke.listening`、versionCode 48、versionName 0.17.5、minSdk 31、
targetSdk 35；Manifest 仍是 7 个显式权限，没有 `INTERNET`、`RECORD_AUDIO`
或可调试标记。

签名 release 资产单独作为发行附件保存；仓库提交的源代码、文档和截图
不包含 APK、私钥或密码。

## 界面与设备证据

- 同名版本调试构建已安装于 Xiaomi MIX 2（Android 15、1080×2160）；
  `screenshots/verification-v0.17.5/` 记录中英文 Today、Material You 深色
  Calendar/Appearance 的画面检查；本仓库 `docs/images/en/` 使用的四张
  English 图来自该证据，截图保留系统栏，未改文字。
- Release 与调试包使用不同签名；本次没有卸载/清空设备上的调试安装去强装
  release，以免破坏原有记录。签名 release 用 SDK 工具验证，UI 截图来自
  相同 v0.17.5 源码的设备构建。
- 本次没有在真机上重新走完通知提升、蓝牙/有线/USB 路由、通话、OEM
  省电、多日运行或真实校准试听的主观流程；也不能把 JVM 策略测试的通过
  等同于这些系统行为已通过。
- 没有自动化 Compose UI/仪器测试；32 个测试套件均为纯 JVM 测试。

提交 bug 或 pull request 时，请写清实际运行的检查、结果和观察过的设备
系统行为，不要只凭单测推断 OEM 实际表现。
