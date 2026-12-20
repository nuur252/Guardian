package com.nordev.guardian.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsStore by preferencesDataStore(name = "settings")

// Consent is stored per permission. A missing key means the disclosure has not
// been accepted yet; the system grant itself is checked separately.
class SettingsRepository(context: Context) {
    private val store = context.applicationContext.settingsStore

    val usageConsentAt: Flow<Long> = store.data.map { it[USAGE_CONSENT_AT] ?: 0L }
    val notificationConsentAt: Flow<Long> = store.data.map { it[NOTIFICATION_CONSENT_AT] ?: 0L }
    val accessibilityConsentAt: Flow<Long> = store.data.map { it[ACCESSIBILITY_CONSENT_AT] ?: 0L }
    val overlayConsentAt: Flow<Long> = store.data.map { it[OVERLAY_CONSENT_AT] ?: 0L }
    val vpnConsentAt: Flow<Long> = store.data.map { it[VPN_CONSENT_AT] ?: 0L }
    val deviceAdminConsentAt: Flow<Long> = store.data.map { it[DEVICE_ADMIN_CONSENT_AT] ?: 0L }

    // The system owns whether the admin is active. This records the parent's
    // intent so a deactivated admin reads as "needs attention" instead of a
    // neutral off, while a parent removal clears it.
    val uninstallProtectionWanted: Flow<Boolean> =
        store.data.map { it[UNINSTALL_PROTECTION_WANTED] ?: false }

    suspend fun recordUsageConsent(now: Long = System.currentTimeMillis()) {
        store.edit { it[USAGE_CONSENT_AT] = now }
    }

    suspend fun recordNotificationConsent(now: Long = System.currentTimeMillis()) {
        store.edit { it[NOTIFICATION_CONSENT_AT] = now }
    }

    suspend fun recordAccessibilityConsent(now: Long = System.currentTimeMillis()) {
        store.edit { it[ACCESSIBILITY_CONSENT_AT] = now }
    }

    suspend fun recordOverlayConsent(now: Long = System.currentTimeMillis()) {
        store.edit { it[OVERLAY_CONSENT_AT] = now }
    }

    suspend fun recordVpnConsent(now: Long = System.currentTimeMillis()) {
        store.edit { it[VPN_CONSENT_AT] = now }
    }

    suspend fun recordDeviceAdminConsent(now: Long = System.currentTimeMillis()) {
        store.edit { it[DEVICE_ADMIN_CONSENT_AT] = now }
    }

    suspend fun setUninstallProtectionWanted(wanted: Boolean) {
        store.edit { it[UNINSTALL_PROTECTION_WANTED] = wanted }
    }

    // New keys only: existing consent and protection keys keep their names and
    // values so an update from 1.0.0 preserves the parent's choices.
    val lastTamperAt: Flow<Long> = store.data.map { it[LAST_TAMPER_AT] ?: 0L }
    val tamperCount: Flow<Long> = store.data.map { it[TAMPER_COUNT] ?: 0L }

    suspend fun recordTamper(reason: String, now: Long = System.currentTimeMillis()) {
        store.edit { prefs ->
            prefs[LAST_TAMPER_AT] = now
            prefs[TAMPER_COUNT] = (prefs[TAMPER_COUNT] ?: 0L) + 1L
            prefs[LAST_TAMPER_REASON] = reason
        }
    }

    suspend fun markWatchAlert(now: Long = System.currentTimeMillis()) {
        store.edit { it[LAST_WATCH_ALERT_AT] = now }
    }

    suspend fun claimWatchAlert(now: Long = System.currentTimeMillis()): Boolean {
        var claimed = false
        store.edit { prefs ->
            val last = prefs[LAST_WATCH_ALERT_AT] ?: 0L
            if (now - last >= WATCH_ALERT_INTERVAL_MILLIS) {
                prefs[LAST_WATCH_ALERT_AT] = now
                claimed = true
            }
        }
        return claimed
    }

    private companion object {
        const val WATCH_ALERT_INTERVAL_MILLIS = 6 * 60 * 60 * 1000L

        val USAGE_CONSENT_AT = longPreferencesKey("usage_access_consent_at")
        val NOTIFICATION_CONSENT_AT = longPreferencesKey("notifications_consent_at")
        val ACCESSIBILITY_CONSENT_AT = longPreferencesKey("accessibility_consent_at")
        val OVERLAY_CONSENT_AT = longPreferencesKey("overlay_consent_at")
        val VPN_CONSENT_AT = longPreferencesKey("vpn_consent_at")
        val DEVICE_ADMIN_CONSENT_AT = longPreferencesKey("device_admin_consent_at")
        val UNINSTALL_PROTECTION_WANTED = booleanPreferencesKey("uninstall_protection_wanted")
        val LAST_TAMPER_AT = longPreferencesKey("last_tamper_at")
        val TAMPER_COUNT = longPreferencesKey("tamper_count")
        val LAST_TAMPER_REASON = stringPreferencesKey("last_tamper_reason")
        val LAST_WATCH_ALERT_AT = longPreferencesKey("last_watch_alert_at")
    }
}
