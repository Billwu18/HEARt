# v0.17.6 的构建验证

验证日期：2026-12-29。对象：`0.17.6`（`versionCode 49`）源代码与随交付
保存的签名 release 资产。

## 环境与范围

- 通用 x86_64 Windows 开发机；JDK 17.0.13；Gradle 8.11.1；AGP 8.10.1；
  Kotlin 2.0.21；Android SDK Platform 36 / Build-Tools 35.0.0。
- 在仓库根目录运行
  `testDebugUnitTest lintDebug lintRelease assembleRelease`。
- 这是项目自检记录，不是第三方审计、应用商店审核或所有设备兼容性结论。

## 构建结果

| 检查 | 结果 |
|---|---|
| JVM 单元测试 | 34 个测试套件，216 个测试，216 通过；0 失败、0 错误、0 跳过 |
| lintDebug / lintRelease | 各 0 errors、18 warnings；任务成功 |
| assembleRelease | 成功；未签名 APK 为 24,738,082 字节 |
| 发布成品 | `HEARt-0.17.6-release.apk`，24,822,657 字节；SHA-256 `0D8DABD2F99816D3EF02E34FF6BF07E2A664A53C4728F75C150655D3C73004B5` |

新增测试覆盖了保存调度器的失败保留与重试、失败/成功写入期间到达的新快照，
以及 primary、backup、rollback 的恢复路径。`StateJson` 还覆盖了错误类型的
`sessions` 字段与旧版缺失/null 字段的兼容。

lint 的 18 个 warning 主要是 `UseKtx`、`InlinedApi`、`OldTargetApi`、
`UnusedAttribute`、`WakelockTimeout` 与 `ObsoleteSdkInt`，不是“零警告”。
Release 使用 Android Build-Tools 的 `zipalign` 与 `apksigner`：RSA 4096、
APK Signature Scheme v3、证书 SHA-256
`D70D4921B9A773340F7985F196365F9681E91159A3647D48DD67C67D779678D8`；
`apksigner verify` 与 `zipalign -c 4` 均通过。`aapt dump badging` 显示
`com.tingke.listening`、versionCode 49、versionName 0.17.6、minSdk 31、
targetSdk 35；Manifest 仍是 7 个显式权限，没有 `INTERNET`、`RECORD_AUDIO`
或可调试标记（另有 AndroidX 自动生成的 `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`）。

签名 release 资产单独作为发行附件保存；仓库提交的源代码、文档和截图
不包含 APK、私钥或密码。

## 设备与异常路径范围

- v0.17.6 的正常界面与 v0.17.5 基本一致；仓库的四张英文截图来自
  v0.17.5 设备构建。本次新增的保存失败横幅、重试按钮的 TalkBack 播报、
  进程被杀后的真机恢复、断电/文件系统异常，没有在真机上验收。
- 本次没有在真机上重新走完通知提升、蓝牙/有线/USB 路由、通话、OEM
  省电、多日运行或真实校准试听；JVM 策略测试不能被等同于这些系统行为已通过。
- 没有自动化 Compose UI/仪器测试；34 个测试类均为纯 JVM 测试。

提交 bug 或 pull request 时，请写清实际运行的检查、结果和观察过的设备
系统行为，不要只凭单测推断 OEM 实际表现。
