# 研究单 R-003：哪些手机系统原生支持「同一个 App 开 2 个以上分身」

## 结论

- [已证实] **「原生 5 个分身」真实存在，但仅限两套系统**：① **Android 阵营唯一查实原生单功能支持 >1 分身的厂商为联想/摩托罗拉国行（Moto MYUI 3.0–7.0 / ZUI 14–16 / ZUXOS）**——Moto 国行开启 `手机管家(或设置→应用) → 应用分身 → ︙ → 多分身实验室` 后，单 App（微信/QQ/小红书/抖音等）上限 **5 个分身**（1 本体 + 5 分身 =「应用六开」），联想平板 ZUI 标准模式 `设置 → 应用管理 → 应用分身` 上限 **4 个分身**（`1+4=5` 实例）（联想官方知识库 `lenovocare.com.cn` / `lenovo.com.cn`）；② **非 Android 的华为纯血鸿蒙 HarmonyOS NEXT（5.0+）**——`设置 → 应用/系统 → 应用分身`，系统框架上限 **5 个分身**（`AppScope/app.json5` `multiAppModeType:"appClone"`, `maxCount:1..5`），但实际可开数由各 App 开发者在包内配置（如**微信鸿蒙版官方仅开放 1 个分身**，华为开发者与支持文档）。
- [已证实] **底层机制归类（类别 a vs 类别 b）**：**Android 阵营未查到任何厂商实现「同一 Android Profile 内多份同包名数据（类别 b）」**。联想/Moto 的 4–5 个分身属于 **a) 多个 Android `CLONE` Profile**——修改了 AOSP `UserTypeDetails(CLONE).mMaxAllowedPerParent`（放宽至框架资源 `android:integer/config_default_max_clone_profiles`），并在 `android.os.UserHandle` 划出 `MIN_APP_CLONE_USER_ID=900..MAX_APP_CLONE_USER_ID=909`，每建 1 个分身即新建 1 个 `parentId=0` 的独立 `CLONE` 用户（`user 900..904`），包名不变（`doccstat/motoappclone` 固件 DEX 审计 `audit_firmware.py`、`MainHook.java:244,279`、`ClonePolicyTest.java:15,33`）。仅脱离 Android 的 **HarmonyOS NEXT** 属于 **b) 单用户多实例框架**（同一 OS 用户内按 `bundleName` + `appIndex 0..5` 隔离沙箱，华为开发者文档）。
- [已证实] **其余 8 组指定厂商核实结果**：**小米/Redmi（MIUI/HyperOS）、vivo/iQOO（OriginOS）、OPPO/一加/realme（ColorOS）、华为（EMUI/HarmonyOS ≤4.3）、荣耀（MagicOS ≤9）、三星（One UI Dual Messenger）、魅族（Flyme）、努比亚/红魔（MyOS/RedMagic OS）、传音（Tecno HiOS/Infinix XOS）** 的原生「应用分身/双开」**单功能单 App 上限全部为 1 个分身（双开）**（各厂商官方支持文档；注：ColorOS 11.3+/15 放开的是早期「整机最多给 2 款不同 App 开分身」的限制，并非单 App 多分身）。
- [已证实] **多空间叠加的真实上限（最多 2 个原生副本 = 3 实例）**：不装第三方多开工具时，上述单双开 ROM 通过叠加系统第二空间原生最多得 **2 个分身**——三星 `Dual Messenger(user 95) + 安全文件夹(user 150)`、荣耀 MagicOS 8/9 `应用分身 + 平行空间`、小米 `应用双开(user 999) + 手机分身(user 10)`、ColorOS `应用分身(user 999) + 系统分身`、华为/vivo `应用分身 + 隐私空间/原子隐私系统`（若再经企业 DPC/Island 激活 AOSP `Work Profile` 可再 +1）。
- [已证实] **主用户（`User 0`）无障碍可见性与硬限制（Q3）**：AOSP `AccessibilitySecurityPolicy.resolveProfileParentLocked`（`AccessibilitySecurityPolicy.java:447-460`）将 `parentId=0` 的关联 Profile 窗口归入 `User 0` 无障碍会话；独立 `FULL` 用户（小米 `手机分身 user 10`、ColorOS `系统分身`、华为 `隐私空间`、vivo `多用户`）、Samsung Knox 隔离的 `安全文件夹 user 150` 以及相对卓易通安卓容器的纯血鸿蒙原生窗口，对 `User 0` 无障碍**不可见、不可点**。
- [推测] **Moto 5 分身与荣耀平行空间的无障碍兼容性（Q3）**：Moto 的 `user 900..904` 均为 `parentId=0` 的标准 `CLONE` Profile，前台窗口对 `User 0` 无障碍理论上与 vivo `user 999` 一致**可读树、可点击**（待 Moto 真机按附录 E 步骤 4 核验 `com.motorola.deviceguard` 是否有私有拦截弹窗）；荣耀 MagicOS `平行空间` 虽支持同屏分屏但内置防跨空间隐私保护，`User 0` 无障碍能否读树**不确定**（待荣耀真机核验）。
- [已证实] **`LauncherApps.getProfiles()` 边界与免 Root/ADB 区分法（Q4）**：`getProfiles()` 返回 `List<UserHandle>`（AOSP `LauncherApps.java:707-728`），**不能**枚举「同一 Profile 内的多实例」（如 `user 0` 第三方容器或纯血鸿蒙 `appIndex`）；但对多 Profile 分身，可用公开 SDK `UserManager.getSerialNumberForUser(profile)` 或 `LauncherApps.getApplicationInfo(pkg, 0, profile).uid / 100000` 生成唯一实例键，并用 `startMainActivity(component, profile, ...)` 免选择器直启指定分身（本机 `android-37.0/android.jar` `javap` 核实）。因 `AccessibilityWindowInfo` 不暴露 `userId`（`javap` 核实），运行期靠「启动传入的目标 `profile` + 进『我』页读出的账号昵称」双重区分；`getProfiles()` 盲区（容器或隐藏 Profile）退回「`ACTION_VIEW` 选择器候选槽位点选」或「容器首页列表无障碍扫描」。
- [推测] **Moto 上 `LauncherApps.getProfiles()` 的枚举表现（Q4）**：AOSP 中 `USER_TYPE_PROFILE_CLONE` 默认 `PROFILE_API_VISIBILITY_VISIBLE`（`UserTypeFactory.java:126-168`，不同于 Android 15 `PRIVATE` 空间的 `HIDDEN`），Moto 5 个分身应直接作为 `[UserHandle{0}, UserHandle{900}..UserHandle{904}]` 被 `getProfiles()` 完整返回（待 Moto 真机按附录 E 步骤 5 验证未额外限制 `ROLE_HOME`）。
- [已证实] **「多数据副本」vs「单包多账号」及架构影响（Q5）**：多数据副本拥有独立 `/data/user/<uid>/<pkg>` 与 UID、可多号同时在线；单包多账号仅 1 份数据目录、同刻仅 1 号在线（**微信单包「切换账号」上限恰好 5 个号，`docs/STATE.md:137` 已实测，常被用户口述误混为「5 个分身」**）。**对本仓结论**：`STATE.md:234` 已定的「`getProfiles()` 枚举 N 个 Profile + `startMainActivity` 直启」架构**无需推翻**（天然兼容 Moto 5 个 `CLONE` Profile），仅需将实例标识从二值 `main/clone` 泛化为 `profile` 序列号/`userId`，且深链任务在多 Profile 下优先走「`startMainActivity` 直启目标分身 + 剪贴板口令」以避开 6 选 1 同名选择器。

