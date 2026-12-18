package com.nordev.guardian.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.nordev.guardian.BuildConfig
import com.nordev.guardian.service.admin.DeviceOwnerPolicy
import com.nordev.guardian.service.admin.GuardianProtection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

// The stored switch is a promise to the parent, so the tunnel has to come back
// on its own after a reboot and after an app update, instead of waiting for the
// parent to open Guardian. The system starts accessibility and restores Device
// Admin; the filter uses the same verified recovery path as any other loss.
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> Unit
            else -> return
        }
        FilterWatchJobService.schedule(context)
        val pending = goAsync()
        val app = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                GuardianProtection.enforceBuildPolicy(app)
                DeviceOwnerPolicy.applyIfDeviceOwner(app)
                val outcome = FilterRecovery.recover(
                    context = app,
                    reason = TAMPER_BOOT_STOPPED,
                    startDelayMillis = 0L,
                    announce = false,
                    notifyOnRestore = false,
                )
                if (BuildConfig.DEBUG) Log.d(TAG, "filter check: $outcome")
            } catch (_: Exception) {
                if (BuildConfig.DEBUG) Log.w(TAG, "filter not restored")
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        const val TAG = "GuardianBoot"
        const val TAMPER_BOOT_STOPPED = "boot_stopped"
    }
}
