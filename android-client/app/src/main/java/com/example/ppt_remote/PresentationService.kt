package com.example.ppt_remote

import android.annotation.SuppressLint
import android.app.*
import android.bluetooth.*
import android.bluetooth.le.*
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.MediaMetadata
import android.media.VolumeProvider
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import android.os.ParcelUuid
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.UUID

class PresentationService : Service() {

    enum class BleStatus {
        STOPPED,
        BLUETOOTH_OFF,
        ADVERTISING,
        CONNECTED,
        ERROR
    }

    private val CHANNEL_ID = "PresentationServiceChannel"
    private var mediaSession: MediaSession? = null

    private var bluetoothManager: BluetoothManager? = null
    private var bluetoothGattServer: BluetoothGattServer? = null
    private var bluetoothLeAdvertiser: BluetoothLeAdvertiser? = null
    private var connectedDevice: BluetoothDevice? = null
    private var isAdvertising = false

    // UUIDs must match the Windows Server exactly
    private val SERVICE_UUID = UUID.fromString("0000ffe0-0000-1000-8000-00805f9b34fb")
    private val CHARACTERISTIC_UUID = UUID.fromString("0000ffe1-0000-1000-8000-00805f9b34fb")

    private var characteristic: BluetoothGattCharacteristic? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var receiversRegistered = false

    companion object {
        var isRunning: Boolean = false
            private set
        val statusFlow = MutableStateFlow(BleStatus.STOPPED)
        val connectedDeviceNameFlow = MutableStateFlow<String?>(null)
    }

