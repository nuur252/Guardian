package com.nordev.guardian.service

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import com.nordev.guardian.BuildConfig
import com.nordev.guardian.data.permissions.AccessibilityAccessChecker
import com.nordev.guardian.data.permissions.OverlayAccessChecker
import com.nordev.guardian.data.permissions.UsageAccessChecker
import com.nordev.guardian.ui.nav.GuardKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

// Watches the Accessibility grant while the filter is on. Turning it off is
// reported to the parent immediately, and the VPN service runs the UsageStats
// fallback so a guarded Settings screen can still show the Parent PIN prompt.
internal class SettingsGuardMonitor(
    private val context: Context,
    private val scope: CoroutineScope,
    private val applies: (GuardKind) -> Boolean,
) {
    private val checker = AccessibilityAccessChecker(context)
    private val usageChecker = UsageAccessChecker(context)
    private val overlayChecker = OverlayAccessChecker(context)
    private val main = Handler(Looper.getMainLooper())
    private val watcher = SettingsUsageWatcher(context, applies)
    private var observer: ContentObserver? = null
    private var receiver: BroadcastReceiver? = null
    private var pollJob: Job? = null
    private var started = false
    @Volatile
    private var accessibilityOn: Boolean? = null
    @Volatile
    private var accessibilityAlertShown = false
    @Volatile
    private var fallbackAlertReady: Boolean? = null
    @Volatile
    private var screenOn = false

    fun start() {
        if (started) return
        started = true
        screenOn = canWatch()
        val observer = object : ContentObserver(main) {
            override fun onChange(selfChange: Boolean) {
                scope.launch {
                    delay(RECHECK_DELAY_MILLIS)
                    refresh()
                }
            }
        }
        val resolver = context.contentResolver
        resolver.registerContentObserver(
            Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES),
            false,
            observer,
        )
        resolver.registerContentObserver(
            Settings.Secure.getUriFor(Settings.Secure.ACCESSIBILITY_ENABLED),
            false,
            observer,
        )
        this.observer = observer
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                screenOn = when (intent?.action) {
                    Intent.ACTION_SCREEN_OFF -> false
                    else -> canWatch()
                }
                updatePolling()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        val registered = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                context.registerReceiver(receiver, filter)
            }
        }.isSuccess
        if (registered) this.receiver = receiver
        refresh()
    }

    fun stop() {
        if (!started) return
        started = false
        pollJob?.cancel()
        pollJob = null
        watcher.reset()
        if (accessibilityAlertShown) {
            accessibilityAlertShown = false
            fallbackAlertReady = null
            FilterAlertNotifier.clearAccessibilityAlert(context)
        }
        observer?.let { context.contentResolver.unregisterContentObserver(it) }
        observer = null
        receiver?.let { runCatching { context.unregisterReceiver(it) } }
        receiver = null
    }

    private fun refresh() {
        if (!started) return
        val active = guardActive()
        val granted = checker.isGranted()
        if (!active) {
            if (accessibilityAlertShown) {
                accessibilityAlertShown = false
                fallbackAlertReady = null
                FilterAlertNotifier.clearAccessibilityAlert(context)
            }
            accessibilityOn = granted
            updatePolling()
            return
        }
        if (granted != accessibilityOn) {
            accessibilityOn = granted
            if (granted) {
                accessibilityAlertShown = false
                fallbackAlertReady = null
                FilterAlertNotifier.clearAccessibilityAlert(context)
            } else {
                if (BuildConfig.DEBUG) Log.d(TAG, "accessibility off; starting fallback watcher")
                fallbackAlertReady = null
                updateAccessibilityAlert(force = true)
            }
        } else if (!granted) {
            // The fallback depends on Usage access and Display over other apps.
            // Re-check while Accessibility is off so the alert stops claiming
            // a fallback works after one of those grants is removed.
            updateAccessibilityAlert(force = false)
        }
        updatePolling()
    }

    private fun updateAccessibilityAlert(force: Boolean) {
        if (!started || accessibilityOn != false || !guardActive()) return
        val ready = usageChecker.isGranted() && overlayChecker.isGranted()
        if (!force && ready == fallbackAlertReady) return
        fallbackAlertReady = ready
        accessibilityAlertShown = true
        FilterAlertNotifier.notifyAccessibilityOff(context, ready)
    }

    private fun guardActive(): Boolean =
        applies(GuardKind.WebFilterSettings) || applies(GuardKind.AdminProtection)

    private fun canWatch(): Boolean {
        val power = context.getSystemService(PowerManager::class.java)
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        return power?.isInteractive == true && keyguard?.isKeyguardLocked != true
    }

    private fun updatePolling() {
        // UsageStats returns nothing without Usage access. Polling anyway would
        // leave the last seen screen stale and could re-show the guard over an
        // unrelated app after the permission is removed.
        val watch = started && guardActive() && accessibilityOn == false && screenOn &&
            usageChecker.isGranted()
        if (!watch) {
            pollJob?.cancel()
            pollJob = null
            watcher.reset()
            return
        }
        if (pollJob?.isActive == true) return
        pollJob = scope.launch {
            watcher.start()
            var ticks = 0
            while (isActive) {
                delay(POLL_INTERVAL_MILLIS)
                watcher.poll()
                if (++ticks >= READINESS_CHECK_TICKS) {
                    ticks = 0
                    if (!usageChecker.isGranted()) {
                        updatePolling()
                        break
                    }
                    updateAccessibilityAlert(force = false)
                }
            }
        }
    }

    private companion object {
        const val TAG = "GuardianGuardMonitor"
        const val RECHECK_DELAY_MILLIS = 300L
        const val POLL_INTERVAL_MILLIS = 200L
        const val READINESS_CHECK_TICKS = 5
    }
}
