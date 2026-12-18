package com.nordev.guardian.service

import com.nordev.guardian.data.web.WebFilterStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class FilterRecoveryRulesTest {
    @Test
    fun disabledFilterNeverStartsRecovery() {
        WebFilterStatus.entries.forEach { status ->
            assertEquals(
                status.name,
                FilterRecoveryAction.None,
                FilterRecoveryRules.action(enabled = false, status = status),
            )
        }
    }

    @Test
    fun activeTunnelIsAlreadyRecovered() {
        assertEquals(
            FilterRecoveryAction.AlreadyOn,
            FilterRecoveryRules.action(enabled = true, status = WebFilterStatus.On),
        )
    }

    @Test
    fun missingConsentAsksTheParentInsteadOfStarting() {
        assertEquals(
            FilterRecoveryAction.NeedsConsent,
            FilterRecoveryRules.action(enabled = true, status = WebFilterStatus.NeedsConsent),
        )
    }

    @Test
    fun anotherVpnIsReportedInsteadOfFightingForTheTunnel() {
        assertEquals(
            FilterRecoveryAction.AnotherVpn,
            FilterRecoveryRules.action(enabled = true, status = WebFilterStatus.AnotherVpn),
        )
    }

    @Test
    fun stoppedAndNetworkWaitStatesAttemptRestart() {
        listOf(
            WebFilterStatus.Stopped,
            WebFilterStatus.NoNetwork,
        ).forEach { status ->
            assertEquals(
                status.name,
                FilterRecoveryAction.StartTunnel,
                FilterRecoveryRules.action(enabled = true, status = status),
            )
        }
    }

    @Test
    fun verificationWaitsForBothSystemTunnelAndService() {
        assertEquals(
            RecoveryVerification.Waiting,
            FilterRecoveryRules.verification(
                status = WebFilterStatus.Stopped,
                running = false,
                timedOut = false,
            ),
        )
        assertEquals(
            RecoveryVerification.Waiting,
            FilterRecoveryRules.verification(
                status = WebFilterStatus.On,
                running = false,
                timedOut = false,
            ),
        )
        assertEquals(
            RecoveryVerification.Waiting,
            FilterRecoveryRules.verification(
                status = WebFilterStatus.Stopped,
                running = true,
                timedOut = false,
            ),
        )
    }

    @Test
    fun verificationOnlySucceedsWithLiveTunnelAndRunningService() {
        assertEquals(
            RecoveryVerification.Restored,
            FilterRecoveryRules.verification(
                status = WebFilterStatus.On,
                running = true,
                timedOut = false,
            ),
        )
        assertEquals(
            RecoveryVerification.Restored,
            FilterRecoveryRules.verification(
                status = WebFilterStatus.On,
                running = true,
                timedOut = true,
            ),
        )
    }

    @Test
    fun verificationReportsConsentAndOtherVpnEvenAtTimeout() {
        assertEquals(
            RecoveryVerification.NeedsConsent,
            FilterRecoveryRules.verification(
                status = WebFilterStatus.NeedsConsent,
                running = false,
                timedOut = true,
            ),
        )
        assertEquals(
            RecoveryVerification.NeedsConsent,
            FilterRecoveryRules.verification(
                status = WebFilterStatus.NeedsConsent,
                running = true,
                timedOut = false,
            ),
        )
        assertEquals(
            RecoveryVerification.AnotherVpn,
            FilterRecoveryRules.verification(
                status = WebFilterStatus.AnotherVpn,
                running = false,
                timedOut = true,
            ),
        )
    }

    @Test
    fun verificationFailsWhenTimeoutPassesWithoutTunnel() {
        listOf(
            WebFilterStatus.Stopped,
            WebFilterStatus.NoNetwork,
            WebFilterStatus.Off,
        ).forEach { status ->
            assertEquals(
                status.name,
                RecoveryVerification.Failed,
                FilterRecoveryRules.verification(
                    status = status,
                    running = false,
                    timedOut = true,
                ),
            )
        }
    }

    @Test
    fun parentTurningFilterOffAbortsVerificationEvenIfTunnelLooksOn() {
        listOf(
            WebFilterStatus.On to true,
            WebFilterStatus.On to false,
            WebFilterStatus.Stopped to false,
            WebFilterStatus.NeedsConsent to false,
            WebFilterStatus.AnotherVpn to false,
            WebFilterStatus.NoNetwork to false,
        ).forEach { (status, running) ->
            assertEquals(
                "${status.name}/running=$running",
                RecoveryVerification.Disabled,
                FilterRecoveryRules.verification(
                    status = status,
                    running = running,
                    timedOut = true,
                    enabled = false,
                ),
            )
        }
    }
}
