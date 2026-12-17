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
- **T-003 B/C 状态（2026-11-20 校正）**：**能力做了，流程没做**。`T-003b`（坐标 `at` + `fallback`，实测基准：扫一扫相册图标 `right 38, bottom 140`、微信相册第二格 `left 132, top 122`）与 `T-003c`（`ocrAnyText`）都是“给 B/C 准备的工具”，二者有任务卡与回执；但“下载图 → 存相册 → 扫一扫 → 选图 → 进小程序”这条链路**没有组装成任务包**，`ImageInbox` / `PictureLibrary` 至今**没有调用方**（只有定义和测试），也没在真机跑过。
- **孤儿声明（2026-11-20 实测，`scripts/orphans.py`）**：生产代码里没人引用的顶层类剩三个——`Client`（site 层：登录/任务/上传/提交全都没接线）、`ImageInbox` 与 `PictureLibrary`（小程序码流程没组装）。`Spake2Context` 已删。前三个属于“工具已备、流程未接”，钩子当**警告**跑，不拦提交。
- **清掉一个孤儿（2026-11-20）**：删 `app/src/main/java/com/flyfish233/crypto/spake2/Spake2Context`（无人引用的移植残留，`:app:compileDebugKotlin` 通过）。同时加 `F9` 检查：`DECISIONS.md` 出现删除行直接拦（实测删 1 行 → exit 1），`STATE.md` 删多于加只警告。
- **分层定稿（2026-11-20）**：`app` = 状态机（任务列表、调度、进度落盘、限流退避、汇总）；`pack` = 无状态流程（一条任务内的账号枚举、切号、动作、交卷）。循环任务在 app，循环账号在 pack。**账号集合按平台算**：抖音与小红书的号互不相通，进度键是「平台 + 账号」。
- **评论条数 N 可算（2026-11-20，已核实）**：表达式支持 `size(x)`（`Expr.kt:17`），所以 `max` 可直接写 `size(accounts)`；更简单的写法是评论阶段对账号数组再跑一次 `forEach`（不切号，每轮同一个号发一条），数组有 N 项就发 N 条，不必显式求长度。
- **T-013 已落地（2026-11-20）**：`core/site/SiteHttp` 把会话接到 pack 的 `run.Http`——自动加 `Authorization`、401 时刷新一次并重试、刷新结果写回 `SessionStore`，`userId` 跟随刷新。`:core:test` 119 条 0 失败。注意：`SiteHttp` 有两个独立 `Transport`（业务请求一个、`Client` 内部刷新一个），测试要分开脚本，否则刷新响应会和业务响应串台。
- **T-014 已落地（2026-11-20）**：Android 侧接线完成——`app/site/` 三个类（`PrefsSessionStore`、`UrlConnectionTransport`、`SiteConfig`+`SiteConfigStore`），`MainActivity` 加登录区，有会话时把 `SiteHttp` 传给 `Runner`；T-015 之后改为只填账号密码（站点地址来自 `BuildConfig.SITE_URL`，其余运行时发现）。`:app:compileDebugKotlin` 通过。真机已验证登录成功、重启后会话保留。
- **T-016 已落地（2026-11-20）**：新增 `submitProof` 动作与 `Proof` 接口——pack 只写 `{"do":"submitProof","with":{"taskId":"{task.id}"}}`，Runner 把它交给 app 的 `Proof.submit(taskId)`，失败原因原样上报；`proof` 为 null 时报“没有交卷能力”。`:core:test` 124 条 0 失败。
- **T-017 已落地（2026-11-20）**：`SiteProof` 实现 `Proof`——截图 → JPEG q80 → 上传到 `<uid>/tasks/<taskId>` → 写提交记录，上传后立即释放字节；`Runner` 加 `initial` 变量参数（内置 `me` 优先）。**额外修掉一个会话一致性风险**：`SiteProof` 原来持有会话快照，`SiteHttp` 刷新后两者会不一致；改为 `SiteHttp.current()` 现取，`MainActivity` 把同一个 `SiteHttp` 实例传给两处。`:core:test` 126 条 0 失败，`:app:compileDebugKotlin` 通过。真机待验：`submissions` 是否真出现记录、multipart 能否被 `tos-upload` 接收。
- **坐标清零 + 小红书链路（2026-12-02 晚）**：① 抖音包里两处 `at` 暂停**删掉**——实测视频播放中树是完整的（`关注/已点赞/未选中，收藏/评论326/分享` 全在），当初“必须暂停”是把 `uiautomator dump` 的 idle 报错误判了；② 小红书切号箭头改用 **`resource-id=changeAccountLayout`**（`UiNode.id` 一直有，只是没人用），包里 `"at"` 计数归零；③ `allText` 的噪音规则从“长度<2 丢掉”改成“只丢纯数字”——原来把一字账号名（`凤`）当计数器丢掉了；④ `LAUNCH_CHECK_MS` 1.5s→5s（豆包冷启动 3–4 秒）。
- **小红书实测到账号面板**：我 → 箭头(`changeAccountLayout`) → 面板 → `allText`+`skip` 读出三个号（凤栖/凤/苍梧）。**两处阻塞**：① 发评论要求**绑定手机号**（点「说点什么…」弹“根据国家法律规定，必须绑定手机号才能继续”）；② `launch 豆包` 被系统拦（vivo 后台启动限制，等 8 秒超时，`launch ... timed out; active=com.xingin.xhs`），而同一调用走 debug 探针能成功——怀疑和 BAL/前台 App 有关，未定位。
- **进度表接进评论链路（2026-12-02）**：新动作 `progressGuard` / `progressDone`，键是 `平台|账号|任务`，**账号用平台账号名**（`first(accounts)`），不再是网站 user id。抖音包已改：collect 之后查一次，已做过就整段跳过并给出原因；每条评论链路末尾记一次。小红书包 `packs/xhs-comment.json` 同结构（24 步）。
- **小红书包三个 finder 是 `[推测]`**：`我` 页的「设置」入口、设置里的「切换账号」、账号列表 `RecyclerView`——写的时候设备离线，没 probe。抖音侧同样结构已实测过，小红书要按真机改。
- **T-022 的人味层接进评论链路（2026-12-02）**：`lines`/`within` 之后加 `humanize(all, 7)`，`Humanizer` 不再是孤儿。评论文本现在会按固定 seed 加噪（错字/重复/多标点/断句/缺标点/颜文字，每条 ≤2 条规则），同 seed 可复现。`:core:test` 通过；**未真机跑**（设备离线）。
- **2026-11-22 额度策略**：Codex 的思考强度改由主控按档指定（T1 `low` / T2 `medium` / T3 `high`，不用 `ultra`/`xhigh`/`max`），并强制 `-c service_tier="default"` 绕开 `config.toml` 里的 `fast` 加速档（Plus 额度有限）。实测 `reasoning effort: low` 生效。
- **2026-11-22 落地通道实测**：`subagent_codex` 报 `product-error`（两次，含“回复 ok”）；**CLI 可用**——`codex exec -m gpt-6.1-sol -c model_reasoning_effort="ultra" --sandbox workspace-write` 实测横幅显示 `reasoning effort: ultra`，并成功在仓库里建了 `reports/codex-smoke.md`（验完即删）。规程已写进 `CONDUCTOR.md` §1。
- **2026-11-22 落地通道换人**：Claude Code 被 suspend，落地改由 Codex；审查改由 DeepSeek 子代理或主控自审。规程见 `CONDUCTOR.md` §1/§4，理由见 `DECISIONS.md` 同日那条。
- **评论真的发出去了，并且有硬确认（2026-11-22 01:34）**：加动作 `verifyText` 之后跑通——`第 4 步 verifyText：329ms SUCCESS` 表示评论文字确实出现在列表里；用户在真机上也看到了那条评论。**教训**：`tap` 的 SUCCESS 只代表点到了按钮，前几轮“全绿却没评论”就是这个假成功；现在发完必须在列表里看到那段文字。另外把长度校验从“整批作废”改成 `within(lines, 4, 80)` 过滤。
- **n 改为真实账号数并跑通（2026-11-22 01:00）**：恢复切号采集——`我` → 切换账号 → `collect` 面板 `RecyclerView`（排除「添加或注册」）→ `n = size(accounts)`。实测面板里只有 1 个账号（`ypc18`）＋ 1 行「添加或注册新账号」，所以 n=1；20 步全 SUCCESS，forEach 只跑 1 轮，说明 n 确实来自采集而不是常量。**没有再用盲按返回**：采完直接 launch 豆包，抖音停在账号面板也不影响后面用深链重开。
- **评论链路首次跑通（2026-11-22 00:11）**：`douyin-comment` 完整走完——新对话 → 输入 → 提问 → 发送 → 读回复（`after`/`before`/`skip` 三个参数把范围压到回复块，2970ms）→ 两道 assert 通过 → 抖音深链 → 评论面板 → **只发 1 条**（`take(all, n)`）→ 关面板，状态「完成」。前面几轮踩的坑按顺序：`重新生成` 在回复**下面**（单锚点取反了方向）、`复制` 命中提问里的口令（上边界被拉到 250）、检索提示条混进正文（加 `skip`）、豆包一次给 10 行且首行 52 字（`assert` 先拦、再放宽到 4–80 并用 `take` 只发前 n 条）。**更正**：一度把 40 秒读取超时归因于“豆包生成慢”，其实回复 4 秒内就好了——真正原因是 `复制` 命中提问里的口令把上边界拉到了 250，属锚点 bug，不是生成速度。
- **T-024 已落地（2026-11-21）**：`allText` 加 `below` 锚点（只取锚点下方文字，解决“把提问当回复”）；新动作 `wait`（`comment` 1–3 秒 / `reply` 固定毫秒）与 `assert`（表达式不成立即中止）；表达式 `fits(list,lo,hi)`；`lines()` 剥行首编号。死代码 `without` 已删除。评论包加了三道闸：先开新对话、等 8 秒再读、行数与长度不合格整轮不发。`:core:test` 156 条 0 失败。
- **T-023 已落地（2026-11-21）**：批量评论能力——新找法 `allText`（按 `region` 比例矩形拼接区域内文字，跳单字噪音）、表达式函数 `lines(x)`（多行拆数组，上限 200）。`packs/douyin-comment.json` 重写成七步：切号面板 `collect` 账号 → `n=size(accounts)` → 豆包按 `{n}` 生成 → `allText` 取整段 → `lines` 拆行 → 抖音 `forEach` 逐条发。`:core:test` 153 条 0 失败。
- **评论包三处 `[推测]` 待真机 probe**：`我` 标签、`切换账号` 入口、账号面板的 `RecyclerView` 容器——写的时候设备不在线，是按仓库里其它包的行文推的。另外 `allText` 的取词方式会连回复里的标点行一起拼进来，`lines` 只去空行、去不掉标题。
- **评论包已写（2026-11-21，未真机跑）**：`packs/douyin-comment.json`，12 步——豆包首页 → 输入框 → 贴 `{task.linkUrl}` → 发送 → 读最长文本存 `reply` → 抖音深链 → 暂停 → 评论面板 → 输入框 → 贴 `{reply}` → 发送 → 关面板。`CoreTest` 的「内置包校验」已把它跑过一遍。**未做**：跑满 N 条（N=账号数）要在 app 侧循环；评论不调用 `submitProof`（评论本身即凭证，避免与点赞凭证重复计数）。
- **T-022 已落地（2026-11-21）**：`core/text/Humanize.kt`——人味噪声（颜文字/缺标点/多标点/断句/重复字/同音错字，每条最多命中 2 条，全 seed 可复现）+ 长度分档（`bandOf` ≤10 / 11–20 / ≥21，`mixByLength` 按 3:5:2 取样、不足补档）。`:core:test` 146 条 0 失败。**注意**：任务卡验收里我给的例句字数算错了（写 10 字标成 MEDIUM），实现按公式走、与 comment-bot `gen.py` 的 `length_bucket` 一致。
- **提速与两个崩溃修复（2026-11-20 夜）**：`Cadence` 区间整体压到“比人快”（任务间隔 p50 2–3s、动作 p50 0.3–0.9s、评论 300ms±30%），并**删掉日评论上限**（用户决定优先速度）。任务包里三条 toggle 步骤加 `timeoutMs: 1200`，已做过的动作 1.2 秒就放弃而不是 5 秒。另修两个崩溃：① `launch` 的**角色/后台分支**也有裸 `startActivity`（只包过前台分支）→ 统一走 `startSafely`；② 取任务时没过滤平台，抓到微信 image 任务（`link_url` 为空）去开抖音 → 现在只挑 `platform=抖音` 且有链接的任务。
- **T-019 已落地（2026-11-20）**：进度表 `core/progress/Progress`——键是 `(平台, 账号, 任务)`，`isDone` 只认 `uploaded`；`SiteProof` 交卷前先查，命中就**不截图、不上传、不写记录**。`:core:test` 134 条 0 失败。账号维度暂时用 `session.userId`，等切号做了再换。
- **T-021 已落地（2026-11-20，替换 T-020）**：`Cadence` 三档节奏——动作间隔对数正态（均值按安装 UUID 派生 `[800,6000]ms`）、评论间隔 `1000ms±30%`、任务间隔 `[60,120]s`，另有相位 `[0,1800]s` 与日上限 `[20,40]`。上一版（指数分布 + 固定 1800ms）已按任务卡要求删除，不并存。`:core:test` 140 条 0 失败。
- **端到端首跑成功（2026-11-20 21:45）**：登录 → 拉任务 → 拼变量 → 深链 → 暂停 → 点赞/关注（按状态跳过已做的）→ 交卷。网站 `submissions` 实测出现 5 条 `source=manual` 记录，`image_path` 指向公开桶里本账号的图。轨迹：`launch SUCCESS（等 1109ms）/ 点赞 MISSING（已点过，跳过）/ 关注 SUCCESS（找 34ms）/ submitProof SUCCESS（3110ms）`。
- **这一段踩的五个坑（都已修）**：① 包里只写 `text` 或只写 `desc`，文案实际挂在另一个字段 → 每个动作两个都试；② **勾着“后台运行”时目标 App 在虚拟屏，主屏找法必然落空**（表现是 `WRONG_APP`）；③ `launch` 607ms 就报成功、抖音还在冷启动 → 给 launch 加 `expect` + 15s；④ 详情页播放中树不完整 → 包里先暂停；⑤ vivo 的跳转确认框 + 提示条 `BadTokenException` → 已捕获。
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
- **T-008 已落地（2026-11-20）**：`type` 动作（`Device.type` → `ACTION_SET_TEXT`），文字取自 `with.text` 并做变量替换；坐标目标返回 `ACTION_FAILED`，缺 `with.text` 或不是字符串在 `validate` 报错。`Validator.misplaced` 只对 `http` 和 `type` 放开 `with`。`:core:test` 97 条 0 失败，`:app:compileDebugKotlin` 通过。
- **T-009 已落地（2026-11-20）**：新增找法 `longestText`（跳过 `EditText` 子树，取最长文字，少于 8 字算未命中），`save` 从只限 `http` 放宽到屏幕步骤；文字经私有字段 `savedText` 中转、读完立刻清空，**不进 `StepTrace`**（I3）；坐标目标没文字时返回 `ACTION_FAILED`。`:core:test` 101 条 0 失败。坑：`when`/`let` 里不能写 `{reply}` 花括号——`fill()` 只展开 `with.text` 这类普通字符串，表达式里要写裸路径 `reply == '…'`。
- **抖音评论区已 probe（2026-11-20，Neo5 / 当前版本，树在 `tools/probe/out/20261120-douyin/`）**：树完整可读，且**带状态**——点赞 `未点赞，喜欢299.9万，按钮`、收藏 `未选中，收藏8.9万，按钮`、关注 `Button 关注`。评论输入框 `EditText '有爱评论，说点儿好听的'`；输入后出现 `TextView '发送'`（底部栏形态 `[888,2268][1044,2364]`，展开编辑形态 `[888,1312][1044,1408]`）；关闭面板 `ImageView '关闭'`。**未验**：点赞/收藏/关注点完之后 desc 的确切措辞（`已点赞`？`已选中`？）、关注按钮点击后的文案。
- **T-010 已落地（2026-11-20）**：新增找法 `class`（按 `className` 后缀匹配，多命中取面积最大）。用来替代“按占位符文字找输入框”——实测抖音同一面板两个入口的占位符不同（推荐流 `有爱评论`、详情页 `分享你此刻的想法`），类名 `EditText` 不变。`:core:test` 105 条 0 失败。
- **T-011 已落地（2026-11-20）**：`Device.launch(packageName, url)`，带 URL 时走 `ACTION_VIEW` + `setPackage`；`with` 放开给 `launch` 且只认 `url` 键；`validator` 还会检查 `url` 是字符串、多余键报错。`:core:test` 109 条 0 失败，`:app:compileDebugKotlin` 通过。**待真机确认**：`AgentService.launch` 原 shell 模式分支假定 `intent.component` 非空，带 url 时不填 component，现改为 `resolveActivity` 兜底——这条只保证编译通过，后台虚拟屏 + URL 启动的组合没真机验过。
- **账号现状（2026-11-20，用户确认）**：18 个号在 **iPhone** 上；Neo5 的抖音只有 1 个账号（切号页只有 `ypc18` + `添加或注册新账号`，实测）。所以 Android 侧的“多号轮换”暂时没有可测环境。
- **切号的硬约束（用户要求）**：必须**按账号名识别**并对照进度表跳过已做过的号，**不能靠坐标**——每换一个号，切号界面的内容都会变。落地还缺两样：把界面上的重复行读成数组的原语（`forEach` 只能遍历 JSON 数组，界面行读不出来）、以及运行进度表（`progress/<packId>.json`，目前只有设计未实现）。
- **评论模型（2026-11-20 定稿）**：阶段一每个号按任务名里出现的动作做点赞/收藏/关注（各一次，**只看种类不看数量**）；阶段二单个号连发 N 条评论。任务包不写动作开关，动作集合由名字里出现的动作种类决定。见 `ARCHITECTURE §1`、`review 4.5`、`DECISIONS` 同日条目。
- **小红书已 probe（2026-11-20，`tools/probe/out/20261120-xhs/`）**：界面树可读（首页笔记卡片带 `笔记 标题 来自作者 N赞` 的 desc）。**切号在「我」页昵称右侧那个无文字小箭头**（`ViewGroup` `[432,321][480,369]`，无 desc），点开是账号列表：每行 `ViewGroup` + 头像 + 昵称 + `小红书号 …`；**当前账号那行 `click=false`，其余 `click=true`**，可据此判断哪个是当前号。本机实测登录 3 个号（凤 / 凤栖 / 苍梧）。底部提示：更多账号去设置页「账号切换」管理。评论区结构尚未 probe。
- **T-012 已落地（2026-11-20）**：新增 `collect` 动作——把容器（如切号面板的 `RecyclerView`）的直接子节点读成字符串数组存进变量，`with.exclude` 可按子串跳过（如「添加或注册新账号」），空数组算成功。`Runner` 的中转字段从 `savedText` 泛化成 `savedValue: JsonElement?`，仍不进 `StepTrace`。`:core:test` 114 条 0 失败。坑：表达式语言没有列表字面量，测试里不能用 `when` 比较数组，只能靠 `forEach` + `type` 间接验证。
- **账号数 N 的来源（2026-11-20 定稿，分平台）**：抖音——读切号面板 `RecyclerView` 的行数；小红书——点昵称右侧箭头，读账号列表行数。两边结构都已探明，`collect`（T-012）已能真的从界面数出来。分身未创建（`pm list packages` 只有主包），包名与登录态未验。
- **抖音切号面板结构（2026-11-20）**：`RecyclerView` 的直接子节点就是账号行（`ViewGroup click=true`），行内第一个 `TextView` 是账号名、第二个是粉丝数，最后一行是「添加或注册新账号」。所以 `collect` 的规则可以写死：取容器直接子行、每行第一个文本、排除含“添加或注册”的行。
- **文档重组**：`DECISIONS.md`、`STATE.md`、`INDEX.md`、`CONDUCTOR.md`、`specs/CARD.md` 已建；`PROJECT_STATE.md` 已删；去重完成（不变量 4→1 处、结构树 2→1、OCR 数字 2→1、后台模式理由 2→1）。