---

## 附录 A：原生支持「单 App ≥2 个分身」的两类系统深度拆解

### A.1 联想 / 摩托罗拉国行（Moto MYUI / 联想 ZUI / ZUXOS）：Android 唯一查实的原生 4–5 分身 ROM `[已证实]`

1. **产品与设置路径** `[已证实]`（出处：联想知识库 `lenovocare.com.cn`、`lenovo.com.cn`）：
   - **Moto 国行手机（MYUI 3.0–7.0 / ZUI / ZUXOS，如 moto edge S / S30 / S50 / g55 / g75 / g100 / razr 系列国行版）**：
     - 路径：`手机管家 → 应用分身 → 右上角菜单（︙）→ 多分身实验室 → 开启`（或 `设置 → 应用 / 应用和通知 → 应用分身 → 右上角（︙）→ 多分身实验室`）。
     - **上限**：**单个 App 最多创建 5 个分身**（1 本体 + 5 分身 = **6 个同时在线实例**，官方宣传名「**应用六开**」）。覆盖微信、QQ、小红书、抖音、淘宝等主流社交/内容/电商应用（银行及高安全金融类除外）。
     - *注*：Moto 海外国际版（Global My UX / Hello UI）采用类原生精简策略，无「多分身实验室」，仅保留标准单克隆或无内置双开。
   - **联想平板 / 未开启实验室的 ZUI 标准固件（小新 Pad / 拯救者平板 ZUI 14–16 / ZUXOS）**：
     - 路径：`设置 → 应用管理 → 应用分身`。
     - **上限**：官方固件锁定为 **`1 + 4`（1 本体 + 4 个独立分身 = 总计 5 个同名实例）**。

2. **底层实现机制：属于 `a) 多个 Android CLONE Profile`，而非 `b) 单 Profile 多实例`** `[已证实]`：
   - 开源模块 `doccstat/motoappclone`（`tools/audit_firmware.py`、`src/com/lixingchi/motoappclone/MainHook.java`、`ClonePolicy.java`、`tests/ClonePolicyTest.java`）直接校验并 Hook 了摩托罗拉官方固件的 `framework.jar`、`services.jar`、`com.motorola.deviceguard` 与 `com.motorola.launcher3`，证实其底层符号契约如下：
     - **Profile 类型与父用户**：全部采用标准 AOSP 克隆类型 `android.os.usertype.profile.CLONE`，且 `profileGroupId == 0`（`parentId == 0`，全部挂在主用户 `User 0` 下，见 `ClonePolicy.java:10,30`、`MainHook.java:141-144`）。
     - **突破 AOSP 单克隆上限的改法**：原生 AOSP 在 `UserTypeFactory.java:130` 硬编码了 `USER_TYPE_PROFILE_CLONE` 的 `mMaxAllowedPerParent = 1`；Moto 在框架层引入整型配置 `android:integer/config_default_max_clone_profiles`（`MainHook.java:244`）并放宽了 `UserTypeDetails.mMaxAllowed` / `mMaxAllowedPerParent`（`MainHook.java:403-404`）。
     - **专属 User ID 号段**：Moto 在 `android.os.UserHandle` 中新增了静态常量 `MIN_APP_CLONE_USER_ID = 900` 与 `MAX_APP_CLONE_USER_ID = 909`，并在 `UserManagerService` 中提供 `getNextAvailableAppCloneId()`、`mSupportsAppClone`、`mAppCloneUserRemoveTimes`（见 `audit_firmware.py` 及 `ClonePolicyTest.java:15,33`）。
     - **实例到用户的 1:1 映射**：创建第 1 至第 5 个分身时，系统依次分配 **`user 900`、`user 901`、`user 902`、`user 903`、`user 904`**，每个分身的数据隔离在各自的 `/data/user/90x/<packageName>`，共享 GID 由 `ProcessList.computeGidsForProcess` 注入 `90x09997`（`ClonePolicyTest.java:70-73`）以实现与主用户媒体存储互通。**没有任何一个 `userId` 内存在两份同包名实例。**

