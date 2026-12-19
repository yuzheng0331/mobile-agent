# core

纯 Kotlin，不依赖 Android。只跑 `./gradlew :core:test`（秒级），不用构建 `app`。

最后整体重写：2026-12-19。

## 子包

- `pack/`：任务包格式和加载时校验（`Pack.kt`、`Validator.kt`）、表达式（`Expr.kt`）。`TargetSpec.fullVisible`、`leftOf` 的 `anchorOnScreen` / `anchorAbove` 都在这里与 `ext/Builtins.kt` 对应。
- `site/`：账号后端（GoTrue 密码登录、token 刷新、任务列表、提交）；`TaskVariables.kt` 把任务名/描述解析成 `task.actions`（关/赞/藏/评/❤，微信还认 👍）、`commentsPerAccount`、`appUrl` 等。全部走注入的 `Transport`。
- `media/`：任务图片的相册投递——下载、命名、存入、删除。
- `quota/`：从任务名里解析目标数量（`赞藏各300,评论100` 这类写法）；拆不开的 `共N` 放进 `shared`。
- `link/`：短链解析（`XhsShortLink.noteId` 从 302 的 Location 里取真笔记 id）。
- `text/`：评论文本后处理（`Humanizer`、长度分档），由 seed 决定。
- `progress/`：任务级进度表（键 `平台|实例|账号|任务`）；`isDone` 只认 `uploaded`。
- `run/`：一轮感知（`Frame`）、设备接口（`Device`）、解释器（`Runner`）、`Round`、`Cadence`、`ProgressMatrix`。
- `route/`：一句话 → 任务包。
- `ext/`：扩展点注册表（`Registry`）和 v1 内置实现（`Builtins`）。
- `ocr/`：PP-OCR 引擎（`PpOcr`）：检测框提取和 CTC 解码；推理经 `OcrModels` 接口。
- `qr/`：二维码编码（`QrCode`）；给「链接 → 二维码 → 相册 → 微信扫一扫」用。
- `adb/`：无线调试配对用的 SPAKE2（`Spake2`），给 `app` 的启动器用。

依赖方向：`route` 只依赖 `pack`；`ocr` 只依赖 `run`；`run.Frame`、`run.Device` 不依赖其他子包。`Runner`、`Validator` 和 `ext` 之间互相引用是有意的，不要再加新的环。

## 扩展点（2026-12-19 现状）

- 找法：`leftOf` / `rightOf` 的 `beside()` 支持 `class` `blank` `clickable` `overlap` `allowBlank`，以及 `anchorOnScreen`（锚点 bounds 正向且在屏内）、`anchorAbove:"说点什么"`（锚点完全在指定文字节点之上）。小红书 scrollTo 用。
- `ocrUnder`：锚点偏移一个点，取下方最近 OCR 数值框（抖音/视频号计数）。
- 表达式 `above(list, keyword)`：取 keyword 上方一行，返回 `昵称\n小红书号` 这类配对（小红书账号面板）。
- 动作 `progressPending`（包层防重复打豆包）。

## 加东西

- 新找法 / 预期：实现 `Finder` / `Expectation`，在 `Builtins.registry` 里按名字注册，同一次改动里加测试。参数格式错要能在 `validate` 的空帧试跑里报出来。
- 新动作：同上。
- 任务包新字段：`Packs` 是严格解析，加字段要改 `Pack` / `Step`，并更新 `packs/` 和架构文档第 4 节。

## 测试

- 当前约 375 条（3 skipped）。`:core:test` 里有 `shipped packs validate`（校验 `packs/` 全部文件）；已删包（`wechat-follow-account`、`wechat-switch-account`、`xhs-carrier-task`）不再出现在断言里。
- `CoreTest.kt` 里的 `FakeDevice` 按“动作 → 下一帧”的脚本返回画面，`awaitSettle` 每次推进 300 ms 假时钟。
- 会进入等待的步骤要有多帧用例；每个失败分支（`Outcome`）都要有用例。
- 真实界面树做夹具前先脱敏（昵称、消息文字）。
- OCR 对照：`tools/probe/ocr_reference.py` + `OCR_REFERENCE=<json>` 跑 grid；快照见 `docs/ocr-experiments.md`（历史归档）。
