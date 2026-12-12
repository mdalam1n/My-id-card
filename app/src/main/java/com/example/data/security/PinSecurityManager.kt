package com.example.data.security

import android.content.Context
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom

sealed interface PinVerifyResult {
    data object Success : PinVerifyResult
    data class WrongPin(
        val attemptsRemaining: Int,
        val lockoutCount: Int
    ) : PinVerifyResult

    data class LockedOut(
        val remainingMillis: Long,
        val lockoutCount: Int
    ) : PinVerifyResult

    data object WipeRequired : PinVerifyResult
}

sealed interface ChangePinResult {
    data object Success : ChangePinResult
    data object InvalidOldPin : ChangePinResult
    data object InvalidNewPinFormat : ChangePinResult
    data object PinMismatch : ChangePinResult
}

data class LockStatus(
    val isSetupComplete: Boolean,
    val wrongAttempts: Int,
    val lockoutCount: Int,
    val lockoutEndMs: Long
) {
    val isCurrentlyLockedOut: Boolean
        get() = lockoutEndMs > System.currentTimeMillis()

    val remainingLockoutMillis: Long
        get() = (lockoutEndMs - System.currentTimeMillis()).coerceAtLeast(0L)
}

class PinSecurityManager(private val context: Context) {

    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun getLockStatus(): LockStatus {
        val isSetup = prefs.getBoolean(KEY_SETUP_COMPLETE, false)
        var wrongAttempts = prefs.getInt(KEY_WRONG_ATTEMPTS, 0)
        val lockoutCount = prefs.getInt(KEY_LOCKOUT_COUNT, 0)
        var lockoutEndMs = prefs.getLong(KEY_LOCKOUT_END_MS, 0L)

        // If a previous lockout timer has expired, clear the expired timer and reset round attempts
        if (lockoutEndMs > 0L && System.currentTimeMillis() >= lockoutEndMs) {
            lockoutEndMs = 0L
            wrongAttempts = 0
            prefs.edit()
                .putLong(KEY_LOCKOUT_END_MS, 0L)
                .putInt(KEY_WRONG_ATTEMPTS, 0)
                .apply()
        }

        return LockStatus(
            isSetupComplete = isSetup,
            wrongAttempts = wrongAttempts,
            lockoutCount = lockoutCount,
            lockoutEndMs = lockoutEndMs
        )
    }

    fun isSetupComplete(): Boolean {
        return prefs.getBoolean(KEY_SETUP_COMPLETE, false) &&
            !prefs.getString(KEY_PIN_HASH, null).isNullOrEmpty()
    }

    fun isValidSixDigitPin(pin: String): Boolean {
        return pin.length == 6 && pin.all { it.isDigit() }
    }

    fun completeInitialSetup(pin: String) {
        val salt = generateSalt()
        val hash = hashPin(pin, salt)
        prefs.edit()
            .putBoolean(KEY_SETUP_COMPLETE, true)
            .putString(KEY_PIN_SALT, salt)
            .putString(KEY_PIN_HASH, hash)
            .putInt(KEY_WRONG_ATTEMPTS, 0)
            .putInt(KEY_LOCKOUT_COUNT, 0)
            .putLong(KEY_LOCKOUT_END_MS, 0L)
            .commit()
    }

