package com.nordev.guardian.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.nordev.guardian.MainActivity
import com.nordev.guardian.R

enum class FilterAlertKind {
    Detected,
    Restored,
    NeedsConsent,
    AnotherVpn,
    Failed,
}

// Tells the parent when the tunnel is stopped outside Guardian, when recovery
// succeeds, and when Android requires a new approval. One notification ID is
// reused so a recovery result replaces the "restoring" notice instead of
// stacking several alerts.
object FilterAlertNotifier {
    private const val CHANNEL_ID = "protection_alerts"
    private const val NOTIFICATION_ID = 44

    fun notifyDetected(context: Context) = notify(context, FilterAlertKind.Detected)

    fun notifyRestored(context: Context) = notify(context, FilterAlertKind.Restored)

    fun notifyNeedsConsent(context: Context) = notify(context, FilterAlertKind.NeedsConsent)

    fun notifyAnotherVpn(context: Context) = notify(context, FilterAlertKind.AnotherVpn)

    fun notifyFailed(context: Context) = notify(context, FilterAlertKind.Failed)

    fun clear(context: Context) {
        runCatching {
            context.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
        }
    }

    fun notify(context: Context, kind: FilterAlertKind) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        createChannel(context, manager)
        if (!canPost(context, manager)) return
        val titleRes = when (kind) {
            FilterAlertKind.Detected -> R.string.alert_filter_revoked_title
            FilterAlertKind.Restored -> R.string.alert_filter_restored_title
            FilterAlertKind.NeedsConsent -> R.string.alert_filter_needs_consent_title
            FilterAlertKind.AnotherVpn -> R.string.alert_filter_another_vpn_title
            FilterAlertKind.Failed -> R.string.alert_filter_failed_title
        }
        val bodyRes = when (kind) {
            FilterAlertKind.Detected -> R.string.alert_filter_revoked_body
            FilterAlertKind.Restored -> R.string.alert_filter_restored_body
            FilterAlertKind.NeedsConsent -> R.string.alert_filter_needs_consent_body
            FilterAlertKind.AnotherVpn -> R.string.alert_filter_another_vpn_body
            FilterAlertKind.Failed -> R.string.alert_filter_failed_body
        }
        val body = context.getString(bodyRes)
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP,
            ),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_shield)
            .setContentTitle(context.getString(titleRes))
            .setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setShowWhen(true)
            .setCategory(Notification.CATEGORY_STATUS)
            .build()
        runCatching { manager.notify(NOTIFICATION_ID, notification) }
    }

    private fun canPost(context: Context, manager: NotificationManager): Boolean {
        if (!manager.areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        }
        return true
    }

    private fun createChannel(context: Context, manager: NotificationManager) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.alert_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.alert_channel_description)
        }
        manager.createNotificationChannel(channel)
    }
}
