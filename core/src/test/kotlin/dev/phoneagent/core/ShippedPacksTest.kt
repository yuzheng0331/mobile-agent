package dev.phoneagent.core

import dev.phoneagent.core.pack.Packs
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * 出厂任务包必须能通过校验：包是在打包时进 APK 的，任何一条不合法都会在真机上变成
 * 「xxx 校验失败」，而单测里看不出来（曾发生过：xhs-task 改了结构但没人校验）。
 */
class ShippedPacksTest {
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
