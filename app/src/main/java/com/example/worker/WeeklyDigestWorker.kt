package com.example.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.AppDatabase
import com.example.reminder.RecurrenceType
import com.example.reminder.ReminderCategory
import com.example.reminder.ReminderScheduler
import java.util.concurrent.TimeUnit

class WeeklyDigestWorker(
    private val context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        val appCtx = context.applicationContext
        val db = AppDatabase.getDatabase(appCtx)
        val dao = db.womanCompanionDao()
        val activePreg = dao.getPregnancy()

        val prefs = com.example.data.AppPreferencesRepository.getInstance(appCtx).snapshot()
        val streak = prefs.workoutStreak
        val now = System.currentTimeMillis()
        val memory = if (prefs.jouriMemory.totalAnalyzedRecords == 0 ||
            (now - prefs.jouriMemory.lastAnalyzedAtMillis) > 24L * 3600_000L
        ) {
            try {
                JouriLearningWorker.runEvolutionPass(appCtx)
            } catch (_: Exception) {
                prefs.jouriMemory
            }
        } else {
            prefs.jouriMemory
        }

        val statsParts = mutableListOf<String>()
        if (memory.avgWaterMl7d > 0) {
            statsParts.add("💧 ماء ${memory.avgWaterMl7d} مل (${memory.hydrationCompliancePct}%)")
        }
        if (memory.avgSleepHours7d > 0.0) {
            val sleepTxt = String.format(java.util.Locale.US, "%.1f", memory.avgSleepHours7d)
            statsParts.add("🌙 نوم $sleepTxt س")
        }
        if (memory.avgSteps7d > 0) {
            statsParts.add("🚶 ${memory.avgSteps7d} خطوة")
        }
        if (memory.medAdherencePct > 0) {
            statsParts.add("💊 التزام ${memory.medAdherencePct}%")
        }

        val topPattern = memory.discoveredPatterns.firstOrNull()
        val title = "ملخصكِ الأسبوعي الشخصي 🌸"
        val body = buildString {
            if (activePreg != null && activePreg.isPregnant && activePreg.lastPeriodDate != null) {
                val diffMs = (now - activePreg.lastPeriodDate).coerceAtLeast(0L)
                val weeks = (diffMs / (7 * 24 * 60 * 60 * 1000L)).toInt().coerceIn(1, 42)
                val standard = com.example.ui.FetalStandardData.getStandardForWeek(weeks)
                append("الأسبوع $weeks (${standard.fruitComparison} ${standard.icon}). ")
            }
            if (statsParts.isNotEmpty()) {
                append(statsParts.joinToString(" • "))
                append(". ")
            }
            if (!topPattern.isNullOrBlank()) {
                append(topPattern)
                append(" ")
            }
            append("سلسلة نشاطكِ: $streak أيام 🌸")
        }.trim()

        val triggerAt = ReminderScheduler.nextNonQuietTriggerOrImmediate(appCtx, 1000L)
        ReminderScheduler.scheduleReminder(
            context = appCtx,
            id = ReminderScheduler.WEEKLY_DIGEST_NOTIFICATION_ID,
            triggerTimeMillis = triggerAt,
            title = title,
            body = body,
            recurrence = RecurrenceType.NONE,
            category = ReminderCategory.WEEKLY_DIGEST,
            targetTab = 0
        )

        return Result.success()
    }

    companion object {
        const val WORK_NAME = "WeeklyDigestWork"

        fun enqueuePeriodicWork(context: Context) {
            val workRequest = PeriodicWorkRequestBuilder<WeeklyDigestWorker>(7, TimeUnit.DAYS)
                .build()

            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                workRequest
            )
        }
    }
}