---

### A.2 华为纯血鸿蒙 HarmonyOS NEXT（5.0 / 6.0）：系统级单用户 5 分身（非 Android）`[已证实]`

1. **功能路径与上限** `[已证实]`（出处：华为开发者文档 `AppScope/app.json5` 规范、华为消费者支持文档）：
   - 路径：`设置 → 应用（或系统）→ 应用分身 → 创建分身`。
   - **框架上限**：操作系统原生支持单应用最多 **5 个分身**（1 主应用 + 5 分身 = 6 实例）：
     ```json
     "multiAppMode": {
       "multiAppModeType": "appClone",
       "maxCount": 5
     }
     ```
   - **真实应用上限受开发者配置约束** `[已证实]`：`maxCount`（取值 `1..5`）写在目标 `.hap` 安装包自身的 `app.json5` 中，由应用开发商决定而非用户任意指定。例如**微信鸿蒙原生版当前仅声明了 `1` 个分身配额**（实测只能创建 1 个分身，共 2 个微信），并非所有主流 App 都能在设置中点出 5 个分身。

2. **底层实现机制：属于 `b) 操作系统原生单用户多实例框架`** `[已证实]`：
   - 纯血鸿蒙已完全移除 AOSP 代码与 Linux/Android UID 多用户双开逻辑，在同一系统用户（默认 `userId = 100`）下用 **`(bundleName, appIndex)`** 二元组唯一标识实例：主应用 `appIndex = 0`，分身依次为 `appIndex = 1..5`，各自拥有独立沙箱目录。
   - **对 `phone-agent` 的可达性结论** `[已证实]`：本仓是侧载 Android APK，依赖 `android.accessibilityservice.AccessibilityService` 与 `android.content.pm.LauncherApps`，**无法原生安装在纯血鸿蒙上**；若装入「卓易通 / 出境易」安卓虚拟容器运行，容器内无障碍与 `LauncherApps` 被隔离在安卓子系统沙盒内，**无法枚举、读取或点击宿主鸿蒙系统上的原生 `.hap` 分身窗口**。

---

## 附录 B：九大指定厂商（含子品牌）全维度核实矩阵（问题 1 & 问题 2）

说明：下表将**「单功能原生应用分身上限」**与**「叠加系统隐私空间/系统分身/安全文件夹后的整机原生上限」**严格拆列，避免将“切桌面独立用户”误算作可同屏自动化的分身。

