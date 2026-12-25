# 第三方组件与素材许可

本文件随仓库提供，用于保留并说明第三方许可与归属。它不是完整依赖
BOM；发布 APK/AAB 时请从实际依赖树与打包产物再核对一次，并把本文件
及 `LICENSE`、`NOTICE` 一并交付。

## 1. 项目代码与文档

原创 Kotlin 应用代码、资源中自行设计的仪表/表盘叠加图形、测试与本项目
文档由 `@Billwu18` 享有著作权人依法享有的权利，并按 Apache License 2.0
提供。这里使用项目维护者在 GitHub 上的署名 `@Billwu18` 作为版权人标识。

## 2. Android 构建与运行依赖

以下依赖通过 Gradle 声明；它们不因本仓库的 Apache-2.0 声明而改变许可。

| 组件 | 快照中的版本 | 用途 | 许可 |
|---|---:|---|---|
| Android Gradle Plugin | 8.10.1 | 构建 | Apache-2.0 |
| Kotlin Gradle Plugin / Compose 编译器插件 | 2.0.21 | 构建 | Apache-2.0 |
| Gradle Wrapper | 8.11.1 | 构建 | Apache-2.0 |
| AndroidX Core KTX | 1.17.0 | 运行 | Apache-2.0 |
| AndroidX Activity Compose | 1.9.2 | 运行 | Apache-2.0 |
| AndroidX Lifecycle Runtime Compose | 2.8.6 | 运行 | Apache-2.0 |
| Jetpack Compose BOM / UI / Graphics / Tooling Preview | 2024.09.03 | 运行/调试 | Apache-2.0 |
| Compose Material 3 / Material Icons Core | 随 Compose BOM | 运行 | Apache-2.0 |
| Google Material Components | 1.12.0 | 运行（颜色工具） | Apache-2.0 |
| JUnit | 4.13.2 | 测试 | Eclipse Public License 1.0 |
| org.json | 20240303 | 测试 | JSON License（含 “The Software shall be used for Good, not Evil” 条款） |
| AndroidX Test / Espresso / Compose UI Test | 快照声明版本 | 插桩测试预留 | Apache-2.0 |

项目使用的 AndroidX/Compose/Material 依赖通常会带入其他 Apache-2.0
组件；实际发布时请保留对应版权声明，并从构建产物核对完整清单。各项目
的源码与许可入口：

- AndroidX：<https://github.com/androidx/androidx>
- Kotlin：<https://github.com/JetBrains/kotlin>
- Gradle：<https://github.com/gradle/gradle>
- Google Material Components for Android：<https://github.com/material-components/material-components-android>
- JUnit 4：<https://github.com/junit-team/junit4>

`app/build.gradle.kts` 中 `androidTestImplementation` 声明的测试库不随
生产 APK 打包；`org.json` 也仅出现在 JVM 测试配置中。

## 3. 图标、矢量路径与参考语音

### Material Icons

`ic_headphones`、应用图标中的基础耳机路径，以及部分通用图标路径源自
Google Material Icons；项目在此之上自行增加了五刻度、长短指针与轴心
等表盘叠加。Material Icons 通过 Apache-2.0 提供，版权归 Google LLC
及其贡献者。许可与来源：
<https://github.com/google/material-design-icons/blob/master/LICENSE>。

### Piper 参考语音（仅生成期工具）

内置 `res/raw/calibration_reference_zh.wav` 与 `calibration_reference_en.wav`
由开发期的 Piper 1.9.2 离线合成；**Piper 引擎与其模型权重不在本仓库，
也不打入 APK**。生成时使用：

- `zh_CN-chaowen-medium`：模型卡标注数据集
  `OHF-Voice/voice-datasets`，License: CC0。
  模型卡：<https://hf-mirror.com/rhasspy/piper-voices/raw/main/zh/zh_CN/chaowen/medium/MODEL_CARD>
- `en_US-kristin-medium`：模型卡标注数据集来源
  `librivox.org`，License: public domain。
  模型卡：<https://hf-mirror.com/rhasspy/piper-voices/raw/main/en/en_US/kristin/medium/MODEL_CARD>
- Piper 1.9.2（生成期工具）：包元数据标注 GPL-3.0-or-later，仅在离线
  素材生成阶段使用；若重新生成或分发 Piper 本身，需另行遵守其许可。

两段 WAV 是工具生成的固定参考语料（“今天天气真好，我们出去走走吧。
你想去哪里？”及对应英文句），不是从第三方录音专辑中截取的歌曲。
模型卡标注不等同于对所有法域的最终法律判断；若维护者拟商业化分发，
应向上游或专业顾问确认生成音频的再分发条件，并以更新后的 NOTICE 为准。
目前没有证据表明这两段合成音频由本项目版权人独立创作，因此不把它们
宣称为项目原创作品。

## 4. 未随仓库分发的材料

以下内容存在于开发工作区，但不在开源包中，也不属于本仓库授权范围：

- 真实设备截图、使用会话导出、设备名称、校准数据或任何用户记录；
- 调试 APK/AAB、发布归档、签名文件、构建缓存、设备序列号、崩溃日志；
- 研究笔记、申请材料、调研报告、团队讨论与内部校验日志；
- Piper 模型、Python 环境、第三方论文或网页全文。

如未来加入引用、截图或第三方音频，须在引入的同一变更中补充精确来源、
许可与所需署名。
