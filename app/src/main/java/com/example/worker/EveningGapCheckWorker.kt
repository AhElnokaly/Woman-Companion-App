package com.example.worker

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.AppDatabase
import com.example.data.AppPreferencesRepository
import com.example.data.EveningGapAnalyzer
import com.example.reminder.RecurrenceType
import com.example.reminder.ReminderCategory
import com.example.reminder.ReminderScheduler
import kotlinx.coroutines.flow.firstOrNull
import java.util.Calendar
import java.util.concurrent.TimeUnit

class EveningGapCheckWorker(
    private val context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val appCtx = context.applicationContext
            val db = AppDatabase.getDatabase(appCtx)
            val dao = db.womanCompanionDao()
            val prefs = AppPreferencesRepository.getInstance(appCtx).snapshot()

            val pregnancy = dao.getPregnancy()
            val waterLogs = dao.getAllWaterLogsFlow().firstOrNull() ?: emptyList()
            val nutritionLogs = dao.getAllNutritionLogsFlow().firstOrNull() ?: emptyList()
            val bpLogs = dao.getAllBloodPressureLogsFlow().firstOrNull() ?: emptyList()
            val activeMeds = dao.getActiveMedicationsFlow().firstOrNull() ?: emptyList()
            val adherenceLogs = dao.getAllMedicationAdherenceLogsFlow().firstOrNull() ?: emptyList()
            val appointments = dao.getAllAppointmentsFlow().firstOrNull() ?: emptyList()

            val summary = EveningGapAnalyzer.analyzeTodayGaps(
                pregnancy = pregnancy,
                waterLogs = waterLogs,
                nutritionLogs = nutritionLogs,
                bpLogs = bpLogs,
                activeMedications = activeMeds,
                adherenceLogs = adherenceLogs,
                appointments = appointments,
                extraWaterFromWeatherMl = prefs.weatherExtraWaterMl
            )

            if (summary == null) {
                Log.d(TAG, "No evening gaps or imminent appointments — staying silent.")
                return Result.success()
            }

            val triggerAt = ReminderScheduler.nextNonQuietTriggerOrImmediate(appCtx, 1000L)
            ReminderScheduler.scheduleReminder(
                context = appCtx,
                id = ReminderScheduler.EVENING_GAP_NOTIFICATION_ID,
                triggerTimeMillis = triggerAt,
                title = summary.notificationTitle,
                body = summary.notificationBody,
                recurrence = RecurrenceType.NONE,
                category = ReminderCategory.EVENING_GAP,
                targetTab = summary.targetTab,
                targetSubScreen = summary.targetSubScreen
            )

            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Evening gap check failed", e)
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "EveningGapCheckWorker"
        const val WORK_NAME = "EveningGapCheckDailyWork"

        fun enqueuePeriodicWork(context: Context) {
            val initialDelayMs = computeDelayUntilEveningMillis()
            val request = PeriodicWorkRequestBuilder<EveningGapCheckWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(initialDelayMs, TimeUnit.MILLISECONDS)
                .build()

            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        private fun computeDelayUntilEveningMillis(nowMillis: Long = System.currentTimeMillis()): Long {
            val target = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                set(Calendar.HOUR_OF_DAY, 20)
                set(Calendar.MINUTE, 30)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= nowMillis) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            return (target.timeInMillis - nowMillis).coerceAtLeast(60_000L)
        }
    }
}
