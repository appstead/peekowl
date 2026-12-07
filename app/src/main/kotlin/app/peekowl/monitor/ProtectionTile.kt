package app.peekowl.monitor

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import app.peekowl.data.Settings
import app.peekowl.ui.MainActivity

/**
 * Shows whether protection is on and toggles it through the app: that asks for the PIN, and a service
 * started from a visible activity keeps its sound on Android 17.
 */
class ProtectionTile : TileService() {
    override fun onStartListening() {
        qsTile?.apply {
            state = if (Settings(this@ProtectionTile).enabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            updateTile()
        }
    }

    override fun onClick() {
        if (isLocked) unlockAndRun(::openApp) else openApp()
    }

    @SuppressLint("StartActivityAndCollapseDeprecated") // the replacement exists only from API 34
    private fun openApp() {
        // A field rather than an intent extra: MainActivity is exported, and other apps must not toggle.
        requestedAt = SystemClock.elapsedRealtime()
        // An open app is reused, not stacked on top of itself.
        val intent = Intent(this, MainActivity::class.java).addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE))
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    companion object {
        private const val REQUEST_LIFETIME_MS = 60_000L
        private var requestedAt = 0L

        fun hasToggleRequest() = requestedAt != 0L && SystemClock.elapsedRealtime() - requestedAt < REQUEST_LIFETIME_MS

        /** True once per tap, and only if the owner got into the app soon after it. */
        fun takeToggleRequest(): Boolean = hasToggleRequest().also { requestedAt = 0 }
    }
}
