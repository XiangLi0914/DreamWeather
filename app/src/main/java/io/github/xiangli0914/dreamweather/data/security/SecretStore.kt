package io.github.xiangli0914.dreamweather.data.security

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import io.github.xiangli0914.dreamweather.domain.provider.ProviderCredentials
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** 凭证存储抽象，便于单元测试注入内存实现。 */
interface CredentialStore {
    fun get(providerId: String): ProviderCredentials?
    fun saveApiKey(providerId: String, key: String)
    fun saveHostAndKey(providerId: String, host: String, key: String)
    fun clear(providerId: String)
    fun hasCredentials(providerId: String): Boolean
}

/**
 * 纯原生 Android Keystore + AES/GCM/NoPadding 加密存储（不依赖已弃用的 EncryptedSharedPreferences）。
 * 密文写入 `dw_secrets.xml`，已在 backup_rules.xml 与 data_extraction_rules.xml 中排除云备份。
 */
class KeystoreCredentialStore(context: Context) : CredentialStore {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun get(providerId: String): ProviderCredentials? {
        val raw = decrypt(prefs.getString(providerId, null) ?: return null) ?: return null
        val parts = raw.split(SEP, limit = 3)
        return when (parts.firstOrNull()) {
            TYPE_KEY -> parts.getOrNull(1)?.takeIf { it.isNotBlank() }?.let { ProviderCredentials.ApiKey(it) }
            TYPE_HOST_KEY -> {
                val host = parts.getOrNull(1)?.takeIf { it.isNotBlank() } ?: return null
                val key = parts.getOrNull(2)?.takeIf { it.isNotBlank() } ?: return null
                ProviderCredentials.HostAndKey(host, key)
            }
            else -> null
        }
    }

    override fun saveApiKey(providerId: String, key: String) {
        val trimmed = key.trim()
        if (trimmed.isEmpty()) {
            clear(providerId)
            return
        }
        val enc = encrypt("$TYPE_KEY$SEP$trimmed") ?: return
        prefs.edit().putString(providerId, enc).apply()
    }

    override fun saveHostAndKey(providerId: String, host: String, key: String) {
        val cleanHost = host.trim().removePrefix("https://").removePrefix("http://").trimEnd('/')
        val cleanKey = key.trim()
        if (cleanHost.isEmpty() || cleanKey.isEmpty()) {
            clear(providerId)
            return
        }
        val enc = encrypt("$TYPE_HOST_KEY$SEP$cleanHost$SEP$cleanKey") ?: return
        prefs.edit().putString(providerId, enc).apply()
    }

    override fun clear(providerId: String) {
        prefs.edit().remove(providerId).apply()
    }

    override fun hasCredentials(providerId: String): Boolean = prefs.contains(providerId)

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        gen.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return gen.generateKey()
    }

    private fun encrypt(plain: String): String? = runCatching {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(1 + iv.size + ciphertext.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(ciphertext, 0, combined, 1 + iv.size, ciphertext.size)
        Base64.encodeToString(combined, Base64.NO_WRAP)
    }.getOrNull()

    private fun decrypt(encoded: String): String? = runCatching {
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        val ivLen = combined[0].toInt() and 0xFF
        val iv = combined.copyOfRange(1, 1 + ivLen)
        val ciphertext = combined.copyOfRange(1 + ivLen, combined.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }.getOrNull()

    companion object {
        const val PREFS_NAME = "dw_secrets"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "dream_weather_byok_aes_gcm"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val TYPE_KEY = "K"
        private const val TYPE_HOST_KEY = "HK"
        private const val SEP = "\u001F"
    }
}
