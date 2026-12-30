# v0.17.7 的构建验证

验证日期：2026-12-30。对象：`0.17.7`（`versionCode 50`）源代码与随交付的
`HEARt-0.17.7-release.apk`。

## 验证环境

- JDK 17（工作区固定 Zulu 17.0.13）
- Android SDK：compileSdk 36、build-tools 35.0.0、platform-tools
- 本地构建命令：`gradle -p tingke-open-source testDebugUnitTest lintDebug
  lintRelease assembleRelease`
- 签名脚本：`scripts/sign-release.ps1`（使用仓库外 `release-signing/`，密码
  仅通过进程内密码文件/环境变量传入，不出现在命令行）

## 自动化与构建结果

| 项目 | 结果 |
|---|---|
| JVM 单元测试 | **40 个测试类、242 项，0 failures / 0 errors** |
| debug lint | **0 errors / 18 warnings** |
| release lint | **0 errors / 18 warnings** |
| `assembleDebug` / `assembleDebugAndroidTest` | 成功 |
| `assembleRelease` | 成功（未签名产物，随后签名） |
| `apksigner verify --print-certs` | 成功，v1/v2/v3，RSA 4096 |
| `zipalign -c 4` | 成功 |

JVM 测试覆盖：持久化故障注入（暂存/备份提升/主文件提升/清理暂存）、状态恢复
（primary/backup/rollback、畸形 sessions、遗留 null 字段、损坏副本清理）、
保存调度与重试、单调时间边界（时钟回退/异常间隔/时区/夏令时）、音频路由
分类、回调注册幂等、服务恢复策略，以及新增诊断日志的本地写入、清理与上限。

## 发布成品

| 项目 | 值 |
|---|---|
| 文件 | `HEARt-0.17.7-release.apk` |
| 大小 | 24,855,425 字节 |
| SHA-256 | `8FC4C3BBEE2FBA3FBAA5492EB858AB5B2EE60DF5A4304177E312D8D9AE909D92` |
| 包名 | `com.tingke.listening` |
| versionName / versionCode | `0.17.7` / `50` |
| minSdk / targetSdk | 31 / 35 |
| 签名证书 SHA-256 | `D70D4921B9A773340F7985F196365F9681E91159A3647D48DD67C67D779678D8` |
| 证书主题 | `CN=Tingke Android Release, OU=Tingke, O=Tingke, C=CN` |
| 签名 | RSA 4096，APK Signature Scheme v1/v2/v3 |

没有新增或修改权限；Manifest 不请求 `INTERNET` 或 `RECORD_AUDIO`。包名与
v0.17.5/v0.17.6 的发布签名一致，因此官方 v0.17.6 签名包可正常升级。

## 代码集成与 CI

- PR #14（状态写入故障注入与单调时间边界）已合并到 `main`。
- PR #15（服务生命周期/音频路由加固）的 CI 原失败原因是 `android-emulator-runner`
  多行 `script` 的 `|| { ... }` 被拆开；修复为单行 shell 命令后重新运行。
- 最终 `main` 的 Android CI 结果与触发的 Release 链接填写在
  [发布说明](releases/v0.17.7.md) 与 GitHub Release 页面中。

## 真机验证（OPPO Find X8 Pro）

设备：OPPO Find X8 Pro（型号 PKC110，Android 17 / API 37，ColorOS 17.0.1.200）。
使用与最终功能代码等价的 debug 构建（安装时 versionCode 49；最终发布提升到 50）。

- 在既有 v0.17.4 debug 安装上覆盖安装，数据保留：135 段记录、7 条听后感、
  0 次空拍、1 条音量校准；`statsPaused=false`、`trackingEnabled=true`、
  zh-CN、MONET/Light。
- 通过 `am instrument` 运行 `TrackingServiceLifecycleTest`：**3 / 3 通过**
  （延迟系统恢复不清手动暂停、AudioManager 回调重复注册、显式暂停保留单会话
  不变量）。
- 本地诊断日志：设置 → 耳机与后台可看到“诊断日志”卡片与“导出诊断日志”；在
  系统文件选择器中实际导出 `tingke-diagnostics-*.txt`，报告含权限/电池优化/
  后台受限/跟踪状态与事件日志；`files/diagnostics.log` 实测持续写入
  `process_start`、服务生命周期、状态迁移、音频回调等事件。
- 服务拒绝命令（例如手动暂停时收到 SYSTEM_RESUME）现在先调用
  `startForeground()` 满足 Android 12+ 前台服务启动合同，再移除通知并停止；
  修复了 API 33 模拟器 instrumentation 中出现的
  `ForegroundServiceDidNotStartInTimeException`。
- 短时后台探测：启动跟踪 → Home → 熄屏 90 秒，进程 PID 与前台服务通知仍在。
  **未复现** issue #20 的长时后台终止，因此不据此关闭该问题。

## 未覆盖边界

- 未对正式签名的 release APK 做真机安装（设备上已有 debug 签名安装，签名不同
  不能覆盖）；release 仅做签名、对齐、版本和静态核对。官方 v0.17.6 到 v0.17.7
  的升级链以相同证书保证。
- 未覆盖实体蓝牙/有线/USB 音频路由全组合、通话/语音通信、ColorOS 长时间
  待机/最近任务清除/重启路径与断电场景。
- 诊断日志是应用层事件日志，不抓取系统 logcat；不记录音频、通知内容、耳机
  名称/地址或收听记录。
- 界面截图仍为正常状态历史截图；诊断日志卡片已在 OPPO 实机查看并截图留档于
  工作区（不随仓库发布）。
