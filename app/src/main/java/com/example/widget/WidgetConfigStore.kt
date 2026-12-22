package com.example.widget

import android.content.Context

enum class WidgetDisplayMode(val labelArabic: String, val descriptionArabic: String) {
    SMART("ذكي شامل", "الحالة + الدواء القادم + الماء + التنبيهات السياقية"),
    WATER_ONLY("الماء والنشاط", "تركيز كبير على الترطيب والهدف المرن والخطوات"),
    MEDS_ONLY("الأدوية فقط", "تركيز على الجرعة القادمة وتسجيل «تم ✓» السريع");

    companion object {
        fun fromStored(value: String?): WidgetDisplayMode =
            entries.firstOrNull { it.name == value } ?: SMART
    }
}

data class WidgetConfig(
    val mode: WidgetDisplayMode = WidgetDisplayMode.SMART,
    val opacityPercent: Int = 100,
    val showBabyNickname: Boolean = true,
    val showStepsAndMood: Boolean = true,
    val useSystemColors: Boolean = true
)

object WidgetConfigStore {
    private const val PREFS_NAME = "jouri_widget_prefs"
    private const val KEY_PREFIX = "w_"
    private const val KEY_LAST_PREVIEW_PUSH_MS = "last_preview_push_ms"

    fun load(context: Context, appWidgetId: Int): WidgetConfig {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val p = "$KEY_PREFIX${appWidgetId}_"
        return WidgetConfig(
            mode = WidgetDisplayMode.fromStored(prefs.getString("${p}mode", null)),
            opacityPercent = prefs.getInt("${p}opacity", 100).coerceIn(65, 100),
            showBabyNickname = prefs.getBoolean("${p}nickname", true),
            showStepsAndMood = prefs.getBoolean("${p}mood_steps", true),
            useSystemColors = prefs.getBoolean("${p}sys_colors", true)
        )
    }

    fun save(context: Context, appWidgetId: Int, config: WidgetConfig) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val p = "$KEY_PREFIX${appWidgetId}_"
        prefs.edit()
            .putString("${p}mode", config.mode.name)
            .putInt("${p}opacity", config.opacityPercent.coerceIn(65, 100))
            .putBoolean("${p}nickname", config.showBabyNickname)
            .putBoolean("${p}mood_steps", config.showStepsAndMood)
            .putBoolean("${p}sys_colors", config.useSystemColors)
            .apply()
    }

    fun clear(context: Context, appWidgetId: Int) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val p = "$KEY_PREFIX${appWidgetId}_"
        prefs.edit()
            .remove("${p}mode")
            .remove("${p}opacity")
            .remove("${p}nickname")
            .remove("${p}mood_steps")
            .remove("${p}sys_colors")
            .apply()
    }

    fun shouldPushGeneratedPreview(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val last = prefs.getLong(KEY_LAST_PREVIEW_PUSH_MS, 0L)
        // Android 15+ throttles setWidgetPreview to ~2 calls/hour; cap to once every 45 min
        return (nowMs - last) >= 45L * 60_000L
    }

    fun recordGeneratedPreviewPushed(context: Context, nowMs: Long = System.currentTimeMillis()) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putLong(KEY_LAST_PREVIEW_PUSH_MS, nowMs).apply()
    }
}
