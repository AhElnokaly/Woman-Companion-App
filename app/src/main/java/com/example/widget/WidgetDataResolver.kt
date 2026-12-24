package com.example.widget

import com.example.data.Appointment
import com.example.data.BabyCareEngine
import com.example.data.BabyDailyCareLog
import com.example.data.BabyProfileEntity
import com.example.data.BabyVaccinationRecord
import com.example.data.BloodPressureLog
import com.example.data.DailyPriorityEngine
import com.example.data.FetalGrowthLog
import com.example.data.FetalKickSession
import com.example.data.MedicationAdherenceLog
import com.example.data.MedicationLog
import com.example.data.MorningPulseEngine
import com.example.data.NutritionLog
import com.example.data.PeriodLog
import com.example.data.PregnancyEntity
import com.example.data.SleepLog
import com.example.data.StepLog
import com.example.data.SymptomLog
import com.example.data.WaterLog
import com.example.reminder.calculateDailyDoseHours
import com.example.reminder.isAsNeededMedication
import com.example.ui.fetal.FetalSizeAssessment
import com.example.ui.fetal.FetalStandardData
import com.example.viewmodel.PregnancyProgression
import com.example.viewmodel.WomanCompanionCalculators
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

data class NextMedicationSummary(
    val medicationId: Int,
    val name: String,
    val dosage: String,
    val scheduledTimeMillis: Long,
    val timeLabel: String,
    val countdownLabel: String,
    val isPendingToday: Boolean,
    val takenCountToday: Int,
    val totalCountToday: Int
)

data class WidgetContextHighlight(
    val text: String,
    val targetTab: Int,
    val targetSubScreen: String? = null
)

data class BabyWidgetSummary(
    val babyId: Int,
    val babyName: String,
    val ageLabel: String,
    val todayFeedsCount: Int,
    val todayDiapersCount: Int,
    val lastFeedLabel: String,
    val lastDiaperLabel: String,
    val nextVaccineTitle: String?,
    val nextVaccineDaysLabel: String?,
    val lastFeedSide: String? = null,
    val suggestedNextSide: String? = null
)

data class WidgetSnapshot(
    val dateLabel: String,
    val isPregnant: Boolean,
    val statusBadgeEmoji: String,
    val statusTitle: String,
    val statusSubtitle: String,
    val statusCompactLabel: String,
    val statusProgressPercent: Int,
    val showStatusProgress: Boolean,
    val nextMedication: NextMedicationSummary?,
    val completedMedsToday: Int,
    val totalScheduledMedsToday: Int,
    val todayWaterMl: Int,
    val waterTargetMl: Int,
    val waterProgressPercent: Int,
    val waterCups: Int,
    val todaySteps: Int,
    val stepTarget: Int,
    val isFlexibleTargetActive: Boolean,
    val contextHighlight: WidgetContextHighlight,
    val jouriVoiceMessage: String,
    val fetalAssessment: FetalSizeAssessment?,
    val todayQuickSymptom: String?,
    val todaySymptomsSet: Set<String> = emptySet(),
    val todayKickCount: Int = 0,
    val pregnancyWeeks: Int = 0,
    val appIsDarkMode: Boolean = true,
    val babySummary: BabyWidgetSummary? = null,
    val waterStreakDays: Int = 0,
    val medStreakDays: Int = 0,
    val jouriBadge: String = "🌸 رسالة جوري",
    val jouriEncouragement: String = "",
    val jouriReminders: List<String> = emptyList()
)

object WidgetDataResolver {
    private const val DAY_MS = 24L * 3600_000L

