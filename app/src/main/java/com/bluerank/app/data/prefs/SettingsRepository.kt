// Copyright 2026 Jason Baker
// SPDX-License-Identifier: Apache-2.0

package com.bluerank.app.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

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

        // Read-only stub: written by v0.4 onboarding flow. Exposed now so
        // downstream code can subscribe without waiting for that milestone.
        val onboardingComplete: Flow<Boolean> =
            store.data.map { it[Keys.ONBOARDING_COMPLETE] ?: false }

        private object Keys {
            val SERVICE_ENABLED = booleanPreferencesKey("service_enabled")
            val ONBOARDING_COMPLETE = booleanPreferencesKey("onboarding_complete")
        }
    }