## 2026-12-03 夜间：小红书互动链路打通

- **`packs/xhs-task.json` v0.4**：先用当前号做完（`progressGuard` 记昵称）→ 再按名字切到不是当前号的号 → 每轮开笔记、关注/点赞/收藏（`unless` 防重复）→ `scrollTo` 滚到「共 N 条评论 + 自己的头像」→ `submitProof` → `progressDone`。真机三个号跑完（测试模式，未上传）。
- **坐标**：`swipe`/`scrollTo` 支持 `unit: "fraction"`；dp 与像素的坑：`with.from/to` 一直是 dp，写成像素会点到屏幕外而手势仍报完成。
- **`scrollTo`**：树里有但屏幕外的节点不算命中；实测滚 4 次（1729ms）命中。
- **`needs`**：Runner 之前只认 `requires`，`needs` 是死字段；现改为 `requires + needs`。
- **`read`**：读界面文字不再用 `tap`（tap 会真点下去，小红书账号面板就是这样被误切号）。
- **失败文案**：`ifMissing`/`message` 走 `fill`，`{变量}` 会展开（列表用 `/` 连接）。
- **出厂包校验**：`ShippedPacksTest` 覆盖 `packs/*.json`；`wait` 步骤不接受 `intent` 这类 schema 外字段。
- **移除**：`recents` / `swipeOn` 两个动作（清最近任务会连前台 App 一起清，且实测在最近任务界面卡住）。

