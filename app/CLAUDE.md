# app

Android 外壳：`AgentService`（无障碍服务，实现 `core.run.Device`）和 `MainActivity`（任务列表）。逻辑尽量放 `core`，这里只做平台适配。

## 验证

- 电脑上没有单测，只能真机验证：构建 `:app:assembleDebug`，`adb install -r` 覆盖安装（手机亮屏时点“允许”，覆盖安装不会关掉无障碍服务）或用文件管理器装，只用小号。不要 `am force-stop`：会关掉无障碍服务。
- 改了 `AgentService` 的行为，报告时附上 App 显示的停止原因和每步“找 / 动 / 等 / 查”耗时。

## 线程

- 无障碍事件在主线程到达；`Device` 的调用会阻塞（`awaitSettle` 轮询），只能在工作线程调（`MainActivity` 的单线程 executor）。
- `capture()` 把 `UiNode` 和真实的 `AccessibilityNodeInfo` 对应起来，`press()` 只对最近一次 capture 的节点有效。

## OCR 模型

- ONNX 由 `:app:fetchOcrModels` 下载：检测的放 `src/main/assets/ocr/`，识别的只放 `src/debug/assets/ocr/`（测速页和 core 的测试用）。识别用的 `src/main/assets/ocr/litert/*.tflite` 由 `tools/probe/ocr_litert_assets.sh <Python 3.12，装 onnx2tf[tensorflow]==2.6.9>` 生成。都不进 git；tflite 缺了构建会失败（`checkLiteRtModels`）。
- 日志“OCR 识别用 GPU / CPU”：GPU 不接时自动用 LiteRT 的 CPU。
- 改了 `LiteRtModels.CONFIG` 的尺寸，要同时改生成脚本里的尺寸。

## 输入法

- `AgentIme` 没有键盘、不读不打字，只为让进程按前台调度（vivo 后台只给 0–5 号核）。只在需要 OCR 的任务运行期间选中，结束切回原键盘（`AgentService.useFastCores`）；改动时保证任何退出路径都会切回。

## 后台模式（虚拟屏）

- 三档自动降级：角色模式（`COMPANION_DEVICE_APP_STREAMING`，App 自己建可信公共屏并启动 App）→ shell 模式（`ShellServer` 经 `ShellProvider` 交 binder）→ 前台。角色被收回时，shell 服务下次连上自动重新分配。
- `ShellServer` 只做四件事：建虚拟屏、在屏上启动 App、发返回键、分配后台角色。只接受本 App 的 uid，App 进程退出它也退出；早于拿到 uid 的调用要等。
- 启动器：`shell/AdbLauncher` 连本机无线调试（Kadb 1.3.0，127.0.0.1），配对码从通知输入（`shell/Pairing`）。配对必须在 Wi-Fi 下；服务起来后断网仍常驻。开发时可用 `tools/probe/shell_start.sh`。
- adb 密钥与证书在 `filesDir/adb/`：拿到它们就等于拿到这台手机的 shell。不写日志、不导出。
- 虚拟屏上**绝不用全局返回**：`back` 先点文字或描述为“返回 / Navigate up”的节点，找不到就点左上角 (20dp, 24dp)。角色模式每次任务结束销毁虚拟屏，下次从首页开始。
- 目标 App 正在主屏被用户使用时不拉它，该步失败并说明。
- 虚拟屏比主屏矮一个状态栏：读到的坐标下移、点击坐标上移 `displayTop`，任务包看到的始终是主屏坐标。
- 截图回调不直接持有像素数组，见 `screenshotOnce`。
- 后台运行时不切加速输入法。
- 无障碍服务被系统断开后，`AgentService.revive` 在进程启动 3 s 后改无障碍列表重新打开；用户主动关掉的不动。

## 不能动的

- 不靠云端：自己的联网只有 App 更新、拉任务包、调任务包声明过的自有网站接口、账号后端（登录 / 任务列表 / 上传凭证 / 提交记录，见 `app/site/`），以及启动器连本机 adbd（127.0.0.1），代码集中在一处；界面树、截图、OCR 文字不交给任何外部服务。`INTERNET` 权限为此而加（启动器、账号后端、任务包声明的接口）。
- `<queries>` 只列任务包会启动的 App；加任务包时一起加。
- 调试入口（广播接收器、电脑命令）只能进 debug 构建。
- 界面树、截图不写日志、不落盘。
