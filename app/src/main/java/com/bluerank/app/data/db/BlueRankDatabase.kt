// Copyright 2026 Jason Baker
// SPDX-License-Identifier: Apache-2.0

package com.bluerank.app.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

// exportSchema=false is intentional for v0.1/v0.2 (pre-release, schema
// not yet stable, fallbackToDestructiveMigration in the Hilt module).
// Flip to true and add a schemas/ directory when we cut the first
// migration, no later than v1.0 internal testing.
//
// Version history:
//   1: initial event_log table (v0.1).
//   2: added `profile` column; renamed `details` → `note` to align with
//      SPEC §3.1 ahead of v0.2's POLICY_APPLIED rows. Destructive
//      upgrade — pre-release, no installed users to migrate.
@Database(
    entities = [EventLogEntry::class],
    version = 2,
    exportSchema = false,
)
abstract class BlueRankDatabase : RoomDatabase() {
    abstract fun eventLogDao(): EventLogDao

    companion object {
        const val NAME = "bluerank.db"
    }
}