- **2026-12-03 收口**：小红书互动任务真机跑完三个号（苍梧/凤栖/凤），每轮 `read` 个人页昵称→`assert`→做动作→`scrollTo` 自己的头像→交卷→记账；`progress.xml` 三条齐全。抖音互动任务同构（v0.2）。修掉三个 bug：表达式花括号、`progress` 没传进 `Runner`、切号 `anyText` 假阳性。

- **2026-12-03 抖音收口**：`leftOf` 找法落地（真机 read 昵称 1.6s 命中）；douyin-task 两号跑完，`RUN end 完成 total=66628ms`，进度表 `抖音|ypc17`、`抖音|ypc18` 齐全。每轮收尾改为 `onStuck: ignore`（最后一个号之后不再回面板）。

- **抖音关注的状态不可读（2026-12-03 实测）**：视频页按钮 `desc` 关注前后都是「关注」，只有图标变化；作者主页才显示「已关注」。按用户要求关注在视频页做、不跳主页，防重复只靠进度表（`平台|账号|任务`）。点赞/收藏不受影响：树里分别有「已点赞」「未选中，收藏」。

- **抖音关注（2026-12-03 定稿）**：视频页点作者头像（id `user_avatar`）→ 作者页读「已关注」→ 只有未关注才点（unless 过滤已关注）→ `back` → 重新打开视频页 → 在**视频页**交卷。真机跑通：`RUN end 完成 total=92476ms`，两号记账。

- **unless 多词（2026-12-03）**：关注类 finder 统一写 `unless: 已关注|互相关注`，`Registry` 同时查 `text`/`desc`。真机复跑抖音两号：`RUN end 完成 total=83300ms`，进度表两条。

- **抖音关注的同名坑（2026-12-03）**：作者页同时有统计「0 关注」（`clickable=false`）和按钮「关注」（`clickable=true`）。关注 finder 现为 `{"text":"关注","exact":true,"clickable":true}`：`exact` 挡掉「已关注/互相关注」，`clickable` 挡掉统计标签。真机复跑 `RUN end 完成 total=92569ms`。

- **精简（2026-12-03）**：抖音去掉 3 个固定 `wait` 与 2 次多余 `launch`（关注块 `back` 已回视频页，不必重开），总时长 92569ms → 67049ms；三个包开头统一成 `back(ignore) → launch`（原来 `launch → back → launch` 三明治）。真机复跑：抖音两号 67049ms、小红书三号 87104ms，进度表齐全。

- **节奏参数源（2026-12-04 已改，待真机确认）**：新增 `InstallId`（SharedPreferences `install.xml`）生成一次性 UUID，`CadenceParams` 由它派生；`seed` 仍用 `nanoTime`，所以同一台机器参数稳定、每轮序列不同。真机确认方式：跑两次看 `install.xml` 值不变。

- **抖音评论链路首跑（2026-12-04 02:5x）**：`END 完成`。链路：读当前昵称→开面板→collect→（评论号==当前号则跳过切换）→豆包新对话→打字/发送双校验→读回复→开抖音链接→评论面板→打字→发送→verifyText→记账。进度表新增 `抖音|ypc18`。**N>1 未验证**：抖音面板当时只有 1 个登录账号（ypc17 已不在列表），所以只发了 1 条。
- **豆包锚点失效（2026-12-04）**：豆包这版工具条是纯图标，`before: "重新生成"` 在树里不存在 → 读回复块恒 MISSING。已删掉 `before`，改用 `skip` 过滤输入框/工具条文案。
- **debug 轨迹落盘（2026-12-04）**：`filesDir/last-run.txt` 记录每步耗时与停止原因（不含界面内容），logcat 被目标 App 刷屏时可用 `run-as dev.phoneagent.app cat files/last-run.txt` 读结果。

- **小红书评论链路（2026-12-04 03:0x）**：走到编辑器就停——`tap 说点什么` ✔、`type` ✔、`tap 发送` 找不到按钮。真机确认屏幕是「绑定手机号才能继续」的墙（三个号都没绑）。失败文案已写明这一点，不再像脚本 bug。

- **N=2 已确认、但只发 1 条（2026-12-04 03:3x 实测）**：用临时诊断断言打印出 `accounts = ypc18/ypc17`（n=2），却只跑了 1 轮评论。原因在**豆包给的条数不足**：包里只断言 `size(all) >= 1`，`take(all, n)` 取不到 2 条就静默少发。待改：让豆包多写 2 条（n+2）并把断言提到 `size(all) >= n`，不足则中止而不是少发。

- **一个号发 N 条已达成（2026-12-04 18:4x）**：抖音两号（`ypc18/ypc17`）→ n=2 → forEach 跑两轮，每轮 `verifyText` 都通过，`END 完成`。关键修正是**去掉固定 sleep**：把读回复块的 `timeoutMs` 放到 40s，实测 19.5s 才等到锚点（原来 20s 正好卡线）。另加 `assert size(all) >= n`，豆包给不够就明确中止。

- **#7 后台授权自动恢复（2026-12-04）**：`MainActivity.retryRoleRestore()` —— 勾了后台运行且 `lostRole` 时，先 `AdbLauncher.start`（配对过就自动连），再 `Background.restoreRole`；失败每 30s 重试，最多 10 次，都不行才留提示。**真机未验证**（本机还没配对，`Shell.server` 为空）。
- **#5 小程序码 A 段接线（2026-12-04）**：debug 探针 `--es do image` 走 `ImageInbox(stage)` → `PictureLibrary`，真机得到 `content://media/external/images/media/1000001644` 与 `/sdcard/Pictures/PhoneAgent/probe-20261204-104759.jpg`。B/C 段（扫一扫 → 相册 → 选图）**未打通**：扫一扫页面已能进（发现→扫一扫，坐标 540,793），右下角相册图标定位在 (964,2311)，但点击不打开选图器，待继续 probe。

- **扫一扫入口与相册按钮（2026-12-04 19:0x probe）**：入口两条都通——「发现→扫一扫」(540,793) 与「微信→右上角加号→扫一扫」(902,615)；两条进的是同一个 `BaseScanUI`。**相册按钮点不动**（点/按压均无响应），同时**相机预览全黑**（只有一条绿线）。怀疑扫描器未初始化导致相册入口失效，不是坐标问题。仓库里从未有过扫一扫相关代码，B/C 段仍属未组装。

- **扫一扫相册（2026-12-04 20:xx 修正）**：相册图标真实坐标 **(950,2080)**——之前按截图换算成 (964,2311) 低了 230px，所以「点了没反应」。实测：扫一扫 → 相册图标 → 「所有图片」网格 → 选第一格 → 预览态（右上「完成」）→ 完成 → 进入 `MMFTSImageRecognitionUI`（图片识别/搜一搜），**不是扫码解码**。B 段（进相册并选中）已通；C 段（选中后拿到小程序码结果）还需要一张**真实小程序码**图来验证，1x1 测试图无法判别。入口两条都可用：加号→扫一扫(902,615)、发现→扫一扫(540,793)。

- **扫码包打通 B 段（2026-12-04 20:1x）**：新包 `wechat-scan-album`（6 步）真机 `END 完成`——微信 → 加号 → 扫一扫 → 相册 → 第一格 → 完成，最后停在 `MMFTSImageRecognitionUI`（测试图是 1×1 白点，识别不出东西属正常）。每步都有 OCR 版面守卫。关键修正：坐标从 `bottom` 改成 `top`（Frame 高度不含导航栏，`bottom 107` 落到错位置导致点了没反应）。**C 段未完成**：拿到真实小程序码后才会出现“打开小程序/进入商品页”的结果页。
- **交卷屏指纹（2026-12-04）**：`xhs-task` 交卷前 `verifyText 条评论`、`douyin-task` 交卷前 `verifyText 分享`；两包真机复跑均 `END 完成`。

- **扫码比例坐标 + 真机识别成功（2026-12-04 20:4x）**：`at` 支持 `unit:"fraction"`（有 `AtUnitTest` 三条），`wechat-scan-album` 五个点全部改比例：加号 (0.926,0.037)、扫一扫 (0.835,0.256)、相册 (0.880,0.867)、第一格 (0.131,0.140)、完成 (0.907,0.051)。真机 6 步全 SUCCESS，最后微信打开 `WebViewUI`（当前那张是**普通链接码**，不是小程序码，页面显示 `form=activity&activityId=…`）。C 段只差“小程序码 → 进小程序页面”这一跳的验证。

- **微信切号（2026-12-04 探明入口，2026-12-05 00:xx 未跑通）**：入口在**设置列表最底部**——`个人资料 / 账号安全 / … / 更多 / 聊天 … / 插件 / 帮助与反馈 / 关于微信 / **切换账号** / 退出登录`，首屏看不到，必须滚动。设备上共 5 个微信账号（旧城 genshinimpact19547、三三来了 xyf563005=当前、爱茵茵 13329484631、三三来了 787015247、浪漫之声 +6593458785）。切号页提示「轻触头像以切换账号」。OCR 实测能读：设置 / 更多 / 聊天 / 切换账号 / 退出登录 / 关于微信；**读不出：个人资料 / 通知**。新包 `wechat-switch-account` v0.3（OCR 锚点 + dp 坐标）与 App 输入框/按钮已写，但**真机没跑通**：第 2 步点「我」后 expect `设置` 一直不成立、轨迹停在第 1 步（疑似 OCR 与 `awaitSettle` 互卡：OCR 结果抖动导致永远不“静默”）。

- **微信切号真机打通（2026-12-05 00:0x）**：`wechat-switch-account` v0.3 六步全 SUCCESS、`END 完成`，当前账号从 `三三来了(xyf563005)` 切到 `爱茵茵(面板标识 13329484631 / 登录后 wxid_jallqlxdsyg912)`。踩到的坑：`at` 用 (972,2322)px 超出无障碍 Frame 高度（不含导航栏）→ `IllegalStateException: at: every candidate is out of bounds`，改成 `top 767`（2301px）后正常；为此给 Runner 加了**单步 60 秒硬超时**，避免期望永不成立时一直磨。切号面板第二行是「登录标识」不一定是手机号（五个号里两个是微信号、一个是境外号）。**待补**：切后校验目前只靠“面板关闭+回到微信主界面”，要做“昵称必须等于目标行昵称”需要新增「读 OCR 文本」的能力。

- **`ocrLine` 找法（2026-12-05 01:xx）**：`{"ocrLine":{"region":[l,t,r,b]}}` 读出区域那一行字，`read` 可存值；三条单测（正常/空白算没命中/无识别器算没命中）。这是微信切号后做“昵称校验”的前置能力。

