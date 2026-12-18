package com.nordev.guardian.ui.nav

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GuardMatcherTest {
    @Test
    fun vpnSettingsAreGuarded() {
        assertEquals(
            GuardKind.WebFilterSettings,
            GuardMatcher.kindFor(
                "com.android.settings",
                "com.android.settings.Settings\$VpnSettingsActivity",
            ),
        )
        assertEquals(
            GuardKind.WebFilterSettings,
            GuardMatcher.kindFor("com.samsung.android.settings", "com.android.settings.VpnSettings"),
        )
    }

    @Test
    fun vpnGearSubSettingsInheritVpnContext() {
        assertEquals(
            GuardKind.WebFilterSettings,
            GuardMatcher.kindFor(
                "com.android.settings",
                "com.android.settings.SubSettings",
                context = GuardKind.WebFilterSettings,
            ),
        )
    }

    @Test
    fun subSettingsWithoutContextAreNotGuarded() {
        assertNull(
            GuardMatcher.kindFor("com.android.settings", "com.android.settings.SubSettings"),
        )
        assertNull(
            GuardMatcher.kindFor(
                "com.android.settings",
                "com.android.settings.Settings\$WifiSettingsActivity",
                context = GuardKind.WebFilterSettings,
            ),
        )
    }

    @Test
    fun accessibilityAndAppDetailsAreGuarded() {
        assertEquals(
            GuardKind.AccessibilitySettings,
            GuardMatcher.kindFor(
                "com.android.settings",
                "com.android.settings.Settings\$AccessibilitySettingsActivity",
            ),
        )
        assertEquals(
            GuardKind.AccessibilitySettings,
            GuardMatcher.kindFor(
                "com.samsung.android.settings",
                "com.samsung.android.settings.accessibility.AccessibilitySettings",
            ),
        )
        assertEquals(
            GuardKind.AccessibilitySettings,
            GuardMatcher.kindFor(
                "com.android.settings",
                "com.android.settings.applications.InstalledAppDetails",
            ),
        )
        // Measured on the SM-A155F: Samsung's App info activity alias resumes
        // as InstalledAppDetailsTop.
        assertEquals(
            GuardKind.AccessibilitySettings,
            GuardMatcher.kindFor(
                "com.android.settings",
                "com.android.settings.applications.InstalledAppDetailsTop",
            ),
        )
    }

    @Test
    fun deviceAdminScreensAreGuarded() {
        assertEquals(
            GuardKind.AdminProtection,
            GuardMatcher.kindFor(
                "com.android.settings",
                "com.android.settings.DeviceAdminAdd",
            ),
        )
        assertEquals(
            GuardKind.AdminProtection,
            GuardMatcher.kindFor(
                "com.android.settings",
                "com.android.settings.Settings\$DeviceAdminSettingsActivity",
            ),
        )
        assertEquals(
            GuardKind.AdminProtection,
            GuardMatcher.kindFor(
                "com.samsung.android.settings",
                "com.samsung.android.settings.applications.specialaccess.SecDeviceAdminAdd",
            ),
        )
        // A direct admin class wins over whatever context was active before.
        assertEquals(
            GuardKind.AdminProtection,
            GuardMatcher.kindFor(
                "com.android.settings",
                "com.samsung.android.settings.applications.specialaccess.SecDeviceAdminAdd",
                context = GuardKind.WebFilterSettings,
            ),
        )
    }

    @Test
    fun appcompatAdminDialogUsesRecentAdminContext() {
        assertEquals(
            GuardKind.AdminProtection,
            GuardMatcher.kindFor(
                "com.android.settings",
                "androidx.appcompat.app.AlertDialog",
                context = GuardKind.AdminProtection,
            ),
        )
    }

    @Test
    fun containerClassesAreRecognised() {
        assertTrue(GuardMatcher.isContainer("com.android.settings.SubSettings"))
        assertTrue(GuardMatcher.isContainer("androidx.appcompat.app.AlertDialog"))
        assertFalse(GuardMatcher.isContainer("com.android.settings.Settings\$VpnSettingsActivity"))
        assertFalse(GuardMatcher.isContainer(null))
    }

    @Test
    fun historyResolvesVpnGearSubSettings() {
        val lookup = GuardMatcher.contextFromHistory(
            packageName = "com.android.settings",
            currentClassName = "com.android.settings.SubSettings",
            recent = listOf(
                ActivityResume(
                    "com.android.settings",
                    "com.android.settings.Settings\$VpnSettingsActivity",
                ),
                ActivityResume("com.android.settings", "com.android.settings.SubSettings"),
            ),
        )
        assertTrue(lookup.decided)
        assertEquals(GuardKind.WebFilterSettings, lookup.kind)
    }

    @Test
    fun historyDoesNotGuardUnrelatedSubSettings() {
        val lookup = GuardMatcher.contextFromHistory(
            packageName = "com.android.settings",
            currentClassName = "com.android.settings.SubSettings",
            recent = listOf(
                ActivityResume(
                    "com.android.settings",
                    "com.android.settings.homepage.SettingsHomepageActivity",
                ),
                ActivityResume("com.android.settings", "com.android.settings.SubSettings"),
            ),
        )
        assertTrue(lookup.decided)
        assertNull(lookup.kind)
    }

    @Test
    fun historySkipsTransientAdminBeforeVpnSubSettings() {
        val lookup = GuardMatcher.contextFromHistory(
            packageName = "com.android.settings",
            currentClassName = "com.android.settings.SubSettings",
            recent = listOf(
                ActivityResume(
                    "com.android.settings",
                    "com.android.settings.Settings\$VpnSettingsActivity",
                ),
                ActivityResume(
                    "com.android.settings",
                    "com.samsung.android.settings.applications.specialaccess.SecDeviceAdminAdd",
                ),
                ActivityResume("com.android.settings", "com.android.settings.SubSettings"),
            ),
        )
        assertTrue(lookup.decided)
        assertEquals(GuardKind.WebFilterSettings, lookup.kind)
    }

    @Test
    fun historyResolvesAdminDialogFromResumedActivity() {
        val lookup = GuardMatcher.contextFromHistory(
            packageName = "com.android.settings",
            currentClassName = "androidx.appcompat.app.AlertDialog",
            recent = listOf(
                ActivityResume(
                    "com.android.settings",
                    "com.android.settings.homepage.SettingsHomepageActivity",
                ),
                ActivityResume(
                    "com.android.settings",
                    "com.samsung.android.settings.applications.specialaccess.SecDeviceAdminAdd",
                ),
            ),
        )
        assertTrue(lookup.decided)
        assertEquals(GuardKind.AdminProtection, lookup.kind)
    }

    @Test
    fun historyUsesMostRecentHandledSettingsScreen() {
        val lookup = GuardMatcher.contextFromHistory(
            packageName = "com.android.settings",
            currentClassName = "com.android.settings.SubSettings",
            recent = listOf(
                ActivityResume(
                    "com.android.settings",
                    "com.android.settings.Settings\$VpnSettingsActivity",
                ),
                ActivityResume("com.android.settings", "com.android.settings.applications.InstalledAppDetails"),
                ActivityResume("com.android.settings", "com.android.settings.SubSettings"),
            ),
        )
        assertTrue(lookup.decided)
        assertEquals(GuardKind.AccessibilitySettings, lookup.kind)
    }

    @Test
    fun historyIsUndecidedWithoutEarlierSettingsScreen() {
        val lookup = GuardMatcher.contextFromHistory(
            packageName = "com.android.settings",
            currentClassName = "com.android.settings.SubSettings",
            recent = listOf(
                ActivityResume("com.android.chrome", "com.android.chrome.Main"),
                ActivityResume("com.android.settings", "com.android.settings.SubSettings"),
            ),
        )
        assertFalse(lookup.decided)
        assertNull(lookup.kind)
    }

    @Test
    fun historyKeepsContextAcrossAnotherApp() {
        val lookup = GuardMatcher.contextFromHistory(
            packageName = "com.android.settings",
            currentClassName = "com.android.settings.SubSettings",
            recent = listOf(
                ActivityResume(
                    "com.android.settings",
                    "com.android.settings.Settings\$VpnSettingsActivity",
                ),
                ActivityResume("com.android.chrome", "com.android.chrome.Main"),
                ActivityResume("com.android.settings", "com.android.settings.SubSettings"),
            ),
        )
        assertTrue(lookup.decided)
        assertEquals(GuardKind.WebFilterSettings, lookup.kind)
    }

    @Test
    fun otherPackagesAndScreensAreNotGuarded() {
        assertNull(
            GuardMatcher.kindFor(
                "com.android.settings",
                "com.android.settings.Settings\$WifiSettingsActivity",
            ),
        )
        assertNull(
            GuardMatcher.kindFor("com.example.other", "com.android.settings.Settings\$VpnSettingsActivity"),
        )
        assertNull(GuardMatcher.kindFor("com.android.settings", null))
    }

    @Test
    fun samsungVpnNavigationAndProfileScreensAreGuarded() {
        listOf(
            "com.samsung.android.settings.connections.SecVpnSettingsActivity",
            "com.samsung.android.settings.vpn.VpnProfileActivity",
            "com.samsung.android.settings.vpn.VpnDeleteConfirmDialog",
            "com.android.settings.vpn2.AppManagementFragment",
            "com.android.settings.Settings\$VpnSettingsActivity",
        ).forEach { className ->
            assertEquals(
                className,
                GuardKind.WebFilterSettings,
                GuardMatcher.kindFor("com.samsung.android.settings", className)
                    ?: GuardMatcher.kindFor("com.android.settings", className),
            )
        }
    }

    @Test
    fun samsungVpnAppManagementContainerInheritsVpnContext() {
        assertEquals(
            GuardKind.WebFilterSettings,
            GuardMatcher.kindFor(
                "com.samsung.android.settings",
                "com.samsung.android.settings.applications.AppManagementActivity",
                context = GuardKind.WebFilterSettings,
            ),
        )
        assertTrue(
            GuardMatcher.isContainer(
                "com.samsung.android.settings.applications.AppManagementActivity",
            ),
        )
        assertNull(
            GuardMatcher.kindFor(
                "com.samsung.android.settings",
                "com.samsung.android.settings.applications.AppManagementActivity",
            ),
        )
    }

    @Test
    fun dialogActivitiesInheritVpnContext() {
        assertEquals(
            GuardKind.WebFilterSettings,
            GuardMatcher.kindFor(
                "com.samsung.android.settings",
                "com.samsung.android.settings.widget.SecAlertDialogActivity",
                context = GuardKind.WebFilterSettings,
            ),
        )
        assertTrue(
            GuardMatcher.isContainer(
                "com.samsung.android.settings.widget.SecAlertDialogActivity",
            ),
        )
    }

    @Test
    fun historyResolvesSamsungVpnProfileSubSettings() {
        val lookup = GuardMatcher.contextFromHistory(
            packageName = "com.samsung.android.settings",
            currentClassName = "com.android.settings.SubSettings",
            recent = listOf(
                ActivityResume(
                    "com.samsung.android.settings",
                    "com.samsung.android.settings.connections.SecVpnSettingsActivity",
                ),
                ActivityResume("com.android.settings", "com.android.settings.SubSettings"),
            ),
        )
        assertTrue(lookup.decided)
        assertEquals(GuardKind.WebFilterSettings, lookup.kind)
    }

    @Test
    fun unrelatedSamsungSettingsAreNotGuarded() {
        assertNull(
            GuardMatcher.kindFor(
                "com.samsung.android.settings",
                "com.samsung.android.settings.connections.WifiSettingsActivity",
            ),
        )
        assertNull(
            GuardMatcher.kindFor(
                "com.samsung.android.settings",
                "com.samsung.android.settings.applications.AppManagementActivity",
            ),
        )
    }

    @Test
    fun historyResolvesSubSettingsAcrossSettingsPackages() {
        val lookup = GuardMatcher.contextFromHistory(
            packageName = "com.android.settings",
            currentClassName = "com.android.settings.SubSettings",
            recent = listOf(
                ActivityResume(
                    "com.samsung.android.settings",
                    "com.samsung.android.settings.connections.SecVpnSettingsActivity",
                ),
                ActivityResume("com.android.settings", "com.android.settings.SubSettings"),
            ),
        )
        assertTrue(lookup.decided)
        assertEquals(GuardKind.WebFilterSettings, lookup.kind)
    }
}
