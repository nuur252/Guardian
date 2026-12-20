package com.nordev.guardian.service

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.nordev.guardian.BuildConfig
import com.nordev.guardian.ui.guard.GuardActivity
import com.nordev.guardian.ui.nav.ActivityResume
import com.nordev.guardian.ui.nav.GuardKind
import com.nordev.guardian.ui.nav.GuardMatcher
import com.nordev.guardian.ui.nav.GuardState

// Fallback used only while the Accessibility service is off. UsageStats
// exposes resumed activity package and class names, not screen text. This
// mirrors the Accessibility guard's matching and context rules.
internal class SettingsUsageWatcher(
    private val context: Context,
    private val applies: (GuardKind) -> Boolean,
) {
    private val stats = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
    private val main = Handler(Looper.getMainLooper())
    private val recent = ArrayDeque<ActivityResume>()
    private val seen = LinkedHashSet<String>()
    private var lastQueryEnd = 0L
    @Volatile
    private var latestPackage: String? = null
    @Volatile
    private var latestClass: String? = null
    private var settingsContext: GuardKind? = null
    private var primedOnce = false
    private var lastLaunchKind: GuardKind? = null
    private var lastLaunchElapsed = 0L

    fun reset() {
        recent.clear()
        seen.clear()
        lastQueryEnd = 0L
        latestPackage = null
        latestClass = null
        settingsContext = null
        primedOnce = false
        lastLaunchKind = null
        lastLaunchElapsed = 0L
    }

    fun start() {
        val manager = stats ?: return
        val now = System.currentTimeMillis()
        if (!primedOnce) {
            primedOnce = true
            val lookback = INITIAL_LOOKBACK_MILLIS
            val events = manager.queryEvents((now - lookback).coerceAtLeast(0L), now)
            val event = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                record(event)
            }
            lastQueryEnd = now
        } else {
            poll()
            return
        }
        evaluateLatest()
    }

    fun poll() {
        val manager = stats ?: return
        val now = System.currentTimeMillis()
        val from = maxOf(
            lastQueryEnd - OVERLAP_MILLIS,
            now - RESUME_LOOKBACK_MILLIS,
        ).coerceAtLeast(0L)
        val events = manager.queryEvents(from, now)
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            record(event)
        }
        lastQueryEnd = now
        // Re-evaluate even when no new activity resumed: the 60-second grace
        // can expire while the parent (or a child picking the phone back up)
        // is still sitting on the same VPN settings screen.
        evaluateLatest()
    }

    private fun record(event: UsageEvents.Event): Boolean {
        if (event.eventType != UsageEvents.Event.ACTIVITY_RESUMED) return false
        val pkg = event.packageName ?: return false
        val cls = event.className ?: return false
        val key = "${event.timeStamp}|$pkg|$cls"
        if (!seen.add(key)) return false
        while (seen.size > SEEN_LIMIT) seen.remove(seen.first())
        recent.addLast(ActivityResume(pkg, cls))
        while (recent.size > RECENT_LIMIT) recent.removeFirst()
        latestPackage = pkg
        latestClass = cls
        return true
    }

    private fun evaluateLatest() {
        val pkg = latestPackage ?: return
        val cls = latestClass ?: return
        val inSettings = pkg in SETTINGS_PACKAGES
        val kind = if (inSettings && GuardMatcher.isContainer(cls)) {
            val lookup = GuardMatcher.contextFromHistory(pkg, cls, recent.toList())
            val contextKind = if (lookup.decided) {
                settingsContext = lookup.kind
                lookup.kind
            } else {
                settingsContext
            }
            GuardMatcher.kindFor(pkg, cls, contextKind)
        } else {
            val direct = GuardMatcher.kindFor(pkg, cls, settingsContext)
            if (inSettings) settingsContext = direct
            direct
        } ?: return
        if (!applies(kind) || GuardState.inGrace(kind)) return
        main.post {
            if (!applies(kind) || GuardState.inGrace(kind)) return@post
            if (latestPackage != pkg || latestClass != cls) return@post
            // A correctly launched guard arms GuardState in GuardActivity.
            // While it is visibly showing, don't launch it again. A hidden or
            // destroyed activity leaves the process alive because of the VPN
            // service, so kind alone is not proof the guard is still on screen.
            if (GuardState.isShowing(kind)) return@post
            val nowElapsed = SystemClock.elapsedRealtime()
            if (lastLaunchKind == kind &&
                nowElapsed - lastLaunchElapsed < LAUNCH_RETRY_MILLIS
            ) {
                return@post
            }
            lastLaunchKind = kind
            lastLaunchElapsed = nowElapsed
            if (BuildConfig.DEBUG) Log.d(TAG, "fallback guard $kind $cls")
            runCatching {
                context.startActivity(
                    Intent(context, GuardActivity::class.java)
                        .putExtra(GuardActivity.EXTRA_KIND, kind.name)
                        .addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP,
                        ),
                )
            }.onFailure {
                if (BuildConfig.DEBUG) Log.w(TAG, "fallback guard launch failed", it)
            }
        }
    }

    private companion object {
        const val TAG = "GuardianFallback"
        const val INITIAL_LOOKBACK_MILLIS = 24 * 60 * 60 * 1000L
        const val RESUME_LOOKBACK_MILLIS = 5_000L
        const val OVERLAP_MILLIS = 2_000L
        const val SEEN_LIMIT = 120
        const val RECENT_LIMIT = 40
        const val LAUNCH_RETRY_MILLIS = 1_000L
        val SETTINGS_PACKAGES = setOf("com.android.settings", "com.samsung.android.settings")
    }
}
