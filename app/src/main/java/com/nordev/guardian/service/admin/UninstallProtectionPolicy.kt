package com.nordev.guardian.service.admin

// Production builds keep Device Admin active so uninstall and deactivation
// require the Parent PIN through the Settings guard.
object UninstallProtectionPolicy {
    val enabled: Boolean = true
}
