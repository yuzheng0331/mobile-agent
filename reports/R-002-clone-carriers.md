# 研究单 R-002：各家 Android「应用分身/双开」在自动化视角下的差异

## 结论

- [已证实] **架构二分**：各家系统自带分身均基于 Android **多用户/关联 Profile 框架**——**包名不变、无包名后缀**，共用同一份 APK 与原厂签名（AOSP `InstallPackageHelper.installExistingPackageAsUser`），进程 UID 为 `userId*100000+appId`，仅隔离 `/data/user/<userId>/<pkg>`；**第三方容器**（如悟空分身 `info.red.virtual`、Parallel Space）运行在 **`user 0` 同一用户下的虚拟化沙盒进程**，系统不建新用户，无障碍看到的窗口包名统一变为容器宿主包名（`docs/STATE.md:184,190`）。
- [已证实] **各家系统表示（User ID 与包名）**：包名均与本体完全一致；用户 ID 分别为：**vivo OriginOS** `user 999`（本机 `dumpsys user` 实测 `UserInfo{999:DOBULE_APP:20001010}`，`Type=android.os.usertype.profile.CLONE`，`parentId=0`）；**小米 MIUI/HyperOS** `user 999`（`XSpaceUserHandle.USER_XSPACE=999`；另「手机分身」Second Space 为独立全量用户 `user 10`）；**OPPO/一加/realme ColorOS** `user 999`（`com.oplus.multiapp` / `OplusMultiAppManager`）；**三星 Dual Messenger** `user 95`（`UserInfo{95:DUAL_APP:20000030}`，`com.samsung.android.da.daagent`；另「安全文件夹」为 `user 150`）；**AOSP Work Profile / Android 14+ Clone Profile** 从 `user 10` 起动态分配（`MANAGED` / `CLONE`，`parentId=0`）。
- [推测] **华为/荣耀（EMUI / HarmonyOS ≤4.2 / MagicOS）用户 ID**：同样包名不变、基于关联克隆 Profile（框架 `isClonedProfile(userId)` / `FLAG_HW_CLONE_APP`），取证与实测常见 `user 128` 或 `10`–`19` 动态分配，具体 ID 因代际而异（不确定，连机执行 `adb shell pm list users` 可直接确认）；HarmonyOS NEXT 5.0+ 纯血鸿蒙已脱离 Android 多用户，改为 `bundleName` + `appIndex(1..5)` `[已证实]`（华为开发者文档）。
- [已证实] **分身数量与白名单上限**：受 AOSP `UserTypeDetails.mMaxAllowedPerParent=1`（本机 `dumpsys user` 核实 `CLONE` 与 `MANAGED` 均为 `1`）及单用户单包名限制，**上述任一系统双开机制对单个 App 最多支持 1 个分身（1 本体 + 1 分身）**；叠加不同 Profile（如系统双开 `999` + Work Profile `10`）可再增 1 个，第三方容器在 `user 0` 内可建 N 个。**App 范围差异极大**：小米与 AOSP Work Profile 支持任意第三方 App；ColorOS 11.3+/14/15 支持 200+ 主流应用（含小红书/抖音，已取消早期整机 2 个的上限）；**华为 EMUI/HarmonyOS ≤4.2 国行仅支持微信、QQ**（HarmonyOS 4.3+ 才扩至小红书/抖音）；**三星 Dual Messenger 硬编码 `WhiteListApps` 仅支持社交通讯类（含微信/QQ/微博，不支持小红书/抖音）**。
- [已证实] **启动是否弹系统选择器（按调起方式分化）**：① **隐式/深链 `ACTION_VIEW`**：AOSP `CLONE`（`mCrossProfileIntentResolutionStrategy=1`）及小米/vivo/ColorOS/华为/三星双开在双端均匹配且未锁死默认项时**会弹系统选择器**；AOSP **Work Profile**（`strategy=0`）默认不跨资料解析、**不弹窗**，仅在 DPC 配置 `CrossProfileIntentFilter` 后经 `IntentForwarderActivity` 展示双标签选择器。② **显式主入口 `getLaunchIntentForPackage`**：原生 AOSP 直启 `User 0` 本体**不弹窗**；vivo 实测拦截并弹 `DoubleAppResolverActivity`（`docs/STATE.md:218`）。③ **指定 `UserHandle` 调 `LauncherApps.startMainActivity(component, profile, null, null)`**：直接启动目标本体或分身主界面，**不弹选择器**（AOSP `LauncherAppsService`）。
- [推测] **显式 `getLaunchIntentForPackage` 在其余四家的拦截差异**：小米 `XSpaceManagerService.checkXSpaceControl` 在「默认应用设置=每次询问」时会将跨应用唤起重定向至 `com.miui.securitycore/com.miui.xspace.ui.activity.XSpaceResolveActivity`，但在无 URL 的 `MAIN/LAUNCHER` 显式 Component 下以及 ColorOS（`OplusResolverActivity`）、华为（`HwResolverActivity`）、三星（`SemResolverActivity`）上是否每次均拦截**不确定**，需用附录 B 步骤 3 在目标 ROM 验证。
- [已证实] **选择器选项文字（直接影响 `Builtins.kt:136` 的 `startsWith("Ⅱ")`）**：仅 **vivo** 带 `Ⅱ·` 前缀（`小红书` / `Ⅱ·小红书`）；**小米 `XSpaceResolveActivity`** 两项 `TextView` **完全同名**（均显示 `小红书` 或 `微信`，靠次项图标黄色双开角标与节点位置/ID 区分）；**ColorOS** 分身默认名为 `<应用名>(分身)` / `（分身）` 且允许用户在设置中**自定义重命名**（`OplusMultiAppManager.getMultiAppAlias`）；**AOSP Work Profile** 分 `个人` / `工作`（`Personal` / `Work`）两个 Tab 页，页内应用文字同名；**AOSP `CLONE`** 同列表并列同名加克隆角标（且激活 `CLONE` 时 `ResolverActivity` 禁用「始终」按钮）。
- [推测] **三星与华为选择器文字细节**：三星 Dual Messenger 与华为 EMUI/HarmonyOS 选择器靠橙色双环角标 / 蓝色数字 `2` 角标区分，可见 `TextView` 通常与本体同名（华为部分版本是否拼接 `2` 或 `分身` 字样不确定），按 `startsWith("Ⅱ")` 匹配在这四家与 AOSP 上均会落空，需按附录 B 步骤 4 抓树核对。
- [已证实] **主用户（`User 0`）无障碍可见性与限制**：AOSP `AccessibilityManagerService`（`mCurrentUserId=0`）通过 `AccessibilitySecurityPolicy` 将 `parentId=0` 的活跃关联 Profile 窗口一并交给主用户无障碍服务，且 `dispatchGesture` 按 `displayId` 屏幕坐标派发输入；因此 **vivo `user 999`（真机已证实可读树、可点击、可截图，`docs/STATE.md:196,202`）、AOSP `CLONE`、AOSP Work Profile** 窗口对主用户无障碍均可见可点。**已知硬限制**：① Work Profile 若企业 DPC 调用 `DevicePolicyManager.setPermittedAccessibilityServices` 未放行本服务，或开启 `DISALLOW_CROSS_PROFILE_COPY_PASTE`（阻断跨资料剪贴板）及 Quiet Mode（暂停工作应用），会被系统拦截；② **独立全量用户**（`am switch-user`、小米「手机分身 `user 10`」、华为「隐私空间」）及锁定态 **三星安全文件夹 `user 150` / Android 15 Private Space** 对主用户无障碍**不可见**。
- [推测] **小米/ColorOS/华为/三星双开窗口的无障碍兼容性**：四家系统双开均为挂在 `User 0` 下共屏显示的关联 Profile 且无企业 DPC 限制，常规应用窗口对 `User 0` 无障碍可读可点（主流无障碍自动化工具已在四家双开通行），但各家专属系统跳转确认弹窗是否如 vivo「想要打开」弹窗一样屏蔽无障碍手势尚不确定，可按附录 B 步骤 5 实测。
- [已证实] **免 Root / 免 ADB 应用内探测与计数（Q5）**：无需额外权限、利用本仓 `AndroidManifest.xml:18-26` 已有的 `<queries>`，直接调用公开 API `LauncherApps.getProfiles()`（API 26+）遍历非主用户的 `UserHandle`，再调 `LauncherApps.getActivityList(pkg, profile)`（本机 `android-35/android.jar` `javap` 已核实）即可在 App 内精确判断「是否存在系统分身、分身有几个、各分身 `UserHandle` 与显示名」，并可用 `startMainActivity` 免选择器直启分身主界面；API 35+ 还可经 `LauncherApps.getLauncherUserInfo(profile)?.userType` 区分 `CLONE` 与 `MANAGED`。第三方容器分身不进 `getProfiles()`，只能按包名探测容器宿主是否安装、进容器界面读树计数。

