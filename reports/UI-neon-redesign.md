# UI 层次重排与小红书选号弹窗回执（妄想天使主题）

日期：2026-12-21  
范围：仅调整 `MainActivity` 主界面表现层与主题 drawable 资源，不改任务执行逻辑、进度键、`packs/`、`docs/`、`core/` 与既有配色/依赖。

## 改了哪些文件

| 文件 | 改动说明 |
|---|---|
| `app/src/main/java/dev/phoneagent/app/MainActivity.kt` | 重排主界面 7 个分区卡片的视觉层次与排版；拆分「后台运行」长复选框文案为短标题 + 状态徽章 + 小号说明；将原生 `Spinner` 替换为「妄想天使」主题选号触发卡与底部选号弹窗 `showXhsAccountPicker`；折叠默认收起的「开发调试入口」。未改动任务执行、进度读写、pref 键名与 `resolveXhsCommentAccount` 迁移/提示逻辑。 |
| `app/src/main/res/drawable/angel_card_focus_bg.xml`（新） | 「任务」核心区卡片背景（顶部粉→紫→水蓝渐变彩条 + 强化粉色描边）。 |
| `app/src/main/res/drawable/angel_btn_soft.xml`（新） | 轻辅助按钮背景（淡蓝雾底 + 水蓝细边，用于「打开网站」「最近的运行」「分享最近运行」「关闭」）。 |
| `app/src/main/res/drawable/angel_btn_row.xml`（新） | 权限/辅助设置行与调试包按钮背景（白底 + 淡紫细边，降低视觉噪音）。 |
| `app/src/main/res/drawable/angel_selector_bg.xml`（新） | 小红书评论号选择器触发卡背景（支持普通/按下/禁用态与涟漪）。 |
| `app/src/main/res/drawable/angel_sheet_bg.xml`（新） | 选号底部弹窗容器背景（顶部 24dp 圆角 + 粉白到淡蓝渐变）。 |
| `app/src/main/res/drawable/angel_picker_item_bg.xml`（新） | 选号弹窗未选中项卡片背景。 |
| `app/src/main/res/drawable/angel_picker_item_selected.xml`（新） | 选号弹窗已选中项卡片背景（浅粉到浅紫渐变 + 2dp 深粉描边）。 |
| `app/src/main/res/drawable/angel_pill_aqua.xml`（新） | 水蓝状态徽章（已授权 / 已开启 / 切换）。 |
| `app/src/main/res/drawable/angel_pill_lavender.xml`（新） | 浅紫状态徽章（shell 模式 / 计数 / 展开收起）。 |
| `app/src/main/res/drawable/angel_pill_blush.xml`（新） | 浅粉提醒徽章（未授权 / 待恢复 / 未开启 / 主操作区）。 |
| `app/src/main/res/drawable/angel_pill_selected.xml`（新） | 深粉→紫渐变选中胶囊（选号弹窗 `✓ 已选` 标识）。 |
| `app/src/main/res/drawable/angel_section_accent.xml`（新） | 分区标题左侧竖向渐变视觉锚点条。 |
| `app/src/main/res/drawable/angel_hairline.xml`（新） | 卡片内表单项/选项行轻分隔线。 |
| `app/src/main/res/drawable/angel_status_aqua_bg.xml`（新） | 12dp 圆角水蓝正向状态条（已登录 / 无障碍已开启，适配多行不失真）。 |

所有新增 drawable 均复用 `res/values/colors.xml` 已有 `@color/angel_*` 配色，未新增依赖或字体。

## 设计要点

### 1. 精简「后台运行」复选框（不丢信息）
- 复选框主文案收敛为简洁的 **「后台运行」**，右侧配实时状态徽章（`已授权` / `shell 模式` / `待恢复` / `未授权`）。
- 原先塞在复选框里的长说明下沉到复选框正下方缩进小号提示文字（`12.5sp` `angel_ink_soft`），完整保留虚拟屏说明与各种授权状态提示。
- 微信深色模式提醒（「后台跑微信：先把 微信 → 我 → 设置 → 通用（界面与显示）→ 深色模式 选『普通模式』」）放入独立缩进浅粉提示条（`12sp` `angel_note_text`），不再与复选框正文挤成一团。
- 同卡内的「测试模式」「我用自己的应用分身管小红书」也统一拆分为「短标题 + 缩进小号副说明」，并用 1dp 浅紫细线分隔各选项行。

