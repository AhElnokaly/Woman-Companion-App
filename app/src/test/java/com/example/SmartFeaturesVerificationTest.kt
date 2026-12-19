package com.example

import com.example.data.Appointment
import com.example.data.BloodPressureLog
import com.example.data.DailyPriorityEngine
import com.example.data.EveningGapAnalyzer
import com.example.data.JouriActionParser
import com.example.data.JouriStructuredAction
import com.example.data.MedicationAdherenceLog
import com.example.data.MedicationLog
import com.example.data.NutritionLog
import com.example.data.OfflineColloquialParser
import com.example.data.PregnancyEntity
import com.example.data.PriorityActionType
import com.example.data.PrioritySeverity
import com.example.data.SleepLog
import com.example.data.StepLog
import com.example.data.SymptomLog
import com.example.data.WaterLog
import com.example.reminder.ReminderCategory
import com.example.reminder.ReminderScheduler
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
class SmartFeaturesVerificationTest {

    private fun timeAtToday(hour: Int, minute: Int = 0): Long {
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.MARCH)
            set(Calendar.DAY_OF_MONTH, 15)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    // --- OfflineColloquialParser tests ---

    @Test
    fun normalizeDigits_convertsArabicIndicAndPersianDigits() {
        assertEquals("3500", OfflineColloquialParser.normalizeDigits("٣٥٠٠"))
        assertEquals("6.5", OfflineColloquialParser.normalizeDigits("۶٫۵"))
    }

    @Test
    fun colloquialParser_parsesStepsWithArabicIndicDigits() {
        val action = OfflineColloquialParser.parseColloquialCommand("مشيت ٣٥٠٠ خطوة")
        assertEquals(JouriStructuredAction.AddSteps(3500), action)
    }

    @Test
    fun colloquialParser_parsesSleepHalfHourPhrase() {
        val action = OfflineColloquialParser.parseColloquialCommand("نمت ٦ ساعات ونص")
        assertEquals(JouriStructuredAction.AddSleep(6.5), action)
    }

    @Test
    fun colloquialParser_parsesWaterMlHalfLiterAndCups() {
        assertEquals(
            JouriStructuredAction.AddWater(300),
            OfflineColloquialParser.parseColloquialCommand("شربت 300 مل")
        )
        assertEquals(
            JouriStructuredAction.AddWater(500),
            OfflineColloquialParser.parseColloquialCommand("شربت نص لتر")
        )
        assertEquals(
            JouriStructuredAction.AddWater(500),
            OfflineColloquialParser.parseColloquialCommand("شربت 2 كوباية مية")
        )
    }

    @Test
    fun colloquialParser_parsesBloodPressureSlashAndArabicOn() {
        assertEquals(
            JouriStructuredAction.AddBloodPressure(120, 80),
            OfflineColloquialParser.parseColloquialCommand("قست الضغط ١٢٠/٨٠")
        )
        assertEquals(
            JouriStructuredAction.AddBloodPressure(135, 85),
            OfflineColloquialParser.parseColloquialCommand("ضغطي 135 على 85")
        )
    }

    @Test
    fun colloquialParser_parsesMedicationTakenAndSkipsFood() {
        val med = OfflineColloquialParser.parseColloquialCommand("أخدت فيتامين الحديد")
        assertTrue(med is JouriStructuredAction.MarkMedicationTaken)
        assertTrue((med as JouriStructuredAction.MarkMedicationTaken).medicationName.contains("حديد"))

        val food = OfflineColloquialParser.parseColloquialCommand("اخدت سندوتش جبنة")
        assertNull(food)
    }

    @Test
    fun colloquialParser_skipsQuestions() {
        assertNull(OfflineColloquialParser.parseColloquialCommand("هل لو مشيت 3000 خطوة كويس؟"))
        assertNull(OfflineColloquialParser.parseColloquialCommand("ينفع اشرب نص لتر مرة واحدة"))
    }

    // --- JouriActionParser extended actions ---

