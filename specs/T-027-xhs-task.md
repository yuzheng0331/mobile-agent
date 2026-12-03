# T-027 小红书互动包（关注/点赞/收藏 + 凭证）

## 目标

小红书任务名里出现「关注 / 点赞 / 收藏」时，按账号逐个做完，并在**下拉到能看到作者头像**后再交卷。
真机文案已 probe（2026-12-02，`tools/probe/out/g1–g5`）：

| 动作 | 未做 | 已做 |
|---|---|---|
| 点赞 | `点赞 4` | `已点赞 5` |
| 收藏 | `收藏 1` | `已收藏 2`（另有 toast「收藏成功」） |
| 关注 | `关注`（顶部 702,129） | `已关注` |

## 需要的两个新能力（core）

1. **动作 `swipe`**：`{"do":"swipe","with":{"from":[540,900],"to":[540,1900],"ms":300}}`，单位 dp，坐标原点为主屏左上。
   `Device` 加 `fun swipe(from: Box, to: Box, durationMs: Long): Boolean`（app 用 `dispatchGesture` 的 StrokeDescription）。
2. **找法 `unless`**：`{"text":"关注","unless":"已关注"}` —— 若界面上存在含 `unless` 文字的节点，则整条 find 视为不命中。
   用于避免「已关注」被 `{"text":"关注"}` 命中后再点一次（会取消关注）。

## 任务包 `packs/xhs-task.json`

```
launch 小红书 → back → launch → tap 我 → tap 箭头(id=changeAccountLayout) → read 账号面板
→ accounts = lines(accRaw)
→ forEach accounts as acc:
     tap {"text":"{acc}"}（切到这个号）→ back（关面板）
     launch 小红书 {task.appUrl}   expect anyText ["关注"]
     when task.actions.follow   → tap {"text":"关注","unless":"已关注"}   onStuck ignore
     when task.actions.like     → tap {"text":"点赞","unless":"已点赞"}   onStuck ignore
     when task.actions.favorite → tap {"text":"收藏","unless":"已收藏"}   onStuck ignore
     swipe 下拉（540,900 → 540,1900）     # 露出作者头像，凭证才有意义
     submitProof {"taskId":"{task.id}"}
     progressGuard/progressDone（平台=小红书，账号={acc}，任务={task.id}）
→ back
```

## 验收

```
$env:JAVA_HOME="C:\Users\R_Crusoe\.jdks\jbr-21.0.11"
.\gradlew.bat --offline :core:test :app:assembleDebug
```

1. `swipe` 与 `unless` 各 1 条单测；`unless` 命中时返回不命中。
2. `packs/xhs-task.json` 通过内置包校验。
3. 全量 `:core:test` 不挂（现有 180 条）。

## 禁止

- 不加依赖；不改 `docs/`、`specs/`；不改既有动作/找法语义；不 commit。
- 不得用坐标点击已做过的动作（toggle 会翻转）。
- 不要在本卡里接评论逻辑（评论在 `xhs-comment`）。

## 回执

`reports/T-027.md`：两条命令退出码、新增测试观察值、改动文件。
