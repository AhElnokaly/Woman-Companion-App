package com.example

import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Bundle
import androidx.test.core.app.ApplicationProvider
import com.example.data.Appointment
import com.example.data.MedicationAdherenceLog
import com.example.data.MedicationLog
import com.example.data.PeriodLog
import com.example.data.PregnancyEntity
import com.example.data.SleepLog
import com.example.data.StepLog
import com.example.data.SymptomLog
import com.example.data.WaterLog
import com.example.widget.WidgetConfig
import com.example.widget.WidgetConfigStore
import com.example.widget.WidgetDataResolver
import com.example.widget.WidgetDisplayMode
import com.example.widget.WomanCompanionAppWidget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class WidgetEnhancementsTest {

    private fun timeAt(hour: Int, minute: Int = 0, dayOffset: Int = 0): Long {
        return Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 15, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, dayOffset)
        }.timeInMillis
    }

    @Test
    fun nextMedication_picksNearestPendingDoseAndIgnoresPrnAndTaken() {
        val now = timeAt(10, 0)
        val prnMed = MedicationLog(
            id = 1,
            name = "مسكن عند اللزوم",
            timesPerDay = 2,
            startDate = timeAt(9, 0),
            notes = "عند اللزوم",
            isActive = true
        )
        val takenMed = MedicationLog(
            id = 2,
            name = "حمض الفوليك",
            timesPerDay = 1,
            startDate = timeAt(8, 0),
            isActive = true
        )
        val pendingMedLater = MedicationLog(
            id = 3,
            name = "كالسيوم",
            timesPerDay = 1,
            startDate = timeAt(20, 0),
            isActive = true
        )
        val pendingMedSooner = MedicationLog(
            id = 4,
            name = "حديد",
            timesPerDay = 1,
            startDate = timeAt(12, 30),
            dosage = "1 قرص",
            isActive = true
        )

        val adherence = listOf(
            MedicationAdherenceLog(
                id = 1,
                medicationId = takenMed.id,
                scheduledTime = timeAt(8, 0),
                actualTime = timeAt(8, 5),
                status = "TAKEN"
            )
        )

        val snapshot = WidgetDataResolver.resolve(
            pregnancy = null,
            periodLogs = emptyList(),
            activeMedications = listOf(prnMed, takenMed, pendingMedLater, pendingMedSooner),
            adherenceLogs = adherence,
            waterLogs = emptyList(),
            stepLogs = emptyList(),
            sleepLogs = emptyList(),
            symptomLogs = emptyList(),
            bpLogs = emptyList(),
            nutritionLogs = emptyList(),
            appointments = emptyList(),
            nowMillis = now
        )

        val next = snapshot.nextMedication
        assertNotNull(next)
        assertEquals(pendingMedSooner.id, next!!.medicationId)
        assertTrue(next.isPendingToday)
        assertEquals(1, snapshot.completedMedsToday)
        assertEquals(3, snapshot.totalScheduledMedsToday)
    }

    @Test
    fun nextMedication_rollsToTomorrowWhenAllTodayDosesAreTaken() {
        val now = timeAt(15, 0)
        val med = MedicationLog(
            id = 10,
            name = "أوميجا 3",
            timesPerDay = 1,
            startDate = timeAt(9, 0),
            isActive = true
        )
        val adherence = listOf(
            MedicationAdherenceLog(
                medicationId = med.id,
                scheduledTime = timeAt(9, 0),
                actualTime = timeAt(9, 10),
                status = "TAKEN"
            )
        )

        val snapshot = WidgetDataResolver.resolve(
            pregnancy = null,
            periodLogs = emptyList(),
            activeMedications = listOf(med),
            adherenceLogs = adherence,
            waterLogs = emptyList(),
            stepLogs = emptyList(),
            sleepLogs = emptyList(),
            symptomLogs = emptyList(),
            bpLogs = emptyList(),
            nutritionLogs = emptyList(),
            appointments = emptyList(),
            nowMillis = now
        )

        val next = snapshot.nextMedication
        assertNotNull(next)
        assertFalse(next!!.isPendingToday)
        assertEquals("مكتملة اليوم ✓", next.countdownLabel)
    }

    @Test
    fun nonPregnantStatus_displaysCycleDayAndPhase() {
        val now = timeAt(12, 0)
        val lmp = timeAt(0, 0, dayOffset = -13)
        val periodLogs = listOf(
            PeriodLog(
                id = 1,
                startDate = lmp,
                endDate = timeAt(0, 0, dayOffset = -9),
                flowIntensity = "medium",
                symptoms = "",
                painLevel = 3
            )
        )

        val snapshot = WidgetDataResolver.resolve(
            pregnancy = PregnancyEntity(isPregnant = false, isOnboardingCompleted = true),
            periodLogs = periodLogs,
            activeMedications = emptyList(),
            adherenceLogs = emptyList(),
            waterLogs = emptyList(),
            stepLogs = emptyList(),
            sleepLogs = emptyList(),
            symptomLogs = emptyList(),
            bpLogs = emptyList(),
            nutritionLogs = emptyList(),
            appointments = emptyList(),
            nowMillis = now
        )

        assertTrue(snapshot.statusTitle.contains("اليوم 14"))
        assertTrue(snapshot.showStatusProgress)
        assertTrue(snapshot.statusSubtitle.contains("الدورة القادمة"))
    }

    @Test
    fun pregnantStatus_includesNicknameFruitCountdownAndFlexibleTarget() {
        val now = timeAt(9, 0)
        val lmp = timeAt(0, 0, dayOffset = -(29 * 7 + 2))
        val todayStart = WidgetDataResolver.startOfDayMillis(now)

        val snapshot = WidgetDataResolver.resolve(
            pregnancy = PregnancyEntity(
                isPregnant = true,
                lastPeriodDate = lmp,
                babyName = "نونو",
                isOnboardingCompleted = true
            ),
            periodLogs = emptyList(),
            activeMedications = emptyList(),
            adherenceLogs = emptyList(),
            waterLogs = listOf(WaterLog(date = todayStart, amountMl = 1000)),
            stepLogs = listOf(StepLog(date = todayStart, steps = 2500)),
            sleepLogs = listOf(
                SleepLog(
                    date = todayStart,
                    startTime = timeAt(23, 0, dayOffset = -1),
                    endTime = timeAt(4, 0),
                    qualityScore = 55
                )
            ),
            symptomLogs = listOf(SymptomLog(date = timeAt(8, 0), symptom = "تعب وإرهاق", severity = 4)),
            bpLogs = emptyList(),
            nutritionLogs = emptyList(),
            appointments = emptyList(),
            baseDailyStepTarget = 6000,
            weatherExtraWaterMl = 0,
            showBabyNickname = true,
            nowMillis = now
        )

        assertTrue(snapshot.statusTitle.contains("نونو"))
        assertTrue(snapshot.statusTitle.contains("29+2"))
        assertTrue(snapshot.statusSubtitle.contains("باقي"))
        assertTrue(snapshot.jouriVoiceMessage.startsWith("جوري:"))
        assertTrue(snapshot.isFlexibleTargetActive)
        assertEquals(2750, snapshot.waterTargetMl)
        assertEquals(4500, snapshot.stepTarget)
        assertEquals("fetal_growth", snapshot.contextHighlight.targetSubScreen)
        assertEquals("تعب وإرهاق", snapshot.todayQuickSymptom)
    }

    @Test
    fun contextHighlight_prioritizesUpcomingAppointmentWithin48hOverTrimesterShortcut() {
        val now = timeAt(10, 0)
        val lmp = timeAt(0, 0, dayOffset = -(37 * 7))

        val snapshot = WidgetDataResolver.resolve(
            pregnancy = PregnancyEntity(isPregnant = true, lastPeriodDate = lmp, isOnboardingCompleted = true),
            periodLogs = emptyList(),
            activeMedications = emptyList(),
            adherenceLogs = emptyList(),
            waterLogs = emptyList(),
            stepLogs = emptyList(),
            sleepLogs = emptyList(),
            symptomLogs = emptyList(),
            bpLogs = emptyList(),
            nutritionLogs = emptyList(),
            appointments = listOf(
                Appointment(id = 1, dateTime = now + 6L * 3600_000L, title = "سونار التاسع", completed = false)
            ),
            nowMillis = now
        )

        assertEquals("appointments", snapshot.contextHighlight.targetSubScreen)
        assertEquals(4, snapshot.contextHighlight.targetTab)
        assertTrue(snapshot.contextHighlight.text.contains("سونار التاسع"))
    }

    @Test
    fun widgetConfigStore_savesLoadsAndClearsPerWidgetId() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val cfg = WidgetConfig(
            mode = WidgetDisplayMode.WATER_ONLY,
            opacityPercent = 80,
            showBabyNickname = false,
            showStepsAndMood = false
        )
        WidgetConfigStore.save(context, 42, cfg)

        val loaded = WidgetConfigStore.load(context, 42)
        assertEquals(WidgetDisplayMode.WATER_ONLY, loaded.mode)
        assertEquals(80, loaded.opacityPercent)
        assertFalse(loaded.showBabyNickname)
        assertFalse(loaded.showStepsAndMood)

        WidgetConfigStore.clear(context, 42)
        val reset = WidgetConfigStore.load(context, 42)
        assertEquals(WidgetDisplayMode.SMART, reset.mode)
        assertEquals(100, reset.opacityPercent)
        assertTrue(reset.showBabyNickname)
    }

    @Test
    fun widgetViews_bindFullCompactAndPillWithoutCrashing() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val snapshot = WidgetDataResolver.resolve(
            pregnancy = null,
            periodLogs = emptyList(),
            activeMedications = emptyList(),
            adherenceLogs = emptyList(),
            waterLogs = emptyList(),
            stepLogs = emptyList(),
            sleepLogs = emptyList(),
            symptomLogs = emptyList(),
            bpLogs = emptyList(),
            nutritionLogs = emptyList(),
            appointments = emptyList(),
            nowMillis = timeAt(11, 0)
        )

        assertNull(snapshot.nextMedication)
        assertNotNull(WomanCompanionAppWidget.bindFullViews(context, 1, snapshot, WidgetConfig(), 210))
        assertNotNull(WomanCompanionAppWidget.bindCompactViews(context, 2, snapshot, 90))
        assertNotNull(WomanCompanionAppWidget.bindPillViews(context, 3, snapshot, 95))

        // Smoke check on options bundle keys compatibility
        val opts = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 260)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 160)
        }
        assertEquals(260, opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH))
    }
}
