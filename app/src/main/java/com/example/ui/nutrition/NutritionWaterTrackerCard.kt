package com.example.ui.nutrition

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.SoftTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NutritionWaterTrackerCard(
    currentWaterAmount: Int,
    targetWater: Int,
    extraWeatherWaterMl: Int,
    onAddWater: (Int) -> Unit,
    onResetWater: () -> Unit,
    modifier: Modifier = Modifier,
    foodHydrationMl: Int = 0,
    lastAddedWaterMl: Int? = null,
    onUndoLastWater: () -> Unit = {}
) {
    var showCustomCupDialog by remember { mutableStateOf(false) }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = SoftTheme.CardSlate),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, SoftTheme.CardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "💧 تتبع شرب المياه",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = SoftTheme.TextWhite
                )
                if (extraWeatherWaterMl > 0) {
                    Surface(
                        color = SoftTheme.MintTeal.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "☀️ +$extraWeatherWaterMl مل للطقس",
                            color = SoftTheme.MintTeal,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            if (foodHydrationMl > 0) {
                Surface(
                    color = SoftTheme.SoftTeal.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, SoftTheme.SoftTeal.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = "🥗 منه +$foodHydrationMl مل من المشروبات والأغذية",
                        color = SoftTheme.SoftTeal,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Glass graphic with progress
            val fraction = if (targetWater > 0) (currentWaterAmount.toFloat() / targetWater.toFloat()).coerceIn(0f, 1f) else 0f
            Box(
                modifier = Modifier
                    .size(130.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(SoftTheme.DeepSlate)
                    .drawBehind {
                        val height = size.height * fraction
                        drawRect(
                            color = SoftTheme.SoftTeal.copy(alpha = 0.6f),
                            topLeft = Offset(0f, size.height - height),
                            size = Size(size.width, height)
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$currentWaterAmount / $targetWater مل",
                        style = MaterialTheme.typography.titleMedium,
                        color = SoftTheme.TextWhite,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${(fraction * 100).toInt()}% مكتمل",
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftTheme.SoftGray
                    )
                }
            }

            // Buttons for quick add + custom cup + reset
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = { onAddWater(250) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("add_water_250"),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SoftTheme.SoftTeal)
                ) {
                    Text("+٢٥٠ مل 🥛", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = { onAddWater(500) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("add_water_500"),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SoftTheme.MintTeal)
                ) {
                    Text("+٥٠٠ مل 🍶", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { showCustomCupDialog = true },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("add_water_custom"),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                    border = BorderStroke(1.dp, SoftTheme.SoftTeal.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = SoftTheme.TextWhite)
                ) {
                    Text("+ مخصص 🥤", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                IconButton(
                    onClick = onResetWater,
                    modifier = Modifier
                        .background(SoftTheme.DeepSlate, CircleShape)
                        .testTag("reset_water_btn")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "إعادة تعيين", tint = SoftTheme.RedDanger)
                }
            }

            if (lastAddedWaterMl != null && currentWaterAmount > 0) {
                OutlinedButton(
                    onClick = onUndoLastWater,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("undo_last_water_btn"),
                    border = BorderStroke(1.dp, SoftTheme.SoftGray.copy(alpha = 0.35f)),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = SoftTheme.SoftGray)
                ) {
                    Text(
                        text = "↩️ تراجع عن آخر كوب (-$lastAddedWaterMl مل)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }

    if (showCustomCupDialog) {
        var customAmountText by remember { mutableStateOf("330") }
        val parsedAmount = customAmountText.trim().toIntOrNull()
        val isValid = parsedAmount != null && parsedAmount in 10..3000
        val presets = listOf(200, 330, 750, 1000)

        AlertDialog(
            onDismissRequest = { showCustomCupDialog = false },
            containerColor = SoftTheme.CardSlate,
            title = {
                Text(
                    text = "إضافة كمية ماء مخصصة 🥤",
                    color = SoftTheme.TextWhite,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "اختاري سعة جاهزة أو اكتبي الكمية بالملليلتر:",
                        color = SoftTheme.SoftGray,
                        fontSize = 12.sp
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        presets.forEach { ml ->
                            val selected = parsedAmount == ml
                            FilterChip(
                                selected = selected,
                                onClick = { customAmountText = ml.toString() },
                                label = { Text("$ml مل", fontWeight = FontWeight.Bold) },
                                modifier = Modifier.heightIn(min = 48.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SoftTheme.SoftTeal.copy(alpha = 0.25f),
                                    selectedLabelColor = SoftTheme.SoftTeal,
                                    labelColor = SoftTheme.TextWhite
                                )
                            )
                        }
                    }
                    OutlinedTextField(
                        value = customAmountText,
                        onValueChange = { input ->
                            customAmountText = input.filter { it.isDigit() }.take(4)
                        },
                        label = { Text("الكمية بالمل (10 - 3000)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = customAmountText.isNotEmpty() && !isValid,
                        supportingText = if (customAmountText.isNotEmpty() && !isValid) {
                            { Text("أدخلي رقماً بين 10 و 3000 مل", color = SoftTheme.RedDanger) }
                        } else null,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SoftTheme.SoftTeal,
                            unfocusedBorderColor = SoftTheme.SoftGray,
                            focusedTextColor = SoftTheme.TextWhite,
                            unfocusedTextColor = SoftTheme.TextWhite
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = isValid,
                    onClick = {
                        if (parsedAmount != null && parsedAmount in 10..3000) {
                            onAddWater(parsedAmount)
                            showCustomCupDialog = false
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SoftTheme.SoftTeal)
                ) {
                    Text("إضافة", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showCustomCupDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("إلغاء", color = SoftTheme.SoftGray)
                }
            }
        )
    }
}
