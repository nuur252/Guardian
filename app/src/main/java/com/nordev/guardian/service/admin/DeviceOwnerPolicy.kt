package com.nordev.guardian.service.admin

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.os.UserManager
import android.util.Log
import com.nordev.guardian.BuildConfig

// Strong Protection is only possible when Guardian is Device Owner. On this
// phone it returns false before changing anything. If Guardian ever is Device
// Owner, apply the two settings Android reserves for it: Always-on VPN with
// lockdown and a lock on VPN configuration.
object DeviceOwnerPolicy {
    fun applyIfDeviceOwner(context: Context): Boolean {
        val manager = context.getSystemService(DevicePolicyManager::class.java) ?: return false
        val deviceOwner = runCatching { manager.isDeviceOwnerApp(context.packageName) }
            .getOrDefault(false)
        if (!deviceOwner) return false
        val admin = ComponentName(context, GuardianDeviceAdminReceiver::class.java)
        return runCatching {
            manager.setAlwaysOnVpnPackage(admin, context.packageName, true)
            manager.addUserRestriction(admin, UserManager.DISALLOW_CONFIG_VPN)
            true
        }.getOrElse { error ->
            if (BuildConfig.DEBUG) {
                Log.w(TAG, "Device Owner policy not applied: ${error.message}")
            }
            false
        }
    }

    private const val TAG = "GuardianPolicy"
}
