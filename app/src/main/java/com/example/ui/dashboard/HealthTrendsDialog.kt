package com.example.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.*
import com.example.ui.theme.SoftTheme
import java.util.Locale

@Composable
fun HealthTrendsDialog(
    waterLogs: List<WaterLog>,
    sleepLogs: List<SleepLog>,
    bpLogs: List<BloodPressureLog>,
    symptomLogs: List<SymptomLog>,
    onDismiss: () -> Unit
) {
    var selectedDays by remember { mutableIntStateOf(7) }

    val summary = remember(selectedDays, waterLogs, sleepLogs, bpLogs, symptomLogs) {
        HealthTrendsAnalyzer.buildTrends(
            days = selectedDays,
            waterLogs = waterLogs,
            sleepLogs = sleepLogs,
            bpLogs = bpLogs,
            symptomLogs = symptomLogs
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .testTag("health_trends_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = SoftTheme.CardBg,
            border = BorderStroke(1.dp, SoftTheme.CardBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "اتجاهات صحتكِ 📈",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = SoftTheme.TextWhite
                            )
                        )
                        Text(
                            text = "النوم والماء والضغط والأعراض في مكان واحد",
                            style = MaterialTheme.typography.bodySmall.copy(color = SoftTheme.SoftGray)
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("health_trends_close_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "إغلاق الاتجاهات",
                            tint = SoftTheme.SoftGray
                        )
                    }
                }

                // 7d / 30d selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SoftTheme.CanvasBg)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(7 to "آخر 7 أيام", 30 to "آخر 30 يوماً").forEach { (days, label) ->
                        val active = selectedDays == days
                        Surface(
                            onClick = { selectedDays = days },
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) SoftTheme.EmeraldPrimary else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("trends_range_${days}d")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = if (active) Color.White else SoftTheme.SoftGray
                                    )
                                )
                            }
                        }
                    }
                }

                // Insight banner
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = SoftTheme.MintAccent,
                    border = BorderStroke(1.dp, SoftTheme.MintAccentBorder)
                ) {
                    Text(
                        text = summary.insightLine,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = SoftTheme.TextWhite,
                            lineHeight = 19.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        modifier = Modifier.padding(12.dp)
                    )
                }

                // 1. Water bars
                val waterMax = maxOf(2500f, summary.points.maxOfOrNull { it.waterMl.toFloat() } ?: 2500f)
                TrendBarCard(
                    title = "💧 الترطيب اليومي",
                    statText = if (summary.avgWaterMl > 0) "متوسط ${summary.avgWaterMl} مل" else "لا توجد سجلات",
                    values = summary.points.map { it.waterMl.toFloat() },
                    maxVal = waterMax,
                    barColor = Color(0xFF29B6F6),
                    firstLabel = summary.points.firstOrNull()?.label.orEmpty(),
                    lastLabel = summary.points.lastOrNull()?.label.orEmpty()
                )

                // 2. Sleep bars
                val sleepMax = maxOf(9f, summary.points.maxOfOrNull { it.sleepHours.toFloat() } ?: 9f)
                TrendBarCard(
                    title = "🌙 ساعات النوم",
                    statText = if (summary.avgSleepHours > 0.0) {
                        "متوسط ${String.format(Locale.US, "%.1f", summary.avgSleepHours)} س"
                    } else "لا توجد سجلات",
                    values = summary.points.map { it.sleepHours.toFloat() },
                    maxVal = sleepMax,
                    barColor = SoftTheme.PregnancyPurple,
                    firstLabel = summary.points.firstOrNull()?.label.orEmpty(),
                    lastLabel = summary.points.lastOrNull()?.label.orEmpty()
                )

                // 3. Blood pressure sparkline
                val bpValues = summary.points.mapNotNull { it.maxBpSystolic?.toFloat() }
                TrendLineCard(
                    title = "🩺 ضغط الدم (الانقباضي)",
                    statText = summary.avgBpText?.let { "متوسط $it" } ?: "لا توجد قياسات",
                    values = summary.points.map { it.maxBpSystolic?.toFloat() },
                    minVal = ((bpValues.minOrNull() ?: 90f) - 10f).coerceAtLeast(60f),
                    maxVal = ((bpValues.maxOrNull() ?: 150f) + 10f).coerceAtLeast(145f),
                    lineColor = SoftTheme.WarmCoral,
                    firstLabel = summary.points.firstOrNull()?.label.orEmpty(),
                    lastLabel = summary.points.lastOrNull()?.label.orEmpty()
                )

                // 4. Symptom severity bars
                TrendBarCard(
                    title = "📝 شدة الأعراض والصداع",
                    statText = if (summary.headacheDays > 0) "${summary.headacheDays} أيام صداع/دوخة" else "هادئ",
                    values = summary.points.map { it.maxSymptomSeverity.toFloat() },
                    maxVal = 10f,
                    barColor = SoftTheme.RedDanger.copy(alpha = 0.85f),
                    firstLabel = summary.points.firstOrNull()?.label.orEmpty(),
                    lastLabel = summary.points.lastOrNull()?.label.orEmpty()
                )

                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("health_trends_done_btn"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SoftTheme.EmeraldPrimary)
                ) {
                    Text("إغلاق", fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun TrendBarCard(
    title: String,
    statText: String,
    values: List<Float>,
    maxVal: Float,
    barColor: Color,
    firstLabel: String,
    lastLabel: String
) {
    val trackColor = SoftTheme.CardBorder.copy(alpha = 0.45f)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = SoftTheme.CanvasBg,
        border = BorderStroke(1.dp, SoftTheme.CardBorder)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, color = SoftTheme.TextWhite))
                Text(statText, style = MaterialTheme.typography.labelSmall.copy(color = barColor, fontWeight = FontWeight.Bold))
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
            ) {
                if (values.isEmpty() || maxVal <= 0f) return@Canvas
                val slotWidth = size.width / values.size.toFloat()
                val barWidth = (slotWidth * 0.58f).coerceIn(3f, 26f)
                values.forEachIndexed { idx, v ->
                    val x = idx * slotWidth + (slotWidth - barWidth) / 2f
                    // Track
                    drawRoundRect(
                        color = trackColor,
                        topLeft = Offset(x, 0f),
                        size = Size(barWidth, size.height),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                    if (v > 0f) {
                        val h = ((v / maxVal).coerceIn(0f, 1f)) * size.height
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(x, size.height - h),
                            size = Size(barWidth, h),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(firstLabel, style = MaterialTheme.typography.labelSmall.copy(color = SoftTheme.SoftGray, fontSize = 10.sp))
                Text(lastLabel, style = MaterialTheme.typography.labelSmall.copy(color = SoftTheme.SoftGray, fontSize = 10.sp))
            }
        }
    }
}

