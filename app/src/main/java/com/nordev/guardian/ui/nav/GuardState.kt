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

    // True only while GuardActivity is actually resumed. The process can stay
    // alive (the VPN service is in it) after the guard is hidden with Home or
    // its activity is destroyed, so a non-null kind alone does not prove the
    // guard is still on screen.
    @Volatile
    var showing: Boolean = false
        private set

    @Volatile
    private var graceKind: GuardKind? = null

    @Volatile
    private var graceUntil: Long = 0L

    fun guard(kind: GuardKind) {
        this.kind = kind
    }

    fun setShowing(value: Boolean) {
        showing = value
    }

    fun clear() {
        kind = null
        showing = false
    }

    fun isShowing(kind: GuardKind): Boolean = this.kind == kind && showing

    fun inGrace(kind: GuardKind): Boolean =
        graceKind == kind && SystemClock.elapsedRealtime() < graceUntil

    fun graceRemainingMillis(kind: GuardKind): Long =
        if (graceKind == kind) (graceUntil - SystemClock.elapsedRealtime()).coerceAtLeast(0L) else 0L

    fun grantGrace(kind: GuardKind) {
        val now = SystemClock.elapsedRealtime()
        graceKind = kind
        graceUntil = now + GRACE_MILLIS
        clear()
    }

    private const val GRACE_MILLIS = 60_000L
}
