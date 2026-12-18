package com.example.data

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.core.DataMigration
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

data class DashboardLayoutPreferences(
    val showBabyInfo: Boolean = true,
    val showQuickActions: Boolean = true,
    val showMeds: Boolean = true,
    val showVitals: Boolean = true,
    val showExplore: Boolean = true
) {
    fun isVisible(key: String): Boolean = when (key) {
        "sec_baby_info" -> showBabyInfo
        "sec_quick_actions" -> showQuickActions
        "sec_meds" -> showMeds
        "sec_vitals" -> showVitals
        "sec_explore" -> showExplore
        else -> true
    }
}

data class CustomHospitalBagEntry(
    val id: String,
    val title: String,
    val category: String,
    val tip: String? = null
)

data class LegacyOnboardingBackup(
    val motherName: String,
    val nickname: String,
    val birthDate: Long?,
    val isPregnant: Boolean,
    val lastPeriodDate: Long?,
    val lastPeriodEndDate: Long?,
    val hasHighBp: Boolean,
    val hasLowBp: Boolean,
    val hasDiabetes: Boolean,
    val chronicOthers: String
)

data class AppPreferencesSnapshot(
    val isUpdatesBannerDismissed: Boolean = false,
    val favoriteFoods: Set<String> = emptySet(),
    val foodLogCounts: Map<String, Int> = emptyMap(),
    val completedWorkoutsCount: Int = 0,
    val workoutStreak: Int = 0,
    val lastWorkoutDate: Long = 0L,
    val jouriChatHistory: List<Pair<String, Boolean>> = emptyList(),
    val jouriTtsAutoRead: Boolean = false,
    val jouriMemory: JouriMemoryProfile = JouriMemoryProfile(),
    val jouriLearningLastDebounceAt: Long = 0L,
    val bfTimerRunning: Boolean = false,
    val bfTimerSide: String = "يمين",
    val bfTimerStartMillis: Long = 0L,
    val nifasDurationDays: Int = 40,
    val showPastPregnancyMemories: Boolean = true,
    val hasExportedBackup: Boolean = false,
    val unsavedChangesSinceBackup: Int = 0,
    val backupReminderSnoozedUntil: Long = 0L,
    val lastBackupTimestamp: Long = 0L,
    val hasGeneratedDoctorReport: Boolean = false,
    val selectedBabyInnerTab: Int = 0,
    val savedMainTab: Int = 0,
    val activeSubScreen: String? = null,
    val lastSyncedHash: String? = null,
    val exactAlarmDismissedUntil: Long = 0L,
    val isWaterReminderEnabled: Boolean = false,
    val quietHoursEnabled: Boolean = true,
    val quietHoursStartHour: Int = 22,
    val quietHoursEndHour: Int = 7,
    val stealthModeFallback: Boolean = false,
    val weatherExtraWaterMl: Int = 0,
    val dashboardLayout: DashboardLayoutPreferences = DashboardLayoutPreferences(),
    val vitalsCardExpanded: Boolean = true,
    val dismissedMilestones: Set<String> = emptySet(),
    val hospitalBagCheckedIds: Set<String> = emptySet(),
    val hospitalBagCustomItems: List<CustomHospitalBagEntry> = emptyList(),
    val medStockNotifTimestamps: Map<Int, Long> = emptyMap(),
    val medStockNotifQuantities: Map<Int, Int> = emptyMap(),
    val medExpiryNotifTimestamps: Map<Int, Long> = emptyMap(),
    val stepLastSensorValue: Int = -1,
    val stepDayStartSensorValue: Int = -1,
    val stepLastKnownDay: Long = -1L
)

/**
 * Single Source of Truth (SSOT) for all app, UI, reminder, and Jouri preferences.
 * Backed by Jetpack DataStore with atomic one-time migration from legacy SharedPreferences.
 */
