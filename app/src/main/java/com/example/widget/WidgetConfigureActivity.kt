package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.example.data.AppDatabase
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class WidgetConfigureActivity : ComponentActivity() {

    private var appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setResult(RESULT_CANCELED)

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val initialConfig = WidgetConfigStore.load(this, appWidgetId)

        setContent {
            var appIsDark by remember { mutableStateOf(false) }

            LaunchedEffect(Unit) {
                appIsDark = withContext(Dispatchers.IO) {
                    runCatching {
                        AppDatabase.getDatabase(applicationContext)
                            .womanCompanionDao()
                            .getAppLockSettings()?.isDarkMode ?: false
                    }.getOrDefault(false)
                }
            }

            MyApplicationTheme(
                darkTheme = appIsDark,
                dynamicColor = false
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    WidgetConfigureScreen(
                        initialConfig = initialConfig,
                        appIsDarkMode = appIsDark,
                        onCancel = { finish() },
                        onSave = { config ->
                            WidgetConfigStore.save(this, appWidgetId, config)
                            lifecycleScope.launch {
                                withContext(Dispatchers.IO) {
                                    val manager = AppWidgetManager.getInstance(applicationContext)
                                    val info = manager.getAppWidgetInfo(appWidgetId)
                                    if (info?.provider?.className == JouriPillAppWidget::class.java.name) {
                                        val snap = WomanCompanionAppWidget.loadSnapshot(
                                            applicationContext,
                                            showBabyNickname = config.showBabyNickname,
                                            messageOffset = config.messageOffset
                                        )
                                        val views = WomanCompanionAppWidget.bindPillViews(
                                            applicationContext,
                                            appWidgetId,
                                            snap,
                                            config.opacityPercent,
                                            config.themeStyle,
                                            config.privacyMode
                                        )
                                        manager.updateAppWidget(appWidgetId, views)
                                    } else {
                                        WomanCompanionAppWidget.updateSingleWidget(
                                            applicationContext,
                                            manager,
                                            appWidgetId
                                        )
                                    }
                                    WomanCompanionAppWidget.updateAllWidgets(applicationContext)
                                }
                                val resultIntent = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                                setResult(RESULT_OK, resultIntent)
                                finish()
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun WidgetConfigureScreen(
    initialConfig: WidgetConfig,
    appIsDarkMode: Boolean,
    onCancel: () -> Unit,
    onSave: (WidgetConfig) -> Unit
) {
    val context = LocalContext.current
    var mode by remember { mutableStateOf(initialConfig.mode) }
    var themeStyle by remember { mutableStateOf(initialConfig.themeStyle) }
    var opacityPercent by remember { mutableIntStateOf(initialConfig.opacityPercent) }
    var showNickname by remember { mutableStateOf(initialConfig.showBabyNickname) }
    var showStepsAndMood by remember { mutableStateOf(initialConfig.showStepsAndMood) }
    var privacyMode by remember { mutableStateOf(initialConfig.privacyMode) }

    val previewPalette = remember(themeStyle, appIsDarkMode) {
        WidgetPalette.resolve(context, themeStyle, appIsDarkMode)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("widget_config_cancel_button")
                ) {
                    Text("إلغاء", fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = {
                        onSave(
                            initialConfig.copy(
                                mode = mode,
                                themeStyle = themeStyle,
                                opacityPercent = opacityPercent,
                                showBabyNickname = showNickname,
                                showStepsAndMood = showStepsAndMood,
                                privacyMode = privacyMode
                            )
                        )
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("widget_config_save_button")
                ) {
                    Text("حفظ وتطبيق الويدجيت", fontWeight = FontWeight.Bold)
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "تخصيص ويدجيت جوري 🌸",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "اختاري ألوان الويدجيت لتطابق ثيم التطبيق الفاتح أو الداكن، مع معاينة فورية قبل الحفظ.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Exact Live Preview Card using the chosen WidgetPalette
                val previewAlpha = opacityPercent / 100f
                val bgBrush = Brush.verticalGradient(
                    colors = listOf(
                        Color(previewPalette.surfaceStart).copy(alpha = previewAlpha),
                        Color(previewPalette.surfaceEnd).copy(alpha = previewAlpha)
                    )
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(bgBrush)
                        .border(
                            width = 1.dp,
                            color = Color(previewPalette.border).copy(alpha = previewAlpha),
                            shape = RoundedCornerShape(24.dp)
                        )
                        .padding(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when {
                                    privacyMode -> "🌿 جوري • وضع الخصوصية"
                                    mode == WidgetDisplayMode.SMART -> "🌸 جوري • رفيقتكِ"
                                    mode == WidgetDisplayMode.BABY_CARE -> "👶 جوري • طفلي الصغير"
                                    mode == WidgetDisplayMode.WATER_ONLY -> "💧 جوري • الترطيب والزجاجة"
                                    else -> "💊 جوري • الأدوية والجرعات"
                                },
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = Color(previewPalette.textPrimary)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                PreviewPillIcon(if (privacyMode) "🙈" else "👁️", previewPalette)
                                PreviewPillIcon(previewPalette.toggleIcon, previewPalette)
                                PreviewPillIcon("⚙️", previewPalette)
                            }
                        }

                        if (privacyMode) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(previewPalette.cardSurface),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, Color(previewPalette.cardBorder), RoundedCornerShape(14.dp))
                            ) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("🌿 صحتكِ ونشاطكِ اليوم", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(previewPalette.accentPrimary))
                                    Text("التفاصيل الخاصة مخفية • اضغطي 👁️ للإظهار", fontSize = 10.sp, color = Color(previewPalette.textSecondary))
                                }
                            }
                        } else if (mode == WidgetDisplayMode.BABY_CARE) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(previewPalette.cardSurface),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, Color(previewPalette.accentSecondary).copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                            ) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("👶 صغيري • شهران", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(previewPalette.accentPrimary))
                                        Text("💉 بعد 5 أيام", fontSize = 10.sp, color = Color(previewPalette.accentSecondary))
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        PreviewActionButton("🍼 يمين • التالي", previewPalette.accentPrimary, previewPalette.onAccent, Modifier.weight(1.05f))
                                        PreviewActionButton("🍼 شمال", previewPalette.chipSurface, previewPalette.textPrimary, Modifier.weight(1f), previewPalette.chipBorder)
                                        PreviewActionButton("🧷 +حفاض", previewPalette.accentVoice, previewPalette.onVoice, Modifier.weight(1f))
                                    }
                                }
                            }
                        } else if (mode == WidgetDisplayMode.SMART) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(previewPalette.cardSurface),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, Color(previewPalette.cardBorder), RoundedCornerShape(14.dp))
                            ) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = if (showNickname) "🥭 صغيري • الأسبوع 20+2" else "🥭 الأسبوع 20+2 (الخامس)",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = Color(previewPalette.accentPrimary)
                                        )
                                        Text(
                                            text = "51%",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(previewPalette.textSecondary)
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { 0.51f },
                                        color = Color(previewPalette.accentPrimary),
                                        trackColor = Color(previewPalette.progressTrack),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Text("P10", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = Color(previewPalette.textSecondary))
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(Color(previewPalette.progressTrack))
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(0.76f)
                                                    .align(Alignment.Center)
                                                    .height(6.dp)
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(Color(previewPalette.accentPrimary).copy(alpha = 0.3f))
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .align(Alignment.Center)
                                                    .clip(CircleShape)
                                                    .background(Color(previewPalette.accentPrimary))
                                            )
                                        }
                                        Text("P90", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = Color(previewPalette.textSecondary))
                                        Text("P54", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(previewPalette.accentPrimary))
                                    }
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(previewPalette.accentPrimarySoft),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, Color(previewPalette.accentPrimary).copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "⏰ تذكير جوري • 2 تذكيرات",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(previewPalette.accentPrimary)
                                        )
                                        Text("↻ التالية", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(previewPalette.accentPrimary))
                                    }
                                    Text(
                                        text = "جوري: ما شاء الله! صغيري حجم موزة (~300 جم) 🤍",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(previewPalette.textPrimary),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "✨ إنتِ قوية وحنونة وبتعملي معجزة حقيقية كل يوم",
                                        fontSize = 9.sp,
                                        color = Color(previewPalette.accentPrimary),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (mode != WidgetDisplayMode.WATER_ONLY) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color(previewPalette.cardSurface),
                                    modifier = Modifier
                                        .weight(1f)
                                        .border(1.dp, Color(previewPalette.cardBorder), RoundedCornerShape(14.dp))
                                ) {
                                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("💊 الدواء القادم", fontSize = 10.sp, color = Color(previewPalette.textSecondary))
                                        Text(
                                            "مكمل الحديد",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(previewPalette.textPrimary)
                                        )
                                        Text("02:00 م • خلال 30 د", fontSize = 9.sp, color = Color(previewPalette.accentPrimary))
                                    }
                                }
                            }
                            if (mode != WidgetDisplayMode.MEDS_ONLY) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color(previewPalette.cardSurface),
                                    modifier = Modifier
                                        .weight(1f)
                                        .border(1.dp, Color(previewPalette.cardBorder), RoundedCornerShape(14.dp))
                                ) {
                                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("💧 الماء اليوم", fontSize = 10.sp, color = Color(previewPalette.textSecondary))
                                        Text(
                                            "1500 / 2500 مل",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(previewPalette.accentWater)
                                        )
                                        LinearProgressIndicator(
                                            progress = { 0.6f },
                                            color = Color(previewPalette.accentWater),
                                            trackColor = Color(previewPalette.progressTrack),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(5.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                        )
                                        if (showStepsAndMood || mode == WidgetDisplayMode.WATER_ONLY) {
                                            Text("🚶 3420 / 6000 خطوة", fontSize = 9.sp, color = Color(previewPalette.textSecondary))
                                        }
                                    }
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PreviewActionButton("💧 +250", previewPalette.accentWater, previewPalette.onAccent, Modifier.weight(1.18f))
                            PreviewActionButton("🧴 +500", previewPalette.accentDone, previewPalette.onAccent, Modifier.weight(1.18f))
                            PreviewActionButton("↩", previewPalette.chipSurface, previewPalette.textPrimary, Modifier.weight(0.58f), previewPalette.chipBorder)
                            PreviewActionButton("🎤 صوت", previewPalette.accentVoice, previewPalette.onVoice, Modifier.weight(0.96f))
                        }
                    }
                }

                // Theme Picker Section
                Text(
                    text = "ألوان ومظهر الويدجيت",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )

                val styles = WidgetThemeStyle.entries
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    styles.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { style ->
                                val swatch = WidgetPalette.resolve(context, style, appIsDarkMode)
                                val isSelected = themeStyle == style
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .border(
                                            width = if (isSelected) 2.dp else 1.dp,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                                            shape = RoundedCornerShape(16.dp)
                                        )
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { themeStyle = style }
                                        .heightIn(min = 56.dp)
                                        .testTag("widget_theme_${style.name.lowercase()}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    Brush.linearGradient(
                                                        listOf(Color(swatch.surfaceStart), Color(swatch.accentPrimary))
                                                    )
                                                )
                                                .border(1.dp, Color(swatch.border), CircleShape)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${style.icon} ${style.shortLabel}",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = style.labelArabic,
                                                fontSize = 10.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }

                // Mode Selection
                Text(
                    text = "وضع العرض",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    WidgetDisplayMode.entries.forEach { option ->
                        val isSelected = mode == option
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { mode = option }
                                .heightIn(min = 56.dp)
                                .testTag("widget_mode_${option.name.lowercase()}")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = option.labelArabic,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = option.descriptionArabic,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Opacity Slider
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("شفافية الخلفية", fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "$opacityPercent%",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = opacityPercent.toFloat(),
                            onValueChange = { opacityPercent = it.toInt().coerceIn(65, 100) },
                            valueRange = 65f..100f,
                            steps = 6,
                            modifier = Modifier.testTag("widget_opacity_slider")
                        )
                    }
                }

                // Toggles
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable { showNickname = !showNickname },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("إظهار لقب الجنين داخل البطاقة", fontWeight = FontWeight.Medium)
                            Switch(
                                checked = showNickname,
                                onCheckedChange = { showNickname = it },
                                modifier = Modifier.testTag("widget_toggle_nickname")
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable { showStepsAndMood = !showStepsAndMood },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("إظهار الخطوات، الركلات وأزرار المزاج", fontWeight = FontWeight.Medium)
                            Switch(
                                checked = showStepsAndMood,
                                onCheckedChange = { showStepsAndMood = it },
                                modifier = Modifier.testTag("widget_toggle_steps_mood")
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable { privacyMode = !privacyMode },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("وضع الخصوصية (إخفاء التفاصيل الشخصية)", fontWeight = FontWeight.Medium)
                            Switch(
                                checked = privacyMode,
                                onCheckedChange = { privacyMode = it },
                                modifier = Modifier.testTag("widget_toggle_privacy")
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun PreviewPillIcon(emoji: String, palette: WidgetPalette) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(Color(previewChipColor(palette)))
            .border(1.dp, Color(palette.chipBorder), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(text = emoji, fontSize = 12.sp)
    }
}

private fun previewChipColor(palette: WidgetPalette): Int = palette.chipSurface

@Composable
private fun PreviewActionButton(
    label: String,
    bgColor: Int,
    textColor: Int,
    modifier: Modifier = Modifier,
    borderColor: Int? = null
) {
    Box(
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(bgColor))
            .then(
                if (borderColor != null) Modifier.border(1.dp, Color(borderColor), RoundedCornerShape(12.dp)) else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = Color(textColor),
            maxLines = 1
        )
    }
}
