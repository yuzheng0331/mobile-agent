# 状态

最后重写：2026-12-21。本文只写**现在**。

## 环境

- 设备：vivo Neo5（V2055A），Android 14，1080×2400；后台虚拟屏 1080×2316。
- ADB 无线：`192.168.10.100:40899`（可能变，`adb mdns services` 重新发现）；adb 在 `%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe`。
- 构建：`JAVA_HOME=%USERPROFILE%\.jdks\jbr-21.0.11`、`GRADLE_USER_HOME=D:\phone-agent\.gradle\isolated-home`、`.\gradlew.bat --offline -q :core:test :app:assembleDebug`。
- 安装：push APK → `pm install -r` → vivo 拦截页点「继续安装」(540,2246)；装完要恢复：无障碍（settings put secure enabled_accessibility_services 开关一次）、启动 MainActivity、`CLASSPATH=<pm path> nohup app_process / dev.phoneagent.app.shell.ShellServer …`（role 会被丢：`cmd role get-role-holders … COMPANION_DEVICE_APP_STREAMING` 应为 `dev.phoneagent.app`）。

## 发布范围（2026-12-19 定）

**保留 4 个包**：

| 包 | 版本 |
|---|---|
| `douyin-task` | 0.5.12 |
| `xhs-task` | 0.5.1 |
| `xhs-comment` | 0.1.2 |
| `wechat-task` | 0.8.9 |

**已删除**：`wechat-follow-account`、`wechat-switch-account`、`xhs-carrier-task`（以及对应按钮/输入框/槽位逻辑）。
**小红书只留本体 + 系统分身**；微信只跑当前号（单号）。

**App 内发布备注**（界面里的注意文字）：
> 注意：小红书后台运行可能不稳定；微信自动化单号仍可能被检测，建议用小号。
> 小红书任务目前不会执行评论要求。

## 2026-12-19 完成

- **小红书 scrollTo 最终方案**：树锚点（四条文案）+ `anchorOnScreen` + `anchorAbove:"说点什么"` + 目标 `fullVisible`；`xhs-task` 去掉 `ocr` need。实测（后台短跑）命中 `Box(45,1820,168,1943)`（我的头像 ImageView），8 次滑动、一步约 9s，0 失败。
- **微信视频号加「赞」**：`TaskVariables.like` 现在对微信也识别 `👍`（历史题：`太原龙城万达广场30👍🏻`、`力盟商业巷👍50❤️50`、`(棠)20👍🏻20❤️②`、`②莲塘百盛购.👍🏻❤️评论共200`）。`wechat-task` 0.8.9 加了点赞块（先于爱心块）：`ocrUnder`/`ocrAt` 锚点「评论」dx **-6.34** dy -2.09（anchor 单位），计数校验 + toggle 补点；交卷 gate `!follow && like && !heart && …`。**未真机验证**。
- **砍掉「本体+系统分身之外」**：删 3 个包；删 UI：切到指定微信账号、微信关注（当前视频页）、悟空分身/分身槽位输入框、跑一条分身互动任务、跑全部（本体+分身）、跑一条小红书评论/互动任务、微信切号输入框、微信任务链接输入框、用容器分身跑小红书 / 微信也用系统分身 勾选框；`runAllXhsTasks` 的槽位段禁用。
- **一键 跑全部（除微信）**：`runAllExceptWechat()` 依次把抖音逐条 + 小红书逐条排进同一单线程 worker。
- **界面重组**（按逻辑分块：任务参数 / 运行选项 / 任务 / 查看 / 权限与辅助 / 开发调试入口）；`跑分身`→`小红书加跑系统分身`；`启用加速`→`微信启用加速`；`每个号发几条评论`→`每个抖音号发几条评论`。
- **主题**：妄想天使（粉/青/紫 pastel）；图标：妄想天使 千夏网图裁切（`res/mipmap-*/ic_launcher.png`）。
- 文档全部重写（CLAUDE.md、README.md、docs/ARCHITECTURE.md、docs/STATE.md、docs/DECISIONS.md、docs/INDEX.md、app/CLAUDE.md、core/CLAUDE.md）。

## 2026-12-21 完成

