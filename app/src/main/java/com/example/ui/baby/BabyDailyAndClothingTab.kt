package com.example.ui.baby

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.*
import kotlinx.coroutines.delay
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
import com.example.data.BabyDailyCareLog
import com.example.data.BabyProfileEntity
import com.example.data.WeatherInfo
import com.example.ui.SoftTheme
import com.example.viewmodel.BreastfeedingTimerState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BabyDailyAndClothingTab(
    baby: BabyProfileEntity,
    weatherInfo: WeatherInfo?,
    dailyLogs: List<BabyDailyCareLog>,
    todayStartMillis: Long,
    timerState: BreastfeedingTimerState,
    onStartTimer: (String) -> Unit,
    onChangeTimerSide: (String) -> Unit,
    onStopAndSaveTimer: () -> Unit,
    onCancelTimer: () -> Unit,
    onAddCareLog: (
        careType: String,
        durationMinutes: Int?,
        amountMl: Int?,
        side: String?,
        notes: String?
    ) -> Unit,
    onDeleteCareLog: (BabyDailyCareLog) -> Unit
) {
    val ageInfo = remember(baby.birthDateMillis) {
        BabyCareEngine.calculateBabyAge(baby.birthDateMillis)
    }
    val clothingAdvice = remember(weatherInfo, ageInfo.completedMonths) {
        BabyCareEngine.getMomAndBabyClothingAdvice(weatherInfo, ageInfo.completedMonths)
    }

    val todayLogs = remember(dailyLogs, todayStartMillis) {
        dailyLogs.filter { it.timestamp >= todayStartMillis }
    }
    val feedCountToday = remember(todayLogs) {
        todayLogs.count { it.careType == "FEED_BREAST" || it.careType == "FEED_FORMULA" }
    }
    val solidMealsToday = remember(todayLogs) {
        todayLogs.count { it.careType == "FEED_SOLID" }
    }
    val wetDiapersToday = remember(todayLogs) {
        todayLogs.count { it.careType == "DIAPER_WET" }
    }
    val dirtyDiapersToday = remember(todayLogs) {
        todayLogs.count { it.careType == "DIAPER_DIRTY" }
    }
    val sleepMinutesToday = remember(todayLogs) {
        todayLogs.filter { it.careType == "SLEEP" }.sumOf { it.durationMinutes ?: 0 }
    }

    var customDialogType by remember { mutableStateOf<CustomBabyCareType?>(null) }
    var elapsedSeconds by remember(timerState.isRunning, timerState.startTimeMillis) {
        mutableIntStateOf(
            if (timerState.isRunning && timerState.startTimeMillis > 0L) {
                ((System.currentTimeMillis() - timerState.startTimeMillis) / 1000L).toInt().coerceAtLeast(0)
            } else 0
        )
    }

    LaunchedEffect(timerState.isRunning, timerState.startTimeMillis) {
        while (timerState.isRunning && timerState.startTimeMillis > 0L) {
            elapsedSeconds = ((System.currentTimeMillis() - timerState.startTimeMillis) / 1000L).toInt().coerceAtLeast(0)
            delay(1000L)
        }
    }

    val timeFormat = remember { SimpleDateFormat("hh:mm a", Locale.forLanguageTag("ar-EG")) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // --- 1) مستشار لبس الأم والطفل حسب الطقس ---
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = SoftTheme.CardBg),
            border = BorderStroke(1.dp, SoftTheme.WaterBlue.copy(alpha = 0.4f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("weather_clothing_advisor_card")
        ) {
            Column(
                modifier = Modifier
                    .background(
                        Brush.linearGradient(
                            colors = listOf(SoftTheme.WaterBlue.copy(alpha = 0.12f), SoftTheme.CardBg)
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
                                .background(SoftTheme.WaterBlue.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Checkroom, contentDescription = null, tint = SoftTheme.WaterBlue)
                        }
                        Column {
                            Text(
                                text = "لبس الأم والطفل حسب الجو 👕🌤️",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = SoftTheme.TextPrimary
                            )
                            Text(
                                text = "${clothingAdvice.conditionBadge} • ${clothingAdvice.feelsLikeDisplay}",
                                fontSize = 11.sp,
                                color = SoftTheme.WaterBlue,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Surface(
                        color = SoftTheme.WaterBlue,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = clothingAdvice.tempDisplay,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                // لبس الطفل
                Surface(
                    color = SoftTheme.CanvasBg,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, SoftTheme.CardBorder)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "👶 لبس ${baby.name} (${clothingAdvice.babyLayersSummary}):",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = SoftTheme.EmeraldPrimary
                        )
                        Text(
                            text = clothingAdvice.babyOutfitDetails,
                            fontSize = 12.sp,
                            color = SoftTheme.TextPrimary,
                            lineHeight = 18.sp
                        )
                        Text(
                            text = "🛏️ وقت النوم: ${clothingAdvice.babySleepSafetyTip}",
                            fontSize = 11.sp,
                            color = SoftTheme.TextSecondaryMuted,
                            lineHeight = 16.sp
                        )
                    }
                }

                // لبس الأم
                Surface(
                    color = SoftTheme.WomenPinkBgColor,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, SoftTheme.SoftPink.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "🤱 لبسكِ ونصيحتكِ يا ماما:",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = SoftTheme.SoftPink
                        )
                        Text(
                            text = clothingAdvice.momOutfitDetails,
                            fontSize = 12.sp,
                            color = SoftTheme.TextPrimary,
                            lineHeight = 18.sp
                        )
                    }
                }

                clothingAdvice.weatherAlertTip?.let { alert ->
                    Surface(
                        color = SoftTheme.FoodBg,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SoftTheme.FoodOrange.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(Icons.Default.WbSunny, contentDescription = null, tint = SoftTheme.FoodOrange, modifier = Modifier.size(18.dp))
                            Text(
                                text = alert,
                                fontSize = 11.sp,
                                color = SoftTheme.TextPrimary,
                                lineHeight = 16.sp
                            )
                        }
                    }
                }
            }
        }

        // --- 2) متابعة الاحتياجات اليومية (الرضاعة، الحفاضات، النوم) ---
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = SoftTheme.CardBg),
            border = BorderStroke(1.dp, SoftTheme.CardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "روتين اليوم السريع",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = SoftTheme.TextPrimary
                )

                // ملخص أرقام اليوم
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DailyStatPill(
                        label = "رضعات",
                        value = "$feedCountToday",
                        color = SoftTheme.SoftPink,
                        modifier = Modifier.weight(1f)
                    )
                    DailyStatPill(
                        label = "وجبات",
                        value = "$solidMealsToday",
                        color = SoftTheme.EmeraldPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    DailyStatPill(
                        label = "مبلل",
                        value = "$wetDiapersToday",
                        color = SoftTheme.WaterBlue,
                        modifier = Modifier.weight(1f)
                    )
                    DailyStatPill(
                        label = "براز",
                        value = "$dirtyDiapersToday",
                        color = SoftTheme.FoodOrange,
                        modifier = Modifier.weight(1f)
                    )
                    DailyStatPill(
                        label = "نوم",
                        value = "${sleepMinutesToday / 60}س${sleepMinutesToday % 60}د",
                        color = SoftTheme.SleepPurple,
                        modifier = Modifier.weight(1.1f)
                    )
                }

                // مؤقت الرضاعة الطبيعية المباشر
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SoftTheme.WomenPinkBgColor,
                    border = BorderStroke(1.dp, SoftTheme.SoftPink.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("live_breastfeeding_timer_card")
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
                            Text(
                                text = "مؤقت الرضاعة المباشر",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = SoftTheme.SoftPink
                            )
                            val mins = elapsedSeconds / 60
                            val secs = elapsedSeconds % 60
                            Text(
                                text = String.format(Locale.US, "%02d:%02d", mins, secs),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp,
                                color = SoftTheme.TextPrimary,
                                modifier = Modifier.testTag("breastfeeding_timer_display")
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf("يمين", "شمال").forEach { sideOption ->
                                FilterChip(
                                    selected = timerState.side == sideOption,
                                    onClick = { onChangeTimerSide(sideOption) },
                                    label = { Text(sideOption, fontSize = 11.sp) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            if (!timerState.isRunning) {
                                Button(
                                    onClick = { onStartTimer(timerState.side) },
                                    colors = ButtonDefaults.buttonColors(containerColor = SoftTheme.SoftPink),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("start_breastfeeding_timer_btn")
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("ابدأ المؤقت", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                OutlinedButton(
                                    onClick = onCancelTimer,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("إلغاء", fontSize = 11.sp, color = SoftTheme.TextSecondaryMuted)
                                }
                                Button(
                                    onClick = onStopAndSaveTimer,
                                    colors = ButtonDefaults.buttonColors(containerColor = SoftTheme.EmeraldPrimary),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("save_breastfeeding_timer_btn")
                                ) {
                                    Icon(Icons.Default.Stop, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("إيقاف وحفظ", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // أزرار تسجيل بضغطة واحدة
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onAddCareLog("FEED_BREAST", 15, null, "يمين", null) },
                        colors = ButtonDefaults.buttonColors(containerColor = SoftTheme.SoftPink),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("log_feed_right_btn")
                    ) {
                        Text("رضعة يمين 🌸", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { onAddCareLog("FEED_BREAST", 15, null, "شمال", null) },
                        colors = ButtonDefaults.buttonColors(containerColor = SoftTheme.SoftPink.copy(alpha = 0.85f)),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("log_feed_left_btn")
                    ) {
                        Text("رضعة شمال 🌸", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { onAddCareLog("FEED_FORMULA", null, 90, null, "رضعة صناعية") },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("log_feed_formula_btn")
                    ) {
                        Text("ببرونة 90مل", color = SoftTheme.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onAddCareLog("DIAPER_WET", null, null, null, null) },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("log_diaper_wet_btn")
                    ) {
                        Icon(Icons.Default.WaterDrop, contentDescription = null, tint = SoftTheme.WaterBlue, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("حفاض مبلل", color = SoftTheme.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { onAddCareLog("DIAPER_DIRTY", null, null, null, null) },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("log_diaper_dirty_btn")
                    ) {
                        Text("براز 🧷", color = SoftTheme.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { onAddCareLog("SLEEP", 60, null, null, "قيلولة") },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("log_baby_sleep_btn")
                    ) {
                        Icon(Icons.Default.Bedtime, contentDescription = null, tint = SoftTheme.SleepPurple, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("نوم +1س", color = SoftTheme.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                // صف مخصص للكميات والمدد والوجبات
                OutlinedButton(
                    onClick = { customDialogType = CustomBabyCareType.FORMULA },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("open_custom_baby_care_btn")
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, tint = SoftTheme.EmeraldPrimary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("إدخال مخصص (ببرونة / نوم / وجبة)", color = SoftTheme.EmeraldPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // --- 3) مراحل تطور الطفل (Milestones) - قابلة للطي ---
        val milestones = remember {
            listOf(
                "أول ابتسامة حقيقية (حوالي شهرين)" to "😊",
                "تثبيت الرأس عند الاستلقاء على البطن (3–4 شهور)" to "💪",
                "التقلب من البطن للظهر (4–6 شهور)" to "🔄",
                "الجلوس بمساعدة ثم بدون مساعدة (6–8 شهور)" to "🪑",
                "ظهور أول سِنّة وبداية التسنين (6–9 شهور)" to "🦷",
                "الزحف أو الحبو (8–10 شهور)" to "🐾",
                "نطق أول كلمة (ماما / بابا) والوقوف (11–12 شهر)" to "🗣️",
                "أول خطوات مستقلة (12–15 شهر)" to "👣"
            )
        }
        val achievedCount = remember(dailyLogs, milestones) {
            milestones.count { (title, _) -> dailyLogs.any { it.careType == "MILESTONE" && it.notes == title } }
        }
        var milestonesExpanded by remember { mutableStateOf(false) }

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = SoftTheme.CardBg),
            border = BorderStroke(1.dp, SoftTheme.CardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { milestonesExpanded = !milestonesExpanded }
                        .testTag("milestones_expand_header"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "معالم تطور ${baby.name}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = SoftTheme.TextPrimary
                        )
                        Text(
                            text = "تم توثيق $achievedCount من ${milestones.size} معلم",
                            fontSize = 11.sp,
                            color = SoftTheme.EmeraldPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Icon(
                        imageVector = if (milestonesExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = if (milestonesExpanded) "طي المعالم" else "عرض المعالم",
                        tint = SoftTheme.TextSecondaryMuted
                    )
                }

                AnimatedVisibility(visible = milestonesExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        milestones.forEach { (title, emoji) ->
                            val existing = dailyLogs.firstOrNull { it.careType == "MILESTONE" && it.notes == title }
                            val isDone = existing != null
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isDone) SoftTheme.MintAccent else SoftTheme.CanvasBg,
                                border = BorderStroke(1.dp, if (isDone) SoftTheme.EmeraldPrimary.copy(alpha = 0.35f) else SoftTheme.CardBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable {
                                        if (existing != null) {
                                            onDeleteCareLog(existing)
                                        } else {
                                            onAddCareLog("MILESTONE", null, null, null, title)
                                        }
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isDone) Icons.Default.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = if (isDone) SoftTheme.EmeraldPrimary else SoftTheme.TextSecondaryMuted,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(emoji, fontSize = 16.sp)
                                    Text(
                                        text = title,
                                        fontSize = 12.sp,
                                        fontWeight = if (isDone) FontWeight.Bold else FontWeight.Medium,
                                        color = SoftTheme.TextPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // --- أحدث السجلات اليومية ---
        val recentRoutine = remember(todayLogs) {
            todayLogs.filter { it.careType != "MILESTONE" }.take(8)
        }
        if (recentRoutine.isNotEmpty()) {
            Text(
                text = "سجل اليوم (${recentRoutine.size})",
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = SoftTheme.TextPrimary
            )
            recentRoutine.forEach { log ->
                val label = when (log.careType) {
                    "FEED_BREAST" -> "رضاعة طبيعية (${log.side ?: ""} • ${log.durationMinutes ?: 15} د)"
                    "FEED_FORMULA" -> "رضعة صناعية (${log.amountMl ?: 90} مل)"
                    "FEED_SOLID" -> "وجبة طعام (${log.notes ?: "وجبة تكميلية"} 🥣)"
                    "DIAPER_WET" -> "تغيير حفاض (مبلل 💧)"
                    "DIAPER_DIRTY" -> "تغيير حفاض (براز 🧷)"
                    "SLEEP" -> "نوم (${log.durationMinutes ?: 60} دقيقة 🌙)"
                    else -> log.notes ?: log.careType
                }
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = SoftTheme.CardBg),
                    border = BorderStroke(1.dp, SoftTheme.CardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = label, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = SoftTheme.TextPrimary)
                            Text(
                                text = timeFormat.format(Date(log.timestamp)),
                                fontSize = 11.sp,
                                color = SoftTheme.TextSecondaryMuted
                            )
                        }
                        IconButton(onClick = { onDeleteCareLog(log) }) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "حذف السجل",
                                tint = SoftTheme.RedDanger.copy(alpha = 0.75f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    customDialogType?.let { initialType ->
        CustomBabyCareDialog(
            initialType = initialType,
            onDismiss = { customDialogType = null },
            onSave = { careType, duration, amount, notes ->
                onAddCareLog(careType, duration, amount, null, notes)
                customDialogType = null
            }
        )
    }
}

@Composable
private fun DailyStatPill(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = color.copy(alpha = 0.12f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.3f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(text = value, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = color)
            Text(text = label, fontSize = 10.sp, color = SoftTheme.TextSecondaryMuted)
        }
    }
}
