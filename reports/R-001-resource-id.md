# 研究卡 R-001：为什么系统分身里的小红书 `resource-id` 变成 `obfuscated`

## 结论

- [已证实] `0_resource_name_obfuscated` 是 Google 编译工具 AAPT2 资源名折叠的硬编码占位符（AOSP `frameworks/base/tools/aapt2/optimize/Obfuscator.h` 中 `kObfuscatedResourceName`），并非 vivo 或 Android 无障碍运行时的跨用户脱敏字符串。
- [已证实] `uiautomator dump` 的 `resource-id` 由目标应用进程内 `View.onInitializeAccessibilityNodeInfoInternal` 调用本进程 `mResources.getResourceName(mID)` 生成（AOSP `frameworks/base/core/java/android/view/View.java`），说明 `u999` 小红书进程当前挂载的 `resources.arsc` 键值池确实已被 AAPT2 折叠。
- [已证实] AOSP 多用户分身（`InstallPackageHelper.installExistingPackageAsUser`）下同一包名全局共用单一 `PackageSetting` 与 `codePath`（同一份 APK 与签名），仅隔离 `/data/user/<userId>/` 数据目录；仓库记录 `u999` 分身仍为 `com.xingin.xhs` 且能通过校验调用方签名的 QQ OpenSDK 授权唤起（`docs/STATE.md:202`）。
- [推测] vivo「应用分身」不会重打包/重签名并把 `resources.arsc` 改写成 `0_resource_name_obfuscated`：手机 ROM 不含 AAPT2 编译期折叠流水线，且改写 `resources.arsc` 会破坏 APK Signature Scheme v2/v3 全包签名校验。
- [已证实] 仓库中本体读到 `profile_new_page_avatar_card_nickname` 采自 `2026-11-20`（`tools/probe/out/20261120-xhs/me.xml`），本体末次跑通记录在 `2026-12-04`（`docs/STATE.md:133`），而分身创建与混淆观测在 `2026-12-06/07`（`docs/STATE.md:202,208`），当前设备离线，尚无同一时刻双端对拍记录。
- [推测] 本体与分身观测差异最可能源于：① 12-04 至 12-06 期间小红书升级到了开启 AGP/AAPT2 资源名折叠的新版本（此时同刻 dump 本体也会变成 `0_resource_name_obfuscated`）；或 ② 两用户虽共用同一 `base.apk`，但在各自 `/data/user/0` 与 `/data/user/999` 私有目录下挂载了不同的动态插件/热更新资源包（`AssetManager.addAssetPath` / `ResourcesLoader`）。
- [推测] vivo 闭源 PMS 是否为 `user 999` 保留了独立版本的 APK/Split 路径或 RRO Overlay 目前**不确定**，在真机在线时用 `pm path --user 0/999`、`apksigner` 与 `aapt2 dump resources` 可一次性证伪。

---

## 一、三层事实拆解（观测 → 配置 → 机制）

1. **观测层**
   - 分身实例（`user 999`）：`2026-12-07` 实测 `uiautomator dump` 导出的节点 `resource-id` 全部为 `com.xingin.xhs:id/0_resource_name_obfuscated`（用户背景说明、`docs/STATE.md:208`）。
   - 本体实例（`user 0`）：`2026-11-20` 采样含 `com.xingin.xhs:id/profile_new_page_avatar_card_nickname` 等明文 id（`tools/probe/out/20261120-xhs/me.xml`），`2026-12-03/04` 按该 id 跑通 `xhs-task`（`docs/STATE.md:99,133`）。
   - **当前空白（不确定）**：撰写本报告时 `adb devices` 无在线设备，无法直接读取当前手机上 `user 0` 与 `user 999` 的实时 `dumpsys package`、`pm path` 及同一时刻的本体 `uiautomator dump`。

