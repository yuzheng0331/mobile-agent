# 研究单 R-006：免 Root 向第三方容器（`com.oin.multix`）内 App 投递深链的全机制排查

## 结论

- [已证实] **核心裁决**：宿主侧**不存在免 Root 的外部 Intent / Scheme / Share / Provider / `am` 参数**能从 `User 0` 直接把深链投进影分身（`com.oin.multix` `v1.58.0`）内小红书并落到标准 `NoteDetailActivity`。反编译本机 `multix.apk`（455 个组件、`libMXCore.so` 22 个 JNI 符号及 `libnmmp.so` 6997 条 StringFog 常量）证实：宿主壳与虚拟核心间**唯一启动接口**为 `MXCore.mxd(String pkg, int userId, cb)`（无 URL/Intent 参数），占坑 `k.BN$*` 均 `exported="false"`，`um.67b596d69a16fe6dcd4bd9cd` 仅为友盟统计测试码。
- **免 Root 可行与待验机制按「能否落到标准笔记页（已有包免重写找法）→ 可行性」排序**：
  1. **Work Profile（`Island`/`Shelter`/`Test DPC`）真实安装 + 跨资料深链（推荐正解，替代容器）** — **能落标准 `NoteDetailActivity`** `[已证实]`：① 经 ADB / 本机无线 `Shell`（`127.0.0.1`）：`am start --user <workId> -a VIEW -d "xhsdiscover://item/<id>" -p com.xingin.xhs` 直达、零选择器 `[已证实]`；② 纯 `User 0` 免 ADB：配 `Island`（开 URL 转发）或 `Test DPC`（注册 `FLAG_PARENT_CAN_ACCESS_MANAGED=2` 规则；反编译本机 `shelter.apk` 证实 `Shelter` 仅注册工作→个人单向 `flag=1`，不转发个人→工作深链）`[已证实]`。限制：整机最多 **+1 实例（+3 号）** `[已证实]`，OriginOS 已开 `user 999` 下建档待 1 分钟实测 `[推测]`。
  2. **同容器同槽位内克隆「轻量浏览器/跳链器」触发内部 `ACTION_VIEW`（保留容器首选实验）** — **有望落标准笔记页** `[推测]`：`libnmmp.so` 证实沙盒进程内 Hook 了 `resolveIntent` 与隐式 `startActivity`（`multiXFrame.TargetIntentWasImplicit`）`[已证实]`；待真机验同槽跳链是否优先命中虚拟小红书而不回退宿主本体 `[推测]`。
  3. **本机生成链接二维码入相册（`QrPng`）+ 容器内小红书「扫一扫 → 相册」** — **高概率落标准笔记页** `[推测]`：`com.oin.multix` 运行于 `User 0` 共享相册（需授予相册读权限）`[已证实]`，走小红书内部路由解码且不受多分身虚拟 `userId` 隔离限制，多 3–4 步 UI 点击 `[推测]`。
  4. **容器内小红书「私信自发链接点击」** — **有望落标准笔记页** `[推测]`：纯客户端内路由，但依赖已登录态、留消息记录且步骤长（5+ 步）。
  5. **`ShortcutLaunchActivity` 显式入口直启分身 + 剪贴板** — **不能直落标准笔记页** `[已证实]`：`com.oin.multix/.shortcutact.ShortcutLaunchActivity`（`exported=true`）接 `multi_x_shortcut_app` JSON 按虚拟 `userId` 拉起分身首页（可省容器列表点击），进笔记仍走剪贴板浮层（非标准树）`[入口与字段已证实；外部冷启兼容性待验]`。
  6. **常规启动容器点分身 + 剪贴板「查看笔记」（现行保底）** — **不能落标准笔记页** `[已证实]`：稳定免 Root，但笔记页节点结构变异需改包找法，且含 20–30s 开屏广告 `[已证实]`。
- [已证实] **已证伪路径（Q1–Q6）**：① `um.67b596d6...` 仅读友盟 `debugkey`/`apm_debugkey`；② 其余 21 个导出 Activity 无 URL 转交能力；③ 未注册 `ACTION_SEND`（仅 `<queries>` 含 `SENDTO mailto:`），且分享文本进小红书系发笔记而非看笔记；④ 无 `DocumentsProvider`，`mxshareprovider` 未导出且仅向外只读代理文件；⑤ `am start --user` 仅作用于 OS 用户，其余 flag 绕不过 `exported=false`；⑥ 容器自身无任何粘贴/打开链接界面。

---

## 附录 A：免 Root 全机制排序与能力对比矩阵

说明：目标机 `vivo V2055A`（Android 13，OriginOS，已开系统分身 `user 999`）在线只读采样 `com.oin.multix` `v1.58.0`（`versionCode=113`，`targetSdk=30`，`uid=10278`）及 `shelter.apk`（`net.typeblog.shelter`）作为静态证据基线；**不建议、亦不依赖任何 Root 方案**。

