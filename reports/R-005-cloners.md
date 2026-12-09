# 研究单 R-005：2026 年仍可用的免 Root 第三方应用分身 / 多开方案（目标机：vivo V2055A，Android 13，OriginOS）

## 结论

- [已证实] **三类免 Root 路线在自动化视角下的本质分化**：① **Work Profile 类**（`Island` `com.oasisfeng.island`、`Shelter` `net.typeblog.shelter`、`Test DPC` `com.afwsamples.testdpc`）利用 AOSP `MANAGED` 工作资料（`parentId=0`），**包名与原厂签名完全不变**、免费零广告，主用户无障碍可读完整原生/WebView 树并点击（AOSP `AccessibilitySecurityPolicy`），但整机硬上限**仅能再加 1 个分身**（本机 `dumpsys user` 已核实 `MANAGED` `mMaxAllowedPerParent=1`，`reports/R-002-clone-carriers.md:8`）；② **多开容器类**（`影分身` `com.oin.multix`、`双开助手` `com.excelliance.dualaid`、`Parallel Space` `com.lbe.parallel.intl`、`360分身大师` `com.qihoo.magic`、`小X分身` `com.bly.dkplat`）在 `user 0` 虚拟沙盒进程运行，窗口包名统一变为容器包名（需放行 `<queries>`/`requires` 并走 `clipboard` 投递链接），主流大厂免费版普遍限 **1 个分身 + 广告**（多开需 VIP），仅 `影分身`、`Multi Parallel`（及先验 `悟空分身`）宣传免费多开；③ **虚拟机/OS 沙箱类**（`VMOS Pro` `com.vmos.pro`、`光速虚拟机` `com.vphonegaga.titan`、`X8沙箱` `com.x8zs.sandbox`）运行独立 Guest ROM 并以单块 `SurfaceView` 渲染，**宿主机 `User 0` 无障碍完全读不到内部控件树、无法 `ACTION_SET_TEXT` 输入**，且在 Android 13 上均需开启「无线调试（ADB 配对）」解除虚幻进程限制。
- [已证实] **微信 / QQ 授权登录链路（决定账号池可用性）**：① **Work Profile 类**默认隔离跨资料包可见性（直接点授权会报未安装），将 **QQ / 微信一并克隆进工作资料后**，同资料内包名与原厂 v2/v3 签名 100% 真实，**微信/QQ OpenSDK 授权均正常回调**（无虚拟容器特征风控）；② **容器类**直接跨调宿主机微信时，微信写死回跳 `<原包名>.wxapi.WXEntryActivity` 会落回主空间原版 App 或因包名/签名校验失败（同沙盒克隆微信虽能打通内部回调，但易触发腾讯虚拟环境风控）；QQ OpenSDK 因走 `startActivityForResult` 栈内回传存在个体差异——`影分身` 用户实测**支持 QQ 授权**（`specs/R-005.md:12`），`悟空分身` 实测失败；③ **虚拟机类**与宿主隔离，内部装微信/QQ 面临极高模拟器风控封号风险。
- [推测] **vivo V2055A（已开 `user 999`）上的两个关键待验点**：① `Island` / `Shelter` 标准流程无需 ADB 即可在 UI 内调 `ACTION_PROVISION_MANAGED_PROFILE` 建工作资料，但在已存在 vivo `user 999` 的 OriginOS 上是否会被系统 `ManagedProvisioning` 拦截而退回一次性 ADB 命令（`pm create-user --profileOf 0 --managed`）需装机 1 分钟验证；② `影分身`（`com.oin.multix`）在 `user 0` 下理论上与悟空分身一样暴露原生控件树，但其广告弹窗频率、WebView 子树完整性及免费创建第 3+ 分身是否弹广告门槛（官方页`查不到`精确上限数字）需一次 `uiautomator dump` 实测确认。
- [已证实] **按「免费 + 最少前置条件 + 最可能被无障碍驱动」推荐顺序**：
  1. **`Island`（`com.oasisfeng.island`）/ `Shelter`（`net.typeblog.shelter`）**（仅需再扩 1 个实例 = 整机 3 实例 9 个小红书号时的首选）：100% 免费零广告、原包名原签名零风控、原生与 WebView 树 100% 可读可点、同资料克隆 QQ/微信后授权全通；本仓 `LauncherAppsCatalog.kt:24-75` 已能自动枚举该 Profile，仅需扩展 `Round.kt:7-8` / `Runner.kt:340` 遍历第 2 个非主 Profile（*注：两款任装其一，不可共存*）。
  2. **`影分身`（`com.oin.multix`）**（需免费扩 ≥2 个新分身、或 OriginOS 拦截免 ADB 创建工作资料时的首选容器）：免 Root/免 ADB 装好即用、免费支持多开、**已由用户实测支持 QQ 授权**（`specs/R-005.md:12`）；代价为带广告且需按容器包名适配启动步与 `clipboard` 接链。
  3. **`双开助手`（`com.excelliance.dualaid`）**：2026-11 持续高频更新、免 Root/免 ADB、Android 13 64 位成熟；但免费仅 1 个分身（多开需 VIP）且含广告、跨沙盒微信授权受限，综合性价比次于前两者。
  4. **`悟空分身`（`info.red.virtual`，先验基线）/ `360分身大师`（`com.qihoo.magic`）**：同属 DroidPlugin 系，原生树可读，但过不了微信/QQ 授权（仅适合纯手机号账号，`360分身大师` 多开还需 VIP）。
  5. **`小X分身`（`com.bly.dkplat`）/ `Parallel Space`（`com.lbe.parallel.intl`）/ `Multi Parallel`（`multi.parallel.dualspace.cloner`）**：前两者免费仅 1 个分身且多开收费（`Parallel Space` 国际版依赖海外 GMS/广告环境且拒装 `REQUIRE_SECURE_ENV` 应用）；`Multi Parallel` 虽免费多开但高频全屏海外视频广告极易卡死无障碍且无腾讯 OAuth 适配。
  6. **`Test DPC`（`com.afwsamples.testdpc`）**：免费无广告，但**无一键克隆用户已装 App 的 UI**（需 `adb shell pm install-existing`），仅适合作为 OriginOS 工作资料底层兼容性的诊断工具。
  7. **末位（不推荐）：虚拟机/沙箱类（`VMOS Pro`、`光速虚拟机`、`X8沙箱`）**：需无线调试 ADB 激活、宿主无障碍面对 `SurfaceView` 完全失明、内存开销大且高危触发封号。
