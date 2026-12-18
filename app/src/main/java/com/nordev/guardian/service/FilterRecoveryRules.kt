package com.nordev.guardian.service

import com.nordev.guardian.data.web.WebFilterStatus

// Pure decisions for restoring the filter after Android stops it outside
// Guardian. Kept free of Android framework calls so both the start decision and
// the post-start verification can be unit-tested.
enum class FilterRecoveryOutcome {
    Disabled,
    AlreadyOn,
    NeedsConsent,
    AnotherVpn,
    Restored,
    Failed,
}

enum class FilterRecoveryAction {
    None,
    AlreadyOn,
    NeedsConsent,
    AnotherVpn,
    StartTunnel,
}

enum class RecoveryVerification {
    Waiting,
    Restored,
    NeedsConsent,
    AnotherVpn,
    Failed,
    Disabled,
}

object FilterRecoveryRules {
    fun action(enabled: Boolean, status: WebFilterStatus): FilterRecoveryAction {
        if (!enabled) return FilterRecoveryAction.None
        return when (status) {
            WebFilterStatus.On -> FilterRecoveryAction.AlreadyOn
            WebFilterStatus.NeedsConsent -> FilterRecoveryAction.NeedsConsent
            WebFilterStatus.AnotherVpn -> FilterRecoveryAction.AnotherVpn
            WebFilterStatus.Off,
            WebFilterStatus.Stopped,
            WebFilterStatus.NoNetwork,
            -> FilterRecoveryAction.StartTunnel
        }
    }

    // A restart is only a success once the system reports a VPN network with
    // Guardian's tunnel addresses and the service still considers itself up.
    // The system tunnel is checked directly, so a saved "on" switch or a
    // foreground notification alone never verifies recovery.
    fun verification(
        status: WebFilterStatus,
        running: Boolean,
        timedOut: Boolean,
        enabled: Boolean = true,
    ): RecoveryVerification = when {
        !enabled -> RecoveryVerification.Disabled
        status == WebFilterStatus.On && running -> RecoveryVerification.Restored
        status == WebFilterStatus.NeedsConsent -> RecoveryVerification.NeedsConsent
        status == WebFilterStatus.AnotherVpn -> RecoveryVerification.AnotherVpn
        timedOut -> RecoveryVerification.Failed
        else -> RecoveryVerification.Waiting
    }
}
