package com.zenkit.gallery.data

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PrivateCryptoTest {

    @Test
    fun encryptDecryptRoundTripsBytes() {
        val key = PrivateCrypto.randomKey()
        val plain = ByteArray(4096) { (it * 31 + 7).toByte() }
        val encrypted = PrivateCrypto.encrypt(plain, key)
        assertEquals(PrivateCrypto.IV_BYTES + plain.size + 16, encrypted.size, "IV + 密文 + 16 字节 GCM 标签")
        assertContentEquals(plain, PrivateCrypto.decrypt(encrypted, key))
    }

    @Test
    fun emptyAndSingleBytePayloadsRoundTrip() {
        val key = PrivateCrypto.randomKey()
        val empty = PrivateCrypto.encrypt(ByteArray(0), key)
        assertEquals(PrivateCrypto.IV_BYTES + 16, empty.size)
        assertContentEquals(ByteArray(0), PrivateCrypto.decrypt(empty, key))

        val one = byteArrayOf(42)
        assertContentEquals(one, PrivateCrypto.decrypt(PrivateCrypto.encrypt(one, key), key))
    }

    @Test
    fun samePlaintextUsesDistinctIvAndCiphertext() {
        val key = PrivateCrypto.randomKey()
        val plain = "私密图集".toByteArray()
        val first = PrivateCrypto.encrypt(plain, key)
        val second = PrivateCrypto.encrypt(plain, key)
        assertFalse(first.contentEquals(second), "每次加密应使用随机 IV")
        assertFalse(
            first.copyOfRange(0, PrivateCrypto.IV_BYTES)
                .contentEquals(second.copyOfRange(0, PrivateCrypto.IV_BYTES)),
            "IV 不应重复",
        )
        assertContentEquals(plain, PrivateCrypto.decrypt(first, key))
        assertContentEquals(plain, PrivateCrypto.decrypt(second, key))
    }

    @Test
    fun tamperedCiphertextOrTagIsRejected() {
        val key = PrivateCrypto.randomKey()
        val encrypted = PrivateCrypto.encrypt("hello vault".toByteArray(), key)
        val tamperedBody = encrypted.copyOf().also { it[it.size - 1] = (it[it.size - 1].toInt() xor 0x01).toByte() }
        assertFailsWith<Exception> { PrivateCrypto.decrypt(tamperedBody, key) }

        val tamperedIv = encrypted.copyOf().also { it[0] = (it[0].toInt() xor 0x01).toByte() }
        assertFailsWith<Exception> { PrivateCrypto.decrypt(tamperedIv, key) }

        val truncated = encrypted.copyOf(encrypted.size - 1)
        assertFailsWith<Exception> { PrivateCrypto.decrypt(truncated, key) }
    }

    @Test
    fun wrongKeyIsRejected() {
        val key = PrivateCrypto.randomKey()
        val other = PrivateCrypto.randomKey()
        val encrypted = PrivateCrypto.encrypt("secret".toByteArray(), key)
        assertFailsWith<Exception> { PrivateCrypto.decrypt(encrypted, other) }
    }

    @Test
    fun invalidKeyLengthIsRejected() {
        assertFailsWith<IllegalArgumentException> { PrivateCrypto.encrypt(byteArrayOf(1), ByteArray(16)) }
        assertFailsWith<IllegalArgumentException> { PrivateCrypto.decrypt(ByteArray(40), ByteArray(31)) }
        assertEquals(32, PrivateCrypto.randomKey().size)
        assertTrue(PrivateCrypto.randomKey().size == PrivateCrypto.KEY_BYTES)
    }

    @Test
    fun tooShortPayloadIsRejected() {
        val key = PrivateCrypto.randomKey()
        assertFailsWith<IllegalArgumentException> { PrivateCrypto.decrypt(ByteArray(0), key) }
        assertFailsWith<IllegalArgumentException> { PrivateCrypto.decrypt(ByteArray(PrivateCrypto.IV_BYTES), key) }
    }
}