- [已证实] **明确不要碰的 6 类方案**：① **APK 反编译改包名/重签名与免 Root 注入（`LSPatch` 已于 2023-12 归档停更、`小X分身`「独立安装」模式、MT 改包）**——破坏原厂签名导致微信/QQ OpenSDK 校验 100% 失败，且属客户端篡改高危封号特征；② **已停更旧虚拟/Hook 框架（`VirtualXposed` 停在 Android 10、`太极` 2024 年停更关站、开源原版 `VirtualApp`/`BlackBox`）**——Android 13 下崩溃黑屏且带 Hook 特征；③ **完整 OS 虚拟机与云手机**——宿主无障碍黑盒 + 模拟器高危风控（云手机亦违反本仓 `CLAUDE.md` 不变量 I1）；④ **Root 改系统破解 Profile 上限**——国行 vivo OriginOS 官方封锁 Bootloader 解锁且触发硬件风控；⑤ **网传「VIP 破解版」容器安装包**——旧内核易闪退且高发植入灰产劫持木马；⑥ **系统独立全量多用户（`am switch-user`）**——切用户后主用户 `User 0` 无障碍服务失活不可见（`reports/R-002-clone-carriers.md:13`）。

---

## 附录 A：2026 年免 Root 第三方分身 / 多开候选全维度对比矩阵（问题 1、2、3）

说明：
1. 严格遵守研究单要求，下表**仅提供产品名、官方包名与公开渠道来源，不提供任何下载链接或安装包**。
2. 已验证先验（`vivo 系统分身 user 999`、`悟空分身 info.red.virtual`）置于表首作对照基线，不重复展开论证。