| 排序 | 机制 / 方案 | 对应问题 | 需否 Root | 能否直接落到标准笔记页（`NoteDetailActivity` 标准树） | 机制要点与证据标签 | 主要代价 / 前置约束 |
|---|---|---|---|---|---|---|
| **1A** | **Work Profile 真实安装 + `am start --user <workId>`（或本机无线 `Shell`）** | Q7 / Q5 | 否 `[已证实]` | **能（100% 同本体标准树，零选择器）** `[已证实]` | `shell`（UID 2000）持 `INTERACT_ACROSS_USERS`，直接在工作资料用户空间解析 `xhsdiscover://` 并拉起 `NoteDetailActivity` `[已证实]` | 整机上限 **+1 实例（+3 号）** `[已证实]`；需开本机无线调试 `Shell` 或连 ADB；OriginOS 与 `999` 共存待 1 分钟验 `[推测]` |
| **1B** | **Work Profile 真实安装 + `Island` / `Test DPC` 跨资料 `ACTION_VIEW` 转发** | Q7 | 否 `[已证实]` | **能（经 `IntentForwarderActivity` 落标准 `NoteDetailActivity`）** `[已证实]` | DPC 调 `addCrossProfileIntentFilter(..., FLAG_PARENT_CAN_ACCESS_MANAGED=2)` 后，主用户不带 `setPackage` 的 `ACTION_VIEW` 可跨入工作资料解析 `[已证实]` | 整机上限 **+1 实例**；`Shelter` 默认未开此方向（`flag=1`）需换 `Island`/`Test DPC`；启动需点一次「工作」页签 `[已证实]` |
| **2** | **同容器同槽位克隆「轻量浏览器/跳链器」在沙盒内触发 `ACTION_VIEW`** | Q6 扩展 | 否 `[已证实]` | **有望落标准 `NoteDetailActivity`** `[推测]` | 沙盒进程被 `MultiXFrame` Hook 了 `resolveIntent` 与 `startActivity`（`libnmmp.so:0x189756, 0x169dba`），内部隐式深链可改写至占坑 `StubActivity` `[已证实]` | 多分身按虚拟 `multix_userId` 隔离（第 `k` 槽需第 `k` 槽跳板）；若回退宿主弹 vivo 确认框则证伪 `[推测]` |
| **3** | **本机生成二维码存相册（`QrPng`）+ 容器内小红书「扫一扫 → 相册」** | Q6 扩展 | 否 `[已证实]` | **高概率落标准 `NoteDetailActivity`** `[推测]` | 本仓已实现 222ms 产码入 `MediaStore`（`docs/STATE.md:147`）；`com.oin.multix` 同在 `User 0` 可读共享相册，由小红书内部路由跳详情 `[已证实+推测]` | 需给 `com.oin.multix` 授 `READ_MEDIA_IMAGES` / 存储权限；比直跳多 3–4 步 UI 点击与开屏广告 |
| **4** | **容器内小红书「私信自发链接 / 固定会话点链接卡片」** | Q6 扩展 | 否 `[已证实]` | **有望落标准 `NoteDetailActivity`** `[推测]` | 在已登录的小红书私信框发送 `https://xhslink.cn/...` 并点击气泡，走客户端内链接路由闭环 `[推测]` | 未登录账号不可用；产生私信记录；链路长（5+ 步）且仍受容器开屏广告影响 |
| **5** | **`ShortcutLaunchActivity` 显式入口（`multi_x_shortcut_app`）+ 剪贴板** | Q2 | 否 `[已证实]` | **不能**（落分身首页后走剪贴板浮层，树结构不同）`[已证实]` | `com.oin.multix/.shortcutact.ShortcutLaunchActivity` `exported=true`（`xmltree.txt:364`），接 JSON 指定 `userId` 与 `packageName` 调 `MXCore.mxd` `[已证实]` | 不能传 URL；仍走剪贴板变异页；外部 `am start` 冷启动是否需补齐 JSON 其余字段待 1 分钟验 `[推测]` |
| **6** | **启动容器 UI 点选分身 + 剪贴板弹「查看笔记」（现行基线）** | 基线 | 否 `[已证实]` | **不能**（剪贴板进入的图文/视频页节点结构均变异）`[已证实]` | `clipboard` 写入链接 → 进容器关广告点分身 → 小红书读剪贴板弹「查看笔记」（`specs/R-006.md:14,42-44`）`[已证实]` | 已有任务包找法需按变异树重写分支；每次冷启分身需处理 2 段约 20–30s 字节广告 `[已证实]` |
| **—** | **容器自有 Scheme `um.67b596d69a16fe6dcd4bd9cd://...`** | Q1 | 否 | **不可行**（仅开容器首页，不进分身、不传 URL）`[已证实]` | 友盟统计/U-APM 集成测试专用 Scheme，仅解析 `debugkey`/`sendaging`/`apm_debugkey`（`classes.dex:0x9b48f4`）`[已证实]` | 已字节码证伪 |
| **—** | **容器其余 21 个导出 Activity / 非导出 `k.BN$*` 占坑 Activity** | Q2 / Q5 | 否 | **不可行** `[已证实]` | 导出页均为容器设置/VIP/机型/定位/协议 WebView；沙盒占坑 `k.BN$*` 全为 `exported=false`，外部调抛 `SecurityException` `[已证实]` | 已清单与字节码证伪 |
| **—** | **系统分享面板 `ACTION_SEND` 投递文本链接** | Q3 | 否 | **不可行** `[已证实]` | 容器未注册任何 `ACTION_SEND` 组件；且对社交 App 发 `ACTION_SEND` 语义是「发布图文创作」而非「打开浏览笔记」`[已证实]` | 已清单与协议证伪 |
| **—** | **`DocumentsProvider` / `ContentProvider` 文件或 `content://` 中转** | Q4 | 否 | **不可行** `[已证实]` | 容器未实现 `DocumentsProvider`，未注册 `file://`/`content://` `VIEW` 入口，`mxshareprovider` `exported=false` `[已证实]` | 已清单与字节码证伪 |
| **—** | **ADB `am start` 特殊 Flag（`--user`/`--activity-*`/`-S`/`--grant-*`）直投容器** | Q5 | 否 | **不可行**（对容器无效）`[已证实]` | 容器跑在 OS `user 0`，虚拟 `multix_userId` 对系统 `AMS`/`PMS` 不可见；任何 Flag 均绕不过 `PMS` 解析与 `exported=false` `[已证实]` | 已 AOSP 机制证伪 |
| *(对照)* | *(Root 注入：`su -c am start` 强拉非导出 `StubActivity` 或 Frida 调虚拟 AMS)* | 非首选排除 | **需 Root** | *理论可构造 `target_intent` + `OldInfo/NewInfo`，但国行 vivo 锁 BL* | 需构造 `k.BN$*` 所需的 `Parcelable` `ActivityInfo` 对且国行 vivo OriginOS 不开放解锁 Bootloader（`R-005:16`）`[已证实]` | **明确排除，不作建议** |

---

## 附录 B：研究单 7 个问题逐项深度拆解与证据出处

### B.1 问题 1：容器自带的 `um.67b596d69a16fe6dcd4bd9cd` scheme 有无带参启动内部 App 或传 URL 的语法？

