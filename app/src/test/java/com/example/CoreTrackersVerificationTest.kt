package com.example

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.EgyptianFoodRepository
import com.example.data.PregnancyEntity
import com.example.data.WomanCompanionRepository
import com.example.viewmodel.WomanCompanionCalculators
import com.example.viewmodel.WomanCompanionViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CoreTrackersVerificationTest {

    private lateinit var app: Application
    private lateinit var db: AppDatabase
    private lateinit var viewModel: WomanCompanionViewModel

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = WomanCompanionRepository(db.womanCompanionDao())
        runBlocking {
            repo.savePregnancy(
                PregnancyEntity(
                    id = 1,
                    motherName = "سلمى",
                    isPregnant = true,
                    isOnboardingCompleted = true
                )
            )
        }
        viewModel = WomanCompanionViewModel(app, repo)
        awaitCondition { viewModel.isInitialLoadComplete.value }
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun awaitCondition(timeoutMs: Long = 5000L, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (!condition() && System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(15)
        }
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertTrue("Timed out waiting for condition", condition())
    }

    private fun awaitFlowCondition(
        vararg flows: StateFlow<*>,
        timeoutMs: Long = 5000L,
        condition: () -> Boolean
    ) = runBlocking {
        val jobs = flows.map { flow ->
            launch(kotlinx.coroutines.Dispatchers.Unconfined) {
                flow.collect { }
            }
        }
        try {
            val deadline = System.currentTimeMillis() + timeoutMs
            while (!condition() && System.currentTimeMillis() < deadline) {
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                kotlinx.coroutines.delay(15)
            }
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            assertTrue("Timed out waiting for flow condition", condition())
        } finally {
            jobs.forEach { it.cancel() }
        }
    }

    @Test
    fun stepCounter_accumulatesManualStepsAndResetsCleanly() {
        viewModel.addSteps(100)
        awaitFlowCondition(viewModel.todayStepLogState) { viewModel.todayStepLogState.value?.steps == 100 }

        viewModel.addSteps(500)
        awaitFlowCondition(viewModel.todayStepLogState) { viewModel.todayStepLogState.value?.steps == 600 }

        // Non-positive steps must not corrupt or subtract count
        viewModel.addSteps(-50)
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(600, viewModel.todayStepLogState.value?.steps)

        viewModel.updateDailyStepTarget(8500)
        awaitFlowCondition(viewModel.appLockSettingsState, viewModel.todayStepLogState) {
            viewModel.appLockSettingsState.value?.dailyStepTarget == 8500 &&
                viewModel.todayStepLogState.value?.targetSteps == 8500
        }

        // Target clamps below minimum 1000
        viewModel.updateDailyStepTarget(50)
        awaitFlowCondition(viewModel.appLockSettingsState) {
            viewModel.appLockSettingsState.value?.dailyStepTarget == 1000
        }

        viewModel.resetTodaySteps(app)
        awaitFlowCondition(viewModel.todayStepLogState) { viewModel.todayStepLogState.value?.steps == 0 }
    }

    @Test
    fun waterTracker_computesSingleSourceTargetAndAccumulatesUndoAndResets() {
        // Base pregnant water target is 2500ml, non-pregnant is 2000ml, plus weather extra ONCE
        assertEquals(2500, WomanCompanionCalculators.getWaterTarget(isPregnant = true, extraWaterMl = 0))
        assertEquals(3000, WomanCompanionCalculators.getWaterTarget(isPregnant = true, extraWaterMl = 500))
        assertEquals(2500, WomanCompanionCalculators.getWaterTarget(isPregnant = false, extraWaterMl = 500))

        viewModel.addWater(250)
        awaitFlowCondition(viewModel.todayWaterLogState, viewModel.lastWaterAddedMlState) {
            viewModel.todayWaterLogState.value?.amountMl == 250 &&
                viewModel.lastWaterAddedMlState.value == 250
        }

        viewModel.addWater(330)
        awaitFlowCondition(viewModel.todayWaterLogState, viewModel.lastWaterAddedMlState) {
            viewModel.todayWaterLogState.value?.amountMl == 580 &&
                viewModel.lastWaterAddedMlState.value == 330
        }

        viewModel.undoLastWater()
        awaitFlowCondition(viewModel.todayWaterLogState, viewModel.lastWaterAddedMlState) {
            viewModel.todayWaterLogState.value?.amountMl == 250 &&
                viewModel.lastWaterAddedMlState.value == 250
        }

        viewModel.undoLastWater()
        awaitFlowCondition(viewModel.todayWaterLogState, viewModel.lastWaterAddedMlState) {
            viewModel.todayWaterLogState.value?.amountMl == 0 &&
                viewModel.lastWaterAddedMlState.value == null
        }

        viewModel.addWater(500)
        awaitFlowCondition(viewModel.todayWaterLogState) { viewModel.todayWaterLogState.value?.amountMl == 500 }

        viewModel.resetTodayWater()
        awaitFlowCondition(viewModel.todayWaterLogState, viewModel.lastWaterAddedMlState) {
            viewModel.todayWaterLogState.value?.amountMl == 0 &&
                viewModel.lastWaterAddedMlState.value == null
        }
    }

    @Test
    fun nutritionTracker_logsFoodEditsDeductsWaterAndRestores() {
        val koshary = EgyptianFoodRepository.presetFoods.first { it.name.contains("كشري") }
        viewModel.addNutritionMeal(
            mealType = "وجبة مصرية",
            description = koshary.name,
            calories = koshary.calories,
            iron = koshary.ironMg,
            folate = koshary.vitaminB_Mg * 100.0,
            calcium = koshary.calciumMg,
            omega3 = koshary.vitaminD_Mcg * 0.1,
            protein = koshary.protein,
            carbs = koshary.carbs,
            fat = koshary.fat,
            sugar = koshary.sugarG,
            fiber = koshary.fiberG,
            waterBenefit = 150,
            potassium = koshary.potassiumMg,
            sodium = koshary.sodiumMg,
            magnesium = koshary.magnesiumMg,
            vitaminC = koshary.vitaminC_Mg,
            vitaminA = koshary.vitaminA_Mcg
        )

        awaitFlowCondition(viewModel.todayNutritionLogsState, viewModel.todayWaterLogState) {
            viewModel.todayNutritionLogsState.value.any { it.description == koshary.name } &&
                (viewModel.todayWaterLogState.value?.amountMl ?: 0) == 150
        }

        val logged = viewModel.todayNutritionLogsState.value.first { it.description == koshary.name }
        assertEquals(koshary.calories, logged.calories)
        assertEquals(koshary.magnesiumMg, logged.magnesiumMg, 0.01)
        assertEquals(koshary.vitaminC_Mg, logged.vitaminC_Mg, 0.01)

        // Food-contributed water must not pollute direct cup undo history
        assertEquals(null, viewModel.lastWaterAddedMlState.value)

        // Edit logged meal
        val edited = logged.copy(description = "كشري معدل", calories = 480)
        viewModel.updateNutritionMeal(edited)
        awaitFlowCondition(viewModel.todayNutritionLogsState) {
            viewModel.todayNutritionLogsState.value.any { it.id == logged.id && it.description == "كشري معدل" && it.calories == 480 }
        }

        // Verify leafy_green and herb items are present in the food repository
        assertTrue(EgyptianFoodRepository.presetFoods.any { it.category == "leafy_green" })
        assertTrue(EgyptianFoodRepository.presetFoods.any { it.category == "herb" })

        // Delete with water benefit deduction
        viewModel.deleteNutritionMeal(edited, deductWaterBenefit = true)
        awaitFlowCondition(viewModel.todayNutritionLogsState, viewModel.todayWaterLogState) {
            viewModel.todayNutritionLogsState.value.none { it.id == edited.id } &&
                (viewModel.todayWaterLogState.value?.amountMl ?: -1) == 0
        }

        // Restore deleted meal
        viewModel.restoreNutritionMeal(edited)
        awaitFlowCondition(viewModel.todayNutritionLogsState) {
            viewModel.todayNutritionLogsState.value.any { it.id == edited.id && it.description == "كشري معدل" }
        }
    }

    @Test
    fun healthAndJournal_restoreDeletedItemsCleanly() {
        viewModel.addSymptom("صداع خفيف", 3, "صباحاً")
        awaitFlowCondition(viewModel.symptomLogsState) {
            viewModel.symptomLogsState.value.any { it.symptom == "صداع خفيف" }
        }
        val sym = viewModel.symptomLogsState.value.first { it.symptom == "صداع خفيف" }
        viewModel.deleteSymptom(sym)
        awaitFlowCondition(viewModel.symptomLogsState) {
            viewModel.symptomLogsState.value.none { it.id == sym.id }
        }
        viewModel.restoreSymptom(sym)
        awaitFlowCondition(viewModel.symptomLogsState) {
            viewModel.symptomLogsState.value.any { it.id == sym.id && it.symptom == "صداع خفيف" }
        }

        viewModel.addBloodPressureLog(118, 76, 72, "قياس طبيعي")
        awaitFlowCondition(viewModel.bloodPressureLogsState) {
            viewModel.bloodPressureLogsState.value.any { it.systolic == 118 && it.diastolic == 76 }
        }
        val bp = viewModel.bloodPressureLogsState.value.first { it.systolic == 118 && it.diastolic == 76 }
        viewModel.deleteBloodPressureLog(bp)
        awaitFlowCondition(viewModel.bloodPressureLogsState) {
            viewModel.bloodPressureLogsState.value.none { it.id == bp.id }
        }
        viewModel.restoreBloodPressureLog(bp)
        awaitFlowCondition(viewModel.bloodPressureLogsState) {
            viewModel.bloodPressureLogsState.value.any { it.id == bp.id && it.systolic == 118 }
        }

        viewModel.addJournalEntry("يوم جميل ومريح", "🌸 سعيدة")
        awaitFlowCondition(viewModel.journalEntriesState) {
            viewModel.journalEntriesState.value.any { it.content == "يوم جميل ومريح" }
        }
        val entry = viewModel.journalEntriesState.value.first { it.content == "يوم جميل ومريح" }
        viewModel.deleteJournal(entry)
        awaitFlowCondition(viewModel.journalEntriesState) {
            viewModel.journalEntriesState.value.none { it.id == entry.id }
        }
        viewModel.restoreJournal(entry)
        awaitFlowCondition(viewModel.journalEntriesState) {
            viewModel.journalEntriesState.value.any { it.id == entry.id && it.content == "يوم جميل ومريح" }
        }
    }
}