---

## 附录 A：六类系统分身 + 第三方容器全维度对比矩阵

| 承载平台 | 系统表示（User ID / UserType / 包名） | 单 App 分身上限 & 范围限制 | 启动时是否弹系统选择器 | 选择器组件与选项文字特征 | 主用户（User 0）无障碍读树/点击与已知限制 |
|---|---|---|---|---|---|
| **vivo / iQOO（OriginOS，基线）** | `user 999`，`UserInfo{999:DOBULE_APP:20001010}`，`Type=android.os.usertype.profile.CLONE`，`parentId=0`；**包名不变** `[已证实]` | 单 App **1 个分身**；白名单覆盖主流社交/内容/浏览器（小红书、夸克已实测）`[已证实]` | **弹**：`getLaunchIntentForPackage` 与 `ACTION_VIEW` 深链均弹 `[已证实]` | `com.android.intentresolver/.DoubleAppResolverActivity`；标题「选择要使用的应用：」或「打开方式」，选项 `小红书` vs **`Ⅱ·小红书`** `[已证实]` | **可读树、可点击、可截图** `[已证实]`。限制：首次启动弹 `Ⅱ·xxx` 通知权限框；vivo「想要打开」跳转框拦截无障碍点击 `[已证实]` |
| **小米 / Redmi（MIUI / HyperOS 应用双开）** | `user 999`（`XSpaceUserHandle.USER_XSPACE`）；**包名不变** `[已证实]`（注：「手机分身 Second Space」是独立用户 `user 10`） | 单 App **1 个分身**；**不限白名单**（几乎全部第三方 App 可双开，含微信/QQ/小红书/抖音）`[已证实]` | `ACTION_VIEW` / 跨应用关联唤起（默认「每次询问」时）**弹** `[已证实]`；纯 `MAIN/LAUNCHER` 显式 Component 是否弹 `[推测]`（不确定） | `com.miui.securitycore/com.miui.xspace.ui.activity.XSpaceResolveActivity`；**两项 `TextView` 完全同名**（如两个 `小红书`），无 `Ⅱ` 前缀，次项图标带黄色双开角标 `[已证实]` | 同属 `User 0` 关联双开空间、共屏渲染，无障碍自动化**可读可点** `[推测]`（待真机确认特定系统安全弹窗是否防无障碍点击）；Second Space `user 10` 切换后不可见 `[已证实]` |
| **华为 / 荣耀（EMUI / HarmonyOS ≤4.2 / MagicOS 应用分身）** | 关联克隆 Profile（`isClonedProfile` / `FLAG_HW_CLONE_APP`），常见 `user 128` 或 `10`–`19` 动态 ID `[推测]`；**包名不变** `[已证实]`（HarmonyOS NEXT 5.0+ 为纯鸿蒙 `appIndex 1..5`） | 单 App **1 个分身**；**EMUI / HarmonyOS ≤4.2 国行仅支持微信、QQ**（不支持小红书/抖音；HarmonyOS 4.3+ 及 MagicOS 新版逐步扩充）`[已证实]` | 隐式 `ACTION_VIEW` / 分享登录（设为「每次询问」时）**弹** `[已证实]`；显式 `MAIN` Component 是否弹 `[推测]`（不确定） | `HwResolverActivity` / 系统解析器；图标右下角叠蓝色数字 `2` 角标 `[已证实]`，可见 `TextView` 同名或带 `2`/`分身` 随版本而异 `[推测]`（不确定） | 共屏关联 Profile，常规窗口无障碍**可读可点** `[推测]`；华为「隐私空间 PrivateSpace」属独立 Full User，切换后主用户无障碍不可见 `[已证实]` |
| **OPPO / 一加 / realme（ColorOS / OxygenOS 12+ 应用分身）** | `user 999`（`com.oplus.multiapp` / `OplusMultiAppManager`）；**包名不变** `[已证实]` | 单 App **1 个分身**；ColorOS 11.3+/14/15 支持 **200+ 应用**（含微信/QQ/小红书/抖音），已取消 ≤11.2 整机最多 2 个分身的限制 `[已证实]` | 隐式 `ACTION_VIEW` / 外部唤起**弹** `[已证实]`；显式 `MAIN` Component 是否弹 `[推测]`（不确定） | `OplusResolverActivity`；分身默认名 **`<App>(分身)` / `<App>（分身）`**，且**支持用户在设置中自定义重命名**（`getMultiAppAlias`）`[已证实]`；弹窗内显示别名或原名加角标 `[推测]` | `user 999` 挂在 `User 0` 下共屏显示，常规窗口无障碍**可读可点** `[推测]`（待真机核验跳转确认弹窗策略） |
| **三星（One UI Dual Messenger / 应用分身）** | `user 95`，`UserInfo{95:DUAL_APP:20000030}`（`com.samsung.android.da.daagent` / `SemDualAppManager`）；**包名不变** `[已证实]` | 单 App **1 个分身**；硬编码 `WhiteListApps` **仅限 IM/社交类**（含微信/QQ/微博/WhatsApp/Telegram，**不支持小红书、抖音**）`[已证实]` | 隐式 Intent（`ACTION_VIEW` / `ACTION_SEND`）**弹**且灰显「始终（Always）」只能点「仅此一次」`[已证实]`；显式 `MAIN` 是否弹 `[推测]`（不确定） | `ResolverActivity` / `SemResolverActivity`；可见 `TextView` **与本体同名**，第二个图标右下角带橙色双圆环角标 `[已证实]` | `user 95` 共屏关联 Profile，常规窗口无障碍**可读可点** `[推测]`；注：三星「安全文件夹 Secure Folder（`user 150`）」受 Knox 隔离，主用户无障碍默认不可跨入 `[已证实]` |
| **原生 Android（AOSP Work Profile / Clone Profile / 多用户）** | ① **Work Profile**：`user 10+`，`MANAGED`（`parentId=0`）；② **Android 14+ Clone Profile**：`user 10+`，`CLONE`（`parentId=0`）；③ **次要用户**：`user 10+`，`FULL`；均**包名不变** `[已证实]` | 每种 Profile 单父用户 `mMaxAllowedPerParent=1` → 单类 Profile 下单 App **1 个分身**；Work/Clone 无应用白名单限制 `[已证实]` | **显式 `getLaunchIntentForPackage` 均不弹窗（直启 User 0 本体）** `[已证实]`；隐式 `ACTION_VIEW`：`CLONE` **弹**（禁用「始终」），`Work Profile` 默认**不弹**（配了 `CrossProfileIntentFilter` 才弹），`FULL` 次要用户**不弹** `[已证实]` | `com.android.internal.app.ResolverActivity`（或 `com.android.intentresolver`）：`Work Profile` 为 **`个人` / `工作` 双 Tab 页**（页内同名 + 蓝色公文包角标）；`CLONE` 为**同列表并列同名 + 克隆角标** `[已证实]` | `CLONE` **可读树、可点击** `[已证实]`；`Work Profile` 默认可读可点，但受 DPC `setPermittedAccessibilityServices`、`DISALLOW_CROSS_PROFILE_COPY_PASTE` 与 Quiet Mode 三项限制 `[已证实]`；`FULL` 次要用户与 Android 15 锁定 `PRIVATE` Space **不可见** `[已证实]` |
| **第三方容器（悟空分身 / Parallel Space 等虚拟化）** | **不建新 Android 用户**（仍在 `user 0`）；窗口与无障碍节点的 **`packageName` 变为容器包名**（如 `info.red.virtual`），非原 App 包名 `[已证实]` | 单容器内对同一 App **支持多开 N 个**（本仓实测悟空已建 `0/1/2-小红书` 3 个，`docs/STATE.md:184`）`[已证实]` | 启动原包名**不会**在系统选择器出现容器内分身；需直接 `launch` 容器包名并在容器 UI 内点选分身 `[已证实]` | 无系统选择器；容器内部自绘列表（如 `0-小红书` / `1-小红书` → `打开分身`）`[已证实]` | 运行在 `user 0`，主用户无障碍**可读树、可点击**（悟空实测首页 162 个带字节点，`docs/STATE.md:190`）`[已证实]`。限制：`requires` 需放行容器包名；无法直接接原 App 深链 Intent（需走剪贴板口令）；部分引擎过不了微信/QQ 签名校验 `[已证实]` |

