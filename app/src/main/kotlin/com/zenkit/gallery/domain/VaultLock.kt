package com.zenkit.gallery.domain

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * 私密图集数字密码的纯 Kotlin 校验与哈希工具：
 * 4–8 位数字，PBKDF2-HMAC-SHA256 加盐派生，仅保存盐与哈希，不保存明文密码。
 */
object VaultPin {
    const val MIN_LENGTH = 4
    const val MAX_LENGTH = 8
    const val SALT_BYTES = 16
    const val HASH_BYTES = 32
    const val ITERATIONS = 60_000

    fun isValid(pin: String): Boolean =
        pin.length in MIN_LENGTH..MAX_LENGTH && pin.all { it in '0'..'9' }

    fun newSalt(): ByteArray = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }

    fun hash(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, HASH_BYTES * 8)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    fun toHex(bytes: ByteArray): String = bytes.joinToString("") { "%02x".format(it) }

    fun fromHex(text: String): ByteArray? {
        if (text.isEmpty() || text.length % 2 != 0) return null
        val out = ByteArray(text.length / 2)
        for (i in out.indices) {
            val hi = text[i * 2].digitToIntOrNull(16) ?: return null
            val lo = text[i * 2 + 1].digitToIntOrNull(16) ?: return null
            out[i] = ((hi shl 4) or lo).toByte()
        }
        return out
    }

    /** 校验密码；使用常量时间比较避免时序泄漏。 */
    fun verify(pin: String, saltHex: String, hashHex: String): Boolean {
        if (!isValid(pin)) return false
        val salt = fromHex(saltHex) ?: return false
        val expected = fromHex(hashHex) ?: return false
        if (expected.size != HASH_BYTES) return false
        val actual = hash(pin, salt)
        return MessageDigest.isEqual(expected, actual)
    }

    fun createCredential(pin: String): Pair<String, String>? {
        if (!isValid(pin)) return null
        val salt = newSalt()
        val hash = hash(pin, salt)
        return toHex(salt) to toHex(hash)
    }
}

/** 私密图集解锁/锁定状态快照（用于界面与策略计算）。 */
data class VaultLockSnapshot(
    val configured: Boolean = false,
    val locked: Boolean = true,
    val failedAttempts: Int = 0,
    val lockoutUntilSec: Long = 0L,
    val hiddenEntry: Boolean = false,
)

enum class VaultUnlockOutcome { UNLOCKED, WRONG_PIN, LOCKED_OUT, NOT_CONFIGURED }

data class VaultUnlockDecision(
    val outcome: VaultUnlockOutcome,
    val snapshot: VaultLockSnapshot,
)

/**
 * 私密图集访问控制策略：进入需解锁、离开/退后台自动上锁、连续输错限时锁定。
 * 纯函数实现，便于 JVM 单测覆盖所有边界。
 */
object VaultLockPolicy {
    const val MAX_ATTEMPTS = 5
    const val LOCKOUT_SECONDS = 30L

    fun lockoutRemainingSec(snapshot: VaultLockSnapshot, nowSec: Long): Long =
        (snapshot.lockoutUntilSec - nowSec).coerceAtLeast(0L)

    fun isLockedOut(snapshot: VaultLockSnapshot, nowSec: Long): Boolean =
        snapshot.lockoutUntilSec > nowSec

    fun unlock(
        snapshot: VaultLockSnapshot,
        nowSec: Long,
        pinValid: Boolean,
    ): VaultUnlockDecision {
        if (!snapshot.configured) {
            return VaultUnlockDecision(VaultUnlockOutcome.NOT_CONFIGURED, snapshot.copy(locked = true))
        }
        if (isLockedOut(snapshot, nowSec)) {
            return VaultUnlockDecision(VaultUnlockOutcome.LOCKED_OUT, snapshot.copy(locked = true))
        }
        val cleared = snapshot.copy(lockoutUntilSec = 0L)
        if (pinValid) {
            return VaultUnlockDecision(
                VaultUnlockOutcome.UNLOCKED,
                cleared.copy(locked = false, failedAttempts = 0),
            )
        }
        val failures = cleared.failedAttempts + 1
        return if (failures >= MAX_ATTEMPTS) {
            VaultUnlockDecision(
                VaultUnlockOutcome.WRONG_PIN,
                cleared.copy(
                    locked = true,
                    failedAttempts = 0,
                    lockoutUntilSec = nowSec + LOCKOUT_SECONDS,
                ),
            )
        } else {
            VaultUnlockDecision(
                VaultUnlockOutcome.WRONG_PIN,
                cleared.copy(locked = true, failedAttempts = failures),
            )
        }
    }

    /** 首次设置密码成功后直接进入已解锁状态。 */
    fun afterConfigured(snapshot: VaultLockSnapshot): VaultLockSnapshot =
        snapshot.copy(
            configured = true,
            locked = false,
            failedAttempts = 0,
            lockoutUntilSec = 0L,
        )

    /** 手动锁定 / 退出私密图集 / 应用退到后台时自动上锁（保留限时锁定计数）。 */
    fun lock(snapshot: VaultLockSnapshot): VaultLockSnapshot =
        if (!snapshot.configured || snapshot.locked) snapshot else snapshot.copy(locked = true)

    /** 重新进入私密图集时总是回到待解锁状态。 */
    fun entering(snapshot: VaultLockSnapshot): VaultLockSnapshot =
        if (!snapshot.configured) snapshot else snapshot.copy(locked = true)
}

/** 私密图集密码锁的持久化抽象（哈希/盐与隐藏入口开关）。 */
interface VaultLockStore {
    fun isConfigured(): Boolean

    fun verifyPin(pin: String): Boolean

    /** 保存新密码（仅存盐与哈希）；密码须先通过 [VaultPin.isValid]。 */
    fun savePin(pin: String)

    fun isHiddenEntry(): Boolean

    fun setHiddenEntry(hidden: Boolean)
}
