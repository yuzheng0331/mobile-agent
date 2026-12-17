# 决定记录

只追加，不改旧条目。每条要能回答：为什么这么定、依据是什么、还能不能反悔。

格式：`日期 | 决定 | 理由 / 依据 | 来源 | 可逆`。历史条目沿用旧的两列格式，不重排。

## 2026-11-19 起

| 日期 | 决定 | 理由 / 依据 | 来源 | 可逆 | 落点 |
|---|---|---|---|---|---|
| 2026-11-19 | 文档分四类：ARCHITECTURE（设计）、DECISIONS（为什么）、STATE（现在到哪）、三份 CLAUDE（怎么干活） | 状态与决定混在一份文件里，重写进度时会误删历史 | 用户 | 是 | — |
| 2026-11-19 | 删 `PROJECT_STATE.md`，交接编号 `PH-xxxx` 协议作废 | 三段独有内容已迁走；其余被 ARCHITECTURE §2、决定记录覆盖 | 用户 | 是（git 可追） | — |
| 2026-11-19 | 不采用 gui-agent 那套 feature+acceptance 双文档 spec 体系 | 58 组、19499 行，决策全部前置到写 spec 时，推进被文档量拖住 | 用户 + 实测 | 是 | — |
| 2026-11-19 | 解除动作集限制：不再限制输入、发送等动作，新增动作也不再需要安全评审 | 限制会挡住后续反风控方向的动作（节奏、输入形态、滑动轨迹） | 用户 | 是 | — |
| 2026-11-19 | 分工定死：Claude Code 落地实现，Codex 只做代码审查给建议，主控写卡与判定 | 两支不同家模型交叉核对；codex 被安全标记时不影响交付，因为它不写码 | 用户 | 是 | — |
| 2026-11-19 | 不变量改为三层：绝对禁止（I1–I4）/ 可声明例外（E1–E2）/ 需用户同意（U1–U3） | 截图凭证与切号中间态会撞旧规则；分层后每条冲突都有归属，不必每次改总纲 | 用户 + 两份外部评审 | 是 | — |
| 2026-11-19 | 截图可作为完成凭证上传：只发 `site` 声明的操作、只上传不解析、不落盘、不写轨迹（E1） | 网站要求人眼可核验的凭证；同时把“不靠云端”收窄成“只发声明过的主机” | 用户 | 是 | — |
| 2026-11-19 | 节奏与相位放代码里，分布参数按安装 UUID 派生；签名只覆盖逻辑，统一分发的包不含具体目标 | 平台算的是跨设备统计量；参数写死或进包会让所有设备同构 | 用户 | 是 | — |
| 2026-11-19 | 口令失效（“找不到页面”）只提示用户，不做自动降级、不自动重试 | 实测连续跳转约 15 次触发、约 1 小时恢复、换账号仍失效；自动重试会把这个限流窗口拖长 | 用户 | 是 | — |
| 2026-11-19 | 凭证逐号上传、成功即释放；先做任务级运行进度，画面级续跑等 `ScreenDef` | 内存里的凭证在重启后不可恢复，若攒到整轮结束，限流/断电一次就全废；点赞是 toggle，重做会翻转状态 | 用户 | 是 | — |
| 2026-11-19 | 加 `docs_sync` 检查 + pre-commit：事实集合校验与决策落点校验双管 | 代码改了文档没跟上、或多份该改只改一份，靠人记必漏（当天 STATE 就漏了 6 条） | 用户 | 是 | `scripts/docs_sync.py` `.githooks/pre-commit` `docs/CONDUCTOR.md` `docs/DECISIONS.md` |
| 2026-11-19 | 任务量以名字里的要求为准，由客户端解析；只处理 `status=active`；转发暂不做 | 任务表没有结构化的数量字段，名字里至少三种写法；deadline 过期但状态仍 active，不能当过滤条件 | 用户 | 是 | `docs/STATE.md` `docs/research/next-phase-design-review.md` |
| 2026-11-19 | ~~`image` 类任务（微信小程序码）不做自动化，到这一步提示用户手动~~ **已被下一条取代（同日）** | 实测下载：531×254 的小程序码 + “长按小程序码 进入商品详情”；OCR 读不出，也没有可打开的 URL，入口只在微信的图片识别菜单里 | 用户 | 是 | `docs/STATE.md` |
| 2026-11-19 | `image` 类任务改做自动化：下载 → 写相册 → 微信扫一扫 → 相册选取 → 识别；分 A/B/C 三段，A 先落 | 以后能挂学习模式，微信改版导致扫描页找法失效时可由补教修；不破不变量——系统选图器属 I4 允许的中间态，落盘的是任务原图不是界面内容 | 用户 | 是 | `specs/T-003-miniprogram-via-scan.md` `core/CLAUDE.md` `docs/ARCHITECTURE.md` `docs/STATE.md` |
| 2026-11-20 | 跑评论前按包名检测豆包；没装就提示一句并直接退回本地模板，不中断整轮 | 用户手机上未必装了豆包；卡在启动失败会废掉整轮评论 | 用户 | 是 | `docs/ARCHITECTURE.md` `docs/STATE.md` `CLAUDE.md` |
| 2026-11-20 | 在「其余约束」加数据流向条款：口令可输入到声明过的第三方 AI App 生成评论，输入不含界面树/截图/OCR 文字，结果只在内存 | I1 管的是我们自己发网络请求，把字打进已声明的 App 不属任何一层；不写清楚会被误读为违规 | 用户 | 是 | `CLAUDE.md` `docs/STATE.md` |
| 2026-11-20 | 切号只能按账号名识别并对照进度表跳过已做的号，不许用坐标 | 每换一个号，切号界面的内容都会变；坐标必然点错，重复做还会把点赞 toggle 翻转 | 用户 | 是 | `docs/STATE.md` `docs/research/next-phase-design-review.md` |
| 2026-11-20 | 任务的动作组合由任务名解析出的数量决定（>0 才做），任务包里不写 `actions` 开关；评论由单个号发 N 条（N = 账号数），放在所有号的点击类动作之后 | 两处事实源会互相打架；评论“用完再刷”与点击号的截图提交互不阻塞 | 用户 | 是 | `docs/ARCHITECTURE.md` `docs/STATE.md` `docs/research/next-phase-design-review.md` |
| 2026-11-20 | ~~动作组合由数量决定~~ **改为：由任务名里出现的动作种类决定，不看数量** | 用户明确：数量只是客户要求，不参与执行决策；按种类判断更简单，也不会因为“300 平摊到 18 个号”这类内部约定而变形 | 用户 | 是 | `docs/ARCHITECTURE.md` `docs/STATE.md` `docs/research/next-phase-design-review.md` |
| 2026-11-20 | 账号数取自应用切号界面里的账号条目数；有应用分身时把各分身的账号相加；评论仍由单个账号发完 | 切号界面是唯一真实的账号来源；分身是独立包名与独立登录态，必须真建出来才能验包名与登录态 | 用户 | 是 | `docs/ARCHITECTURE.md` `docs/STATE.md` `docs/research/next-phase-design-review.md` |
| 2026-11-20 | 分层：`app` 是状态机（任务列表、调度、进度、限流），`pack` 是无状态流程（一条任务里的账号枚举、切号、动作、交卷）；循环任务在 app，循环账号在 pack | pack 要短、可测、可签名；把“跑到哪了/限流了怎么办”塞进 pack 会同时毁掉两边 | 用户 | 是 | `docs/ARCHITECTURE.md` `docs/STATE.md` `docs/research/next-phase-design-review.md` |

## 10-24 → 11-02 期间（自 ARCHITECTURE 原表迁入，未重写）

