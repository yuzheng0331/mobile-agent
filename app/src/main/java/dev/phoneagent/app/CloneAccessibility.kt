package dev.phoneagent.app

import android.content.Context
import android.os.Build
import android.os.UserManager
import android.util.Log
import dev.phoneagent.app.shell.Shell
import dev.phoneagent.core.run.CLONE_SKIPPED
import dev.phoneagent.core.run.Frame
import dev.phoneagent.core.run.Instance

/** Local capability cache; neither shell output nor captured text is exposed to the task/site. */
class CloneAccessibility(private val context: Context) {
    private val prefs = context.getSharedPreferences("clone_accessibility", Context.MODE_PRIVATE)
    private val modelKey = "${Build.MANUFACTURER}/${Build.MODEL}/${Build.FINGERPRINT}"

    private fun userId(instance: Instance): Int? = instance.userId ?: runCatching {
        context.getSystemService(UserManager::class.java)?.getUserForSerialNumber(instance.userSerial)?.hashCode()
    }.getOrNull()

    fun prepare(instance: Instance): String? {
        if (!instance.clone) return null
        prefs.getString("unsupported:$modelKey", null)?.let { return CLONE_SKIPPED + it }
        val id = userId(instance) ?: return CLONE_SKIPPED + "无法识别分身用户，可关闭分身勾选继续跑本体"
        val shell = Shell.cloneServer()
        if (shell == null) {
            // Do not cache missing authorization: pairing or restarting an old server must allow another try.
            val reason = if (Shell.server == null) "需要后台配对（无线调试）才能自动配置分身"
                else "后台服务需要重新连接，才能自动配置分身"
            prefs.edit().putString("pending:$id", reason).apply()
            return null // Existing OEM accessibility may already work (including the verified vivo path).
        }
        if (!prefs.contains("configured:$id")) {
            val result = runCatching { shell.ensureCloneAccessibility(id) }
                .onFailure { Log.w("PhoneAgent", "clone accessibility user=$id", it) }
                .getOrDefault("BINDER_FAILED")
            val edit = prefs.edit().putString("result:$id", result)
            if (result in setOf("BINDER_FAILED", "NOT_CLONE_USER", "COMMAND_FAILED")) {
                edit.putString("pending:$id", "自动配置未完成，请检查后台配对及系统分身是否已开启")
            } else edit.putString("configured:$id", result).remove("pending:$id")
            edit.apply()
            Log.i("PhoneAgent", "clone accessibility user=$id result=${result.ifEmpty { "OK" }}")
        }
        return null
    }

    fun probe(instance: Instance, packages: List<String>, capture: () -> Frame, settle: () -> Unit): String? {
        if (!instance.clone) return null
        // Allow the activity and the newly enabled service to connect before deciding capability.
        repeat(8) {
            if (runCatching { capture().let { it.packageName in packages && it.tree != null } }.getOrDefault(false)) return null
            settle()
        }
        val id = userId(instance)
        val configured = prefs.getString("configured:$id", null)
        val detail = when {
            configured == null -> prefs.getString("pending:$id", null) ?: "尚未自动配置分身"
            configured.isEmpty() -> "已尝试自动配置"
            else -> "已尝试自动配置，系统未允许配置"
        }
        val reason = "此机型应用分身无障碍读不到（$detail）；可关闭分身勾选继续跑本体"
        // Authorization/transport failures are recoverable, rather than evidence of an unsupported OEM.
        if (configured == "" || configured in setOf("READ_SERVICES_FAILED", "WRITE_SERVICES_FAILED", "ENABLE_FAILED", "VERIFY_FAILED")) {
            prefs.edit().putString("unsupported:$modelKey", reason).apply()
        }
        return CLONE_SKIPPED + reason
    }
}