### 2. 重建全页视觉层次与按钮主次
- **分区锚点与留白**：去掉原先居中胶囊里的 `—— … ——` 文本破折号，改为左对齐 `竖向渐变条 + 16.5sp 深紫粗体标题 + 右侧状态/角色徽章 + 渐变分隔线`，卡片间 16dp 留白、卡内 12dp 轻分隔线。
- **四档按钮主次分明**：
  1. **主操作 CTA（`angel_btn_primary`）**：仅保留「登录」与「跑全部（除微信）」两处，深粉→紫渐变、52dp 高、白色 16sp 粗体带阴影；「任务」卡片本身升级为 `angel_card_focus_bg` 并标注「主操作区」，将「跑全部（除微信）」置于任务卡首位作为页面核心焦点。
  2. **次级业务按钮（`angel_btn_secondary`）**：用于单平台运行（「跑所有小红书任务（逐条）」「跑所有抖音任务（逐条）」「跑微信视频号任务（当前号）」）及「完成情况（任务 × 号位）」，归拢在「单平台运行」副标题下。
  3. **轻辅助按钮（`angel_btn_soft`）**：水蓝雾底，用于与「登录」并排的「打开网站」，以及「查看」卡内双列并排的「最近的运行」「分享最近运行」。
  4. **设置入口行（`angel_btn_row`）**：「权限与辅助」4 个系统跳转改为「主标题 + 小号说明 + 右侧 `›` 箭头」的设置列表样式，消除 20+ 字超长按钮折行；「开发调试入口」默认折叠并显示包数量，点击标题展开/收起，避免与日常任务混杂。
- **字号与状态反馈**：建立 `20sp 主标题 → 16.5sp 分区标题 → 15sp 控件/选项 → 13sp 表单标签 → 12–12.5sp 辅助说明 → 11.5sp 状态徽章` 字号阶梯；登录状态条与无障碍状态条按正向（水蓝）/提醒（浅粉）/中性（浅紫）自动变色；`status` 运行状态框在无输出时自动隐藏，写入日志后带「运行状态」标题展示。
- **兼容性**：保留 `angelCard(hero)`、`styleBody`、`styleButton` 既有签名，「完成情况」卡片弹窗（`showProgressCards`）直接复用无回归。

### 3. 主题化「小红书评论号账号名」选号界面
- **触发控件**：替换原生 `Spinner` 为圆角选择器卡片（保留 `contentDescription = "小红书评论号账号名"`），已选时双行显示「昵称（15sp 粗体）」+「小红书号（12.5sp 浅色）」与右侧 `切换 ▾` 徽章；未选时显示提示与 `选择 ▾`；无可用账号时禁用并显示 `暂无`。
- **底部主题选号弹窗（`showXhsAccountPicker`）**：
  - 底部圆角 sheet（`angel_sheet_bg`）+ 顶部拖拽条 + 标题「选择小红书评论号」与账号数副标题 + 右上角 `✕` 与底部「关闭」按钮（均支持关闭，同时支持点外部/返回键关闭，并避让底部导航栏 insets）。
  - 账号列表支持自动限高（最大占屏高约 52%）平滑滚动；每项展示左侧昵称首字圆章、中间「昵称 + 小红书号」双行信息、右侧选中态 `✓ 已选` 深粉渐变胶囊与高亮描边（未选为空心圆环）。
- **逻辑 100% 保留**：
  - 选项来源仍为 `xhsCommentAccounts(Progress(PrefsProgressStore(applicationContext)).snapshot())`。
  - 选中后仍将复合键 `昵称\n小红书号 N` 原样写入 `SharedPreferences("comment_accounts")` 的 `commentAccount.xhs`。
  - 完整保留 `resolveXhsCommentAccount(saved, accounts)` 的旧昵称唯一匹配自动迁移、无法唯一匹配提示与空账号提示逻辑。

## 构建与测试结果

执行命令：

```powershell
$env:JAVA_HOME="$env:USERPROFILE\.jdks\jbr-21.0.11"
$env:GRADLE_USER_HOME="D:\phone-agent\.gradle\isolated-home"
Set-Item -Path 'Env:ORG_GRADLE_PROJECT_kotlin.compiler.execution.strategy' -Value 'in-process'
.\gradlew.bat --offline -q :core:test :app:assembleDebug
```

- 构建结果：**通过（exit 0）**。
- `:core:test`：共 **63** 个测试集、**398** 项测试，**0 failures / 0 errors / 3 skipped**（全部通过，无回归）。
- 产物：`app/build/outputs/apk/debug/app-debug.apk`（`158,040,398` 字节，已重新生成）。
- `git diff --check app/src/main/java/dev/phoneagent/app/MainActivity.kt`：**通过（exit 0）**。

## 未验证项

- 本次未安装到真机，未在真机屏幕上进行实际视觉排版、触控手感、小屏/大字号缩放、底部选号弹窗滚动与导航栏避让（edge-to-edge insets）验收，待主控真机安装 `app-debug.apk` 实测确认。
- 未在真机上实测「后台运行」各授权状态切换、无障碍状态实时变色、小红书评论号选号保存与旧昵称迁移提示的实际交互流程。
