package dev.phoneagent.app

import android.content.Context
import java.util.UUID

/**
 * 本机的安装 UUID：第一次用时生成并落盘，之后一直复用。
 *
 * 节奏参数（`CadenceParams`）按它派生（T-021 的设计要求）——同一台机器参数稳定，
 * 不同机器不同。之前 `MainActivity` 传的是 `System.nanoTime()`，等于每轮换一套参数。
 *
 * 只用自己生成的随机 UUID：不读 OAID / Android ID / 机型。
 */
object InstallId {
    private const val PREFS = "install"
    private const val KEY = "uuid"

    fun of(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.getString(KEY, null)?.let { return it }
        val fresh = UUID.randomUUID().toString()
        prefs.edit().putString(KEY, fresh).apply()
        return fresh
    }
}
