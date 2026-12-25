# 听刻 · HEARt

听刻是一个**本地优先**的 Android 耳机聆听习惯工具：用系统公开能力估算
耳机播放时长，帮你看清一天和一周的聆听节奏，并可选地提醒你留出 30 秒
空拍。它不录音、不联网、没有账号，也不把估算包装成声学测量或医疗诊断。

> 当前版本 **0.17.5**，适配 Android 12 及以上。界面支持简体中文与英文。
> 可复现的是源代码和测试；签名密钥与 APK 二进制不提交到仓库。

## 界面预览 · English

| Today · light | Calendar · Material You dark |
|:---:|:---:|
| [![English Today screen in light theme](docs/images/en/today-light.png)](docs/images/en/today-light.png) | [![English Calendar screen in Material You dark theme](docs/images/en/calendar-dark-material-you.png)](docs/images/en/calendar-dark-material-you.png) |
| **Today · Material You dark** | **Appearance & display · Material You dark** |
| [![English Today screen in Material You dark theme](docs/images/en/today-dark-material-you.png)](docs/images/en/today-dark-material-you.png) | [![English appearance settings in Material You dark theme](docs/images/en/appearance-dark-material-you.png)](docs/images/en/appearance-dark-material-you.png) |

以上为 **v0.17.5（versionCode 48）** 在 Xiaomi MIX 2 / Android 15 上的真实
英文界面截图：浅色 Today 使用固定青绿，其余三张是 Material You + Dark。
截图保留了设备系统栏；示例中的数值来自测试机当时的估算记录，不代表每个人
的用量。截图验证的范围只是画面与可见文案，不等于所有通知、音频路由或 OEM
流程都在该设备上通过。

## 它做什么

- **今日**：一个主数字——“估算耳机播放时长”；可展开查看
  听后感、交谈当量、估算声压级和声暴露等试验数据。
- **日历**：按月回看软件估算记录，查看某天的会话、覆盖时段和自报空拍。
- **每周信件**：最近 7 天概览、自设时间预算、可选本地提醒、纯文本分享。
- **聆听提醒**：默认关闭；开启后可提供暂停后的 30 秒空拍邀请、连续聆听
  阈值提醒，以及“先准备、暂停后开始”的空拍流程。
- **音量校准（试验）**：通过对话参考语音或 1 kHz 试听，为不同耳机保存
  主观锚点档案；结果按设备分组，不含蓝牙地址。
- **数据控制**：本地 JSON 导出/导入、清空、单段主动修正；关闭系统云备份。
- **可访问性与外观**：48 dp 主要触控区、TalkBack 语义、浅/深色主题与
  固定/莫奈/自定义重点色。

## 明确边界

> 听刻只做估算，不是实际佩戴检测、声级计、声剂量计、听力检测或医疗
> 器械。系统媒体音量档位不是耳内声压；“交谈当量”、听后感区间和估算
> dB 都是试验性工程指标，不构成安全阈值、诊断或医疗建议。

当前快照已通过 JVM 单测、debug/release 构建与 lint；本仓库不包含签名密钥。
若耳部出现不适，请停止聆听并咨询合适的专业人员。

更多细节见 [项目边界](THE_FIRST_DAY.md)、
[估算方法与边界](docs/estimation-boundaries.md) 和
[音量校准说明](docs/calibration.md)。

## 权限与隐私

核心设计是 **默认不联网、数据留在本机**。Manifest 不申请 `INTERNET`、
`RECORD_AUDIO`、位置或使用情况访问权限；应用只使用 7 个公开权限：

| 权限 | 用途 |
|---|---|
| `FOREGROUND_SERVICE`、`FOREGROUND_SERVICE_SPECIAL_USE` | 可见的持续计时通知与前台服务 |
| `POST_NOTIFICATIONS` | 常驻统计状态、提醒与空拍通知 |
| `RECEIVE_BOOT_COMPLETED` | 可选的自动恢复统计、重排本地提醒 |
| `BLUETOOTH_CONNECT` | 仅在开启“记录耳机名称”时读取已连接设备的产品名；不配对、不扫描，不保存地址 |
| `POST_PROMOTED_NOTIFICATIONS` | Android 16+ 上请求系统实时更新；是否展示由系统决定 |
| `WAKE_LOCK` | 仅在实际累计聆听时维持必要的屏幕关闭计时 |

