package com.nordev.guardian.data.security

import org.junit.Assert.assertEquals
import org.junit.Test

class ProtectionLevelModelTest {
    @Test
    fun strongRequiresEveryCondition() {
        val all = ProtectionLevelModel.level(
            deviceOwner = true,
            alwaysOnGuardian = true,
            lockdownEnabled = true,
            blockVpnConfig = true,
        )
        assertEquals(ProtectionLevel.Strong, all)

        assertEquals(
            ProtectionLevel.Standard,
            ProtectionLevelModel.level(
                deviceOwner = false,
                alwaysOnGuardian = true,
                lockdownEnabled = true,
                blockVpnConfig = true,
            ),
        )
        assertEquals(
            ProtectionLevel.Standard,
            ProtectionLevelModel.level(
                deviceOwner = true,
                alwaysOnGuardian = false,
                lockdownEnabled = true,
                blockVpnConfig = true,
            ),
        )
        assertEquals(
            ProtectionLevel.Standard,
            ProtectionLevelModel.level(
                deviceOwner = true,
                alwaysOnGuardian = true,
                lockdownEnabled = false,
                blockVpnConfig = true,
            ),
        )
        assertEquals(
            ProtectionLevel.Standard,
            ProtectionLevelModel.level(
                deviceOwner = true,
                alwaysOnGuardian = true,
                lockdownEnabled = true,
                blockVpnConfig = false,
            ),
        )
    }
}