    fun startOfDayMillis(nowMillis: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun resolve(
        pregnancy: PregnancyEntity?,
        periodLogs: List<PeriodLog>,
        activeMedications: List<MedicationLog>,
        adherenceLogs: List<MedicationAdherenceLog>,
        waterLogs: List<WaterLog>,
        stepLogs: List<StepLog>,
        sleepLogs: List<SleepLog>,
        symptomLogs: List<SymptomLog>,
        bpLogs: List<BloodPressureLog>,
        nutritionLogs: List<NutritionLog>,
        appointments: List<Appointment>,
        fetalGrowthLogs: List<FetalGrowthLog> = emptyList(),
        fetalKickSessions: List<FetalKickSession> = emptyList(),
        activeBaby: BabyProfileEntity? = null,
        babyDailyCareLogs: List<BabyDailyCareLog> = emptyList(),
        babyVaccinations: List<BabyVaccinationRecord> = emptyList(),
        baseDailyStepTarget: Int = 6000,
        weatherExtraWaterMl: Int = 0,
        showBabyNickname: Boolean = true,
        appIsDarkMode: Boolean = true,
        messageOffset: Int = 0,
        nowMillis: Long = System.currentTimeMillis()
    ): WidgetSnapshot {
        val arLocale = Locale.forLanguageTag("ar")
        val dateLabel = SimpleDateFormat("EEEE d MMM", arLocale).format(Date(nowMillis))
        val todayStart = startOfDayMillis(nowMillis)
        val todayEnd = todayStart + DAY_MS

        val motherCallName = pregnancy?.nickname?.takeIf { it.isNotBlank() }?.trim()
            ?: pregnancy?.motherName?.takeIf { it.isNotBlank() }?.trim()
            ?: "حبيبتي"
        val babyNickname = pregnancy?.babyName?.takeIf { showBabyNickname && it.isNotBlank() }?.trim()

        // 1. Status (Pregnancy vs Cycle) + Accurate Fetal Size Assessment
        val isPregnant = pregnancy?.isPregnant == true
        val progression = if (isPregnant) WomanCompanionCalculators.getPregnancyProgression(pregnancy, nowMillis) else null

        val activePregId = pregnancy?.id
        val latestFetalLog = if (isPregnant) {
            fetalGrowthLogs
                .filter { activePregId == null || it.pregnancyId == activePregId }
                .filter { it.weightGrams > 0.0 }
                .maxWithOrNull(compareBy<FetalGrowthLog> { it.pregnancyWeek }.thenBy { it.date })
        } else null

        val fetalAssessment: FetalSizeAssessment? = if (isPregnant && progression != null && progression.weeks > 0) {
            val w = progression.weeks.coerceIn(1, 42)
            val d = progression.daysIntoWeek.coerceIn(0, 6)
            if (latestFetalLog != null) {
                val devPct = FetalStandardData.calculateWeightDeviation(latestFetalLog.pregnancyWeek, latestFetalLog.weightGrams)
                val liveWeight = if (latestFetalLog.pregnancyWeek == w) {
                    latestFetalLog.weightGrams
                } else {
                    FetalStandardData.getEstimatedWeightGrams(w, devPct, d)
                }
                FetalStandardData.assessFromWeight(
                    week = w,
                    actualWeightGrams = liveWeight,
                    daysIntoWeek = d,
                    actualLengthCm = latestFetalLog.lengthCm.takeIf { latestFetalLog.pregnancyWeek == w && it > 0.0 }
                )
            } else {
                val std = FetalStandardData.getInterpolatedStandard(w, d)
                FetalStandardData.assessFromWeight(
                    week = w,
                    actualWeightGrams = std.weightGrams,
                    daysIntoWeek = d,
                    actualLengthCm = std.lengthCm
                )
            }
        } else null

        val babySummary: BabyWidgetSummary? = activeBaby?.let { baby ->
            buildBabySummary(
                baby = baby,
                careLogs = babyDailyCareLogs,
                vaccinations = babyVaccinations,
                todayStart = todayStart,
                todayEnd = todayEnd,
                nowMillis = nowMillis
            )
        }

        val statusBadgeEmoji: String
        val statusTitle: String
        val statusSubtitle: String
        val statusCompactLabel: String
        val statusProgressPercent: Int
        val showStatusProgress: Boolean

        if (isPregnant && progression != null && progression.weeks > 0) {
            val monthProg = WomanCompanionCalculators.calculateMonthProgress(progression.weeks, progression.daysIntoWeek)
            val daysPart = if (progression.daysIntoWeek > 0) "+${progression.daysIntoWeek}" else ""
            val titleCore = "الأسبوع ${progression.weeks}$daysPart (${monthProg.monthName})"
            val matched = fetalAssessment?.weightMatchedStandard
            statusBadgeEmoji = (matched?.icon ?: progression.comparisonIcon).ifBlank { "🤰" }
            statusTitle = if (babyNickname != null) "$statusBadgeEmoji $babyNickname • $titleCore" else "$statusBadgeEmoji $titleCore"
            val fruitPart = (matched?.fruitComparison ?: progression.comparisonName)
                .takeIf { it.isNotBlank() }
                ?.let { "حجم $it" } ?: "المرحلة ${progression.trimester}"
            val weightText = fetalAssessment?.let { FetalStandardData.formatWeightArabic(it.actualWeightGrams) }
            val dueText = formatDueCountdown(progression.remainingDays)
            statusSubtitle = listOfNotNull(fruitPart, weightText, dueText).joinToString(" • ")
            statusCompactLabel = "${progression.weeks}$daysPart • ${progression.remainingDays}ي"
            statusProgressPercent = ((progression.weeks * 7 + progression.daysIntoWeek) * 100 / 280).coerceIn(0, 100)
            showStatusProgress = true
        } else if (babySummary != null) {
            statusBadgeEmoji = "👶"
            statusTitle = "👶 ${babySummary.babyName} • ${babySummary.ageLabel}"
            val vacPart = if (babySummary.nextVaccineTitle != null && babySummary.nextVaccineDaysLabel != null) {
                "💉 ${babySummary.nextVaccineDaysLabel}"
            } else null
            statusSubtitle = listOfNotNull(
                "🍼 ${babySummary.lastFeedLabel}",
                "🧷 ${babySummary.lastDiaperLabel}",
                vacPart
            ).joinToString(" • ")
            statusCompactLabel = "${babySummary.babyName} • ${babySummary.ageLabel}"
            statusProgressPercent = 0
            showStatusProgress = false
        } else if (periodLogs.isNotEmpty()) {
            val stats = WomanCompanionCalculators.getCycleStats(periodLogs)
            val phase = WomanCompanionCalculators.getCurrentCyclePhase(periodLogs, nowMillis)
            val lastStart = periodLogs.maxOf { it.startDate }
            val cycleDay = (((nowMillis - lastStart) / DAY_MS).toInt() + 1).coerceAtLeast(1)
            val remaining = (stats.averageCycleLength - cycleDay + 1).coerceAtLeast(0)
            statusBadgeEmoji = when (phase.phaseName) {
                "Menstruation" -> "🩸"
                "Ovulation" -> "✨"
                "Follicular" -> "🌱"
                "Late" -> "⚠️"
                else -> "🌙"
            }
            statusTitle = "$statusBadgeEmoji اليوم $cycleDay • ${phase.phaseArabic}"
            statusSubtitle = if (phase.isLate) {
                "متأخرة ${phase.daysInPhase} أيام عن المعتاد"
            } else {
                "الدورة القادمة بعد ~$remaining يوم"
            }
            statusCompactLabel = "يوم $cycleDay • ~$remaining ي"
            statusProgressPercent = ((cycleDay * 100) / stats.averageCycleLength.coerceAtLeast(1)).coerceIn(0, 100)
            showStatusProgress = true
        } else {
            statusBadgeEmoji = "🌸"
            statusTitle = "🌸 رفيقتكِ اليومية"
            statusSubtitle = "سجّلي دورتكِ أو حملكِ لبدء التتبع الذكي"
            statusCompactLabel = "جوري"
            statusProgressPercent = 0
            showStatusProgress = false
        }

        // 2. Hydration & Flexible MorningPulse Targets
        val baseWaterTarget = WomanCompanionCalculators.getWaterTarget(isPregnant, weatherExtraWaterMl).coerceAtLeast(1500)
        val morningPulse = MorningPulseEngine.evaluate(
            pregnancy = pregnancy,
            sleepLogs = sleepLogs,
            waterLogs = waterLogs,
            stepLogs = stepLogs,
            baseDailyStepTarget = baseDailyStepTarget,
            extraWaterFromWeatherMl = weatherExtraWaterMl,
            nowMillis = nowMillis,
            forceShowOutsideMorning = true
        )
        val waterTargetMl = morningPulse?.flexibleWaterTargetMl ?: baseWaterTarget
        val stepTarget = morningPulse?.flexibleStepTarget ?: baseDailyStepTarget.coerceAtLeast(2000)
        val isFlexibleTargetActive = (waterTargetMl != baseWaterTarget) || (stepTarget != baseDailyStepTarget)

        val todayWaterMl = waterLogs
            .filter { it.date in todayStart until todayEnd }
            .sumOf { it.amountMl }
            .coerceAtLeast(0)
        val waterProgressPercent = ((todayWaterMl * 100) / waterTargetMl.coerceAtLeast(1)).coerceIn(0, 100)
        val waterCups = todayWaterMl / 250

        val todaySteps = stepLogs
            .filter { it.date in todayStart until todayEnd }
            .sumOf { it.steps }
            .coerceAtLeast(0)

        // 3. True Next Pending Medication
        val scheduledMeds = activeMedications.filter { !isAsNeededMedication(it.notes) }
        val takenTodayByMed = adherenceLogs
            .filter { it.status == "TAKEN" && (it.actualTime ?: it.scheduledTime) in todayStart until todayEnd }
            .groupingBy { it.medicationId }
            .eachCount()

        val completedMedsToday = scheduledMeds.sumOf { med ->
            (takenTodayByMed[med.id] ?: 0).coerceAtMost(med.timesPerDay.coerceAtLeast(1))
        }
        val totalScheduledMedsToday = scheduledMeds.sumOf { it.timesPerDay.coerceAtLeast(1) }

        val nextMedication = resolveNextMedication(
            scheduledMeds = scheduledMeds,
            takenTodayByMed = takenTodayByMed,
            nowMillis = nowMillis,
            arLocale = arLocale
        )

        // 4. Contextual highlight & Jouri warm personal voice message
        val rawHighlight = resolveContextHighlight(
            pregnancy = pregnancy,
            progressionWeeks = progression?.weeks ?: 0,
            appointments = appointments,
            waterLogs = waterLogs,
            nutritionLogs = nutritionLogs,
            sleepLogs = sleepLogs,
            symptomLogs = symptomLogs,
            bpLogs = bpLogs,
            stepLogs = stepLogs,
            activeMedications = activeMedications,
            adherenceLogs = adherenceLogs,
            morningHeadline = morningPulse?.headline,
            weatherExtraWaterMl = weatherExtraWaterMl,
            nowMillis = nowMillis
        )

        val todayKickCount = fetalKickSessions
            .filter { it.startTime in todayStart until todayEnd }
            .sumOf { it.kickCount }
            .coerceAtLeast(0)

        val (jouriVoiceMessage, jouriTargetTab, jouriTargetSub) = buildJouriVoiceMessage(
            motherName = motherCallName,
            babyNickname = babyNickname,
            progression = progression,
            fetalAssessment = fetalAssessment,
            hasRealUltrasoundLog = latestFetalLog != null,
            nextMedication = nextMedication,
            completedMedsToday = completedMedsToday,
            totalScheduledMedsToday = totalScheduledMedsToday,
            waterProgressPercent = waterProgressPercent,
            todayKickCount = todayKickCount,
            babySummary = if (!isPregnant) babySummary else null,
            periodLogs = periodLogs,
            rawHighlight = rawHighlight,
            messageOffset = messageOffset,
            nowMillis = nowMillis
        )

        val finalHighlight = WidgetContextHighlight(
            text = jouriVoiceMessage,
            targetTab = jouriTargetTab,
            targetSubScreen = jouriTargetSub
        )

        // 5. Today's Latest Quick Symptom / Mood
        val todaySymptomsLogs = symptomLogs.filter { it.date in todayStart until todayEnd }
        val todayQuickSymptom = todaySymptomsLogs
            .maxByOrNull { it.date }
            ?.symptom
            ?.takeIf { it.isNotBlank() }
        val todaySymptomsSet = todaySymptomsLogs.map { it.symptom }.filter { it.isNotBlank() }.toSet()

        val waterStreakDays = calculateWaterStreak(waterLogs, waterTargetMl, nowMillis)
        val medStreakDays = calculateMedStreak(scheduledMeds, adherenceLogs, nowMillis)
        val jouriReminders = collectLiveReminders(
            appointments = appointments,
            nextMedication = nextMedication,
            waterProgressPercent = waterProgressPercent,
            todayWaterMl = todayWaterMl,
            waterTargetMl = waterTargetMl,
            isPregnant = isPregnant,
            progressionWeeks = progression?.weeks ?: 0,
            todayKickCount = todayKickCount,
            babySummary = if (!isPregnant) babySummary else null,
            nowMillis = nowMillis
        )
        val jouriEncouragement = pickEncouragingMessage(
            motherName = motherCallName,
            isPregnant = isPregnant,
            hasBaby = !isPregnant && babySummary != null,
            waterProgressPercent = waterProgressPercent,
            waterStreakDays = waterStreakDays,
            medStreakDays = medStreakDays,
            messageOffset = messageOffset,
            nowMillis = nowMillis
        )
        val hasUrgentReminder = jouriReminders.isNotEmpty() && (
            jouriVoiceMessage.contains("فات موعد") ||
                jouriVoiceMessage.contains("حان وقت") ||
                jouriVoiceMessage.contains("قرب موعد") ||
                jouriVoiceMessage.contains("موعد «") ||
                jouriVoiceMessage.contains("متنسّيش") ||
                jouriVoiceMessage.contains("فكّرتكِ") ||
                jouriVoiceMessage.contains("التطعيم القادم") ||
                jouriVoiceMessage.contains("لا تنسي شرب الماء")
            )
        val jouriBadge = when {
            hasUrgentReminder -> "⏰ تذكير جوري"
            jouriVoiceMessage.contains("ما شاء الله") -> "🤍 ما شاء الله"
            jouriVoiceMessage.contains("برافو") -> "🌟 تشجيع جوري"
            else -> "🌸 كلمة مشجعة"
        }

        // Preserve exact existing contract on buildJouriVoiceMessage while letting higher offsets (4..7) rotate reminders & encouragement
        val finalVoiceMessage = if (messageOffset >= 4) {
            val pool = jouriReminders.map { "جوري: يا $motherCallName، $it" } +
                listOf("جوري: $jouriEncouragement")
            pool[(messageOffset - 4) % pool.size]
        } else {
            jouriVoiceMessage
        }

        val resolvedBadge = if (messageOffset >= 4) {
            val isFromReminders = (messageOffset - 4) % (jouriReminders.size + 1) < jouriReminders.size
            if (isFromReminders) "⏰ تذكير جوري" else "🤍 كلمة مشجعة"
        } else {
            jouriBadge
        }

        return WidgetSnapshot(
            dateLabel = dateLabel,
            isPregnant = isPregnant,
            statusBadgeEmoji = statusBadgeEmoji,
            statusTitle = statusTitle,
            statusSubtitle = statusSubtitle,
            statusCompactLabel = statusCompactLabel,
            statusProgressPercent = statusProgressPercent,
            showStatusProgress = showStatusProgress,
            nextMedication = nextMedication,
            completedMedsToday = completedMedsToday,
            totalScheduledMedsToday = totalScheduledMedsToday,
            todayWaterMl = todayWaterMl,
            waterTargetMl = waterTargetMl,
            waterProgressPercent = waterProgressPercent,
            waterCups = waterCups,
            todaySteps = todaySteps,
            stepTarget = stepTarget,
            isFlexibleTargetActive = isFlexibleTargetActive,
            contextHighlight = finalHighlight,
            jouriVoiceMessage = finalVoiceMessage,
            fetalAssessment = fetalAssessment,
            todayQuickSymptom = todayQuickSymptom,
            todaySymptomsSet = todaySymptomsSet,
            todayKickCount = todayKickCount,
            pregnancyWeeks = progression?.weeks ?: 0,
            appIsDarkMode = appIsDarkMode,
            babySummary = babySummary,
            waterStreakDays = waterStreakDays,
            medStreakDays = medStreakDays,
            jouriBadge = resolvedBadge,
            jouriEncouragement = jouriEncouragement,
            jouriReminders = jouriReminders
        )
    }

    internal fun collectLiveReminders(
        appointments: List<Appointment>,
        nextMedication: NextMedicationSummary?,
        waterProgressPercent: Int,
        todayWaterMl: Int,
        waterTargetMl: Int,
        isPregnant: Boolean,
        progressionWeeks: Int,
        todayKickCount: Int,
        babySummary: BabyWidgetSummary?,
        nowMillis: Long
    ): List<String> {
        val list = mutableListOf<String>()
        val soonAppt = appointments
            .filter { !it.completed && it.dateTime > nowMillis && (it.dateTime - nowMillis) <= 72L * 3600_000L }
            .minByOrNull { it.dateTime }
        if (soonAppt != null) {
            val hours = ((soonAppt.dateTime - nowMillis) / 3600_000L).coerceAtLeast(1L)
            list.add("موعد «${soonAppt.title}» بعد ~$hours س 🏥")
        }
        if (nextMedication != null && nextMedication.isPendingToday) {
            list.add("تذكير دواء «${nextMedication.name}» الساعة ${nextMedication.timeLabel} 💊")
        }
        if (babySummary != null && babySummary.nextVaccineTitle != null && babySummary.nextVaccineDaysLabel != null) {
            list.add("تطعيم ${babySummary.babyName}: «${babySummary.nextVaccineTitle}» (${babySummary.nextVaccineDaysLabel}) 💉")
        }
        if (waterProgressPercent < 80) {
            val leftMl = (waterTargetMl - todayWaterMl).coerceAtLeast(250)
            list.add("فاضل $leftMl مل ماء لهدف اليوم — اشربي كوباية دلوقتي 💧")
        }
        if (isPregnant && progressionWeeks >= 24 && todayKickCount == 0) {
            list.add("طمنيني على ركلات طفلكِ النهارده — اضغطي «👣 +ركلة» 🤍")
        }
        return list
    }

    internal fun pickEncouragingMessage(
        motherName: String,
        isPregnant: Boolean,
        hasBaby: Boolean,
        waterProgressPercent: Int,
        waterStreakDays: Int,
        medStreakDays: Int,
        messageOffset: Int,
        nowMillis: Long
    ): String {
        val pool = mutableListOf<String>()
        if (waterStreakDays >= 2) {
            pool.add("فخورة بيكي يا $motherName! $waterStreakDays أيام متتالية ترطيب ممتاز 🔥💧")
        }
        if (medStreakDays >= 2) {
            pool.add("التزامكِ بأدويتكِ $medStreakDays أيام ورا بعض يستاهل تحية كبيرة يا $motherName 🌟")
        }
        if (waterProgressPercent >= 100) {
            pool.add("بطلة النهارده يا $motherName! كملتي هدف الماء بالكامل 🤍💧")
        }
        when {
            isPregnant -> {
                pool.add("إنتِ قوية وحنونة وبتعملي معجزة حقيقية كل يوم يا $motherName 🤍")
                pool.add("خدِي نفس عميق.. كل تعب النهارده بيتحوّل لأحلى لحظة لقاء قريباً 🌸")
                pool.add("ربنا يتمّ لكِ على خير ويقرّ عينكِ بطفلكِ سالم معافى يا $motherName 🤲")
            }
            hasBaby -> {
                pool.add("إنتِ أحلى وأحن أم لطفلكِ يا $motherName.. كل خطوة بتعمليها فارقة 🤍")
                pool.add("متنسّيش نفسكِ وسط رعاية طفلكِ — كوباية ماء ودقيقة راحة حقّكِ 🌸")
                pool.add("تعب السهر بيمر، والذكريات الحلوة مع صغيركِ بتفضل طول العمر 💕")
            }
            else -> {
                pool.add("اهتمامكِ بصحتكِ النهارده أجمل هدية لنفسكِ يا $motherName 🌸")
                pool.add("كل خطوة صغيرة بتفرق.. فخورة بيكي ومكملين سوا ✨")
                pool.add("خلي يومكِ لطيف على قلبكِ — ابتسمي واشربي شوية ماء 🤍")
            }
        }
        pool.add("خطوة بخطوة بتوصلي.. وأنا دايماً جنبكِ أفكّركِ وأشجّعكِ يا $motherName 💕")
        val hour = Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.HOUR_OF_DAY)
        return pool[(hour + messageOffset).coerceAtLeast(0) % pool.size]
    }

