// Copyright 2026 Jason Baker
// SPDX-License-Identifier: Apache-2.0

package com.bluerank.app.bluetooth

// Pure data carrier handed from BluetoothEventReceiver to whatever sink
// the foreground service wires up. Kept free of Room/Android types so the
// receiver stays unit-testable and so future consumers (rule engine in
// v0.2) can subscribe to the same shape without touching persistence.
//
// `type` values are constants from data.db.EventType. `note` mirrors the
// EventLogEntry column of the same name — for raw BT events it carries
// the state transition (e.g., "DISCONNECTED -> CONNECTED").
data class BluetoothEvent(
    val timestampMs: Long,
    val type: String,
    val deviceAddress: String?,
    val deviceName: String?,
    val profile: String? = null,
    val note: String? = null,
)