- **扫码包兼容「拍摄照片」（2026-12-05 20:1x）**：微信相册第一格**有时**是「拍摄照片」（昨天截图里没有、今天有），它一出现最新图片就被挤到第二格，硬点第一格会开相机。新找法 `ocrCellRight`（OCR 认出「拍摄照片」→ 右移一格）作为首选，找不到才退回第一格的比例坐标；真机验证：相册不再点到相机，扫码后微信进入 `FinderSelfUI`（视频号页面）。**待确认**：这条 `weixin.qq.com/sph/…` 链接打开的是视频号的「我的」页，不是商家主页，路由方式还要再探。

- **微信视频号关注流程探明（2026-12-05 20:2x，手动验证）**：扫码 sph 链接 → `FinderShareFeedRelUI`（视频页，**树是空的：1 节点 0 文字**）→ 点左下角商家头像 (90,2256) → 弹出商家半屏页（`泉州德化万达广场` + 绿色「关注」+「私信」）→ 点「关注」→ 按钮变「已关注」。OCR 实测：视频页读得到 `关注`(381,2236)、`泉州德化万`(183,2239)、`评论`(956,2284)；半屏页 `关注`→`已关注` 后位置不变 (209,1276)。**坑**：「已关注」包含「关注」，必须 `exact:true`，否则二次点击会取消关注。新包 `wechat-follow-account` v0.1 已写并过校验，但**没跑通**：它假设起点是视频页，从 App 按钮直接跑时微信不在前台 → `WRONG_APP`。

- **本地二维码（2026-12-05 21:5x）**：`core.qr.QrCode` 字节模式编码器，与 Python `qrcode` 逐格对拍通过（两组：29×29 掩码 3、21×21 掩码 0）；App 侧 `QrPng.render`（白底黑块 + 4 模块静区）→ `PictureLibrary.saveImage`，真机实测 29×29 / 2515 B / **222 ms** 写入相册 `content://media/external/images/media/1000001677`；探针支持 `--es do qr --es text <url> [--ez release true]` 用完即删。**未通**：用这个二维码跑扫码包，微信落在 `FinderSelfUI`（视频号「我的」）而不是视频页 `FinderShareFeedRelUI`——同一条链接第一次扫能进视频页，后面几次都进「我的」，需要再查（可能是账号/加载时序）。

- **跨设备坐标（2026-12-05 22:xx）**：三个微信包的坐标统一成「横向比例 + 纵向从底边」（`{"at":{"left":0.9,"bottom":0.012},"unit":"fraction"}`），按钮类一律 `ocrText`（预览「完成」、半屏页「关注」exact、切号面板的登录标识）。实测踩坑：`bottom 0.038` 落在 tab 上沿外（tab 中心离 frame 底边只有约 15px），改 `0.012` 后「我」标签一次点中（OCR 读到 `设置`）。扫码包第 6 步原来是坐标点「完成」，二维码被直接识别、没进预览页时这一下会点到视频页右上角菜单、把页面带到「我的」——起因就是多按了这一步，现在改成 OCR 找「完成」，找不到就不点。真机复跑：`END 完成`，落在 `FinderShareFeedRelUI`（视频页）。

- **微信全链路（2026-12-05 22:xx）**：新包 `wechat-task`（11 步）已生成，`core:test` 220 条全绿；真机跑到**第 4 步扫码成功、进入视频页**（`FinderShareFeedRelUI`），**第 7 步点头像失败**（`NO_EFFECT`×2）。定位到两个事实：① 视频页底部操作栏的竖直位置**随文案变**（泉州德化万达那条头像 y=2256，顺德印象城这条 y≈2178）；② 同一条链第二次跑的是**另一条任务**（`task.url` 取到了别的任务），那条视频页上手动点 (90,2178) 与点名称 (280,2178) 都**没有**弹出账号页——说明这个「分享页」类型不带账号入口。新找法 `ocrAt`（T-030，以「评论」文字为锚点左移）已落地并接进包，但这页 OCR 读不出「评论」（22 框里没有），锚点落空后退回比例坐标也点空。**下一步**：用泉州德化万达那条任务复跑，确认这条链在“有账号入口”的视频页能走完；再决定「分享页」类型是否需要改用顶部作者入口。

- **微信关注包真机跑通（2026-12-05 22:5x）**：`wechat-follow-account` 七步 `END 完成` —— launch 回到视频页（OCR 认「评论」）→ 点那一栏里的**名字**（`ocrAt`：以「评论」为锚点左移 0.647 屏宽）→ 账号页弹出（OCR 认「私信」）→ 点「关注」exact（已关注则跳过）→ wait「已关注」→ wait「私信」→ submitProof。踩到的两个坑：① `verifyText` 查的是无障碍树、微信树是空的，断言全部换成 `wait`+`ocrAnyText`；② 关注包引用 `{task.id}` 时从调试按钮跑会被「需要一条任务」拦住、根本不启动，改成固定 taskId 才能单独跑。

- **坐标校准与去冗余（2026-12-05 23:5x）**：实测无障碍 Frame = 1080×**2319**（屏幕 2400 减 81px 导航栏），比例坐标按 2319 重算：加号 0.039、扫一扫 0.265、相册图标 **0.897**（原来 0.867 会落到 2011，差 69px）、第一格 0.145。关注包删掉与第 3 步 `expect 私信` 重复的 `wait 私信`（7 步 → 5 步）。真机复跑：扫码包落视频页、关注包 `END 完成`，两包均无固定 sleep。

- **微信全链路跑通（2026-12-05 23:5x）**：`wechat-task` 十步 `END 完成` —— launch → 加号 → 扫一扫 → 相册 → 选图 → 完成 → 点那一栏的名字（`ocrAt` 锚「评论」）→ 账号页 → 点「关注」exact → wait「已关注」→ 交卷；结束时前台 `FinderShareFeedRelUI`，临时二维码跑完即删（`ls /sdcard/Pictures/PhoneAgent/` 为空）。链路包现在从 App 输入框取链接（T-032），不再依赖站点任务。

- **微信暂时下线（2026-12-05 23:5x，用户决定）**：正常运行路径短路，调试按钮保留。留下的缺口（回来时按这个清单接）：
  1. 扫码任务（`(糖)20扫码`）没接——C 段只在普通链接码上验过，缺一张真小程序码；
  2. 视频号的点赞/收藏/评论没做（图标无文字，点赞只能读数字变化做弱验证，评论要输入框）；
  3. 切号包没接进 `wechat-task`（多账号轮转需要）；
  4. 微信包没有 `progressGuard`（关注幂等，点赞不幂等，重复跑会翻转）；
  5. 交卷只跑过测试模式，真实上传没验；
  6. 零固定 sleep、坐标比例按 Frame 2319 校准，但平板/横屏没适配。
- **清理（2026-12-05）**：删掉临时包 `wechat-reach-feed`（为量坐标临时建的）与无调用方的找法 `ocrLeftmost`（T-033，测试 223→220）。

- **豆包启动不稳已修（2026-12-06 00:0x）**：根因是缺 `SYSTEM_ALERT_WINDOW`——没有它，后台 `startActivity` 被 BAL 挡掉却不报错。已在清单声明、加了授权入口，用户授予后真机验证：抖音占前台时启动豆包成功（前台变为 `com.larus.nova/...MainActivity`）。`launch` 现在会校验目标是否真到前台，失败返回 false 而不是假装成功。

## 多账号策略（2026-12-06 定）

用户分三类，行为不同：

| 用户类型 | 小红书怎么办 | 开关 |
|---|---|---|
| **R1 用了系统应用分身**（vivo/小米自带） | 勾 `skipXhs` → **短路小红书自动化** | 系统分身由系统调度，比我们快；跨用户我们也看不见 |
| **R2 普通用户** | 走 App 内切号，小红书 3 个号 | 不勾开关 |
| **R3 自用（我）** | 本体 3（自动）+ 系统分身 3（人工）+ 容器 n（自动） | `skipXhs=false`、`useContainerXhs=true` |

待办：
- 开关「我用了应用分身」→ 小红书任务短路（未实现）
- 容器方案实测（未开始）：装容器 → 里面装小红书 → 探针报「前台包名 + 节点数」→ 有节点可适配，无节点只能 OCR

- **容器分身实测结果（2026-12-06 01:4x）**：悟空分身真实包名 `info.red.virtual`（外壳 `com.excean.gspace`），引擎 **DroidPlugin**。用户已在其内建了 `0-小红书 / 1-小红书 / 2-小红书` 三个分身。点「打开分身」后**成功启动小红书登录页**，`uiautomator dump` 得到 **28 个带文字的节点**（微信登录 / 手机号登录 / 其他登录方式 / 用户协议 / 账号找回），所有节点 package 统一是 `info.red.virtual`。结论：**这条路可行**——容器里的 App 能被无障碍读写，与 vivo 分身（跨用户、完全不可见）本质不同。代价：① 包名统一成容器包，`requires` 要放行、且要靠界面文字区分是哪个 App 的分身；② 详情页有「提示安装包有误！」警示，里面的小红书可能是旧包；③ DroidPlugin 2016 年后停更、靠厂商维护，页面自带「修复 黑屏、闪退、打不开」。**下一步**：让用户在 0-小红书 里登录一个号，再由探针验证能否跑互动任务。

- **系统分身为什么不能自动化（2026-12-06 02:2x 实测）**：`pm list packages --user 999` 只有 **7 个包**（settings / intentresolver / android / webview / dev.phoneagent.app / sdkplugin / permissioncontroller），**没有 launcher**——vivo 的分身用户不是一套完整桌面，只是给分身 App 挂载的壳；`am switch-user 999` 切过去会是没有任何桌面的会话。无障碍服务只在**当前用户**绑定：用户 0 在前台时，999 里的窗口我们的服务看不见。所以 R3 里系统分身那 3 个号只能人工（或接受“切用户期间手机不可用 + 应用数据分两套”）。本体 3 + 容器 n 不受影响，可以全自动。

- **小红书收口（2026-12-06 04:2x）**：两个开关已实现并真机验证——勾选「我用自己的应用分身管小红书」(skipXhs) 后，`跑一条小红书评论任务`、`跑一条小红书互动任务` 两个固定按钮和所有 `xhs-*` 包按钮**一起消失**（T-035 只盖住包列表，T-036 补齐固定按钮）；`useContainerXhs` 默认关、关时 `xhs-container` 包按钮不出现。装完必须 `am force-stop` 再启动才是新版（今天踩过：装了但 `lastUpdateTime` 没变）。**R2 全量验收未做**：站上小红书任务是 150 赞藏的大单，跑完约需 30 分钟以上，等排时间。

- **容器里有小红书了（2026-12-06 02:2x）**：用户在悟空分身 `0-小红书` 里用手机号登录成功（账号 `Memes蓝蓝哦`，小红书号 95544256912），登录后首页有 **162 个带文字的节点**、package 全为 `info.red.virtual`——可像普通 App 一样驱动。新包 `xhs-container` v0.2 三步真机 `END 完成`：launch 悟空分身 → 点「0-小红书」→ 点「打开分身」→ 落在容器内小红书首页。**下一步**：在容器里做实际动作（点赞/关注）。难点是任务给的是 `xhslink` 短链，容器未必接 VIEW 意图，可能要改成在小红书内搜索。

