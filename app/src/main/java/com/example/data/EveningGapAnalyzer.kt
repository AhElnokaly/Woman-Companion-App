package com.example.data

import com.example.viewmodel.WomanCompanionCalculators
import java.util.Calendar

data class EveningGapSummary(
    val gaps: List<String>,
    val hasImminentAppointment: Boolean,
    val notificationTitle: String,
    val notificationBody: String,
    val targetTab: Int,
    val targetSubScreen: String? = null
)

object EveningGapAnalyzer {
    private const val DAY_MS = 24L * 3600_000L

    fun analyzeTodayGaps(
        pregnancy: PregnancyEntity?,
        waterLogs: List<WaterLog>,
        nutritionLogs: List<NutritionLog>,
        bpLogs: List<BloodPressureLog>,
        activeMedications: List<MedicationLog>,
        adherenceLogs: List<MedicationAdherenceLog>,
        appointments: List<Appointment>,
        extraWaterFromWeatherMl: Int = 0,
        nowMillis: Long = System.currentTimeMillis()
    ): EveningGapSummary? {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayStart = cal.timeInMillis

        val gaps = mutableListOf<String>()
        var targetTab = 0
        var targetSubScreen: String? = null

        // 1. Check BP gap for users with BP history or prior high readings
        val needsBpTracking = pregnancy?.hasHighBp == true ||
            pregnancy?.hasLowBp == true ||
            bpLogs.any { it.systolic >= 140 || it.diastolic >= 90 }
        val todayBpLogged = bpLogs.any { it.date >= todayStart }
        if (needsBpTracking && !todayBpLogged) {
            gaps.add("قياس ضغط الدم")
            targetTab = 3
        }

        // 2. Check remaining active medication doses today
        val takenTodayByMed = adherenceLogs
            .filter { it.scheduledTime >= todayStart && it.status == "TAKEN" }
            .groupingBy { it.medicationId }
            .eachCount()
        val missingMeds = activeMedications.filter { med ->
            (takenTodayByMed[med.id] ?: 0) < med.timesPerDay.coerceAtLeast(1)
        }
        if (missingMeds.isNotEmpty()) {
            gaps.add(
                if (missingMeds.size == 1) "جرعة ${missingMeds.first().name}"
                else "${missingMeds.size} جرعات دوائية"
            )
            if (targetTab == 0) targetTab = 3
        }

        // 3. Check significant water deficit (< 60% of daily target)
        val waterTarget = WomanCompanionCalculators.getWaterTarget(
            isPregnant = pregnancy?.isPregnant == true,
            extraWaterMl = extraWaterFromWeatherMl
        ).coerceAtLeast(1500)
        val todayWaterMl = waterLogs.filter { it.date >= todayStart }.sumOf { it.amountMl }
        if (todayWaterMl < (waterTarget * 0.6).toInt()) {
            val remainingMl = (waterTarget - todayWaterMl).coerceAtLeast(0)
            gaps.add("الماء (متبقي $remainingMl مل)")
            if (targetTab == 0) targetTab = 2
        }

        // 4. Check no meal logged today
        val todayMealsCount = nutritionLogs.count { it.date >= todayStart }
        if (todayMealsCount == 0) {
            gaps.add("وجبات اليوم")
            if (targetTab == 0) targetTab = 2
        }

        // 5. Check imminent doctor appointment within 24h
        val imminentAppt = appointments
            .filter { !it.completed && it.dateTime > nowMillis && (it.dateTime - nowMillis) <= DAY_MS }
            .minByOrNull { it.dateTime }

        if (gaps.isEmpty() && imminentAppt == null) {
            return null // Everything done — stay completely silent!
        }

        val title = if (imminentAppt != null && gaps.isEmpty()) {
            "تقرير موعد طبيبتكِ جاهز 📋"
        } else {
            "مراجعة سريعة لنواقص اليوم 🌸"
        }

        val body = buildString {
            if (gaps.isNotEmpty()) {
                append("يتبقى لتكملي يومكِ: ${gaps.joinToString(" • ")}.")
            }
            if (imminentAppt != null) {
                if (isNotEmpty()) append(" ")
                append("وموعدكِ «${imminentAppt.title}» غداً — تقريركِ الطبي جاهز!")
                if (gaps.isEmpty()) {
                    targetTab = 4
                    targetSubScreen = "appointments"
                }
            }
        }

        return EveningGapSummary(
            gaps = gaps,
            hasImminentAppointment = imminentAppt != null,
            notificationTitle = title,
            notificationBody = body,
            targetTab = targetTab,
            targetSubScreen = targetSubScreen
        )
    }
}
