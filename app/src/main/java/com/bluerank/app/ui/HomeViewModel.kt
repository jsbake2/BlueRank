// Copyright 2026 Jason Baker
// SPDX-License-Identifier: Apache-2.0

package com.bluerank.app.ui

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bluerank.app.data.db.EventLogDao
import com.bluerank.app.data.db.EventLogEntry
import com.bluerank.app.data.prefs.SettingsRepository
import com.bluerank.app.service.PriorityEnforcerService
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val settings: SettingsRepository,
        eventLogDao: EventLogDao,
    ) : ViewModel() {
        val serviceEnabled: StateFlow<Boolean> =
            settings.serviceEnabled
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS), false)

        val events: StateFlow<List<EventLogEntry>> =
            eventLogDao.recent(EVENT_LIMIT)
                .stateIn(
                    viewModelScope,
                    SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS),
                    emptyList(),
                )

        fun setServiceEnabled(enabled: Boolean) {
            viewModelScope.launch {
                settings.setServiceEnabled(enabled)
                if (enabled) {
                    ContextCompat.startForegroundService(
                        context,
                        PriorityEnforcerService.startIntent(context),
                    )
                } else {
                    // stopService over startService(stopIntent) so we don't briefly
                    // start the service just to stop it when the user toggles off
                    // a service that wasn't running.
                    context.stopService(Intent(context, PriorityEnforcerService::class.java))
                }
            }
        }

        private companion object {
            // Cap the live UI feed; the DB still keeps up to 5,000 rows.
            const val EVENT_LIMIT = 200

            // Survive short config changes (rotation, multi-window resize)
            // without re-subscribing every flow.
            const val SUBSCRIPTION_TIMEOUT_MS = 5_000L
        }
    }