---

## 附录 B：可执行探测步骤（ADB 命令 + 无障碍可见特征）

接入任意品牌测试机后，无需 Root，按以下 5 步即可在 3 分钟内完整摸清该 ROM 的分身实现并落表：

### 步骤 1：探测多用户拓扑、Profile 类型与父子归属（区分系统分身 vs 容器）

```powershell
# 1) 列出所有 Android 用户及其 UserInfo 十六进制 Flag
adb shell pm list users

# 2) 查看分身用户的精确 Type（CLONE / MANAGED / FULL / 厂商自定义）、parentId 与 profileGroup
adb shell "dumpsys user | grep -E 'UserInfo|Type:|Flags:|parentId|profileGroup|Visible users|Started users'"
```

- **判据**：
  - 出现 `999`（小米/vivo/ColorOS）、`95`（三星 `DUAL_APP`）、`128`（华为常见）或 `Type: android.os.usertype.profile.CLONE` / `MANAGED` 且 `parentId=0`（`u:<id> -> pg:0`）、`RUNNING_UNLOCKED` → **系统关联 Profile 分身**，共屏渲染。
  - `parentId` 为空 / `Type: android.os.usertype.full.SECONDARY`（如小米 Second Space `user 10`、华为 PrivateSpace）→ **独立全量用户**，需切换桌面，主用户无障碍不可并发驱动。
  - 若手机桌面已有分身但 `pm list users` 只有 `UserInfo{0:...}` → **同用户虚拟化容器**（或厂商单用户改包方案）。

