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
    @ColumnInfo(name = "device_address") val deviceAddress: String?,
    @ColumnInfo(name = "device_name") val deviceName: String?,
    @ColumnInfo(name = "details") val details: String?,
)