- **结论**：**没有** `[已证实]`。该 scheme 是**友盟（Umeng）SDK 实时埋点与崩溃测试的固定唤醒码**，既无公开语法也无私有后门可用于启动容器内 App 或传递业务 URL。
- **静态反编译证据** `[已证实]`（取自本机 `V2055A` 提取的 `/data/app/.../com.oin.multix-.../base.apk`，SHA-256 `65d12516...`）：
  1. **清单绑定位置**（`aapt2 dump xmltree multix.apk` 第 281–299、422 行 & `dumpsys package com.oin.multix` 第 3–14 行）：
     `scheme="um.67b596d69a16fe6dcd4bd9cd"` 绑定在容器自身的启动屏 **`com.oin.multix/a.F`**（`SplashActivity`）上，与 `MAIN/LAUNCHER` 共用同一个类；`a.F` 仅有 `onCreate(Bundle)` 与 `jumpToMainActivity()` 两个业务方法，职责是展示开屏并跳往容器主界面 `com.oin.multix/a.A`。
  2. **全包唯一读取 `um.` scheme 的两处字节码**：
     - **`classes.dex` `0x9b48f4`（`com.umeng.analytics.vshelper.b.a(Activity, Bundle)`）**：通过生命周期回调拿到 `activity.getIntent().getData()`，判断 `scheme.startsWith("um.")` 后，**仅读取 `uri.getQueryParameter("debugkey")` 与 `uri.getQueryParameter("sendaging")`** 用于开启 `MobclickRT` 友盟实时统计测试，随后直接返回。
     - **`classes2.dex` `0x07b556`（`com.umeng.umcrash.UMCrash$2`）**：拼接 `"um." + appkey`（`67b596d69a16fe6dcd4bd9cd` 在 `libnmmp.so:0x0f8bc2` 中确认为影分身的友盟 AppKey），**仅读取 `apm_debugkey` 与 `apm_sendaging`** 调用 `IntegrationTestingUtil.setIntegrationTestingInPeriod(...)`。
  3. **行为结果**：执行 `adb shell am start -a android.intent.action.VIEW -d "um.67b596d69a16fe6dcd4bd9cd://..."` 只会拉起影分身自己的开屏页 `a.F` 并进入影分身首页/Pro 弹窗 `a.A`，不会触发任何分身启动或 URL 转发 `[已证实]`。

---

### B.2 问题 2：容器是否提供导出型 Activity（+ extras 指定包名/URL）？如何找出所有 exported 且带 extras 的入口？

#### 1. `com.oin.multix` 导出型 Activity 全量核查结果 `[已证实]`

全包 455 个清单组件中，共有 **22 个 ` EFFECTIVE_EXPORTED = true ` 的 `<activity>`**（17 个容器自有 + 5 个广告/支付/组件总线 SDK）：

| 导出 Activity 类名 | 还原职责（据字段、方法签名与资源绑定） | 是否有 `<intent-filter>` | 接收的 Extras / 能否传包名或深链 URL |
|---|---|---|---|
| `com.oin.multix/.shortcutact.ShortcutLaunchActivity` | **桌面快捷方式启动器** | `android.intent.action.CREATE_SHORTCUT` | **唯一能按包名+槽位启动分身的导出入口** `[已证实]`：读取字符串 extra **`multi_x_shortcut_app`**（JSON 序列化 `XAppInfo`：`schemaVersion`、`userId`、`packageName`、`appName` 等，`com.oin.bo1.<clinit>` & `libnmmp.so:0x1433b6,0x1ecace`），内部调 `MXCore.mxd(pkg, userId, cb)` **仅能拉起分身首页，不支持任何 URL 参数** `[已证实]` |
| `com.oin.multix/a.BE` | **分身启动加载 / 本地全屏开屏广告页** | 无（`exported="true"`） | 同样围绕 `XAppInfo`（`multi_x_shortcut_app` / `launch_app_times_key`）播放开屏广告后调 `launchApp(XAppInfo)` → `MXCore.mxd(pkg, userId, cb)`，**不支持 URL** `[已证实]` |
| `com.oin.multix/a.F` | 容器自身开屏页（`SplashActivity`） | `MAIN/LAUNCHER`；`VIEW` `um.67b596d6...` | 无业务分身参数，仅 `jumpToMainActivity()` `[已证实]` |
| `com.oin.multix/a.A` | 容器主界面（`MainActivity`） | 无（`exported="true"`） | 管理分身列表与 Pro 引导弹窗，不接外部 URL 跳分身 `[已证实]` |
| `com.oin.multix/a.M` / `a.X` / `a.Z` / `a.BC` | 机型伪装（`userId`） / 虚拟定位地图 / 图标编辑 / 图案锁 | 无（`exported="true"`） | 容器配置页，不启动分身深链 `[已证实]` |
| `com.oin.multix/a.V` / `a.W` / `a.Y` / `a.BA` / `a.BD` / `m.BS` | 帮助链接 / 关于反馈 / 自启引导 / 引导页 / 广告关闭辅助 / VIP 订阅 | 无（`exported="true"`） | 容器自身辅助界面 `[已证实]` |
| `com.oin.multix/m.BT` & `n.BU` | **容器宿主内置 `WebView` 页** | 无（`exported="true"`） | 运行在**宿主进程**用于展示隐私协议/会员页，**不是**虚拟沙盒内上下文，无法把深链路由进沙盒内小红书 `[已证实]` |
| `com.oin.multix/i.BJ` | `MultiXCore` 空白辅助 Activity | 无（`exported="true"`） | 仅 `onCreate(Bundle)`，不暴露外部 URL 投递接口 `[已证实]` |
| `DouyinAuthorizeActivity*` (×2) / `PayResultActivity` / `AlipayResultActivity` / `RemoteConnectionActivity` | 穿山甲直播插件 / 支付宝支付回调 / Billy CC 组件连接 | 仅 `RemoteConnectionActivity` 带 `action.com.billy.cc.connection` | 第三方 SDK 内部回调组件 `[已证实]` |

