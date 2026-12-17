package com.nordev.guardian.data.security

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.os.UserManager
import android.provider.Settings

enum class ProtectionLevel { Standard, Strong }

// Strong is never assumed. It requires Device Owner plus every enforcement
// setting Android reserves for a Device Owner. Anything less is Standard: the
// PIN guards, alerting, and watchdog recovery, which cannot stop Settings-level
// changes without Device Owner.
object ProtectionLevelModel {
    fun level(
        deviceOwner: Boolean,
        alwaysOnGuardian: Boolean,
        lockdownEnabled: Boolean,
        blockVpnConfig: Boolean,
    ): ProtectionLevel =
        if (deviceOwner && alwaysOnGuardian && lockdownEnabled && blockVpnConfig) {
            ProtectionLevel.Strong
        } else {
            ProtectionLevel.Standard
        }
}

data class ProtectionSnapshot(
    val level: ProtectionLevel,
    val deviceOwner: Boolean,
    val alwaysOnGuardian: Boolean,
    val lockdownEnabled: Boolean,
)

// Reads the real system state. A setting this app cannot read is reported as
// not proven instead of assumed on. Device Owner is impossible on the current
// phone without a factory reset, but this reader stays honest either way.
class ProtectionLevelReader(private val context: Context) {
    fun read(): ProtectionSnapshot {
        val manager = context.getSystemService(DevicePolicyManager::class.java)
        val deviceOwner = runCatching { manager?.isDeviceOwnerApp(context.packageName) == true }
            .getOrDefault(false)
        val alwaysOnPackage = runCatching {
            Settings.Secure.getString(context.contentResolver, SETTING_ALWAYS_ON_VPN_APP)
        }.getOrNull()
        val lockdown = runCatching {
            Settings.Secure.getInt(context.contentResolver, SETTING_ALWAYS_ON_VPN_LOCKDOWN, 0) == 1
        }.getOrDefault(false)
        val alwaysOnGuardian = alwaysOnPackage == context.packageName
        val blockVpnConfig = runCatching {
            context.getSystemService(UserManager::class.java)
                ?.hasUserRestriction(UserManager.DISALLOW_CONFIG_VPN) == true
        }.getOrDefault(false)
        val level = ProtectionLevelModel.level(
            deviceOwner = deviceOwner,
            alwaysOnGuardian = alwaysOnGuardian,
            lockdownEnabled = lockdown,
            blockVpnConfig = blockVpnConfig,
        )
        return ProtectionSnapshot(
            level = level,
            deviceOwner = deviceOwner,
            alwaysOnGuardian = alwaysOnGuardian,
            lockdownEnabled = lockdown,
        )
    }

    private companion object {
        const val SETTING_ALWAYS_ON_VPN_APP = "always_on_vpn_app"
        const val SETTING_ALWAYS_ON_VPN_LOCKDOWN = "always_on_vpn_lockdown"
    }
}
