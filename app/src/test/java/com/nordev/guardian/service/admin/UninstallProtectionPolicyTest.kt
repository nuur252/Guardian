package com.nordev.guardian.service.admin

import org.junit.Assert.assertFalse
import org.junit.Test

class UninstallProtectionPolicyTest {
    // Recovery release 1.0.3 intentionally keeps Device Admin off so a phone
    // with a lost Parent PIN can uninstall Guardian normally. Re-enabling it
    // requires a new release, not a runtime setting.
    @Test
    fun recoveryReleaseHasUninstallProtectionDisabled() {
        assertFalse(UninstallProtectionPolicy.enabled)
    }
}