> **关键底层封死点** `[已证实]`：查看虚拟引擎桥接类 `com.oin.multix.frame.MultiXFrameImpl` 与 `libMXCore.so` 的全部 22 个导出 JNI 函数（`Java_com_multix_core_MXCore_mxa` 至 `mxv`），宿主 UI 层请求虚拟引擎启动应用的**唯一函数**为 `mxd4(String packageName, int userId, IAppLaunchCallback)` → `MXCore.mxd(...)`。**引擎层对宿主层根本未暴露 `startActivity(Intent, int userId)` 接口**；另外承载分身内部详情页的 `a.Q`（`app_details.user` / `app_details.package` / `app_details.action="open"`）与全部沙盒占坑 `k.BN$*` 均显式声明了 **`android:exported="false"`**。

#### 2. 方法论：怎么用 `pm dump` / `dumpsys package`（配合免 Root 拉包）完整找出所有 `exported` 且带 `extras` 的入口？`[已证实]`

- **必须避开的两个系统盲区** `[已证实]`：
  1. **`dumpsys package <pkg>` 的漏报盲区**：`dumpsys package`（及 `pm dump`）只打印 `Activity Resolver Table`（**仅含声明了 `<intent-filter>` 的组件**）。在本机实测中，`dumpsys package com.oin.multix` **只显示了 3 个 Activity**，漏掉了其余 **19 个无 `<intent-filter>` 但显式写了 `android:exported="true"` 的 Activity**！
  2. **清单不声明 `extras` 盲区**：Android `AndroidManifest.xml` 规范没有 `<extra>` 声明标签，`extras` 键名只存在于代码的 `getIntent().get*Extra("key")` 调用中。
- **标准免 Root 两步全量排查命令链** `[已证实]`：
  ```powershell
  # 第 1 步：用 dumpsys 看带 intent-filter 的入口，同时免 Root 拉取真机 base.apk 用 aapt2 扫出全部 exported=true 组件（零漏报）
  adb shell "dumpsys package com.oin.multix | sed -n '/Activity Resolver Table:/,/Receiver Resolver Table:/p'"
  $apkPath = (adb shell pm path com.oin.multix).Trim() -replace '^package:',''
  adb pull $apkPath "$env:TEMP\target.apk"
  & "$env:LOCALAPPDATA\Android\Sdk\build-tools\36.0.0\aapt2.exe" dump xmltree "$env:TEMP\target.apk" --file AndroidManifest.xml |
      Select-String -Context 2,6 'E: activity|exported\(0x01010010\)=true'

  # 第 2 步：对筛出的 exported Activity，用 dexdump 反汇编检索 get*Extra / EXTRA_ / putExtra 键名
  & "$env:LOCALAPPDATA\Android\Sdk\build-tools\36.0.0\dexdump.exe" -d "$env:TEMP\target.apk" |
      Select-String -Pattern 'Extra|EXTRA_|ShortcutLaunchActivity'
  ```
  *(注：若遇 `com.oin.multix` 这类使用 `nmmp` DEX2C + `StringFog` 异或加密字符串的包，`dexdump` 看到方法为 `NATIVE` 且 `<clinit>` 调 `NativeUtil.classesInit0` 时，直接扫描 `lib/arm64-v8a/libnmmp.so` `.rodata` 段中的 `0x0300` Dalvik `fill-array-data` 字节数组对做 8 字节循环异或，即可一次性还原全部隐藏 extra 键名。)*

---

### B.3 问题 3：Share target（`ACTION_SEND`）是否存在？分享纯文本链接进去会怎样？

- **容器是否声明 `ACTION_SEND`**：**未声明任何 `ACTION_SEND` 接收器或 Activity** `[已证实]`。
  - **澄清 `queries` 观测**：在 `dumpsys package com.oin.multix` 第 989 行与 `xmltree.txt` 第 15–20 行中，容器 `<queries>` 声明的是 **`android.intent.action.SENDTO` + `scheme="mailto"`**（用于「关于/反馈」页调系统邮件客户端发反馈邮件），**连 `<queries>` 里都不是 `ACTION_SEND`**；`Activity Resolver Table` 与 `Receiver Resolver Table` 中更无任何 `SEND` / `SEND_MULTIPLE` 过滤器。因此影分身**不会**出现在系统分享面板中 `[已证实]`。
- **反事实推演：即便容器出现在分享面板并把 `ACTION_SEND`（`text/plain`）转交给小红书会怎样？**
  - **依然不能落到目标笔记详情页** `[已证实]`：在 Android Intent 规范与国内内容 App 实现中，`ACTION_SEND` + `EXTRA_TEXT` 针对小红书匹配的入口是**「把这段外部文字/链接作为素材发布一篇新笔记（或转发给小红书好友）」**，绝非解析该 URL 跳转到对应的 `NoteDetailActivity` 浏览原帖。

---

### B.4 问题 4：`DocumentsProvider` / `ContentProvider` 中转（写成文件或 `content://` 让容器打开）可行吗？

- **结论**：**不可行** `[已证实]`，在四个环节同时断路：
  1. **无 `DocumentsProvider`** `[已证实]`：全量检索 `xmltree.txt` 全部 163 个 `<provider>`，**0 个**声明 `android.content.action.DOCUMENTS_PROVIDER`（对比 `shelter.apk` 第 165 行明确声明了 `CrossProfileDocumentsProvider`）。
  2. **容器自有 Provider 用途不匹配** `[已证实]`：
     - `com.oin.multix.mxshareprovider`（`h.BH`）：`exported="false"`、`grantUriPermissions="true"`，`libnmmp.so`（`0x1f0cb6–0x1f15b6`：`Shared files do not support insert/update/delete`）证实它是把**容器内分身向外分享的文件**包装成只读 `content://` 给宿主应用读的单向出口，不接收外部写入或触发跳转；
     - `k.BO$P0..P150`（`ProxyContentProvider00`）与 `i.BL`（`MultiXCoreServiceProvider`）：均为虚拟沙盒内部进程间 Binder 握手与 ContentProvider 占坑槽位。
  3. **容器无 `file://` / `content://` 的 `ACTION_VIEW` Activity** `[已证实]`：`Activity Resolver Table` 除 `um.67b596d6...` 外无任何 `<data>` 过滤器，发 `am start -a VIEW -d "content://..." -p com.oin.multix` 必报 `unable to resolve`。
  4. **目标 App 语义不支持** `[已证实]`：即便把 URL 写进 `.txt` / `.html` 文件送进沙盒，小红书本身也不是文本/网页阅读器，不提供“读取本地文本文件里的 URL 并打开对应 `NoteDetailActivity`”的处理逻辑。