    internal fun calculateWaterStreak(
        waterLogs: List<WaterLog>,
        targetMl: Int,
        nowMillis: Long,
        maxLookbackDays: Int = 30
    ): Int {
        if (waterLogs.isEmpty() || targetMl <= 0) return 0
        val byDay = waterLogs.groupBy { startOfDayMillis(it.date) }
            .mapValues { entry -> entry.value.sumOf { it.amountMl } }
        var dayStart = startOfDayMillis(nowMillis)
        var streak = 0
        val todayMet = (byDay[dayStart] ?: 0) >= targetMl
        if (!todayMet) {
            dayStart -= DAY_MS
        }
        for (i in 0 until maxLookbackDays) {
            if ((byDay[dayStart] ?: 0) >= targetMl) {
                streak++
                dayStart -= DAY_MS
            } else {
                break
            }
        }
        return streak
    }

    internal fun calculateMedStreak(
        scheduledMeds: List<MedicationLog>,
        adherenceLogs: List<MedicationAdherenceLog>,
        nowMillis: Long,
        maxLookbackDays: Int = 30
    ): Int {
        if (scheduledMeds.isEmpty() || adherenceLogs.isEmpty()) return 0
        val totalDaily = scheduledMeds.sumOf { it.timesPerDay.coerceAtLeast(1) }
        if (totalDaily <= 0) return 0
        val scheduledIds = scheduledMeds.map { it.id }.toSet()
        val takenCountByDay = adherenceLogs
            .filter { it.status == "TAKEN" && it.medicationId in scheduledIds }
            .groupBy { startOfDayMillis(it.actualTime ?: it.scheduledTime) }
            .mapValues { entry ->
                entry.value
                    .groupingBy { it.medicationId }
                    .eachCount()
                    .entries
                    .sumOf { (medId, c) ->
                        val maxForMed = scheduledMeds.firstOrNull { it.id == medId }?.timesPerDay?.coerceAtLeast(1) ?: 1
                        c.coerceAtMost(maxForMed)
                    }
            }
        var dayStart = startOfDayMillis(nowMillis)
        if ((takenCountByDay[dayStart] ?: 0) < totalDaily) {
            dayStart -= DAY_MS
        }
        var streak = 0
        for (i in 0 until maxLookbackDays) {
            if ((takenCountByDay[dayStart] ?: 0) >= totalDaily) {
                streak++
                dayStart -= DAY_MS
            } else {
                break
            }
        }
        return streak
    }

