package dev.phoneagent.app

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ImagePickerRangeTest {
    @Test fun includesAnchorAndEndpointInBothDirections() {
        assertEquals(listOf(2, 3, 4, 5), imagePickerRange(2, 5, 8).toList())
        assertEquals(listOf(2, 3, 4, 5), imagePickerRange(5, 2, 8).toList())
        assertEquals(listOf(3), imagePickerRange(3, 3, 8).toList())
    }

    @Test fun crossingRowsAndReversingKeepsPreviouslySelectedItems() {
        val selected = linkedSetOf(15)
        for (endpoint in listOf(7, 0, 3)) selected.addAll(imagePickerRange(5, endpoint, 16))
        assertEquals(setOf(15, 0, 1, 2, 3, 4, 5, 6, 7), selected)
        assertEquals(listOf(15, 5, 6, 7, 0, 1, 2, 3, 4), selected.toList())
    }

    @Test fun ignoresGapsAndPositionsInvalidatedByLibraryReload() {
        for ((anchor, endpoint, count) in listOf(Triple(0, -1, 8), Triple(-1, 0, 8),
            Triple(2, 8, 8), Triple(8, 2, 8), Triple(0, 0, 0))) {
            assertTrue(imagePickerRange(anchor, endpoint, count).isEmpty())
        }
    }
}