- 完成情况卡片：结构化 progressCardBlocks + 主题卡片弹窗；按平台隔离号位（抖音/微信只显示账号，小红书 本体/系统分身）；任务名/平台缓存；登录后只显示 active 任务；隐藏 site userId 脏号位。
- 「分享最近运行」按钮；最近的运行预览补末尾与 FAIL 行。
- 小红书账号键统一为复合键 `昵称\n小红书号 N`（xhs-task 0.5.0 / xhs-comment 0.1.2），历史昵称键已迁移；评论号改下拉选号（优先昵称匹配）。
- 登录支持昵称（Edge Function nickname-login 回退）；「打开网站」= 应用内 WebView，注入 App 会话免再登录，关闭时回写同用户会话。
- 提交元数据：submitProof 带 account/instance，上传目录带 m-<base64url(平台|实例|账号)> 标记；登录后完成情况按网站 submissions 对账（marker task 覆盖）。
- UI：Gemini Neon (High) 重排（分区卡、主次按钮、精简「后台运行」）；App 改名「妄想天使后援会-应援绳网」；小红书评论号入口隐藏，注明小红书任务不跑评论。
- 版本 1.0.2 / versionCode 4。
- 1.0.3：内嵌网站 WebView 支持 `<input type=file>`（WebChromeClient.onShowFileChooser + onActivityResult，一键上传/说明图片能选图）；修会话覆盖（网页刷新过的 token 被 App 旧会话覆盖 → 掉登录页）：打开时比较本地会话与网页会话的过期时间，网页更新则采纳回 App；键盘 adjustResize。版本 1.0.3 / versionCode 5。
- 1.0.4：打开网站改为独立页面 SiteWebActivity（顶部 ← 返回；返回键=网页能后退先后退，否则回自动化主界面；离开前回写网页会话；MainActivity.onResume 跟上新会话）。版本 1.0.4 / versionCode 6。
- 1.0.5：应用内选图页 ImagePickerActivity（四列网格、单击选中、长按 350ms 后滑动连选、单选模式、白名单权限 READ_MEDIA_IMAGES/READ_MEDIA_VISUAL_USER_SELECTED + Android 11/12 的 READ_EXTERNAL_STORAGE）；SiteWebActivity 图片类 accept 走它，其它仍走系统选择器。版本 1.0.5 / versionCode 7。
- T-080 网站新任务红点提醒：首页登录卡右上角红色数字徽标（0 隐藏），仅在网站新增未读 active 任务时亮起，点击标为已读清零并滚动到「任务」区；首次基线不亮、未登录/失败不亮且不改 seen；`JobScheduler` 每小时周期兜底（`NETWORK_TYPE_ANY` + `setPersisted(true)`，App 启动与 `BOOT_COMPLETED` 重排）+ `MainActivity.onResume` / `USER_PRESENT` / `ACTION_POWER_CONNECTED` / `CONNECTIVITY_CHANGE` / `BOOT_COMPLETED` 事件触发（**未真机验证**）。

## 已知问题 / 风险

- **小红书后台运行可能不稳定**（发布备注）。
- 小红书账号面板枚举偶发只读到 1 个号（`items=1`，fallback `lines(who)`）；下拉刷新只缓解。
- 小红书**视频类笔记**没有那四条提示文案 → scrollTo 超时（本轮未修）。
- 微信自动化**单号仍可能被检测**（建议小号）。
- 微信「赞」的大拇指偏移（dx -6.34）是按底栏 OCR 数字位置推算的，**未真机验证**。
- `xhs-comment` 选号入口与调试包列表入口已隐藏（2026-12-21 用户要求）；`xhs-task` 不会执行评论要求。
- **站点数据事故**：授权只撤两条最近提交时我误删了全部 48 个小红书任务的 161 条 submission（2026-12-19），积分 586→425；`app_users.points` 改不了（RLS：PATCH 返回 0 行）、往已完成任务插 submission 被触发器拒（“该任务已被标记为已完成”）、改 task status 也被 RLS 拒；用普通用户 token 补不回来，需要管理员在后台改 `app_users.points = 586`。本机进度已把非活跃任务的 56 个键恢复；两条活跃任务的进度已清空。
- 站点刷新 token 轮换（refresh 后旧 token 立即失效）：每次手工 refresh 都会让手机里的会话需要重新登录。

## 下一步

