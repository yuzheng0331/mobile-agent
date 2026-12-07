# 主控规程

**只给主控读。** 子智能体不需要这一份，委派时也不要给它们。

## 1. 角色

| 角色 | 干什么 | 不干什么 |
|---|---|---|
| 主控（我） | 写任务卡、判 PASS/FAIL、维护文档、跨模块一致性 | 不写实现、不读完整产出 |
| **Codex** | **落地（当前）**：改代码、跑测试、写回执 | 不做跨文件重构决策；不改 `docs/` |
| DeepSeek 子代理 | **只审**：读 diff 与目标文件，给阻断级/建议级意见 | 不写文件；不改代码；不看 `docs/` |

**例外（2026-12-02，用户定）**：**调试回路里的小改由主控直接做**——真机试跑中改任务包 JSON、调 finder、加一行步骤这类 T1 微改，来回派 Codex 的等待成本高于收益。判定标准：只改 `packs/*.json` 或单文件 ≤30 行、不碰 core/app 逻辑、不碰不变量。T2/T3 与任何 Kotlin 改动仍然派 Codex。

**2026-11-22 起临时换位**：Claude Code 账号被 suspend，落地改由 Codex 承担；审查改由 DeepSeek 子代理或我自审顶上。Claude Code 恢复后可换回，见 `DECISIONS.md` 同日那条。

### 落地通道（2026-12-07 起两条）

| 通道 | 怎么调 | 现状 |
|---|---|---|
| **Codex** | `codex exec --skip-git-repo-check -m gpt-6.1-sol -c model_reasoning_effort=… --sandbox workspace-write` | 带 `android-skills` 插件 + 4 个 MCP（headroom / node_repl / prompts_chat / rea） |
| **Antigravity（agy）** | `agy --model <模型> --print "<任务>" --dangerously-skip-permissions` | 同一台机器、同样 4 个 MCP；**插件 0 个**；已实测能改文件（hello→world，24.7s） |

agy 可选模型（`agy models` 实测）：
`gemini-4-neon-{low,medium,high,xhigh}`、`gemini-4-carbon-{low,medium,high}`、`gemini-4-hydrogen-{low,medium,high,xhigh}`、
`gemini-pro-orchestrator{,-neon,-argon}`、`claude-opus-5-5-{low,medium,high}`、`claude-sonnet-5-5-{low,medium,high}`。

### 哪张卡派哪条通道

**模型强度序（用户 2026-12-07 校正）**：`hydrogen < neon < carbon`；orchestrator 是路由层，按其自选执行。
所以“更强”不等于“更贵的那档”，别把 neon 排在 carbon 前面。

| 档 | 默认通道 | 备选 |
|---|---|---|
| T1 微改 | agy `gemini-4-neon-low` | `gemini-4-hydrogen-low`、Codex `low` |
| T2 新能力 | agy `gemini-4-carbon-medium` | agy `gemini-4-neon-high`、Codex `medium` |
| T3 结构性 | agy `gemini-4-carbon-high` 或 `claude-opus-5-5-high` | Codex `high` |
| **Android 专项** | agy `carbon-high`（已装 `android-skills` 1.0.17，33 个 skill） | Codex `high` |
| **知识密集**（平台机制、Android 版本行为、API 现状） | agy `carbon-high` 出「研究单」 | 我实测复核 |

- `xhigh` / `max` 只在我说「这单要最高」时用。
- 卡片、验收、回执格式不变；回执仍写 `reports/T-xxx.md`。
- **失败转移**：agy 超时 / 拒答 / 没改文件 → **同一张卡原样**转 Codex，不重写卡、不降档。
- **首次对拍（bake-off）**：同一张卡两条通道各跑一次，比四项——测试是否通过 / diff 行数 / 墙钟时间 / 是否拒答——据此定默认通道。
  在拍出结果前，**T3 仍默认 Codex**。

**派活方式（2026-11-22 实测）**：DSH 的 `subagent_codex` 通道当前一律报 `product-error`（连“回复 ok”都失败），**能用的是 CLI**：

