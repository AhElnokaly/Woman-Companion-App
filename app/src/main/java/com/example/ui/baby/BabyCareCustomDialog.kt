package com.example.ui.baby

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.ui.SoftTheme

enum class CustomBabyCareType {
    FORMULA,
    SLEEP,
    SOLID_MEAL
}

@Composable
fun CustomBabyCareDialog(
    initialType: CustomBabyCareType = CustomBabyCareType.FORMULA,
    onDismiss: () -> Unit,
    onSave: (
        careType: String,
        durationMinutes: Int?,
        amountMl: Int?,
        notes: String?
    ) -> Unit
) {
    var selectedType by remember { mutableStateOf(initialType) }
    var formulaMlInput by remember { mutableStateOf("120") }
    var sleepMinutesInput by remember { mutableStateOf("45") }
    var mealNotesInput by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Card(
                colors = CardDefaults.cardColors(containerColor = SoftTheme.CardBg),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, SoftTheme.CardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "تسجيل مخصص في روتين الطفل ⚙️",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = SoftTheme.TextPrimary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val tabs = listOf(
                            CustomBabyCareType.FORMULA to "ببرونة 🍼",
                            CustomBabyCareType.SLEEP to "نوم 🌙",
                            CustomBabyCareType.SOLID_MEAL to "وجبة 🥣"
                        )
                        tabs.forEach { (type, label) ->
                            val selected = selectedType == type
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) SoftTheme.EmeraldPrimary else SoftTheme.CanvasBg,
                                border = BorderStroke(1.dp, if (selected) SoftTheme.EmeraldPrimary else SoftTheme.CardBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        selectedType = type
                                        showError = false
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(6.dp)) {
                                    Text(
                                        text = label,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) Color.White else SoftTheme.TextPrimary
                                    )
                                }
                            }
                        }
                    }

                    when (selectedType) {
                        CustomBabyCareType.FORMULA -> {
                            Text(
                                text = "اختاري أو اكتبي كمية الحليب (مل):",
                                fontSize = 12.sp,
                                color = SoftTheme.TextSecondaryMuted,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(60, 90, 120, 150).forEach { ml ->
                                    FilterChip(
                                        selected = formulaMlInput == ml.toString(),
                                        onClick = { formulaMlInput = ml.toString(); showError = false },
                                        label = { Text("$ml", fontSize = 11.sp) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = formulaMlInput,
                                onValueChange = { formulaMlInput = it.filter { ch -> ch.isDigit() }; showError = false },
                                label = { Text("الكمية بالمليلتر (مل)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("custom_formula_ml_input")
                            )
                        }

                        CustomBabyCareType.SLEEP -> {
                            Text(
                                text = "مدة النوم (بالدقائق):",
                                fontSize = 12.sp,
                                color = SoftTheme.TextSecondaryMuted,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(30 to "30د", 60 to "1س", 90 to "1.5س", 120 to "2س").forEach { (mins, title) ->
                                    FilterChip(
                                        selected = sleepMinutesInput == mins.toString(),
                                        onClick = { sleepMinutesInput = mins.toString(); showError = false },
                                        label = { Text(title, fontSize = 11.sp) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = sleepMinutesInput,
                                onValueChange = { sleepMinutesInput = it.filter { ch -> ch.isDigit() }; showError = false },
                                label = { Text("مدة النوم (دقيقة)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("custom_sleep_minutes_input")
                            )
                        }

                        CustomBabyCareType.SOLID_MEAL -> {
                            Text(
                                text = "سجلي نوع الوجبة التكميلية:",
                                fontSize = 12.sp,
                                color = SoftTheme.TextSecondaryMuted,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("خضار مهروس", "شوفان/سيريلاك", "فاكهة مهروسة").forEach { preset ->
                                    FilterChip(
                                        selected = mealNotesInput == preset,
                                        onClick = { mealNotesInput = preset; showError = false },
                                        label = { Text(preset, fontSize = 10.sp) },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = mealNotesInput,
                                onValueChange = { mealNotesInput = it; showError = false },
                                label = { Text("وصف الوجبة / الكمية") },
                                placeholder = { Text("مثال: مهروس كوسة وجزر - 3 ملاعق") },
                                maxLines = 2,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("custom_solid_meal_input")
                            )
                        }
                    }

                    if (showError) {
                        Text(
                            text = "يرجى إدخال قيمة صحيحة قبل الحفظ.",
                            color = SoftTheme.RedDanger,
                            fontSize = 12.sp
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text("إلغاء", color = SoftTheme.TextSecondaryMuted)
                        }
                        Button(
                            onClick = {
                                when (selectedType) {
                                    CustomBabyCareType.FORMULA -> {
                                        val ml = formulaMlInput.toIntOrNull()
                                        if (ml == null || ml <= 0) {
                                            showError = true
                                        } else {
                                            onSave("FEED_FORMULA", null, ml, "ببرونة $ml مل")
                                        }
                                    }
                                    CustomBabyCareType.SLEEP -> {
                                        val mins = sleepMinutesInput.toIntOrNull()
                                        if (mins == null || mins <= 0) {
                                            showError = true
                                        } else {
                                            onSave("SLEEP", mins, null, "نوم ($mins دقيقة)")
                                        }
                                    }
                                    CustomBabyCareType.SOLID_MEAL -> {
                                        val note = mealNotesInput.trim()
                                        if (note.isBlank()) {
                                            showError = true
                                        } else {
                                            onSave("FEED_SOLID", null, null, note)
                                        }
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = SoftTheme.EmeraldPrimary),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("save_custom_baby_care_button")
                        ) {
                            Text("حفظ ✅", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
