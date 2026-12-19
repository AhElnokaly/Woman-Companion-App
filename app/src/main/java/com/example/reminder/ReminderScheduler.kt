package com.example.reminder

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.AppDatabase
import com.example.data.Appointment
import com.example.data.BabyCareEngine
import com.example.data.BabyProfileEntity
import com.example.data.BabyVaccinationRecord
import com.example.data.MedicationAdherenceLog
import com.example.data.MedicationLog
import com.example.data.VaccineStatus
import com.example.data.WaterLog
import com.example.viewmodel.WomanCompanionCalculators
import com.example.widget.WomanCompanionAppWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.max

enum class RecurrenceType {
    NONE,
    DAILY,
    SPECIFIC_DAYS,
    TIMES_PER_DAY
}

enum class ReminderCategory(
    val isCritical: Boolean,
    val defaultTab: Int,
    val defaultSubScreen: String? = null,
    val timeoutMillis: Long = 12 * 3600 * 1000L
) {
    MEDICATION(
        isCritical = true,
        defaultTab = 3,
        defaultSubScreen = null,
        timeoutMillis = 6 * 3600 * 1000L
    ),
    APPOINTMENT(
        isCritical = true,
        defaultTab = 4,
        defaultSubScreen = "appointments",
        timeoutMillis = 12 * 3600 * 1000L
    ),
    VACCINE(
        isCritical = true,
        defaultTab = 5,
        defaultSubScreen = null,
        timeoutMillis = 24 * 3600 * 1000L
    ),
    WATER(
        isCritical = false,
        defaultTab = 2,
        defaultSubScreen = null,
        timeoutMillis = 2 * 3600 * 1000L
    ),
    STOCK_EXPIRY(
        isCritical = false,
        defaultTab = 4,
        defaultSubScreen = "home_pharmacy",
        timeoutMillis = 24 * 3600 * 1000L
    ),
    WEEKLY_DIGEST(
        isCritical = false,
        defaultTab = 0,
        defaultSubScreen = null,
        timeoutMillis = 24 * 3600 * 1000L
    ),
    EVENING_GAP(
        isCritical = false,
        defaultTab = 0,
        defaultSubScreen = null,
        timeoutMillis = 10 * 3600 * 1000L
    ),
    INTERACTION_GAP(
        isCritical = false,
        defaultTab = 3,
        defaultSubScreen = null,
        timeoutMillis = 4 * 3600 * 1000L
    )
}

object ReminderScheduler {
    private const val TAG = "ReminderScheduler"
    const val PREFS_NAME = "woman_companion_prefs"

    const val CHANNEL_CRITICAL_ID = "jouri_critical_health"
    const val CHANNEL_DAILY_ID = "jouri_daily_wellness"
    const val CHANNEL_ID = CHANNEL_CRITICAL_ID

    const val GROUP_KEY_HEALTH = "com.example.JOURI_HEALTH_GROUP"
    const val SUMMARY_NOTIFICATION_ID = 99999
    const val WATER_NOTIFICATION_ID = 50000
    const val HYDRATION_BOOST_NOTIFICATION_ID = 50020
    const val WEEKLY_DIGEST_NOTIFICATION_ID = 70000
    const val EVENING_GAP_NOTIFICATION_ID = 70001
    const val INTERACTION_GAP_NOTIFICATION_ID = 70002
    const val STEP_SERVICE_NOTIFICATION_ID = 101

    const val PREF_QUIET_HOURS_ENABLED = "quiet_hours_enabled"
    const val PREF_QUIET_HOURS_START = "quiet_hours_start"
    const val PREF_QUIET_HOURS_END = "quiet_hours_end"
    const val PREF_STEALTH_MODE = "stealth_mode_enabled"
    const val PREF_WEATHER_EXTRA_WATER = "weather_extra_water_ml"

    const val EXTRA_REMINDER_ID = "extra_reminder_id"
    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_BODY = "extra_body"
    const val EXTRA_RECURRENCE = "extra_recurrence"
    const val EXTRA_MED_ID = "extra_med_id"
    const val EXTRA_TRIGGER_TIME = "extra_trigger_time"
    const val EXTRA_CATEGORY = "extra_category"
    const val EXTRA_TARGET_TAB = "extra_target_tab"
    const val EXTRA_TARGET_SUBSCREEN = "extra_target_subscreen"

