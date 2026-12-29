package com.schooltime.app.data.preferences

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class SavedPortalSession(
    val accessToken: String,
    val studentName: String,
    val studentCode: String
)

/**
 * Lưu phiên đăng nhập TNUT (CHỈ access token, KHÔNG BAO GIỜ lưu mật khẩu)
 * bằng AES-256-GCM với khóa nằm trong Android Keystore (chống sao lưu đám mây).
 */
class SecureSessionStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveSession(accessToken: String, studentName: String, studentCode: String) {
        if (accessToken.isBlank()) return
        runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
            val iv = cipher.iv
            val encrypted = cipher.doFinal(accessToken.toByteArray(Charsets.UTF_8))
            prefs.edit()
                .putString(KEY_TOKEN_IV, Base64.encodeToString(iv, Base64.NO_WRAP))
                .putString(KEY_TOKEN_DATA, Base64.encodeToString(encrypted, Base64.NO_WRAP))
                .putString(KEY_STUDENT_NAME, studentName)
                .putString(KEY_STUDENT_CODE, studentCode)
                .putLong(KEY_SAVED_AT, System.currentTimeMillis())
                .apply()
        }
    }

    fun loadSession(): SavedPortalSession? {
        val ivB64 = prefs.getString(KEY_TOKEN_IV, null) ?: return null
        val dataB64 = prefs.getString(KEY_TOKEN_DATA, null) ?: return null
        val studentName = prefs.getString(KEY_STUDENT_NAME, "").orEmpty()
        val studentCode = prefs.getString(KEY_STUDENT_CODE, "").orEmpty()
        val savedAt = prefs.getLong(KEY_SAVED_AT, 0L)
        if (savedAt > 0L && (System.currentTimeMillis() - savedAt) > MAX_SESSION_AGE_MS) {
            clearSession()
            return null
        }

        return runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val secretKey = keyStore.getKey(KEY_ALIAS, null) as? SecretKey ?: run {
                clearSession()
                return null
            }
            val iv = Base64.decode(ivB64, Base64.NO_WRAP)
            val encrypted = Base64.decode(dataB64, Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
            val token = String(cipher.doFinal(encrypted), Charsets.UTF_8)
            if (token.isBlank()) {
                clearSession()
                null
            } else {
                SavedPortalSession(token, studentName, studentCode)
            }
        }.onFailure {
            clearSession()
        }.getOrNull()
    }

    fun clearSession() {
        prefs.edit().clear().apply()
        runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (keyStore.containsAlias(KEY_ALIAS)) {
                keyStore.deleteEntry(KEY_ALIAS)
            }
        }
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "schooltime_tnut_token_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val PREFS_NAME = "schooltime_secure_session"
        private const val KEY_TOKEN_IV = "token_iv"
        private const val KEY_TOKEN_DATA = "token_data"
        private const val KEY_STUDENT_NAME = "student_name"
        private const val KEY_STUDENT_CODE = "student_code"
        private const val KEY_SAVED_AT = "saved_at_ms"
        private const val MAX_SESSION_AGE_MS = 30L * 24 * 60 * 60 * 1000
    }
}
