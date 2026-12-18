package com.example.ui.baby

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BabyCareEngine
import com.example.data.BabyDailyCareLog
import com.example.data.BabyProfileEntity
import com.example.ui.SoftTheme

@Composable
fun BabyFeedingGuideTab(
    baby: BabyProfileEntity,
    dailyLogs: List<BabyDailyCareLog>,
    todayStartMillis: Long,
    onLogSolidMeal: (mealTitle: String) -> Unit
) {
    val ageInfo = remember(baby.birthDateMillis) {
        BabyCareEngine.calculateBabyAge(baby.birthDateMillis)
    }
    val todaySolidMeals = remember(dailyLogs, todayStartMillis) {
        dailyLogs.filter { it.careType == "FEED_SOLID" && it.timestamp >= todayStartMillis }
    }
    var forbiddenExpanded by remember(ageInfo.completedMonths) {
        mutableStateOf(ageInfo.completedMonths < 8)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("baby_feeding_guide_tab"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // --- كارت ممنوعات قبل عمر سنة (في أعلى الصفحة وقابل للطي) ---
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = SoftTheme.RedDanger.copy(alpha = 0.08f)),
            border = BorderStroke(1.dp, SoftTheme.RedDanger.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("forbidden_foods_card")
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { forbiddenExpanded = !forbiddenExpanded },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "تحذير طبي",
                            tint = SoftTheme.RedDanger
                        )
                        Column {
                            Text(
                                text = "ممنوعات قبل عمر سنة",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp,
                                color = SoftTheme.RedDanger
                            )
                            Text(
                                text = "${BabyCareEngine.forbiddenFoodsBeforeOneYear.size} تنبيهات أمان أساسية",
                                fontSize = 11.sp,
                                color = SoftTheme.TextSecondaryMuted
                            )
                        }
                    }
                    Icon(
                        imageVector = if (forbiddenExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = if (forbiddenExpanded) "إخفاء الممنوعات" else "عرض الممنوعات",
                        tint = SoftTheme.RedDanger
                    )
                }

                AnimatedVisibility(visible = forbiddenExpanded) {
                    Column(
                        modifier = Modifier.padding(top = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BabyCareEngine.forbiddenFoodsBeforeOneYear.forEach { (foodTitle, reason) ->
                            Surface(
                                color = SoftTheme.CardBg,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, SoftTheme.RedDanger.copy(alpha = 0.25f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = foodTitle,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = SoftTheme.TextPrimary
                                    )
                                    Text(
                                        text = reason,
                                        fontSize = 11.sp,
                                        color = SoftTheme.TextSecondaryMuted,
                                        lineHeight = 16.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // --- حالة الجاهزية للأكل التكميلي ---
        if (ageInfo.completedMonths < 6) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = SoftTheme.CardBg),
                border = BorderStroke(1.dp, SoftTheme.EmeraldPrimary.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .background(
                            Brush.linearGradient(
                                colors = listOf(SoftTheme.MintAccent, SoftTheme.CardBg)
                            )
                        )
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "الرضاعة الحصرية أول 6 شهور",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = SoftTheme.EmeraldPrimary
                    )
                    Text(
                        text = "عمر ${baby.name} الحالي (${ageInfo.displayAr}). توصي وزارة الصحة ومنظمة الصحة العالمية بالاقتصار على الرضاعة الطبيعية أو الصناعية حتى إتمام الشهر السادس، ما لم يوصِ طبيب الأطفال غير ذلك.",
                        fontSize = 12.sp,
                        color = SoftTheme.TextPrimary,
                        lineHeight = 18.sp
                    )
                }
            }
        } else {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = SoftTheme.CardBg),
                border = BorderStroke(1.dp, SoftTheme.FoodOrange.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Restaurant,
                            contentDescription = null,
                            tint = SoftTheme.FoodOrange
                        )
                        Column {
                            Text(
                                text = "جاهز للأكل التكميلي",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = SoftTheme.TextPrimary
                            )
                            Text(
                                text = "تم تسجيل ${todaySolidMeals.size} وجبة لـ ${baby.name} اليوم",
                                fontSize = 12.sp,
                                color = SoftTheme.TextSecondaryMuted
                            )
                        }
                    }
                    Surface(
                        color = SoftTheme.FoodBg,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = ageInfo.displayAr,
                            color = SoftTheme.FoodOrange,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // --- مراحل الطعام المصري المتدرجة ---
        BabyCareEngine.babyFeedingStages.forEach { stage ->
            val isCurrentStage = ageInfo.completedMonths in stage.minMonth..stage.maxMonth
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = SoftTheme.CardBg),
                border = BorderStroke(
                    width = if (isCurrentStage) 1.5.dp else 1.dp,
                    color = if (isCurrentStage) SoftTheme.EmeraldPrimary else SoftTheme.CardBorder
                ),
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
                        Text(
                            text = stage.titleAr,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = if (isCurrentStage) SoftTheme.EmeraldPrimary else SoftTheme.TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        if (isCurrentStage) {
                            Surface(
                                color = SoftTheme.EmeraldPrimary.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = "مرحلته الحالية",
                                    color = SoftTheme.EmeraldPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = stage.textureAndFrequencyAr,
                        fontSize = 11.sp,
                        color = SoftTheme.TextSecondaryMuted,
                        lineHeight = 16.sp
                    )

                    stage.recipes.forEach { recipe ->
                        Surface(
                            color = SoftTheme.CanvasBg,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, SoftTheme.CardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = recipe.titleAr,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = SoftTheme.TextPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    FilledTonalButton(
                                        onClick = { onLogSolidMeal(recipe.titleAr) },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("log_solid_recipe_${stage.stageId}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = "تسجيل وجبة ${recipe.titleAr}",
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("تسجيل", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Text(
                                    text = "المكونات: ${recipe.ingredientsAr}",
                                    fontSize = 11.sp,
                                    color = SoftTheme.EmeraldPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    lineHeight = 16.sp
                                )
                                Text(
                                    text = recipe.preparationAr,
                                    fontSize = 11.sp,
                                    color = SoftTheme.TextSecondaryMuted,
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
