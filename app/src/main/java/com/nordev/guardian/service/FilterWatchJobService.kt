package com.nordev.guardian.service

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.net.VpnService
import android.util.Log
import com.nordev.guardian.BuildConfig
import com.nordev.guardian.data.prefs.PolicyRepository
import com.nordev.guardian.data.prefs.SettingsRepository
import com.nordev.guardian.data.web.WebFilterStatus
import com.nordev.guardian.data.web.WebFilterStatusReader
import com.nordev.guardian.service.admin.DeviceOwnerPolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

// Periodic recovery nudge. Android runs a periodic job at most every 15 minutes,
// so this is a safety net, not instant enforcement. It restarts the tunnel when
// consent still exists and alerts once when the stored switch is on but the
// system consent was withdrawn.
class FilterWatchJobService : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartJob(params: JobParameters): Boolean {
        scope.launch {
            try {
                val app = applicationContext
                DeviceOwnerPolicy.applyIfDeviceOwner(app)
                val settings = SettingsRepository(app)
                val enabled = PolicyRepository(app).webFilter.first().enabled
                if (enabled && !DnsFilterVpnService.isRunning()) {
                    val consentNeeded = runCatching { VpnService.prepare(app) != null }
                        .getOrDefault(true)
                    if (consentNeeded) {
                        if (settings.claimWatchAlert()) {
                            settings.recordTamper(TAMPER_NO_CONSENT)
                            FilterAlertNotifier.notifyRevoked(app)
                        }
                    } else {
                        val webStatus = WebFilterStatusReader(app).read(true)
                        if (webStatus == WebFilterStatus.Stopped ||
                            webStatus == WebFilterStatus.NoNetwork
                        ) {
                            runCatching { DnsFilterVpnService.start(app) }
                            if (BuildConfig.DEBUG) Log.d(TAG, "watchdog restarted filter")
                        }
                    }
                }
            } catch (_: Exception) {
                if (BuildConfig.DEBUG) Log.w(TAG, "watch check failed")
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean = true

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "GuardianWatch"
        private const val JOB_ID = 4301
        private const val PERIOD_MILLIS = 15 * 60 * 1000L
        private const val TAMPER_NO_CONSENT = "no_vpn_consent"

        fun schedule(context: Context) {
            val manager = context.getSystemService(JobScheduler::class.java) ?: return
            runCatching {
                val job = JobInfo.Builder(
                    JOB_ID,
                    ComponentName(context, FilterWatchJobService::class.java),
                )
                    .setPeriodic(PERIOD_MILLIS)
                    .setPersisted(true)
                    .build()
                manager.schedule(job)
            }
        }
    }
}
