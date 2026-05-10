// Copyright 2026 Jason Baker
// SPDX-License-Identifier: Apache-2.0

package com.bluerank.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat
import com.bluerank.app.data.prefs.SettingsRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

// Restarts the foreground service after device boot iff the user had
// the master switch on. Honours the off-state per CLAUDE.md
// ("Be restartable on boot via a BootReceiver — only if the user has
// enabled the service").
@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {
    @Inject
    lateinit var settings: SettingsRepository

    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_LOCKED_BOOT_COMPLETED
        ) {
            return
        }
        // The receiver is declared directBootAware=false (stage 2), so
        // we're never invoked pre-unlock. LOCKED_BOOT_COMPLETED would
        // still be re-delivered alongside BOOT_COMPLETED post-unlock —
        // act only on BOOT_COMPLETED to avoid double-start.
        if (action == Intent.ACTION_LOCKED_BOOT_COMPLETED) {
            Log.i(TAG, "LOCKED_BOOT_COMPLETED — waiting for BOOT_COMPLETED")
            return
        }

        val pending = goAsync()
        // Fresh scope per delivery; goAsync extends the receiver's
        // lifetime past onReceive(), and pending.finish() in the
        // finally block lets the OS reclaim the process.
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            // Deliberate catch-all: the receiver is a process-boundary and
            // any uncaught failure here would crash a system-level
            // BroadcastReceiver thread on every boot. Log and move on.
            @Suppress("TooGenericExceptionCaught")
            try {
                val enabled = settings.serviceEnabled.first()
                if (enabled) {
                    ContextCompat.startForegroundService(
                        context,
                        PriorityEnforcerService.startIntent(context),
                    )
                    Log.i(TAG, "BOOT_COMPLETED — service_enabled=true; started service")
                } else {
                    Log.i(TAG, "BOOT_COMPLETED — service_enabled=false; idle")
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Boot start failed", t)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val TAG = "BlueRank/Boot"
    }
}