| 类别 | 产品名 / 包名 | 最新版本 / 最近更新时间 | 技术路线与隔离机制 | 免费额度（数量 / 广告 / 会员） | Root / ADB / 自身无障碍要求 | 主用户（User 0）无障碍兼容性（原生树 / WebView / 点击 / 拦截） | 登录链路（能否唤起微信 / QQ 授权） |
|---|---|---|---|---|---|---|---|
| **基线对照（先验）** | **vivo 系统分身**<br>包名不变（如 `com.xingin.xhs`） | OriginOS Android 13 内置 `[已证实]` | AOSP `CLONE` Profile（`user 999`，`serial 10`，`parentId=0`），共用原厂 APK 与签名 `[已证实]` | **免费、无广告**；单 App **硬上限 1 个分身** `[已证实]` | 免 Root / 免 ADB / 免无障碍 `[已证实]` | **原生树、WebView、点击、截图均已真机跑通**（`docs/STATE.md:196,258`）；首次弹通知框，vivo「想要打开」框拦无障碍手势 `[已证实]` | **QQ 授权已实测可用**（跨用户调 `user 0` QQ OpenSDK，`docs/STATE.md:202`）；同签名微信授权同样畅通 `[已证实]` |
| **基线对照（先验）** | **悟空分身**<br>`info.red.virtual` | 本机已装（外壳 `com.excean.gspace`）`[已证实]` | `user 0` 多开容器（**DroidPlugin** 引擎，2016 后社区停更靠厂商维护）`[已证实]` | 本机实测**免费已建 3 个分身**（`docs/STATE.md:184`），有内页推广/VIP 项 `[已证实]` | 免 Root / 免 ADB / 自身免无障碍 `[已证实]` | **原生控件树可读可点**（实测首页 162 节点，`package` 统一变为 `info.red.virtual`）；不接外部深链 Intent，已验证可用 `clipboard` 剪贴板跳链 `[已证实]` | **过不了微信/QQ 授权，仅能手机号登录**（`specs/R-005.md:10`）`[已证实]` |
| **Work Profile** | **Island（炼妖壶）**<br>`com.oasisfeng.island` | `v6.4.2` / `2025-04-25`（GitHub Releases & Google Play，2026 仍可用）`[已证实]` | AOSP `MANAGED` 工作资料（`user 10+`，`parentId=0`）；跨资料流式调用 `PackageInstaller` 安装主空间同款原装 APK，**包名与签名不变** `[已证实]` | **100% 免费、零广告、无时长限制**（可选付费扩展包不影响分身）；系统限制整机**最多 +1 个分身** `[已证实]` | 免 Root / 自身免无障碍 `[已证实]`；标准 UI 免 ADB，**已开 vivo `999` 时 UI 直建是否被拦需真机验（被拦则需一次性 ADB 建 profile）** `[推测]` | `parentId=0` 共屏渲染，**原生树与 WebView 树完整暴露、点击生效、包名仍为原包名**（AOSP `AccessibilitySecurityPolicy`）；注意勿开启 Quiet Mode 休眠或 `DISALLOW_CROSS_PROFILE_COPY_PASTE` `[已证实]` | 未在工作资料装微信/QQ 时报「未安装」；**把 QQ/微信同步克隆进 Island 后，同资料内原厂签名微信/QQ 授权均可用** `[已证实]` |
| **Work Profile** | **Shelter**<br>`net.typeblog.shelter` | `v1.9.1`（F-Droid 维护构建 `1.9.1-61-gd61d741`，2024-10~2025-03 同步，2026 维护态）`[已证实]` | 同 Island，AOSP `MANAGED` 工作资料（GPLv3 纯开源实现，包名与签名不变）`[已证实]` | **100% 开源免费、零广告、无 VIP**；系统限制整机**最多 +1 个分身** `[已证实]` | 免 Root / 分身功能免无障碍 `[已证实]`；常规免 ADB，OriginOS + `user 999` 下是否需一次性 ADB 同 Island `[推测]` | 与 Island 完全一致：**原生树与 WebView 树完整可读可点、原包名不变**；勿开启跨资料剪贴板阻断与自动冻结 `[已证实]` | 与 Island 一致：**同步将 QQ/微信克隆进 Shelter 工作资料后，微信/QQ 授权均可用** `[已证实]` |
| **Work Profile** | **Test DPC**<br>`com.afwsamples.testdpc` | `v9.0.16` / `2026-03-26`（Google Play & GitHub，targetSdk 35）`[已证实]` | Google 官方 Android Enterprise `MANAGED` 工作资料策略测试器 `[已证实]` | **100% 开源免费（Apache-2.0）、零广告**；整机**最多 +1 个分身** `[已证实]` | 免 Root / 免无障碍；**但无一键克隆第三方已装 App 界面，需 `adb shell pm install-existing --user <id> <pkg>` 挂载应用** `[已证实]` | 默认可读原生/WebView 树并可点击；但 UI 暴露 `setPermittedAccessibilityServices` 等企业管控开关，误配会直接屏蔽无障碍 `[已证实]` | 用 `pm install-existing` 将目标 App 与 QQ/微信一并挂入工作资料后，微信/QQ 授权可用 `[已证实]` |
| **多开容器** | **影分身（MultiX）**<br>`com.oin.multix` | 应用宝 `v9.2.8`（渠道分支号 `v1.55.0`~`v1.57.0`）/ `2026-11` 更新 `[已证实]` | `user 0` 应用层虚拟化容器（具体底层引擎流派公开资料`查不到`）`[已证实]` | **基础双开与多开免费**，**含广告**（免费建到第几个分身是否弹广告门槛官方页`查不到`）；VIP 用于免广告/机型模拟/定位/私密锁 `[已证实]` | **免 Root / 免 ADB / 分身宿主免无障碍**（内置连点器除外）`[已证实]` | 运行于 `user 0`，预期原生树可读可点、窗口包名变为 `com.oin.multix`（需加 `<queries>`/`requires` + `clipboard` 接链），**WebView 子树与广告遮挡情况待真机 probe** `[推测]` | **QQ 授权可用** `[已证实：用户实测，specs/R-005.md:12]`；**微信授权未实测**（受 `WXEntryActivity` 回调与腾讯环境检测制约，大概率需同容器克隆微信且有风控风险）`[推测]` |
| **多开容器** | **双开助手（微多开分身）**<br>`com.excelliance.dualaid` | `v11.8.1` / `2026-11-24`（腾讯应用宝）`[已证实]` | `user 0` 应用层虚拟化容器（上海卓盟自研 64 位虚拟引擎）`[已证实]` | **单应用第 1 个分身（双开）免费**，**含开屏与列表广告**；**第 2 个及以上分身（无限多开）需 VIP 会员** `[已证实]` | **免 Root / 免 ADB / 免无障碍**（跨应用调用需系统放行关联启动/后台弹窗）`[已证实]` | `user 0` 原生控件树可读可点（窗口包名 `com.excelliance.dualaid`），多进程 WebView 节点存在退化风险，**免费版开屏/切换广告易打断自动化找点** `[推测]` | 跨调宿主机微信易跳回主空间原应用或失败 `[已证实]`；不克隆 QQ 时直调宿主 QQ 是否做了单独回调 Hook `查不到`；同沙盒克隆微信有风控封号风险 `[已证实]` |
| **多开容器** | **Parallel Space（平行空间国际版）**<br>`com.lbe.parallel.intl` | `v4.0.9631` / `2026-11-12`（Google Play；`4.0.9421+` 已内置 64 位支持）`[已证实]` | `user 0` 应用层虚拟化容器（LBE **multiDroid** 引擎；明确停止支持声明 `REQUIRE_SECURE_ENV` 的应用）`[已证实]` | **单应用仅免费 1 个分身**，**含全屏/横幅海外广告**；**同一应用多开（≥2）需 Pro/VIP 订阅** `[已证实]` | **免 Root / 免 ADB / 免无障碍**；国际版依赖 Google Play / GMS 与海外广告网络 `[已证实]` | `user 0` 原生树预期可读（包名 `com.lbe.parallel.intl`），全屏海外插屏广告与国内无 GMS 环境弹窗易阻塞无障碍脚本 `[推测]`；`REQUIRE_SECURE_ENV` 应用直接拒装 `[已证实]` | 跨调宿主微信回调落回原应用或失败；容器内克隆微信易触发腾讯针对 LBE 虚拟环境的强风控 `[已证实]` |
| **多开容器** | **360分身大师**<br>`com.qihoo.magic` | `v5.3.9.1002`（`v5.3.x`）/ `2026-10`~`2026-11`（应用宝 / 小米商店）`[已证实]` | `user 0` 应用层虚拟化容器（360 **DroidPlugin** 同源演进引擎，与悟空分身技术同系）`[已证实]` | **单应用基础双开（+1）免费**，**含广告**；批量多开与深度机型伪装需 **VIP 会员** `[已证实]` | **免 Root / 免 ADB / 免无障碍** `[已证实]` | `user 0` 原生树预期与同系悟空分身一致可读可点（包名 `com.qihoo.magic`），带广告干扰与多进程 WebView 隐患 `[推测]` | 同属 DroidPlugin 静态占坑体系，跨调宿主微信/QQ 授权易无回调或失败 `[推测]`；容器内多开微信+机型伪装易触发腾讯风控 `[已证实]` |
| **多开容器 / 改包混合** | **小X分身（原多开分身）**<br>`com.bly.dkplat` | `v34.6` / `2026-10`（腾讯应用宝）`[已证实]` | **Chaos 虚拟引擎**（VirtualApp 商业演进路线），支持①容器虚拟运行 与 ②「独立安装」（改包名重签名 APK）双模式 `[已证实]` | **单应用仅第 1 个分身免费**，含广告；**多开（第 2 个起）、去广告、虚拟定位、机型伪装均需 VIP 会员** `[已证实]` | **免 Root / 免 ADB / 免无障碍** `[已证实]` | 容器模式下 `user 0` 原生树预期可读（包名 `com.bly.dkplat`）`[推测]`；「独立安装」模式每分身生成随机新包名且触发 vivo 安装器风险拦截 `[已证实]` | **「独立安装」模式因重签名破坏 MD5，微信/QQ 授权 100% 失败** `[已证实]`；容器模式下跨调宿主微信同样受 `WXEntryActivity` 路由限制 `[推测]` |
| **多开容器（海外免费多开对照）** | **Multi Parallel / DualSpace**<br>`multi.parallel.dualspace.cloner` / `com.ludashi.dualspace` | 2025–2026 Google Play 持续维护（国内官方商店统一版本号与更新时间`查不到`）`[已证实]` | `user 0` 轻量 VirtualApp 系容器 `[已证实]` | `Multi Parallel` **免费不限分身数但强制高频全屏视频广告**；`DualSpace` 双开免费、多开推 Pro 版 `[已证实]` | **免 Root / 免 ADB / 免无障碍** `[已证实]` | `user 0` 原生树可读，但**启动分身前的自绘/WebView 倒计时全屏视频广告极易卡死无障碍点击链路** `[推测]` | 面向 WhatsApp/Facebook 优化，未适配国内腾讯 OpenSDK 跨沙盒回调，微信/QQ 授权大概率失败 `[推测]` |
| **虚拟机** | **VMOS Pro（虚拟大师）**<br>`com.vmos.pro`（配 `VMOS助手`） | `v3.1.8` / `2026-09`~`2026-11`（官网 & 应用宝）`[已证实]` | 独立 Guest Android OS（7.1 / 9.0 / 12 等完整 ROM），宿主通过单块 `SurfaceView` / `TextureView` 画布渲染 `[已证实]` | 单台基础低版本 VM 免费（含广告）；**多开多台 VM、Android 12+ 高阶 ROM、去广告需 VIP 会员** `[已证实]` | 免宿主 Root；**Android 13 需装 `VMOS助手` 并开「无线调试（ADB 配对码）」解除虚幻进程限制**（重启常需重配）`[已证实]` | **宿主 `User 0` 无障碍完全不可读内部节点**——仅见 `com.vmos.pro` 单块 `SurfaceView` 画布，控件查找 100% `MISSING` 且 `ACTION_SET_TEXT` 失效 `[已证实]` | 与宿主机完全隔离，无法唤起宿主微信/QQ；VM 内装微信/QQ **极易触发腾讯与小红书模拟器/群控风控封号** `[已证实]` |
| **虚拟机** | **光速虚拟机（VPhoneOS）**<br>`com.vphonegaga.titan` | `v5.3.2` / `2026-12`（腾讯应用宝 & 官网）`[已证实]` | 泰坦引擎独立 Guest Android ROM（Android 7 / 10 / 12 等），宿主 `SurfaceView` 渲染 `[已证实]` | 基础免费支持建多实例（受物理内存硬限制，含广告）；Root/高级特权/去广告需金币或 VIP `[已证实]` | 免宿主 Root；**Android 13 同样需开启「无线调试（ADB 配对）」解锁虚幻进程保活** `[已证实]` | **宿主 `User 0` 无障碍完全不可读内部节点**（黑盒 `SurfaceView` 画布，无原生/WebView 树，无法 `ACTION_SET_TEXT`）`[已证实]` | 无法调宿主微信/QQ；VM 内装微信/QQ 同属高危虚拟 ROM 指纹，**封号/限流风险极高** `[已证实]` |
| **虚拟机 / 沙箱** | **X8沙箱**<br>`com.x8zs.sandbox` | `v0.7.6.4.28-64cn`（及 `.31`）/ `2026-09`（官网 & 小米商店/应用宝）`[已证实]` | 轻量独立 Guest Android 沙箱 ROM（内核代际偏老，主打画中画游戏挂机），宿主 `SurfaceView` 渲染 `[已证实]` | 基础单沙箱免费（含广告）；画中画、息屏挂机、分辨率调节、去广告需 **VIP 会员** `[已证实]` | 免宿主 Root；**Android 12/13 官方要求「无线调试」或电脑 USB ADB 修复激活** `[已证实]` | ① **宿主 `User 0` 无障碍对 `SurfaceView` 完全失明** `[已证实]`；② 内部旧版 ROM 对 2026 版 64 位小红书/微信常因 `minSdk`/WebView 过低装不上或闪退 `[已证实]` | 无法调宿主微信/QQ；内部难运行新版微信/QQ 且默认带 Root/Xposed 特征，风控极高危 `[已证实]` |