### 步骤 2：核实分身包名、APK 路径与本机已开分身个数

```powershell
# 将 <uid> 替换为步骤 1 查到的非 0 用户 ID（例如 999 / 95 / 128 / 10）
adb shell pm list packages --user <uid>
adb shell pm path --user 0 com.xingin.xhs
adb shell pm path --user <uid> com.xingin.xhs
```

- **判据**：`pm list packages --user <uid>` 中出现 `package:com.xingin.xhs` 且两条 `pm path` 指向同一 `/data/app/.../base.apk`，即证实**无包名后缀、同 APK 多用户挂载**；统计目标包在几个 `parentId=0` 的活跃用户下出现，即得系统级实例总数。

### 步骤 3：探测「显式主入口」与「深链 `ACTION_VIEW`」是否弹系统选择器

分别模拟 `AgentService.launch` 的两条路径（主入口 vs 带 URL 深链），观察前台落点：

```powershell
# A. 模拟 getLaunchIntentForPackage（显式 Component + MAIN/LAUNCHER，不指定 --user）
adb shell monkey -p com.xingin.xhs -c android.intent.category.LAUNCHER 1
adb shell "dumpsys activity activities | grep -E 'mResumedActivity|topResumedActivity'"

# B. 模拟 Intent(ACTION_VIEW, uri).setPackage(pkg)（带包名深链，不指定 --user）
adb shell am start -a android.intent.action.VIEW -d "xhsdiscover://item/000000" -p com.xingin.xhs
adb shell "dumpsys activity activities | grep -E 'mResumedActivity|topResumedActivity'"

# C. 对照测试：不带 -p 包名的隐式深链
adb shell am start -a android.intent.action.VIEW -d "xhsdiscover://item/000000"
adb shell "dumpsys activity activities | grep -E 'mResumedActivity|topResumedActivity'"
```

