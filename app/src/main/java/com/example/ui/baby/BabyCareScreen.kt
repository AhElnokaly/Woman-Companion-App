package com.example.ui.baby

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Vaccines
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import com.example.data.BabyCareEngine
import com.example.data.BabyProfileEntity
import com.example.data.ComputedBabyVaccine
import com.example.ui.SoftTheme
import com.example.ui.components.BabyCareSkeletonLoader
import com.example.ui.components.StaggeredSection
import com.example.ui.formatGregorianDate
import com.example.viewmodel.WomanCompanionViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun BabyCareScreen(
    viewModel: WomanCompanionViewModel
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val babyProfiles by viewModel.allBabyProfilesState.collectAsStateWithLifecycle()
    val isBabyDataLoaded by viewModel.isBabyDataLoaded.collectAsStateWithLifecycle()
    val activeBabyFromDb by viewModel.activeBabyProfileState.collectAsStateWithLifecycle()
    val activeBaby = activeBabyFromDb ?: babyProfiles.firstOrNull()
    val allVaccinations by viewModel.allBabyVaccinationsState.collectAsStateWithLifecycle()
    val allGrowthLogs by viewModel.allBabyGrowthLogsState.collectAsStateWithLifecycle()
    val allDailyCareLogs by viewModel.allBabyDailyCareLogsState.collectAsStateWithLifecycle()
    val weatherState by viewModel.weatherState.collectAsStateWithLifecycle()
    val pregState by viewModel.pregnancyState.collectAsStateWithLifecycle()
    val todayStartMillis by viewModel.todayStartMillisState.collectAsStateWithLifecycle()
    val timerState by viewModel.breastfeedingTimerState.collectAsStateWithLifecycle()

    val selectedInnerTab by viewModel.selectedBabyInnerTab.collectAsStateWithLifecycle() // 0: التطعيمات, 1: النمو, 2: الروتين واللبس, 3: الأكل 6+
    var showAddBabyDialog by remember { mutableStateOf(false) }
    var editingBaby by remember { mutableStateOf<BabyProfileEntity?>(null) }
    var selectedVaccineForDialog by remember { mutableStateOf<ComputedBabyVaccine?>(null) }
    var showAddGrowthDialog by remember { mutableStateOf(false) }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("baby_care_screen"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
            if (!isBabyDataLoaded) {
                item {
                    BabyCareSkeletonLoader()
                }
            } else if (activeBaby == null) {
                item {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = SoftTheme.CardBg),
                        border = BorderStroke(1.dp, SoftTheme.EmeraldPrimary.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(68.dp)
                                    .clip(CircleShape)
                                    .background(SoftTheme.MintAccent),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ChildCare,
                                    contentDescription = "ملف الطفل",
                                    tint = SoftTheme.EmeraldPrimary,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                            Text(
                                text = "أهلاً بمولودكِ الجديد 👶🌸",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = SoftTheme.TextPrimary,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "أضيفي اسم طفلكِ وتاريخ ميلاده لنجهّز لكِ دفتر التطعيمات المصري كاملاً بالمواعيد، متابعة النمو، ونصائح اللبس حسب الطقس.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SoftTheme.TextSecondaryMuted,
                                textAlign = TextAlign.Center,
                                lineHeight = 20.sp
                            )
                            Button(
                                onClick = { showAddBabyDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = SoftTheme.EmeraldPrimary),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("empty_add_baby_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, tint = Color.White)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("إضافة بيانات طفلي الآن", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else {
                val babyVax = allVaccinations.filter { it.babyId == activeBaby.id }
                val babyGrowth = allGrowthLogs.filter { it.babyId == activeBaby.id }
                val babyDaily = allDailyCareLogs.filter { it.babyId == activeBaby.id }
                val ageInfo = BabyCareEngine.calculateBabyAge(activeBaby.birthDateMillis)
                val clothingAdvice = BabyCareEngine.getMomAndBabyClothingAdvice(weatherState, ageInfo.completedMonths)

                // --- اختيار الطفل إذا كان هناك أكثر من طفل + إضافة طفل ---
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(babyProfiles, key = { it.id }) { profile ->
                            val isSelected = profile.id == activeBaby.id
                            FilterChip(
                                selected = isSelected,
                                onClick = { viewModel.setActiveBaby(profile.id) },
                                label = {
                                    Text(
                                        text = "${if (profile.gender == "بنت") "👧" else "👶"} ${profile.name}",
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                modifier = Modifier.heightIn(min = 48.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SoftTheme.EmeraldPrimary,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                        item {
                            AssistChip(
                                onClick = { showAddBabyDialog = true },
                                label = { Text("+ طفل جديد", fontWeight = FontWeight.SemiBold) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("add_another_baby_chip")
                            )
                        }
                    }
                }

                // --- كارت الهوية العمرية للطفل ---
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = SoftTheme.CardBg),
                        border = BorderStroke(1.dp, SoftTheme.CardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(SoftTheme.SoftPink.copy(alpha = 0.14f), SoftTheme.CardBg)
                                    )
                                )
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(SoftTheme.EmeraldPrimary.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ChildCare,
                                    contentDescription = null,
                                    tint = SoftTheme.EmeraldPrimary,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = activeBaby.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = SoftTheme.TextPrimary
                                )
                                Text(
                                    text = "العمر: ${ageInfo.displayAr} • ${activeBaby.gender}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SoftTheme.EmeraldPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "تاريخ الميلاد: ${formatGregorianDate(activeBaby.birthDateMillis)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SoftTheme.TextSecondaryMuted
                                )
                            }
                            IconButton(
                                onClick = { editingBaby = activeBaby },
                                modifier = Modifier.testTag("edit_baby_profile_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "تعديل بيانات الطفل",
                                    tint = SoftTheme.EmeraldPrimary
                                )
                            }
                        }
                    }
                }

                // --- شريط مصغر مستمر لمؤقت الرضاعة النشط ---
                if (timerState.isRunning && selectedInnerTab != 2) {
                    item {
                        var bannerSeconds by remember(timerState.startTimeMillis) {
                            mutableIntStateOf(((System.currentTimeMillis() - timerState.startTimeMillis) / 1000L).toInt().coerceAtLeast(0))
                        }
                        LaunchedEffect(timerState.isRunning, timerState.startTimeMillis) {
                            while (timerState.isRunning && timerState.startTimeMillis > 0L) {
                                bannerSeconds = ((System.currentTimeMillis() - timerState.startTimeMillis) / 1000L).toInt().coerceAtLeast(0)
                                delay(1000L)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = SoftTheme.WomenPinkBgColor,
                            border = BorderStroke(1.dp, SoftTheme.SoftPink.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.setBabyInnerTab(2) }
                                .testTag("persistent_timer_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Timer, contentDescription = null, tint = SoftTheme.SoftPink, modifier = Modifier.size(20.dp))
                                    Text(
                                        text = "مؤقت الرضاعة (${timerState.side}): ${String.format(Locale.US, "%02d:%02d", bannerSeconds / 60, bannerSeconds % 60)}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = SoftTheme.TextPrimary
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        val savedMins = viewModel.stopAndSaveBreastfeedingTimer(activeBaby.id)
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar("تم حفظ رضعة (${timerState.side} • $savedMins دقيقة)")
                                        }
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("إيقاف وحفظ", fontWeight = FontWeight.Bold, color = SoftTheme.EmeraldPrimary, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }

                // --- شريط سريع للطقس ولبس الطفل اليوم ---
                if (selectedInnerTab != 2) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = SoftTheme.WaterBg,
                            border = BorderStroke(1.dp, SoftTheme.WaterBlue.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.setBabyInnerTab(2) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Default.WbSunny, contentDescription = null, tint = SoftTheme.WaterBlue, modifier = Modifier.size(20.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "لبس اليوم (${clothingAdvice.tempDisplay}): ${clothingAdvice.babyLayersSummary}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = SoftTheme.TextPrimary
                                    )
                                    Text(
                                        text = "اضغطي لعرض تفاصيل لبسكِ ولبس ${activeBaby.name} حسب الجو",
                                        fontSize = 11.sp,
                                        color = SoftTheme.WaterBlue
                                    )
                                }
                            }
                        }
                    }
                }

                // --- التابات الداخلية الـ 4 (قابلة للتمرير الأفقي وبأيقونات واضحة) ---
                item {
                    val innerTabs = listOf(
                        "التطعيمات" to Icons.Default.Vaccines,
                        "النمو" to Icons.AutoMirrored.Filled.ShowChart,
                        "الروتين واللبس" to Icons.Default.Checkroom,
                        "الأكل 6+" to Icons.Default.Restaurant
                    )
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(SoftTheme.CardBg)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(innerTabs.indices.toList()) { idx ->
                            val (label, tabIcon) = innerTabs[idx]
                            val selected = selectedInnerTab == idx
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) SoftTheme.EmeraldPrimary else Color.Transparent,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { viewModel.setBabyInnerTab(idx) }
                                    .testTag("baby_inner_tab_$idx")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = tabIcon,
                                        contentDescription = null,
                                        tint = if (selected) Color.White else SoftTheme.EmeraldPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = label,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) Color.White else SoftTheme.TextPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // --- محتوى التاب المختار مع انتقال سلس ---
                item {
                    StaggeredSection(delayMillis = 40) {
                    AnimatedContent(
                        targetState = selectedInnerTab,
                        transitionSpec = {
                            val dir = if (targetState > initialState) -1 else 1
                            (fadeIn(tween(200)) + slideInHorizontally(tween(220)) { dir * it / 8 }) togetherWith
                                (fadeOut(tween(150)) + slideOutHorizontally(tween(180)) { -dir * it / 8 })
                        },
                        label = "baby_inner_tab_transition"
                    ) { currentInnerTab ->
                    when (currentInnerTab) {
                        0 -> BabyVaccinationsTab(
                            baby = activeBaby,
                            records = babyVax,
                            onQuickToggleTaken = { item ->
                                val prevRecord = item.record
                                val newTaken = item.status != com.example.data.VaccineStatus.TAKEN
                                viewModel.saveBabyVaccinationStatus(
                                    babyId = activeBaby.id,
                                    vaccineCode = item.def.code,
                                    isTaken = newTaken,
                                    takenDateMillis = if (newTaken) System.currentTimeMillis() else null,
                                    healthUnitName = prevRecord?.healthUnitName,
                                    sideEffectsNotes = prevRecord?.sideEffectsNotes,
                                    reminderEnabled = prevRecord?.reminderEnabled ?: true
                                )
                                coroutineScope.launch {
                                    snackbarHostState.currentSnackbarData?.dismiss()
                                    val result = snackbarHostState.showSnackbar(
                                        message = if (newTaken) "تم تسجيل تطعيم ${item.def.titleAr}" else "تم إلغاء تسجيل ${item.def.titleAr}",
                                        actionLabel = "تراجع",
                                        duration = SnackbarDuration.Short
                                    )
                                    if (result == SnackbarResult.ActionPerformed) {
                                        viewModel.saveBabyVaccinationStatus(
                                            babyId = activeBaby.id,
                                            vaccineCode = item.def.code,
                                            isTaken = prevRecord?.isTaken ?: false,
                                            takenDateMillis = prevRecord?.takenDateMillis,
                                            healthUnitName = prevRecord?.healthUnitName,
                                            sideEffectsNotes = prevRecord?.sideEffectsNotes,
                                            reminderEnabled = prevRecord?.reminderEnabled ?: true
                                        )
                                    }
                                }
                            },
                            onOpenDetailDialog = { item ->
                                selectedVaccineForDialog = item
                            }
                        )
                        1 -> BabyGrowthTab(
                            baby = activeBaby,
                            growthLogs = babyGrowth,
                            vaccinations = babyVax,
                            onAddMeasurementClick = { showAddGrowthDialog = true },
                            onDeleteMeasurement = { deletedLog ->
                                viewModel.deleteBabyGrowthLog(deletedLog)
                                coroutineScope.launch {
                                    snackbarHostState.currentSnackbarData?.dismiss()
                                    val result = snackbarHostState.showSnackbar(
                                        message = "تم حذف قياس النمو",
                                        actionLabel = "تراجع",
                                        duration = SnackbarDuration.Short
                                    )
                                    if (result == SnackbarResult.ActionPerformed) {
                                        viewModel.restoreBabyGrowthLog(deletedLog)
                                    }
                                }
                            }
                        )
                        2 -> BabyDailyAndClothingTab(
                            baby = activeBaby,
                            weatherInfo = weatherState,
                            dailyLogs = babyDaily,
                            todayStartMillis = todayStartMillis,
                            timerState = timerState,
                            onStartTimer = { side -> viewModel.startBreastfeedingTimer(side) },
                            onChangeTimerSide = { side -> viewModel.setBreastfeedingTimerSide(side) },
                            onStopAndSaveTimer = {
                                val savedMins = viewModel.stopAndSaveBreastfeedingTimer(activeBaby.id)
                                coroutineScope.launch {
                                    snackbarHostState.currentSnackbarData?.dismiss()
                                    snackbarHostState.showSnackbar("تم حفظ رضعة طبيعية ($savedMins دقيقة)")
                                }
                            },
                            onCancelTimer = { viewModel.cancelBreastfeedingTimer() },
                            onAddCareLog = { type, duration, amount, side, notes ->
                                viewModel.addBabyDailyCareLog(
                                    babyId = activeBaby.id,
                                    careType = type,
                                    durationMinutes = duration,
                                    amountMl = amount,
                                    side = side,
                                    notes = notes
                                )
                                Toast.makeText(context, "تم التسجيل في روتين ${activeBaby.name}", Toast.LENGTH_SHORT).show()
                            },
                            onDeleteCareLog = { deletedCare ->
                                viewModel.deleteBabyDailyCareLog(deletedCare)
                                coroutineScope.launch {
                                    snackbarHostState.currentSnackbarData?.dismiss()
                                    val result = snackbarHostState.showSnackbar(
                                        message = "تم حذف السجل من الروتين",
                                        actionLabel = "تراجع",
                                        duration = SnackbarDuration.Short
                                    )
                                    if (result == SnackbarResult.ActionPerformed) {
                                        viewModel.restoreBabyDailyCareLog(deletedCare)
                                    }
                                }
                            }
                        )
                        3 -> BabyFeedingGuideTab(
                            baby = activeBaby,
                            dailyLogs = babyDaily,
                            todayStartMillis = todayStartMillis,
                            onLogSolidMeal = { mealTitle ->
                                viewModel.addBabyDailyCareLog(
                                    babyId = activeBaby.id,
                                    careType = "FEED_SOLID",
                                    durationMinutes = null,
                                    amountMl = null,
                                    side = null,
                                    notes = mealTitle
                                )
                                coroutineScope.launch {
                                    snackbarHostState.currentSnackbarData?.dismiss()
                                    snackbarHostState.showSnackbar("تم تسجيل وجبة: $mealTitle")
                                }
                            }
                        )
                    }
                    }
                    }
                }
            }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 96.dp)
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = SoftTheme.CardSlate,
                    contentColor = SoftTheme.TextWhite,
                    actionColor = SoftTheme.EmeraldPrimary,
                    shape = RoundedCornerShape(14.dp)
                )
            }
        }
    }

    // --- Dialog: إضافة أو تعديل طفل ---
    if (showAddBabyDialog || editingBaby != null) {
        val target = editingBaby
        AddOrEditBabyDialog(
            initialBaby = target,
            defaultBabyName = pregState?.babyName ?: "",
            defaultGender = pregState?.babyGender ?: "غير محدد",
            onDismiss = {
                showAddBabyDialog = false
                editingBaby = null
            },
            onDelete = target?.let { babyToDelete ->
                {
                    viewModel.deleteBabyProfile(babyToDelete)
                    showAddBabyDialog = false
                    editingBaby = null
                    Toast.makeText(context, "تم حذف ملف ${babyToDelete.name}", Toast.LENGTH_SHORT).show()
                }
            },
            onSave = { name, gender, birthDate, weight, length, head, deliveryMethod ->
                viewModel.saveBabyProfile(
                    name = name,
                    gender = gender,
                    birthDateMillis = birthDate,
                    birthWeightKg = weight,
                    birthLengthCm = length,
                    birthHeadCm = head,
                    deliveryMethod = deliveryMethod,
                    existingId = target?.id
                )
                showAddBabyDialog = false
                editingBaby = null
                Toast.makeText(context, "تم حفظ ملف $name وتحديث جدول التطعيمات 👶💉", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // --- Dialog: تسجيل تفاصيل التطعيم ---
    val vaccineDialogItem = selectedVaccineForDialog
    val currentBaby = activeBaby
    if (vaccineDialogItem != null && currentBaby != null) {
        RecordVaccineDialog(
            item = vaccineDialogItem,
            onDismiss = { selectedVaccineForDialog = null },
            onSave = { isTaken, takenDate, healthUnit, notes, reminderEnabled ->
                viewModel.saveBabyVaccinationStatus(
                    babyId = currentBaby.id,
                    vaccineCode = vaccineDialogItem.def.code,
                    isTaken = isTaken,
                    takenDateMillis = takenDate,
                    healthUnitName = healthUnit,
                    sideEffectsNotes = notes,
                    reminderEnabled = reminderEnabled
                )
                selectedVaccineForDialog = null
                Toast.makeText(context, "تم تحديث سجل التطعيم ✅", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // --- Dialog: إضافة قياس نمو ---
    if (showAddGrowthDialog && currentBaby != null) {
        AddBabyGrowthDialog(
            onDismiss = { showAddGrowthDialog = false },
            onSave = { dateMillis, weight, length, head, notes ->
                viewModel.addBabyGrowthLog(
                    babyId = currentBaby.id,
                    dateMillis = dateMillis,
                    weightKg = weight,
                    lengthCm = length,
                    headCm = head,
                    notes = notes
                )
                showAddGrowthDialog = false
                Toast.makeText(context, "تم حفظ قياسات النمو 📏✨", Toast.LENGTH_SHORT).show()
            }
        )
    }
}