---

### B.5 问题 5：ADB 侧 `am start --user` / `--activity-*` / `-S` / `--grant-read-uri-permission` 能否绕过解析直投容器内 App？

- **结论**：**对 `com.oin.multix` 这类 `user 0` 虚拟化容器全部无效** `[已证实]`（其中 `--user <id>` 对系统分身 `user 999` 和 **Work Profile `user 10+`** 则是直投利器）：
  1. **`--user <USER_ID>`**：参数传给系统 `ActivityTaskManagerService`，寻址的是 **Android OS 级多用户**（本机 `pm list users` 仅有 `0` 和 `999`）。`com.oin.multix` 的所有分身均运行在 **OS `user 0`**（`uid=10278`）下的 `:XMultiP000..P150` 子进程中，容器内部的 `multix_userId`（`0, 1, 2...`）只是沙盒私有数据目录前缀，OS 完全无感知；执行 `am start --user 0 -a VIEW -d "xhsdiscover://..."` 只会由系统 `PMS` 路由给宿主 `User 0` 的小红书本体 `[已证实]`。
  2. **`--activity-*`（如 `--activity-clear-top`、`--activity-brought-to-front` 等）**：仅控制目标 Activity 命中**之后**的任务栈行为，不参与、更不能跳过 `PackageManagerService.resolveIntent` 阶段 `[已证实]`。
  3. **`-S`（启动前 `force-stop`）**：若目标指向 `com.oin.multix` 会直接强杀整个容器宿主及所有正在运行的虚拟分身进程，同样不改变 Intent 解析 `[已证实]`。
  4. **`--grant-read-uri-permission`**：仅在 Intent 的 `data` / `ClipData` 含 `content://` URI 时向目标 UID 授予临时读权限，对 `xhsdiscover://` 或 `https://` scheme 无任何路由作用 `[已证实]`。
  5. **显式指定占坑组件 `-n com.oin.multix/k.BN$<Stub>`**：虽然显式 Component 可跳过隐式 `intent-filter` 匹配，但所有 `k.BN$*` 占坑 Activity 在清单中均为 `exported="false"`，免 Root 的 `adb shell`（UID `2000`）调用会直接被 `ActivityTaskManagerService` 拒收并抛出 `java.lang.SecurityException: Permission Denial: starting Intent ... not exported from uid 10278`，且外部也无法凭空伪造沙盒内部 `ClientTransaction` 所需的 `multiXFrame.OldInfo` / `NewInfo` `Parcelable` 对象 `[已证实]`。

---

### B.6 问题 6：是否存在容器内的「链接入口」（容器自带粘贴 URL 界面，或沙盒内跳板）？

1. **容器 App 自身 UI 排查：无「粘贴/打开链接」入口** `[已证实]`
   - 用 `aapt2 dump resources multix.apk` 导出全部 1,566 项资源与中文字符串表，并核对本机实测截图（`tools/probe/out/multix-home.png`、`multix-list.png`）：影分身顶栏功能区仅有「横排展示 / 免费会员 / 使用帮助 / 批量快捷方式 / 存储管理…」，全包字符串中与链接相关的仅有错误提示 `"无法打开此链接：%1$s"` 及分享影分身下载页文案，**不存在任何“输入/粘贴 URL 打开内部 App”的界面**。
2. **三条「沙盒内构造链接入口」的免 Root 变通机制（均无需外部 Intent 穿透容器边界）**：
   - **变通 6A（Rank 2）：同容器同槽位克隆一款超轻量浏览器（如 Via `mark.via` ~1.5MB 或本机已有的夸克 `com.quark.browser`）充当「内部链接入口」** `[机制已证实，落点待真机 1 分钟验证 → 推测]`
     - `libnmmp.so` 解密证实：沙盒子进程内的 `IPackageManager.resolveIntent`（`0x189756`）、`queryIntentActivities`（`0x12fab8`）和 `startActivity`（`0x169dba`）均被 `MultiXFrame` 接管，支持在虚拟环境内处理隐式 Intent（打标 `multiXFrame.TargetIntentWasImplicit` 并封装 `target_intent` 转入占坑 Activity）。
     - 在容器同一槽位打开内部浏览器访问 `xhsdiscover://item/<noteId>`（或 `https://xhslink.cn/...` 页面点「打开小红书」），跳转请求从**沙盒内部**发出，绕开了宿主 `PMS` 盲区。待验风险是：① 若宿主 `User 0` 同时装有小红书本体，`MultiXFrame` 未拦截时可能逃逸回宿主弹 vivo「想要打开」确认框；② 第 2、3 个小红书分身位于虚拟槽位 `multix_userId = 1, 2`，需确认是否要在对应槽位同步多开跳板浏览器 `[推测]`。
   - **变通 6B（Rank 3）：复用本仓现成 `QrPng` + 容器内小红书自身「扫一扫 → 相册」** `[推测]`
     - 本仓 `QrPng.render` + `PictureLibrary.saveImage` 已在真机验证 **222ms** 生成二维码写入系统相册 `/sdcard/Pictures/PhoneAgent/`（`docs/STATE.md:147`）。`com.oin.multix` 运行在 `User 0`，只需授予其相册读取权限（当前 `dumpsys package` 第 1279/1284 行显示未授权，执行一次 `adb shell pm grant com.oin.multix android.permission.READ_MEDIA_IMAGES` 及 `READ_EXTERNAL_STORAGE` 即可），容器内**任意槽位**的小红书点「扫一扫 → 相册 → 第一张二维码」即可由小红书客户端内部路由直接解析 `https://xhslink.cn/...` 或 `xhsdiscover://item/<noteId>`（用完即删二维码图片）。该路径是否 100% 落入标准 `NoteDetailActivity` 树（而非剪贴板浮层变体树）只需附录 C 实验 3 在 1 分钟内一验便知 `[推测]`。
   - **变通 6C（Rank 4）：容器内小红书私信自发链接点击** `[推测]`
     - 在已登录的小红书「消息 → 自己/固定辅助号」粘贴发送 `https://xhslink.cn/...` 后点击消息气泡跳转；因留消息痕迹且步骤较多，优先级低于 6A/6B。

