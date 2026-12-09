package app.peekowl.data

/** A stored photo: the time of its unlock event and its size in bytes. */
data class StoredPhoto(val at: Long, val bytes: Long)

/**
 * The photos to delete so that the rest fit in [limitBytes]: the oldest first, and only those taken
 * at or before [seenAt], the owner's last visit. A photo the owner has not had a chance to see is never
 * removed, or repeated unlocks could push the evidence of earlier ones out.
 */
fun photosToPrune(photos: List<StoredPhoto>, limitBytes: Long, seenAt: Long): List<Long> {
    var total = photos.sumOf { it.bytes }
    val pruned = mutableListOf<Long>()
    for (photo in photos.filter { it.at <= seenAt }.sortedBy { it.at }) {
        if (total <= limitBytes) break
        total -= photo.bytes
        pruned += photo.at
    }
    return pruned
}