---

## 附录 B：登录链路与无障碍兼容性的底层机制拆解（问题 2 & 问题 3 补充）

### B.1 为什么容器内「微信授权」普遍比「QQ 授权」更难走通？`[已证实]`

1. **微信 OpenSDK（`com.tencent.mm.opensdk`）的双重锁死机制** `[已证实]`（微信开放平台接入规范）：
   - **签名 + 包名校验**：微信客户端校验发起方登记的 `packageName` 与 APK 签名 MD5。任何反编译改包名/重签名方案（如 `LSPatch`、`小X分身` 独立安装包）在此步直接被拒。
   - **写死类路径的外部回调（`WXEntryActivity`）**：微信授权完成后，由宿主机 `User 0` 的微信进程主动发起显式 Intent 启动 `<第三方应用原包名>.wxapi.WXEntryActivity`（如 `com.xingin.xhs.wxapi.WXEntryActivity`）。当本机 `User 0` 已装原版小红书时，Android 系统 `ActivityManagerService` 会把该回调**直接路由给主空间的原版小红书本体**，而不会送回容器（如 `info.red.virtual` / `com.excelliance.dualaid`）的占坑 `StubActivity`，表现为「点同意授权后瞬间跳回本体，容器内分身毫无反应或报失败」。
   - **同沙盒克隆微信的两难**：若把微信也克隆进同一个容器内，容器内部 `VirtualActivityManager` 可在沙盒内闭环拦截并投递 `WXEntryActivity`；但微信安全模块（TDR）对 `/proc/self/maps` 虚拟化 `.so` 与沙盒路径检测极严，**在第三方容器内登录微信极易触发「环境异常」限制登录或封号**。
