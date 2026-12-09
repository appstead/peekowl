package app.peekowl.data

import org.junit.Assert.assertEquals
import org.junit.Test

class PhotoQuotaTest {
    private val mb = 1024L * 1024

    private fun photos(vararg at: Long) = at.map { StoredPhoto(at = it, bytes = mb) }

    @Test
    fun `photos within the limit are all kept`() {
        val pruned = photosToPrune(photos(1, 2, 3), limitBytes = 3 * mb, seenAt = 10)

        assertEquals(emptyList<Long>(), pruned)
    }

    @Test
    fun `the oldest seen photos go first until the rest fit`() {
        val pruned = photosToPrune(photos(3, 1, 2, 4), limitBytes = 2 * mb, seenAt = 10)

        assertEquals(listOf(1L, 2L), pruned)
    }

    @Test
    fun `a photo taken after the last visit is never pruned`() {
        val pruned = photosToPrune(photos(1, 2, 20, 30), limitBytes = 0, seenAt = 10)

        assertEquals(listOf(1L, 2L), pruned)
    }

    @Test
    fun `nothing is pruned before the owner has ever visited`() {
        val pruned = photosToPrune(photos(1, 2, 3), limitBytes = 0, seenAt = 0)

        assertEquals(emptyList<Long>(), pruned)
    }

    @Test
    fun `a photo taken exactly at the last visit counts as seen`() {
        val pruned = photosToPrune(photos(10), limitBytes = 0, seenAt = 10)

        assertEquals(listOf(10L), pruned)
    }
}