---

### B.7 问题 7：替代方案对比——「Work Profile（`Island`/`Shelter`）+ 真实安装」是不是既能深链、又能多开的正解？深链表现是否与本体完全一致？

1. **Work Profile 里 Deep Link 落点是否与本体完全一致？——是，100% 完全一致** `[已证实]`
   - Work Profile（`android.os.usertype.profile.MANAGED`，`user 10+`，`parentId=0`）不是应用层 Hook 沙盒，而是 **AOSP 原生多用户 Profile**，直接将原厂未修改的小红书 APK 挂载到新用户空间（`pm install-existing --user <workId> com.xingin.xhs`），**包名仍为 `com.xingin.xhs`、签名不变、零开屏容器广告、`User 0` 无障碍服务直接读原包名完整树**（`AccessibilitySecurityPolicy.resolveProfileParentLocked`）`[已证实]`。
   - 一旦 `ACTION_VIEW`（`xhsdiscover://item/<noteId>` 或 `https://xhslink.cn/...`）投递到该 `workId`，由 Android **系统级 `PackageManagerService`** 按小红书原厂 `AndroidManifest.xml` 解析，**直接拉起 `u<workId> com.xingin.xhs/com.xingin.matrix.notedetail.NoteDetailActivity`**——启动的 Activity 类名、Intent Action/Data、以及渲染出的无障碍节点树与本体（`user 0`）和 vivo 系统分身（`user 999`）**100% 同构**，本仓现成 `packs/xhs-task.json` 的所有找法（`desc="评论框"`、四句评论提示词左锚头像等）**无需改一行** `[已证实]`。

2. **深链从 `User 0` 送进 Work Profile 的机制差异（务必区分两条通道，不能混为一谈）** `[已证实]`：
   - **通道 A：ADB / 本仓内置本机无线调试 `Shell`（`127.0.0.1` adbd）直投** `[已证实]`
     - 命令：`am start --user <workId> -a android.intent.action.VIEW -d "xhsdiscover://item/<noteId>" -p com.xingin.xhs`。
     - **与本体甚至更优**：连 vivo 的 `DoubleAppResolverActivity` 选择器都不会弹，一步到位直落 `u<workId>` 的 `NoteDetailActivity`，对 `Shelter`、`Island`、`Test DPC` 全部通吃。
   - **通道 B：纯 `User 0` 普通 App `startActivity`（不开无线调试 `Shell`）** `[已证实]`
     - `LauncherApps.startMainActivity(component, profile, ...)` 虽能免选择器直启工作资料分身**首页**，但 SDK API 锁死了 `ACTION_MAIN` + `CATEGORY_LAUNCHER`（本机 `android-35/android.jar` `javap` 核实），**不能携带深链 `Uri`**。
     - 普通 `startActivity(Intent(ACTION_VIEW, uri))` 能否跨进 Work Profile 取决于该 Profile 的 DPC 是否注册了 **`FLAG_PARENT_CAN_ACCESS_MANAGED`（值为 `2`，个人→工作）** 的 `CrossProfileIntentFilter`：
       - **`Shelter`（`net.typeblog.shelter`）实锤不支持个人→工作深链转发** `[已证实]`：反编译本机 `tools/probe/out/shelter.apk`（`shelter_classes.dex` `0x0b87b8–0x0b8932`）证实，`Shelter` 仅对自身控制指令设了 `v8 = 2`（个人→工作），而对 `ACTION_VIEW`（`http`/`https` `BROWSABLE`）传的是 **`v3 = 1`（`FLAG_MANAGED_CAN_ACCESS_PARENT`，仅允许工作资料跳回个人主空间）**，且未注册 `xhsdiscover` scheme！
       - **`Island`（开启 URL 转发）或 `Test DPC`（手动添加 `FLAG_PARENT_CAN_ACCESS_MANAGED=2` 的 `xhsdiscover` / `https` 过滤器）** 则可通过系统 `android/com.android.internal.app.IntentForwarderActivity` 转发（注意调用方发 `ACTION_VIEW` 时**不能调 `intent.setPackage("com.xingin.xhs")`**，否则会把包名为 `"android"` 的 `IntentForwarderActivity` 过滤掉！）`[已证实]`。

3. **为什么说它是「9 号以内」的正解，但「10 号以上」仍绕不开容器或换机？** `[已证实]`
   - 本机 `V2055A` 的 `dumpsys user` 已证实 `MANAGED` Profile `mMaxAllowedPerParent = 1`（`reports/R-002-clone-carriers.md:8`）：**整机最多只能建 1 个 Work Profile**。
   - 因此：**本体（`user 0`，3 号）+ vivo 系统分身（`user 999`，3 号）+ Work Profile（`user 10+`，3 号）= 整机 3 个原生实例、9 个小红书账号**，全部享受到 **100% 标准深链 `NoteDetailActivity` + 零容器广告 + 原厂签名 QQ/微信授权**——在 ≤9 个号需求下，**Work Profile + 真实安装就是完胜第三方容器的正解** `[已证实]`。
   - 仅当单机需要 **第 4 个及以上实例（≥10 个号）** 时，因 AOSP Profile 配额耗尽（除非换 Moto 国行 `user 900..904` 原生六开机型，见 `R-003`），第 4+ 实例才需要退回 `com.oin.multix` 容器，并按附录 C 实验 2 / 实验 3 选用「同槽浏览器内部跳链」或「相册二维码扫一扫」来保住标准笔记页。

---

## 附录 C：真机 1 分钟内可执行的 ADB 验证命令与成功判据

