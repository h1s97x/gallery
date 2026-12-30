package com.zenkit.gallery.data

import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * 私密图集密钥的安全存储：
 * 文件仍由随机 256 位主密钥以 AES-256-GCM 加密；主密钥本身不再明文落盘，
 * 而是用 Android Keystore 中不可导出的 AES-GCM 密钥包装后保存（密文 + IV）。
 * 首次升级时会把旧版 SharedPreferences 里的明文密钥自动迁移并删除明文。
 */
class VaultKeyStore(
    private val prefs: SharedPreferences,
    private val keyStoreProvider: () -> KeyStore = { KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) } },
) {
    private val keyStore: KeyStore by lazy(keyStoreProvider)

    fun loadOrCreate(): ByteArray {
        val currentBlob = prefs.getString(KEY_WRAPPED, null)
        if (!currentBlob.isNullOrBlank()) {
            val unwrapped = runCatching { unwrap(currentBlob) }.getOrNull()
            if (unwrapped != null && unwrapped.size == PrivateCrypto.KEY_BYTES) return unwrapped
            // 已有密文却解不开时绝不重新生成密钥，避免覆盖后旧的加密文件永久失联。
            throw IllegalStateException("私密图集密钥无法解密，已保留原密文")
        }
        val legacy = prefs.getString(KEY_SECRET, null)
        val keyBytes = legacy
            ?.let { runCatching { Base64.decode(it, Base64.NO_WRAP) }.getOrNull() }
            ?.takeIf { it.size == PrivateCrypto.KEY_BYTES }
            ?: PrivateCrypto.randomKey()
        val newBlob = wrap(keyBytes)
        prefs.edit().putString(KEY_WRAPPED, newBlob).remove(KEY_SECRET).apply()
        return keyBytes
    }

    private fun wrappingKey(createIfMissing: Boolean): SecretKey? {
        val existing = runCatching { keyStore.getKey(ALIAS, null) as? SecretKey }.getOrNull()
        if (existing != null) return existing
        if (!createIfMissing) return null
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun wrap(keyBytes: ByteArray): String {
        val key = wrappingKey(createIfMissing = true) ?: throw IllegalStateException("无法创建 Keystore 包装密钥")
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(keyBytes)
        return Base64.encodeToString(iv + ciphertext, Base64.NO_WRAP)
    }

    private fun unwrap(blob: String): ByteArray {
        val raw = Base64.decode(blob, Base64.NO_WRAP)
        if (raw.size <= IV_BYTES) throw IllegalStateException("包装密钥格式无效")
        val key = wrappingKey(createIfMissing = false) ?: throw IllegalStateException("Keystore 包装密钥不存在")
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, raw, 0, IV_BYTES))
        return cipher.doFinal(raw, IV_BYTES, raw.size - IV_BYTES)
    }

    companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "gallery_vault_wrap"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val KEY_WRAPPED = "vault_key_wrapped"
        const val KEY_SECRET = "vault_key"
        private const val IV_BYTES = 12
    }
}