    @Test
    fun actionParser_parsesStepsSleepAndMedicationTakenTags() {
        val reply = """
            تم تسجيل طلباتكِ يا حبيبتي 🌸
            [ACTION:{"type":"steps","steps":2500}]
            [ACTION:{"type":"sleep","hours":7.5}]
            [ACTION:{"type":"medication_taken","name":"الفوليك"}]
        """.trimIndent()

        val parsed = JouriActionParser.extractAndStrip(reply)
        assertEquals(3, parsed.actions.size)
        assertEquals(JouriStructuredAction.AddSteps(2500), parsed.actions[0])
        assertEquals(JouriStructuredAction.AddSleep(7.5), parsed.actions[1])
        assertEquals(JouriStructuredAction.MarkMedicationTaken("الفوليك"), parsed.actions[2])
        assertTrue(!parsed.displayText.contains("[ACTION:"))
    }

    // --- DailyPriorityEngine tests ---

    @Test
    fun dailyPriority_prioritizesHighBloodPressureUrgently() {
        val now = timeAtToday(14, 0)
        val insight = DailyPriorityEngine.evaluate(
            pregnancy = PregnancyEntity(isPregnant = true),
            waterLogs = emptyList(),
            nutritionLogs = emptyList(),
            sleepLogs = emptyList(),
            symptomLogs = emptyList(),
            bpLogs = listOf(BloodPressureLog(date = now - 3600_000L, systolic = 148, diastolic = 94)),
            stepLogs = emptyList(),
            activeMedications = emptyList(),
            adherenceLogs = emptyList(),
            appointments = emptyList(),
            nowMillis = now
        )
        assertEquals("high_bp_alert", insight.id)
        assertEquals(PrioritySeverity.URGENT, insight.severity)
        assertEquals(PriorityActionType.OPEN_BP_LOG, insight.actionType)
    }

    @Test
    fun dailyPriority_linksShortSleepWithHeadache() {
        val now = timeAtToday(10, 0)
        val sleepEnd = now - 2 * 3600_000L
        val sleepStart = sleepEnd - 5 * 3600_000L
        val insight = DailyPriorityEngine.evaluate(
            pregnancy = PregnancyEntity(isPregnant = false),
            waterLogs = listOf(WaterLog(date = now, amountMl = 2500)),
            nutritionLogs = emptyList(),
            sleepLogs = listOf(SleepLog(date = sleepStart, startTime = sleepStart, endTime = sleepEnd, qualityScore = 55)),
            symptomLogs = listOf(SymptomLog(date = now - 3600_000L, symptom = "صداع نصفي", severity = 6)),
            bpLogs = emptyList(),
            stepLogs = emptyList(),
            activeMedications = emptyList(),
            adherenceLogs = emptyList(),
            appointments = emptyList(),
            nowMillis = now
        )
        assertEquals("sleep_headache_link", insight.id)
        assertEquals(PrioritySeverity.HIGH, insight.severity)
        assertEquals(PriorityActionType.OPEN_BP_LOG, insight.actionType)
    }

