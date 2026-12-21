# 手机端自动化 Agent 架构（现状）

本文只写**现在是什么样**。为什么这样看 [DECISIONS.md](DECISIONS.md)，现在到哪、已知缺口看 [STATE.md](STATE.md)。
最后整体重写：2026-12-19。

## 1. 做什么

**一条龙**：登录网站 → 拉 `active` 任务 → 跳到目标 App → 按任务名里的动作关键字做互动 → 截图凭证 → 上传 → 记进度。

**一条任务做哪些动作**由任务名里出现的字决定（出现即做，不看数量，见 `TaskVariables`）：

| 关键字 | 动作（`task.actions`） | 平台/说明 |
|---|---|---|
| 关 | `follow` | 小红书、抖音、微信视频号 |
| 赞 | `like` | 小红书、抖音；**微信**：👍 也算（2026-12-19 起） |
| 藏 | `favorite` | 小红书、抖音 |
| 评 | `comment` | 小红书、抖音（豆包生成文本） |
| ❤ / ❤️ / 爱心 | `heart` | **仅微信**：视频号爱心（视频号专属） |

数量不参与解析。评论每号条数由 `description` 的「每个号 N 条」优先，其次任务名，再其次 App 的「每个抖音号发几条评论」输入框。

**平台范围（发布版）**：
- 小红书：只跑 **本体 App + vivo 系统分身**（`xhs-task` 支持 `main` / `clone` 两套实例）。第三方容器 / 独立安装（`xhs-carrier-task`）已删除。
- 微信：只做单号（进度键账号段固定 `当前号`；多号轮转触发过风控）。没有「微信也用系统分身」了。

**职责边界**：`app` 是状态机（拉任务列表、逐条调度、进度落盘、节奏、汇总）；`pack` 是无状态流程（一条任务里的界面操作）。循环任务在 app，循环账号在 pack。
抖音、小红书的循环账号仍在 pack 里；微信只有单号。

## 2. 结构

```
core/                    纯 Kotlin，JVM 可测
  pack/                  Pack 数据类 + 解析/校验（Validator）、Expr 表达式
  run/                   Runner 解释器、Device 接口、Frame、Round、Cadence、ProgressMatrix
  ext/                   Registry + Builtins（找法/预期/动作）
  ocr/                   PP-OCR（LiteRT 识别 / onnxruntime 检测）
  site/                  Client（GoTrue 登录/刷新/任务/上传/提交）、SiteHttp、TaskVariables
  media/                 ImageInbox、BinaryTransport、MediaLibrary
  quota/                 任务名数量解析
  text/                  Humanizer 评论拟人
  link/ qr/ adb/ route/  短链解析、二维码编码、无线调试配对、一句话路由

app/                      Android
  MainActivity.kt        界面 + 调度：任务按钮、运行选项、查看/权限入口、开发调试入口
  AgentService.kt        AccessibilityService，实现 Device：capture、press/swipe、launch、type、clipboard、back
  StopOverlay.kt         运行中的悬浮「停」
  site/                  PrefsSessionStore、UrlConnectionTransport、SiteConfig、SiteProof/DryProof
  Background / shell/    虚拟屏、无线调试配对、ShellServer
  LiteRtModels / AgentIme
  res/mipmap-*           应用图标（妄想天使 千夏）；res/values 颜色/主题/字符串

packs/                   内置任务包（assets）
  douyin-task.json       抖音（关注/点赞/收藏/评论，豆包生成 + 分发）
  xhs-task.json          小红书互动（本体 + 系统分身）
  xhs-comment.json       小红书评论
  wechat-task.json       微信视频号单号包（❤ / 关 / 👍）
archive/packs/           下线包（QQ、夸克、容器槽位等）
```

`Device`：`capture`（一帧）、`launch` / `launchInstance`、`press`、`click`、`swipe`、`type`、`setClipboard`、`back`、`awaitSettle`、`nowMs`、`debugLog`。

## 3. 扩展点（Registry，未知名字 validate 拒收）

**Finder**（`core/ext/Builtins.kt`）：
`text` `desc` `id` `listItem` `lastMessage` `lastBubble` `chatRow` `at` `class` `longestText` `allText`
`ocrText` `ocrAllText` `ocrLine` `ocrAt` `ocrUnder` `ocrCellRight` `leftOf` `rightOf` 等。
带 `region` 的按屏幕比例矩形裁；`near` 以上一个动作目标为中心横条；`unless` 命中任一文字（含 OCR 文本）则该 find 不成立（防 toggle）。

- `ocrAt`：`dx/dy` 默认按屏幕宽高比例；加 `"unit":"anchor"` 时改为按锚点 OCR 框的宽、高倍数量偏移。
- `ocrUnder`：给锚点偏移一个点，取它下方最近的任务 OCR 框（抖音/视频号的数字）。
- `ocrAllText`：把区域内所有 OCR 文字按行拼成一段（`read` 用它才能拿到文本）。
- `leftOf` / `rightOf`（`beside`）：相对锚点找同排的节点；选项 `class` `blank` `clickable` `overlap` `allowBlank`，以及：
  - `anchorOnScreen`：锚点必须 bounds 正向且在屏内；
  - `anchorAbove: "说点什么"`：锚点还要完全在指定文字节点之上（2026-12-19 小红书 scrollTo 用）。

