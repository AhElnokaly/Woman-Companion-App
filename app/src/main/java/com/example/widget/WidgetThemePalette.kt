package com.example.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.R
import kotlin.math.roundToInt

/**
 * Color tokens matching Jouri's real Compose Theme.kt / Color.kt palettes.
 */
data class WidgetPalette(
    val isDark: Boolean,
    val surfaceStart: Int,
    val surfaceEnd: Int,
    val cardSurface: Int,
    val border: Int,
    val cardBorder: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val accentPrimary: Int,
    val accentSecondary: Int,
    val accentPrimarySoft: Int,
    val accentWater: Int,
    val accentVoice: Int,
    val accentDone: Int,
    val chipSurface: Int,
    val chipBorder: Int,
    val progressTrack: Int,
    val onAccent: Int,
    val onVoice: Int,
    val toggleIcon: String
) {
    companion object {
        // Exact Jouri App Light Theme (Primitives: BlossomCream / Emerald / WomenPink)
        val LightApp = WidgetPalette(
            isDark = false,
            surfaceStart = 0xFFF6FAF8.toInt(),
            surfaceEnd = 0xFFEAF4F0.toInt(),
            cardSurface = 0xFFFFFFFF.toInt(),
            border = 0xFFCFE4DC.toInt(),
            cardBorder = 0xFFDCECE6.toInt(),
            textPrimary = 0xFF1A2E26.toInt(),
            textSecondary = 0xFF546E7A.toInt(),
            accentPrimary = 0xFF00A884.toInt(),
            accentSecondary = 0xFFF06292.toInt(),
            accentPrimarySoft = 0xFFE4F6F0.toInt(),
            accentWater = 0xFF0288D1.toInt(),
            accentVoice = 0xFFF06292.toInt(),
            accentDone = 0xFF00897B.toInt(),
            chipSurface = 0xFFE8F7F2.toInt(),
            chipBorder = 0xFFC8E6DC.toInt(),
            progressTrack = 0xFFD7EAE3.toInt(),
            onAccent = 0xFFFFFFFF.toInt(),
            onVoice = 0xFFFFFFFF.toInt(),
            toggleIcon = "🌙"
        )

        // Exact Jouri App Dark Theme (Primitives: CosmicNavy / EmeraldMintDark / SoftRoseDark)
        val DarkApp = WidgetPalette(
            isDark = true,
            surfaceStart = 0xFF121822.toInt(),
            surfaceEnd = 0xFF0B0F16.toInt(),
            cardSurface = 0xFF18202C.toInt(),
            border = 0xFF2E3A4F.toInt(),
            cardBorder = 0xFF263042.toInt(),
            textPrimary = 0xFFF1F5F3.toInt(),
            textSecondary = 0xFF94A3B3.toInt(),
            accentPrimary = 0xFF2CD4B0.toInt(),
            accentSecondary = 0xFFF48FB1.toInt(),
            accentPrimarySoft = 0xFF183133.toInt(),
            accentWater = 0xFF4FC3F7.toInt(),
            accentVoice = 0xFFF48FB1.toInt(),
            accentDone = 0xFF2CD4B0.toInt(),
            chipSurface = 0xFF222B3B.toInt(),
            chipBorder = 0xFF313E54.toInt(),
            progressTrack = 0xFF243044.toInt(),
            onAccent = 0xFF06211B.toInt(),
            onVoice = 0xFF2B0B17.toInt(),
            toggleIcon = "☀️"
        )

        // Warm Maternal Rose Blossom Theme (Soft blush pink companion palette)
        val RoseBlossom = WidgetPalette(
            isDark = false,
            surfaceStart = 0xFFFDF5F8.toInt(),
            surfaceEnd = 0xFFF9EBF1.toInt(),
            cardSurface = 0xFFFFFFFF.toInt(),
            border = 0xFFF0CFD9.toInt(),
            cardBorder = 0xFFF5DFE6.toInt(),
            textPrimary = 0xFF321E29.toInt(),
            textSecondary = 0xFF7D6270.toInt(),
            accentPrimary = 0xFFE04F80.toInt(),
            accentSecondary = 0xFF00897B.toInt(),
            accentPrimarySoft = 0xFFFCE7EF.toInt(),
            accentWater = 0xFF00897B.toInt(),
            accentVoice = 0xFF8E5AE2.toInt(),
            accentDone = 0xFF2E9E6B.toInt(),
            chipSurface = 0xFFF9EDF2.toInt(),
            chipBorder = 0xFFEDD2DC.toInt(),
            progressTrack = 0xFFF1E1E8.toInt(),
            onAccent = 0xFFFFFFFF.toInt(),
            onVoice = 0xFFFFFFFF.toInt(),
            toggleIcon = "🌙"
        )

        // True AMOLED Pitch-Black Theme (comfortable for late-night feeding & OLED battery saving)
        val AmoledBlack = WidgetPalette(
            isDark = true,
            surfaceStart = 0xFF000000.toInt(),
            surfaceEnd = 0xFF000000.toInt(),
            cardSurface = 0xFF0E1216.toInt(),
            border = 0xFF1F2730.toInt(),
            cardBorder = 0xFF1B232B.toInt(),
            textPrimary = 0xFFE6ECEA.toInt(),
            textSecondary = 0xFF8A98A5.toInt(),
            accentPrimary = 0xFF28C2A0.toInt(),
            accentSecondary = 0xFFE382AA.toInt(),
            accentPrimarySoft = 0xFF0E2421.toInt(),
            accentWater = 0xFF3FAFE5.toInt(),
            accentVoice = 0xFFE382AA.toInt(),
            accentDone = 0xFF28C2A0.toInt(),
            chipSurface = 0xFF141A20.toInt(),
            chipBorder = 0xFF25303B.toInt(),
            progressTrack = 0xFF1A222B.toInt(),
            onAccent = 0xFF041A15.toInt(),
            onVoice = 0xFF260916.toInt(),
            toggleIcon = "☀️"
        )

        fun resolve(
            context: Context,
            style: WidgetThemeStyle,
            appIsDarkMode: Boolean
        ): WidgetPalette {
            val systemDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES

            return when (style) {
                WidgetThemeStyle.FOLLOW_APP -> if (appIsDarkMode) DarkApp else LightApp
                WidgetThemeStyle.LIGHT_APP -> LightApp
                WidgetThemeStyle.DARK_APP -> DarkApp
                WidgetThemeStyle.AMOLED_BLACK -> AmoledBlack
                WidgetThemeStyle.ROSE_BLOSSOM -> RoseBlossom
                WidgetThemeStyle.FOLLOW_SYSTEM -> if (systemDark) DarkApp else LightApp
                WidgetThemeStyle.MATERIAL_YOU -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        resolveSystemDynamic(context, systemDark)
                    } else {
                        if (systemDark) DarkApp else LightApp
                    }
                }
            }
        }

        private fun resolveSystemDynamic(context: Context, isDark: Boolean): WidgetPalette {
            val surface = ContextCompat.getColor(context, R.color.widget_surface)
            val card = ContextCompat.getColor(context, R.color.widget_card_surface)
            val border = ContextCompat.getColor(context, R.color.widget_border)
            val textPrimary = ContextCompat.getColor(context, R.color.widget_text_primary)
            val textSecondary = ContextCompat.getColor(context, R.color.widget_text_secondary)
            val primary = ContextCompat.getColor(context, R.color.widget_accent_primary)
            val primarySoft = ContextCompat.getColor(context, R.color.widget_accent_primary_soft)
            val water = ContextCompat.getColor(context, R.color.widget_accent_water)
            val voice = ContextCompat.getColor(context, R.color.widget_accent_voice)
            val done = ContextCompat.getColor(context, R.color.widget_accent_done)
            val track = ContextCompat.getColor(context, R.color.widget_progress_track)
            val chip = ContextCompat.getColor(context, R.color.widget_chip_surface)
            val onAccent = ContextCompat.getColor(context, R.color.widget_on_accent)
            return WidgetPalette(
                isDark = isDark,
                surfaceStart = surface,
                surfaceEnd = surface,
                cardSurface = card,
                border = border,
                cardBorder = border,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                accentPrimary = primary,
                accentSecondary = voice,
                accentPrimarySoft = primarySoft,
                accentWater = water,
                accentVoice = voice,
                accentDone = done,
                chipSurface = chip,
                chipBorder = border,
                progressTrack = track,
                onAccent = onAccent,
                onVoice = onAccent,
                toggleIcon = if (isDark) "☀️" else "🌙"
            )
        }

        fun applyAlpha(color: Int, opacityPercent: Int): Int {
            val a = ((opacityPercent.coerceIn(65, 100) / 100f) * 255f).roundToInt().coerceIn(0, 255)
            return (color and 0x00FFFFFF) or (a shl 24)
        }

        /**
         * Renders a crisp anti-aliased rounded rectangle bitmap (with optional vertical gradient and border)
         * for RemoteViews ImageView backgrounds, guaranteeing consistent rounded shapes & colors across API 24–36+.
         */
        fun renderRoundedRectBitmap(
            widthPx: Int,
            heightPx: Int,
            cornerRadiusPx: Float,
            topColor: Int,
            bottomColor: Int = topColor,
            strokeColor: Int? = null,
            strokeWidthPx: Float = 0f
        ): Bitmap {
            val w = widthPx.coerceAtLeast(16)
            val h = heightPx.coerceAtLeast(16)
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val halfStroke = strokeWidthPx / 2f
            val rect = RectF(halfStroke, halfStroke, w - halfStroke, h - halfStroke)

            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                if (topColor != bottomColor) {
                    shader = LinearGradient(
                        0f, 0f, 0f, h.toFloat(),
                        topColor, bottomColor,
                        Shader.TileMode.CLAMP
                    )
                } else {
                    color = topColor
                }
            }
            canvas.drawRoundRect(rect, cornerRadiusPx, cornerRadiusPx, fillPaint)

            if (strokeColor != null && strokeWidthPx > 0f) {
                val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    color = strokeColor
                    strokeWidth = strokeWidthPx
                }
                canvas.drawRoundRect(rect, cornerRadiusPx, cornerRadiusPx, strokePaint)
            }
            return bitmap
        }

        /**
         * Renders a smooth anti-aliased circular progress ring with rounded stroke caps.
         */
        fun renderProgressRingBitmap(
            sizePx: Int,
            strokeWidthPx: Float,
            progressPercent: Int,
            progressColor: Int,
            trackColor: Int
        ): Bitmap {
            val s = sizePx.coerceAtLeast(32)
            val bitmap = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val pad = strokeWidthPx / 2f + 2f
            val arcRect = RectF(pad, pad, s - pad, s - pad)

            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = trackColor
                strokeWidth = strokeWidthPx
                strokeCap = Paint.Cap.ROUND
            }
            canvas.drawArc(arcRect, 0f, 360f, false, trackPaint)

            val sweep = (progressPercent.coerceIn(0, 100) / 100f) * 360f
            if (sweep > 0.5f) {
                val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    color = progressColor
                    strokeWidth = strokeWidthPx
                    strokeCap = Paint.Cap.ROUND
                }
                canvas.drawArc(arcRect, -90f, sweep, false, progressPaint)
            }
            return bitmap
        }

        /**
         * Renders a miniature P10 — P50 — P90 fetal weight percentile gauge with a marker dot.
         */
        fun renderPercentileGaugeBitmap(
            widthPx: Int,
            heightPx: Int,
            positionRatio: Float,
            trackColor: Int,
            normalRangeColor: Int,
            markerColor: Int,
            p50Color: Int
        ): Bitmap {
            val w = widthPx.coerceAtLeast(100)
            val h = heightPx.coerceAtLeast(18)
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            val centerY = h / 2f
            val radius = (h * 0.34f).coerceAtLeast(5f)
            val padX = radius + 4f
            val usableW = (w - padX * 2f).coerceAtLeast(10f)
            val trackHeight = (h * 0.28f).coerceAtLeast(4f)

            val trackRect = RectF(padX, centerY - trackHeight / 2f, w - padX, centerY + trackHeight / 2f)
            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = trackColor
            }
            canvas.drawRoundRect(trackRect, trackHeight / 2f, trackHeight / 2f, trackPaint)

            // Normal P10–P90 inner band (10% to 90% of visual bar)
            val p10X = padX + usableW * 0.12f
            val p90X = padX + usableW * 0.88f
            val normalRect = RectF(p10X, centerY - trackHeight / 2f, p90X, centerY + trackHeight / 2f)
            val normalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = normalRangeColor
            }
            canvas.drawRoundRect(normalRect, trackHeight / 2f, trackHeight / 2f, normalPaint)

            // P50 center tick
            val p50X = padX + usableW * 0.5f
            val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = p50Color
                strokeWidth = 2.5f
            }
            canvas.drawLine(p50X, centerY - trackHeight * 1.15f, p50X, centerY + trackHeight * 1.15f, tickPaint)

            // Marker dot with subtle halo
            val markerX = padX + usableW * positionRatio.coerceIn(0f, 1f)
            val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = applyAlpha(markerColor, 70)
            }
            canvas.drawCircle(markerX, centerY, radius * 1.15f, haloPaint)

            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = markerColor
            }
            canvas.drawCircle(markerX, centerY, radius * 0.72f, dotPaint)
            return bitmap
        }
    }
}
