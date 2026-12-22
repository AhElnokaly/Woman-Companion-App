package com.example

import com.example.data.FetalGrowthLog
import com.example.data.MedicationAdherenceLog
import com.example.data.MedicationLog
import com.example.data.PregnancyEntity
import com.example.ui.fetal.FetalPercentileBand
import com.example.ui.fetal.FetalStandardData
import com.example.widget.WidgetDataResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import kotlin.math.pow

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FetalStandardAndJouriWidgetTest {

    private fun timeAt(hour: Int, minute: Int = 0, dayOffset: Int = 0): Long {
        return Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 15, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, dayOffset)
        }.timeInMillis
    }

    @Test
    fun interpolatedStandard_smoothlyInterpolatesBetweenWeeks() {
        val w20 = FetalStandardData.getStandardForWeek(20)
        val w21 = FetalStandardData.getStandardForWeek(21)
        val mid = FetalStandardData.getInterpolatedStandard(20, daysIntoWeek = 3)

        assertTrue(mid.weightGrams > w20.weightGrams)
        assertTrue(mid.weightGrams < w21.weightGrams)
        val expectedMidWeight = w20.weightGrams + (w21.weightGrams - w20.weightGrams) * (3.0 / 7.0)
        assertEquals(expectedMidWeight, mid.weightGrams, 0.01)
        assertTrue(mid.lengthCm > w20.lengthCm && mid.lengthCm < w21.lengthCm)
    }

    @Test
    fun allometricScaling_usesCubicLawRatherThanLinear() {
        val w30 = FetalStandardData.getStandardForWeek(30) // 1320g, 39.9cm
        val heavierWeight = w30.weightGrams * 1.3
        val estLength = FetalStandardData.estimateLengthFromWeight(30, heavierWeight)

        // Linear would give 39.9 * 1.3 = 51.9 cm; cubic root gives 39.9 * 1.3^(1/3) ≈ 43.5 cm
        val expectedCubicLength = w30.lengthCm * 1.3.pow(1.0 / 3.0)
        assertEquals(expectedCubicLength, estLength, 0.15)
        assertTrue(estLength < w30.lengthCm * 1.15)

        val longerLength = w30.lengthCm * 1.1
        val estWeight = FetalStandardData.estimateWeightFromLength(30, longerLength)
        val expectedCubicWeight = w30.weightGrams * 1.1.pow(3.0)
        assertEquals(expectedCubicWeight, estWeight, 2.0)
    }

    @Test
    fun findClosestStandardByWeight_matchesFruitFromRealWeight() {
        val matched = FetalStandardData.findClosestStandardByWeight(750.0)
        assertEquals(26, matched.week)
        assertEquals("ثمرة خيار صيفي", matched.fruitComparison)
    }

    @Test
    fun assessFromWeight_classifiesNormalBelowAndAboveP10P90() {
        val std28 = FetalStandardData.getStandardForWeek(28) // 1005g
        val ideal = FetalStandardData.assessFromWeight(week = 28, actualWeightGrams = std28.weightGrams)
        assertEquals(FetalPercentileBand.IDEAL_NORMAL, ideal.percentileBand)
        assertTrue(ideal.percentileBand.isWithinNormal)
        assertEquals(50, ideal.estimatedPercentile)
        assertEquals(FetalStandardData.getStandardForWeek(40).weightGrams, ideal.projectedBirthWeightGrams, 1.0)
        assertEquals(0.5f, ideal.ratioPositionInRange, 0.02f)

        val small = FetalStandardData.assessFromWeight(week = 28, actualWeightGrams = std28.weightGrams * 0.72)
        assertEquals(FetalPercentileBand.BELOW_P10, small.percentileBand)
        assertFalse(small.percentileBand.isWithinNormal)
        assertTrue(small.estimatedPercentile < 10)
        assertTrue(small.projectedBirthWeightGrams < FetalStandardData.getStandardForWeek(40).weightGrams)

        val large = FetalStandardData.assessFromWeight(week = 28, actualWeightGrams = std28.weightGrams * 1.28)
        assertEquals(FetalPercentileBand.ABOVE_P90, large.percentileBand)
        assertFalse(large.percentileBand.isWithinNormal)
        assertTrue(large.estimatedPercentile > 90)
        assertTrue(large.projectedBirthWeightGrams > FetalStandardData.getStandardForWeek(40).weightGrams)
    }

    @Test
    fun formatWeightArabic_formatsSmallMediumAndLargeWeights() {
        assertEquals("2.0 جم", FetalStandardData.formatWeightArabic(2.0))
        assertEquals("750 جم", FetalStandardData.formatWeightArabic(750.0))
        assertEquals("1.32 كجم", FetalStandardData.formatWeightArabic(1320.0))
    }

    @Test
    fun jouriWidgetVoice_celebratesRealUltrasoundWeightVsExpected() {
        // Hour 9 => hour % 3 == 0 (real ultrasound weight slot)
        val now = timeAt(9, 0)
        val lmp = timeAt(0, 0, dayOffset = -(26 * 7))
        val pregnancy = PregnancyEntity(
            id = 7,
            isPregnant = true,
            lastPeriodDate = lmp,
            motherName = "سارة",
            nickname = "سوسو",
            babyName = "توتة",
            isOnboardingCompleted = true
        )
        val log = FetalGrowthLog(
            id = 1,
            pregnancyId = 7,
            date = now,
            pregnancyWeek = 26,
            weightGrams = 820.0,
            lengthCm = 36.0
        )

        val snapshot = WidgetDataResolver.resolve(
            pregnancy = pregnancy,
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
            fetalGrowthLogs = listOf(log),
            showBabyNickname = true,
            nowMillis = now
        )

        assertTrue(snapshot.jouriVoiceMessage.contains("ما شاء الله"))
        assertTrue(snapshot.jouriVoiceMessage.contains("توتة"))
        assertTrue(snapshot.jouriVoiceMessage.contains("820 جم"))
        assertTrue(snapshot.jouriVoiceMessage.contains("المتوقع"))
        assertEquals("fetal_growth", snapshot.contextHighlight.targetSubScreen)
    }

    @Test
    fun jouriWidgetVoice_remindsUrgentMedWithMotherNickname() {
        val now = timeAt(10, 0)
        val pregnancy = PregnancyEntity(
            id = 1,
            isPregnant = true,
            lastPeriodDate = timeAt(0, 0, dayOffset = -(20 * 7)),
            nickname = "ميمي",
            isOnboardingCompleted = true
        )
        val med = MedicationLog(
            id = 5,
            name = "حديد",
            timesPerDay = 1,
            startDate = timeAt(10, 30),
            isActive = true
        )

        val snapshot = WidgetDataResolver.resolve(
            pregnancy = pregnancy,
            periodLogs = emptyList(),
            activeMedications = listOf(med),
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

        assertTrue(snapshot.jouriVoiceMessage.contains("ميمي"))
        assertTrue(snapshot.jouriVoiceMessage.contains("حديد"))
        assertTrue(snapshot.jouriVoiceMessage.contains("اضغطي تم"))
        assertEquals(3, snapshot.contextHighlight.targetTab)
    }

    @Test
    fun jouriWidgetVoice_celebratesImminentDeliveryCountdown() {
        val now = timeAt(11, 0)
        val lmp = timeAt(0, 0, dayOffset = -(38 * 7))
        val pregnancy = PregnancyEntity(
            id = 1,
            isPregnant = true,
            lastPeriodDate = lmp,
            nickname = "نور",
            babyName = "كوكو",
            isOnboardingCompleted = true
        )

        val snapshot = WidgetDataResolver.resolve(
            pregnancy = pregnancy,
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
            nowMillis = now
        )

        assertTrue(snapshot.jouriVoiceMessage.contains("ما شاء الله"))
        assertTrue(snapshot.jouriVoiceMessage.contains("نور"))
        assertTrue(snapshot.jouriVoiceMessage.contains("كوكو"))
        assertTrue(snapshot.jouriVoiceMessage.contains("فاضل"))
        assertEquals("contractions", snapshot.contextHighlight.targetSubScreen)
    }

    @Test
    fun jouriWidgetVoice_praisesAllMedsCompletedToday() {
        val now = timeAt(18, 0)
        val med = MedicationLog(
            id = 12,
            name = "فيتامين د",
            timesPerDay = 1,
            startDate = timeAt(9, 0),
            isActive = true
        )
        val adherence = MedicationAdherenceLog(
            medicationId = 12,
            scheduledTime = timeAt(9, 0),
            actualTime = timeAt(9, 5),
            status = "TAKEN"
        )

        val snapshot = WidgetDataResolver.resolve(
            pregnancy = PregnancyEntity(isPregnant = false, motherName = "أمل", isOnboardingCompleted = true),
            periodLogs = emptyList(),
            activeMedications = listOf(med),
            adherenceLogs = listOf(adherence),
            waterLogs = emptyList(),
            stepLogs = emptyList(),
            sleepLogs = emptyList(),
            symptomLogs = emptyList(),
            bpLogs = emptyList(),
            nutritionLogs = emptyList(),
            appointments = emptyList(),
            nowMillis = now
        )

        assertTrue(snapshot.jouriVoiceMessage.contains("برافو"))
        assertTrue(snapshot.jouriVoiceMessage.contains("أمل"))
    }
}