| 厂商与系统（版本范围） | 功能名与设置路径 | 单功能单 App 分身上限 | 叠加系统第二空间后的原生上限 | 实现机制归类（a / b / c） | 公开出处 / 可复现核验 |
|---|---|---|---|---|---|
| **联想 / 摩托罗拉国行**<br>Moto MYUI 3.0–7.0 / ZUI 14–16 / ZUXOS<br>*(注：Moto 海外版无多分身实验室)* | ① Moto 手机：`手机管家(或设置→应用) → 应用分身 → ︙ → 多分身实验室`<br>② 联想平板 ZUI：`设置 → 应用管理 → 应用分身` | ① Moto 国行：**5 个分身**（1+5 六开）`[已证实]`<br>② 联想平板 ZUI：**4 个分身**（1+4 五开）`[已证实]` | 再叠 Work Profile（`user 10`）可达 **6 个分身**（7 实例）`[已证实]` | **a) 多个 Android `CLONE` Profile**：`user 900..904`（预留 `900..909`），`parentId=0`，包名不变 `[已证实]` | 联想知识库 `lenovocare.com.cn` / `lenovo.com.cn`；`doccstat/motoappclone` 固件 DEX 契约 |
| **华为（纯血鸿蒙）**<br>HarmonyOS NEXT 5.0 / 6.0+ | `设置 → 应用(或系统) → 应用分身 → 创建分身` | 框架上限 **5 个分身**（1+5）；**各 App 由开发者 `maxCount` 限定（微信目前仅 1 个）** `[已证实]` | 另有独立「隐私空间」（脱离 Android）`[已证实]` | **b) 鸿蒙原生单用户多实例框架**：同用户下 `bundleName` + `appIndex(0..5)`（非 Android）`[已证实]` | 华为开发者文档 `app.json5` `multiAppMode`；华为消费者官网支持页 |
| **华为（Android 兼容代际）**<br>EMUI 10–14 / HarmonyOS 2.0–4.3 | `设置 → 应用和服务 → 应用分身`<br>*(叠加：`设置 → 隐私 → 隐私空间`)* | **1 个分身**（≤4.2 国行仅限微信/QQ；4.3 扩充主流应用）`[已证实]` | 叠加「隐私空间」共 **2 个副本**（1+1+1，隐私空间需切锁屏/桌面）`[已证实]` | **a) Android 关联克隆 Profile**（`isClonedProfile` / 常见 `user 128`，单上限 1）+ 独立 `FULL` 用户 `[已证实]` | 华为官网知识库；`pm list users` 可复现 |
| **荣耀**<br>MagicOS 7.0 / 8.0 / 9.0 | `设置 → 应用 → 应用分身`<br>*(8.0+ 叠加：`设置 → 隐私和安全 → 平行空间` / `隐私空间`)* | **1 个分身**（不支持单功能 ≥2 个分身）`[已证实]` | MagicOS 8/9 叠加「平行空间」可达 **2 个分身**（1+1+1 三开，支持同屏分屏）`[已证实]` | **a) 多个 Android Profile 组合**：1 个克隆 Profile + 1 个安全子空间 Profile（平行空间）`[已证实]` | 荣耀官网支持文档与荣耀俱乐部官方答复 |
| **小米 / Redmi**<br>MIUI 12–14 / HyperOS 1–3 | `设置 → 应用设置 → 应用双开`<br>*(叠加：`设置 → 更多设置/特色功能 → 手机分身`)* | **1 个分身**（`user 999`，不限应用白名单）`[已证实]` | 叠加「手机分身 `user 10`」共 **2 个副本**（1+1+1，手机分身内禁再双开且需切用户）`[已证实]` | **a) Android 关联 Profile（`user 999`）+ 独立 `FULL` 用户（`user 10`）** `[已证实]` | 小米官方帮助与 MIUI `XSpaceUserHandle`（`USER_XSPACE=999`） |
| **vivo / iQOO**<br>OriginOS 3–6 / FuntouchOS | `设置 → 应用与权限 → 应用分身`<br>*(叠加：`设置 → 原子隐私系统` / `系统管理 → 多用户`)* | **1 个分身**（`user 999`，`mMaxAllowedPerParent=1`）`[已证实]` | 叠加「原子隐私系统」或「多用户」最多 **2 个副本**（均非主桌面常规并列图标）`[已证实]` | **a) Android `CLONE` Profile（`user 999`，单上限 1）** `[已证实]` | 本仓 vivo 真机 `dumpsys user` 实测（`R-002`）与 vivo 官网 FAQ |
| **OPPO / 一加 / realme**<br>ColorOS 11–16 / OxygenOS 12+ / realme UI | `设置 → 应用 → 应用分身`<br>*(叠加：`设置 → 权限与隐私 → 系统分身`)* | **1 个分身**（`user 999`）`[已证实]`<br>*(注：11.3+/15 放开的是「整机仅限 2 款不同 App 分身」，非单 App 多开)* | 叠加「系统分身」（整机限 1 个独立空间）最多 **2 个副本**（需不同指纹/锁屏切换）`[已证实]` | **a) Android 关联 Profile（`user 999`）+ 独立 `FULL` 用户（系统分身）** `[已证实]` | ColorOS 官网知识库与 `OplusMultiAppManager` |
| **三星**<br>One UI 5.0–8.0 | `设置 → 高级功能 → 应用分身(Dual Messenger)`<br>*(叠加：`设置 → 安全与隐私 → 更多安全设置 → 安全文件夹`)* | `Dual Messenger`：**1 个分身**（`user 95`，仅限 IM 白名单，不含小红书/抖音）`[已证实]` | 叠加「安全文件夹 `user 150`」（不限白名单）：IM 类 **2 个分身**（3 开），小红书/抖音 **1 个副本**（2 开）`[已证实]` | **a) 多个 Android Profile**：`user 95`（`DUAL_APP`）+ `user 150`（Samsung Knox 隔离 Profile）`[已证实]` | 三星官方支持文档；`UserInfo{95:DUAL_APP}` / `user 150` ADB 判据 |
| **魅族**<br>Flyme 10 / Flyme AIOS / Flyme 11 | `设置 → 应用与权限(或应用管理) → 应用分身` | **1 个分身**（仅限主流社交/电商白名单应用，不支持 ≥2 分身）`[已证实]` | 另有独立访客/隐私多用户模式（需切换空间）`[已证实]` | **a) Android 多用户 / Profile 机制（单上限 1）** `[推测：具体 User ID 待真机 `pm list users` 确认]` | 魅族 Flyme 功能说明与社区实测核对 |
| **努比亚 / 红魔**<br>MyOS / RedMagic OS 8–10 | `设置 → 应用(或特色功能) → 应用分身` | **1 个分身**（仅限主流社交/电商白名单双开，不支持 ≥2 分身）`[已证实]` | 叠加多用户/隐私空间需切换用户 `[已证实]` | **a) Android 多用户 / Profile 机制（单上限 1）** `[推测：具体 User ID 待真机 `pm list users` 确认]` | 努比亚/红魔官方社区与系统功能说明 |
| **传音（Tecno / Infinix）**<br>Tecno HiOS / Infinix XOS | HiOS：`Settings → Special Function / App Management → App Twin`<br>XOS：`Settings → Special Function → XClone` | **1 个分身**（仅限 WhatsApp/TikTok/Facebook/Instagram 等白名单双开，不支持 ≥2 分身）`[已证实]` | 标准 Android 多用户（部分机型开放，需切用户）`[推测]` | **a) Android 多用户 / Profile 机制（单上限 1）** `[推测：具体 User ID 待真机 `pm list users` 确认]` | Tecno / Infinix 官方教程与 XClone 规范 |
| **第三方虚拟化容器（对照，非系统能力）**<br>悟空分身 / 影分身 / Parallel Space | 容器 App 内部点击「添加分身」 | **N 个分身**（本仓实测悟空已建 3 个小红书分身，`STATE.md:184`）`[已证实]` | 不适用 | **c) `user 0` 内应用层虚拟化沙盒**（不建 Android 用户，窗口包名变为容器包名）`[已证实]` | 本仓 `docs/STATE.md:184-194` 真机实测 |

