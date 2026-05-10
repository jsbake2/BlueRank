// Copyright 2026 Jason Baker
// SPDX-License-Identifier: Apache-2.0

package com.bluerank.app.engine

import com.bluerank.app.bluetooth.BluetoothEvent
import com.bluerank.app.data.db.EventType

// Pure function that folds a BluetoothEvent into a BluetoothSnapshot.
// Lives here (not in the service) so the snapshot-update logic is
// unit-testable on a vanilla JVM without spinning a foreground service.
//
// Contract:
//   - ACL_CONNECTED: ensure the device exists in the snapshot. We can't
//     know its profile state from an ACL event alone — the profile-
//     specific A2DP_STATE / HEADSET_STATE events that follow will fill
//     that in.
//   - ACL_DISCONNECTED: remove the device entirely. Any pending profile
//     states are now stale.
//   - A2DP_STATE / HEADSET_STATE: if the event carries a parsed
//     `newState`, set the device's per-profile state. If the device
//     wasn't already in the snapshot (profile event arrived before
//     ACL), create it.
//   - All other event types: snapshot unchanged.
//   - Events with a null deviceAddress: snapshot unchanged.
object SnapshotFolder {
    fun fold(
        snapshot: BluetoothSnapshot,
        event: BluetoothEvent,
    ): BluetoothSnapshot {
        val address = event.deviceAddress ?: return snapshot
        return when (event.type) {
            EventType.ACL_CONNECTED -> snapshot.ensureDevice(address)
            EventType.ACL_DISCONNECTED -> snapshot.removeDevice(address)
            EventType.A2DP_STATE -> snapshot.applyProfileState(address, Profile.A2DP, event.newState)
            EventType.HEADSET_STATE -> snapshot.applyProfileState(address, Profile.HEADSET, event.newState)
            else -> snapshot
        }
    }

    private fun BluetoothSnapshot.ensureDevice(address: String): BluetoothSnapshot {
        if (devices.any { it.address == address }) return this
        return copy(devices = devices + DeviceState(address))
    }

    private fun BluetoothSnapshot.removeDevice(address: String): BluetoothSnapshot =
        copy(devices = devices.filterNot { it.address == address })

    private fun BluetoothSnapshot.applyProfileState(
        address: String,
        profile: Profile,
        state: ConnectionState?,
    ): BluetoothSnapshot {
        if (state == null) return this
        val existing = devices.firstOrNull { it.address == address }
        val updated =
            if (existing != null) {
                existing.copy(profileStates = existing.profileStates + (profile to state))
            } else {
                DeviceState(address, mapOf(profile to state))
            }
        return copy(devices = devices.filterNot { it.address == address } + updated)
    }
}
