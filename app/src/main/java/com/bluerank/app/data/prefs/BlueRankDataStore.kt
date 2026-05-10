// Copyright 2026 Jason Baker
// SPDX-License-Identifier: Apache-2.0

package com.bluerank.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore

// Single source-of-truth delegate for the app's Preferences DataStore.
// DataStore enforces "one active instance per filename per process" so
// every repository that needs to read/write `bluerank_settings` MUST go
// through this extension rather than declaring its own `by
// preferencesDataStore(...)` delegate.
internal val Context.bluerankDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "bluerank_settings",
)
