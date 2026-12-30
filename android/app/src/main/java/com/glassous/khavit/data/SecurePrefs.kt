package com.glassous.khavit.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * 本地持久化存储：
 * - 登录凭据用 Android Keystore AES/GCM 加密后写入 SharedPreferences
 * - 主题、密度、外部图片放行名单直接保存
 */
class SecurePrefs(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val ctB64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP)
        return "$ivB64:$ctB64"
    }

    private fun decrypt(encoded: String): String? {
        return try {
            val parts = encoded.split(":", limit = 2)
            if (parts.size != 2) return null
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ct = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(AES_GCM)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(ct), Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    fun saveSession(user: String, pass: String) {
        val json = JSONObject().apply {
            put("user", user)
            put("pass", pass)
        }.toString()
        prefs.edit().putString(KEY_SESSION, encrypt(json)).apply()
    }

    fun readSession(): Pair<String, String>? {
        val raw = prefs.getString(KEY_SESSION, null) ?: return null
        val decrypted = decrypt(raw) ?: run {
            clearSession()
            return null
        }
        return try {
            val obj = JSONObject(decrypted)
            val u = obj.optString("user")
            val p = obj.optString("pass")
            if (u.isBlank() || p.isBlank()) null else u to p
        } catch (_: Exception) {
            clearSession()
            null
        }
    }

    fun clearSession() {
        prefs.edit().remove(KEY_SESSION).apply()
    }

    fun getServerUrl(): String = prefs.getString(KEY_SERVER_URL, DEFAULT_SERVER_URL) ?: DEFAULT_SERVER_URL

    fun saveServerUrl(url: String) {
        prefs.edit().putString(KEY_SERVER_URL, url).apply()
    }

    fun getThemeMode(): ThemeMode = ThemeMode.fromKey(prefs.getString(KEY_THEME, ThemeMode.SYSTEM.key))

    fun saveThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.key).apply()
    }

    fun isCompactDensity(): Boolean = prefs.getBoolean(KEY_COMPACT, false)

    fun saveCompactDensity(compact: Boolean) {
        prefs.edit().putBoolean(KEY_COMPACT, compact).apply()
    }

    fun getAllowedImageSenders(): List<String> {
        val raw = prefs.getString(KEY_ALLOWED_IMAGES, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun allowImageSender(domain: String) {
        val normalized = domain.trim().lowercase()
        if (normalized.isBlank()) return
        val current = getAllowedImageSenders().toMutableList()
        if (!current.contains(normalized)) {
            current.add(normalized)
            prefs.edit().putString(KEY_ALLOWED_IMAGES, JSONArray(current).toString()).apply()
        }
    }

    fun clearAllowedImageSenders() {
        prefs.edit().remove(KEY_ALLOWED_IMAGES).apply()
    }

    fun isNotifyEnabled(): Boolean = prefs.getBoolean(KEY_NOTIFY_ENABLED, false)

    fun saveNotifyEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_NOTIFY_ENABLED, enabled).apply()
    }

    fun getUndoSendSeconds(): Int = prefs.getInt(KEY_UNDO_SEND_SECONDS, 10).coerceIn(0, 60)

    fun saveUndoSendSeconds(seconds: Int) {
        prefs.edit().putInt(KEY_UNDO_SEND_SECONDS, seconds.coerceIn(0, 60)).apply()
    }

    companion object {
        private const val PREFS_NAME = "khavit_prefs"
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEY_ALIAS = "khavit_session_key_v1"
        private const val AES_GCM = "AES/GCM/NoPadding"

        private const val KEY_SESSION = "session_enc"
        private const val KEY_SERVER_URL = "server_url"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_COMPACT = "compact_density"
        private const val KEY_ALLOWED_IMAGES = "allowed_image_senders"
        private const val KEY_NOTIFY_ENABLED = "notify_enabled"
        private const val KEY_UNDO_SEND_SECONDS = "undo_send_seconds"
    }
}
