package com.example.ui.baby

import android.app.DatePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.BabyProfileEntity
import com.example.data.ComputedBabyVaccine
import com.example.ui.SoftTheme
import com.example.ui.formatGregorianDate
import java.util.Calendar

@Composable
fun AddOrEditBabyDialog(
    initialBaby: BabyProfileEntity? = null,
    defaultBabyName: String = "",
    defaultGender: String = "غير محدد",
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onSave: (
        name: String,
        gender: String,
        birthDateMillis: Long,
        birthWeightKg: Double?,
        birthLengthCm: Double?,
        birthHeadCm: Double?,
        deliveryMethod: String?
    ) -> Unit
) {
    val context = LocalContext.current
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf(initialBaby?.name ?: defaultBabyName) }
    var gender by remember { mutableStateOf(initialBaby?.gender ?: defaultGender) }
    var birthDateMillis by remember { mutableStateOf(initialBaby?.birthDateMillis ?: System.currentTimeMillis()) }
    var weightInput by remember { mutableStateOf(initialBaby?.birthWeightKg?.toString() ?: "") }
    var lengthInput by remember { mutableStateOf(initialBaby?.birthLengthCm?.toString() ?: "") }
    var headInput by remember { mutableStateOf(initialBaby?.birthHeadCircumferenceCm?.toString() ?: "") }
    var deliveryMethod by remember { mutableStateOf(initialBaby?.deliveryMethod ?: "طبيعي") }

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
                    modifier = Modifier
                        .padding(20.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = if (initialBaby == null) "إضافة بيانات المولود 👶✨" else "تعديل بيانات الطفل 👶",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = SoftTheme.TextPrimary
                    )

                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("اسم الطفل / اللقب المحبب") },
                        placeholder = { Text("مثال: آدم أو ليان") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("baby_name_input")
                    )

                    Text(
                        text = "نوع المولود:",
                        style = MaterialTheme.typography.labelMedium,
                        color = SoftTheme.TextSecondaryMuted,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf("ولد" to "ولد 👦", "بنت" to "بنت 👧").forEach { (value, label) ->
                            val selected = gender == value
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) SoftTheme.EmeraldPrimary else SoftTheme.CanvasBg,
                                border = BorderStroke(1.dp, if (selected) SoftTheme.EmeraldPrimary else SoftTheme.CardBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { gender = value }
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = label,
                                        color = if (selected) Color.White else SoftTheme.TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "تاريخ الميلاد (لحساب جدول التطعيمات المصري):",
                        style = MaterialTheme.typography.labelMedium,
                        color = SoftTheme.TextSecondaryMuted,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedButton(
                        onClick = {
                            val cal = Calendar.getInstance().apply { timeInMillis = birthDateMillis }
                            DatePickerDialog(
                                context,
                                { _, y, m, d ->
                                    val picked = Calendar.getInstance().apply {
                                        set(Calendar.YEAR, y)
                                        set(Calendar.MONTH, m)
                                        set(Calendar.DAY_OF_MONTH, d)
                                        set(Calendar.HOUR_OF_DAY, 0)
                                        set(Calendar.MINUTE, 0)
                                        set(Calendar.SECOND, 0)
                                        set(Calendar.MILLISECOND, 0)
                                    }
                                    birthDateMillis = picked.timeInMillis
                                },
                                cal.get(Calendar.YEAR),
                                cal.get(Calendar.MONTH),
                                cal.get(Calendar.DAY_OF_MONTH)
                            ).apply {
                                datePicker.maxDate = System.currentTimeMillis()
                            }.show()
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("baby_birthdate_picker")
                    ) {
                        Icon(Icons.Default.DateRange, contentDescription = null, tint = SoftTheme.EmeraldPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = formatGregorianDate(birthDateMillis),
                            color = SoftTheme.TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = weightInput,
                            onValueChange = { weightInput = it },
                            label = { Text("وزن الولادة (كجم)") },
                            placeholder = { Text("3.2") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = lengthInput,
                            onValueChange = { lengthInput = it },
                            label = { Text("الطول (سم)") },
                            placeholder = { Text("50") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = headInput,
                        onValueChange = { headInput = it },
                        label = { Text("محيط الرأس عند الولادة (سم - اختياري)") },
                        placeholder = { Text("34.5") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf("طبيعي" to "ولادة طبيعية", "قيصري" to "ولادة قيصرية").forEach { (value, label) ->
                            val selected = deliveryMethod == value
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) SoftTheme.SoftPink else SoftTheme.CanvasBg,
                                border = BorderStroke(1.dp, if (selected) SoftTheme.SoftPink else SoftTheme.CardBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { deliveryMethod = value }
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(8.dp)) {
                                    Text(
                                        text = label,
                                        color = if (selected) Color.White else SoftTheme.TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("إلغاء", color = SoftTheme.TextSecondaryMuted)
                        }
                        Button(
                            onClick = {
                                onSave(
                                    name.ifBlank { "طفلي" },
                                    gender,
                                    birthDateMillis,
                                    weightInput.replace(",", ".").toDoubleOrNull(),
                                    lengthInput.replace(",", ".").toDoubleOrNull(),
                                    headInput.replace(",", ".").toDoubleOrNull(),
                                    deliveryMethod
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = SoftTheme.EmeraldPrimary),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("save_baby_profile_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("حفظ ✅", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (initialBaby != null && onDelete != null) {
                        HorizontalDivider(color = SoftTheme.CardBorder)
                        if (!showDeleteConfirm) {
                            OutlinedButton(
                                onClick = { showDeleteConfirm = true },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = SoftTheme.RedDanger),
                                border = BorderStroke(1.dp, SoftTheme.RedDanger.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("delete_baby_profile_button")
                            ) {
                                Text("حذف ملف ${initialBaby.name} 🗑️", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        } else {
                            Surface(
                                color = SoftTheme.RedDanger.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, SoftTheme.RedDanger.copy(alpha = 0.4f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "هل أنتِ متأكدة من حذف ملف ${initialBaby.name}؟ سيتم مسح سجلات تطعيماته ونموه ولن يمكن التراجع.",
                                        fontSize = 12.sp,
                                        color = SoftTheme.RedDanger,
                                        fontWeight = FontWeight.SemiBold,
                                        lineHeight = 18.sp
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        OutlinedButton(
                                            onClick = { showDeleteConfirm = false },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Text("تراجع", color = SoftTheme.TextPrimary, fontSize = 12.sp)
                                        }
                                        Button(
                                            onClick = onDelete,
                                            colors = ButtonDefaults.buttonColors(containerColor = SoftTheme.RedDanger),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("confirm_delete_baby_profile_button")
                                        ) {
                                            Text("تأكيد الحذف", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RecordVaccineDialog(
    item: ComputedBabyVaccine,
    onDismiss: () -> Unit,
    onSave: (
        isTaken: Boolean,
        takenDateMillis: Long?,
        healthUnitName: String?,
        sideEffectsNotes: String?,
        reminderEnabled: Boolean
    ) -> Unit
) {
    val context = LocalContext.current
    var isTaken by remember { mutableStateOf(item.record?.isTaken ?: false) }
    var takenDateMillis by remember { mutableStateOf(item.record?.takenDateMillis ?: System.currentTimeMillis()) }
    var healthUnit by remember { mutableStateOf(item.record?.healthUnitName ?: "") }
    var notes by remember { mutableStateOf(item.record?.sideEffectsNotes ?: "") }
    var reminderEnabled by remember { mutableStateOf(item.record?.reminderEnabled ?: true) }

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
                    modifier = Modifier
                        .padding(20.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = item.def.titleAr,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = SoftTheme.TextPrimary
                    )
                    Text(
                        text = "${item.def.stageGroupAr} • ${item.def.routeAr}",
                        style = MaterialTheme.typography.labelMedium,
                        color = SoftTheme.EmeraldPrimary,
                        fontWeight = FontWeight.Bold
                    )

                    Surface(
                        color = SoftTheme.CanvasBg,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, SoftTheme.CardBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = item.def.descriptionAr,
                                style = MaterialTheme.typography.bodySmall,
                                color = SoftTheme.TextPrimary,
                                lineHeight = 18.sp
                            )
                            Text(
                                text = "💡 نصيحة بعد التطعيم: ${item.def.afterCareTipsAr}",
                                style = MaterialTheme.typography.bodySmall,
                                color = SoftTheme.SoftPink,
                                lineHeight = 18.sp
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(SoftTheme.MintAccent)
                            .clickable { isTaken = !isTaken }
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isTaken) "تم أخذ هذا التطعيم ✅" else "هل أخذ الطفل هذا التطعيم؟",
                            fontWeight = FontWeight.Bold,
                            color = SoftTheme.TextPrimary,
                            fontSize = 14.sp
                        )
                        Switch(
                            checked = isTaken,
                            onCheckedChange = { isTaken = it },
                            modifier = Modifier.testTag("vaccine_taken_switch")
                        )
                    }

                    if (isTaken) {
                        OutlinedButton(
                            onClick = {
                                val cal = Calendar.getInstance().apply { timeInMillis = takenDateMillis }
                                DatePickerDialog(
                                    context,
                                    { _, y, m, d ->
                                        val picked = Calendar.getInstance().apply {
                                            set(Calendar.YEAR, y)
                                            set(Calendar.MONTH, m)
                                            set(Calendar.DAY_OF_MONTH, d)
                                            set(Calendar.HOUR_OF_DAY, 12)
                                        }
                                        takenDateMillis = picked.timeInMillis
                                    },
                                    cal.get(Calendar.YEAR),
                                    cal.get(Calendar.MONTH),
                                    cal.get(Calendar.DAY_OF_MONTH)
                                ).apply {
                                    datePicker.maxDate = System.currentTimeMillis()
                                }.show()
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.DateRange, contentDescription = null, tint = SoftTheme.EmeraldPrimary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "تاريخ التطعيم الفعلي: ${formatGregorianDate(takenDateMillis)}",
                                color = SoftTheme.TextPrimary
                            )
                        }

                        OutlinedTextField(
                            value = healthUnit,
                            onValueChange = { healthUnit = it },
                            label = { Text("مكتب الصحة / العيادة (اختياري)") },
                            placeholder = { Text("مثال: مكتب صحة الدقي / المصل واللقاح") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else if (item.def.isCompulsory) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { reminderEnabled = !reminderEnabled }
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "تفعيل تنبيهات الموعد 🔔",
                                color = SoftTheme.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Switch(
                                checked = reminderEnabled,
                                onCheckedChange = { reminderEnabled = it }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("ملاحظات / أعراض بعد التطعيم") },
                        placeholder = { Text("مثال: سخونية بسيطة ليوم واحد، كمادات فاترة") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("إلغاء", color = SoftTheme.TextSecondaryMuted)
                        }
                        Button(
                            onClick = {
                                onSave(isTaken, takenDateMillis, healthUnit, notes, reminderEnabled)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = SoftTheme.EmeraldPrimary),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("save_vaccine_status_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("حفظ التطعيم", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AddBabyGrowthDialog(
    onDismiss: () -> Unit,
    onSave: (dateMillis: Long, weightKg: Double?, lengthCm: Double?, headCm: Double?, notes: String?) -> Unit
) {
    val context = LocalContext.current
    var dateMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    var weight by remember { mutableStateOf("") }
    var length by remember { mutableStateOf("") }
    var head by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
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
                    modifier = Modifier
                        .padding(20.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "تسجيل قياس نمو جديد 📏👶",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = SoftTheme.TextPrimary
                    )

                    OutlinedButton(
                        onClick = {
                            val cal = Calendar.getInstance().apply { timeInMillis = dateMillis }
                            DatePickerDialog(
                                context,
                                { _, y, m, d ->
                                    val picked = Calendar.getInstance().apply {
                                        set(Calendar.YEAR, y)
                                        set(Calendar.MONTH, m)
                                        set(Calendar.DAY_OF_MONTH, d)
                                        set(Calendar.HOUR_OF_DAY, 12)
                                    }
                                    dateMillis = picked.timeInMillis
                                },
                                cal.get(Calendar.YEAR),
                                cal.get(Calendar.MONTH),
                                cal.get(Calendar.DAY_OF_MONTH)
                            ).apply {
                                datePicker.maxDate = System.currentTimeMillis()
                            }.show()
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.DateRange, contentDescription = null, tint = SoftTheme.EmeraldPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("التاريخ: ${formatGregorianDate(dateMillis)}", color = SoftTheme.TextPrimary)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = weight,
                            onValueChange = { weight = it; showError = false },
                            label = { Text("الوزن (كجم)") },
                            placeholder = { Text("5.8") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("baby_growth_weight_input")
                        )
                        OutlinedTextField(
                            value = length,
                            onValueChange = { length = it; showError = false },
                            label = { Text("الطول (سم)") },
                            placeholder = { Text("61.5") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("baby_growth_length_input")
                        )
                    }

                    OutlinedTextField(
                        value = head,
                        onValueChange = { head = it; showError = false },
                        label = { Text("محيط الرأس (سم - اختياري)") },
                        placeholder = { Text("40.2") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("ملاحظات الطبيب (اختياري)") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (showError) {
                        Text(
                            text = "يرجى إدخال قيمة واحدة على الأقل (الوزن أو الطول أو محيط الرأس).",
                            color = SoftTheme.RedDanger,
                            fontSize = 12.sp
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("إلغاء", color = SoftTheme.TextSecondaryMuted)
                        }
                        Button(
                            onClick = {
                                val w = weight.replace(",", ".").toDoubleOrNull()
                                val l = length.replace(",", ".").toDoubleOrNull()
                                val h = head.replace(",", ".").toDoubleOrNull()
                                if (w == null && l == null && h == null) {
                                    showError = true
                                } else {
                                    onSave(dateMillis, w, l, h, notes)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = SoftTheme.EmeraldPrimary),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("save_baby_growth_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("حفظ القياس", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