2. **配置层（AGP / AAPT2 构建开关）**
   - AGP 4.2+ 提供 `android.enableResourceOptimizations=true`（现代 AGP Release 构建默认开启），底层向 AAPT2 传递 `--collapse-resource-names`（或经 `aapt2 optimize --collapse-resource-names` / `bundletool` 处理）。
   - 开启后，AAPT2 将 `resources.arsc` 的 key string pool 中未列入白名单的资源条目名统一折叠指向同一个字符串常量 `"0_resource_name_obfuscated"`。业务代码和二进制布局 XML 通过 32 位整型 ID（`0x7fTTEEEE`）引用控件，因此 App 自身运行不受影响，但所有按 `Resources.getResourceName(int)` 反查名称的调用都会返回 `包名:类型/0_resource_name_obfuscated`。
   - 对比其他混淆器：微信开源的 **AndResGuard** 会把资源条目名重命名为 `a`、`b`、`aa` 等短字母（如 `com.xingin.xhs:id/a`），**不会**生成 `0_resource_name_obfuscated`。出现该精确字面量即可锁定产物经过了 **AAPT2 `Obfuscator`** 处理。

3. **机制层（无障碍序列化链路 + vivo 多用户分身）**
   - **无障碍 `resource-id` 在哪一端解析**：在**目标 App 自身进程**内解析，而非 `uiautomator` 端跨用户反查。AOSP `View.onInitializeAccessibilityNodeInfoInternal` 调用本进程 `mResources.getResourceName(mID)` 拼出完整字符串写入 `AccessibilityNodeInfo.setViewIdResourceName`，经 Binder 传给 `UiAutomation` 后由 `AccessibilityNodeInfoDumper` 原样输出到 XML `resource-id` 属性。若跨用户权限或 `FLAG_REPORT_VIEW_IDS` 被拦截，返回值会是 `null`（XML 中 `resource-id=""`），不会变成 `com.xingin.xhs:id/0_resource_name_obfuscated`。
   - **vivo 系统分身安装机制**：vivo「应用分身」（`com.vivo.doubleinstance`）基于 Android 多用户 `user 999`，底层等价于 `PackageManagerService` 的 `installExistingPackageAsUser(pkg, 999)`（命令行对应 `cmd package install-existing --user 999`）。标准 PMS 对同一包名只维护一份全局 `PackageSetting`（同一个 `/data/app/~~.../com.xingin.xhs-.../base.apk` 与同一套签名证书），`User 0` 与 `User 999` 仅在 `PackageUserState`（安装标记、`overlayPaths`）和私有数据目录（`/data/user/0/...` vs `/data/user/999/...`）上隔离。

---

## 二、明确区分「vivo 机制」与「Android 资源混淆 / AGP 配置」

| 维度 | 假说 1：vivo 应用分身机制导致 | 假说 2：Android 资源混淆 / AGP 配置（含应用热更/版本更新）导致 |
|---|---|---|
| **核心命题** | vivo 创建 `user 999` 分身时重打包/重签名 APK、改写 `resources.arsc`，或为 `user 999` 单独安装了另一份 APK / Overlay | 小红书自身构建管线开启了 AGP/AAPT2 `--collapse-resource-names`；双端差异来自**采样时间差（期间 App 升级）**或**按用户隔离的动态热更/插件包** |
| **字符串吻合度** | **不相符**。ROM 系统服务运行在手机端，不携带编译期 `aapt2 optimize` 工具；若厂商仅做资源剥离或跨用户屏蔽，无理由写入 Google AAPT2 专有常量 `0_resource_name_obfuscated` | **完全吻合** `[已证实]`。`0_resource_name_obfuscated` 逐字匹配 AOSP `tools/aapt2/optimize/Obfuscator.h` 的 `kObfuscatedResourceName` |
| **签名与外部 SDK 兼容性** | 重改 `resources.arsc` 会立即破坏 APK Signature Scheme v2/v3 全包哈希；重签名则会导致校验调用方证书指纹的第三方 SDK（如微信/QQ OpenSDK）鉴权失败，但实测分身可正常唤起 QQ OpenSDK 授权列表（`docs/STATE.md:202`） | 原厂构建产物使用小红书官方私钥签名，v2/v3 签名完整，QQ OpenSDK 校验自然通过 |
| **解释“本体正常、分身混淆”的条件** | 仅当 vivo 深度魔改了 PMS，允许同一包名在 `user 0` 与 `user 999` 指向不同 `codePath` / Split APK（违反 AOSP 单一 `PackageSetting` 模型，真机未验前标为**不确定**） | ① **时间差**：12-04 后小红书更新了折叠资源名的新版 APK，两个用户共享新版，只是尚未同刻复测本体；或 ② **用户数据目录隔离**：`base.apk` 相同，但 `/data/user/0` 与 `/data/user/999` 下动态加载的插件/Tinker 补丁 `.apk`/`.arsc` 不同 |

