# 状态

现在到哪了、卡在哪、下一步做什么。**只写当前状态，不写理由**——理由在 `DECISIONS.md`，设计在 `ARCHITECTURE.md`。

更新规则：每次收尾覆盖这一段；历史版本看 git。

## 里程碑（2026-11-19 全部结束）

| | 状态 |
|---|---|
| M1 QQ | 结束。例外放行，最后一轮 24 次里 21 次正确（87.5%，原标准 ≥95%）。20 次连续验收不再追 |
| M2 夸克 | 结束。各起点单次通过，弹窗与多层返回已真机验证 |
| M3 微信 | 结束。前台、后台（虚拟屏）都单次跑通，20 次连续验收不再追 |
| M3 之后 | 完成：OCR 识别上 GPU、加速输入法、后台模式三档（角色 / shell / 前台） |

遗留（不阻塞，回访时补）：

- QQ probe 未覆盖的分支：频道 / 联系人 / 动态标签、私聊、群聊最后一条是文字、群相册或精华页、长按菜单的“复制 / 转发 / 多选”确认。
- 抖音偶尔 8 s 内没到前台；第 4 步偶发长按不出菜单。两者都是“下次失败时现场抓界面”，原因未查。
- 首屏检查用“包含”：会话预览里含“返回”会让第 1 步在首页按返回。
- 夸克书签页里的网站用无障碍点开会白屏，人手点正常，原因未查。
- 微信 `lastBubble` 只在 6 张截图上验证，真机没有逐类记录。

## 当前在做（2026-11-19）

- **规则层已定稿**：不变量分三层（I1–I4 禁止 / E1–E2 可声明例外 / U1–U3 需同意）；动作集解除输入与发送限制；完成凭证按账号逐张上传、成功即释放；节奏与相位在代码内按安装 UUID 派生；口令连续跳转约 15 次触发、约 1 小时恢复、只提示用户；运行进度（任务级续跑）待做。
- **site 层已恢复**：`Site.kt` / `Expr.kt` / `Http.kt` / `SiteTest.kt` 从 stash 取回，`tools/site-replica/` 一并回来（**已加入 .gitignore，不推送**）；`AgentService.kt` 相对基线净变化为 0（comment 层已剥离干净）。分支 `restore/site-layer`，**未提交**。`:core:test` 49 个用例 0 失败。
- **P0 已落地（2026-11-19）**：`core/site/` 的 `Client`——GoTrue 密码登录、token 刷新、任务列表，全部走注入的 `Transport`；`LoginTest` 7 条用例。`:core:test` 共 56 条 0 失败。**已对真实站点核实**：`expires_at` 是绝对 epoch 秒（与 JWT `exp` 一致，`exp-iat=3600`）；`tasks` 的 `id/name/platform/points/status/link_type/link_url/deadline` 全部返回，类型与 `Task` 一致。
- **P1 前置已摸清（2026-11-19，真实账号只读）**：40 条任务，4 条 `active`；平台 小红书 19 / 微信 11 / 抖音 10；跳转形式 `copy` 30 / `hyperlink` 8 / `image` 2。任务量写在名字里（至少三种写法），需客户端解析；`forward`（转发）暂不做；只处理 `status=active`。`image` 类是微信小程序码，实测 OCR 读不出、也没有可打开 URL，改为提示用户手动。
- **T-003A 已落地（2026-11-19）**：`core/media/` 的 `MediaLibrary` / `BinaryTransport` / `ImageInbox`（下载、命名、存入、删除，纯 Kotlin，`now` 由调用方传入），`ImageInboxTest` 4 条；`app` 的 `PictureLibrary` 用 `MediaStore`（`Pictures/PhoneAgent` + `IS_PENDING`，API 29+ 不申请存储权限）。`:core:test` 60 条 0 失败，`:app:compileDebugKotlin` 通过。不做“启动时清理相册残留”（用户判断没必要）。
- **T-003 B/C 已 probe（2026-11-19，Neo5 / 当前微信版本）**：`扫一扫` 页 `uiautomator dump` 报 **could not get idle state**（相机预览一直动，永远不静默）→ 这一步不能靠 `awaitSettle`；点相册后进的是 **`com.tencent.mm/.plugin.gallery.ui.AlbumPreviewUI`（微信自己的相册，不是系统 Photo Picker）**，其无障碍树为**单个空节点（bounds [0,0][0,0]）**，读不到任何文字/描述。相册第一格是「拍摄照片」按钮，第二格才是最新一张。结论：**B/C 两段只能坐标驱动 + 截图/OCR 校验**，失败即提示用户；坐标型补丁绑定屏幕尺寸与微信版本，正好由学习模式的补教机制接管。
- **T-003B 已落地（2026-11-19）**：`Frame` 加 `width`/`height`/`density`（带默认值），`Builtins` 注册找法 `at`——按距屏幕边缘的 dp 偏移给出坐标点，换机型不漂（百分比会漂）。`AtFinderTest` 7 条；`:core:test` 67 条 0 失败，`:app:compileDebugKotlin` 通过。Neo5 实测基准：相册图标 `right 38, bottom 140`；相册第二格 `left 132, top 122`。
- **T-003C 已落地（2026-11-19）**：新增预期 `ocrAnyText`（OCR 判断文字出现，任务包 `needs` 必须含 `ocr`），`at` 支持 `fallback` 候选偏移（同边、dp，越界跳过）。`:core:test` 76 条 0 失败。限制：`ocrAnyText` 暂不支持 `region`/`near`/`exact`，要用时照 `ocrText` 的写法补。
- **T-004 已落地（2026-11-19）**：`ocrAnyText` 除裸字符串/数组外也接受 `{"text","region","near","exact"}`，参数解析与 `ocrText` 共用 `ocrHits`/`match`。`:core:test` 79 条 0 失败。踩到的坑：把 `ocrText` 的 `screenshot ?: return null` 提前到 `area()` 之前，会让 dry run 跳过 `region` 格式校验，`CoreTest` 的 `badRegion` 用例才抓出来——只跑单个测试类会漏，必须跑全量。
- **T-005 已落地（2026-11-19）**：`core/quota/` 的 `parseQuota`——从任务名解析各动作目标数（`各N`、`N动作`、`共N→shared`、全角数字、别名），`QuotaTest` 6 条；`:core:test` 85 条 0 失败。已知边界：`各/共` 与单动作数字在同一分句混用（如 `50赞藏各100`）时，实现是“先吃整段各/共、再找单动作”，顺序决定覆盖关系，**没有用例背书**；遇到真实名字先脱敏再加用例。
- **T-006 已落地（2026-11-20）**：`Client.upload` 走 multipart（`file` + `dir`，`Authorization` + `apikey`），返回站点给的 `url`；`HttpRequest` 加 `bodyBytes`。`:core:test` 89 条 0 失败。**纠错**：任务卡没写端点，实现先按 `functions/v1/upload` 猜，与摸底记录里的 `functions/v1/tos-upload` 不符——已改为默认 `tos-upload` 并可传 `function` 覆盖。**未接线**：`Client` 新增的 `anonKey` 默认空串，`app` 侧还没有来源，真实调用前必须显式传入，否则上传会被站点拒绝。
- **T-007 已落地（2026-11-20）**：`Client.submit` 写 `submissions`（`task_id` / `user_id` / `image_path` / `source`，`Prefer: return=representation`），返回记录 id；空数组与非 2xx 都算失败。`:core:test` 93 条 0 失败。**core 侧的“一条龙”到此齐了**：登录 → 任务列表 → 上传 → 提交，全部有测试、都走注入的 `Transport`。
- **豆包已 probe（2026-11-20，Neo5 / 当前版本，四份树留在 `tools/probe/out/20261120-doubao/`）**：
  - 界面树**可读**（77–105 节点，按钮都带 desc：`创建新对话` `对话列表` `深度思考，已关闭`），不需要 OCR。
  - 输入框是 `EditText`（空时 `text="发消息或按住说话"`，bounds 随键盘在 `[155,2228][803,2351]` 与 `[33,1382][925,1505]` 之间变）→ `ACTION_SET_TEXT` 可用。
  - 发送按钮 `ImageView text="发送"`，**位置随键盘变**，必须用找法不能用 `at`。
  - 发送成功的干净判据：输入框从用户文字变回占位符 `发消息或按住说话`。
  - 回复结构随内容分化：**纯文本 → 单个 `TextView`**（实测 275 字一个节点）；带代码块/分点 → 拆成多段并出现 `查看完整内容` 折叠项。所以提示词要约束“只输出一句评论”。
  - 结束时机会自静默，`awaitSettle` 适用（与微信那些不停动画的页面相反）。
