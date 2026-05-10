// Copyright 2026 Jason Baker
// SPDX-License-Identifier: Apache-2.0

package com.bluerank.app.engine

// Pure domain types used by the rule engine. No Android framework
// dependencies — the engine must remain unit-testable on a vanilla JVM.

enum class Profile {
    A2DP,
    HEADSET,
}

enum class ConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    DISCONNECTING,
}

enum class PolicyTarget {
    ALLOWED,
    FORBIDDEN,
}

data class DeviceState(
    val address: String,
    // Profiles absent from this map are treated as DISCONNECTED. We do not
    // pre-fill DISCONNECTED entries because that would force every snapshot
    // builder to enumerate every Profile even when it has no information.
    val profileStates: Map<Profile, ConnectionState> = emptyMap(),
) {
    fun isConnected(profile: Profile): Boolean = profileStates[profile] == ConnectionState.CONNECTED
}

data class BluetoothSnapshot(
    val devices: List<DeviceState> = emptyList(),
) {
    fun device(address: String): DeviceState? = devices.firstOrNull { it.address == address }
}

// Ordered list of MAC addresses; index 0 is the highest-priority device.
// SPEC §2.1: lower index always wins over higher index.
data class PriorityList(
    val orderedAddresses: List<String> = emptyList(),
) {
    fun rankOf(address: String): Int? = orderedAddresses.indexOf(address).takeIf { it >= 0 }

    operator fun contains(address: String): Boolean = rankOf(address) != null
}

// One row of "what the connection-policy state SHOULD be" for a single
// (device, profile) pair, as decided by the engine. The caller diffs
// against the BT subsystem's current policy and applies only the deltas.
data class DesiredPolicy(
    val deviceAddress: String,
    val profile: Profile,
    val target: PolicyTarget,
    val rationale: String,
)