- **判据**：查看 `topResumedActivity`：
  - 若直接变为 `u0 com.xingin.xhs/...`：说明该调起方式在该 ROM 上**不弹选择器、直进本体**。
  - 若变为 `com.android.intentresolver/...`、`com.miui.securitycore/.xspace.ui.activity.XSpaceResolveActivity`、`com.oplus...OplusResolverActivity`、`com.huawei...HwResolverActivity` 或 `android/com.android.internal.app.ResolverActivity`：说明**触发系统选择器**，立即执行步骤 4。

### 步骤 4：抓取系统选择器的无障碍界面树特征（核对标题、选项文字、Tab 与 `resource-id`）

当步骤 3 停留在系统选择器弹窗时执行：

```powershell
adb shell uiautomator dump /sdcard/resolver.xml
adb pull /sdcard/resolver.xml "$env:TEMP\resolver.xml"
adb shell rm /sdcard/resolver.xml
Select-String -Path "$env:TEMP\resolver.xml" -Pattern 'text="[^"]+"|content-desc="[^"]+"|resource-id="[^"]+"'
```

- **无障碍特征核对清单**：
  1. **选择器包名与标题**：核对 `package="..."` 及标题文本是否在 `Builtins.kt:127` 的 `RESOLVER_TITLES`（`选择要使用的应用` / `打开方式` / `Open with`）内，例如小米可能出现 `在双开应用中打开` 或无标题双图标卡片。
  2. **两项怎么区分**：
     - 若存在 `Ⅱ·xxx` → vivo 前缀模式；
     - 若存在 `xxx(分身)` / `xxx（分身）` 或用户自定义别名 → ColorOS 后缀/别名模式；
     - 若出现两个 `text="小红书"` 同名节点 → 检查两节点的 `content-desc`（是否含 `双开` / `分身` / `工作`）、父容器 `resource-id`（如 `app1` vs `app2`）或屏幕几何顺序（左主右分 / 上主下分）；
     - 若出现 `text="个人"` 与 `text="工作"` Tab → AOSP Work Profile 双页签模式（需先点 `工作` Tab，再点目标应用）。
  3. **「始终 / 仅此一次」按钮状态**：检查是否存在 `text="仅此一次"`（`enabled="true"`）与 `text="始终"`（在三星 Dual Messenger / AOSP `CLONE` 下常为 `enabled="false"`，点击选项后需额外点一次 `仅此一次` 才会跳转）。

