package com.example.data

import com.example.viewmodel.WomanCompanionCalculators
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

data class MorningPulseSummary(
    val headline: String,
    val sleepComparisonText: String,
    val yesterdaySummaryText: String?,
    val flexibleWaterTargetMl: Int,
    val flexibleStepTarget: Int,
    val energyLabel: String,
    val emoji: String
)

object MorningPulseEngine {
    private const val DAY_MS = 24L * 3600_000L

    fun evaluate(
        pregnancy: PregnancyEntity?,
        sleepLogs: List<SleepLog>,
        waterLogs: List<WaterLog>,
        stepLogs: List<StepLog>,
        baseDailyStepTarget: Int = 6000,
        extraWaterFromWeatherMl: Int = 0,
        nowMillis: Long = System.currentTimeMillis(),
        forceShowOutsideMorning: Boolean = false
    ): MorningPulseSummary? {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val currentHour = cal.get(Calendar.HOUR_OF_DAY)
        if (!forceShowOutsideMorning && currentHour !in 4..11) {
            return null
        }

        val todayStart = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val yesterdayStart = todayStart - DAY_MS
        val sevenDaysAgo = todayStart - (7L * DAY_MS)

        val baseWaterTarget = WomanCompanionCalculators.getWaterTarget(
            isPregnant = pregnancy?.isPregnant == true,
            extraWaterMl = extraWaterFromWeatherMl
        ).coerceAtLeast(1500)

        // Compare latest sleep (ended today or late last night) to previous 7-day average (excluding latest)
        val sortedSleep = sleepLogs.filter { it.endTime > it.startTime }.sortedByDescending { it.endTime }
        val lastNightCutoff = todayStart - (4L * 3600_000L)
        val latestSleep = sortedSleep.firstOrNull { it.endTime >= lastNightCutoff }
        val latestSleepHours = latestSleep?.let { ((it.endTime - it.startTime) / 3600_000.0).coerceIn(0.5, 16.0) }

        val priorSleeps = sortedSleep.filter {
            it.id != latestSleep?.id && it.endTime in sevenDaysAgo until (latestSleep?.endTime ?: todayStart)
        }
        val baselineSleepHours = if (priorSleeps.isNotEmpty()) {
            priorSleeps.map { (it.endTime - it.startTime) / 3600_000.0 }.average()
        } else 7.5

        val yesterdayWaterMl = waterLogs.filter { it.date in yesterdayStart until todayStart }.sumOf { it.amountMl }
        val yesterdaySteps = stepLogs.filter { it.date in yesterdayStart until todayStart }.sumOf { it.steps }

        // If user has literally zero recent data at all, still offer a welcoming morning pulse card
        val sleepComparisonText = if (latestSleepHours != null) {
            val latestTxt = String.format(Locale.US, "%.1f", latestSleepHours)
            val delta = latestSleepHours - baselineSleepHours
            when {
                delta >= 0.4 -> "نومكِ الليلة $latestTxt س (+${String.format(Locale.US, "%.1f", delta)} س عن معتادكِ) — طاقة ممتازة!"
                delta <= -0.4 -> "نومكِ الليلة $latestTxt س (${String.format(Locale.US, "%.1f", abs(delta))} س أقل من معتادكِ) — خدي يومكِ بهدوء."
                else -> "نومكِ الليلة $latestTxt س — قريب من إيقاعكِ المعتاد."
            }
        } else {
            "سجّلي ساعات نومكِ الليلة لتقارن جوري طاقتكِ يومياً."
        }

        val yesterdayParts = buildList {
            if (yesterdayWaterMl > 0) add("💧 ماء أمس: $yesterdayWaterMl مل")
            if (yesterdaySteps > 0) add("🚶 خطوات أمس: $yesterdaySteps")
        }
        val yesterdaySummaryText = yesterdayParts.takeIf { it.isNotEmpty() }?.joinToString("  •  ")

        val safeBaseSteps = baseDailyStepTarget.coerceIn(2000, 20000)
        val (flexWater, flexSteps, headline, energyLabel, emoji) = when {
            latestSleepHours != null && latestSleepHours < 6.0 -> {
                val gentleSteps = ((safeBaseSteps * 0.75) / 500.0).roundToInt() * 500
                FiveTuple(
                    baseWaterTarget + 250,
                    gentleSteps.coerceAtLeast(2500),
                    "صباح هادئ لكِ — يوم خفيف اليوم 🌿",
                    "طاقة هادئة",
                    "🌙"
                )
            }
            latestSleepHours != null && latestSleepHours >= 7.5 -> {
                val boostedSteps = if (yesterdaySteps >= safeBaseSteps) safeBaseSteps + 500 else safeBaseSteps
                FiveTuple(
                    baseWaterTarget,
                    boostedSteps.coerceAtMost(20000),
                    "صباح النشاط — طاقتكِ اليوم عالية ✨",
                    "طاقة عالية",
                    "☀️"
                )
            }
            else -> {
                val extraHydration = if (yesterdayWaterMl in 1 until (baseWaterTarget * 0.7).toInt()) 250 else 0
                FiveTuple(
                    baseWaterTarget + extraHydration,
                    safeBaseSteps,
                    "نبض صباحكِ جاهز ليوم متوازن 🌸",
                    "توازن جيد",
                    "🌤️"
                )
            }
        }

        return MorningPulseSummary(
            headline = headline,
            sleepComparisonText = sleepComparisonText,
            yesterdaySummaryText = yesterdaySummaryText,
            flexibleWaterTargetMl = flexWater,
            flexibleStepTarget = flexSteps,
            energyLabel = energyLabel,
            emoji = emoji
        )
    }

    private data class FiveTuple(
        val water: Int,
        val steps: Int,
        val headline: String,
        val energyLabel: String,
        val emoji: String
    )
}
