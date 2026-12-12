package com.example.smartspend.utils

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import android.util.Base64
import androidx.core.content.edit
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Quản lý khóa ứng dụng (FR08, FR16).
 *
 * - Không bao giờ lưu mã PIN, chỉ lưu bản băm PBKDF2 kèm salt ngẫu nhiên.
 * - Mã 4 số chỉ có 10.000 khả năng, nên lớp bảo vệ chính là giới hạn số lần thử.
 *
 * Các hàm băm tốn khoảng 0,1 giây, cần gọi ngoài main thread.
 */
class PinManager(
    context: Context,
    private val elapsedRealtime: () -> Long = SystemClock::elapsedRealtime
) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(AppPrefs.NAME, Context.MODE_PRIVATE)

    val isEnabled: Boolean
        get() = prefs.getBoolean(KEY_ENABLED, false) &&
            (prefs.contains(KEY_HASH) || prefs.contains(KEY_LEGACY_PIN))

    var isBiometricEnabled: Boolean
        get() = isEnabled && prefs.getBoolean(KEY_BIOMETRIC, false)
        set(value) = prefs.edit { putBoolean(KEY_BIOMETRIC, value) }

    fun setPin(pin: String) {
        require(pin.length == PIN_LENGTH && pin.all { it in '0'..'9' }) { "Mã PIN phải gồm 4 chữ số" }
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        prefs.edit(commit = true) {
            putString(KEY_SALT, salt.encode())
            putString(KEY_HASH, hash(pin, salt).encode())
            putBoolean(KEY_ENABLED, true)
            remove(KEY_LEGACY_PIN)
            clearFailures()
        }
    }

    fun disable() = prefs.edit(commit = true) {
        remove(KEY_HASH)
        remove(KEY_SALT)
        remove(KEY_LEGACY_PIN)
        putBoolean(KEY_ENABLED, false)
        putBoolean(KEY_BIOMETRIC, false)
        clearFailures()
    }

    /** Kiểm tra mã PIN. Luôn trả về false trong thời gian bị tạm khóa. */
    @Synchronized
    fun verify(pin: String): Boolean {
        migrateLegacyPin()
        if (lockoutRemainingMs() > 0) return false
        val salt = prefs.getString(KEY_SALT, null)?.decode() ?: return false
        val expected = prefs.getString(KEY_HASH, null)?.decode() ?: return false

        if (MessageDigest.isEqual(hash(pin, salt), expected)) {
            prefs.edit(commit = true) { clearFailures() }
            return true
        }
        val failures = prefs.getInt(KEY_FAILURES, 0) + 1
        prefs.edit(commit = true) {
            putInt(KEY_FAILURES, failures)
            putLong(KEY_LOCK_START, elapsedRealtime())
        }
        return false
    }

    /**
     * Thời gian còn phải chờ. Dùng đồng hồ elapsedRealtime nên đổi giờ máy không lách được;
     * khởi động lại máy thì bộ đếm chạy lại từ đầu.
     */
    fun lockoutRemainingMs(): Long {
        val duration = lockoutDuration(prefs.getInt(KEY_FAILURES, 0))
        if (duration == 0L) return 0
        val now = elapsedRealtime()
        val start = prefs.getLong(KEY_LOCK_START, now)
        if (now < start) {
            prefs.edit { putLong(KEY_LOCK_START, now) }
            return duration
        }
        return (duration - (now - start)).coerceAtLeast(0)
    }

    fun attemptsLeft(): Int = (FREE_ATTEMPTS - prefs.getInt(KEY_FAILURES, 0)).coerceAtLeast(0)

    /** Phiên bản cũ lưu PIN dạng chữ thường; đổi sang bản băm ngay khi có dịp. */
    private fun migrateLegacyPin() {
        prefs.getString(KEY_LEGACY_PIN, null)?.let { legacy ->
            if (legacy.length == PIN_LENGTH && legacy.all { it in '0'..'9' }) setPin(legacy) else disable()
        }
    }

    private fun SharedPreferences.Editor.clearFailures() {
        remove(KEY_FAILURES)
        remove(KEY_LOCK_START)
    }

    private fun hash(pin: String, salt: ByteArray): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, 256))
            .encoded

    private fun ByteArray.encode() = Base64.encodeToString(this, Base64.NO_WRAP)
    private fun String.decode() = Base64.decode(this, Base64.NO_WRAP)

    companion object {
        const val PIN_LENGTH = 4
        const val FREE_ATTEMPTS = 5
        private const val ITERATIONS = 60_000
        private const val BASE_LOCKOUT_MS = 30_000L
        private const val MAX_LOCKOUT_MS = 30 * 60_000L

        private const val KEY_ENABLED = "pin_enabled"
        private const val KEY_BIOMETRIC = "biometric_enabled"
        private const val KEY_LEGACY_PIN = "app_pin"
        private const val KEY_HASH = "pin_hash"
        private const val KEY_SALT = "pin_salt"
        private const val KEY_FAILURES = "pin_failures"
        private const val KEY_LOCK_START = "pin_lock_start"

        /** Sai 5 lần: khóa 30 giây, sau đó mỗi lần sai thời gian khóa tăng gấp đôi, tối đa 30 phút. */
        fun lockoutDuration(failures: Int): Long {
            if (failures < FREE_ATTEMPTS) return 0
            val doublings = (failures - FREE_ATTEMPTS).coerceAtMost(10)
            return (BASE_LOCKOUT_MS shl doublings).coerceAtMost(MAX_LOCKOUT_MS)
        }
    }
}
