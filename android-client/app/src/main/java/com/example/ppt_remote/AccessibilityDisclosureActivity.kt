package com.example.ppt_remote

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ppt_remote.theme.GlassBorder
import com.example.ppt_remote.theme.GlassSurface
import com.example.ppt_remote.theme.ObsidianBg
import com.example.ppt_remote.theme.PptRemoteTheme
import com.example.ppt_remote.theme.SkyPrimary
import com.example.ppt_remote.theme.SkySoft
import com.example.ppt_remote.theme.SlateSurface
import com.example.ppt_remote.theme.TextMuted
import com.example.ppt_remote.theme.TextPrimary
import com.example.ppt_remote.theme.TextSecondary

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
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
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
        colors = listOf(SlateSurface, ObsidianBg)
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
                .padding(vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(SkyPrimary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "♿",
                    fontSize = 36.sp,
                    textAlign = TextAlign.Center
                )
            }

            Text(
                text = stringResource(R.string.disclosure_screen_title),
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary,
                textAlign = TextAlign.Center
            )

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = GlassSurface,
                border = BorderStroke(1.dp, GlassBorder)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    SectionHeader(text = stringResource(R.string.disclosure_section_what))
                    BulletItem(text = stringResource(R.string.disclosure_bullet_keypress))
                    BulletItem(text = stringResource(R.string.disclosure_bullet_no_screen))
                    BulletItem(text = stringResource(R.string.disclosure_bullet_no_data))
                    BulletItem(text = stringResource(R.string.disclosure_bullet_local_only))

                    Spacer(modifier = Modifier.height(14.dp))

                    SectionHeader(text = stringResource(R.string.disclosure_section_how))
                    BulletItem(text = stringResource(R.string.disclosure_how_bullet_volume))
                    BulletItem(text = stringResource(R.string.disclosure_how_bullet_ble))
                    BulletItem(text = stringResource(R.string.disclosure_how_bullet_no_other))

                    Spacer(modifier = Modifier.height(14.dp))

                    SectionHeader(text = stringResource(R.string.disclosure_section_control))
                    BulletItem(text = stringResource(R.string.disclosure_control_bullet_disable))
                    BulletItem(text = stringResource(R.string.disclosure_control_bullet_revoke))
                }
            }

            Text(
                text = stringResource(R.string.disclosure_privacy_note),
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = onAgree,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SkyPrimary,
                    contentColor = Color(0xFF041E2B)
                )
            ) {
                Text(
                    text = stringResource(R.string.disclosure_screen_confirm),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            TextButton(onClick = onDecline) {
                Text(
                    text = stringResource(R.string.disclosure_screen_cancel),
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        color = SkySoft,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        letterSpacing = 0.8.sp,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
private fun BulletItem(text: String) {
    Row(
        modifier = Modifier.padding(bottom = 6.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text("•  ", color = SkyPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Text(
            text = text,
            color = TextPrimary.copy(alpha = 0.88f),
            fontSize = 13.sp,
            lineHeight = 19.sp
        )
    }
}
