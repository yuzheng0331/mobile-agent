# T-012 collect：把界面列表读成数组

## 目标

把切号面板里的账号行读成一个字符串数组，供 `forEach` 遍历、供“账号数 N”计数。

## 接口（逐字）

```json
{"do": "collect",
 "target": {"find": [{"class": "RecyclerView"}]},
 "with": {"exclude": ["添加或注册"], "name": "firstText"},
 "save": "accounts"}
```

- `target`：容器（必填）。容器的**直接子节点就是一行**。
- `with.exclude`：可选，字符串数组；某行标签含其中任一子串就跳过。
- `with.name`：可选，默认 `firstText`；本版只支持它（取该行子树里第一个非空 text/desc）。
- `save`：必填，字符串；结果是 `JsonArray`（元素为字符串），空列表也算成功。
- 容器找不到 → `MISSING`。`collect` 不点任何东西。

## 规则

1. 用 `target` 找到容器节点。
2. 遍历容器的**直接子节点**（不递归下去找行）：每行用 `UiNode.label`（自身 text/desc，或子树里第一个非空的）。
3. 标签为 `null` 或命中 `exclude` 任一项 → 跳过。
4. 其余按顺序组成数组，存进 `save` 指定的变量。

## 实现提示

`Runner` 现在用私有字段 `savedText: String?` 中转文字（I3：不进 `StepTrace`）。把它泛化成 `savedValue: JsonElement?`：`longestText` 存 `JsonPrimitive`，`collect` 存 `JsonArray`，读完立即清空。

## 验收

`./gradlew.bat --offline :core:test --tests '*CollectTest*'`

1. 容器有 2 行，标签 `acc1` / `acc2` → `["acc1","acc2"]`。
2. 其中一行是 `添加或注册新账号`，`exclude: ["添加或注册"]` → 只剩 `acc1`。
3. 容器没有子节点 → `[]`（成功，不是失败）。
4. 容器找不到 → `MISSING`。
5. `validate`：缺 `save`、`exclude` 不是字符串数组、`with` 有未知键、`name` 不是 `firstText` → 都报错。
6. 全量 `:core:test` 不挂（现有 109 条）。

## 禁止

- 不加依赖；不碰 `docs/`、`app/`；不改既有动作语义。
- 不递归进“行”的内部去找更多行。
- 测试不出现真实账号名，用 `acc1` / `acc2`。

## 回执

`reports/T-012.md`：退出码、每条用例实际观察值、改动文件。
