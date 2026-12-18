package com.nordev.guardian.ui.nav

// Matches Settings package and class names only; it never reads the text on
// the screen. Kept separate from the Accessibility service so the rules can be
// unit-tested without a device.
object GuardMatcher {
    private const val SETTINGS_PACKAGE = "com.android.settings"
    private val SETTINGS_PACKAGES = setOf(SETTINGS_PACKAGE, "com.samsung.android.settings")
    private const val SAMSUNG_DEVICE_ADMIN_CLASS =
        "com.samsung.android.settings.applications.specialaccess.SecDeviceAdminAdd"
    private const val SUBSETTINGS_CLASS = "com.android.settings.SubSettings"

    // A resume of a generic Settings container (the VPN gear opens SubSettings)
    // or of a dialog carries no screen identity in the event itself. The service
    // resolves those from the last non-container Settings screen.
    fun kindFor(
        packageName: String,
        className: String?,
        context: GuardKind? = null,
    ): GuardKind? {
        if (className == null || packageName !in SETTINGS_PACKAGES) return null
        directKind(className)?.let { return it }
        return when {
            isSubSettings(className) -> context
            isDialog(className) -> context
            isAppManagement(className) -> context
            else -> null
        }
    }

    fun isContainer(className: String?): Boolean =
        isSubSettings(className) || isDialog(className) || isAppManagement(className)

    private fun isSubSettings(className: String?): Boolean =
        className == SUBSETTINGS_CLASS || className?.startsWith("$SUBSETTINGS_CLASS$") == true

    private fun isDialog(className: String?): Boolean =
        className == "androidx.appcompat.app.AlertDialog" ||
            className == "android.app.AlertDialog" ||
            className?.endsWith("AlertDialog") == true ||
            className?.endsWith("DialogActivity") == true

    // Samsung and AOSP differ in how the app profile page is hosted. AOSP uses
    // vpn2.AppManagementFragment inside SubSettings (already guarded by the VPN
    // class check); Samsung wraps it in an AppManagement activity. These carry
    // no VPN word in the class name, so they inherit the prior VPN context.
    private fun isAppManagement(className: String?): Boolean =
        className?.endsWith("AppManagementActivity") == true ||
            className?.endsWith(".AppManagement") == true

    private fun isAdminAdd(className: String): Boolean =
        className.endsWith("DeviceAdminAdd") || className == SAMSUNG_DEVICE_ADMIN_CLASS

    private fun isVpn(className: String): Boolean =
        className.contains("vpn", ignoreCase = true)

    private fun directKind(className: String): GuardKind? = when {
        isAdminAdd(className) ||
            className.endsWith("DeviceAdminSettingsActivity") ->
            GuardKind.AdminProtection
        isVpn(className) -> GuardKind.WebFilterSettings
        className.endsWith("AccessibilitySettingsActivity") ||
            className.endsWith(".AccessibilitySettings") ->
            GuardKind.AccessibilitySettings
        className.endsWith("InstalledAppDetails") ||
            className.endsWith("InstalledAppDetailsTop") ->
            GuardKind.AccessibilitySettings
        else -> null
    }

    // Resolves the context for a generic container from the recent resumed
    // activities, newest first. Used when the live service starts on a
    // container screen (for example after Accessibility reconnects) and has no
    // in-memory context yet.
    fun contextFromHistory(
        packageName: String,
        currentClassName: String?,
        recent: List<ActivityResume>,
    ): ContextLookup {
        val skipTransientAdmin = isSubSettings(currentClassName)
        for (activity in recent.asReversed()) {
            // Both Settings packages belong to the same system Settings suite;
            // Samsung can move between them while opening a container.
            if (activity.packageName !in SETTINGS_PACKAGES) continue
            val className = activity.className
            if (isContainer(className)) continue
            val kind = directKind(className)
            if (skipTransientAdmin && kind == GuardKind.AdminProtection && isAdminAdd(className)) {
                continue
            }
            return ContextLookup(kind, decided = true)
        }
        return ContextLookup(null, decided = false)
    }
}

data class ActivityResume(val packageName: String, val className: String)

data class ContextLookup(val kind: GuardKind?, val decided: Boolean)
