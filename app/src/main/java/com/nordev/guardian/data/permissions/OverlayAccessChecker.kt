package com.nordev.guardian.data.permissions

import android.content.Context
import android.provider.Settings

// Display over other apps is an app-op that grants the Android background
// activity-start exemption used by the VPN fallback guard. The overlay itself
// is never drawn; the permission only lets the PIN screen appear over Settings.
class OverlayAccessChecker(private val context: Context) {
    fun isGranted(): Boolean = runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)
}
