// Copyright 2026 Jason Baker
// SPDX-License-Identifier: Apache-2.0

package com.bluerank.app.bluetooth

// Pure data carrier handed from BluetoothEventReceiver to whatever sink
// the foreground service wires up. Kept free of Room/Android types so the
// receiver stays unit-testable and so future consumers (rule engine in
// v0.2) can subscribe to the same shape without touching persistence.
data class BluetoothEvent(
    val timestampMs: Long,
    val type: String,
    val deviceAddress: String?,
    val deviceName: String?,
    val details: String?,
) {
    companion object {
        const val TYPE_ACL_CONNECTED = "ACL_CONNECTED"
        const val TYPE_ACL_DISCONNECTED = "ACL_DISCONNECTED"
        const val TYPE_A2DP_STATE = "A2DP_STATE"
        const val TYPE_HEADSET_STATE = "HEADSET_STATE"
    }
}
