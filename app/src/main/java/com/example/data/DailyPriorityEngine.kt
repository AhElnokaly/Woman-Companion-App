package com.example.data

import com.example.viewmodel.WomanCompanionCalculators
import java.util.Calendar
import kotlin.math.roundToInt

enum class PriorityActionType {
    OPEN_BP_LOG,
    ADD_WATER_250,
    OPEN_NUTRITION,
    OPEN_MEDS,
    OPEN_DOCTOR_REPORT,
    OPEN_STEPS,
    NONE
}

enum class PrioritySeverity {
    URGENT,
    HIGH,
    MEDIUM,
    GOOD
}

data class DailyPriorityInsight(
    val id: String,
    val title: String,
    val message: String,
    val actionLabel: String?,
    val actionType: PriorityActionType,
    val severity: PrioritySeverity,
    val emoji: String
)

data class DoctorVisitPrepSummary(
    val appointmentId: Int,
    val title: String,
    val doctorName: String?,
    val appointmentDateTime: Long,
    val hoursUntil: Long,
    val recentBpCount: Int,
    val latestBpText: String?,
    val topSymptoms: List<String>,
    val medAdherencePct: Int?,
    val avgWaterMl: Int,
    val suggestedQuestions: List<String>
)

object DailyPriorityEngine {
    private const val DAY_MS = 24L * 3600_000L

    fun evaluate(
        pregnancy: PregnancyEntity?,
        waterLogs: List<WaterLog>,
        nutritionLogs: List<NutritionLog>,
        sleepLogs: List<SleepLog>,
        symptomLogs: List<SymptomLog>,
        bpLogs: List<BloodPressureLog>,
        stepLogs: List<StepLog>,
        activeMedications: List<MedicationLog>,
        adherenceLogs: List<MedicationAdherenceLog>,
        appointments: List<Appointment>,
        jouriMemory: JouriMemoryProfile? = null,
        extraWaterFromWeatherMl: Int = 0,
        nowMillis: Long = System.currentTimeMillis()
    ): DailyPriorityInsight {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayStart = cal.timeInMillis
        val currentHour = Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.HOUR_OF_DAY)
        val threeDaysAgo = nowMillis - (3L * DAY_MS)
        val twoDaysAgo = nowMillis - (2L * DAY_MS)

        val waterTarget = WomanCompanionCalculators.getWaterTarget(
            isPregnant = pregnancy?.isPregnant == true,
            extraWaterMl = extraWaterFromWeatherMl
        ).coerceAtLeast(1500)

        val todayWaterMl = waterLogs.filter { it.date >= todayStart }.sumOf { it.amountMl }
        val todayWaterPct = (todayWaterMl * 100) / waterTarget

        val recentSymptoms = symptomLogs.filter { it.date >= twoDaysAgo }
        val hasHeadacheOrDizzy = recentSymptoms.any {
            val n = EgyptianFoodRepository.normalizeText(it.symptom)
            n.contains("صداع") || n.contains("دوخ") || n.contains("زغلل") || n.contains("دوار")
        }
        val hasFatigue = recentSymptoms.any {
            val n = EgyptianFoodRepository.normalizeText(it.symptom)
            n.contains("تعب") || n.contains("ارهاق") || n.contains("خمول") || n.contains("هبوط")
        }

        val latestSleep = sleepLogs.maxByOrNull { it.endTime }
        val latestSleepHours = if (latestSleep != null && latestSleep.endTime >= twoDaysAgo) {
            ((latestSleep.endTime - latestSleep.startTime).coerceAtLeast(0L) / 3600_000.0)
        } else null

        val latestBp = bpLogs.maxByOrNull { it.date }
        val todayBpLogged = bpLogs.any { it.date >= todayStart }

        // Rule 1: High latest BP reading (highest safety priority)
        if (latestBp != null && (latestBp.systolic >= 140 || latestBp.diastolic >= 90)) {
            return DailyPriorityInsight(
                id = "high_bp_alert",
                title = "متابعة ضغط الدم اليوم",
                message = "آخر قياس (${latestBp.systolic}/${latestBp.diastolic}) مرتفع. ارتاحي، قللي الملح، وأعيدي القياس للاطمئنان أو استشيري طبيبتكِ.",
                actionLabel = "سجّلي قياساً جديداً",
                actionType = PriorityActionType.OPEN_BP_LOG,
                severity = PrioritySeverity.URGENT,
                emoji = "🩺"
            )
        }

        // Rule 2: Short sleep (< 6h) + headache/dizziness correlation
        if (latestSleepHours != null && latestSleepHours < 6.0 && hasHeadacheOrDizzy) {
            val hrsText = String.format(java.util.Locale.US, "%.1f", latestSleepHours)
            return DailyPriorityInsight(
                id = "sleep_headache_link",
                title = "ارتباط النوم بالصداع والدوخة",
                message = "نمتِ $hrsText ساعة فقط مع صداع أو دوخة مؤخراً. يُفضّل قياس الضغط الآن، شرب ماء، وتناول موزة أو طعام غني بالبوتاسيوم وتخفيف المجهود.",
                actionLabel = "قياس الضغط الآن",
                actionType = PriorityActionType.OPEN_BP_LOG,
                severity = PrioritySeverity.HIGH,
                emoji = "🌙"
            )
        }

