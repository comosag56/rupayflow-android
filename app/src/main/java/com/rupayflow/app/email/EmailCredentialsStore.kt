package com.rupayflow.app.email

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class EmailSyncSettings(
    val enabled: Boolean = false,
    val providerId: String = EmailProviderPreset.GMAIL.id,
    val host: String = EmailProviderPreset.GMAIL.host,
    val port: Int = EmailProviderPreset.GMAIL.port,
    val email: String = "",
    val hasPassword: Boolean = false,
    val lastSyncMs: Long = 0L,
    val lastSeenUid: Long = 0L,
    val lastSyncSummary: String = ""
)

/**
 * Stores IMAP connection settings in private SharedPreferences, encrypting the App Password
 * using an AES-256-GCM key held in the Android Keystore (never included in JSON backups or logs).
 */
class EmailCredentialsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun readSettings(): EmailSyncSettings {
        return EmailSyncSettings(
            enabled = prefs.getBoolean(KEY_ENABLED, false),
            providerId = prefs.getString(KEY_PROVIDER, EmailProviderPreset.GMAIL.id) ?: EmailProviderPreset.GMAIL.id,
            host = prefs.getString(KEY_HOST, EmailProviderPreset.GMAIL.host) ?: EmailProviderPreset.GMAIL.host,
            port = prefs.getInt(KEY_PORT, 993),
            email = prefs.getString(KEY_EMAIL, "").orEmpty(),
            hasPassword = !prefs.getString(KEY_ENC_PASS, null).isNullOrBlank(),
            lastSyncMs = prefs.getLong(KEY_LAST_SYNC_MS, 0L),
            lastSeenUid = prefs.getLong(KEY_LAST_UID, 0L),
            lastSyncSummary = prefs.getString(KEY_LAST_SUMMARY, "").orEmpty()
        )
    }

    fun readImapConfig(): ImapConfig? {
        val settings = readSettings()
        val enc = prefs.getString(KEY_ENC_PASS, null) ?: return null
        val iv = prefs.getString(KEY_ENC_IV, null) ?: return null
        val password = decrypt(enc, iv) ?: return null
        if (settings.email.isBlank() || settings.host.isBlank()) return null
        return ImapConfig(
            host = settings.host,
            port = settings.port,
            email = settings.email,
            appPassword = password
        )
    }

    fun saveConnection(
        providerId: String,
        host: String,
        port: Int,
        email: String,
        appPassword: String,
        enabled: Boolean
    ) {
        val (enc, iv) = encrypt(appPassword)
        prefs.edit()
            .putString(KEY_PROVIDER, providerId)
            .putString(KEY_HOST, host.trim())
            .putInt(KEY_PORT, port)
            .putString(KEY_EMAIL, email.trim())
            .putString(KEY_ENC_PASS, enc)
            .putString(KEY_ENC_IV, iv)
            .putBoolean(KEY_ENABLED, enabled)
            .apply()
    }

    fun setEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun updateSyncCursor(lastSyncMs: Long, highestUid: Long, summary: String) {
        prefs.edit()
            .putLong(KEY_LAST_SYNC_MS, lastSyncMs)
            .putLong(KEY_LAST_UID, highestUid)
            .putString(KEY_LAST_SUMMARY, summary)
            .apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        keyStore.getKey(KEY_ALIAS, null)?.let { return it as SecretKey }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encrypt(plainText: String): Pair<String, String> {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipherBytes, Base64.NO_WRAP) to
            Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
    }

    private fun decrypt(encodedCipher: String, encodedIv: String): String? {
        return runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            val iv = Base64.decode(encodedIv, Base64.NO_WRAP)
            val cipherBytes = Base64.decode(encodedCipher, Base64.NO_WRAP)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        }.getOrNull()
    }

    companion object {
        private const val PREFS_NAME = "rupayflow_email_sync"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "rupayflow_email_aes_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"

        private const val KEY_ENABLED = "enabled"
        private const val KEY_PROVIDER = "provider"
        private const val KEY_HOST = "host"
        private const val KEY_PORT = "port"
        private const val KEY_EMAIL = "email"
        private const val KEY_ENC_PASS = "enc_pass"
        private const val KEY_ENC_IV = "enc_iv"
        private const val KEY_LAST_SYNC_MS = "last_sync_ms"
        private const val KEY_LAST_UID = "last_uid"
        private const val KEY_LAST_SUMMARY = "last_summary"
    }
}
