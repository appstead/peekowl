package app.peekowl.data

import android.content.Context
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * Photos stay in private storage, named after the time of their unlock event.
 * Delete them only after the owner has entered the PIN.
 */
object Photos {
    private const val LIMIT_BYTES = 500L * 1024 * 1024

    private fun directory(context: Context) = File(context.filesDir, "photos")

    /** Only builds the path; [prepare] must have run before writing there. */
    fun file(context: Context, at: Long) = File(directory(context), "$at.jpg")

    /** A further shot of the same unlock; never listed by [times], and [keepSharper] removes it. */
    fun candidate(context: Context, at: Long, shot: Int) = File(directory(context), "$at.jpg.$shot")

    /**
     * Keeps the bigger of the two files as the photo of [at]. Same size and quality settings, so the
     * bigger JPEG holds more detail, which means less motion blur.
     */
    suspend fun keepSharper(context: Context, at: Long, candidate: File) {
        // Not cancellable: leaving the PIN screen must not strand a half-moved file.
        withContext(NonCancellable + Dispatchers.IO) {
            val photo = file(context, at)
            if (candidate.length() > photo.length()) candidate.renameTo(photo) else candidate.delete()
        }
    }

    /** Frees space by [photosToPrune]; the owner's own deletion with the PIN stays the only other way. */
    suspend fun prune(context: Context, seenAt: Long) {
        withContext(NonCancellable + Dispatchers.IO) {
            val stored = directory(context).listFiles().orEmpty().mapNotNull { file ->
                file.name.removeSuffix(".jpg").toLongOrNull()?.let { StoredPhoto(at = it, bytes = file.length()) }
            }
            photosToPrune(stored, LIMIT_BYTES, seenAt).forEach { file(context, it).delete() }
        }
    }

    suspend fun prepare(context: Context) {
        withContext(Dispatchers.IO) { directory(context).mkdirs() }
    }

    suspend fun exists(context: Context, at: Long): Boolean = withContext(Dispatchers.IO) { file(context, at).exists() }

    /** Clearing the log deletes the photos too, so it takes the PIN while any exists. */
    suspend fun clearNeedsPin(context: Context): Boolean = times(context).isNotEmpty()

    /** Event times that have a photo. */
    suspend fun times(context: Context): Set<Long> = withContext(Dispatchers.IO) {
        directory(context).list().orEmpty().mapNotNull { it.removeSuffix(".jpg").toLongOrNull() }.toSet()
    }

    suspend fun delete(context: Context, at: Long) {
        withContext(Dispatchers.IO) { file(context, at).delete() }
    }

    suspend fun clear(context: Context) {
        withContext(Dispatchers.IO) { directory(context).listFiles()?.forEach { it.delete() } }
    }
}