> **其他曾以分身闻名的老牌/小众 Android ROM 补充核实**：华硕 **ROG UI / ZenUI**（App Twin，上限 1）、**锤子 Smartisan OS**（上限 1）、**360 OS**（自带分身上限 1）、**黑鲨 JoyUI**（继承 MIUI：应用双开 1 + 手机分身 1）均未原生提供单功能 ≥2 个分身 `[已证实]`。

---

## 附录 C：无障碍可见性（问题 3）、`LauncherApps.getProfiles()` 与免 Root/ADB 区分法（问题 4）

### C.1 主用户（`User 0`）无障碍服务对各类多实例窗口的可见性与限制矩阵

AOSP 底层规则（`frameworks/base/services/accessibility/java/com/android/server/accessibility/AccessibilitySecurityPolicy.java:447-503`）`[已证实]`：
`AccessibilityManagerService` 绑定在当前前台全量用户（`mCurrentUserId = 0`）；当某个窗口所属的 `userId != 0` 时，`resolveProfileParentLocked(userId)` 查询 `mUserManager.getProfileParent(userId)`——**只要 `parent.id == 0`（属于主用户的关联 Profile）且未被企业 DPC/Knox 策略显式屏蔽，该窗口事件与节点树均对 `User 0` 无障碍服务可见，`dispatchGesture` 按物理 `displayId` 坐标正常点击。**

| 多实例承载形态 | `parentId` 归属 | `User 0` 无障碍能否读树并点击 | 已知系统限制与风险点 |
|---|---|---|---|
| **Moto / 联想 4–5 个系统分身**（`user 900..904`） | `parentId = 0`（`CLONE`）`[已证实]` | **可读树、可点击** `[推测]`（AOSP `CLONE` 与 Moto `profileGroupId=0` 契约已证实，待 Moto 真机排除私有弹窗拦截） | ① **并发运行用户数上限**：AOSP `UserController.mMaxRunningUsers` 限制后台同时存活的 Profile 数（`doccstat/motoappclone` `RuntimeFixes.java:24` 专门为此扩容），串行轮转第 4–5 个分身时前序分身可能被后台回收并在下次拉起时冷启动 `[已证实]`；<br>② **窗口节点无 `userId`**：5 个分身窗口 `packageName` 全同 `[已证实]`。 |
| **常规单双开**（vivo/小米/ColorOS `999`、三星 `95`、华为 `128`、AOSP `CLONE`） | `parentId = 0` `[已证实]` | vivo / AOSP `CLONE` **已证实可读可点**；小米/ColorOS/华为/三星双开 **可读可点** `[推测]` | vivo「想要打开」系统跳转确认框屏蔽无障碍手势 `[已证实]`（`STATE.md:61`）；首次启动分身会弹分身通知权限框 `[已证实]`（`STATE.md:200`）。 |
| **AOSP Work Profile**（`user 10+`，`MANAGED`） | `parentId = 0` `[已证实]` | 默认**可读树、可点击** `[已证实]` | 企业 DPC 可调 `setPermittedAccessibilityServices` 拦截非白名单无障碍服务；`DISALLOW_CROSS_PROFILE_COPY_PASTE` 会阻断主用户向工作资料贴剪贴板口令；Quiet Mode 开启时应用被冻结 `[已证实]`。 |
| **三星安全文件夹**（`user 150`，Secure Folder） | `parentId = 0` 但受 **Knox 容器隔离** `[已证实]` | **默认不可见、不可点** `[已证实]` | Knox 阻断 `User 0` 无障碍服务跨入 `user 150` 采集窗口内容（需在安全文件夹内独立装一套服务并单独授权，无法由主空间单实例统一调度）`[已证实]`。 |
| **荣耀 MagicOS 平行空间** | 定制子空间 Profile `[已证实]` | **不确定** `[推测]` | 平行空间主打防跨空间追踪、独立离线输入法与隐身模式，系统安全策略大概率限制主空间第三方无障碍服务读取平行空间窗口树，需荣耀真机按附录 E 实测 `[推测]`。 |
| **独立第二空间 / 多用户**（小米 `手机分身 user 10`、ColorOS `系统分身`、华为 `隐私空间`、vivo `多用户`） | **无父用户**（独立 `FULL` User）`[已证实]` | **完全不可见、不可点** `[已证实]` | 切入该空间时系统执行 `am switch-user`，当前活跃全量用户不再是 `0`，仅安装在 `User 0` 的 `phone-agent` 无障碍服务处于未绑定后台态 `[已证实]`。 |
| **华为纯血鸿蒙 HarmonyOS NEXT 5 分身**（`appIndex 1..5`） | 非 Android（同鸿蒙用户）`[已证实]` | **完全不可用** `[已证实]` | 纯血鸿蒙无 Android 无障碍框架；装在「卓易通」容器里的安卓 APK 无障碍权限无法穿透到宿主鸿蒙桌面与应用 `[已证实]`。 |