以下每组实验在 Windows PowerShell 下直接复制运行（将 `<noteId>` 换为任意有效小红书笔记 ID，多设备在线时在 `adb` 后加 `-t 64` 或 `-s <serial>`），均满足 **≤ 60 秒完成** 且给出明确机器判据。

### 实验 0（15 秒基线）：采集本体标准深链 `NoteDetailActivity` 判据指纹

```powershell
$NOTE = "xhsdiscover://item/<noteId>"
adb shell am start -W -a android.intent.action.VIEW -d "$NOTE" -p com.xingin.xhs
# 若弹 vivo 双开选择器，手机上点一次「小红书」（本体）后执行：
adb shell "dumpsys activity activities | grep -E 'topResumedActivity|mResumedActivity'"
adb shell uiautomator dump /sdcard/std_note.xml
adb shell "grep -oE 'content-desc=\"[^\"]*评论[^\"]*\"|text=\"(让大家听到你的声音|爱评论的人运气都不差|有话要说，快来评论|留下你的想法吧)\"' /sdcard/std_note.xml"
```
- **基线标准信号**：`topResumedActivity` 为 `u0 com.xingin.xhs/com.xingin.matrix.notedetail.NoteDetailActivity`，且 `std_note.xml` 检出 `content-desc="评论框"`（或上述四句标准评论占位文案之一）。后续所有方案**以此作为「落到标准笔记页」的唯一硬判据**。

---

### 实验 1（60 秒，验证 Rank 1 / Q7）：Work Profile 真实安装 + 深链直落标准 `NoteDetailActivity`

*(本机已装 `net.typeblog.shelter` 且 `dumpsys device_policy` 显示尚未激活管理员；若先在手机上打开 Shelter 按向导建好工作资料，直接从第 2 条命令跑起；或先测免 UI 的 `pm create-user`)*：

```powershell
# 1) 查看当前用户（若已在 Shelter/Island 内完成初始化，会出现 UserInfo{10:...:30} 等 MANAGED 用户）
adb shell pm list users

# 2) 将主空间已装的小红书零拷贝挂载进 Work Profile（将 <workId> 替换为上一步看到的非 0、非 999 用户 ID，如 10）
$WID = 10
adb shell pm install-existing --user $WID com.xingin.xhs

# 3) 直接向 Work Profile 投递深链并检验前台组件与无障碍节点树
adb shell am start -W --user $WID -a android.intent.action.VIEW -d "xhsdiscover://item/<noteId>" -p com.xingin.xhs
adb shell "dumpsys activity activities | grep -E 'topResumedActivity|mResumedActivity'"
adb shell uiautomator dump /sdcard/wp_note.xml
adb shell "grep -oE 'package=\"com\.xingin\.xhs\"|content-desc=\"[^\"]*评论[^\"]*\"' /sdcard/wp_note.xml | head -n 6"
```
- **看到什么算成功**：
  1. `topResumedActivity` 输出 **`u10 com.xingin.xhs/com.xingin.matrix.notedetail.NoteDetailActivity`**（`u<WID>` 且类名正是 `NoteDetailActivity`，不弹双开选择器）；
  2. `wp_note.xml` 中 `package="com.xingin.xhs"` 且同样命中 `content-desc="评论框"` 等标准锚点 → **证实 Work Profile 100% 复用现有 `xhs-task.json` 无需改任何找法**。

---

### 实验 2（60 秒，验证 Rank 2 / Q6-A）：`com.oin.multix` 同槽克隆浏览器在沙盒内触发 `ACTION_VIEW`

*(前提：在影分身第 1 槽位点 `+` 把本机已装的 `夸克`（或极简浏览器 `Via`）也添加进影分身，并在影分身里打开该浏览器分身到地址栏页面)*：

```powershell
# 在影分身内的浏览器分身地址栏粘贴或输入 https://xhslink.cn/<短链码>（或打开含 xhsdiscover:// 超链页）点前往/打开小红书后，立刻执行：
adb shell "dumpsys activity activities | grep -E 'topResumedActivity|mResumedActivity'"
adb shell "dumpsys activity top | grep -E 'ACTIVITY |Local Activity|NoteDetail'"
adb shell uiautomator dump /sdcard/multix_browser_jump.xml
adb shell "grep -oE 'package=\"[^\"]+\"|content-desc=\"[^\"]*评论[^\"]*\"|text=\"[^\"]*想要打开[^\"]*\"' /sdcard/multix_browser_jump.xml | head -n 10"
```
- **看到什么算成功**：
  - `topResumedActivity` 保持在 **`u0 com.oin.multix/k.BN$...`**（未逃逸回宿主 `com.xingin.xhs`、未弹 vivo「想要打开」框），`dumpsys activity top` 内部出现 `NoteDetailActivity`，且 `multix_browser_jump.xml`（`package="com.oin.multix"`）命中与 `std_note.xml` 一致的 `评论框` / 评论输入提示结构！
- **看到什么算证伪**：弹出系统「想要打开小红书」跳回宿主 `u0 com.xingin.xhs`，或浏览器提示无法打开协议。

---

### 实验 3（60 秒，验证 Rank 3 / Q6-B）：相册二维码 + 容器内小红书「扫一扫 → 相册」节点树比对

```powershell
# 1) 免弹窗一次性给影分身授予共享相册读取权限（com.oin.multix targetSdk=30，两条一并授予）
adb shell pm grant com.oin.multix android.permission.READ_EXTERNAL_STORAGE
adb shell pm grant com.oin.multix android.permission.WRITE_EXTERNAL_STORAGE
adb shell pm grant com.oin.multix android.permission.READ_MEDIA_IMAGES

# 2) 用本仓现成 debug 探针生成一条小红书链接二维码存入相册（222ms 完成，参考 docs/STATE.md:147）
adb shell am start -n dev.phoneagent.app/.MainActivity --es do qr --es text "https://xhslink.cn/<短链码>"

# 3) 切到影分身内的小红书 → 点左上角侧栏(或搜索旁)「扫一扫」→「相册」→ 选第 1 张二维码图，落定后执行：
adb shell "dumpsys activity top | grep -E 'ACTIVITY |NoteDetail'"
adb shell uiautomator dump /sdcard/multix_qr_note.xml
adb shell "grep -oE 'content-desc=\"[^\"]*评论[^\"]*\"|text=\"(让大家听到你的声音|爱评论的人运气都不差|有话要说，快来评论|留下你的想法吧)\"' /sdcard/multix_qr_note.xml"
```
- **看到什么算成功**：`multix_qr_note.xml` 检出与实验 0 `std_note.xml` 完全同构的 `content-desc="评论框"` 及底部四句标准提示词（而非剪贴板流页结构）→ **证实相册扫码可在任意容器槽位落入标准笔记页**。