**Expectation**：`anyText` `gone` `toast` `ocrAnyText`。
**Action**：`launch` `tap` `long` `back` `type` `collect` `swipe` `scrollTo` `wait` `assert` `verifyText` `clipboard`
`read` `progressGuard` `progressDone` `progressPending` `submitProof` `click` `backUntil`。
站点调用步骤用 `call`（`site` 接口）；`scrollTo` 的条件模式可用 `minImages`；文本匹配的 `intent` 是找目标的说明文字。

**表达式（Expr，非图灵完备）**：`size` `string` `lines` `first` `humanize` `within` `take` `union` `indexOf` `slice` `fits` `choose` `num` `lastnum` `above`（取 keyword 上方那行）等，算术 `+ - * /`。单引号字符串字面量。

## 4. 任务包关键现状

- 字段：包头 `schemaVersion` `id` `version` `author` `aliases` `requires` `needs` `testedWith` `site`、`steps`；步骤 `id` `do` `app` `target` `expect` `ifMissing` `timeoutMs` `maxRetry` `onStuck`（stop/skip/ignore）、`call` `with` `save`、`let` `when/then` `forEach/as/key/max/body`、`cadence`；目标 `intent` `find` `minImages` `fullVisible`（命中盒必须整框在屏内）。
- `onStuck:"ignore"` 的失败步骤不写轨迹、不写 save。
- 进度键：`platform|instance|account|task`（小红书账号段是「昵称+小红书号」，如 `凤栖\n42047785410`；微信固定 `当前号`）。
- `submitProof`（`with.taskId`）→ `SiteProof` 截图上传 + `submissions` 插入；`测试模式` 用 `DryProof`（不写网站、不读写进度）。
- 自动能力：`needs:["ocr","qr"]`。小红书已不用 OCR（`needs: []`）。二维码由 App 写入相册，跑完删除。

## 5. 运行时（Runner）

每一步：找目标（按 find 顺序）→ 动作（`ACTION_CLICK` 优先，退回手势）→ 等稳定（`awaitSettle` 300ms 静默，靠 expect 兜底）→ 查 expect（成功/等待/重试/失败）。
- 结果码：`SUCCESS` `MISSING` `WRONG_APP` `NO_EFFECT` `ACTION_FAILED`，以及站点步骤专用的 `SITE_AUTH` `SITE_DENIED` `SITE_BUSY` `SITE_DOWN` `SITE_UNKNOWN` `SITE_CHANGED` `SITE_REFUSED`。
- 单步硬上限，超时中止整轮；步骤 `timeoutMs`（默认 5000）`maxRetry`（默认 1）。
- 节奏 `Cadence`：动作间对数正态，任务间 1–3s；包可用 `cadence:false` 关。
- 防风控抖动（`AgentService`）：press 落点 ±35%（上限 36px）、按压 70–140ms 随机、swipe 端点 ±8px、时长 ×0.85–1.15。
- 可取消：`Runner.cancel` 每步检查；StopOverlay 设 `stopRequested`。
- 轨迹 `files/last-run.txt`（+ `runner-debug.txt`）：每步 找/动/等/查 + 结果码；不含文字内容（I3）。
- `debugLog("scrollTo hit …")` 会记下命中框（排查用）。

## 6. 各平台流程（现在）

**微信单号视频号（wechat-task 0.8.9）**
1. App 侧：`runAllWechatTasks` 过滤 `active && 微信 && name 不含「扫码」 && linkUrl 含 http`；只在第一条任务前 `device.launch(com.tencent.mm)` 一次；不再有「微信任务链接」输入框（取任务失败直接报错）。
2. 包：`backUntil 通讯录` → `progressGuard`（账号 `当前号`）→ `when !done` → 加号 → 扫一扫 → 相册 → 第 1~3 格重试 → 完成 → `read ocrAllText` 存 `qrHit1`。
3. `'评论' in qrHit1` 后按 actions 分流：
   - **赞（👍）**：读点赞数（`ocrUnder` 锚点「评论」 dx **-6.34** dy -2.09 anchor 单位）→ 点大拇指（`ocrAt` 同偏移）→ 等 2s → 再读 → 数变少则补点一次 → 再读校验 → `!follow && like && !heart && 最终值对上` 则 submitProof + progressDone。（偏移由底栏 OCR 数字位置推算，尚未真机验证）
   - **爱心（❤）**：同上但 dx -2.14；`!(follow) && heart && 数对上` 则 submitProof + progressDone。
   - **关注**：点底部商家名（`ocrAt 评论 dx -0.647`）→ 半屏账号页 → 点「关注」（`ocrText 关注 exact`，`unless 已关注`）→ wait 1500 → 读 `已关注` → `followed != ''` 则 submitProof + progressDone。
