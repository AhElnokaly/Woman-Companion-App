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
import kotlinx.coroutines.flow.firstOrNull
import java.util.concurrent.TimeUnit

class MedicationMonitorWorker(
    private val context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        val db = AppDatabase.getDatabase(context.applicationContext)
        val dao = db.womanCompanionDao()
        val medications = dao.getActiveMedicationsFlow().firstOrNull() ?: emptyList()

        val prefs = context.getSharedPreferences(ReminderScheduler.PREFS_NAME, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val sevenDaysMillis = 7 * 24 * 3600 * 1000L
        val threeDaysCooldownMillis = 3 * 24 * 3600 * 1000L

        medications.forEach { med ->
            // Check low quantity with cooldown deduplication
            if (med.remainingQuantity in 1..3) {
                val lastNotifTs = prefs.getLong("last_low_stock_notif_${med.id}", 0L)
                val lastQty = prefs.getInt("last_low_stock_qty_${med.id}", Int.MAX_VALUE)
                if ((now - lastNotifTs) >= threeDaysCooldownMillis || med.remainingQuantity < lastQty) {
                    val triggerAt = ReminderScheduler.nextNonQuietTriggerOrImmediate(context, 1000L)
                    ReminderScheduler.scheduleReminder(
                        context = context,
                        id = 20000 + med.id,
                        triggerTimeMillis = triggerAt,
                        title = "تنبيه إعادة التعبئة 💊",
                        body = "تنبيه: الكمية المتبقية من دواء ${med.name} هي ${med.remainingQuantity} جرعات فقط!",
                        recurrence = RecurrenceType.NONE,
                        medicationId = med.id,
                        category = ReminderCategory.STOCK_EXPIRY,
                        targetTab = 4,
                        targetSubScreen = "home_pharmacy"
                    )
                    prefs.edit()
                        .putLong("last_low_stock_notif_${med.id}", now)
                        .putInt("last_low_stock_qty_${med.id}", med.remainingQuantity)
                        .apply()
                }
            }

            // Check expiry date with cooldown deduplication
            val expiry = med.expiryDate
            if (expiry != null && (expiry - now) in 0..sevenDaysMillis) {
                val lastExpiryTs = prefs.getLong("last_expiry_notif_${med.id}", 0L)
                if ((now - lastExpiryTs) >= threeDaysCooldownMillis) {
                    val triggerAt = ReminderScheduler.nextNonQuietTriggerOrImmediate(context, 2000L)
                    ReminderScheduler.scheduleReminder(
                        context = context,
                        id = 30000 + med.id,
                        triggerTimeMillis = triggerAt,
                        title = "تنبيه الصلاحية ⏳",
                        body = "تنبيه: دواء ${med.name} سيصل لتاريخ انتهائه قريباً!",
                        recurrence = RecurrenceType.NONE,
                        medicationId = med.id,
                        category = ReminderCategory.STOCK_EXPIRY,
                        targetTab = 4,
                        targetSubScreen = "home_pharmacy"
                    )
                    prefs.edit()
                        .putLong("last_expiry_notif_${med.id}", now)
                        .apply()
                }
            }
        }

        return Result.success()
    }

    companion object {
        const val WORK_NAME = "MedicationMonitorWork"

        fun enqueuePeriodicWork(context: Context) {
            val workRequest = PeriodicWorkRequestBuilder<MedicationMonitorWorker>(1, TimeUnit.DAYS)
                .build()

            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                workRequest
            )
        }
    }
}
