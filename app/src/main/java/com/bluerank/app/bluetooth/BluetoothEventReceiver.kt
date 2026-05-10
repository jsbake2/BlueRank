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

// Parses raw system Bluetooth broadcasts into structured BluetoothEvents
// and pushes them through `onEvent`. The sink is whatever the foreground
// service wires up — v0.1 stage 3 persists to Room, v0.2 will also feed
// the rule engine. Logcat lines stay for live debugging.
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
                    BluetoothEvent(now, BluetoothEvent.TYPE_ACL_CONNECTED, meta.address, meta.name, null)
                }
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    Log.i(TAG, "ACL_DISCONNECTED ${meta.address ?: "?"} (${meta.name ?: "?"})")
                    BluetoothEvent(now, BluetoothEvent.TYPE_ACL_DISCONNECTED, meta.address, meta.name, null)
                }
                BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED ->
                    profileEvent(now, BluetoothEvent.TYPE_A2DP_STATE, "A2DP", meta, intent)
                BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED ->
                    profileEvent(now, BluetoothEvent.TYPE_HEADSET_STATE, "HEADSET", meta, intent)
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
        logTag: String,
        meta: DeviceMeta,
        intent: Intent,
    ): BluetoothEvent {
        val state = intent.getIntExtra(BluetoothProfile.EXTRA_STATE, -1)
        val previous = intent.getIntExtra(BluetoothProfile.EXTRA_PREVIOUS_STATE, -1)
        val transition = "${decodeState(previous)} -> ${decodeState(state)}"
        Log.i(TAG, "${logTag}_STATE ${meta.address ?: "?"} (${meta.name ?: "?"}) $transition")
        return BluetoothEvent(timestampMs, type, meta.address, meta.name, transition)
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

    private fun decodeState(state: Int): String =
        when (state) {
            BluetoothProfile.STATE_DISCONNECTED -> "DISCONNECTED"
            BluetoothProfile.STATE_CONNECTING -> "CONNECTING"
            BluetoothProfile.STATE_CONNECTED -> "CONNECTED"
            BluetoothProfile.STATE_DISCONNECTING -> "DISCONNECTING"
            -1 -> "ABSENT"
            else -> "UNKNOWN($state)"
        }

    companion object {
        const val TAG = "BlueRank/BT"
    }
}