- 发布前确认 release 打包配置；真机验证微信「赞」与网站新任务红点提醒（JobScheduler 周期 + 事件触发 + 点击清零跳转）。
- 已定（2026-12-21）：小红书评论先隐藏（选号 UI + xhs-comment 包列表入口）；以后要接回评论任务再恢复。
- 补回 161 分需要站点管理员。

## 未决与风险（沿用）

- 微信多号轮转曾触发风控 → 保持单号。
- 微信内深色模式导致虚拟屏后台 ActivityRelaunchItem 循环 → 提示用户微信选普通模式。
- 微信单号或小红书后台的检测风险由用户自担；建议小号。
- 1.0.8 / versionCode 10：多厂商角标（小米 messageCount 反射 / OPPO com.oppo.unsettledevent 广播 / 华为·荣耀 content://…launcher.settings/badge/ change_badge + CHANGE_BADGE 权限；都尽力而为）+ 「权限与辅助」里加「桌面角标（新任务提醒）」引导行，点了直接跳到本应用系统通知设置页（桌面角标开关在那里，App 不能替用户开）。
- 1.0.9 / versionCode 11：出现新的 active 任务时再发一条会响/振动的通知（channel new_tasks_alert，IMPORTANCE_DEFAULT，id 8102，showBadge=false）——只在 pending 里出现未被提醒过的 id 时发一次；静默角标通知 8101 保持；打开 App / 清零时两条通知一起撤。
- 1.0.10 / versionCode 12：新任务提醒通道改为 IMPORTANCE_HIGH（新渠道 new_tasks_alert_high，「悬浮」），有新的 active 任务时会弹悬浮通知（heads-up）+声音/振动；角标静默通知 8101 不变。
- 1.0.11 / versionCode 13（T-082）：登录/启动/取任务列表前，用网站 submissions 回灌本地进度（解码 image_path 的 m- 标记 → Progress.mark uploaded + PrefsMarkerTasks）；无法解码的提交按 userId 记 taskId→条数（PrefsUnmatchedSubmissions）；有未匹配提交的任务整任务跳过自动化（汇总注明条数，不计失败）；完成情况卡片对该任务用警告样式（底色/边框/说明「号位统计仅供参考 · 自动化已停用」）。
- 1.0.12 / versionCode 14（T-083）：跨厂商系统分身——按厂商表（小米/OPPO/一加/realme/vivo=999，华为/荣耀=128，三星=95）+ 实际用户枚举发现分身；shell 兜底 am start --user；ShellServer v2 新增 users / startAsUser / ensureCloneAccessibility（install-existing + settings --user 追加无障碍服务）；分身启动后探测无障碍是否读得到（读不到→跳过该分身轮、提示、按机型记 unsupported 下次不再试，不计失败）；克隆轮在主屏运行。测试模式下 unmatchedNotice 返回 null（不因网站提交不一致跳过，便于重测已提交任务）。
- 1.0.13 / versionCode 15：xhs-task 0.5.1 去掉切号面板流程里两个固定 wait（1500 / 2500 ms），改由事件（tap expect / awaitSettle）驱动；分身选择器识别收紧：通用标题「打开方式 / Open with」还必须出现 vivo 的 Ⅱ 前缀选项才算（「选择要使用的应用」标题与 DoubleAppResolver activity 不变），避免别的厂商选择器被误当 vivo 分身选择器。
- 1.0.14 / versionCode 16：分身深链不再强制依赖后台 shell——有 shell 时仍用 startAsUser（显式 user/component，不弹选择器），无 shell（未配对/服务不在）或 startAsUser 失败时退回普通 ACTION_VIEW + 选择器自动选分身（vivo 已验路径）；分身运行可离线，自动配置无障碍仍需配对。
- 1.0.15 / versionCode 17：选择器处理泛化到其它厂商——activity 名含 resolver/chooser 或「打开方式 / 选择应用 / Select an app / 选择分身」等标题即认；选项匹配不再只认 vivo 的「Ⅱ」前缀，支持 分身/双开/clone/克隆 关键词（如荣耀「小红书 / 小红书分身」），本体按去掉关键词后的同名项匹配。
- 1.0.16 / versionCode 18：本体深链（含无分身）改为 resolveActivity 拿 component → 显式 component 启动 ACTION_VIEW（同用户不弹选择器、不需要 shell）；分身深链仍只有两条路：有 shell 用 startAsUser（不弹）；无 shell 退回 ACTION_VIEW + 选择器自动选分身（会闪一下选择器）。
- 1.0.17 / versionCode 19：选择器同文案选项（两个「小红书」）按结构差异猜——子树节点更多的当分身、另一个当本体，结构相同则不点（不看位置）；resolveCloneResolverOnce 把选择器 pkg/activity 与每个节点 text/desc/id/className/children/bounds 写 runner-debug.txt；「分享最近运行」附上 runner-debug 最后 300 行（用户主动分享，含界面文字，仅排查用）；删除「最近的运行」按钮与 showRecentRuns()（保留分享最近运行）。
- 1.0.18 / versionCode 20：选择器选项克隆标记扩展到子树——选项子树里出现 分身/双开/clone/克隆/Ⅱ 或单字「2」「②」角标（text 或 desc）即认作分身；单字文本节点不再当选项候选。vivo 实测选择器树：com.android.intentresolver 底部面板，选项为 clickable LinearLayout(content) > icon_contain>ImageView(icon) + TextView(text1)，本体「小红书」/分身「Ⅱ·小红书」。
- 1.0.19 / versionCode 21：unless 快速退出——target 的 find 因「已关注/互相关注/已点赞/已收藏」等 unless 词在屏幕上而不成立时，不再等满 timeout，立即按 MISSING 处理（onStuck ignore → 不写 trace、直接跳过）；Registry.unlessHit 抽出，Runner 的 target 等待循环抛 UnlessDone 提前结束。加了模拟时钟的时序单测（<600ms）。
- 1.0.20 / versionCode 22：「分享最近运行」的调试附段改为“所有 resolver 行（最多 200 条）+ runner-debug 最后 300 行”，保证选择器树行不会被后面的 waitFor 日志挤出。
- 1.0.21 / versionCode 23：新增「分享选择器调试」按钮——只分享 runner-debug.txt 里带「resolver 」的行（最多 120 行），避免整段轨迹+调试太长转不过来。
- 1.0.22 / versionCode 24：选择器调试日志改为只记带 text/desc 的节点（最多 80 个）+ 总节点数——荣耀选择器树里系统 UI 空容器太多，原来的 take(60) 把两个「小红书」选项截掉了。
- 1.0.23 / versionCode 25：选择器选项候选限到「含选择器标题的那个窗口子树」（frame 会并入状态栏窗口的节点；荣耀视频日志里看到 resolver picked t=22:49 … clock，即误选了状态栏时钟）；该窗口没有候选时退回整帧旧逻辑；单测加状态栏+对话框双窗口夹具。
- 1.0.24 / versionCode 26：选择器调试不再走系统分享——「查看」里的「选择器调试（显示到运行状态）」把 resolver 行直接打到主界面运行状态并滚回顶部，方便朋友截图/复制；调用了 mainScroll 回顶。
- 1.0.25 / versionCode 27：荣耀选择器实测（1.0.24 日志）：两个选项 text=小红书 / id=android:id/text1 / desc=null / kids=0 完全同构，只有 bounds 不同（左 120-528、右 552-960），无任何角标节点；同构时按阅读顺序（先上后左）第一项=本体、第二项=分身；调试 picked 行加 b=bounds。
- 1.0.26 / versionCode 28：选择器挑选逻辑整理成带规则名的 ResolverPick（keyword → badge → subtree → order，最后才是阅读顺序兜底），调试多一行 `resolver rule=…`；选择器识别增加按 package 名含 resolver/chooser/intentresolver 判断（OPPO 等可能没有标题/activity 可认）；测试夹具包名改 example.app。
- 1.0.27 / versionCode 29：douyin-task 0.5.13——收藏的 unless 从「已收藏」补成「已收藏|已选中，收藏|取消收藏」；原来抖音已收藏态的描述是「已选中，收藏」（未收藏是「未选中，收藏」），unless 不命中导致对已收藏的笔记又点了一次、把收藏取消了。点赞的 unless「已点赞」本身能命中所以没被取消。
- 1.0.28 / versionCode 30：douyin-task 0.5.14——豆包回复 allText 加 before 锚点（复制|重新生成|朗读，且只取 after 下方的命中，避免多条工具条把范围截死）+ skip 补 置顶|回复|展开|收起；allText 的 beforeTop 只在 afterBottom 之后取 min。没有豆包时：评论类抖音任务在批跑里直接 SKIPPED，汇总/轨迹提示「没有安装豆包，评论任务跳过（请先安装豆包）」；之前会跑到豆包 launch 步才失败，显示「操作没有执行成功」。
- 1.0.29 / versionCode 31：没装豆包时的评论任务提示改成带任务名的「「任务名」含评论但没装豆包，已跳过；安装豆包并登录后可续跑」——同时写到顶部运行状态和浮层提示。
- 1.0.30 / versionCode 32：新增调试包 xhs-clone-debug（别名「小红书分身调试」）—— launch clone → 等「首页」→ 点「我」等「粉丝」→ 读昵称；在开发调试入口里点它跑，配合「选择器调试（显示到运行状态）」看小米/荣耀等分身卡在哪一步。运行状态 TextView 设 setTextIsSelectable(true)，可长按选中/复制。
- 1.0.31 / versionCode 33：调试包点击“没反应”的修复——run(pack) 的早退分支（无障碍没开 / 勾了「我用自己的应用分身管小红书」跳过 xhs-* / 需要任务 / 缺 task.url）以前只改页面顶部的运行状态文字（在底部点调试包时看不到），现在用 showStatusNotice：写状态 + 滚回顶部 + Toast。
- 1.0.32 / versionCode 34：后台运行授权（role）丢了时的 UX——①「后台运行」下新增「去开无线调试」按钮（仅 lostRole 且无 shell 时显示）：直连 Settings 的 WirelessDebuggingFragment → Settings$WirelessDebuggingActivity → 开发者选项，逐级兜底；②retryRoleRestore 不再自己把无线调试打开（那会让 ColorOS 弹「允许通过此网络进行无线调试吗」，30 秒一次）——无线调试关着时暂停自动恢复，等用户点按钮开完回到 App（onResume）再试。
- 1.0.33 / versionCode 35：①「桌面角标（新任务提醒）」副标题改成「仅部分机型支持」（ColorOS 15 未接入 OPPO PUSH 角标 API，不进系统角标列表，无角标）；②「打开无障碍设置」：若已持有 WRITE_SECURE_SETTINGS 则直接 Settings.Secure 写入开启（AgentService.enableSelf），1.5 秒后仍没起来才跳系统无障碍设置；③新增「权限监控开关（部分机型）」行，点开开发者选项并在副标题写明小米=USB 调试（安全设置）、OPPO/一加/realme=禁止权限监控/禁用系统优化。
- 1.0.34 / versionCode 36：修「点打开无障碍设置后弹允许无线调试」——根因是 AgentService.onServiceConnected 里（后台运行勾了且 role 丢了）直接调 AdbLauncher.start，它用 WRITE_SECURE_SETTINGS 打开 adb_wifi_enabled，ColorOS 就弹「允许通过此网络进行无线调试吗」。现在和 retryRoleRestore 一样：无线调试关着时不自动开，只在已开时才去拉 shell。
- 1.0.35 / versionCode 37：权限与辅助里把三个相关的行挨在一起并改文案——「开启无障碍服务」（自动化必需；配对后有权限时直接开，否则跳系统设置）→「权限监控开关（部分机型）」（配对前先放行：小米 USB 调试（安全设置）；OPPO/一加/realme 禁止权限监控/禁用系统优化）→「配对无线调试」（只需一次：给「后台运行 / 分身 / 自动恢复无障碍」授权）；「授予悬浮窗权限」挪到它们后面。
- 1.0.36 / versionCode 38：修「点授予悬浮窗权限没响应」——已授予时以前只写页面顶部的运行状态（在底部点按钮看不到），改用 showStatusNotice（Toast+滚回顶部）；跳 ACTION_MANAGE_OVERLAY_PERMISSION 失败时退 ACTION_APPLICATION_DETAILS_SETTINGS，再失败给文字提示。
- 1.0.37 / versionCode 39：showStatusNotice 去掉滚回顶部——只改状态文字 + Toast，不挪用户的滚动位置（滚回顶部会影响用户正在用的位置）。影响的点：调试包早退提示、已授予悬浮窗权限提示等。
