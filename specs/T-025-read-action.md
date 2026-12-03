# T-025 只读动作 `read`：读界面文字不点下去

## 目标

现在包要读一段文字只能写 `tap` + `save`——`tap` 会**真的点下去**。小红书账号面板就是这样被点中的：读账号的那一步点到了某一行，把账号切了，随后豆包被打断、`launch` 超时。

加一个**只读**动作：找到目标、存它的文字、**不发生任何点击**。

## 接口（逐字）

```
{"do":"read","target":{"find":[{"allText":{"region":[0,0.6,1,0.95],"skip":"小红书号|如需更换"}}]},"save":"accRaw"}
```

- `target` 必填，与 `tap` 同一套找法。
- `save` 可选；有则把命中目标的 `text`（为空则 `desc`）存进变量，类型是字符串。
- **不调用** `Device.press`，不改动界面。
- 找不到目标 → 已有的 `MISSING` 语义（受 `timeoutMs` / `maxRetry` / `onStuck` 管）。
- 命中结果仍然走现有的 `savedValue` 中转，不进 `StepTrace`（I3）。

## 改动点

1. `core/.../ext/Builtins.kt`：注册 `read`，`Action(needsTarget = true)`，实现返回 `true`（真正的读取在 Runner 里靠 `savedValue` 完成）。
2. `core/.../run/Runner.kt`：`savedValue` 的赋值条件从“动作是 collect / 其他”扩展成 `read` 与 `tap` 同样处理；`read` 走**不按**的分支。
3. `core/.../pack/Validator.kt`：`read` 允许带 `target` 与 `save`。
4. `packs/xhs-comment.json`、`packs/douyin-comment.json`：把“读整段/读面板”的 `tap` 改成 `read`。
5. `docs/ARCHITECTURE.md` §4 找法/动作清单加 `read`（**这一步由主控做，你不要动 docs/**）。

## 验收

```
$env:JAVA_HOME="C:\Users\R_Crusoe\.jdks\jbr-21.0.11"
.\gradlew.bat --offline :core:test
```

1. 新测试：`read` 命中目标后 `save` 得到文字，且 `FakeDevice.actions` 里**没有**该目标对应的点按记录。
2. 新测试：`read` 找不到目标时报 `MISSING`。
3. 全量 `:core:test` 不挂（现有 162 条）。
4. `packs/*.json` 仍通过内置包校验（`shipped packs validate`）。

## 禁止

- 不加依赖；不改 `docs/`、`specs/`；不改 `tap` 的既有语义。
- 不引入新找法、不改包格式。
- 不 commit。

## 回执

`reports/T-025.md`：两条命令退出码、新增测试实际观察值、改动文件。
