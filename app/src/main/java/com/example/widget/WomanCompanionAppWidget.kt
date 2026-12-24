package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import android.widget.Toast
import com.example.MainActivity
import com.example.R
import com.example.data.AppDatabase
import com.example.data.AppPreferencesRepository
import com.example.data.BabyDailyCareLog
import com.example.data.FetalKickSession
import com.example.data.FoodMedInteractionEngine
import com.example.data.MedicationAdherenceLog
import com.example.data.SymptomLog
import com.example.data.WaterLog
import com.example.reminder.RecurrenceType
import com.example.reminder.ReminderCategory
import com.example.reminder.ReminderScheduler
import com.example.util.AppLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class WomanCompanionAppWidget : AppWidgetProvider() {

    companion object {
        const val ACTION_QUICK_ADD_WATER = "com.example.widget.ACTION_QUICK_ADD_WATER"
        const val ACTION_QUICK_ADD_BOTTLE = "com.example.widget.ACTION_QUICK_ADD_BOTTLE"
        const val ACTION_UNDO_WATER = "com.example.widget.ACTION_UNDO_WATER"
        const val ACTION_MARK_MED_TAKEN = "com.example.widget.ACTION_MARK_MED_TAKEN"
        const val ACTION_SNOOZE_MED = "com.example.widget.ACTION_SNOOZE_MED"
        const val ACTION_QUICK_LOG_SYMPTOM = "com.example.widget.ACTION_QUICK_LOG_SYMPTOM"
        const val ACTION_QUICK_LOG_KICK = "com.example.widget.ACTION_QUICK_LOG_KICK"
        const val ACTION_QUICK_LOG_BABY_FEED = "com.example.widget.ACTION_QUICK_LOG_BABY_FEED"
        const val ACTION_QUICK_LOG_BABY_DIAPER = "com.example.widget.ACTION_QUICK_LOG_BABY_DIAPER"
        const val ACTION_CYCLE_JOURI_MESSAGE = "com.example.widget.ACTION_CYCLE_JOURI_MESSAGE"
        const val ACTION_TOGGLE_WIDGET_THEME = "com.example.widget.ACTION_TOGGLE_WIDGET_THEME"
        const val ACTION_TOGGLE_PRIVACY = "com.example.widget.ACTION_TOGGLE_PRIVACY"
        const val ACTION_UPDATE_WIDGETS = "com.example.widget.ACTION_UPDATE_WIDGETS"

        const val EXTRA_TRIGGER_VOICE_COMMAND = "com.example.widget.EXTRA_TRIGGER_VOICE_COMMAND"
        const val EXTRA_MEDICATION_ID = "com.example.widget.EXTRA_MEDICATION_ID"
        const val EXTRA_MEDICATION_NAME = "com.example.widget.EXTRA_MEDICATION_NAME"
        const val EXTRA_SCHEDULED_TIME = "com.example.widget.EXTRA_SCHEDULED_TIME"
        const val EXTRA_SYMPTOM_NAME = "com.example.widget.EXTRA_SYMPTOM_NAME"
        const val EXTRA_BABY_ID = "com.example.widget.EXTRA_BABY_ID"
        const val EXTRA_FEED_SIDE = "com.example.widget.EXTRA_FEED_SIDE"
        const val EXTRA_WIDGET_ID = "com.example.widget.EXTRA_WIDGET_ID"
        const val EXTRA_CURRENTLY_DARK = "com.example.widget.EXTRA_CURRENTLY_DARK"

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
            messageOffset: Int = 0,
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
            val fetalKickSessions = dao.getAllFetalKickSessionsFlow().firstOrNull().orEmpty()
            val activeBaby = dao.getActiveBabyProfile()
            val babyDailyLogs = dao.getAllBabyDailyCareLogsFlow().firstOrNull().orEmpty()
            val babyVaccinations = activeBaby?.let {
                dao.getVaccinationsForBabyFlow(it.id).firstOrNull().orEmpty()
            }.orEmpty()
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
                fetalKickSessions = fetalKickSessions,
                activeBaby = activeBaby,
                babyDailyCareLogs = babyDailyLogs,
                babyVaccinations = babyVaccinations,
                baseDailyStepTarget = settings?.dailyStepTarget ?: 6000,
                weatherExtraWaterMl = prefsSnapshot.weatherExtraWaterMl,
                showBabyNickname = showBabyNickname,
                appIsDarkMode = settings?.isDarkMode ?: false,
                messageOffset = messageOffset,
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

        internal fun createConfigurePendingIntent(
            context: Context,
            requestCode: Int,
            appWidgetId: Int
        ): PendingIntent {
            val intent = Intent(context, WidgetConfigureActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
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

        private fun applyProgressTint(views: RemoteViews, viewId: Int, progressColor: Int, trackColor: Int) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                views.setColorStateList(viewId, "setProgressTintList", ColorStateList.valueOf(progressColor))
                views.setColorStateList(viewId, "setProgressBackgroundTintList", ColorStateList.valueOf(trackColor))
            }
        }

        private fun setRoundedImage(
            views: RemoteViews,
            viewId: Int,
            widthPx: Int,
            heightPx: Int,
            radiusPx: Float,
            topColor: Int,
            bottomColor: Int = topColor,
            strokeColor: Int? = null,
            strokeWidthPx: Float = 0f
        ) {
            views.setImageViewBitmap(
                viewId,
                WidgetPalette.renderRoundedRectBitmap(
                    widthPx = widthPx,
                    heightPx = heightPx,
                    cornerRadiusPx = radiusPx,
                    topColor = topColor,
                    bottomColor = bottomColor,
                    strokeColor = strokeColor,
                    strokeWidthPx = strokeWidthPx
                )
            )
        }

        internal fun bindCompactViews(
            context: Context,
            appWidgetId: Int,
            snapshot: WidgetSnapshot,
            opacityPercent: Int,
            themeStyle: WidgetThemeStyle = WidgetThemeStyle.FOLLOW_APP,
            privacyMode: Boolean = false
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.app_widget_compact)
            val palette = WidgetPalette.resolve(context, themeStyle, snapshot.appIsDarkMode)

            setRoundedImage(
                views, R.id.widget_backdrop, 200, 150, 24f,
                WidgetPalette.applyAlpha(palette.surfaceStart, opacityPercent),
                WidgetPalette.applyAlpha(palette.surfaceEnd, opacityPercent),
                WidgetPalette.applyAlpha(palette.border, opacityPercent), 2f
            )
            setRoundedImage(
                views, R.id.card_water_bg, 180, 62, 18f,
                palette.cardSurface, palette.cardSurface, palette.cardBorder, 1.5f
            )
            setRoundedImage(
                views, R.id.btn_toggle_privacy_bg, 40, 40, 20f,
                if (privacyMode) palette.accentPrimarySoft else palette.chipSurface,
                if (privacyMode) palette.accentPrimarySoft else palette.chipSurface,
                if (privacyMode) palette.accentPrimary else palette.chipBorder, 1.5f
            )
            setRoundedImage(
                views, R.id.btn_toggle_theme_bg, 40, 40, 20f,
                palette.chipSurface, palette.chipSurface, palette.chipBorder, 1.5f
            )
            setRoundedImage(views, R.id.btn_quick_water_bg, 72, 40, 18f, palette.accentWater)
            setRoundedImage(views, R.id.btn_quick_bottle_bg, 72, 40, 18f, palette.accentDone)
            setRoundedImage(views, R.id.btn_quick_voice_bg, 60, 40, 18f, palette.accentVoice)

            views.setTextColor(R.id.widget_status_title, palette.accentPrimary)
            views.setTextColor(R.id.widget_status_sub, palette.textSecondary)
            views.setTextColor(R.id.widget_water_amount, palette.accentWater)
            views.setTextColor(R.id.widget_water_sub, palette.textSecondary)
            views.setTextColor(R.id.widget_water_ring_pct, palette.accentWater)
            views.setTextColor(R.id.btn_quick_water_label, palette.onAccent)
            views.setTextColor(R.id.btn_quick_bottle_label, palette.onAccent)
            views.setTextColor(R.id.btn_quick_voice_label, palette.onVoice)
            views.setTextViewText(R.id.btn_toggle_privacy_label, if (privacyMode) "🙈" else "👁️")
            views.setTextViewText(R.id.btn_toggle_theme_label, palette.toggleIcon)
            views.setImageViewBitmap(
                R.id.widget_water_ring,
                WidgetPalette.renderProgressRingBitmap(
                    sizePx = 76,
                    strokeWidthPx = 8f,
                    progressPercent = snapshot.waterProgressPercent,
                    progressColor = palette.accentWater,
                    trackColor = palette.progressTrack
                )
            )

            val baseReq = (appWidgetId.coerceAtLeast(1) * 40)
            views.setOnClickPendingIntent(R.id.widget_root, createDeepLinkPendingIntent(context, baseReq + 1, 0))
            views.setOnClickPendingIntent(R.id.card_water, createDeepLinkPendingIntent(context, baseReq + 2, 2))
            views.setOnClickPendingIntent(R.id.btn_quick_water, createActionBroadcastPendingIntent(context, baseReq + 3, ACTION_QUICK_ADD_WATER))
            views.setOnClickPendingIntent(R.id.btn_quick_bottle, createActionBroadcastPendingIntent(context, baseReq + 6, ACTION_QUICK_ADD_BOTTLE))
            views.setOnClickPendingIntent(R.id.btn_quick_voice, createVoicePendingIntent(context, baseReq + 4))
            views.setOnClickPendingIntent(
                R.id.btn_toggle_privacy,
                createActionBroadcastPendingIntent(
                    context, baseReq + 7, ACTION_TOGGLE_PRIVACY,
                    Bundle().apply { putInt(EXTRA_WIDGET_ID, appWidgetId) }
                )
            )
            views.setOnClickPendingIntent(
                R.id.btn_toggle_theme,
                createActionBroadcastPendingIntent(
                    context, baseReq + 5, ACTION_TOGGLE_WIDGET_THEME,
                    Bundle().apply {
                        putInt(EXTRA_WIDGET_ID, appWidgetId)
                        putBoolean(EXTRA_CURRENTLY_DARK, palette.isDark)
                    }
                )
            )

            if (privacyMode) {
                val neutralLines = listOf(
                    "يومكِ سعيد 🌸 خدي نفس عميق واهتمي بنفسكِ",
                    "كل خطوة صغيرة بتفرق ✨ كمّلي شرب الماء اليوم",
                    "فخورة بيكي وباهتمامكِ بصحتكِ كل يوم 🤍"
                )
                views.setTextViewText(R.id.widget_status_title, "🌿 صحتكِ اليوم")
                views.setTextViewText(R.id.widget_status_sub, neutralLines.first())
            } else {
                views.setTextViewText(R.id.widget_status_title, "${snapshot.statusBadgeEmoji} ${snapshot.statusCompactLabel}")
                views.setTextViewText(R.id.widget_status_sub, snapshot.jouriVoiceMessage)
            }
            views.setTextViewText(R.id.widget_water_amount, "💧 ${snapshot.todayWaterMl}/${snapshot.waterTargetMl}")
            val streakPart = if (snapshot.waterStreakDays >= 2) " • 🔥 ${snapshot.waterStreakDays}ي" else ""
            views.setTextViewText(R.id.widget_water_sub, "${snapshot.waterCups} كوب$streakPart")
            views.setTextViewText(R.id.widget_water_ring_pct, "${snapshot.waterProgressPercent}%")
            return views
        }

        internal fun bindPillViews(
            context: Context,
            appWidgetId: Int,
            snapshot: WidgetSnapshot,
            opacityPercent: Int,
            themeStyle: WidgetThemeStyle = WidgetThemeStyle.FOLLOW_APP,
            privacyMode: Boolean = false
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.app_widget_pill)
            val palette = WidgetPalette.resolve(context, themeStyle, snapshot.appIsDarkMode)

            setRoundedImage(
                views, R.id.widget_backdrop, 260, 56, 26f,
                WidgetPalette.applyAlpha(palette.surfaceStart, opacityPercent),
                WidgetPalette.applyAlpha(palette.surfaceEnd, opacityPercent),
                WidgetPalette.applyAlpha(palette.border, opacityPercent), 1.5f
            )
            setRoundedImage(
                views, R.id.btn_toggle_theme_bg, 40, 40, 20f,
                palette.chipSurface, palette.chipSurface, palette.chipBorder, 1.5f
            )
            setRoundedImage(views, R.id.btn_quick_water_bg, 72, 40, 18f, palette.accentWater)
            setRoundedImage(views, R.id.btn_quick_bottle_bg, 72, 40, 18f, palette.accentDone)
            setRoundedImage(views, R.id.btn_quick_voice_bg, 40, 40, 20f, palette.accentVoice)

            views.setTextColor(R.id.widget_status_title, palette.accentPrimary)
            views.setTextColor(R.id.widget_water_amount, palette.accentWater)
            views.setTextColor(R.id.btn_quick_water_label, palette.onAccent)
            views.setTextColor(R.id.btn_quick_bottle_label, palette.onAccent)
            views.setTextColor(R.id.btn_quick_voice_label, palette.onVoice)
            views.setTextViewText(R.id.btn_toggle_theme_label, palette.toggleIcon)
            applyProgressTint(views, R.id.widget_water_progress, palette.accentWater, palette.progressTrack)

            val baseReq = (appWidgetId.coerceAtLeast(1) * 40) + 1000
            views.setOnClickPendingIntent(R.id.widget_root, createDeepLinkPendingIntent(context, baseReq + 1, 0))
            views.setOnClickPendingIntent(R.id.card_status, createDeepLinkPendingIntent(context, baseReq + 2, if (privacyMode) 0 else 1))
            views.setOnClickPendingIntent(R.id.btn_quick_water, createActionBroadcastPendingIntent(context, baseReq + 3, ACTION_QUICK_ADD_WATER))
            views.setOnClickPendingIntent(R.id.btn_quick_bottle, createActionBroadcastPendingIntent(context, baseReq + 6, ACTION_QUICK_ADD_BOTTLE))
            views.setOnClickPendingIntent(R.id.btn_quick_voice, createVoicePendingIntent(context, baseReq + 4))
            views.setOnClickPendingIntent(
                R.id.btn_toggle_theme,
                createActionBroadcastPendingIntent(
                    context, baseReq + 5, ACTION_TOGGLE_WIDGET_THEME,
                    Bundle().apply {
                        putInt(EXTRA_WIDGET_ID, appWidgetId)
                        putBoolean(EXTRA_CURRENTLY_DARK, palette.isDark)
                    }
                )
            )

            val statusLabel = if (privacyMode) "🌿 صحتكِ اليوم" else "${snapshot.statusBadgeEmoji} ${snapshot.statusCompactLabel}"
            views.setTextViewText(R.id.widget_status_title, statusLabel)
            views.setTextViewText(
                R.id.widget_water_amount,
                "💧 ${snapshot.todayWaterMl}/${snapshot.waterTargetMl} (${snapshot.waterProgressPercent}%)"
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
            val palette = WidgetPalette.resolve(context, config.themeStyle, snapshot.appIsDarkMode)
            val privacy = config.privacyMode

            // Apply compact anti-aliased theme bitmaps (kept well under Android's 1MB Binder limit)
            setRoundedImage(
                views, R.id.widget_backdrop, 220, 162, 18f,
                WidgetPalette.applyAlpha(palette.surfaceStart, config.opacityPercent),
                WidgetPalette.applyAlpha(palette.surfaceEnd, config.opacityPercent),
                WidgetPalette.applyAlpha(palette.border, config.opacityPercent), 1.5f
            )
            setRoundedImage(
                views, R.id.card_status_bg, 200, 48, 12f,
                palette.cardSurface, palette.cardSurface, palette.cardBorder, 1f
            )
            setRoundedImage(
                views, R.id.card_jouri_voice_bg, 200, 38, 11f,
                palette.accentPrimarySoft, palette.accentPrimarySoft,
                WidgetPalette.applyAlpha(palette.accentPrimary, 45), 1f
            )
            setRoundedImage(
                views, R.id.card_baby_care_bg, 200, 62, 12f,
                palette.cardSurface, palette.cardSurface,
                WidgetPalette.applyAlpha(palette.accentSecondary, 55), 1f
            )
            setRoundedImage(views, R.id.btn_baby_diaper_bg, 80, 32, 12f, palette.accentVoice)

            setRoundedImage(
                views, R.id.card_medication_bg, 108, 84, 12f,
                palette.cardSurface, palette.cardSurface, palette.cardBorder, 1f
            )
            setRoundedImage(
                views, R.id.card_water_bg, 108, 84, 12f,
                palette.cardSurface, palette.cardSurface, palette.cardBorder, 1f
            )

            // Header theme/privacy/settings pills
            setRoundedImage(
                views, R.id.btn_toggle_privacy_bg, 38, 38, 19f,
                if (privacy) palette.accentPrimarySoft else palette.chipSurface,
                if (privacy) palette.accentPrimarySoft else palette.chipSurface,
                if (privacy) palette.accentPrimary else palette.chipBorder, 1.5f
            )
            setRoundedImage(
                views, R.id.btn_toggle_theme_bg, 38, 38, 19f,
                palette.chipSurface, palette.chipSurface, palette.chipBorder, 1.5f
            )
            setRoundedImage(
                views, R.id.btn_widget_settings_bg, 38, 38, 19f,
                palette.chipSurface, palette.chipSurface, palette.chipBorder, 1.5f
            )

            // Action bar buttons (+250, +500 Bottle, Undo, Voice)
            setRoundedImage(views, R.id.btn_quick_water_bg, 72, 36, 14f, palette.accentWater)
            setRoundedImage(views, R.id.btn_quick_bottle_bg, 72, 36, 14f, palette.accentDone)
            setRoundedImage(
                views, R.id.btn_undo_water_bg, 40, 36, 14f,
                palette.chipSurface, palette.chipSurface, palette.chipBorder, 1.5f
            )
            setRoundedImage(views, R.id.btn_quick_voice_bg, 64, 36, 14f, palette.accentVoice)

            // Med buttons
            setRoundedImage(views, R.id.btn_med_done_bg, 64, 32, 12f, palette.accentDone)
            setRoundedImage(
                views, R.id.btn_med_snooze_bg, 52, 32, 12f,
                palette.chipSurface, palette.chipSurface, palette.chipBorder, 1.5f
            )

            // Kick & mood chip highlighting (including positive "بخير")
            val goodLogged = snapshot.todaySymptomsSet.contains("بخير")
            val fatigueLogged = snapshot.todaySymptomsSet.contains("تعب وإرهاق")
            val nauseaLogged = snapshot.todaySymptomsSet.contains("غثيان")
            val headacheLogged = snapshot.todaySymptomsSet.contains("صداع")
            bindMoodChipStyle(views, R.id.btn_mood_good_bg, R.id.btn_mood_good_label, "😊 بخير", goodLogged, palette)
            bindMoodChipStyle(views, R.id.btn_mood_fatigue_bg, R.id.btn_mood_fatigue_label, "😴 تعب", fatigueLogged, palette)
            bindMoodChipStyle(views, R.id.btn_mood_nausea_bg, R.id.btn_mood_nausea_label, "🤢 غثيان", nauseaLogged, palette)
            bindMoodChipStyle(views, R.id.btn_mood_headache_bg, R.id.btn_mood_headache_label, "🤕 صداع", headacheLogged, palette)

            val hasKicks = snapshot.todayKickCount > 0
            setRoundedImage(
                views, R.id.btn_quick_kick_bg, 60, 32, 12f,
                if (hasKicks) palette.accentPrimarySoft else palette.chipSurface,
                if (hasKicks) palette.accentPrimarySoft else palette.chipSurface,
                if (hasKicks) palette.accentPrimary else palette.chipBorder, 1.5f
            )
            views.setTextViewText(
                R.id.btn_quick_kick_label,
                if (hasKicks) "👣 ${snapshot.todayKickCount} +1" else "👣 +ركلة"
            )
            views.setTextColor(R.id.btn_quick_kick_label, palette.accentPrimary)

            // Apply exact text colors
            views.setTextColor(R.id.widget_title, palette.textPrimary)
            views.setTextColor(R.id.widget_date, palette.textSecondary)
            views.setTextViewText(R.id.btn_toggle_privacy_label, if (privacy) "🙈" else "👁️")
            views.setTextViewText(R.id.btn_toggle_theme_label, palette.toggleIcon)
            views.setTextColor(R.id.widget_status_title, palette.accentPrimary)
            views.setTextColor(R.id.widget_status_percent, palette.textSecondary)
            views.setTextColor(R.id.widget_status_sub, palette.textSecondary)
            views.setTextColor(R.id.widget_jouri_badge, palette.accentPrimary)
            views.setTextColor(R.id.widget_jouri_reminder_count, palette.textSecondary)
            views.setTextColor(R.id.widget_context_strip, palette.textPrimary)
            views.setTextColor(R.id.widget_jouri_encouragement, palette.accentPrimary)
            views.setTextColor(R.id.widget_context_cycle_hint, palette.accentPrimary)
            views.setTextColor(R.id.widget_baby_title, palette.accentPrimary)
            views.setTextColor(R.id.widget_baby_vaccine_badge, palette.accentSecondary)
            views.setTextColor(R.id.widget_baby_stats, palette.textSecondary)
            views.setTextColor(R.id.btn_baby_diaper_label, palette.onVoice)
            views.setTextColor(R.id.label_p10, palette.textSecondary)
            views.setTextColor(R.id.label_p90, palette.textSecondary)
            views.setTextColor(R.id.widget_fetal_percentile_label, palette.accentPrimary)
            views.setTextColor(R.id.label_med_header, palette.textSecondary)
            views.setTextColor(R.id.widget_med_streak, palette.accentPrimary)
            views.setTextColor(R.id.widget_med_progress, palette.accentDone)
            views.setTextColor(R.id.widget_next_med, palette.textPrimary)
            views.setTextColor(R.id.widget_next_med_time, palette.accentPrimary)
            views.setTextColor(R.id.btn_med_done_label, palette.onAccent)
            views.setTextColor(R.id.btn_med_snooze_label, palette.textPrimary)
            views.setTextColor(R.id.label_water_header, palette.textSecondary)
            views.setTextColor(R.id.widget_water_streak, palette.accentWater)
            views.setTextColor(R.id.widget_water_flex_badge, palette.accentWater)
            views.setTextColor(R.id.widget_water_ring_pct, palette.accentWater)
            views.setTextColor(R.id.widget_water_amount, palette.accentWater)
            views.setTextColor(R.id.widget_water_cups, palette.textSecondary)
            views.setTextColor(R.id.widget_steps_line, palette.textSecondary)
            views.setTextColor(R.id.btn_quick_water_label, palette.onAccent)
            views.setTextColor(R.id.btn_quick_bottle_label, palette.onAccent)
            views.setTextColor(R.id.btn_undo_water_label, palette.textPrimary)
            views.setTextColor(R.id.btn_quick_voice_label, palette.onVoice)

            applyProgressTint(views, R.id.widget_status_progress, palette.accentPrimary, palette.progressTrack)
            views.setImageViewBitmap(
                R.id.widget_water_ring,
                WidgetPalette.renderProgressRingBitmap(
                    sizePx = 80,
                    strokeWidthPx = 8.5f,
                    progressPercent = snapshot.waterProgressPercent,
                    progressColor = palette.accentWater,
                    trackColor = palette.progressTrack
                )
            )

            val baseReq = appWidgetId.coerceAtLeast(1) * 40
            // Deep-links
            views.setOnClickPendingIntent(R.id.widget_root, createDeepLinkPendingIntent(context, baseReq + 1, 0))
            views.setOnClickPendingIntent(
                R.id.card_status,
                createDeepLinkPendingIntent(
                    context,
                    baseReq + 3,
                    if (privacy) 0 else if (!snapshot.isPregnant && snapshot.babySummary != null) 4 else 1,
                    when {
                        privacy -> null
                        snapshot.isPregnant -> "fetal_growth"
                        snapshot.babySummary != null -> "baby_care"
                        else -> null
                    }
                )
            )
            views.setOnClickPendingIntent(R.id.card_baby_care, createDeepLinkPendingIntent(context, baseReq + 19, 4, "baby_care"))
            views.setOnClickPendingIntent(R.id.card_water, createDeepLinkPendingIntent(context, baseReq + 4, 2))
            views.setOnClickPendingIntent(R.id.card_medication, createDeepLinkPendingIntent(context, baseReq + 5, 3))

            // Header interactive controls: Privacy, Dark/Light, Settings
            views.setOnClickPendingIntent(
                R.id.btn_toggle_privacy,
                createActionBroadcastPendingIntent(
                    context, baseReq + 20, ACTION_TOGGLE_PRIVACY,
                    Bundle().apply { putInt(EXTRA_WIDGET_ID, appWidgetId) }
                )
            )
            views.setOnClickPendingIntent(
                R.id.btn_toggle_theme,
                createActionBroadcastPendingIntent(
                    context, baseReq + 14, ACTION_TOGGLE_WIDGET_THEME,
                    Bundle().apply {
                        putInt(EXTRA_WIDGET_ID, appWidgetId)
                        putBoolean(EXTRA_CURRENTLY_DARK, palette.isDark)
                    }
                )
            )
            views.setOnClickPendingIntent(
                R.id.btn_widget_settings,
                createConfigurePendingIntent(context, baseReq + 15, appWidgetId)
            )

            // Interactive Jouri bubble
            views.setOnClickPendingIntent(
                R.id.card_jouri_voice,
                createActionBroadcastPendingIntent(
                    context, baseReq + 16, ACTION_CYCLE_JOURI_MESSAGE,
                    Bundle().apply { putInt(EXTRA_WIDGET_ID, appWidgetId) }
                )
            )

            // Water & bottle action bar
            views.setOnClickPendingIntent(R.id.btn_quick_water, createActionBroadcastPendingIntent(context, baseReq + 7, ACTION_QUICK_ADD_WATER))
            views.setOnClickPendingIntent(R.id.btn_quick_bottle, createActionBroadcastPendingIntent(context, baseReq + 21, ACTION_QUICK_ADD_BOTTLE))
            views.setOnClickPendingIntent(R.id.btn_undo_water, createActionBroadcastPendingIntent(context, baseReq + 8, ACTION_UNDO_WATER))
            views.setOnClickPendingIntent(R.id.btn_quick_voice, createVoicePendingIntent(context, baseReq + 9))

            // Quick mood/symptom chips & fetal kick counter
            views.setOnClickPendingIntent(R.id.btn_quick_kick, createActionBroadcastPendingIntent(context, baseReq + 17, ACTION_QUICK_LOG_KICK))
            views.setOnClickPendingIntent(
                R.id.btn_mood_good,
                createActionBroadcastPendingIntent(
                    context, baseReq + 25, ACTION_QUICK_LOG_SYMPTOM,
                    Bundle().apply { putString(EXTRA_SYMPTOM_NAME, "بخير") }
                )
            )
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

            // Header text
            views.setTextViewText(R.id.widget_date, snapshot.dateLabel)
            val modeTitle = when {
                privacy -> "🌿 جوري • وضع الخصوصية"
                config.mode == WidgetDisplayMode.BABY_CARE -> "👶 جوري • طفلي الصغير"
                config.mode == WidgetDisplayMode.WATER_ONLY -> "💧 جوري • الترطيب والزجاجة"
                config.mode == WidgetDisplayMode.MEDS_ONLY -> "💊 جوري • الأدوية والجرعات"
                else -> "🌸 جوري • رفيقتكِ"
            }
            views.setTextViewText(R.id.widget_title, modeTitle)

            // Status card (masked gracefully in privacy mode)
            val showBabyModeCard = !privacy && (
                config.mode == WidgetDisplayMode.BABY_CARE ||
                    (config.mode == WidgetDisplayMode.SMART && !snapshot.isPregnant && snapshot.babySummary != null)
                )
            val showStatusCard = privacy || (config.mode == WidgetDisplayMode.SMART && !showBabyModeCard)
            views.setViewVisibility(R.id.card_status, if (showStatusCard) View.VISIBLE else View.GONE)

            if (privacy) {
                views.setTextViewText(R.id.widget_status_title, "🌿 صحتكِ ونشاطكِ اليوم")
                views.setTextViewText(R.id.widget_status_sub, "التفاصيل الخاصة مخفية • اضغطي 👁️ للإظهار")
                views.setViewVisibility(R.id.widget_status_progress, View.GONE)
                views.setViewVisibility(R.id.widget_status_percent, View.GONE)
                views.setViewVisibility(R.id.widget_fetal_percentile_row, View.GONE)
            } else {
                views.setTextViewText(R.id.widget_status_title, snapshot.statusTitle)
                views.setTextViewText(R.id.widget_status_sub, snapshot.statusSubtitle)
                if (snapshot.showStatusProgress) {
                    views.setViewVisibility(R.id.widget_status_progress, View.VISIBLE)
                    views.setViewVisibility(R.id.widget_status_percent, View.VISIBLE)
                    views.setTextViewText(R.id.widget_status_percent, "${snapshot.statusProgressPercent}%")
                    views.setProgressBar(R.id.widget_status_progress, 100, snapshot.statusProgressPercent, false)
                } else {
                    views.setViewVisibility(R.id.widget_status_progress, View.GONE)
                    views.setViewVisibility(R.id.widget_status_percent, View.GONE)
                }

                val assessment = snapshot.fetalAssessment
                if (snapshot.isPregnant && assessment != null) {
                    views.setViewVisibility(R.id.widget_fetal_percentile_row, View.VISIBLE)
                    views.setTextViewText(R.id.widget_fetal_percentile_label, "P${assessment.estimatedPercentile}")
                    val markerColor = if (assessment.percentileBand.isWithinNormal) palette.accentPrimary else palette.accentSecondary
                    views.setImageViewBitmap(
                        R.id.widget_fetal_percentile_bar,
                        WidgetPalette.renderPercentileGaugeBitmap(
                            widthPx = 200,
                            heightPx = 20,
                            positionRatio = assessment.ratioPositionInRange,
                            trackColor = palette.progressTrack,
                            normalRangeColor = WidgetPalette.applyAlpha(palette.accentPrimary, 35),
                            markerColor = markerColor,
                            p50Color = WidgetPalette.applyAlpha(palette.textSecondary, 70)
                        )
                    )
                } else {
                    views.setViewVisibility(R.id.widget_fetal_percentile_row, View.GONE)
                }
            }

            // Baby Care Card ("طفلي الصغير") with suggested Right/Left nursing side
            views.setViewVisibility(R.id.card_baby_care, if (showBabyModeCard) View.VISIBLE else View.GONE)
            if (showBabyModeCard) {
                val baby = snapshot.babySummary
                if (baby != null) {
                    views.setTextViewText(R.id.widget_baby_title, "👶 ${baby.babyName} • ${baby.ageLabel}")
                    views.setTextViewText(
                        R.id.widget_baby_vaccine_badge,
                        baby.nextVaccineDaysLabel?.let { "💉 $it" } ?: ""
                    )
                    val lastSidePart = baby.lastFeedSide?.let { " ($it)" } ?: ""
                    views.setTextViewText(
                        R.id.widget_baby_stats,
                        "🍼 ${baby.lastFeedLabel}$lastSidePart • 🧷 ${baby.lastDiaperLabel} (${baby.todayDiapersCount})"
                    )
                    views.setViewVisibility(R.id.btn_baby_feed_right, View.VISIBLE)
                    views.setViewVisibility(R.id.btn_baby_feed_left, View.VISIBLE)
                    views.setViewVisibility(R.id.btn_baby_diaper, View.VISIBLE)

                    val rightIsNext = (baby.suggestedNextSide ?: "يمين") == "يمين"
                    setRoundedImage(
                        views, R.id.btn_baby_feed_right_bg, 80, 32, 12f,
                        if (rightIsNext) palette.accentPrimary else palette.chipSurface,
                        if (rightIsNext) palette.accentPrimary else palette.chipSurface,
                        if (rightIsNext) null else palette.chipBorder,
                        if (rightIsNext) 0f else 1.5f
                    )
                    views.setTextViewText(R.id.btn_baby_feed_right_label, if (rightIsNext) "🍼 يمين • التالي" else "🍼 يمين")
                    views.setTextColor(R.id.btn_baby_feed_right_label, if (rightIsNext) palette.onAccent else palette.textPrimary)

                    setRoundedImage(
                        views, R.id.btn_baby_feed_left_bg, 80, 32, 12f,
                        if (!rightIsNext) palette.accentPrimary else palette.chipSurface,
                        if (!rightIsNext) palette.accentPrimary else palette.chipSurface,
                        if (!rightIsNext) null else palette.chipBorder,
                        if (!rightIsNext) 0f else 1.5f
                    )
                    views.setTextViewText(R.id.btn_baby_feed_left_label, if (!rightIsNext) "🍼 شمال • التالي" else "🍼 شمال")
                    views.setTextColor(R.id.btn_baby_feed_left_label, if (!rightIsNext) palette.onAccent else palette.textPrimary)

                    views.setOnClickPendingIntent(
                        R.id.btn_baby_feed_right,
                        createActionBroadcastPendingIntent(
                            context, baseReq + 22, ACTION_QUICK_LOG_BABY_FEED,
                            Bundle().apply {
                                putInt(EXTRA_BABY_ID, baby.babyId)
                                putString(EXTRA_FEED_SIDE, "يمين")
                            }
                        )
                    )
                    views.setOnClickPendingIntent(
                        R.id.btn_baby_feed_left,
                        createActionBroadcastPendingIntent(
                            context, baseReq + 24, ACTION_QUICK_LOG_BABY_FEED,
                            Bundle().apply {
                                putInt(EXTRA_BABY_ID, baby.babyId)
                                putString(EXTRA_FEED_SIDE, "شمال")
                            }
                        )
                    )
                    views.setOnClickPendingIntent(
                        R.id.btn_baby_diaper,
                        createActionBroadcastPendingIntent(
                            context, baseReq + 23, ACTION_QUICK_LOG_BABY_DIAPER,
                            Bundle().apply { putInt(EXTRA_BABY_ID, baby.babyId) }
                        )
                    )
                } else {
                    views.setTextViewText(R.id.widget_baby_title, "👶 طفلي الصغير")
                    views.setTextViewText(R.id.widget_baby_vaccine_badge, "")
                    views.setTextViewText(R.id.widget_baby_stats, "اضغطي لإضافة ملف طفلكِ وبدء متابعة الرضاعة والتطعيمات")
                    views.setViewVisibility(R.id.btn_baby_feed_right, View.GONE)
                    views.setViewVisibility(R.id.btn_baby_feed_left, View.GONE)
                    views.setViewVisibility(R.id.btn_baby_diaper, View.GONE)
                }
            }

            // Jouri reminders & encouraging words (visible across ALL modes; neutral uplifting quotes in privacy mode)
            views.setViewVisibility(R.id.card_jouri_voice, View.VISIBLE)
            views.setViewVisibility(R.id.widget_context_cycle_hint, View.VISIBLE)
            if (privacy) {
                val neutralEncouragements = listOf(
                    "جوري: يومكِ سعيد 🌸 كمّلي شرب الماء واهتمي بنفسكِ اليوم",
                    "جوري: خدي نفس عميق.. صحتكِ وراحتكِ أولوية النهارده 🤍",
                    "جوري: خطوة بخطوة بتوصلي — فخورة بيكي كل يوم ✨",
                    "جوري: ابتسمي وخلي يومكِ لطيف على قلبكِ 💕"
                )
                val chosen = neutralEncouragements[config.messageOffset.coerceAtLeast(0) % neutralEncouragements.size]
                views.setTextViewText(R.id.widget_jouri_badge, "🌸 كلمة مشجعة")
                views.setTextViewText(R.id.widget_jouri_reminder_count, "")
                views.setTextViewText(R.id.widget_context_strip, chosen)
                views.setViewVisibility(R.id.widget_jouri_encouragement, View.GONE)
            } else {
                views.setTextViewText(R.id.widget_jouri_badge, snapshot.jouriBadge)
                val remCount = snapshot.jouriReminders.size
                views.setTextViewText(
                    R.id.widget_jouri_reminder_count,
                    when {
                        remCount == 1 -> "• تذكير نشط"
                        remCount > 1 -> "• $remCount تذكيرات"
                        else -> ""
                    }
                )
                views.setTextViewText(R.id.widget_context_strip, snapshot.jouriVoiceMessage)
                val enc = snapshot.jouriEncouragement
                val showEncLine = enc.isNotBlank() && !snapshot.jouriVoiceMessage.contains(enc)
                views.setViewVisibility(R.id.widget_jouri_encouragement, if (showEncLine) View.VISIBLE else View.GONE)
                if (showEncLine) {
                    views.setTextViewText(R.id.widget_jouri_encouragement, "✨ $enc")
                }
            }

            // Visibility by mode
            views.setViewVisibility(R.id.card_medication, if (config.mode == WidgetDisplayMode.WATER_ONLY) View.GONE else View.VISIBLE)
            views.setViewVisibility(R.id.card_water, if (config.mode == WidgetDisplayMode.MEDS_ONLY) View.GONE else View.VISIBLE)

            // Medication binding (redacts drug name in privacy mode)
            val nextMed = snapshot.nextMedication
            if (snapshot.medStreakDays >= 2) {
                views.setViewVisibility(R.id.widget_med_streak, View.VISIBLE)
                views.setTextViewText(R.id.widget_med_streak, "🔥 ${snapshot.medStreakDays}ي")
            } else {
                views.setViewVisibility(R.id.widget_med_streak, View.GONE)
            }
            if (snapshot.totalScheduledMedsToday > 0) {
                views.setTextViewText(R.id.widget_med_progress, "${snapshot.completedMedsToday}/${snapshot.totalScheduledMedsToday}")
            } else {
                views.setTextViewText(R.id.widget_med_progress, "")
            }

            if (nextMed != null) {
                views.setTextViewText(R.id.widget_next_med, if (privacy) "موعد مجدول" else nextMed.name)
                val timeLine = "${nextMed.timeLabel} • ${nextMed.countdownLabel}"
                views.setTextViewText(R.id.widget_next_med_time, timeLine)
                if (nextMed.isPendingToday) {
                    views.setViewVisibility(R.id.med_actions_row, View.VISIBLE)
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
                    views.setOnClickPendingIntent(
                        R.id.btn_med_snooze,
                        createActionBroadcastPendingIntent(
                            context,
                            baseReq + 18,
                            ACTION_SNOOZE_MED,
                            Bundle().apply {
                                putInt(EXTRA_MEDICATION_ID, nextMed.medicationId)
                                putString(EXTRA_MEDICATION_NAME, if (privacy) "موعدكِ" else nextMed.name)
                            }
                        )
                    )
                } else {
                    views.setViewVisibility(R.id.med_actions_row, View.GONE)
                }
            } else {
                views.setTextViewText(R.id.widget_next_med, if (privacy) "لا توجد مواعيد" else "لا توجد أدوية مجدولة")
                views.setTextViewText(R.id.widget_next_med_time, "صحة وعافية 🌸")
                views.setViewVisibility(R.id.med_actions_row, View.GONE)
            }

            // Water & steps binding with circular ring & streak badge
            views.setTextViewText(R.id.widget_water_amount, "${snapshot.todayWaterMl}/${snapshot.waterTargetMl} مل")
            views.setTextViewText(R.id.widget_water_ring_pct, "${snapshot.waterProgressPercent}%")
            if (snapshot.waterStreakDays >= 2) {
                views.setViewVisibility(R.id.widget_water_streak, View.VISIBLE)
                views.setTextViewText(R.id.widget_water_streak, "🔥 ${snapshot.waterStreakDays}ي")
            } else {
                views.setViewVisibility(R.id.widget_water_streak, View.GONE)
            }
            views.setViewVisibility(R.id.widget_water_flex_badge, if (snapshot.isFlexibleTargetActive) View.VISIBLE else View.GONE)
            views.setTextViewText(R.id.widget_water_cups, "${snapshot.waterCups} كوب اليوم")

            if (config.showStepsAndMood || config.mode == WidgetDisplayMode.WATER_ONLY) {
                views.setViewVisibility(R.id.widget_steps_line, View.VISIBLE)
                views.setTextViewText(R.id.widget_steps_line, "🚶 ${snapshot.todaySteps} / ${snapshot.stepTarget} خطوة")
            } else {
                views.setViewVisibility(R.id.widget_steps_line, View.GONE)
            }

            // Hide private symptom/kick chips in privacy mode or baby mode
            val showMoodRow = !privacy && !showBabyModeCard && config.showStepsAndMood &&
                (minHeightDp >= 190 || config.mode != WidgetDisplayMode.SMART)
            views.setViewVisibility(R.id.mood_row, if (showMoodRow) View.VISIBLE else View.GONE)
            val showKickChip = showMoodRow && snapshot.isPregnant && snapshot.pregnancyWeeks >= 24
            views.setViewVisibility(R.id.btn_quick_kick, if (showKickChip) View.VISIBLE else View.GONE)

            return views
        }

        private fun bindMoodChipStyle(
            views: RemoteViews,
            bgId: Int,
            labelId: Int,
            baseLabel: String,
            isLoggedToday: Boolean,
            palette: WidgetPalette
        ) {
            setRoundedImage(
                views, bgId, 56, 30, 11f,
                if (isLoggedToday) palette.accentPrimarySoft else palette.chipSurface,
                if (isLoggedToday) palette.accentPrimarySoft else palette.chipSurface,
                if (isLoggedToday) palette.accentPrimary else palette.chipBorder, 1.5f
            )
            views.setTextViewText(labelId, if (isLoggedToday) "$baseLabel ✓" else baseLabel)
            views.setTextColor(labelId, if (isLoggedToday) palette.accentPrimary else palette.textPrimary)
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
            val snapshot = loadSnapshot(
                context = context,
                showBabyNickname = config.showBabyNickname,
                messageOffset = config.messageOffset
            )
            val info = appWidgetManager.getAppWidgetInfo(appWidgetId)
            val isPillProvider = info?.provider?.className == JouriPillAppWidget::class.java.name
            val views = if (isPillProvider) {
                bindPillViews(context, appWidgetId, snapshot, config.opacityPercent, config.themeStyle, config.privacyMode)
            } else {
                val options = appWidgetManager.getAppWidgetOptions(appWidgetId)
                val minWidthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 260)
                val minHeightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 160)
                when {
                    minHeightDp in 1..104 && minWidthDp >= 200 ->
                        bindPillViews(context, appWidgetId, snapshot, config.opacityPercent, config.themeStyle, config.privacyMode)
                    minWidthDp in 1..209 || minHeightDp in 1..129 ->
                        bindCompactViews(context, appWidgetId, snapshot, config.opacityPercent, config.themeStyle, config.privacyMode)
                    else ->
                        bindFullViews(context, appWidgetId, snapshot, config, minHeightDp)
                }
            }

            appWidgetManager.updateAppWidget(appWidgetId, views)
            if (!isPillProvider) {
                pushGeneratedPreviewIfEligible(context, snapshot)
            }
        }

        internal suspend fun refreshAllWidgetsDirectly(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val mainIds = manager.getAppWidgetIds(ComponentName(context, WomanCompanionAppWidget::class.java))
            val pillIds = manager.getAppWidgetIds(ComponentName(context, JouriPillAppWidget::class.java))
            (mainIds + pillIds).distinct().forEach { id ->
                updateSingleWidget(context, manager, id)
            }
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
            ACTION_QUICK_ADD_WATER -> adjustWater(appContext, deltaMl = 250, isBottle = false)
            ACTION_QUICK_ADD_BOTTLE -> adjustWater(appContext, deltaMl = 500, isBottle = true)
            ACTION_UNDO_WATER -> adjustWater(appContext, deltaMl = -250, isBottle = false)
            ACTION_MARK_MED_TAKEN -> {
                val medId = intent.getIntExtra(EXTRA_MEDICATION_ID, -1)
                val scheduledTime = intent.getLongExtra(EXTRA_SCHEDULED_TIME, System.currentTimeMillis())
                if (medId > 0) markMedicationTaken(appContext, medId, scheduledTime)
            }
            ACTION_SNOOZE_MED -> {
                val medId = intent.getIntExtra(EXTRA_MEDICATION_ID, -1)
                val medName = intent.getStringExtra(EXTRA_MEDICATION_NAME).orEmpty().ifBlank { "الدواء" }
                if (medId > 0) snoozeMedication(appContext, medId, medName)
            }
            ACTION_QUICK_LOG_SYMPTOM -> {
                val symptom = intent.getStringExtra(EXTRA_SYMPTOM_NAME).orEmpty()
                if (symptom.isNotBlank()) quickLogSymptom(appContext, symptom)
            }
            ACTION_QUICK_LOG_KICK -> quickLogFetalKick(appContext)
            ACTION_QUICK_LOG_BABY_FEED -> {
                val babyId = intent.getIntExtra(EXTRA_BABY_ID, -1)
                val side = intent.getStringExtra(EXTRA_FEED_SIDE)?.takeIf { it == "يمين" || it == "شمال" }
                val label = if (side != null) "رضعة ($side) 🍼" else "رضعة 🍼"
                quickLogBabyCare(appContext, babyId, careType = "FEED_BREAST", label = label, side = side)
            }
            ACTION_QUICK_LOG_BABY_DIAPER -> {
                val babyId = intent.getIntExtra(EXTRA_BABY_ID, -1)
                quickLogBabyCare(appContext, babyId, careType = "DIAPER_WET", label = "تغيير حفاض 🧷")
            }
            ACTION_CYCLE_JOURI_MESSAGE -> {
                val widgetId = intent.getIntExtra(EXTRA_WIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
                cycleMessageAndRefresh(appContext, widgetId)
            }
            ACTION_TOGGLE_WIDGET_THEME -> {
                val widgetId = intent.getIntExtra(EXTRA_WIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
                val currentlyDark = intent.getBooleanExtra(EXTRA_CURRENTLY_DARK, false)
                toggleWidgetThemeAndRefresh(appContext, widgetId, currentlyDark)
            }
            ACTION_TOGGLE_PRIVACY -> {
                val widgetId = intent.getIntExtra(EXTRA_WIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
                togglePrivacyAndRefresh(appContext, widgetId)
            }
            ACTION_UPDATE_WIDGETS,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        refreshAllWidgetsDirectly(appContext)
                    } catch (e: Exception) {
                        AppLogger.e(TAG, "Error refreshing widgets on system event", e)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            else -> super.onReceive(context, intent)
        }
    }

    private fun togglePrivacyAndRefresh(appContext: Context, widgetId: Int) {
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val enabled = WidgetConfigStore.togglePrivacyMode(appContext, widgetId)
                val manager = AppWidgetManager.getInstance(appContext)
                updateSingleWidget(appContext, manager, widgetId)
                val msg = if (enabled) "تم تفعيل وضع الخصوصية 🙈" else "تم إظهار التفاصيل الصحية 👁️"
                CoroutineScope(Dispatchers.Main).launch {
                    Toast.makeText(appContext, msg, Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                AppLogger.e(TAG, "Failed to toggle privacy mode", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun quickLogBabyCare(
        appContext: Context,
        babyId: Int,
        careType: String,
        label: String,
        side: String? = null
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = AppDatabase.getDatabase(appContext).womanCompanionDao()
                val targetId = if (babyId > 0) babyId else dao.getActiveBabyProfile()?.id ?: -1
                if (targetId <= 0) return@launch
                dao.insertBabyDailyCareLog(
                    BabyDailyCareLog(
                        babyId = targetId,
                        timestamp = System.currentTimeMillis(),
                        careType = careType,
                        side = side,
                        notes = "تسجيل سريع من الويدجيت"
                    )
                )
                refreshAllWidgetsDirectly(appContext)
                CoroutineScope(Dispatchers.Main).launch {
                    Toast.makeText(appContext, "تم تسجيل $label بنجاح 🤍", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                AppLogger.e(TAG, "Failed to quick-log baby care from widget", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun toggleWidgetThemeAndRefresh(appContext: Context, widgetId: Int, currentlyDark: Boolean) {
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val newStyle = WidgetConfigStore.toggleDarkLightTheme(appContext, widgetId, currentlyDark)
                val manager = AppWidgetManager.getInstance(appContext)
                updateSingleWidget(appContext, manager, widgetId)
                CoroutineScope(Dispatchers.Main).launch {
                    Toast.makeText(appContext, "تم تغيير مظهر الويدجيت إلى «${newStyle.shortLabel}» ${newStyle.icon}", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                AppLogger.e(TAG, "Failed to toggle widget theme", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun cycleMessageAndRefresh(appContext: Context, widgetId: Int) {
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                WidgetConfigStore.cycleMessageOffset(appContext, widgetId)
                val manager = AppWidgetManager.getInstance(appContext)
                updateSingleWidget(appContext, manager, widgetId)
            } catch (e: Exception) {
                AppLogger.e(TAG, "Failed to cycle Jouri message", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun snoozeMedication(appContext: Context, medId: Int, medName: String) {
        val snoozeTime = System.currentTimeMillis() + 15L * 60_000L
        ReminderScheduler.scheduleReminder(
            context = appContext,
            id = 80_000 + medId,
            triggerTimeMillis = snoozeTime,
            title = "تذكير «$medName» 💊",
            body = "انتهت الغفوة (15 دقيقة) — حان موعد جرعتكِ يا حبيبتي 💕",
            recurrence = RecurrenceType.NONE,
            medicationId = medId,
            category = ReminderCategory.MEDICATION,
            targetTab = 3
        )
        Toast.makeText(appContext, "تم تأجيل تذكير «$medName» 15 دقيقة ⏰", Toast.LENGTH_SHORT).show()
    }

    private fun quickLogFetalKick(appContext: Context) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = AppDatabase.getDatabase(appContext).womanCompanionDao()
                val now = System.currentTimeMillis()
                val todayStart = WidgetDataResolver.startOfDayMillis(now)
                val todayEnd = todayStart + 24L * 3600_000L
                val existingToday = dao.getAllFetalKickSessionsFlow().firstOrNull()
                    .orEmpty()
                    .filter { it.startTime in todayStart until todayEnd }
                    .maxByOrNull { it.endTime }

                val totalToday = if (existingToday != null) {
                    val updated = existingToday.copy(
                        endTime = now,
                        kickCount = existingToday.kickCount + 1,
                        durationSeconds = ((now - existingToday.startTime) / 1000L).coerceAtLeast(1L)
                    )
                    dao.insertFetalKickSession(updated)
                    dao.getAllFetalKickSessionsFlow().firstOrNull().orEmpty()
                        .filter { it.startTime in todayStart until todayEnd }
                        .sumOf { it.kickCount }
                } else {
                    dao.insertFetalKickSession(
                        FetalKickSession(
                            startTime = now,
                            endTime = now,
                            kickCount = 1,
                            durationSeconds = 1L
                        )
                    )
                    1
                }
                refreshAllWidgetsDirectly(appContext)
                CoroutineScope(Dispatchers.Main).launch {
                    Toast.makeText(appContext, "ما شاء الله! ركلة رقم $totalToday اليوم 🤍👣", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                AppLogger.e(TAG, "Failed to log fetal kick from widget", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun adjustWater(appContext: Context, deltaMl: Int, isBottle: Boolean) {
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
                refreshAllWidgetsDirectly(appContext)
                val msg = when {
                    isBottle -> "تم تسجيل زجاجة ماء (+500 مل) 🧴 الإجمالي: $newAmount مل"
                    deltaMl >= 0 -> "تم تسجيل كوب ماء (+250 مل) 💧 الإجمالي: $newAmount مل"
                    else -> "تم التراجع عن آخر كوب (−250 مل) • الإجمالي: $newAmount مل"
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
                val alreadyLogged = dao.getAllMedicationAdherenceLogsFlow().firstOrNull().orEmpty().any {
                    it.medicationId == medId && it.status == "TAKEN" && kotlin.math.abs(it.scheduledTime - scheduledTime) < 60_000L
                }
                if (alreadyLogged) {
                    refreshAllWidgetsDirectly(appContext)
                    CoroutineScope(Dispatchers.Main).launch {
                        Toast.makeText(appContext, "تم تسجيل هذه الجرعة بالفعل ✓", Toast.LENGTH_SHORT).show()
                    }
                    return@launch
                }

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

                refreshAllWidgetsDirectly(appContext)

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
                val severity = if (symptomName == "بخير") 1 else 5
                dao.insertSymptomLog(
                    SymptomLog(
                        date = System.currentTimeMillis(),
                        symptom = symptomName,
                        severity = severity,
                        notes = "تسجيل سريع من الويدجيت"
                    )
                )
                refreshAllWidgetsDirectly(appContext)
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
