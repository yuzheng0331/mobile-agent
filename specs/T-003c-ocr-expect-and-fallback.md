# T-003C OCR 预期 + 坐标兜底梯度

## 目标

两件小事，让“点完能校验、点空能换点”成立：

1. 新增预期 `ocrAnyText`：用 OCR 判断屏幕上是否出现某些文字。现有 `anyText`/`gone`/`toast` 都读界面树，微信树为空，用不了。
2. `at` 找法支持 `fallback`：主坐标不中时，依次尝试一组候选偏移（同一套 dp 规则）。

## 接口（逐字）

```json
{"target": {"find": [{"at": {"right": 38, "bottom": 140},
                      "fallback": [[38, 160], [58, 140]]}]}}
```

- `fallback` 是 `[dx, dy]` 列表，单位 dp，与主参数的边一致：主参数用 `right/bottom` 时，dx/dy 分别加到 right/bottom 上。
- 每条候选同样产出 1×1 的 `Target`；`find` 的“按顺序试”语义不变（命中即用）。

```json
{"expect": {"ocrAnyText": "所有图片"}}
{"expect": {"ocrAnyText": ["所有图片", "相册"]}}
```

- 匹配规则与 `text` 一致（忽略空白，可 `exact`），走 `Frame.ocr()`。
- 任务包 `needs` 必须含 `ocr`，否则加载时报错（与 `ocrText` 同规则）。

## 验收

1. `./gradlew :core:test --tests '*OcrExpectationTest*' --tests '*AtFinderTest*'` 通过：
   - `ocrAnyText` 命中 / 不命中 / 数组任一字命中
   - `needs` 缺 `ocr` 时 `validate` 报错
   - `at` 的 `fallback` 依次尝试，第一条不中第二条中
   - `fallback` 为空数组 → 报错
2. `./gradlew :core:test` 全绿（现有 67 条不许挂）。
3. `./gradlew :core:test --tests '*CoreTest*'` 通过。

## 禁止

- 不加依赖；不改 `Runner` 的分派逻辑（预期与找法仍在注册表里）。
- 不碰 `docs/`、不写 `app/` 代码。
- 测试里不出现真实域名与任务 id。

## 回执

`reports/T-003c.md`：三条命令退出码、每条用例实际观察值、改动文件。