    const val ACTION_TRIGGER_REMINDER = "com.example.reminder.TRIGGER_REMINDER"
    const val ACTION_MARK_TAKEN = "com.example.reminder.MARK_TAKEN"
    const val ACTION_SNOOZE = "com.example.reminder.SNOOZE"
    const val ACTION_LOG_WATER_250 = "com.example.reminder.LOG_WATER_250"

    fun inferCategory(reminderId: Int, medId: Int, categoryName: String? = null): ReminderCategory {
        if (!categoryName.isNullOrBlank()) {
            try {
                return ReminderCategory.valueOf(categoryName)
            } catch (_: Exception) {
            }
        }
        return when {
            reminderId in 50000..50020 -> ReminderCategory.WATER
            reminderId in 20000..39999 -> ReminderCategory.STOCK_EXPIRY
            reminderId in 10000..19999 -> ReminderCategory.APPOINTMENT
            reminderId in 60000..69999 -> ReminderCategory.VACCINE
            reminderId == WEEKLY_DIGEST_NOTIFICATION_ID -> ReminderCategory.WEEKLY_DIGEST
            reminderId == EVENING_GAP_NOTIFICATION_ID -> ReminderCategory.EVENING_GAP
            reminderId == INTERACTION_GAP_NOTIFICATION_ID -> ReminderCategory.INTERACTION_GAP
            medId > 0 -> ReminderCategory.MEDICATION
            else -> ReminderCategory.MEDICATION
        }
    }

    fun isWithinQuietHours(hour: Int, startHour: Int, endHour: Int): Boolean {
        val h = ((hour % 24) + 24) % 24
        val start = ((startHour % 24) + 24) % 24
        val end = ((endHour % 24) + 24) % 24
        if (start == end) return false
        return if (start < end) {
            h in start until end
        } else {
            h >= start || h < end
        }
    }