### 步骤 5：验证主用户（`User 0`）无障碍服务对分身窗口的读树与点击能力

```powershell
# 1) 直接把分身用户下的目标 App 拉到前台（测试用）
adb shell am start --user <uid> -n com.xingin.xhs/.index.v2.IndexActivityV2

# 2) 验证无障碍子系统（UiAutomation / 主用户无障碍视角）能否导出分身窗口树
adb shell uiautomator dump /sdcard/clone_tree.xml
adb shell "head -c 600 /sdcard/clone_tree.xml"
adb shell rm /sdcard/clone_tree.xml

# 3) 检查 AccessibilityManagerService 当前绑定状态与 currentUserId
adb shell "dumpsys accessibility | grep -E 'currentUserId|Bound services| Window\['"
```

- **判据**：若 `clone_tree.xml` 能正常输出 `package="com.xingin.xhs"` 的多层级控件节点，且 `dumpsys accessibility` 中 `currentUserId=0` 下 `Window[...]` 包含该应用窗口，则证实 `User 0` 无障碍可读树；随后在 `Phone Agent` 中对分身页执行一次普通 `tap` 冒烟步骤（如 `qa-arrow` + `instance=clone`），节点变化即证实点击链路畅通。

---

## 附录 C：免 Root / 免 ADB 在 App 内探测「是否存在分身及数量」（问题 5 详解）

### 1. 系统分身（多用户 / Profile 框架）：`LauncherApps` + `UserManager` 标准公开 API `[已证实]`

本仓 `app` 模块 `minSdk = 30`、`compileSdk = 35`，且 `app/src/main/AndroidManifest.xml:18-26` 已通过 `<queries>` 声明了 `com.tencent.mm`、`com.tencent.mobileqq`、`com.xingin.xhs`、`com.ss.android.ugc.aweme`、`com.quark.browser` 等目标包。在此前提下，**不需要 Root、不需要 ADB、不需要 `QUERY_ALL_PACKAGES`、也不需要成为默认桌面**，直接调用 Android 标准 SDK 即可枚举并统计本机系统分身：

```kotlin
// 仅作研究说明示意（本次研究单不修改仓库代码）
data class AppInstanceInfo(
    val userHandle: UserHandle,
    val isCloneProfile: Boolean,
    val label: String,
    val badgedLabel: String,
    val mainComponent: ComponentName,
    val userType: String?, // API 35+ 可读，如 "android.os.usertype.profile.CLONE"
)

fun detectSystemInstances(context: Context, targetPkg: String): List<AppInstanceInfo> {
    val launcherApps = context.getSystemService(LauncherApps::class.java) ?: return emptyList()
    val userManager = context.getSystemService(UserManager::class.java) ?: return emptyList()
    val pm = context.packageManager
    val myUser = android.os.Process.myUserHandle()

    return launcherApps.profiles.mapNotNull { profile ->
        // 部分国产 ROM 对 user 999 调 isQuietModeEnabled 会抛 IllegalArgumentException("User 999 is not a profile")（Kvaesitso Issue #1063），需捕获
        val quiet = runCatching { userManager.isQuietModeEnabled(profile) }.getOrDefault(false)
        if (quiet || !userManager.isUserRunning(profile)) return@mapNotNull null

        val activity = runCatching { launcherApps.getActivityList(targetPkg, profile) }
            .getOrNull()?.firstOrNull() ?: return@mapNotNull null

        val rawLabel = activity.label.toString()
        val badged = runCatching { pm.getUserBadgedLabel(activity.label, profile).toString() }.getOrDefault(rawLabel)
        val type = if (android.os.Build.VERSION.SDK_INT >= 35) {
            runCatching { launcherApps.getLauncherUserInfo(profile)?.userType }.getOrNull()
        } else null

        AppInstanceInfo(
            userHandle = profile,
            isCloneProfile = (profile != myUser),
            label = rawLabel,
            badgedLabel = badged,
            mainComponent = activity.componentName,
            userType = type,
        )
    }
}
```

