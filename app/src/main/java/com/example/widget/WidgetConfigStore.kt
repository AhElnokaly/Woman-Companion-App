package com.example.widget

import android.content.Context

enum class WidgetDisplayMode(val labelArabic: String, val descriptionArabic: String) {
    SMART("ذكي شامل", "الحالة + رسالة جوري + الدواء + الماء (ويتحوّل للطفل بعد الولادة)"),
    BABY_CARE("طفلي الصغير 👶", "الرضاعة، الحفاض، عمر الطفل، والتطعيم القادم"),
    WATER_ONLY("الماء والنشاط", "تركيز على الترطيب والزجاجة والهدف المرن والخطوات"),
    MEDS_ONLY("الأدوية فقط", "تركيز على الجرعة القادمة والتأكيد والغفوة");

    companion object {
        fun fromStored(value: String?): WidgetDisplayMode =
            entries.firstOrNull { it.name == value } ?: SMART
    }
}

enum class WidgetThemeStyle(
    val labelArabic: String,
    val shortLabel: String,
    val icon: String
) {
    FOLLOW_APP("مطابق للتطبيق", "التطبيق", "✨"),
    LIGHT_APP("فاتح • جوري", "فاتح", "☀️"),
    DARK_APP("داكن • ليل هادئ", "داكن", "🌙"),
    AMOLED_BLACK("أسود ليلي AMOLED", "AMOLED", "🌑"),
    ROSE_BLOSSOM("وردي دافئ", "وردي", "🌸"),
    FOLLOW_SYSTEM("تلقائي حسب الهاتف", "الهاتف", "📱"),
    MATERIAL_YOU("ألوان الخلفية", "الخلفية", "🎨");

    companion object {
        fun fromStored(value: String?): WidgetThemeStyle =
            entries.firstOrNull { it.name == value } ?: FOLLOW_APP
    }
}

data class WidgetConfig(
    val mode: WidgetDisplayMode = WidgetDisplayMode.SMART,
    val themeStyle: WidgetThemeStyle = WidgetThemeStyle.FOLLOW_APP,
    val opacityPercent: Int = 100,
    val showBabyNickname: Boolean = true,
    val showStepsAndMood: Boolean = true,
    val useSystemColors: Boolean = true,
    val privacyMode: Boolean = false,
    val messageOffset: Int = 0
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
            themeStyle = WidgetThemeStyle.fromStored(prefs.getString("${p}theme_style", null)),
            opacityPercent = prefs.getInt("${p}opacity", 100).coerceIn(65, 100),
            showBabyNickname = prefs.getBoolean("${p}nickname", true),
            showStepsAndMood = prefs.getBoolean("${p}mood_steps", true),
            useSystemColors = prefs.getBoolean("${p}sys_colors", true),
            privacyMode = prefs.getBoolean("${p}privacy", false),
            messageOffset = prefs.getInt("${p}msg_offset", 0)
        )
    }

    fun save(context: Context, appWidgetId: Int, config: WidgetConfig) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val p = "$KEY_PREFIX${appWidgetId}_"
        prefs.edit()
            .putString("${p}mode", config.mode.name)
            .putString("${p}theme_style", config.themeStyle.name)
            .putInt("${p}opacity", config.opacityPercent.coerceIn(65, 100))
            .putBoolean("${p}nickname", config.showBabyNickname)
            .putBoolean("${p}mood_steps", config.showStepsAndMood)
            .putBoolean("${p}sys_colors", config.useSystemColors)
            .putBoolean("${p}privacy", config.privacyMode)
            .putInt("${p}msg_offset", config.messageOffset)
            .apply()
    }

    fun cycleMessageOffset(context: Context, appWidgetId: Int): Int {
        val current = load(context, appWidgetId)
        val next = (current.messageOffset + 1) % 8
        save(context, appWidgetId, current.copy(messageOffset = next))
        return next
    }

    fun toggleDarkLightTheme(context: Context, appWidgetId: Int, currentlyDark: Boolean): WidgetThemeStyle {
        val current = load(context, appWidgetId)
        val next = if (currentlyDark) WidgetThemeStyle.LIGHT_APP else WidgetThemeStyle.DARK_APP
        save(context, appWidgetId, current.copy(themeStyle = next))
        return next
    }

    fun togglePrivacyMode(context: Context, appWidgetId: Int): Boolean {
        val current = load(context, appWidgetId)
        val next = !current.privacyMode
        save(context, appWidgetId, current.copy(privacyMode = next))
        return next
    }

    fun clear(context: Context, appWidgetId: Int) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val p = "$KEY_PREFIX${appWidgetId}_"
        prefs.edit()
            .remove("${p}mode")
            .remove("${p}theme_style")
            .remove("${p}opacity")
            .remove("${p}nickname")
            .remove("${p}mood_steps")
            .remove("${p}sys_colors")
            .remove("${p}privacy")
            .remove("${p}msg_offset")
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
