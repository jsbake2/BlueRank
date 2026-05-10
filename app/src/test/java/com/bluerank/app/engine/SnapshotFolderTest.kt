// Copyright 2026 Jason Baker
// SPDX-License-Identifier: Apache-2.0

package com.bluerank.app.engine

import com.bluerank.app.bluetooth.BluetoothEvent
import com.bluerank.app.data.db.EventType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SnapshotFolderTest {
    private companion object {
        const val DEVICE_A = "AA:AA:AA:AA:AA:AA"
        const val DEVICE_B = "BB:BB:BB:BB:BB:BB"
    }

    private fun event(
        type: String,
        address: String? = DEVICE_A,
        profile: String? = null,
        newState: ConnectionState? = null,
    ): BluetoothEvent =
        BluetoothEvent(
            timestampMs = 0L,
            type = type,
            deviceAddress = address,
            deviceName = null,
            profile = profile,
            newState = newState,
        )

    @Test
    fun `ACL_CONNECTED adds the device with no profile state`() {
        val out = SnapshotFolder.fold(BluetoothSnapshot(), event(EventType.ACL_CONNECTED))

        assertEquals(1, out.devices.size)
        assertEquals(DEVICE_A, out.devices.single().address)
        assertTrue(out.devices.single().profileStates.isEmpty())
    }

    @Test
    fun `ACL_CONNECTED is idempotent for an already-known device`() {
        val seeded = SnapshotFolder.fold(BluetoothSnapshot(), event(EventType.ACL_CONNECTED))

        val again = SnapshotFolder.fold(seeded, event(EventType.ACL_CONNECTED))

        assertEquals(seeded, again)
    }

    @Test
    fun `ACL_DISCONNECTED removes the device entirely`() {
        val seeded =
            SnapshotFolder.fold(
                BluetoothSnapshot(),
                event(EventType.A2DP_STATE, profile = "A2DP", newState = ConnectionState.CONNECTED),
            )

        val out = SnapshotFolder.fold(seeded, event(EventType.ACL_DISCONNECTED))

        assertNull(out.device(DEVICE_A))
    }

    @Test
    fun `A2DP_STATE creates the device when not previously seen`() {
        val out =
            SnapshotFolder.fold(
                BluetoothSnapshot(),
                event(EventType.A2DP_STATE, profile = "A2DP", newState = ConnectionState.CONNECTED),
            )

        val device = out.device(DEVICE_A)
        assertEquals(ConnectionState.CONNECTED, device?.profileStates?.get(Profile.A2DP))
    }

    @Test
    fun `A2DP_STATE updates the existing device without disturbing other profiles`() {
        val seeded =
            SnapshotFolder.fold(
                BluetoothSnapshot(),
                event(EventType.HEADSET_STATE, profile = "HEADSET", newState = ConnectionState.CONNECTED),
            )

        val out =
            SnapshotFolder.fold(
                seeded,
                event(EventType.A2DP_STATE, profile = "A2DP", newState = ConnectionState.CONNECTED),
            )

        val device = out.device(DEVICE_A)
        assertEquals(ConnectionState.CONNECTED, device?.profileStates?.get(Profile.HEADSET))
        assertEquals(ConnectionState.CONNECTED, device?.profileStates?.get(Profile.A2DP))
    }

    @Test
    fun `A2DP_STATE with null newState is a no-op`() {
        val seeded =
            SnapshotFolder.fold(
                BluetoothSnapshot(),
                event(EventType.A2DP_STATE, profile = "A2DP", newState = ConnectionState.CONNECTED),
            )

        val out =
            SnapshotFolder.fold(
                seeded,
                event(EventType.A2DP_STATE, profile = "A2DP", newState = null),
            )

        assertEquals(seeded, out)
    }

    @Test
    fun `event with null deviceAddress is a no-op`() {
        val seeded = BluetoothSnapshot(listOf(DeviceState(DEVICE_A)))

        val out =
            SnapshotFolder.fold(
                seeded,
                event(EventType.ACL_CONNECTED, address = null),
            )

        assertEquals(seeded, out)
    }

    @Test
    fun `unknown event type is a no-op`() {
        val seeded = BluetoothSnapshot(listOf(DeviceState(DEVICE_A)))

        val out =
            SnapshotFolder.fold(
                seeded,
                event(EventType.SERVICE_STARTED),
            )

        assertEquals(seeded, out)
    }

    @Test
    fun `multiple devices coexist in snapshot independently`() {
        val one =
            SnapshotFolder.fold(
                BluetoothSnapshot(),
                event(EventType.A2DP_STATE, address = DEVICE_A, profile = "A2DP", newState = ConnectionState.CONNECTED),
            )
        val two =
            SnapshotFolder.fold(
                one,
                event(EventType.A2DP_STATE, address = DEVICE_B, profile = "A2DP", newState = ConnectionState.CONNECTED),
            )

        assertEquals(2, two.devices.size)
        assertEquals(ConnectionState.CONNECTED, two.device(DEVICE_A)?.profileStates?.get(Profile.A2DP))
        assertEquals(ConnectionState.CONNECTED, two.device(DEVICE_B)?.profileStates?.get(Profile.A2DP))
    }

    @Test
    fun `state transition from CONNECTED to DISCONNECTED is reflected`() {
        val connected =
            SnapshotFolder.fold(
                BluetoothSnapshot(),
                event(EventType.A2DP_STATE, profile = "A2DP", newState = ConnectionState.CONNECTED),
            )

        val disconnected =
            SnapshotFolder.fold(
                connected,
                event(EventType.A2DP_STATE, profile = "A2DP", newState = ConnectionState.DISCONNECTED),
            )

        assertEquals(
            ConnectionState.DISCONNECTED,
            disconnected.device(DEVICE_A)?.profileStates?.get(Profile.A2DP),
        )
    }
}