---

### C.2 `LauncherApps.getProfiles()` 精确行为核实（问题 4 前半）

通过 AOSP Android 15 源码（`LauncherApps.java:707-728`、`UserTypeFactory.java:126-168,294-338`）及本机 SDK `platforms/android-37.0/android.jar` `javap` 反编译核实 `[已证实]`：

1. **为什么 `getProfiles()` 不能枚举「同一 Profile 内的多个实例」** `[已证实]`：
   - `public List<UserHandle> getProfiles()` 的返回元素是 **`UserHandle`（用户/Profile 句柄）**，不是应用实例。
   - 若多个副本运行在同一个 `UserHandle{0}` 内（即**第三方虚拟化容器**如悟空分身、影分身），`getProfiles()` 只返回 `[UserHandle{0}]`，长度恒为 `1`。
   - 若在纯血鸿蒙 HarmonyOS NEXT 上（同一用户内 `appIndex 0..5`），不存在该 Android API。
2. **为什么 `getProfiles()` 能覆盖 Android 原生多开（含 Moto 的 4–5 个分身）**：
   - 如附录 A.1 所证，Android 上真实存在的原生 4–5 分身（Moto / 联想）**并不是**「同一 Profile 内多实例」，而是 **`4–5` 个独立的 `android.os.usertype.profile.CLONE` Profile（`user 900..904`）** `[已证实]`。
   - 在 AOSP `UserTypeFactory.java:126-168` 中，`USER_TYPE_PROFILE_CLONE` 的 `ProfileApiVisibility` 为默认可见（**未**像 `USER_TYPE_PROFILE_PRIVATE` 在 `334-335` 行那样设为 `PROFILE_API_VISIBILITY_HIDDEN`）`[已证实]`。
   - 因此，当运行在 `User 0` 的普通侧载 App 调用 `launcherApps.getProfiles()` 时，底层 `mService.getUserProfiles()` / `mUserManager.getUserProfiles()` 会返回主用户及其所有未隐藏关联 Profile——在 Moto 六开机型上预期返回 **`[UserHandle{0}, UserHandle{900}, UserHandle{901}, UserHandle{902}, UserHandle{903}, UserHandle{904}]`**，随后对每个 `profile` 调 `launcherApps.getActivityList(targetPkg, profile)` 即可精确筛出安装了目标 App 的全部实例 `[推测：AOSP 与 Moto `CLONE` 契约已证实，待 Moto 真机确认未做非桌面过滤]`。

---

### C.3 免 Root / 免 ADB 区分与驱动多个分身实例的完整办法（问题 4 后半）

在无 Root、无 ADB 权限的普通侧载无障碍 App 内，按以下两层机制即可在 1 个分身乃至 5 个分身下准确区分并逐个操作：

#### 1. 当 `LauncherApps.getProfiles()` 可枚举到多个 Profile 时（Moto 5 分身 / 双开+Work Profile）`[已证实：SDK API 均由 javap 核实]`

- **提取稳定、不撞键的实例 ID（无需反射）**：
  - `userManager.getSerialNumberForUser(profile)`（`long`，API 17+）：系统为每个新建 Profile 单调递增分配的序列号——即便用户删掉分身 `901` 后重建了新的 `901`，新 `serialNumber` 也会变化，用作 `progress.xml` 进度键（如 `小红书|uSerial=12|凤栖|task1`）不会把新分身误判为已完成 `[已证实]`。
  - `launcherApps.getApplicationInfo(targetPkg, 0, profile).uid / 100000`（`int`，API 26+）：无需调隐藏方法 `UserHandle.getIdentifier()`，利用公开返回的 `ApplicationInfo.uid` 整除 `100000`（`PER_USER_RANGE`）即可直接拿到 `0 / 900 / 901 / 902 / 903 / 904 / 999` 真实 `userId` `[已证实]`。
  - `pm.getUserBadgedLabel(activityInfo.label, profile).toString()`：获取系统加注角标文案后的显示名。
- **精准启动第 `k` 个分身（避开 6 选 1 选择器）**：
  - 直接按索引遍历已筛出的 `profiles` 列表，调用 `launcherApps.startMainActivity(mainComponent, profile_k, null, null)`，系统直启 `profile_k` 下的目标 App 首页，**不弹系统双开/六开选择器** `[已证实]`。
  - **带深链任务的配合方式**：`startMainActivity` 不接受 `ACTION_VIEW` URL `[已证实]`；若直接发 `Intent(ACTION_VIEW, url)`，在 5 个分身的机器上系统选择器会同时摆出 6 个图标（可能同名靠角标区分）。更稳妥的免选择器路径是：**① 先把任务口令/链接写入剪贴板（或调 `startMainActivity` 拉起 `profile_k` 后写剪贴板）→ ② 让已在前台的 `profile_k` 实例自身识别剪贴板跳转**（注：对开启了 `DISALLOW_CROSS_PROFILE_COPY_PASTE` 的企业 Work Profile 不适用，但 `CLONE` Profile 默认 `setCrossProfileContentSharingStrategy(DELEGATE_FROM_PARENT)` 不禁跨 Profile 剪贴板，`UserTypeFactory.java:166` `[已证实]`）。

