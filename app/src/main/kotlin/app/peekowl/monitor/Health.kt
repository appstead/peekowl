package app.peekowl.monitor

import android.content.Context
import android.os.PowerManager
import android.provider.Settings as SystemSettings
import androidx.core.app.NotificationManagerCompat
import app.peekowl.data.Mode
import app.peekowl.data.Settings

enum class Problem { STOPPED, CAMERA, OVERLAY, PIN, CALLS, NOTIFICATIONS, BATTERY, USAGE }

/** What keeps a switched-on protection from working fully. */
object Health {
    /** Set when the app is opened and finds that protection had not been running. */
    var foundStopped = false

    fun problems(context: Context): List<Problem> {
        val settings = Settings(context)
        val photo = settings.mode.takesPhoto
        // The modes that put a screen in front of the user after an unlock.
        val asksForPin = settings.mode == Mode.PHOTO || (settings.mode == Mode.SIGNAL && settings.sirenDelaySeconds > 0)
        return Problem.entries.filter { problem ->
            when (problem) {
                Problem.STOPPED -> foundStopped
                Problem.CAMERA -> photo && !PhotoGuard.hasCamera(context)
                Problem.OVERLAY -> photo && !SystemSettings.canDrawOverlays(context)
                Problem.PIN -> !settings.hasPin
                Problem.CALLS -> asksForPin && !PhotoGuard.seesCalls(context)
                Problem.NOTIFICATIONS -> !NotificationManagerCompat.from(context).areNotificationsEnabled()
                Problem.BATTERY -> !context.getSystemService(PowerManager::class.java)
                    .isIgnoringBatteryOptimizations(context.packageName)
                Problem.USAGE -> settings.logApps && !AppLog.hasAccess(context)
            }
        }
    }
}