- **容器不能接链接（2026-12-06 02:4x 实测）**：三种方式都不通——https 深链和 `xhsdiscover://` 都是 `unable to resolve`，`ACTION_SEND` 只弹容器的分享选择器。结论：**容器里无法按任务链接定位到具体笔记**，所以 R3 的容器只能承担“不依赖链接”的动作（搜商家名 → 进账号页 → 关注 / 给该账号的笔记点赞收藏）。要按链接精确操作那条笔记，容器这条路走不通。

- **两处结论更正（2026-12-06 19:2x，用户实测指出）**：① 容器能否微信/QQ 授权是个体差异——悟空不行、**影分身可以**，我之前按品类断言是错的；② 系统分身能否被驱动**未验证**，我说“不能”只依据机制、没有实测，且把“启动不了”的现象当了结论。改法：承载方式改成「探测驱动」（包名 / 节点数 / 登录方式 / 能否被驱动），结果落表后由任务路由查表，不再预先假定。**待做的判定实验**：给计算器开 vivo 分身 → 采四个证据（前台包名、`ps -u999`、`uiautomator dump`、frame 探针）。

- **系统分身可以自动化（2026-12-06 20:0x 实测，推翻旧结论）**：给夸克开 vivo 分身 → 选择「Ⅱ·夸克」→ 分身以 `u999_a330` 运行、前台是 `u999` 的 ActivityRecord，而**我们的无障碍读到 `pkg=com.quark.browser nodes=78`**，并用 `click '同意并继续'` 成功操作（节点 12→61）。结论：跨用户**不影响可见性**（vivo 把窗口显示在当前显示上），我此前“系统分身不能自动化”的判断作废。新事实带来两个待办：① 启动分身要处理 `DoubleAppResolverActivity`（选「Ⅱ·xxx」）；② 同一包名两个实例，进度表需要区分“本体/分身”，且 R1 的「用分身就短路」这条设计需要重新评估（既然能驱动，可能不该短路）。

- **§6 三条路线重写（2026-12-06 20:3x）**：按实测能力重排——R1 有系统分身的用户**默认只跑本体**（`useOwnClone` 默认关，不抢前台），愿意可勾选把分身纳入；R2 本体切号；R3 自用 = 本体 3 + 系统分身 3 + 第三方分身 n，全自动。扩容顺序定为**先系统分身、再第三方分身**（系统分身免费、QQ 可登录、同包名、已实测可驱动）。**下一步实现**：`launch` 遇到 `DoubleAppResolverActivity` 时选「Ⅱ·xxx」，并把“本体/分身/容器”记进进度表键。

- **分身实例启动能力（2026-12-06 20:4x 真机验证）**：`{"do":"launch","app":…,"with":{"instance":"clone"}}` 会处理双开选择器并点「Ⅱ·夸克」，结果前台是 `u999 com.quark.browser/...BrowserActivity`、进程只有 `u999_a330`。两个新坑记录：① 分身**首次启动**会弹系统权限框（标题就是「Ⅱ·夸克」请求发送通知），包要能点掉；② 选择器每次启动都会出现（除非系统记住了选择），所以 `instance=clone` 必须每次都走这条分支。隔离确认：`instance` 缺省时行为不变（T-038 的 9 条用例覆盖），普通用户路线不受影响。

- **小红书系统分身真机验证（2026-12-06 23:3x）**：用户已给小红书开 vivo 分身，`pm list packages --user 999` 出现 `com.xingin.xhs`。`launch com.xingin.xhs with.instance=clone` → 前台 `u999 com.xingin.xhs/.index.v2.IndexActivityV2`，包内 `END 完成`。分身里是全新安装：隐私协议页（14 节点）→ 通知权限框（标题「Ⅱ·小红书」）→ 登录页（微信/手机号/其他登录方式，16 节点）。**QQ 授权可用**：点「其他登录方式 → QQ登录」唤起 `com.tencent.mobileqq/com.tencent.open.agent.PublicFragmentActivityForOpenSDK`（user 0），账号列表有凤栖/苍梧/凤/浪漫之声/时年——说明系统分身能跨用户调起 QQ OpenSDK，这是容器做不到的。**卡在这一步**：选账号后跳 QQ `LoginActivity`「添加QQ授权账号」要密码，密码不代填，需人工完成一次。

- **系统分身能接链接（2026-12-06 23:4x 实测）**：`xhsdiscover://item/<id>` 发过去会弹 vivo 的「打开方式：小红书 / Ⅱ·小红书」，选分身 → `u999 com.xingin.xhs/com.xingin.matrix.notedetail.NoteDetailActivity`，72 个节点（标题/话题/说点什么/点赞数俱全）。**所以按链接的任务，系统分身做得了**（容器做不了 Intent，但能用剪贴板 —— 见下条）。
- **容器用剪贴板接链接（2026-12-07 用户实测）**：把链接复制到剪贴板，容器内的小红书会自己识别并跳转。我之前只测了三种 Intent 就断言“容器不能接链接”，结论过宽。**待实现**：`clipboard` 动作（写剪贴板），流程改成「任务链接 → 写剪贴板 → 切到容器 App → 等它自己弹跳转」。
- **R3 的 6 个号全自动已具备（2026-12-07 00:4x）**：① 本体：`xhs-task` 原有能力；② **系统分身**：`launch` + `with.url=xhsdiscover://item/<id>` + `with.instance=clone`，包内真机 `END 完成`，落在 `u999 com.xingin.xhs/...NoteDetailActivity`；③ 剪贴板：`clipboard` 动作写入成功（22ms），探针读到长度 13 与写入一致（不打印内容）。**下一步**：把 `xhs-task` 复制出分身版（加 `with.instance=clone`）、进度表键加实例后缀、再把「本体 3 + 分身 3」串成一轮轮转。

- **分身跑任务的两个卡点（2026-12-07 03:5x）**：① 分身里 `resource-id` 全部混淆 → 主包按 id 读昵称失败（`第 4 步 read MISSING`），已建 `xhs-task-clone`（`needs:["ocr"]` + `ocrLine` 读昵称区域）；② 但该包引用 `{task.appUrl}`/`{task.id}`，从调试列表跑会被「这条包需要一条任务」拦住——**只能由站点任务触发**，而站点按钮目前固定编辑 `xhs-task`（主包）。**下一步（App 改动，派 Codex）**：勾选「跑分身」时，`跑一条小红书互动任务` 走 `xhs-task-clone`；否则走 `xhs-task`。

- **分身跑任务：进行到最后一步（2026-12-07 05:5x）**：`xhs-task-clone` 从站点按钮跑起来了 —— 步骤 1-3 通过、**第 4 步 OCR 读昵称成功**；第 6 步内层 `launch`（切号后重开链接）失败在**双开选择器标题是「打开方式」**，T-044 已补上这个判据 + 3 秒轮询，但**尚未真机复验**（后续几次触发都没点到按钮，运行未启动）。**下次第一件事**：复跑一次 `xhs-task-clone`，确认第 6 步内层 launch 能过。

- **研究单 R-001 回来了（2026-12-07 21:1x，agy carbon-high，611s）**：`0_resource_name_obfuscated` 是 **AAPT2 编译期资源名折叠**（AGP `enableResourceOptimizations` / `--collapse-resource-names`）的常量，**不是 vivo 改包**（改 arsc 会破坏 v2/v3 签名校验）。分身与本体共用同一 `codePath` 与原签名（分身里能做签名校验的 QQ 授权可作旁证）。**最可能的解释**：本体那次读到明文 id 是 **2026-11-20 的样本**，而分身观测在 12-06/07——期间小红书升级过，所以现在**本体可能也已经混淆**。若成立，主包按 id 读昵称在两边都会失败，`xhs-task` 要整体改成 desc/OCR。**待复核（设备离线）**：① 同一时刻 dump 本体「我」页看 id 是否也混淆；② `pm path --user 0/999` 是否同一 APK；③ 报告 §三 给了 4 步非 root 验证命令。

- **R2 生产包已失效（2026-12-07 22:4x 实测，重要）**：小红书 9.57.0 把 resource-id 折叠成 `0_resource_name_obfuscated`，**本体和分身一样**（本体 152 节点只剩 3 个 id）。`xhs-task`/`xhs-comment` 里 4 处 id 定位全部失效 → 普通用户的小红书任务从 12-05 起就跑不通。可用锚点：`desc='头像,<昵称>'`、文本昵称、`我/首页/消息` tab 的 desc。**修复方向**：昵称改用 `desc` 前缀 + `in` 判断（表达式已支持 string in string），切号行与滚动目标改用文本/desc；不一定需要全包开 OCR。`xhs-task-clone` 的“分包”理由随之作废。

- **id 依赖已清除（2026-12-07 05:4x）**：三个小红书包里 5 处切号箭头从**比例坐标改成树点击** —— `{"rightOf": {"desc": "头像"}, "clickable": true, "allowBlank": true}`（T-046，agy 落地，5 条用例）。昵称改 `desc="头像"` + 断言用 `in`；评论滚动目标改 `desc="评论框"`；夹具 `CommentAccountTest` 同步改成 desc 节点。`core:test` 250 项全绿。**待真机验**：`packs/qa-arrow.json`（进我页 → 树点击箭头 → 期望出现「小红书号」），多次触发都没让运行真正启动（App 未在前台/点到了桌面），需一次干净的复跑。

- **小红书锚点全部真机通过（2026-12-07 22:1x）**：`qa-arrow` 包两条路径都 `END 完成`——默认（main）自动关选择器进本体、`instance=clone` 进分身；第 3 步 `rightOf(desc=头像, clickable, allowBlank)` 命中切号箭头（main 554ms / clone 361ms）。**坐标已从三个包里全部移除**。顺带修掉一个环境坑：我曾经把我们的 App 也装进 user 999，导致每次 `am start` 都弹双开选择器、App 永远起不来——已 `pm uninstall --user 999 dev.phoneagent.app` 移除。`packs/qa-arrow.json` 留作冒烟包。

- **切号定位定案（2026-12-08 00:2x 真机）**：一击版与两步链版都落在 `ChangeAccountDialogActivity`。关键判据是 **class**（箭头是 ViewGroup、昵称是 TextView、二维码是 ImageView）——几何（谁右边/纵向重叠）单独用会点错。冒烟包 `qa-arrow.json`（一击）、`qa-chain.json`（两步链）留作回归。**下一步**：用新的昵称/箭头找法整条跑一次 `xhs-task`（站点任务），确认第 4 步读昵称、第 9 步切号全过。

