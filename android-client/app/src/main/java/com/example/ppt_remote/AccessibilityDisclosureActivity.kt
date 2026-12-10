package com.example.ppt_remote

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ppt_remote.theme.PptRemoteTheme

/**
 * AccessibilityDisclosureActivity
 *
 * Dedicated full-screen disclosure activity required by Google Play's
 * Accessibility API policy. This screen is shown:
 *   1. As `settingsActivity` from the system Accessibility Settings page.
 *   2. Any time the user taps "Enable background volume buttons" in MainActivity
 *      (regardless of previous decision — always shown before navigating to Settings).
 *
 * This satisfies the "prominent disclosure" requirement: the disclosure must be
 * presented in a dedicated, unambiguous in-app screen before the user grants
 * the accessibility permission.
 */
class AccessibilityDisclosureActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PptRemoteTheme {
                AccessibilityDisclosureScreen(
                    onAgree = {
                        BackgroundVolumeConsent.recordDecision(this, agreed = true)
                        // Open system Accessibility Settings so user can enable the service
                        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        finish()
                    },
                    onDecline = {
                        BackgroundVolumeConsent.recordDecision(this, agreed = false)
                        finish()
                    }
                )
            }
        }
    }
}

@Composable
private fun AccessibilityDisclosureScreen(
    onAgree: () -> Unit,
    onDecline: () -> Unit
) {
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
                .padding(vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Icon / badge
            Text(
                text = "♿",
                fontSize = 56.sp,
                textAlign = TextAlign.Center
            )

            // Title
            Text(
                text = stringResource(R.string.disclosure_screen_title),
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center
            )

            // Required prominent disclosure card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0x22FFFFFF))
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    // What the app collects / uses
                    SectionHeader(text = stringResource(R.string.disclosure_section_what))
                    BulletItem(text = stringResource(R.string.disclosure_bullet_keypress))
                    BulletItem(text = stringResource(R.string.disclosure_bullet_no_screen))
                    BulletItem(text = stringResource(R.string.disclosure_bullet_no_data))
                    BulletItem(text = stringResource(R.string.disclosure_bullet_local_only))

                    Spacer(modifier = Modifier.height(12.dp))

                    // How data is used
                    SectionHeader(text = stringResource(R.string.disclosure_section_how))
                    BulletItem(text = stringResource(R.string.disclosure_how_bullet_volume))
                    BulletItem(text = stringResource(R.string.disclosure_how_bullet_ble))
                    BulletItem(text = stringResource(R.string.disclosure_how_bullet_no_other))

                    Spacer(modifier = Modifier.height(12.dp))

                    // User control
                    SectionHeader(text = stringResource(R.string.disclosure_section_control))
                    BulletItem(text = stringResource(R.string.disclosure_control_bullet_disable))
                    BulletItem(text = stringResource(R.string.disclosure_control_bullet_revoke))
                }
            }

            // Privacy policy link note
            Text(
                text = stringResource(R.string.disclosure_privacy_note),
                color = Color(0xAAFFFFFF),
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Agree button
            Button(
                onClick = onAgree,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00BFFF))
            ) {
                Text(
                    stringResource(R.string.disclosure_screen_confirm),
                    fontSize = 16.sp,
                    color = Color.Black,
                    fontWeight = FontWeight.Bold
                )
            }

            // Decline button
            TextButton(onClick = onDecline) {
                Text(
                    stringResource(R.string.disclosure_screen_cancel),
                    color = Color(0xAAFFFFFF)
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        color = Color(0xFF00BFFF),
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        modifier = Modifier.padding(bottom = 6.dp)
    )
}

@Composable
private fun BulletItem(text: String) {
    Row(
        modifier = Modifier.padding(bottom = 4.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text("• ", color = Color(0xAAFFFFFF), fontSize = 13.sp)
        Text(text, color = Color(0xDDFFFFFF), fontSize = 13.sp)
    }
}
