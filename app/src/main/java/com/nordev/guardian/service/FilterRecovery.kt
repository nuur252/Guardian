package com.nordev.guardian.service

import android.content.Context
import android.net.VpnService
import android.os.SystemClock
import android.util.Log
import com.nordev.guardian.BuildConfig
import com.nordev.guardian.data.prefs.PolicyRepository
import com.nordev.guardian.data.prefs.SettingsRepository
import com.nordev.guardian.data.web.WebFilterStatus
import com.nordev.guardian.data.web.WebFilterStatusReader
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

// Restores the DNS filter after the VPN is revoked, its profile is forgotten,
// or the tunnel disappears. Recovery never asks for the Parent PIN: the stored
// filter switch is the parent's instruction to keep filtering. Android still
// decides whether VPN consent exists. If consent was withdrawn, the system
// activity cannot be launched from the background, so the parent is notified
// clearly instead of claiming success. Recovery is verified against the
// system's active VPN networks, not just the service flag.
object FilterRecovery {
    private const val TAG = "GuardianRecovery"
    private const val VERIFY_TIMEOUT_MILLIS = 8_000L
    private const val VERIFY_POLL_MILLIS = 250L

    private val mutex = Mutex()

    suspend fun recover(
        context: Context,
        reason: String,
        startDelayMillis: Long = 0L,
        announce: Boolean = true,
        notifyOnRestore: Boolean = true,
    ): FilterRecoveryOutcome = mutex.withLock {
        val app = context.applicationContext
        val policy = PolicyRepository(app)
        if (!isFilterEnabled(policy)) return@withLock FilterRecoveryOutcome.Disabled
        if (startDelayMillis > 0L) delay(startDelayMillis)
        // The parent may have turned the switch off while recovery waited.
        // That is an authorized off, not a failure to fight or alert on.
        if (!isFilterEnabled(policy)) return@withLock FilterRecoveryOutcome.Disabled

        val reader = WebFilterStatusReader(app)
        val settings = SettingsRepository(app)
        val status = runCatching { reader.read(true) }
            .getOrDefault(WebFilterStatus.Stopped)
        when (FilterRecoveryRules.action(true, status)) {
            FilterRecoveryAction.None -> return@withLock FilterRecoveryOutcome.Disabled
            FilterRecoveryAction.AlreadyOn -> return@withLock FilterRecoveryOutcome.AlreadyOn
            FilterRecoveryAction.NeedsConsent -> {
                report(app, settings, reason, announce, FilterAlertKind.NeedsConsent)
                return@withLock FilterRecoveryOutcome.NeedsConsent
            }
            FilterRecoveryAction.AnotherVpn -> {
                report(app, settings, reason, announce, FilterAlertKind.AnotherVpn)
                return@withLock FilterRecoveryOutcome.AnotherVpn
            }
            FilterRecoveryAction.StartTunnel -> Unit
        }

        if (runCatching { VpnService.prepare(app) != null }.getOrDefault(true)) {
            report(app, settings, reason, announce, FilterAlertKind.NeedsConsent)
            return@withLock FilterRecoveryOutcome.NeedsConsent
        }

        var detectedPosted = false
        if (announce) {
            // Tell the parent before starting so a crash during recovery cannot
            // leave the stop silent. The outcome replaces this notification.
            settings.recordTamper(reason)
            settings.markWatchAlert()
            FilterAlertNotifier.notifyDetected(app)
            detectedPosted = true
        }

        val started = runCatching { DnsFilterVpnService.start(app) }.isSuccess
        if (!started) {
            if (!isFilterEnabled(policy)) {
                if (detectedPosted) FilterAlertNotifier.clear(app)
                return@withLock FilterRecoveryOutcome.Disabled
            }
            reportOutcome(app, settings, reason, announce, FilterAlertKind.Failed)
            return@withLock FilterRecoveryOutcome.Failed
        }

        val deadline = SystemClock.elapsedRealtime() + VERIFY_TIMEOUT_MILLIS
        var verification = RecoveryVerification.Waiting
        while (verification == RecoveryVerification.Waiting) {
            delay(VERIFY_POLL_MILLIS)
            val latest = runCatching { reader.read(true) }
                .getOrDefault(WebFilterStatus.Stopped)
            val timedOut = SystemClock.elapsedRealtime() >= deadline
            verification = FilterRecoveryRules.verification(
                status = latest,
                running = DnsFilterVpnService.isRunning(),
                timedOut = timedOut,
                enabled = isFilterEnabled(policy),
            )
        }

        if (verification == RecoveryVerification.Disabled) {
            if (detectedPosted) FilterAlertNotifier.clear(app)
            return@withLock FilterRecoveryOutcome.Disabled
        }
        if (!isFilterEnabled(policy)) {
            if (detectedPosted) FilterAlertNotifier.clear(app)
            return@withLock FilterRecoveryOutcome.Disabled
        }

        when (verification) {
            RecoveryVerification.Restored -> {
                if (notifyOnRestore) {
                    if (announce || settings.claimWatchAlert()) {
                        FilterAlertNotifier.notifyRestored(app)
                    }
                }
                if (BuildConfig.DEBUG) Log.d(TAG, "restored after $reason")
                FilterRecoveryOutcome.Restored
            }
            RecoveryVerification.NeedsConsent -> {
                reportOutcome(app, settings, reason, announce, FilterAlertKind.NeedsConsent)
                FilterRecoveryOutcome.NeedsConsent
            }
            RecoveryVerification.AnotherVpn -> {
                reportOutcome(app, settings, reason, announce, FilterAlertKind.AnotherVpn)
                FilterRecoveryOutcome.AnotherVpn
            }
            RecoveryVerification.Failed, RecoveryVerification.Waiting -> {
                reportOutcome(app, settings, reason, announce, FilterAlertKind.Failed)
                FilterRecoveryOutcome.Failed
            }
            RecoveryVerification.Disabled -> FilterRecoveryOutcome.Disabled
        }
    }

    private suspend fun isFilterEnabled(policy: PolicyRepository): Boolean =
        runCatching { policy.webFilter.first().enabled }.getOrDefault(false)

    private suspend fun report(
        app: Context,
        settings: SettingsRepository,
        reason: String,
        announce: Boolean,
        kind: FilterAlertKind,
    ) {
        if (announce) {
            settings.recordTamper(reason)
            settings.markWatchAlert()
            FilterAlertNotifier.notify(app, kind)
        } else if (settings.claimWatchAlert()) {
            settings.recordTamper(reason)
            FilterAlertNotifier.notify(app, kind)
        }
    }

    private suspend fun reportOutcome(
        app: Context,
        settings: SettingsRepository,
        reason: String,
        announce: Boolean,
        kind: FilterAlertKind,
    ) {
        if (announce) {
            FilterAlertNotifier.notify(app, kind)
        } else if (settings.claimWatchAlert()) {
            settings.recordTamper(reason)
            FilterAlertNotifier.notify(app, kind)
        }
    }
}
