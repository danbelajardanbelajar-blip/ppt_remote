package com.example.ppt_remote

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.ppt_remote.theme.PptRemoteTheme
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.stringResource


import android.widget.Toast

class MainActivity : ComponentActivity() {

    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent?): Boolean {
        if (!PresentationService.isRunning) return super.onKeyDown(keyCode, event)

        when (keyCode) {
            android.view.KeyEvent.KEYCODE_VOLUME_UP -> {
                val intent = android.content.Intent(this, PresentationService::class.java).apply {
                    action = "ACTION_SEND_NEXT"
                }
                startService(intent)
                return true
            }
            android.view.KeyEvent.KEYCODE_VOLUME_DOWN -> {
                val intent = android.content.Intent(this, PresentationService::class.java).apply {
                    action = "ACTION_SEND_PREV"
                }
                startService(intent)
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    private var isServiceRunning by mutableStateOf(false)
    private var isBluetoothEnabled by mutableStateOf(true)
    private var isBackgroundVolumeEnabled by mutableStateOf(false)
    private var showAboutDialog by mutableStateOf(false)
    private var showPrivacyDialog by mutableStateOf(false)
    private var showExitDialog by mutableStateOf(false)
    private var pendingStartAfterEnableBluetooth = false
    private val appVersionName by lazy {
        @Suppress("DEPRECATION")
        packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
    }

    private val enableBluetoothLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { _ ->
        isBluetoothEnabled = isBluetoothOn()
        if (isBluetoothEnabled && pendingStartAfterEnableBluetooth) {
            pendingStartAfterEnableBluetooth = false
            startPresentationService()
        } else {
            pendingStartAfterEnableBluetooth = false
            if (!isBluetoothEnabled) {
                Toast.makeText(this, "Bluetooth harus menyala untuk menjalankan remote.", Toast.LENGTH_LONG).show()
            }
        }
    }

    private val bluetoothStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == BluetoothAdapter.ACTION_STATE_CHANGED) {
                isBluetoothEnabled = isBluetoothOn()
            }
        }
    }

    private val requiredPermissions = mutableListOf<String>().apply {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(Manifest.permission.BLUETOOTH_CONNECT)
            add(Manifest.permission.BLUETOOTH_ADVERTISE)
        } else {
            add(Manifest.permission.BLUETOOTH)
            add(Manifest.permission.BLUETOOTH_ADMIN)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.POST_NOTIFICATIONS)
        }
    }.toTypedArray()

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.entries.all { it.value }
        if (allGranted) {
            ensureBluetoothEnabledAndStart()
        } else {
            Toast.makeText(this, "Permissions denied! Cannot start service.", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        isServiceRunning = PresentationService.isRunning
        isBluetoothEnabled = isBluetoothOn()
        updateBackgroundVolumeStatus()

        val btFilter = IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(bluetoothStateReceiver, btFilter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(bluetoothStateReceiver, btFilter)
        }

        // Keep the screen on so the app doesn't go to sleep and volume keys keep working
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        setContent {
            PptRemoteTheme {
                // On first launch (before any user decision), immediately present the
                // dedicated full-screen prominent disclosure activity.
                LaunchedEffect(Unit) {
                    if (!BackgroundVolumeConsent.hasDecision(this@MainActivity)) {
                        startActivity(
                            Intent(this@MainActivity, AccessibilityDisclosureActivity::class.java)
                        )
                    }
                }
                val bleStatus by PresentationService.statusFlow.collectAsState()
                // Modern Dark Gradient Background
                val backgroundBrush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF0F2027), Color(0xFF203A43), Color(0xFF2C5364))
                )
                
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(backgroundBrush)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .systemBarsPadding()
                            .padding(horizontal = 24.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 24.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Header
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    "PPT REMOTE", 
                                    fontSize = androidx.compose.ui.unit.TextUnit(28f, androidx.compose.ui.unit.TextUnitType.Sp),
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    letterSpacing = androidx.compose.ui.unit.TextUnit(3f, androidx.compose.ui.unit.TextUnitType.Sp)
                                )
                                if (!isBluetoothEnabled) {
                                    Text("Bluetooth Mati", color = Color(0xFFFF5252), modifier = Modifier.padding(top = 4.dp), fontWeight = FontWeight.SemiBold)
                                } else if (isServiceRunning) {
                                    when (bleStatus) {
                                        PresentationService.BleStatus.CONNECTED ->
                                            Text("Terhubung ke PC", color = Color(0xFF00E676), modifier = Modifier.padding(top = 4.dp), fontWeight = FontWeight.SemiBold)
                                        PresentationService.BleStatus.BLUETOOTH_OFF ->
                                            Text("Bluetooth Mati", color = Color(0xFFFF5252), modifier = Modifier.padding(top = 4.dp), fontWeight = FontWeight.SemiBold)
                                        PresentationService.BleStatus.ERROR ->
                                            Text("Gagal memulai Bluetooth", color = Color(0xFFFF5252), modifier = Modifier.padding(top = 4.dp), fontWeight = FontWeight.SemiBold)
                                        else ->
                                            Text("Menunggu koneksi PC...", color = Color(0xFFFFD54F), modifier = Modifier.padding(top = 4.dp))
                                    }
                                } else {
                                    Text("Layanan Berhenti", color = Color.LightGray, modifier = Modifier.padding(top = 4.dp))
                                }
                            }
                            OutlinedButton(
                                onClick = { showExitDialog = true },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFF5252)),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFF5252).copy(alpha = 0.7f)),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Keluar ✕", color = Color(0xFFFF5252), fontWeight = FontWeight.Bold)
                            }
                        }

                        // Bluetooth Off Warning Banner
                        if (!isBluetoothEnabled) {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = Color(0x33FF5252)),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFF5252))
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        "Bluetooth Belum Menyala",
                                        color = Color(0xFFFF8A80),
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        "Nyalakan Bluetooth di HP agar laptop/PC bisa menemukan dan terhubung ke PPT Remote.",
                                        color = Color.White.copy(alpha = 0.9f),
                                        fontSize = androidx.compose.ui.unit.TextUnit(13f, androidx.compose.ui.unit.TextUnitType.Sp)
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Button(
                                        onClick = { requestEnableBluetooth(startAfterEnable = false) },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF5252)),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text("Nyalakan Bluetooth", color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        // Main Controls
                        Column(
                            modifier = Modifier.padding(vertical = 16.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (isServiceRunning) {
                                // Previous Slide Button (Smaller)
                                Button(
                                    onClick = { 
                                        val intent = android.content.Intent(this@MainActivity, PresentationService::class.java).apply { action = "ACTION_SEND_PREV" }
                                        startService(intent)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(100.dp),
                                    shape = RoundedCornerShape(24.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0x33FFFFFF)),
                                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp)
                                ) {
                                    Text("◀  PREVIOUS", fontSize = androidx.compose.ui.unit.TextUnit(24f, androidx.compose.ui.unit.TextUnitType.Sp), color = Color.White, fontWeight = FontWeight.Medium)
                                }
                                
                                Spacer(modifier = Modifier.height(24.dp))
                                
                                // Next Slide Button (Massive)
                                Button(
                                    onClick = { 
                                        val intent = android.content.Intent(this@MainActivity, PresentationService::class.java).apply { action = "ACTION_SEND_NEXT" }
                                        startService(intent)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(200.dp),
                                    shape = RoundedCornerShape(32.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00BFFF)),
                                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 8.dp, pressedElevation = 2.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("NEXT  ▶", fontSize = androidx.compose.ui.unit.TextUnit(40f, androidx.compose.ui.unit.TextUnitType.Sp), color = Color.Black, fontWeight = FontWeight.Black)
                                    }
                                }
                                
                                Spacer(modifier = Modifier.height(32.dp))
                                
                                // Stop Service Button
                                OutlinedButton(
                                    onClick = { stopPresentationService() },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFF5252)),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFF5252))
                                ) {
                                    Text("◼  Hentikan Remote")
                                }
                            } else {
                                // Start Service Button
                                Button(
                                    onClick = { checkPermissionsAndStart() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(80.dp),
                                    shape = RoundedCornerShape(24.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E676)),
                                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 8.dp)
                                ) {
                                    Text("▶  MULAI REMOTE", fontSize = androidx.compose.ui.unit.TextUnit(24f, androidx.compose.ui.unit.TextUnitType.Sp), color = Color.Black, fontWeight = FontWeight.Bold)
                                }
                            }
                            if (!isBackgroundVolumeEnabled) {
                                Spacer(modifier = Modifier.height(16.dp))
                                OutlinedButton(
                                    onClick = {
                                        // Always open the dedicated disclosure screen before
                                        // directing the user to Accessibility Settings.
                                        // This satisfies Google Play's "prominent disclosure" requirement.
                                        startActivity(
                                            Intent(this@MainActivity, AccessibilityDisclosureActivity::class.java)
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                                ) {
                                    Text(stringResource(R.string.accessibility_setup))
                                }
                            }
                        }
                        
                        // Footer Links
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = { showAboutDialog = true }) {
                                Text("Tentang", color = Color(0xAAFFFFFF))
                            }
                            TextButton(onClick = { showPrivacyDialog = true }) {
                                Text("Privasi", color = Color(0xAAFFFFFF))
                            }
                            TextButton(onClick = { showExitDialog = true }) {
                                Text("Tutup Aplikasi", color = Color(0xFFFF8A80))
                            }
                        }
                    }
                    
                    // Dialogs
                    if (showAboutDialog) {
                        AlertDialog(
                            onDismissRequest = { showAboutDialog = false },
                            title = { Text("Tentang PPT Remote") },
                            text = { Text("Aplikasi ini dibuat untuk mengontrol presentasi PowerPoint di PC melalui koneksi Bluetooth Low Energy (BLE) secara langsung dari HP Android Anda.\n\nVersi ${appVersionName}") },
                            confirmButton = { TextButton(onClick = { showAboutDialog = false }) { Text("Tutup") } }
                        )
                    }
                    
                    if (showPrivacyDialog) {
                        AlertDialog(
                            onDismissRequest = { showPrivacyDialog = false },
                            title = { Text("Kebijakan Privasi") },
                            text = { Text("PPT Remote sangat menghargai privasi Anda.\n\n1. Layanan Aksesibilitas: Izin ini murni HANYA digunakan untuk mendeteksi penekanan tombol volume secara lokal di perangkat Anda agar Anda dapat mengganti slide presentasi saat aplikasi berjalan di latar belakang.\n\n2. Data Pengguna: Kami sama sekali tidak merekam ketikan, tidak melihat layar Anda, dan tidak mengumpulkan, menyimpan, atau mengirimkan data pribadi apa pun ke server mana pun.\n\nSemua komunikasi terjadi secara langsung dan lokal antara HP Android dan PC Anda melalui koneksi Bluetooth.") },
                            confirmButton = { TextButton(onClick = { showPrivacyDialog = false }) { Text("Mengerti") } }
                        )
                    }

                    if (showExitDialog) {
                        AlertDialog(
                            onDismissRequest = { showExitDialog = false },
                            title = { Text("Tutup Aplikasi & Layanan?", fontWeight = FontWeight.Bold) },
                            text = { Text("Aplikasi akan dimatikan secara total. Semua proses latar belakang, koneksi Bluetooth, dan notifikasi akan dihentikan sepenuhnya.") },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        showExitDialog = false
                                        exitApp()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF5252))
                                ) {
                                    Text("Ya, Keluar Total", color = Color.White)
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { showExitDialog = false }) {
                                    Text("Batal")
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    private fun checkPermissionsAndStart() {
        val allGranted = requiredPermissions.all {
            ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
        }

        if (allGranted) {
            ensureBluetoothEnabledAndStart()
        } else {
            permissionLauncher.launch(requiredPermissions)
        }
    }

    private fun isBluetoothOn(): Boolean {
        val btManager = getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return btManager?.adapter?.isEnabled == true
    }

    private fun ensureBluetoothEnabledAndStart() {
        val btManager = getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = btManager?.adapter
        if (adapter == null) {
            Toast.makeText(this, "Perangkat ini tidak mendukung Bluetooth.", Toast.LENGTH_LONG).show()
            return
        }
        if (!adapter.isEnabled) {
            requestEnableBluetooth(startAfterEnable = true)
            return
        }
        startPresentationService()
    }

    private fun requestEnableBluetooth(startAfterEnable: Boolean) {
        pendingStartAfterEnableBluetooth = startAfterEnable
        try {
            enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
        } catch (e: SecurityException) {
            pendingStartAfterEnableBluetooth = false
            Toast.makeText(this, "Izin Bluetooth diperlukan untuk menyalakan Bluetooth.", Toast.LENGTH_LONG).show()
        }
    }

    private fun startPresentationService() {
        val intent = Intent(this, PresentationService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
        isServiceRunning = true
    }

    private fun stopPresentationService() {
        val intent = Intent(this, PresentationService::class.java).apply {
            action = "ACTION_STOP_SERVICE"
        }
        startService(intent)
        stopService(intent)
        isServiceRunning = false
        val notificationManager = getSystemService(android.content.Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        notificationManager.cancel(1)
        notificationManager.cancelAll()
    }

    private fun exitApp() {
        stopPresentationService()
        finishAffinity()
        android.os.Process.killProcess(android.os.Process.myPid())
    }

    override fun onResume() {
        super.onResume()
        isServiceRunning = PresentationService.isRunning
        isBluetoothEnabled = isBluetoothOn()
        updateBackgroundVolumeStatus()
    }

    override fun onDestroy() {
        try {
            unregisterReceiver(bluetoothStateReceiver)
        } catch (_: Exception) {
        }
        super.onDestroy()
    }

    private fun updateBackgroundVolumeStatus() {
        isBackgroundVolumeEnabled = BackgroundVolumeConsent.isGranted(this) && isAccessibilityServiceEnabled()
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val service = android.content.ComponentName(this, PptAccessibilityService::class.java)
        val enabledServices = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabledServices.split(':').any {
            android.content.ComponentName.unflattenFromString(it) == service
        }
    }
}
