# 手机端自动化 Agent 架构（现状）

本文只写**现在是什么样**。为什么这样、以前怎么改的看 [DECISIONS.md](DECISIONS.md)，现在到哪、已知缺口看 [STATE.md](STATE.md)。
最后整体重写：2026-12-17。

## 1. 做什么

**一条龙**：登录网站 → 拉 `active` 任务 → 跳到目标 App → 按任务名里的动作关键字做互动 → 截图凭证 → 上传 → 记进度。

**一条任务做哪些动作**由任务名里出现的字决定（出现即做，不看数量，见 `TaskVariables`）：

| 关键字 | 动作（`task.actions`） | 平台/说明 |
|---|---|---|
| 关 | `follow` | 小红书、抖音、微信视频号 |
| 赞 | `like` | 小红书、抖音 |
| 藏 | `favorite` | 小红书、抖音 |
| 评 | `comment` | 小红书、抖音（豆包生成文本） |
| ❤ / ❤️ / 爱心 | `heart` | **仅微信**：视频号点赞（视频号专属） |

数量（如 `(铭)30❤️④` 里的 30）不参与解析。评论每号条数由 `description` 的「每个号N条」优先，其次任务名，再其次 App 输入框。

**微信当前只做单号任务包**：不枚举账号、不切号、不读「我」页；进度键账号段固定为 `当前号`（用户决定，2026-12-15：多号轮转触发过微信风控）。有「用系统分身」勾选，但目前不做切号。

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

app/                      Android
  AgentService.kt        AccessibilityService，实现 Device：capture、press/swipe、launch、type、clipboard、back
  MainActivity.kt        按钮 + 状态 + 调度；每类任务一个入口
  StopOverlay.kt         运行中的悬浮「停」：36dp、半透明深灰、贴左缘、可拖（不挡右侧按钮列）
  site/                  PrefsSessionStore、UrlConnectionTransport、SiteConfig、SiteProof/DryProof
  Background / shell/    虚拟屏、无线调试配对、ShellServer
  LiteRtModels / AgentIme

packs/                   内置任务包（assets）
  wechat-task.json       微信视频号单号包（❤/关）
  wechat-follow-account.json / wechat-switch-account.json   旧的手动调试包
  douyin-task.json       抖音（关注/点赞/收藏/评论，豆包生成 + 分发）
  xhs-task.json / xhs-comment.json / xhs-carrier-task.json  小红书本体与容器
