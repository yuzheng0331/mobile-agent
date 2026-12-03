# T-028 统一多轮互动与指定评论号的顺序

## 目标

1. **非评论的多轮任务**（点赞/收藏/关注）按「先用当前号做完并记账，再切到不是当前号的号」执行；
2. **评论任务**（小红书、抖音）仍只用用户在 App 里填的评论号；
3. 两平台的切号都要**验证**：切完页面上出现目标名字才算成功，否则中止这一轮且不记账。

## 现状

| 包 | 现状 |
|---|---|
| `xhs-task.json` v0.4 | 已是「先做当前号 → 再切」 ✔ |
| `douyin-task.json` v0.1 | **单账号**，没有账号循环，只对当前号点赞/收藏/关注 |
| `xhs-comment.json` | 切到 `task.commentAccount` 后直接开笔记，**无校验** |
| `douyin-comment.json` | 同上，切号用 `tap {text: 评论号}`，**无校验** |

## 需要先 probe（抖音，真机）

- 「我」页的昵称节点：`resource-id` 或可读区域（小红书是 `profile_new_page_avatar_card_nickname`）
- 账号面板行是否可点：当前账号那行是否 `clickable=false`（小红书是）
- 切号成功后的回执：toast 文案（小红书是「已切换到X」）

## 改动（探测结果出来后再定稿）

### `douyin-task.json` → v0.2（多轮）

```
launch 抖音 → 我 → read 当前昵称 → {who}
progressGuard(抖音, who, task) → doneNow
when !doneNow: [ 开详情页 → 未点赞/未选中收藏/关注 → submitProof → progressDone(who) ]
我 → 切换账号 → collect accounts
forEach accounts as acc:
    progressGuard(acc) → done
    when !done:
        tap {text: acc} → expect 页面出现 {acc}
        wait 1.8s
        开详情页 → 动作 → submitProof → progressDone(acc)
        我 → 切换账号
```

### `xhs-comment.json` / `douyin-comment.json`

在「切到评论号」那一步补：

```
tap {text: {task.commentAccount}}
expect anyText [ {task.commentAccount} ]   ← 页面上出现目标名字
timeoutMs 8000, maxRetry 2,
ifMissing: "切到 {task.commentAccount} 之后页面上没出现这个名字"
```

若评论号恰好是当前号（行不可点），`expect` 仍然成立——因为页面上本来就是这个名字，等价于"无需切换"。

## 验收

```
$env:JAVA_HOME="C:\Users\R_Crusoe\.jdks\jbr-21.0.11"
.\gradlew.bat --offline :core:test :app:assembleDebug
```

1. `ShippedPacksTest` 通过（三个包都能解析校验）。
2. 真机：抖音互动任务跑 2 个号以上，每轮交卷前能看到自己的头像/昵称。
3. 真机：小红书评论任务在评论号为当前号时也能继续（不因不可点而中断）。

## 禁止

- 不改 `requires`/`needs` 语义；不引入新动作；不 commit。
- 不得用 id 定位账号行（名字才是身份）。
