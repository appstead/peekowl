package app.peekowl.monitor

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import app.peekowl.R
import app.peekowl.data.Settings

/** What to do about a service that should be running; see [revival]. */
enum class Revival { NONE, RESTART, WARN }

/**
 * Android may start a foreground service from the background only if the user turned battery optimisation
 * off for the app; otherwise the owner has to be told, since nothing else notices the service is gone.
 */
fun revival(enabled: Boolean, running: Boolean, batteryExempt: Boolean): Revival = when {
    !enabled || running -> Revival.NONE
    batteryExempt -> Revival.RESTART
    else -> Revival.WARN
}

/**
 * Brings protection back after the system killed the process and did not restart the service. The alarm
 * outlives the process; the unlocks before it fires are lost, which nothing can prevent.
 */
object Watchdog {
    private const val INTERVAL_MS = 15 * 60 * 1000L

    fun arm(context: Context) {
        context.getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(
            AlarmManager.ELAPSED_REALTIME_WAKEUP,
            SystemClock.elapsedRealtime() + INTERVAL_MS,
            pendingIntent(context),
        )
    }

    fun cancel(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(pendingIntent(context))
    }

    internal fun check(context: Context) {
        val enabled = Settings(context).enabled
        // The alarm fires once, so each check schedules the next one.
        if (enabled) arm(context)
        val exempt = context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)
        when (revival(enabled, MonitorService.isRunning, exempt)) {
            Revival.NONE -> Unit
            Revival.RESTART -> try {
                MonitorService.start(context, restricted = true)
            } catch (e: IllegalStateException) {
                Log.w("PeekOwl", "The system refused to restart the service", e)
                warn(context)
            }
            Revival.WARN -> warn(context)
        }
    }

    private fun warn(context: Context) {
        val shown = context.getSystemService(NotificationManager::class.java).activeNotifications
            .any { it.id == Alerts.STOPPED }
        // Showing it again every interval would sound each time.
        if (!shown) Alerts.show(context, Alerts.STOPPED, R.string.alert_stopped)
    }

    private fun pendingIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, WatchdogReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}

class WatchdogReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = Watchdog.check(context)
}
