package app.peekowl.monitor

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.annotation.StringRes
import androidx.core.app.NotificationCompat
import app.peekowl.R
import app.peekowl.ui.MainActivity

/** Notifications that ask the owner to act, unlike the quiet status of the running service. */
object Alerts {
    private const val CHANNEL = "alerts"

    // The service's own status notification uses id 1.
    const val PHOTO_BROKEN = 2
    const val MUTED = 3
    const val STOPPED = 4

    fun show(context: Context, id: Int, @StringRes text: Int) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.channel_alerts), NotificationManager.IMPORTANCE_DEFAULT),
        )
        val open = PendingIntent.getActivity(
            context,
            id,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val alert = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_owl)
            .setColor(context.getColor(R.color.owl_accent))
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(context.getString(text))
            .setStyle(NotificationCompat.BigTextStyle().bigText(context.getString(text)))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        manager.notify(id, alert)
    }

    fun hide(context: Context, id: Int) {
        context.getSystemService(NotificationManager::class.java).cancel(id)
    }
}