---

## 三、可验证的判断方法（非 Root 真机 + 本机 SDK 可直接执行）

设备连接 ADB 后，按以下 4 步顺序执行即可给出确定性裁决（本机 `aapt2` 与 `apksigner` 位于 `C:\Users\R_Crusoe\AppData\Local\Android\Sdk\build-tools\36.0.0\`）：

### 步骤 1：同一时刻对拍本体与分身的 `uiautomator dump`（排除版本更新时间差）

1. 手动或用 `am start --user 0` 打开**本体**小红书「我」页，执行：
   ```powershell
   adb shell uiautomator dump /sdcard/u0.xml
   adb shell "grep -oE 'com\.xingin\.xhs:id/[A-Za-z0-9_]+' /sdcard/u0.xml | head -n 20"
   ```
2. 打开**分身**（Ⅱ·小红书）「我」页，执行：
   ```powershell
   adb shell uiautomator dump /sdcard/u999.xml
   adb shell "grep -oE 'com\.xingin\.xhs:id/[A-Za-z0-9_]+' /sdcard/u999.xml | head -n 20"
   ```
- **判据 1**：若 `u0.xml` 此时**也全是** `com.xingin.xhs:id/0_resource_name_obfuscated`，则证明与 vivo 分身无关，纯粹是小红书在 12-04 至 12-06 之间更新了开启 AAPT2 资源名折叠的新版 APK。若同刻 `u0.xml` 仍为明文 id、`u999.xml` 为 `0_resource_name_obfuscated`，继续步骤 2。

### 步骤 2：核对双用户 APK 路径、版本号与 RRO 覆盖层（区分“同一份 APK”与“不同 APK / Overlay”）

```powershell
adb shell pm path --user 0 com.xingin.xhs
adb shell pm path --user 999 com.xingin.xhs
adb shell dumpsys package com.xingin.xhs | Select-String -Pattern "versionName|versionCode|codePath|resourcePath|lastUpdateTime|User 0:|User 999:|overlayPaths|signatures" -Context 0,3
adb shell cmd overlay list --user 0 | Select-String "xingin|vivo"
adb shell cmd overlay list --user 999 | Select-String "xingin|vivo"
```
- **判据 2a**：对比两条 `pm path` 输出的全部路径（含 `base.apk` 和所有 `split_*.apk`）。若路径字符串逐字相同，说明 `user 0` 与 `user 999` 挂载的是**磁盘上同一份安装包**；若路径不同，分别 `adb pull` 两份路径到电脑比对 `Get-FileHash -Algorithm SHA256`，即可确认分身是否加载了另一份（不同版本/不同渠道）APK。
- **判据 2b**：查看 `dumpsys package` 中 `User 0:` 与 `User 999:` 下是否存在差异化的 `overlayPaths`，或 `cmd overlay list --user 999` 是否多出针对 `com.xingin.xhs` 的已启用（`[x]`）RRO 包。

### 步骤 3：拉取 APK 校验原厂签名与 `resources.arsc` 静态资源表（验证 `resources.arsc` 是否被改写）

取步骤 2 查出的 `base.apk`（及任何 split APK）路径拉回本机临时目录（验完即删，不入库）：

```powershell
# 将 <device_apk_path> 替换为 pm path 输出的实际路径
adb pull <device_apk_path> "$env:TEMP\xhs_base.apk"
Get-FileHash -Algorithm SHA256 "$env:TEMP\xhs_base.apk"