    fun verifyPin(pin: String): PinVerifyResult {
        val status = getLockStatus()
        if (status.isCurrentlyLockedOut) {
            return PinVerifyResult.LockedOut(
                remainingMillis = status.remainingLockoutMillis,
                lockoutCount = status.lockoutCount
            )
        }

        val storedSalt = prefs.getString(KEY_PIN_SALT, "") ?: ""
        val storedHash = prefs.getString(KEY_PIN_HASH, "") ?: ""
        val inputHash = hashPin(pin, storedSalt)

        if (storedHash.isNotEmpty() && MessageDigest.isEqual(
                storedHash.toByteArray(Charsets.UTF_8),
                inputHash.toByteArray(Charsets.UTF_8)
            )
        ) {
            // Reset all error counters on successful unlock
            prefs.edit()
                .putInt(KEY_WRONG_ATTEMPTS, 0)
                .putInt(KEY_LOCKOUT_COUNT, 0)
                .putLong(KEY_LOCKOUT_END_MS, 0L)
                .commit()
            return PinVerifyResult.Success
        }

        // Wrong PIN entered
        val newWrongAttempts = status.wrongAttempts + 1
        if (newWrongAttempts >= MAX_ATTEMPTS_PER_ROUND) {
            if (status.lockoutCount < MAX_LOCKOUT_CYCLES) {
                val newLockoutCount = status.lockoutCount + 1
                val newLockoutEnd = System.currentTimeMillis() + LOCKOUT_DURATION_MS
                prefs.edit()
                    .putInt(KEY_WRONG_ATTEMPTS, 0)
                    .putInt(KEY_LOCKOUT_COUNT, newLockoutCount)
                    .putLong(KEY_LOCKOUT_END_MS, newLockoutEnd)
                    .commit()
                return PinVerifyResult.LockedOut(
                    remainingMillis = LOCKOUT_DURATION_MS,
                    lockoutCount = newLockoutCount
                )
            } else {
                // 4th cycle failed after 3 full 5-minute lockouts -> trigger immediate wipe & restore
                return PinVerifyResult.WipeRequired
            }
        } else {
            prefs.edit()
                .putInt(KEY_WRONG_ATTEMPTS, newWrongAttempts)
                .commit()
            return PinVerifyResult.WrongPin(
                attemptsRemaining = MAX_ATTEMPTS_PER_ROUND - newWrongAttempts,
                lockoutCount = status.lockoutCount
            )
        }
    }

    fun changePin(oldPin: String, newPin: String, confirmNewPin: String): ChangePinResult {
        if (!isValidSixDigitPin(newPin)) {
            return ChangePinResult.InvalidNewPinFormat
        }
        if (newPin != confirmNewPin) {
            return ChangePinResult.PinMismatch
        }
        val storedSalt = prefs.getString(KEY_PIN_SALT, "") ?: ""
        val storedHash = prefs.getString(KEY_PIN_HASH, "") ?: ""
        val oldHash = hashPin(oldPin, storedSalt)

        if (storedHash.isEmpty() || !MessageDigest.isEqual(
                storedHash.toByteArray(Charsets.UTF_8),
                oldHash.toByteArray(Charsets.UTF_8)
            )
        ) {
            return ChangePinResult.InvalidOldPin
        }

        val newSalt = generateSalt()
        val newHash = hashPin(newPin, newSalt)
        prefs.edit()
            .putString(KEY_PIN_SALT, newSalt)
            .putString(KEY_PIN_HASH, newHash)
            .commit()

        return ChangePinResult.Success
    }

    fun clearAllSecurityData() {
        prefs.edit().clear().commit()
    }

    private fun generateSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    private fun hashPin(pin: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val input = "$salt:$pin".toByteArray(Charsets.UTF_8)
        val hashedBytes = digest.digest(input)
        return Base64.encodeToString(hashedBytes, Base64.NO_WRAP)
    }

    companion object {
        private const val PREFS_NAME = "personal_doc_security_prefs"
        private const val KEY_SETUP_COMPLETE = "is_setup_complete"
        private const val KEY_PIN_SALT = "pin_salt"
        private const val KEY_PIN_HASH = "pin_hash"
        private const val KEY_WRONG_ATTEMPTS = "wrong_attempts"
        private const val KEY_LOCKOUT_COUNT = "lockout_count"
        private const val KEY_LOCKOUT_END_MS = "lockout_end_ms"

        const val MAX_ATTEMPTS_PER_ROUND = 3
        const val MAX_LOCKOUT_CYCLES = 3
        const val LOCKOUT_DURATION_MS = 5L * 60L * 1000L // 5 minutes
    }
}
