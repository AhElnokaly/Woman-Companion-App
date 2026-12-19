package com.example.ui.companion

import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.BabyCareEngine
import com.example.data.VaccineStatus
import com.example.ui.SoftTheme
import com.example.viewmodel.WomanCompanionViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ==========================================
// 4. بانر ونافذة التحديثات والتنبيهات الذكية (Updates Banner & Smart Notifications)
// ==========================================
@Composable
fun NewFeaturesUpdatesBanner(
    viewModel: WomanCompanionViewModel,
    onNavigateToTab: (Int) -> Unit
) {
    val isDismissed by viewModel.isUpdatesBannerDismissed.collectAsState()

    if (isDismissed) return

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(),
        colors = CardDefaults.cardColors(containerColor = SoftTheme.CardSlate),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, SoftTheme.SoftPink.copy(alpha = 0.25f))
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("🚀", fontSize = 24.sp)
                    Column {
                        Text(
                            text = "التحديثات والميزات الذكية الجديدة 🌟",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = SoftTheme.SoftPink
                        )
                        Text(
                            text = "اكتشفي ميزات صديقتكِ جوري المحدثة لراحتكِ",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftTheme.SoftGray
                        )
                    }
                }
                IconButton(
                    onClick = { viewModel.dismissUpdatesBanner() }
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "إغلاق التنبيه",
                        tint = SoftTheme.SoftGray,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                NewFeatureItemRow(
                    emoji = "🍓",
                    title = "سجل الوحم والاشتهاء ومشاركة جوري",
                    description = "تتبعي رغباتكِ اليومية والوحم، واحصلي على تحليل طبي دافئ، وشاركي مشاعركِ اللطيفة كرسالة جاهزة لزوجكِ! 🥰🍉",
                    onOpen = {
                        viewModel.setActiveSubScreen("craving")
                        onNavigateToTab(4)
                    }
                )

                HorizontalDivider(color = SoftTheme.DeepSlate.copy(alpha = 0.5f), thickness = 0.5.dp)

                NewFeatureItemRow(
                    emoji = "💤",
                    title = "محلل ومراقب النوم الذكي والأرق",
                    description = "سجلي ساعات نومكِ وجودته، ودعي جوري تحلل لكِ عادات نومكِ وتقدم لكِ نصائح ذهبية لنوم هانئ ومريح. 🌙💤",
                    onOpen = {
                        viewModel.setActiveSubScreen("sleep_analyzer")
                        onNavigateToTab(4)
                    }
                )

                HorizontalDivider(color = SoftTheme.DeepSlate.copy(alpha = 0.5f), thickness = 0.5.dp)

                NewFeatureItemRow(
                    emoji = "🔗",
                    title = "رابط الرفيق ومشاركة الشريك",
                    description = "أشركي زوجكِ أو عائلتكِ في رحلتكِ واستقبلي رسائل الدعم والاهتمام بخصوصية تامة داخل التطبيق. ❤️✨",
                    onOpen = {
                        viewModel.setActiveSubScreen("partner_sync")
                        onNavigateToTab(4)
                    }
                )

                HorizontalDivider(color = SoftTheme.DeepSlate.copy(alpha = 0.5f), thickness = 0.5.dp)

                NewFeatureItemRow(
                    emoji = "📦",
                    title = "الصيدلية المنزلية المتقدمة وتتبع الأدوية",
                    description = "سجلي علب أدويتكِ وصلاحيتها ومخزونها المتبقي لتنبيهكِ قبل النفاد ولتجنب استخدام أدوية منتهية الصلاحية. 💊📦",
                    onOpen = {
                        viewModel.setActiveSubScreen("home_pharmacy")
                        onNavigateToTab(4)
                    }
                )

                HorizontalDivider(color = SoftTheme.DeepSlate.copy(alpha = 0.5f), thickness = 0.5.dp)

                NewFeatureItemRow(
                    emoji = "🧘‍♀️",
                    title = "تمارين لياقة المرأة الحامل والنفاس",
                    description = "تمارين رياضية آمنة مخصصة لثلث حملكِ أو فترة النفاس مع مؤقت ذكي لمساعدتكِ على أداء الحركة بنشاط وصحة. 🧘‍♀️💪",
                    onOpen = {
                        viewModel.setActiveSubScreen("fitness")
                        onNavigateToTab(4)
                    }
                )
            }
        }
    }
}

