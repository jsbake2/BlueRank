// Copyright 2026 Jason Baker
// SPDX-License-Identifier: Apache-2.0

package com.bluerank.app.data.db

// String constants for the `event_type` column. Centralised here so the
// receiver, the engine pipeline, the UI, and the test fixtures all agree
// on the wire format. Values must stay stable across versions because
// the event log persists them; never rename a constant value (you can
// rename the property name freely).
object EventType {
    // Raw Bluetooth broadcasts parsed by BluetoothEventReceiver.
    const val ACL_CONNECTED = "ACL_CONNECTED"
    const val ACL_DISCONNECTED = "ACL_DISCONNECTED"
    const val A2DP_STATE = "A2DP_STATE"
    const val HEADSET_STATE = "HEADSET_STATE"

    // BluetoothAdapter system events (v0.2 stage 5 reconciliation).
    const val ADAPTER_STATE_ON = "ADAPTER_STATE_ON"
    const val ADAPTER_STATE_OFF = "ADAPTER_STATE_OFF"

    // Engine + ProfileEnforcer events (v0.2 stage 3+).
    const val POLICY_APPLIED = "POLICY_APPLIED"
    const val POLICY_RESTORED = "POLICY_RESTORED"
    const val POLICY_FAILED = "POLICY_FAILED"
    const val SERVICE_STARTED = "SERVICE_STARTED"
    const val SERVICE_STOPPED = "SERVICE_STOPPED"
}

// String constants for the `profile` column. Mirror the engine's
// Profile enum but as strings so the persisted log is decoupled from
// engine-internal type renames.
object EventProfile {
    const val A2DP = "A2DP"
    const val HEADSET = "HEADSET"
}