4. 扫码失败 / 视频号页黑屏「轻触重试」→ `'评论' in qrHit1` 为假 → 跳过不记进度。

**抖音（douyin-task 0.5.12）**：切号（`acc != curNow` 时）→ launch URL → 关注/点赞/收藏（`task.actions`）、评论（豆包多批、humanize、分号发）→ `verifyText 分享` → submitProof → progressDone → back。爱心数用 `ocrUnder` 读；评论块前有 `expect 分享`；`progressPending` 在包层让“还有账号没做”才进账号循环/豆包，全满跳过。

**小红书（xhs-task 0.5.0）**：`我` → 箭头 → 下拉刷新 → 读账号面板（`above` 取「昵称+小红书号」）→ forEach 账号：tap 昵称 → `assert accName in whoOk` → progressGuard → launch 笔记（短链→`xhsdiscover://item/…`）→ 关注 / 点赞 / 收藏 → `scrollTo` 到「我的头像」：**4 条树锚点**（大家听到你的声音 / 爱评论的人运气都不差 / 有话要说，快来评论 / 留下你的想法吧），`leftOf + class ImageView + blank + overlap + anchorOnScreen + anchorAbove:"说点什么"`，目标 `fullVisible` → submitProof → back。`needs: []`（不用 OCR）。视频类笔记没有这四条文案，会超时失败（已知缺口）。系统分身实例走同一包。
**小红书评论（xhs-comment 0.1.2，UI 入口已隐藏）**：切评论号 → 豆包开新对话（expect 欢迎语）→ 生成 → 笔记页底部「说点什么…」→ 发评论。

## 7. 站点会话

- Supabase（GoTrue）登录：`Client.login` → `Session(accessToken, refreshToken, userId, expiresAtMs)`；access token 1 小时；401 时 refresh 一次；刷新轮换 refresh token（要用新的存回去）。
- 取任务前若 `expiresAtMs <= now+10min` 主动 `refreshNow()`。
- 表：`tasks`、`submissions`、`app_users`（含 `points`）、`notifications`、`ai_jobs`、`ai_failures`；RLS 只允许用户读自己的行，`app_users.points` 与 `tasks.status` 都改不了。
- 已知：误删 161 条 submission 导致积分 586→425，用普通用户 token 无法补回（见 STATE）。

## 8. App 界面要点

- 主题：**妄想天使**（粉/青/紫 pastel、星星/爱心）；图标为妄想天使 千夏 网图裁切（`res/mipmap-*/ic_launcher.png`）。
- 分区顺序：任务参数 → 运行选项（后台运行 / 小红书加跑系统分身 / 测试模式 / 我用自己的应用分身管小红书（手动跑小红书））→ 任务按钮（跑所有小红书任务（逐条）、跑所有抖音任务（逐条）、跑全部（除微信）、跑微信视频号任务（当前号））→ 注意提示 → 运行状态 → 查看（最近的运行 / 完成情况）→ 权限与辅助（无障碍状态、打开无障碍设置、授予悬浮窗权限（悬浮停止窗 / 后台启动豆包）、配对无线调试、微信启用加速）→ 开发调试入口（JSON 包按钮）。
- 已删：跑一条小红书评论/互动任务按钮、微信切号/微信关注按钮、容器槽位输入框与相关按钮、微信切号输入框、微信任务链接输入框、用容器分身跑小红书 / 微信也用系统分身 勾选框。
- 「测试模式」勾选状态存 SharedPreferences `ui/dryRun`；后台运行存 `background.xml`。
- 状态栏 `status` 显示最近一轮的汇总/失败原因；`loginStatus` 显示登录状态。
- 悬浮「停」：左缘居中 36dp 半透明深灰，`TYPE_APPLICATION_OVERLAY`，可拖。

## 9. 测试

- `:core:test`（JVM，手写帧 + FakeDevice 脚本）：找法、预期、任务包校验（`shipped packs validate` 校验 packs/ 全部文件）、Expr、Runner、ProgressMatrix、WechatTaskTest 等。当前约 375 条（3 skipped）。
- `:app:assembleDebug` 构建 APK。
- 真机验证记录在 `docs/STATE.md`；历史任务卡 `specs/T-xxx`、回执 `reports/T-xxx`。

## 10. 现在还没有 / 已知缺口

- 小红书**后台运行可能不稳定**（用户定的发布备注）。
- 小红书账号面板枚举偶发只读到 1 个号（fallback `lines(who)`），下拉刷新只缓解。
- 小红书视频类笔记没有那四条文案 → scrollTo 超时。
- 微信自动化单号仍可能被检测（发布备注：建议用小号）。
- 微信「赞」的大拇指偏移未真机验证。
- 小红书评论任务（xhs-comment）入口已隐藏（选号 UI 与调试包列表，2026-12-21）；`xhs-task` 不执行评论要求。
- 站点积分 586→425 无法用用户 token 补回（RLS）。
