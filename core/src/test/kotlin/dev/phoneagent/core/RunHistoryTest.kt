package dev.phoneagent.core

import dev.phoneagent.core.run.RunHistory
import java.io.File
import java.nio.file.Files
import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RunHistoryTest {
    private fun withTempDir(block: (File) -> Unit) {
        val dir = Files.createTempDirectory("run-history-test").toFile()
        try {
            block(dir)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `archives previous last-run using yyyyMMdd-HHmmss start time and skips missing or empty file`() = withTempDir { dir ->
        val lastRun = File(dir, "last-run.txt")
        val runsDir = File(dir, "runs")

        RunHistory.archive(lastRun, runsDir, LocalDateTime.of(2026, 12, 8, 9, 5, 1))
        assertFalse(runsDir.exists())

        lastRun.writeText("")
        RunHistory.archive(lastRun, runsDir, LocalDateTime.of(2026, 12, 8, 9, 5, 2))
        assertTrue(runsDir.listFiles().orEmpty().isEmpty())

        lastRun.writeText("step1\nstep2\nEND 完成\n")
        RunHistory.archive(lastRun, runsDir, LocalDateTime.of(2026, 12, 8, 16, 21, 36))
        val archived = File(runsDir, "20261208-162136.txt")
        assertTrue(archived.isFile)
        assertEquals("step1\nstep2\nEND 完成\n", archived.readText())
    }

    @Test
    fun `keeps at most 20 archived runs and deletes oldest`() = withTempDir { dir ->
        val lastRun = File(dir, "last-run.txt")
        val runsDir = File(dir, "runs")
        val base = LocalDateTime.of(2026, 12, 8, 10, 0, 0)

        for (i in 1..25) {
            lastRun.writeText("run-$i\n")
            RunHistory.archive(lastRun, runsDir, base.plusSeconds(i.toLong()))
        }

        val names = runsDir.listFiles { f -> f.isFile && f.name.endsWith(".txt") }
            .orEmpty()
            .map { it.name }
            .sorted()
        assertEquals(20, names.size)
        assertEquals("20261208-100006.txt", names.first())
        assertEquals("20261208-100025.txt", names.last())
    }

    @Test
    fun `recentSummary shows latest 5 filenames and latest run tail without writing trace`() = withTempDir { dir ->
        val lastRun = File(dir, "last-run.txt")
        val runsDir = File(dir, "runs")
        assertEquals("暂无运行记录", RunHistory.recentSummary(lastRun, runsDir))

        val base = LocalDateTime.of(2026, 12, 8, 12, 0, 0)
        for (i in 1..6) {
            lastRun.writeText("r$i-1\nr$i-2\nr$i-3\nr$i-4\nEND r$i\n")
            RunHistory.archive(lastRun, runsDir, base.plusMinutes(i.toLong()))
        }
        lastRun.writeText("cur-1\ncur-2\ncur-3\ncur-4\nEND cur\n")

        val beforeCount = runsDir.listFiles().orEmpty().size
        val summary = RunHistory.recentSummary(lastRun, runsDir)
        assertEquals(beforeCount, runsDir.listFiles().orEmpty().size)

        val expected = listOf(
            "last-run.txt\ncur-1\ncur-2\ncur-3\ncur-4\nEND cur",
            "20261208-120600.txt\nr6-1\nr6-2\nr6-3",
            "20261208-120500.txt\nr5-1\nr5-2\nr5-3",
            "20261208-120400.txt\nr4-1\nr4-2\nr4-3",
            "20261208-120300.txt\nr3-1\nr3-2\nr3-3",
        ).joinToString("\n\n")
        assertEquals(expected, summary)
        assertTrue(summary.contains("cur-4"))
        assertFalse(summary.contains("r6-4"))
        assertFalse(summary.contains("20261208-120200.txt"))
    }

    @Test
    fun `latest run includes middle FAIL and tail once in source order`() = withTempDir { dir ->
        val lastRun = File(dir, "last-run.txt")
        val trace = "start\nstep2\nstep3\nstep4\nFAIL timeout\nstep6\nstep7\nstep8\nEND stopped\n"
        lastRun.writeText(trace)
        assertEquals(
            "last-run.txt\nstart\nstep2\nstep3\nFAIL timeout\nstep7\nstep8\nEND stopped",
            RunHistory.recentSummary(lastRun, File(dir, "runs")),
        )
        assertEquals(trace, lastRun.readText())
    }

    @Test
    fun `archive failure never throws`() = withTempDir { dir ->
        val lastRun = File(dir, "last-run.txt").apply { writeText("step1\nEND 完成\n") }
        // Make runsDir a regular file so mkdirs()/copyTo fails.
        val blockedRunsDir = File(dir, "runs").apply { writeText("not-a-directory") }

        RunHistory.archive(lastRun, blockedRunsDir, LocalDateTime.of(2026, 12, 8, 16, 30, 0))
        assertEquals("step1\nEND 完成\n", lastRun.readText())
        assertEquals("last-run.txt\nstep1\nEND 完成", RunHistory.recentSummary(lastRun, blockedRunsDir))
    }
}
