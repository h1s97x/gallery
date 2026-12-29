package com.zenkit.gallery.data

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * 私密图集文件加解密：AES-256-GCM，每个文件随机 12 字节 IV 前置，128 位认证标签。
 * 纯 JCE 实现，不依赖 Android 组件，便于 JVM 单测覆盖加解密与篡改检测。
 */
internal object PrivateCrypto {
    const val KEY_BYTES = 32
    const val IV_BYTES = 12
    private const val TAG_BITS = 128
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    fun randomKey(): ByteArray = ByteArray(KEY_BYTES).also { SecureRandom().nextBytes(it) }

    fun encrypt(plain: ByteArray, key: ByteArray): ByteArray {
        require(key.size == KEY_BYTES) { "密钥长度必须为 32 字节" }
        val iv = ByteArray(IV_BYTES).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, iv))
        return iv + cipher.doFinal(plain)
    }

    fun decrypt(data: ByteArray, key: ByteArray): ByteArray {
        require(key.size == KEY_BYTES) { "密钥长度必须为 32 字节" }
        require(data.size > IV_BYTES) { "密文损坏" }
        val iv = data.copyOfRange(0, IV_BYTES)
        val body = data.copyOfRange(IV_BYTES, data.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, iv))
        return cipher.doFinal(body)
    }
}