#### 2. 当 `getProfiles()` 枚举不到时（① 第三方容器在 `user 0` 内多开；② 某 ROM 隐藏了 Profile）`[已证实]`

- **为什么单看前台无障碍窗口树分不清「本体 vs 分身 1 vs 分身 2」** `[已证实]`：
  本机 `javap -cp android-37.0/android.jar android.view.accessibility.AccessibilityWindowInfo` 已核实：`AccessibilityWindowInfo` 仅有 `getId()`、`getTitle()`、`getDisplayId()`、`getRoot()` 等方法，**没有 `getUserId()` 或 `getUid()`**；所有系统分身窗口的 `root.packageName` 均与本体完全相同（如 `com.xingin.xhs`）。（部分 ROM 的 `AccessibilityWindowInfo.getTitle()` 会带分身别名如 `Ⅱ·小红书`，但依赖 ROM 实现，不可作为跨厂商唯一凭据 `[推测]`）。
- **免 Root / 免 ADB 的三种替代区分手段**：
  1. **`ACTION_VIEW` 系统选择器界面树槽位枚举（针对隐藏了 `getProfiles()` 的系统级多开）** `[已证实：vivo 选择器机制已真机验证]`：发起一次 `Intent(ACTION_VIEW, schemeUri)`，无障碍读取弹出的系统 `ResolverActivity` 界面树，统计目标应用候选节点总数 `K`，按屏幕固定顺序依次点击第 `1..K` 个槽位拉起对应实例。
  2. **容器宿主首页列表无障碍枚举（针对 `user 0` 第三方虚拟化容器）** `[已证实：悟空分身真机已验证，`STATE.md:184,190`]`：`launch` 容器包名（如 `info.red.virtual`），由无障碍读取容器首页分身卡片（如 `0-小红书 / 1-小红书 / 2-小红书`）计数并按名称点击进入。
  3. **App 内「账号昵称 / 唯一号」业务层身份锚定（最终防串台不变量）** `[已证实：本仓 `xhs-task` / `douyin-task` 已落地]`：无论通过 `startMainActivity(profile_k)`、选择器第 `k` 槽位还是容器第 `k` 卡片进入目标实例，进入后先到「我」页读取当前激活账号昵称（及切号面板全部昵称集合），以 **`(平台, 平台账号昵称, 任务 ID)`** 作为业务去重主键——即使窗口层看不出 `userId`，只要不同分身登录的是不同业务账号，就不会重复执行或漏跑。

---

## 附录 D：「同一 App 的多个数据副本」与「同一个包里多个账号」严格区分（问题 5）

用户口述「手机不用第三方软件就能登 5 个号 / 开 5 个分身」时，极易把以下两类完全不同的机制混为一谈（尤其是**微信单包切换账号上限恰好是 5 个**）：

| 维度 | 同一 App 的多个数据副本（系统分身 / 容器多开） | 同一个包里多个账号（App 内置「切换账号」） |
|---|---|---|
| **存储与进程隔离** | OS 或容器层存在 **N 份独立私有目录**（如 `/data/user/0/<pkg>` 与 `/data/user/900..904/<pkg>`）和独立 UID 进程 `[已证实]` | OS 层**只有 1 份私有目录**（`/data/user/<uid>/<pkg>`）与 1 套进程 `[已证实]` |
| **桌面图标与同时在线** | 桌面有 **N 个独立图标**；N 个副本**可同时后台在线收推送、甚至分屏同屏并行运行** `[已证实]` | 桌面**只有 1 个图标**；同一时刻**仅 1 个账号在线**，其余账号仅缓存登录凭据（token）在本地待切换 `[已证实]` |
| **典型真实上限** | 绝大多数 Android ROM 原生双开为 **2 份副本**（1+1）；仅 **Moto 国行（1+5=6 份）/ 联想平板 ZUI（1+4=5 份）** 与 **鸿蒙 NEXT（框架 1+5，视 App 配置）** 原生支持多份 `[已证实]` | **微信单包最多存 5 个账号**（本仓 `STATE.md:137` 真机已实测 5 个微信号）；小红书实测 3 个号（`STATE.md:82`）；抖音支持多账号列表 `[已证实]` |
| **两者的乘法关系** | **总可管账号数 = 数据副本数 × 单副本内可挂账号数**（例如本仓 R3：本体 1 副本×3 号 + vivo 分身 1 副本×3 号 = **2 个数据副本承载 6 个小红书号**，`STATE.md:206`）`[已证实]` | 仅在当前这 1 份数据副本内部轮换 `[已证实]` |
| **`LauncherApps.getProfiles()` 能否感知** | 系统 Profile 级副本**可枚举到对应 `UserHandle`**；同 `user 0` 容器副本不可见 `[已证实]` | **完全不可见**（属于目标 App 私有业务数据，系统 API 无从获知包内登了几个号）`[已证实]` |
| **自动化切换动作** | 跨实例调度：`LauncherApps.startMainActivity(component, profile_k, ...)` 或系统选择器 / 容器列表点击 `[已证实]` | 实例内 UI 自动化：进「我」→ 设置/切号箭头 → 切换账号面板 `collect` 昵称并点击目标行 `[已证实]` |

