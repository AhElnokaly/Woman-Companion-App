package com.example.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Description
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
import com.example.data.DailyPriorityInsight
import com.example.data.DoctorVisitPrepSummary
import com.example.data.PrioritySeverity
import com.example.ui.theme.SoftTheme

@Composable
fun DailyPriorityCard(
    insight: DailyPriorityInsight,
    onActionClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accentColor = when (insight.severity) {
        PrioritySeverity.URGENT -> SoftTheme.RedDanger
        PrioritySeverity.HIGH -> SoftTheme.WarmCoral
        PrioritySeverity.MEDIUM -> SoftTheme.MintTeal
        PrioritySeverity.GOOD -> SoftTheme.EmeraldPrimary
    }

    val containerBg = when (insight.severity) {
        PrioritySeverity.URGENT -> if (SoftTheme.isDark) Color(0xFF3A1F24) else Color(0xFFFFF1F2)
        PrioritySeverity.HIGH -> if (SoftTheme.isDark) Color(0xFF3A2820) else Color(0xFFFFF7ED)
        PrioritySeverity.MEDIUM -> if (SoftTheme.isDark) SoftTheme.CardSlate else SoftTheme.MintAccent
        PrioritySeverity.GOOD -> SoftTheme.CardBg
    }

    val borderColor = when (insight.severity) {
        PrioritySeverity.URGENT -> SoftTheme.RedDanger.copy(alpha = 0.45f)
        PrioritySeverity.HIGH -> SoftTheme.WarmCoral.copy(alpha = 0.45f)
        PrioritySeverity.MEDIUM -> SoftTheme.MintAccentBorder
        PrioritySeverity.GOOD -> SoftTheme.CardBorder
    }

    val badgeText = when (insight.severity) {
        PrioritySeverity.URGENT -> "أولوية عاجلة"
        PrioritySeverity.HIGH -> "أولوية يومكِ"
        PrioritySeverity.MEDIUM -> "خطوة ذكية الآن"
        PrioritySeverity.GOOD -> "حالة اليوم"
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("daily_priority_card"),
        shape = RoundedCornerShape(20.dp),
        color = containerBg,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = if (SoftTheme.isDark) 0.dp else 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = insight.emoji,
                        fontSize = 19.sp
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = accentColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = accentColor,
                                fontSize = 10.sp
                            ),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = insight.title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = SoftTheme.TextWhite
                        )
                    )
                }
            }

            Text(
                text = insight.message,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = SoftTheme.SoftGray,
                    lineHeight = 20.sp
                )
            )

            val actionLabel = insight.actionLabel
            if (!actionLabel.isNullOrBlank()) {
                Button(
                    onClick = onActionClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("daily_priority_action_btn"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = actionLabel,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun DoctorVisitPrepBannerCard(
    summary: DoctorVisitPrepSummary,
    onOpenReport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = SoftTheme.PregnancyPurple
    val bgColor = if (SoftTheme.isDark) Color(0xFF28203B) else Color(0xFFF5F0FF)
    val borderColor = accent.copy(alpha = 0.35f)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("doctor_visit_prep_card"),
        shape = RoundedCornerShape(20.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = if (SoftTheme.isDark) 0.dp else 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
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
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Description,
                        contentDescription = "تجهيز تقرير الطبيبة",
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "تحضير تلقائي لزيارة الطبيبة",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = accent,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = "«${summary.title}» خلال ${summary.hoursUntil} ساعة",
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = SoftTheme.TextWhite,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            val statsChips = buildList {
                if (summary.latestBpText != null) add("ضغط: ${summary.latestBpText}")
                if (summary.medAdherencePct != null) add("التزام: ${summary.medAdherencePct}%")
                if (summary.topSymptoms.isNotEmpty()) add("الأعراض: ${summary.topSymptoms.take(2).joinToString("، ")}")
            }
            if (statsChips.isNotEmpty()) {
                Text(
                    text = statsChips.joinToString("  •  "),
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = SoftTheme.SoftGray,
                        fontWeight = FontWeight.Medium
                    )
                )
            }

            val firstQuestion = summary.suggestedQuestions.firstOrNull()
            if (!firstQuestion.isNullOrBlank()) {
                Text(
                    text = "سؤال مقترح: $firstQuestion",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = SoftTheme.TextWhite.copy(alpha = 0.88f),
                        lineHeight = 19.sp
                    )
                )
            }

            Button(
                onClick = onOpenReport,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("doctor_prep_open_report_btn"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = Color.White
                )
            ) {
                Text(
                    text = "جهّزي تقرير الطبيبة",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}
