package com.nordev.guardian.service

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.util.Log
import com.nordev.guardian.BuildConfig
import com.nordev.guardian.service.admin.DeviceOwnerPolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

// Periodic recovery nudge. Android runs a periodic job at most every 15 minutes,
// so this is a safety net, not instant enforcement. It uses the same verified
// recovery path as an immediate VPN loss and alerts at most once per watch
// window when recovery needs the parent or fails.
class FilterWatchJobService : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartJob(params: JobParameters): Boolean {
        scope.launch {
            try {
                val app = applicationContext
                DeviceOwnerPolicy.applyIfDeviceOwner(app)
                val outcome = FilterRecovery.recover(
                    context = app,
                    reason = TAMPER_WATCH_STOPPED,
                    startDelayMillis = 0L,
                    announce = false,
                )
                if (BuildConfig.DEBUG) Log.d(TAG, "filter check: $outcome")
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
        private const val TAMPER_WATCH_STOPPED = "watch_stopped"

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