    private fun formatTimeSince(eventMillis: Long?, nowMillis: Long): String {
        if (eventMillis == null || eventMillis <= 0L) return "لا يوجد سجل"
        val diffMin = ((nowMillis - eventMillis) / 60_000L).coerceAtLeast(0L)
        return when {
            diffMin < 2L -> "الآن ✓"
            diffMin < 60L -> "منذ $diffMin د"
            diffMin < 24L * 60L -> {
                val h = diffMin / 60L
                val m = diffMin % 60L
                if (m == 0L) "منذ $h س" else "منذ $h س $m د"
            }
            else -> {
                val d = diffMin / (24L * 60L)
                "منذ $d يوم"
            }
        }
    }

    private fun buildBabySummary(
        baby: BabyProfileEntity,
        careLogs: List<BabyDailyCareLog>,
        vaccinations: List<BabyVaccinationRecord>,
        todayStart: Long,
        todayEnd: Long,
        nowMillis: Long
    ): BabyWidgetSummary {
        val babyLogs = careLogs.filter { it.babyId == baby.id }
        val feedLogs = babyLogs.filter { it.careType == "FEED_BREAST" || it.careType == "FEED_FORMULA" }
        val diaperLogs = babyLogs.filter { it.careType == "DIAPER_WET" || it.careType == "DIAPER_DIRTY" }

        val lastFeed = feedLogs.maxOfOrNull { it.timestamp }
        val lastDiaper = diaperLogs.maxOfOrNull { it.timestamp }
        val todayFeeds = feedLogs.count { it.timestamp in todayStart until todayEnd }
        val todayDiapers = diaperLogs.count { it.timestamp in todayStart until todayEnd }

        val ageInfo = BabyCareEngine.calculateBabyAge(baby.birthDateMillis, nowMillis)
        val babyVaccines = vaccinations.filter { it.babyId == baby.id }
        val nextVac = BabyCareEngine.computeScheduleForBaby(baby.birthDateMillis, babyVaccines, nowMillis)
            .filter { !it.def.isCompulsory.not() && it.record?.isTaken != true }
            .minByOrNull { it.dueDateMillis }
            ?: BabyCareEngine.computeScheduleForBaby(baby.birthDateMillis, babyVaccines, nowMillis)
                .firstOrNull { it.record?.isTaken != true }

        val nextVacDays = nextVac?.let {
            when {
                it.daysUntilDue < 0 -> "مستحق (${-it.daysUntilDue} ي)"
                it.daysUntilDue == 0 -> "اليوم 💉"
                it.daysUntilDue == 1 -> "غداً 💉"
                else -> "بعد ${it.daysUntilDue} يوم"
            }
        }

        val lastFeedLog = feedLogs.maxByOrNull { it.timestamp }
        val lastFeedSide = lastFeedLog?.side?.takeIf { it == "يمين" || it == "شمال" }
        val suggestedNextSide = when (lastFeedSide) {
            "يمين" -> "شمال"
            "شمال" -> "يمين"
            else -> "يمين"
        }

        return BabyWidgetSummary(
            babyId = baby.id,
            babyName = baby.name.ifBlank { "طفلي" },
            ageLabel = ageInfo.displayAr,
            todayFeedsCount = todayFeeds,
            todayDiapersCount = todayDiapers,
            lastFeedLabel = formatTimeSince(lastFeed, nowMillis),
            lastDiaperLabel = formatTimeSince(lastDiaper, nowMillis),
            nextVaccineTitle = nextVac?.def?.titleAr,
            nextVaccineDaysLabel = nextVacDays,
            lastFeedSide = lastFeedSide,
            suggestedNextSide = suggestedNextSide
        )
    }

