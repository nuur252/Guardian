package com.nordev.guardian.service

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.PowerManager
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import com.nordev.guardian.BuildConfig
import com.nordev.guardian.data.prefs.PolicyRepository
import com.nordev.guardian.data.prefs.SettingsRepository
import com.nordev.guardian.domain.block.AccessDecision
import com.nordev.guardian.domain.block.AlwaysAllowed
import com.nordev.guardian.domain.block.PolicySnapshot
import com.nordev.guardian.service.admin.UninstallProtectionPolicy
import com.nordev.guardian.ui.block.BlockActivity
import com.nordev.guardian.ui.guard.GuardActivity
import com.nordev.guardian.ui.nav.ActivityResume
import com.nordev.guardian.ui.nav.BlockState
import com.nordev.guardian.ui.nav.GuardKind
import com.nordev.guardian.ui.nav.GuardMatcher
import com.nordev.guardian.ui.nav.GuardState
import java.time.LocalDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Declared so the user can grant Accessibility in system settings. The service
// watches window state changes and asks the policy engine whether the focused
// app is blocked. It does not read node text, perform gestures, or retrieve
// window content.
class GuardianAccessibilityService : AccessibilityService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val policy: PolicySnapshot
        get() = sharedPolicy

    @Volatile
    private var webFilterEnabled = true

    @Volatile
    private var uninstallProtectionWanted = false

    // The delayed Settings check must not fire after the parent already left
    // or after another Settings screen took over.
    @Volatile
    private var lastWindowPackage: String? = null

    // The last non-keyboard screen, used to re-arm the guard when the
    // 60-second grace expires while the parent is still on that screen.
    @Volatile
    private var lastContentPackage: String? = null

    @Volatile
    private var lastContentClass: String? = null

    private var graceRecheck: Job? = null

    @Volatile
    private var settingsEventSeq: Long = 0L

    // Home, keyboards, the dialer, the clock, and Guardian itself never get a
    // pause screen. The static part lives in the domain; the rest depends on
    // this phone. The IMEs and home app are tracked separately so they do not
    // erase the Settings context that guarded containers inherit.
    private val keyboardPackages: Set<String> by lazy {
        (getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)
            ?.enabledInputMethodList
            ?.map { it.packageName }
            ?.toSet()
            .orEmpty()
    }

    private val homePackage: String? by lazy {
        runCatching {
            packageManager.resolveActivity(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                PackageManager.MATCH_DEFAULT_ONLY,
            )?.activityInfo?.packageName
        }.getOrNull()
    }

    // Context for Settings screens that share one class, such as SubSettings
    // behind the VPN list's gear or Samsung's appcompat Device Admin dialog.
    // It is package and class history only; no screen text is read.
    @Volatile
    private var settingsContext: GuardKind? = null

    private val alwaysAllowed: Set<String> by lazy {
        buildSet {
            addAll(AlwaysAllowed.packages)
            addAll(keyboardPackages)
            homePackage?.let(::add)
            add(packageName)
        }
    }

    // Rules come from storage, not from a parent screen. The service is started
    // by the system at boot, so schedules and limits apply before anyone opens
    // Guardian.
    override fun onCreate() {
        super.onCreate()
        val repository = PolicyRepository(this)
        scope.launch {
            repository.snapshot.collect { sharedPolicy = it }
        }
        scope.launch {
            repository.webFilter.collect { filter ->
                webFilterEnabled = filter.enabled
                if (!filter.enabled) GuardState.clear()
            }
        }
        scope.launch {
            SettingsRepository(applicationContext).uninstallProtectionWanted.collect { wanted ->
                uninstallProtectionWanted = wanted
            }
        }
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        scope.cancel()
        super.onDestroy()
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val packageName = event.packageName?.toString() ?: return
        val className = event.className?.toString()
        lastWindowPackage = packageName
        if (packageName !in keyboardPackages) {
            lastContentPackage = packageName
            lastContentClass = className
        }
        if (packageName in SETTINGS_PACKAGES) settingsEventSeq += 1L
        if (packageName in alwaysAllowed) {
            if (BuildConfig.DEBUG) Log.d(TAG, "skip $packageName")
            return
        }
        if (packageName in SETTINGS_PACKAGES && GuardMatcher.isContainer(className)) {
            // Samsung shows SecDeviceAdminAdd as an appcompat dialog, so the
            // event class is androidx.appcompat.app.AlertDialog and the
            // activity name never arrives here. The VPN gear also opens a
            // generic SubSettings screen. Resolve the context from recent
            // resumed activity class names first, then fall back to the last
            // handled Settings screen. No view content is read.
            val seq = settingsEventSeq
            scope.launch {
                delay(SETTINGS_CLASS_DELAY_MS)
                if (lastWindowPackage != packageName || settingsEventSeq != seq) return@launch
                val lookup = GuardMatcher.contextFromHistory(
                    packageName = packageName,
                    currentClassName = className,
                    recent = recentResumedActivities(),
                )
                val context = if (lookup.decided) {
                    settingsContext = lookup.kind
                    lookup.kind
                } else {
                    settingsContext
                }
                val kind = guardKindFor(packageName, className, context) ?: return@launch
                settingsContext = kind
                raiseGuard(kind, packageName, className)
            }
        } else {
            val guardKind = guardKindFor(packageName, className, settingsContext)
            if (guardKind != null) {
                if (packageName in SETTINGS_PACKAGES) settingsContext = guardKind
                if (raiseGuard(guardKind, packageName, className)) return
            } else if (packageName in SETTINGS_PACKAGES) {
                settingsContext = null
            }
        }
        val decision = evaluate(packageName)
        if (BuildConfig.DEBUG) Log.d(TAG, "decide $packageName -> $decision")
        if (decision is AccessDecision.Blocked) {
            BlockState.block(packageName, decision.reason)
            runCatching {
                startActivity(
                    Intent(this, BlockActivity::class.java).addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP,
                    ),
                )
            }
        } else {
            BlockState.clear()
        }
    }

    // Arming depends on the parent's intent, not on the screen: a guard fires
    // only while the matching protection is on, and a correct PIN grants grace
    // so the parent can finish the change they started.
    private fun raiseGuard(
        kind: GuardKind,
        packageName: String,
        className: String?,
    ): Boolean {
        val applies = GuardPolicy.applies(
            kind = kind,
            webFilterEnabled = webFilterEnabled,
            uninstallProtectionEnabled = UninstallProtectionPolicy.enabled,
            uninstallProtectionWanted = uninstallProtectionWanted,
        )
        if (!applies) return false
        if (GuardState.inGrace(kind)) {
            // The parent is still inside the 60-second window. Check again when
            // it expires so walking away on this screen does not leave it open.
            scheduleGraceRecheck(kind, packageName, className)
            return false
        }
        if (BuildConfig.DEBUG) Log.d(TAG, "guard $kind $className")
        GuardState.guard(kind)
        runCatching {
            startActivity(
                Intent(this, GuardActivity::class.java)
                    .putExtra(GuardActivity.EXTRA_KIND, kind.name)
                    .addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP,
                    ),
            )
        }
        return true
    }

    private fun scheduleGraceRecheck(
        kind: GuardKind,
        packageName: String,
        className: String?,
    ) {
        val remaining = GuardState.graceRemainingMillis(kind)
        if (remaining <= 0L) return
        graceRecheck?.cancel()
        graceRecheck = scope.launch {
            delay(remaining + GRACE_RECHECK_MARGIN_MILLIS)
            if (!canShowGuardNow()) return@launch
            if (GuardState.inGrace(kind) || GuardState.kind != null) return@launch
            if (lastContentPackage != packageName || lastContentClass != className) {
                return@launch
            }
            val resolved = GuardMatcher.kindFor(packageName, className, settingsContext)
            if (resolved != kind) return@launch
            raiseGuard(kind, packageName, className)
        }
    }

    private fun canShowGuardNow(): Boolean {
        val power = getSystemService(PowerManager::class.java)
        val keyguard = getSystemService(KeyguardManager::class.java)
        return power?.isInteractive == true && keyguard?.isKeyguardLocked != true
    }

    private fun recentResumedActivities(): List<ActivityResume> {
        val stats = getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return emptyList()
        val now = System.currentTimeMillis()
        val events = stats.queryEvents(now - SETTINGS_LOOKBACK_MS, now) ?: return emptyList()
        val event = UsageEvents.Event()
        val resumed = ArrayList<ActivityResume>()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType != UsageEvents.Event.ACTIVITY_RESUMED) continue
            val pkg = event.packageName ?: continue
            val cls = event.className ?: continue
            resumed += ActivityResume(pkg, cls)
        }
        return resumed
    }

    private fun evaluate(packageName: String): AccessDecision {
        val now = System.currentTimeMillis()
        val statsManager = getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
        val usedMillis = statsManager?.queryUsageStats(
            UsageStatsManager.INTERVAL_DAILY,
            now - MILLIS_PER_DAY,
            now,
        )?.firstOrNull { it.packageName == packageName }?.totalTimeInForeground ?: 0L
        return policy.decide(packageName, usedMillis, LocalDateTime.now(), alwaysAllowed)
    }

    override fun onInterrupt() = Unit

    // Package and class only. Measured on the SM-A155F: the system VPN list is
    // com.android.settings.Settings$VpnSettingsActivity. The suffix also catches
    // AOSP's VpnSettings fragment and OEM wrappers. Private DNS is not a
    // standalone screen on this phone, and Quick Settings cannot be guarded.
    // The DeviceAdminAdd suffix plus the Samsung deactivation class cover the
    // uninstall protection guard. The matching rules live in GuardMatcher.
    private fun guardKindFor(
        packageName: String,
        className: String?,
        context: GuardKind? = null,
    ): GuardKind? = GuardMatcher.kindFor(packageName, className, context)

    companion object {
        private const val MILLIS_PER_DAY = 86_400_000L
        private const val SETTINGS_CLASS_DELAY_MS = 300L
        private const val SETTINGS_LOOKBACK_MS = 120_000L
        private const val GRACE_RECHECK_MARGIN_MILLIS = 150L
        private const val TAG = "Guardian"
        private const val SETTINGS_PACKAGE = "com.android.settings"
        private val SETTINGS_PACKAGES = setOf(SETTINGS_PACKAGE, "com.samsung.android.settings")

        // The platform owns the service lifecycle. The parent removal screen
        // only needs the live instance so the service can disable itself; no
        // other component holds a reference.
        @Volatile
        private var instance: GuardianAccessibilityService? = null

        fun requestStop() {
            instance?.disableSelf()
        }

        // Shared across instances: the platform can create more than one service
        // instance, and the last one is not always the one receiving events.
        @Volatile
        private var sharedPolicy = PolicySnapshot()
    }
}
