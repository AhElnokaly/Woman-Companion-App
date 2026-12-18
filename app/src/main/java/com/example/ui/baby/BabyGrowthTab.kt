package com.example.ui.baby

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BabyCareEngine
import com.example.data.BabyGrowthLog
import com.example.data.BabyProfileEntity
import com.example.data.BabyVaccinationRecord
import com.example.data.VaccineStatus
import com.example.ui.SoftTheme
import com.example.ui.formatGregorianDate
import com.example.util.PdfReportGenerator

@Composable
fun BabyGrowthTab(
    baby: BabyProfileEntity,
    growthLogs: List<BabyGrowthLog>,
    vaccinations: List<BabyVaccinationRecord>,
    onAddMeasurementClick: () -> Unit,
    onDeleteMeasurement: (BabyGrowthLog) -> Unit
) {
    val context = LocalContext.current
    val ageInfo = remember(baby.birthDateMillis) {
        BabyCareEngine.calculateBabyAge(baby.birthDateMillis)
    }

    val sortedLogs = remember(growthLogs) { growthLogs.sortedBy { it.dateMillis } }
    val latestWeight = sortedLogs.lastOrNull { it.weightKg != null }?.weightKg ?: baby.birthWeightKg
    val latestLength = sortedLogs.lastOrNull { it.lengthCm != null }?.lengthCm ?: baby.birthLengthCm
    val latestHead = sortedLogs.lastOrNull { it.headCircumferenceCm != null }?.headCircumferenceCm
        ?: baby.birthHeadCircumferenceCm

    val evaluations = remember(ageInfo.completedMonths, baby.gender, latestWeight, latestLength, latestHead) {
        BabyCareEngine.evaluateBabyGrowth(
            ageMonths = ageInfo.completedMonths,
            gender = baby.gender,
            weightKg = latestWeight,
            lengthCm = latestLength,
            headCm = latestHead
        )
    }

    var chartMetric by remember { mutableIntStateOf(0) } // 0 = weight, 1 = length

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // --- أزرار الإجراء السريعة ---
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onAddMeasurementClick,
                colors = ButtonDefaults.buttonColors(containerColor = SoftTheme.EmeraldPrimary),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("add_baby_growth_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("تسجيل قياس جديد", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }

            OutlinedButton(
                onClick = {
                    val schedule = BabyCareEngine.computeScheduleForBaby(baby.birthDateMillis, vaccinations)
                    val takenNames = schedule.filter { it.status == VaccineStatus.TAKEN }
                        .joinToString("\n• ", prefix = "• ") { "${it.def.titleAr} (${formatGregorianDate(it.record?.takenDateMillis ?: it.dueDateMillis)})" }
                    val nextVax = schedule.firstOrNull { it.def.isCompulsory && it.status != VaccineStatus.TAKEN }
                    val shareText = buildString {
                        appendLine("كارت متابعة الطفل - تطبيق جوري")
                        appendLine("الاسم: ${baby.name} (${baby.gender})")
                        appendLine("تاريخ الميلاد: ${formatGregorianDate(baby.birthDateMillis)} • العمر: ${ageInfo.displayAr}")
                        latestWeight?.let { appendLine("آخر وزن: ${String.format(java.util.Locale.US, "%.2f", it)} كجم") }
                        latestLength?.let { appendLine("آخر طول: ${String.format(java.util.Locale.US, "%.1f", it)} سم") }
                        latestHead?.let { appendLine("محيط الرأس: ${String.format(java.util.Locale.US, "%.1f", it)} سم") }
                        appendLine()
                        appendLine("التطعيمات المأخوذة:")
                        appendLine(if (takenNames == "• ") "لا توجد تطعيمات مسجلة بعد" else takenNames)
                        nextVax?.let {
                            appendLine()
                            appendLine("التطعيم القادم: ${it.def.titleAr} (${formatGregorianDate(it.dueDateMillis)})")
                        }
                    }
                    PdfReportGenerator.generateAndSharePdf(
                        context = context,
                        reportText = shareText,
                        headerTitle = "كارت متابعة ${baby.name} والتطعيمات - جوري",
                        filePrefix = "baby_report_${baby.id}"
                    )
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("share_baby_summary_button")
            ) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = "تقرير PDF للطبيب", tint = SoftTheme.EmeraldPrimary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("تقرير PDF للطبيب", color = SoftTheme.EmeraldPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }

        // --- مقارنة القياسات الحالية بمعايير منظمة الصحة العالمية (WHO) ---
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = SoftTheme.CardBg),
            border = BorderStroke(1.dp, SoftTheme.CardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.MonitorWeight, contentDescription = null, tint = SoftTheme.EmeraldPrimary)
                    Column {
                        Text(
                            text = "تقييم النمو مقارنةً بمعايير WHO",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = SoftTheme.TextPrimary
                        )
                        Text(
                            text = "العمر الحالي: ${ageInfo.displayAr} • النوع: ${baby.gender}",
                            fontSize = 11.sp,
                            color = SoftTheme.TextSecondaryMuted
                        )
                    }
                }

                if (evaluations.isEmpty()) {
                    Text(
                        text = "أضيفي أول قياس للوزن أو الطول أو محيط الرأس لمقارنته بالمعدل الطبيعي لعمر طفلكِ.",
                        fontSize = 12.sp,
                        color = SoftTheme.TextSecondaryMuted,
                        lineHeight = 18.sp
                    )
                } else {
                    evaluations.forEach { metric ->
                        val color = if (metric.isWithinNormal) SoftTheme.EmeraldPrimary else SoftTheme.FoodOrange
                        Surface(
                            color = SoftTheme.CanvasBg,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "${metric.labelAr}: ${metric.valueText}",
                                        fontWeight = FontWeight.Bold,
                                        color = SoftTheme.TextPrimary,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        text = "النطاق الطبيعي للعمر: ${metric.expectedRangeText}",
                                        fontSize = 11.sp,
                                        color = SoftTheme.TextSecondaryMuted
                                    )
                                }
                                Surface(
                                    color = color.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = metric.statusText,
                                        color = color,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // --- منحنى النمو البياني (Weight / Length) ---
        val chartValues = remember(sortedLogs, chartMetric) {
            sortedLogs.mapNotNull { log ->
                val v = if (chartMetric == 0) log.weightKg else log.lengthCm
                if (v != null && v > 0) log.dateMillis to v else null
            }
        }
        val whoBand = remember(ageInfo.completedMonths, baby.gender, chartMetric) {
            BabyCareEngine.getWhoGrowthBand(
                ageMonths = ageInfo.completedMonths,
                gender = baby.gender,
                isWeight = chartMetric == 0
            )
        }
        val unitLabel = if (chartMetric == 0) "كجم" else "سم"

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = SoftTheme.CardBg),
            border = BorderStroke(1.dp, SoftTheme.CardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ShowChart, contentDescription = null, tint = SoftTheme.EmeraldPrimary, modifier = Modifier.size(18.dp))
                        Text(
                            text = "منحنى تطور النمو",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = SoftTheme.TextPrimary
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = chartMetric == 0,
                            onClick = { chartMetric = 0 },
                            label = { Text("الوزن", fontSize = 11.sp) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                        FilterChip(
                            selected = chartMetric == 1,
                            onClick = { chartMetric = 1 },
                            label = { Text("الطول", fontSize = 11.sp) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                // شريط توضيحي لنطاق WHO الطبيعي الحالي
                Surface(
                    color = SoftTheme.EmeraldPrimary.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = "النطاق الطبيعي لعمر ${ageInfo.displayAr}: ${String.format(java.util.Locale.US, "%.1f – %.1f", whoBand.low, whoBand.high)} $unitLabel",
                        fontSize = 11.sp,
                        color = SoftTheme.EmeraldPrimary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                if (chartValues.size < 2) {
                    Text(
                        text = "سجّلي قياسين على الأقل لرسم منحنى تطور ${if (chartMetric == 0) "الوزن" else "الطول"} عبر الشهور.",
                        fontSize = 12.sp,
                        color = SoftTheme.TextSecondaryMuted
                    )
                } else {
                    val lineColor = if (chartMetric == 0) SoftTheme.EmeraldPrimary else SoftTheme.SoftPink
                    val gridColor = SoftTheme.CardBorder
                    val rawMin = minOf(chartValues.minOf { it.second }, whoBand.low)
                    val rawMax = maxOf(chartValues.maxOf { it.second }, whoBand.high)
                    val minV = (rawMin * 0.94).coerceAtLeast(0.0)
                    val maxV = rawMax * 1.06
                    val span = (maxV - minV).coerceAtLeast(0.5)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(
                            modifier = Modifier.height(160.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = "${String.format(java.util.Locale.US, "%.1f", maxV)} $unitLabel",
                                fontSize = 10.sp,
                                color = SoftTheme.TextSecondaryMuted,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${String.format(java.util.Locale.US, "%.1f", (maxV + minV) / 2.0)}",
                                fontSize = 10.sp,
                                color = SoftTheme.TextSecondaryMuted
                            )
                            Text(
                                text = "${String.format(java.util.Locale.US, "%.1f", minV)} $unitLabel",
                                fontSize = 10.sp,
                                color = SoftTheme.TextSecondaryMuted,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Canvas(
                            modifier = Modifier
                                .weight(1f)
                                .height(160.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(SoftTheme.CanvasBg)
                                .padding(horizontal = 12.dp, vertical = 14.dp)
                        ) {
                            // WHO normal range shaded band
                            val bandTopNorm = ((whoBand.high - minV) / span).toFloat().coerceIn(0f, 1f)
                            val bandBottomNorm = ((whoBand.low - minV) / span).toFloat().coerceIn(0f, 1f)
                            val bandTopY = size.height - bandTopNorm * size.height
                            val bandBottomY = size.height - bandBottomNorm * size.height
                            drawRect(
                                color = SoftTheme.EmeraldPrimary.copy(alpha = 0.12f),
                                topLeft = Offset(0f, bandTopY),
                                size = androidx.compose.ui.geometry.Size(size.width, (bandBottomY - bandTopY).coerceAtLeast(2f))
                            )

                            // Horizontal reference lines
                            for (i in 0..3) {
                                val y = size.height * i / 3f
                                drawLine(
                                    color = gridColor,
                                    start = Offset(0f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = 1.dp.toPx()
                                )
                            }

                            val points = chartValues.mapIndexed { idx, (_, value) ->
                                val x = if (chartValues.size == 1) size.width / 2f else idx.toFloat() / (chartValues.size - 1) * size.width
                                val norm = ((value - minV) / span).toFloat().coerceIn(0f, 1f)
                                val y = size.height - norm * size.height
                                Offset(x, y)
                            }

                            val path = Path().apply {
                                points.forEachIndexed { idx, pt ->
                                    if (idx == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                                }
                            }
                            val fillPath = Path().apply {
                                addPath(path)
                                lineTo(points.last().x, size.height)
                                lineTo(points.first().x, size.height)
                                close()
                            }

                            drawPath(
                                path = fillPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(lineColor.copy(alpha = 0.24f), Color.Transparent)
                                )
                            )
                            drawPath(
                                path = path,
                                color = lineColor,
                                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                            )
                            points.forEach { pt ->
                                drawCircle(color = lineColor, radius = 5.dp.toPx(), center = pt)
                                drawCircle(color = Color.White, radius = 2.5.dp.toPx(), center = pt)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "من: ${formatGregorianDate(chartValues.first().first)}",
                            fontSize = 10.sp,
                            color = SoftTheme.TextSecondaryMuted
                        )
                        Text(
                            text = "آخر قياس: ${String.format(java.util.Locale.US, "%.1f", chartValues.last().second)} $unitLabel (${formatGregorianDate(chartValues.last().first)})",
                            fontSize = 10.sp,
                            color = lineColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // --- سجل القياسات السابقة ---
        if (sortedLogs.isNotEmpty()) {
            Text(
                text = "سجل القياسات (${sortedLogs.size})",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = SoftTheme.TextPrimary
            )
            sortedLogs.reversed().forEach { log ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SoftTheme.CardBg),
                    border = BorderStroke(1.dp, SoftTheme.CardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = formatGregorianDate(log.dateMillis),
                                fontWeight = FontWeight.Bold,
                                color = SoftTheme.EmeraldPrimary,
                                fontSize = 12.sp
                            )
                            val summary = buildList {
                                log.weightKg?.let { add("الوزن: ${String.format(java.util.Locale.US, "%.2f", it)} كجم") }
                                log.lengthCm?.let { add("الطول: ${String.format(java.util.Locale.US, "%.1f", it)} سم") }
                                log.headCircumferenceCm?.let { add("الرأس: ${String.format(java.util.Locale.US, "%.1f", it)} سم") }
                            }.joinToString(" • ")
                            Text(
                                text = summary,
                                fontWeight = FontWeight.SemiBold,
                                color = SoftTheme.TextPrimary,
                                fontSize = 13.sp
                            )
                            if (!log.notes.isNullOrBlank()) {
                                Text(
                                    text = log.notes,
                                    fontSize = 11.sp,
                                    color = SoftTheme.TextSecondaryMuted
                                )
                            }
                        }
                        IconButton(onClick = { onDeleteMeasurement(log) }) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "حذف القياس",
                                tint = SoftTheme.RedDanger.copy(alpha = 0.8f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
