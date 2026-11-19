package dev.phoneagent.core

import dev.phoneagent.core.media.BinaryTransport
import dev.phoneagent.core.media.ImageInbox
import dev.phoneagent.core.media.MediaLibrary
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Records every save/delete call; never touches a real store. */
private class FakeMediaLibrary(private val onSave: (String) -> Result<String> = { Result.success("content://fake/$it") }) : MediaLibrary {
    val saved = mutableListOf<String>()
    val deleted = mutableListOf<String>()
    var deleteReturns = true

    override fun saveImage(bytes: ByteArray, displayName: String): Result<String> {
        saved += displayName
        return onSave(displayName)
    }

    override fun deleteImage(handle: String): Boolean {
        deleted += handle
        return deleteReturns
    }
}

/** Scripted download: never hits the network. */
private class FakeImageTransport(private val onGet: (String) -> Result<ByteArray> = { Result.success(byteArrayOf(1, 2, 3)) }) : BinaryTransport {
    val requested = mutableListOf<String>()
    override fun get(url: String): Result<ByteArray> {
        requested += url
        return onGet(url)
    }
}

class ImageInboxTest {
    @Test
    fun `a staged name follows the rule and two runs of the same task never collide`() {
        val library = FakeMediaLibrary()
        val inbox = ImageInbox(library, FakeImageTransport())
        val first = inbox.stage("task-test-1", "https://example.test/code.jpg", now = 1_700_000_000_000L)
        val second = inbox.stage("task-test-1", "https://example.test/code.jpg", now = 1_700_000_001_000L)
        assertTrue(first.isSuccess, first.toString())
        assertTrue(second.isSuccess, second.toString())
        val pattern = Regex("""^task-test-1-\d{8}-\d{6}\.jpg$""")
        assertEquals(2, library.saved.size)
        library.saved.forEach { name -> assertTrue(pattern.matches(name), name) }
        assertNotEquals(library.saved[0], library.saved[1])
    }

    @Test
    fun `a download failure is a failure that never reaches saveImage`() {
        val library = FakeMediaLibrary()
        val boom = RuntimeException("network down")
        val inbox = ImageInbox(library, FakeImageTransport { Result.failure(boom) })
        val result = inbox.stage("task-test-1", "https://example.test/code.jpg", now = 1_700_000_000_000L)
        assertTrue(result.isFailure)
        assertEquals(boom, result.exceptionOrNull())
        assertEquals(emptyList(), library.saved)
    }

    @Test
    fun `a save failure is a failure that carries the original reason`() {
        val diskFull = IllegalStateException("disk full")
        val library = FakeMediaLibrary(onSave = { Result.failure(diskFull) })
        val inbox = ImageInbox(library, FakeImageTransport())
        val result = inbox.stage("task-test-1", "https://example.test/code.jpg", now = 1_700_000_000_000L)
        assertTrue(result.isFailure)
        assertEquals(diskFull, result.exceptionOrNull())
    }

    @Test
    fun `release deletes by handle and the inbox keeps no handle of its own`() {
        val library = FakeMediaLibrary()
        val inbox = ImageInbox(library, FakeImageTransport())
        val handle = inbox.stage("task-test-1", "https://example.test/code.jpg", now = 1_700_000_000_000L).getOrThrow()
        assertTrue(inbox.release(handle))
        assertEquals(listOf(handle), library.deleted)

        // ImageInbox stores nothing itself: a failing delete for a different, unrelated handle
        // is just the library's answer, not state left over from the previous release.
        library.deleteReturns = false
        assertFalse(inbox.release("content://fake/other"))
        assertEquals(listOf(handle, "content://fake/other"), library.deleted)
    }
}
