package com.example.ppt_remote

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.ppt_remote.theme.AmberAccent
import com.example.ppt_remote.theme.EmeraldAccent
import com.example.ppt_remote.theme.EmeraldDeep
import com.example.ppt_remote.theme.GlassBorder
import com.example.ppt_remote.theme.GlassSurface
import com.example.ppt_remote.theme.ObsidianBg
import com.example.ppt_remote.theme.PptRemoteTheme
import com.example.ppt_remote.theme.RoseDanger
import com.example.ppt_remote.theme.SkyDeep
import com.example.ppt_remote.theme.SkyPrimary
import com.example.ppt_remote.theme.SkySoft
import com.example.ppt_remote.theme.SlateSurface
import com.example.ppt_remote.theme.TextMuted
import com.example.ppt_remote.theme.TextPrimary
import com.example.ppt_remote.theme.TextSecondary
import com.example.ppt_remote.ui.components.WaitingForPcHintBanner
import com.example.ppt_remote.ui.components.WindowsCompanionNoticeCard
import com.example.ppt_remote.ui.components.WindowsSetupBottomSheet
import com.example.ppt_remote.ui.components.WindowsSetupPrefs

class MainActivity : ComponentActivity() {

    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent?): Boolean {
        if (!PresentationService.isRunning) return super.onKeyDown(keyCode, event)

        val command = when (keyCode) {
            android.view.KeyEvent.KEYCODE_VOLUME_UP -> "ACTION_SEND_NEXT"
            android.view.KeyEvent.KEYCODE_VOLUME_DOWN -> "ACTION_SEND_PREV"
            else -> return super.onKeyDown(keyCode, event)
        }
        // Holding the button repeats the event; one press must move one slide only.
        if (event == null || event.repeatCount == 0) sendSlideCommand(command)
        return true
    }

    private fun sendSlideCommand(command: String) {
        // Starting a stopped service here would silently turn the remote back on.
        if (!PresentationService.isRunning) {
            isServiceRunning = false
            return
        }
        startService(Intent(this, PresentationService::class.java).apply { action = command })
    }

    private var isServiceRunning by mutableStateOf(false)
    private var isBluetoothEnabled by mutableStateOf(true)
    private var isBackgroundVolumeEnabled by mutableStateOf(false)
    private var showAboutDialog by mutableStateOf(false)
    private var showPrivacyDialog by mutableStateOf(false)
    private var showExitDialog by mutableStateOf(false)
    private var showPermissionDialog by mutableStateOf(false)
    private var showWindowsGuideSheet by mutableStateOf(false)
    private var isWindowsNoticeDismissed by mutableStateOf(false)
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
                Toast.makeText(this, R.string.toast_bluetooth_required, Toast.LENGTH_LONG).show()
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

    private val bluetoothPermissions = mutableListOf<String>().apply {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(Manifest.permission.BLUETOOTH_CONNECT)
            add(Manifest.permission.BLUETOOTH_ADVERTISE)
        } else {
            add(Manifest.permission.BLUETOOTH)
            add(Manifest.permission.BLUETOOTH_ADMIN)
        }
    }

    // Asked for together with Bluetooth, but the remote also works without it.
    private val notificationPermissions =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            listOf(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            emptyList()
        }
    private var startAfterPermission = false

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        when {
            !hasPermissions(bluetoothPermissions) -> showPermissionDialog = true
            startAfterPermission -> ensureBluetoothEnabledAndStart()
            else -> requestEnableBluetooth(startAfterEnable = false)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        isServiceRunning = PresentationService.isRunning
        isBluetoothEnabled = isBluetoothOn()
        isWindowsNoticeDismissed = WindowsSetupPrefs.isCardDismissed(this)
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
                val connectedDeviceName by PresentationService.connectedDeviceNameFlow.collectAsState()
                val haptic = LocalHapticFeedback.current

                // The service can also be stopped from its notification.
                LaunchedEffect(bleStatus) {
                    isServiceRunning = PresentationService.isRunning
                }

                val backgroundBrush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF0F172A), ObsidianBg, Color(0xFF070A12))
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(backgroundBrush)
                ) {
                    // Subtle ambient radial glow at the top
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        SkyPrimary.copy(alpha = 0.14f),
                                        Color.Transparent
                                    ),
                                    radius = 700f
                                )
                            )
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .systemBarsPadding()
                            .padding(horizontal = 20.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(top = 14.dp, bottom = 18.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Top App Header
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "PPT REMOTE",
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = TextPrimary,
                                        letterSpacing = 2.sp
                                    )
                                    if (appVersionName.isNotBlank()) {
                                        Surface(
                                            shape = CircleShape,
                                            color = GlassSurface,
                                            border = BorderStroke(1.dp, GlassBorder)
                                        ) {
                                            Text(
                                                text = "v$appVersionName",
                                                fontSize = 11.sp,
                                                color = TextMuted,
                                                fontWeight = FontWeight.Medium,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }

                                Surface(
                                    onClick = { showExitDialog = true },
                                    shape = CircleShape,
                                    color = RoseDanger.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, RoseDanger.copy(alpha = 0.35f))
                                ) {
                                    Text(
                                        text = "✕",
                                        color = RoseDanger,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            ConnectionStatusPill(
                                isBluetoothEnabled = isBluetoothEnabled,
                                isServiceRunning = isServiceRunning,
                                bleStatus = bleStatus,
                                connectedDeviceName = connectedDeviceName
                            )
                        }

                        // Bluetooth Off Warning Banner
                        if (!isBluetoothEnabled) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(22.dp),
                                colors = CardDefaults.cardColors(containerColor = RoseDanger.copy(alpha = 0.12f)),
                                border = BorderStroke(1.dp, RoseDanger.copy(alpha = 0.45f))
                            ) {
                                Column(modifier = Modifier.padding(18.dp)) {
                                    Text(
                                        text = stringResource(R.string.bluetooth_off_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = RoseDanger
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = stringResource(R.string.bluetooth_off_body),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary.copy(alpha = 0.88f)
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Button(
                                        onClick = { requestEnableBluetooth(startAfterEnable = false) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = RoseDanger,
                                            contentColor = Color.White
                                        ),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.bluetooth_turn_on),
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }
                            }
                        }

                        // Main Controls Area
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (isServiceRunning) {
                                if (isBluetoothEnabled &&
                                    bleStatus != PresentationService.BleStatus.CONNECTED &&
                                    bleStatus != PresentationService.BleStatus.BLUETOOTH_OFF &&
                                    bleStatus != PresentationService.BleStatus.ERROR
                                ) {
                                    WaitingForPcHintBanner(
                                        onOpenGuide = { showWindowsGuideSheet = true }
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                }

                                // Previous Slide Button
                                TactileActionCard(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        sendSlideCommand("ACTION_SEND_PREV")
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(104.dp),
                                    shape = RoundedCornerShape(26.dp),
                                    backgroundBrush = Brush.verticalGradient(
                                        colors = listOf(GlassSurface, Color(0xFF10182B))
                                    ),
                                    border = BorderStroke(1.dp, GlassBorder)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Text(
                                            text = "◀",
                                            fontSize = 20.sp,
                                            color = SkySoft
                                        )
                                        Text(
                                            text = stringResource(R.string.control_previous),
                                            fontSize = 22.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = TextPrimary,
                                            letterSpacing = 1.5.sp
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(18.dp))

                                // Next Slide Hero Button
                                TactileActionCard(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        sendSlideCommand("ACTION_SEND_NEXT")
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(210.dp),
                                    shape = RoundedCornerShape(34.dp),
                                    backgroundBrush = Brush.linearGradient(
                                        colors = listOf(SkyPrimary, SkyDeep)
                                    ),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = stringResource(R.string.control_next),
                                            fontSize = 38.sp,
                                            fontWeight = FontWeight.Black,
                                            color = Color(0xFF041E2B),
                                            letterSpacing = 1.sp
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = stringResource(R.string.control_next_hint),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFF041E2B).copy(alpha = 0.72f)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(24.dp))

                                // Stop Service Button
                                OutlinedButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        stopPresentationService()
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = RoseDanger.copy(alpha = 0.08f),
                                        contentColor = RoseDanger
                                    ),
                                    border = BorderStroke(1.dp, RoseDanger.copy(alpha = 0.4f))
                                ) {
                                    Text(
                                        text = stringResource(R.string.remote_stop),
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            } else {
                                // Hero Idle Card
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(28.dp),
                                    color = GlassSurface.copy(alpha = 0.85f),
                                    border = BorderStroke(1.dp, GlassBorder)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(22.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(64.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    Brush.linearGradient(
                                                        colors = listOf(
                                                            EmeraldAccent.copy(alpha = 0.22f),
                                                            SkyPrimary.copy(alpha = 0.22f)
                                                        )
                                                    )
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(text = "📡", fontSize = 28.sp)
                                        }
                                        Spacer(modifier = Modifier.height(14.dp))
                                        Text(
                                            text = stringResource(R.string.idle_title),
                                            style = MaterialTheme.typography.headlineSmall,
                                            color = TextPrimary,
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = stringResource(R.string.idle_body),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextSecondary,
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(modifier = Modifier.height(20.dp))

                                        TactileActionCard(
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                checkPermissionsAndStart()
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(68.dp),
                                            shape = RoundedCornerShape(20.dp),
                                            backgroundBrush = Brush.linearGradient(
                                                colors = listOf(EmeraldAccent, EmeraldDeep)
                                            ),
                                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f))
                                        ) {
                                            Text(
                                                text = stringResource(R.string.remote_start),
                                                fontSize = 20.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color(0xFF022C22),
                                                letterSpacing = 1.sp
                                            )
                                        }
                                    }
                                }

                                if (!isWindowsNoticeDismissed) {
                                    Spacer(modifier = Modifier.height(14.dp))
                                    WindowsCompanionNoticeCard(
                                        onOpenGuide = { showWindowsGuideSheet = true },
                                        onDismiss = {
                                            isWindowsNoticeDismissed = true
                                            WindowsSetupPrefs.setCardDismissed(this@MainActivity, true)
                                        }
                                    )
                                }
                            }

                            if (!isBackgroundVolumeEnabled) {
                                Spacer(modifier = Modifier.height(14.dp))
                                Surface(
                                    onClick = {
                                        // Always open the dedicated disclosure screen before
                                        // directing the user to Accessibility Settings.
                                        // This satisfies Google Play's "prominent disclosure" requirement.
                                        startActivity(
                                            Intent(this@MainActivity, AccessibilityDisclosureActivity::class.java)
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp),
                                    color = GlassSurface.copy(alpha = 0.65f),
                                    border = BorderStroke(1.dp, GlassBorder)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = stringResource(R.string.accessibility_setup),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = TextPrimary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "→",
                                            color = SkySoft,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }

                        // Docked Glass Footer Pill
                        Surface(
                            shape = CircleShape,
                            color = GlassSurface.copy(alpha = 0.85f),
                            border = BorderStroke(1.dp, GlassBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = { showWindowsGuideSheet = true }) {
                                    Text(
                                        text = stringResource(R.string.footer_pc_guide),
                                        color = SkySoft,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                TextButton(onClick = { showAboutDialog = true }) {
                                    Text(stringResource(R.string.footer_about), color = TextSecondary, fontSize = 12.sp)
                                }
                                TextButton(onClick = { showPrivacyDialog = true }) {
                                    Text(stringResource(R.string.footer_privacy), color = TextSecondary, fontSize = 12.sp)
                                }
                                TextButton(onClick = { showExitDialog = true }) {
                                    Text(stringResource(R.string.action_close), color = RoseDanger, fontSize = 12.sp)
                                }
                            }
                        }
                    }

                    // Bottom Sheet & Styled Dialogs
                    if (showWindowsGuideSheet) {
                        WindowsSetupBottomSheet(
                            onDismiss = { showWindowsGuideSheet = false }
                        )
                    }

                    if (showAboutDialog) {
                        AlertDialog(
                            onDismissRequest = { showAboutDialog = false },
                            containerColor = SlateSurface,
                            titleContentColor = TextPrimary,
                            textContentColor = TextSecondary,
                            shape = RoundedCornerShape(24.dp),
                            title = { Text(stringResource(R.string.about_dialog_title), fontWeight = FontWeight.Bold) },
                            text = { Text(stringResource(R.string.about_dialog_message, appVersionName)) },
                            confirmButton = {
                                TextButton(onClick = { showAboutDialog = false }) {
                                    Text(stringResource(R.string.action_close), color = SkyPrimary, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        )
                    }

                    if (showPrivacyDialog) {
                        AlertDialog(
                            onDismissRequest = { showPrivacyDialog = false },
                            containerColor = SlateSurface,
                            titleContentColor = TextPrimary,
                            textContentColor = TextSecondary,
                            shape = RoundedCornerShape(24.dp),
                            title = { Text(stringResource(R.string.privacy_dialog_title), fontWeight = FontWeight.Bold) },
                            text = {
                                Text(
                                    stringResource(R.string.privacy_dialog_body)
                                )
                            },
                            confirmButton = {
                                TextButton(onClick = { showPrivacyDialog = false }) {
                                    Text(stringResource(R.string.privacy_dialog_confirm), color = SkyPrimary, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        )
                    }

                    if (showPermissionDialog) {
                        AlertDialog(
                            onDismissRequest = { showPermissionDialog = false },
                            containerColor = SlateSurface,
                            titleContentColor = TextPrimary,
                            textContentColor = TextSecondary,
                            shape = RoundedCornerShape(24.dp),
                            title = { Text(stringResource(R.string.permission_dialog_title), fontWeight = FontWeight.Bold) },
                            text = { Text(stringResource(R.string.permission_dialog_body)) },
                            confirmButton = {
                                TextButton(
                                    onClick = {
                                        showPermissionDialog = false
                                        openAppSettings()
                                    }
                                ) {
                                    Text(
                                        stringResource(R.string.permission_dialog_open_settings),
                                        color = SkyPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { showPermissionDialog = false }) {
                                    Text(stringResource(R.string.action_cancel), color = TextSecondary)
                                }
                            }
                        )
                    }

                    if (showExitDialog) {
                        AlertDialog(
                            onDismissRequest = { showExitDialog = false },
                            containerColor = SlateSurface,
                            titleContentColor = TextPrimary,
                            textContentColor = TextSecondary,
                            shape = RoundedCornerShape(24.dp),
                            title = { Text(stringResource(R.string.exit_dialog_title), fontWeight = FontWeight.Bold) },
                            text = {
                                Text(stringResource(R.string.exit_dialog_body))
                            },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        showExitDialog = false
                                        exitApp()
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = RoseDanger)
                                ) {
                                    Text(stringResource(R.string.exit_dialog_confirm), color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { showExitDialog = false }) {
                                    Text(stringResource(R.string.action_cancel), color = TextSecondary)
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    private fun hasPermissions(permissions: List<String>): Boolean = permissions.all {
        ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
    }

    private fun checkPermissionsAndStart() {
        val permissions = bluetoothPermissions + notificationPermissions
        if (hasPermissions(permissions)) {
            ensureBluetoothEnabledAndStart()
        } else {
            startAfterPermission = true
            permissionLauncher.launch(permissions.toTypedArray())
        }
    }

    private fun openAppSettings() {
        startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
        )
    }

    private fun isBluetoothOn(): Boolean {
        val btManager = getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return btManager?.adapter?.isEnabled == true
    }

    private fun ensureBluetoothEnabledAndStart() {
        val btManager = getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = btManager?.adapter
        if (adapter == null) {
            Toast.makeText(this, R.string.toast_bluetooth_unsupported, Toast.LENGTH_LONG).show()
            return
        }
        if (!adapter.isEnabled) {
            requestEnableBluetooth(startAfterEnable = true)
            return
        }
        startPresentationService()
    }

    private fun requestEnableBluetooth(startAfterEnable: Boolean) {
        if (!hasPermissions(bluetoothPermissions)) {
            startAfterPermission = startAfterEnable
            permissionLauncher.launch(bluetoothPermissions.toTypedArray())
            return
        }
        pendingStartAfterEnableBluetooth = startAfterEnable
        enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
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
        stopService(Intent(this, PresentationService::class.java))
        isServiceRunning = false
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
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

@Composable
private fun ConnectionStatusPill(
    isBluetoothEnabled: Boolean,
    isServiceRunning: Boolean,
    bleStatus: PresentationService.BleStatus,
    connectedDeviceName: String?
) {
    val (label, dotColor, shouldPulse) = when {
        !isBluetoothEnabled || bleStatus == PresentationService.BleStatus.BLUETOOTH_OFF ->
            Triple(stringResource(R.string.status_bluetooth_off), RoseDanger, false)
        !isServiceRunning ->
            Triple(stringResource(R.string.status_stopped), TextMuted, false)
        bleStatus == PresentationService.BleStatus.CONNECTED -> {
            val connectedLabel = if (connectedDeviceName.isNullOrBlank()) {
                stringResource(R.string.status_connected)
            } else {
                stringResource(R.string.status_connected_named, connectedDeviceName)
            }
            Triple(connectedLabel, EmeraldAccent, true)
        }
        bleStatus == PresentationService.BleStatus.ERROR ->
            Triple(stringResource(R.string.status_error), RoseDanger, false)
        else ->
            Triple(stringResource(R.string.status_waiting), AmberAccent, true)
    }

    val animatedDotColor by animateColorAsState(targetValue = dotColor, label = "statusDotColor")
    val infiniteTransition = rememberInfiniteTransition(label = "statusPulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    Surface(
        shape = CircleShape,
        color = GlassSurface.copy(alpha = 0.8f),
        border = BorderStroke(1.dp, animatedDotColor.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(animatedDotColor.copy(alpha = if (shouldPulse) pulseAlpha else 1f))
            )
            Text(
                text = label,
                color = TextPrimary.copy(alpha = 0.92f),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TactileActionCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape,
    backgroundBrush: Brush,
    border: BorderStroke,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = tween(durationMillis = 90),
        label = "tactileScale"
    )

    Surface(
        modifier = modifier.scale(scale),
        shape = shape,
        color = Color.Transparent,
        border = border
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(backgroundBrush)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    }
}
