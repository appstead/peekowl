package app.peekowl.data

/** What the system's usage history tells about the phone, oldest first. */
sealed interface UsageRecord {
    val at: Long

    data class Opened(override val at: Long, val packageName: String) : UsageRecord
    data class Locked(override val at: Long) : UsageRecord
}

data class Opening(val at: Long, val packageName: String, val unlockAt: Long)

// The app under the lock screen resumes a moment before the unlock is heard.
const val UNLOCK_LEAD_MS = 2_000L

/**
 * Assigns each opened app to its unlock; [unlocks] ascend. Apps shown over the lock screen belong to none.
 * Moving between screens of one app counts once, and [home] only separates two openings of the same app.
 */
fun openingsByUnlock(records: List<UsageRecord>, unlocks: List<Long>, home: String?): List<Opening> {
    val openings = mutableListOf<Opening>()
    var lockedAt = 0L
    var previous: Pair<String, Long>? = null
    for (record in records) {
        when (record) {
            is UsageRecord.Locked -> lockedAt = record.at
            is UsageRecord.Opened -> {
                val unlockAt = unlocks.lastOrNull { it <= record.at + UNLOCK_LEAD_MS } ?: continue
                if (lockedAt > unlockAt) continue
                val current = record.packageName to unlockAt
                if (current != previous && record.packageName != home) {
                    openings += Opening(record.at, record.packageName, unlockAt)
                }
                previous = current
            }
        }
    }
    return openings
}
