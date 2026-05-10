// Copyright 2026 Jason Baker
// SPDX-License-Identifier: Apache-2.0

package com.bluerank.app.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

// Reads and writes the user's ordered priority list as a single
// pipe-separated string under the DataStore key `priority_list_v1`
// (per SPEC §3.1). v0.2 default is empty — UI to edit the list lands
// in v0.3.
//
// The "_v1" suffix on the key is deliberate: a future schema bump
// (e.g., per-profile ranks in v0.5) introduces `priority_list_v2` and
// migrates in code, avoiding a DataStore migration. See the
// 2026-05-09 decision-log entry.
@Singleton
class PriorityListRepository
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) {
        private val store = context.bluerankDataStore

        val priority: Flow<List<String>> =
            store.data.map { prefs -> PrioritySerializer.decode(prefs[KEY]) }

        suspend fun setPriority(addresses: List<String>) {
            store.edit { prefs ->
                prefs[KEY] = PrioritySerializer.encode(addresses)
            }
        }

        private companion object {
            val KEY = stringPreferencesKey("priority_list_v1")
        }
    }

// Pure serialization helpers, exposed `internal` so the unit tests in
// the matching test source-set can exercise the parsing edge cases
// without needing a real DataStore.
internal object PrioritySerializer {
    private const val SEPARATOR = "|"

    fun encode(addresses: List<String>): String = addresses.joinToString(SEPARATOR)

    fun decode(stored: String?): List<String> {
        if (stored.isNullOrEmpty()) return emptyList()
        // filter blanks defensively: an empty string between two pipes
        // (e.g. accidental "AA||BB") shouldn't surface as a phantom
        // address that would later short-circuit a snapshot lookup.
        return stored.split(SEPARATOR).filter { it.isNotBlank() }
    }
}
