package com.nordev.guardian.service.admin

// Recovery release 1.0.3: the Parent PIN is lost, so uninstall protection is
// temporarily disabled to let the phone uninstall Guardian normally. This does
// not clear app data, settings, or the Parent PIN; it only stops arming the
// Device Admin guard and removes Guardian's active admin component.
object UninstallProtectionPolicy {
    val enabled: Boolean = false
}
