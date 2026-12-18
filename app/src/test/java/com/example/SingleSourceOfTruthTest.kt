package com.example

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.AppPreferencesRepository
import com.example.data.CustomHospitalBagEntry
import com.example.data.JouriLearningEngine
import com.example.data.JouriMemoryProfile
import com.example.data.PregnancyEntity
import com.example.data.WomanCompanionRepository
import com.example.reminder.ReminderScheduler
import com.example.viewmodel.WomanCompanionViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SingleSourceOfTruthTest {

    private lateinit var app: Application
    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun oneTimeLegacySharedPreferencesMigrationMovesAllFiveFilesToDataStoreAndCleansUp() = runBlocking {
        // Seed all 5 legacy SharedPreferences files BEFORE instantiating AppPreferencesRepository
        val profile = JouriMemoryProfile(
            learningGeneration = 4,
            totalAnalyzedRecords = 42,
            discoveredPatterns = listOf("انخفاض الماء مرتبط بصداع خفيف")
        )
        app.getSharedPreferences("woman_companion_prefs", Context.MODE_PRIVATE).edit()
            .putBoolean("onboarding_completed_v1", true)
            .putString("backup_mother_name", "نور")
            .putBoolean("water_reminders_enabled", true)
            .putBoolean("quiet_hours_enabled", false)
            .putInt("quiet_hours_start", 23)
            .putInt("quiet_hours_end", 6)
            .putInt("workout_streak", 5)
            .putInt("weather_extra_water_ml", 300)
            .putString("jouri_memory_profile_v1", profile.toJson())
            .putInt("count_أفوكادو", 3)
            .putLong("last_low_stock_notif_7", 123456789L)
            .putInt("last_low_stock_qty_7", 2)
            .putLong("last_expiry_notif_9", 987654321L)
            .putInt("last_sensor_value", 1500)
            .putInt("day_start_sensor_value", 1100)
            .putLong("last_known_day", 20260510L)
            .commit()

        app.getSharedPreferences("dashboard_layout_prefs", Context.MODE_PRIVATE).edit()
            .putBoolean("sec_baby_info", false)
            .putBoolean("sec_vitals", true)
            .putBoolean("sec_explore", false)
            .commit()

        app.getSharedPreferences("dashboard_card_expansions", Context.MODE_PRIVATE).edit()
            .putBoolean("vitals_expanded", false)
            .commit()

        app.getSharedPreferences("milestone_prefs", Context.MODE_PRIVATE).edit()
            .putBoolean("milestone_dismissed_1_24", true)
            .putBoolean("milestone_dismissed_2_12", true)
            .commit()

        app.getSharedPreferences("hospital_bag_prefs", Context.MODE_PRIVATE).edit()
            .putBoolean("item_m1", true)
            .putBoolean("item_b2", true)
            .putInt("custom_items_count", 1)
            .putString("custom_0_id", "c_100")
            .putString("custom_0_title", "مصحف صغير")
            .putString("custom_0_cat", "MOM")
            .putString("custom_0_tip", "في الجيب الأمامي")
            .commit()

        val prefsRepo = AppPreferencesRepository.getInstance(app)
        val snap = prefsRepo.snapshot()

        // Verify all 5 files migrated accurately into unified DataStore SSOT
        assertTrue(snap.isWaterReminderEnabled)
        assertFalse(snap.quietHoursEnabled)
        assertEquals(23, snap.quietHoursStartHour)
        assertEquals(6, snap.quietHoursEndHour)
        assertEquals(5, snap.workoutStreak)
        assertEquals(300, snap.weatherExtraWaterMl)
        assertEquals(4, snap.jouriMemory.learningGeneration)
        assertEquals(3, snap.foodLogCounts["أفوكادو"])
        assertEquals(123456789L, snap.medStockNotifTimestamps[7])
        assertEquals(2, snap.medStockNotifQuantities[7])
        assertEquals(987654321L, snap.medExpiryNotifTimestamps[9])
        assertEquals(1500, snap.stepLastSensorValue)
        assertEquals(1100, snap.stepDayStartSensorValue)
        assertEquals(20260510L, snap.stepLastKnownDay)

        assertFalse(snap.dashboardLayout.showBabyInfo)
        assertTrue(snap.dashboardLayout.showVitals)
        assertFalse(snap.dashboardLayout.showExplore)
        assertFalse(snap.vitalsCardExpanded)
        assertEquals(setOf("1_24", "2_12"), snap.dismissedMilestones)
        assertEquals(setOf("m1", "b2"), snap.hospitalBagCheckedIds)
        assertEquals(1, snap.hospitalBagCustomItems.size)
        assertEquals("مصحف صغير", snap.hospitalBagCustomItems.first().title)

        // Legacy non-profile files & keys should be cleaned up automatically
        val mainLegacy = app.getSharedPreferences("woman_companion_prefs", Context.MODE_PRIVATE)
        assertFalse(mainLegacy.contains("water_reminders_enabled"))
        assertFalse(mainLegacy.contains("workout_streak"))
        assertTrue(app.getSharedPreferences("dashboard_layout_prefs", Context.MODE_PRIVATE).all.isEmpty())
        assertTrue(app.getSharedPreferences("dashboard_card_expansions", Context.MODE_PRIVATE).all.isEmpty())
        assertTrue(app.getSharedPreferences("milestone_prefs", Context.MODE_PRIVATE).all.isEmpty())
        assertTrue(app.getSharedPreferences("hospital_bag_prefs", Context.MODE_PRIVATE).all.isEmpty())

        // Legacy onboarding/profile keys are preserved until Room consumes them
        assertTrue(mainLegacy.getBoolean("onboarding_completed_v1", false))
        assertEquals("نور", mainLegacy.getString("backup_mother_name", null))
    }

    private fun awaitMainCondition(timeoutMs: Long = 5000L, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (!condition() && System.currentTimeMillis() < deadline) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(15)
        }
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertTrue("Timed out waiting for SSOT state condition", condition())
    }

    @Test
    fun legacyOnboardingBackupMigratesOnceToRoomAndRemovesDuplicateSharedPrefs() {
        app.getSharedPreferences("woman_companion_prefs", Context.MODE_PRIVATE).edit()
            .putBoolean("onboarding_completed_v1", true)
            .putString("backup_mother_name", "مريم")
            .putString("backup_nickname", "أم حمزة")
            .putBoolean("backup_is_pregnant", true)
            .putLong("backup_last_period_date", 1_770_000_000_000L)
            .putBoolean("backup_has_high_bp", true)
            .putString("backup_chronic_others", "حساسية لاكتوز")
            .commit()

        val vmRepo = WomanCompanionRepository(db.womanCompanionDao())
        val viewModel = WomanCompanionViewModel(app, vmRepo)

        // Gate must wait until legacy migration finishes before declaring initial load complete
        awaitMainCondition { viewModel.isInitialLoadComplete.value }

        val migrated = viewModel.pregnancyState.value
        assertNotNull(migrated)
        assertTrue(migrated!!.isOnboardingCompleted)
        assertEquals("مريم", migrated.motherName)
        assertEquals("أم حمزة", migrated.nickname)
        assertTrue(migrated.hasHighBp)
        assertEquals("حساسية لاكتوز", migrated.chronicOthers)

        // Duplicate legacy profile keys must be gone after Room consumption
        val mainLegacy = app.getSharedPreferences("woman_companion_prefs", Context.MODE_PRIVATE)
        assertFalse(mainLegacy.contains("onboarding_completed_v1"))
        assertFalse(mainLegacy.contains("backup_mother_name"))
        assertFalse(mainLegacy.contains("backup_is_pregnant"))
    }

    @Test
    fun jouriLearningEngineAndSchedulerReadAndPropagateThroughSingleDataStoreSsot() = runBlocking {
        val prefsRepo = AppPreferencesRepository.getInstance(app)

        val evolved = JouriMemoryProfile(
            learningGeneration = 7,
            totalAnalyzedRecords = 110,
            discoveredPatterns = listOf("نوم أعمق عند شرب ٢ لتر ماء")
        )
        JouriLearningEngine.saveProfileAsync(app, evolved)

        val observed = prefsRepo.preferencesFlow.first { it.jouriMemory.learningGeneration == 7 }
        assertEquals(110, observed.jouriMemory.totalAnalyzedRecords)
        assertEquals("نوم أعمق عند شرب ٢ لتر ماء", observed.jouriMemory.discoveredPatterns.first())

        // Quiet hours updated in AppPreferencesRepository reflect in ReminderScheduler SSOT readers
        prefsRepo.setQuietHoursEnabled(true)
        prefsRepo.setQuietHoursRange(startHour = 21, endHour = 6)
        val at2100 = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.MAY, 10, 21, 30, 0)
        }.timeInMillis
        val at1200 = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.MAY, 10, 12, 0, 0)
        }.timeInMillis
        assertTrue(ReminderScheduler.isQuietHoursActiveNowAsync(app, at2100))
        assertFalse(ReminderScheduler.isQuietHoursActiveNowAsync(app, at1200))
    }

    @Test
    fun viewModelUiMutationsAndClearAllMaintainConsistentSsotWithoutSharedPrefs() {
        val vmRepo = WomanCompanionRepository(db.womanCompanionDao())
        runBlocking {
            vmRepo.savePregnancy(
                PregnancyEntity(
                    id = 1,
                    motherName = "سلمى",
                    isPregnant = true,
                    isOnboardingCompleted = true
                )
            )
        }
        val viewModel = WomanCompanionViewModel(app, vmRepo)
        awaitMainCondition { viewModel.isInitialLoadComplete.value }

        viewModel.setDashboardSectionVisibility("sec_meds", false)
        viewModel.setVitalsCardExpanded(false)
        viewModel.dismissMilestone(1, 28)
        viewModel.setHospitalBagItemChecked("m1", true)
        viewModel.addCustomHospitalBagItem("c_99", "كمامة قطنية", "MOM", "احتياطية")

        awaitMainCondition {
            !viewModel.dashboardLayoutState.value.showMeds &&
                !viewModel.vitalsCardExpandedState.value &&
                "1_28" in viewModel.dismissedMilestonesState.value &&
                "m1" in viewModel.hospitalBagCheckedIdsState.value &&
                viewModel.hospitalBagCustomItemsState.value.any { entry -> entry.id == "c_99" }
        }

        val prefsRepo = AppPreferencesRepository.getInstance(app)
        val updated = runBlocking { prefsRepo.snapshot() }
        assertFalse(updated.dashboardLayout.showMeds)
        assertFalse(updated.vitalsCardExpanded)

        // Ensure no direct writes went back into legacy UI SharedPreferences files
        assertTrue(app.getSharedPreferences("dashboard_layout_prefs", Context.MODE_PRIVATE).all.isEmpty())
        assertTrue(app.getSharedPreferences("dashboard_card_expansions", Context.MODE_PRIVATE).all.isEmpty())
        assertTrue(app.getSharedPreferences("milestone_prefs", Context.MODE_PRIVATE).all.isEmpty())
        assertTrue(app.getSharedPreferences("hospital_bag_prefs", Context.MODE_PRIVATE).all.isEmpty())

        // Factory reset clears both Room and DataStore SSOT back to clean defaults
        viewModel.factoryReset()
        awaitMainCondition {
            viewModel.dashboardLayoutState.value.showMeds &&
                viewModel.vitalsCardExpandedState.value &&
                viewModel.dismissedMilestonesState.value.isEmpty() &&
                viewModel.hospitalBagCheckedIdsState.value.isEmpty() &&
                viewModel.hospitalBagCustomItemsState.value.isEmpty() &&
                viewModel.pregnancyState.value == null
        }

        val resetSnapshot = runBlocking { prefsRepo.snapshot() }
        assertTrue(resetSnapshot.dashboardLayout.showMeds)
        assertNull(runBlocking { vmRepo.getPregnancy() })
    }
}
