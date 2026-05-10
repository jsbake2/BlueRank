// Copyright 2026 Jason Baker
// SPDX-License-Identifier: Apache-2.0

package com.bluerank.app.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

// exportSchema=false is intentional for v0.1 (pre-release, schema not yet
// stable, fallbackToDestructiveMigration in the Hilt module). Flip to true
// and add a schemas/ directory when we cut the first migration, no later
// than v1.0 internal testing.
@Database(
    entities = [EventLogEntry::class],
    version = 1,
    exportSchema = false,
)
abstract class BlueRankDatabase : RoomDatabase() {
    abstract fun eventLogDao(): EventLogDao

    companion object {
        const val NAME = "bluerank.db"
    }
}
