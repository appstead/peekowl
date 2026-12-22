package app.peekowl.data

import android.content.Context
import android.os.SystemClock
import android.provider.Settings as SystemSettings
import android.util.Base64
import androidx.core.content.edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.LocalTime
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

enum class Mode {
    SILENT, SIGNAL, PHOTO, SILENT_PHOTO;

    val takesPhoto: Boolean get() = this == PHOTO || this == SILENT_PHOTO
}

class Settings(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val resolver = context.applicationContext.contentResolver

    var enabled: Boolean
        get() = prefs.getBoolean("enabled", false)
        set(value) = prefs.edit { putBoolean("enabled", value) }

    var mode: Mode
        get() = Mode.entries.firstOrNull { it.name == prefs.getString("mode", null) } ?: Mode.SILENT
        set(value) = prefs.edit { putString("mode", value.name) }

    /** True from a photo-mode unlock until the right PIN is entered. */
    var locked: Boolean
        get() = prefs.getBoolean("locked", false)
        set(value) = prefs.edit { putBoolean("locked", value) }

    /** Event time of a photo-mode unlock whose photo is not taken yet; 0 when none is owed. */
    var pendingPhotoAt: Long
        get() = prefs.getLong("pending_photo_at", 0)
        set(value) = prefs.edit { putLong("pending_photo_at", value) }

    /** How long photo mode leaves the owner alone after the PIN on the lock screen; 0 turns it off. */
    var ownerPauseMinutes: Int
        get() = prefs.getInt("owner_pause_minutes", 5)
        set(value) = prefs.edit { putInt("owner_pause_minutes", value) }

    /** Seconds between an unlock and the alarm, in which the owner can cancel it; 0 sounds at once. */
    var sirenDelaySeconds: Int
        get() = prefs.getInt("siren_delay", 0)
        set(value) = prefs.edit { putInt("siren_delay", value) }

    var sirenSeconds: Int
        get() = prefs.getInt("siren_seconds", 3)
        set(value) = prefs.edit { putInt("siren_seconds", value) }

    /** Uri of the chosen alarm sound; null plays the system default. */
    var sirenSound: String?
        get() = prefs.getString("siren_sound", null)
        set(value) = prefs.edit { putString("siren_sound", value) }

    var scheduleEnabled: Boolean
        get() = prefs.getBoolean("schedule_enabled", false)
        set(value) = prefs.edit { putBoolean("schedule_enabled", value) }

    /** Minutes of the day, local time. */
    var scheduleFrom: Int
        get() = prefs.getInt("schedule_from", 22 * 60)
        set(value) = prefs.edit { putInt("schedule_from", value) }

    var scheduleTo: Int
        get() = prefs.getInt("schedule_to", 7 * 60)
        set(value) = prefs.edit { putInt("schedule_to", value) }

    /** False outside the schedule, when unlocks are only recorded. */
    fun isScheduledNow(now: LocalTime = LocalTime.now()): Boolean =
        !scheduleEnabled || inWindow(now.hour * 60 + now.minute, scheduleFrom, scheduleTo)

    /** Whether the apps opened after each unlock go into the log. */
    var logApps: Boolean
        get() = prefs.getBoolean("log_apps", false)
        set(value) = prefs.edit { putBoolean("log_apps", value) }

    /** Up to when the opened apps have been copied from the system's usage history. */
    var appsLoggedUntil: Long
        get() = prefs.getLong("apps_logged_until", 0)
        set(value) = prefs.edit { putLong("apps_logged_until", value) }

    /** Whether a fingerprint may stand in for the PIN where nothing gets deleted or changed. */
    var fingerprint: Boolean
        get() = prefs.getBoolean("fingerprint", false)
        set(value) = prefs.edit { putBoolean("fingerprint", value) }

    /** When the app was last opened, for the summary shown on the next visit. */
    var lastSeenAt: Long
        get() = prefs.getLong("last_seen_at", 0)
        set(value) = prefs.edit { putLong("last_seen_at", value) }

    val hasPin: Boolean get() = prefs.contains("pin_hash")

    suspend fun setPin(pin: String) = withContext(Dispatchers.Default) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hashed = hash(pin, salt)
        prefs.edit {
            putString("pin_salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            putString("pin_hash", Base64.encodeToString(hashed, Base64.NO_WRAP))
        }
    }

    /** Stored, so restarting the app or the phone does not reset them. */
    private var attempts: PinAttempts
        get() = PinAttempts(
            failures = prefs.getInt("pin_failures", 0),
            series = prefs.getInt("pin_series", 0),
            pausedUntil = prefs.getLong("pin_paused_until_boot_clock", 0),
            boot = prefs.getInt("pin_boot", 0),
        )
        set(value) = prefs.edit {
            putInt("pin_failures", value.failures)
            putInt("pin_series", value.series)
            putLong("pin_paused_until_boot_clock", value.pausedUntil)
            putInt("pin_boot", value.boot)
            remove("pin_paused_until") // the wall-clock pause of 0.1.0, which a changed clock could end
        }

    /** Attempts on this boot's clock; saved once moved to it, so the repeated pause does not slide. */
    private fun currentAttempts(now: Long): PinAttempts {
        val stored = attempts
        val boot = SystemSettings.Global.getInt(resolver, SystemSettings.Global.BOOT_COUNT, 0)
        return stored.onBoot(boot, now).also { if (it != stored) attempts = it }
    }

    /** How long PIN entry stays blocked after too many wrong attempts; 0 when it is open. */
    fun pinPauseLeft(): Long {
        val now = SystemClock.elapsedRealtime()
        return currentAttempts(now).pauseLeft(now)
    }

    /** The attempt is counted inside the block, so cancelling the caller cannot skip it. */
    suspend fun checkPin(pin: String): Boolean = withContext(Dispatchers.Default) {
        val now = SystemClock.elapsedRealtime()
        val current = currentAttempts(now)
        if (current.pauseLeft(now) > 0) return@withContext false
        val correct = matches(pin)
        attempts = current.after(correct, now)
        correct
    }

    private fun matches(pin: String): Boolean {
        val salt = Base64.decode(prefs.getString("pin_salt", null) ?: return false, Base64.NO_WRAP)
        val expected = Base64.decode(prefs.getString("pin_hash", null) ?: return false, Base64.NO_WRAP)
        return MessageDigest.isEqual(expected, hash(pin, salt))
    }

    private fun hash(pin: String, salt: ByteArray): ByteArray = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        .generateSecret(PBEKeySpec(pin.toCharArray(), salt, 10_000, 256))
        .encoded
}

/** Start included, end excluded; a window may cross midnight, and equal ends mean the whole day. */
fun inWindow(minute: Int, from: Int, to: Int): Boolean = when {
    from == to -> true
    from < to -> minute in from until to
    else -> minute >= from || minute < to
}