# 1) 校验 APK v2/v3 全包签名完整性与签名证书归属
& "C:\Users\R_Crusoe\AppData\Local\Android\Sdk\build-tools\36.0.0\apksigner.bat" verify -v --print-certs "$env:TEMP\xhs_base.apk"

# 2) 直接检查静态 resources.arsc 中是否存在 AAPT2 折叠占位符或明文 id
& "C:\Users\R_Crusoe\AppData\Local\Android\Sdk\build-tools\36.0.0\aapt2.exe" dump resources "$env:TEMP\xhs_base.apk" | Select-String -Pattern "0_resource_name_obfuscated|profile_new_page_avatar_card_nickname|changeAccountLayout" | Select-Object -First 30
```
- **判据 3a（vivo 是否重打包/改写 `resources.arsc`）**：若 `apksigner verify` 输出 `Verified using v2/v3 scheme: true` 且证书 Subject/SHA-256 为小红书官方签名，则 **100% 排除** vivo 重打包或改写 `resources.arsc`（v2/v3 签名保护整个 APK 字节流，无官方私钥改写任一字节都会导致验签失败）。
- **判据 3b（混淆发生在编译期还是运行期）**：
  - 若 `aapt2 dump resources` 直接输出大量 `id/0_resource_name_obfuscated` 且搜不到 `profile_new_page_avatar_card_nickname`：**证实**混淆来自小红书官方 APK 编译期 AGP/AAPT2 配置。
  - 若 `aapt2 dump resources` 中**能搜到**明文 `profile_new_page_avatar_card_nickname` 且**没有** `0_resource_name_obfuscated`：说明静态 `base.apk` 未折叠，分身进程里的折叠资源表来自运行期动态挂载（见步骤 4）。

### 步骤 4：定位按用户隔离的运行时热更新 / 插件资源（仅当同刻双端表现相反且共享同一 `base.apk` 时）

非 Root 设备上第三方 Release 包不可 `run-as` 读取 `/data/user/999/com.xingin.xhs` 或 `/proc/<pid>/maps`，可通过以下无损/低损观测定位是否为私有目录动态下发产物：
1. 查看存储占用差异：`adb shell dumpsys package com.xingin.xhs` 或系统设置对比本体与分身的应用数据体积，以及检查外部私有目录 `adb shell ls -la /sdcard/Android/data/com.xingin.xhs/`（及 `--user 999` 对应挂载视图 `/storage/emulated/999/Android/data/com.xingin.xhs/`）。
2. 若允许重置分身登录态做终极验证：开启飞行模式断网后执行 `adb shell pm clear --user 999 com.xingin.xhs`（**注意：会清空分身已登录账号**），在断网状态下首次冷启动分身立即 `uiautomator dump`——若断网冷启动恢复与 `base.apk` 静态表一致、联网后才变成不一致，即可实锤是应用按用户目录拉取的热更新/插件包（或 AB 配置）差异。

---

## 四、反证检查

- **如果“并非 vivo 重写 `resources.arsc`，而是小红书自身 AAPT2 编译期折叠（叠加版本更新时间差或用户目录热更包差异）”这一判断错了**：
  - 最可能错在 vivo 对 `user 999` 做了非 AOSP 标准的独立拆包/重签名安装，或者挂载了特殊系统级资源转换层。
  - **一键证伪命令**：执行步骤 2 的 `adb shell pm path --user 0 com.xingin.xhs` 与 `adb shell pm path --user 999 com.xingin.xhs` 并对拉取的 APK 跑步骤 3 的 `apksigner.bat verify --print-certs`；只要看到两用户 APK 签名证书非小红书原厂证书，或两份 `pm path` 指向 vivo 私有目录下的重打包产物，即可直接推翻上述推测。
