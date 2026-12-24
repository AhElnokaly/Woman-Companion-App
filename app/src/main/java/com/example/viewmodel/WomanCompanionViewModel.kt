package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.reminder.ReminderScheduler
import com.example.util.GitHubAppUpdater
import com.example.util.GitHubReleaseInfo
import com.example.util.UpdateStatus
import com.example.widget.WomanCompanionAppWidget
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Calendar
import java.util.TimeZone

class WomanCompanionViewModel(
    application: Application,
    val repository: WomanCompanionRepository
) : AndroidViewModel(application) {

    internal val coroutineExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.e("WomanCompanionVM", "Unhandled exception in coroutine", throwable)
    }

    // Single Source of Truth for app, UI, reminder, and Jouri preferences
    val preferencesRepository: AppPreferencesRepository = AppPreferencesRepository.getInstance(application)
    private val initialPrefsSnapshot: AppPreferencesSnapshot = preferencesRepository.snapshotBlocking()

    val preferencesState: StateFlow<AppPreferencesSnapshot> = preferencesRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, initialPrefsSnapshot)

    private fun <T> prefSlice(
        initial: T,
        mapper: (AppPreferencesSnapshot) -> T
    ): StateFlow<T> = preferencesState
        .map(mapper)
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, initial)

    val isUpdatesBannerDismissed: StateFlow<Boolean> =
        prefSlice(initialPrefsSnapshot.isUpdatesBannerDismissed) { it.isUpdatesBannerDismissed }

    fun dismissUpdatesBanner() {
        viewModelScope.launch(coroutineExceptionHandler) {
            preferencesRepository.setUpdatesBannerDismissed(true)
        }
    }

    val favoriteFoods: StateFlow<Set<String>> =
        prefSlice(initialPrefsSnapshot.favoriteFoods) { it.favoriteFoods }

    val foodLogCounts: StateFlow<Map<String, Int>> =
        prefSlice(initialPrefsSnapshot.foodLogCounts) { it.foodLogCounts }

    fun toggleFavoriteFood(foodName: String) {
        viewModelScope.launch(coroutineExceptionHandler) {
            preferencesRepository.toggleFavoriteFood(foodName)
        }
    }

    fun incrementFoodLogCount(foodName: String) {
        viewModelScope.launch(coroutineExceptionHandler) {
            preferencesRepository.incrementFoodLogCount(foodName)
        }
    }

    fun getLogCountLastTwoWeeks(foodName: String): Int {
        val logs = allNutritionLogsState.value
        val twoWeeksAgo = System.currentTimeMillis() - 14 * 24 * 60 * 60 * 1000L
        return logs.count { (it.description.contains(foodName) || foodName.contains(it.description)) && it.date >= twoWeeksAgo }
    }

    val completedWorkoutsCount: StateFlow<Int> =
        prefSlice(initialPrefsSnapshot.completedWorkoutsCount) { it.completedWorkoutsCount }

    val workoutStreak: StateFlow<Int> =
        prefSlice(initialPrefsSnapshot.workoutStreak) { it.workoutStreak }

    fun logCompletedWorkout() {
        val today = getStartOfDay()
        viewModelScope.launch(coroutineExceptionHandler) {
            preferencesRepository.logCompletedWorkout(today)
        }
    }

    val apiKeyRepository = ApiKeyRepository(application)
    val apiKeyFlow = apiKeyRepository.apiKeyFlow
    val apiBaseUrlFlow = apiKeyRepository.apiBaseUrlFlow
    val modelNameFlow = apiKeyRepository.modelNameFlow
    val cloudAiConsentFlow = apiKeyRepository.cloudAiConsentFlow

    private val _cloudAiConsentState = MutableStateFlow(false)
    val cloudAiConsentState: StateFlow<Boolean> = _cloudAiConsentState.asStateFlow()

    private val _foodMedInteractionAlerts = MutableSharedFlow<FoodMedInteractionAlert>(extraBufferCapacity = 4)
    val foodMedInteractionAlerts: SharedFlow<FoodMedInteractionAlert> = _foodMedInteractionAlerts.asSharedFlow()

    data class VoiceCommandResult(
        val matched: Boolean,
        val message: String,
        val spokenText: String
    )

    fun setCloudAiConsent(consented: Boolean) {
        viewModelScope.launch(coroutineExceptionHandler) {
            apiKeyRepository.setCloudAiConsent(consented)
            _cloudAiConsentState.value = consented
        }
    }

    private val _apiKeyTestStatus = MutableStateFlow<String?>(null) // "testing", "success", "error: <msg>", or null
    val apiKeyTestStatus: StateFlow<String?> = _apiKeyTestStatus.asStateFlow()

    fun testAndSaveApiKey(key: String, customBaseUrl: String? = null, customModel: String? = null) {
        _apiKeyTestStatus.value = "testing"
        viewModelScope.launch(coroutineExceptionHandler) {
            val trimmedKey = key.trim()
            val trimmedUrl = customBaseUrl?.trim() ?: ApiKeyRepository.DEFAULT_BASE_URL
            val trimmedModel = ApiKeyRepository.sanitizeModelName(customModel?.trim())

            val result = GeminiService.testApiKey(trimmedKey, trimmedUrl, trimmedModel)
            if (result.first) {
                if (trimmedKey.isNotEmpty()) {
                    apiKeyRepository.saveKey(trimmedKey)
                }
                apiKeyRepository.saveBaseUrl(trimmedUrl)
                apiKeyRepository.saveModelName(trimmedModel)
                _apiKeyTestStatus.value = "success"
            } else {
                _apiKeyTestStatus.value = "error: ${result.second}"
            }
        }
    }

    fun clearApiTestStatus() {
        _apiKeyTestStatus.value = null
    }

    fun saveApiKey(key: String, baseUrl: String, model: String) {
        viewModelScope.launch(coroutineExceptionHandler) {
            val trimmedKey = key.trim()
            if (trimmedKey.isNotEmpty()) {
                apiKeyRepository.saveKey(trimmedKey)
            }
            apiKeyRepository.saveBaseUrl(baseUrl.trim())
            apiKeyRepository.saveModelName(ApiKeyRepository.sanitizeModelName(model.trim()))
        }
    }

    fun clearApiKey() {
        viewModelScope.launch(coroutineExceptionHandler) {
            apiKeyRepository.clearKey()
            _apiKeyTestStatus.value = null
        }
    }

    // --- Jouri Evolving Background Memory & Chat History (reactive SSOT) ---
    val jouriMemoryState: StateFlow<JouriMemoryProfile> =
        prefSlice(initialPrefsSnapshot.jouriMemory) { it.jouriMemory }

    private val _isJouriEvolvingState = MutableStateFlow(false)
    val isJouriEvolvingState: StateFlow<Boolean> = _isJouriEvolvingState.asStateFlow()

    fun triggerJouriEvolutionNow() {
        if (_isJouriEvolvingState.value) return
        _isJouriEvolvingState.value = true
        viewModelScope.launch(Dispatchers.IO + coroutineExceptionHandler) {
            try {
                com.example.worker.JouriLearningWorker.runEvolutionPass(getApplication())
            } finally {
                _isJouriEvolvingState.value = false
            }
        }
    }

    val jouriChatHistoryState: StateFlow<List<Pair<String, Boolean>>> =
        prefSlice(initialPrefsSnapshot.jouriChatHistory) { it.jouriChatHistory }

    fun saveJouriChatHistory(messages: List<Pair<String, Boolean>>) {
        viewModelScope.launch(coroutineExceptionHandler) {
            preferencesRepository.saveJouriChatHistory(messages)
        }
    }

    fun clearJouriChatHistory() {
        viewModelScope.launch(coroutineExceptionHandler) {
            preferencesRepository.clearJouriChatHistory()
        }
    }

    val jouriTtsAutoReadState: StateFlow<Boolean> =
        prefSlice(initialPrefsSnapshot.jouriTtsAutoRead) { it.jouriTtsAutoRead }

    fun setJouriTtsAutoRead(enabled: Boolean) {
        viewModelScope.launch(coroutineExceptionHandler) {
            preferencesRepository.setJouriTtsAutoRead(enabled)
        }
    }

    // --- Dashboard Layout, Card Expansions, Milestones, Hospital Bag & Alarm Snooze (SSOT) ---
    val dashboardLayoutState: StateFlow<DashboardLayoutPreferences> =
        prefSlice(initialPrefsSnapshot.dashboardLayout) { it.dashboardLayout }

    fun setDashboardSectionVisibility(sectionKey: String, visible: Boolean) {
        viewModelScope.launch(coroutineExceptionHandler) {
            preferencesRepository.setDashboardSectionVisibility(sectionKey, visible)
        }
    }

    val vitalsCardExpandedState: StateFlow<Boolean> =
        prefSlice(initialPrefsSnapshot.vitalsCardExpanded) { it.vitalsCardExpanded }

    fun setVitalsCardExpanded(expanded: Boolean) {
        viewModelScope.launch(coroutineExceptionHandler) {
            preferencesRepository.setVitalsCardExpanded(expanded)
        }
    }

    val dismissedMilestonesState: StateFlow<Set<String>> =
        prefSlice(initialPrefsSnapshot.dismissedMilestones) { it.dismissedMilestones }

    fun dismissMilestone(pregnancyId: Int, week: Int) {
        viewModelScope.launch(coroutineExceptionHandler) {
            preferencesRepository.dismissMilestone(pregnancyId, week)
        }
    }

    val hospitalBagCheckedIdsState: StateFlow<Set<String>> =
        prefSlice(initialPrefsSnapshot.hospitalBagCheckedIds) { it.hospitalBagCheckedIds }

    val hospitalBagCustomItemsState: StateFlow<List<CustomHospitalBagEntry>> =
        prefSlice(initialPrefsSnapshot.hospitalBagCustomItems) { it.hospitalBagCustomItems }

    fun setHospitalBagItemChecked(itemId: String, checked: Boolean) {
        viewModelScope.launch(coroutineExceptionHandler) {
            preferencesRepository.setHospitalBagItemChecked(itemId, checked)
        }
    }

    fun addCustomHospitalBagItem(id: String, title: String, category: String, tip: String?) {
        viewModelScope.launch(coroutineExceptionHandler) {
            preferencesRepository.addCustomHospitalBagItem(
                CustomHospitalBagEntry(id = id, title = title, category = category, tip = tip)
            )
        }
    }

    fun removeCustomHospitalBagItem(itemId: String) {
        viewModelScope.launch(coroutineExceptionHandler) {
            preferencesRepository.removeCustomHospitalBagItem(itemId)
        }
    }

    val exactAlarmDismissedUntilState: StateFlow<Long> =
        prefSlice(initialPrefsSnapshot.exactAlarmDismissedUntil) { it.exactAlarmDismissedUntil }

    fun snoozeExactAlarmBanner(durationMillis: Long = 3L * 24 * 60 * 60 * 1000L) {
        val until = System.currentTimeMillis() + durationMillis
        viewModelScope.launch(coroutineExceptionHandler) {
            preferencesRepository.setExactAlarmDismissedUntil(until)
        }
    }

    fun executeJouriActions(actions: List<JouriStructuredAction>): String? {
        if (actions.isEmpty()) return null
        val applied = mutableListOf<String>()
        val companion = appLockSettingsState.value?.companionName ?: "جوري"
        actions.forEach { action ->
            when (action) {
                is JouriStructuredAction.AddWater -> {
                    addWater(action.amountMl)
                    applied.add("💧 ماء (+${action.amountMl} مل)")
                }
                is JouriStructuredAction.AddBloodPressure -> {
                    addBloodPressureLog(
                        systolic = action.systolic,
                        diastolic = action.diastolic,
                        pulse = action.pulse,
                        notes = action.notes ?: "مسجّل تلقائياً عبر $companion 🌸"
                    )
                    applied.add("🩺 ضغط الدم (${action.systolic}/${action.diastolic})")
                }
                is JouriStructuredAction.AddSymptom -> {
                    addSymptom(
                        symptom = action.name,
                        severity = action.severity,
                        notes = action.notes ?: "مسجّل تلقائياً عبر $companion 🌸"
                    )
                    applied.add("📝 عرض (${action.name})")
                }
                is JouriStructuredAction.AddMeal -> {
                    addNutritionMeal(
                        mealType = action.mealType,
                        description = action.description,
                        calories = action.calories,
                        iron = action.ironMg,
                        folate = action.folateMcg,
                        calcium = action.calciumMg,
                        omega3 = 0.2
                    )
                    applied.add("🍲 وجبة (${action.description})")
                }
                is JouriStructuredAction.AddCraving -> {
                    addCravingLog(
                        cravingItem = action.item,
                        cravingType = action.cravingType,
                        intensity = action.intensity,
                        notes = "مسجّل تلقائياً عبر $companion 🌸"
                    )
                    applied.add("🍓 وحم (${action.item})")
                }
                is JouriStructuredAction.AddAppointment -> {
                    val targetTime = System.currentTimeMillis() + (action.hoursFromNow * 3600_000L)
                    addAppointment(
                        title = action.title,
                        dateTime = targetTime,
                        doctor = action.doctor,
                        notes = action.notes ?: "مجدول تلقائياً عبر $companion 📅"
                    )
                    applied.add("📅 موعد (${action.title})")
                }
                is JouriStructuredAction.AddBabyFeed -> {
                    val activeBaby = activeBabyProfileState.value ?: allBabyProfilesState.value.firstOrNull()
                    if (activeBaby != null) {
                        addBabyDailyCareLog(
                            babyId = activeBaby.id,
                            careType = action.feedType,
                            durationMinutes = action.durationMinutes,
                            amountMl = action.amountMl,
                            notes = action.notes ?: "مسجّل تلقائياً عبر $companion 👶"
                        )
                        applied.add("👶 رعاية ${activeBaby.name} (${action.feedType})")
                    }
                }
                is JouriStructuredAction.AddSteps -> {
                    addSteps(action.steps)
                    applied.add("🚶‍♀️ خطوات (+${action.steps})")
                }
                is JouriStructuredAction.AddSleep -> {
                    val endTime = System.currentTimeMillis()
                    val durationMs = (action.durationHours * 3600_000.0).toLong()
                    val startTime = endTime - durationMs
                    val computedQuality = when {
                        action.durationHours in 7.0..9.0 -> 88
                        action.durationHours in 6.0..7.0 -> 74
                        action.durationHours >= 9.0 -> 80
                        else -> 58
                    }
                    addSleepLog(
                        startTime = startTime,
                        endTime = endTime,
                        qualityScore = computedQuality,
                        notes = action.notes ?: "مسجّل تلقائياً عبر $companion 🌙"
                    )
                    val hrsLabel = String.format(java.util.Locale.US, "%.1f", action.durationHours)
                    applied.add("🌙 نوم ($hrsLabel ساعة)")
                }
                is JouriStructuredAction.MarkMedicationTaken -> {
                    val matched = markMedicationTakenByName(action.medicationName)
                    if (matched != null) {
                        applied.add("💊 جرعة (${matched.name})")
                    } else {
                        applied.add("💊 ملاحظة جرعة (${action.medicationName})")
                    }
                }
            }
        }
        return if (applied.isNotEmpty()) {
            "✅ تم الحفظ تلقائياً في سجلاتكِ: ${applied.joinToString(" • ")}"
        } else null
    }

    fun markMedicationTakenByName(rawName: String): MedicationLog? {
        val normQuery = EgyptianFoodRepository.normalizeText(rawName).lowercase().trim()
        if (normQuery.isBlank()) return null
        val candidates = activeMedicationsState.value.ifEmpty { allMedicationsState.value }
        return applyMatchedMedicationTaken(rawName, normQuery, candidates)
    }

    suspend fun executeVoiceCommandAsync(spokenText: String): VoiceCommandResult {
        val cleaned = spokenText.trim()
        if (cleaned.isBlank()) {
            return VoiceCommandResult(false, "لم أسمع الأمر بوضوح، جرّبي مرة أخرى 🎤", cleaned)
        }
        val action = OfflineColloquialParser.parseColloquialCommand(cleaned)
            ?: return VoiceCommandResult(
                matched = false,
                message = "سمعتُ: «$cleaned» — لم أعرفه كأمر سريع. اسألي جوري؟",
                spokenText = cleaned
            )
        if (action is JouriStructuredAction.MarkMedicationTaken) {
            val matched = markMedicationTakenByNameAsync(action.medicationName)
            val msg = if (matched != null) {
                "✅ تم الحفظ تلقائياً في سجلاتكِ: 💊 جرعة (${matched.name})"
            } else {
                "✅ تم الحفظ تلقائياً في سجلاتكِ: 💊 ملاحظة جرعة (${action.medicationName})"
            }
            return VoiceCommandResult(true, msg, cleaned)
        }
        val summary = executeJouriActions(listOf(action))
        return if (!summary.isNullOrBlank()) {
            VoiceCommandResult(true, summary, cleaned)
        } else {
            VoiceCommandResult(false, "تعذّر حفظ الأمر الصوتي «$cleaned».", cleaned)
        }
    }

    private suspend fun markMedicationTakenByNameAsync(rawName: String): MedicationLog? {
        val normQuery = EgyptianFoodRepository.normalizeText(rawName).lowercase().trim()
        if (normQuery.isBlank()) return null
        val activeMeds = repository.activeMedicationsFlow.firstOrNull().orEmpty()
        val candidates = activeMeds.ifEmpty { repository.allMedicationsFlow.firstOrNull().orEmpty() }
        return applyMatchedMedicationTaken(rawName, normQuery, candidates)
    }

    private fun applyMatchedMedicationTaken(
        rawName: String,
        normQuery: String,
        candidates: List<MedicationLog>
    ): MedicationLog? {
        val matched = candidates.firstOrNull { med ->
            val medNorm = EgyptianFoodRepository.normalizeText(med.name).lowercase()
            medNorm.contains(normQuery) || normQuery.contains(medNorm) ||
                normQuery.split(" ").filter { it.length >= 3 }.any { token -> medNorm.contains(token) }
        }
        if (matched != null) {
            recordMedicationAdherence(matched.id, System.currentTimeMillis(), "TAKEN")
            if (matched.remainingQuantity > 0) {
                decrementMedicationStock(matched, 1)
            }
            return matched
        } else {
            addSymptom(
                symptom = "تناول: $rawName",
                severity = 1,
                notes = "تم تسجيل تناول الجرعة تلقائياً عبر جوري (أضيفي الدواء في جدول الأدوية لمتابعة أدق) 💊"
            )
            return null
        }
    }

    fun executeVoiceCommand(spokenText: String): VoiceCommandResult {
        val cleaned = spokenText.trim()
        if (cleaned.isBlank()) {
            return VoiceCommandResult(false, "لم أسمع الأمر بوضوح، جرّبي مرة أخرى 🎤", cleaned)
        }
        val action = OfflineColloquialParser.parseColloquialCommand(cleaned)
            ?: return VoiceCommandResult(
                matched = false,
                message = "سمعتُ: «$cleaned» — لم أعرفه كأمر سريع. اسألي جوري؟",
                spokenText = cleaned
            )
        val summary = executeJouriActions(listOf(action))
        return if (!summary.isNullOrBlank()) {
            VoiceCommandResult(true, summary, cleaned)
        } else {
            VoiceCommandResult(false, "تعذّر حفظ الأمر الصوتي «$cleaned».", cleaned)
        }
    }

    fun applyJouriNotificationRecommendation(): String {
        val mem = jouriMemoryState.value
        val changes = mutableListOf<String>()

        if (mem.shouldBoostWaterReminders && !isWaterReminderEnabled.value) {
            toggleWaterReminders(true)
            changes.add("تم تفعيل تذكيرات شرب الماء الذكية نهاراً 💧")
        }

        val activeMeds = activeMedicationsState.value
        if (mem.medAdherencePct in 1..74 && activeMeds.isNotEmpty()) {
            activeMeds.forEach { med ->
                ReminderScheduler.scheduleMedicationReminders(getApplication(), med)
            }
            changes.add("تمت إعادة مزامنة منبهات ${activeMeds.size} أدوية في مواعيدها الدقيقة 💊")
        }

        return if (changes.isNotEmpty()) {
            changes.joinToString(" • ")
        } else {
            "إعدادات التنبيهات متوازنة حالياً بناءً على بياناتكِ ✅"
        }
    }

    fun buildDoctorVisitQuestionsText(): String {
        val mem = jouriMemoryState.value
        val nextAppt = appointmentsState.value
            .filter { !it.completed && it.dateTime > System.currentTimeMillis() }
            .minByOrNull { it.dateTime }

        return buildString {
            if (nextAppt != null) {
                val hours = ((nextAppt.dateTime - System.currentTimeMillis()) / 3600_000L).coerceAtLeast(1)
                appendLine("📅 الموعد القادم: ${nextAppt.title} (خلال $hours ساعة)")
                nextAppt.doctorName?.takeIf { it.isNotBlank() }?.let { appendLine("👩‍⚕️ مع: د. $it") }
                appendLine()
            }
            appendLine("🩺 أهم النقاط والأسئلة المقترحة للطبيبة:")
            val bullets = mem.doctorVisitPrepBullets
            if (bullets.isNotEmpty()) {
                bullets.forEachIndexed { idx, line ->
                    appendLine("${idx + 1}. $line")
                }
            } else {
                appendLine("1. مراجعة ضغط الدم، التغذية، وجرعات الفيتامينات للمرحلة الحالية.")
            }
            if (!mem.cloudAdaptiveAdvice.isNullOrBlank()) {
                appendLine()
                appendLine("✨ ملاحظة جوري المتطورة: ${mem.cloudAdaptiveAdvice}")
            }
        }.trim()
    }

    fun buildJouriLivePromptContext(): String {
        val preg = pregnancyState.value
        val weather = weatherState.value
        val steps = todayStepLogState.value?.steps ?: 0
        val stepTarget = appLockSettingsState.value?.dailyStepTarget ?: 6000
        val waterMl = todayWaterLogState.value?.amountMl ?: 0
        val waterTarget = getWaterTarget()
        val activeMeds = activeMedicationsState.value
        val latestBp = bloodPressureLogsState.value.maxByOrNull { it.date }
        val activeBaby = activeBabyProfileState.value ?: allBabyProfilesState.value.firstOrNull()
        val nextAppt = appointmentsState.value
            .filter { !it.completed && it.dateTime > System.currentTimeMillis() }
            .minByOrNull { it.dateTime }

        return buildString {
            if (preg != null) {
                if (!preg.motherName.isNullOrBlank()) appendLine("- الاسم: ${preg.motherName} ${preg.nickname?.let { "(اللقب: $it)" } ?: ""}")
                if (preg.isPregnant) {
                    val prog = getPregnancyProgression()
                    appendLine("- الحالة: حامل في الأسبوع ${prog?.weeks ?: 1} (الثلث ${prog?.trimester ?: 1}، حجم الجنين: ${prog?.comparisonName ?: "نمو طبيعي"})")
                } else {
                    appendLine("- الحالة: متابعة الدورة (${getCurrentCyclePhase().phaseArabic})")
                }
                val conditions = listOfNotNull(
                    if (preg.hasHighBp) "ضغط مرتفع" else null,
                    if (preg.hasLowBp) "ضغط منخفض" else null,
                    if (preg.hasDiabetes) "سكري" else null,
                    preg.chronicOthers?.takeIf { it.isNotBlank() }
                )
                if (conditions.isNotEmpty()) appendLine("- حالات صحية مسجلة: ${conditions.joinToString("، ")}")
            }
            appendLine("- شرب الماء اليوم: $waterMl من أصل $waterTarget مل")
            appendLine("- خطوات اليوم: $steps من هدف $stepTarget خطوة")
            if (weather != null) {
                appendLine("- الطقس الحالي: ${weather.temperature}°م (${weather.description})، رطوبة ${weather.humidity}%")
            }
            if (activeMeds.isNotEmpty()) {
                appendLine("- الأدوية والفيتامينات النشطة (${activeMeds.size}): ${activeMeds.take(4).joinToString("، ") { it.name }}")
            }
            if (latestBp != null) {
                appendLine("- آخر قياس ضغط دم: ${latestBp.systolic}/${latestBp.diastolic}")
            }
            if (nextAppt != null) {
                val hoursLeft = ((nextAppt.dateTime - System.currentTimeMillis()) / 3600000L).coerceAtLeast(1)
                appendLine("- أقرب موعد طبي: ${nextAppt.title} خلال $hoursLeft ساعة")
            }
            if (activeBaby != null) {
                val records = allBabyVaccinationsState.value.filter { it.babyId == activeBaby.id }
                val nextVax = BabyCareEngine.computeScheduleForBaby(activeBaby.birthDateMillis, records)
                    .firstOrNull { it.def.isCompulsory && it.status != VaccineStatus.TAKEN }
                val vaxStr = nextVax?.let { " | التطعيم القادم: ${it.def.titleAr} (${it.status.name})" } ?: ""
                appendLine("- الطفل النشط: ${activeBaby.name}$vaxStr")
            }
            appendLine()
            append(jouriMemoryState.value.toPersonalizedPromptContext())
        }.trim()
    }

    private val connectivityManager = application.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    
    private val _isNetworkAvailable = MutableStateFlow(false)
    val isNetworkAvailable: StateFlow<Boolean> = _isNetworkAvailable.asStateFlow()

    private fun shouldBypassStaticCache(question: String): Boolean {
        val norm = com.example.data.EgyptianFoodRepository.normalizeText(question.trim().lowercase())
        val dynamicMarkers = listOf(
            "شربت", "ماء", "مية", "مرحلتي", "اليوم", "ملخص", "تطور", "تطوري", "لاحظت",
            "بياناتي", "ذاكرتك", "خطوات", "وزن", "ضغط", "نوم", "دواء", "ادوية", "طفلي",
            "تطعيم", "موعد", "حالتي", "اسبوع", "اسمي", "ميلاد", "وحم", "اشته",
            "طبيب", "زيارة", "كشف", "تحضير", "سجل"
        )
        return dynamicMarkers.any { norm.contains(com.example.data.EgyptianFoodRepository.normalizeText(it)) }
    }

    // --- Cached Q&A helper methods ---
    suspend fun getCachedAnswer(question: String): String? {
        if (shouldBypassStaticCache(question)) return null
        val normalized = com.example.data.EgyptianFoodRepository.normalizeText(question.trim().lowercase())
        return repository.getCachedQA(normalized)?.answerText
    }

    suspend fun saveCachedAnswer(question: String, answer: String) {
        if (shouldBypassStaticCache(question)) return
        val normalized = com.example.data.EgyptianFoodRepository.normalizeText(question.trim().lowercase())
        repository.insertCachedQA(com.example.data.CachedQA(questionKey = normalized, originalQuestion = question, answerText = answer))
    }

    // Current time helper
    private fun getCurrentTime(): Long = System.currentTimeMillis()

    // Today's start-of-day timestamp helper
    private fun getStartOfDay(timestamp: Long = getCurrentTime()): Long {
        val cal = Calendar.getInstance(TimeZone.getDefault())
        cal.timeInMillis = timestamp
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    // --- State Observables ---
    private val _isPregnancyFlowLoaded = MutableStateFlow(false)
    private val _isLegacyMigrationDone = MutableStateFlow(false)
    val isInitialLoadComplete: StateFlow<Boolean> = combine(
        _isPregnancyFlowLoaded,
        _isLegacyMigrationDone
    ) { loaded, migrated -> loaded && migrated }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val pregnancyState: StateFlow<PregnancyEntity?> = repository.pregnancyFlow
        .onEach { _isPregnancyFlowLoaded.value = true }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val allPregnanciesState: StateFlow<List<PregnancyEntity>> = repository.allPregnanciesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isPeriodDataLoaded = MutableStateFlow(false)
    val isPeriodDataLoaded: StateFlow<Boolean> = _isPeriodDataLoaded.asStateFlow()

    val periodLogsState: StateFlow<List<PeriodLog>> = repository.allPeriodLogsFlow
        .onEach { _isPeriodDataLoaded.value = true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allWaterLogsState: StateFlow<List<WaterLog>> = repository.allWaterLogsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isNutritionDataLoaded = MutableStateFlow(false)
    val isNutritionDataLoaded: StateFlow<Boolean> = _isNutritionDataLoaded.asStateFlow()

    val allNutritionLogsState: StateFlow<List<NutritionLog>> = repository.allNutritionLogsFlow
        .onEach { _isNutritionDataLoaded.value = true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeMedicationsState: StateFlow<List<MedicationLog>> = repository.activeMedicationsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isSymptomsDataLoaded = MutableStateFlow(false)
    val isSymptomsDataLoaded: StateFlow<Boolean> = _isSymptomsDataLoaded.asStateFlow()

    val allMedicationsState: StateFlow<List<MedicationLog>> = repository.allMedicationsFlow
        .onEach { _isSymptomsDataLoaded.value = true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allMedicationAdherenceLogsState: StateFlow<List<MedicationAdherenceLog>> = repository.allMedicationAdherenceLogsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val symptomLogsState: StateFlow<List<SymptomLog>> = repository.allSymptomLogsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val bloodPressureLogsState: StateFlow<List<BloodPressureLog>> = repository.allBloodPressureLogsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val fetalKickSessionsState: StateFlow<List<FetalKickSession>> = repository.allFetalKickSessionsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val contractionLogsState: StateFlow<List<ContractionLog>> = repository.allContractionLogsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val appointmentsState: StateFlow<List<Appointment>> = repository.allAppointmentsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val journalEntriesState: StateFlow<List<JournalEntry>> = repository.allJournalEntriesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allContraceptiveMethodsState: StateFlow<List<ContraceptiveMethod>> = repository.allContraceptiveMethods
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeContraceptiveMethodState: StateFlow<ContraceptiveMethod?> = repository.activeContraceptiveMethod
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val qadaFastsState: StateFlow<List<QadaFast>> = repository.allQadaFastsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val appLockSettingsState: StateFlow<AppLockSettings?> = repository.appLockSettingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // --- السجل الذكي لتحليل النوم (Smart Sleep Analyzer States) ---
    val allSleepLogsState: StateFlow<List<SleepLog>> = repository.allSleepLogsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- رسائل ربط الشريك (Companion Sync Message States) ---
    val allPartnerMessagesState: StateFlow<List<PartnerMessage>> = repository.allPartnerMessagesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- سجل الوحم والاشتهاء (Pregnancy Cravings States) ---
    val allCravingLogsState: StateFlow<List<CravingLog>> = repository.allCravingLogsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- Step Tracker States ---
    val allStepLogsState: StateFlow<List<StepLog>> = repository.allStepLogsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- مؤونتي (Maonaty States) ---
    val allInventoryItemsState: StateFlow<List<MaonatyInventoryItem>> = repository.allInventoryItemsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allShoppingItemsState: StateFlow<List<MaonatyShoppingItem>> = repository.allShoppingItemsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allHouseholdTasksState: StateFlow<List<MaonatyHouseholdTask>> = repository.allHouseholdTasksFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- تتبع نمو الجنين (Fetal Growth Tracker State) ---
    val allFetalGrowthLogsState: StateFlow<List<FetalGrowthLog>> = repository.allFetalGrowthLogsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- تتبع وزن الأم أثناء الحمل (Maternal Weight Tracker State) ---
    val allMaternalWeightLogsState: StateFlow<List<MaternalWeightLog>> = repository.allMaternalWeightLogsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- رعاية الطفل بعد الولادة ودفتر التطعيمات المصري ---
    private val _isBabyDataLoaded = MutableStateFlow(false)
    val isBabyDataLoaded: StateFlow<Boolean> = _isBabyDataLoaded.asStateFlow()

    val allBabyProfilesState: StateFlow<List<BabyProfileEntity>> = repository.allBabyProfilesFlow
        .onEach { _isBabyDataLoaded.value = true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeBabyProfileState: StateFlow<BabyProfileEntity?> = repository.activeBabyProfileFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val allBabyVaccinationsState: StateFlow<List<BabyVaccinationRecord>> = repository.allBabyVaccinationsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allBabyGrowthLogsState: StateFlow<List<BabyGrowthLog>> = repository.allBabyGrowthLogsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allBabyDailyCareLogsState: StateFlow<List<BabyDailyCareLog>> = repository.allBabyDailyCareLogsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val breastfeedingTimerState: StateFlow<BreastfeedingTimerState> =
        prefSlice(
            BreastfeedingTimerState(
                isRunning = initialPrefsSnapshot.bfTimerRunning,
                side = initialPrefsSnapshot.bfTimerSide,
                startTimeMillis = initialPrefsSnapshot.bfTimerStartMillis
            )
        ) {
            BreastfeedingTimerState(
                isRunning = it.bfTimerRunning,
                side = it.bfTimerSide,
                startTimeMillis = it.bfTimerStartMillis
            )
        }

    // --- مدة النفاس بالأيام (Configurable Nifas Duration Days State) ---
    val nifasDurationDaysState: StateFlow<Int> =
        prefSlice(initialPrefsSnapshot.nifasDurationDays) { it.nifasDurationDays }

    fun setNifasDurationDays(days: Int) {
        viewModelScope.launch(coroutineExceptionHandler) {
            preferencesRepository.setNifasDurationDays(days)
        }
    }

    // --- إظهار ذكريات الحمل السابقة (Show Past Pregnancy Memories State) ---
    val showPastPregnancyMemoriesState: StateFlow<Boolean> =
        prefSlice(initialPrefsSnapshot.showPastPregnancyMemories) { it.showPastPregnancyMemories }

    fun setShowPastPregnancyMemories(enabled: Boolean) {
        viewModelScope.launch(coroutineExceptionHandler) {
            preferencesRepository.setShowPastPregnancyMemories(enabled)
        }
    }

    // --- حالة شارة التصدير والنسخ الاحتياطي وتأكيد الحفظ المحلي ---
    val hasExportedBackupState: StateFlow<Boolean> =
        prefSlice(initialPrefsSnapshot.hasExportedBackup) { it.hasExportedBackup }

    private val _lastLocalSaveTimestamp = MutableStateFlow(0L)
    val lastLocalSaveTimestamp: StateFlow<Long> = _lastLocalSaveTimestamp.asStateFlow()

    val shouldShowBackupReminder: StateFlow<Boolean> = preferencesState
        .map { snap ->
            val now = System.currentTimeMillis()
            val enoughIntervalSinceBackup = snap.lastBackupTimestamp == 0L || (now - snap.lastBackupTimestamp) >= 3L * 24 * 60 * 60 * 1000L
            snap.unsavedChangesSinceBackup >= 12 && now >= snap.backupReminderSnoozedUntil && enoughIntervalSinceBackup
        }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    internal fun notifyLocalDataSaved() {
        _lastLocalSaveTimestamp.value = System.currentTimeMillis()
        viewModelScope.launch(coroutineExceptionHandler) {
            preferencesRepository.incrementUnsavedChangesSinceBackup()
        }
        com.example.worker.JouriLearningWorker.enqueueOnNewData(getApplication())
    }

    fun snoozeBackupReminder() {
        val snoozeUntil = System.currentTimeMillis() + 7L * 24 * 60 * 60 * 1000L
        viewModelScope.launch(coroutineExceptionHandler) {
            preferencesRepository.snoozeBackupReminder(snoozeUntil)
        }
    }

    fun markBackupExported() {
        val now = System.currentTimeMillis()
        viewModelScope.launch(coroutineExceptionHandler) {
            preferencesRepository.markBackupExported(now)
        }
    }

    // --- حالة شارة تقرير الطبيبة (Doctor Report Achievement State) ---
    val hasGeneratedDoctorReportState: StateFlow<Boolean> =
        prefSlice(initialPrefsSnapshot.hasGeneratedDoctorReport) { it.hasGeneratedDoctorReport }

    fun markDoctorReportGenerated() {
        viewModelScope.launch(coroutineExceptionHandler) {
            preferencesRepository.markDoctorReportGenerated()
        }
    }

    // --- Active Tab & SubScreen State (remembered across app pauses/reopens) ---
    val selectedBabyInnerTab: StateFlow<Int> =
        prefSlice(initialPrefsSnapshot.selectedBabyInnerTab) { it.selectedBabyInnerTab }

    fun setBabyInnerTab(tabIndex: Int) {
        viewModelScope.launch(coroutineExceptionHandler) {
            preferencesRepository.setBabyInnerTab(tabIndex)
        }
    }

    fun getSavedMainTab(): Int = preferencesState.value.savedMainTab.coerceAtLeast(0)

    fun saveMainTab(page: Int) {
        viewModelScope.launch(coroutineExceptionHandler) {
            preferencesRepository.setSavedMainTab(page)
        }
    }

    val activeSubScreen: StateFlow<String?> =
        prefSlice(initialPrefsSnapshot.activeSubScreen) { it.activeSubScreen }

    fun setActiveSubScreen(screen: String?) {
        viewModelScope.launch(coroutineExceptionHandler) {
            preferencesRepository.setActiveSubScreen(screen)
        }
    }

    private val _dayRefreshTrigger = MutableStateFlow(0L)

    fun refreshDayTick() {
        _dayRefreshTrigger.value = getStartOfDay()
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val currentDayTick: Flow<Long> = merge(
        flow {
            while (true) {
                val today = getStartOfDay()
                emit(today)
                val nextMidnight = today + 24 * 60 * 60 * 1000L
                val delayMs = (nextMidnight - System.currentTimeMillis()).coerceAtLeast(1000L)
                kotlinx.coroutines.delay(delayMs)
            }
        },
        _dayRefreshTrigger.drop(1).map { getStartOfDay() }
    ).distinctUntilChanged()

    val todayStartMillisState: StateFlow<Long> = currentDayTick
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), getStartOfDay())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val todayStepLogState: StateFlow<StepLog?> = currentDayTick
        .flatMapLatest { today -> repository.getStepLogForDateFlow(today) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // --- Weather States ---
    private val _weatherState = MutableStateFlow<WeatherInfo?>(null)
    val weatherState: StateFlow<WeatherInfo?> = _weatherState.asStateFlow()

    // Current day's logs
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val todayWaterLogState: StateFlow<WaterLog?> = currentDayTick
        .flatMapLatest { today -> repository.getWaterLogForDateFlow(today) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val todayNutritionLogsState: StateFlow<List<NutritionLog>> = currentDayTick
        .flatMapLatest { start ->
            val end = start + 24 * 60 * 60 * 1000L
            repository.getNutritionLogsForDayFlow(start, end)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val waterAddHistory = ArrayDeque<Int>()
    private val _lastWaterAddedMl = MutableStateFlow<Int?>(null)
    val lastWaterAddedMlState: StateFlow<Int?> = _lastWaterAddedMl.asStateFlow()

    // --- Dynamic UI State ---
    private val _isLocked = MutableStateFlow(false)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    fun reinitializeSensors() {
        Log.d("ViewModel", "Sensors are managed by StepCounterService foreground service.")
    }

    private val _isGitHubUpdateAvailable = MutableStateFlow(false)
    val isGitHubUpdateAvailable: StateFlow<Boolean> = _isGitHubUpdateAvailable.asStateFlow()

    // --- GitHub APK In-App Updater State ---
    private val _appUpdateStatus = MutableStateFlow<UpdateStatus>(UpdateStatus.Idle)
    val appUpdateStatus: StateFlow<UpdateStatus> = _appUpdateStatus.asStateFlow()

    fun checkForAppUpdates(manual: Boolean = false) {
        viewModelScope.launch(coroutineExceptionHandler) {
            _appUpdateStatus.value = UpdateStatus.Checking
            val result = GitHubAppUpdater.checkForUpdates()
            result.onSuccess { releaseInfo ->
                if (releaseInfo != null && releaseInfo.hasUpdate) {
                    _appUpdateStatus.value = UpdateStatus.UpdateAvailable(releaseInfo)
                } else {
                    _appUpdateStatus.value = UpdateStatus.NoUpdateAvailable
                }
            }.onFailure { error ->
                if (manual) {
                    _appUpdateStatus.value = UpdateStatus.Error("تعذر الاتصال بـ GitHub للتحقق من التحديثات: ${error.localizedMessage ?: "خطأ غير معروف"}")
                } else {
                    _appUpdateStatus.value = UpdateStatus.Idle
                }
            }
        }
    }

    fun downloadAndInstallAppUpdate(context: Context, releaseInfo: GitHubReleaseInfo) {
        viewModelScope.launch(coroutineExceptionHandler) {
            _appUpdateStatus.value = UpdateStatus.Downloading(0)
            val downloadResult = GitHubAppUpdater.downloadApk(
                context = context,
                downloadUrl = releaseInfo.downloadUrl,
                targetFileName = releaseInfo.fileName
            ) { progress ->
                _appUpdateStatus.value = UpdateStatus.Downloading(progress)
            }

            downloadResult.onSuccess { apkFile ->
                _appUpdateStatus.value = UpdateStatus.ReadyToInstall(apkFile)
                // تشغيل شاشة التثبيت فوراً للمستخدم
                GitHubAppUpdater.launchApkInstaller(context, apkFile)
            }.onFailure { err ->
                _appUpdateStatus.value = UpdateStatus.Error("فشل تحميل ملف التحديث: ${err.localizedMessage}")
            }
        }
    }

    fun launchUpdateInstaller(context: Context, apkFile: java.io.File) {
        GitHubAppUpdater.launchApkInstaller(context, apkFile)
    }

    fun checkForGitHubUpdates() {
        viewModelScope.launch(coroutineExceptionHandler) {
            try {
                val settings = repository.getAppLockSettings() ?: return@launch
                val url = settings.gitHubRepoUrl
                if (url.isNullOrBlank() || url.contains("your_username/your_repo")) return@launch
                val text = GitHubSyncRepository.syncJouriMatrixFromServer(url) ?: return@launch
                val currentHash = text.hashCode().toString()
                val savedHash = preferencesRepository.snapshot().lastSyncedHash
                if (savedHash == null) {
                    // Baseline
                    preferencesRepository.setLastSyncedHash(currentHash)
                    _isGitHubUpdateAvailable.value = false
                } else if (savedHash != currentHash) {
                    _isGitHubUpdateAvailable.value = true
                } else {
                    _isGitHubUpdateAvailable.value = false
                }
            } catch (e: Exception) {
                com.example.util.AppLogger.w("WomanCompanionViewModel", "Failed to check GitHub matrix updates", e)
            }
        }
    }

    init {
        // الترحيل لمرة واحدة فقط في حال وجود ملف قديم في SharedPreferences وقاعدة البيانات فارغة
        viewModelScope.launch(coroutineExceptionHandler) {
            try {
                val existing = repository.getPregnancy()
                val legacyBackup = AppPreferencesRepository.consumeLegacyOnboardingBackupIfPresent(getApplication())
                if (existing == null && legacyBackup != null) {
                    val computedAge = legacyBackup.birthDate?.let { calculateAge(it) }
                    val dueDate = if (legacyBackup.isPregnant && legacyBackup.lastPeriodDate != null) {
                        legacyBackup.lastPeriodDate + 280L * 24 * 60 * 60 * 1000
                    } else null

                    repository.savePregnancy(
                        PregnancyEntity(
                            id = 1,
                            motherName = legacyBackup.motherName,
                            nickname = legacyBackup.nickname,
                            birthDate = legacyBackup.birthDate,
                            age = computedAge,
                            hasHighBp = legacyBackup.hasHighBp,
                            hasLowBp = legacyBackup.hasLowBp,
                            hasDiabetes = legacyBackup.hasDiabetes,
                            chronicOthers = legacyBackup.chronicOthers,
                            lastPeriodDate = legacyBackup.lastPeriodDate,
                            lastPeriodEndDate = legacyBackup.lastPeriodEndDate,
                            isPregnant = legacyBackup.isPregnant,
                            userPhase = if (legacyBackup.isPregnant) "pregnancy" else "period",
                            isOnboardingCompleted = true,
                            dueDate = dueDate
                        )
                    )
                    withTimeoutOrNull(1000L) {
                        pregnancyState.first { it != null }
                    }
                }
            } catch (e: Exception) {
                com.example.util.AppLogger.w("WomanCompanionViewModel", "Failed to migrate legacy profile in init", e)
            } finally {
                _isLegacyMigrationDone.value = true
            }
        }

        // Check if lock is enabled on launch
        viewModelScope.launch(coroutineExceptionHandler) {
            val settings = repository.getAppLockSettings()
            if (settings != null && settings.isLockEnabled && !settings.pinHash.isNullOrEmpty()) {
                _isLocked.value = true
            }
        }
        
        // Monitor connectivity
        try {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    _isNetworkAvailable.value = true
                }
                override fun onLost(network: Network) {
                    _isNetworkAvailable.value = false
                }
            }
            networkCallback = callback
            connectivityManager.registerNetworkCallback(request, callback)
            // Initial value
            val activeNetwork = connectivityManager.activeNetwork
            val caps = connectivityManager.getNetworkCapabilities(activeNetwork)
            _isNetworkAvailable.value = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        } catch (e: Exception) {
            _isNetworkAvailable.value = false
        }

        // Keep Cloud AI Consent synced continuously from EncryptedSharedPreferences
        viewModelScope.launch(coroutineExceptionHandler) {
            apiKeyRepository.cloudAiConsentFlow
                .catch { e ->
                    Log.w("WomanCompanionVM", "Unable to observe Cloud AI consent prefs", e)
                    emit(false)
                }
                .collect { consented ->
                    _cloudAiConsentState.value = consented
                }
        }

        // Fetch weather on launch
        refreshWeather()
        // Check for updates on GitHub on launch
        checkForGitHubUpdates()
        checkForAppUpdates(manual = false)
        // Evolve Jouri's memory smoothly on launch if needed
        triggerJouriEvolutionNow()
    }

    fun refreshWeather(lat: Double = 30.0444, lon: Double = 31.2357) {
        viewModelScope.launch(coroutineExceptionHandler) {
            val info = WeatherService.fetchWeather(lat, lon)
            _weatherState.value = info
            preferencesRepository.setWeatherExtraWaterMl(info?.extraWaterMl ?: 0)
        }
    }

    fun addSteps(stepsToAdd: Int) {
        if (stepsToAdd <= 0) return
        viewModelScope.launch(coroutineExceptionHandler) {
            val today = getStartOfDay()
            val existing = repository.getStepLogForDate(today)
            val settings = repository.getAppLockSettings()
            val target = settings?.dailyStepTarget ?: 6000
            if (existing != null) {
                repository.insertStepLog(existing.copy(steps = existing.steps + stepsToAdd, targetSteps = target))
            } else {
                repository.insertStepLog(StepLog(date = today, steps = stepsToAdd, targetSteps = target))
            }
            if (com.example.service.StepCounterService.isRunning) {
                try {
                    val app = getApplication<Application>()
                    val intent = Intent(app, com.example.service.StepCounterService::class.java).apply {
                        action = com.example.service.StepCounterService.ACTION_ADD_MANUAL_STEPS
                        putExtra(com.example.service.StepCounterService.EXTRA_MANUAL_STEPS, stepsToAdd)
                    }
                    app.startService(intent)
                } catch (e: Exception) {
                    Log.e("ViewModel", "Failed to send manual steps to StepCounterService", e)
                }
            }
        }
    }

    fun resetTodaySteps(context: Context) {
        viewModelScope.launch(coroutineExceptionHandler) {
            val today = getStartOfDay()
            val existing = repository.getStepLogForDate(today)
            val settings = repository.getAppLockSettings()
            val target = settings?.dailyStepTarget ?: 6000
            if (existing != null) {
                repository.insertStepLog(existing.copy(steps = 0, targetSteps = target))
            } else {
                repository.insertStepLog(StepLog(date = today, steps = 0, targetSteps = target))
            }
            if (com.example.service.StepCounterService.isRunning) {
                try {
                    val intent = Intent(context, com.example.service.StepCounterService::class.java).apply {
                        action = com.example.service.StepCounterService.ACTION_RESET_TODAY_STEPS
                    }
                    context.startService(intent)
                } catch (e: Exception) {
                    Log.e("ViewModel", "Failed to send reset action to StepCounterService", e)
                }
            }
        }
    }

    fun updateDailyStepTarget(newTarget: Int) {
        val clamped = newTarget.coerceIn(1000, 30000)
        viewModelScope.launch(coroutineExceptionHandler) {
            val current = repository.getAppLockSettings()
            if (current != null) {
                repository.saveAppLockSettings(current.copy(dailyStepTarget = clamped))
            } else {
                repository.saveAppLockSettings(
                    AppLockSettings(dailyStepTarget = clamped)
                )
            }
            val today = getStartOfDay()
            val todayStepLog = repository.getStepLogForDate(today)
            if (todayStepLog != null) {
                repository.insertStepLog(todayStepLog.copy(targetSteps = clamped))
            }
        }
    }

    private fun hashPin(pin: String): String {
        val salt = ByteArray(16)
        java.security.SecureRandom().nextBytes(salt)
        val digest = java.security.MessageDigest.getInstance("SHA-256").apply {
            update(salt)
            update(pin.toByteArray(Charsets.UTF_8))
        }.digest()
        val saltHex = salt.joinToString("") { "%02x".format(it) }
        val hashHex = digest.joinToString("") { "%02x".format(it) }
        return "sha256$$saltHex$$hashHex"
    }

    private fun verifyPin(pin: String, storedHash: String?): Boolean {
        if (storedHash.isNullOrEmpty()) return false
        if (!storedHash.startsWith("sha256$")) {
            // Backward compatibility for legacy plaintext PINs
            return storedHash == pin
        }
        val parts = storedHash.split("$")
        if (parts.size != 3) return false
        val saltHex = parts[1]
        val expectedHex = parts[2]
        if (saltHex.length % 2 != 0 || expectedHex.length % 2 != 0) return false
        return try {
            val salt = saltHex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
            val expected = expectedHex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
            val actual = java.security.MessageDigest.getInstance("SHA-256").apply {
                update(salt)
                update(pin.toByteArray(Charsets.UTF_8))
            }.digest()
            java.security.MessageDigest.isEqual(expected, actual)
        } catch (_: Exception) {
            false
        }
    }

    fun unlockApp(pin: String): Boolean {
        val settings = appLockSettingsState.value
        return if (settings != null && settings.isLockEnabled) {
            val isCorrect = verifyPin(pin, settings.pinHash)
            if (isCorrect) {
                _isLocked.value = false
            }
            isCorrect
        } else {
            _isLocked.value = false
            true
        }
    }

    fun lockAppManually() {
        val settings = appLockSettingsState.value
        if (settings != null && settings.isLockEnabled) {
            _isLocked.value = true
        }
    }

    // --- Active Fetal Kick Timer Session State ---
    private val _currentKickSessionStart = MutableStateFlow<Long?>(null)
    val currentKickSessionStart = _currentKickSessionStart.asStateFlow()

    private val _currentKickCount = MutableStateFlow(0)
    val currentKickCount = _currentKickCount.asStateFlow()

    fun startFetalKickSession() {
        _currentKickSessionStart.value = getCurrentTime()
        _currentKickCount.value = 0
    }

    fun recordKickFromDashboard() {
        if (_currentKickSessionStart.value == null) {
            _currentKickSessionStart.value = getCurrentTime()
            _currentKickCount.value = 1
        } else {
            _currentKickCount.value += 1
        }
    }

    fun incrementKickCount() {
        if (_currentKickSessionStart.value == null) {
            _currentKickSessionStart.value = getCurrentTime()
            _currentKickCount.value = 1
        } else {
            _currentKickCount.value += 1
        }
    }

    fun saveFetalKickSession() {
        val start = _currentKickSessionStart.value ?: return
        val end = getCurrentTime()
        val count = _currentKickCount.value
        val duration = maxOf(1L, (end - start) / 1000)

        _currentKickSessionStart.value = null
        _currentKickCount.value = 0

        if (count > 0) {
            viewModelScope.launch(coroutineExceptionHandler) {
                repository.insertFetalKickSession(
                    FetalKickSession(
                        startTime = start,
                        endTime = end,
                        kickCount = count,
                        durationSeconds = duration
                    )
                )
            }
        }
    }

    fun cancelFetalKickSession() {
        _currentKickSessionStart.value = null
        _currentKickCount.value = 0
    }

    fun deleteFetalKickSession(session: FetalKickSession) {
        viewModelScope.launch(coroutineExceptionHandler) {
            repository.deleteFetalKickSession(session)
        }
    }

    fun deleteZeroKickSessions() {
        viewModelScope.launch(coroutineExceptionHandler) {
            repository.deleteZeroKickSessions()
        }
    }

    fun updateFetalKickSession(session: FetalKickSession) {
        viewModelScope.launch(coroutineExceptionHandler) {
            repository.insertFetalKickSession(session)
        }
    }

    // --- Active Contraction Tracker State ---
    private val _activeContractionStart = MutableStateFlow<Long?>(null)
    val activeContractionStart = _activeContractionStart.asStateFlow()

    fun startContraction() {
        _activeContractionStart.value = getCurrentTime()
    }

    fun stopAndSaveContraction() {
        val start = _activeContractionStart.value ?: return
        val end = getCurrentTime()
        val duration = (end - start) / 1000

        viewModelScope.launch(coroutineExceptionHandler) {
            val all = contractionLogsState.value
            val interval = if (all.isNotEmpty()) {
                (start - all.first().startTime) / 1000
            } else {
                0L
            }

            repository.insertContractionLog(
                ContractionLog(
                    startTime = start,
                    endTime = end,
                    durationSeconds = duration,
                    intervalSeconds = interval
                )
            )
            _activeContractionStart.value = null
        }
    }

    // --- Database Operations ---

    // Pregnancy setup
    fun setPregnancy(lastPeriodDate: Long?, preWeight: Double?, height: Double?) {
        viewModelScope.launch(coroutineExceptionHandler) {
            val existing = repository.getPregnancy()
            var finalLmp = lastPeriodDate ?: existing?.lastPeriodDate
            if (finalLmp == null) {
                val logs = repository.getAllPeriodLogs()
                finalLmp = logs.maxByOrNull { it.startDate }?.startDate ?: System.currentTimeMillis()
            }
            val dueDate = finalLmp?.let { it + 280L * 24 * 60 * 60 * 1000 }
            val bmiCategory = if (preWeight != null && height != null && height > 0) {
                val heightM = height / 100.0
                val bmi = preWeight / (heightM * heightM)
                when {
                    bmi < 18.5 -> "Underweight"
                    bmi < 25.0 -> "Normal"
                    bmi < 30.0 -> "Overweight"
                    else -> "Obese"
                }
            } else existing?.bmiCategory

            val updated = existing?.copy(
                lastPeriodDate = finalLmp,
                dueDate = dueDate ?: existing.dueDate,
                prePregnancyWeight = preWeight ?: existing.prePregnancyWeight,
                heightCm = height ?: existing.heightCm,
                bmiCategory = bmiCategory,
                userPhase = "pregnancy",
                isPregnant = true,
                isDelivered = false
            ) ?: PregnancyEntity(
                lastPeriodDate = finalLmp,
                dueDate = dueDate,
                prePregnancyWeight = preWeight,
                heightCm = height,
                bmiCategory = bmiCategory,
                userPhase = "pregnancy",
                isPregnant = true,
                isDelivered = false,
                isOnboardingCompleted = true
            )
            repository.savePregnancy(updated)
            WomanCompanionAppWidget.updateAllWidgets(getApplication())
        }
    }

    // +++ أضيف بناءً على طلبك لتحديث بيانات جنس الجنين واسمه المقترح +++
    fun updateBabyInfo(gender: String?, name: String?) {
        viewModelScope.launch(coroutineExceptionHandler) {
            val existing = repository.getPregnancy()
            if (existing != null) {
                repository.savePregnancy(
                    existing.copy(
                        babyGender = gender ?: existing.babyGender,
                        babyName = name ?: existing.babyName
                    )
                )
            }
        }
    }

    // +++ أضيف بناءً على طلبك لتحديث حالة وتفاصيل الولادة ونصائحها وإنشاء ملف الطفل تلقائياً +++
    fun updateDeliveryInfo(
        isDelivered: Boolean,
        birthMethod: String?,
        babyName: String? = null,
        babyGender: String? = null,
        birthDateMillis: Long? = null,
        birthWeightKg: Double? = null,
        birthLengthCm: Double? = null
    ) {
        viewModelScope.launch(coroutineExceptionHandler) {
            val existing = repository.getPregnancy()
            if (existing != null) {
                repository.savePregnancy(
                    existing.copy(
                        isDelivered = isDelivered,
                        birthMethod = birthMethod ?: existing.birthMethod,
                        babyName = babyName?.takeIf { it.isNotBlank() } ?: existing.babyName,
                        babyGender = babyGender?.takeIf { it.isNotBlank() } ?: existing.babyGender,
                        isPregnant = !isDelivered,
                        userPhase = if (isDelivered) "period" else "pregnancy"
                    )
                )
            }
            if (isDelivered) {
                val resolvedBirthDate = birthDateMillis ?: System.currentTimeMillis()
                val resolvedName = babyName?.takeIf { it.isNotBlank() }
                    ?: existing?.babyName?.takeIf { it.isNotBlank() }
                    ?: "طفلي"
                val resolvedGender = babyGender?.takeIf { it.isNotBlank() }
                    ?: existing?.babyGender?.takeIf { it.isNotBlank() }
                    ?: "غير محدد"
                saveOrUpdateBabyProfileInternal(
                    existingId = null,
                    pregnancyId = existing?.id,
                    name = resolvedName,
                    gender = resolvedGender,
                    birthDateMillis = resolvedBirthDate,
                    birthWeightKg = birthWeightKg,
                    birthLengthCm = birthLengthCm,
                    birthHeadCm = null,
                    deliveryMethod = birthMethod ?: existing?.birthMethod
                )
            }
        }
    }

    fun setMotherProfile(
        motherName: String?,
        babyName: String?,
        userPhase: String?,
        lastPeriodDate: Long?,
        preWeight: Double?,
        height: Double?
    ) {
        viewModelScope.launch(coroutineExceptionHandler) {
            val existing = repository.getPregnancy()
            val isPreg = if (userPhase != null) {
                userPhase == "pregnancy"
            } else {
                existing?.isPregnant ?: false
            }
            var finalLmp = lastPeriodDate ?: existing?.lastPeriodDate
            if (finalLmp == null && isPreg) {
                val logs = repository.getAllPeriodLogs()
                finalLmp = logs.maxByOrNull { it.startDate }?.startDate ?: System.currentTimeMillis()
            }
            val dueDate = finalLmp?.let { it + 280L * 24 * 60 * 60 * 1000 }
            val bmiCategory = if (preWeight != null && height != null && height > 0) {
                val heightM = height / 100.0
                val bmi = preWeight / (heightM * heightM)
                when {
                    bmi < 18.5 -> "Underweight"
                    bmi < 25.0 -> "Normal"
                    bmi < 30.0 -> "Overweight"
                    else -> "Obese"
                }
            } else existing?.bmiCategory

            val updated = existing?.copy(
                motherName = motherName ?: existing.motherName,
                babyName = babyName ?: existing.babyName,
                userPhase = userPhase ?: existing.userPhase ?: "period",
                lastPeriodDate = finalLmp,
                dueDate = dueDate ?: existing.dueDate,
                prePregnancyWeight = preWeight ?: existing.prePregnancyWeight,
                heightCm = height ?: existing.heightCm,
                bmiCategory = bmiCategory,
                isPregnant = isPreg
            ) ?: PregnancyEntity(
                motherName = motherName,
                babyName = babyName,
                userPhase = userPhase ?: "period",
                lastPeriodDate = finalLmp,
                dueDate = dueDate,
                prePregnancyWeight = preWeight,
                heightCm = height,
                bmiCategory = bmiCategory,
                isPregnant = isPreg,
                isOnboardingCompleted = true
            )
            repository.savePregnancy(updated)
            WomanCompanionAppWidget.updateAllWidgets(getApplication())
        }
    }

    fun updateUserBirthDate(birthDateMs: Long) {
        viewModelScope.launch(coroutineExceptionHandler) {
            val existing = repository.getPregnancy()
            val computedAge = calculateAge(birthDateMs)
            val updated = existing?.copy(
                birthDate = birthDateMs,
                age = computedAge
            ) ?: PregnancyEntity(
                birthDate = birthDateMs,
                age = computedAge,
                isOnboardingCompleted = true
            )
            repository.savePregnancy(updated)
            WomanCompanionAppWidget.updateAllWidgets(getApplication())
        }
    }

    fun calculateAge(birthDateMs: Long): Int = WomanCompanionCalculators.calculateAge(birthDateMs)

    fun clearPregnancy() {
        viewModelScope.launch(coroutineExceptionHandler) {
            repository.deletePregnancy()
            WomanCompanionAppWidget.updateAllWidgets(getApplication())
        }
    }

    fun switchToPeriodTracking() {
        viewModelScope.launch(coroutineExceptionHandler) {
            val existing = repository.getPregnancy()
            if (existing != null) {
                repository.savePregnancy(
                    existing.copy(
                        isPregnant = false,
                        isDelivered = false,
                        userPhase = "period"
                    )
                )
                WomanCompanionAppWidget.updateAllWidgets(getApplication())
            }
        }
    }

    // +++ أضيف بناءً على طلبك لحفظ شاشة التهيئة (Onboarding) الصحية +++
    fun saveOnboardingProfile(
        name: String,
        nickname: String,
        birthDate: Long?,
        hasHighBp: Boolean,
        hasLowBp: Boolean,
        hasDiabetes: Boolean,
        chronicOthers: String,
        lastPeriodDate: Long?,
        lastPeriodEndDate: Long?,
        isPregnant: Boolean
    ) {
        viewModelScope.launch(coroutineExceptionHandler) {
            val existing = repository.getPregnancy()
            val computedAge = birthDate?.let { calculateAge(it) } ?: existing?.age
            val dueDate = if (isPregnant && lastPeriodDate != null) {
                lastPeriodDate + 280L * 24 * 60 * 60 * 1000
            } else null
            
            repository.savePregnancy(
                PregnancyEntity(
                    id = existing?.id ?: 0,
                    motherName = name,
                    nickname = nickname,
                    birthDate = birthDate,
                    age = computedAge,
                    hasHighBp = hasHighBp,
                    hasLowBp = hasLowBp,
                    hasDiabetes = hasDiabetes,
                    chronicOthers = chronicOthers,
                    lastPeriodDate = lastPeriodDate,
                    lastPeriodEndDate = lastPeriodEndDate,
                    isPregnant = isPregnant,
                    userPhase = if (isPregnant) "pregnancy" else "period",
                    isOnboardingCompleted = true,
                    dueDate = dueDate,
                    babyName = existing?.babyName,
                    prePregnancyWeight = existing?.prePregnancyWeight,
                    heightCm = existing?.heightCm,
                    bmiCategory = existing?.bmiCategory
                )
            )
            WomanCompanionAppWidget.updateAllWidgets(getApplication())

            // Also automatically add a PeriodLog if user entered lastPeriodDate
            if (lastPeriodDate != null) {
                repository.insertPeriodLog(
                    com.example.data.PeriodLog(
                        startDate = lastPeriodDate,
                        endDate = lastPeriodEndDate,
                        flowIntensity = "medium",
                        symptoms = "تحديد البداية من التهيئة",
                        painLevel = 5,
                        notes = "تم التسجيل تلقائياً عبر شاشة التهيئة والـ Onboarding الترحيبية."
                    )
                )
            }
        }
    }

    /**
     * تحديث بيانات الملف الشخصي والصحي للمستخدمة (الاسم، اللقب، تاريخ الميلاد، الطول، الوزن، والأمراض المزمنة)
     */
    fun updateFullProfile(
        motherName: String,
        nickname: String,
        birthDate: Long?,
        heightCm: Double?,
        prePregnancyWeight: Double?,
        hasHighBp: Boolean,
        hasLowBp: Boolean,
        hasDiabetes: Boolean,
        chronicOthers: String,
        babyName: String? = null
    ) {
        viewModelScope.launch(coroutineExceptionHandler) {
            val existing = repository.getPregnancy()
            val computedAge = birthDate?.let { calculateAge(it) } ?: existing?.age

            val bmiCategory = if (prePregnancyWeight != null && heightCm != null && heightCm > 0) {
                val heightM = heightCm / 100.0
                val bmi = prePregnancyWeight / (heightM * heightM)
                when {
                    bmi < 18.5 -> "Underweight"
                    bmi < 25.0 -> "Normal"
                    bmi < 30.0 -> "Overweight"
                    else -> "Obese"
                }
            } else existing?.bmiCategory

            val updated = (existing ?: PregnancyEntity()).copy(
                motherName = motherName.trim(),
                nickname = nickname.trim(),
                birthDate = birthDate,
                age = computedAge,
                heightCm = heightCm,
                prePregnancyWeight = prePregnancyWeight,
                bmiCategory = bmiCategory,
                hasHighBp = hasHighBp,
                hasLowBp = hasLowBp,
                hasDiabetes = hasDiabetes,
                chronicOthers = chronicOthers.trim(),
                babyName = if (!babyName.isNullOrBlank()) babyName.trim() else existing?.babyName,
                isOnboardingCompleted = true
            )
            repository.savePregnancy(updated)
            WomanCompanionAppWidget.updateAllWidgets(getApplication())
        }
    }

    fun updatePrePregnancyWeightAndHeight(preWeight: Double?, heightCm: Double?) {
        viewModelScope.launch(coroutineExceptionHandler) {
            val existing = repository.getPregnancy()
            val effectiveHeight = heightCm ?: existing?.heightCm
            val effectiveWeight = preWeight ?: existing?.prePregnancyWeight
            val bmiCategory = if (effectiveWeight != null && effectiveHeight != null && effectiveHeight > 0) {
                val heightM = effectiveHeight / 100.0
                val bmi = effectiveWeight / (heightM * heightM)
                when {
                    bmi < 18.5 -> "Underweight"
                    bmi < 25.0 -> "Normal"
                    bmi < 30.0 -> "Overweight"
                    else -> "Obese"
                }
            } else existing?.bmiCategory

            val updated = (existing ?: PregnancyEntity(isPregnant = true)).copy(
                prePregnancyWeight = effectiveWeight,
                heightCm = effectiveHeight,
                bmiCategory = bmiCategory
            )
            repository.savePregnancy(updated)
            WomanCompanionAppWidget.updateAllWidgets(getApplication())
        }
    }

    // Period log CRUD
    fun addPeriodLog(startDate: Long, endDate: Long?, intensity: String, symptoms: List<String>, painLevel: Int, notes: String?) {
        viewModelScope.launch(coroutineExceptionHandler) {
            repository.insertPeriodLog(
                PeriodLog(
                    startDate = startDate,
                    endDate = endDate,
                    flowIntensity = intensity,
                    symptoms = symptoms.joinToString(","),
                    painLevel = painLevel,
                    notes = notes
                )
            )
            notifyLocalDataSaved()
        }
    }

    fun deletePeriod(log: PeriodLog) {
        viewModelScope.launch(coroutineExceptionHandler) {
            repository.deletePeriodLog(log)
        }
    }

    // Water tracker
    fun addWater(amountMl: Int, recordInUndo: Boolean = true) {
        if (amountMl <= 0) return
        if (recordInUndo) {
            synchronized(waterAddHistory) {
                waterAddHistory.addLast(amountMl)
                _lastWaterAddedMl.value = amountMl
            }
        }
        viewModelScope.launch(coroutineExceptionHandler) {
            val today = getStartOfDay()
            val existing = repository.getWaterLogForDate(today)
            val newAmount = (existing?.amountMl ?: 0) + amountMl
            if (existing != null) {
                repository.insertWaterLog(existing.copy(amountMl = newAmount))
            } else {
                repository.insertWaterLog(WaterLog(date = today, amountMl = newAmount))
            }
            if (newAmount >= getWaterTarget()) {
                ReminderScheduler.cancelWaterNotification(getApplication())
            }
            notifyLocalDataSaved()
            WomanCompanionAppWidget.updateAllWidgets(getApplication())
        }
    }

    fun undoLastWater() {
        val lastAmount = synchronized(waterAddHistory) {
            val popped = waterAddHistory.removeLastOrNull()
            _lastWaterAddedMl.value = waterAddHistory.lastOrNull()
            popped
        } ?: return

        viewModelScope.launch(coroutineExceptionHandler) {
            val today = getStartOfDay()
            val existing = repository.getWaterLogForDate(today)
            if (existing != null) {
                val updated = (existing.amountMl - lastAmount).coerceAtLeast(0)
                repository.insertWaterLog(existing.copy(amountMl = updated))
                notifyLocalDataSaved()
                WomanCompanionAppWidget.updateAllWidgets(getApplication())
            }
        }
    }

    fun resetTodayWater() {
        synchronized(waterAddHistory) {
            waterAddHistory.clear()
            _lastWaterAddedMl.value = null
        }
        viewModelScope.launch(coroutineExceptionHandler) {
            val today = getStartOfDay()
            val existing = repository.getWaterLogForDate(today)
            if (existing != null) {
                repository.insertWaterLog(existing.copy(amountMl = 0))
            }
            WomanCompanionAppWidget.updateAllWidgets(getApplication())
        }
    }

    // Nutrition
    fun addNutritionMeal(
        mealType: String,
        description: String,
        calories: Int,
        iron: Double,
        folate: Double,
        calcium: Double,
        omega3: Double,
        protein: Double = 0.0,
        carbs: Double = 0.0,
        fat: Double = 0.0,
        sugar: Double = 0.0,
        fiber: Double = 0.0,
        waterBenefit: Int = 0,
        potassium: Double = 0.0,
        sodium: Double = 0.0,
        magnesium: Double = 0.0,
        vitaminC: Double = 0.0,
        vitaminA: Double = 0.0
    ) {
        viewModelScope.launch(coroutineExceptionHandler) {
            val matchedFoods = EgyptianFoodRepository.extractFoodsFromInput(description)
            
            val finalCalories = if (calories > 0) calories else (matchedFoods.sumOf { it.calories })
            val finalIron = if (iron > 0.0) iron else (matchedFoods.sumOf { it.ironMg })
            val finalFolate = if (folate > 0.0) folate else (matchedFoods.sumOf { it.vitaminB_Mg * 100.0 }) // approximation
            val finalCalcium = if (calcium > 0.0) calcium else (matchedFoods.sumOf { it.calciumMg })
            val finalOmega3 = if (omega3 > 0.0) omega3 else (matchedFoods.sumOf { it.vitaminD_Mcg * 0.1 }) // approximation

            val finalProtein = if (protein > 0.0) protein else (matchedFoods.sumOf { it.protein })
            val finalCarbs = if (carbs > 0.0) carbs else (matchedFoods.sumOf { it.carbs })
            val finalFat = if (fat > 0.0) fat else (matchedFoods.sumOf { it.fat })
            val finalSugar = if (sugar > 0.0) sugar else (matchedFoods.sumOf { it.sugarG })
            val finalFiber = if (fiber > 0.0) fiber else (matchedFoods.sumOf { it.fiberG })
            val finalWaterBenefit = if (waterBenefit > 0) waterBenefit else (matchedFoods.sumOf { it.waterBenefitMl })
            val finalPotassium = if (potassium > 0.0) potassium else (matchedFoods.sumOf { it.potassiumMg })
            val finalSodium = if (sodium > 0.0) sodium else (matchedFoods.sumOf { it.sodiumMg })
            val finalMagnesium = if (magnesium > 0.0) magnesium else (matchedFoods.sumOf { it.magnesiumMg })
            val finalVitaminC = if (vitaminC > 0.0) vitaminC else (matchedFoods.sumOf { it.vitaminC_Mg })
            val finalVitaminA = if (vitaminA > 0.0) vitaminA else (matchedFoods.sumOf { it.vitaminA_Mcg })

            repository.insertNutritionLog(
                NutritionLog(
                    date = getCurrentTime(),
                    mealType = mealType,
                    description = description,
                    calories = finalCalories,
                    ironMg = finalIron,
                    folateMcg = finalFolate,
                    calciumMg = finalCalcium,
                    omega3G = finalOmega3,
                    proteinG = finalProtein,
                    carbsG = finalCarbs,
                    fatG = finalFat,
                    sugarG = finalSugar,
                    fiberG = finalFiber,
                    waterBenefitMl = finalWaterBenefit,
                    potassiumMg = finalPotassium,
                    sodiumMg = finalSodium,
                    magnesiumMg = finalMagnesium,
                    vitaminC_Mg = finalVitaminC,
                    vitaminA_Mcg = finalVitaminA
                )
            )

            // +++ أضيف بناءً على طلبك لزيادة عداد تكرار تسجيل الأطعمة لتفعيل المفضلات التلقائية الذكية +++
            matchedFoods.forEach { food ->
                incrementFoodLogCount(food.name)
            }
            if (matchedFoods.isEmpty() && description.isNotEmpty()) {
                incrementFoodLogCount(description)
            }

            if (finalWaterBenefit > 0) {
                addWater(finalWaterBenefit, recordInUndo = false)
            }
            val nowMs = getCurrentTime()
            val freshAdherence = repository.allMedicationAdherenceLogsFlow.firstOrNull().orEmpty()
            val freshMeds = repository.allMedicationsFlow.firstOrNull().orEmpty()
            val interaction = FoodMedInteractionEngine.checkAfterMealLogged(
                mealDescription = description,
                recentAdherenceLogs = freshAdherence,
                allMedications = freshMeds,
                nowMillis = nowMs
            )
            if (interaction != null) {
                _foodMedInteractionAlerts.tryEmit(interaction)
            }
            notifyLocalDataSaved()
        }
    }

    fun updateNutritionMeal(log: NutritionLog) {
        viewModelScope.launch(coroutineExceptionHandler) {
            repository.insertNutritionLog(log)
            notifyLocalDataSaved()
        }
    }

    fun restoreNutritionMeal(log: NutritionLog) {
        viewModelScope.launch(coroutineExceptionHandler) {
            repository.insertNutritionLog(log)
            notifyLocalDataSaved()
        }
    }

    fun deleteNutritionMeal(log: NutritionLog, deductWaterBenefit: Boolean = false) {
        viewModelScope.launch(coroutineExceptionHandler) {
            repository.deleteNutritionLog(log)
            if (deductWaterBenefit && log.waterBenefitMl > 0) {
                val today = getStartOfDay()
                val existingWater = repository.getWaterLogForDate(today)
                if (existingWater != null) {
                    val updated = (existingWater.amountMl - log.waterBenefitMl).coerceAtLeast(0)
                    repository.insertWaterLog(existingWater.copy(amountMl = updated))
                    WomanCompanionAppWidget.updateAllWidgets(getApplication())
                }
            }
        }
    }

    // Medications (Smart Home Pharmacy)
    fun addMedication(
        name: String,
        dosage: String?,
        timesPerDay: Int,
        prescby: String?,
        notes: String?,
        start: Long?,
        expiryDate: Long? = null,
        totalQuantity: Int = 0,
        remainingQuantity: Int = 0,
        safetyWarning: String? = null
    ) {
        viewModelScope.launch(coroutineExceptionHandler) {
            val med = MedicationLog(
                name = name,
                dosage = dosage,
                timesPerDay = timesPerDay,
                prescribedBy = prescby,
                notes = notes,
                startDate = start,
                isActive = true,
                expiryDate = expiryDate,
                totalQuantity = totalQuantity,
                remainingQuantity = remainingQuantity,
                safetyWarning = safetyWarning
            )
            val insertedId = repository.insertMedication(med).toInt()
            val createdMed = med.copy(id = insertedId)
            notifyLocalDataSaved()
            ReminderScheduler.scheduleMedicationReminders(getApplication(), createdMed)
            WomanCompanionAppWidget.updateAllWidgets(getApplication())
        }
    }

    fun recordMedicationAdherence(
        medicationId: Int,
        scheduledTime: Long = System.currentTimeMillis(),
        status: String = "TAKEN"
    ) {
        viewModelScope.launch(coroutineExceptionHandler) {
            val log = MedicationAdherenceLog(
                medicationId = medicationId,
                scheduledTime = scheduledTime,
                actualTime = if (status == "TAKEN") System.currentTimeMillis() else null,
                status = status
            )
            repository.insertMedicationAdherenceLog(log)
            if (status == "TAKEN") {
                ReminderScheduler.dismissDisplayedMedicationNotifications(getApplication(), medicationId)
                val freshMeds = repository.allMedicationsFlow.firstOrNull().orEmpty()
                val med = freshMeds.firstOrNull { it.id == medicationId }
                if (med != null) {
                    val freshNutrition = repository.allNutritionLogsFlow.firstOrNull().orEmpty()
                    val freshAdherence = repository.allMedicationAdherenceLogsFlow.firstOrNull().orEmpty()
                    val interaction = FoodMedInteractionEngine.checkAfterMedicationTaken(
                        medication = med,
                        recentNutritionLogs = freshNutrition,
                        recentAdherenceLogs = freshAdherence,
                        allMedications = freshMeds,
                        nowMillis = log.actualTime ?: System.currentTimeMillis()
                    )
                    if (interaction != null) {
                        _foodMedInteractionAlerts.tryEmit(interaction)
                    }
                }
            }
            notifyLocalDataSaved()
            WomanCompanionAppWidget.updateAllWidgets(getApplication())
        }
    }

    fun decrementMedicationStock(medication: MedicationLog, amount: Int = 1) {
        viewModelScope.launch(coroutineExceptionHandler) {
            val currentRemaining = medication.remainingQuantity
            val nextRemaining = (currentRemaining - amount).coerceAtLeast(0)
            repository.insertMedication(medication.copy(remainingQuantity = nextRemaining))
            WomanCompanionAppWidget.updateAllWidgets(getApplication())
        }
    }

    fun toggleMedicationActive(medication: MedicationLog) {
        viewModelScope.launch(coroutineExceptionHandler) {
            val newIsActive = !medication.isActive
            val updated = medication.copy(isActive = newIsActive)
            repository.insertMedication(updated)
            if (!newIsActive) {
                ReminderScheduler.cancelMedicationReminders(getApplication(), medication.id, medication.timesPerDay)
            } else {
                ReminderScheduler.scheduleMedicationReminders(getApplication(), updated)
            }
            WomanCompanionAppWidget.updateAllWidgets(getApplication())
        }
    }

    fun updateMedication(medication: MedicationLog) {
        viewModelScope.launch(coroutineExceptionHandler) {
            repository.insertMedication(medication)
            ReminderScheduler.cancelMedicationReminders(getApplication(), medication.id, medication.timesPerDay)
            if (medication.isActive) {
                ReminderScheduler.scheduleMedicationReminders(getApplication(), medication)
            }
            WomanCompanionAppWidget.updateAllWidgets(getApplication())
        }
    }

    fun deleteMedication(medication: MedicationLog) {
        viewModelScope.launch(coroutineExceptionHandler) {
            ReminderScheduler.cancelMedicationReminders(getApplication(), medication.id, medication.timesPerDay)
            repository.deleteMedication(medication)
            WomanCompanionAppWidget.updateAllWidgets(getApplication())
        }
    }

    // --- عمليات السجل الذكي للنوم (Smart Sleep Analyzer CRUD) ---
    fun addSleepLog(
        startTime: Long,
        endTime: Long,
        qualityScore: Int,
        deepSleepMin: Int = 0,
        lightSleepMin: Int = 0,
        remSleepMin: Int = 0,
        awakenings: Int = 0,
        notes: String? = null
    ) {
        viewModelScope.launch(coroutineExceptionHandler) {
            val date = getStartOfDay(startTime)
            repository.insertSleepLog(
                SleepLog(
                    date = date,
                    startTime = startTime,
                    endTime = endTime,
                    qualityScore = qualityScore,
                    deepSleepMinutes = deepSleepMin,
                    lightSleepMinutes = lightSleepMin,
                    remSleepMinutes = remSleepMin,
                    awakeningsCount = awakenings,
                    notes = notes
                )
            )
        }
    }

    fun deleteSleepLog(log: SleepLog) {
        viewModelScope.launch(coroutineExceptionHandler) {
            repository.deleteSleepLog(log)
        }
    }

    // --- عمليات ربط الشريك والرفيق (Companion Sync Operations) ---
    fun addPartnerMessage(senderName: String, messageText: String, category: String = "Support") {
        viewModelScope.launch(coroutineExceptionHandler) {
            repository.insertPartnerMessage(
                PartnerMessage(
                    senderName = senderName,
                    messageText = messageText,
                    category = category
                )
            )
        }
    }

    fun markPartnerMessageAsRead(id: Int) {
        viewModelScope.launch(coroutineExceptionHandler) {
            repository.markPartnerMessageAsRead(id)
        }
    }

    fun deletePartnerMessage(msg: PartnerMessage) {
        viewModelScope.launch(coroutineExceptionHandler) {
            repository.deletePartnerMessage(msg)
        }
    }

    fun deletePartnerMessageById(id: Int) {
        viewModelScope.launch(coroutineExceptionHandler) {
            repository.deletePartnerMessageById(id)
        }
    }

    fun clearAllPartnerMessages() {
        viewModelScope.launch(coroutineExceptionHandler) {
            repository.clearPartnerMessages()
        }
    }

    // --- عمليات سجل الوحم والاشتهاء (Pregnancy Cravings CRUD) ---
    fun addCravingLog(
        cravingItem: String,
        cravingType: String = "Sweet",
        intensity: Int = 5,
        notes: String? = null
    ) {
        viewModelScope.launch(coroutineExceptionHandler) {
            repository.insertCravingLog(
                CravingLog(
                    cravingItem = cravingItem,
                    cravingType = cravingType,
                    intensity = intensity,
                    notes = notes
                )
            )
        }
    }

    fun deleteCravingLog(log: CravingLog) {
        viewModelScope.launch(coroutineExceptionHandler) {
            repository.deleteCravingLog(log)
        }
    }

    // --- تتبع نمو الجنين (Fetal Growth Tracker operations) ---
    fun calculateWeightDeviation(loggedWeek: Int, actualWeightGrams: Double): Double {
        return com.example.ui.FetalStandardData.calculateWeightDeviation(loggedWeek, actualWeightGrams)
    }

    fun getWeightDeviationForCurrentPregnancy(): Double? {
        val activePregnancy = pregnancyState.value ?: return null
        if (!activePregnancy.isPregnant) return null
        val logs = allFetalGrowthLogsState.value
        val latestLog = logs
            .filter { it.pregnancyId == activePregnancy.id }
            .maxByOrNull { it.date } ?: return null
        return com.example.ui.FetalStandardData.calculateWeightDeviation(latestLog.pregnancyWeek, latestLog.weightGrams)
    }

    fun addFetalGrowthLog(week: Int, weightGrams: Double, lengthCm: Double, notes: String?) {
        viewModelScope.launch(coroutineExceptionHandler) {
            val activePregnancy = pregnancyState.value
            val targetPregnancyId = if (activePregnancy != null && activePregnancy.isPregnant) {
                activePregnancy.id
            } else {
                // If not actively set in state, check database or create an active pregnancy record
                val all = repository.allPregnanciesFlow.firstOrNull() ?: emptyList()
                val current = all.firstOrNull { it.isPregnant } ?: all.firstOrNull()
                current?.id ?: run {
                    val defaultLmp = System.currentTimeMillis() - (week.toLong() * 7L * 24L * 60L * 60L * 1000L)
                    val newId = repository.savePregnancy(
                        PregnancyEntity(
                            lastPeriodDate = defaultLmp,
                            isPregnant = true
                        )
                    ).toInt()
                    newId
                }
            }
            repository.insertFetalGrowthLog(
                FetalGrowthLog(
                    pregnancyId = targetPregnancyId,
                    pregnancyWeek = week,
                    weightGrams = weightGrams,
                    lengthCm = lengthCm,
                    notes = notes
                )
            )
        }
    }

    fun addMaternalWeightLog(week: Int, weightKg: Double, notes: String? = null) {
        viewModelScope.launch(coroutineExceptionHandler) {
            val activePregnancy = pregnancyState.value
            val targetPregnancyId = if (activePregnancy != null && activePregnancy.isPregnant) {
                activePregnancy.id
            } else {
                val all = repository.allPregnanciesFlow.firstOrNull() ?: emptyList()
                val current = all.firstOrNull { it.isPregnant } ?: all.firstOrNull()
                current?.id ?: run {
                    val defaultLmp = System.currentTimeMillis() - (week.toLong() * 7L * 24L * 60L * 60L * 1000L)
                    val newId = repository.savePregnancy(
                        PregnancyEntity(
                            lastPeriodDate = defaultLmp,
                            isPregnant = true
                        )
                    ).toInt()
                    newId
                }
            }
            repository.insertMaternalWeightLog(
                MaternalWeightLog(
                    pregnancyId = targetPregnancyId,
                    pregnancyWeek = week,
                    weightKg = weightKg,
                    notes = notes
                )
            )
        }
    }

    fun deleteMaternalWeightLog(log: MaternalWeightLog) {
        viewModelScope.launch(coroutineExceptionHandler) {
            repository.deleteMaternalWeightLog(log)
        }
    }

    fun startNewPregnancy(
        lastPeriodDate: Long,
        babyName: String? = null,
        prePregnancyWeight: Double? = null,
        heightCm: Double? = null,
        babyGender: String? = null
    ) {
        viewModelScope.launch(coroutineExceptionHandler) {
            val existing = repository.getPregnancy()
            repository.deactivateAllPregnancies()
            val dueDate = lastPeriodDate + 280L * 24 * 60 * 60 * 1000
            val computedAge = existing?.birthDate?.let { calculateAge(it) } ?: existing?.age

            val newPregnancy = PregnancyEntity(
                id = 0,
                motherName = existing?.motherName ?: "الأم",
                nickname = existing?.nickname,
                birthDate = existing?.birthDate,
                age = computedAge,
                hasHighBp = existing?.hasHighBp ?: false,
                hasLowBp = existing?.hasLowBp ?: false,
                hasDiabetes = existing?.hasDiabetes ?: false,
                chronicOthers = existing?.chronicOthers,
                lastPeriodDate = lastPeriodDate,
                dueDate = dueDate,
                babyName = babyName,
                prePregnancyWeight = prePregnancyWeight ?: existing?.prePregnancyWeight,
                heightCm = heightCm ?: existing?.heightCm,
                babyGender = babyGender,
                isPregnant = true,
                isActive = true,
                userPhase = "pregnancy",
                isOnboardingCompleted = true
            )
            repository.savePregnancy(newPregnancy)
        }
    }

    fun deleteFetalGrowthLog(log: FetalGrowthLog) {
        viewModelScope.launch(coroutineExceptionHandler) {
            repository.deleteFetalGrowthLog(log)
        }
    }

    // Symptom logger
    fun addSymptom(symptom: String, severity: Int, notes: String?) {
        viewModelScope.launch(coroutineExceptionHandler) {
            repository.insertSymptomLog(
                SymptomLog(
                    date = getCurrentTime(),
                    symptom = symptom,
                    severity = severity,
                    notes = notes
                )
            )
            notifyLocalDataSaved()
        }
    }

    fun deleteSymptom(log: SymptomLog) {
        viewModelScope.launch(coroutineExceptionHandler) {
            repository.deleteSymptomLog(log)
        }
    }

    fun restoreSymptom(log: SymptomLog) {
        viewModelScope.launch(coroutineExceptionHandler) {
            repository.insertSymptomLog(log)
            notifyLocalDataSaved()
        }
    }

    // Blood pressure logger
    fun addBloodPressureLog(systolic: Int, diastolic: Int, pulse: Int?, notes: String?) {
        viewModelScope.launch(coroutineExceptionHandler) {
            repository.insertBloodPressureLog(
                BloodPressureLog(
                    date = getCurrentTime(),
                    systolic = systolic,
                    diastolic = diastolic,
                    pulse = pulse,
                    notes = notes
                )
            )
            notifyLocalDataSaved()
        }
    }

    fun deleteBloodPressureLog(log: BloodPressureLog) {
        viewModelScope.launch(coroutineExceptionHandler) {
            repository.deleteBloodPressureLog(log)
        }
    }

    fun restoreBloodPressureLog(log: BloodPressureLog) {
        viewModelScope.launch(coroutineExceptionHandler) {
            repository.insertBloodPressureLog(log)
            notifyLocalDataSaved()
        }
    }

    // Appointments
    fun addAppointment(title: String, dateTime: Long, doctor: String?, notes: String?) {
        viewModelScope.launch(coroutineExceptionHandler) {
            val appt = Appointment(
                dateTime = dateTime,
                title = title,
                doctorName = doctor,
                notes = notes
            )
            val insertedId = repository.insertAppointment(appt).toInt()
            val createdAppt = appt.copy(id = insertedId)
            ReminderScheduler.scheduleAppointmentReminder(getApplication(), createdAppt)
        }
    }

    fun toggleAppointmentCompleted(appointment: Appointment) {
        viewModelScope.launch(coroutineExceptionHandler) {
            val newCompleted = !appointment.completed
            val updated = appointment.copy(completed = newCompleted)
            repository.insertAppointment(updated)
            if (newCompleted) {
                ReminderScheduler.cancelAppointmentReminder(getApplication(), appointment.id)
            } else {
                ReminderScheduler.scheduleAppointmentReminder(getApplication(), updated)
            }
        }
    }

    fun deleteAppointment(appointment: Appointment) {
        viewModelScope.launch(coroutineExceptionHandler) {
            ReminderScheduler.cancelAppointmentReminder(getApplication(), appointment.id)
            repository.deleteAppointment(appointment)
        }
    }

    // Journal
    fun addJournalEntry(content: String, mood: String?) {
        viewModelScope.launch(coroutineExceptionHandler) {
            repository.insertJournalEntry(
                JournalEntry(
                    date = getCurrentTime(),
                    content = content,
                    mood = mood
                )
            )
        }
    }

    fun deleteJournal(entry: JournalEntry) {
        viewModelScope.launch(coroutineExceptionHandler) {
            repository.deleteJournalEntry(entry)
        }
    }

    fun restoreJournal(entry: JournalEntry) {
        viewModelScope.launch(coroutineExceptionHandler) {
            repository.insertJournalEntry(entry)
            notifyLocalDataSaved()
        }
    }

    // Qada Fasts (Ramadan missed days)
    fun addQadaFast(yearHijri: Int, missed: Int, completed: Int) {
        viewModelScope.launch(coroutineExceptionHandler) {
            repository.insertQadaFast(
                QadaFast(
                    yearHijri = yearHijri,
                    missedDays = missed,
                    completedDays = completed
                )
            )
        }
    }

    fun updateQadaFastProgress(fast: QadaFast, increment: Boolean) {
        viewModelScope.launch(coroutineExceptionHandler) {
            val newVal = if (increment) {
                (fast.completedDays + 1).coerceAtMost(fast.missedDays)
            } else {
                (fast.completedDays - 1).coerceAtLeast(0)
            }
            repository.insertQadaFast(fast.copy(completedDays = newVal))
        }
    }

    fun deleteQadaFast(fast: QadaFast) {
        viewModelScope.launch(coroutineExceptionHandler) {
            repository.deleteQadaFast(fast)
        }
    }

    // App lock and companion configurations
    fun configureAppLock(
        pin: String?, 
        isEnabled: Boolean, 
        isStealth: Boolean, 
        companionName: String = "جوري", 
        dailyStepTarget: Int = 6000, 
        isDarkMode: Boolean? = null,
        gitHubRepoUrl: String? = null,
        userApiKey: String? = null
    ) {
        viewModelScope.launch(coroutineExceptionHandler) {
            val current = repository.getAppLockSettings()
            val finalIsDark = isDarkMode ?: current?.isDarkMode ?: true
            val resolvedGitHubUrl = (gitHubRepoUrl ?: current?.gitHubRepoUrl)
                ?.takeIf { it.isNotBlank() && !it.contains("your_username/your_repo") }
            val finalApiKey = userApiKey ?: current?.userApiKey
            val resolvedPinHash = when {
                !pin.isNullOrBlank() && pin.startsWith("sha256$") -> pin
                !pin.isNullOrBlank() -> hashPin(pin)
                isEnabled -> current?.pinHash
                else -> null
            }
            val finalLockEnabled = isEnabled && !resolvedPinHash.isNullOrEmpty()
            repository.saveAppLockSettings(
                AppLockSettings(
                    pinHash = resolvedPinHash,
                    isLockEnabled = finalLockEnabled,
                    isStealthModeEnabled = isStealth,
                    companionName = companionName,
                    dailyStepTarget = dailyStepTarget,
                    isDarkMode = finalIsDark,
                    gitHubRepoUrl = resolvedGitHubUrl,
                    userApiKey = finalApiKey
                )
            )
            preferencesRepository.setStealthModeFallback(isStealth)
            if (!finalLockEnabled) {
                _isLocked.value = false
            }
        }
    }

    // +++ أضيف بناءً على طلبك لتغيير ألوان التطبيق (داكن/فاتح) برغبة المستخدم أو بطلب من جوري +++
    fun setThemeMode(isDark: Boolean) {
        viewModelScope.launch(coroutineExceptionHandler) {
            val current = repository.getAppLockSettings()
            if (current != null) {
                repository.saveAppLockSettings(current.copy(isDarkMode = isDark))
            } else {
                repository.saveAppLockSettings(
                    AppLockSettings(
                        pinHash = null,
                        isLockEnabled = false,
                        isStealthModeEnabled = false,
                        companionName = "جوري",
                        dailyStepTarget = 6000,
                        isDarkMode = isDark
                    )
                )
            }
            WomanCompanionAppWidget.updateAllWidgets(getApplication())
        }
    }

    private val _gitHubSyncStatus = MutableStateFlow<String?>(null)
    val gitHubSyncStatus: StateFlow<String?> = _gitHubSyncStatus.asStateFlow()

    fun syncJouriMatrix() {
        viewModelScope.launch(coroutineExceptionHandler) {
            _gitHubSyncStatus.value = "جاري الاتصال بـ GitHub..."
            val settings = repository.getAppLockSettings()
            val url = settings?.gitHubRepoUrl
            if (url.isNullOrBlank()) {
                _gitHubSyncStatus.value = "خطأ: رابط الـ Repository غير مهيأ!"
                return@launch
            }
            val result = GitHubSyncRepository.syncJouriMatrixFromServer(url)
            if (result != null) {
                try {
                    val currentHash = result.hashCode().toString()
                    preferencesRepository.setLastSyncedHash(currentHash)
                    _isGitHubUpdateAvailable.value = false
                } catch (e: Exception) {
                    com.example.util.AppLogger.w("WomanCompanionViewModel", "Failed to save synced hash", e)
                }
                _gitHubSyncStatus.value = "تم التحديث بنجاح! مزامنة مصفوفة جوري مكتملة ✅"
            } else {
                _gitHubSyncStatus.value = "فشل التحديث. تم الاحتفاظ بالنسخة المحلية الذكية بنسبة ١٠٠% أوفلاين."
            }
        }
    }

    fun toggleDarkMode() {
        viewModelScope.launch(coroutineExceptionHandler) {
            val current = repository.getAppLockSettings() ?: AppLockSettings()
            repository.saveAppLockSettings(current.copy(isDarkMode = !current.isDarkMode))
            WomanCompanionAppWidget.updateAllWidgets(getApplication())
        }
    }

    fun getActivityAdvice(steps: Int, target: Int): Pair<String, String> {
        val preg = pregnancyState.value
        val isPreg = preg?.isPregnant == true

        if (isPreg) {
            val prog = getPregnancyProgression()
            val trimester = prog?.trimester ?: 1
            return when {
                trimester == 1 -> {
                    if (steps > 4000) {
                        Pair("تمهلّي يا عزيزتي الحامل 🤰", "أنتِ في الثلث الأول من الحمل. ننصحكِ بعدم الإفراط في المجهود البدني والراحة إذا شعرتِ بالتعب. حركتكِ الحالية ($steps خطوة) ممتازة، لا ترهقي نفسكِ.")
                    } else {
                        Pair("خطوات خفيفة وآمنة 🌸", "المشي الخفيف (٣٠٠٠-٤٠٠٠ خطوة) رائع جداً في بداية الحمل لتنشيط الدورة الدموية دون إجهاد. حركتكِ الحالية مناسبة تماماً.")
                    }
                }
                trimester == 2 -> {
                    if (steps < target) {
                        Pair("طور الطاقة المرتفعة! ✨", "أنتِ في الثلث الثاني، وهي أكثر فترات الحمل نشاطاً! حاولي الوصول لهدفكِ ($target خطوة) لتقوية عضلات الحوض والظهر وتحسين التنفس.")
                    } else {
                        Pair("إنجاز رائع وبطلة! 🎉", "وصلتِ لهدفكِ اليومي من الخطوات! احرصي الآن على رفع قدميكِ والاستراحة وشرب كمية جيدة من الماء.")
                    }
                }
                else -> { // Trimester 3
                    if (steps > 5000) {
                        Pair("جهود عظيمة.. خففي السرعة 🤱", "في الثلث الأخير، يزداد وزن الطفل ويصعب المشي الطويل. ننصحكِ بعدم تجاوز ٥٠٠٠ خطوة وتجنب الإرهاق لحماية مفاصل الحوض.")
                    } else {
                        Pair("المشي لتسهيل الولادة 🚶‍♀️", "المشي الخفيف والمريح في الشهر التاسع مفيد جداً لمساعدة الجنين على النزول للحوض بسلام. حركتكِ الحالية ممتازة.")
                    }
                }
            }
        } else {
            val phaseInfo = getCurrentCyclePhase()
            return when (phaseInfo.phaseName) {
                "Menstruation" -> {
                    if (steps > 3000) {
                        Pair("خففي الحركة ودللي نفسكِ 🍫", "في طور الطمث، يفضل تقليل المشي العنيف والتركيز على تمارين الإطالة الخفيفة وتمارين التنفس الهادئة أو الراحة التامة للتخفيف من آلام المغص.")
                    } else {
                        Pair("حركة مريحة ومطهرة 🌸", "المشي الخفيف يقلل من تشنجات البطن ويحسن المزاج بشكل ملحوظ. لا ترهقي نفسكِ اليوم.")
                    }
                }
                "Follicular", "Ovulation" -> {
                    if (steps < target) {
                        Pair("طاقتكِ في أوجها! 🌱", "أنتِ في طور الخصوبة والجريبي، الهرمونات تدعم حيويتكِ ونشاطكِ البدني. حاولي المشي وزيادة نشاطكِ اليومي لتصلي لهدفكِ ($target خطوة)!")
                    } else {
                        Pair("نشاط مذهل وهمة عالية! 💪", "أنتِ اليوم في منتهى الحيوية وقد تجاوزتِ هدفكِ! هذا ممتاز للحفاظ على اللياقة وصحة المبايض وتوازن الهرمونات.")
                    }
                }
                else -> { // Luteal phase
                    if (steps > 6000) {
                        Pair("جهد متوازن وهدوء 🧘‍♀️", "طور ما قبل الدورة (اللوتياني) يترافق أحياناً بقلة طاقة أو تقلبات مزاجية. المشي المعتدل يساعد على إفراز الإندورفين وتحسين النفسية دون مجهود مضاعف.")
                    } else {
                        Pair("حسّني مزاجكِ بمشية خفيفة 🍃", "المشي في الهواء الطلق لمدة ٢٠ دقيقة ممتاز للتخفيف من أعراض متلازمة ما قبل الطمث (PMS).")
                    }
                }
            }
        }
    }

    fun factoryReset() {
        viewModelScope.launch(coroutineExceptionHandler) {
            repository.factoryReset()
            preferencesRepository.clearAll()
            AppPreferencesRepository.clearAllLegacyPreferenceFiles(getApplication())
            ReminderScheduler.scheduleDaytimeWaterReminders(getApplication(), false)
            _isLocked.value = false
            _isGitHubUpdateAvailable.value = false
        }
    }

    fun clearContractions() {
        viewModelScope.launch(coroutineExceptionHandler) {
            repository.clearAllContractions()
        }
    }

    // --- Complex Calculations ---

    // Average cycle length and duration helper
    fun getCycleStats(): CycleStats = WomanCompanionCalculators.getCycleStats(periodLogsState.value)

    // Cycle irregularity pattern detection (local rules, non-diagnostic)
    fun detectCycleIrregularityPatterns(): List<IrregularityNotice> =
        WomanCompanionCalculators.detectCycleIrregularityPatterns(periodLogsState.value, symptomLogsState.value)

    // Check if any cycle irregularity pattern is detected
    fun checkCycleIrregularity(): Boolean = detectCycleIrregularityPatterns().isNotEmpty()

    // Detect current menstrual cycle phase or late period
    fun getCurrentCyclePhase(): CyclePhaseInfo =
        WomanCompanionCalculators.getCurrentCyclePhase(periodLogsState.value, getCurrentTime())

    // Pregnancy progression details
    fun getPregnancyProgression(): PregnancyProgression? =
        WomanCompanionCalculators.getPregnancyProgression(pregnancyState.value, getCurrentTime())

    // Dynamic water target: 2000ml default. If pregnant, add 500ml. Also adds extra weather-based hydration requirements.
    fun getWaterTarget(): Int =
        WomanCompanionCalculators.getWaterTarget(pregnancyState.value?.isPregnant == true, weatherState.value?.extraWaterMl ?: 0)

    // Dynamic nutrition target: Base 2000kcal. Adjust based on Pregnancy Trimester, BMI pre-pregnancy, and daily step goal.
    fun getCalorieTarget(): CalorieGoal {
        val stepTarget = appLockSettingsState.value?.dailyStepTarget ?: 6000
        val activityBonus = if (stepTarget > 6000) {
            val diff = stepTarget - 6000
            (diff / 10).coerceAtMost(300) // 10 steps = 1 calorie, up to 300 kcal max bonus
        } else {
            0
        }

        val preg = pregnancyState.value
        if (preg == null || !preg.isPregnant) {
            val finalGoal = (2000 + activityBonus).coerceIn(1800, 2500)
            return CalorieGoal(
                target = finalGoal,
                details = "الحد اليومي الطبيعي المتوازن لغير الحوامل مع توازن الحركة (${stepTarget} خطوة)."
            )
        }

        val prog = getPregnancyProgression()
        val trimesterBonus = when (prog?.trimester) {
            1 -> 0
            2 -> 340
            3 -> 450
            else -> 300
        }

        val bmiAdjustment = when (preg.bmiCategory) {
            "Underweight" -> 200
            "Obese" -> -100
            else -> 0
        }

        val finalGoal = (2000 + trimesterBonus + bmiAdjustment + activityBonus).coerceIn(1800, 3100)
        val details = when (prog?.trimester) {
            1 -> "الثلث الأول: لا حاجة لسعرات إضافية كبيرة، ركّزي على جودة العناصر (حمض الفوليك والحديد) مع مواءمة خطواتكِ المستهدفة بـ ${stepTarget} خطوة."
            2 -> "الثلث الثاني: تمت إضافة +340 سعرة لدعم نمو الجنين السريع مع مواءمة خطواتكِ المستهدفة بـ ${stepTarget} خطوة."
            3 -> "الثلث الثالث: تمت إضافة +450 سعرة لتغذية نمو طفلك الأخير وتجهيز الرضاعة مع مواءمة خطواتكِ المستهدفة بـ ${stepTarget} خطوة."
            else -> "دعم مستمر للمغذيات الطبيعية مواءمة بحركتكِ."
        }

        return CalorieGoal(target = finalGoal, details = details)
    }

    fun getNutrientTargets(): Map<String, NutrientTarget> =
        WomanCompanionCalculators.getNutrientTargets(pregnancyState.value?.isPregnant == true)

    // Checking for 5-1-1 contraction warning
    fun checkContractionWarning(): Boolean {
        val list = contractionLogsState.value
        if (list.size < 3) return false

        // Take last 3 contractions
        val last3 = list.take(3)
        val allLastHour = last3.all { getCurrentTime() - it.startTime <= 60 * 60 * 1000 }
        if (!allLastHour) return false

        val meanDurationOk = last3.all { it.durationSeconds >= 45 }
        val meanIntervalOk = last3.dropLast(1).all { it.intervalSeconds in 180..360 }

        return meanDurationOk && meanIntervalOk
    }

    // --- Contraceptive Methods Actions ---
    fun addContraceptiveMethod(type: String, startDate: Long, notes: String? = null) {
        viewModelScope.launch(coroutineExceptionHandler) {
            activeContraceptiveMethodState.value?.let { active ->
                repository.updateContraceptiveMethod(active.copy(endDate = startDate))
            }
            repository.insertContraceptiveMethod(
                ContraceptiveMethod(type = type, startDate = startDate, notes = notes)
            )
        }
    }

    fun endContraceptiveMethod(methodId: Int, endDate: Long = System.currentTimeMillis()) {
        viewModelScope.launch(coroutineExceptionHandler) {
            val method = allContraceptiveMethodsState.value.find { it.id == methodId }
            if (method != null) {
                repository.updateContraceptiveMethod(method.copy(endDate = endDate))
            }
        }
    }

    fun deleteContraceptiveMethod(method: ContraceptiveMethod) {
        viewModelScope.launch(coroutineExceptionHandler) {
            repository.deleteContraceptiveMethod(method)
        }
    }

    fun calculateDaysBetween(startDateMs: Long, targetDateMs: Long): Long =
        WomanCompanionCalculators.calculateDaysBetween(startDateMs, targetDateMs)

    fun getContraceptiveTypeName(type: String): String =
        WomanCompanionCalculators.getContraceptiveTypeName(type)

    fun getContraceptiveContextForSymptom(symptomDateMs: Long): ContraceptiveSymptomContext? {
        val methods = allContraceptiveMethodsState.value
        val method = methods.find { m ->
            symptomDateMs >= m.startDate && (m.endDate == null || symptomDateMs <= m.endDate)
        } ?: return null

        val days = calculateDaysBetween(method.startDate, symptomDateMs)
        val typeName = getContraceptiveTypeName(method.type)
        return ContraceptiveSymptomContext(
            methodType = method.type,
            methodTypeName = typeName,
            daysSinceStart = days,
            formattedLabel = "بعد $days يوم من بدء $typeName"
        )
    }

    // --- 💧 Smart Water Daytime Reminders & Quiet Hours Control (SSOT) ---
    val isWaterReminderEnabled: StateFlow<Boolean> =
        prefSlice(initialPrefsSnapshot.isWaterReminderEnabled) { it.isWaterReminderEnabled }

    fun toggleWaterReminders(enabled: Boolean) {
        viewModelScope.launch(coroutineExceptionHandler) {
            preferencesRepository.setWaterReminderEnabled(enabled)
        }
        ReminderScheduler.scheduleDaytimeWaterReminders(getApplication(), enabled)
    }

    val quietHoursEnabledState: StateFlow<Boolean> =
        prefSlice(initialPrefsSnapshot.quietHoursEnabled) { it.quietHoursEnabled }

    val quietHoursStartHourState: StateFlow<Int> =
        prefSlice(initialPrefsSnapshot.quietHoursStartHour) { it.quietHoursStartHour }

    val quietHoursEndHourState: StateFlow<Int> =
        prefSlice(initialPrefsSnapshot.quietHoursEndHour) { it.quietHoursEndHour }

    fun setQuietHoursEnabled(enabled: Boolean) {
        viewModelScope.launch(coroutineExceptionHandler) {
            preferencesRepository.setQuietHoursEnabled(enabled)
        }
    }

    fun setQuietHoursRange(startHour: Int, endHour: Int) {
        viewModelScope.launch(coroutineExceptionHandler) {
            preferencesRepository.setQuietHoursRange(startHour, endHour)
        }
    }

    fun clearAllDrawerNotifications() {
        ReminderScheduler.clearAllDrawerNotifications(getApplication())
    }

    // --- 👶 إدارة ملف الطفل ودفتر التطعيمات المصري والنمو واللبس ---
    private suspend fun saveOrUpdateBabyProfileInternal(
        existingId: Int?,
        pregnancyId: Int?,
        name: String,
        gender: String,
        birthDateMillis: Long,
        birthWeightKg: Double?,
        birthLengthCm: Double?,
        birthHeadCm: Double?,
        deliveryMethod: String?
    ) {
        val existingBaby = existingId?.let { id -> allBabyProfilesState.value.find { it.id == id } }
        repository.deactivateAllBabies()
        val entity = BabyProfileEntity(
            id = existingId ?: 0,
            pregnancyId = existingBaby?.pregnancyId ?: pregnancyId,
            name = name.ifBlank { "طفلي" },
            gender = gender.ifBlank { "غير محدد" },
            birthDateMillis = birthDateMillis,
            birthWeightKg = birthWeightKg,
            birthLengthCm = birthLengthCm,
            birthHeadCircumferenceCm = birthHeadCm,
            deliveryMethod = deliveryMethod,
            isActive = true,
            createdAt = existingBaby?.createdAt ?: System.currentTimeMillis()
        )
        val savedId = repository.saveBabyProfile(entity).toInt()
        val finalId = if (existingId != null && existingId > 0) existingId else savedId
        val savedBaby = entity.copy(id = finalId)

        if (existingId == null && (birthWeightKg != null || birthLengthCm != null || birthHeadCm != null)) {
            repository.insertBabyGrowthLog(
                BabyGrowthLog(
                    babyId = finalId,
                    dateMillis = birthDateMillis,
                    weightKg = birthWeightKg,
                    lengthCm = birthLengthCm,
                    headCircumferenceCm = birthHeadCm,
                    notes = "قياسات الولادة"
                )
            )
        }

        val currentVax = allBabyVaccinationsState.value.filter { it.babyId == finalId }
        ReminderScheduler.scheduleBabyVaccinationReminders(getApplication(), savedBaby, currentVax)
    }

    fun saveBabyProfile(
        name: String,
        gender: String,
        birthDateMillis: Long,
        birthWeightKg: Double? = null,
        birthLengthCm: Double? = null,
        birthHeadCm: Double? = null,
        deliveryMethod: String? = null,
        existingId: Int? = null
    ) {
        viewModelScope.launch(coroutineExceptionHandler) {
            saveOrUpdateBabyProfileInternal(
                existingId = existingId,
                pregnancyId = pregnancyState.value?.id,
                name = name,
                gender = gender,
                birthDateMillis = birthDateMillis,
                birthWeightKg = birthWeightKg,
                birthLengthCm = birthLengthCm,
                birthHeadCm = birthHeadCm,
                deliveryMethod = deliveryMethod
            )
        }
    }

    fun setActiveBaby(babyId: Int) {
        viewModelScope.launch(coroutineExceptionHandler) {
            repository.setActiveBaby(babyId)
        }
    }

    fun deleteBabyProfile(baby: BabyProfileEntity) {
        viewModelScope.launch(coroutineExceptionHandler) {
            ReminderScheduler.cancelBabyVaccinationReminders(getApplication(), baby.id)
            repository.deleteBabyProfile(baby)
            val remaining = allBabyProfilesState.value.filter { it.id != baby.id }
            if (remaining.isNotEmpty() && remaining.none { it.isActive }) {
                repository.setActiveBaby(remaining.first().id)
            }
        }
    }

    fun saveBabyVaccinationStatus(
        babyId: Int,
        vaccineCode: String,
        isTaken: Boolean,
        takenDateMillis: Long?,
        healthUnitName: String?,
        sideEffectsNotes: String?,
        reminderEnabled: Boolean = true
    ) {
        viewModelScope.launch(coroutineExceptionHandler) {
            val existing = repository.getVaccinationRecord(babyId, vaccineCode)
            val updated = existing?.copy(
                isTaken = isTaken,
                takenDateMillis = if (isTaken) (takenDateMillis ?: System.currentTimeMillis()) else null,
                healthUnitName = healthUnitName?.takeIf { it.isNotBlank() },
                sideEffectsNotes = sideEffectsNotes?.takeIf { it.isNotBlank() },
                reminderEnabled = reminderEnabled
            ) ?: BabyVaccinationRecord(
                babyId = babyId,
                vaccineCode = vaccineCode,
                isTaken = isTaken,
                takenDateMillis = if (isTaken) (takenDateMillis ?: System.currentTimeMillis()) else null,
                healthUnitName = healthUnitName?.takeIf { it.isNotBlank() },
                sideEffectsNotes = sideEffectsNotes?.takeIf { it.isNotBlank() },
                reminderEnabled = reminderEnabled
            )
            repository.saveBabyVaccination(updated)
            notifyLocalDataSaved()

            val baby = allBabyProfilesState.value.find { it.id == babyId } ?: repository.getActiveBabyProfile()
            if (baby != null) {
                val updatedRecords = allBabyVaccinationsState.value
                    .filter { it.babyId == babyId && it.vaccineCode != vaccineCode } + updated
                ReminderScheduler.scheduleBabyVaccinationReminders(getApplication(), baby, updatedRecords)
            }
        }
    }

    fun addBabyGrowthLog(
        babyId: Int,
        dateMillis: Long,
        weightKg: Double?,
        lengthCm: Double?,
        headCm: Double?,
        notes: String?
    ) {
        viewModelScope.launch(coroutineExceptionHandler) {
            repository.insertBabyGrowthLog(
                BabyGrowthLog(
                    babyId = babyId,
                    dateMillis = dateMillis,
                    weightKg = weightKg,
                    lengthCm = lengthCm,
                    headCircumferenceCm = headCm,
                    notes = notes?.takeIf { it.isNotBlank() }
                )
            )
            notifyLocalDataSaved()
        }
    }

    fun deleteBabyGrowthLog(log: BabyGrowthLog) {
        viewModelScope.launch(coroutineExceptionHandler) {
            repository.deleteBabyGrowthLog(log)
        }
    }

    fun addBabyDailyCareLog(
        babyId: Int,
        careType: String,
        durationMinutes: Int? = null,
        amountMl: Int? = null,
        side: String? = null,
        notes: String? = null,
        timestamp: Long = System.currentTimeMillis()
    ) {
        viewModelScope.launch(coroutineExceptionHandler) {
            repository.insertBabyDailyCareLog(
                BabyDailyCareLog(
                    babyId = babyId,
                    timestamp = timestamp,
                    careType = careType,
                    durationMinutes = durationMinutes,
                    amountMl = amountMl,
                    side = side,
                    notes = notes?.takeIf { it.isNotBlank() }
                )
            )
            notifyLocalDataSaved()
        }
    }

    fun deleteBabyDailyCareLog(log: BabyDailyCareLog) {
        viewModelScope.launch(coroutineExceptionHandler) {
            repository.deleteBabyDailyCareLog(log)
        }
    }

    fun restoreBabyGrowthLog(log: BabyGrowthLog) {
        viewModelScope.launch(coroutineExceptionHandler) {
            repository.insertBabyGrowthLog(log.copy(id = 0))
        }
    }

    fun restoreBabyDailyCareLog(log: BabyDailyCareLog) {
        viewModelScope.launch(coroutineExceptionHandler) {
            repository.insertBabyDailyCareLog(log.copy(id = 0))
        }
    }

    fun startBreastfeedingTimer(side: String = breastfeedingTimerState.value.side) {
        val now = System.currentTimeMillis()
        viewModelScope.launch(coroutineExceptionHandler) {
            preferencesRepository.startBreastfeedingTimer(side, now)
        }
    }

    fun setBreastfeedingTimerSide(side: String) {
        viewModelScope.launch(coroutineExceptionHandler) {
            preferencesRepository.setBreastfeedingTimerSide(side)
        }
    }

    fun cancelBreastfeedingTimer() {
        viewModelScope.launch(coroutineExceptionHandler) {
            preferencesRepository.cancelBreastfeedingTimer()
        }
    }

    fun stopAndSaveBreastfeedingTimer(babyId: Int): Int {
        val current = breastfeedingTimerState.value
        val elapsedSeconds = if (current.isRunning && current.startTimeMillis > 0L) {
            ((System.currentTimeMillis() - current.startTimeMillis) / 1000L).coerceAtLeast(1L)
        } else 0L
        val minsToSave = ((elapsedSeconds + 59L) / 60L).toInt().coerceAtLeast(1)
        addBabyDailyCareLog(
            babyId = babyId,
            careType = "FEED_BREAST",
            durationMinutes = minsToSave,
            amountMl = null,
            side = current.side,
            notes = "مؤقت مباشر"
        )
        cancelBreastfeedingTimer()
        return minsToSave
    }

    override fun onCleared() {
        super.onCleared()
        try {
            networkCallback?.let {
                connectivityManager.unregisterNetworkCallback(it)
            }
        } catch (e: Exception) {
            Log.e("WomanCompanionVM", "Failed to unregister network callback", e)
        }
    }
}

data class BreastfeedingTimerState(
    val isRunning: Boolean = false,
    val side: String = "يمين",
    val startTimeMillis: Long = 0L
)

// Factory Provider
class WomanCompanionViewModelFactory(
    private val application: Application,
    private val repository: WomanCompanionRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(WomanCompanionViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return WomanCompanionViewModel(application, repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
