package com.example.ui.onboarding

import android.app.DatePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Done
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.GlassmorphicCard
import com.example.ui.SoftTheme
import com.example.ui.formatGregorianDate
import java.util.*

@Composable
fun StepCyclePregnancy(
    isPregnant: Boolean,
    onPregnantChange: (Boolean) -> Unit,
    lastPeriodDateMs: Long?,
    onLastPeriodDateChange: (Long?) -> Unit,
    lastPeriodEndDateMs: Long?,
    onLastPeriodEndDateChange: (Long?) -> Unit
) {
    val context = LocalContext.current

    GlassmorphicCard(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(2.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF00C0A5).copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("🤰", fontSize = 18.sp)
                }
                Column {
                    Text(
                        text = "تتبع الحمل والدورة الشهرية",
                        fontWeight = FontWeight.Bold,
                        color = SoftTheme.TextWhite,
                        fontSize = 16.sp
                    )
                    Text(
                        text = "حساب دقيق لأسابيع الحمل أو نافذة الخصوبة",
                        color = SoftTheme.SoftGray,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Compact Dual Mode Split Showcase Card
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = SoftTheme.DeepSlate.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = R.drawable.app_showcase_split_1783590277277),
                        contentDescription = "استعراض وضعي الدورة والحمل",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.78f)
                                    )
                                )
                            )
                    )
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("✨", fontSize = 16.sp)
                        Column {
                            Text(
                                text = "تطبيق واحد.. لرحلتين متكاملتين",
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                fontSize = 13.sp
                            )
                            Text(
                                text = "متابعة الدورة والخصوبة 🩸 أو رحلة الحمل 🤰",
                                color = SoftTheme.MintTeal,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Pregnancy Toggle Switch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(SoftTheme.DeepSlate.copy(alpha = 0.5f))
                    .border(1.dp, Color(0xFF00C0A5).copy(alpha = 0.3f), RoundedCornerShape(14.dp))
                    .clickable { onPregnantChange(!isPregnant) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "هل يوجد حمل حالياً؟ 🤰",
                        color = SoftTheme.TextWhite,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "تفعيل حاسبة الحمل وأدوات نمو الجنين اليومية",
                        color = SoftTheme.SoftGray,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Switch(
                    checked = isPregnant,
                    onCheckedChange = onPregnantChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF00C0A5),
                        checkedTrackColor = Color(0xFF80E0D2),
                        uncheckedThumbColor = SoftTheme.SoftGray,
                        uncheckedTrackColor = SoftTheme.DeepSlate
                    )
                )
            }

            // Last Period Date Picker
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = if (isPregnant) "بداية آخر دورة (لحساب موعد الولادة):" else "بداية آخر دورة شهرية:",
                    color = SoftTheme.TextWhite,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp
                )
                Button(
                    onClick = {
                        val calendar = Calendar.getInstance().apply {
                            if (lastPeriodDateMs != null) timeInMillis = lastPeriodDateMs
                        }
                        val dateDialog = DatePickerDialog(
                            context,
                            { _, y, m, d ->
                                val cal = Calendar.getInstance().apply {
                                    set(Calendar.YEAR, y)
                                    set(Calendar.MONTH, m)
                                    set(Calendar.DAY_OF_MONTH, d)
                                    set(Calendar.HOUR_OF_DAY, 0)
                                    set(Calendar.MINUTE, 0)
                                    set(Calendar.SECOND, 0)
                                    set(Calendar.MILLISECOND, 0)
                                }
                                onLastPeriodDateChange(cal.timeInMillis)
                                if (lastPeriodEndDateMs == null) {
                                    onLastPeriodEndDateChange(cal.timeInMillis + 5L * 24 * 60 * 60 * 1000)
                                }
                            },
                            calendar.get(Calendar.YEAR),
                            calendar.get(Calendar.MONTH),
                            calendar.get(Calendar.DAY_OF_MONTH)
                        )
                        dateDialog.datePicker.maxDate = System.currentTimeMillis()
                        dateDialog.datePicker.minDate = System.currentTimeMillis() - 300L * 24 * 60 * 60 * 1000
                        dateDialog.show()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SoftTheme.DeepSlate.copy(alpha = 0.6f),
                        contentColor = SoftTheme.TextWhite
                    ),
                    border = BorderStroke(1.dp, Color(0xFF00C0A5).copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("🗓️", fontSize = 16.sp)
                            Text(
                                text = if (lastPeriodDateMs != null) formatGregorianDate(lastPeriodDateMs) else "انقري لتحديد تاريخ بدء آخر دورة",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(Icons.Default.DateRange, contentDescription = null, tint = Color(0xFF00C0A5), modifier = Modifier.size(16.dp))
                    }
                }
            }

            // Last Period End Date Picker
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "انتهاء آخر دورة (اختياري):",
                    color = SoftTheme.TextWhite,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp
                )
                Button(
                    onClick = {
                        val calendar = Calendar.getInstance().apply {
                            if (lastPeriodEndDateMs != null) timeInMillis = lastPeriodEndDateMs
                        }
                        val dateDialog = DatePickerDialog(
                            context,
                            { _, y, m, d ->
                                val cal = Calendar.getInstance().apply {
                                    set(Calendar.YEAR, y)
                                    set(Calendar.MONTH, m)
                                    set(Calendar.DAY_OF_MONTH, d)
                                    set(Calendar.HOUR_OF_DAY, 0)
                                    set(Calendar.MINUTE, 0)
                                    set(Calendar.SECOND, 0)
                                    set(Calendar.MILLISECOND, 0)
                                }
                                onLastPeriodEndDateChange(cal.timeInMillis)
                            },
                            calendar.get(Calendar.YEAR),
                            calendar.get(Calendar.MONTH),
                            calendar.get(Calendar.DAY_OF_MONTH)
                        )
                        dateDialog.datePicker.maxDate = System.currentTimeMillis()
                        dateDialog.datePicker.minDate = System.currentTimeMillis() - 300L * 24 * 60 * 60 * 1000
                        dateDialog.show()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SoftTheme.DeepSlate.copy(alpha = 0.6f),
                        contentColor = SoftTheme.TextWhite
                    ),
                    border = BorderStroke(1.dp, Color(0xFF00C0A5).copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("🏁", fontSize = 16.sp)
                            Text(
                                text = if (lastPeriodEndDateMs != null) formatGregorianDate(lastPeriodEndDateMs) else "انقري لتحديد تاريخ انتهاء الدورة",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(Icons.Default.Done, contentDescription = null, tint = Color(0xFF00C0A5), modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}
