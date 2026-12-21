# UI 进度矩阵与最近运行分享回执

## 修改文件

- `core/src/main/kotlin/dev/phoneagent/core/run/ProgressMatrix.kt`：增加 `ProgressTaskBlock` / `progressTaskBlocks(...)`，返回任务 ID、标题、完成数、总数、本体/分身账号行及承载槽位行。复用原有统计规则；`progressMatrix(...)` 保留签名和逐字符文本格式。
- `app/src/main/java/dev/phoneagent/app/MainActivity.kt`：未登录本地统计、已登录拉取任务后统计、拉取失败退回本地统计均展示新卡片弹窗；继续原样保存 `files/progress-report.txt`。在“最近的运行”旁的同一区域增加“分享最近运行”。
- `app/src/main/java/dev/phoneagent/app/ProgressChipLayout.kt`：无新依赖的自动换行布局，按可用宽度测量 chip；超长账号可在 chip 内换行，支持系统字体缩放和 RTL 排列。
- `core/src/main/kotlin/dev/phoneagent/core/run/RunHistory.kt`：保留最近五份记录、文件名及归档预览结构；最新记录展示开头预览、末尾三行和所有 FAIL 行，按原顺序输出、重叠行不重复，不改写记录文件。
- `core/src/test/kotlin/dev/phoneagent/core/ProgressMatrixTest.kt`：增加结构数据的排序、标题、计数、账号身份、槽位去重与空数据覆盖，保留原文本格式断言。
- `core/src/test/kotlin/dev/phoneagent/core/RunHistoryTest.kt`：更新最新记录预览断言，增加中间 FAIL、尾部输出及文件不变的验证。
- 本回执：`reports/UI-progress-matrix.md`。

## 设计要点

- 每张任务卡展示任务名与完成数/总数，沿用 `angelCard`、深紫文字和现有字体样式。完成 chip 为水蓝 pastel 底、未完成 chip 为浅粉底，分别带 ✅ / ⬜、不同描边及无障碍状态描述。
- 本体/分身、承载槽位保持原有分组和顺序。弹窗可纵向滚动，底部固定“关闭”按钮，也可用系统返回关闭；无任务显示“暂无进度”。未登录及站点拉取失败的原提示文案保留。
- 现有矩阵数据只有 `done` 布尔值，未完成/失败均以未完成样式呈现，不推断或新增任务状态。具体 FAIL 可从最近运行预览查看。
- 分享使用 `Intent.ACTION_SEND`、`text/plain`，`EXTRA_TEXT` 为 `last-run.txt` 全文，主题为 `Phone Agent 最近运行`；文件不存在或空白时状态显示“暂无运行记录”。由用户在系统面板选择 QQ 等目标并发送。
- 未修改任务执行逻辑、进度持久化、轨迹采集、权限、`packs/`、`docs/` 或既有主题资源；没有引入新依赖。

## 验证

- 使用指定 JBR 21、隔离 Gradle home 和离线任务，最终命令退出码 **0**：

  ```powershell
  $env:JAVA_HOME="$env:USERPROFILE\.jdks\jbr-21.0.11"
  $env:GRADLE_USER_HOME="D:\phone-agent\.gradle\isolated-home"
  Set-Item -Path 'Env:ORG_GRADLE_PROJECT_kotlin.compiler.execution.strategy' -Value 'in-process'
  .\gradlew.bat --offline -q :core:test :app:assembleDebug
  ```

- 本环境禁止 Kotlin daemon 在工作区外的用户缓存目录写临时标记，首轮出现 `AccessDeniedException`；最终仅通过当前构建进程的环境变量切换为进程内编译，未修改 Gradle 配置文件。
- 核心测试：共 **377** 项，**0 failures / 0 errors / 3 skipped**（374 项通过）。其中 `ProgressMatrixTest` 7 项、`RunHistoryTest` 5 项均通过，原有报告文本断言全部保留并通过。
- APK：`app/build/outputs/apk/debug/app-debug.apk`。
- `git diff --check` 通过；改动范围不包含 `packs/`、`docs/`、Manifest 或执行逻辑。
- 未安装到手机进行视觉验收，也未实际向 QQ 发送记录；弹窗换行、滚动和系统分享目标的真机操作尚未验收。

## 2026-12-21 卡片名称、文案与平台隔离修正

- `fetchSiteTaskList` 每次成功后，将所有任务的 `id/name/platform` 合并写入独立 SharedPreferences（`progress_task_names`）。保留历史任务，空名称或空平台不覆盖已有信息；缓存异常只记录日志，不影响任务拉取和执行。
- 卡片优先使用本次站点元数据，再用本地缓存补全名称和平台；无可用名称时回退到 ID 前 8 位。未登录、拉取失败，以及站点列表已不包含的历史进度任务，均可读取缓存。缓存只提供显示信息，不额外生成无进度的历史任务卡。
- 新增卡片专用 `progressCardBlocks`，保留进度键中的平台字段。任务平台优先取站点或缓存，否则从本地进度键推断（包括未完成记录）。每张卡只汇总同平台的已上传账号与完成状态；小红书卡展示现有小红书承载槽位，抖音、微信卡不带入这些槽位。遇到冲突且无法确定平台的旧数据时，不合并不同平台的号位。
- 抖音号位只显示账号名；小红书显示 `本体·账号` / `系统分身·账号`，保留 ✅ / ⬜ 与无障碍完成状态。原“本体/分身”分组标题改为“号位”。自动换行布局继续复用 `ProgressChipLayout`。
- `progressMatrix` 文本报告、原三参数 `progressTaskBlocks` 和已有测试保持兼容；任务执行逻辑、进度键格式、`packs/`、`docs/` 均未改动。本次未修改既有 RunHistory 相关改动。
- 新增 `ProgressCardsTest`，覆盖平台隔离、同名账号、计数与槽位范围、离线平台推断、旧进度键、缓存序列化往返及更新、名称回退、文案、站点平台优先和冲突数据。
- 验证：使用上方指定的 JBR 21、隔离 Gradle home 与进程内编译设置，执行 `--offline -q :core:test :app:assembleDebug`，最终退出码 **0**。核心测试共 **382** 项，**0 failures / 0 errors / 3 skipped**（379 项通过），新增 5 项卡片测试通过，原 `ProgressMatrixTest` 文本断言通过；`git diff --check` 通过。APK：`app/build/outputs/apk/debug/app-debug.apk`。
- 未进行真机视觉验收；缓存与卡片投影已通过 JVM 测试及 Android 编译检查。