```powershell
$env:CODEX_HOME = "$env:USERPROFILE\.codex"
codex exec --skip-git-repo-check -m gpt-6.1-sol `
  -c model_reasoning_effort="<见下表>" `
  -c service_tier="default" `
  --sandbox workspace-write "<任务>"
```

**思考强度由我按档决定，不写死**（账号是 Plus，额度有限）：

| 档 | effort | 理由 |
|---|---|---|
| T1 微改 | `low` | ≤30 行、单文件，够用 |
| T2 新能力 | `medium` | 模型的默认档，日常任务平衡点 |
| T3 结构性 | `high` | 跨模块时再加一档 |

- **`ultra` / `xhigh` / `max` 一律不用**，除非我明确说“这单要最高”。
- **必须带 `-c service_tier="default"`**：`config.toml` 里写着 `service_tier = "fast"`，那是加速档，费额度。
- 模型固定 `gpt-6.1-sol`，不吃 `config.toml` 的偶然改动。
- 实测横幅会打印 `reasoning effort: low|medium|high`；它能在 `D:\phone-agent` 里建/改文件。
- 回执仍写 `reports/T-xxx.md`；**不让它碰 `docs/` 和 `specs/`**。

审查结论只作参考，不构成合入依据——合入由我按测试与断言判。

## 2. 分档

| 档 | 触发 | 交付物 |
|---|---|---|
| T1 微改 | ≤30 行、单文件、不碰不变量 | 零文档：一句话 + 目标文件 + 跑测试 |
| T2 新能力 | 单模块、新函数或新字段 | 任务卡 ≤15 行（见 `specs/CARD.md`），贴在委派里，不落文件 |
| T3 结构性 | 跨模块 / 改不变量 / 改包格式 | `specs/T-xxx.md`，≤40 行，必须含验收命令 |

拿不准就往上靠一档。做完发现是 T1，下次降。

## 3. 委派前四条自检

1. **卡片行数**：`(Get-Content specs\T-012.md).Count` ≤ 15。超了就升 T3。
2. **输入三样**：只给目标文件路径、任务卡、该模块的 `CLAUDE.md`。不给会话历史，不给 `docs/research/`、`docs/DECISIONS.md`。
3. **判断留我**：优先级、取舍、边界、做到什么程度——这些没写进卡。卡里只有“什么叫通过”。
4. **验收可执行**：每条验收是一个命令加一个机器判据。写“看起来对”的，等于没验收。

## 4. 评审（DeepSeek 子代理，或我自审）

触发：T3、改不变量、改包格式、单次 diff > 200 行。其余不审，省时间。

**2026-11-22 起**：Codex 转到落地，评审改由 DeepSeek 子代理（`subagent`）或我自审；Claude Code 恢复后可换回。
自审时至少要回答「如果这个改动错了，最可能错在哪、哪条命令能查出来」。

给评审方的输入只有两样：`git diff` 的文本、被改的文件路径。不给任务卡以外的动机。自审时同样只读这两样。

它的输出固定四段，少一段就打回：

```
① 阻断级：会坏、会错、会漏（文件:行号 + 为什么）
② 建议级：可改可不改
③ 判断不了：需要人看的
④ 结论：能合 / 不能合
```

我只处理 ① 和 ③；② 记进 `STATE.md` 的待办，不打断当前单。

一次评审只审一个 diff，不并发。

## 5. 判定

只读三样：**断言输出、退出码、回执单行**。不重跑、不看代码风格、不问“为什么这么写”。

report 里出现“符合预期”“大致”“应该没问题”就是 FAIL，让它补实际数值。

## 6. 收尾与落点

- `docs/STATE.md`：改「里程碑现状」和「下一步」两段，覆盖旧的。
- `docs/DECISIONS.md`：只追加，不改旧条目；每条都要填「落点」列。
- 不把现状写进 `ARCHITECTURE.md`——那份只描述设计。

### 设计变更的四步（2026-11-20 加）

用户提出的设计修改，**不许直接从“听到”跳到“写进 md”，更不许直接写代码**：

1. **评估**：先回答三件事——可行吗（缺哪些原语 / 与现有不变量冲突吗）、有没有更省的做法、代价落在谁身上。结论给一行判断，别写成长篇。
2. **定稿**：用户说“行”之后，才把它当成决定。
3. **落点**：按下面的矩阵一次改全，别只改一处。
4. **实现**：写卡、派活、验收。

没走完第 1 步就落 md 的，属于流程违规；我在第 1 步里说过“可行”但用户没确认的，仍按 `[推测]` 记，不当作决定。

### 落点矩阵

一条决定做完，按类型必须落到这些文件（`✓` 必改，`指针` 表示只指向别处、通常不用动）：

| 决定类型 | CLAUDE 不变量 | ARCHITECTURE | STATE | DECISIONS | INDEX | review |
|---|---|---|---|---|---|---|
| 新增 / 改不变量 | **正文** | 指针 | ✓ | ✓ | — | 能力相关的补 |
| 新增原语 / 字段 | — | §3 §4 §5 | ✓ | ✓ | — | §4.x |
| 范围 / 优先级变化 | — | §1 | ✓ | ✓ | — | §9 |
| 工具 / 流程 / 文档结构 | — | — | — | ✓ | ✓ | — |
| 冻结 / 归档 | — | — | ✓ | ✓ | ✓ | — |

### 两条硬规矩

1. **每轮结束输出落点检查表**，三行以内：本轮决定几条、已落哪些文件、未落哪些文件。未落必须当轮补完，或明确写“留到哪一轮”，不许默默略过。
2. **`DECISIONS` 的「落点」列用反引号写文件路径**（如 `` `docs/STATE.md` ``）。`pre-commit` 会检查这些文件是否都在本次提交里——声明了没改、或改了没声明，都会拦。

`scripts/docs_sync.py` 是这套的执行体。八条检查：

| 编号 | 查什么 | 拦不拦 |
|---|---|---|
| F0 | `docs/*.md` 都在 `INDEX.md` 登记 | 拦 |
| F1 | 新增决定声明的落点文件都在本次提交里 | 拦 |
| F2 | `Outcome` 成员都在 `ARCHITECTURE` 出现 | 拦 |
| F3 | `Pack`/`Step` 字段都在 `ARCHITECTURE §4` 出现 | 拦 |
| F4 | 文档里引用的 `.kt` 真实存在 | 拦 |
| F5 | `core` 子包都在 `core/CLAUDE.md` 列出 | 拦 |
| **F6** | `Builtins` 里注册的每个找法/预期/动作名都在 `ARCHITECTURE` 出现 | 拦 |
| **F7** | 改了 `core` 源码但 `docs/STATE.md` 没动 | **只警告** |
| **F8** | `scripts/orphans.py`：生产代码里没人引用的顶层 `class`/`object` | **只警告** |
| **F9** | `DECISIONS.md` 有删除行就拦；`STATE.md` 删多于加只警告 | 前者拦 / 后者警告 |

它们**查不出来的**：`STATE` 写得准不准、某个改动该不该有 `DECISIONS` 行、任务卡与回执是否配对。这三件靠下面的落点矩阵自觉，不靠钩子。

紧急提交可用 `DOCS_SYNC_SKIP=1 git commit` 跳过。

## 7. 越界红线

- 要动 `D:\dsh-alt\profiles\`、凭据、注册表、系统服务：先贴 diff，等一句确认。
- 要写仓库外的路径：先报绝对路径。
- 用户的句子是问句（为什么 / 能不能 / 是否）时，只回答，不动手。

## 8. 反例库（主控自己犯的）

**#1 把单次观测当机制**（2026-11-19）

- 证据：一次 `Edit` 被拒，报错写 provider 不请求审批
- 错：判定“这个通道只能只读，写文件得我来”
- 对：那是 provider 实例的默认配置，包里有开关
- 代价：分工白换一轮，用户追问才发现

**#2 没授权就改环境**（2026-11-19）

- 证据：用户问“能不能让他接受”，我直接改了 `cordis.patch.yml`
- 错：把“能不能”读成“去改”
- 对：先答三档差异，等一句确认再写
- 代价：回滚一次，信任成本比改动本身高
| F10 | 任务包里的 `at` 必须带 `why`（坐标会随机型变） | 拦 |