- **xhs-task 整条首次跑通（2026-12-08 05:2x）**：`END 完成` —— back→launch→我→读昵称→进笔记→scrollTo→submitProof→切号→下一轮，一轮走完。关键修复：`launch` 选择器窗口 1.2s（实测 1s 内出现）、箭头改一击版（`rightOf desc=头像 + class=ViewGroup`，不依赖昵称）、滚动改 `minImages:2`。**待定**：`minImages` 会把表情/@ 图标算成头像，条件易提前满足（首次 0ms 通过），是否收紧（例如只数带 clickable 或无 desc 的、或限定在输入行区域）等user决定。

- **小红书评论输入行的提示文案共四种（用户实测汇总，2026-12-08 06:4x）**：`让大家听到你的声音`、`爱评论的人运气都不差`、`有话要说，快来评论`、`留下你的想法吧`。交卷前定位「我的头像」就用这四条做锚点：
  `{"leftOf": {"text": "<提示>"}, "class": "ImageView", "blank": true, "overlap": true}`
  正文里的表情是文字（`❤️`、`[偷笑R]`），不会产生 ImageView；但界面图标（点赞/收藏/评论/抢首评/表情/@）都是空白 ImageView，所以**不能靠数个数判断**（`minImages` 已因此降级为备用，不再用于交卷前判定）。

- **我的头像定位已真机验证（2026-12-08 08:2x）**：`qa-avatar` 冒烟包（launch 任务笔记 → scrollTo 我的头像）`END 完成`，找法 = 四条提示文案任一句左边那个无字 ImageView（`leftOf` + class=ImageView + blank + overlap）。`minImages` 计数法降级为备用——它会被界面图标满足，证明不了「看到我的头像」。另：切号「没成功」是假象——进度表里 `小红书|凤栖/凤/苍梧` 三个号都已 `uploaded`，循环按设计跳过。

- **切号机制真机验证通过（2026-12-08 09:5x）**：`qa-switch` 冒烟包走「我 → 箭头 → 面板 → 点另一个号 → 回我页 → 读昵称」，第 1 轮全 SUCCESS 且断言 `after != before` 成立；实测账号从 `苍梧` 变为 `凤栖`（小红书号 42047785410）。第 2 轮失败是冒烟包自身问题（切号后落在 ReactNative 页面，包里没等页面就绪），不是产品缺陷。站点那条任务（946b5715）三个号都已 uploaded，所以整任务跑只会跳过笔记与切号，属设计行为。

- **包的收敛与运行历史（2026-12-08 16:5x–18:5x）**：删掉 `xhs-task-clone`（分身专用，理由已作废）与 `qa-chain`（两步链不再用），包数 17 → 15；`MainActivity` 不再按「跑分身」切包，两种实例统一走 `xhs-task`。新增运行历史：每次运行开始归档上一份轨迹到 `files/runs/<时间戳>.txt`（留 20 份），界面新增「最近的运行」按钮。**真机验证**：点 QA-ARROW 后 `files/runs/20261208-163931.txt` 生成，按钮显示 `last-run.txt` + 前几行。**未做**：分身/本体的自动选择（现在仍靠「跑分身」勾选，规则待用户定）。

- **分身识别方案已定，未实现（2026-12-08 18:3x）**：改用 `LauncherApps.getProfiles()` + `startMainActivity(component, profile, …)` 直启，不再解析下拉选择器（R-002：`Ⅱ·` 前缀只是 vivo 的；小米同名、ColorOS 可改名、三星/华为同名加角标）。产品决定：`auto` **本体优先**；拿不到 profile → 提示「无法跑分身，可以只跑本体」，不静默降级。数量：单 profile 内单 App 只允许 1 个克隆，**多分身只能来自多个 profile 或第三方容器**，profile 枚举天然支持 N 个。**未决**：用户朋友的机器能开 5 个分身——需确认机型与功能名（多 profile 还是虚拟化多开）。

- **多分身查实（2026-12-08 18:5x，R-003）**：原生支持 >1 分身的 Android 系统只有**摩托罗拉国行/联想**（MYUI 3.0–7.0、ZUI 14–16，「应用六开」= 1 本体 + 5 分身，实测用户 `900..904`，全是 `CLONE` profile、`parentId=0`）；鸿蒙 NEXT 框架支持 5 但非 Android，我们的 APK 跑不了。其余 8 家原生 1 个，叠第二空间最多 3 实例。**设计不变**（profile 枚举天然支持 N 个），只把实例键从 `main/clone` 改成 `userSerial`，进度键加该维度。**未决**：Moto 上无障碍能否看见全部 5 个分身待真机验。

- **实例键泛化（2026-12-08 19:4x）**：进度键与选路从 `main/clone` 二值改为按 **userSerial** 标识实例，以兼容摩托罗拉国行「应用六开」（1 本体 + 5 分身，全部是 CLONE 类型 profile、parentId 为 0）；其余厂商原生仍是 1 个。详见 `reports/R-003-multi-clone.md` 与 DECISIONS 同日条目。

- **实例接口已铺好（2026-12-08 21:4x，T-057）**：`core` 新增 `Instance` / `InstanceCatalog`，`Runner` 接受可选实例目录，`launch` 支持 `main|clone|auto` 选路（`auto` 本体优先；`clone` 无分身时失败并给出「无法跑分身，可以只跑本体」），枚举为空或目录为 null 时完全走旧的系统选择器路径。`Validator` 接受 `auto`。290 条测试（新增 10 条）。**未做**：App 侧 `LauncherApps` 真实枚举与 `Device.launchInstance` 直启；进度键加实例维度。ARCHITECTURE 新增 §3.5 记录模型与选路规则。

- **三段实例实现全部落地并真机验证（2026-12-08 23:0x）**：
  ① T-058：`LauncherAppsCatalog` 枚举 —— 真机输出 `[main(serial 0, 本体), u10(serial 10, 分身)]`；`launchInstance` 直启非分身 App 成功（410ms）。**真机反例**：vivo 上直启**分身**仍被拦成 `DoubleAppResolverActivity`，研究单 R-002 说的「直启可绕过选择器」在 vivo 不成立。
  ② T-059：进度键加实例维度（`platform·instance·account·task`，缺省兼容旧键）+ 直启后复用选择器处理。303 条测试。
  ③ 真机两路验证：`qa-inst-clone` → key 含 `clone`、前台 `u999`；`qa-inst-main` → key 含 `main`、前台 `u0`。
  **观察**：launch 耗时约 11.8s（直启 + 选择器轮询 + 重试），后续可优化。冒烟包收敛为 `qa-route-main`（普通用户）/ `qa-route-clone`（分身用户）/ `qa-route-noclone`（降级提示）/ `qa-arrow` / `qa-avatar` / `qa-switch`。

- **launch 耗时压到 1.9s（2026-12-09 00:0x，T-060）**：原来 11823ms，拆解出三处重复等待——`AgentService.launch` 两次各等 1500ms 前台、`Builtins` 轮询 1200+1500ms、`attempt() || attempt()` 整体重跑。改法：前台是 `com.android.intentresolver` 就立刻返回；单次 attempt，只在点不到选择器项时重试**选择器处理**，不重发 startActivity。真机：分身 1914ms、本体 1867ms，冒烟包 `qa-inst-clone`/`qa-inst-main` 都 `END 完成`。305 条测试。**坑**：`assert` 表达式不支持空字符串字面量，`who != ""` 会抛 `cannot read`；改用 `size(who) > 0`。

- **「起来抖音」的真因已修（2026-12-09 00:0x，T-062）**：launchInstance 在 url 非空时先启动组件、再发 ACTION_VIEW，两条 intent 打架把 vivo 选择器顶掉，点击落空 → 选择器超时消失 → 系统恢复上一个前台任务（当时是抖音），所以看起来像启动了抖音。改成「给了 url 就只发一条 ACTION_VIEW」。修后整条 xhs-task 跑通：launch 1937ms、submitProof、切号、END 完成；进度键迁移生效（凤栖与凤 已 done 被跳过，只跑苍梧）。

- **ARCHITECTURE 已按「只落本体+系统分身」收敛（2026-12-09 01:5x）**：§3.5 定义三类实例（`main` 已落地 / `clone` 已落地 / `container` 未落地仅预留 id 形式 `container:<包名>`），选路 `auto` 只在本体与分身之间选；§6 改为「账号容量 + 承载能力 + 用户分档」，机制一律指向 §3.5。同步修掉四处不同步：容器无实例位置、`Ⅱ·` 前缀被当通用机制、`useOwnClone`/`useContainerXhs` 与 `instance` 的关系缺失、进度键分隔符与代码不符。

- **一轮编排已实现（2026-12-09 02:4x，T-063）**：`core` 新增 `roundPlan` / `roundSummary` / `runRound`；App 的「跑一条小红书互动任务」改为按实例序列执行（`useOwnClone` 勾了就是 `[main, clone]`，本体在前），实例间回桌面 + `force-stop` 目标 App 复位，单实例失败不中断整轮，结束显示「本轮：本体 x 个号完成，分身 y 个号完成」。314 条测试。**未做真机验证**（设备离线）。

- **切号根因已修，一轮编排真机跑通（2026-12-09 05:5x）**：根因是 `lines()` 把 `155.03` 当列表序号剥成 `03`（`Expr.kt` 的正则），而非读取/时序/区域问题——此前 `read`、`lines` 的独立断言都通过，只有进入循环才暴露。修后真机一轮：本体 3 个号（已 done 跳过）+ 分身 3 个号（155.03 跳过、155.02 与 155.01 各跑完笔记并 submitProof），`END 本轮：本体 3 个号完成，分身 3 个号完成`。另：`read` 改为不复用上一帧（动画中间态），账号读取加了长度守卫与 expect。

- **清空进度整轮重跑 6 个号全通过（2026-12-09 04:4x）**：进度表清空后一轮跑完本体 3（苍梧/凤栖/凤）+ 分身 3（155.01/02/03），进度表 6 条 `uploaded`，`END 本轮：本体 3 个号完成，分身 3 个号完成`。过程中修掉两处自己引入的问题：① 长度守卫 `size(accRaw) > 12` 会误伤本体（中文短名），已删，只留 `lines(accRaw)` 非空守卫；② 一次 `前一轮` 里 155.03 的 `scrollTo` 报 `WRONG_APP`（前台不是小红书），未复现，留观察。

- **容器路线可用（2026-12-09 19:0x，E2 影分身）**：`com.oin.multix` 里小红书可读节点（28）、可点击、QQ 授权能唤起宿主 QQ；**跳链接只能走剪贴板**（系统深链 `VIEW`/`SEND` 均 `unable to resolve`），流程是「写剪贴板 → 进容器 → 点『查看笔记』」。代价：启动分身先播 2 段字节广告（约 20–30s），需要关广告预处理。**待办**：在容器里登录一个号，把「链接 → 笔记页」整条验完。