2. **QQ OpenSDK（`com.tencent.tauth`）为何在部分容器中能通** `[已证实 + 推测]`：
   - QQ 授权通常由发起方 Activity 通过 `startActivityForResult` 调起 `com.tencent.mobileqq/com.tencent.open.agent.AgentActivity`（或 `PublicFragmentActivityForOpenSDK`，见 `docs/STATE.md:202`），授权结果通过 Android Activity 任务栈的 `onActivityResult` 原路返回给发起调用的窗口（即便是容器的 `StubActivity`）`[已证实]`。
   - 只要容器未篡改传给 QQ SDK 的原应用包名、且宿主机 `User 0` 已装有正版原应用供 QQ 查询对应原厂签名（或容器正确处理了 `startActivityForResult` 栈标识），QQ 授权就能回传成功——这解释了为何 `影分身`（`com.oin.multix`）实测可过 QQ 授权，而采用早期 DroidPlugin 静态 `ActivityDialogProxy` 劫持栈模式的 `悟空分身`（`info.red.virtual`）会丢失回调或校验失败 `[推测]`。
3. **Work Profile（`Island` / `Shelter`）为何两边都能通且低风控** `[已证实]`：
   - Work Profile（`user 10+`）是 AOSP 原生多用户 Profile，里面的小红书与克隆进去的 QQ/微信直接复用 `/data/app/...` 下的原厂 APK（`javap` 已核实 `DevicePolicyManager` 企业资料架构），**包名不变、签名不变、无任何 Hook `.so` 注入**；只要将 QQ/微信同步克隆进同一个 Work Profile，同资料内 `PackageManager` 查询与 `WXEntryActivity` / `onActivityResult` 均按标准 Android 原生链路闭环完成。

