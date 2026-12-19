package com.example

import com.example.data.FoodMedInteractionEngine
import com.example.data.MedicationAdherenceLog
import com.example.data.MedicationLog
import com.example.data.MorningPulseEngine
import com.example.data.NutritionLog
import com.example.data.PregnancyEntity
import com.example.data.SleepLog
import com.example.data.StepLog
import com.example.data.WaterLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NextSmartFeaturesTest {

    private fun timeOnDay(day: Int, hour: Int, minute: Int = 0): Long {
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.MARCH)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    // --- FoodMedInteractionEngine tests ---

    @Test
    fun interaction_detectsTeaLoggedSoonAfterIronDose() {
        val now = timeOnDay(15, 13, 0)
        val iron = MedicationLog(id = 1, name = "فيتامين الحديد (فيروجلوبين)", isActive = true)
        val adherence = listOf(
            MedicationAdherenceLog(
                medicationId = 1,
                scheduledTime = now - 40 * 60_000L,
                actualTime = now - 40 * 60_000L,
                status = "TAKEN"
            )
        )

        val alert = FoodMedInteractionEngine.checkAfterMealLogged(
            mealDescription = "كوباية شاي بلبن",
            recentAdherenceLogs = adherence,
            allMedications = listOf(iron),
            nowMillis = now
        )
        assertNotNull(alert)
        assertEquals(120, alert?.recommendedGapMinutes)
        assertTrue(alert!!.title.contains("الحديد"))
    }

    @Test
    fun interaction_returnsNullWhenGapExceedsTwoHours() {
        val now = timeOnDay(15, 16, 0)
        val iron = MedicationLog(id = 1, name = "حديد", isActive = true)
        val adherence = listOf(
            MedicationAdherenceLog(
                medicationId = 1,
                scheduledTime = now - 180 * 60_000L,
                actualTime = now - 180 * 60_000L,
                status = "TAKEN"
            )
        )

        val alert = FoodMedInteractionEngine.checkAfterMealLogged(
            mealDescription = "شاي بالنعناع",
            recentAdherenceLogs = adherence,
            allMedications = listOf(iron),
            nowMillis = now
        )
        assertNull(alert)
    }

    @Test
    fun interaction_detectsIronAndCalciumSupplementClash() {
        val now = timeOnDay(15, 14, 0)
        val iron = MedicationLog(id = 1, name = "فروز حديد", isActive = true)
        val calcium = MedicationLog(id = 2, name = "اوستيوكير كالسيوم", isActive = true)
        val adherence = listOf(
            MedicationAdherenceLog(
                medicationId = 2,
                scheduledTime = now - 30 * 60_000L,
                actualTime = now - 30 * 60_000L,
                status = "TAKEN"
            )
        )

        val alert = FoodMedInteractionEngine.checkAfterMedicationTaken(
            medication = iron,
            recentNutritionLogs = emptyList(),
            recentAdherenceLogs = adherence,
            allMedications = listOf(iron, calcium),
            nowMillis = now
        )
        assertNotNull(alert)
        assertTrue(alert!!.isSevere)
        assertEquals(120, alert.recommendedGapMinutes)
    }

    @Test
    fun interaction_detectsIronTakenAfterDairyMeal() {
        val now = timeOnDay(15, 10, 0)
        val iron = MedicationLog(id = 1, name = "فيروجلوبين", isActive = true)
        val meals = listOf(
            NutritionLog(
                date = now - 25 * 60_000L,
                mealType = "Breakfast",
                description = "جبنة قريش مع لبن",
                calories = 280,
                calciumMg = 250.0
            )
        )

        val alert = FoodMedInteractionEngine.checkAfterMedicationTaken(
            medication = iron,
            recentNutritionLogs = meals,
            recentAdherenceLogs = emptyList(),
            allMedications = listOf(iron),
            nowMillis = now
        )
        assertNotNull(alert)
        assertEquals(120, alert?.recommendedGapMinutes)
    }

    @Test
    fun interaction_detectsThyroidGapWithDairyOrIron() {
        val now = timeOnDay(15, 9, 0)
        val thyroid = MedicationLog(id = 5, name = "التروكسين 50", isActive = true)
        val iron = MedicationLog(id = 6, name = "حديد", isActive = true)
        val adherence = listOf(
            MedicationAdherenceLog(
                medicationId = 5,
                scheduledTime = now - 120 * 60_000L,
                actualTime = now - 120 * 60_000L,
                status = "TAKEN"
            )
        )

        val alert = FoodMedInteractionEngine.checkAfterMedicationTaken(
            medication = iron,
            recentNutritionLogs = emptyList(),
            recentAdherenceLogs = adherence,
            allMedications = listOf(thyroid, iron),
            nowMillis = now
        )
        assertNotNull(alert)
        assertTrue(alert!!.isSevere)
        assertEquals(240, alert.recommendedGapMinutes)
    }

    @Test
    fun interaction_ignoresSafeVitaminCMealWithIron() {
        val now = timeOnDay(15, 14, 0)
        val iron = MedicationLog(id = 1, name = "حديد", isActive = true)
        val adherence = listOf(
            MedicationAdherenceLog(
                medicationId = 1,
                scheduledTime = now - 15 * 60_000L,
                actualTime = now - 15 * 60_000L,
                status = "TAKEN"
            )
        )

        val alert = FoodMedInteractionEngine.checkAfterMealLogged(
            mealDescription = "برتقال مع سلطة خضراء",
            recentAdherenceLogs = adherence,
            allMedications = listOf(iron),
            nowMillis = now
        )
        assertNull(alert)
    }

    // --- MorningPulseEngine tests ---

    @Test
    fun morningPulse_hiddenOutsideMorningWindow() {
        val evening = timeOnDay(15, 18, 0)
        val pulse = MorningPulseEngine.evaluate(
            pregnancy = PregnancyEntity(isPregnant = false),
            sleepLogs = emptyList(),
            waterLogs = emptyList(),
            stepLogs = emptyList(),
            nowMillis = evening
        )
        assertNull(pulse)
    }

    @Test
    fun morningPulse_lowersStepsAndBoostsHydrationAfterShortSleep() {
        val morning = timeOnDay(15, 8, 30)
        val sleepEnd = timeOnDay(15, 6, 30)
        val sleepStart = sleepEnd - (5L * 3600_000L) // 5 hours
        val priorEnd = timeOnDay(14, 7, 0)
        val priorStart = priorEnd - (8L * 3600_000L) // 8 hours baseline

        val pulse = MorningPulseEngine.evaluate(
            pregnancy = PregnancyEntity(isPregnant = true),
            sleepLogs = listOf(
                SleepLog(id = 2, date = sleepStart, startTime = sleepStart, endTime = sleepEnd, qualityScore = 55),
                SleepLog(id = 1, date = priorStart, startTime = priorStart, endTime = priorEnd, qualityScore = 88)
            ),
            waterLogs = listOf(WaterLog(date = timeOnDay(14, 15, 0), amountMl = 1600)),
            stepLogs = listOf(StepLog(date = timeOnDay(14, 0, 0), steps = 4200)),
            baseDailyStepTarget = 6000,
            nowMillis = morning
        )
        assertNotNull(pulse)
        assertEquals("طاقة هادئة", pulse?.energyLabel)
        assertEquals(4500, pulse?.flexibleStepTarget) // 75% of 6000
        assertTrue(pulse!!.sleepComparisonText.contains("5.0"))
        assertTrue(pulse.yesterdaySummaryText!!.contains("1600"))
    }

    @Test
    fun morningPulse_encouragesActiveTargetAfterGreatSleepAndActiveYesterday() {
        val morning = timeOnDay(15, 7, 45)
        val sleepEnd = timeOnDay(15, 7, 0)
        val sleepStart = sleepEnd - (8L * 3600_000L)
        val priorEnd = timeOnDay(14, 7, 0)
        val priorStart = priorEnd - (6.5 * 3600_000.0).toLong()

        val pulse = MorningPulseEngine.evaluate(
            pregnancy = PregnancyEntity(isPregnant = false),
            sleepLogs = listOf(
                SleepLog(id = 2, date = sleepStart, startTime = sleepStart, endTime = sleepEnd, qualityScore = 92),
                SleepLog(id = 1, date = priorStart, startTime = priorStart, endTime = priorEnd, qualityScore = 75)
            ),
            waterLogs = listOf(WaterLog(date = timeOnDay(14, 12, 0), amountMl = 2200)),
            stepLogs = listOf(StepLog(date = timeOnDay(14, 0, 0), steps = 6500)),
            baseDailyStepTarget = 6000,
            nowMillis = morning
        )
        assertNotNull(pulse)
        assertEquals("طاقة عالية", pulse?.energyLabel)
        assertEquals(6500, pulse?.flexibleStepTarget) // +500 boost since yesterday hit goal
    }

    @Test
    fun morningPulse_ignoresYesterdayMorningStaleSleepSession() {
        val morning = timeOnDay(15, 8, 0)
        val staleEnd = timeOnDay(14, 7, 0) // yesterday morning (> 24h ago)
        val staleStart = staleEnd - (5L * 3600_000L)

        val pulse = MorningPulseEngine.evaluate(
            pregnancy = PregnancyEntity(isPregnant = false),
            sleepLogs = listOf(
                SleepLog(id = 1, date = staleStart, startTime = staleStart, endTime = staleEnd, qualityScore = 50)
            ),
            waterLogs = emptyList(),
            stepLogs = emptyList(),
            baseDailyStepTarget = 6000,
            nowMillis = morning
        )
        assertNotNull(pulse)
        assertTrue(pulse!!.sleepComparisonText.contains("سجّلي ساعات نومكِ"))
        assertEquals(6000, pulse.flexibleStepTarget)
    }

    // --- HealthTrendsAnalyzer & Interaction Gap reminder tests ---

    @Test
    fun trends_builds7And30DayAlignedSeriesAndDetectsShortSleepCorrelation() {
        val now = timeOnDay(15, 18, 0)
        val d1End = timeOnDay(15, 7, 0)
        val d2End = timeOnDay(14, 7, 0)
        val d3End = timeOnDay(13, 7, 0)

        val summary7 = com.example.data.HealthTrendsAnalyzer.buildTrends(
            days = 7,
            waterLogs = listOf(
                WaterLog(date = timeOnDay(15, 10, 0), amountMl = 1800),
                WaterLog(date = timeOnDay(14, 10, 0), amountMl = 1200)
            ),
            sleepLogs = listOf(
                SleepLog(id = 1, date = d1End, startTime = d1End - 5L * 3600_000L, endTime = d1End, qualityScore = 50),
                SleepLog(id = 2, date = d2End, startTime = d2End - 5L * 3600_000L, endTime = d2End, qualityScore = 55),
                SleepLog(id = 3, date = d3End, startTime = d3End - 8L * 3600_000L, endTime = d3End, qualityScore = 90)
            ),
            bpLogs = listOf(
                com.example.data.BloodPressureLog(date = timeOnDay(15, 9, 0), systolic = 120, diastolic = 80),
                com.example.data.BloodPressureLog(date = timeOnDay(14, 9, 0), systolic = 130, diastolic = 86)
            ),
            symptomLogs = listOf(
                com.example.data.SymptomLog(date = timeOnDay(15, 11, 0), symptom = "صداع", severity = 6),
                com.example.data.SymptomLog(date = timeOnDay(14, 11, 0), symptom = "دوخة", severity = 5)
            ),
            nowMillis = now
        )

        assertEquals(7, summary7.points.size)
        assertEquals(1500, summary7.avgWaterMl)
        assertEquals(6.0, summary7.avgSleepHours, 0.05)
        assertEquals("125/83", summary7.avgBpText)
        assertEquals(2, summary7.headacheDays)
        assertTrue(summary7.insightLine.contains("قلة النوم"))

        val summary30 = com.example.data.HealthTrendsAnalyzer.buildTrends(
            days = 30,
            waterLogs = emptyList(),
            sleepLogs = emptyList(),
            bpLogs = emptyList(),
            symptomLogs = emptyList(),
            nowMillis = now
        )
        assertEquals(30, summary30.points.size)
        assertNull(summary30.avgBpText)
    }

    @Test
    fun reminderScheduler_mapsInteractionGapNotificationId() {
        assertEquals(
            com.example.reminder.ReminderCategory.INTERACTION_GAP,
            com.example.reminder.ReminderScheduler.inferCategory(
                com.example.reminder.ReminderScheduler.INTERACTION_GAP_NOTIFICATION_ID,
                0
            )
        )
        assertEquals(
            com.example.reminder.ReminderScheduler.INTERACTION_GAP_NOTIFICATION_ID,
            com.example.reminder.ReminderScheduler.resolveNotificationDisplayId(
                com.example.reminder.ReminderScheduler.INTERACTION_GAP_NOTIFICATION_ID,
                com.example.reminder.ReminderCategory.INTERACTION_GAP
            )
        )
    }
}
