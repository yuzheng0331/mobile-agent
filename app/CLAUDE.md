# app

Android 外壳：`AgentService`（无障碍服务，实现 `core.run.Device`）和 `MainActivity`（界面 + 调度）。逻辑尽量放 `core`，这里只做平台适配。

最后整体重写：2026-12-19。

## 界面

- 全部用代码构建（`MainActivity.onCreate` 的 `LinearLayout`），没有 XML 布局。分区：任务参数 → 运行选项 → 任务 → 查看 → 权限与辅助 → 开发调试入口（JSON 包按钮）。
- 主题「妄想天使」：粉/青/紫 pastel + 星星/爱心；图标 `res/mipmap-*/ic_launcher.png`（千夏网图裁方）。
- 勾选框：后台运行 / 小红书加跑系统分身 / 测试模式 / 我用自己的应用分身管小红书（手动跑小红书）。
- 按钮：跑所有小红书任务（逐条）、跑所有抖音任务（逐条）、跑全部（除微信）、跑微信视频号任务（当前号）。
- 已删：跑一条小红书评论/互动任务按钮、微信切号/微信关注按钮、容器槽位输入框与相关按钮、微信切号/微信任务链接输入框、用容器分身跑小红书 / 微信也用系统分身勾选框。
- 改 UI 只做表现层：不改逻辑/文案/控件顺序/监听/pref 读写。

## 验证

- 构建 `:app:assembleDebug`，push APK → `pm install -r` → vivo 拦截页点「继续安装」(540,2246)。装完恢复：无障碍开关一次、打开 MainActivity、起 `ShellServer`（见根 CLAUDE.md 的构建节）。
- 改了 `AgentService` 的行为，报告时附上 App 显示的停止原因和每步「找 / 动 / 等 / 查」耗时。

## 线程

- 无障碍事件在主线程到达；`Device` 的调用会阻塞（`awaitSettle` 轮询），只能在工作线程调（`MainActivity` 的单线程 executor）。
- `capture()` 把 `UiNode` 和真实的 `AccessibilityNodeInfo` 对应起来，`press()` 只对最近一次 capture 的节点有效。

## OCR 模型

- ONNX 由 `:app:fetchOcrModels` 下载：检测的放 `src/main/assets/ocr/`，识别的只放 `src/debug/assets/ocr/`。识别用的 `src/main/assets/ocr/litert/*.tflite` 由 `tools/probe/ocr_litert_assets.sh` 生成。都不进 git。
- 日志“OCR 识别用 GPU / CPU”：GPU 不接时自动用 LiteRT 的 CPU。
- 小红书任务已不用 OCR（`needs: []`）；微信 `wechat-task` 还需要 `ocr`。

## 输入法

- `AgentIme` 没有键盘、不读不打字，只为让进程按前台调度（vivo 后台只给 0–5 号核）。只在需要 OCR 的任务运行期间选中，结束切回原键盘（`AgentService.useFastCores`）；改动时保证任何退出路径都会切回。
- 界面按钮叫「微信启用加速（在输入法列表里打开 Phone Agent 加速）」——只在微信视频号任务（OCR）时有用。

## 后台模式（虚拟屏）

- 三档自动降级：角色模式（`COMPANION_DEVICE_APP_STREAMING`，App 自己建可信公共屏并启动 App）→ shell 模式（`ShellServer` 经 `ShellProvider` 交 binder）→ 前台。
- `ShellServer` 只做四件事：建虚拟屏、在屏上启动 App、发返回键、分配后台角色。只接受本 App 的 uid，App 进程退出它也退出。
- 启动器：`shell/AdbLauncher` 连本机无线调试（127.0.0.1），配对码从通知输入（`shell/Pairing`）。配对必须在 Wi-Fi 下。
- adb 密钥与证书在 `filesDir/adb/`：拿到它们就等于拿到这台手机的 shell。不写日志、不导出。
- 虚拟屏上**绝不用全局返回**：`back` 先点文字或描述为“返回 / Navigate up”的节点，找不到就点左上角 (20dp, 24dp)。
- 目标 App 正在主屏被用户使用时不拉它，该步失败并说明。
- 虚拟屏比主屏矮一个状态栏：读到的坐标下移、点击坐标上移 `displayTop`。
- 后台运行时不切加速输入法。
- 无障碍服务被系统断开后，`AgentService.revive` 在进程启动 3 s 后改无障碍列表重新打开；用户主动关掉的不动。
- `SYSTEM_ALERT_WINDOW`（悬浮窗权限）：① 悬浮停止窗（`StopOverlay`）；② Android 10+ 后台 Activity 启动限制（BAL）豁免，后台拉起豆包靠它。

## 不能动的

- 不靠云端：自己的联网只有 App 更新、拉任务包、调任务包声明过的自有网站接口、账号后端（登录 / 任务列表 / 上传凭证 / 提交记录，见 `app/site/`），以及启动器连本机 adbd（127.0.0.1）；界面树、截图、OCR 文字不交给任何外部服务。
- `<queries>` 只列任务包会启动的 App；加任务包时一起加。
- 调试入口（广播接收器、电脑命令）只能进 debug 构建。
- 界面树、截图不写日志、不落盘。
