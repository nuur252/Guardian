package com.nordev.guardian.ui.nav

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

// What kind of system screen the guard is covering. The guard matches the
// window package and class only; it never reads the text on the screen.
enum class GuardKind {
    WebFilterSettings,
    AdminProtection,
    AccessibilitySettings,
}

// Memory-only, same process as the accessibility service. A correct PIN grants
// a short grace so the parent can finish changing the screen they opened.
object GuardState {
    var kind: GuardKind? by mutableStateOf<GuardKind?>(null)
        private set

    @Volatile
    private var graceKind: GuardKind? = null

    @Volatile
    private var graceUntil: Long = 0L

    // A just-unlocked parent change in System Settings is authorized, so the
    // tunnel revocation it causes should not raise a tamper alert.
    @Volatile
    private var lastUnlockElapsed: Long = 0L

    fun guard(kind: GuardKind) {
        this.kind = kind
    }

    fun clear() {
        kind = null
    }

    fun inGrace(kind: GuardKind): Boolean =
        graceKind == kind && SystemClock.elapsedRealtime() < graceUntil

    fun wasRecentlyUnlocked(
        now: Long = SystemClock.elapsedRealtime(),
        windowMillis: Long = AUTH_WINDOW_MILLIS,
    ): Boolean = lastUnlockElapsed > 0L && now - lastUnlockElapsed in 0..windowMillis

    fun grantGrace(kind: GuardKind) {
        val now = SystemClock.elapsedRealtime()
        graceKind = kind
        graceUntil = now + GRACE_MILLIS
        lastUnlockElapsed = now
        clear()
    }

    private const val GRACE_MILLIS = 60_000L
    private const val AUTH_WINDOW_MILLIS = 120_000L
}
