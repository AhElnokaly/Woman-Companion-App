package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import android.widget.Toast
import com.example.MainActivity
import com.example.R
import com.example.data.AppDatabase
import com.example.data.AppPreferencesRepository
import com.example.data.FoodMedInteractionEngine
import com.example.data.MedicationAdherenceLog
import com.example.data.SymptomLog
import com.example.data.WaterLog
import com.example.reminder.ReminderScheduler
import com.example.util.AppLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class WomanCompanionAppWidget : AppWidgetProvider() {

    companion object {
        const val ACTION_QUICK_ADD_WATER = "com.example.widget.ACTION_QUICK_ADD_WATER"
        const val ACTION_UNDO_WATER = "com.example.widget.ACTION_UNDO_WATER"
        const val ACTION_MARK_MED_TAKEN = "com.example.widget.ACTION_MARK_MED_TAKEN"
        const val ACTION_QUICK_LOG_SYMPTOM = "com.example.widget.ACTION_QUICK_LOG_SYMPTOM"
        const val ACTION_UPDATE_WIDGETS = "com.example.widget.ACTION_UPDATE_WIDGETS"
        const val EXTRA_TRIGGER_VOICE_COMMAND = "com.example.widget.EXTRA_TRIGGER_VOICE_COMMAND"
        const val EXTRA_MEDICATION_ID = "com.example.widget.EXTRA_MEDICATION_ID"
        const val EXTRA_SCHEDULED_TIME = "com.example.widget.EXTRA_SCHEDULED_TIME"
        const val EXTRA_SYMPTOM_NAME = "com.example.widget.EXTRA_SYMPTOM_NAME"
        private const val TAG = "WomanCompanionWidget"

        fun updateAllWidgets(context: Context) {
            val appWidgetManager = AppWidgetManager.getInstance(context)

            val mainComponent = ComponentName(context, WomanCompanionAppWidget::class.java)
            val mainIds = appWidgetManager.getAppWidgetIds(mainComponent)
            if (mainIds.isNotEmpty()) {
                val intent = Intent(context, WomanCompanionAppWidget::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, mainIds)
                }
                context.sendBroadcast(intent)
            }

            val pillComponent = ComponentName(context, JouriPillAppWidget::class.java)
            val pillIds = appWidgetManager.getAppWidgetIds(pillComponent)
            if (pillIds.isNotEmpty()) {
                val pillIntent = Intent(context, JouriPillAppWidget::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, pillIds)
                }
                context.sendBroadcast(pillIntent)
            }
        }

        internal suspend fun loadSnapshot(
            context: Context,
            showBabyNickname: Boolean = true,
            nowMillis: Long = System.currentTimeMillis()
        ): WidgetSnapshot {
            val prefsSnapshot = AppPreferencesRepository.getInstance(context).snapshot()
            val db = AppDatabase.getDatabase(context.applicationContext)
            val dao = db.womanCompanionDao()

            val pregnancy = dao.getPregnancy()
            val periodLogs = dao.getAllPeriodLogs()
            val activeMeds = dao.getActiveMedicationsFlow().firstOrNull().orEmpty()
            val adherenceLogs = dao.getAllMedicationAdherenceLogsFlow().firstOrNull().orEmpty()
            val waterLogs = dao.getAllWaterLogsFlow().firstOrNull().orEmpty()
            val stepLogs = dao.getAllStepLogsFlow().firstOrNull().orEmpty()
            val sleepLogs = dao.getAllSleepLogsFlow().firstOrNull().orEmpty()
            val symptomLogs = dao.getAllSymptomLogsFlow().firstOrNull().orEmpty()
            val bpLogs = dao.getAllBloodPressureLogsFlow().firstOrNull().orEmpty()
            val nutritionLogs = dao.getAllNutritionLogsFlow().firstOrNull().orEmpty()
            val appointments = dao.getAllAppointmentsFlow().firstOrNull().orEmpty()
            val fetalGrowthLogs = dao.getAllFetalGrowthLogsFlow().firstOrNull().orEmpty()
            val settings = dao.getAppLockSettings()

            return WidgetDataResolver.resolve(
                pregnancy = pregnancy,
                periodLogs = periodLogs,
                activeMedications = activeMeds,
                adherenceLogs = adherenceLogs,
                waterLogs = waterLogs,
                stepLogs = stepLogs,
                sleepLogs = sleepLogs,
                symptomLogs = symptomLogs,
                bpLogs = bpLogs,
                nutritionLogs = nutritionLogs,
                appointments = appointments,
                fetalGrowthLogs = fetalGrowthLogs,
                baseDailyStepTarget = settings?.dailyStepTarget ?: 6000,
                weatherExtraWaterMl = prefsSnapshot.weatherExtraWaterMl,
                showBabyNickname = showBabyNickname,
                nowMillis = nowMillis
            )
        }

        internal fun createDeepLinkPendingIntent(
            context: Context,
            requestCode: Int,
            targetTab: Int,
            targetSubScreen: String? = null
        ): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(ReminderScheduler.EXTRA_TARGET_TAB, targetTab)
                if (!targetSubScreen.isNullOrBlank()) {
                    putExtra(ReminderScheduler.EXTRA_TARGET_SUBSCREEN, targetSubScreen)
                }
            }
            return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        internal fun createVoicePendingIntent(context: Context, requestCode: Int): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_TRIGGER_VOICE_COMMAND, true)
            }
            return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        internal fun createActionBroadcastPendingIntent(
            context: Context,
            requestCode: Int,
            action: String,
            extras: Bundle? = null
        ): PendingIntent {
            val intent = Intent(context, WomanCompanionAppWidget::class.java).apply {
                this.action = action
                if (extras != null) putExtras(extras)
            }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        internal fun bindCompactViews(
            context: Context,
            appWidgetId: Int,
            snapshot: WidgetSnapshot,
            opacityPercent: Int
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.app_widget_compact)
            applyBackdropOpacity(views, opacityPercent)

            val baseReq = (appWidgetId.coerceAtLeast(1) * 20)
            views.setOnClickPendingIntent(R.id.widget_root, createDeepLinkPendingIntent(context, baseReq + 1, 0))
            views.setOnClickPendingIntent(R.id.card_water, createDeepLinkPendingIntent(context, baseReq + 2, 2))
            views.setOnClickPendingIntent(R.id.btn_quick_water, createActionBroadcastPendingIntent(context, baseReq + 3, ACTION_QUICK_ADD_WATER))
            views.setOnClickPendingIntent(R.id.btn_quick_voice, createVoicePendingIntent(context, baseReq + 4))

            views.setTextViewText(R.id.widget_status_title, "${snapshot.statusBadgeEmoji} ${snapshot.statusCompactLabel}")
            views.setTextViewText(R.id.widget_status_sub, snapshot.jouriVoiceMessage)
            views.setTextViewText(R.id.widget_water_amount, "💧 ${snapshot.todayWaterMl}/${snapshot.waterTargetMl}")
            views.setProgressBar(R.id.widget_water_progress, 100, snapshot.waterProgressPercent, false)
            return views
        }

        internal fun bindPillViews(
            context: Context,
            appWidgetId: Int,
            snapshot: WidgetSnapshot,
            opacityPercent: Int
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.app_widget_pill)
            applyBackdropOpacity(views, opacityPercent)

            val baseReq = (appWidgetId.coerceAtLeast(1) * 20) + 1000
            views.setOnClickPendingIntent(R.id.widget_root, createDeepLinkPendingIntent(context, baseReq + 1, 0))
            views.setOnClickPendingIntent(R.id.card_status, createDeepLinkPendingIntent(context, baseReq + 2, 1))
            views.setOnClickPendingIntent(R.id.btn_quick_water, createActionBroadcastPendingIntent(context, baseReq + 3, ACTION_QUICK_ADD_WATER))
            views.setOnClickPendingIntent(R.id.btn_quick_voice, createVoicePendingIntent(context, baseReq + 4))

            val statusLabel = "${snapshot.statusBadgeEmoji} ${snapshot.statusCompactLabel}"
            views.setTextViewText(R.id.widget_status_title, statusLabel)
            views.setTextViewText(
                R.id.widget_water_amount,
                "💧 ${snapshot.todayWaterMl} / ${snapshot.waterTargetMl} مل (${snapshot.waterProgressPercent}%)"
            )
            views.setProgressBar(R.id.widget_water_progress, 100, snapshot.waterProgressPercent, false)
            return views
        }

        internal fun bindFullViews(
            context: Context,
            appWidgetId: Int,
            snapshot: WidgetSnapshot,
            config: WidgetConfig,
            minHeightDp: Int
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.app_widget_woman_companion)
            applyBackdropOpacity(views, config.opacityPercent)

            val baseReq = appWidgetId.coerceAtLeast(1) * 20
            // Deep-links
            views.setOnClickPendingIntent(R.id.widget_root, createDeepLinkPendingIntent(context, baseReq + 1, 0))
            views.setOnClickPendingIntent(R.id.btn_open_app, createDeepLinkPendingIntent(context, baseReq + 2, 0))
            views.setOnClickPendingIntent(R.id.card_status, createDeepLinkPendingIntent(context, baseReq + 3, 1))
            views.setOnClickPendingIntent(R.id.card_water, createDeepLinkPendingIntent(context, baseReq + 4, 2))
            views.setOnClickPendingIntent(R.id.card_medication, createDeepLinkPendingIntent(context, baseReq + 5, 3))
            views.setOnClickPendingIntent(
                R.id.widget_context_strip,
                createDeepLinkPendingIntent(
                    context,
                    baseReq + 6,
                    snapshot.contextHighlight.targetTab,
                    snapshot.contextHighlight.targetSubScreen
                )
            )

            // Action bar
            views.setOnClickPendingIntent(R.id.btn_quick_water, createActionBroadcastPendingIntent(context, baseReq + 7, ACTION_QUICK_ADD_WATER))
            views.setOnClickPendingIntent(R.id.btn_undo_water, createActionBroadcastPendingIntent(context, baseReq + 8, ACTION_UNDO_WATER))
            views.setOnClickPendingIntent(R.id.btn_quick_voice, createVoicePendingIntent(context, baseReq + 9))

            // Quick mood/symptom chips
            views.setOnClickPendingIntent(
                R.id.btn_mood_fatigue,
                createActionBroadcastPendingIntent(
                    context, baseReq + 10, ACTION_QUICK_LOG_SYMPTOM,
                    Bundle().apply { putString(EXTRA_SYMPTOM_NAME, "تعب وإرهاق") }
                )
            )
            views.setOnClickPendingIntent(
                R.id.btn_mood_nausea,
                createActionBroadcastPendingIntent(
                    context, baseReq + 11, ACTION_QUICK_LOG_SYMPTOM,
                    Bundle().apply { putString(EXTRA_SYMPTOM_NAME, "غثيان") }
                )
            )
            views.setOnClickPendingIntent(
                R.id.btn_mood_headache,
                createActionBroadcastPendingIntent(
                    context, baseReq + 12, ACTION_QUICK_LOG_SYMPTOM,
                    Bundle().apply { putString(EXTRA_SYMPTOM_NAME, "صداع") }
                )
            )

            // Header
            views.setTextViewText(R.id.widget_date, snapshot.dateLabel)
            val modeTitle = when (config.mode) {
                WidgetDisplayMode.SMART -> "🌸 جوري • رفيقتكِ"
                WidgetDisplayMode.WATER_ONLY -> "💧 جوري • الترطيب والنشاط"
                WidgetDisplayMode.MEDS_ONLY -> "💊 جوري • الأدوية والجرعات"
            }
            views.setTextViewText(R.id.widget_title, modeTitle)

            // Status card (hidden in WATER_ONLY/MEDS_ONLY to maximize focus)
            val showStatusCard = config.mode == WidgetDisplayMode.SMART
            views.setViewVisibility(R.id.card_status, if (showStatusCard) View.VISIBLE else View.GONE)
            views.setTextViewText(R.id.widget_status_title, snapshot.statusTitle)
            views.setTextViewText(R.id.widget_status_sub, snapshot.statusSubtitle)
            if (snapshot.showStatusProgress) {
                views.setViewVisibility(R.id.widget_status_progress, View.VISIBLE)
                views.setProgressBar(R.id.widget_status_progress, 100, snapshot.statusProgressPercent, false)
            } else {
                views.setViewVisibility(R.id.widget_status_progress, View.GONE)
            }

            // Jouri warm personal voice message bubble
            val showContext = config.mode == WidgetDisplayMode.SMART && snapshot.jouriVoiceMessage.isNotBlank()
            views.setViewVisibility(R.id.widget_context_strip, if (showContext) View.VISIBLE else View.GONE)
            views.setTextViewText(R.id.widget_context_strip, snapshot.jouriVoiceMessage)
            views.setOnClickPendingIntent(
                R.id.widget_context_strip,
                createDeepLinkPendingIntent(
                    context,
                    baseReq + 6,
                    snapshot.contextHighlight.targetTab,
                    snapshot.contextHighlight.targetSubScreen
                )
            )

            // Visibility by mode
            views.setViewVisibility(R.id.card_medication, if (config.mode == WidgetDisplayMode.WATER_ONLY) View.GONE else View.VISIBLE)
            views.setViewVisibility(R.id.card_water, if (config.mode == WidgetDisplayMode.MEDS_ONLY) View.GONE else View.VISIBLE)

            // Medication binding
            val nextMed = snapshot.nextMedication
            if (snapshot.totalScheduledMedsToday > 0) {
                views.setTextViewText(R.id.widget_med_progress, "${snapshot.completedMedsToday}/${snapshot.totalScheduledMedsToday}")
            } else {
                views.setTextViewText(R.id.widget_med_progress, "")
            }

            if (nextMed != null) {
                views.setTextViewText(R.id.widget_next_med, nextMed.name)
                val timeLine = "${nextMed.timeLabel} • ${nextMed.countdownLabel}"
                views.setTextViewText(R.id.widget_next_med_time, timeLine)
                if (nextMed.isPendingToday) {
                    views.setViewVisibility(R.id.btn_med_done, View.VISIBLE)
                    views.setOnClickPendingIntent(
                        R.id.btn_med_done,
                        createActionBroadcastPendingIntent(
                            context,
                            baseReq + 13,
                            ACTION_MARK_MED_TAKEN,
                            Bundle().apply {
                                putInt(EXTRA_MEDICATION_ID, nextMed.medicationId)
                                putLong(EXTRA_SCHEDULED_TIME, nextMed.scheduledTimeMillis)
                            }
                        )
                    )
                } else {
                    views.setViewVisibility(R.id.btn_med_done, View.GONE)
                }
            } else {
                views.setTextViewText(R.id.widget_next_med, "لا توجد أدوية مجدولة")
                views.setTextViewText(R.id.widget_next_med_time, "صحة وعافية 🌸")
                views.setViewVisibility(R.id.btn_med_done, View.GONE)
            }

            // Water & steps binding
            views.setTextViewText(R.id.widget_water_amount, "${snapshot.todayWaterMl} / ${snapshot.waterTargetMl} مل")
            views.setProgressBar(R.id.widget_water_progress, 100, snapshot.waterProgressPercent, false)
            views.setViewVisibility(R.id.widget_water_flex_badge, if (snapshot.isFlexibleTargetActive) View.VISIBLE else View.GONE)
            views.setTextViewText(R.id.widget_water_cups, "${snapshot.waterCups} كوب • ${snapshot.waterProgressPercent}%")

            if (config.showStepsAndMood || config.mode == WidgetDisplayMode.WATER_ONLY) {
                views.setViewVisibility(R.id.widget_steps_line, View.VISIBLE)
                views.setTextViewText(R.id.widget_steps_line, "🚶 ${snapshot.todaySteps} / ${snapshot.stepTarget} خطوة")
            } else {
                views.setViewVisibility(R.id.widget_steps_line, View.GONE)
            }

            // Show quick mood chips when widget is tall enough or in focused mode
            val showMoodRow = config.showStepsAndMood && (minHeightDp >= 200 || config.mode != WidgetDisplayMode.SMART)
            views.setViewVisibility(R.id.mood_row, if (showMoodRow) View.VISIBLE else View.GONE)

            return views
        }

        private fun applyBackdropOpacity(views: RemoteViews, opacityPercent: Int) {
            val alpha = ((opacityPercent.coerceIn(65, 100) / 100f) * 255f).roundToInt().coerceIn(0, 255)
            views.setInt(R.id.widget_backdrop, "setImageAlpha", alpha)
        }

        internal fun pushGeneratedPreviewIfEligible(context: Context, snapshot: WidgetSnapshot) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return
            if (!WidgetConfigStore.shouldPushGeneratedPreview(context)) return
            try {
                val manager = AppWidgetManager.getInstance(context)
                val component = ComponentName(context, WomanCompanionAppWidget::class.java)
                val preview = bindFullViews(
                    context = context,
                    appWidgetId = 0,
                    snapshot = snapshot,
                    config = WidgetConfig(),
                    minHeightDp = 160
                )
                val pushed = manager.setWidgetPreview(
                    component,
                    AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN,
                    preview
                )
                if (pushed) {
                    WidgetConfigStore.recordGeneratedPreviewPushed(context)
                }
            } catch (e: Exception) {
                AppLogger.w(TAG, "Unable to push generated widget preview", e)
            }
        }

        internal suspend fun updateSingleWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val config = WidgetConfigStore.load(context, appWidgetId)
            val snapshot = loadSnapshot(context, showBabyNickname = config.showBabyNickname)
            val options = appWidgetManager.getAppWidgetOptions(appWidgetId)
            val minWidthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 260)
            val minHeightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 160)

            val views = when {
                minHeightDp in 1..104 && minWidthDp >= 200 ->
                    bindPillViews(context, appWidgetId, snapshot, config.opacityPercent)
                minWidthDp in 1..209 || minHeightDp in 1..129 ->
                    bindCompactViews(context, appWidgetId, snapshot, config.opacityPercent)
                else ->
                    bindFullViews(context, appWidgetId, snapshot, config, minHeightDp)
            }

            appWidgetManager.updateAppWidget(appWidgetId, views)
            pushGeneratedPreviewIfEligible(context, snapshot)
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                for (appWidgetId in appWidgetIds) {
                    updateSingleWidget(appContext, appWidgetManager, appWidgetId)
                }
            } catch (e: Exception) {
                AppLogger.e(TAG, "Error in widget onUpdate", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateSingleWidget(appContext, appWidgetManager, appWidgetId)
            } catch (e: Exception) {
                AppLogger.e(TAG, "Error updating widget on resize", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        appWidgetIds.forEach { WidgetConfigStore.clear(context, it) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val appContext = context.applicationContext

        when (action) {
            ACTION_QUICK_ADD_WATER -> {
                adjustWater(appContext, deltaMl = 250)
            }
            ACTION_UNDO_WATER -> {
                adjustWater(appContext, deltaMl = -250)
            }
            ACTION_MARK_MED_TAKEN -> {
                val medId = intent.getIntExtra(EXTRA_MEDICATION_ID, -1)
                val scheduledTime = intent.getLongExtra(EXTRA_SCHEDULED_TIME, System.currentTimeMillis())
                if (medId > 0) {
                    markMedicationTaken(appContext, medId, scheduledTime)
                }
            }
            ACTION_QUICK_LOG_SYMPTOM -> {
                val symptom = intent.getStringExtra(EXTRA_SYMPTOM_NAME).orEmpty()
                if (symptom.isNotBlank()) {
                    quickLogSymptom(appContext, symptom)
                }
            }
            ACTION_UPDATE_WIDGETS,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                val manager = AppWidgetManager.getInstance(appContext)
                val ids = manager.getAppWidgetIds(ComponentName(appContext, WomanCompanionAppWidget::class.java))
                if (ids.isNotEmpty()) {
                    onUpdate(appContext, manager, ids)
                }
            }
            else -> super.onReceive(context, intent)
        }
    }

    private fun adjustWater(appContext: Context, deltaMl: Int) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = AppDatabase.getDatabase(appContext).womanCompanionDao()
                val today = WidgetDataResolver.startOfDayMillis(System.currentTimeMillis())
                val existing = dao.getWaterLogForDate(today)
                val newAmount = ((existing?.amountMl ?: 0) + deltaMl).coerceAtLeast(0)
                if (existing != null) {
                    dao.insertWaterLog(existing.copy(amountMl = newAmount))
                } else if (newAmount > 0) {
                    dao.insertWaterLog(WaterLog(date = today, amountMl = newAmount))
                }
                updateAllWidgets(appContext)
                val msg = if (deltaMl >= 0) {
                    "تم تسجيل كوب ماء (+250 مل) 💧 الإجمالي: $newAmount مل"
                } else {
                    "تم التراجع عن آخر كوب (−250 مل) • الإجمالي: $newAmount مل"
                }
                CoroutineScope(Dispatchers.Main).launch {
                    Toast.makeText(appContext, msg, Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                AppLogger.e(TAG, "Failed to adjust water from widget", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun markMedicationTaken(appContext: Context, medId: Int, scheduledTime: Long) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = AppDatabase.getDatabase(appContext).womanCompanionDao()
                val now = System.currentTimeMillis()
                dao.insertMedicationAdherenceLog(
                    MedicationAdherenceLog(
                        medicationId = medId,
                        scheduledTime = scheduledTime,
                        actualTime = now,
                        status = "TAKEN"
                    )
                )
                dao.decrementMedicationQuantity(medId)
                ReminderScheduler.dismissDisplayedMedicationNotifications(appContext, medId)

                val allMeds = dao.getAllMedicationsFlow().firstOrNull().orEmpty()
                val med = allMeds.firstOrNull { it.id == medId }
                val interaction = if (med != null) {
                    val meals = dao.getAllNutritionLogsFlow().firstOrNull().orEmpty()
                    val adherence = dao.getAllMedicationAdherenceLogsFlow().firstOrNull().orEmpty()
                    FoodMedInteractionEngine.checkAfterMedicationTaken(
                        medication = med,
                        recentNutritionLogs = meals,
                        recentAdherenceLogs = adherence,
                        allMedications = allMeds,
                        nowMillis = now
                    )
                } else null

                updateAllWidgets(appContext)

                val toastMsg = if (interaction != null) {
                    "تم تسجيل الجرعة ✓ • تنبيه: ${interaction.title}"
                } else {
                    "تم تسجيل جرعة «${med?.name ?: "الدواء"}» بنجاح ✓💊"
                }
                CoroutineScope(Dispatchers.Main).launch {
                    Toast.makeText(appContext, toastMsg, if (interaction != null) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                AppLogger.e(TAG, "Failed to mark medication taken from widget", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun quickLogSymptom(appContext: Context, symptomName: String) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = AppDatabase.getDatabase(appContext).womanCompanionDao()
                dao.insertSymptomLog(
                    SymptomLog(
                        date = System.currentTimeMillis(),
                        symptom = symptomName,
                        severity = 5,
                        notes = "تسجيل سريع من الويدجيت"
                    )
                )
                updateAllWidgets(appContext)
                CoroutineScope(Dispatchers.Main).launch {
                    Toast.makeText(appContext, "تم تسجيل «$symptomName» بسرعة 🌸", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                AppLogger.e(TAG, "Failed to quick-log symptom from widget", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