详见 [权限与隐私](docs/privacy-and-permissions.md)。卸载前请自行导出需要
保留的数据；导出文件可能包含你主动记录的耳机名称和听后感，请妥善保管。

## 构建

需要 **JDK 17**、**Android SDK Platform 36**（以及可用的 Android SDK
Build-Tools），并确保 `ANDROID_HOME` 或 `ANDROID_SDK_ROOT` 指向 SDK。

```bash
# macOS / Linux
./gradlew testDebugUnitTest
./gradlew assembleDebug
./gradlew lintDebug
```

```powershell
# Windows PowerShell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug
.\gradlew.bat lintDebug
```

调试 APK 输出在 `app/build/outputs/apk/debug/`。发布构建使用
`./gradlew assembleRelease`，Gradle 会输出未签名的 release APK；请使用
Android SDK 的 `zipalign` 与 `apksigner` 和**你自己的**发布密钥签名。
不要把调试密钥或签名密钥提交到仓库。首次构建需要联网下载 Gradle 与
Maven 依赖；应用运行时不需要联网。仓库的 Gradle wrapper 指向腾讯云镜像，
`settings.gradle.kts` 依次配置阿里云镜像和官方仓库。没有随仓库提供
`local.properties`、签名密钥或 CI 密钥。

## 测试

当前快照包含 **32 个纯 JVM 测试类、202 个测试方法**，覆盖估算状态机、
提醒/空拍/暂停策略、时长与音量数学、校准校验、JSON 导入导出、统计、
保留期、文案与国际化和主题约束。测试不依赖模拟器；通知提升、真实音频
路由、OEM 行为与完整用户流程需要在设备上验证，不能由单元测试替代。

```bash
./gradlew testDebugUnitTest
```

## 项目结构

```text
app/src/main/java/com/tingke/listening/
├── audio/     校准参考语音播放、1 kHz 试听与防计入闸门
├── data/      模型、状态机、估算、存储、导出、提醒与国际化的纯逻辑
├── service/   前台计时服务、通知、耳机连接提示、本地周信提醒
├── ui/        Compose 页面、组件、主题与可访问性
├── MainActivity.kt
└── TingkeApplication.kt
```

```mermaid
flowchart LR
    Sys["Android 音频/通知/闹钟 API"] --> Svc["TrackingService\n计时与状态机"]
    Svc --> Store["TingkeStore\n单一状态仓库"]
    Store --> Data["私有 JSON\n原子替换 + 备份"]
    Store --> UI["Compose 界面\n今天 / 日历 / 设置"]
    UI --> Codec["ExportCodec\n本地 JSON 导出/导入"]
    Alarm["AlarmManager / 广播"] --> Svc
    UI --> Voice["校准语音与试听\n防计入闸门"]
```

更细的职责划分见 [架构说明](docs/architecture.md)。

## 文档

- [项目状态与边界](THE_FIRST_DAY.md)
- [架构说明](docs/architecture.md)
- [权限与隐私](docs/privacy-and-permissions.md)
- [估算方法与边界](docs/estimation-boundaries.md)
- [音量校准说明](docs/calibration.md)
- [数据格式与迁移](docs/data-format.md)
- [v0.17.5 的构建验证](docs/verification.md)
- [v0.17.5 发布说明](docs/releases/v0.17.5.md)
- [第三方组件与素材许可](THIRD_PARTY_NOTICES.md)
- [贡献指南](CONTRIBUTING.md) · [安全披露](SECURITY.md)
- [更新记录](CHANGELOG.md)

## 许可与来源

原创代码与项目文档采用 [Apache License 2.0](LICENSE)，版权署名见
[NOTICE](NOTICE)：`Copyright 2026 @Billwu18`。导出的二进制与再分发版本
须保留 LICENSE、NOTICE，并遵守 Apache-2.0 第 4 条与第三方许可。

AndroidX、Compose、Material Components、Material Icons、测试库以及内置
参考语音有不同的来源和许可；详见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。
Apache-2.0 不授予“听刻 / HEARt”商标权。

---

**English in brief.** HEARt is a local-first Android hearing-habit tool
that estimates headphone playback time using public system APIs. It does
not record audio, use the network, or make medical claims. The code is
available under Apache-2.0, subject to the third-party notices.
