package app.peekowl.ui

import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Log
import app.peekowl.R
import app.peekowl.data.Settings
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * Fingerprint as a shortcut for the PIN. Android cannot tell whose finger it was: every enrolled one
 * passes. A Keystore key that dies on new enrollment switches the shortcut off when a finger is added.
 */
object Fingerprint {
    private const val STORE = "AndroidKeyStore"
    private const val ALIAS = "fingerprint"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    fun isAvailable(context: Context): Boolean {
        val manager = context.getSystemService(BiometricManager::class.java) ?: return false
        val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)
        } else {
            @Suppress("DEPRECATION")
            manager.canAuthenticate()
        }
        return result == BiometricManager.BIOMETRIC_SUCCESS
    }

    /** Trusts the fingers enrolled right now. */
    fun enable(context: Context): Boolean = try {
        val spec = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true)
            .build()
        KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, STORE).apply { init(spec) }.generateKey()
        Settings(context).fingerprint = true
        true
    } catch (error: GeneralSecurityException) {
        Log.w("PeekOwl", "Fingerprint key not created", error)
        false
    }

    /**
     * Shows the system prompt. Returns false when the shortcut cannot be used, switching it off if the
     * key is gone, so the next attempt to use it needs the owner to turn it on again.
     */
    fun ask(context: Context, cancel: CancellationSignal, onSuccess: () -> Unit): Boolean {
        val cipher = try {
            val key = KeyStore.getInstance(STORE).apply { load(null) }.getKey(ALIAS, null) as SecretKey?
            if (key == null) {
                Settings(context).fingerprint = false
                return false
            }
            Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key) }
        } catch (error: KeyPermanentlyInvalidatedException) {
            Log.w("PeekOwl", "A fingerprint was added; the shortcut is off", error)
            Settings(context).fingerprint = false
            return false
        } catch (error: GeneralSecurityException) {
            Log.w("PeekOwl", "Fingerprint key not usable", error)
            return false
        }
        val executor = context.mainExecutor
        BiometricPrompt.Builder(context)
            .setTitle(context.getString(R.string.app_name))
            .setNegativeButton(context.getString(R.string.use_pin), executor) { _, _ -> }
            .build()
            .authenticate(
                BiometricPrompt.CryptoObject(cipher),
                cancel,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        // Using the key proves the success is real, not just a callback.
                        try {
                            checkNotNull(result.cryptoObject?.cipher).doFinal(byteArrayOf(0))
                            onSuccess()
                        } catch (error: GeneralSecurityException) {
                            Log.w("PeekOwl", "Fingerprint not confirmed", error)
                        }
                    }
                },
            )
        return true
    }
}
