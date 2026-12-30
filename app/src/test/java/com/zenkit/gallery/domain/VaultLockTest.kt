package com.zenkit.gallery.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VaultLockTest {

    @Test
    fun pinValidationRequiresFourToEightAsciiDigits() {
        assertTrue(VaultPin.isValid("1234"))
        assertTrue(VaultPin.isValid("123456"))
        assertTrue(VaultPin.isValid("12345678"))
        assertFalse(VaultPin.isValid("123"))
        assertFalse(VaultPin.isValid("123456789"))
        assertFalse(VaultPin.isValid("12a4"))
        assertFalse(VaultPin.isValid("12 4"))
        assertFalse(VaultPin.isValid(""))
        assertFalse(VaultPin.isValid("１２３４"), "全角数字不算有效密码")
    }

    @Test
    fun pinCredentialRoundTripAndRejectsWrongPin() {
        val credential = assertNotNull(VaultPin.createCredential("246810"))
        val (salt, hash) = credential
        assertEquals(VaultPin.SALT_BYTES * 2, salt.length)
        assertEquals(VaultPin.HASH_BYTES * 2, hash.length)
        assertTrue(VaultPin.verify("246810", salt, hash))
        assertFalse(VaultPin.verify("246811", salt, hash))
        assertFalse(VaultPin.verify("24681", salt, hash))
    }

    @Test
    fun pinHashUsesSaltAndFailsClosedOnMalformedData() {
        val saltA = VaultPin.newSalt()
        val saltB = VaultPin.newSalt()
        assertNotEquals(VaultPin.toHex(saltA), VaultPin.toHex(saltB))
        val hashA = VaultPin.hash("1234", saltA)
        val hashB = VaultPin.hash("1234", saltB)
        assertNotEquals(VaultPin.toHex(hashA), VaultPin.toHex(hashB))
        assertNull(VaultPin.fromHex("abc"))
        assertNull(VaultPin.fromHex("zz"))
        assertFalse(VaultPin.verify("1234", "zz", VaultPin.toHex(hashA)))
        assertFalse(VaultPin.verify("1234", VaultPin.toHex(saltA), "00"))
        assertNull(VaultPin.createCredential("12"))
    }

    @Test
    fun enteringLocksAndUnconfiguredStaysOpen() {
        val unconfigured = VaultLockSnapshot(configured = false, locked = false)
        assertEquals(unconfigured, VaultLockPolicy.entering(unconfigured))
        assertEquals(unconfigured, VaultLockPolicy.lock(unconfigured))

        val configured = VaultLockSnapshot(configured = true, locked = false)
        assertTrue(VaultLockPolicy.entering(configured).locked)
        assertTrue(VaultLockPolicy.lock(configured).locked)
    }

    @Test
    fun unlockValidClearsFailuresAndUnlocks() {
        val snapshot = VaultLockSnapshot(
            configured = true,
            locked = true,
            failedAttempts = 2,
            lockoutUntilSec = 0L,
        )
        val decision = VaultLockPolicy.unlock(snapshot, nowSec = 100L, pinValid = true)
        assertEquals(VaultUnlockOutcome.UNLOCKED, decision.outcome)
        assertFalse(decision.snapshot.locked)
        assertEquals(0, decision.snapshot.failedAttempts)
        assertEquals(0L, decision.snapshot.lockoutUntilSec)
    }

    @Test
    fun unconfiguredUnlockReportsNotConfigured() {
        val decision = VaultLockPolicy.unlock(
            VaultLockSnapshot(configured = false, locked = false),
            nowSec = 100L,
            pinValid = true,
        )
        assertEquals(VaultUnlockOutcome.NOT_CONFIGURED, decision.outcome)
        assertTrue(decision.snapshot.locked)
    }

    @Test
    fun repeatedWrongPinsLockOutForThirtySeconds() {
        var snapshot = VaultLockSnapshot(configured = true, locked = false)
        repeat(VaultLockPolicy.MAX_ATTEMPTS - 1) { index ->
            val decision = VaultLockPolicy.unlock(snapshot, nowSec = 1_000L, pinValid = false)
            assertEquals(VaultUnlockOutcome.WRONG_PIN, decision.outcome)
            snapshot = decision.snapshot
            assertTrue(snapshot.locked)
            assertEquals(index + 1, snapshot.failedAttempts)
            assertEquals(0L, snapshot.lockoutUntilSec)
        }
        val lockedOut = VaultLockPolicy.unlock(snapshot, nowSec = 1_000L, pinValid = false)
        assertEquals(VaultUnlockOutcome.WRONG_PIN, lockedOut.outcome)
        assertEquals(0, lockedOut.snapshot.failedAttempts)
        assertEquals(1_030L, lockedOut.snapshot.lockoutUntilSec)
        assertTrue(lockedOut.snapshot.locked)
        assertTrue(VaultLockPolicy.isLockedOut(lockedOut.snapshot, 1_029L))
        assertFalse(VaultLockPolicy.isLockedOut(lockedOut.snapshot, 1_030L))
        assertEquals(30L, VaultLockPolicy.lockoutRemainingSec(lockedOut.snapshot, 1_000L))
        assertEquals(0L, VaultLockPolicy.lockoutRemainingSec(lockedOut.snapshot, 1_100L))
    }

    @Test
    fun lockoutBlocksEvenCorrectPinUntilDeadline() {
        val lockedOut = VaultLockSnapshot(
            configured = true,
            locked = true,
            failedAttempts = 0,
            lockoutUntilSec = 2_000L,
        )
        val early = VaultLockPolicy.unlock(lockedOut, nowSec = 1_999L, pinValid = true)
        assertEquals(VaultUnlockOutcome.LOCKED_OUT, early.outcome)
        assertTrue(early.snapshot.locked)
        assertEquals(2_000L, early.snapshot.lockoutUntilSec)

        val after = VaultLockPolicy.unlock(lockedOut, nowSec = 2_000L, pinValid = true)
        assertEquals(VaultUnlockOutcome.UNLOCKED, after.outcome)
        assertFalse(after.snapshot.locked)
        assertEquals(0L, after.snapshot.lockoutUntilSec)
    }

    @Test
    fun afterConfiguredUnlocksAndResetsCounters() {
        val next = VaultLockPolicy.afterConfigured(
            VaultLockSnapshot(
                configured = false,
                locked = true,
                failedAttempts = 3,
                lockoutUntilSec = 500L,
                hiddenEntry = true,
            ),
        )
        assertTrue(next.configured)
        assertFalse(next.locked)
        assertEquals(0, next.failedAttempts)
        assertEquals(0L, next.lockoutUntilSec)
        assertTrue(next.hiddenEntry)
        assertTrue(VaultLockPolicy.lock(next).locked)
    }
}