---

## 附录 E：可复现的真机判定步骤与反证检查

### E.1 5 步判定「某台号称能开 5 个分身的手机」到底属于哪一种（无需 Root）

拿到用户反馈的「能开 5 个分身」真机后，连上电脑执行以下 5 条只读命令即可在 2 分钟内定性：

```powershell
# 步骤 1：确认品牌、ROM 版本与是否纯血鸿蒙（纯血鸿蒙无常规 Android getprop ro.build.version.sdk 或走 hdc）
adb shell getprop ro.product.manufacturer
adb shell getprop ro.build.display.id
adb shell getprop ro.build.version.sdk

# 步骤 2：列出所有 Android 用户/Profile（核心定性判据！）
adb shell pm list users
adb shell "dumpsys user | grep -E 'UserInfo|Type:|parentId|profileGroup|mMaxAllowed|config_default_max_clone'"

# 步骤 3：检查目标 App（以小红书/微信为例）安装在哪些 userId 下、是否共用同一份 base.apk
adb shell pm list packages --user all com.xingin.xhs
adb shell pm list packages --user all com.tencent.mm

# 步骤 4：把第 2、第 3 个分身拉到前台，验证主用户视角无障碍（uiautomator）能否读出完整界面树并看到原包名
adb shell uiautomator dump /sdcard/multi_clone_check.xml
adb shell "head -c 800 /sdcard/multi_clone_check.xml"
adb shell rm /sdcard/multi_clone_check.xml

# 步骤 5：对比 App 内 LauncherApps.getProfiles() 日志与 pm list users 的差集
# （在 debug 探针中打印 launcherApps.profiles.map { "${userManager.getSerialNumberForUser(it)}:${launcherApps.getApplicationInfo(pkg,0,it).uid/100000}" }）
```

- **结果判读表**：
  1. `pm list users` 出现多个 `Type: android.os.usertype.profile.CLONE`（如 `900, 901, 902, 903, 904`）且 `parentId=0` → **Moto/联想式多 `CLONE` Profile 原生多开（类别 a）**，`STATE.md:234` 方案直接通吃。
  2. `pm list users` 只有 `UserInfo{0:...}`（最多加一个 `999`），但桌面上有 5 个分身图标，且步骤 4 dump 出的 `package="..."` 不是原 App 包名（或 `pm list packages` 出现改名后缀包）→ **第三方/预装虚拟化容器或改包多开（类别 c）**。
  3. `pm list users` 只有 `0`（或 `0 + 999`），步骤 3 中 `com.xingin.xhs` 也只出现在 `user 0`，但步骤 4 在两个不同分身窗口下 dump 出的 `package` 都是原包名 `com.xingin.xhs` 且登录态不同 → **真正的 Android 单 Profile 多实例框架（类别 b）**（本次全网检索 9 大厂商均未发现此形态）。
  4. 桌面上其实只有 1–2 个图标，所谓「5 个」是在微信 `设置 → 切换账号` 里挂了 5 个头像 → **单包内多账号切换（问题 5）**。

---

### E.2 反证检查（按 `CLAUDE.md` 证据纪律）

1. **如果「除联想/Moto 国行与纯血鸿蒙 NEXT 外，其余 8 组厂商原生『应用分身/双开』单功能均不支持同一 App 开 ≥2 个分身」错了**：
   - **最可能错在哪**：某厂商在 2026 年底最新小版本固件（如 ColorOS 16 / OriginOS 6 / HyperOS 3 某特定机型实验室功能）中悄悄效仿 Moto 放开了 `UserTypeDetails(CLONE).mMaxAllowedPerParent`。
   - **怎么用一条命令查出来**：在该机型上执行 `adb shell dumpsys user`，查看 `android.os.usertype.profile.CLONE`（或厂商自定义双开类型）下的 `mMaxAllowedPerParent` 是否大于 `1`；若仍为 `1`，则该系统在框架层不可能创建第 2 个同类克隆 Profile。
2. **如果「Moto 国行的 5 个分身（`user 900..904`）能被普通侧载 App 通过 `LauncherApps.getProfiles()` 全部枚举并由 `User 0` 无障碍直接点击」错了**：
   - **最可能错在哪**：① Moto 定制 `LauncherAppsService` 对 `user 901..904` 额外检查了调用方是否持有 `ROLE_HOME`（仅允许 `com.motorola.launcher3` 枚举扩展克隆）；或 ② `com.motorola.deviceguard` 对非系统应用调用 `startMainActivity` 跨入 `900..904` 弹出了安全确认框。
   - **怎么用一条命令查出来**：在已开启 3 个以上分身的 Moto 国行真机上，对比 `adb shell pm list users`（应见 `900, 901, 902`）与 `dev.phoneagent.app` 内调用 `context.getSystemService(LauncherApps::class.java).profiles` 的返回列表长度；若 `pm list users` 有 `900..902` 而 `profiles.size < 4`，即证伪普通 App 的 `getProfiles()` 枚举路径，需回退至附录 C.3 的 `ACTION_VIEW` 系统选择器槽位探测。
