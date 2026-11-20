# T-016 submitProof：截图 → 上传 → 提交

## 目标

给 pack 一个“交卷”动作：把那一步的界面截下来，上传到站点，再写一条提交记录。E1 说的完成凭证靠它落地。

## 接口（逐字）

```kotlin
package dev.phoneagent.core.run

/** 交卷：截图 → 上传 → 写提交记录。由 app 实现（它有 Device 与 Client）。 */
interface Proof {
    /** 成功返回提交记录的 id（或上传后的 url），失败返回站点/设备给的原因。 */
    fun submit(taskId: String): Result<String>
}
```

```json
{"do": "submitProof", "with": {"taskId": "{task.id}"}}
```

Runner：

- 构造参数加 `proof: Proof? = null`。
- `step.action == "submitProof"` 走特判分支：`with.taskId`（已做变量替换）→ `proof.submit(taskId)`。
- `proof == null` → `ACTION_FAILED`，原因写“没有交卷能力”。
- `submit` 返回 failure → `ACTION_FAILED`，原因用其 message。
- 成功 → `SUCCESS`，不写变量（除非 `save` 有值，值就是返回的 id）。

校验：

- `Validator.misplaced` 把 `with` 放开给 `submitProof`；只许 `taskId` 一个键，必须是字符串，缺失报错。

## 验收

`./gradlew.bat --offline :core:test --tests '*SubmitProofTest*'`

1. 假 `Proof` 记录收到的 `taskId`；步骤成功后，它就是 `t-1`。
2. `proof` 为 null → `ACTION_FAILED`，原因含“交卷能力”。
3. `Proof.submit` 返回 failure → `ACTION_FAILED`，原因含站点消息。
4. `with.taskId` 缺失 / 非字符串 → `validate` 报错；出现别的键也报错。
5. 全量 `:core:test` 不挂（现有 120 条）。

## 禁止

- 不加依赖；不碰 `docs/`、`app/`；不改既有动作语义。
- **不许把截图或界面文字放进 `StepTrace`**（I3）；本动作只在 Trace 里留结果码与耗时。
- 测试不出现真实任务 id、真实域名。

## 回执

`reports/T-016.md`：退出码、每条用例实际观察值、改动文件。
