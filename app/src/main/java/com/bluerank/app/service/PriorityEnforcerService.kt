// Copyright 2026 Jason Baker
// SPDX-License-Identifier: Apache-2.0

package com.bluerank.app.service

import android.app.Notification
import android.app.Service
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.bluerank.app.BlueRankApplication
import com.bluerank.app.R
import com.bluerank.app.bluetooth.BluetoothEvent
import com.bluerank.app.bluetooth.BluetoothEventReceiver
import com.bluerank.app.bluetooth.ProfileEnforcer
import com.bluerank.app.data.db.EventLogDao
import com.bluerank.app.data.db.EventLogEntry
import com.bluerank.app.data.prefs.PriorityListRepository
import com.bluerank.app.engine.BluetoothSnapshot
import com.bluerank.app.engine.SnapshotFolder
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

// The single foreground service that owns Android lifecycle, the
// dynamic BT receiver, and the BluetoothSnapshot StateFlow. The
// snapshot → debounce → engine → apply pipeline lives in EnginePipeline
// (see that file for the data-flow diagram).
@AndroidEntryPoint
class PriorityEnforcerService : Service() {
    @Inject
    lateinit var eventLogDao: EventLogDao

    @Inject
    lateinit var priorityListRepository: PriorityListRepository

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Snapshot of which paired devices are connected on which profiles.
    // Updated synchronously when each BluetoothEvent arrives, then read
    // by the engine pipeline (after a 500 ms debounce) on a coroutine.
    private val snapshotFlow = MutableStateFlow(BluetoothSnapshot())

    private lateinit var bluetoothReceiver: BluetoothEventReceiver
    private lateinit var profileEnforcer: ProfileEnforcer
    private lateinit var enginePipeline: EnginePipeline
    private var bluetoothReceiverRegistered = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Log.i(TAG, "onCreate")
        startForeground(BlueRankApplication.NOTIFICATION_ID_SERVICE, buildNotification())
        bluetoothReceiver = BluetoothEventReceiver(::handleEvent)
        registerBluetoothReceiver()
        profileEnforcer = ProfileEnforcer(applicationContext, eventLogDao).also { it.bind() }
        enginePipeline = EnginePipeline(priorityListRepository, profileEnforcer, serviceScope)
        enginePipeline.start(snapshotFlow)
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        Log.i(TAG, "onStartCommand action=${intent?.action} flags=$flags startId=$startId")
        if (intent?.action == ACTION_STOP) {
            stopSelfSafely()
        }
        // START_STICKY so the OS revives the service after a memory-pressure
        // kill; the user's master switch + restored DataStore state decide
        // whether onStartCommand actually does anything.
        return START_STICKY
    }

    override fun onDestroy() {
        Log.i(TAG, "onDestroy")
        unregisterBluetoothReceiver()
        if (::profileEnforcer.isInitialized) profileEnforcer.unbind()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun handleEvent(event: BluetoothEvent) {
        persistEvent(event)
        snapshotFlow.update { current -> SnapshotFolder.fold(current, event) }
    }

    private fun persistEvent(event: BluetoothEvent) {
        serviceScope.launch {
            // Deliberate catch-all: this is the safety boundary between the
            // BroadcastReceiver thread and the DB. Any failure here (Room
            // SQLite, IO, OOM) must not propagate or the service would die
            // mid-receive and miss subsequent events.
            @Suppress("TooGenericExceptionCaught")
            try {
                eventLogDao.insertAndTrim(event.toEntity())
            } catch (t: Throwable) {
                Log.w(TAG, "Failed to persist BT event ${event.type}", t)
            }
        }
    }

    private fun registerBluetoothReceiver() {
        if (bluetoothReceiverRegistered) return
        val filter =
            IntentFilter().apply {
                addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
                addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
                addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
                addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED)
            }
        // BT broadcasts are protected, but we still flag NOT_EXPORTED on
        // API 33+ to make intent crystal clear. SecurityException can
        // bubble up if BLUETOOTH_CONNECT was revoked between the master
        // switch flipping on and this call landing.
        try {
            ContextCompat.registerReceiver(
                this,
                bluetoothReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            bluetoothReceiverRegistered = true
            Log.i(TAG, "Registered BluetoothEventReceiver")
        } catch (se: SecurityException) {
            Log.w(TAG, "Receiver registration denied — runtime BT permission missing?", se)
        }
    }

    private fun unregisterBluetoothReceiver() {
        if (!bluetoothReceiverRegistered) return
        try {
            unregisterReceiver(bluetoothReceiver)
        } catch (_: IllegalArgumentException) {
            // Already unregistered (e.g., onCreate registration failed).
        } finally {
            bluetoothReceiverRegistered = false
        }
    }

    private fun stopSelfSafely() {
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun buildNotification(): Notification =
        NotificationCompat.Builder(this, BlueRankApplication.CHANNEL_ID_SERVICE)
            .setContentTitle(getString(R.string.notification_service_title))
            .setContentText(getString(R.string.notification_service_text_idle))
            .setSmallIcon(R.drawable.ic_notification)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()

    companion object {
        private const val TAG = "BlueRank/Service"

        const val ACTION_START = "com.bluerank.app.action.START_SERVICE"
        const val ACTION_STOP = "com.bluerank.app.action.STOP_SERVICE"

        fun startIntent(context: Context): Intent =
            Intent(
                context,
                PriorityEnforcerService::class.java,
            ).setAction(ACTION_START)

        fun stopIntent(context: Context): Intent =
            Intent(
                context,
                PriorityEnforcerService::class.java,
            ).setAction(ACTION_STOP)
    }
}

private fun BluetoothEvent.toEntity(): EventLogEntry =
    EventLogEntry(
        timestampMs = timestampMs,
        eventType = type,
        deviceAddress = deviceAddress,
        deviceName = deviceName,
        profile = profile,
        note = note,
    )
