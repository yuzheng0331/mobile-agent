package dev.phoneagent.core.run

import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Archives `last-run.txt` into `runs/<yyyyMMdd-HHmmss>.txt` (keeping 20) and formats the latest 5 previews. */
object RunHistory {
    const val MAX_ARCHIVED = 20
    const val RECENT_LIMIT = 5
    const val PREVIEW_LINES = 3
    private val STAMP: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")

    fun archive(lastRun: File, runsDir: File, startedAt: LocalDateTime = LocalDateTime.now()) {
        runCatching {
            if (!lastRun.isFile || lastRun.length() == 0L) return
            if (!runsDir.isDirectory && !runsDir.mkdirs()) return
            lastRun.copyTo(File(runsDir, "${startedAt.format(STAMP)}.txt"), overwrite = true)
            runsDir.listFiles { f -> f.isFile && f.name.endsWith(".txt") }
                .orEmpty()
                .sortedBy { it.name }
                .dropLast(MAX_ARCHIVED)
                .forEach { runCatching { it.delete() } }
        }
    }

    fun recentSummary(
        lastRun: File,
        runsDir: File,
        limit: Int = RECENT_LIMIT,
        previewLines: Int = PREVIEW_LINES,
    ): String = runCatching {
        val archived = runsDir.listFiles { f -> f.isFile && f.name.endsWith(".txt") }
            .orEmpty()
            .sortedByDescending { it.name }
        val files = (listOf(lastRun) + archived)
            .filter { it.isFile && it.length() > 0L }
            .take(limit)
        if (files.isEmpty()) return "暂无运行记录"
        files.joinToString("\n\n") { file ->
            val preview = runCatching {
                file.bufferedReader().useLines { lines ->
                    if (file != lastRun) lines.take(previewLines).toList()
                    else {
                        val all = lines.toList()
                        all.filterIndexed { index, line ->
                            index < previewLines || index >= all.size - PREVIEW_LINES || "FAIL" in line
                        }
                    }
                }
            }.getOrDefault(emptyList())
            (listOf(file.name) + preview).joinToString("\n")
        }
    }.getOrDefault("暂无运行记录")
}