- **已核实的 API 契约与边界**：
  1. **本机 SDK 签名核实** `[已证实]`：通过本机 `javap -cp android-35/android.jar` 核实 `LauncherApps.getProfiles()`、`LauncherApps.getActivityList(String, UserHandle)`、`LauncherApps.startMainActivity(ComponentName, UserHandle, Rect, Bundle)`、`LauncherApps.getLauncherUserInfo(UserHandle)` 与 `UserManager.USER_TYPE_PROFILE_CLONE` 均为 Android 公开 SDK 接口。
  2. **怎么算「是否存在分身」与「分身有几个」** `[已证实]`：返回列表中 `isCloneProfile == false`（`profile == Process.myUserHandle()`）为本体；`isCloneProfile == true` 的元素个数即为**当前处于运行且未暂停状态的系统分身个数**（只有本体时为 `0`，开了系统双开为 `1`，同时开了系统双开 + Work Profile 克隆则为 `2`）。
  3. **附带收益 1（免选择器直接启动分身主界面）** `[已证实]`：拿到分身的 `mainComponent` 与 `userHandle` 后，调用 `launcherApps.startMainActivity(info.mainComponent, info.userHandle, null, null)` 可直接按目标 `UserHandle` 拉起本体或分身首页，**不触发双开选择器弹窗**（桌面点击分身图标底层即此调用）。但该接口只支持 `MAIN/LAUNCHER` 入口，**不支持直接携带深链 `ACTION_VIEW` URL**；跳深链仍需走常规 `Intent(ACTION_VIEW, uri)` + 选择器点选（或写入剪贴板后切入分身）。
  4. **附带收益 2（自动获知重命名后的分身标签）** `[推测]`：在 ColorOS（用户可能把 `小红书(分身)` 改名为 `工作小红书`）或 vivo 上，`activity.label` / `badgedLabel` 可为选择器点选提供动态文本线索，无需死写固定前缀（需在 ColorOS 真机核实 `getActivityList` 返回的是原标签还是 `OplusMultiAppManager` 别名）。
  5. **已知盲区**：① Android 15 `USER_TYPE_PROFILE_PRIVATE`（私密空间）带 `PROFILE_API_VISIBILITY_HIDDEN`，非默认桌面（无 `ROLE_HOME` + `ACCESS_HIDDEN_PROFILES`）调用 `getProfiles()` 看不到它 `[已证实]`；② 独立次要用户（小米「手机分身 `user 10`」、华为「隐私空间」）不是 `User 0` 的关联 Profile，`getProfiles()` 不会返回（且主用户无障碍本来也无法跨全量用户操作）`[已证实]`；③ 若个别厂商旧版 ROM 对非桌面应用在 `getProfiles()` 中过滤了分身用户 `[推测]`，可退回下方「界面特征被动探测」兜底。

### 2. 第三方虚拟化容器分身的 App 内探测 `[已证实]`

- **容器宿主是否存在**：在 `<queries>` 中声明容器包名（本仓已声明悟空分身 `info.red.virtual`），用 `packageManager.getPackageInfo("info.red.virtual", 0)` 即可免权限判断容器是否安装 `[已证实]`。
- **容器内有几个目标 App 分身**：容器内部的多开实例（如 `0-小红书 / 1-小红书 / 2-小红书`）是容器私有数据，不向系统 `PackageManager` 或 `LauncherApps` 注册独立组件，**不存在免 Root 跨沙盒直接读取分身个数的系统 API**；需在首次探测时 `launch` 容器宿主，由无障碍服务读取容器首页列表节点中包含目标应用名的条目数并缓存到本地配置 `[已证实]`（`docs/STATE.md:184,190`）。

### 3. 纯界面特征被动探测（无 API 依赖兜底）`[已证实]`