        // Rule 3: Chronic BP history + no measurement today past morning
        if ((pregnancy?.hasHighBp == true || pregnancy?.hasLowBp == true) && !todayBpLogged && currentHour >= 11) {
            val typeLabel = if (pregnancy.hasHighBp) "متابعة ارتفاع الضغط" else "متابعة انخفاض الضغط"
            return DailyPriorityInsight(
                id = "chronic_bp_missing",
                title = "قياس الضغط اليومي ($typeLabel)",
                message = "لم يُسجّل قياس ضغط دم اليوم بعد. قياس سريع الآن يحفظ سلامتكِ ويضيف بيانات دقيقة لتقرير طبيبتكِ.",
                actionLabel = "إضافة القياس",
                actionType = PriorityActionType.OPEN_BP_LOG,
                severity = PrioritySeverity.HIGH,
                emoji = "❤️‍🩹"
            )
        }

        // Rule 4: Upcoming doctor appointment within 24 hours
        val imminentAppt = appointments
            .filter { !it.completed && it.dateTime > nowMillis && (it.dateTime - nowMillis) <= DAY_MS }
            .minByOrNull { it.dateTime }
        if (imminentAppt != null) {
            val hoursLeft = ((imminentAppt.dateTime - nowMillis) / 3600_000L).coerceAtLeast(1L)
            return DailyPriorityInsight(
                id = "doctor_prep_24h",
                title = "موعد الطبيب خلال $hoursLeft ساعة",
                message = "«${imminentAppt.title}» — تقريركِ الطبي وأسئلتكِ المقترحة جاهزة للمراجعة أو الحفظ كـ PDF قبل الزيارة.",
                actionLabel = "جهّزي التقرير",
                actionType = PriorityActionType.OPEN_DOCTOR_REPORT,
                severity = PrioritySeverity.HIGH,
                emoji = "📋"
            )
        }

        // Rule 5: Low iron for 3 days + fatigue
        val recentNutrition3d = nutritionLogs.filter { it.date >= threeDaysAgo }
        if (recentNutrition3d.isNotEmpty() && hasFatigue) {
            val activeDays = recentNutrition3d.map { it.date / DAY_MS }.distinct().size.coerceAtLeast(1)
            val avgIron = recentNutrition3d.sumOf { it.ironMg } / activeDays
            val ironTarget = if (pregnancy?.isPregnant == true) 27.0 else 18.0
            if (avgIron < ironTarget * 0.55) {
                return DailyPriorityInsight(
                    id = "iron_fatigue_link",
                    title = "إرهاق مع نقص الحديد الغذائي",
                    message = "متوسط الحديد من وجباتكِ آخر 3 أيام منخفض (${String.format(java.util.Locale.US, "%.1f", avgIron)} ملجم) مع تسجيل تعب. جرّبي كبدة، عدس، أو سبانخ مع ليمون/برتقال وافصليها عن الشاي والألبان.",
                    actionLabel = "سجّلي وجبة بالحديد",
                    actionType = PriorityActionType.OPEN_NUTRITION,
                    severity = PrioritySeverity.HIGH,
                    emoji = "🥬"
                )
            }
        }

        // Rule 6: Remaining medication doses today
        if (activeMedications.isNotEmpty() && currentHour >= 10) {
            val takenTodayByMed = adherenceLogs
                .filter { it.scheduledTime >= todayStart && it.status == "TAKEN" }
                .groupingBy { it.medicationId }
                .eachCount()
            val pendingMeds = activeMedications.filter { med ->
                val taken = takenTodayByMed[med.id] ?: 0
                taken < med.timesPerDay.coerceAtLeast(1)
            }
            if (pendingMeds.isNotEmpty()) {
                val firstMed = pendingMeds.first()
                return DailyPriorityInsight(
                    id = "pending_meds",
                    title = "جرعة دواء متبقية اليوم",
                    message = "تبقى لديكِ ${pendingMeds.size} من الأدوية/الفيتامينات لم تُؤكَّد اليوم، أبرزها: «${firstMed.name}».",
                    actionLabel = "افتحي الأدوية",
                    actionType = PriorityActionType.OPEN_MEDS,
                    severity = PrioritySeverity.MEDIUM,
                    emoji = "💊"
                )
            }
        }

