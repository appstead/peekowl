package app.peekowl.data

import android.content.Context
import android.util.Base64
import androidx.core.content.edit
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class Mode { SILENT, SIGNAL, PHOTO }

class Settings(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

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

    val hasPin: Boolean get() = prefs.contains("pin_hash")

    suspend fun setPin(pin: String) = withContext(Dispatchers.Default) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hashed = hash(pin, salt)
        prefs.edit {
            putString("pin_salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            putString("pin_hash", Base64.encodeToString(hashed, Base64.NO_WRAP))
        }
    }

    /** How long PIN entry stays blocked after too many wrong attempts; 0 when it is open. */
    fun pinPauseLeft(): Long =
        // Clamped, so moving the clock back cannot stretch the pause.
        (prefs.getLong("pin_paused_until", 0) - System.currentTimeMillis()).coerceIn(0, PIN_PAUSE_MS)

    /**
     * Counts wrong attempts. Stored, so restarting the app or the phone does not reset them.
     * The attempt is counted inside the block, so cancelling the caller cannot skip it.
     */
    suspend fun checkPin(pin: String): Boolean = withContext(Dispatchers.Default) {
        if (pinPauseLeft() > 0) return@withContext false
        val correct = matches(pin)
        val failures = if (correct) 0 else prefs.getInt("pin_failures", 0) + 1
        prefs.edit {
            if (failures >= PIN_ATTEMPTS) {
                putLong("pin_paused_until", System.currentTimeMillis() + PIN_PAUSE_MS)
                remove("pin_failures")
            } else {
                putInt("pin_failures", failures)
            }
        }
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

    private companion object {
        const val PIN_ATTEMPTS = 5
        const val PIN_PAUSE_MS = 30_000L
    }
}
