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
import com.bluerank.app.bluetooth.BluetoothEventReceiver
import dagger.hilt.android.AndroidEntryPoint

// The single foreground service that owns all Bluetooth listening and
// (in v0.2+) policy enforcement. v0.1 stage 2 is skeleton only — the
// service runs, holds the foreground notification, and accepts START /
// STOP control intents. Receivers and the rule engine are wired in
// later stages.
@AndroidEntryPoint
class PriorityEnforcerService : Service() {

    private val bluetoothReceiver = BluetoothEventReceiver()
    private var bluetoothReceiverRegistered = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Log.i(TAG, "onCreate")
        startForeground(BlueRankApplication.NOTIFICATION_ID_SERVICE, buildNotification())
        registerBluetoothReceiver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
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
        super.onDestroy()
    }

    private fun registerBluetoothReceiver() {
        if (bluetoothReceiverRegistered) return
        val filter = IntentFilter().apply {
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
            Intent(context, PriorityEnforcerService::class.java).setAction(ACTION_START)

        fun stopIntent(context: Context): Intent =
            Intent(context, PriorityEnforcerService::class.java).setAction(ACTION_STOP)
    }
}
