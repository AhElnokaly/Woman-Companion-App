package com.example.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

data class DailyTrendPoint(
    val dayStartMillis: Long,
    val label: String,
    val waterMl: Int = 0,
    val sleepHours: Double = 0.0,
    val maxBpSystolic: Int? = null,
    val maxBpDiastolic: Int? = null,
    val maxSymptomSeverity: Int = 0
)

data class HealthTrendsSummary(
    val days: Int,
    val points: List<DailyTrendPoint>,
    val avgWaterMl: Int,
    val avgSleepHours: Double,
    val avgBpText: String?,
    val headacheDays: Int,
    val insightLine: String
)

object HealthTrendsAnalyzer {
    private const val DAY_MS = 24L * 3600_000L

    fun buildTrends(
        days: Int,
        waterLogs: List<WaterLog>,
        sleepLogs: List<SleepLog>,
        bpLogs: List<BloodPressureLog>,
        symptomLogs: List<SymptomLog>,
        nowMillis: Long = System.currentTimeMillis()
    ): HealthTrendsSummary {
        val safeDays = if (days <= 7) 7 else 30
        val todayStart = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val labelFmt = if (safeDays == 7) {
            SimpleDateFormat("EEE", Locale.forLanguageTag("ar"))
        } else {
            SimpleDateFormat("d/M", Locale.US)
        }

        val points = (safeDays - 1 downTo 0).map { offset ->
            val start = todayStart - (offset * DAY_MS)
            val end = start + DAY_MS
            val dayWater = waterLogs.filter { it.date in start until end }.sumOf { it.amountMl }
            val daySleep = sleepLogs
                .filter { it.endTime in start until end && it.endTime > it.startTime }
                .sumOf { ((it.endTime - it.startTime) / 3600_000.0).coerceIn(0.0, 16.0) }
            val dayBp = bpLogs.filter { it.date in start until end }.maxByOrNull { it.systolic }
            val daySeverity = symptomLogs.filter { it.date in start until end }.maxOfOrNull { it.severity } ?: 0

            DailyTrendPoint(
                dayStartMillis = start,
                label = labelFmt.format(java.util.Date(start)),
                waterMl = dayWater,
                sleepHours = daySleep,
                maxBpSystolic = dayBp?.systolic,
                maxBpDiastolic = dayBp?.diastolic,
                maxSymptomSeverity = daySeverity
            )
        }

        val waterDays = points.filter { it.waterMl > 0 }
        val avgWater = if (waterDays.isNotEmpty()) waterDays.map { it.waterMl }.average().roundToInt() else 0

        val sleepDays = points.filter { it.sleepHours > 0.0 }
        val avgSleep = if (sleepDays.isNotEmpty()) sleepDays.map { it.sleepHours }.average() else 0.0

        val bpDays = points.filter { it.maxBpSystolic != null && it.maxBpDiastolic != null }
        val avgBpText = if (bpDays.isNotEmpty()) {
            val sys = bpDays.mapNotNull { it.maxBpSystolic }.average().roundToInt()
            val dia = bpDays.mapNotNull { it.maxBpDiastolic }.average().roundToInt()
            "$sys/$dia"
        } else null

        val headacheDays = (safeDays - 1 downTo 0).count { offset ->
            val start = todayStart - (offset * DAY_MS)
            val end = start + DAY_MS
            symptomLogs.any {
                it.date in start until end &&
                    (it.symptom.contains("صداع") || it.symptom.contains("دوخ") || it.symptom.contains("دوار"))
            }
        }

        val shortSleepSymptomDays = points.count { it.sleepHours in 0.1..5.9 && it.maxSymptomSeverity >= 4 }
        val insightLine = when {
            shortSleepSymptomDays >= 2 ->
                "لوحظ تزامن قلة النوم (< 6 س) مع أعراض متوسطة/شديدة في $shortSleepSymptomDays أيام."
            bpDays.any { (it.maxBpSystolic ?: 0) >= 140 || (it.maxBpDiastolic ?: 0) >= 90 } ->
                "يوجد قياس ضغط مرتفع خلال الفترة — يُفضّل مشاركة هذا الرسم مع طبيبتكِ."
            waterDays.size >= 3 && avgWater < 1600 ->
                "متوسط الترطيب منخفض ($avgWater مل/يوم) — زيادته تساعد على تقليل الصداع والإرهاق."
            avgSleep >= 7.0 && avgWater >= 1800 ->
                "إيقاعكِ الصحي ممتاز ومتوازن خلال آخر $safeDays يوماً ✨"
            else ->
                "واصلي تسجيل النوم والماء والضغط لاكتشاف علاقات أوضح بمرور الأيام 🌸"
        }

        return HealthTrendsSummary(
            days = safeDays,
            points = points,
            avgWaterMl = avgWater,
            avgSleepHours = avgSleep,
            avgBpText = avgBpText,
            headacheDays = headacheDays,
            insightLine = insightLine
        )
    }
}
