package app.peekowl.monitor

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.peekowl.data.Mode
import app.peekowl.data.Settings
import app.peekowl.data.UnlockDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val settings = Settings(context)
        if (!settings.enabled) return
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED -> {
                MonitorService.start(context, restricted = true)
                // Delivered only after the first unlock, which no service was running to hear.
                val event = Unlocks.react(context, System.currentTimeMillis())
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        UnlockDatabase.get(context).events().add(event)
                    } finally {
                        pending.finish()
                    }
                }
            }
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                MonitorService.start(context, restricted = true)
                // Updating the app must not be a way past the PIN screen.
                val stillLocked = settings.mode == Mode.PHOTO && settings.locked
                if (stillLocked && PhotoGuard.canAskForPin(context)) PhotoGuard.lock(context, at = 0)
            }
        }
    }
}
