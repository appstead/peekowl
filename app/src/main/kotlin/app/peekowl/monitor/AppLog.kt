package app.peekowl.monitor

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Process
import app.peekowl.data.AppOpen
import app.peekowl.data.Settings
import app.peekowl.data.UNLOCK_LEAD_MS
import app.peekowl.data.UnlockDatabase
import app.peekowl.data.UsageRecord
import app.peekowl.data.openingsByUnlock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Copies the apps opened after each unlock from the system's usage history, which Android keeps for a few
 * days. Reading it afterwards needs no polling, and catches up on time when the app was not running.
 */
object AppLog {
    fun hasAccess(context: Context): Boolean =
        context.getSystemService(AppOpsManager::class.java)
            .unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName) ==
            AppOpsManager.MODE_ALLOWED

    fun setEnabled(context: Context, on: Boolean) {
        val settings = Settings(context)
        settings.appsLoggedUntil = System.currentTimeMillis()
        settings.logApps = on
    }

    suspend fun sync(context: Context) {
        withContext(Dispatchers.IO) {
            val settings = Settings(context)
            if (!settings.logApps || !hasAccess(context)) return@withContext
            val dao = UnlockDatabase.get(context).events()
            val now = System.currentTimeMillis()
            // From the start of the last copied session: its final events may have been reported late.
            val from = dao.lastUnlock(settings.appsLoggedUntil) ?: settings.appsLoggedUntil
            val openings = openingsByUnlock(
                records = usage(context, from - UNLOCK_LEAD_MS, now),
                unlocks = dao.unlocksSince(from),
                home = homePackage(context),
            )
            val labels = openings.map { it.packageName }.distinct().associateWith { label(context, it) }
            dao.addApps(openings.map { AppOpen(it.at, it.packageName, labels.getValue(it.packageName), it.unlockAt) })
            settings.appsLoggedUntil = now
        }
    }

    private fun usage(context: Context, from: Long, to: Long): List<UsageRecord> {
        // Null until the first unlock after a reboot.
        val events: UsageEvents = context.getSystemService(UsageStatsManager::class.java).queryEvents(from, to)
            ?: return emptyList()
        val event = UsageEvents.Event()
        return buildList {
            while (events.getNextEvent(event)) {
                when (event.eventType) {
                    UsageEvents.Event.KEYGUARD_SHOWN -> add(UsageRecord.Locked(event.timeStamp))
                    // PeekOwl's own screens come up by themselves after an unlock.
                    UsageEvents.Event.ACTIVITY_RESUMED -> if (event.packageName != context.packageName) {
                        add(UsageRecord.Opened(event.timeStamp, event.packageName))
                    }
                }
            }
        }
    }

    private fun homePackage(context: Context): String? = context.packageManager
        .resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY)
        ?.activityInfo?.packageName

    private fun label(context: Context, packageName: String): String = try {
        val packages = context.packageManager
        packages.getApplicationLabel(packages.getApplicationInfo(packageName, 0)).toString()
    } catch (_: PackageManager.NameNotFoundException) {
        packageName // uninstalled since, or without a launcher icon and so hidden from this app
    }
}