class AppPreferencesRepository private constructor(
    private val dataStore: DataStore<Preferences>
) {
    private object Keys {
        val LEGACY_MIGRATED = booleanPreferencesKey("legacy_prefs_migrated_v1")
        val UPDATES_BANNER_DISMISSED = booleanPreferencesKey("new_updates_banner_dismissed_v2")
        val FAVORITE_FOODS = stringSetPreferencesKey("favorites")
        val FOOD_LOG_COUNTS_JSON = stringPreferencesKey("food_log_counts_json")
        val COMPLETED_WORKOUTS = intPreferencesKey("completed_workouts")
        val WORKOUT_STREAK = intPreferencesKey("workout_streak")
        val LAST_WORKOUT_DATE = longPreferencesKey("last_workout_date")
        val JOURI_CHAT_HISTORY = stringPreferencesKey("jouri_chat_history_v1")
        val JOURI_TTS_AUTOREAD = booleanPreferencesKey("jouri_tts_autoread_v1")
        val JOURI_MEMORY_PROFILE = stringPreferencesKey("jouri_memory_profile_v1")
        val JOURI_LEARNING_LAST_DEBOUNCE = longPreferencesKey("jouri_learning_last_enqueue_at")
        val BF_TIMER_RUNNING = booleanPreferencesKey("bf_timer_running")
        val BF_TIMER_SIDE = stringPreferencesKey("bf_timer_side")
        val BF_TIMER_START = longPreferencesKey("bf_timer_start")
        val NIFAS_DURATION_DAYS = intPreferencesKey("nifas_duration_days")
        val SHOW_PAST_PREGNANCY_MEMORIES = booleanPreferencesKey("show_past_pregnancy_memories")
        val BADGE_BACKUP_EXPORTED = booleanPreferencesKey("badge_backup_exported")
        val UNSAVED_CHANGES_SINCE_BACKUP = intPreferencesKey("unsaved_changes_since_backup")
        val BACKUP_REMINDER_SNOOZED_UNTIL = longPreferencesKey("backup_reminder_snoozed_until")
        val LAST_BACKUP_TIMESTAMP = longPreferencesKey("last_backup_timestamp")
        val BADGE_DOCTOR_REPORT_GENERATED = booleanPreferencesKey("badge_doctor_report_generated")
        val LAST_BABY_INNER_TAB = intPreferencesKey("last_baby_inner_tab")
        val LAST_MAIN_TAB = intPreferencesKey("last_main_tab")
        val LAST_TOOLS_SUBSCREEN = stringPreferencesKey("last_tools_subscreen")
        val LAST_SYNCED_HASH = stringPreferencesKey("last_synced_hash")
        val EXACT_ALARM_DISMISSED_UNTIL = longPreferencesKey("exact_alarm_dismissed_until")
        val WATER_REMINDERS_ENABLED = booleanPreferencesKey("water_reminders_enabled")
        val QUIET_HOURS_ENABLED = booleanPreferencesKey("quiet_hours_enabled")
        val QUIET_HOURS_START = intPreferencesKey("quiet_hours_start")
        val QUIET_HOURS_END = intPreferencesKey("quiet_hours_end")
        val STEALTH_MODE_ENABLED = booleanPreferencesKey("stealth_mode_enabled")
        val WEATHER_EXTRA_WATER_ML = intPreferencesKey("weather_extra_water_ml")

        // Dashboard Layout
        val SEC_BABY_INFO = booleanPreferencesKey("sec_baby_info")
        val SEC_QUICK_ACTIONS = booleanPreferencesKey("sec_quick_actions")
        val SEC_MEDS = booleanPreferencesKey("sec_meds")
        val SEC_VITALS = booleanPreferencesKey("sec_vitals")
        val SEC_EXPLORE = booleanPreferencesKey("sec_explore")
        val VITALS_CARD_EXPANDED = booleanPreferencesKey("vitals_expanded")

        // Milestones & Hospital Bag
        val DISMISSED_MILESTONES = stringSetPreferencesKey("dismissed_milestones")
        val HOSPITAL_BAG_CHECKED_IDS = stringSetPreferencesKey("hospital_bag_checked_ids")
        val HOSPITAL_BAG_CUSTOM_ITEMS_JSON = stringPreferencesKey("hospital_bag_custom_items_json")

        // Medication notification cooldowns & Step sensor calibration
        val MED_NOTIF_COOLDOWNS_JSON = stringPreferencesKey("med_notif_cooldowns_json")
        val STEP_LAST_SENSOR_VALUE = intPreferencesKey("last_sensor_value")
        val STEP_DAY_START_SENSOR_VALUE = intPreferencesKey("day_start_sensor_value")
        val STEP_LAST_KNOWN_DAY = longPreferencesKey("last_known_day")
    }

    val preferencesFlow: Flow<AppPreferencesSnapshot> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs -> mapToSnapshot(prefs) }
        .distinctUntilChanged()

    suspend fun snapshot(): AppPreferencesSnapshot = preferencesFlow.first()

    fun snapshotBlocking(): AppPreferencesSnapshot = runBlocking { snapshot() }

    private fun mapToSnapshot(prefs: Preferences): AppPreferencesSnapshot {
        val countsMap = decodeIntStringMap(prefs[Keys.FOOD_LOG_COUNTS_JSON])
        val chatHistory = decodeChatHistory(prefs[Keys.JOURI_CHAT_HISTORY])
        val memory = JouriMemoryProfile.fromJson(prefs[Keys.JOURI_MEMORY_PROFILE])
        val customBag = decodeCustomHospitalBag(prefs[Keys.HOSPITAL_BAG_CUSTOM_ITEMS_JSON])
        val (stockTs, stockQty, expiryTs) = decodeMedCooldowns(prefs[Keys.MED_NOTIF_COOLDOWNS_JSON])

        return AppPreferencesSnapshot(
            isUpdatesBannerDismissed = prefs[Keys.UPDATES_BANNER_DISMISSED] ?: false,
            favoriteFoods = prefs[Keys.FAVORITE_FOODS] ?: emptySet(),
            foodLogCounts = countsMap,
            completedWorkoutsCount = prefs[Keys.COMPLETED_WORKOUTS] ?: 0,
            workoutStreak = prefs[Keys.WORKOUT_STREAK] ?: 0,
            lastWorkoutDate = prefs[Keys.LAST_WORKOUT_DATE] ?: 0L,
            jouriChatHistory = chatHistory,
            jouriTtsAutoRead = prefs[Keys.JOURI_TTS_AUTOREAD] ?: false,
            jouriMemory = memory,
            jouriLearningLastDebounceAt = prefs[Keys.JOURI_LEARNING_LAST_DEBOUNCE] ?: 0L,
            bfTimerRunning = prefs[Keys.BF_TIMER_RUNNING] ?: false,
            bfTimerSide = prefs[Keys.BF_TIMER_SIDE] ?: "يمين",
            bfTimerStartMillis = prefs[Keys.BF_TIMER_START] ?: 0L,
            nifasDurationDays = (prefs[Keys.NIFAS_DURATION_DAYS] ?: 40).coerceIn(1, 120),
            showPastPregnancyMemories = prefs[Keys.SHOW_PAST_PREGNANCY_MEMORIES] ?: true,
            hasExportedBackup = prefs[Keys.BADGE_BACKUP_EXPORTED] ?: false,
            unsavedChangesSinceBackup = prefs[Keys.UNSAVED_CHANGES_SINCE_BACKUP] ?: 0,
            backupReminderSnoozedUntil = prefs[Keys.BACKUP_REMINDER_SNOOZED_UNTIL] ?: 0L,
            lastBackupTimestamp = prefs[Keys.LAST_BACKUP_TIMESTAMP] ?: 0L,
            hasGeneratedDoctorReport = prefs[Keys.BADGE_DOCTOR_REPORT_GENERATED] ?: false,
            selectedBabyInnerTab = (prefs[Keys.LAST_BABY_INNER_TAB] ?: 0).coerceIn(0, 3),
            savedMainTab = (prefs[Keys.LAST_MAIN_TAB] ?: 0).coerceAtLeast(0),
            activeSubScreen = prefs[Keys.LAST_TOOLS_SUBSCREEN],
            lastSyncedHash = prefs[Keys.LAST_SYNCED_HASH],
            exactAlarmDismissedUntil = prefs[Keys.EXACT_ALARM_DISMISSED_UNTIL] ?: 0L,
            isWaterReminderEnabled = prefs[Keys.WATER_REMINDERS_ENABLED] ?: false,
            quietHoursEnabled = prefs[Keys.QUIET_HOURS_ENABLED] ?: true,
            quietHoursStartHour = prefs[Keys.QUIET_HOURS_START] ?: 22,
            quietHoursEndHour = prefs[Keys.QUIET_HOURS_END] ?: 7,
            stealthModeFallback = prefs[Keys.STEALTH_MODE_ENABLED] ?: false,
            weatherExtraWaterMl = prefs[Keys.WEATHER_EXTRA_WATER_ML] ?: 0,
            dashboardLayout = DashboardLayoutPreferences(
                showBabyInfo = prefs[Keys.SEC_BABY_INFO] ?: true,
                showQuickActions = prefs[Keys.SEC_QUICK_ACTIONS] ?: true,
                showMeds = prefs[Keys.SEC_MEDS] ?: true,
                showVitals = prefs[Keys.SEC_VITALS] ?: true,
                showExplore = prefs[Keys.SEC_EXPLORE] ?: true
            ),
            vitalsCardExpanded = prefs[Keys.VITALS_CARD_EXPANDED] ?: true,
            dismissedMilestones = prefs[Keys.DISMISSED_MILESTONES] ?: emptySet(),
            hospitalBagCheckedIds = prefs[Keys.HOSPITAL_BAG_CHECKED_IDS] ?: emptySet(),
            hospitalBagCustomItems = customBag,
            medStockNotifTimestamps = stockTs,
            medStockNotifQuantities = stockQty,
            medExpiryNotifTimestamps = expiryTs,
            stepLastSensorValue = prefs[Keys.STEP_LAST_SENSOR_VALUE] ?: -1,
            stepDayStartSensorValue = prefs[Keys.STEP_DAY_START_SENSOR_VALUE] ?: -1,
            stepLastKnownDay = prefs[Keys.STEP_LAST_KNOWN_DAY] ?: -1L
        )
    }

    // --- Mutations ---

    suspend fun setUpdatesBannerDismissed(dismissed: Boolean) {
        dataStore.edit { it[Keys.UPDATES_BANNER_DISMISSED] = dismissed }
    }

    suspend fun toggleFavoriteFood(foodName: String) {
        dataStore.edit { prefs ->
            val current = (prefs[Keys.FAVORITE_FOODS] ?: emptySet()).toMutableSet()
            if (!current.add(foodName)) current.remove(foodName)
            prefs[Keys.FAVORITE_FOODS] = current
        }
    }

    suspend fun incrementFoodLogCount(foodName: String) {
        dataStore.edit { prefs ->
            val map = decodeIntStringMap(prefs[Keys.FOOD_LOG_COUNTS_JSON]).toMutableMap()
            map[foodName] = (map[foodName] ?: 0) + 1
            prefs[Keys.FOOD_LOG_COUNTS_JSON] = encodeIntStringMap(map)
        }
    }

    suspend fun logCompletedWorkout(todayStartMillis: Long) {
        val oneDayMs = 24 * 60 * 60 * 1000L
        dataStore.edit { prefs ->
            val count = (prefs[Keys.COMPLETED_WORKOUTS] ?: 0) + 1
            val lastDate = prefs[Keys.LAST_WORKOUT_DATE] ?: 0L
            var streak = prefs[Keys.WORKOUT_STREAK] ?: 0
            streak = when {
                lastDate == 0L -> 1
                todayStartMillis - lastDate == 0L -> streak.coerceAtLeast(1)
                todayStartMillis - lastDate <= 2 * oneDayMs -> streak + 1
                else -> 1
            }
            prefs[Keys.COMPLETED_WORKOUTS] = count
            prefs[Keys.WORKOUT_STREAK] = streak
            prefs[Keys.LAST_WORKOUT_DATE] = todayStartMillis
        }
    }

    suspend fun saveJouriChatHistory(messages: List<Pair<String, Boolean>>) {
        val recent = messages.takeLast(40)
        val arr = JSONArray()
        recent.forEach { (text, isUser) ->
            arr.put(JSONObject().apply {
                put("text", text)
                put("isUser", isUser)
            })
        }
        dataStore.edit { it[Keys.JOURI_CHAT_HISTORY] = arr.toString() }
    }

    suspend fun clearJouriChatHistory() {
        dataStore.edit { it.remove(Keys.JOURI_CHAT_HISTORY) }
    }

    suspend fun setJouriTtsAutoRead(enabled: Boolean) {
        dataStore.edit { it[Keys.JOURI_TTS_AUTOREAD] = enabled }
    }

    suspend fun saveJouriMemory(profile: JouriMemoryProfile) {
        dataStore.edit { it[Keys.JOURI_MEMORY_PROFILE] = profile.toJson() }
    }

    suspend fun updateJouriLearningLastDebounce(timestampMillis: Long) {
        dataStore.edit { it[Keys.JOURI_LEARNING_LAST_DEBOUNCE] = timestampMillis }
    }

    suspend fun startBreastfeedingTimer(side: String, startMillis: Long) {
        dataStore.edit { prefs ->
            prefs[Keys.BF_TIMER_RUNNING] = true
            prefs[Keys.BF_TIMER_SIDE] = side
            prefs[Keys.BF_TIMER_START] = startMillis
        }
    }

    suspend fun setBreastfeedingTimerSide(side: String) {
        dataStore.edit { it[Keys.BF_TIMER_SIDE] = side }
    }

    suspend fun cancelBreastfeedingTimer() {
        dataStore.edit { prefs ->
            prefs[Keys.BF_TIMER_RUNNING] = false
            prefs[Keys.BF_TIMER_START] = 0L
        }
    }

    suspend fun setNifasDurationDays(days: Int) {
        dataStore.edit { it[Keys.NIFAS_DURATION_DAYS] = days.coerceIn(1, 120) }
    }

    suspend fun setShowPastPregnancyMemories(enabled: Boolean) {
        dataStore.edit { it[Keys.SHOW_PAST_PREGNANCY_MEMORIES] = enabled }
    }

    suspend fun incrementUnsavedChangesSinceBackup() {
        dataStore.edit { prefs ->
            prefs[Keys.UNSAVED_CHANGES_SINCE_BACKUP] = (prefs[Keys.UNSAVED_CHANGES_SINCE_BACKUP] ?: 0) + 1
        }
    }

    suspend fun snoozeBackupReminder(untilMillis: Long) {
        dataStore.edit { it[Keys.BACKUP_REMINDER_SNOOZED_UNTIL] = untilMillis }
    }

    suspend fun markBackupExported(nowMillis: Long) {
        dataStore.edit { prefs ->
            prefs[Keys.BADGE_BACKUP_EXPORTED] = true
            prefs[Keys.UNSAVED_CHANGES_SINCE_BACKUP] = 0
            prefs[Keys.LAST_BACKUP_TIMESTAMP] = nowMillis
        }
    }

    suspend fun markDoctorReportGenerated() {
        dataStore.edit { it[Keys.BADGE_DOCTOR_REPORT_GENERATED] = true }
    }

    suspend fun setBabyInnerTab(tabIndex: Int) {
        dataStore.edit { it[Keys.LAST_BABY_INNER_TAB] = tabIndex.coerceIn(0, 3) }
    }

    suspend fun setSavedMainTab(page: Int) {
        dataStore.edit { it[Keys.LAST_MAIN_TAB] = page.coerceAtLeast(0) }
    }

    suspend fun setActiveSubScreen(screen: String?) {
        dataStore.edit { prefs ->
            if (screen == null) prefs.remove(Keys.LAST_TOOLS_SUBSCREEN)
            else prefs[Keys.LAST_TOOLS_SUBSCREEN] = screen
        }
    }

    suspend fun setLastSyncedHash(hash: String) {
        dataStore.edit { it[Keys.LAST_SYNCED_HASH] = hash }
    }

    suspend fun setExactAlarmDismissedUntil(untilMillis: Long) {
        dataStore.edit { it[Keys.EXACT_ALARM_DISMISSED_UNTIL] = untilMillis }
    }

    suspend fun setWaterReminderEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.WATER_REMINDERS_ENABLED] = enabled }
    }

    suspend fun setQuietHoursEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.QUIET_HOURS_ENABLED] = enabled }
    }

    suspend fun setQuietHoursRange(startHour: Int, endHour: Int) {
        val safeStart = ((startHour % 24) + 24) % 24
        val safeEnd = ((endHour % 24) + 24) % 24
        dataStore.edit { prefs ->
            prefs[Keys.QUIET_HOURS_START] = safeStart
            prefs[Keys.QUIET_HOURS_END] = safeEnd
        }
    }

    suspend fun setStealthModeFallback(enabled: Boolean) {
        dataStore.edit { it[Keys.STEALTH_MODE_ENABLED] = enabled }
    }

    suspend fun setWeatherExtraWaterMl(extraMl: Int) {
        dataStore.edit { it[Keys.WEATHER_EXTRA_WATER_ML] = extraMl.coerceAtLeast(0) }
    }

    suspend fun setDashboardSectionVisibility(sectionKey: String, visible: Boolean) {
        dataStore.edit { prefs ->
            when (sectionKey) {
                "sec_baby_info" -> prefs[Keys.SEC_BABY_INFO] = visible
                "sec_quick_actions" -> prefs[Keys.SEC_QUICK_ACTIONS] = visible
                "sec_meds" -> prefs[Keys.SEC_MEDS] = visible
                "sec_vitals" -> prefs[Keys.SEC_VITALS] = visible
                "sec_explore" -> prefs[Keys.SEC_EXPLORE] = visible
            }
        }
    }

    suspend fun setVitalsCardExpanded(expanded: Boolean) {
        dataStore.edit { it[Keys.VITALS_CARD_EXPANDED] = expanded }
    }

    suspend fun dismissMilestone(pregnancyId: Int, week: Int) {
        val key = "${pregnancyId}_$week"
        dataStore.edit { prefs ->
            val updated = (prefs[Keys.DISMISSED_MILESTONES] ?: emptySet()).toMutableSet()
            updated.add(key)
            prefs[Keys.DISMISSED_MILESTONES] = updated
        }
    }

    suspend fun setHospitalBagItemChecked(itemId: String, checked: Boolean) {
        dataStore.edit { prefs ->
            val updated = (prefs[Keys.HOSPITAL_BAG_CHECKED_IDS] ?: emptySet()).toMutableSet()
            if (checked) updated.add(itemId) else updated.remove(itemId)
            prefs[Keys.HOSPITAL_BAG_CHECKED_IDS] = updated
        }
    }

    suspend fun addCustomHospitalBagItem(entry: CustomHospitalBagEntry) {
        dataStore.edit { prefs ->
            val list = decodeCustomHospitalBag(prefs[Keys.HOSPITAL_BAG_CUSTOM_ITEMS_JSON]).toMutableList()
            list.add(entry)
            prefs[Keys.HOSPITAL_BAG_CUSTOM_ITEMS_JSON] = encodeCustomHospitalBag(list)
        }
    }

    suspend fun removeCustomHospitalBagItem(itemId: String) {
        dataStore.edit { prefs ->
            val list = decodeCustomHospitalBag(prefs[Keys.HOSPITAL_BAG_CUSTOM_ITEMS_JSON])
                .filterNot { it.id == itemId }
            prefs[Keys.HOSPITAL_BAG_CUSTOM_ITEMS_JSON] = encodeCustomHospitalBag(list)
            val checked = (prefs[Keys.HOSPITAL_BAG_CHECKED_IDS] ?: emptySet()).toMutableSet()
            checked.remove(itemId)
            prefs[Keys.HOSPITAL_BAG_CHECKED_IDS] = checked
        }
    }

    suspend fun recordLowStockNotifSent(medId: Int, timestampMillis: Long, remainingQuantity: Int) {
        dataStore.edit { prefs ->
            val (stockTs, stockQty, expiryTs) = decodeMedCooldowns(prefs[Keys.MED_NOTIF_COOLDOWNS_JSON])
            val nextStockTs = stockTs.toMutableMap().apply { put(medId, timestampMillis) }
            val nextStockQty = stockQty.toMutableMap().apply { put(medId, remainingQuantity) }
            prefs[Keys.MED_NOTIF_COOLDOWNS_JSON] = encodeMedCooldowns(nextStockTs, nextStockQty, expiryTs)
        }
    }

    suspend fun recordExpiryNotifSent(medId: Int, timestampMillis: Long) {
        dataStore.edit { prefs ->
            val (stockTs, stockQty, expiryTs) = decodeMedCooldowns(prefs[Keys.MED_NOTIF_COOLDOWNS_JSON])
            val nextExpiryTs = expiryTs.toMutableMap().apply { put(medId, timestampMillis) }
            prefs[Keys.MED_NOTIF_COOLDOWNS_JSON] = encodeMedCooldowns(stockTs, stockQty, nextExpiryTs)
        }
    }

    suspend fun updateStepSensorCalibration(
        lastKnownDay: Long? = null,
        dayStartSensorValue: Int? = null,
        lastSensorValue: Int? = null,
        clearDayStartSensorValue: Boolean = false
    ) {
        dataStore.edit { prefs ->
            if (lastKnownDay != null) prefs[Keys.STEP_LAST_KNOWN_DAY] = lastKnownDay
            if (clearDayStartSensorValue) {
                prefs.remove(Keys.STEP_DAY_START_SENSOR_VALUE)
            } else if (dayStartSensorValue != null) {
                prefs[Keys.STEP_DAY_START_SENSOR_VALUE] = dayStartSensorValue
            }
            if (lastSensorValue != null) prefs[Keys.STEP_LAST_SENSOR_VALUE] = lastSensorValue
        }
    }

    suspend fun clearAll() {
        dataStore.edit { prefs ->
            prefs.clear()
            prefs[Keys.LEGACY_MIGRATED] = true
        }
    }

    companion object {
        private const val DATASTORE_NAME = "jouri_app_preferences"
        private val instances = ConcurrentHashMap<String, AppPreferencesRepository>()

        private val LEGACY_PROFILE_KEYS = setOf(
            "onboarding_completed_v1",
            "backup_mother_name",
            "backup_nickname",
            "backup_birth_date",
            "backup_is_pregnant",
            "backup_last_period_date",
            "backup_last_period_end_date",
            "backup_has_high_bp",
            "backup_has_low_bp",
            "backup_has_diabetes",
            "backup_chronic_others"
        )

        fun getInstance(context: Context): AppPreferencesRepository {
            val appContext = context.applicationContext
            val file = appContext.preferencesDataStoreFile(DATASTORE_NAME)
            val key = try {
                file.canonicalPath
            } catch (_: IOException) {
                file.absolutePath
            }
            return instances[key] ?: synchronized(this) {
                instances[key] ?: run {
                    val dataStore = PreferenceDataStoreFactory.create(
                        migrations = listOf(LegacySharedPrefsMigration(appContext)),
                        scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
                        produceFile = { appContext.preferencesDataStoreFile(DATASTORE_NAME) }
                    )
                    AppPreferencesRepository(dataStore).also { instances[key] = it }
                }
            }
        }

        /**
         * One-time legacy recovery helper:
         * Only reads legacy `backup_*` / `onboarding_completed_v1` if Room Pregnancy table is empty,
         * and always clears those duplicate legacy keys afterward so Room stays the single source of truth.
         */
        fun consumeLegacyOnboardingBackupIfPresent(context: Context): LegacyOnboardingBackup? {
            val prefs = context.applicationContext.getSharedPreferences("woman_companion_prefs", Context.MODE_PRIVATE)
            val hasCompleted = prefs.getBoolean("onboarding_completed_v1", false)
            val backup = if (hasCompleted) {
                LegacyOnboardingBackup(
                    motherName = prefs.getString("backup_mother_name", "جميلة") ?: "جميلة",
                    nickname = prefs.getString("backup_nickname", null)
                        ?: (prefs.getString("backup_mother_name", "جميلة") ?: "جميلة"),
                    birthDate = if (prefs.contains("backup_birth_date")) prefs.getLong("backup_birth_date", 0L) else null,
                    isPregnant = prefs.getBoolean("backup_is_pregnant", true),
                    lastPeriodDate = if (prefs.contains("backup_last_period_date")) prefs.getLong("backup_last_period_date", 0L) else null,
                    lastPeriodEndDate = if (prefs.contains("backup_last_period_end_date")) prefs.getLong("backup_last_period_end_date", 0L) else null,
                    hasHighBp = prefs.getBoolean("backup_has_high_bp", false),
                    hasLowBp = prefs.getBoolean("backup_has_low_bp", false),
                    hasDiabetes = prefs.getBoolean("backup_has_diabetes", false),
                    chronicOthers = prefs.getString("backup_chronic_others", "") ?: ""
                )
            } else {
                null
            }
            if (LEGACY_PROFILE_KEYS.any { prefs.contains(it) }) {
                val editor = prefs.edit()
                LEGACY_PROFILE_KEYS.forEach { editor.remove(it) }
                editor.commit()
            }
            return backup
        }

        internal fun clearAllLegacyPreferenceFiles(context: Context) {
            val appCtx = context.applicationContext
            listOf(
                "woman_companion_prefs",
                "dashboard_layout_prefs",
                "dashboard_card_expansions",
                "milestone_prefs",
                "hospital_bag_prefs"
            ).forEach { name ->
                appCtx.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear().commit()
            }
        }

        private class LegacySharedPrefsMigration(
            private val appContext: Context
        ) : DataMigration<Preferences> {

            override suspend fun shouldMigrate(currentData: Preferences): Boolean {
                if (currentData[Keys.LEGACY_MIGRATED] == true) return false
                val main = appContext.getSharedPreferences("woman_companion_prefs", Context.MODE_PRIVATE)
                val layout = appContext.getSharedPreferences("dashboard_layout_prefs", Context.MODE_PRIVATE)
                val expansions = appContext.getSharedPreferences("dashboard_card_expansions", Context.MODE_PRIVATE)
                val milestones = appContext.getSharedPreferences("milestone_prefs", Context.MODE_PRIVATE)
                val bag = appContext.getSharedPreferences("hospital_bag_prefs", Context.MODE_PRIVATE)
                val hasNonProfileMainKeys = main.all.keys.any { it !in LEGACY_PROFILE_KEYS }
                return hasNonProfileMainKeys ||
                    layout.all.isNotEmpty() ||
                    expansions.all.isNotEmpty() ||
                    milestones.all.isNotEmpty() ||
                    bag.all.isNotEmpty()
            }

            override suspend fun migrate(currentData: Preferences): Preferences {
                val mutable = currentData.toMutablePreferences()
                val main = appContext.getSharedPreferences("woman_companion_prefs", Context.MODE_PRIVATE)
                val layout = appContext.getSharedPreferences("dashboard_layout_prefs", Context.MODE_PRIVATE)
                val expansions = appContext.getSharedPreferences("dashboard_card_expansions", Context.MODE_PRIVATE)
                val milestones = appContext.getSharedPreferences("milestone_prefs", Context.MODE_PRIVATE)
                val bag = appContext.getSharedPreferences("hospital_bag_prefs", Context.MODE_PRIVATE)

                migrateMainPrefs(main, bag, mutable)

                if (layout.contains("sec_baby_info")) mutable[Keys.SEC_BABY_INFO] = layout.getBoolean("sec_baby_info", true)
                if (layout.contains("sec_quick_actions")) mutable[Keys.SEC_QUICK_ACTIONS] = layout.getBoolean("sec_quick_actions", true)
                if (layout.contains("sec_meds")) mutable[Keys.SEC_MEDS] = layout.getBoolean("sec_meds", true)
                if (layout.contains("sec_vitals")) mutable[Keys.SEC_VITALS] = layout.getBoolean("sec_vitals", true)
                if (layout.contains("sec_explore")) mutable[Keys.SEC_EXPLORE] = layout.getBoolean("sec_explore", true)

                if (expansions.contains("vitals_expanded")) {
                    mutable[Keys.VITALS_CARD_EXPANDED] = expansions.getBoolean("vitals_expanded", true)
                }

                val dismissed = mutableSetOf<String>()
                milestones.all.forEach { (k, v) ->
                    if (k.startsWith("milestone_dismissed_") && (v as? Boolean == true)) {
                        dismissed.add(k.removePrefix("milestone_dismissed_"))
                    }
                }
                if (dismissed.isNotEmpty()) {
                    mutable[Keys.DISMISSED_MILESTONES] = (mutable[Keys.DISMISSED_MILESTONES] ?: emptySet()) + dismissed
                }

                mutable[Keys.LEGACY_MIGRATED] = true
                return mutable.toPreferences()
            }

            override suspend fun cleanUp() {
                val main = appContext.getSharedPreferences("woman_companion_prefs", Context.MODE_PRIVATE)
                val mainEditor = main.edit()
                main.all.keys.filter { it !in LEGACY_PROFILE_KEYS }.forEach { mainEditor.remove(it) }
                mainEditor.commit()

                appContext.getSharedPreferences("dashboard_layout_prefs", Context.MODE_PRIVATE).edit().clear().commit()
                appContext.getSharedPreferences("dashboard_card_expansions", Context.MODE_PRIVATE).edit().clear().commit()
                appContext.getSharedPreferences("milestone_prefs", Context.MODE_PRIVATE).edit().clear().commit()
                appContext.getSharedPreferences("hospital_bag_prefs", Context.MODE_PRIVATE).edit().clear().commit()
            }

            private fun migrateMainPrefs(
                main: SharedPreferences,
                legacyBag: SharedPreferences,
                mutable: androidx.datastore.preferences.core.MutablePreferences
            ) {
                if (main.contains("new_updates_banner_dismissed_v2")) {
                    mutable[Keys.UPDATES_BANNER_DISMISSED] = main.getBoolean("new_updates_banner_dismissed_v2", false)
                }
                main.getStringSet("favorites", null)?.let { mutable[Keys.FAVORITE_FOODS] = it.toSet() }
                if (main.contains("completed_workouts")) mutable[Keys.COMPLETED_WORKOUTS] = main.getInt("completed_workouts", 0)
                if (main.contains("workout_streak")) mutable[Keys.WORKOUT_STREAK] = main.getInt("workout_streak", 0)
                if (main.contains("last_workout_date")) mutable[Keys.LAST_WORKOUT_DATE] = main.getLong("last_workout_date", 0L)
                main.getString("jouri_chat_history_v1", null)?.let { mutable[Keys.JOURI_CHAT_HISTORY] = it }
                if (main.contains("jouri_tts_autoread_v1")) mutable[Keys.JOURI_TTS_AUTOREAD] = main.getBoolean("jouri_tts_autoread_v1", false)
                main.getString("jouri_memory_profile_v1", null)?.let { mutable[Keys.JOURI_MEMORY_PROFILE] = it }
                if (main.contains("jouri_learning_last_enqueue_at")) {
                    mutable[Keys.JOURI_LEARNING_LAST_DEBOUNCE] = main.getLong("jouri_learning_last_enqueue_at", 0L)
                }
                if (main.contains("bf_timer_running")) mutable[Keys.BF_TIMER_RUNNING] = main.getBoolean("bf_timer_running", false)
                main.getString("bf_timer_side", null)?.let { mutable[Keys.BF_TIMER_SIDE] = it }
                if (main.contains("bf_timer_start")) mutable[Keys.BF_TIMER_START] = main.getLong("bf_timer_start", 0L)
                if (main.contains("nifas_duration_days")) mutable[Keys.NIFAS_DURATION_DAYS] = main.getInt("nifas_duration_days", 40)
                if (main.contains("show_past_pregnancy_memories")) {
                    mutable[Keys.SHOW_PAST_PREGNANCY_MEMORIES] = main.getBoolean("show_past_pregnancy_memories", true)
                }
                if (main.contains("badge_backup_exported")) mutable[Keys.BADGE_BACKUP_EXPORTED] = main.getBoolean("badge_backup_exported", false)
                if (main.contains("unsaved_changes_since_backup")) {
                    mutable[Keys.UNSAVED_CHANGES_SINCE_BACKUP] = main.getInt("unsaved_changes_since_backup", 0)
                }
                if (main.contains("backup_reminder_snoozed_until")) {
                    mutable[Keys.BACKUP_REMINDER_SNOOZED_UNTIL] = main.getLong("backup_reminder_snoozed_until", 0L)
                }
                if (main.contains("last_backup_timestamp")) mutable[Keys.LAST_BACKUP_TIMESTAMP] = main.getLong("last_backup_timestamp", 0L)
                if (main.contains("badge_doctor_report_generated")) {
                    mutable[Keys.BADGE_DOCTOR_REPORT_GENERATED] = main.getBoolean("badge_doctor_report_generated", false)
                }
                if (main.contains("last_baby_inner_tab")) mutable[Keys.LAST_BABY_INNER_TAB] = main.getInt("last_baby_inner_tab", 0)
                if (main.contains("last_main_tab")) mutable[Keys.LAST_MAIN_TAB] = main.getInt("last_main_tab", 0)
                main.getString("last_tools_subscreen", null)?.let { mutable[Keys.LAST_TOOLS_SUBSCREEN] = it }
                main.getString("last_synced_hash", null)?.let { mutable[Keys.LAST_SYNCED_HASH] = it }
                if (main.contains("exact_alarm_dismissed_until")) {
                    mutable[Keys.EXACT_ALARM_DISMISSED_UNTIL] = main.getLong("exact_alarm_dismissed_until", 0L)
                }
                if (main.contains("water_reminders_enabled")) mutable[Keys.WATER_REMINDERS_ENABLED] = main.getBoolean("water_reminders_enabled", false)
                if (main.contains("quiet_hours_enabled")) mutable[Keys.QUIET_HOURS_ENABLED] = main.getBoolean("quiet_hours_enabled", true)
                if (main.contains("quiet_hours_start")) mutable[Keys.QUIET_HOURS_START] = main.getInt("quiet_hours_start", 22)
                if (main.contains("quiet_hours_end")) mutable[Keys.QUIET_HOURS_END] = main.getInt("quiet_hours_end", 7)
                if (main.contains("stealth_mode_enabled")) mutable[Keys.STEALTH_MODE_ENABLED] = main.getBoolean("stealth_mode_enabled", false)
                if (main.contains("weather_extra_water_ml")) mutable[Keys.WEATHER_EXTRA_WATER_ML] = main.getInt("weather_extra_water_ml", 0)
                if (main.contains("last_sensor_value")) mutable[Keys.STEP_LAST_SENSOR_VALUE] = main.getInt("last_sensor_value", -1)
                if (main.contains("day_start_sensor_value")) mutable[Keys.STEP_DAY_START_SENSOR_VALUE] = main.getInt("day_start_sensor_value", -1)
                if (main.contains("last_known_day")) mutable[Keys.STEP_LAST_KNOWN_DAY] = main.getLong("last_known_day", -1L)

                // Food counts
                val counts = mutableMapOf<String, Int>()
                main.all.forEach { (k, v) ->
                    if (k.startsWith("count_") && v is Int) {
                        counts[k.removePrefix("count_")] = v
                    }
                }
                if (counts.isNotEmpty()) {
                    mutable[Keys.FOOD_LOG_COUNTS_JSON] = encodeIntStringMap(counts)
                }

                // Med notification cooldowns
                val stockTs = mutableMapOf<Int, Long>()
                val stockQty = mutableMapOf<Int, Int>()
                val expiryTs = mutableMapOf<Int, Long>()
                main.all.forEach { (k, v) ->
                    when {
                        k.startsWith("last_low_stock_notif_") && v is Long -> {
                            k.removePrefix("last_low_stock_notif_").toIntOrNull()?.let { stockTs[it] = v }
                        }
                        k.startsWith("last_low_stock_qty_") && v is Int -> {
                            k.removePrefix("last_low_stock_qty_").toIntOrNull()?.let { stockQty[it] = v }
                        }
                        k.startsWith("last_expiry_notif_") && v is Long -> {
                            k.removePrefix("last_expiry_notif_").toIntOrNull()?.let { expiryTs[it] = v }
                        }
                    }
                }
                if (stockTs.isNotEmpty() || stockQty.isNotEmpty() || expiryTs.isNotEmpty()) {
                    mutable[Keys.MED_NOTIF_COOLDOWNS_JSON] = encodeMedCooldowns(stockTs, stockQty, expiryTs)
                }

                // Hospital bag (merge legacy hospital_bag_prefs + main)
                val checkedIds = mutableSetOf<String>()
                val customItems = mutableListOf<CustomHospitalBagEntry>()
                val bagSource = if (main.contains("hospital_bag_migrated") || main.all.keys.any { it.startsWith("item_") || it == "custom_items_count" }) {
                    main
                } else {
                    legacyBag
                }
                bagSource.all.forEach { (k, v) ->
                    if (k.startsWith("item_") && v == true) {
                        checkedIds.add(k.removePrefix("item_"))
                    }
                }
                val customCount = bagSource.getInt("custom_items_count", 0)
                for (i in 0 until customCount) {
                    val id = bagSource.getString("custom_${i}_id", null) ?: continue
                    val title = bagSource.getString("custom_${i}_title", "") ?: ""
                    val cat = bagSource.getString("custom_${i}_cat", "MOM") ?: "MOM"
                    val tip = bagSource.getString("custom_${i}_tip", null)
                    customItems.add(CustomHospitalBagEntry(id = id, title = title, category = cat, tip = tip))
                }
                if (checkedIds.isNotEmpty()) {
                    mutable[Keys.HOSPITAL_BAG_CHECKED_IDS] = checkedIds
                }
                if (customItems.isNotEmpty()) {
                    mutable[Keys.HOSPITAL_BAG_CUSTOM_ITEMS_JSON] = encodeCustomHospitalBag(customItems)
                }
            }
        }

        private fun decodeIntStringMap(raw: String?): Map<String, Int> {
            if (raw.isNullOrBlank()) return emptyMap()
            return try {
                val obj = JSONObject(raw)
                val result = mutableMapOf<String, Int>()
                obj.keys().forEach { key -> result[key] = obj.optInt(key, 0) }
                result
            } catch (_: Exception) {
                emptyMap()
            }
        }

        private fun encodeIntStringMap(map: Map<String, Int>): String {
            val obj = JSONObject()
            map.forEach { (k, v) -> obj.put(k, v) }
            return obj.toString()
        }

        private fun decodeChatHistory(raw: String?): List<Pair<String, Boolean>> {
            if (raw.isNullOrBlank()) return emptyList()
            return try {
                val arr = JSONArray(raw)
                val list = mutableListOf<Pair<String, Boolean>>()
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val text = obj.optString("text", "")
                    val isUser = obj.optBoolean("isUser", false)
                    if (text.isNotBlank()) list.add(text to isUser)
                }
                list
            } catch (_: Exception) {
                emptyList()
            }
        }

        private fun decodeCustomHospitalBag(raw: String?): List<CustomHospitalBagEntry> {
            if (raw.isNullOrBlank()) return emptyList()
            return try {
                val arr = JSONArray(raw)
                val list = mutableListOf<CustomHospitalBagEntry>()
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val id = obj.optString("id", "")
                    val title = obj.optString("title", "")
                    if (id.isNotBlank() && title.isNotBlank()) {
                        list.add(
                            CustomHospitalBagEntry(
                                id = id,
                                title = title,
                                category = obj.optString("category", "MOM"),
                                tip = obj.optString("tip").takeIf { it.isNotBlank() }
                            )
                        )
                    }
                }
                list
            } catch (_: Exception) {
                emptyList()
            }
        }

        private fun encodeCustomHospitalBag(items: List<CustomHospitalBagEntry>): String {
            val arr = JSONArray()
            items.forEach { item ->
                arr.put(JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("category", item.category)
                    if (!item.tip.isNullOrBlank()) put("tip", item.tip)
                })
            }
            return arr.toString()
        }

        private fun decodeMedCooldowns(raw: String?): Triple<Map<Int, Long>, Map<Int, Int>, Map<Int, Long>> {
            if (raw.isNullOrBlank()) return Triple(emptyMap(), emptyMap(), emptyMap())
            return try {
                val obj = JSONObject(raw)
                val stockTs = mutableMapOf<Int, Long>()
                val stockQty = mutableMapOf<Int, Int>()
                val expiryTs = mutableMapOf<Int, Long>()
                obj.optJSONObject("stockTs")?.let { o ->
                    o.keys().forEach { k -> k.toIntOrNull()?.let { stockTs[it] = o.optLong(k, 0L) } }
                }
                obj.optJSONObject("stockQty")?.let { o ->
                    o.keys().forEach { k -> k.toIntOrNull()?.let { stockQty[it] = o.optInt(k, Int.MAX_VALUE) } }
                }
                obj.optJSONObject("expiryTs")?.let { o ->
                    o.keys().forEach { k -> k.toIntOrNull()?.let { expiryTs[it] = o.optLong(k, 0L) } }
                }
                Triple(stockTs, stockQty, expiryTs)
            } catch (_: Exception) {
                Triple(emptyMap(), emptyMap(), emptyMap())
            }
        }

        private fun encodeMedCooldowns(
            stockTs: Map<Int, Long>,
            stockQty: Map<Int, Int>,
            expiryTs: Map<Int, Long>
        ): String {
            return JSONObject().apply {
                put("stockTs", JSONObject().apply { stockTs.forEach { (k, v) -> put(k.toString(), v) } })
                put("stockQty", JSONObject().apply { stockQty.forEach { (k, v) -> put(k.toString(), v) } })
                put("expiryTs", JSONObject().apply { expiryTs.forEach { (k, v) -> put(k.toString(), v) } })
            }.toString()
        }
    }
}