- 当通过 `Intent(ACTION_VIEW, schemeUri).setPackage(targetPkg)`（或在 vivo/小米上直接 `getLaunchIntentForPackage`）发起一次启动时，若 1.2 秒内前台包名落入系统选择器（`com.android.intentresolver`、`com.miui.securitycore`、`android`、厂商 Resolver 包）且无障碍树中出现多个目标应用候选（或 `个人` / `工作` 双页签），即可判定本机存在系统分身并按候选数记录实例个数（vivo 真机已在 `Builtins.kt:85,130` 验证该时序特征）。

---

## 附录 D：对本仓现有双开适配点的影响对照（仅供后续排期参考，本次不改代码）

对照本仓当前 `core/src/main/kotlin/dev/phoneagent/core/ext/Builtins.kt:127-148` 与 `app/src/main/java/dev/phoneagent/app/AgentService.kt:307-358`：

1. **选择器识别（`isCloneResolver`）**：当前仅匹配 `activityName.contains("DoubleAppResolver")` 或标题含 `"选择要使用的应用" / "打开方式" / "Open with"`。扩机型时会遇到小米 `XSpaceResolveActivity`（`com.miui.securitycore`）、AOSP Work Profile 双标签页、以及部分场景需额外点击「仅此一次」（三星 Dual Messenger / AOSP `CLONE` 禁用「始终」）。
2. **分身项点选（`selectResolverOption`）**：当前 `wantClone` 硬编码查找 `text.startsWith("Ⅱ")`，**只在 vivo 成立**；小米（两项同名，需按第 2 个同名节点/图标侧位置选）、ColorOS（后缀 `(分身)`/`（分身）` 或自定义重命名）、AOSP Work Profile（先切 `工作` Tab 再点同名项）、三星/华为（同名加角标）均不会命中 `Ⅱ` 前缀。
3. **无 URL 启动（`getLaunchIntentForPackage`）**：vivo 上无 URL 启动也会弹 `DoubleAppResolverActivity`，但原生 AOSP（及部分不拦截显式 `MAIN` Component 的 ROM）调 `getLaunchIntentForPackage` 会直接打开 `User 0` 本体而不弹窗，此时 `Builtins.kt:85-86`（`wantClone` 等不到选择器即返回 `false`）无法拉起分身；若改用 `LauncherApps.startMainActivity(component, cloneProfile, null, null)` 则可在所有暴露 `UserHandle` 的系统上直接免弹窗启动分身主界面。

---

## 附录 E：反证检查

1. **如果「`LauncherApps.getProfiles()` + `getActivityList(pkg, profile)` 能在非默认桌面的普通侧载 App（`dev.phoneagent.app`）中直接扫出系统分身」这一结论在某台机器上错了**：
   - **最可能错在哪**：① 个别厂商定制 `LauncherAppsService` 额外校验调用方是否为当前默认桌面（`ROLE_HOME`），对普通第三方 App 隐藏了 `user 999` / `user 128`；或 ② 目标应用包名未写进 `AndroidManifest.xml` 的 `<queries>`，在 `targetSdk=35` 下被 Android 11+ 包可见性过滤为空列表。
   - **一键证伪方法**：在真机在线时，对比 `adb shell pm list packages --user 999` 的真实输出与 App 内打印 `launcherApps.profiles.map { it to launcherApps.getActivityList("com.xingin.xhs", it).size }` 的日志；若 `pm list packages --user 999` 有 `com.xingin.xhs`（且 `<queries>` 已含该包）而 `getProfiles()` 未包含 `UserHandle{999}` 或 `getActivityList` 返回 `0`，即证伪该 ROM 上的 API 探测路径，需回退至界面选择器探测。
2. **如果「小米 / ColorOS / 华为 / 三星系统双开窗口对 `User 0` 无障碍服务均可读树并点击」这一推测在某台机器上错了**：
   - **最可能错在哪**：厂商在特定系统版本中为双开空间加入了私有无障碍隔离策略（阻断非系统签名的 `User 0` 无障碍服务跨入 `user 999/95/128` 读取 `AccessibilityNodeInfo`），或目标页本身带有 `FLAG_SECURE` / 自绘空树（如微信部分页面）。
   - **一键证伪方法**：将分身切至前台，同刻执行附录 B 步骤 5 的 `adb shell uiautomator dump` 与 `AgentService.debugFrameSummary()` 对本体和分身同一页面对拍；若本体 `nodes > 50` 而分身同一页面 `nodes == 0`（或 `foreground(0)` 为 `null`），即可证伪该 ROM 上的跨 Profile 无障碍可见性。