- **容器路线定版：影分身 + 二维码（2026-12-09）**。`xhs-container` v0.2.0 改为 `com.oin.multix`，入口「我 → 扫一扫 → 相册 → 第一格」；App 对声明 `needs:["qr"]` 的包会在跑前把 `task.url` 写成二维码进相册（原先硬编码只给 `wechat-task`）。真机已验：本体二维码扫进 `DetailFeedActivity`（与深链同一页，93 节点可读），所以**容器路线不需要重写找法**。**待验**：容器内需先登录（现在停在登录页）。**工作资料（Shelter，user 10）判定**：能建、能克隆，但 shell/adb 完全无权限访问（`SecurityException`），我们的无障碍服务也在 user 0，无法驱动它；且微信/QQ 在主资料，跨资料 OAuth 被拦 → 只能手机号登录。故不用于自动化。

- **容器路线改回悟空（2026-12-10 05:0x，用户实测）**：影分身 `com.oin.multix` **不可用**——手机号登录弹「网络环境异常」，QQ/微信授权点「同意」无反应（我用宿主 QQ 授权页复现）。悟空分身 `info.red.virtual` 手机号**登录成功**、节点可读（38–162），`xhs-container` v0.3.0 改为「悟空 + 二维码进笔记」，落 `DetailFeedActivity` 与本体一致。**工作资料（Shelter user 10）**：能建能克隆，但 shell 无权限访问（SecurityException）、无障碍在 user 0 看不到，只能手动用。

- **悟空分身多开已落地（2026-12-10 06:2x，T-064）**：新包 `xhs-container-task`（一个分身一个号，无切号循环）＋App 的「悟空分身（逗号分隔）」输入框与「跑一条容器互动任务」按钮；按分身逐个跑，实例键 `container:info.red.virtual#<分身名>` 保证两个分身互不顶掉；每个分身跑前重写一次二维码。用户当前在悟空里登录了 2 个号（`0-小红书`、`1-小红书`）。320 条测试。**待办**：用一条真实站点任务跑通一轮（站点会话需重新登录）。

- **容器内「扫一扫 → 相册 → 笔记页」打通（2026-12-10 00:1x，真机实测）**：悟空分身 `0-小红书` 里 我 → 扫一扫 → 相册 → 第一格 → 落到笔记页（92 节点，`广州·秋鹿广场` / `关注` / `说点什么...` / desc `暂停`、`已播放到0分6秒`）。**两个前置权限**（一次性）：容器要 `CAMERA`（我 → 扫一扫）与照片访问（相册）；未给时表现为「点相册没反应」/「没识别出二维码」，不是点击失效。**容器相册第一格坐标与本体不同**：容器 (187,425)、本体 (150,645)，包内已按容器坐标修正。二维码必须是相册最新一张（App 每次运行前重写）。

- **容器选型改判：分身大师（com.qihoo.magic）优于悟空（2026-12-12 真机实测）**。分身大师每个分身是**独立外壳包**（`com.qihoo.magic.dMHa…_101`），可以直接 `monkey -p <外壳包>` 启动，不必点容器界面；无障碍可读 107 节点、可点；剪贴板提示正常（「查看笔记/下次再说」）；QQ 授权用户实测通过。系统深链仍 `unable to resolve`。**免费额度**：分身大师 1 个、悟空 2 个（用户实测）。**破解判定**：两者均 360 加固（`libjiagu`），静态改需脱壳；公开的「永久 VIP 版」（1ting v4.6.2）经 apksigner 比对，证书与官方完全一致（`22bdbba4…`）=官方旧版换标题，不是破解包；vivo 拒绝降级安装（`INSTALL_FAILED_VERSION_DOWNGRADE`）。公开的分身大师 VIP 解锁方案需 root，本机 BL 锁不可行。

- **分身槽位编排已跑通（2026-12-12 真机，5/5 槽位全通过）**：用户号位=本体+系统分身6个、悟空2、西游2、小X 1，共11个（当前登录10）。新包 `xhs-carrier-task` v0.3.7 + App「分身槽位」多行配置 + 「跑一条分身互动任务」，一轮按槽位执行：`clipboard(链接+槽位后缀) → 打开承载 → 点「查看笔记」→ 关注/点赞/收藏 → 交卷 → 记进度`。四条硬经验：① 剪贴板内容**触发即消耗**，每次必须写不同内容（用槽位后缀）；② 弹窗只在启动小红书时弹一次；③ 容器详情页要用左上角返回箭头（`back` 会触发「再按一次退出」）；④ **包可见性**：新承载必须同时加进 `AndroidManifest` 的 `<queries>`，否则 LauncherApps 看不到、launch 直接失败（小X的 `com.bly.dkplat` 就是这个问题）。

- **插件窗口的剪贴板弹窗：UI 树可读、坐标无偏移（2026-12-12 实测，推翻“只能死坐标”的猜测）**：在小X独立包（`dkplugin.mnq.nmk`，插件壳 `com.bly.chaos.plugin.stub`）弹窗可见时同刻对比——我们服务 `find` 得 `查看笔记` Box(165,1669)-(915,1780)、`下次再说` Box(411,1792)-(669,1918)，与 `uiautomator dump` 的 bounds **完全一致**。两者 y 区间不重叠（1780 < 1792），故“点了下次再说”不是落点偏移，最可能是**弹窗入场动画未结束就发手势**。修法：点之前先 `read` 一次等节点稳定（包 v0.3.8 已加，2 处）。

- **小X 改为“直接启动”，不再有广告（2026-12-12 23:05 真机，5/5 复跑通过）**：独立包 `dkplugin.mnq.nmk` 经 LauncherApps 可直接拉起，不必再从 小X 界面点分身；前提是 `<queries>` 含 `com.bly.dkplat`（该包的启动组件是宿主别名）。在包内为“点查看笔记”前加一步 `read` 等弹窗稳定后，5 槽位总耗时 32.6s，failures=0。
- **今晚多次“找不到节点”的真因是无障碍服务崩溃（2026-12-12 实测）**：`dumpsys accessibility` 出现 `Crashed services:{dev.phoneagent.app/...AgentService}` 后，`capture()` 里 `windowsOnAllDisplays[0]` 为 null、`rootInActiveWindow` 也为 null（日志 `wins=-1 roots=0`），于是任何 `find` 都返回 no such node，表现为“时好时坏”。重新开关一次无障碍立即恢复（`wins=4 roots=4`）。已加固：`capture` 整体 try/catch（异常不再带崩服务，日志 `capture crashed: …`）+ `healthy()` 判活。排查要点：遇到大面积 no such node，先看 `dumpsys accessibility | grep Crashed`。

- **两次剪贴板弹窗 = launch 重复启动（2026-12-13 真机定位）**：`launch` 用 `rootInActiveWindow` 判就绪，插件式承载（小X stub）常报 null → 判定失败 → `repeat(2)` 再启动一次 → 目标 App 二次冷启动 → 弹窗出现两次。已加窗口判据：`windowsOnAllDisplays` 里出现目标包且在活动态即视为启动成功（日志 `ready via windows`），不再重启。同时包 v0.4.0 修掉一处自造 bug：`read` 存的是文本，用 `!popup` 当布尔会在运行期抛 `"…" does not represent a Boolean`，整轮直接判失败。

- **剪贴板弹窗的存在窗口比预期短：不要拆成 read + tap 两步（2026-12-13 真机）**：西游#1 轨迹 `read 49ms SUCCESS` 紧跟 `tap 找 40s MISSING` —— 读到后弹窗已消失。包 v0.4.2 已删掉单独的等待 `read`，改由 `tap` 自己轮询（找到即点，中间不留空档）。容器分支另补一次「返回」（可能连开两层详情页，一次返回会停在详情页导致找不到分身名）。

- **容器插件窗口：手势 tap 无效，ACTION_CLICK 有效（2026-12-13 真机对照）**：剪贴板弹窗可见时，同坐标 `adb shell input tap 540 1724` 能进笔记；我们原来 `tap` 走 `AccessibilityService.dispatchGesture`，在西游/小X 容器里 `NO_EFFECT`/点不到。改走 `ACTION_CLICK`（新动作 `click`，T-066，含最多 4 层可点祖先回退）后实测进笔记成功。经验：容器内的**弹窗/插件窗口**用 `click`；容器自己界面（分身列表等）用 `tap` 仍正常。另：剪贴板内容做唯一化时链接本体不能改动（`…/o/xxx2` 会让小红书不认），要在**前缀**加差异。

- **`wins=null` 是另一种坏状态：服务 bound 但拿不到窗口（2026-12-13）**：反复用 `settings put secure enabled_accessibility_services` 切换会把服务切到"bound 但 `windowsOnAllDisplays` 为 null"，此时 `dumpsys accessibility` 显示 Bound 且 Crashed 为空，但所有 `find` 都 `no such node`、launch 也没有 `fg0`。判活：探针 `do=find` 会把 `wins=N [包名:类型…]` 写进 `files/probe.txt`；`wins=null` 即坏。恢复：把 enabled 置空 → 等 3s → 重新写入 → 等 6s（重绑后实测 `wins=4`，随后 `find` 命中弹窗、`click` 成功进笔记）。教训：排查顺序应为 ①`Crashed services` ②`wins` 是否为 null ③再看找法/坐标。

- **小X弹窗“出现又消失”＝launch 二次启动（2026-12-13 外部采样定案）**：轮次跑到小X时，外部每 2 秒采样显示：第 2 秒 `find 查看笔记` 命中 `Box(165,1669,915,1780)`，第 4 秒即 `no such node`，而该轮 `launch` 仍耗时 13s（`动 7737 / 查 5063`）。原因：`startInstanceMain` 的 `repeat(2)` 在 `rootInActiveWindow` 为 null 时判定失败 → 第二次 `startMainActivity` → 第一次弹出的剪贴板提示被顶掉，而剪贴板已被消耗 → 之后 40s 都找不到节点。修法：`startInstanceMain` 与 `launch` 一样，窗口列表里出现该包即视为启动成功（日志 `launchInstance … ready via windows`）。

- **小X 槽位打通（2026-12-13，3/3 全绿）**：完整根因链是四层叠在一起——① 剪贴板内容每轮完全相同 → 小红书读过一次就不再弹（修：`task.stamp`，每轮唯一）；② 弹窗在启动后 10–20 秒才出现，而 `click` 只等 8 秒（修：等 45 秒）；③ `startInstanceMain`/`launch` 判定"没起来"会二次启动，把第一次的弹窗顶掉（修：窗口列表命中即成功）；④ 活动窗口 root 为 null 时整帧 `packageName=null` 被误判 `WRONG_APP`（修：T-068 `isForeign` + foreground 回退）。另：`click` 改为跨最近 4 帧查 `AccessibilityNodeInfo`（节点来自更早的帧，直查必然落空）。排障已经内置：`files/runner-debug.txt` 记录每步开始与每帧 `pkg/nodes/prompt/unchanged`。

