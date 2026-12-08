package dev.phoneagent.core.progress

/** 一条进度：(平台, 账号, 任务, 实例)。 */
data class ProgressKey(
    val platform: String,
    val account: String,
    val taskId: String,
    val instance: String = "",
) {
    /**
     * 序列化成 map 的键：
     * - `instance` 为空时：`platform|account|taskId`（兼容旧键）；
     * - `instance` 非空时：`platform|instance|account|taskId`。
     * 字段里的 `|`、`·` 换成 `_` 以免串键。
     */
    fun serialize(): String {
        val parts = if (instance.isBlank()) listOf(platform, account, taskId)
        else listOf(platform, instance, account, taskId)
        return parts.joinToString("|", transform = ::escape)
    }

    private fun escape(value: String): String = value.replace("|", "_").replace("·", "_")
}

/** 持久化：Android 侧用 SharedPreferences 存一段 JSON，测试用内存。 */
interface ProgressStore {
    fun load(): Map<String, String>
    fun save(all: Map<String, String>)
}

/** 任务级断点续跑与去重：见 specs/T-019-progress.md。 */
class Progress(private val store: ProgressStore) {
    /** 这条组合是否已经交过卷：只认 `uploaded`，`failed` 不算完成。 */
    fun isDone(key: ProgressKey): Boolean = store.load()[key.serialize()] == "uploaded"

    /** 记一条状态（`uploaded` / `failed`），合并写回。 */
    fun mark(key: ProgressKey, state: String) {
        val all = store.load() + (key.serialize() to state)
        store.save(all)
    }
}
