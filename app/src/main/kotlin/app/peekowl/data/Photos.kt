package app.peekowl.data

import android.content.Context
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Photos stay in private storage, named after the time of their unlock event.
 * Delete them only after the owner has entered the PIN.
 */
object Photos {
    private fun directory(context: Context) = File(context.filesDir, "photos")

    /** Only builds the path; [prepare] must have run before writing there. */
    fun file(context: Context, at: Long) = File(directory(context), "$at.jpg")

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