@Composable
fun NewFeatureItemRow(
    emoji: String,
    title: String,
    description: String,
    onOpen: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = SoftTheme.DeepSlate.copy(alpha = 0.25f)),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, SoftTheme.SoftPink.copy(alpha = 0.12f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = SoftTheme.TextWhite
                    ),
                    textAlign = TextAlign.Right,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = SoftTheme.SoftGray,
                        lineHeight = 16.sp
                    ),
                    textAlign = TextAlign.Right,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onOpen,
                    colors = ButtonDefaults.buttonColors(containerColor = SoftTheme.MintTeal.copy(alpha = 0.18f)),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        text = "جربي الأداة الآن ⚡",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = SoftTheme.MintTeal,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(SoftTheme.SoftPink.copy(alpha = 0.12f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(emoji, fontSize = 22.sp)
            }
        }
    }
}

data class SmartAlertItem(
    val emoji: String,
    val title: String,
    val description: String,
    val actionText: String,
    val isUrgent: Boolean = false,
    val action: () -> Int
)

@Composable
fun SmartAlertCard(
    item: SmartAlertItem,
    onNavigate: (Int) -> Unit
) {
    val borderColor = if (item.isUrgent) SoftTheme.RedDanger.copy(alpha = 0.45f) else SoftTheme.SoftPink.copy(alpha = 0.15f)
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = SoftTheme.DeepSlate.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = if (item.isUrgent) SoftTheme.RedDanger else SoftTheme.SoftPink
                        ),
                        textAlign = TextAlign.Right,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = item.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftTheme.TextWhite.copy(alpha = 0.9f),
                        lineHeight = 16.sp,
                        textAlign = TextAlign.Right,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .background(
                            (if (item.isUrgent) SoftTheme.RedDanger else SoftTheme.SoftPink).copy(alpha = 0.15f),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(item.emoji, fontSize = 22.sp)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = { onNavigate(item.action()) },
                colors = ButtonDefaults.buttonColors(containerColor = SoftTheme.MintTeal.copy(alpha = 0.2f)),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .align(Alignment.Start)
                    .heightIn(min = 48.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = item.actionText,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = SoftTheme.MintTeal
                        )
                    )
                    Text("⚡", fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
fun JouriNotificationsDialog(
    viewModel: WomanCompanionViewModel,
    onDismiss: () -> Unit,
    onNavigateToTab: (Int) -> Unit
) {
    val context = LocalContext.current
    val pregnancyState by viewModel.pregnancyState.collectAsStateWithLifecycle()
    val activeBabyProfile by viewModel.activeBabyProfileState.collectAsStateWithLifecycle()
    val allBabyProfiles by viewModel.allBabyProfilesState.collectAsStateWithLifecycle()
    val allBabyVaccinations by viewModel.allBabyVaccinationsState.collectAsStateWithLifecycle()
    val activeMedications by viewModel.activeMedicationsState.collectAsStateWithLifecycle()
    val appointments by viewModel.appointmentsState.collectAsStateWithLifecycle()
    val todayWater by viewModel.todayWaterLogState.collectAsStateWithLifecycle()
    val waterTarget = viewModel.getWaterTarget()

    val progression = viewModel.getPregnancyProgression()
    val cycleInfo = viewModel.getCurrentCyclePhase()

    val alerts = remember(
        pregnancyState,
        progression,
        cycleInfo,
        activeBabyProfile,
        allBabyProfiles,
        allBabyVaccinations,
        activeMedications,
        appointments,
        todayWater,
        waterTarget
    ) {
        val list = mutableListOf<SmartAlertItem>()
        val now = System.currentTimeMillis()
        val preg = pregnancyState
        val displayName = preg?.nickname?.takeIf { it.isNotBlank() }
            ?: preg?.motherName?.takeIf { it.isNotBlank() }
            ?: "عزيزتي"

        // 1. Live Baby Compulsory Vaccines Due/Overdue
        val targetBaby = activeBabyProfile ?: allBabyProfiles.firstOrNull()
        if (targetBaby != null) {
            val records = allBabyVaccinations.filter { it.babyId == targetBaby.id }
            val dueVaccines = BabyCareEngine.computeScheduleForBaby(targetBaby.birthDateMillis, records)
                .filter {
                    it.def.isCompulsory && (it.status == VaccineStatus.OVERDUE || it.status == VaccineStatus.DUE_NOW)
                }
            if (dueVaccines.isNotEmpty()) {
                val names = dueVaccines.take(2).joinToString("، ") { it.def.titleAr }
                val hasOverdue = dueVaccines.any { it.status == VaccineStatus.OVERDUE }
                list.add(
                    SmartAlertItem(
                        emoji = "💉",
                        title = if (hasOverdue) {
                            "تطعيم متأخر لـ ${targetBaby.name} (${dueVaccines.size})"
                        } else {
                            "تطعيم مستحق الآن لـ ${targetBaby.name} (${dueVaccines.size})"
                        },
                        description = "التطعيمات المطلوبة: $names. تابعي دفتر التطعيمات المصري في الوحدة الصحية.",
                        actionText = "فتح دفتر التطعيمات 💉",
                        isUrgent = hasOverdue,
                        action = {
                            viewModel.setBabyInnerTab(0)
                            5
                        }
                    )
                )
            }
        }

        // 2. Live Upcoming Appointments (within 48 hours)
        val fortyEightHours = 48L * 3600 * 1000L
        val upcomingAppts = appointments
            .filter { !it.completed && (it.dateTime - now) in 0..fortyEightHours }
            .sortedBy { it.dateTime }
        upcomingAppts.take(2).forEach { appt ->
            val fmt = SimpleDateFormat("EEEE hh:mm a", Locale.forLanguageTag("ar"))
            val docPart = appt.doctorName?.takeIf { it.isNotBlank() }?.let { " مع د. $it" } ?: ""
            list.add(
                SmartAlertItem(
                    emoji = "🏥",
                    title = "موعد قريب: ${appt.title}",
                    description = "موعدكِ يوم ${fmt.format(Date(appt.dateTime))}$docPart. لا تنسي تحضير ملفكِ الطبي.",
                    actionText = "عرض المواعيد 🗓️",
                    isUrgent = (appt.dateTime - now) <= (4L * 3600 * 1000L),
                    action = {
                        viewModel.setActiveSubScreen("appointments")
                        4
                    }
                )
            )
        }

        // 3. Live Low Stock & Expiry Medications
        val sevenDaysMs = 7L * 24 * 3600 * 1000L
        val lowStockMeds = activeMedications.filter { it.remainingQuantity in 1..3 }
        if (lowStockMeds.isNotEmpty()) {
            val medNames = lowStockMeds.take(2).joinToString("، ") { "${it.name} (${it.remainingQuantity})" }
            list.add(
                SmartAlertItem(
                    emoji = "📦",
                    title = "تنبيه مخزون الأدوية (${lowStockMeds.size})",
                    description = "أوشكت كمية: $medNames على النفاد. يُنصح بإعادة التعبئة قريباً.",
                    actionText = "فتح الصيدلية المنزلية 💊",
                    isUrgent = lowStockMeds.any { it.remainingQuantity <= 1 },
                    action = {
                        viewModel.setActiveSubScreen("home_pharmacy")
                        4
                    }
                )
            )
        }

        val expiringMeds = activeMedications.filter { med ->
            med.expiryDate != null && (med.expiryDate - now) in 0..sevenDaysMs
        }
        if (expiringMeds.isNotEmpty()) {
            val names = expiringMeds.take(2).joinToString("، ") { it.name }
            list.add(
                SmartAlertItem(
                    emoji = "⏳",
                    title = "أدوية قريبة الانتهاء (${expiringMeds.size})",
                    description = "يرجى مراجعة تاريخ صلاحية: $names خلال هذا الأسبوع.",
                    actionText = "مراجعة الصلاحية 📦",
                    isUrgent = true,
                    action = {
                        viewModel.setActiveSubScreen("home_pharmacy")
                        4
                    }
                )
            )
        }

        // 4. Live Hydration Alert
        val currentWaterMl = todayWater?.amountMl ?: 0
        if (currentWaterMl < waterTarget) {
            list.add(
                SmartAlertItem(
                    emoji = "💧",
                    title = "الترطيب اليومي ($currentWaterMl / $waterTarget مل)",
                    description = "يا $displayName، متبقي ${waterTarget - currentWaterMl} مل لإتمام هدفكِ الصحي من المياه اليوم.",
                    actionText = "متابعة شرب الماء 🥤",
                    action = { 2 }
                )
            )
        }

        // 5. Core Maternal Health Guidance (Dynamic Name)
        if (preg != null) {
            if (preg.isPregnant) {
                list.add(
                    SmartAlertItem(
                        emoji = "👶🏻",
                        title = "متابعة الحمل - الأسبوع ${progression?.weeks ?: 12}",
                        description = "أنتِ الآن في الأسبوع ${progression?.weeks ?: 12} من الحمل يا $displayName. طفلكِ الآن بحجم ${progression?.comparisonName ?: "حبة تين كاملة"} ${progression?.comparisonIcon ?: "🫓"}.",
                        actionText = "تفاصيل تقدم الحمل ⚡",
                        action = { 0 }
                    )
                )
            } else {
                list.add(
                    SmartAlertItem(
                        emoji = "🩸",
                        title = "حالة دورتكِ الحالية: ${cycleInfo.phaseArabic}",
                        description = cycleInfo.description,
                        actionText = "سجل الدورة والخصوبة 📅",
                        action = { 1 }
                    )
                )
            }

            if (preg.hasHighBp) {
                list.add(
                    SmartAlertItem(
                        emoji = "🩺",
                        title = "مراقبة هامة: ضغط الدم المرتفع ⚠️",
                        description = "يا $displayName، سجلكِ يشير لضغط دم مرتفع. ننصحكِ بقياس الضغط، والابتعاد عن الأملاح مع الراحة التامة.",
                        actionText = "سجل الأعراض والضغط 🩺",
                        isUrgent = true,
                        action = { 3 }
                    )
                )
            }

            if (preg.hasLowBp) {
                list.add(
                    SmartAlertItem(
                        emoji = "🥤",
                        title = "تنبيه صحي: ضغط دم منخفض",
                        description = "يا $displayName، احرصي على شرب كميات كافية من المياه والنهوض تدريجياً لتفادي الدوار.",
                        actionText = "سجل الأعراض 🩺",
                        action = { 3 }
                    )
                )
            }

            if (preg.hasDiabetes) {
                list.add(
                    SmartAlertItem(
                        emoji = "🍏",
                        title = "تنبيه طبي: السكري الذكي 📈",
                        description = "تذكري قياس السكر بعد الوجبات بساعتين وتجنب السكريات البسيطة واستبدالها بألياف صحية.",
                        actionText = "روتين الغذاء والتغذية 🥑",
                        action = { 2 }
                    )
                )
            }
        }

        list
    }

    val urgentOrLiveCount = remember(alerts) {
        alerts.count { it.isUrgent }
    }

    var selectedTab by remember { mutableStateOf(if (urgentOrLiveCount > 0) 1 else 0) }

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.75f))
                .clickable { onDismiss() }
                .padding(horizontal = 16.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.92f)
                    .clickable(enabled = false) {},
                colors = CardDefaults.cardColors(containerColor = SoftTheme.CardSlate),
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(1.dp, SoftTheme.SoftPink.copy(alpha = 0.3f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp)
                ) {
                    // Header Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .background(SoftTheme.DeepSlate.copy(alpha = 0.5f), CircleShape)
                                .testTag("close_notifications_dialog_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "إغلاق التنبيهات",
                                tint = SoftTheme.SoftPink,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Text(
                            text = "مركز التنبيهات الذكي من جوري 🔔",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = SoftTheme.SoftPink
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Tab Selector Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SoftTheme.DeepSlate.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selectedTab == 0) SoftTheme.SoftPink else Color.Transparent)
                                .clickable { selectedTab = 0 }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "ميزات جوري 🌟",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = if (selectedTab == 0) Color.White else SoftTheme.SoftGray
                                )
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selectedTab == 1) SoftTheme.SoftPink else Color.Transparent)
                                .clickable { selectedTab = 1 }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "تنبيهاتكِ (${alerts.size}) 🔔",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = if (selectedTab == 1) Color.White else SoftTheme.SoftGray
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Content Scrollable Area
                    Box(modifier = Modifier.weight(1f)) {
                        if (selectedTab == 0) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                NewFeatureItemRow(
                                    emoji = "🍓",
                                    title = "سجل الوحم والاشتهاء ومشاركة جوري",
                                    description = "تتبعي رغباتكِ اليومية والوحم، واحصلي على تحليل طبي دافئ، وشاركي مشاعركِ اللطيفة كرسالة جاهزة لزوجكِ! 🥰🍉",
                                    onOpen = {
                                        viewModel.setActiveSubScreen("craving")
                                        onNavigateToTab(4)
                                        onDismiss()
                                    }
                                )

                                HorizontalDivider(color = SoftTheme.DeepSlate.copy(alpha = 0.5f), thickness = 0.5.dp)

                                NewFeatureItemRow(
                                    emoji = "💤",
                                    title = "محلل ومراقب النوم الذكي والأرق",
                                    description = "سجلي ساعات نومكِ وجودته، ودعي جوري تحلل لكِ عادات نومكِ وتقدم لكِ نصائح ذهبية لنوم هانئ ومريح. 🌙💤",
                                    onOpen = {
                                        viewModel.setActiveSubScreen("sleep_analyzer")
                                        onNavigateToTab(4)
                                        onDismiss()
                                    }
                                )

                                HorizontalDivider(color = SoftTheme.DeepSlate.copy(alpha = 0.5f), thickness = 0.5.dp)

                                NewFeatureItemRow(
                                    emoji = "🔗",
                                    title = "رابط الرفيق ومشاركة الشريك",
                                    description = "أشركي زوجكِ أو عائلتكِ في رحلتكِ واستقبلي رسائل الدعم والاهتمام بخصوصية تامة داخل التطبيق. ❤️✨",
                                    onOpen = {
                                        viewModel.setActiveSubScreen("partner_sync")
                                        onNavigateToTab(4)
                                        onDismiss()
                                    }
                                )

                                HorizontalDivider(color = SoftTheme.DeepSlate.copy(alpha = 0.5f), thickness = 0.5.dp)

                                NewFeatureItemRow(
                                    emoji = "📦",
                                    title = "الصيدلية المنزلية المتقدمة وتتبع الأدوية",
                                    description = "سجلي علب أدويتكِ وصلاحيتها ومخزونها المتبقي لتنبيهكِ قبل النفاد ولتجنب استخدام أدوية منتهية الصلاحية. 💊📦",
                                    onOpen = {
                                        viewModel.setActiveSubScreen("home_pharmacy")
                                        onNavigateToTab(4)
                                        onDismiss()
                                    }
                                )

                                HorizontalDivider(color = SoftTheme.DeepSlate.copy(alpha = 0.5f), thickness = 0.5.dp)

                                NewFeatureItemRow(
                                    emoji = "🧘‍♀️",
                                    title = "تمارين لياقة المرأة الحامل والنفاس",
                                    description = "تمارين رياضية آمنة مخصصة لثلث حملكِ أو فترة النفاس مع مؤقت ذكي لمساعدتكِ على أداء الحركة بنشاط وصحة. 🧘‍♀️💪",
                                    onOpen = {
                                        viewModel.setActiveSubScreen("fitness")
                                        onNavigateToTab(4)
                                        onDismiss()
                                    }
                                )

                                HorizontalDivider(color = SoftTheme.DeepSlate.copy(alpha = 0.5f), thickness = 0.5.dp)

                                NewFeatureItemRow(
                                    emoji = "👜",
                                    title = "قائمة حقيبة الولادة الذكية",
                                    description = "قائمة تفاعلية ذكية لحزم وتجهيز كل ما تحتاجينه أنتِ ومولودكِ والمستندات قبل الذهاب للمستشفى. 👜👶",
                                    onOpen = {
                                        viewModel.setActiveSubScreen("hospital_bag")
                                        onNavigateToTab(4)
                                        onDismiss()
                                    }
                                )

                                HorizontalDivider(color = SoftTheme.DeepSlate.copy(alpha = 0.5f), thickness = 0.5.dp)

                                NewFeatureItemRow(
                                    emoji = "🥑",
                                    title = "دليل سلامة الأغذية أثناء الحمل",
                                    description = "ابحثي عن أي طعام، شراب، أو عشبة وتعرفي فوراً على درجة أمانه (آمن، بحذر، أو ممنوع) حفاظاً على سلامتكِ. 🥑🚫",
                                    onOpen = {
                                        viewModel.setActiveSubScreen("food_safety")
                                        onNavigateToTab(4)
                                        onDismiss()
                                    }
                                )
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        viewModel.clearAllDrawerNotifications()
                                        Toast.makeText(
                                            context,
                                            "تم مسح تنبيهات شريط الهاتف المتراكمة ✨",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("clear_drawer_notifications_btn"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text(
                                        "تنظيف تنبيهات شريط الهاتف المتراكمة 🧹",
                                        fontWeight = FontWeight.Bold,
                                        color = SoftTheme.MintTeal,
                                        fontSize = 13.sp
                                    )
                                }

                                alerts.forEach { item ->
                                    SmartAlertCard(
                                        item = item,
                                        onNavigate = { tabIndex ->
                                            onNavigateToTab(tabIndex)
                                            onDismiss()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
