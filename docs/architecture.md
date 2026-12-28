# 架构说明

## 1. 设计目标

听刻把“读取系统状态并做出可解释估算”与“保存用户数据、展示与提醒”
分开。大多数规则是 Kotlin 纯函数或对象，不依赖 Android 框架，因而能用
JVM 测试覆盖边界；Service 只负责时间推进、系统 API 和通知编排。

```mermaid
flowchart TB
    subgraph System[Android 系统]
        AM[AudioManager / 音频设备与音量]
        NM[NotificationManager]
        AL[AlarmManager / 广播]
    end
    subgraph App[应用进程]
        Act[MainActivity] --> UI[Compose UI]
        UI --> Store[TingkeStore]
        UI --> Policy[纯规则与估算对象]
        Svc[TrackingService] --> AM
        Svc --> NM
        Svc --> Store
        Svc --> Policy
        AppCtx[TingkeApplication] --> Store
        AppCtx --> Channels[通知渠道]
        Alarm[BootReceiver / WeeklyReminderReceiver] --> Svc
        UI --> Audio[校准播放与 ToneGate]
        Store --> Files[filesDir / 原子写入]
        UI --> Codec[ExportCodec / StateJson]
    end
```

## 2. 模块职责

| 位置 | 职责 | 不负责 |
|---|---|---|
| `MainActivity`, `TingkeApplication` | 设置窗口主题、初始化仓库与通知渠道、承载根界面 | 业务算法与持久化 |
| `data/Models.kt` | 会话、听后感、设置、校准档案和常量 | Android I/O |
| `data/Estimator.kt` | 单步音频观察 → 计时状态；两连阳性才开始，阴性立刻冻结 | 读写文件、通知 |
| `data/Statistics.kt`, `SessionGrouping.kt`, `TodayPresentation.kt` | 今日/周/日聚合、有效性、设备分组、文案口径 | 频谱或声压测量 |
| `data/VolumeEstimate.kt`, `FeelingEstimate.kt`, `MultiFactorEstimate.kt` | 能量/听后感/组合的透明试验指标 | 临床判断或安全建议 |
| `data/VolumeCalibration.kt` | 1 kHz 波形、校准档案校验、档位差值/权重与估算 dB | 设备级声压计 |
| `data/TingkeStore.kt`, `AtomicStateFileWriter.kt`, `StateJson.kt`, `Retention.kt` | 单一内存状态、主线程更新、后台串行原子写入、校验解码、保留期 | 网络同步 |
| `data/ExportCodec.kt` | 用户触发的格式识别、验证与整体替换导入 | 自动云备份 |
| `service/TrackingService.kt` | 唯一计时写入者；音频/音量采样；前台通知、空拍与提醒状态编排 | 复杂数学规则本身 |
| `service/*Policy*`, `data/*Policy.kt` | 连续提醒、暂停宽限、空拍准备、实时更新仲裁的可测试规则 | 系统是否批准提升 |
| `audio/` | 校准试听与参考语音播放；`CalibrationToneGate` 防止试听被计入 | 录音或内容识别 |
| `ui/` | Compose 页面、弹层、外观、本地化与无障碍语义 | 直接改写会话 |

## 3. 一次计时请求的生命周期

1. 用户首次进入引导、确认说明并启动统计，或由用户开启的开机恢复/蓝牙
   提示启动前台服务。
2. Service 每秒左右读取一次观察：可用耳机输出、是否存在竞争性外接输出、
   系统是否报告媒体播放活动，以及播放配置是否为媒体/游戏用途。可选读取
   单一耳机路由的产品名（不保存地址）。
3. `Estimator.nextStatus` 决定 `COUNTING` 等状态。只有连续两次阳性才
   进入计时；第一个阳性秒不回填。任何阴性立即停止累计，并把下一段归入
   未确认桶而不是主数字。
4. `COUNTING` 时累计有效毫秒、系统媒体音量采样和逐档直方图；有需要时
   持 `PARTIAL_WAKE_LOCK`。Service 更新可见的静默持续通知。
5. 媒体暂停后，短于 10 秒的暂停仍保留同一轮次；超时后关闭会话。用户
   主动暂停统计优先于自动状态；持久化在后台串行线程完成。
6. `TingkeStore` 用临时文件写入，再替换 `tingke-state.json`，并保留上一
   份备份。界面观察 `StateFlow`；没有把记录发送给其他应用。

## 4. 提醒与空拍

- **暂停邀请**：`PauseInvitePolicy` 控制 10 秒等待和有效窗口；仅在开启
  开关、用户确实暂停媒体时出现，默认关闭。
- **连续阈值提醒**：默认关闭，只在实际累计达到阈值时请求通知；普通
  通知始终作为回退。系统是否把通知提升为实时更新由系统/用户决定。
- **准备空拍**：`ArmedBreakPolicy` 在提醒中点击后只进入“已准备”，不会
  假装用户已暂停。第一次真实 `MEDIA_PAUSED` 才启动 30 秒倒计时；如果
  2 分钟未暂停则静默取消。完成的自报空拍可以撤销。
- **通知仲裁**：`LiveUpdateArbiter` 在多个内容之间保持单一优先级，
  避免计时中、连续提醒、准备状态和邀请同时抢同一个提升通知。

## 5. 数据与版本兼容

- 应用私有状态键与小写存储值保持向后兼容；旧文件/导入缺失的可选字段
  使用默认值，不把旧设备记录回填到具体型号。
- 导出格式 `tingke-export` 当前 `schemaVersion: 3`，可读 v1–v3；未知
  schema、错误类型、非法数值或不一致引用会使导入整体失败。
- 导入是**整份替换**，不会与当前数据合并；导入结束后统计保持暂停。
- 90 天会话明细、12 个月日汇总；未关闭会话在清理时保留。清空记录不改
  主题和提醒这类偏好，但会移除自报记录和校准档案。

## 6. 扩展时的约束

1. 新策略先写成无 Android 依赖的规则并补边界测试，再接入 Service。
2. 不把“估算时长”变成设备级声剂量，不增加用分数、风险等级或医疗诊断
   包装的比较。
3. 新增权限、网络、分析 SDK 或第三方素材，必须先说明必要性、隐私影响
   与许可证，并同步 README、PRIVACY 相关文档与测试。
4. 内部研发记录、真实日志和截图永远不作为测试夹具提交。
