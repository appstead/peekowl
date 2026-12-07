package app.peekowl.monitor

import android.content.Context
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Handler
import android.os.Looper
import androidx.core.net.toUri

/** Plays an alarm sound for a while, on the alarm stream so silent mode does not mute it. */
class Siren {
    private val handler = Handler(Looper.getMainLooper())
    private var ringtone: Ringtone? = null
    private val stopTask = Runnable { stop() }

    /** [sound] is a stored Uri; null, or a sound that is gone, plays the system default. */
    fun play(context: Context, sound: String?, durationMs: Long) {
        stop()
        val chosen = sound?.let { RingtoneManager.getRingtone(context, it.toUri()) }
        ringtone = (chosen ?: default(context))?.apply {
            audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            isLooping = true // a short sound must still last the whole duration
            play()
        }
        handler.postDelayed(stopTask, durationMs)
    }

    fun stop() {
        handler.removeCallbacks(stopTask)
        ringtone?.stop()
        ringtone = null
    }

    private fun default(context: Context): Ringtone? =
        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)?.let { RingtoneManager.getRingtone(context, it) }
}
