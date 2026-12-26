package com.example.ppt_remote.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ppt_remote.R
import com.example.ppt_remote.theme.AmberAccent
import com.example.ppt_remote.theme.EmeraldAccent
import com.example.ppt_remote.theme.GlassBorder
import com.example.ppt_remote.theme.GlassSurface
import com.example.ppt_remote.theme.SkyPrimary
import com.example.ppt_remote.theme.SkySoft
import com.example.ppt_remote.theme.SlateSurface
import com.example.ppt_remote.theme.TextPrimary
import com.example.ppt_remote.theme.TextSecondary

internal const val WINDOWS_DOWNLOAD_URL =
    "https://github.com/danbelajardanbelajar-blip/ppt_remote/releases"

internal object WindowsSetupPrefs {
    private const val PREFS_NAME = "windows_setup_prefs"
    private const val KEY_CARD_DISMISSED = "windows_setup_card_dismissed"

    fun isCardDismissed(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_CARD_DISMISSED, false)

    fun setCardDismissed(context: Context, dismissed: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_CARD_DISMISSED, dismissed)
            .apply()
    }
}

/**
 * Prominent Material 3 card informing first-time users that the Windows companion
 * app must be installed and running on their PC before connecting.
 */
@Composable
fun WindowsCompanionNoticeCard(
    onOpenGuide: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = GlassSurface.copy(alpha = 0.85f)),
        border = BorderStroke(1.dp, SkyPrimary.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = SkyPrimary.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "💻",
                        fontSize = 16.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
                Text(
                    text = stringResource(R.string.windows_setup_card_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = SkySoft
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.windows_setup_card_body),
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onOpenGuide,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SkyPrimary,
                        contentColor = Color(0xFF041E2B)
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.windows_setup_card_cta),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                TextButton(onClick = onDismiss) {
                    Text(
                        text = stringResource(R.string.windows_setup_card_dismiss),
                        color = TextSecondary,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

/**
 * Compact contextual hint displayed while the BLE service is advertising and waiting
 * for the Windows companion app to connect.
 */
@Composable
fun WaitingForPcHintBanner(
    onOpenGuide: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = AmberAccent.copy(alpha = 0.10f)),
        border = BorderStroke(1.dp, AmberAccent.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.waiting_pc_hint_title),
                    color = AmberAccent,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.waiting_pc_hint_body),
                    color = TextPrimary.copy(alpha = 0.85f),
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                onClick = onOpenGuide,
                shape = RoundedCornerShape(10.dp),
                color = SkyPrimary.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, SkyPrimary.copy(alpha = 0.35f))
            ) {
                Text(
                    text = stringResource(R.string.waiting_pc_hint_action),
                    color = SkySoft,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
    }
}

/**
 * Material 3 ModalBottomSheet with step-by-step instructions for installing and
 * connecting the Windows companion application.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WindowsSetupBottomSheet(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val linkCopiedMsg = stringResource(R.string.windows_guide_link_copied)
    val openLinkErrorMsg = stringResource(R.string.windows_guide_open_link_error)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SlateSurface,
        contentColor = TextPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(R.string.windows_guide_title),
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary
            )
            Text(
                text = stringResource(R.string.windows_guide_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = GlassSurface,
                border = BorderStroke(1.dp, GlassBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    SetupStepItem(
                        stepNumber = "1",
                        title = stringResource(R.string.windows_guide_step1_title),
                        description = stringResource(R.string.windows_guide_step1_desc)
                    )
                    SetupStepItem(
                        stepNumber = "2",
                        title = stringResource(R.string.windows_guide_step2_title),
                        description = stringResource(R.string.windows_guide_step2_desc)
                    )
                    SetupStepItem(
                        stepNumber = "3",
                        title = stringResource(R.string.windows_guide_step3_title),
                        description = stringResource(R.string.windows_guide_step3_desc)
                    )
                    SetupStepItem(
                        stepNumber = "4",
                        title = stringResource(R.string.windows_guide_step4_title),
                        description = stringResource(R.string.windows_guide_step4_desc)
                    )
                }
            }

            // Download link card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = GlassSurface,
                border = BorderStroke(1.dp, SkyPrimary.copy(alpha = 0.28f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.windows_guide_download_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = SkySoft
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = WINDOWS_DOWNLOAD_URL,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary.copy(alpha = 0.9f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                clipboard?.setPrimaryClip(
                                    ClipData.newPlainText("PPT Remote Windows", WINDOWS_DOWNLOAD_URL)
                                )
                                Toast.makeText(context, linkCopiedMsg, Toast.LENGTH_LONG).show()
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary),
                            border = BorderStroke(1.dp, GlassBorder)
                        ) {
                            Text(
                                text = stringResource(R.string.windows_guide_copy_link),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        Button(
                            onClick = {
                                try {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(WINDOWS_DOWNLOAD_URL))
                                    context.startActivity(intent)
                                } catch (_: Exception) {
                                    Toast.makeText(context, openLinkErrorMsg, Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SkyPrimary,
                                contentColor = Color(0xFF041E2B)
                            )
                        ) {
                            Text(
                                text = stringResource(R.string.windows_guide_open_link),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldAccent,
                    contentColor = Color(0xFF022C22)
                )
            ) {
                Text(
                    text = stringResource(R.string.windows_guide_close),
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}

@Composable
private fun SetupStepItem(
    stepNumber: String,
    title: String,
    description: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(SkyPrimary.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stepNumber,
                color = SkySoft,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = description,
                color = TextSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
        }
    }
}