archive/packs/           下线包（QQ、夸克、扫码、旧容器包等）
```

`Device`：`capture`（一帧）、`launch` / `launchInstance`、`press`、`click`、`swipe`、`type`、`setClipboard`、`back`、`awaitSettle`、`nowMs`、`debugLog`。

## 3. 扩展点（Registry，未知名字 validate 拒收）

**Finder**（`core/ext/Builtins.kt`）：
`text` `desc` `id` `listItem` `lastMessage` `lastBubble` `chatRow` `at` `class` `longestText` `allText`
`ocrText` `ocrAllText` `ocrLine` `ocrAt` `ocrCellRight` `leftOf` `rightOf` 等。
带 `region` 的按屏幕比例矩形裁；`near` 以上一个动作目标为中心横条；`unless` 命中任一文字（含 OCR 文本）则该 find 不成立（防 toggle）。

- `ocrAt`（2026-12-16 起）：`dx/dy` 默认按屏幕宽高比例；加 `"unit":"anchor"` 时改为按锚点 OCR 框的宽、高倍数量偏移（随字体/dpi 一起缩放，跨机型更稳）；可带 `region`。
- `ocrAllText`：把区域内所有 OCR 文字按行拼成一段（`read` 用它才能拿到文本；**`ocrText` 只有坐标、没有文本，`read` 存不到**）。
- `ocrCellRight`：相册「拍摄照片」占第1格时取右边一格。

**Expectation**：`anyText` `gone` `toast` `ocrAnyText`。
**Action**：`launch` `tap` `long` `back` `type` `collect` `swipe` `scrollTo` `wait` `assert` `verifyText` `clipboard`
`read` `progressGuard` `progressDone` `submitProof` `click` `backUntil`（按 text 后退，直到出现或超次数，最多 5 次，越界/换包即停）。

**表达式（Expr，非图灵完备）**：`size` `string` `lines` `first` `humanize` `within` `take` `union` `indexOf` `slice` `fits` `choose` `num`（取第一个数字串→NUMBER）`lastnum`（取最后一个数字串→NUMBER）等，算术 `+ - * /`。
单引号字符串字面量（`'评论' in qrHit1`；双引号不认）。

## 4. 任务包关键现状

- 字段：包头 `schemaVersion` `id` `version` `author` `aliases` `requires` `needs` `testedWith` `site`、`steps`；步骤 `do(app)` `target` `expect` `ifMissing` `timeoutMs` `maxRetry` `onStuck`（stop/skip/ignore）、`with` `save`、`let` `when/then` `forEach/as/key/max/body`、`cadence`；site 调用 `call`；`scrollTo` 的条件模式 `minImages`。
- `onStuck:"ignore"` 的失败步骤**不写轨迹、不写 save**（失败即空），`stop`/`skip` 留原因。
- 读不到变量的旧教训：`when` 引用未定义变量会整轮抛异常 → ignore 失败后变量仍被置空串/空数组（Runner 兜底）。
- 计数目标：`progressGuard`/`progressDone`（`with`: platform / instance / account / task）→ 键 `platform|instance|account|task`（实例缺省手写 `main`；微信单号固定 `当前号`）。旧 3 段键读时归一到 `|main|`。
- `submitProof`（`with.taskId`）→ `SiteProof` 截图上传 + `submissions` 插入；`测试模式` 用 `DryProof`（不写网站）。
- 自动能力：`needs:["ocr","qr"]`。二维码由 App 写入相册（`Pictures/PhoneAgent/qr-*.png`），跑完删除。

## 5. 运行时（Runner）

每一步：找目标（按 find 顺序）→ 动作（`ACTION_CLICK` 优先，退回手势）→ 等稳定（`awaitSettle` 300ms 静默，靠 expect 兜底）→ 查 expect（成功/等待/重试/失败）。
- 结果码：`SUCCESS MISSING WRONG_APP NO_EFFECT ACTION_FAILED`，以及 http 步骤专用的 `SITE_AUTH` `SITE_DENIED` `SITE_BUSY` `SITE_DOWN` `SITE_UNKNOWN` `SITE_CHANGED` `SITE_REFUSED`。
- 单步硬上限，超时中止整轮；步骤 `timeoutMs`（默认 5000）`maxRetry`（默认 1）。
- 节奏 `Cadence`：动作间对数正态（安装 UUID 派生，均值 300–900ms）、任务间 1–3s；包可用 `cadence:false` 关；微信包 0.6.5 起全部恢复默认。
- 防风控抖动（`AgentService`）：press 落点 ±元素尺寸 35%（上限 36px）、按压 70–140ms 随机、长按 ±20ms；swipe 端点 ±8px、时长 ×0.85–1.15。合成的 pressure/size 改不了。
- 可取消：`Runner.cancel` 每步检查；StopOverlay 设 `stopRequested`。
- 轨迹 `files/last-run.txt`（+ `runner-debug.txt`）：每步 找/动/等/查 + 结果码；不含文字内容（I3）。

## 6. 各平台流程（现在）

**微信单号视频号（wechat-task 0.8.4）**
1. App 侧：`runAllWechatTasks` 先过滤 `active && 微信 && name 不含「扫码」 && linkUrl 含 http`；只在**第一条任务前** `device.launch(com.tencent.mm)` 一次（若出现 `intentresolver` 选择器则点「微信」节点）。互不退。
2. 包：`backUntil 通讯录` → `let curId='当前号'` → `progressGuard` → `when !done` → `backUntil` → 点加号 → 扫一扫(`轻触照亮`) → 相册(`所有图片`) → 第1格（可3格重试）→ 完成 → `read ocrAllText(评论|重试)` 存 `qrHit1`。
3. `'评论' in qrHit1` 时按 actions 分流：
   - `task.actions.heart`：`read` 底部条 OCR 文本（region 0.90–1.0）→`tap` 爱心（`ocrAt{text:"评论",dx:-2.14,dy:-2.09,unit:"anchor"}`）→ wait 800 → 再 `read` → `lastnum(after)<lastnum(before)` 则再点一次（toggle 恢复）→ 进入 submit。
   - `task.actions.follow`：点底部商家名字（`ocrAt 评论 dx -0.647`）→ 半屏账号页(`私信`) → 点「关注」（`ocrText 关注 exact`，`unless 已关注`）→ wait 1500 → `read ocrAllText 已关注`（页面显示「√已关注」）→ `followed != ''` → submitProof + progressDone。
   - `!follow && heart`：直接 submitProof + progressDone。
4. 扫码失败 / 视频号页黑屏「轻触重试」→ `'评论' in qrHit1` 为假 → 跳过不记进度。

**抖音（douyin-task）**：切号（`acc != curNow` 时）→ launch URL → 关注/点赞/收藏（`task.actions`）、评论（豆包多批、humanize、分号发）→ `verifyText 分享` → submitProof → progressDone → back。进度键带 `instance:"main"`（抖音本无双开，只是键格式对齐）。
**小红书（xhs-task / xhs-comment）**：按注册元素找，支持系统分身与第三方容器（xhs-carrier-task）。

## 7. 站点会话

- Supabase（GoTrue）登录：`Client.login` → `Session(accessToken, refreshToken, userId, expiresAtMs=expires_at*1000)`；access token 1 小时。
- `SiteHttp`：带 Bearer；401 时 refresh 一次并重试，失败原样返回；刷新成功 `store.save` 新 token（rotation，用新的）。
- 取任务前若 `expiresAtMs <= now+10min` 主动 `refreshNow()`（原 60s）。
- 401 文案：「会话已过期，请重新登录（401）」；登录状态行在过期时显示「会话已过期，请重新登录：uid」。
- 站点前端（`index-Cv7hzENM.js`）：supabase-js `autoRefreshToken:true persistSession:true`；**退出登录 `K.auth.signOut()` 不带 scope → 该版本默认 `global`**（一台设备退出=全设备会话作废）。没发现新登录踢旧会话逻辑。

## 8. App 界面要点

- 按钮：跑一条小红书评论/互动任务、跑所有小红书任务（逐条）、跑所有抖音任务（逐条）、微信切号、切到指定微信账号、微信关注（当前视频页）、**跑微信视频号任务（当前号）**。
- 「测试模式（不写网站：不上传、不提交）」勾选状态存 SharedPreferences `ui/dryRun`，重建后保持（之前每次默认勾上）。
- 状态栏 `loginStatus`：未登录/登录中/已登录/会话已过期/登录失败。
- 悬浮「停」：左缘居中 36dp 半透明深灰，`TYPE_APPLICATION_OVERLAY`，可拖。

## 9. 测试

- `:core:test`（JVM，手写帧 + FakeDevice 脚本）：找法、预期、任务包校验（`shipped packs validate` 会校验 packs/ 全部文件）、Expr、Runner、ProgressMatrix、`WechatTaskTest` 等。当前 375 条。
- `:app:assembleDebug` 构建 APK（~150MB，含 OCR 模型）。
- 真机验证记录在 `docs/STATE.md`；任务卡 `specs/T-xxx`，回执 `reports/T-xxx`。

## 10. 现在还没有 / 已知缺口

见 [STATE.md](STATE.md) 的「未决与风险」与最近条目。架构相关的：
- 微信关注分支已通到 submitProof（真实上传需站点会话有效）；实际没有关注类任务，暂缓。
- 爱心计数判断（底部文本 lastnum before/after）已真机跑过一次（2026-12-17：④ 读→点→读→submitProof 成功）。
- 视频号页无无障碍树，全靠 OCR；名字可被截断、视频里可能有两个商家名（定位）。
- 进度键账号段 `当前号` 不区分微信号（单号模式的取舍）。
- 会话过期后 UI 文案依赖 `expiresAtMs`；刷新失败/被其他端 signOut 时需手动重登。
- `unless` 的可靠性、`ocrAt` anchor 跨机型迁移，未大规模验证。
