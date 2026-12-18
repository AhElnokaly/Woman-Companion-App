package com.example

import com.example.data.BabyCareEngine
import com.example.data.BabyVaccinationRecord
import com.example.data.VaccineStatus
import com.example.data.WeatherInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BabyCareEngineTest {

    private val dayMs = 24L * 60L * 60L * 1000L

    @Test
    fun egyptianVaccinationSchedule_computesBirthAndTwoMonthStatuses() {
        val now = 1_780_000_000_000L
        val birthDate = now - (62L * dayMs) // 62 days old (~2 months)
        val records = listOf(
            BabyVaccinationRecord(
                babyId = 1,
                vaccineCode = "EG_BIRTH_HEPB",
                isTaken = true,
                takenDateMillis = birthDate
            )
        )

        val schedule = BabyCareEngine.computeScheduleForBaby(birthDate, records, now)
        val hepB = schedule.first { it.def.code == "EG_BIRTH_HEPB" }
        val bcg = schedule.first { it.def.code == "EG_BIRTH_BCG" }
        val penta2m = schedule.first { it.def.code == "EG_2M_PENTA" }
        val mmr12m = schedule.first { it.def.code == "EG_12M_MMR" }

        assertEquals(VaccineStatus.TAKEN, hepB.status)
        assertEquals(VaccineStatus.OVERDUE, bcg.status)
        assertEquals(VaccineStatus.DUE_NOW, penta2m.status)
        assertEquals(VaccineStatus.SCHEDULED, mmr12m.status)
    }

    @Test
    fun evaluateBabyGrowth_withinNormalWhoRange() {
        val metrics = BabyCareEngine.evaluateBabyGrowth(
            ageMonths = 4,
            gender = "ولد",
            weightKg = 7.0,
            lengthCm = 63.9,
            headCm = 41.6
        )
        assertEquals(3, metrics.size)
        assertTrue(metrics.all { it.isWithinNormal })
    }

    @Test
    fun weatherClothingAdvisor_givesDistinctColdAndHotGuidance() {
        val coldWeather = WeatherInfo(
            temperature = 14.0,
            humidity = 60,
            description = "بارد ❄️",
            extraWaterMl = 0,
            apparentTemperature = 12.0,
            windSpeedKmh = 30.0,
            dailyMaxTemp = 18.0,
            dailyMinTemp = 9.0
        )
        val hotWeather = WeatherInfo(
            temperature = 36.0,
            humidity = 45,
            description = "حار جداً ☀️",
            extraWaterMl = 750,
            apparentTemperature = 38.0,
            windSpeedKmh = 8.0,
            dailyMaxTemp = 38.0,
            dailyMinTemp = 26.0
        )

        val coldAdvice = BabyCareEngine.getMomAndBabyClothingAdvice(coldWeather, babyAgeMonths = 1)
        val hotAdvice = BabyCareEngine.getMomAndBabyClothingAdvice(hotWeather, babyAgeMonths = 1)

        assertTrue(coldAdvice.babyLayersSummary.contains("3–4"))
        assertNotNull(coldAdvice.weatherAlertTip)
        assertTrue(hotAdvice.babyLayersSummary.contains("طبقة قطنية واحدة"))
    }

    @Test
    fun feedingGuide_hasEgyptianStagesAndForbiddenFoods() {
        assertEquals(3, BabyCareEngine.babyFeedingStages.size)
        assertEquals(6, BabyCareEngine.babyFeedingStages.first().minMonth)
        assertTrue(BabyCareEngine.babyFeedingStages.all { it.recipes.isNotEmpty() })
        assertTrue(BabyCareEngine.forbiddenFoodsBeforeOneYear.any { it.first.contains("العسل") })
    }

    @Test
    fun whoGrowthBand_returnsValidBoundsForWeightAndLength() {
        val weightBand = BabyCareEngine.getWhoGrowthBand(ageMonths = 6, gender = "ولد", isWeight = true)
        val lengthBand = BabyCareEngine.getWhoGrowthBand(ageMonths = 6, gender = "بنت", isWeight = false)
        assertTrue(weightBand.low < weightBand.median && weightBand.median < weightBand.high)
        assertTrue(lengthBand.low < lengthBand.median && lengthBand.median < lengthBand.high)
    }
}
