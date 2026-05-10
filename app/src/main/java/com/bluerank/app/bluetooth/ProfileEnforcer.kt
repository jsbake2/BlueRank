// Copyright 2026 Jason Baker
// SPDX-License-Identifier: Apache-2.0

package com.bluerank.app.bluetooth

import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.util.Log
import com.bluerank.app.data.db.EventLogDao
import com.bluerank.app.data.db.EventLogEntry
import com.bluerank.app.data.db.EventProfile
import com.bluerank.app.data.db.EventType
import com.bluerank.app.engine.DesiredPolicy
import com.bluerank.app.engine.Profile

// !!! BLOCKING ARCHITECTURAL ISSUE — see PROGRESS.md (2026-05-10) !!!
//
// The intended implementation calls
//   BluetoothA2dp#setConnectionPolicy(BluetoothDevice, int)
//   BluetoothHeadset#setConnectionPolicy(BluetoothDevice, int)
// which CLAUDE.md states are "public APIs since 31". They are not.
// Verification on the user's local SDK (android-35/android.jar via
// `javap -p`) confirms:
//   - Neither setConnectionPolicy nor setPriority is in the public SDK.
//   - The BluetoothProfile.CONNECTION_POLICY_* constants are not exposed.
//   - Per-device connect/disconnect methods on the profile classes are
//     not exposed either.
// The methods exist as @SystemApi @hide and require BLUETOOTH_PRIVILEGED
// (signature|privileged), which a Play-Store app cannot hold.
//
// CLAUDE.md explicitly forbids reflection on @hide APIs, so we cannot
// just route around the SDK omission. This means v0.2's central
// premise — "ProfileEnforcer applies policies via setConnectionPolicy" —
// has no implementation path on stock Android.
//
// This stub keeps the EnginePipeline architecture intact (the engine
// still computes the desired-state list, the pipeline still hands
// each change to apply()). Every apply() call writes a POLICY_FAILED
// row to the event log so the user sees that enforcement is not
// happening and why. Replace this stub when the user has decided how
// to proceed.
class ProfileEnforcer(
    context: Context,
    private val eventLogDao: EventLogDao,
) {
    private val adapter: BluetoothAdapter? =
        (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    private var a2dpProxy: BluetoothA2dp? = null
    private var headsetProxy: BluetoothHeadset? = null

    private val listener =
        object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(
                profile: Int,
                proxy: BluetoothProfile,
            ) {
                when (profile) {
                    BluetoothProfile.A2DP -> {
                        a2dpProxy = proxy as BluetoothA2dp
                        Log.i(TAG, "A2DP proxy bound (read-only — no public setConnectionPolicy)")
                    }
                    BluetoothProfile.HEADSET -> {
                        headsetProxy = proxy as BluetoothHeadset
                        Log.i(TAG, "HEADSET proxy bound (read-only — no public setConnectionPolicy)")
                    }
                }
            }

            override fun onServiceDisconnected(profile: Int) {
                when (profile) {
                    BluetoothProfile.A2DP -> a2dpProxy = null
                    BluetoothProfile.HEADSET -> headsetProxy = null
                }
            }
        }

    private val callContext: Context = context

    fun bind() {
        val a = adapter
        if (a == null) {
            Log.w(TAG, "No BluetoothAdapter — proxies cannot be bound")
            return
        }
        // We still bind the proxies because they are useful for the
        // read-only side (getConnectedDevices, getConnectionState — used
        // by stage 5 reconciliation).
        a.getProfileProxy(callContext, listener, BluetoothProfile.A2DP)
        a.getProfileProxy(callContext, listener, BluetoothProfile.HEADSET)
    }

    fun unbind() {
        val a = adapter ?: return
        a2dpProxy?.let { a.closeProfileProxy(BluetoothProfile.A2DP, it) }
        headsetProxy?.let { a.closeProfileProxy(BluetoothProfile.HEADSET, it) }
        a2dpProxy = null
        headsetProxy = null
    }

    suspend fun apply(policy: DesiredPolicy) {
        // Stub: see file-top comment. Always logs POLICY_FAILED with a
        // clear reason so the event log surfaces the gap to the user
        // rather than silently going through the motions.
        persistFailure(
            policy,
            "stub: setConnectionPolicy is not in the public SDK; see PROGRESS.md 2026-05-10",
        )
    }

    private suspend fun persistFailure(
        policy: DesiredPolicy,
        reason: String,
    ) {
        // Deliberate catch-all at the persistence boundary — same reasoning
        // as PriorityEnforcerService.persistEvent.
        @Suppress("TooGenericExceptionCaught")
        try {
            eventLogDao.insertAndTrim(
                EventLogEntry(
                    timestampMs = System.currentTimeMillis(),
                    eventType = EventType.POLICY_FAILED,
                    deviceAddress = policy.deviceAddress,
                    deviceName = null,
                    profile = profileColumnName(policy.profile),
                    note = "${policy.target}: $reason",
                ),
            )
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to persist POLICY_FAILED for ${policy.deviceAddress}", t)
        }
    }

    private fun profileColumnName(profile: Profile): String =
        when (profile) {
            Profile.A2DP -> EventProfile.A2DP
            Profile.HEADSET -> EventProfile.HEADSET
        }

    private companion object {
        const val TAG = "BlueRank/Enforcer"
    }
}
