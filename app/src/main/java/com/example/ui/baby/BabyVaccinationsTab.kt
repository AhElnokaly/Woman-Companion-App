package com.example.ui.baby

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Vaccines
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BabyCareEngine
import com.example.data.BabyProfileEntity
import com.example.data.BabyVaccinationRecord
import com.example.data.ComputedBabyVaccine
import com.example.data.VaccineStatus
import com.example.ui.SoftTheme
import com.example.ui.formatGregorianDate

@Composable
fun BabyVaccinationsTab(
    baby: BabyProfileEntity,
    records: List<BabyVaccinationRecord>,
    onQuickToggleTaken: (ComputedBabyVaccine) -> Unit,
    onOpenDetailDialog: (ComputedBabyVaccine) -> Unit
) {
    val schedule = remember(baby.birthDateMillis, records) {
        BabyCareEngine.computeScheduleForBaby(baby.birthDateMillis, records)
    }

    val compulsoryList = remember(schedule) { schedule.filter { it.def.isCompulsory } }
    val compulsoryTakenCount = remember(compulsoryList) { compulsoryList.count { it.status == VaccineStatus.TAKEN } }
    val overdueCount = remember(compulsoryList) { compulsoryList.count { it.status == VaccineStatus.OVERDUE } }
    val nextDue = remember(compulsoryList) {
        compulsoryList.firstOrNull {
            it.status == VaccineStatus.DUE_NOW || it.status == VaccineStatus.UPCOMING_SOON || it.status == VaccineStatus.SCHEDULED
        }
    }

    var selectedFilter by remember { mutableIntStateOf(0) } // 0=الكل, 1=المستحق والقادم, 2=تم أخذها, 3=إضافية
    val filteredList = remember(schedule, selectedFilter) {
        when (selectedFilter) {
            1 -> schedule.filter {
                it.def.isCompulsory && (
                    it.status == VaccineStatus.OVERDUE ||
                        it.status == VaccineStatus.DUE_NOW ||
                        it.status == VaccineStatus.UPCOMING_SOON ||
                        it.status == VaccineStatus.SCHEDULED
                    )
            }
            2 -> schedule.filter { it.status == VaccineStatus.TAKEN }
            3 -> schedule.filter { !it.def.isCompulsory }
            else -> schedule.filter { it.def.isCompulsory }
        }
    }

    val groupedByStage = remember(filteredList) {
        filteredList.groupBy { it.def.stageGroupAr }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // --- كارت ملخص دفتر التطعيمات المصري ---
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = SoftTheme.CardBg),
            border = BorderStroke(1.dp, SoftTheme.EmeraldPrimary.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("egyptian_vaccine_summary_card")
        ) {
            Column(
                modifier = Modifier
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                SoftTheme.EmeraldPrimary.copy(alpha = 0.12f),
                                SoftTheme.CardBg
                            )
                        )
                    )
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(SoftTheme.EmeraldPrimary.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Vaccines,
                                contentDescription = null,
                                tint = SoftTheme.EmeraldPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "دفتر التطعيمات المصري 🇪🇬",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = SoftTheme.TextPrimary
                            )
                            Text(
                                text = "جدول وزارة الصحة والسكان الإجباري",
                                style = MaterialTheme.typography.labelSmall,
                                color = SoftTheme.TextSecondaryMuted
                            )
                        }
                    }

                    Surface(
                        color = SoftTheme.EmeraldPrimary,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "$compulsoryTakenCount / ${compulsoryList.size}",
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                val progress = if (compulsoryList.isNotEmpty()) {
                    compulsoryTakenCount.toFloat() / compulsoryList.size.toFloat()
                } else 0f

                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    color = SoftTheme.EmeraldPrimary,
                    trackColor = SoftTheme.EmeraldPrimary.copy(alpha = 0.16f)
                )

                if (overdueCount > 0) {
                    Surface(
                        color = SoftTheme.RedDanger.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SoftTheme.RedDanger.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = SoftTheme.RedDanger, modifier = Modifier.size(18.dp))
                            Text(
                                text = "يوجد $overdueCount تطعيم فائت موعده، يفضل التوجه لأقرب مكتب صحة أو استشارة الطبيب.",
                                color = SoftTheme.RedDanger,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 16.sp
                            )
                        }
                    }
                }

                if (nextDue != null) {
                    val timingText = when {
                        nextDue.daysUntilDue <= 0 -> "مستحق الآن ✨"
                        nextDue.daysUntilDue == 1 -> "موعده غداً"
                        else -> "بعد ${nextDue.daysUntilDue} يوم (${formatGregorianDate(nextDue.dueDateMillis)})"
                    }
                    Surface(
                        color = SoftTheme.MintAccent,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "التطعيم القادم: ${nextDue.def.titleAr}",
                                    color = SoftTheme.TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = "${nextDue.def.stageGroupAr} • $timingText",
                                    color = SoftTheme.EmeraldPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.sp
                                )
                            }
                            TextButton(
                                onClick = { onOpenDetailDialog(nextDue) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("تفاصيل", fontWeight = FontWeight.Bold, color = SoftTheme.EmeraldPrimary)
                            }
                        }
                    }
                }
            }
        }

        // --- شريط الفلاتر ---
        val filterLabels = listOf(
            "الإجباري (${compulsoryList.size})",
            "القادم والمتبقي",
            "تم أخذها ✅",
            "إضافية (المصل واللقاح)"
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(filterLabels.indices.toList()) { idx ->
                val selected = selectedFilter == idx
                FilterChip(
                    selected = selected,
                    onClick = { selectedFilter = idx },
                    label = {
                        Text(
                            text = filterLabels[idx],
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SoftTheme.EmeraldPrimary,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        if (groupedByStage.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = SoftTheme.CardBg),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, SoftTheme.CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = SoftTheme.EmeraldPrimary,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = "لا توجد تطعيمات في هذا التصنيف حالياً 🌸",
                        fontWeight = FontWeight.Bold,
                        color = SoftTheme.TextPrimary
                    )
                }
            }
        } else {
            groupedByStage.forEach { (stageTitle, vaccinesInStage) ->
                VaccineStageSection(
                    stageTitle = stageTitle,
                    vaccines = vaccinesInStage,
                    onQuickToggleTaken = onQuickToggleTaken,
                    onOpenDetailDialog = onOpenDetailDialog
                )
            }
        }
    }
}

