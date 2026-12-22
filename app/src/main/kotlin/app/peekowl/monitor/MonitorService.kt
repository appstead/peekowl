package app.peekowl.monitor

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import app.peekowl.R
import app.peekowl.data.Mode
import app.peekowl.data.Settings
import app.peekowl.data.UnlockDatabase
import app.peekowl.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Stays in the foreground to hear ACTION_USER_PRESENT, which manifest receivers do not get.
 *
 * Android 17 silently mutes background audio unless the service was started while the app was
 * visible. A start after reboot or a system restart is therefore marked "restricted", and the
 * notification asks the user to open the app.
 */
class MonitorService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var settings: Settings

    private val unlockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_USER_PRESENT -> onUnlock()
                Intent.ACTION_SCREEN_OFF -> scope.launch { AppLog.sync(this@MonitorService) }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        settings = Settings(this)
        // Exported because SystemUI sends this protected broadcast from outside the system UID.
        ContextCompat.registerReceiver(
            this,
            unlockReceiver,
            IntentFilter(Intent.ACTION_USER_PRESENT).apply { addAction(Intent.ACTION_SCREEN_OFF) },
            ContextCompat.RECEIVER_EXPORTED,
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val restricted = intent == null || intent.getBooleanExtra(EXTRA_RESTRICTED, false)
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(restricted), type)
        Watchdog.arm(this)
        Alerts.hide(this, Alerts.STOPPED)
        // A null intent is a restart after the system killed the process, and the PIN screen went with it.
        val lostLock = intent == null && settings.mode == Mode.PHOTO && settings.locked
        if (lostLock && PhotoGuard.canAskForPin(this)) PhotoGuard.lock(this, at = 0)
        if (!settings.mode.takesPhoto || PhotoGuard.isReady(this)) Alerts.hide(this, Alerts.PHOTO_BROKEN)
        // The quiet status text alone goes unseen for days, and the alarm stays silent all that time.
        if (restricted && settings.mode == Mode.SIGNAL) {
            Alerts.show(this, Alerts.MUTED, R.string.alert_muted)
        } else {
            Alerts.hide(this, Alerts.MUTED)
        }
        return START_STICKY
    }

    override fun onDestroy() {
        isRunning = false
        unregisterReceiver(unlockReceiver)
        Alerts.hide(this, Alerts.PHOTO_BROKEN)
        Alerts.hide(this, Alerts.MUTED)
        Alerts.hide(this, Alerts.STOPPED)
        Alarm.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun onUnlock() {
        val event = Unlocks.react(this, System.currentTimeMillis())
        scope.launch { UnlockDatabase.get(this@MonitorService).events().add(event) }
    }

    private fun notification(restricted: Boolean): Notification {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.channel_monitor), NotificationManager.IMPORTANCE_LOW),
        )
        val text = when {
            settings.mode == Mode.SILENT -> R.string.notification_silent
            settings.mode == Mode.PHOTO && PhotoGuard.isReady(this) -> R.string.notification_photo
            settings.mode == Mode.SILENT_PHOTO && PhotoGuard.isReady(this) -> R.string.notification_silent_photo
            settings.mode.takesPhoto -> R.string.notification_photo_missing
            restricted -> R.string.notification_reopen
            else -> R.string.notification_signal
        }
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_owl)
            .setColor(getColor(R.color.owl_accent))
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(text))
            .setContentIntent(open)
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val CHANNEL = "monitor"
        private const val NOTIFICATION_ID = 1
        private const val EXTRA_RESTRICTED = "restricted"

        var isRunning = false
            private set

        fun start(context: Context, restricted: Boolean = false) {
            val intent = Intent(context, MonitorService::class.java).putExtra(EXTRA_RESTRICTED, restricted)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, MonitorService::class.java))
        }

        fun setProtection(context: Context, on: Boolean) {
            Settings(context).enabled = on
            if (on) {
                start(context)
            } else {
                Watchdog.cancel(context)
                stop(context)
            }
        }
    }
}