        // Rule 7: Low hydration past midday or boosted memory alert
        val memoryLowWater = jouriMemory?.shouldBoostWaterReminders == true
        if ((currentHour >= 13 && todayWaterPct < 55) || (memoryLowWater && todayWaterPct < 75)) {
            val remainingMl = (waterTarget - todayWaterMl).coerceAtLeast(0)
            return DailyPriorityInsight(
                id = "hydration_priority",
                title = "دفعة ترطيب لطيفة الآن",
                message = "شربتِ $todayWaterMl مل من هدف $waterTarget مل ($todayWaterPct%). متبقي $remainingMl مل لتحسين نشاطكِ والوقاية من الصداع.",
                actionLabel = "أضيفي +٢٥٠ مل",
                actionType = PriorityActionType.ADD_WATER_250,
                severity = PrioritySeverity.MEDIUM,
                emoji = "💧"
            )
        }

        // Rule 8: Gentle activity reminder
        val todaySteps = stepLogs.filter { it.date >= todayStart }.sumOf { it.steps }
        if (currentHour >= 16 && todaySteps in 0..1999) {
            return DailyPriorityInsight(
                id = "gentle_walk",
                title = "١٠ دقائق مشي خفيف",
                message = "سجّلتِ $todaySteps خطوة اليوم. جولة قصيرة ومريحة تساعد على تنشيط الدورة الدموية وتحسين جودة نومكِ الليلة.",
                actionLabel = "افتحي الخطوات",
                actionType = PriorityActionType.OPEN_STEPS,
                severity = PrioritySeverity.MEDIUM,
                emoji = "🚶‍♀️"
            )
        }

        // Default balanced praise
        return DailyPriorityInsight(
            id = "balanced_day",
            title = "يومكِ متوازن ورائع ✨",
            message = "مؤشراتكِ اليوم مطمئنة! استمري على الترطيب والراحة والالتزام بمكملاتكِ للحفاظ على طاقتكِ وعافيتكِ.",
            actionLabel = null,
            actionType = PriorityActionType.NONE,
            severity = PrioritySeverity.GOOD,
            emoji = "🌸"
        )
    }

    fun buildDoctorVisitPrep(
        appointments: List<Appointment>,
        bpLogs: List<BloodPressureLog>,
        symptomLogs: List<SymptomLog>,
        adherenceLogs: List<MedicationAdherenceLog>,
        waterLogs: List<WaterLog>,
        jouriMemory: JouriMemoryProfile?,
        windowHours: Long = 48L,
        nowMillis: Long = System.currentTimeMillis()
    ): DoctorVisitPrepSummary? {
        val windowMs = windowHours * 3600_000L
        val upcoming = appointments
            .filter { !it.completed && it.dateTime > nowMillis && (it.dateTime - nowMillis) <= windowMs }
            .minByOrNull { it.dateTime }
            ?: return null

        val twoWeeksAgo = nowMillis - (14L * DAY_MS)
        val sevenDaysAgo = nowMillis - (7L * DAY_MS)

        val recentBp = bpLogs.filter { it.date >= twoWeeksAgo }.sortedByDescending { it.date }
        val latestBpText = recentBp.firstOrNull()?.let { "${it.systolic}/${it.diastolic}" }

        val topSymptoms = symptomLogs
            .filter { it.date >= twoWeeksAgo }
            .groupingBy { it.symptom.trim() }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(3)
            .map { it.key }

        val recentAdherence = adherenceLogs.filter { it.scheduledTime >= sevenDaysAgo }
        val adherencePct = if (recentAdherence.isNotEmpty()) {
            val taken = recentAdherence.count { it.status == "TAKEN" }
            ((taken * 100.0) / recentAdherence.size).roundToInt().coerceIn(0, 100)
        } else null

        val recentWater = waterLogs.filter { it.date >= sevenDaysAgo }
        val avgWater = if (recentWater.isNotEmpty()) recentWater.map { it.amountMl }.average().roundToInt() else 0

        val questions = jouriMemory?.doctorVisitPrepBullets?.takeIf { it.isNotEmpty() } ?: buildList {
            if (topSymptoms.isNotEmpty()) add("مناقشة الأعراض المتكررة: ${topSymptoms.joinToString("، ")}.")
            if (latestBpText != null) add("مراجعة آخر قياس للضغط ($latestBpText) وهل يحتاج أي تعديل.")
            if (isEmpty()) add("مراجعة القياسات الروتينية ومواعيد الفحوصات والفيتامينات القادمة.")
        }

        val hoursUntil = ((upcoming.dateTime - nowMillis) / 3600_000L).coerceAtLeast(1L)

        return DoctorVisitPrepSummary(
            appointmentId = upcoming.id,
            title = upcoming.title,
            doctorName = upcoming.doctorName,
            appointmentDateTime = upcoming.dateTime,
            hoursUntil = hoursUntil,
            recentBpCount = recentBp.size,
            latestBpText = latestBpText,
            topSymptoms = topSymptoms,
            medAdherencePct = adherencePct,
            avgWaterMl = avgWater,
            suggestedQuestions = questions
        )
    }
}