@Composable
private fun TrendLineCard(
    title: String,
    statText: String,
    values: List<Float?>,
    minVal: Float,
    maxVal: Float,
    lineColor: Color,
    firstLabel: String,
    lastLabel: String
) {
    val gridColor = SoftTheme.CardBorder.copy(alpha = 0.6f)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = SoftTheme.CanvasBg,
        border = BorderStroke(1.dp, SoftTheme.CardBorder)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, color = SoftTheme.TextWhite))
                Text(statText, style = MaterialTheme.typography.labelSmall.copy(color = lineColor, fontWeight = FontWeight.Bold))
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
            ) {
                val midY = size.height / 2f
                drawLine(gridColor, Offset(0f, midY), Offset(size.width, midY), strokeWidth = 1.5f)
                val range = (maxVal - minVal).coerceAtLeast(1f)
                val validPoints = values.mapIndexedNotNull { idx, v ->
                    if (v == null) null else {
                        val x = if (values.size <= 1) size.width / 2f else (idx.toFloat() / (values.size - 1)) * size.width
                        val y = size.height - (((v - minVal) / range).coerceIn(0f, 1f) * size.height)
                        Offset(x, y)
                    }
                }
                if (validPoints.size >= 2) {
                    val path = Path().apply {
                        moveTo(validPoints.first().x, validPoints.first().y)
                        for (i in 1 until validPoints.size) {
                            lineTo(validPoints[i].x, validPoints[i].y)
                        }
                    }
                    drawPath(path, color = lineColor, style = Stroke(width = 4f, cap = StrokeCap.Round))
                }
                validPoints.forEach { pt ->
                    drawCircle(color = lineColor, radius = 5.5f, center = pt)
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(firstLabel, style = MaterialTheme.typography.labelSmall.copy(color = SoftTheme.SoftGray, fontSize = 10.sp))
                Text(lastLabel, style = MaterialTheme.typography.labelSmall.copy(color = SoftTheme.SoftGray, fontSize = 10.sp))
            }
        }
    }
}
