package dev.phoneagent.core.site

import dev.phoneagent.core.progress.ProgressKey
import dev.phoneagent.core.progress.normalizeLegacyProgressKeys
import dev.phoneagent.core.run.ProgressTaskBlock
import java.net.URI
import java.util.Base64

fun submissionMarker(platform: String, instance: String, account: String): String =
    "m-" + Base64.getUrlEncoder().withoutPadding().encodeToString("$platform|$instance|$account".toByteArray(Charsets.UTF_8))

fun Submission.progressKey(): ProgressKey? = runCatching {
    val segment = URI(imagePath).path.split('/').single { it.startsWith("m-") }
    val parts = String(Base64.getUrlDecoder().decode(segment.removePrefix("m-")), Charsets.UTF_8).split('|', limit = 3)
    require(parts.size == 3 && parts.all { it.isNotBlank() } && taskId.isNotBlank())
    ProgressKey(parts[0], parts[2], taskId, parts[1])
}.getOrNull()

/** Keep local rows; only marked tasks with a successful site fetch use server completion. */
fun reconcileSubmissionProgress(
    blocks: List<ProgressTaskBlock>,
    snapshot: Map<String, String>,
    markerTasks: Set<String>,
    submissions: List<Submission>?,
): List<ProgressTaskBlock> {
    if (submissions == null) return blocks
    val done = submissions.mapNotNull { it.progressKey()?.serialize() }.toSet()
    val local = normalizeLegacyProgressKeys(snapshot).keys.map { it.split('|') }.filter { it.size == 4 }
    return blocks.map { block ->
        if (block.taskId !in markerTasks) return@map block
        val main = block.mainRows.map { row ->
            row.copy(done = ProgressKey(block.platform, row.account, block.taskId, row.instance).serialize() in done)
        }
        val slots = block.slotRows.map { row ->
            row.copy(done = local.any { parts ->
                parts[0] == block.platform && parts[1] == row.instance &&
                    ProgressKey(block.platform, parts[2], block.taskId, row.instance).serialize() in done
            })
        }
        block.copy(mainRows = main, slotRows = slots, doneCount = main.count { it.done } + slots.count { it.done }, totalCount = main.size + slots.size)
    }
}
