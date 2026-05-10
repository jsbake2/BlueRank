// Copyright 2026 Jason Baker
// SPDX-License-Identifier: Apache-2.0

package com.bluerank.app.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "event_log")
data class EventLogEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "timestamp_ms") val timestampMs: Long,
    @ColumnInfo(name = "event_type") val eventType: String,
    // Nullable so system-level events (ADAPTER_STATE_ON / SERVICE_STOPPED)
    // and bulk policy-restore events can be logged without a specific
    // device. Diverges from SPEC §3.1's non-nullable address — the
    // alternative would be a sentinel "" which is uglier in queries.
    @ColumnInfo(name = "device_address") val deviceAddress: String?,
    @ColumnInfo(name = "device_name") val deviceName: String?,
    // Bluetooth profile this event applies to ("A2DP" / "HEADSET"), or
    // null for events that aren't profile-specific (ACL connect,
    // adapter state changes, service lifecycle).
    @ColumnInfo(name = "profile") val profile: String? = null,
    // Free-text reasoning. For raw BT events this carries the state
    // transition (e.g., "DISCONNECTED -> CONNECTED"); for engine-emitted
    // events this carries the rule rationale.
    @ColumnInfo(name = "note") val note: String? = null,
)
