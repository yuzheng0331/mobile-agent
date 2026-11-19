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
- **T-003 B/C 待真机**：先抓一次微信扫一扫页的界面树再决定找法——**相机预览区**大概率读不到（SurfaceView），**相册入口等按钮**可能可读；在抓树之前不写坐标。手机接上 adb 即可做。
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
