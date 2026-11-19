# T-003B 坐标目标 `at`（dp 贴边）

## 背景

微信扫一扫页和它自己的相册 `AlbumPreviewUI` 无障碍树为空（实测：单节点 bounds [0,0][0,0]），只能按坐标点。百分比会随长宽比漂，所以坐标写成**距屏幕某条边的 dp 偏移**。

实测基准：Neo5 1080×2400 / density 480（3×）。相册图标中心 `(965,1980)px` → `right 38, bottom 140`。

## 目标

`Frame` 带上屏幕尺寸与密度；`Builtins` 注册找法 `at`，把 dp 贴边偏移解析成一个 1×1 的目标点。

## 接口（逐字）

```kotlin
// Frame 追加三个带默认值的参数，不破坏现有构造
data class Frame(
    /* …现有参数保持不变… */
    val width: Int = 1080,
    val height: Int = 2400,
    val density: Float = 3f,
)
```

`at` 的 JSON 形状（放在 `find` 里）：

```json
{"find": [{"at": {"right": 38, "bottom": 140}}]}
{"find": [{"at": {"left": 132, "top": 122}}]}
```

规则：横向取 `left` 或 `right` 之一，纵向取 `top` 或 `bottom` 之一，四个键不能同时缺；值是非负整数 dp。换算：`px = round(dp * density)`；`right` 时 `x = width - px`。

## 验收

1. `./gradlew :core:test --tests '*AtFinderTest*'` 通过：
   - `right/bottom` 与 `left/top` 都落到正确像素（用 1080×2400/3f 与 1440×3200/3.5f 两组断言）
   - 只给横向或只给纵向 → `validate` 报错，不静默
   - 负值 → 报错
   - 换算后越界（如 right 1000dp）→ 报错
2. `./gradlew :core:test` 全绿；`:app:compileDebugKotlin` 通过（AgentService 填这三个字段）。
3. `./gradlew :core:test --tests '*CoreTest*'` 里现有用例不许挂。

## 禁止

- 不加依赖；不改 `Runner` 的动作分派逻辑（`at` 只是产生 `Target`）。
- 不碰 `docs/`、不写 `app` 之外的 Android 代码（除 `AgentService` 填字段）。
- 测试里不出现真实任务 id、真实域名。

## 回执

`reports/T-003b.md`：三条命令退出码、每条用例实际观察值、改动文件。
