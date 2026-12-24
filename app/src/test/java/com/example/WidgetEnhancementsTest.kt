package com.example

import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Bundle
import androidx.test.core.app.ApplicationProvider
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import com.example.data.Appointment
import com.example.data.BabyDailyCareLog
import com.example.data.BabyProfileEntity
import com.example.data.BabyVaccinationRecord
import com.example.data.FetalKickSession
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
import com.example.widget.WidgetPalette
import com.example.widget.WidgetThemeStyle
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

    @Test
    fun widgetPalette_matchesAppLightDarkAndRoseColorsAndTogglesPersist() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val light = WidgetPalette.resolve(context, WidgetThemeStyle.FOLLOW_APP, appIsDarkMode = false)
        val dark = WidgetPalette.resolve(context, WidgetThemeStyle.FOLLOW_APP, appIsDarkMode = true)
        val rose = WidgetPalette.resolve(context, WidgetThemeStyle.ROSE_BLOSSOM, appIsDarkMode = false)

        assertFalse(light.isDark)
        assertEquals(WidgetPalette.LightApp.accentPrimary, light.accentPrimary)
        assertTrue(dark.isDark)
        assertEquals(WidgetPalette.DarkApp.accentPrimary, dark.accentPrimary)
        assertEquals(WidgetPalette.RoseBlossom.accentPrimary, rose.accentPrimary)

        val toggledToDark = WidgetConfigStore.toggleDarkLightTheme(context, 77, currentlyDark = false)
        assertEquals(WidgetThemeStyle.DARK_APP, toggledToDark)
        assertEquals(WidgetThemeStyle.DARK_APP, WidgetConfigStore.load(context, 77).themeStyle)

        val toggledToLight = WidgetConfigStore.toggleDarkLightTheme(context, 77, currentlyDark = true)
        assertEquals(WidgetThemeStyle.LIGHT_APP, toggledToLight)
        assertEquals(WidgetThemeStyle.LIGHT_APP, WidgetConfigStore.load(context, 77).themeStyle)

        assertEquals(1, WidgetConfigStore.cycleMessageOffset(context, 77))
        assertEquals(2, WidgetConfigStore.cycleMessageOffset(context, 77))
        WidgetConfigStore.clear(context, 77)
    }

    @Test
    fun widgetResolver_countsTodayKicksSymptomsAndCyclesJouriMessages() {
        val now = timeAt(9, 0)
        val lmp = timeAt(0, 0, dayOffset = -(28 * 7))
        val pregnancy = PregnancyEntity(
            id = 1,
            isPregnant = true,
            lastPeriodDate = lmp,
            babyName = "نونو",
            isOnboardingCompleted = true
        )
        val kickSession = FetalKickSession(
            id = 1,
            startTime = timeAt(8, 0),
            endTime = timeAt(8, 30),
            kickCount = 6,
            durationSeconds = 1800
        )
        val symptoms = listOf(SymptomLog(date = timeAt(8, 15), symptom = "صداع", severity = 4))

        val base = WidgetDataResolver.resolve(
            pregnancy = pregnancy,
            periodLogs = emptyList(),
            activeMedications = emptyList(),
            adherenceLogs = emptyList(),
            waterLogs = emptyList(),
            stepLogs = emptyList(),
            sleepLogs = emptyList(),
            symptomLogs = symptoms,
            bpLogs = emptyList(),
            nutritionLogs = emptyList(),
            appointments = emptyList(),
            fetalKickSessions = listOf(kickSession),
            messageOffset = 0,
            nowMillis = now
        )
        assertEquals(6, base.todayKickCount)
        assertTrue(base.todaySymptomsSet.contains("صداع"))

        // hour 9 + offset 2 => 11 % 4 == 3 => fetal kick celebration message!
        val cycled = WidgetDataResolver.resolve(
            pregnancy = pregnancy,
            periodLogs = emptyList(),
            activeMedications = emptyList(),
            adherenceLogs = emptyList(),
            waterLogs = emptyList(),
            stepLogs = emptyList(),
            sleepLogs = emptyList(),
            symptomLogs = symptoms,
            bpLogs = emptyList(),
            nutritionLogs = emptyList(),
            appointments = emptyList(),
            fetalKickSessions = listOf(kickSession),
            messageOffset = 2,
            nowMillis = now
        )
        assertTrue(cycled.jouriVoiceMessage.contains("6 ركلة"))
        assertEquals("fetal_kicks", cycled.contextHighlight.targetSubScreen)
    }

    @Test
    fun widgetViews_renderAllThemeStylesWithoutCrashing() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val snapshot = WidgetDataResolver.resolve(
            pregnancy = PregnancyEntity(isPregnant = true, lastPeriodDate = timeAt(0, 0, -200), babyName = "صغيري", isOnboardingCompleted = true),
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
            nowMillis = timeAt(12, 0)
        )
        for (style in WidgetThemeStyle.entries) {
            val cfg = WidgetConfig(themeStyle = style, opacityPercent = 85)
            assertNotNull(WomanCompanionAppWidget.bindFullViews(context, 9, snapshot, cfg, 220))
            assertNotNull(WomanCompanionAppWidget.bindCompactViews(context, 10, snapshot, 85, style))
            assertNotNull(WomanCompanionAppWidget.bindPillViews(context, 11, snapshot, 85, style))
        }
    }

    @Test
    fun widgetConfigStore_togglesAndPersistsPrivacyMode() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val id = 91
        WidgetConfigStore.clear(context, id)
        assertFalse(WidgetConfigStore.load(context, id).privacyMode)

        val enabled = WidgetConfigStore.togglePrivacyMode(context, id)
        assertTrue(enabled)
        assertTrue(WidgetConfigStore.load(context, id).privacyMode)

        val disabled = WidgetConfigStore.togglePrivacyMode(context, id)
        assertFalse(disabled)
        assertFalse(WidgetConfigStore.load(context, id).privacyMode)

        WidgetConfigStore.save(context, id, WidgetConfig(mode = WidgetDisplayMode.BABY_CARE, privacyMode = true))
        val loaded = WidgetConfigStore.load(context, id)
        assertEquals(WidgetDisplayMode.BABY_CARE, loaded.mode)
        assertTrue(loaded.privacyMode)
        WidgetConfigStore.clear(context, id)
        assertFalse(WidgetConfigStore.load(context, id).privacyMode)
    }

    @Test
    fun babyCareMode_resolvesSummaryLogsVaccinesAndJouriVoice() {
        val now = timeAt(10, 0)
        val birthDate = timeAt(0, 0, dayOffset = -45)
        val baby = BabyProfileEntity(
            id = 5,
            name = "آدم",
            gender = "ولد",
            birthDateMillis = birthDate,
            isActive = true
        )
        val logs = listOf(
            BabyDailyCareLog(id = 1, babyId = 5, timestamp = timeAt(7, 0), careType = "FEED_BREAST"),
            BabyDailyCareLog(id = 2, babyId = 5, timestamp = timeAt(9, 30), careType = "FEED_FORMULA", amountMl = 90),
            BabyDailyCareLog(id = 3, babyId = 5, timestamp = timeAt(8, 45), careType = "DIAPER_WET")
        )
        val vaccinations = listOf(
            BabyVaccinationRecord(babyId = 5, vaccineCode = "EG_BIRTH_HEPB", isTaken = true, takenDateMillis = birthDate),
            BabyVaccinationRecord(babyId = 5, vaccineCode = "EG_BIRTH_OPV0", isTaken = true, takenDateMillis = birthDate),
            BabyVaccinationRecord(babyId = 5, vaccineCode = "EG_BIRTH_THYROID_SCREEN", isTaken = true, takenDateMillis = birthDate),
            BabyVaccinationRecord(babyId = 5, vaccineCode = "EG_BIRTH_BCG", isTaken = true, takenDateMillis = birthDate)
        )

        val snapshot = WidgetDataResolver.resolve(
            pregnancy = PregnancyEntity(isPregnant = false, isOnboardingCompleted = true),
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
            activeBaby = baby,
            babyDailyCareLogs = logs,
            babyVaccinations = vaccinations,
            nowMillis = now
        )

        val summary = snapshot.babySummary
        assertNotNull(summary)
        assertEquals("آدم", summary!!.babyName)
        assertEquals(2, summary.todayFeedsCount)
        assertEquals(1, summary.todayDiapersCount)
        assertEquals("منذ 30 د", summary.lastFeedLabel)
        assertEquals("منذ 1 س 15 د", summary.lastDiaperLabel)
        assertNotNull(summary.nextVaccineTitle)
        assertTrue(snapshot.statusTitle.contains("آدم"))
        assertEquals("baby_care", snapshot.contextHighlight.targetSubScreen)
        assertTrue(snapshot.jouriVoiceMessage.contains("آدم"))
    }

    @Test
    fun widgetViews_renderBabyCareBottleAndPrivacyMaskAcrossLayouts() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val now = timeAt(12, 0)
        val baby = BabyProfileEntity(id = 7, name = "ليلى", birthDateMillis = timeAt(0, 0, dayOffset = -30), isActive = true)
        val snapshot = WidgetDataResolver.resolve(
            pregnancy = PregnancyEntity(isPregnant = false, isOnboardingCompleted = true),
            periodLogs = emptyList(),
            activeMedications = listOf(
                MedicationLog(id = 3, name = "حديد خاص", timesPerDay = 1, startDate = timeAt(14, 0), isActive = true)
            ),
            adherenceLogs = emptyList(),
            waterLogs = listOf(WaterLog(date = WidgetDataResolver.startOfDayMillis(now), amountMl = 500)),
            stepLogs = emptyList(),
            sleepLogs = emptyList(),
            symptomLogs = emptyList(),
            bpLogs = emptyList(),
            nutritionLogs = emptyList(),
            appointments = emptyList(),
            activeBaby = baby,
            babyDailyCareLogs = listOf(BabyDailyCareLog(id = 1, babyId = 7, timestamp = timeAt(11, 30), careType = "FEED_BREAST")),
            nowMillis = now
        )

        // Baby care visible when privacyMode = false
        val babyCfg = WidgetConfig(mode = WidgetDisplayMode.BABY_CARE, privacyMode = false)
        val fullBaby = WomanCompanionAppWidget.bindFullViews(context, 21, snapshot, babyCfg, 260)
            .apply(context, FrameLayout(context))
        assertEquals(View.VISIBLE, fullBaby.findViewById<View>(R.id.card_baby_care).visibility)
        assertTrue(fullBaby.findViewById<TextView>(R.id.widget_baby_title).text.toString().contains("ليلى"))
        assertTrue(fullBaby.findViewById<TextView>(R.id.btn_quick_bottle_label).text.toString().contains("500"))

        // Privacy mode hides sensitive baby/med details across full, compact, and pill
        val privCfg = WidgetConfig(mode = WidgetDisplayMode.BABY_CARE, privacyMode = true)
        val fullPriv = WomanCompanionAppWidget.bindFullViews(context, 22, snapshot, privCfg, 260)
            .apply(context, FrameLayout(context))
        assertEquals(View.GONE, fullPriv.findViewById<View>(R.id.card_baby_care).visibility)
        val fullStatus = fullPriv.findViewById<TextView>(R.id.widget_status_title).text.toString()
        assertFalse(fullStatus.contains("ليلى"))
        assertTrue(fullStatus.contains("صحتكِ"))
        val fullMed = fullPriv.findViewById<TextView>(R.id.widget_next_med).text.toString()
        assertFalse(fullMed.contains("حديد خاص"))
        assertTrue(fullMed.contains("موعد مجدول"))

        val compactPriv = WomanCompanionAppWidget.bindCompactViews(context, 23, snapshot, 95, privacyMode = true)
            .apply(context, FrameLayout(context))
        assertFalse(compactPriv.findViewById<TextView>(R.id.widget_status_title).text.toString().contains("ليلى"))
        assertTrue(compactPriv.findViewById<TextView>(R.id.btn_quick_bottle_label).text.toString().contains("500"))

        val pillPriv = WomanCompanionAppWidget.bindPillViews(context, 24, snapshot, 95, privacyMode = true)
            .apply(context, FrameLayout(context))
        assertFalse(pillPriv.findViewById<TextView>(R.id.widget_status_title).text.toString().contains("ليلى"))
        assertTrue(pillPriv.findViewById<TextView>(R.id.btn_quick_bottle_label).text.toString().contains("500"))
    }

    @Test
    fun amoledThemeAndCanvasRenderers_produceExpectedTrueBlackAndBitmaps() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val amoled = WidgetPalette.resolve(context, WidgetThemeStyle.AMOLED_BLACK, appIsDarkMode = false)
        assertTrue(amoled.isDark)
        assertEquals(0xFF000000.toInt(), amoled.surfaceStart)
        assertEquals(0xFF000000.toInt(), amoled.surfaceEnd)

        val ring = WidgetPalette.renderProgressRingBitmap(96, 10f, 65, amoled.accentWater, amoled.progressTrack)
        assertEquals(96, ring.width)
        assertEquals(96, ring.height)

        val gauge = WidgetPalette.renderPercentileGaugeBitmap(
            widthPx = 300,
            heightPx = 28,
            positionRatio = 0.55f,
            trackColor = amoled.progressTrack,
            normalRangeColor = WidgetPalette.applyAlpha(amoled.accentPrimary, 35),
            markerColor = amoled.accentPrimary,
            p50Color = amoled.textSecondary
        )
        assertEquals(300, gauge.width)
        assertEquals(28, gauge.height)
    }

    @Test
    fun widgetResolver_computesStreaksAndAlternatesBreastfeedingSide() {
        val now = timeAt(10, 0)
        val today = WidgetDataResolver.startOfDayMillis(now)
        val dayMs = 24L * 3600_000L

        val waterLogs = listOf(
            WaterLog(date = today, amountMl = 2200),
            WaterLog(date = today - dayMs, amountMl = 2500),
            WaterLog(date = today - 2 * dayMs, amountMl = 2000)
        )
        val med = MedicationLog(id = 1, name = "حديد", timesPerDay = 1, startDate = timeAt(8, 0), isActive = true)
        val adherence = listOf(
            MedicationAdherenceLog(id = 1, medicationId = 1, scheduledTime = today + 8 * 3600_000L, actualTime = today + 8 * 3600_000L, status = "TAKEN"),
            MedicationAdherenceLog(id = 2, medicationId = 1, scheduledTime = (today - dayMs) + 8 * 3600_000L, actualTime = (today - dayMs) + 8 * 3600_000L, status = "TAKEN")
        )
        val baby = BabyProfileEntity(id = 9, name = "سليم", birthDateMillis = today - 20 * dayMs, isActive = true)
        val babyLogs = listOf(
            BabyDailyCareLog(id = 1, babyId = 9, timestamp = now - 60 * 60_000L, careType = "FEED_BREAST", side = "يمين")
        )

        val snapshot = WidgetDataResolver.resolve(
            pregnancy = PregnancyEntity(isPregnant = false, isOnboardingCompleted = true),
            periodLogs = emptyList(),
            activeMedications = listOf(med),
            adherenceLogs = adherence,
            waterLogs = waterLogs,
            stepLogs = emptyList(),
            sleepLogs = emptyList(),
            symptomLogs = listOf(SymptomLog(date = now - 10 * 60_000L, symptom = "بخير", severity = 1)),
            bpLogs = emptyList(),
            nutritionLogs = emptyList(),
            appointments = emptyList(),
            activeBaby = baby,
            babyDailyCareLogs = babyLogs,
            nowMillis = now
        )

        assertEquals(3, snapshot.waterStreakDays)
        assertEquals(2, snapshot.medStreakDays)
        assertEquals("يمين", snapshot.babySummary?.lastFeedSide)
        assertEquals("شمال", snapshot.babySummary?.suggestedNextSide)
        assertTrue(snapshot.todaySymptomsSet.contains("بخير"))

        val context = ApplicationProvider.getApplicationContext<Context>()
        val rendered = WomanCompanionAppWidget.bindFullViews(
            context, 31, snapshot, WidgetConfig(mode = WidgetDisplayMode.BABY_CARE), 260
        ).apply(context, FrameLayout(context))
        assertTrue(rendered.findViewById<TextView>(R.id.btn_baby_feed_left_label).text.toString().contains("التالي"))
        assertEquals(View.VISIBLE, rendered.findViewById<View>(R.id.widget_water_streak).visibility)
        assertEquals(View.VISIBLE, rendered.findViewById<View>(R.id.widget_med_streak).visibility)
    }

    @Test
    fun widgetViews_showFetalPercentileGaugeAndHideInPrivacyMode() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val now = timeAt(11, 0)
        val lmp = timeAt(0, 0, dayOffset = -(24 * 7))
        val snapshot = WidgetDataResolver.resolve(
            pregnancy = PregnancyEntity(isPregnant = true, lastPeriodDate = lmp, babyName = "صغيري", isOnboardingCompleted = true),
            periodLogs = emptyList(),
            activeMedications = emptyList(),
            adherenceLogs = emptyList(),
            waterLogs = listOf(WaterLog(date = WidgetDataResolver.startOfDayMillis(now), amountMl = 1250)),
            stepLogs = emptyList(),
            sleepLogs = emptyList(),
            symptomLogs = listOf(SymptomLog(date = now, symptom = "بخير", severity = 1)),
            bpLogs = emptyList(),
            nutritionLogs = emptyList(),
            appointments = emptyList(),
            nowMillis = now
        )

        val visibleView = WomanCompanionAppWidget.bindFullViews(
            context, 41, snapshot, WidgetConfig(mode = WidgetDisplayMode.SMART, privacyMode = false), 260
        ).apply(context, FrameLayout(context))
        assertEquals(View.VISIBLE, visibleView.findViewById<View>(R.id.widget_fetal_percentile_row).visibility)
        assertTrue(visibleView.findViewById<TextView>(R.id.widget_fetal_percentile_label).text.toString().startsWith("P"))
        assertTrue(visibleView.findViewById<TextView>(R.id.btn_mood_good_label).text.toString().contains("✓"))
        assertEquals("${snapshot.waterProgressPercent}%", visibleView.findViewById<TextView>(R.id.widget_water_ring_pct).text.toString())

        val hiddenView = WomanCompanionAppWidget.bindFullViews(
            context, 42, snapshot, WidgetConfig(mode = WidgetDisplayMode.SMART, privacyMode = true), 260
        ).apply(context, FrameLayout(context))
        assertEquals(View.GONE, hiddenView.findViewById<View>(R.id.widget_fetal_percentile_row).visibility)
    }

    @Test
    fun jouriRemindersAndEncouragement_visibleAcrossAllModesAndPrivacy() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val now = timeAt(10, 0)
        val lmp = timeAt(0, 0, dayOffset = -(26 * 7))
        val med = MedicationLog(id = 2, name = "كالسيوم", timesPerDay = 1, startDate = timeAt(12, 0), isActive = true)
        val appt = Appointment(id = 4, dateTime = now + 10L * 3600_000L, title = "متابعة السونار", completed = false)

        val snapshot = WidgetDataResolver.resolve(
            pregnancy = PregnancyEntity(isPregnant = true, lastPeriodDate = lmp, nickname = "نور", babyName = "صغيري", isOnboardingCompleted = true),
            periodLogs = emptyList(),
            activeMedications = listOf(med),
            adherenceLogs = emptyList(),
            waterLogs = listOf(WaterLog(date = WidgetDataResolver.startOfDayMillis(now), amountMl = 500)),
            stepLogs = emptyList(),
            sleepLogs = emptyList(),
            symptomLogs = emptyList(),
            bpLogs = emptyList(),
            nutritionLogs = emptyList(),
            appointments = listOf(appt),
            messageOffset = 0,
            nowMillis = now
        )

        assertTrue(snapshot.jouriReminders.isNotEmpty())
        assertTrue(snapshot.jouriEncouragement.isNotBlank())
        assertTrue(snapshot.jouriBadge.contains("تذكير"))

        // Visible in WATER_ONLY & MEDS_ONLY too
        val waterView = WomanCompanionAppWidget.bindFullViews(
            context, 51, snapshot, WidgetConfig(mode = WidgetDisplayMode.WATER_ONLY), 220
        ).apply(context, FrameLayout(context))
        assertEquals(View.VISIBLE, waterView.findViewById<View>(R.id.card_jouri_voice).visibility)
        assertEquals(View.VISIBLE, waterView.findViewById<View>(R.id.widget_jouri_encouragement).visibility)
        assertTrue(waterView.findViewById<TextView>(R.id.widget_jouri_reminder_count).text.toString().contains("تذكير"))

        // Neutral encouraging quotes cycle cleanly in privacy mode (no private appointment/med name leaked)
        val privA = WomanCompanionAppWidget.bindFullViews(
            context, 52, snapshot, WidgetConfig(mode = WidgetDisplayMode.SMART, privacyMode = true, messageOffset = 0), 220
        ).apply(context, FrameLayout(context))
        val privB = WomanCompanionAppWidget.bindFullViews(
            context, 53, snapshot, WidgetConfig(mode = WidgetDisplayMode.SMART, privacyMode = true, messageOffset = 1), 220
        ).apply(context, FrameLayout(context))
        val msgA = privA.findViewById<TextView>(R.id.widget_context_strip).text.toString()
        val msgB = privB.findViewById<TextView>(R.id.widget_context_strip).text.toString()
        assertFalse(msgA.contains("متابعة السونار"))
        assertFalse(msgA.contains("كالسيوم"))
        assertTrue(msgA != msgB)
        assertEquals(View.VISIBLE, privA.findViewById<View>(R.id.widget_context_cycle_hint).visibility)

        // Offset >= 4 cycles through live reminders & encouragement
        val cycledSnapshot = WidgetDataResolver.resolve(
            pregnancy = PregnancyEntity(isPregnant = true, lastPeriodDate = lmp, nickname = "نور", babyName = "صغيري", isOnboardingCompleted = true),
            periodLogs = emptyList(),
            activeMedications = listOf(med),
            adherenceLogs = emptyList(),
            waterLogs = listOf(WaterLog(date = WidgetDataResolver.startOfDayMillis(now), amountMl = 500)),
            stepLogs = emptyList(),
            sleepLogs = emptyList(),
            symptomLogs = emptyList(),
            bpLogs = emptyList(),
            nutritionLogs = emptyList(),
            appointments = listOf(appt),
            messageOffset = 4,
            nowMillis = now
        )
        assertTrue(cycledSnapshot.jouriVoiceMessage.startsWith("جوري:"))
        assertEquals("⏰ تذكير جوري", cycledSnapshot.jouriBadge)
    }
}