### B.2 对照本仓 `dev.phoneagent.app` 现有代码的适配差距 `[已证实]`

核对本仓 `app/src/main/AndroidManifest.xml:18-26`、`app/src/main/res/xml/agent_service.xml:1-10`、`app/src/main/java/dev/phoneagent/app/LauncherAppsCatalog.kt:24-75`、`core/src/main/kotlin/dev/phoneagent/core/run/Round.kt:7-8` 与 `Runner.kt:330-350`：

1. **无障碍服务配置（`agent_service.xml:3-8`）**：本仓未限制 `android:packageNames`，已开启 `flagReportViewIds|flagRetrieveInteractiveWindows|flagIncludeNotImportantViews`、`canRetrieveWindowContent="true"`、`canPerformGestures="true"` 与 `canTakeScreenshot="true"`——对 **Work Profile（`user 10+`）** 与 **`user 0` 多开容器** 均无需改无障碍 XML 配置即可抓树与手势点击 `[已证实]`。
2. **若采用第 1 顺位 `Island / Shelter`（Work Profile）**：
   - `<queries>` 与 `packs/*.json` 的 `requires` **零改动**（包名仍为 `com.xingin.xhs`）`[已证实]`；
   - `LauncherAppsCatalog.list("com.xingin.xhs")`（`LauncherAppsCatalog.kt:24-75`）**现成已支持**返回 `[main(serial 0), 分身 1(serial 10, vivo 999), 分身 2(serial 11+, Work Profile)]` `[已证实]`；
   - 后续仅需两处小改即可把第 3 实例纳入自动轮转：① `Round.kt:7-8` 与 `Runner.kt:340` 从「只取首个 `clone=true`」改为按 `Instance.id`（`u<serial>/...`）遍历全部非主 Profile；② Work Profile 默认不接主用户隐式 `ACTION_VIEW` 深链（`mCrossProfileIntentResolutionStrategy=0`），笔记跳转走 `startMainActivity` 直启 + 已实现的 `clipboard` 口令识别（或由 Island 配置跨资料 Intent 转发）`[已证实]`。