    @Test
    fun dailyPriority_flagsDoctorPrepWithin24hAndBuildsSummary() {
        val now = timeAtToday(12, 0)
        val apptTime = now + 18 * 3600_000L
        val appointments = listOf(Appointment(id = 7, dateTime = apptTime, title = "متابعة السونار", doctorName = "سارة"))
        val bpLogs = listOf(BloodPressureLog(date = now - 2 * 3600_000L, systolic = 118, diastolic = 76))
        val symptoms = listOf(
            SymptomLog(date = now - 24 * 3600_000L, symptom = "غثيان صباحي", severity = 5),
            SymptomLog(date = now - 12 * 3600_000L, symptom = "غثيان صباحي", severity = 4)
        )
        val adherence = listOf(
            MedicationAdherenceLog(medicationId = 1, scheduledTime = now - 3600_000L, status = "TAKEN"),
            MedicationAdherenceLog(medicationId = 1, scheduledTime = now - 24 * 3600_000L, status = "MISSED")
        )

        val insight = DailyPriorityEngine.evaluate(
            pregnancy = PregnancyEntity(isPregnant = true),
            waterLogs = listOf(WaterLog(date = now, amountMl = 2500)),
            nutritionLogs = emptyList(),
            sleepLogs = emptyList(),
            symptomLogs = symptoms,
            bpLogs = bpLogs,
            stepLogs = emptyList(),
            activeMedications = emptyList(),
            adherenceLogs = adherence,
            appointments = appointments,
            nowMillis = now
        )
        assertEquals("doctor_prep_24h", insight.id)
        assertEquals(PriorityActionType.OPEN_DOCTOR_REPORT, insight.actionType)

        val prep = DailyPriorityEngine.buildDoctorVisitPrep(
            appointments = appointments,
            bpLogs = bpLogs,
            symptomLogs = symptoms,
            adherenceLogs = adherence,
            waterLogs = listOf(WaterLog(date = now, amountMl = 1800)),
            jouriMemory = null,
            windowHours = 48L,
            nowMillis = now
        )
        assertNotNull(prep)
        assertEquals("118/76", prep?.latestBpText)
        assertEquals(50, prep?.medAdherencePct)
        assertEquals(listOf("غثيان صباحي"), prep?.topSymptoms)
    }

    @Test
    fun dailyPriority_linksLowIronWithFatigue() {
        val now = timeAtToday(11, 0)
        val insight = DailyPriorityEngine.evaluate(
            pregnancy = PregnancyEntity(isPregnant = true),
            waterLogs = listOf(WaterLog(date = now, amountMl = 2000)),
            nutritionLogs = listOf(
                NutritionLog(date = now - 24 * 3600_000L, mealType = "Lunch", description = "مكرونة", calories = 500, ironMg = 2.0),
                NutritionLog(date = now - 48 * 3600_000L, mealType = "Dinner", description = "جبنة", calories = 300, ironMg = 1.0)
            ),
            sleepLogs = emptyList(),
            symptomLogs = listOf(SymptomLog(date = now - 3600_000L, symptom = "إرهاق وتعب", severity = 7)),
            bpLogs = emptyList(),
            stepLogs = emptyList(),
            activeMedications = emptyList(),
            adherenceLogs = emptyList(),
            appointments = emptyList(),
            nowMillis = now
        )
        assertEquals("iron_fatigue_link", insight.id)
        assertEquals(PriorityActionType.OPEN_NUTRITION, insight.actionType)
    }

    @Test
    fun dailyPriority_returnsBalancedDayWhenAllMetricsHealthy() {
        val now = timeAtToday(18, 0)
        val startOfDay = timeAtToday(0, 0)
        val med = MedicationLog(id = 1, name = "حمض الفوليك", timesPerDay = 1, isActive = true)
        val insight = DailyPriorityEngine.evaluate(
            pregnancy = PregnancyEntity(isPregnant = false),
            waterLogs = listOf(WaterLog(date = startOfDay + 3600_000L, amountMl = 2500)),
            nutritionLogs = listOf(NutritionLog(date = startOfDay + 3600_000L, mealType = "Lunch", description = "فراخ وسلطة", calories = 650, ironMg = 15.0)),
            sleepLogs = listOf(SleepLog(date = startOfDay, startTime = startOfDay - 8 * 3600_000L, endTime = startOfDay, qualityScore = 90)),
            symptomLogs = emptyList(),
            bpLogs = listOf(BloodPressureLog(date = startOfDay + 3600_000L, systolic = 115, diastolic = 75)),
            stepLogs = listOf(StepLog(date = startOfDay, steps = 5200)),
            activeMedications = listOf(med),
            adherenceLogs = listOf(MedicationAdherenceLog(medicationId = 1, scheduledTime = startOfDay + 3600_000L, status = "TAKEN")),
            appointments = emptyList(),
            nowMillis = now
        )
        assertEquals("balanced_day", insight.id)
        assertEquals(PrioritySeverity.GOOD, insight.severity)
        assertEquals(PriorityActionType.NONE, insight.actionType)
    }

    // --- EveningGapAnalyzer tests ---

