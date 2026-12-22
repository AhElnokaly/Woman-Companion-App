package com.example.ui.fetal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.SoftTheme
import java.util.Locale

@Composable
fun AddFetalGrowthDialog(
    initialWeek: Int,
    onDismiss: () -> Unit,
    onSave: (week: Int, weightGrams: Double, lengthCm: Double, notes: String?) -> Unit
) {
    var selectedWeek by remember { mutableIntStateOf(initialWeek.coerceIn(4, 42)) }
    var useKilograms by remember { mutableStateOf(initialWeek >= 28) }
    var weightInput by remember { mutableStateOf("") }
    var lengthInput by remember { mutableStateOf("") }
    var notesInput by remember { mutableStateOf("") }
    var userEditedWeight by remember { mutableStateOf(false) }
    var userEditedLength by remember { mutableStateOf(false) }
    var isErrorMsg by remember { mutableStateOf<String?>(null) }

    val expectedStd = remember(selectedWeek) { FetalStandardData.getStandardForWeek(selectedWeek) }
    val (p10, p90) = remember(selectedWeek) { FetalStandardData.getWeightRangeForWeek(selectedWeek) }

    LaunchedEffect(selectedWeek, useKilograms) {
        if (!userEditedWeight) {
            weightInput = if (useKilograms) {
                String.format(Locale.US, "%.2f", expectedStd.weightGrams / 1000.0)
            } else {
                expectedStd.weightGrams.toInt().toString()
            }
        }
        if (!userEditedLength) {
            lengthInput = expectedStd.lengthCm.toString()
        }
    }

    val rawWeight = weightInput.replace(",", ".").trim().toDoubleOrNull()
    val parsedWeightGrams = rawWeight?.let { if (useKilograms) it * 1000.0 else it }
    val parsedLengthCm = lengthInput.replace(",", ".").trim().toDoubleOrNull()

    val liveAssessment = remember(selectedWeek, parsedWeightGrams, parsedLengthCm) {
        if (parsedWeightGrams != null && parsedWeightGrams > 0.0) {
            FetalStandardData.assessFromWeight(
                week = selectedWeek,
                actualWeightGrams = parsedWeightGrams,
                actualLengthCm = parsedLengthCm?.takeIf { it > 0.0 }
            )
        } else null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "تسجيل فحص السونار والنمو 👶🏥",
                fontWeight = FontWeight.Bold,
                color = SoftTheme.TextWhite,
                fontSize = 18.sp,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Right
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                // Week Picker Slider
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("أسبوع الحمل:", style = MaterialTheme.typography.bodySmall, color = SoftTheme.SoftGray)
                        Text("الأسبوع $selectedWeek", fontWeight = FontWeight.Bold, color = SoftTheme.SoftPink)
                    }
                    Slider(
                        value = selectedWeek.toFloat(),
                        onValueChange = { selectedWeek = it.toInt() },
                        valueRange = 4f..42f,
                        steps = 37,
                        colors = SliderDefaults.colors(
                            thumbColor = SoftTheme.SoftPink,
                            activeTrackColor = SoftTheme.SoftPink,
                            inactiveTrackColor = SoftTheme.DeepSlate
                        )
                    )
                    Text(
                        text = "المتوقع للأسبوع $selectedWeek: ${FetalStandardData.formatWeightArabic(expectedStd.weightGrams)} (النطاق: ${FetalStandardData.formatWeightArabic(p10)} – ${FetalStandardData.formatWeightArabic(p90)})",
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftTheme.SoftGray,
                        fontSize = 11.sp
                    )
                }

                // Unit toggle (g / kg)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !useKilograms,
                        onClick = {
                            if (useKilograms) {
                                useKilograms = false
                                rawWeight?.let { weightInput = (it * 1000.0).toInt().toString() }
                            }
                        },
                        label = { Text("جرام (جم)", fontSize = 12.sp) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    )
                    FilterChip(
                        selected = useKilograms,
                        onClick = {
                            if (!useKilograms) {
                                useKilograms = true
                                rawWeight?.let { weightInput = String.format(Locale.US, "%.2f", it / 1000.0) }
                            }
                        },
                        label = { Text("كيلوجرام (كج)", fontSize = 12.sp) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    )
                }

                // Weight Input
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedTextField(
                        value = weightInput,
                        onValueChange = {
                            weightInput = it
                            userEditedWeight = true
                            isErrorMsg = null
                        },
                        label = { Text(if (useKilograms) "وزن الجنين (كج)" else "وزن الجنين (جم)", color = SoftTheme.SoftGray) },
                        placeholder = { Text(if (useKilograms) "مثال: 1.85" else "مثال: 650") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("baby_weight_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = SoftTheme.TextWhite,
                            unfocusedTextColor = SoftTheme.TextWhite,
                            focusedBorderColor = SoftTheme.SoftPink,
                            unfocusedBorderColor = SoftTheme.DeepSlate
                        )
                    )
                    if (parsedLengthCm != null && parsedLengthCm > 0.0) {
                        val estimatedW = FetalStandardData.estimateWeightFromLength(selectedWeek, parsedLengthCm)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "💡 تقدير الوزن من الطول (نمو حجمي): ${FetalStandardData.formatWeightArabic(estimatedW)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = SoftTheme.MintTeal,
                                fontSize = 10.sp
                            )
                            TextButton(
                                onClick = {
                                    userEditedWeight = true
                                    weightInput = if (useKilograms) {
                                        String.format(Locale.US, "%.2f", estimatedW / 1000.0)
                                    } else {
                                        estimatedW.toInt().toString()
                                    }
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("تعبئة", color = SoftTheme.SoftPink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Length Input
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedTextField(
                        value = lengthInput,
                        onValueChange = {
                            lengthInput = it
                            userEditedLength = true
                            isErrorMsg = null
                        },
                        label = { Text("طول الجنين (سم)", color = SoftTheme.SoftGray) },
                        placeholder = { Text("مثال: 28.0") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("baby_length_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = SoftTheme.TextWhite,
                            unfocusedTextColor = SoftTheme.TextWhite,
                            focusedBorderColor = SoftTheme.SoftPink,
                            unfocusedBorderColor = SoftTheme.DeepSlate
                        )
                    )
                    if (parsedWeightGrams != null && parsedWeightGrams > 0.0) {
                        val estimatedL = FetalStandardData.estimateLengthFromWeight(selectedWeek, parsedWeightGrams)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "💡 تقدير الطول من الوزن: $estimatedL سم",
                                style = MaterialTheme.typography.bodySmall,
                                color = SoftTheme.MintTeal,
                                fontSize = 10.sp
                            )
                            TextButton(
                                onClick = {
                                    userEditedLength = true
                                    lengthInput = estimatedL.toString()
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("تعبئة", color = SoftTheme.SoftPink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Live Assessment Preview Card
                if (liveAssessment != null) {
                    val sign = if (liveAssessment.deviationPercent > 0) "+" else ""
                    val devStr = "$sign${String.format(Locale.US, "%.1f", liveAssessment.deviationPercent)}%"
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SoftTheme.DeepSlate, RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "${liveAssessment.weightMatchedStandard.icon} ما شاء الله! وزنه يعادل حجم: ${liveAssessment.weightMatchedStandard.fruitComparison}",
                            fontWeight = FontWeight.Bold,
                            color = SoftTheme.SoftPink,
                            fontSize = 12.sp
                        )
                        Text(
                            text = "المتوقع: ${FetalStandardData.formatWeightArabic(liveAssessment.expectedWeightGrams)} ($devStr) • ${liveAssessment.percentileBand.shortLabel}",
                            color = if (liveAssessment.percentileBand.isWithinNormal) SoftTheme.MintTeal else SoftTheme.GoldFasting,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "التقدير عند الولادة (الأسبوع 40): ~${FetalStandardData.formatWeightArabic(liveAssessment.projectedBirthWeightGrams)}",
                            color = SoftTheme.TextWhite.copy(alpha = 0.85f),
                            fontSize = 11.sp
                        )
                    }
                }

                // Notes Input
                OutlinedTextField(
                    value = notesInput,
                    onValueChange = { notesInput = it },
                    label = { Text("ملاحظات الطبيب (اختياري)", color = SoftTheme.SoftGray) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("growth_notes_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = SoftTheme.TextWhite,
                        unfocusedTextColor = SoftTheme.TextWhite,
                        focusedBorderColor = SoftTheme.SoftPink,
                        unfocusedBorderColor = SoftTheme.DeepSlate
                    )
                )

                isErrorMsg?.let {
                    Text(it, color = Color.Red, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    var weight = parsedWeightGrams
                    var length = parsedLengthCm

                    if ((weight == null || weight <= 0.0) && (length == null || length <= 0.0)) {
                        isErrorMsg = "برجاء إدخال الوزن أو الطول ليتم الحساب والمقارنة تلقائياً."
                        return@Button
                    }

                    if ((length == null || length <= 0.0) && (weight != null && weight > 0.0)) {
                        length = FetalStandardData.estimateLengthFromWeight(selectedWeek, weight)
                    } else if ((weight == null || weight <= 0.0) && (length != null && length > 0.0)) {
                        weight = FetalStandardData.estimateWeightFromLength(selectedWeek, length)
                    }

                    if (weight != null && length != null) {
                        onSave(selectedWeek, weight, length, notesInput.ifBlank { null })
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = SoftTheme.SoftPink),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_add_growth_log")
            ) {
                Text("حفظ 💾", color = SoftTheme.DeepSlate, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("إلغاء", color = SoftTheme.SoftGray)
            }
        },
        containerColor = SoftTheme.CardSlate,
        shape = RoundedCornerShape(24.dp)
    )
}
