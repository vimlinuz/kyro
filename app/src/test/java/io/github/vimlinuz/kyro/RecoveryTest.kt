package io.github.vimlinuz.kyro

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecoveryTest {
    @Test fun onlyRecentConsecutiveFailuresTriggerRecovery() {
        assertTrue(repeatedFailure(500000, 400000, 501000))
        assertFalse(repeatedFailure(500000, 0, 501000))
        assertFalse(repeatedFailure(500000, 100000, 501000))
        assertFalse(repeatedFailure(500000, 400000, 900000))
        assertFalse(repeatedFailure(500000, 400000, 399999))
    }
}