- **评论路线已定（2026-11-20，未实现）**：豆包生成文本、App 只负责输入与读回，模板兜底。不变量已加一条数据流向约束（口令可输入到声明过的 AI App；不含界面树/截图/OCR 文字；结果只在内存）。跑之前按包名检测豆包，**没装就提示并直接退回模板**，不中断整轮。缺两个原语：`type` 动作（`ACTION_SET_TEXT`，T-008）与读回复（`longestText` 找法 + 把 `save` 扩到屏幕步骤，T-009）。
- **文档重组**：`DECISIONS.md`、`STATE.md`、`INDEX.md`、`CONDUCTOR.md`、`specs/CARD.md` 已建；`PROJECT_STATE.md` 已删；去重完成（不变量 4→1 处、结构树 2→1、OCR 数字 2→1、后台模式理由 2→1）。

## 下一步

1. 提交 `restore/site-layer` 并合回 main（等用户）。
2. 文档去重：不变量 ×4、结构树 ×2、OCR 说明 ×4、后台模式 ×2 四组，待用户定“以哪份为准”。
3. hooks 暂缓：`git config core.hooksPath .githooks` + `scripts/docs_sync.py` 等文档定稿后再加。
4. 子智能体隔离：Claude Code 由 `.claude/settings.json` 的 deny 强制；Codex 只审不写，无读隔离。
5. 批量账号与完成凭证（`docs/research/next-phase-design-review.md` 4.5）：待真机 probe 抖音/小红书的切号面板，确认账号行可读后再定 `findAll` 的输入形态。

## 未决与风险

- **用户协议**：开发期不处理，只在小号上测试；公开发布前仍需查清。
- **“最新消息”定义（已定）**：列表第一行、聊天区最下面一条消息气泡。置顶会话、时间分隔条、撤回提示按这条规则照做或停下说明。
- **App 更新与任务包分发**：下载的任务包必须验签，由所有者或其签发证书的管理员分发。安卓联网权限安装时一次授予，“不把界面内容交给外部服务”靠代码集中在一处 + 开源审查。
- **跨机型**：只在 Neo5 上做，其他机型以后验证。
- **`takeScreenshot` 最小间隔**：Neo5 实测约 320–410 ms（首次 760 ms），间隔不够系统直接拒绝（错误码 3）。
- **测试夹具**：按 `fixtures/<app>/<screen>/<state>` 存脱敏后的树和截图；`FakeDevice` 按“动作→下一帧”脚本返回画面。
- **文档重复导致漂移**：同一条不变量现有 4 份不同措辞，改一处忘三处。去重完成前，任何规则变更以 `CLAUDE.md` 为准。