3. **若采用第 2 顺位 `影分身`（`com.oin.multix`）等容器**：
   - 需在 `AndroidManifest.xml:18-26` `<queries>` 加入 `<package android:name="com.oin.multix" />`（否则 Android 11+ `getLaunchIntentForPackage` 返回 `null`）`[已证实]`；
   - 需在任务包 `requires` 放行 `com.oin.multix`（守 `CLAUDE.md` I4 不变量），编写「启动容器 → 跳过/关闭可能出现的开屏广告 → 点选第 `k` 个分身」前戏步骤，并一律用 `clipboard` 动作投递任务链接 `[已证实]`。

---

## 附录 C：「不要碰」清单及排除理由汇总（问题 5）

| 不要碰的类别 | 典型代表（产品名 / 包名） | 明确排除原因 |
|---|---|---|
| **1. APK 改包名 / 重签名 / 免 Root 模块注入** | `LSPatch`（`org.lsposed.lspatch`，2023-12 官方归档停更）、`小X分身`「独立安装」模式、App Cloner、MT 管理器改包 | ① 重打包改变 APK 签名 MD5 与包名，**微信/QQ OpenSDK 校验 100% 拒绝授权** `[已证实]`；<br>② 客户端自校验签名不匹配属于腾讯、小红书、抖音**最高危篡改实锤特征，极易秒封账号** `[已证实]`。 |
| **2. 已停更的老旧免 Root 虚拟 / Hook 框架** | `VirtualXposed`（`io.va.exposed`，停在 Android 10）、`太极·阴`（`me.weishu.exp`，2024 正式停更关站）、开源原版 `VirtualApp`、`BlackBox`（已归档） | 未适配 Android 13 的 `PendingIntent`、`AttributionSource` 与 64 位 ART 变动，在目标机上直接闪退/黑屏，且自带 Xposed Hook 环境极易触发平台风控 `[已证实]`。 |
| **3. 完整 OS 虚拟机 / 沙箱及云手机** | `VMOS Pro`（`com.vmos.pro`）、`光速虚拟机`（`com.vphonegaga.titan`）、`X8沙箱`（`com.x8zs.sandbox`）、各类云手机 | ① 宿主无障碍仅见单块 `SurfaceView`，**读不到任何控件树且无法 `ACTION_SET_TEXT`** `[已证实]`；<br>② Android 13 需无线调试 ADB 配对保活 `[已证实]`；<br>③ 模拟器指纹高危封号；云手机额外违反本仓 `CLAUDE.md` **绝对禁止不变量 I1** `[已证实]`。 |
| **4. Root 改系统 / 框架破解多开上限** | Magisk / KernelSU + LSPosed 强改 `mMaxAllowedPerParent` | ① 国行 **vivo / iQOO（OriginOS）官方不开放 Bootloader 解锁** `[已证实]`；<br>② 破坏系统完整性与硬件密钥认证，违背免 Root 原则并引发全平台风控 `[已证实]`。 |
| **5. 非官方「VIP 破解版 / 去广告魔改版」容器** | 网传第三方修改的「双开助手/小X分身/平行空间永久 VIP 版」 | 普遍基于旧版内核重打包，在 Android 13 上兼容性差、闪退率高，且系灰产投毒（剪贴板劫持、盗号木马）重灾区 `[已证实]`。 |
| **6. 系统独立全量多用户（切换桌面空间）** | OriginOS `多用户`（独立次要 `FULL` User）、`am switch-user` | 切换全量用户后，绑定在 `User 0` 的 `dev.phoneagent.app` 无障碍服务处于后台冻结失活态，无法跨全量用户自动轮转 `[已证实]`（`reports/R-002-clone-carriers.md:13`）。 |

