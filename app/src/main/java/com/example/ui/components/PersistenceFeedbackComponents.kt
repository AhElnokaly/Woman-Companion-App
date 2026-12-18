package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.SoftTheme
import kotlinx.coroutines.delay

/**
 * Subtle floating confirmation pill triggered whenever data is safely persisted to encrypted Room.
 */
@Composable
fun LocalSaveFeedbackPill(
    lastSavedTimestamp: Long,
    modifier: Modifier = Modifier
) {
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(lastSavedTimestamp) {
        if (lastSavedTimestamp > 0L) {
            visible = true
            delay(2200L)
            visible = false
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { -it },
        exit = fadeOut(tween(220)) + slideOutVertically(tween(200)) { -it },
        modifier = modifier
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Surface(
                shape = RoundedCornerShape(50),
                color = SoftTheme.CardBg,
                border = BorderStroke(1.dp, SoftTheme.EmeraldPrimary.copy(alpha = 0.45f)),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .padding(top = 8.dp)
                    .testTag("local_save_feedback_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = SoftTheme.EmeraldPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "تم الحفظ محلياً بأمان",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = SoftTheme.TextPrimary
                    )
                }
            }
        }
    }
}

/**
 * Gentle, snoozeable reminder suggesting local backup export after accumulated entries.
 */
@Composable
fun BackupReminderBanner(
    onBackupNow: () -> Unit,
    onSnooze: () -> Unit,
    modifier: Modifier = Modifier
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SoftTheme.MintAccent),
            border = BorderStroke(1.dp, SoftTheme.EmeraldPrimary.copy(alpha = 0.35f)),
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp)
                .testTag("backup_reminder_banner")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Backup,
                    contentDescription = "تذكير النسخ الاحتياطي",
                    tint = SoftTheme.EmeraldPrimary,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "حافظي على سجلاتكِ الصحية 💾",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = SoftTheme.TextPrimary
                    )
                    Text(
                        text = "بياناتكِ محفوظة محلياً على جهازك؛ خذي نسخة احتياطية للاحتفاظ بها دائماً.",
                        fontSize = 11.sp,
                        color = SoftTheme.TextSecondaryMuted,
                        lineHeight = 15.sp
                    )
                }
                TextButton(
                    onClick = onSnooze,
                    modifier = Modifier.heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp)
                ) {
                    Text("لاحقاً", fontSize = 11.sp, color = SoftTheme.TextSecondaryMuted)
                }
                Button(
                    onClick = onBackupNow,
                    colors = ButtonDefaults.buttonColors(containerColor = SoftTheme.EmeraldPrimary),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text("نسخ الآن", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = SoftTheme.CardBg)
                }
            }
        }
    }
}