@Composable
private fun VaccineStageSection(
    stageTitle: String,
    vaccines: List<ComputedBabyVaccine>,
    onQuickToggleTaken: (ComputedBabyVaccine) -> Unit,
    onOpenDetailDialog: (ComputedBabyVaccine) -> Unit
) {
    val takenInStage = vaccines.count { it.status == VaccineStatus.TAKEN }
    var expanded by remember(stageTitle) {
        mutableStateOf(vaccines.any { it.status != VaccineStatus.TAKEN } || vaccines.size <= 3)
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = SoftTheme.CardBg),
        border = BorderStroke(1.dp, SoftTheme.CardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stageTitle,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = SoftTheme.TextPrimary
                    )
                    Text(
                        text = "تاريخ الاستحقاق: ${formatGregorianDate(vaccines.first().dueDateMillis)} • تم $takenInStage من ${vaccines.size}",
                        fontSize = 11.sp,
                        color = SoftTheme.TextSecondaryMuted
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = if (expanded) "طي المرحلة" else "عرض المرحلة",
                    tint = SoftTheme.TextSecondaryMuted
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    vaccines.forEach { item ->
                        VaccineDoseCard(
                            item = item,
                            onQuickToggleTaken = { onQuickToggleTaken(item) },
                            onOpenDetailDialog = { onOpenDetailDialog(item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VaccineDoseCard(
    item: ComputedBabyVaccine,
    onQuickToggleTaken: () -> Unit,
    onOpenDetailDialog: () -> Unit
) {
    val (statusLabel, statusColor, statusIcon) = when (item.status) {
        VaccineStatus.TAKEN -> Triple("تم التطعيم ✅", SoftTheme.EmeraldPrimary, Icons.Default.CheckCircle)
        VaccineStatus.OVERDUE -> Triple("متأخر ⚠️", SoftTheme.RedDanger, Icons.Default.Warning)
        VaccineStatus.DUE_NOW -> Triple("مستحق الآن ⏳", SoftTheme.FoodOrange, Icons.Default.Schedule)
        VaccineStatus.UPCOMING_SOON -> Triple("قريباً (${item.daysUntilDue} ي)", SoftTheme.WaterBlue, Icons.Default.Schedule)
        VaccineStatus.SCHEDULED -> Triple(formatGregorianDate(item.dueDateMillis), SoftTheme.TextSecondaryMuted, Icons.Outlined.RadioButtonUnchecked)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (item.status == VaccineStatus.TAKEN) SoftTheme.EmeraldPrimary.copy(alpha = 0.08f) else SoftTheme.CanvasBg,
        border = BorderStroke(
            1.dp,
            if (item.status == VaccineStatus.TAKEN) SoftTheme.EmeraldPrimary.copy(alpha = 0.35f) else SoftTheme.CardBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenDetailDialog() }
            .testTag("vaccine_card_${item.def.code}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onQuickToggleTaken,
                modifier = Modifier.testTag("toggle_vaccine_${item.def.code}")
            ) {
                Icon(
                    imageVector = if (item.status == VaccineStatus.TAKEN) Icons.Default.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                    contentDescription = if (item.status == VaccineStatus.TAKEN) "تحديد كغير مأخوذ" else "تحديد كمأخوذ",
                    tint = if (item.status == VaccineStatus.TAKEN) SoftTheme.EmeraldPrimary else SoftTheme.TextSecondaryMuted,
                    modifier = Modifier.size(24.dp)
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = item.def.titleAr,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = SoftTheme.TextPrimary
                )
                Text(
                    text = item.def.routeAr,
                    fontSize = 11.sp,
                    color = SoftTheme.TextSecondaryMuted
                )
                if (item.status == VaccineStatus.TAKEN && item.record?.takenDateMillis != null) {
                    Text(
                        text = "أُخذ بتاريخ: ${formatGregorianDate(item.record.takenDateMillis)}" +
                            (item.record.healthUnitName?.let { " • $it" } ?: ""),
                        fontSize = 11.sp,
                        color = SoftTheme.EmeraldPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (!item.record?.sideEffectsNotes.isNullOrBlank()) {
                    Text(
                        text = "ملاحظة: ${item.record?.sideEffectsNotes}",
                        fontSize = 11.sp,
                        color = SoftTheme.SoftPink
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = statusColor.copy(alpha = 0.14f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(statusIcon, contentDescription = null, tint = statusColor, modifier = Modifier.size(13.dp))
                    Text(
                        text = statusLabel,
                        color = statusColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
