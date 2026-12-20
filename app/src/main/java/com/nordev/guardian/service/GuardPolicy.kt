package com.nordev.guardian.service

import com.nordev.guardian.ui.nav.GuardKind

// A guard screen is armed only while the protection it protects is on.
object GuardPolicy {
    fun applies(
        kind: GuardKind,
        webFilterEnabled: Boolean,
        uninstallProtectionEnabled: Boolean,
        uninstallProtectionWanted: Boolean,
    ): Boolean = when (kind) {
        GuardKind.WebFilterSettings -> webFilterEnabled
        GuardKind.AdminProtection ->
            uninstallProtectionEnabled && uninstallProtectionWanted
        GuardKind.AccessibilitySettings ->
            webFilterEnabled || (uninstallProtectionEnabled && uninstallProtectionWanted)
    }
}
