// Copyright 2026 Jason Baker
// SPDX-License-Identifier: Apache-2.0

package com.bluerank.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class EventLogDao {
    @Insert
    abstract suspend fun insert(entry: EventLogEntry): Long

    @Query("SELECT * FROM event_log ORDER BY id DESC LIMIT :limit")
    abstract fun recent(limit: Int): Flow<List<EventLogEntry>>

    @Query("SELECT COUNT(*) FROM event_log")
    abstract suspend fun count(): Int

    // Trim by id (autoincrement, monotonic) rather than timestamp so a
    // backwards clock change can't strand old rows. When row count < keep
    // the WHERE clause matches nothing.
    @Query("DELETE FROM event_log WHERE id <= (SELECT MAX(id) FROM event_log) - :keep")
    abstract suspend fun trim(keep: Int)

    @Transaction
    open suspend fun insertAndTrim(
        entry: EventLogEntry,
        keep: Int = MAX_ROWS,
    ) {
        insert(entry)
        trim(keep)
    }

    companion object {
        // Cap mandated by CLAUDE.md ("Cap the event log at 5,000 rows").
        const val MAX_ROWS = 5_000
    }
}
