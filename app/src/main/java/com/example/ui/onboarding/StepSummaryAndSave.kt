package com.example.ui.onboarding

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.GlassmorphicCard
import com.example.ui.SoftTheme
import com.example.ui.formatGregorianDate

@Composable
fun StepSummaryAndSave(
    name: String,
    nickname: String,
    birthDateMs: Long?,
    hasHighBp: Boolean,
    hasLowBp: Boolean,
    hasDiabetes: Boolean,
    chronicOthers: String,
    isPregnant: Boolean,
    lastPeriodDateMs: Long?,
    lastPeriodEndDateMs: Long?
) {
    val context = LocalContext.current

    GlassmorphicCard(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(2.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("🎉", fontSize = 30.sp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ملفكِ الصحي جاهز ومكتمل!",
                        fontWeight = FontWeight.Bold,
                        color = SoftTheme.TextWhite,
                        fontSize = 17.sp
                    )
                    Text(
                        text = "بياناتكِ محفوظة محلياً ومشفّرة بكل سرية وخصوصية",
                        color = SoftTheme.SoftGray,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Compact Medical Passport Summary Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(SoftTheme.DeepSlate, SoftTheme.CardSlate)
                        )
                    )
                    .border(1.dp, SoftTheme.SoftPink.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                SummaryKeyValueRow(label = "الاسم:", value = name, valueColor = SoftTheme.TextWhite)
                SummaryKeyValueRow(label = "الاسم المحبب:", value = nickname.ifEmpty { name }, valueColor = SoftTheme.SoftPink)

                if (birthDateMs != null) {
                    SummaryKeyValueRow(label = "الميلاد:", value = formatGregorianDate(birthDateMs), valueColor = SoftTheme.TextWhite)
                }

                val bpText = when {
                    hasHighBp -> "مرتفع 📈"
                    hasLowBp -> "منخفض 📉"
                    else -> "طبيعي ✨"
                }
                SummaryKeyValueRow(label = "الضغط:", value = bpText, valueColor = SoftTheme.TextWhite)
                SummaryKeyValueRow(
                    label = "السكري:",
                    value = if (hasDiabetes) "يحتاج موازنة 🩸" else "سليم ✨",
                    valueColor = SoftTheme.TextWhite
                )

                if (chronicOthers.trim().isNotEmpty()) {
                    SummaryKeyValueRow(label = "ملاحظات:", value = chronicOthers.trim(), valueColor = SoftTheme.TextWhite)
                }

                SummaryKeyValueRow(
                    label = "الطور الفعّال:",
                    value = if (isPregnant) "متابعة الحمل 🤰" else "الدورة والتبويض 🌸",
                    valueColor = SoftTheme.MintTeal
                )

                if (lastPeriodDateMs != null) {
                    val periodText = if (lastPeriodEndDateMs != null) {
                        "${formatGregorianDate(lastPeriodDateMs)} — ${formatGregorianDate(lastPeriodEndDateMs)}"
                    } else {
                        formatGregorianDate(lastPeriodDateMs)
                    }
                    SummaryKeyValueRow(label = "آخر دورة:", value = periodText, valueColor = SoftTheme.TextWhite)
                }
            }

            // Compact Battery Optimization Recommendation Row (Full guide also available in Settings)
            Surface(
                color = SoftTheme.CardSlate,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("battery_optimization_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("🔋", fontSize = 20.sp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ضمان التذكيرات والخطوات بالخلفية",
                            fontWeight = FontWeight.Bold,
                            color = SoftTheme.SoftPink,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "استثناء التطبيق من قيود البطارية (اختياري)",
                            color = SoftTheme.SoftGray,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                            val isIgnoring = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                powerManager?.isIgnoringBatteryOptimizations(context.packageName) ?: false
                            } else true

                            if (!isIgnoring && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                try {
                                    context.startActivity(
                                        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                            data = Uri.parse("package:${context.packageName}")
                                        }
                                    )
                                } catch (_: Exception) {
                                    try {
                                        context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                                    } catch (_: Exception) {}
                                }
                            } else {
                                try {
                                    context.startActivity(
                                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                            data = Uri.parse("package:${context.packageName}")
                                        }
                                    )
                                } catch (_: Exception) {}
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("battery_optimization_btn")
                    ) {
                        Text(
                            text = "تفعيل",
                            color = SoftTheme.MintTeal,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryKeyValueRow(
    label: String,
    value: String,
    valueColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = SoftTheme.SoftGray,
            fontSize = 12.sp
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            color = valueColor,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}
