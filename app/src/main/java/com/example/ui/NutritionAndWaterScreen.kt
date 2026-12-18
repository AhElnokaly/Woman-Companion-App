package com.example.ui

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.EgyptianFoodRepository
import com.example.data.NutritionLog
import com.example.ui.components.NutritionSkeletonLoader
import com.example.ui.nutrition.NutritionAddMealDialog
import com.example.ui.nutrition.NutritionCalorieTargetCard
import com.example.ui.nutrition.NutritionNutrientBalanceCard
import com.example.ui.nutrition.NutritionWaterTrackerCard
import com.example.ui.pregnancy.EgyptianFoodSearchWidget
import com.example.viewmodel.WomanCompanionViewModel
import kotlinx.coroutines.launch

@Composable
fun NutritionAndWaterScreen(
    viewModel: WomanCompanionViewModel
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val waterLog by viewModel.todayWaterLogState.collectAsStateWithLifecycle()
    val nutritionLogs by viewModel.todayNutritionLogsState.collectAsStateWithLifecycle()
    val isNutritionDataLoaded by viewModel.isNutritionDataLoaded.collectAsStateWithLifecycle()
    val weatherInfo by viewModel.weatherState.collectAsStateWithLifecycle()
    val lastWaterAddedMl by viewModel.lastWaterAddedMlState.collectAsStateWithLifecycle()
    val favoriteFoods by viewModel.favoriteFoods.collectAsStateWithLifecycle()
    val foodLogCounts by viewModel.foodLogCounts.collectAsStateWithLifecycle()

    val extraWeatherWaterMl = weatherInfo?.extraWaterMl ?: 0
    val targetWater = viewModel.getWaterTarget()
    val calorieGoal = viewModel.getCalorieTarget()

    var showAddMealDialog by remember { mutableStateOf(false) }
    var editingMeal by remember { mutableStateOf<NutritionLog?>(null) }
    var mealPendingWaterDelete by remember { mutableStateOf<NutritionLog?>(null) }

    val currentWaterAmount = waterLog?.amountMl ?: 0
    val foodHydrationMl = remember(nutritionLogs) { nutritionLogs.sumOf { it.waterBenefitMl } }

    val quickMeals = remember(favoriteFoods, foodLogCounts) {
        val ranked = EgyptianFoodRepository.presetFoods
            .filter { favoriteFoods.contains(it.name) || (foodLogCounts[it.name] ?: 0) > 0 }
            .sortedWith(
                compareByDescending<com.example.data.EgyptianFoodEntity> { favoriteFoods.contains(it.name) }
                    .thenByDescending { foodLogCounts[it.name] ?: 0 }
            )
            .take(6)

        if (ranked.isNotEmpty()) {
            ranked
        } else {
            val defaultKeywords = listOf("بيض", "زبادي", "سلطة", "فول")
            val starterPicks = defaultKeywords.mapNotNull { kw ->
                EgyptianFoodRepository.presetFoods.firstOrNull { it.name.contains(kw) }
            }.distinctBy { it.id }
            if (starterPicks.size >= 4) starterPicks.take(4) else EgyptianFoodRepository.presetFoods.take(4)
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(modifier = Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = isNutritionDataLoaded,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
                label = "nutrition_load_transition"
            ) { loaded ->
                if (!loaded) {
                    NutritionSkeletonLoader(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        contentPadding = PaddingValues(bottom = 96.dp)
                    ) {
                        item {
                            Text(
                                text = "الغذاء والماء اليومي 🥗🥤",
                                style = MaterialTheme.typography.titleLarge,
                                color = SoftTheme.SoftPink,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "موازنة السعرات والعناصر الأساسية لصحتكِ وجنينكِ",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SoftTheme.SoftGray
                            )
                        }

                        // Water tracker card
                        item {
                            NutritionWaterTrackerCard(
                                currentWaterAmount = currentWaterAmount,
                                targetWater = targetWater,
                                extraWeatherWaterMl = extraWeatherWaterMl,
                                onAddWater = { amount -> viewModel.addWater(amount) },
                                onResetWater = { viewModel.resetTodayWater() },
                                foodHydrationMl = foodHydrationMl,
                                lastAddedWaterMl = lastWaterAddedMl,
                                onUndoLastWater = { viewModel.undoLastWater() }
                            )
                        }

                        // Calorie Target Card
                        item {
                            val totalCaloriesConsumed = nutritionLogs.sumOf { it.calories }
                            NutritionCalorieTargetCard(
                                totalCaloriesConsumed = totalCaloriesConsumed,
                                calorieGoal = calorieGoal
                            )
                        }

                        // Detailed Nutrient Balance Card
                        item {
                            NutritionNutrientBalanceCard(
                                nutrientTargets = viewModel.getNutrientTargets(),
                                nutritionLogs = nutritionLogs
                            )
                        }

                        // Live Nutrient Simulator
                        item {
                            LiveNutrientSimulatorWidget(viewModel = viewModel)
                        }

                        // Smart Nutrition Advisor
                        item {
                            SmartNutritionAdvisorCard(viewModel = viewModel)
                        }

                        // Iron & Calcium Absorption Alert
                        item {
                            val hasHighIron = nutritionLogs.any { it.ironMg >= 2.0 } || nutritionLogs.any { meal ->
                                val desc = meal.description
                                desc.contains("كبدة") || desc.contains("سبانخ") || desc.contains("لحم") || desc.contains("عدس") || desc.contains("ملوخية")
                            }
                            val hasHighCalciumOrTea = nutritionLogs.any { it.calciumMg >= 100.0 } || nutritionLogs.any { meal ->
                                val desc = meal.description
                                desc.contains("حليب") || desc.contains("لبن") || desc.contains("جبن") || desc.contains("شاي") || desc.contains("قهوة")
                            }

                            if (hasHighIron && hasHighCalciumOrTea) {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = SoftTheme.GoldFasting.copy(alpha = 0.15f)),
                                    shape = RoundedCornerShape(20.dp),
                                    border = BorderStroke(1.dp, SoftTheme.GoldFasting)
                                ) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text("⚠️", fontSize = 22.sp)
                                            Text(
                                                "تنبيه امتصاص الحديد والكالسيوم",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = SoftTheme.TextWhite
                                            )
                                        }
                                        Text(
                                            "لاحظنا وجود وجبة غنية بالحديد مع مصادر للكالسيوم أو الشاي/القهوة. الفصل بين مصادر الحديد (كاللحوم والسبانخ والعدس والملوخية) ومصادر الكالسيوم أو الكافيين (كالألبان والجبن والشاي) بمسافة 1.5 - 2 ساعة يضاعف امتصاص جسمكِ للحديد لتفادي فقر الدم والأنيميا!",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SoftTheme.TextWhite,
                                            lineHeight = 18.sp
                                        )
                                    }
                                }
                            }
                        }

                        // Egyptian Food Search Widget
                        item {
                            EgyptianFoodSearchWidget(viewModel = viewModel)
                        }

                        // Quick Favorite / Frequent Meals Strip
                        if (quickMeals.isNotEmpty()) {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "⚡ وجباتي المفضلة / السريعة",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = SoftTheme.MintTeal
                                    )
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        items(quickMeals, key = { it.id }) { food ->
                                            val count = foodLogCounts[food.name] ?: 0
                                            OutlinedButton(
                                                onClick = {
                                                    val mealTypeLabel = if (food.category == "drink" || food.category == "herb") "مشروب" else "وجبة مصرية"
                                                    viewModel.addNutritionMeal(
                                                        mealType = mealTypeLabel,
                                                        description = food.name,
                                                        calories = food.calories,
                                                        iron = food.ironMg,
                                                        folate = food.vitaminB_Mg * 100.0,
                                                        calcium = food.calciumMg,
                                                        omega3 = food.vitaminD_Mcg * 0.1,
                                                        protein = food.protein,
                                                        carbs = food.carbs,
                                                        fat = food.fat,
                                                        sugar = food.sugarG,
                                                        fiber = food.fiberG,
                                                        waterBenefit = food.waterBenefitMl,
                                                        potassium = food.potassiumMg,
                                                        sodium = food.sodiumMg,
                                                        magnesium = food.magnesiumMg,
                                                        vitaminC = food.vitaminC_Mg,
                                                        vitaminA = food.vitaminA_Mcg
                                                    )
                                                    Toast.makeText(
                                                        context,
                                                        "تمت إضافة ${food.name} بضغطة واحدة ✓",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                },
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("quick_meal_${food.id}"),
                                                shape = RoundedCornerShape(14.dp),
                                                border = BorderStroke(1.dp, SoftTheme.MintTeal.copy(alpha = 0.45f)),
                                                colors = ButtonDefaults.outlinedButtonColors(
                                                    containerColor = SoftTheme.CardSlate,
                                                    contentColor = SoftTheme.TextWhite
                                                ),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                            ) {
                                                Column(horizontalAlignment = Alignment.Start) {
                                                    Text(
                                                        text = if (favoriteFoods.contains(food.name)) "⭐ ${food.name}" else "+ ${food.name}",
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = SoftTheme.TextWhite
                                                    )
                                                    Text(
                                                        text = if (count > 0) "${food.calories} سعرة • ${count}×" else "${food.calories} سعرة",
                                                        fontSize = 10.sp,
                                                        color = SoftTheme.MintTeal
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Today Meals Section Header
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "وجبات اليوم 🥘",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = SoftTheme.TextWhite
                                )

                                Button(
                                    onClick = {
                                        editingMeal = null
                                        showAddMealDialog = true
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = SoftTheme.SoftPink),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("add_meal_btn")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("إضافة وجبة", fontSize = 12.sp)
                                }
                            }
                        }

                        if (nutritionLogs.isEmpty()) {
                            item {
                                Text(
                                    text = "لم يتم تسجيل أي وجبات اليوم بعد.",
                                    color = SoftTheme.SoftGray,
                                    style = MaterialTheme.typography.bodyMedium,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp)
                                )
                            }
                        } else {
                            items(nutritionLogs, key = { it.id }) { meal ->
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = SoftTheme.CardSlate),
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, SoftTheme.CardBorder),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            val typeLabel = when (meal.mealType) {
                                                "breakfast" -> "إفطار"
                                                "lunch" -> "غداء"
                                                "dinner" -> "عشاء"
                                                "وجبة مصرية" -> "وجبة مصرية"
                                                "وجبة" -> "وجبة"
                                                "مشروب" -> "مشروب"
                                                else -> "سناك / خفيف"
                                            }
                                            Text(
                                                text = "$typeLabel — ${meal.description}",
                                                fontWeight = FontWeight.Bold,
                                                color = SoftTheme.TextWhite
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Text("سعرات: ${meal.calories}", color = SoftTheme.SoftPink, fontSize = 12.sp)
                                                if (meal.ironMg > 0) Text("حديد: ${meal.ironMg} ملجم", color = SoftTheme.MintTeal, fontSize = 12.sp)
                                                if (meal.folateMcg > 0) Text("فوليك: ${meal.folateMcg} ميكروجم", color = SoftTheme.SoftTeal, fontSize = 12.sp)
                                            }
                                            if (meal.waterBenefitMl > 0) {
                                                Text(
                                                    text = "💧 ساهم بـ +${meal.waterBenefitMl} مل ماء",
                                                    color = SoftTheme.SoftTeal,
                                                    fontSize = 11.sp,
                                                    modifier = Modifier.padding(top = 2.dp)
                                                )
                                            }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = {
                                                    editingMeal = meal
                                                    showAddMealDialog = true
                                                },
                                                modifier = Modifier.testTag("edit_meal_${meal.id}")
                                            ) {
                                                Icon(Icons.Default.Edit, contentDescription = "تعديل", tint = SoftTheme.SoftTeal)
                                            }
                                            IconButton(
                                                onClick = {
                                                    if (meal.waterBenefitMl > 0) {
                                                        mealPendingWaterDelete = meal
                                                    } else {
                                                        viewModel.deleteNutritionMeal(meal, deductWaterBenefit = false)
                                                        coroutineScope.launch {
                                                            snackbarHostState.currentSnackbarData?.dismiss()
                                                            val res = snackbarHostState.showSnackbar(
                                                                message = "تم حذف الوجبة",
                                                                actionLabel = "تراجع",
                                                                duration = SnackbarDuration.Short
                                                            )
                                                            if (res == SnackbarResult.ActionPerformed) {
                                                                viewModel.restoreNutritionMeal(meal)
                                                            }
                                                        }
                                                    }
                                                },
                                                modifier = Modifier.testTag("delete_meal_${meal.id}")
                                            ) {
                                                Icon(Icons.Default.Delete, contentDescription = "حذف", tint = SoftTheme.RedDanger)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 84.dp, start = 16.dp, end = 16.dp)
            )
        }
    }

    // Smart Water-Aware Meal Deletion Confirmation Dialog
    mealPendingWaterDelete?.let { pendingMeal ->
        AlertDialog(
            onDismissRequest = { mealPendingWaterDelete = null },
            containerColor = SoftTheme.CardSlate,
            title = {
                Text(
                    text = "حذف وجبة بها سوائل 💧",
                    color = SoftTheme.TextWhite,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )
            },
            text = {
                Text(
                    text = "أضافت وجبة \"${pendingMeal.description}\" ما يعادل +${pendingMeal.waterBenefitMl} مل لعداد الماء اليوم. هل تريدين خصمها من عداد الماء أيضاً؟",
                    color = SoftTheme.SoftGray,
                    fontSize = 13.sp,
                    lineHeight = 20.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteNutritionMeal(pendingMeal, deductWaterBenefit = true)
                        mealPendingWaterDelete = null
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SoftTheme.RedDanger)
                ) {
                    Text("حذف وخصم ${pendingMeal.waterBenefitMl} مل", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(
                        onClick = { mealPendingWaterDelete = null },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("إلغاء", color = SoftTheme.SoftGray)
                    }
                    OutlinedButton(
                        onClick = {
                            viewModel.deleteNutritionMeal(pendingMeal, deductWaterBenefit = false)
                            mealPendingWaterDelete = null
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                        border = BorderStroke(1.dp, SoftTheme.SoftTeal.copy(alpha = 0.5f))
                    ) {
                        Text("حذف الوجبة فقط", color = SoftTheme.SoftTeal, fontSize = 12.sp)
                    }
                }
            }
        )
    }

    // Add / Edit Meal Dialog
    if (showAddMealDialog) {
        NutritionAddMealDialog(
            initialMeal = editingMeal,
            onDismissRequest = {
                showAddMealDialog = false
                editingMeal = null
            },
            onSaveMeal = { mealType, description, calories, iron, folate, calcium, omega3, protein, carbs, fat, sugar, fiber, waterBenefit, potassium, sodium, magnesium, vitaminC, vitaminA ->
                val targetEdit = editingMeal
                if (targetEdit != null) {
                    viewModel.updateNutritionMeal(
                        targetEdit.copy(
                            mealType = mealType,
                            description = description,
                            calories = calories,
                            ironMg = iron,
                            folateMcg = folate,
                            calciumMg = calcium,
                            omega3G = omega3,
                            proteinG = protein,
                            carbsG = carbs,
                            fatG = fat,
                            sugarG = sugar,
                            fiberG = fiber,
                            waterBenefitMl = waterBenefit,
                            potassiumMg = potassium,
                            sodiumMg = sodium,
                            magnesiumMg = magnesium,
                            vitaminC_Mg = vitaminC,
                            vitaminA_Mcg = vitaminA
                        )
                    )
                } else {
                    viewModel.addNutritionMeal(
                        mealType = mealType,
                        description = description,
                        calories = calories,
                        iron = iron,
                        folate = folate,
                        calcium = calcium,
                        omega3 = omega3,
                        protein = protein,
                        carbs = carbs,
                        fat = fat,
                        sugar = sugar,
                        fiber = fiber,
                        waterBenefit = waterBenefit,
                        potassium = potassium,
                        sodium = sodium,
                        magnesium = magnesium,
                        vitaminC = vitaminC,
                        vitaminA = vitaminA
                    )
                }
                showAddMealDialog = false
                editingMeal = null
            }
        )
    }
}

