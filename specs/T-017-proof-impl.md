# T-017 交卷落地：Proof 实现 + Runner 初始变量

## 目标

让 `submitProof` 真的能跑：app 实现 `Proof`（截图 → JPEG → 上传 → 提交），Runner 支持注入初始变量（`task.id` 等）。

## 接口（逐字）

```kotlin
// core：Runner 多一个带默认值的参数
class Runner(
    /* …现有参数不变… */
    proof: Proof? = null,
    initial: Map<String, JsonElement> = emptyMap(),   // 与内置的 `me` 合并，同键以内置为准
)

// app：new file app/src/main/java/dev/phoneagent/app/site/SiteProof.kt
class SiteProof(
    private val device: Device,
    private val client: Client,
    private val session: Session,
) : Proof {
    override fun submit(taskId: String): Result<String>
}
```

`SiteProof.submit` 的步骤：

1. `device.capture()` 取帧，**必须有截图**，没有就 failure（原因写“没有截到屏”）。
2. 像素编码成 **JPEG 质量 80**（`Pixels.width/height/argb` → `Bitmap` → `compress`）。
3. `client.upload(session, bytes, dir = "<userId>/tasks/<taskId>")` → url。
4. `client.submit(session, taskId, url)` → 提交 id。
5. 任一步失败 → 原样向上传原因；**上传后立即释放字节**（E1：内存里最多 2 张）。

## 验收

1. `./gradlew.bat --offline :core:test --tests '*InitialVarsTest*'` 通过：
   - 传 `{"task": {"id": "t-1"}}` → 包里 `{task.id}` 能展开成 `t-1`
   - 传 `{"me": …}` 时内置的 `me` 优先，不被覆盖
2. `./gradlew.bat --offline :core:test` 不挂（现有 124 条）。
3. `./gradlew.bat --offline :app:compileDebugKotlin` 通过。
4. 真机（人工，写在回执里待确认）：跑一个含 `submitProof` 的包，站点 `submissions` 表出现一条记录，`image_path` 指向公开桶里的图。

## 禁止

- 不加依赖；不碰 `docs/`；不改既有动作语义。
- 截图与文字不许进 `StepTrace`（I3）；不做落盘。
- 测试不出现真实任务 id、域名、token。

## 回执

`reports/T-017.md`：三条命令退出码、改动文件、真机待确认项。
