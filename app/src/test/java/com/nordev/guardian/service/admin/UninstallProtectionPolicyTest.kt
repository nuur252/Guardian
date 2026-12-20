package com.nordev.guardian.service.admin

import org.junit.Assert.assertTrue
import org.junit.Test

class UninstallProtectionPolicyTest {
    // Production builds arm the Device Admin guard. The removal path still
    // turns the admin off after a correct Parent PIN.
    @Test
    fun productionReleaseHasUninstallProtectionEnabled() {
        assertTrue(UninstallProtectionPolicy.enabled)
    }
}
