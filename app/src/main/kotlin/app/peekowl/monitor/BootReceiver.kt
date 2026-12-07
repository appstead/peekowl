package app.peekowl.monitor

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.peekowl.data.Mode
import app.peekowl.data.Settings

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val expected = intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
        val settings = Settings(context)
        if (!expected || !settings.enabled) return
        MonitorService.start(context, restricted = true)
        // Restarting the phone must not be a way past the PIN screen.
        val stillLocked = settings.mode == Mode.PHOTO && settings.locked
        if (stillLocked && PhotoGuard.canAskForPin(context)) PhotoGuard.lock(context, at = 0)
    }
}
