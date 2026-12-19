# UI 美化：「天使」主题（Angels of Delusion）

日期：2026-12-19　范围：只改主界面的样式（UI 表现层）

## 改了哪些文件

| 文件 | 改动 |
|---|---|
| `app/src/main/java/dev/phoneagent/app/MainActivity.kt` | 只加了代码，没删也没改原有语句，唯一的例外是 `setContentView` 那一行（见下）。 |
| `app/src/main/AndroidManifest.xml` | `<application>` 加了 `android:theme="@style/Theme.PhoneAgent"`，其他不动。 |
| `app/src/main/res/values/colors.xml`（新） | 主题配色。 |
| `app/src/main/res/values/themes.xml`（新） | `Theme.PhoneAgent`，parent 是 `android:Theme.Material.Light.NoActionBar`。 |
| `app/src/main/res/drawable/*.xml`（新，共 13 个） | `angel_window_bg`、`angel_card_bg`、`angel_card_hero_bg`、`angel_section_bg`、`angel_btn_primary`、`angel_btn_secondary`、`angel_input_bg`、`angel_note_bg`、`angel_status_bg`、`angel_divider`，以及矢量图 `ic_angel_star`、`ic_angel_heart`、`ic_angel_sparkle`、`ic_angel_wings`。 |

图标、packs、core、docs/specs 和其他 Kotlin 文件都没动。

### MainActivity.kt 改动明细
- 加了 5 个 import（`ColorStateList`、`Typeface`、`TypedValue`、`Gravity`、`ViewGroup`）。
- 在 `onCreate` 原有的 `apply { }` 里加了几行登记语句。它们只记下这是哪种控件，不改文案、顺序和监听：
  - `angelPrimary += this`：「登录」「跑全部（除微信）」
  - `angelSections += this`：6 个「—— … ——」分区标题（原文本不变）
  - `angelNotes += this`：「注意：…」提示
- `setContentView(ScrollView(this).apply { addView(column) })` 改成在后面接 `.also { applyAngelTheme(it, column) }`。
- 在 `onCreate` 后面新加了一组 private helper：`applyAngelTheme / angelCard / styleTree / styleSection / styleNote / styleBody / styleInput / styleCheck / styleButton / styleDivider` 等。

`applyAngelTheme` 把 `column` 原有的直接子控件**按原顺序**分组，放进圆角卡片：第一组是登录区，之后每遇到一个分区标题就开一张新卡。分完组再按控件类型递归套样式。`refreshPacks()` 之后加进来的包按钮由 `OnHierarchyChangeListener` 补上样式。onClick、监听、pref 读写、hint、contentDescription、text 一律没碰。

## 设计要点
- **配色**：参考图里的粉（#F28DC0）、薰衣草紫（#A98BD6 / #E5D9FF）和水蓝（#8FD9E4）三色 pastel。文字用深紫墨色 #3E2A55 / #5E2F8F。
- **背景**：窗口背景是粉白 → 淡紫 → 水蓝的竖向渐变，右上一团粉色光晕、左下一团水蓝光晕，四边散着星星、爱心和闪光。
- **卡片**：近白半透明卡片，圆角 22dp，粉色细描边，带粉色阴影（`outline*ShadowColor`）。右上角放水蓝闪光，左下角放小星。
- **登录卡**：顶部一条粉→紫→水蓝的彩带，中间一对**天使翅膀夹粉心**的徽记（用矢量图画的，不是 App 图标）。
- **分区标题**：原文字居中放进渐变胶囊（粉→紫→水蓝，白描边），深紫粗体 15sp，左边一颗星、右边一颗心（compound drawable，不改文本）。
- **主按钮**（登录、跑全部（除微信））：深粉 #C2387E → 紫 #7B4FC9 渐变，白色粗体 16sp，高 52dp，有阴影，按下颜色变深，带涟漪。
- **次级按钮**：白底、粉描边、深紫字 15sp，按下变浅粉。禁用时是灰紫底配灰字。
- **输入框**：白底圆角 14dp，淡紫描边，获得焦点时描边变成 2dp 深粉。提示文字是 #85709A。
- **复选框**：勾选时深粉，未勾选时淡紫。
- **状态文字**（登录状态、运行结果、无障碍状态）：放进浅紫圆角块。「注意」提示放进浅粉块，左边一道粉色竖条。
- **分隔线**：两端淡出的粉→紫→水蓝渐变细线。
- **可读性**：所有文字至少 14sp（要求是 ≥13sp）。对比度：正文和白底 >10:1，白字和主按钮渐变两端分别约 5.0:1 和 5.5:1，提示文字和白底约 4.4:1。
- **edge-to-edge**：新主题没有 ActionBar，而 targetSdk 35 在 Android 15 上会强制 edge-to-edge，所以 ScrollView 按 systemBars 和输入法的 insets 加了内边距，内容不会钻到状态栏或导航栏下面。旧系统上这些 insets 是 0，不受影响。状态栏和导航栏是浅色，图标是深色。

## 依赖 / 主题选择
`app/build.gradle.kts` 只依赖 `:core`、onnxruntime、litert、kadb 和 coroutines，**没有 AppCompat 或 Material Components**。所以用了平台自带的 `android:Theme.Material.Light.NoActionBar`，没有新增依赖。

## 构建 / 测试
```
$env:JAVA_HOME="$env:USERPROFILE\.jdks\jbr-21.0.11"
$env:GRADLE_USER_HOME="D:\phone-agent\.gradle\isolated-home"
.\gradlew.bat --offline -q :core:test :app:assembleDebug
```
- 结果：**成功（exit 0）**，没有输出错误。
- `app/build/outputs/apk/debug/app-debug.apk` 在 21:05 重新生成。
- `:core:test`：core 没改，Gradle 直接沿用了 19:52 的测试结果，共 60 个 suite、375 个测试，0 失败。

## 需要注意的地方
- **还没在真机上看过效果。** 检测到有设备连着，但那是你在用的手机，我没有擅自覆盖安装。需要的话装上 `app-debug.apk` 看一眼。
- 加主题之后，原来系统默认主题的标题栏（ActionBar，显示 "Phone Agent"）没了。这是 NoActionBar 本来的效果。
- 主题加在 `<application>` 上，debug 的 `OcrBenchActivity` 也会用到它（浅色、无标题栏），功能上没有影响。
- 以后如果在 `onCreate` 里新增分区标题或主按钮，记得也加一行 `angelSections += this` / `angelPrimary += this`。不加的话也能用，只是会显示成普通正文或次级按钮。