    private fun formatDueCountdown(remainingDays: Int): String {
        return when {
            remainingDays <= 0 -> "موعد اللقاء الآن 🤍"
            remainingDays == 1 -> "متبقي يوم واحد 🤍"
            remainingDays <= 14 -> "باقي $remainingDays يوم"
            else -> {
                val weeksLeft = remainingDays / 7
                "باقي $remainingDays ي (~$weeksLeft أ)"
            }
        }
    }

    /**
     * Builds Jouri's warm, conversational Egyptian-Arabic message directly inside the widget:
     * celebrating fetal growth ("ما شاء الله"), actual vs expected weight, delivery countdown,
     * gentle medication reminders, and cycle encouragement.
     */
    internal fun buildJouriVoiceMessage(
        motherName: String,
        babyNickname: String?,
        progression: PregnancyProgression?,
        fetalAssessment: FetalSizeAssessment?,
        hasRealUltrasoundLog: Boolean,
        nextMedication: NextMedicationSummary?,
        completedMedsToday: Int,
        totalScheduledMedsToday: Int,
        waterProgressPercent: Int,
        todayKickCount: Int = 0,
        babySummary: BabyWidgetSummary? = null,
        periodLogs: List<PeriodLog>,
        rawHighlight: WidgetContextHighlight,
        messageOffset: Int = 0,
        nowMillis: Long
    ): Triple<String, Int, String?> {
        val babyCall = babyNickname ?: "طفلكِ"
        val userCycled = messageOffset > 0

        // 1. Imminent appointment within 48h always surfaces first (unless user taps to cycle)
        if (!userCycled && rawHighlight.targetSubScreen == "appointments") {
            return Triple("جوري: يا $motherName، ${rawHighlight.text.removePrefix("🏥 ")} 💕", 4, "appointments")
        }

        // 2. Pending medication due soon or overdue (within 90 min or overdue)
        if (!userCycled && nextMedication != null && nextMedication.isPendingToday) {
            val minsUntil = ((nextMedication.scheduledTimeMillis - nowMillis) / 60_000.0).roundToInt()
            if (minsUntil <= 90) {
                val verb = if (minsUntil < -10) "فات موعد" else if (minsUntil <= 10) "حان وقت" else "قرب موعد"
                return Triple(
                    "جوري: يا $motherName، $verb «${nextMedication.name}» (${nextMedication.timeLabel}) 💊 اضغطي تم ✓",
                    3,
                    null
                )
            }
        }

        // 3. Very close to delivery (<= 21 days left or week >= 37)
        if (!userCycled && progression != null && progression.remainingDays in 0..21) {
            val msg = if (progression.remainingDays == 0) {
                "جوري: ما شاء الله يا $motherName! وصلنا لموعد الولادة، ربنا يقومكِ بالسلامة ويفرحكِ بـ $babyCall 🤍"
            } else {
                "جوري: ما شاء الله يا $motherName! فاضل ${progression.remainingDays} يوم بس وتاخدي $babyCall في حضنك بالسلامة 🤍"
            }
            val sub = if (progression.weeks >= 36) "contractions" else "fetal_kicks"
            return Triple(msg, 4, sub)
        }

        // 3.5. Post-birth Baby Care warm voice messages
        if (babySummary != null) {
            val hour = Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.HOUR_OF_DAY)
            val slot = if (userCycled) (hour + messageOffset) % 3 else hour % 3
            return when (slot) {
                0 -> Triple(
                    "جوري: ما شاء الله! عمر ${babySummary.babyName} ${babySummary.ageLabel} • آخر رضعة ${babySummary.lastFeedLabel} 🤍",
                    4,
                    "baby_care"
                )
                1 -> {
                    val vac = babySummary.nextVaccineTitle
                    val vacLabel = babySummary.nextVaccineDaysLabel
                    if (vac != null && vacLabel != null) {
                        Triple("جوري: التطعيم القادم لـ ${babySummary.babyName}: «$vac» ($vacLabel) 💉", 4, "baby_care")
                    } else {
                        Triple("جوري: سجّلنا ${babySummary.todayFeedsCount} رضعة و${babySummary.todayDiapersCount} حفاض لـ ${babySummary.babyName} اليوم 🌸", 4, "baby_care")
                    }
                }
                else -> Triple(
                    "جوري: يا $motherName، لا تنسي شرب الماء مع الرضاعة! وصلنا ${waterProgressPercent}% من هدف اليوم 💧",
                    2,
                    null
                )
            }
        }

