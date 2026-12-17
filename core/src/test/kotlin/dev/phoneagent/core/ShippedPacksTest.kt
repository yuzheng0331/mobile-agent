package dev.phoneagent.core

import dev.phoneagent.core.pack.Packs
import dev.phoneagent.core.pack.validate
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.assertEquals
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * 出厂任务包必须能通过校验：包是在打包时进 APK 的，任何一条不合法都会在真机上变成
 * 「xxx 校验失败」，而单测里看不出来（曾发生过：xhs-task 改了结构但没人校验）。
 */
class ShippedPacksTest {
    @Test
    fun `wechat task merges switch, 3-cell qr scan, and channels follow and validates`() {
        val dir = listOf(File("../packs"), File("packs")).first { it.isDirectory }
        val raw = File(dir, "wechat-task.json").readText()
        val task = Packs.parse(raw)
        assertEquals("wechat-task", task.id)
        assertEquals(listOf("com.tencent.mm"), task.requires)
        assertEquals(listOf("ocr", "qr"), task.needs)
        assertTrue(validate(task).isEmpty(), validate(task).joinToString("\n"))
        assertTrue("{task.inst}" in raw)
        assertTrue("相册里最新的三张都不是二维码" in raw)
        assertTrue("已关注" in raw)
    }

    @Test
    fun `every shipped pack parses and validates`() {
        val dir = listOf(File("../packs"), File("packs")).firstOrNull { it.isDirectory }
            ?: return
        val packs = dir.listFiles { f -> f.extension == "json" }?.sorted().orEmpty()
        assertTrue(packs.isNotEmpty(), "没找到任何任务包：${dir.absolutePath}")
        val broken = packs.mapNotNull { file ->
            val result = runCatching { Packs.parse(file.readText()) }
            val error = result.exceptionOrNull()
            when {
                error != null -> "${file.name}: ${error.message}"
                else -> {
                    val problems = validate(result.getOrThrow())
                    if (problems.isNotEmpty()) "${file.name}: ${problems.joinToString("; ")}" else null
                }
            }
        }
        assertTrue(broken.isEmpty(), "以下任务包不合法：\n" + broken.joinToString("\n"))
    }
}
