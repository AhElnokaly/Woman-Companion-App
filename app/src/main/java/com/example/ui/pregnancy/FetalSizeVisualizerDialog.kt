package com.example.ui.pregnancy

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.ui.FetalStandardData
import com.example.ui.SoftTheme
import java.util.Locale

enum class ComparisonCategory(val label: String, val icon: String) {
    FRUITS("فواكه وخضار", "🍇"),
    EGYPTIAN("أكلات مصرية", "🥭"),
    SWEET_THINGS("أشياء لطيفة", "🧸")
}

data class FetalComparisonItem(
    val category: ComparisonCategory,
    val title: String,
    val icon: String,
    val description: String
)

/**
 * نافذة تفاعلية محسّنة تقارن حجم الجنين بناءً على وزنه الفعلي (إن وُجد) أو المعيار المرجعي للأسبوع،
 * مع عرض موقع الوزن داخل النطاق الطبيعي (P10–P90)، تشبيه الفاكهة المطابق للوزن، وتوقّع وزن الولادة.
 */
@Composable
fun FetalSizeVisualizerDialog(
    weekNumber: Int,
    babySizeFruit: String,
    onDismiss: () -> Unit,
    babyWeightGrams: String = "",
    babyLengthCm: String = "",
    isRealUltrasoundData: Boolean = false
) {
    var selectedCategory by remember { mutableStateOf(ComparisonCategory.FRUITS) }

    val standard = remember(weekNumber) { FetalStandardData.getStandardForWeek(weekNumber) }
    val parsedWeightGrams = remember(babyWeightGrams) {
        val digits = babyWeightGrams.replace(",", ".").filter { it.isDigit() || it == '.' }.toDoubleOrNull()
        when {
            digits == null || digits <= 0.0 -> null
            babyWeightGrams.contains("كج") -> digits * 1000.0
            else -> digits
        }
    }
    val effectiveWeight = parsedWeightGrams ?: standard.weightGrams
    val assessment = remember(weekNumber, effectiveWeight) {
        FetalStandardData.assessFromWeight(weekNumber, effectiveWeight)
    }
    val displayFruit = if (isRealUltrasoundData && parsedWeightGrams != null) {
        assessment.weightMatchedStandard.fruitComparison
    } else {
        babySizeFruit.ifBlank { standard.fruitComparison }
    }
    val displayIcon = if (isRealUltrasoundData && parsedWeightGrams != null) {
        assessment.weightMatchedStandard.icon
    } else {
        standard.icon
    }
    val displayWeekForComparison = if (isRealUltrasoundData && parsedWeightGrams != null) {
        assessment.equivalentWeekFromWeight
    } else {
        weekNumber
    }

    val comparisonData = remember(weekNumber, displayWeekForComparison, displayFruit, displayIcon, isRealUltrasoundData) {
        mapOf(
            ComparisonCategory.FRUITS to FetalComparisonItem(
                category = ComparisonCategory.FRUITS,
                title = displayFruit,
                icon = displayIcon,
                description = if (isRealUltrasoundData && parsedWeightGrams != null && displayWeekForComparison != weekNumber) {
                    "ما شاء الله! بناءً على الوزن الفعلي المسجل، حجم جنينكِ الآن يقارب $displayFruit (حجم الأسبوع $displayWeekForComparison تقريباً)!"
                } else {
                    "ما شاء الله! الجنين في الأسبوع $weekNumber يقارب حجم $displayFruit اللذيذة والغنية بالفوائد والبركة!"
                }
            ),
            ComparisonCategory.EGYPTIAN to FetalComparisonItem(
                category = ComparisonCategory.EGYPTIAN,
                title = when (displayWeekForComparison) {
                    in 1..8 -> "حبة حمص مصري 🧆"
                    in 9..13 -> "ليمونة أضاليا معصفرة 🍋"
                    in 14..18 -> "مانجو عويس سكرية 🥭"
                    in 19..23 -> "كوز ذرة مشوي 🌽"
                    in 24..28 -> "باذنجان رومي كبير 🍆"
                    in 29..34 -> "شمام إسماعيلاوي حلو 🍈"
                    else -> "بطيخة صيفي بلدي حمرا 🍉"
                },
                icon = "🇪🇬",
                description = "بتشبيه بلدي مصري أصيل ومبهج، طفلكِ الآن تقريباً في حجم هذه الأكلة الطيبة!"
            ),
            ComparisonCategory.SWEET_THINGS to FetalComparisonItem(
                category = ComparisonCategory.SWEET_THINGS,
                title = when (displayWeekForComparison) {
                    in 1..12 -> "لعبة دبدوب صغيرة 🧸"
                    in 13..24 -> "كتاب قصص أطفال ملون 📖"
                    in 25..32 -> "أرنوب ناعم محشو 🐰"
                    else -> "وسادة عناق دافئة ☁️"
                },
                icon = "✨",
                description = "حجم يملأ القلب بالدفء والسكينة، يقترب يوماً بعد يوم من لحظة احتضانه بين يديكِ سالماً معافى!"
            )
        )
    }

    val currentItem = comparisonData[selectedCategory] ?: comparisonData.values.first()
    val displayWeight = if (babyWeightGrams.isNotBlank()) babyWeightGrams else FetalStandardData.formatWeightArabic(standard.weightGrams)
    val displayLength = if (babyLengthCm.isNotBlank()) babyLengthCm else "${assessment.estimatedLengthCm} سم"

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = SoftTheme.CardBg),
            border = BorderStroke(1.dp, SoftTheme.CardBorder),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("fetal_size_visualizer_dialog")
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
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
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(SoftTheme.MintAccent),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(displayIcon, fontSize = 18.sp)
                        }
                        Column {
                            Text(
                                text = "مقارنة حجم الجنين 🌸",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = SoftTheme.TextPrimary
                            )
                            Text(
                                text = "الأسبوع $weekNumber • ${assessment.percentileBand.shortLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = SoftTheme.EmeraldPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "إغلاق",
                            tint = SoftTheme.TextSecondaryMuted
                        )
                    }
                }

                // Category Selector Tabs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ComparisonCategory.entries.forEach { cat ->
                        val isSelected = selectedCategory == cat
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) SoftTheme.EmeraldPrimary else SoftTheme.CanvasBg,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) SoftTheme.EmeraldPrimary else SoftTheme.CardBorder
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clickable { selectedCategory = cat }
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(cat.icon, fontSize = 12.sp)
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = cat.label,
                                    fontSize = 10.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) SoftTheme.TextWhite else SoftTheme.TextPrimary
                                )
                            }
                        }
                    }
                }

                // Visual Center Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = SoftTheme.CanvasBg),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, SoftTheme.CardBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .background(SoftTheme.MintAccent, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(currentItem.icon, fontSize = 38.sp)
                        }

                        Text(
                            text = currentItem.title,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = SoftTheme.EmeraldPrimary,
                            textAlign = TextAlign.Center
                        )

                        Text(
                            text = currentItem.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftTheme.TextSecondaryMuted,
                            textAlign = TextAlign.Center,
                            lineHeight = 19.sp
                        )
                    }
                }

                // Expected vs Actual Weight P10-P90 Comparison Bar
                if (parsedWeightGrams != null) {
                    val sign = if (assessment.deviationPercent > 0) "+" else ""
                    val devStr = "$sign${String.format(Locale.US, "%.1f", assessment.deviationPercent)}%"
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SoftTheme.CanvasBg, RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "مقارنة بالمتوقع (${FetalStandardData.formatWeightArabic(assessment.expectedWeightGrams)})",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = SoftTheme.TextPrimary
                            )
                            Text(
                                text = devStr,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (assessment.percentileBand.isWithinNormal) SoftTheme.EmeraldPrimary else SoftTheme.WarmCoral
                            )
                        }
                        LinearProgressIndicator(
                            progress = { assessment.ratioPositionInRange },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(6.dp)),
                            color = if (assessment.percentileBand.isWithinNormal) SoftTheme.EmeraldPrimary else SoftTheme.WarmCoral,
                            trackColor = SoftTheme.CardBorder
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("P10: ${FetalStandardData.formatWeightArabic(assessment.normalMinWeightGrams)}", fontSize = 10.sp, color = SoftTheme.TextSecondaryMuted)
                            Text("عند الولادة ~${FetalStandardData.formatWeightArabic(assessment.projectedBirthWeightGrams)}", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = SoftTheme.EmeraldPrimary)
                            Text("P90: ${FetalStandardData.formatWeightArabic(assessment.normalMaxWeightGrams)}", fontSize = 10.sp, color = SoftTheme.TextSecondaryMuted)
                        }
                    }
                }

                // Measurements Stats Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        color = SoftTheme.CanvasBg,
                        border = BorderStroke(1.dp, SoftTheme.CardBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Straighten, contentDescription = null, tint = SoftTheme.EmeraldPrimary, modifier = Modifier.size(20.dp))
                            Column {
                                Text("الطول", color = SoftTheme.TextSecondaryMuted, fontSize = 10.sp)
                                Text(displayLength, color = SoftTheme.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        color = SoftTheme.CanvasBg,
                        border = BorderStroke(1.dp, SoftTheme.CardBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Scale, contentDescription = null, tint = SoftTheme.EmeraldPrimary, modifier = Modifier.size(20.dp))
                            Column {
                                Text(if (isRealUltrasoundData) "وزن السونار" else "الوزن التقديري", color = SoftTheme.TextSecondaryMuted, fontSize = 10.sp)
                                Text(displayWeight, color = SoftTheme.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }
                }

                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SoftTheme.EmeraldPrimary),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("ما شاء الله، سبحان الخالق 🌸", fontWeight = FontWeight.Bold, color = SoftTheme.TextWhite)
                }
            }
        }
    }
}