| 决定 | 来源 |
|---|---|
| 只做安卓、侧载、免费、Neo5 为下限 | 用户 |
| 先用最小测试判断可行性，三关通过后再搭架构 | 用户 |
| 首批 5 个 App、3 个任务 | 用户 |
| 应用分身 v1 不做（通知监听原来也写在这里“不做”，2026-10-29 改为要做，见下） | 用户 |
| v1 以官方任务包为主，学习模式与模型放到之后 | 用户同意的建议 |
| 用 Kotlin，`core`/`app` 两模块 | 建议（用户已能自行构建） |
| 只在用户点“检查更新”时联网，任务包签名校验（2026-10-28 改为“不靠云端”，见下） | 用户 |
| 开发期无视用户协议，只用小号测试；先只在自己的手机上做 | 用户 |
| “最新消息”= 列表第一行、聊天区最下面一条消息气泡 | 用户 |
| 骨架要更开放、可插拔，定稿前先深度调研 BetterGI 与 OneDragon | 用户 |
| 动作集不含输入与发送、内容不落盘（文字输入 2026-10-26 移出不变量，见下） | 建议 |
| 扩展点 = 编译期名字注册表，任务包只能是数据；不做代码插件 | 建议（依据两份调研，两个项目都是这种做法） |
| 找法代价顺序（树 → 区域 OCR → 整屏 OCR）、四种结果的步骤协议、包头版本字段 | 建议（依据两份调研） |
| v1 不做画面路由图和参数槽 | 建议（三个任务用不到） |
| 运行时用悬浮面板展示进度与补教 / 跳过 / 停止；交互逻辑放 core 的 `RunObserver` | 用户 |
| M1–M3 用普通 View；M4 做正式界面时学 Jetpack Compose（只影响 `app` 的界面层，不碰 core） | 用户 |
| OCR 暂定 PP-OCRv6 small（fp32）、4 线程；靠只识别需要的区域控制耗时。依据 2026-10-25 实测：以 v6 medium 为参考，33 张截图 1240 个文字框，短标签（≤4 字）一致 / 检出框：tiny 77.9% / 75.4%，tiny 检测 + small 识别 84.5% / 74.8%，small 86.6% / 81.4%；Neo5 全屏检测（1088×2400）+ 识别 40 行，4 线程：tiny 833 ms、组合 2065 ms、small 2579 ms（2 线程各慢约三分之一）。组合只省检测的约 0.5 s，却和 tiny 一样多漏框，不选。只计推理，不含截图和前后处理 | 用户（2026-10-25，暂定） |
| OCR 代码放 `core`（纯 JVM，电脑上用真实截图测），编译时只依赖 onnxruntime 桌面版的接口，`app` 打包安卓版；两者版本必须一致。依据 2026-10-25 核对：1.20.0 的桌面 jar 和安卓 aar 公开接口逐签名一致（安卓只多一个自动生成的 `BuildConfig`）；桌面版在本机 Windows 上能加载 v6 small 并跑通检测和识别 | 实测（2026-10-25） |
| OCR 模型用 PaddlePaddle 在 Hugging Face 发布的官方 PP-OCRv6 small ONNX（Apache-2.0），构建时按固定版本下载并校验 SHA-256，不进 git；字典 `dict.txt` 从模型配置提取后入库。依据 2026-10-26 实测：官方文件与 gui-agent 自己转换的文件在 33 张截图上输出完全一致（1206 个框位置和文字都相同）。Kotlin 移植（`core/ocr/PpOcr`，检测框取轴对齐矩形）以 v6 medium 为参考与 Python 版准确率相当：检出框 83.0% / 83.5%，字符 85.9% / 86.1%，短标签 87.4% / 86.7% | 实测（2026-10-26） |
| OCR 整屏检测输入最长边限制为 2240（原图 2400）。依据 2026-10-26 在标准答案（33 张截图、347 个标注）上的实测：2240 与原图的短标签读对数和微信都相同，“全部”多读对 5 个，电脑和手机判分逐数一致；2048 起短标签开始少对；手机检测推理省约 110 ms | 用户（2026-10-26） |
| 后台拿更多核（2026-10-26 实测，详见 `docs/ocr-experiments.md` 4.8）：vivo 把后台第三方进程放进 `l-foreground`（0–5 号核）。当前输入法所在进程按前台 App 调度（`top-app`，0–7），整屏 OCR 快约 30%；前台服务反而进 `h-background`（0–4）更慢；性能提示不支持；独占核为空；绑核绑不出本组。另需让用户打开“允许后台高耗电”，否则任务中途进程会被冻结 | 实测（2026-10-26） |
| OCR 任务运行时临时切到我们的无键盘输入法 `AgentIme`（用户在设置里启用一次；没启用就照常跑，只是慢），由无障碍服务的 `SoftKeyboardController.switchToInputMethod` 切换；原键盘先存进 SharedPreferences，任务结束（含异常）切回，服务下次连上时也检查一遍以防崩溃后停在我们的输入法上 | 用户（2026-10-26，依据 4.8 实测） |
| 去掉不变量“动作集不含文字输入”（保留“不含发送”和新动作先过安全评审）。起因：当前输入法的进程按前台 App 调度（能用全部核），想试让 Phone Agent 在跑任务时兼当输入法来拿到大核 | 用户（2026-10-26） |
| 不联网改为“不靠云端”：不用大模型 API、云 OCR、云手机或云电脑，界面内容不交给外部服务；Phone Agent 自己只为 App 更新和拉取任务包联网，任务包只由我们分发并验签；被操作的 App 或网站自己发出的数据（登录、上传图片等）不归这条管。取代“只在用户点检查更新时联网、只连固定地址”。`INTERNET` 权限等第一个联网功能时再加 | 用户（2026-10-28） |
| 后台模式（虚拟屏）第一版：Phone Agent 自带一个 shell 服务（`app/.../shell/ShellServer`，`app_process` 从本 APK 启动，经 `ShellProvider` 交出 binder），只做建虚拟屏、在虚拟屏上启动 App、发返回键，只接受本 App 的 uid、只操作自己建的屏，App 退出它就退出；读树、截图、手势仍走无障碍服务，按 `displayId`。虚拟屏标志沿用 scrcpy 的一组，加 `STEAL_TOP_FOCUS_DISABLED`（否则主屏打字回车失效）和 `ALWAYS_UNLOCKED`（锁屏也能跑）；虚拟屏比主屏矮一个状态栏，坐标换算成主屏坐标，任务包不用改。不依赖 Shizuku：启动方式现在是电脑 adb，以后加内置的无线调试启动器或 Shizuku。依据：Neo5 实测 QQ、微信任务包在虚拟屏上完整跑通，主屏掉帧不到 1% | 用户（2026-10-29 要求做后台模式；实现方式为建议，见 `docs/virtual-display-experiments.md`） |
| 后台模式加角色模式，三档自动降级：角色模式 → shell 模式 → 前台（`app/Background`）。角色模式：shell 身份用测试开关（`cmd role set-bypassing-role-qualification true`，分配完立即关回）把 `android.app.role.COMPANION_DEVICE_APP_STREAMING` 分配给 Phone Agent，得到 `ADD_TRUSTED_DISPLAY`、`ADD_ALWAYS_UNLOCKED_DISPLAY`，App 自己建可信公共屏（标志 `0x17dc9`）、用 `setLaunchDisplayId` 启动 App，不需要 shell 常驻。角色重启后还在，覆盖安装更新后角色还在（2026-10-30 实测两次：APK 完全相同一次、改了代码一次）；只在把这两个权限第一次加进正式版 manifest 的那次安装后见过被收回，原因没单独查清，卸载重装应该会丢；shell 服务每次连上时，用户开着后台运行而没有角色就自动重新分配。虚拟屏上绝不用全局返回（发给顶层焦点屏，即主屏上用户的 App）；角色模式没有返回键，每次任务结束销毁虚拟屏、下次新建，App 从首页开始（`FLAG_ACTIVITY_CLEAR_TASK` 试过：微信窗口全黑、无障碍看不到）。但用户在主屏用过的 App 会带着它停下的页面被拉到虚拟屏上，所以 `back` 先点“返回”节点，找不到就点虚拟屏左上角 (20dp, 24dp)（微信聊天页的返回箭头），画面没变由 runner 比截图后停下。目标 App 正在主屏前台被用户用着时不拉它，这一步失败并说明；只是开着就照常拉过来。依据：Neo5 实测角色模式下微信任务连跑两次成功，从停在聊天页的微信点坐标退回首页后跑完，锁屏能跑，主屏打字回车不受影响 | 用户（2026-10-30；用测试开关分配系统角色，难以回退） |
| 学习模式下一阶段要做，但不靠模型：补教把用户的一下认成界面元素（指纹、反查已注册的找法），“录一段”连续录多步，找法失效时按指纹做相似度匹配自动修复（请用户确认），按轨迹统计优化（把常命中的找法提前、收紧超时、跳过多余的等待），都是确定的规则。模型只用在所有找法都没命中时：本机 VLM 给出候选位置（可选，默认关），经用户确认后转成元素型找法，同一个问题只用一次。正常运行不调用模型。取代“学习模式与模型放到之后”中“以后再定”的部分 | 用户（2026-10-30，依据 `docs/research/next-phase-design-review.md` 4.1、4.4） |
| 去掉“一句话 → 任务包”的路由：固定任务包用按钮、桌面快捷方式和小组件一键启动，更快；`aliases` 和 `Router` 先留着，不接界面 | 用户（2026-10-29，评审 4.4） |
| 后台模式的 shell 服务由 App 内置的无线调试启动器启动，不依赖 Shizuku：配对一次（在通知里输配对码），之后发现服务没在运行、并且连着 Wi-Fi 时，App 自己打开无线调试、连本机启动服务，再恢复原状。依据：无线调试必须连着 Wi-Fi（流量、个人热点都打不开），但服务启动后断开 Wi-Fi 仍常驻；没有任何能一次授予、重启后还在的权限能代替 shell（`docs/virtual-display-experiments.md` 5.1、5.2）。adb 客户端库：Kadb（Apache-2.0）只用它的 TLS 连接和执行命令，排除它的配对依赖 spake2-java（GPL-3.0）；配对（SPAKE2 和配对报文）自己用 BouncyCastle 写，约 300 行（2026-10-30 定，第 10 节）。已做（2026-10-30，`app/.../shell/AdbLauncher`）：实际用 Kadb 1.3.0（2.1.x 要 compileSdk 36–37），配对只需替换它的 SPAKE2，`core/adb/Spake2` 照 BoringSSL 写，同名转接类顶替 GPL 的 spake2-java；端口用 mDNS 找、只认本机地址、逐个试（mDNS 会留着 adbd 已不用的端口）；adb 密钥和证书存在 App 私有目录，证书有效期 100 年；第一次连上时授予自己 `WRITE_SECURE_SETTINGS`，之后无线调试关着就自己打开、用完关回。触发：无障碍服务连上时（开机、更新后），以及跑后台任务前。为此加了 `INTERNET`，只连本机 adbd（不变量第一条相应补上）。无障碍服务被系统断开（进程被杀，或者划掉时的强行停止）后，用户打开一次 App 就用 `WRITE_SECURE_SETTINGS` 把它在无障碍列表里关了再开（`AgentService.revive`）；用户主动关掉的不动（那时服务会收到 `onUnbind`）。试过每 15 分钟的定时任务自动拉起进程：vivo 上进程被杀后任务不会启动进程，不采用。依据：Neo5 实测配对一次后，覆盖安装 → 服务重连 → 自动启动 shell 服务 → 自动分配角色，全程无人操作；重启后无线调试被系统关掉、开发者选项关着，启动器都能自己打开无线调试拿回角色 | 用户（2026-10-29） |
| 不变量第一条扩到自有网站接口：Phone Agent 自己联网只做 App 更新、拉取任务包、调用任务包声明过的自有网站接口（新增 `http` 动作要先过安全评审）；界面上读到的内容不能填进这些请求 | 用户（2026-10-29） |
| 任务包可以有受限的变量和表达式：变量单次赋值（循环每一轮是新的作用域），`forEach` 遍历接口返回的列表并用 `{项.字段}` 注入参数，带 `max` 安全上限；表达式只用非图灵完备的固定子集（照 CEL 的思路：比较、逻辑、包含、拼接、加减、长度、日期格式化）；从界面读到的值带标记，不能进 `http` 请求；全部在加载时校验。不变量第 5 条相应改写 | 用户（2026-10-29，例子见 `docs/research/next-phase-design-review.md` 3.2） |
| 通知监听改为要做：微信、QQ 的通知可作自动触发条件；通知内容只在内存里按包名和关键词匹配，日志只记次数。取代“通知监听不做” | 用户（2026-10-29） |
| 任务包的上游是管理员：项目所有者的根密钥签发永久管理员证书，管理员可修改、自制、签名并上传任务包；本机补教和上游按节点三方合并，两边都改了同一节点时两版都留，运行时按画面和 App 版本选（DSH 的方案）。证书不限域名（管理员换域名不用重新申请）；用根密钥签名的撤销列表随更新拉取；任务包更新后要连的主机变多时，用户要重新同意 | 用户（2026-10-29，见 `docs/research/next-phase-design-review.md`） |
| OCR 识别全用 LiteRT 2.3.0 `CompiledModel`（`app/LiteRtModels`）：GPU FP32 优先，GPU 不接时用 LiteRT 的 CPU（比 onnxruntime 快 1.6–1.9 倍，判分相同）；检测用 onnxruntime CPU。正式版不带识别的 ONNX（只在 debug 和电脑测试里），`.tflite` 缺了构建直接失败。GPU 只吃固定尺寸：识别宽 320/640/960/1280 四档各一份模型，320 每次 6 行，更宽的每次 1 行（显存和行数成正比，6 行 1280 要 234 MB）。检测不上 GPU：只接整屏尺寸，把区域补成整屏读法会变（模型对整张输入做池化，微信底部“微信”标签没读出来），整屏又要 292 MB 显存，而任务包目前只在区域里检测。模型由 `tools/probe/ocr_tflite.py` 从官方 ONNX 转换（三处等价改写），本地生成、不进 git。onnxruntime 关掉内存池（arena）：一次整屏检测后它留着约 1 GB 不还，加上 GPU 显存，系统在任务中途因内存不足销毁了后台的 MainActivity；关掉后整屏 OCR 慢约 5%（噪声内），常驻内存降到约 0.1 GB。依据 2026-10-26 实测：手机上 GPU 判分和电脑上同配置的 CPU 逐数一致；识别推理快约 3 倍；微信第 4 步“查”1.06 → 0.7–1.0 s；APK 约 48 → 126 MB（用户：体积暂不考虑）；Kotlin 升到 2.3.21（LiteRT 带 2.4 元数据） | 用户（2026-10-26，依据 ocr-experiments 4.6、3.3） |
| 候选方案（未采用，留给以后的任务包）：跑 OCR 时临时把我们自己的透明界面放到前台，进程就进 `top-app`（全部核）。代价是抢走目标 App 的焦点，可能关掉长按菜单之类的弹出层，只适合没有弹出层的步骤 | 用户（2026-10-26） |
| `core` 的设备接口叫 `Device`，不叫 `Screen`：它还管启动 App、返回、等稳定 | 用户（2026-10-24 校准） |
| `core` 在 M1 内拆成 `pack/ run/ route/ ext/` 子包；M1 就抽出 `Perception` 接口，给 `Frame` 加 `id` | 用户（2026-10-24 校准） |
| `Perception` 接口和 `Frame.id` 从 M1 推到 M3：只读界面树时 `Device.capture()` 就够了，微信加 OCR 时再抽（M3 第 1 步已做） | 用户（2026-10-25） |
| M1 未达 20 次 ≥ 95% 的标准，例外放行；遗留项记在第 9 节“M1 状态” | 用户（2026-10-25） |
| `PackSource` 推到 M4，和补教一起做；M1 只检查内置包 id 不重复 | 用户（2026-10-24 校准） |
| vivo 从后台启动别的 App 时弹跳转确认框：试过自动点，vivo 拦截无障碍的节点点击和手势，所以不点，改为提示用户并等最多 30 s（不变量不变）；`launch` 改为确认目标 App 真的到了前台才算成功（最多等 8 s：抖音 5 s 不够，当天放宽） | 用户（2026-10-25，真机发现） |
| App 改版后按固定流程修任务包（轨迹定位 → probe → 脱敏夹具与失败测试 → 改包 → 20 次验收），写成本仓库的 Claude Code 技能；`ScreenDef` 从上一步预期的画面开始判定，停下时报出当前画面；轨迹开头记版本快照，失败时提示 App 版本是否经过测试 | 建议（2026-10-28，依据 OneDragon、BetterGI 调研；dsh 调研没有补充） |
| “聊天区最下面一条消息”用 `lastMessage` 找法（不再用临时的 `listItem: -1`）：系统提示是整行宽，消息气泡比列表窄。锚点叫 `in` 还是 `under` 仍待定 | 用户（2026-10-25，按真机界面树定） |
| 2026-11-22 | 落地临时改由 Codex 承担，审查改由 DeepSeek 子代理或主控自审 | Claude Code 账号被 suspend，落地通道断了；不能停摆，也不能让同一支既写又审 | 用户 | 是 | `docs/CONDUCTOR.md` §1/§4、`docs/STATE.md` |
| 2026-11-22 | 落地改用 `codex exec`，模型与思考强度固定在命令行：`-m gpt-6.1-sol -c model_reasoning_effort="ultra"` | DSH 的 `subagent_codex` 稳定报 `product-error`；CLI 实测可用且不影响别处的 codex 配置 | 用户 | 是 | `docs/CONDUCTOR.md` §1、`docs/STATE.md` |
| 2026-11-22 | 思考强度改由主控按档指定（T1 `low` / T2 `medium` / T3 `high`），并强制 `-c service_tier="default"`；不用 `ultra`/`xhigh`/`max` | 账号是 Plus 额度有限，`fast` 加速档与 `ultra` 都更费；模型不变 | 用户 | 是 | `docs/CONDUCTOR.md` §1、`docs/STATE.md` |
| 2026-12-02 | 评论号改成 App 里按平台显式输入（自动保存、可改）；没填或名字不在账号列表就跳过评论并给出原因 | 评论只在一个号上做，但「哪个号」不能由程序猜；写死或取第一个都会在换号后误伤 | 用户 | 是 | `docs/ARCHITECTURE.md` §1 多账号、`docs/STATE.md`、`specs/T-026-comment-account.md` |
| 2026-12-03 | 手势坐标支持 `unit: "fraction"`（按屏幕比例）；`swipe`/`scrollTo` 缺省仍是 dp | dp 只看密度不看尺寸，小屏上固定 600dp 会出屏；比例在 1080×2400 实测换算 1672→1324 并滚到位 | 用户 | 是 | `core/src/main/kotlin/dev/phoneagent/core/ext/Builtins.kt`、`docs/ARCHITECTURE.md` §4、`core/src/test/kotlin/dev/phoneagent/core/SwipeUnitTest.kt` |
| 2026-12-03 | `scrollTo` 命中必须「目标与屏幕相交」，树里有但屏幕外不算 | 无障碍树包含屏幕外节点，只按“树里有没有”判断会 74ms 就报成功却一屏没滚 | 实测 | 是 | `core/src/main/kotlin/dev/phoneagent/core/run/Runner.kt`、`core/src/test/kotlin/dev/phoneagent/core/ScrollToTest.kt` |
| 2026-12-03 | 小红书互动顺序改为「先用当前号做完并记账，再切到不是当前号的号」 | 切号面板里当前账号那一行 `clickable=false`，先切号点它会静默失败；先做后切，目标行天然可点，身份也由页面昵称读出来 | 用户 | 是 | `packs/xhs-task.json`、`docs/ARCHITECTURE.md` §1 |
| 2026-12-03 | 不做「清最近任务重启 App」（`recents`/`swipeOn` 已移除） | 清除全部会连前台在用的 App 一起清掉，与“后台模式不影响用户”冲突；改用先做后切后，不需要重启 | 用户 | 是 | `core/src/main/kotlin/dev/phoneagent/core/ext/Builtins.kt`、`docs/STATE.md` |
| 2026-12-03 | 任务包的 `needs`（允许的中间态）真正生效：判定用 `requires + needs` | ARCHITECTURE I4 要求声明中间态，但 Runner 只认 `requires`，字段是死的 | 实测 | 是 | `core/src/main/kotlin/dev/phoneagent/core/run/Runner.kt`、`core/src/test/kotlin/dev/phoneagent/core/NeedsTest.kt` |
| 2026-12-03 | 新增 `ShippedPacksTest`：`packs/*.json` 必须全部通过解析与校验 | 曾出现 `xhs-task 校验失败` 到真机才暴露（`wait` 步骤多写了 schema 不允许的 `intent`），单测全绿也没拦住 | 实测 | 是 | `core/src/test/kotlin/dev/phoneagent/core/ShippedPacksTest.kt` |
| 2026-12-03 | 表达式里的变量写裸名（`acc != who`），花括号只用于文案填充 | 写成 `{acc}` 会让 Expr 解析器抛 `IllegalArgumentException`，异常未被捕获、整轮静默崩掉（栈顶在 Runner.block） | 实测 | 是 | `packs/xhs-task.json`、`packs/douyin-task.json` |
| 2026-12-03 | `Runner` 必须收到 `progress`（`MainActivity` 之前只给了 `SiteProof`） | 否则 `progressGuard` 恒为 false、`progressDone` 不写盘：重复做、进度表永远是空 | 实测 | 是 | `app/src/main/java/dev/phoneagent/app/MainActivity.kt` |
| 2026-12-03 | 切号成功与否以「个人页昵称 == 目标号」为准，不用 `expect anyText` | 账号面板里本来就有目标名字，`anyText` 是假阳性——实测因此重复在同一个号上做了两轮 | 实测 | 是 | `packs/xhs-task.json`、`packs/douyin-task.json` |
| 2026-12-03 | 新增找法 `leftOf`（同一行、锚点左边的文字节点），抖音昵称改用它 | 抖音 `resource-id` 是混淆短串不可依赖；`allText.before` 要求节点底部早于锚点顶部，同一行会误排除；用屏幕区域违背“界面树优先” | 用户 | 是 | `core/src/main/kotlin/dev/phoneagent/core/ext/Builtins.kt`、`core/src/test/kotlin/dev/phoneagent/core/LeftOfFinderTest.kt`、`packs/douyin-task.json`、`packs/douyin-comment.json` |
| 2026-12-03 | 抖音关注在视频页完成，不进作者主页；是否已关注靠进度表去重，不做页面校验 | 实测视频页的关注按钮 `desc` 关注前后都是「关注」，状态只体现在图标（红＋消失/✓），界面树读不到；主页才有「已关注」但按要求不跳转 | 用户 + 实测 | 是 | `packs/douyin-task.json`、`docs/STATE.md` |
| 2026-12-03 | 抖音关注改为「进作者页读状态 → 需要才点 → 返回视频页 → 在视频页交卷」（取代同日“不进主页、只靠进度表”那条） | 视频页的关注状态在树里读不到（desc 恒为「关注」），只看进度表会在清表后误取消关注；作者页有「已关注」可读，用 unless 过滤后已关注就不会再点 | 用户 | 是 | `packs/douyin-task.json`、`docs/STATE.md` |
| 2026-12-03 | `unless` 支持 `|` 分隔的多个词，并且 `text` 和 `desc` 都查 | 抖音的「互相关注」也算已关注；状态文字有时只在 desc 上，只看 text 会漏 | 用户 | 是 | `core/src/main/kotlin/dev/phoneagent/core/ext/Registry.kt`、`core/src/test/kotlin/dev/phoneagent/core/UnlessTest.kt`、`packs/douyin-task.json`、`packs/xhs-task.json` |
| 2026-12-03 | 找法加 `clickable` 修饰；抖音关注用它避开作者页的统计「0 关注」 | 作者页同屏有两个「关注」：统计标签 clickable=false、按钮 clickable=true；`exact` 只解决“已关注/互相关注”，解决不了同名不同用途 | 用户 | 是 | `core/src/main/kotlin/dev/phoneagent/core/ext/Builtins.kt`、`core/src/test/kotlin/dev/phoneagent/core/FinderModifiersTest.kt`、`packs/douyin-task.json` |
| 2026-12-04 | 节奏参数改用持久化的安装 UUID（`InstallId`）派生，随机序列仍每轮不同 | 原来是 `CadenceParams(System.nanoTime().toString())`，等于每轮换一套参数，与 T-021「同 UUID 同参数」不符；只自生成 UUID，不读 OAID/Android ID/机型 | 用户 | 是 | `app/src/main/java/dev/phoneagent/app/InstallId.kt`、`app/src/main/java/dev/phoneagent/app/MainActivity.kt` |
| 2026-12-04 | 后台授权丢失后自动恢复：勾了后台运行、曾拿到角色、现在没了 → 先起 shell 服务再 `grantRole`，失败每 30 秒重试、最多 10 次 | 原来只在跑任务时试一次，用户看到的是“授权没了”却不会自己回来；配过一次对之后密钥在 `filesDir/adb`，重连不需要用户操作 | 用户 | 是 | `app/src/main/java/dev/phoneagent/app/MainActivity.kt` |
| 2026-12-04 | `ImageInbox` / `PictureLibrary` 接上真实调用方（debug 探针 `--es do image`） | T-003A 的能力一直没人调用（孤儿类）；现在走通「字节 → 命名 → MediaStore」并在真机看到 `Pictures/PhoneAgent/probe-*.jpg` | 用户 | 是 | `app/src/debug/java/dev/phoneagent/app/DisplayProbeReceiver.kt`、`docs/STATE.md` |
| 2026-12-04 | 扫码流程用「OCR 版面守卫 + dp 坐标」：每步点之前用 `ocrAnyText` 确认版面（轻触照亮 / 所有图片 / 完成），校验不过就中止 | 相册图标是纯图形、OCR 定位不到它本身；但同屏文字可以做“版面指纹”，改版时明确失败而不是点飞 | 用户 | 是 | `packs/wechat-scan-album.json` |
| 2026-12-04 | 坐标一律写 `left/top`，不用 `bottom` | `at` 的 `bottom` 依赖 Frame 高度（不含导航栏时高度变小），同一 dp 会落到错的位置；实测 `bottom 107` 让相册点击失效，改 `top 693` 后一次成功 | 实测 | 是 | `packs/wechat-scan-album.json` |
| 2026-12-04 | 交卷前加屏指纹：小红书 `verifyText 条评论`、抖音 `verifyText 分享` | 只保证“截到了图”不够，还要保证截的是**该截的那一屏**；实测两个包都正常通过 | 用户 | 是 | `packs/xhs-task.json`、`packs/douyin-task.json` |
| 2026-12-04 | `at` 增加 `unit:"fraction"`：坐标写成 0..1 的屏幕比例；扫码包的五个点全部改成比例 | 相册格子/图标位置随屏幕宽高线性缩放，写 dp 换机型就漂；比例跨设备不用改包（自绘页面没有节点可找，只能靠比例+OCR 守版面） | 用户 | 是 | `core/src/main/kotlin/dev/phoneagent/core/ext/Builtins.kt`、`core/src/test/kotlin/dev/phoneagent/core/AtUnitTest.kt`、`packs/wechat-scan-album.json` |
| 2026-12-05 | 微信的进度键用「切号面板第二行的登录标识」（微信号/手机号/QQ号原文），昵称只做展示 | 面板上确实有两个同名账号（三三来了 ×2），只看昵称会把两个号合并成一条进度、第二个永远被跳过；「我」页看不到手机号、个人资料又是脱敏的，所以昵称无法替代唯一键。代价：用户改微信号/换绑手机号后旧进度对不上，会重做一次 | 用户 | 是 | `packs/wechat-switch-account.json`、`docs/STATE.md` |
| 2026-12-05 | 新增找法 `ocrLine`：读出指定区域里那一行字（只识别不检测），配合 `read` 存值 | 微信树是空的，昵称/账号只能 OCR；`ocrText` 只能回答“有没有这段字”，读不出“这里是什么”，切号后的昵称校验缺的就是它 | 用户 | 是 | `core/src/main/kotlin/dev/phoneagent/core/ext/Builtins.kt`、`core/src/test/kotlin/dev/phoneagent/core/OcrLineTest.kt` |
| 2026-12-05 | 找法加 `rightOf`（树里锚点右边同行的第一个文字节点），与 `leftOf` 成对 | 抖音/微信的版面里经常要“取某个标签旁边那个”，写坐标会漂 | 实测 | 是 | `core/src/main/kotlin/dev/phoneagent/core/ext/Builtins.kt` |
| 2026-12-05 | 找法加 `ocrCellRight`：OCR 认出锚点后往右偏一格（`cell` 是屏宽比例） | 微信相册是自绘网格、**无障碍树为空**，`rightOf` 找不到「拍摄照片」；它一出现就把最新图片挤到第二格，硬点第一格会点到相机 | 实测 | 是 | `core/src/main/kotlin/dev/phoneagent/core/ext/Builtins.kt`、`packs/wechat-scan-album.json` |
| 2026-12-05 | 微信「关注」包用 `{"ocrText":"关注","exact":true}` 点关注 | 关注后按钮变成「已关注」，普通包含匹配仍会命中「关注」→ 再点一次就取消关注；`exact` 只匹配整段文字 | 实测 | 是 | `packs/wechat-follow-account.json` |
| 2026-12-05 | 二维码在本地生成（`core.qr.QrCode`，字节模式、版本 1–10、纠错 L/M），与 Python `qrcode` 的矩阵逐格对拍 | 视频号链接不是深链、只能靠扫一扫；`app` 不联网也不加载运行时代码，所以编码必须本地算。自写编码器要能证明画对了——画错微信就扫不出来 | 用户 | 是 | `core/src/main/kotlin/dev/phoneagent/core/qr/QrCode.kt`、`core/src/test/kotlin/dev/phoneagent/core/QrCodeTest.kt` |
| 2026-12-05 | 走二维码路线而不是“聊天发链接”：链接生成本地二维码 → 写相册 → 扫一扫 → 用完 `release` 删图 | 微信的搜索框/输入框**不在无障碍树里**，`type`（ACTION_SET_TEXT）没有节点可用；`adb input text` 又不支持中文。二维码全程不碰输入框，也不留聊天记录 | 用户 | 是 | `app/src/debug/java/dev/phoneagent/app/QrPng.kt`、`app/src/debug/java/dev/phoneagent/app/DisplayProbeReceiver.kt` |
| 2026-12-05 | 自绘界面的坐标一律「横向比例 + 从底边量」；能 OCR 出文字的按钮一律用 `ocrText` 点，不再用坐标 | 底部元素离**底边**的距离比离顶边稳定（导航栏高度、状态栏差异都只影响顶边）；坐标点按钮既怕版面变也怕多按——实测多按了右上角 `(0.907,0.051)`，本来二维码已识别、视频页已打开，这一下把页面点到了「我的」 | 实测 | 是 | `packs/wechat-scan-album.json`、`packs/wechat-switch-account.json`、`packs/wechat-follow-account.json` |
| 2026-12-05 | 视频号操作栏用「点名字」而不是点头像，锚点是同一行最右的「评论」：`{"ocrAt":{"text":"评论","dx":-0.647}}` | 头像圆形区域点不中（实测两次 NO_EFFECT），而名字是文字、点它同样进账号页；「评论」每页都有且总在同一行最右，名字在它左边 0.647 屏宽（实测名字 (331,2236)、评论 (1030,2280)） | 用户 | 是 | `packs/wechat-follow-account.json`、`packs/wechat-task.json` |
| 2026-12-05 | 微信包里的界面断言一律用 `wait` + `ocrAnyText`，不用 `verifyText` | `verifyText` 查无障碍树，而微信整棵树是空的（视频页 1 节点 0 文字）——OCR 明明读到「已关注」(209,1276)，`verifyText` 仍报 MISSING | 实测 | 是 | `packs/wechat-follow-account.json`、`packs/wechat-task.json` |
| 2026-12-05 | 比例坐标的分母是**无障碍 Frame 高度（实测 2319）**，不是屏幕高度 2400；三个微信包的坐标按此重算 | `at` 的 fraction 乘的是 `frame.height`，而 Frame 不含系统导航栏（81px）。按 2400 写会把相册图标算到 2011，实际在 2080——差了 69px，靠重试掩盖 | 实测 | 是 | `packs/wechat-scan-album.json`、`packs/wechat-task.json`、`packs/wechat-follow-account.json` |
| 2026-12-05 | `wechat-task` 的链接从 App 输入框读（`wechat_account/wechatLink`），二维码由 App 生成、跑完删除，`submitProof` 用固定 taskId | 包引用 `{task.url}`/`{task.id}` 时从调试按钮跑会被「需要一条任务」拦住、一次都不启动（轨迹文件时间戳不变为证）；微信任务本来就只需要一条链接 | 用户 | 是 | `app/src/main/java/dev/phoneagent/app/MainActivity.kt`、`packs/wechat-task.json` |
| 2026-12-05 | 微信在正常运行路径上**短路**（自动选任务跳过 `platform == 微信`，状态栏报跳过条数），调试按钮保留 | 微信任务要求复杂（视频号树为空、只能 OCR、点击要锚点），需要观察一段时间；短路只影响一键/自动选任务，不影响排查 | 用户 | 是 | `app/src/main/java/dev/phoneagent/app/MainActivity.kt` |
| 2026-12-05 | 删除找法 `ocrLeftmost`（实现+测试+文档） | T-031 落地后包里去掉了它（“区域内最左的文字”会误选视频文案），成了有实现无调用方的债 | 用户 | 是 | `core/src/main/kotlin/dev/phoneagent/core/ext/Builtins.kt`、`core/src/test/kotlin/dev/phoneagent/core/OcrLeftmostTest.kt` |
| 2026-12-06 | 声明 `SYSTEM_ALERT_WINDOW` 并引导用户授予，靠它拿 BAL 豁免；`launch` 之后**校验目标是否真到前台**（最多 1.5s，再试一次，仍不行返回 false） | Android 10+ 后台启动 Activity 受 BAL 限制，而未授予悬浮窗时 `startActivity` 不报错、只是不生效——`launch()` 还返回 true，包里只能看到「豆包」找不到。悬浮窗是官方豁免项；加前台校验是为了不再“假装成功” | 用户 | 是 | `app/src/main/AndroidManifest.xml`、`app/src/main/java/dev/phoneagent/app/AgentService.kt`、`app/src/main/java/dev/phoneagent/app/MainActivity.kt` |
| 2026-12-06 | 用户分三类：**① 用了系统应用分身（vivo/小米自带）的用户** —— 给一个开关「我用了应用分身」，勾上就**短路小红书自动化任务**；**② 普通用户** —— 走 App 内切号（小红书 3 个）；**③ 我（自测）** —— 继续试容器类分身 App | 系统级分身跑在独立用户、由系统调度，比我们的自动化**更快且不抢前台**；我们若真去驱动分身，既抢前台又要跨用户适配（无障碍按用户隔离，做不成）。与其做一条更差的路，不如让用户用系统分身、我们主动让路 | 用户 | 是 | `docs/STATE.md`（开关的落点实现后再补） |
| 2026-12-06 | 自测设备上继续验证「容器类分身 App」能否承载小红书第二个登录态（结论未定，只立项不预设） | 容器跑在**用户 0**，无障碍理论可见（与系统分身的跨用户不同）；但容器会改窗口包名、可能残缺节点树，且部分应用声明 `REQUIRE_SECURE_ENV` 拒绝被克隆。候选：Parallel Space（`com.lbe.parallel.intl`，2026-09 仍更新、声明兼容 Android 15）、悟空分身、影分身、双开助手（`com.excelliance.dualaid`） | 用户 | 是 | `docs/STATE.md` |
| 2026-12-06 | 容器类分身（悟空分身）**技术上可用**：容器内小红书窗口有完整无障碍节点（28 个、含文字），可像普通 App 一样驱动；但所有分身窗口的包名统一是容器的 `info.red.virtual` | 实测：`uiautomator dump` 显示前台 `info.red.virtual/com.morgoo.droidplugin.stub.ActivityDialogProxy$P119`，节点 package 全为 `info.red.virtual`，文字含「微信登录/手机号登录/用户协议」；引擎是 **DroidPlugin（360 系）**，不是 VirtualApp。推论：任务包 `requires` 需放行容器包，且同一容器下多个分身包名相同，只能靠界面文字区分是哪个 App | 用户 | 是 | `docs/STATE.md` |
| 2026-12-06 | 小红书收口：`skipXhs`（R1 停掉小红书）与 `useContainerXhs`（R3 追加容器，默认关）两个开关分开；小红书路径先验收再动 R3 | R2 是产品路径、R3 是自用试验，同一批包文件被两边共用；今天已发生“改包导致断言失效”的先例，所以先给 R2 加开关与边界，之后 R3 的实验只落在独立包上 | 用户 | 是 | `app/src/main/java/dev/phoneagent/app/MainActivity.kt`、`docs/STATE.md` |
| 2026-12-06 | 容器路线进包：`xhs-container`（`requires: [info.red.virtual]`）走「分身列表 → 0-小红书 → 打开分身」三步；`<queries>` 必须声明容器包 | 实测两个坑：① 未在 `<queries>` 声明时 `getLaunchIntentForPackage` 返回 null，`launch` 立刻失败（Android 11+ 包可见性）；② `launch` 落到的是 **WKHomeActivity（分身列表）**，不是详情页，包里的第一步期望要按它写 | 实测 | 是 | `packs/xhs-container.json`、`app/src/main/AndroidManifest.xml` |
| 2026-12-06 | 容器路线的能力边界定为「只能做不依赖链接的动作」（搜索到账号 → 关注/给其笔记点赞）；按链接精确到某条笔记的任务在容器里做不了 | 实测三种投递方式全部不通：`am start -a VIEW -d https://xhslink.cn/... -p info.red.virtual` → **unable to resolve**；`xhsdiscover://item/<id>` → 同样 unable to resolve（容器没注册 scheme）；`ACTION_SEND text/plain` → 只打开容器的分享选择器 `magic.share_remain.apps`，不落到笔记页 | 实测 | 是 | `docs/STATE.md` |
| 2026-12-06 | **更正**：容器能否走微信/QQ 授权是**个体差异**，不是品类属性（悟空分身不行、影分身可以）；承载方式改为「先探测再路由」 | 我先前用悟空一个样本推出“容器通病”，被影分身的实测推翻。同类错误还有一次：把 vivo 分身“启动不了”的现象当结论。所以规则改成：任何承载的能力都由探针填表，不预先断言 | 用户 | 是 | `docs/ARCHITECTURE.md` |
| 2026-12-06 | **待验证**：vivo 系统分身（user 999）到底能不能被我们的无障碍驱动——之前说“不能”依据的是“无障碍按用户绑定”这条机制，但没有实测过 vivo 是否把它做成用户 0 会话里的窗口 | 用户质疑得对：数据隔离 ≠ 不可见。判定实验：给无关 App（计算器）开分身 → 读前台包名 / `ps -u999` / `uiautomator dump` / 我们的 frame 探针四个证据 | 用户 | 是 | `docs/STATE.md` |
| 2026-12-06 | **更正（实测推翻旧结论）**：vivo 系统分身（user 999）**可以被我们的无障碍驱动**——看得见、点得动。系统分身升级为「可自动化承载」，不再短路 | 实验：给夸克开 vivo 分身 → 选择器里选 `Ⅱ·夸克` → 前台是 `ActivityRecord{u999 com.quark.browser/...}`，进程是 `u999_a330`，而**我们的探针读到 `pkg=com.quark.browser nodes=78`**；用我们的无障碍 `click '同意并继续'` 生效，页面节点 12→61。机制：vivo 把分身做成“独立用户进程 + 窗口跨用户显示在当前显示上”，所以无障碍（用户 0）照样收得到窗口。代价：启动分身会出现 `DoubleAppResolverActivity`（夸克 / Ⅱ·夸克），要选实例；两个实例可同时存在 | 用户 | 是 | `docs/ARCHITECTURE.md`、`docs/STATE.md` |
| 2026-12-06 | 扩容顺序定为「先系统分身，再第三方分身」；R1（有系统分身的普通用户）默认只跑本体，`useOwnClone` 默认关 | 系统分身免费（QQ 可登录、不用装新 App、同包名不用改 requires、已实测可驱动），直接让 R3 从 3 个自动化号变 6 个；第三方分身要先探测、免费额度不确定、引擎老旧。R1 不默认接管分身是因为“能驱动 ≠ 应该驱动”：拉分身到前台会打断正在用手机的用户 | 用户 | 是 | `docs/ARCHITECTURE.md`、`docs/STATE.md` |
| 2026-12-06 | `launch` 增加 `with.instance`（`main` / `clone`）：`clone` 时若出现双开选择器就点「Ⅱ·xxx」；缺省行为与原来逐字节一致 | 系统分身与本体同包名，只能靠选择器区分实例。真机验证：`with.instance=clone` 启动夸克 → 前台 `u999 com.quark.browser/...BrowserActivity`，进程只有 `u999_a330`；识别判据只用“前台 Activity 含 `DoubleAppResolver`”或“界面文本含『选择要使用的应用』”，**不按 OEM 写死**（vivo 只是其中一种实现） | 用户 | 是 | `core/src/main/kotlin/dev/phoneagent/core/ext/Builtins.kt`、`app/src/main/java/dev/phoneagent/app/MainActivity.kt` |
| 2026-12-06 | 系统分身路线确认可用：`instance=clone` 能进小红书分身（u999），界面有节点，**QQ 授权入口在分身里能唤起**（QQ 跑在用户 0，跨用户连通） | 真机证据：前台 `u999 com.xingin.xhs/.index.v2.IndexActivityV2`；隐私页 14 节点、登录页 16 节点；点「其他登录方式 → QQ登录」后唤起 `com.tencent.open.agent.PublicFragmentActivityForOpenSDK`（user 0），账号列表含凤栖/苍梧/凤/浪漫之声/时年。**限制**：具体 QQ 账号仍需密码（点了凤栖会跳到 QQ `LoginActivity` 的「添加QQ授权账号」），密码不代填；手机号登录仍是最稳路径 | 实测 | 是 | `docs/STATE.md` |
| 2026-12-07 | **更正**：容器不是完全接不了链接——用**剪贴板**这条路可行（用户实测：把网站复制的链接交给容器内的小红书，App 自己识别并跳转）。之前我测的 `am start VIEW` / `xhsdiscover://` / `ACTION_SEND` 三条全不通，但那只是**意图层**；剪贴板是应用层，容器不拦截 | 我把“意图层不通”推成“容器不能接链接”，是同类错误的第三次。正确表述：容器能接剪贴板里的链接，不能接外部 Intent | 用户 | 是 | `docs/STATE.md` |
| 2026-12-07 | 新增动作 `clipboard`（把文本放进系统剪贴板），配合「复制链接 → 切到目标 App → 它自己识别」这条路 | 剪贴板是容器唯一能吃到链接的通道；系统分身虽然能接 `xhsdiscover://`（实测可用），但这条对容器是必需的。实现注意：Android 10+ 读剪贴板要求前台，**写**不受限，所以动作在切走之前执行 | 用户 | 是 | `docs/STATE.md` |
| 2026-12-07 | 系统分身跑**链接型任务**可行：`launch` 带 `with.url=xhsdiscover://item/<id>` + `with.instance=clone` → 弹出「打开方式：小红书/Ⅱ·小红书」→ 选分身 → `u999 com.xingin.xhs/...NoteDetailActivity`。真机（包内）`END 完成` | 之前容器这条不通，我曾据此推断“分身也差不多”，但分身是同一份 APK、注册了同样的 scheme。另外 `clipboard` 动作真机验证通过（写入 22ms、探针读长度 13 与写入一致，只报长度不报内容） | 实测 | 是 | `docs/STATE.md`、`app/src/main/java/dev/phoneagent/app/AgentService.kt` |
| 2026-12-07 | 分身单独一份包 `xhs-task-clone`（`needs:["ocr"]`、昵称用 `ocrLine` 读），主包保持零 OCR | 实测：分身里 `resource-id` 全被混淆（`0_resource_name_obfuscated`），主包按 id 读昵称必然 MISSING；但**不能给主包开 OCR**——每帧都识别（约 1s/帧）会把 150 条笔记的任务拖垮。所以按承载分包，而不是一份包通吃 | 实测 | 是 | `packs/xhs-task-clone.json`、`packs/xhs-task.json` |
| 2026-12-07 | **小红书 9.57.0（12-05 更新）起 resource-id 全混淆，本体与分身都一样**——`xhs-task`/`xhs-comment` 里 4 处按 id 找（昵称 ×2、`accountUserAvatarView`、`changeAccountLayout`）全部失效 | 实测：本体（user 0）152 节点只有 3 个不同 resource-id 且含 `0_resource_name_obfuscated`；两用户共用同一 base.apk（`pm path` 一致），`lastUpdateTime=2026-12-05 02:11:51`、`versionName=9.57.0`。研究单 R-001 判定该串来自 AAPT2 资源名折叠，非 vivo 改包。**旧结论作废**：“分身才混淆、所以分身要单独一份包”。改为：两边都要走 desc/OCR | 实测 | 是 | `docs/STATE.md`（修复落点等改完包再补） |
| 2026-12-07 | `rightOf` 扩成对象锚点 + `clickable` + `allowBlank`，切号箭头从比例坐标改成树点击；`instance=main` 也会关掉双开选择器 | 箭头是 `clickable=true` 但无 text/desc 的 ViewGroup，原来的 `rightOf` 只把有文字的节点当候选；改了就能用 `{"rightOf":{"desc":"头像"},"clickable":true,"allowBlank":true}`。装过分身之后**任何**启动都会先弹选择器，`instance=main` 不处理会直接 ACTION_FAILED（真机复现）。真机验证：qa-arrow 包在 main 与 clone 两条路径都 `END 完成` | 实测 | 是 | `packs/qa-arrow.json`、`core/src/main/kotlin/dev/phoneagent/core/ext/Builtins.kt` |
| 2026-12-07 | 新增**找法评审单**：同一定位步骤改两次仍不准时，停手，把脱敏树片段交给 agy `carbon-high` 要 spec；并记录三条几何找法的教训（锚点跨行、allowBlank 不排除有文字、纵向中心 vs 交集） | 同一天里主控对切号箭头连改三版都靠猜，agy 一次给出 `class` 判别 + 指出跨行误命中；评审单产出是可直接落地的 JSON spec | 用户 | 是 | `CLAUDE.md` |
| 2026-12-07 | 切号箭头定位定案：**一击版** `{"rightOf":{"desc":"头像,"},"clickable":true,"blank":true,"overlap":true,"class":"ViewGroup"}`，**两步链版** 先 `read` 出昵称再 `rightOf({text:"{nick}"})` + 同样过滤。两版都真机落在 `ChangeAccountDialogActivity` | 真机证据（2026-12-07 23:5x/00:2x）：qa-arrow 第 3 步 SUCCESS 592ms；qa-chain 第 3 步 read SUCCESS、第 4 步 tap SUCCESS，前台均为 `com.xingin.matrix.changeaccount.ChangeAccountDialogActivity`。**此前三版（比例坐标 / allowBlank / 仅 overlap）都点错**：分别落到编辑资料、二维码 | 实测 | 是 | `docs/STATE.md`（冒烟包随后单独提交） |
| 2026-12-08 | 设计权分三类下放给 agy（预期设计、步骤分解、重试参数），另加测试补全与规程体检；边界（不变量、判定、契约）留在主控 | 主控反复犯「假通过」「漏失败分支」「拍脑袋填超时」，这些都不碰边界，评审产出可被最小实验证伪 | 用户 | 是 | `CLAUDE.md` |
| 2026-12-08 | 交卷前的滚动改成**按条件滚**：`scrollTo {"minImages": 2}`（数屏幕上无文字的 ImageView，够 2 个即停），不再用提示文案当锚点 | 提示文案实测至少三种（`留下你的想法吧` / `爱评论的人运气都不差` / 底部 `说点什么...`），按文案锚定必然漏；用户定的规则是「看到第二个头像就停」。**已知弱点**：表情/@ 等装饰性空白 ImageView 也计入，所以条件容易提前满足（首次真机 0ms 即通过） | 用户 | 是 | `packs/xhs-task.json` |
| 2026-12-08 | 交卷前的「我的头像」用**四条提示文案**做锚点（`leftOf` + class=ImageView + blank + overlap），不再用 `minImages` 计数 | 提示文案经用户实测共四种：让大家听到你的声音 / 爱评论的人运气都不差 / 有话要说，快来评论 / 留下你的想法吧。计数法会被界面图标（点赞/收藏/评论/抢首评/表情/@）满足，与是否看到我的头像无关；正文表情是文字（❤️、[偷笑R]），不产生 ImageView。真机冒烟 `qa-avatar`：launch + scrollTo 两步 `END 完成` | 实测 | 是 | `docs/STATE.md` |
| 2026-12-08 | `CLAUDE.md` 重写压缩：232 → 59 行，新增「纪律」七条（先查后断 / 状态先读 / 两次停手 / 产物按范围读 / 改包必测 / 完成=三样 / 用户实测入档）；反例库浓缩成三条，全文留本文件 | 用户指出主控反复猜测、把原因归到设备而不是"拿记忆当现状"、整份读产物浪费 token | 用户 | 是 | `CLAUDE.md` |
| 2026-12-08 | 删两个冗余包：`xhs-task-clone`（与 `xhs-task` 仅差昵称找法，OCR 方案已被 desc 锚点取代）、`qa-chain`（两步链已不在生产用） | clone 包存在的唯一理由是「分身里 id 混淆、昵称只能 OCR」，而 id 在**本体也混淆**了，改用 `rightOf(desc=头像,)` 后两边通用；QA-SWITCH 卡在 6 个落点里 | 实测 + 用户确认 | 是 | `docs/STATE.md` |
| 2026-12-08 | 运行历史：每次运行开始把上一份 `last-run.txt` 归档到 `files/runs/<时间戳>.txt`（留 20 份），新增「最近的运行」按钮显示最近 5 份的文件名与前 3 行 | 用户看不到历次轨迹、无法自查步骤错误。真机验证：跑一次 QA-ARROW 后 `files/runs/20261208-163931.txt` 出现，按钮能读出内容 | 用户 | 是 | `docs/STATE.md` |
| 2026-12-08 | 实例选择的三条产品决定：①`auto` 时**本体优先**；②暂不实现（等后续排期）；③拿不到 profile 时**提示用户「无法跑分身，可以只跑本体」**，不静默降级 | 用户定的优先级：本体保持干净、分身只在新号时用；降级要让用户知道，不许假装成功 | 用户 | 是 | `docs/STATE.md` |
| 2026-12-08 | 分身识别改为 `LauncherApps.getProfiles()` + `startMainActivity(component, profile, …)` 直启，**不再解析选择器文字** | 研究单 R-002：只有 vivo 的分身项带 `Ⅱ·` 前缀，小米同名、ColorOS 可改名、三星/华为同名加角标 → 文字识别必然在别家崩；单 profile 内单 App 克隆上限为 1，多分身只能来自多个 profile 或第三方容器，而 profile 枚举天然支持 N 个 | 研究单 + 用户 | 否（待排期） | `docs/STATE.md` |
| 2026-12-08 | 「实例」从二值 `main/clone` 泛化为 **profile 标识**（`userSerial` 或 `uid/100000`）：进度键 `platform·userSerial·account·task`，选路仍按「本体优先，再按 profile 顺序」 | R-003 查实：摩托罗拉国行 MYUI/ZUI 的「应用六开」单 App 最多 5 个分身，实现是多个 CLONE 类型 profile（user 900 到 904，parentId 为 0），不是同 profile 多实例；其余 8 家原生上限 1 个，叠加第二空间最多 3 实例。LauncherApps 的 getProfiles 能枚举全部 → 架构不变，只去掉「只有 1 个」的隐含假设 | 研究单 + 用户 | 否（待排期） | `docs/STATE.md` |
| 2026-12-08 | 实例键从 main 与 clone 二值改为按 userSerial 标识；选路仍本体优先 | R-003 查实：摩托罗拉国行与联想（MYUI、ZUI）单 App 最多 5 个分身，实现是多个 CLONE 类型 profile（用户 900 到 904，parentId 为 0）；其余 8 家原生 1 个，叠第二空间最多 3 实例。枚举 profile 天然支持 N 个，架构不变 | 研究单 + 用户 | 否（待排期） | docs/STATE.md |
| 2026-12-08 | 一次 launch 只允许发一条 intent：给了 url 就只发 ACTION_VIEW，不再先启动组件 | 真机 logcat 时间线证明：先 startInstanceMain 再 launch(url) 会连发两条 intent，第二条把 vivo 选择器顶掉，点击落空、选择器超时消失后系统回到上一个前台任务（抖音），表现为「启动了抖音」 | 实测 | 是 | docs/STATE.md |
| 2026-12-09 | ARCHITECTURE 收敛：§3.5 成为实例的唯一权威（三类实例 main/clone/container，后者未落地只预留），§6 只讲账号容量与承载能力并指向 §3.5；选路 auto 仅在本体/分身之间，不选容器；进度键分隔符改为 | 与实现一致 | 两节此前各写一套机制，出现四处不同步：容器无位置、Ⅱ· 前缀被当通用、开关与 instance 关系缺失、键分隔符与代码不符 | 用户 | 是 | docs/STATE.md |
| 2026-12-09 | `lines()` 剥列表序号的规则收紧为 `\d{1,2}[.、)）](?!\d)`：只剥一位或两位序号，且序号后不能紧跟数字 | 真机实证：账号名 `155.03` 被旧规则 `^\s*(\d+[.、)）]|[-•*·])` 当成"序号 155."剥掉，只剩 `03`，于是切号去点不存在的文本、分身账号永远停在原地。同一规则下 `12.5` 这类小数也会被切 | 实测 | 是 | docs/STATE.md |
| 2026-12-09 | 第三方容器（影分身 `com.oin.multix`）判定可用：四项闸门 + 剪贴板跳链接全过；系统深链（VIEW/SEND）到不了容器，`query-activities` 只认本体包 | 真机实测：容器内 28 节点可读、点击生效、QQ 授权唤起宿主 QQ（账号 155.03 可选）、剪贴板链接弹出「查看笔记」；`am start -p com.oin.multix` 两种 Intent 均 `unable to resolve` | 实测 | 是 | docs/STATE.md |
| 2026-12-10 | 容器承载定为**悟空分身** `info.red.virtual`，影分身 `com.oin.multix` 淘汰 | 影分身手机号登录报「网络环境异常」、QQ/微信授权点同意了无反应（真机复现）；悟空手机号登录成功、节点可读 | 用户实测 + 我的复现 | 是 | docs/STATE.md |
| 2026-12-12 | 容器承载改用**分身大师** `com.qihoo.magic`；悟空降级为备用 | 分身大师每分身独立外壳包可直接启动、节点可读可点、剪贴板可用、QQ 授权通；悟空持续闪退 | 实测 | 是 | docs/STATE.md |

