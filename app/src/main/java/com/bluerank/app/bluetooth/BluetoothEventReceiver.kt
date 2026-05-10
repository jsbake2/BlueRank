// Copyright 2026 Jason Baker
// SPDX-License-Identifier: Apache-2.0

package com.bluerank.app.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.bluerank.app.data.db.EventProfile
import com.bluerank.app.data.db.EventType
import com.bluerank.app.engine.ConnectionState

// Parses raw system Bluetooth broadcasts into structured BluetoothEvents
// and pushes them through `onEvent`. The sink is whatever the foreground
// service wires up — v0.1 stage 3 persists to Room, v0.2 also feeds the
// snapshot + rule engine pipeline. Logcat lines stay for live debugging.
//
// Registered dynamically by PriorityEnforcerService so we don't burn
// battery while the user has the master switch off.
class BluetoothEventReceiver(
    private val onEvent: (BluetoothEvent) -> Unit,
) : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val now = System.currentTimeMillis()
        val device = extractDevice(intent)
        val meta = DeviceMeta(address = device?.address, name = safeName(device))

        val event =
            when (val action = intent.action) {
                BluetoothDevice.ACTION_ACL_CONNECTED -> {
                    Log.i(TAG, "ACL_CONNECTED ${meta.address ?: "?"} (${meta.name ?: "?"})")
                    BluetoothEvent(now, EventType.ACL_CONNECTED, meta.address, meta.name)
                }
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    Log.i(TAG, "ACL_DISCONNECTED ${meta.address ?: "?"} (${meta.name ?: "?"})")
                    BluetoothEvent(now, EventType.ACL_DISCONNECTED, meta.address, meta.name)
                }
                BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED ->
                    profileEvent(now, EventType.A2DP_STATE, EventProfile.A2DP, meta, intent)
                BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED ->
                    profileEvent(now, EventType.HEADSET_STATE, EventProfile.HEADSET, meta, intent)
                else -> {
                    Log.w(TAG, "Unhandled action: $action")
                    null
                }
            }

        if (event != null) onEvent(event)
    }

    private fun profileEvent(
        timestampMs: Long,
        type: String,
        profile: String,
        meta: DeviceMeta,
        intent: Intent,
    ): BluetoothEvent {
        val stateInt = intent.getIntExtra(BluetoothProfile.EXTRA_STATE, -1)
        val previousInt = intent.getIntExtra(BluetoothProfile.EXTRA_PREVIOUS_STATE, -1)
        val newState = parseState(stateInt)
        val transition = "${stateLabel(previousInt)} -> ${stateLabel(stateInt)}"
        Log.i(TAG, "${profile}_STATE ${meta.address ?: "?"} (${meta.name ?: "?"}) $transition")
        return BluetoothEvent(
            timestampMs = timestampMs,
            type = type,
            deviceAddress = meta.address,
            deviceName = meta.name,
            profile = profile,
            newState = newState,
            note = transition,
        )
    }

    private data class DeviceMeta(val address: String?, val name: String?)

    private fun extractDevice(intent: Intent): BluetoothDevice? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }

    // BluetoothDevice#getName needs BLUETOOTH_CONNECT on API 31+; if the
    // user hasn't granted it yet (pre-onboarding) we'd otherwise crash
    // the receiver thread.
    @SuppressLint("MissingPermission")
    private fun safeName(device: BluetoothDevice?): String? =
        try {
            device?.name
        } catch (_: SecurityException) {
            null
        }

    private fun parseState(state: Int): ConnectionState? =
        when (state) {
            BluetoothProfile.STATE_DISCONNECTED -> ConnectionState.DISCONNECTED
            BluetoothProfile.STATE_CONNECTING -> ConnectionState.CONNECTING
            BluetoothProfile.STATE_CONNECTED -> ConnectionState.CONNECTED
            BluetoothProfile.STATE_DISCONNECTING -> ConnectionState.DISCONNECTING
            else -> null
        }

    private fun stateLabel(state: Int): String =
        parseState(state)?.name ?: when (state) {
            -1 -> "ABSENT"
            else -> "UNKNOWN($state)"
        }

    companion object {
        const val TAG = "BlueRank/BT"
    }
}
