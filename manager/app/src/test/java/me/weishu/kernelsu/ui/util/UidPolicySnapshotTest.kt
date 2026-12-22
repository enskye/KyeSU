package me.weishu.kernelsu.ui.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UidPolicySnapshotTest {
    private fun entry(uid: Int, flags: Int) = (uid.toLong() shl 2) or flags.toLong()

    @Test
    fun managerAndUnrecordedUidsRespectDefaultsAcrossUsers() {
        val policy = UidPolicySnapshot(longArrayOf(42, 10001, 1, entry(10002, 0), entry(10003, 1)))
        assertEquals(42L, policy.generation)
        assertFalse(policy.shouldUmount(10001))
        assertFalse(policy.shouldUmount(110001))
        assertFalse(policy.shouldUmount(10002))
        assertTrue(policy.shouldUmount(10003))
        assertTrue(policy.shouldUmount(10004))
        assertFalse(UidPolicySnapshot(longArrayOf(43, -1, 0)).shouldUmount(10004))
    }

    @Test
    fun detectsGrantChangesAdditionsAndRemovalsRegardlessOfOrder() {
        val before = UidPolicySnapshot(longArrayOf(1, -1, 0, entry(10, 0), entry(11, 1), entry(12, 0)))
        val after = UidPolicySnapshot(longArrayOf(2, -1, 0, entry(12, 0), entry(10, 2), entry(13, 1)))
        assertEquals(setOf(10, 11, 13), after.changedProfiles(before))
    }

    @Test
    fun defaultChangeDoesNotRequireReReadingUnchangedProfiles() {
        val before = UidPolicySnapshot(longArrayOf(1, -1, 0, entry(10, 1)))
        val after = UidPolicySnapshot(longArrayOf(2, -1, 1, entry(10, 1)))
        assertTrue(after.changedProfiles(before).isEmpty())
        assertFalse(before.shouldUmount(11))
        assertTrue(after.shouldUmount(11))
    }
}
