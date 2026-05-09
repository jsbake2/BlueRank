package com.bluerank.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

// v0.1 stage 3: log-only. v0.1 stage 4 will read the master-switch
// flag from DataStore and start PriorityEnforcerService when it's on,
// respecting the user's off-state.
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_LOCKED_BOOT_COMPLETED
        ) {
            return
        }
        Log.i(TAG, "Received ${intent.action} — service auto-start lands in v0.1 stage 4")
    }

    companion object {
        private const val TAG = "BlueRank/Boot"
    }
}