    @Test
    fun eveningGapAnalyzer_returnsNullWhenDayIsCompleteAndNoAppointment() {
        val now = timeAtToday(20, 30)
        val startOfDay = timeAtToday(0, 0)
        val med = MedicationLog(id = 1, name = "الحديد", timesPerDay = 1, isActive = true)

        val summary = EveningGapAnalyzer.analyzeTodayGaps(
            pregnancy = PregnancyEntity(isPregnant = false, hasHighBp = true),
            waterLogs = listOf(WaterLog(date = startOfDay + 1000L, amountMl = 2000)),
            nutritionLogs = listOf(NutritionLog(date = startOfDay + 1000L, mealType = "Lunch", description = "عدس", calories = 450)),
            bpLogs = listOf(BloodPressureLog(date = startOfDay + 2000L, systolic = 118, diastolic = 78)),
            activeMedications = listOf(med),
            adherenceLogs = listOf(MedicationAdherenceLog(medicationId = 1, scheduledTime = startOfDay + 3000L, status = "TAKEN")),
            appointments = emptyList(),
            nowMillis = now
        )
        assertNull(summary)
    }

    @Test
    fun eveningGapAnalyzer_reportsMissingGapsConcisely() {
        val now = timeAtToday(20, 30)
        val med = MedicationLog(id = 2, name = "الفوليك", timesPerDay = 1, isActive = true)

        val summary = EveningGapAnalyzer.analyzeTodayGaps(
            pregnancy = PregnancyEntity(isPregnant = true, hasHighBp = true),
            waterLogs = listOf(WaterLog(date = now - 3600_000L, amountMl = 500)),
            nutritionLogs = emptyList(),
            bpLogs = emptyList(),
            activeMedications = listOf(med),
            adherenceLogs = emptyList(),
            appointments = emptyList(),
            nowMillis = now
        )
        assertNotNull(summary)
        assertEquals(4, summary?.gaps?.size)
        assertTrue(summary!!.notificationBody.contains("قياس ضغط الدم"))
        assertTrue(summary.notificationBody.contains("الفوليك"))
    }

    @Test
    fun eveningGapAnalyzer_notifiesForImminentAppointmentEvenWithZeroGaps() {
        val now = timeAtToday(20, 30)
        val startOfDay = timeAtToday(0, 0)
        val summary = EveningGapAnalyzer.analyzeTodayGaps(
            pregnancy = PregnancyEntity(isPregnant = false),
            waterLogs = listOf(WaterLog(date = startOfDay + 1000L, amountMl = 2500)),
            nutritionLogs = listOf(NutritionLog(date = startOfDay + 1000L, mealType = "Lunch", description = "مشويات", calories = 550)),
            bpLogs = emptyList(),
            activeMedications = emptyList(),
            adherenceLogs = emptyList(),
            appointments = listOf(Appointment(id = 9, dateTime = now + 12 * 3600_000L, title = "كشف دوري")),
            nowMillis = now
        )
        assertNotNull(summary)
        assertTrue(summary!!.gaps.isEmpty())
        assertTrue(summary.hasImminentAppointment)
        assertEquals(4, summary.targetTab)
        assertEquals("appointments", summary.targetSubScreen)
    }

    // --- ReminderScheduler category mapping ---

    @Test
    fun reminderScheduler_mapsEveningGapAndHydrationBoostIds() {
        assertEquals(
            ReminderCategory.EVENING_GAP,
            ReminderScheduler.inferCategory(ReminderScheduler.EVENING_GAP_NOTIFICATION_ID, 0)
        )
        assertEquals(
            ReminderScheduler.EVENING_GAP_NOTIFICATION_ID,
            ReminderScheduler.resolveNotificationDisplayId(
                ReminderScheduler.EVENING_GAP_NOTIFICATION_ID,
                ReminderCategory.EVENING_GAP
            )
        )
        assertEquals(
            ReminderCategory.WATER,
            ReminderScheduler.inferCategory(ReminderScheduler.HYDRATION_BOOST_NOTIFICATION_ID, 0)
        )
    }
}
