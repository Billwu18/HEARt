# 本地诊断日志

应用在 `files/diagnostics.log` 保留一个小型、仅本机的诊断日志，用于排查后台停止、前台服务通知消失、音频路由误判、保存失败与状态恢复问题。它不是系统 logcat 抓取，也不会上传网络。

## 记录内容

只记录稳定事件代码、计数和低敏感状态：

- `app/process_start`：进程启动、应用版本、Android/API、机型与系统 build；
- `service/*`：服务 create、start command 名称、foreground_started、sticky_restart、system_resume、pause、teardown、destroy、task_removed；
- `tracking/begin`、`status/*`：状态迁移与布尔观察类别、历史数量（不含耳机名称或音频内容）；
- `audio/*`：回调注册结果、设备增删数量、播放配置变化数量；
- `state/*`：primary 是否有效、从 backup/rollback 恢复、无有效快照、保存初始化的数量、导入/清空；
- `persist/*`：写入失败类名、恢复、重试、flush 结果；
- `boot/*`：开机/覆盖安装广播与自动恢复结果；
- `ui/diagnostics_export_requested`：用户主动导出。

不记录：音频、通知正文、耳机/设备名称、蓝牙地址或 MAC、应用列表、账户、精确收听记录。日志在文件内最多保留约 96 KiB，超出后从最旧的事件开始丢弃。

## 查看与导出

- 应用内：设置 → 耳机与后台 → 诊断日志 → **导出诊断日志**，通过系统文件选择器保存为纯文本；可再通过任意方式发送给开发者。
- 调试构建：`adb exec-out run-as com.tingke.listening cat files/diagnostics.log > diagnostics.log`；完整报告可用应用内导出，或调试测试直接读取 `files/diagnostics.log`。
- 导出报告开头包含当前权限/电池优化/后台受限/跟踪状态快照，随后是事件日志。

该功能不新增权限，数据不离开设备，直到用户主动导出/分享。
