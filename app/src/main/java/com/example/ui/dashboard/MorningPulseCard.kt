package com.example.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.MorningPulseSummary
import com.example.ui.theme.SoftTheme

@Composable
fun MorningPulseCard(
    summary: MorningPulseSummary,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (SoftTheme.isDark) Color(0xFFFFD54F) else Color(0xFFE68A00)
    val bgColor = if (SoftTheme.isDark) Color(0xFF2B261B) else Color(0xFFFFFBF0)
    val borderColor = accent.copy(alpha = 0.35f)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("morning_pulse_card"),
        shape = RoundedCornerShape(20.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = if (SoftTheme.isDark) 0.dp else 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = summary.emoji, fontSize = 19.sp)
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "نبض الصباح",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = accent
                            )
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = accent.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = summary.energyLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = accent,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Text(
                        text = summary.headline,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = SoftTheme.TextWhite
                        )
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("morning_pulse_dismiss_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "إخفاء ملخص الصباح",
                        tint = SoftTheme.SoftGray,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Text(
                text = summary.sleepComparisonText,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = SoftTheme.TextWhite.copy(alpha = 0.9f),
                    lineHeight = 19.sp
                )
            )

            if (!summary.yesterdaySummaryText.isNullOrBlank()) {
                Text(
                    text = summary.yesterdaySummaryText,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = SoftTheme.SoftGray,
                        fontSize = 11.sp
                    )
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = SoftTheme.CardBg,
                    border = BorderStroke(1.dp, SoftTheme.CardBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "هدف الماء المرن",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = SoftTheme.SoftGray,
                                fontSize = 10.sp
                            )
                        )
                        Text(
                            text = "${summary.flexibleWaterTargetMl} مل 💧",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = SoftTheme.MintTeal,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }

                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = SoftTheme.CardBg,
                    border = BorderStroke(1.dp, SoftTheme.CardBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "هدف الخطوات المرن",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = SoftTheme.SoftGray,
                                fontSize = 10.sp
                            )
                        )
                        Text(
                            text = "${summary.flexibleStepTarget} خطوة 🚶",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = SoftTheme.EmeraldPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }
        }
    }
}