## 2026-12-14 → 17（微信单号 / 视频号）

| 日期 | 决定 | 理由 / 依据 | 来源 | 可逆 | 落点 |
|---|---|---|---|---|---|
| 2026-12-14 | 微信只做**单号**任务包，停掉多号轮转（去掉账号枚举/切号/forEach） | 03:4x 的 13 分钟 5 个号 4 次切号后，04:24 账号被微信风控「检测到外挂」；单号包此前没出事 | 用户实测 | 是 | `packs/wechat-task.json` `docs/STATE.md` |
| 2026-12-14 | 恢复 `cadence`（删 9 处 `cadence:false`）；`press/swipe` 加落点、按压时长、滑动抖动 | 动作秒连发、正中心 50ms 点击太像机器；合成手势的 pressure/size 改不了，只能改路径与时长 | 用户 | 是 | `AgentService.kt` `wechat-task.json` |
| 2026-12-15 | 微信轮结束不再 force-stop 微信；微信任务每轮开头只在第一条前 launch 一次（`firstTask`），选择器出现时点「微信」 | 冷启动/反复 force-stop 会弹 vivo 分身选择器；频繁杀进程可能触发安全验证（推测） | 用户 | 是 | `MainActivity.kt` |
| 2026-12-16 | 单号包不读「我」页，`curId` 固定 `当前号`；进度键= `微信|main|当前号|task` | 单号无切号，读微信号只为进度键；换取少一步 OCR | 用户 | 是（换号会串进度） | `wechat-task.json` |
| 2026-12-16 | `actions.heart`：微信任务名含 ❤/❤️/爱心 → 视频号爱心（点赞）；`30` 不解析 | 视频号爱心是独有的动作；数量不参与执行（沿用既有规则） | 用户 | 是 | `TaskVariables.kt` `Validator.kt` |
| 2026-12-16 | 视频号页没有无障碍树 → 全程 OCR；爱心点用 `ocrAt{评论, dx:-2.14, dy:-2.09, unit:"anchor"}` | 树为空（uiautomator 1 节点）；爱心是底部栏「评论」左边第 3 个按钮，按评论框宽高量偏移，随字体/dpi 缩放 | 实测 | 是 | `Builtins.kt` `wechat-task.json` |
| 2026-12-16 | `read` 存文本要用 `ocrAllText`，不能用 `ocrText` | Runner 保存值取 `hit.value.node?.text`，ocrText 只返回 bounds → `followed` 永远空 | 实测 | 是 | `wechat-task.json` |
| 2026-12-16 | 爱心计数：读底部栏 OCR 文本（region 0.90–1.0），`lastnum` 取最后一个数字，点前/点后比较；`after<before` 再点一次 | 爱心是 toggle，需要知道自己是否已赞；不猜数字区域，直接读底部整段文本 | 用户思路 | 是 | `Expr.kt` `wechat-task.json` |
| 2026-12-16 | 站点会话：401 文案改「会话已过期，请重新登录」；过期判断改显示在登录状态；刷新提前量 60s→10min | 会话是 Supabase access token 1h + refresh token 轮换；前端 signOut 默认 global（一台退出全设备失效） | 逆向 + 实测 | 是 | `Client.kt` `MainActivity.kt` |
| 2026-12-16 | 「测试模式」勾选写 SharedPreferences `ui/dryRun`；微信任务过滤：非「扫码」且 linkUrl 含 http | 界面重建会打回默认勾选；微信按钮只跑视频号任务（扫码/无链接=图片类不跑） | 用户 | 是 | `MainActivity.kt` |
| 2026-12-17 | 关注流程：点底部商家名字（`ocrAt 评论 dx -0.647`）→ 半屏账号页 → 点「关注」（exact，unless 已关注）→ wait → read `ocrAllText 已关注` → submit | 用户确认点底部名字进半屏页（不是点名字进主页，也不要用头像死坐标）；半屏页未关注是「关注」，点完变「√已关注」 | 用户确认 + 实测 | 是 | `wechat-task.json` |