    fun computeNextNonQuietTimeMillis(
        nowMillis: Long,
        startHour: Int,
        endHour: Int
    ): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val currentHour = cal.get(Calendar.HOUR_OF_DAY)
        if (!isWithinQuietHours(currentHour, startHour, endHour)) {
            return nowMillis + 1000L
        }
        val end = ((endHour % 24) + 24) % 24
        cal.set(Calendar.HOUR_OF_DAY, end)
        cal.set(Calendar.MINUTE, 5)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        if (cal.timeInMillis <= nowMillis) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }

    fun isQuietHoursActiveNow(context: Context, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val snap = com.example.data.AppPreferencesRepository.getInstance(context).snapshotBlocking()
        if (!snap.quietHoursEnabled) return false
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        return isWithinQuietHours(cal.get(Calendar.HOUR_OF_DAY), snap.quietHoursStartHour, snap.quietHoursEndHour)
    }

    suspend fun isQuietHoursActiveNowAsync(context: Context, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val snap = com.example.data.AppPreferencesRepository.getInstance(context).snapshot()
        if (!snap.quietHoursEnabled) return false
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        return isWithinQuietHours(cal.get(Calendar.HOUR_OF_DAY), snap.quietHoursStartHour, snap.quietHoursEndHour)
    }

    fun nextNonQuietTriggerOrImmediate(context: Context, delayMs: Long = 1000L): Long {
        val snap = com.example.data.AppPreferencesRepository.getInstance(context).snapshotBlocking()
        val now = System.currentTimeMillis()
        if (!snap.quietHoursEnabled) return now + delayMs
        return computeNextNonQuietTimeMillis(now, snap.quietHoursStartHour, snap.quietHoursEndHour)
    }

    fun resolveNotificationDisplayId(rawReminderId: Int, category: ReminderCategory): Int {
        return when (category) {
            ReminderCategory.WATER -> WATER_NOTIFICATION_ID
            ReminderCategory.WEEKLY_DIGEST -> WEEKLY_DIGEST_NOTIFICATION_ID
            ReminderCategory.EVENING_GAP -> EVENING_GAP_NOTIFICATION_ID
            ReminderCategory.INTERACTION_GAP -> INTERACTION_GAP_NOTIFICATION_ID
            else -> rawReminderId
        }
    }

    fun maskForStealthMode(
        isStealth: Boolean,
        title: String,
        body: String
    ): Pair<String, String> {
        return if (isStealth) {
            "جوري 🌸" to "لديكِ تذكير شخصي جديد"
        } else {
            title to body
        }
    }

    fun ensureNotificationChannels(context: Context, notificationManager: NotificationManager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val criticalChannel = NotificationChannel(
                CHANNEL_CRITICAL_ID,
                "تذكيرات طبية وعاجلة (أدوية ومواعيد)",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "تنبيهات الأدوية ومواعيد الطبيبة وتطعيمات الطفل الإلزامية"
                enableVibration(true)
            }
            val dailyChannel = NotificationChannel(
                CHANNEL_DAILY_ID,
                "متابعة العافية والترطيب اليومي",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "تذكيرات شرب الماء وتنبيهات الصيدلية المنزلية والملخص الأسبوعي"
                enableVibration(false)
            }
            notificationManager.createNotificationChannel(criticalChannel)
            notificationManager.createNotificationChannel(dailyChannel)
        }
    }

    fun canScheduleExact(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun scheduleReminder(
        context: Context,
        id: Int,
        triggerTimeMillis: Long,
        title: String,
        body: String,
        recurrence: RecurrenceType,
        medicationId: Int = 0,
        category: ReminderCategory? = null,
        targetTab: Int? = null,
        targetSubScreen: String? = null
    ) {
        val resolvedCategory = category ?: inferCategory(id, medicationId)
        val resolvedTab = targetTab ?: resolvedCategory.defaultTab
        val resolvedSubScreen = targetSubScreen ?: resolvedCategory.defaultSubScreen

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_TRIGGER_REMINDER
            putExtra(EXTRA_REMINDER_ID, id)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_BODY, body)
            putExtra(EXTRA_RECURRENCE, recurrence.name)
            putExtra(EXTRA_MED_ID, medicationId)
            putExtra(EXTRA_TRIGGER_TIME, triggerTimeMillis)
            putExtra(EXTRA_CATEGORY, resolvedCategory.name)
            putExtra(EXTRA_TARGET_TAB, resolvedTab)
            if (resolvedSubScreen != null) {
                putExtra(EXTRA_TARGET_SUBSCREEN, resolvedSubScreen)
            }
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            if (canScheduleExact(context)) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerTimeMillis,
                    pendingIntent
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerTimeMillis,
                    pendingIntent
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to schedule alarm", e)
        }
    }

    fun cancelReminder(context: Context, id: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_TRIGGER_REMINDER
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(id)
        refreshOrDismissGroupSummary(context, nm)
    }

    fun cancelWaterNotification(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(WATER_NOTIFICATION_ID)
        refreshOrDismissGroupSummary(context, nm)
    }

    fun dismissDisplayedMedicationNotifications(context: Context, medId: Int) {
        if (medId <= 0) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(medId)
        nm.cancel(medId * 100 + 99)
        for (i in 0 until 15) {
            nm.cancel(medId * 100 + i)
        }
        refreshOrDismissGroupSummary(context, nm)
    }

    fun clearAllDrawerNotifications(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            nm.activeNotifications
                .filter { it.id != STEP_SERVICE_NOTIFICATION_ID }
                .forEach { nm.cancel(it.id) }
        }
        nm.cancel(WATER_NOTIFICATION_ID)
        nm.cancel(WEEKLY_DIGEST_NOTIFICATION_ID)
        nm.cancel(EVENING_GAP_NOTIFICATION_ID)
        nm.cancel(INTERACTION_GAP_NOTIFICATION_ID)
        nm.cancel(SUMMARY_NOTIFICATION_ID)
    }

    fun refreshOrDismissGroupSummary(
        context: Context,
        notificationManager: NotificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
        try {
            val activeChildren = notificationManager.activeNotifications.filter { sbn ->
                sbn.id != SUMMARY_NOTIFICATION_ID &&
                    sbn.id != STEP_SERVICE_NOTIFICATION_ID &&
                    sbn.notification.group == GROUP_KEY_HEALTH
            }
            if (activeChildren.size < 2) {
                notificationManager.cancel(SUMMARY_NOTIFICATION_ID)
                return
            }

            ensureNotificationChannels(context, notificationManager)
            val isStealth = com.example.data.AppPreferencesRepository.getInstance(context).snapshotBlocking().stealthModeFallback

            val inboxStyle = NotificationCompat.InboxStyle()
            if (isStealth) {
                inboxStyle.setBigContentTitle("جوري 🌸 (${activeChildren.size} تنبيهات)")
                inboxStyle.addLine("لديكِ ${activeChildren.size} تذكيرات شخصية بانتظاركِ")
            } else {
                inboxStyle.setBigContentTitle("تذكيرات جوري اليومية (${activeChildren.size})")
                activeChildren.take(5).forEach { sbn ->
                    val titleText = sbn.notification.extras
                        ?.getCharSequence(NotificationCompat.EXTRA_TITLE)
                        ?.toString()
                        ?: "تذكير صحي"
                    inboxStyle.addLine(titleText)
                }
            }

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_TARGET_TAB, 0)
            }
            val openPending = PendingIntent.getActivity(
                context,
                SUMMARY_NOTIFICATION_ID,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val summaryTitle = if (isStealth) "جوري 🌸" else "لديكِ ${activeChildren.size} تذكيرات من جوري"
            val summaryBody = if (isStealth) "اضغطي للعرض بأمان" else "اضغطي لعرض ومتابعة تذكيراتكِ اليومية"

            val summaryBuilder = NotificationCompat.Builder(context, CHANNEL_DAILY_ID)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(summaryTitle)
                .setContentText(summaryBody)
                .setStyle(inboxStyle)
                .setGroup(GROUP_KEY_HEALTH)
                .setGroupSummary(true)
                .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)
                .setOnlyAlertOnce(true)
                .setAutoCancel(true)
                .setContentIntent(openPending)

            notificationManager.notify(SUMMARY_NOTIFICATION_ID, summaryBuilder.build())
        } catch (e: Exception) {
            Log.w(TAG, "Unable to refresh notification group summary", e)
        }
    }

    fun scheduleMedicationReminders(context: Context, med: MedicationLog) {
        SmartMedicationScheduler.schedule(context, med)
    }

    fun cancelMedicationReminders(context: Context, medId: Int, timesPerDay: Int = 10) {
        cancelReminder(context, medId)
        cancelReminder(context, 20000 + medId)
        cancelReminder(context, 30000 + medId)
        cancelReminder(context, medId * 100 + 99)
        val maxCount = max(10, timesPerDay)
        for (i in 0 until maxCount + 2) {
            cancelReminder(context, medId * 100 + i)
        }
    }

    fun scheduleAppointmentReminder(context: Context, appt: Appointment) {
        val now = System.currentTimeMillis()
        if (appt.completed || appt.dateTime <= now) return

        val docName = appt.doctorName?.let { "مع د. $it" } ?: ""

        scheduleReminder(
            context = context,
            id = 10000 + appt.id * 10,
            triggerTimeMillis = appt.dateTime,
            title = "حان موعد زيارة الطبيبة الآن 🏥: ${appt.title}",
            body = "تمنياتنا لكِ بكشف مريح ومطمئن $docName 🌸",
            recurrence = RecurrenceType.NONE,
            category = ReminderCategory.APPOINTMENT,
            targetTab = 4,
            targetSubScreen = "appointments"
        )

        val twoHoursBefore = appt.dateTime - (2 * 3600 * 1000L)
        if (twoHoursBefore > now) {
            scheduleReminder(
                context = context,
                id = 10000 + appt.id * 10 + 1,
                triggerTimeMillis = twoHoursBefore,
                title = "تذكير: موعد الطبيبة بعد ساعتين ⏰",
                body = "تجهزي لزيارة ${appt.title} $docName، ولا تنسي ملفك الطبي وفحوصاتك السابقة 💕",
                recurrence = RecurrenceType.NONE,
                category = ReminderCategory.APPOINTMENT,
                targetTab = 4,
                targetSubScreen = "appointments"
            )
        }

        val oneDayBefore = appt.dateTime - (24 * 3600 * 1000L)
        if (oneDayBefore > now) {
            scheduleReminder(
                context = context,
                id = 10000 + appt.id * 10 + 2,
                triggerTimeMillis = oneDayBefore,
                title = "تذكير غداً: موعد كشف الطبيبة 🌸🗓️",
                body = "لديكِ غداً موعد: ${appt.title} $docName. جهزي أسئلتكِ واستمتعي برؤية طفلكِ غداً ✨",
                recurrence = RecurrenceType.NONE,
                category = ReminderCategory.APPOINTMENT,
                targetTab = 4,
                targetSubScreen = "appointments"
            )
        }
    }

    fun cancelAppointmentReminder(context: Context, apptId: Int) {
        cancelReminder(context, 10000 + apptId)
        cancelReminder(context, 10000 + apptId * 10)
        cancelReminder(context, 10000 + apptId * 10 + 1)
        cancelReminder(context, 10000 + apptId * 10 + 2)
    }

    fun scheduleInteractionGapReminder(
        context: Context,
        gapMinutes: Int,
        title: String,
        body: String
    ) {
        val safeMinutes = gapMinutes.coerceIn(30, 360)
        val desiredTrigger = System.currentTimeMillis() + (safeMinutes * 60_000L)
        val snap = com.example.data.AppPreferencesRepository.getInstance(context).snapshotBlocking()
        val cal = Calendar.getInstance().apply { timeInMillis = desiredTrigger }
        val finalTrigger = if (snap.quietHoursEnabled && isWithinQuietHours(
                cal.get(Calendar.HOUR_OF_DAY),
                snap.quietHoursStartHour,
                snap.quietHoursEndHour
            )
        ) {
            computeNextNonQuietTimeMillis(desiredTrigger, snap.quietHoursStartHour, snap.quietHoursEndHour)
        } else {
            desiredTrigger
        }
        scheduleReminder(
            context = context,
            id = INTERACTION_GAP_NOTIFICATION_ID,
            triggerTimeMillis = finalTrigger,
            title = title,
            body = body,
            recurrence = RecurrenceType.NONE,
            category = ReminderCategory.INTERACTION_GAP,
            targetTab = 3
        )
    }

    // 💧 جدول تذكيرات شرب الماء الذكية النهارية (بين 8:00 صباحاً و 10:00 مساءً كل ساعتين)
    fun scheduleDaytimeWaterReminders(context: Context, isEnabled: Boolean) {
        val waterHours = listOf(8, 10, 12, 14, 16, 18, 20, 22)
        if (!isEnabled) {
            cancelWaterNotification(context)
            cancelReminder(context, HYDRATION_BOOST_NOTIFICATION_ID)
        }
        waterHours.forEachIndexed { index, hour ->
            val reminderId = 50000 + index
            if (!isEnabled) {
                cancelReminder(context, reminderId)
            } else {
                val cal = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, hour)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                    if (timeInMillis <= System.currentTimeMillis()) {
                        add(Calendar.DAY_OF_YEAR, 1)
                    }
                }
                scheduleReminder(
                    context = context,
                    id = reminderId,
                    triggerTimeMillis = cal.timeInMillis,
                    title = "حان وقت شرب كوب ماء 💧🥛",
                    body = "رطبي جسمكِ وحافظي على حيوية بشرتكِ وصحة طفلكِ 🌸",
                    recurrence = RecurrenceType.DAILY,
                    category = ReminderCategory.WATER,
                    targetTab = 2
                )
            }
        }
    }

    // 💉 جدولة تنبيهات دفتر التطعيمات المصري (قبل الموعد بـ 3 أيام + يوم التطعيم الساعة 9 صباحاً)
    fun scheduleBabyVaccinationReminders(
        context: Context,
        baby: BabyProfileEntity,
        records: List<BabyVaccinationRecord>
    ) {
        val schedule = BabyCareEngine.computeScheduleForBaby(baby.birthDateMillis, records)
        val now = System.currentTimeMillis()
        schedule.forEachIndexed { index, item ->
            val baseId = 60000 + (baby.id.coerceAtLeast(1) * 100) + index * 2
            if (!item.def.isCompulsory || item.status == VaccineStatus.TAKEN || item.record?.reminderEnabled == false) {
                cancelReminder(context, baseId)
                cancelReminder(context, baseId + 1)
            } else {
                val threeDaysBefore = Calendar.getInstance().apply {
                    timeInMillis = item.dueDateMillis
                    add(Calendar.DAY_OF_YEAR, -3)
                    set(Calendar.HOUR_OF_DAY, 10)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                }.timeInMillis
                if (threeDaysBefore > now) {
                    scheduleReminder(
                        context = context,
                        id = baseId,
                        triggerTimeMillis = threeDaysBefore,
                        title = "تذكير تطعيم ${baby.name} بعد 3 أيام 💉",
                        body = "اقترب موعد ${item.def.titleAr} (${item.def.stageGroupAr}). جهزي كارت التطعيمات!",
                        recurrence = RecurrenceType.NONE,
                        category = ReminderCategory.VACCINE,
                        targetTab = 5
                    )
                }

                val dayOfVaccine = Calendar.getInstance().apply {
                    timeInMillis = item.dueDateMillis
                    set(Calendar.HOUR_OF_DAY, 9)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                }.timeInMillis
                if (dayOfVaccine > now) {
                    scheduleReminder(
                        context = context,
                        id = baseId + 1,
                        triggerTimeMillis = dayOfVaccine,
                        title = "اليوم موعد تطعيم ${baby.name} 👶💉",
                        body = "موعد ${item.def.titleAr} (${item.def.routeAr}) اليوم في الوحدة الصحية.",
                        recurrence = RecurrenceType.NONE,
                        category = ReminderCategory.VACCINE,
                        targetTab = 5
                    )
                }
            }
        }
    }

    fun cancelBabyVaccinationReminders(context: Context, babyId: Int) {
        for (index in 0 until 40) {
            val baseId = 60000 + (babyId.coerceAtLeast(1) * 100) + index * 2
            cancelReminder(context, baseId)
            cancelReminder(context, baseId + 1)
        }
    }

    fun rescheduleAllReminders(context: Context) {
        val db = AppDatabase.getDatabase(context.applicationContext)
        val dao = db.womanCompanionDao()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val activeMeds = dao.getActiveMedicationsFlow().firstOrNull() ?: emptyList()
                activeMeds.forEach { med ->
                    scheduleMedicationReminders(context, med)
                }

                val appointments = dao.getAllAppointmentsFlow().firstOrNull() ?: emptyList()
                val now = System.currentTimeMillis()
                appointments.filter { !it.completed && it.dateTime > now }.forEach { appt ->
                    scheduleAppointmentReminder(context, appt)
                }

                val babies = dao.getAllBabyProfilesFlow().firstOrNull() ?: emptyList()
                val allVax = dao.getAllBabyVaccinationsFlow().firstOrNull() ?: emptyList()
                babies.forEach { baby ->
                    scheduleBabyVaccinationReminders(context, baby, allVax.filter { it.babyId == baby.id })
                }

                val waterEnabled = com.example.data.AppPreferencesRepository.getInstance(context)
                    .snapshot()
                    .isWaterReminderEnabled
                if (waterEnabled) {
                    scheduleDaytimeWaterReminders(context, true)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error rescheduling reminders", e)
            }
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {

    private fun getStartOfDayMillis(timestamp: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance(TimeZone.getDefault()).apply {
            timeInMillis = timestamp
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val reminderId = intent.getIntExtra(ReminderScheduler.EXTRA_REMINDER_ID, 0)
        val title = intent.getStringExtra(ReminderScheduler.EXTRA_TITLE) ?: "تذكير صحي"
        val body = intent.getStringExtra(ReminderScheduler.EXTRA_BODY) ?: ""
        val medId = intent.getIntExtra(ReminderScheduler.EXTRA_MED_ID, 0)
        val recurrenceStr = intent.getStringExtra(ReminderScheduler.EXTRA_RECURRENCE) ?: RecurrenceType.NONE.name
        val categoryName = intent.getStringExtra(ReminderScheduler.EXTRA_CATEGORY)
        val category = ReminderScheduler.inferCategory(reminderId, medId, categoryName)
        val targetTab = intent.getIntExtra(ReminderScheduler.EXTRA_TARGET_TAB, category.defaultTab)
        val targetSubScreen = intent.getStringExtra(ReminderScheduler.EXTRA_TARGET_SUBSCREEN)
            ?: category.defaultSubScreen

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ReminderScheduler.ensureNotificationChannels(context, notificationManager)

        when (action) {
            ReminderScheduler.ACTION_TRIGGER_REMINDER -> {
                if (recurrenceStr == RecurrenceType.DAILY.name || recurrenceStr == RecurrenceType.TIMES_PER_DAY.name) {
                    val nowMs = System.currentTimeMillis()
                    val prevTrigger = intent.getLongExtra(ReminderScheduler.EXTRA_TRIGGER_TIME, nowMs)
                    val nextCal = Calendar.getInstance().apply {
                        timeInMillis = if (prevTrigger > 0) prevTrigger else nowMs
                        add(Calendar.DAY_OF_YEAR, 1)
                        while (timeInMillis <= nowMs) {
                            add(Calendar.DAY_OF_YEAR, 1)
                        }
                    }
                    val recurrenceEnum = try { RecurrenceType.valueOf(recurrenceStr) } catch (_: Exception) { RecurrenceType.DAILY }

                    ReminderScheduler.scheduleReminder(
                        context = context,
                        id = reminderId,
                        triggerTimeMillis = nextCal.timeInMillis,
                        title = title,
                        body = body,
                        recurrence = recurrenceEnum,
                        medicationId = medId,
                        category = category,
                        targetTab = targetTab,
                        targetSubScreen = targetSubScreen
                    )
                }

                val pendingResult = goAsync()
                val appContext = context.applicationContext
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        // Quiet hours check for non-critical categories (read non-blocking from SSOT)
                        if (!category.isCritical && ReminderScheduler.isQuietHoursActiveNowAsync(appContext)) {
                            return@launch
                        }

                        val db = AppDatabase.getDatabase(appContext)
                        val dao = db.womanCompanionDao()
                        val lockSettings = dao.getAppLockSettings()
                        val prefsSnapshot = com.example.data.AppPreferencesRepository.getInstance(appContext).snapshot()
                        val isStealth = lockSettings?.isStealthModeEnabled
                            ?: prefsSnapshot.stealthModeFallback

                        var finalBody = body
                        if (category == ReminderCategory.WATER) {
                            val todayStart = getStartOfDayMillis()
                            val todayWaterMl = dao.getWaterLogForDate(todayStart)?.amountMl ?: 0
                            val isPregnant = dao.getPregnancy()?.isPregnant == true
                            val extraWater = prefsSnapshot.weatherExtraWaterMl
                            val targetMl = WomanCompanionCalculators.getWaterTarget(isPregnant, extraWater)
                            if (todayWaterMl >= targetMl) {
                                ReminderScheduler.cancelWaterNotification(appContext)
                                return@launch
                            }
                            finalBody = "شربتِ حتى الآن $todayWaterMl / $targetMl مل • $body"
                        }

                        showNotification(
                            context = appContext,
                            notificationManager = notificationManager,
                            rawId = reminderId,
                            title = title,
                            body = finalBody,
                            medId = medId,
                            category = category,
                            targetTab = targetTab,
                            targetSubScreen = targetSubScreen,
                            isStealth = isStealth
                        )
                    } catch (e: Exception) {
                        Log.e("ReminderReceiver", "Error evaluating notification context", e)
                        val isStealth = com.example.data.AppPreferencesRepository.getInstance(appContext)
                            .snapshotBlocking()
                            .stealthModeFallback
                        showNotification(
                            context = appContext,
                            notificationManager = notificationManager,
                            rawId = reminderId,
                            title = title,
                            body = body,
                            medId = medId,
                            category = category,
                            targetTab = targetTab,
                            targetSubScreen = targetSubScreen,
                            isStealth = isStealth
                        )
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            ReminderScheduler.ACTION_MARK_TAKEN -> {
                val displayId = ReminderScheduler.resolveNotificationDisplayId(reminderId, category)
                notificationManager.cancel(displayId)
                ReminderScheduler.refreshOrDismissGroupSummary(context, notificationManager)
                if (medId > 0) {
                    val pendingResult = goAsync()
                    val appContext = context.applicationContext
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            val db = AppDatabase.getDatabase(appContext)
                            val dao = db.womanCompanionDao()
                            dao.decrementMedicationQuantity(medId)
                            dao.insertMedicationAdherenceLog(
                                MedicationAdherenceLog(
                                    medicationId = medId,
                                    scheduledTime = System.currentTimeMillis(),
                                    actualTime = System.currentTimeMillis(),
                                    status = "TAKEN"
                                )
                            )
                            WomanCompanionAppWidget.updateAllWidgets(appContext)
                        } catch (e: Exception) {
                            Log.e("ReminderReceiver", "Error recording adherence or decrementing quantity", e)
                        } finally {
                            pendingResult.finish()
                        }
                    }
                }
            }

            ReminderScheduler.ACTION_LOG_WATER_250 -> {
                notificationManager.cancel(ReminderScheduler.WATER_NOTIFICATION_ID)
                ReminderScheduler.refreshOrDismissGroupSummary(context, notificationManager)
                val pendingResult = goAsync()
                val appContext = context.applicationContext
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val db = AppDatabase.getDatabase(appContext)
                        val dao = db.womanCompanionDao()
                        val todayStart = getStartOfDayMillis()
                        val existing = dao.getWaterLogForDate(todayStart)
                        if (existing != null) {
                            dao.insertWaterLog(existing.copy(amountMl = existing.amountMl + 250))
                        } else {
                            dao.insertWaterLog(WaterLog(date = todayStart, amountMl = 250))
                        }
                        WomanCompanionAppWidget.updateAllWidgets(appContext)
                    } catch (e: Exception) {
                        Log.e("ReminderReceiver", "Error logging quick water intake", e)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            ReminderScheduler.ACTION_SNOOZE -> {
                val displayId = ReminderScheduler.resolveNotificationDisplayId(reminderId, category)
                notificationManager.cancel(displayId)
                ReminderScheduler.refreshOrDismissGroupSummary(context, notificationManager)
                val snoozeTime = System.currentTimeMillis() + (15 * 60 * 1000L)
                ReminderScheduler.scheduleReminder(
                    context = context,
                    id = reminderId,
                    triggerTimeMillis = snoozeTime,
                    title = title,
                    body = body,
                    recurrence = RecurrenceType.NONE,
                    medicationId = medId,
                    category = category,
                    targetTab = targetTab,
                    targetSubScreen = targetSubScreen
                )
            }
        }
    }

    private fun showNotification(
        context: Context,
        notificationManager: NotificationManager,
        rawId: Int,
        title: String,
        body: String,
        medId: Int,
        category: ReminderCategory,
        targetTab: Int,
        targetSubScreen: String?,
        isStealth: Boolean
    ) {
        val displayId = ReminderScheduler.resolveNotificationDisplayId(rawId, category)
        val channelId = if (category.isCritical) {
            ReminderScheduler.CHANNEL_CRITICAL_ID
        } else {
            ReminderScheduler.CHANNEL_DAILY_ID
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(ReminderScheduler.EXTRA_TARGET_TAB, targetTab)
            if (targetSubScreen != null) {
                putExtra(ReminderScheduler.EXTRA_TARGET_SUBSCREEN, targetSubScreen)
            }
        }
        val openPendingIntent = PendingIntent.getActivity(
            context,
            displayId * 10,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(
                if (category.isCritical) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT
            )
            .setContentIntent(openPendingIntent)
            .setAutoCancel(true)
            .setOnlyAlertOnce(category == ReminderCategory.WATER || category == ReminderCategory.STOCK_EXPIRY)
            .setGroup(ReminderScheduler.GROUP_KEY_HEALTH)
            .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)
            .setTimeoutAfter(category.timeoutMillis)

        if (isStealth) {
            val (publicTitle, publicBody) = ReminderScheduler.maskForStealthMode(true, title, body)
            val publicVersion = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(publicTitle)
                .setContentText(publicBody)
                .build()
            builder
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(publicVersion)
        }

        val isMedicationDoseReminder = category == ReminderCategory.MEDICATION && medId > 0
        if (isMedicationDoseReminder) {
            val takenIntent = Intent(context, ReminderReceiver::class.java).apply {
                action = ReminderScheduler.ACTION_MARK_TAKEN
                putExtra(ReminderScheduler.EXTRA_REMINDER_ID, displayId)
                putExtra(ReminderScheduler.EXTRA_MED_ID, medId)
                putExtra(ReminderScheduler.EXTRA_CATEGORY, category.name)
            }
            val takenPendingIntent = PendingIntent.getBroadcast(
                context,
                displayId * 10 + 1,
                takenIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "✅ تم الأخذ", takenPendingIntent)
        }

        if (category == ReminderCategory.WATER) {
            val logWaterIntent = Intent(context, ReminderReceiver::class.java).apply {
                action = ReminderScheduler.ACTION_LOG_WATER_250
                putExtra(ReminderScheduler.EXTRA_REMINDER_ID, displayId)
                putExtra(ReminderScheduler.EXTRA_CATEGORY, category.name)
            }
            val logWaterPending = PendingIntent.getBroadcast(
                context,
                displayId * 10 + 3,
                logWaterIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "💧 شربت كوب (+250 مل)", logWaterPending)
        }

        if (isMedicationDoseReminder || category == ReminderCategory.WATER) {
            val snoozeIntent = Intent(context, ReminderReceiver::class.java).apply {
                action = ReminderScheduler.ACTION_SNOOZE
                putExtra(ReminderScheduler.EXTRA_REMINDER_ID, rawId)
                putExtra(ReminderScheduler.EXTRA_TITLE, title)
                putExtra(ReminderScheduler.EXTRA_BODY, body)
                putExtra(ReminderScheduler.EXTRA_MED_ID, medId)
                putExtra(ReminderScheduler.EXTRA_CATEGORY, category.name)
                putExtra(ReminderScheduler.EXTRA_TARGET_TAB, targetTab)
                if (targetSubScreen != null) {
                    putExtra(ReminderScheduler.EXTRA_TARGET_SUBSCREEN, targetSubScreen)
                }
            }
            val snoozePendingIntent = PendingIntent.getBroadcast(
                context,
                displayId * 10 + 2,
                snoozeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "⏰ غفوة 15 دقيقة", snoozePendingIntent)
        }

        notificationManager.notify(displayId, builder.build())
        ReminderScheduler.refreshOrDismissGroupSummary(context, notificationManager)
    }
}
