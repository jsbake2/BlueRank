// Copyright 2026 Jason Baker
// SPDX-License-Identifier: Apache-2.0

package com.bluerank.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import dagger.hilt.android.HiltAndroidApp

// The notification channel must exist before PriorityEnforcerService
// calls startForeground() on API 26+; we create it here so the service
// never has to special-case "channel not yet ready".
@HiltAndroidApp
class BlueRankApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        ensureServiceNotificationChannel()
    }

    private fun ensureServiceNotificationChannel() {
        val mgr = getSystemService(NotificationManager::class.java) ?: return
        if (mgr.getNotificationChannel(CHANNEL_ID_SERVICE) != null) return
        val channel =
            NotificationChannel(
                CHANNEL_ID_SERVICE,
                getString(R.string.notification_channel_service_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.notification_channel_service_description)
                setShowBadge(false)
            }
        mgr.createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_ID_SERVICE = "bluerank_service"
        const val NOTIFICATION_ID_SERVICE = 1
    }
}
