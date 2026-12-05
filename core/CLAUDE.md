# core

纯 Kotlin，不依赖 Android。只跑 `./gradlew :core:test`（秒级），不用构建 `app`。

## 子包

- `pack/`：任务包格式和加载时校验（`Pack.kt`、`Validator.kt`）。
- `site/`：账号后端（GoTrue 密码登录、token 刷新、任务列表）。全部走注入的 `Transport`，自己不联网；`app` 负责把 `Transport` 接到真实网络。
- `media/`：任务图片的相册投递（`MediaLibrary` / `BinaryTransport` / `ImageInbox`）——下载、命名、存入、删除；`app` 的 `PictureLibrary` 用 `MediaStore` 实现。
- `quota/`：从任务名里解析目标数量（`赞藏各300,评论100` 这类写法 → 各动作的数目）；拆不开的 `共N` 放进 `shared`，不猜。
- `link/`：短链解析（`XhsShortLink.noteId` 从 302 的 Location 里取真笔记 id），纯函数不联网。
- `text/`：评论文本后处理（`Humanizer` 人味噪声、`bandOf`/`mixByLength` 长度分档），全部由 seed 决定。
- `progress/`：任务级进度表（键是 `平台|账号|任务`），交卷前查、成功后记；`isDone` 只认 `uploaded`。
- `run/`：一轮感知（`Frame`）、设备接口（`Device`）、解释器（`Runner`）。
- `route/`：一句话 → 任务包。
- `ext/`：扩展点注册表（`Registry`）和 v1 内置实现（`Builtins`；微信截图的版面规则在 `ChatLayout`）。
- `ocr/`：PP-OCR 引擎（`PpOcr`，实现 `run.TextRecognizer`）：检测框提取和 CTC 解码；推理经 `OcrModels` 接口，`OrtModels` 是 onnxruntime 实现（`app` 里识别用 LiteRT 的 `LiteRtModels`）。`OcrScore` 判分，电脑和手机共用。
- `qr/`：二维码编码（`QrCode`，字节模式、版本 1–10、纠错 L/M，掩码可指定）。纯算法、不联网；与 Python `qrcode` 逐格对拍（`QrCodeTest`）。给「链接 → 二维码 → 相册 → 微信扫一扫」用。
- `adb/`：无线调试配对用的 SPAKE2（`Spake2`，照 BoringSSL 的 spake25519 逐字节对齐），给 `app` 的启动器顶替 Kadb 的 GPL 依赖。不依赖其他子包。

依赖方向：`route` 只依赖 `pack`；`ocr` 只依赖 `run`；`run.Frame`、`run.Device` 不依赖其他子包。`Runner`、`Validator` 和 `ext` 之间互相引用是有意的（注册表要知道 `Step`、`Device`，解释器和校验要用注册表），不要再加新的环。

## 加东西

- 新找法 / 预期：实现 `Finder` / `Expectation`，在 `Builtins.registry` 里按名字注册，同一次改动里加测试。参数格式错要能在 `validate` 的空帧试跑里报出来。
- 新动作：同上。
- 任务包新字段：`Packs` 是严格解析，加字段要改 `Pack` / `Step`，并更新 `packs/` 和架构文档第 4 节。

## 测试

- OCR：编译只依赖 onnxruntime 桌面版（`compileOnly`），`app` 打包安卓版，两者版本必须一致。模型由 `./gradlew :app:fetchOcrModels` 下载（检测在 `app/src/main/assets/ocr/`，识别在 `app/src/debug/assets/ocr/`），没下载时模型测试自动跳过。改了 OCR 先跑对照测试：`tools/probe/ocr_reference.py` 生成参考（含真实文字，放仓库外），再 `OCR_REFERENCE=<json> ./gradlew :core:test`。调 `OcrConfig` 的准确率旋钮用标注网格：`OCR_LABELS=<标注文件;...>`（可加 `OCR_GRID`）跑 `--tests '*grid*' --rerun`，Gradle 不跟踪环境变量，所以要 `--rerun`。数据和命令见 `docs/ocr-experiments.md`，新结果也记在那里。

- `CoreTest.kt` 里的 `FakeDevice` 按“动作 → 下一帧”的脚本返回画面，`awaitSettle` 每次推进 300 ms 假时钟。
- 会进入等待的步骤要有多帧用例；每个失败分支（`Outcome`）都要有用例。
- 真实界面树做夹具前先脱敏（昵称、消息文字），放 `fixtures/<app>/<screen>/<state>`。