    private val systemEventReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                    when (state) {
                        BluetoothAdapter.STATE_OFF, BluetoothAdapter.STATE_TURNING_OFF -> {
                            Log.w("BLE", "Bluetooth turned OFF")
                            connectedDevice = null
                            connectedDeviceNameFlow.value = null
                            isAdvertising = false
                            statusFlow.value = BleStatus.BLUETOOTH_OFF
                            updateNotification("Bluetooth mati — nyalakan Bluetooth")
                        }
                        BluetoothAdapter.STATE_ON -> {
                            Log.d("BLE", "Bluetooth turned ON, restarting GATT server")
                            if (isRunning) {
                                try {
                                    setupBluetoothServer()
                                } catch (e: SecurityException) {
                                    Log.e("BLE", "Permission error restarting BLE: ${e.message}")
                                }
                            }
                        }
                    }
                }
                Intent.ACTION_SCREEN_OFF -> {
                    // Keep WakeLock & MediaSession priority active when screen locks
                    acquireWakeLock()
                    reactivateMediaSession()
                }
                Intent.ACTION_SCREEN_ON -> {
                    if (isRunning) {
                        reactivateMediaSession()
                    }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        createNotificationChannel()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                1,
                buildNotification("Menginisialisasi..."),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
            )
        } else {
            startForeground(1, buildNotification("Menginisialisasi..."))
        }

        registerSystemReceivers()

        try {
            setupBluetoothServer()
            setupMediaSession()
            acquireWakeLock()
        } catch (e: SecurityException) {
            Log.e("BLE", "Permission not granted: ${e.message}")
            statusFlow.value = BleStatus.ERROR
            updateNotification("Izin Bluetooth belum diberikan")
        }
    }

    private fun registerSystemReceivers() {
        if (receiversRegistered) return
        val filter = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(systemEventReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(systemEventReceiver, filter)
        }
        receiversRegistered = true
    }

    private fun buildNotification(status: String): Notification {
        val pendingIntent: PendingIntent =
            Intent(this, MainActivity::class.java).let { notificationIntent ->
                PendingIntent.getActivity(
                    this, 0, notificationIntent,
                    PendingIntent.FLAG_IMMUTABLE
                )
            }

        val stopIntent = Intent(this, PresentationService::class.java).apply {
            action = "ACTION_STOP_SERVICE"
        }
        val stopPendingIntent = PendingIntent.getService(
            this, 1, stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("PPT Remote")
            .setContentText(status)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentIntent(pendingIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Hentikan", stopPendingIntent)
            .setOngoing(true)
            .build()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent != null) {
            when (intent.action) {
                "ACTION_SEND_NEXT" -> sendCommand("CMD_NEXT")
                "ACTION_SEND_PREV" -> sendCommand("CMD_PREV")
                "ACTION_STOP_SERVICE" -> {
                    Log.d("BLE", "ACTION_STOP_SERVICE received")
                    stopSelfAndNotification()
                    return START_NOT_STICKY
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun stopSelfAndNotification() {
        isRunning = false
        statusFlow.value = BleStatus.STOPPED
        connectedDeviceNameFlow.value = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.cancel(1)
        notificationManager.cancelAll()
        stopSelf()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val serviceChannel = NotificationChannel(
                CHANNEL_ID,
                "PPT Remote Service Channel",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(serviceChannel)
        }
    }

    @SuppressLint("MissingPermission")
    private fun setupBluetoothServer() {
        bluetoothManager = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        val adapter = bluetoothManager?.adapter
        if (adapter == null || !adapter.isEnabled) {
            Log.w("BLE", "Bluetooth adapter unavailable or disabled")
            connectedDevice = null
            connectedDeviceNameFlow.value = null
            statusFlow.value = BleStatus.BLUETOOTH_OFF
            updateNotification("Bluetooth mati — nyalakan Bluetooth")
            return
        }

        // Clean up any previous server/advertising instance before recreating
        stopBleInternal()

        bluetoothLeAdvertiser = adapter.bluetoothLeAdvertiser
        if (bluetoothLeAdvertiser == null) {
            Log.e("BLE", "BLE Advertiser unavailable on this device")
            statusFlow.value = BleStatus.ERROR
            updateNotification("Perangkat tidak mendukung BLE Peripheral")
            return
        }

        val gattServerCallback = object : BluetoothGattServerCallback() {
            override fun onConnectionStateChange(device: BluetoothDevice, status: Int, newState: Int) {
                super.onConnectionStateChange(device, status, newState)
                if (newState == BluetoothProfile.STATE_CONNECTED) {
                    Log.d("BLE", "Device connected: ${device.address}")
                    connectedDevice = device
                    connectedDeviceNameFlow.value = device.name ?: device.address
                    statusFlow.value = BleStatus.CONNECTED
                    updateNotification("Terhubung ke PC")
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    Log.d("BLE", "Device disconnected: ${device.address}")
                    if (connectedDevice?.address == device.address) {
                        connectedDevice = null
                        connectedDeviceNameFlow.value = null
                        statusFlow.value = if (adapter.isEnabled) BleStatus.ADVERTISING else BleStatus.BLUETOOTH_OFF
                        updateNotification(
                            if (adapter.isEnabled) "Menunggu koneksi PC..." else "Bluetooth mati — nyalakan Bluetooth"
                        )
                    }
                }
            }

            override fun onCharacteristicReadRequest(
                device: BluetoothDevice, requestId: Int, offset: Int,
                characteristic: BluetoothGattCharacteristic
            ) {
                bluetoothGattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, offset, "OK".toByteArray())
            }

            override fun onDescriptorWriteRequest(
                device: BluetoothDevice, requestId: Int,
                descriptor: BluetoothGattDescriptor,
                preparedWrite: Boolean, responseNeeded: Boolean,
                offset: Int, value: ByteArray
            ) {
                if (responseNeeded) {
                    bluetoothGattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, offset, value)
                }
            }
        }

        bluetoothGattServer = bluetoothManager?.openGattServer(this, gattServerCallback)

        val service = BluetoothGattService(SERVICE_UUID, BluetoothGattService.SERVICE_TYPE_PRIMARY)
        characteristic = BluetoothGattCharacteristic(
            CHARACTERISTIC_UUID,
            BluetoothGattCharacteristic.PROPERTY_READ or BluetoothGattCharacteristic.PROPERTY_NOTIFY,
            BluetoothGattCharacteristic.PERMISSION_READ
        )

        val cccdUuid = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
        val descriptor = BluetoothGattDescriptor(
            cccdUuid,
            BluetoothGattDescriptor.PERMISSION_READ or BluetoothGattDescriptor.PERMISSION_WRITE
        )
        characteristic?.addDescriptor(descriptor)

        service.addCharacteristic(characteristic)
        bluetoothGattServer?.addService(service)

        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_BALANCED)
            .setConnectable(true)
            .setTimeout(0)
            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_MEDIUM)
            .build()

        // Keep primary packet under 31 bytes (UUID only); put device name in scan response.
        val data = AdvertiseData.Builder()
            .setIncludeDeviceName(false)
            .addServiceUuid(ParcelUuid(SERVICE_UUID))
            .build()

        val scanResponse = AdvertiseData.Builder()
            .setIncludeDeviceName(true)
            .build()

        bluetoothLeAdvertiser?.startAdvertising(settings, data, scanResponse, advertiseCallback)
        statusFlow.value = BleStatus.ADVERTISING
        updateNotification("Menunggu koneksi PC...")
    }

    private val advertiseCallback = object : AdvertiseCallback() {
        override fun onStartSuccess(settingsInEffect: AdvertiseSettings) {
            isAdvertising = true
            Log.d("BLE", "Advertising started successfully")
        }

        override fun onStartFailure(errorCode: Int) {
            isAdvertising = false
            Log.e("BLE", "Advertising failed: $errorCode")
            statusFlow.value = BleStatus.ERROR
            updateNotification("Gagal broadcast Bluetooth ($errorCode)")
        }
    }

    private fun setupMediaSession() {
        val session = MediaSession(this, "PPTRemoteSession")
        @Suppress("DEPRECATION")
        session.setFlags(
            MediaSession.FLAG_HANDLES_MEDIA_BUTTONS or MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS
        )

        val volumeProvider = object : VolumeProvider(VOLUME_CONTROL_RELATIVE, 100, 50) {
            override fun onAdjustVolume(direction: Int) {
                if (direction == 1) {
                    sendCommand("CMD_NEXT")
                } else if (direction == -1) {
                    sendCommand("CMD_PREV")
                }
            }
        }

        session.setPlaybackToRemote(volumeProvider)
        mediaSession = session
        reactivateMediaSession()
    }

    private fun reactivateMediaSession() {
        val session = mediaSession ?: return
        val stateBuilder = PlaybackState.Builder()
            .setActions(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PLAY_PAUSE)
            .setState(PlaybackState.STATE_PLAYING, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1.0f)
        session.setPlaybackState(stateBuilder.build())
        session.setMetadata(MediaMetadata.Builder().build())
        session.isActive = true
    }

    @SuppressLint("MissingPermission")
    private fun sendCommand(cmd: String) {
        val dev = connectedDevice ?: return
        val char = characteristic ?: return
        val gatt = bluetoothGattServer ?: return

        acquireWakeLock()
        Log.d("BLE", "Sending command: $cmd")
        val payload = cmd.toByteArray(Charsets.UTF_8)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gatt.notifyCharacteristicChanged(dev, char, false, payload)
        } else {
            @Suppress("DEPRECATION")
            char.value = payload
            @Suppress("DEPRECATION")
            gatt.notifyCharacteristicChanged(dev, char, false)
        }
    }

    private fun updateNotification(text: String) {
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(1, buildNotification(text))
    }

    @SuppressLint("MissingPermission")
    private fun stopBleInternal() {
        try {
            if (isAdvertising) {
                bluetoothLeAdvertiser?.stopAdvertising(advertiseCallback)
                isAdvertising = false
            }
        } catch (e: Exception) {
            Log.e("BLE", "Error stopping advertising: ${e.message}")
        }
        try {
            bluetoothGattServer?.close()
            bluetoothGattServer = null
        } catch (e: Exception) {
            Log.e("BLE", "Error closing GATT server: ${e.message}")
        }
    }

    @SuppressLint("MissingPermission")
    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
        statusFlow.value = BleStatus.STOPPED
        connectedDeviceNameFlow.value = null

        if (receiversRegistered) {
            try {
                unregisterReceiver(systemEventReceiver)
            } catch (_: Exception) {
            }
            receiversRegistered = false
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.cancel(1)
        notificationManager.cancelAll()

        releaseWakeLock()
        try {
            mediaSession?.isActive = false
            mediaSession?.release()
            mediaSession = null
        } catch (e: Exception) {
            Log.e("BLE", "Error releasing mediaSession: ${e.message}")
        }
        stopBleInternal()
    }

    private fun acquireWakeLock() {
        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (wakeLock == null) {
            wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "PPTRemote::WakeLock")
        }
        if (wakeLock?.isHeld != true) {
            wakeLock?.acquire(4 * 60 * 60 * 1000L /* 4 hours max */)
        }
    }

    private fun releaseWakeLock() {
        if (wakeLock?.isHeld == true) {
            wakeLock?.release()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
