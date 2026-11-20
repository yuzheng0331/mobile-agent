package dev.phoneagent.core.progress

/** 一条进度：(平台, 账号, 任务)。 */
data class ProgressKey(val platform: String, val account: String, val taskId: String) {
    /** 序列化成 map 的键：`platform + "|" + account + "|" + taskId`，账号/任务里的 `|` 换成 `_` 以免串键。 */
    fun serialize(): String = "$platform|${account.replace("|", "_")}|${taskId.replace("|", "_")}"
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
