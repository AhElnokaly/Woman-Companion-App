package com.example.worker

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.ApiKeyRepository
import com.example.data.AppDatabase
import com.example.data.GeminiService
import com.example.data.JouriLearningEngine
import com.example.data.PregnancyEntity
import com.example.reminder.ReminderScheduler
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class JouriLearningWorker(
    private val context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val appCtx = context.applicationContext
            val evolved = runEvolutionPass(appCtx)
            Log.d(TAG, "Jouri evolved to gen #${evolved.learningGeneration} (${evolved.totalAnalyzedRecords} records)")
            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Background learning pass failed", e)
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "JouriLearningWorker"
        const val PERIODIC_WORK_NAME = "JouriBackgroundLearningPeriodic"
        const val ON_DATA_WORK_NAME = "JouriBackgroundLearningOnNewData"

        fun enqueuePeriodicWork(context: Context) {
            val request = PeriodicWorkRequestBuilder<JouriLearningWorker>(6, TimeUnit.HOURS)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun enqueueOnNewData(context: Context, force: Boolean = false) {
            val appCtx = context.applicationContext
            val prefsRepo = com.example.data.AppPreferencesRepository.getInstance(appCtx)
            val now = System.currentTimeMillis()
            val lastEnqueue = prefsRepo.snapshotBlocking().jouriLearningLastDebounceAt
            if (!force && (now - lastEnqueue) < 90_000L) {
                return
            }
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                prefsRepo.updateJouriLearningLastDebounce(now)
            }

            val request = OneTimeWorkRequestBuilder<JouriLearningWorker>()
                .setInitialDelay(if (force) 0L else 5L, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(appCtx).enqueueUniqueWork(
                ON_DATA_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }

        suspend fun runEvolutionPass(appCtx: Context): com.example.data.JouriMemoryProfile {
            val db = AppDatabase.getDatabase(appCtx)
            val dao = db.womanCompanionDao()
            val prefsRepo = com.example.data.AppPreferencesRepository.getInstance(appCtx)
            val prefsSnapshot = prefsRepo.snapshot()
            val extraWaterMl = prefsSnapshot.weatherExtraWaterMl

            val previous = prefsSnapshot.jouriMemory
            val pregnancy: PregnancyEntity? = dao.getPregnancy()
            val waterLogs = dao.getAllWaterLogsFlow().firstOrNull() ?: emptyList()
            val symptomLogs = dao.getAllSymptomLogsFlow().firstOrNull() ?: emptyList()
            val sleepLogs = dao.getAllSleepLogsFlow().firstOrNull() ?: emptyList()
            val nutritionLogs = dao.getAllNutritionLogsFlow().firstOrNull() ?: emptyList()
            val medAdherenceLogs = dao.getAllMedicationAdherenceLogsFlow().firstOrNull() ?: emptyList()
            val bpLogs = dao.getAllBloodPressureLogsFlow().firstOrNull() ?: emptyList()
            val stepLogs = dao.getAllStepLogsFlow().firstOrNull() ?: emptyList()
            val babyProfiles = dao.getAllBabyProfilesFlow().firstOrNull() ?: emptyList()
            val babyVaccinations = dao.getAllBabyVaccinationsFlow().firstOrNull() ?: emptyList()
            val babyGrowthLogs = dao.getAllBabyGrowthLogsFlow().firstOrNull() ?: emptyList()
            val cravingLogs = dao.getAllCravingLogsFlow().firstOrNull() ?: emptyList()

            var evolved = JouriLearningEngine.analyzeAndEvolve(
                previous = previous,
                pregnancy = pregnancy,
                waterLogs = waterLogs,
                symptomLogs = symptomLogs,
                sleepLogs = sleepLogs,
                nutritionLogs = nutritionLogs,
                medAdherenceLogs = medAdherenceLogs,
                bpLogs = bpLogs,
                stepLogs = stepLogs,
                babyProfiles = babyProfiles,
                babyVaccinations = babyVaccinations,
                babyGrowthLogs = babyGrowthLogs,
                cravingLogs = cravingLogs,
                extraWaterFromWeatherMl = extraWaterMl
            )

            // Optional cloud micro-coaching synthesis if consented & online & meaningful new logs
            val apiRepo = ApiKeyRepository(appCtx)
            GeminiService.init(appCtx)
            val hasConsented = apiRepo.getCloudAiConsent()
            val hasKey = GeminiService.hasUsableApiKey()
            val online = isNetworkConnected(appCtx)
            val now = System.currentTimeMillis()

            if (JouriLearningEngine.shouldRunCloudDistillation(previous, evolved, hasKey, hasConsented, online, now)) {
                val prompt = """
                    بناءً على أحدث تحليل تطور لبيانات المستخدمة:
                    ${evolved.toPersonalizedPromptContext()}
                    
                    اكتبي نصيحة عربية دافئة ومخصصة جداً في سطرين فقط (بحد أقصى 45 كلمة) تُلخّص أهم أولوية لصحتها اليوم وتبرز أنكِ تلاحظين تطور عاداتها.
                """.trimIndent()
                val (advice, _) = GeminiService.generateContentStrict(
                    prompt = prompt,
                    systemInstruction = "أنتِ جوري، رفيقة صحية ذكية دافئة تتطور من بيانات المستخدمة بمرور الوقت.",
                    maxOutputTokens = 160
                )
                if (!advice.isNullOrBlank()) {
                    evolved = evolved.copy(
                        cloudAdaptiveAdvice = advice.trim(),
                        lastCloudSynthesisAtMillis = now
                    )
                }
            }

            JouriLearningEngine.saveProfileAsync(appCtx, evolved)

            // Auto-actuate Jouri's memory decision on afternoon hydration boost notification
            if (evolved.shouldBoostWaterReminders && prefsSnapshot.isWaterReminderEnabled) {
                val boostCal = java.util.Calendar.getInstance().apply {
                    set(java.util.Calendar.HOUR_OF_DAY, 15)
                    set(java.util.Calendar.MINUTE, 0)
                    set(java.util.Calendar.SECOND, 0)
                    set(java.util.Calendar.MILLISECOND, 0)
                    if (timeInMillis <= System.currentTimeMillis()) {
                        add(java.util.Calendar.DAY_OF_YEAR, 1)
                    }
                }
                val triggerAt = if (prefsSnapshot.quietHoursEnabled &&
                    ReminderScheduler.isWithinQuietHours(
                        boostCal.get(java.util.Calendar.HOUR_OF_DAY),
                        prefsSnapshot.quietHoursStartHour,
                        prefsSnapshot.quietHoursEndHour
                    )
                ) {
                    ReminderScheduler.computeNextNonQuietTimeMillis(
                        boostCal.timeInMillis,
                        prefsSnapshot.quietHoursStartHour,
                        prefsSnapshot.quietHoursEndHour
                    )
                } else {
                    boostCal.timeInMillis
                }
                val avgText = if (evolved.avgWaterMl7d > 0) "متوسطكِ مؤخراً ${evolved.avgWaterMl7d} مل (${evolved.hydrationCompliancePct}%). " else ""
                ReminderScheduler.scheduleReminder(
                    context = appCtx,
                    id = ReminderScheduler.HYDRATION_BOOST_NOTIFICATION_ID,
                    triggerTimeMillis = triggerAt,
                    title = "دفعة ترطيب ذكية من جوري 💧",
                    body = "${avgText}كوب ماء الآن يساعد على رفع طاقتكِ والوقاية من الصداع 🌸",
                    recurrence = com.example.reminder.RecurrenceType.DAILY,
                    category = com.example.reminder.ReminderCategory.WATER,
                    targetTab = 2
                )
            } else {
                ReminderScheduler.cancelReminder(appCtx, ReminderScheduler.HYDRATION_BOOST_NOTIFICATION_ID)
            }

            return evolved
        }

        private fun isNetworkConnected(context: Context): Boolean {
            return try {
                val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
                val caps = cm.getNetworkCapabilities(cm.activeNetwork)
                caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            } catch (_: Exception) {
                false
            }
        }
    }
}
