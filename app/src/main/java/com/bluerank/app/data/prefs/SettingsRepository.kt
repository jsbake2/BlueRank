// Copyright 2026 Jason Baker
// SPDX-License-Identifier: Apache-2.0

package com.bluerank.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

// Single-file DataStore — DataStore enforces one delegate per filename
// process-wide, so this delegate is the only way the app reaches the
// "bluerank_settings" file.
private val Context.bluerankDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "bluerank_settings",
)

@Singleton
class SettingsRepository
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) {
        private val store = context.bluerankDataStore

        val serviceEnabled: Flow<Boolean> = store.data.map { it[Keys.SERVICE_ENABLED] ?: false }

        suspend fun setServiceEnabled(enabled: Boolean) {
            store.edit { it[Keys.SERVICE_ENABLED] = enabled }
        }

        // Read-only stubs for keys that other milestones own:
        //   onboarding_complete  → written by v0.4 onboarding flow
        //   priority_list_v1     → written by v0.3 priority-list UI
        // Exposed now so downstream code can subscribe without waiting for
        // those milestones; the "_v1" suffix on the priority list lets us
        // version the JSON schema without a DataStore migration.
        val onboardingComplete: Flow<Boolean> =
            store.data.map { it[Keys.ONBOARDING_COMPLETE] ?: false }

        val priorityListJson: Flow<String?> =
            store.data.map { it[Keys.PRIORITY_LIST_V1] }

        private object Keys {
            val SERVICE_ENABLED = booleanPreferencesKey("service_enabled")
            val ONBOARDING_COMPLETE = booleanPreferencesKey("onboarding_complete")
            val PRIORITY_LIST_V1 = stringPreferencesKey("priority_list_v1")
        }
    }
