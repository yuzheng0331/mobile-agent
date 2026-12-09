# E-001 第三方分身方案试跑（5 分钟一档，四项闸门）

## 目的

在 **vivo V2055A / Android 13 / OriginOS**（已开系统分身 user 999）上，找出**免 root、免费、能被无障碍驱动**的第三方分身方案，
用来把小红书账号数从 6（本体 3 + 系统分身 3）继续扩。

依据：`reports/R-005-cloners.md`（研究单 R-005）。

## 候选与顺序

| 顺序 | 方案 | 包名 | 为什么先试它 |
|---|---|---|---|
| E1 | **Shelter / Island**（工作资料） | `net.typeblog.shelter` / `com.oasisfeng.island` | 免费无广告、包名与原签名不变、无障碍对 user 0 可见、QQ/微信克隆进去后 OAuth 通 |
| E2 | **影分身** | `com.oin.multix` | 免 root/免 adb，用户已实测 QQ 授权可用 |
| E3 | 悟空分身（已有） | `info.red.virtual` | 只能手机号登录，作最后手段 |

**排除**（研究单已证）：虚拟机/沙箱（宿主只看到 `SurfaceView`，节点不可读）、改包重签名与注入框架（破坏签名 → OAuth 必败）。

## 四项闸门（任一不过即放弃该方案）

| # | 闸门 | 怎么测 | 判据 |
|---|---|---|---|
| 1 | **能建出第 2 个实例** | 装好后按 App 自己的引导建资料/分身；记录耗时与是否需要 ADB/root | ≤3 分钟、**不需要 root**；需要 ADB 才建得出来 → 记为"需配对"，仍可继续但降优先级 |
| 2 | **前台包名正常** | 在该实例里启动小红书，`adb shell dumpsys activity activities \| grep topResumedActivity` | 看到 `com.xingin.xhs`，或容器包名（`info.red.virtual` 这类）；**只有一块 SurfaceView** → 放弃 |
| 3 | **节点可读可点** | `adb shell uiautomator dump` → 统计节点数与文字数；再点一个真实按钮看是否有反应 | 节点数 **≥30** 且含文字；能点动；否则放弃 |
| 4 | **登录链路** | 该实例里小红书 → 登录 → 选 QQ/微信 | 能唤起授权 → 该方案可挂真实号；只能手机号 → 记为"仅手机号号源" |

## 每条实验的记录模板

```
方案：            （名字 / 包名 / 版本）
安装：            （来源、耗时、是否需要 ADB）
免费额度：        （可开几个、有无广告）
闸门1 建实例：    通过 / 需ADB / 失败（原因）
闸门2 前台包名：  com.xxx（是否容器）
闸门3 节点：      N 个节点 / M 条文字；点击：生效 / 无效
闸门4 登录：      QQ 通 / 微信通 / 仅手机号
结论：            可用（可挂几个号）/ 仅手机号 / 不可用（原因）
对任务包的影响：   requires 要放行什么、入口 activity、是否要剪贴板传链接
```

## 具体步骤

### E1 Shelter（工作资料）

1. 安装：`adb install -r shelter.apk`（F-Droid 版本）；打开 → 按引导创建"工作资料"。
2. 记录闸门 1（是否被 OriginOS 拦、是否要 ADB）。
3. 在工作资料里安装小红书（Shelter 内"从主资料克隆"）；再克隆 QQ（OAuth 用）。
4. 闸门 2：用我们的 App 打开实例目录（`LauncherApps`）看是否出现新的 profile；或直接 `dumpsys activity`。
5. 闸门 3：
   ```bash
   adb shell uiautomator dump /sdcard/w.xml && adb pull /sdcard/w.xml
   # 统计 node 数与含 text 的节点数
   adb shell input tap X Y   # 点一个已知按钮，看界面是否变化
   ```
6. 闸门 4：工作资料内小红书 → 登录 → QQ；看是否唤起 QQ 授权。

### E2 影分身（com.oin.multix）

1. 安装并「添加应用 → 小红书」。
2. 重复闸门 2/3/4。
3. 额外记录：启动时是否有开屏广告遮挡（有则记录"每次启动需等 N 秒/需点跳过"）。

### 结论如何落

- 通过 E1 或 E2 → 在 `docs/STATE.md` 记一条，并在 `docs/ARCHITECTURE.md` §3.5 的 `container` 类里补上该方案的实例形式（包名/入口）。
- 只过闸门 2/3 但登录只能手机号 → 记为"仅手机号号源"，由用户决定是否买号。
- 全不过 → 账号规模停在 6（本体 3 + 系统分身 3），后续扩号只能走买号或第二台设备。

## 判据来源

- 闸门 3 的阈值（≥30 节点）来自实测：system clone 里小红书首页 61–152 节点；悟空容器 162 节点；
  而虚拟机/沙箱只有 1 个 `SurfaceView` 节点 → 阈值取 30 足以区分。
- 闸门 2 的"只有 SurfaceView"判据同样来自研究单 R-005 与悟空/虚拟机实测。

---

## 结果：E2 影分身（com.oin.multix）

```
方案：            影分身 / com.oin.multix / 已安装（用户提供）
安装：            已装；免费版，PRO 页有「继续使用」入口
免费额度：        「分身数量不限」是 PRO 权益 → 免费版分身数量有限（未测到具体上限）
闸门1 建实例：    通过（小红书已在列表里，点击即启动；无需 root/adb）
闸门2 前台包名：  通过 —— com.oin.multix（容器），不是 SurfaceView
闸门3 节点：      通过 —— 登录页 28 个节点、文字可读；点击「其他登录方式」生效（弹出 手机号/QQ/微博）
闸门4 登录：      通过 —— 点 QQ 登录后跳到宿主 com.tencent.mobileqq 的授权页，账号 155.03 可选
结论：            可用（可挂真实 QQ 号）
代价：            启动分身时先播 2 段字节广告（约 20–30 秒），需先关广告再操作
对任务包的影响：  requires 要放行 com.oin.multix；入口是容器内的 App 图标；
                  任务包需要「关广告」预处理（点右下关闭 或 等候广告结束）
```

真机证据：`tools/probe/out/multix-home.png`（PRO 页）、`multix-list.png`（列表）、`multix-xhs.png`（分身内小红书）、`multix-qq-auth2.png`（QQ 授权页）。

### 闸门 5（补充）：跳链接

| 方式 | 结果 | 依据 |
|---|---|---|
| 系统深链 `VIEW xhsdiscover://…` | ❌ | `cmd package query-activities` 只列出 `com.xingin.xhs`；强行 `-p com.oin.multix` → `unable to resolve` |
| 系统 `SEND text/plain` | ❌ | 同上，`unable to resolve` |
| **剪贴板** | ✅ | 写入链接后进容器 → 小红书弹「秋鹿广场 的笔记 / 查看笔记 / 下次再说」→ 点「查看笔记」进入容器内小红书 |

所以**容器只能走剪贴板**（与悟空一致）；系统深链只对本体与系统分身有效。