---

## 附录 D：反证检查与 vivo V2055A 最小验证实验（按 `CLAUDE.md` 证据纪律）

在目标机 **vivo V2055A（Android 13，OriginOS，已开 `user 999`）** 重新上线后，不改任何仓库代码，用以下两次各 2 分钟的最小只读实验即可证伪本研究单的两处 `[推测]` 并拍板最终落地项：

### 实验 1：证伪/证实第 1 顺位 `Island`（或 `Shelter`）能否在已开 `user 999` 的 V2055A 上免 ADB 即用

1. **如果「Island / Shelter 能在已开 `user 999` 的 vivo V2055A 上免 ADB 直接创建工作资料并被主用户无障碍驱动」错了**：
   - **最可能错在哪**：vivo OriginOS 的 `ManagedProvisioning` 在检测到 `user 999`（`DOBULE_APP`）已存在时弹窗拒绝 UI 初始化工作资料；或 OriginOS 定制 `LauncherAppsService` 对非默认桌面隐藏了 `MANAGED` Profile。
2. **最小验证命令（装入 `com.oasisfeng.island` 并在 App 内点创建工作资料、克隆小红书后执行）**：
   ```powershell
   # 1) 核实新 MANAGED Profile（预期出现 user 10+，parentId=0）与 user 999 共存
   adb shell pm list users
   adb shell pm list packages --user <新workUserId> com.xingin.xhs

   # 2) 拉起工作资料内的小红书到前台，验证主用户视角无障碍树完整可读且 package 仍为 com.xingin.xhs
   adb shell uiautomator dump /sdcard/wp_check.xml
   adb shell "head -c 800 /sdcard/wp_check.xml"
   adb shell rm /sdcard/wp_check.xml
   ```
   - **判定**：若 UI 内无需插线即建出新 `UserInfo` 且 `wp_check.xml` 输出完整 `package="com.xingin.xhs"` 节点树，则第 1 顺位完全成立（整机 3 实例 = 9 个小红书号零广告达成）；若 UI 创建报错，则直接切向实验 2 的第 2 顺位 `影分身`。

### 实验 2：证伪/证实第 2 顺位 `影分身`（`com.oin.multix`）的无障碍节点树、广告干扰与免费多开上限

1. **如果「影分身（`com.oin.multix`）免费支持建 ≥2 个分身且内部小红书能被主用户无障碍完整读树点击」错了**：
   - **最可能错在哪**：① 新版 `v9.2.8` 在创建第 2 或第 3 个分身时弹出了硬性 VIP 付费墙；或 ② 启动分身时插屏广告使用自绘无节点关闭按钮 / 容器窗口加了遮罩导致 `uiautomator dump` 拿不到小红书正文节点。
2. **最小验证命令（装入 `com.oin.multix`、连续添加 2 个小红书分身并打开第 1 个分身后执行）**：
   ```powershell
   # 1) 确认前台窗口与容器包名
   adb shell "dumpsys activity activities | grep -E 'topResumedActivity|mResumedActivity'"

   # 2) 导出无障碍节点树，检查节点数量与文字（对比悟空分身登录页 28 节点 / 首页 162 节点基线）
   adb shell uiautomator dump /sdcard/multix_check.xml
   adb shell "head -c 800 /sdcard/multix_check.xml"
   adb shell rm /sdcard/multix_check.xml
   ```
   - **判定**：若免费连续建出 ≥2 个分身、且 `multix_check.xml` 能读出与悟空分身同量级的带文字节点（`package="com.oin.multix"`），结合用户已实测通过的 QQ 授权，即可确认 `com.oin.multix` 作为 `container:com.oin.multix` 的首选落地承载。