        // 4. Pregnant: warmly celebrate fetal growth, actual vs expected weight, kicks, meds, or delivery countdown
        if (progression != null && fetalAssessment != null) {
            val hour = Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.HOUR_OF_DAY)
            val weightStr = FetalStandardData.formatWeightArabic(fetalAssessment.actualWeightGrams)
            val expectedStr = FetalStandardData.formatWeightArabic(fetalAssessment.expectedWeightGrams)
            val matched = fetalAssessment.weightMatchedStandard
            val slot = if (userCycled) (hour + messageOffset) % 4 else hour % 3

            return when {
                slot == 3 && progression.weeks >= 24 -> {
                    val kickText = if (todayKickCount > 0) {
                        "ما شاء الله! سجلنا $todayKickCount ركلة لـ $babyCall النهارده 🤍"
                    } else {
                        "طمنيني على ركلات $babyCall النهارده! اضغطي «👣 ركلة» 🌸"
                    }
                    Triple("جوري: $kickText", 4, "fetal_kicks")
                }
                hasRealUltrasoundLog && slot == 0 -> {
                    Triple(
                        "جوري: ما شاء الله! وزن $babyCall $weightStr (حجم ${matched.fruitComparison} ${matched.icon}) والمتوقع $expectedStr 🤍",
                        4,
                        "fetal_growth"
                    )
                }
                slot == 1 && nextMedication != null && nextMedication.isPendingToday -> {
                    Triple(
                        "جوري: يا $motherName، متنسّيش «${nextMedication.name}» الساعة ${nextMedication.timeLabel} 💕",
                        3,
                        null
                    )
                }
                slot == 2 -> {
                    val weeksLeft = (progression.remainingDays / 7).coerceAtLeast(0)
                    Triple(
                        "جوري: ما شاء الله يا $motherName! باقي $weeksLeft أسبوع (${progression.remainingDays} يوم) على لقاء $babyCall بالسلامة 🌸",
                        1,
                        null
                    )
                }
                else -> {
                    Triple(
                        "جوري: ما شاء الله! $babyCall النهارده حجم ${matched.fruitComparison} ${matched.icon} (~$weightStr) 💕",
                        4,
                        "fetal_growth"
                    )
                }
            }
        }

        // 5. All scheduled meds completed today -> warm praise
        if (totalScheduledMedsToday > 0 && completedMedsToday >= totalScheduledMedsToday) {
            val waterNote = if (waterProgressPercent >= 80) "وشربكِ للماء ممتاز 💧" else "كمّلي بشرب شوية ماء 💧"
            return Triple(
                "جوري: برافو عليكي يا $motherName! أخدتي أدويتكِ كلها النهارده ✓ $waterNote",
                0,
                null
            )
        }

        // 6. Pending med later today
        if (nextMedication != null && nextMedication.isPendingToday) {
            return Triple(
                "جوري: يا $motherName، فكّرتكِ بدواء «${nextMedication.name}» الساعة ${nextMedication.timeLabel} 💊",
                3,
                null
            )
        }

        // 7. Non-pregnant cycle warm voice
        if (periodLogs.isNotEmpty()) {
            val phase = WomanCompanionCalculators.getCurrentCyclePhase(periodLogs, nowMillis)
            val msg = when (phase.phaseName) {
                "Menstruation" -> "جوري: سلامتكِ يا $motherName 🤍 ارتاحي واشربي سوائل دافئة النهارده"
                "Ovulation" -> "جوري: طاقتكِ عالية في فترة الإباضة يا $motherName ✨ اهتمي بنومكِ وماءكِ"
                "Late" -> "جوري: يا $motherName، الدورة متأخرة ${phase.daysInPhase} أيام — طمّني نفسكِ ولو حابة تابعي معي 🌸"
                else -> "جوري: يومكِ سعيد يا $motherName 🌸 كمّلي ترطيبكِ واهتمامكِ بنفسكِ"
            }
            return Triple(msg, 1, null)
        }

        // 8. Default warm greeting with priority highlight
        return Triple("جوري: يا $motherName، ${rawHighlight.text}", rawHighlight.targetTab, rawHighlight.targetSubScreen)
    }

    internal fun resolveNextMedication(
        scheduledMeds: List<MedicationLog>,
        takenTodayByMed: Map<Int, Int>,
        nowMillis: Long,
        arLocale: Locale = Locale.forLanguageTag("ar")
    ): NextMedicationSummary? {
        if (scheduledMeds.isEmpty()) return null
        val timeFmt = SimpleDateFormat("hh:mm a", arLocale)

        data class Candidate(
            val med: MedicationLog,
            val doseTimeMs: Long,
            val isPendingToday: Boolean,
            val takenToday: Int,
            val totalToday: Int
        )

        val candidates = scheduledMeds.map { med ->
            val count = med.timesPerDay.coerceIn(1, 12)
            val takenToday = takenTodayByMed[med.id] ?: 0
            val startCal = Calendar.getInstance().apply {
                timeInMillis = med.startDate?.takeIf { it > 0L } ?: nowMillis
            }
            val startHour = startCal.get(Calendar.HOUR_OF_DAY)
            val startMinute = startCal.get(Calendar.MINUTE)
            val doseHours = calculateDailyDoseHours(startHour, count).sorted()

            val todayDoseTimes = doseHours.map { h ->
                Calendar.getInstance().apply {
                    timeInMillis = nowMillis
                    set(Calendar.HOUR_OF_DAY, h)
                    set(Calendar.MINUTE, startMinute)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
            }

            if (takenToday < count) {
                val remainingSlots = todayDoseTimes.drop(takenToday.coerceAtMost(todayDoseTimes.lastIndex))
                val chosenSlot = remainingSlots.firstOrNull { it >= nowMillis - 30 * 60_000L }
                    ?: remainingSlots.firstOrNull()
                    ?: todayDoseTimes.first()
                Candidate(med, chosenSlot, isPendingToday = true, takenToday = takenToday, totalToday = count)
            } else {
                val tomorrowCal = Calendar.getInstance().apply {
                    timeInMillis = todayDoseTimes.first()
                    add(Calendar.DAY_OF_YEAR, 1)
                }
                Candidate(med, tomorrowCal.timeInMillis, isPendingToday = false, takenToday = takenToday, totalToday = count)
            }
        }

        val best = candidates
            .sortedWith(compareByDescending<Candidate> { it.isPendingToday }.thenBy { it.doseTimeMs })
            .first()

        val countdownLabel = if (!best.isPendingToday) {
            "مكتملة اليوم ✓"
        } else {
            val diffMin = ((best.doseTimeMs - nowMillis) / 60_000.0).roundToInt()
            when {
                diffMin < -15 -> "متأخرة ${-diffMin} د"
                diffMin <= 10 -> "حان وقتها الآن"
                diffMin < 60 -> "خلال $diffMin د"
                else -> {
                    val h = diffMin / 60
                    val m = diffMin % 60
                    if (m == 0) "خلال $h س" else "خلال $h س $m د"
                }
            }
        }

        return NextMedicationSummary(
            medicationId = best.med.id,
            name = best.med.name,
            dosage = best.med.dosage?.takeIf { it.isNotBlank() } ?: "جرعة",
            scheduledTimeMillis = best.doseTimeMs,
            timeLabel = timeFmt.format(Date(best.doseTimeMs)),
            countdownLabel = countdownLabel,
            isPendingToday = best.isPendingToday,
            takenCountToday = best.takenToday,
            totalCountToday = best.totalToday
        )
    }

    private fun resolveContextHighlight(
        pregnancy: PregnancyEntity?,
        progressionWeeks: Int,
        appointments: List<Appointment>,
        waterLogs: List<WaterLog>,
        nutritionLogs: List<NutritionLog>,
        sleepLogs: List<SleepLog>,
        symptomLogs: List<SymptomLog>,
        bpLogs: List<BloodPressureLog>,
        stepLogs: List<StepLog>,
        activeMedications: List<MedicationLog>,
        adherenceLogs: List<MedicationAdherenceLog>,
        morningHeadline: String?,
        weatherExtraWaterMl: Int,
        nowMillis: Long
    ): WidgetContextHighlight {
        val soonAppt = appointments
            .filter { !it.completed && it.dateTime > nowMillis && (it.dateTime - nowMillis) <= 48L * 3600_000L }
            .minByOrNull { it.dateTime }
        if (soonAppt != null) {
            val hours = ((soonAppt.dateTime - nowMillis) / 3600_000L).coerceAtLeast(1L)
            return WidgetContextHighlight(
                text = "🏥 موعد «${soonAppt.title}» خلال $hours س",
                targetTab = 4,
                targetSubScreen = "appointments"
            )
        }

        if (pregnancy?.isPregnant == true && progressionWeeks >= 36) {
            return WidgetContextHighlight(
                text = "⏱️ الأسبوع $progressionWeeks — اختصار مؤقّت الانقباضات 5-1-1",
                targetTab = 4,
                targetSubScreen = "contractions"
            )
        }
        if (pregnancy?.isPregnant == true && progressionWeeks >= 28) {
            return WidgetContextHighlight(
                text = "👶 اختصار سريع: عدّاد ركلات الجنين اليومي",
                targetTab = 4,
                targetSubScreen = "fetal_kicks"
            )
        }

        val hour = Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.HOUR_OF_DAY)
        if (hour in 4..11 && !morningHeadline.isNullOrBlank()) {
            return WidgetContextHighlight(text = morningHeadline, targetTab = 0)
        }

        val priority = DailyPriorityEngine.evaluate(
            pregnancy = pregnancy,
            waterLogs = waterLogs,
            nutritionLogs = nutritionLogs,
            sleepLogs = sleepLogs,
            symptomLogs = symptomLogs,
            bpLogs = bpLogs,
            stepLogs = stepLogs,
            activeMedications = activeMedications,
            adherenceLogs = adherenceLogs,
            appointments = appointments,
            extraWaterFromWeatherMl = weatherExtraWaterMl,
            nowMillis = nowMillis
        )
        val targetTab = when (priority.actionType) {
            com.example.data.PriorityActionType.OPEN_BP_LOG,
            com.example.data.PriorityActionType.OPEN_MEDS -> 3
            com.example.data.PriorityActionType.OPEN_NUTRITION,
            com.example.data.PriorityActionType.ADD_WATER_250 -> 2
            else -> 0
        }
        return WidgetContextHighlight(
            text = "${priority.emoji} ${priority.title}",
            targetTab = targetTab
        )
    }
}
