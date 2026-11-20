# T-010 按类型找控件 `class`

## 目标

按控件的类名找目标，替代“按占位符文字找输入框”——同一个 App 不同入口的占位符会变（实测抖音推荐流评论面板写 `有爱评论，说点儿好听的`，详情页同一面板写 `分享你此刻的想法`），类名不变。

## 接口（逐字）

```json
{"find": [{"class": "EditText"}]}
{"find": [{"class": "android.widget.EditText"}]}
```

规则：

- 值可以写完全限定名，也可以只写类名后缀；匹配时比 `UiNode.className`。
- 多个命中时取**面积最大**的那个（输入框通常是最大的可编辑区域），面积相同取先遍历到的。
- 没有命中返回 `null`（与其它找法一致，由 `Runner` 判 `MISSING`）。
- 空帧 dry run 不能抛异常（`validate` 会用它跑一遍）。

## 验收

`./gradlew.bat --offline :core:test --tests '*ClassFinderTest*'`

1. 帧里有一个 `EditText` → 命中它。
2. 帧里有两个 `EditText`（大小不同）→ 命中面积大的那个。
3. 帧里没有 `EditText` → `null`（上层得 `MISSING`）。
4. 写完全限定名 `android.widget.EditText` 与写 `EditText` 结果一致。
5. 全量 `:core:test` 不挂（现有 101 条）。

## 禁止

- 不加依赖；不碰 `docs/`、`app/`；不改既有找法语义。
- 不做模糊/正则匹配，只做“等于或后缀等于”。

## 回执

`reports/T-010.md`：退出码、每条用例实际观察值、改动文件。
