package me.weishu.kernelsu.ui.util

import org.junit.Assert.assertEquals
import org.junit.Test

class AppChangesTest {
    @Test
    fun packageChangeSupersedesPolicyEventInEitherOrder() {
        val both = AppChanges(packageSeq = 10, generation = 24)
        assertEquals(AppRefresh.PACKAGES, both.requiredRefresh(9, 23))
        assertEquals(AppRefresh.PACKAGES, both.requiredRefresh(9, 24))
        assertEquals(AppRefresh.NONE, both.requiredRefresh(10, 24))
    }

    @Test
    fun onlyChangesNewerThanTheCompletedScanRequireAPolicyRead() {
        val event = AppChanges(packageSeq = 10, generation = 25)
        assertEquals(AppRefresh.POLICY, event.requiredRefresh(10, 24))
        assertEquals(AppRefresh.NONE, event.requiredRefresh(10, 26))
    }

    @Test
    fun sequenceWrapAndMissingSnapshot() {
        assertEquals(AppRefresh.PACKAGES, AppChanges(Int.MIN_VALUE).requiredRefresh(Int.MAX_VALUE, null))
        assertEquals(AppRefresh.NONE, AppChanges().requiredRefresh(0, null))
        assertEquals(AppRefresh.POLICY, AppChanges(generation = 1).requiredRefresh(0, null))
    }
}