- **小X 槽位端到端跑通（2026-12-13，节点命中而非坐标兜底）**：轨迹 `launch 8.7s → click 找 6ms SUCCESS → read 说点什么 56ms → 关注/点赞 → submitProof`，诊断 `step 3 click` 紧跟两帧 `prompt=true`。决定性改动是**launch 的 `expect` 加入「查看笔记」**：弹窗只在启动后约 1–8 秒存在，而原来的 expect 要等 feed 载入（约 5 秒），等 launch 返回时弹窗已被销毁。配套四条（缺一不可）：剪贴板每轮唯一（`task.stamp`）、`launchInstance` 只启动一次、前台判定加"窗口列表出现该包"回退、click 跨最近 4 帧查节点。小X 槽位配置为 `standalone|dkplugin.mnq.nmk|`。

- **槽位扩到 4 个且全绿（2026-12-13）**：当前配置
  ```
  container|info.red.virtual|0-小红书
  container|info.red.virtual|1-小红书
  container|com.xmei.xiyoufs|0_小红书
  standalone|dkplugin.mnq.nmk|
  ```
  西游此前被判"不稳定"，实为同一组时序问题（launch 等 feed、弹窗寿命 1–8 秒、二次启动）；v0.5.4 修完后西游一次通过：`第 5 步 tap 点分身 → 第 7 步 click 查看笔记(找 4722) SUCCESS → read 说点什么 186ms SUCCESS → 关注 → submitProof`。

- **微信多号轮转（2026-12-14 夜～15 凌晨，真机）**：`wechat-task` 升到 v0.6.1。改动与原因：① 所有 `launch` 改显式 launcher intent（`getLaunchIntentForPackage`）——隐式 intent 在 vivo 有系统分身的包上每次都弹 `DoubleAppResolver`；② 4 个 `launch` 里只有进每个号前那一个无条件，其余包进 `when task.inst == 'clone'`（当前号已跳过切号，不再反复弹选择器）；③ 微信轮结束不再 force-stop 微信（下轮直接用活着的微信，避免冷启动）；④ 切号分支跳过时 `afterMeRaw` 未定义会整轮抛异常 → 主块 `let` 里给 `afterMeRaw = curMeRaw` 初值；⑤ 表达式里裸写的 `评论 in qrHit1` 被当变量名 → 改 `'评论' in qrHit1`；⑥ 点「设置」前加 800ms wait、expect 放宽为 「更多|设置|账号与安全」；⑦ 扫码前先点底部「微信」tab 回聊天列表（四个 tab 页都有「通讯录」，`backUntil 通讯录` 会停在「我」页）。**真机跑通到**：违规号 xyf563005 走完 扫一扫→相册→完成→视频号页 OCR 得「轻触重试」→ 按设计跳过不记进度；下一号 13329484631 切换后弹 `LoginPasswordUI` 需密码。**调试基础设施**：`ocrall` 探针原来先 `capture()` 后 `useOcr(true)`，帧里没有截图 → 永远 0 框；改为先 `useOcr(true)` 再 capture（`useOcr` 只是给 recognizer 赋值，OCR 在 capture 时跑）。`dumpsys activity exit-info com.tencent.mm` 可区分「微信子进程 SIGNALED」与「主进程 FORCE STOP」。

- **用户实测（2026-12-15 03:0x）**：① **海外手机号微信账号可以用二维码解析**（能正常进视频号）；② 微信账号 **13329484631 触发了微信风控，提示「检测到外挂」**，切换到它时出现 `LoginPasswordUI`（要密码登录）——当轮反复 force-stop 微信后出现的，怀疑频繁杀进程会触发安全验证（未证实）。

- **用户实测（2026-12-15 16:3x）**：凌晨 03:4x–03:5x 的多号轮转（13 分钟内 5 个号、4 次切号、4 次扫一扫）之后，**04:24 又有账号被微信风控「检测到外挂」**；此前单号任务包（不切号）没有触发。多号高频切号 + 扫一扫是主要嫌疑。**修复方向（待做）**：切号之间加长冷却（≥30–60 分钟）、恢复 `cadence`（包里很多步骤写了 `cadence:false`，动作间随机 300–900ms 被关掉了）、减少重试/返工。

- **用户决定（2026-12-15 16:4x）**：微信**只做单号任务包**，停掉多号轮转（切号频率是风控主因，代价是每次封号）。`wechat-task` 升到 **v0.7.0**：去掉 `forEach accounts` 枚举与切号分支；流程改成 `backUntil → launch → 点我 → read curMeRaw → read curId（读「微信号」）→ 点底部微信 tab → progressGuard(account={curId}) → when !done → 扫一扫/相册/第1格/完成 → read qrHit1(评论|重试) → 有「评论」才关注并 submitProof/progressDone`。按钮改名「跑微信视频号任务（当前号）」。防封控参数：`AgentService.press/swipe` 落点抖动（元素内 ±35% 上限 36px）、按压时长 70–140ms 随机、滑动 ±16px/±15% 时长；`wechat-task` 删除 9 处 `cadence:false` 恢复随机间隔。

- **微信单号 + 视频号爱心（2026-12-16 22:5x）**：`wechat-task` 升到 v0.7.5。要点：① 去掉「我」页/微信号读取，流程变 `backUntil 通讯录 → let curId="当前号" → progressGuard → when !done → 扫码 → 视频号 → 按 actions 分流 → submitProof`；② `actions.heart`（微信平台任务名含 ❤/❤️/爱心）→ 在 `'评论' in qrHit1` 块的**最前面**加一步 `ocrAt{text:"评论", dx:-2.14, dy:-2.09, unit:"anchor"}`（爱心在底部栏「评论」左 3 格；`region [0,0.85,1,1]`），点完爱心后 `submitProof`（不关注）；③ `actions.follow` 才走原来的「点名字→关注→已关注」；④ 包内 launch 删除，App 在**第一条任务前** launch 微信一次，若前台是 `intentresolver` 就点「微信」节点（`firstTask` 参数 + `firstRun` 变量）；⑤ `ocrAt` 新增 `unit:"anchor"`（dx/dy 以锚点 OCR 框宽高为单位）与 `region` 支持；⑥ Validator 的 `task.actions` 增加 `heart`；⑦ `WechatTaskTest` 改为单号断言（但 `curId` 断言仍未跟上 0.7.5，需改）。**真机验证**：三条微信任务（②③④）点爱心后 submitProof SUCCESS；④③ 手动补跑后 posted，② 被 guard 跳过；出现过分身选择器、`WRONG_APP`、爱心点完变红 38 等症状均已定位。**未收口**：爱心 toggle 无状态判断（需靠数字变化或颜色）；`当前号` 固定账号段不区分微信号；会话 1 小时过期、测试模式每次重建默认勾选；按钮一次跑全部 active 微信任务（未按「扫码」/无链接过滤）；`docs` 本条之前几轮（单号包改造 0.7.0–0.7.4）只在聊里记过。

- **微信单号收尾（2026-12-17 15:4x）**：`wechat-task` **0.7.8**。① 测试模式 CheckBox 写入 SharedPreferences("ui"/dryRun)，重建后保持上次状态；② 微信任务过滤：`status==active && platform==微信 && !name.contains("扫码") && linkUrl.orEmpty().contains("http")`（2 处）；③ Expr 新增 `num(s)`（取字符串里的数字→NUMBER）与 `lastnum(s)`（最后一个数字串→NUMBER）；④ 爱心计数判断：在 `task.actions.heart` 块里改为 `read ocrAllText region [0,0.90,1,1.0]`（底部栏文字）→ 存 `bottomBefore`，点爱心→wait 800→再 `read` 存 `bottomAfter`，`when lastnum(bottomAfter) < lastnum(bottomBefore)` → 再点一次爱心（恢复被 toggle 掉的状态）——不再依赖猜的数字区域；⑤ 401 错误文案改为「会话已过期，请重新登录（401）」（`Client.kt` 的 `siteError`）；⑥ 取任务前的主动刷新阈值 60s→600s（3 处 `60_000L`→`600_000L`）；⑦ 启动恢复会话时若 `expiresAtMs` 已过，登录状态显示「会话已过期，请重新登录：<uid>」；⑧ `WechatTaskTest` 断言修好（let 没有 action；progress 步数 ≥2；curId 字面量单引号）。**未真机验证**：0.7.8 的爱心计数判断、关注分支（0.7.4 起没跑过，现网 3 条微信任务都只带 ❤ 不带「关」）。**站点前端逆向**（index-Cv7hzENM.js）：supabase-js `autoRefreshToken:true, persistSession:true`；前端退出调用 `K.auth.signOut()` 无 scope → 该版本默认 `scope:'global'`（任一端退出=全设备失效）；没有发现「新登录踢旧会话」的逻辑。

- **微信视频号关注链路（2026-12-17 17:xx–18:5x，真机）**：`wechat-task` 0.8.4。发现：① 视频号页底部栏「评论」左边 0.647 屏宽是商家名字（`ocrAt 评论 dx-0.647` 能点到）→ 进**半屏账号页**（有「私信」「关注」）；用户确认点底部名字即可进半屏页，**不要用左下角头像死坐标**（0.076,0.046 本机能开但跨机型不牢）；② 半屏页未关注时按钮文字是「关注」，点了变「√已关注」（OCR 带 √ 前缀）；③ **read 用 `ocrText` 找法存不到文本**——Runner 取 `hit.value.node?.text`，ocrText 只返回 bounds 无 node → followed 永远空；改成 `ocrAllText{ match:"已关注" }` 才能拿到；④ `wechat-task` 0.8.4 关注分支 = tap 名字(ocrAt) → tap「关注」(ocrText exact, unless 已关注) → wait 1500 → read ocrAllText 已关注 → followed != '' → submitProof + progressDone；⑤ 真机 0.8.3：read 已关注成功 → 走到 submitProof → **ACTION_FAILED（站点会话过期 401）**，未验证真实上传成功。另：0.8.0–0.8.1 实测点视频页底部「+关注」也能关注成功（按钮变已关注），但后续读不到——原因同③。**测试改动已还原**：手动调试任务名回「微信视频号调试」、wechatLink 恢复为 sph/AAmuumroiu。**收尾提醒**：实际没有关注类任务，关注分支暂缓；爱心计数 0.7.8 也未真机验证。

- **❤ 任务真机成功（2026-12-17 19:03）**：清掉 ④ d09d04f0 的 `微信|main|当前号|…` 进度键后跑「跑微信视频号任务（当前号）」，④ 走完 `read 底部栏OCR(前) → tap 爱心（ocrAt anchor）→ wait 800 → read(后) → lastnum(after)<lastnum(before)=false（未再点）→ submitProof SUCCESS`，progress 记 uploaded，站点 submissions 新增一条（2026-12-17T11:03:49Z，该任务共 8 条）；③② 因 progressGuard done=true 跳过；`END tasks=3 failed=0`。

## 下一步

0. 评论链路：把 `xhs-comment` 也改成「先读当前昵称 → 记账 → 再切号」，与 `xhs-task` 一致。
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