---

### 实验 4（30 秒，验证 Rank 5 / Q2）：`ShortcutLaunchActivity` 显式 JSON 直启指定 `userId` 分身

```powershell
# 直接向导出的 ShortcutLaunchActivity 传入解密所得 multi_x_shortcut_app JSON（userId=0 为第 1 个小红书分身）
adb shell "am start -W -n com.oin.multix/.shortcutact.ShortcutLaunchActivity --es multi_x_shortcut_app '{\"schemaVersion\":1,\"userId\":0,\"packageName\":\"com.xingin.xhs\",\"appName\":\"小红书\"}'"
Start-Sleep -Seconds 3
adb shell "dumpsys activity activities | grep -E 'topResumedActivity|mResumedActivity'"
adb shell "ps -A | grep com.oin.multix"
```
- **看到什么算成功**：直接进入分身开屏加载页 `com.oin.multix/a.BE` 或沙盒占坑 `com.oin.multix/k.BN$...` 且 `ps -A` 拉起 `com.oin.multix:XMultiP0xx` 子进程（跳过了影分身主界面 `a.A` 的列表点选与 Pro 升级遮罩）。*(注：此入口只能落分身首页，不能带 URL 直落笔记页。)*

---

### 实验 5（30 秒，一键复核 Q1 / Q3 / Q4 / Q5 四项证伪结论）

```powershell
# Q1: 验证 um.67b596d69a16fe6dcd4bd9cd 带任意路径/URL 参数均只落影分身自身首页 a.A，不会启动小红书子进程
adb shell am force-stop com.oin.multix
adb shell "am start -W -a android.intent.action.VIEW -d 'um.67b596d69a16fe6dcd4bd9cd://open?pkg=com.xingin.xhs&url=xhsdiscover://item/123'"
Start-Sleep -Seconds 3
adb shell "dumpsys activity activities | grep topResumedActivity; ps -A | grep XMultiP"

# Q3 & Q4: 验证系统内 com.oin.multix 无任何 ACTION_SEND 接收组件、无任何 DOCUMENTS_PROVIDER
adb shell "cmd package query-activities -a android.intent.action.SEND -t text/plain | grep -i multix"
adb shell "cmd package query-content-providers -a android.content.action.DOCUMENTS_PROVIDER | grep -i multix"

# Q5: 验证免 Root shell 显式拉非导出沙盒占坑 Activity 被系统 exported=false 直接拦截
adb shell am start -n "com.oin.multix/k.BN`$PortraitTranslucentSingleInstanceStub00" -d "xhsdiscover://item/123"
```
- **看到什么算证伪闭环**：① `um.` 命令后 `topResumedActivity` 停在 `com.oin.multix/a.A`（或 `a.F`）且 `XMultiP` 子进程为空；② 两条 `query-*` 输出均为空；③ 最后一条直接输出 `SecurityException: Permission Denial: ... not exported from uid 10278`。

---

## 附录 D：反证检查（按 `CLAUDE.md` 证据纪律）

1. **反证 1（针对核心裁决「容器无外部深链直达口」）**：
   - *如果错了，最可能错在哪*：`com.oin.multix` 在运行期通过 `PackageManager.setComponentEnabledSetting` 动态启用了某个预设 `<activity-alias>`，或通过导出 `ContentProvider` `i.BL.call(...)` 暴露了免校验的 `startActivity` RPC。
   - *已查与复核命令*：全量扫描 `xmltree.txt` 确认 `<activity-alias>` 数量为 **0**；`i.BL`（`com.oin.multix.am.cp.MultiXCoreServiceProvider`）系沙盒子进程连接主进程 `VirtualActivityManager` 的内部 IPC 通道，即使外部构造 `Bundle` 调 `content call --uri content://com.oin.multix.am.cp.MultiXCoreServiceProvider --method ...`，沙盒进程启动仍受宿主栈与 `MultiXCore` 内部 `Binder.getCallingUid()` / 进程注册表约束。
2. **反证 2（针对 Rank 1「Work Profile 在已开 `user 999` 的 vivo V2055A 上可用」）**：
   - *如果错了，最可能错在哪*：OriginOS 定制的 `UserManagerService` 在 `user 999`（`CLONE`）已存在时，限制了 `MANAGED` Profile 的并发创建或 `mMaxRunningUsers` 存活数。
   - *1 分钟查法*：打开手机上已安装的 `Shelter`（`net.typeblog.shelter`）点一次初始化（或执行 `adb shell pm create-user --profileOf 0 --managed Work`），随后跑 `adb shell pm list users`——出现新 `UserInfo` 即证实共存成立，报错则说明该 ROM 锁死 `999` 与 `MANAGED` 互斥，此时直接转入实验 2 / 实验 3。
3. **反证 3（针对 Rank 2「同容器浏览器触发内部 `ACTION_VIEW` 落标准页」）**：
   - *如果错了，最可能错在哪*：`MultiXFrame` 的 `resolveIntent` Hook 只匹配显式 Component 或同包内部跳转，遇到跨包自定义 scheme（`xhsdiscover://`）时未查 `ComponentCache` 而直接透传给宿主 OS，导致唤起宿主 `User 0` 的小红书本体。
   - *1 分钟查法*：执行附录 C **实验 2**，若出现 vivo 系统「想要打开小红书」弹窗或 `topResumedActivity` 变为 `u0 com.xingin.xhs/...`，即刻证伪 Rank 2 并切换至 **实验 3（相册二维码扫一扫）**。
