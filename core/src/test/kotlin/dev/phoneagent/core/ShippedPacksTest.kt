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
    fun `wechat task preserves scan and follow steps and validates`() {
        val dir = listOf(File("../packs"), File("packs")).first { it.isDirectory }
        val scan = Packs.parse(File(dir, "wechat-scan-album.json").readText())
        val follow = Packs.parse(File(dir, "wechat-follow-account.json").readText())
        val task = Packs.parse(File(dir, "wechat-task.json").readText())
        assertEquals(11, task.steps.size)
        assertEquals(scan.steps.take(6), task.steps.take(6))
        // The standalone follow pack has a debug entry assert; the combined pack has a proof-page guard.
        assertEquals(follow.steps.drop(2).dropLast(1), task.steps.drop(6).dropLast(2))
        assertEquals("wait", task.steps[9].action)
        assertEquals(buildJsonObject { put("ocrAnyText", "私信") }, task.steps[9].expect)
        assertEquals(follow.steps.last().copy(with = buildJsonObject { put("taskId", "debug-wechat-task") }), task.steps.last())
        assertEquals(scan.requires, task.requires)
        assertEquals(scan.needs, task.needs)
        assertTrue(validate(task).isEmpty(), validate(task).joinToString("\n"))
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
                else -> null
            }
        }
        assertTrue(broken.isEmpty(), "以下任务包不合法：\n" + broken.joinToString("\n"))
    }
}
