package com.nordev.guardian.service

import com.nordev.guardian.ui.nav.GuardKind
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GuardPolicyTest {
    @Test
    fun webFilterGuardsVpnAndAccessibilitySettings() {
        assertTrue(
            GuardPolicy.applies(
                kind = GuardKind.WebFilterSettings,
                webFilterEnabled = true,
                uninstallProtectionEnabled = false,
                uninstallProtectionWanted = false,
            ),
        )
        assertTrue(
            GuardPolicy.applies(
                kind = GuardKind.AccessibilitySettings,
                webFilterEnabled = true,
                uninstallProtectionEnabled = false,
                uninstallProtectionWanted = false,
            ),
        )
    }

    @Test
    fun nothingIsGuardedWhenEveryProtectionIsOff() {
        GuardKind.entries.forEach { kind ->
            assertFalse(
                kind.name,
                GuardPolicy.applies(
                    kind = kind,
                    webFilterEnabled = false,
                    uninstallProtectionEnabled = false,
                    uninstallProtectionWanted = false,
                ),
            )
        }
    }

    @Test
    fun adminGuardNeedsThePolicyAndTheParentsIntent() {
        assertTrue(
            GuardPolicy.applies(
                kind = GuardKind.AdminProtection,
                webFilterEnabled = false,
                uninstallProtectionEnabled = true,
                uninstallProtectionWanted = true,
            ),
        )
        assertFalse(
            GuardPolicy.applies(
                kind = GuardKind.AdminProtection,
                webFilterEnabled = false,
                uninstallProtectionEnabled = false,
                uninstallProtectionWanted = true,
            ),
        )
        assertFalse(
            GuardPolicy.applies(
                kind = GuardKind.AdminProtection,
                webFilterEnabled = false,
                uninstallProtectionEnabled = true,
                uninstallProtectionWanted = false,
            ),
        )
    }
}
