package com.example.data

import kotlin.math.abs

data class FoodMedInteractionAlert(
    val id: String,
    val title: String,
    val message: String,
    val recommendedGapMinutes: Int,
    val isSevere: Boolean = false
)

object FoodMedInteractionEngine {
    private const val MINUTE_MS = 60_000L

    private val ironMedKeywords = listOf(
        "حديد", "iron", "ferro", "فروز", "فيروز", "فيروجلوبين", "فرافيرو", "فوليفرون", "هيماتينك", "سانفول", "feroglobin", "ferose"
    )
    private val calciumMedKeywords = listOf(
        "كالسيوم", "calcium", "اوستيوكير", "أوستيوكير", "osteocare", "كالسيترون", "ماكسيكال", "calcitron", "maxical"
    )
    private val thyroidMedKeywords = listOf(
        "التروكسين", "ألتروكسين", "الثروكسين", "ليفوثيروكسين", "يوثروكس", "euthyrox", "eltroxin", "thyroxine"
    )

    private val caffeineFoodKeywords = listOf(
        "شاي", "قهوه", "قهوة", "نسكافيه", "كابتشينو", "لاتيه", "اسبريسو", "كافيين", "كولا", "بيبسي", "tea", "coffee"
    )
    private val dairyFoodKeywords = listOf(
        "لبن", "حليب", "جبن", "جبنه", "جبنة", "زبادي", "رايب", "قشطه", "قشطة", "موزاريلا", "شيدر", "رومي", "لبنه", "لبنة", "كالسيوم", "milk", "cheese", "yogurt"
    )

    fun isIronMedication(name: String): Boolean {
        val norm = EgyptianFoodRepository.normalizeText(name).lowercase()
        return ironMedKeywords.any { norm.contains(EgyptianFoodRepository.normalizeText(it).lowercase()) }
    }

    fun isCalciumMedication(name: String): Boolean {
        val norm = EgyptianFoodRepository.normalizeText(name).lowercase()
        return calciumMedKeywords.any { norm.contains(EgyptianFoodRepository.normalizeText(it).lowercase()) }
    }

    fun isThyroidMedication(name: String): Boolean {
        val norm = EgyptianFoodRepository.normalizeText(name).lowercase()
        return thyroidMedKeywords.any { norm.contains(EgyptianFoodRepository.normalizeText(it).lowercase()) }
    }

    private fun hasCaffeine(text: String): Boolean {
        val norm = EgyptianFoodRepository.normalizeText(text).lowercase()
        return caffeineFoodKeywords.any { norm.contains(EgyptianFoodRepository.normalizeText(it).lowercase()) }
    }

    private fun hasDairy(text: String): Boolean {
        val norm = EgyptianFoodRepository.normalizeText(text).lowercase()
        return dairyFoodKeywords.any { norm.contains(EgyptianFoodRepository.normalizeText(it).lowercase()) }
    }

    /**
     * Checks whether a newly logged meal/drink interacts with any medication marked TAKEN recently.
     */
    fun checkAfterMealLogged(
        mealDescription: String,
        recentAdherenceLogs: List<MedicationAdherenceLog>,
        allMedications: List<MedicationLog>,
        windowMinutes: Int = 120,
        nowMillis: Long = System.currentTimeMillis()
    ): FoodMedInteractionAlert? {
        if (mealDescription.isBlank() || recentAdherenceLogs.isEmpty() || allMedications.isEmpty()) return null
        val mealHasCaffeine = hasCaffeine(mealDescription)
        val mealHasDairy = hasDairy(mealDescription)
        if (!mealHasCaffeine && !mealHasDairy) return null

        val medById = allMedications.associateBy { it.id }
        val maxWindowMs = maxOf(windowMinutes, 240) * MINUTE_MS

        val recentTaken = recentAdherenceLogs
            .filter { it.status == "TAKEN" }
            .mapNotNull { log ->
                val takenAt = log.actualTime ?: log.scheduledTime
                val diffMs = abs(nowMillis - takenAt)
                if (diffMs <= maxWindowMs) {
                    medById[log.medicationId]?.let { med -> Triple(med, diffMs / MINUTE_MS, takenAt) }
                } else null
            }
            .sortedBy { it.second }

        for ((med, minsAgo, _) in recentTaken) {
            if (isThyroidMedication(med.name) && minsAgo <= 240 && (mealHasDairy || mealHasCaffeine)) {
                val trigger = if (mealHasDairy) "الألبان/الكالسيوم" else "القهوة أو الشاي"
                return FoodMedInteractionAlert(
                    id = "thyroid_food_${med.id}",
                    title = "تنبيه امتصاص «${med.name}»",
                    message = "تناولتِ ${med.name} منذ ${minsAgo} دقيقة؛ $trigger قد يقلّل امتصاصه. يُفضّل فاصل ٤ ساعات مع الألبان و٣٠-٦٠ دقيقة مع القهوة.",
                    recommendedGapMinutes = if (mealHasDairy) 240 else 60,
                    isSevere = true
                )
            }
            if (isIronMedication(med.name) && minsAgo <= windowMinutes && (mealHasCaffeine || mealHasDairy)) {
                val trigger = when {
                    mealHasCaffeine && mealHasDairy -> "الشاي/القهوة والألبان"
                    mealHasCaffeine -> "الشاي أو القهوة"
                    else -> "الألبان أو الجبن"
                }
                return FoodMedInteractionAlert(
                    id = "iron_food_${med.id}",
                    title = "تنبيه امتصاص الحديد",
                    message = "أخذتِ «${med.name}» منذ ${minsAgo} دقيقة. $trigger يقلّل امتصاص الحديد؛ الأفضل ترك فاصل ساعتين (ومع ليمون أو برتقال يزيد الامتصاص).",
                    recommendedGapMinutes = 120,
                    isSevere = false
                )
            }
            if (isCalciumMedication(med.name) && minsAgo <= windowMinutes && mealHasCaffeine) {
                return FoodMedInteractionAlert(
                    id = "calcium_caffeine_${med.id}",
                    title = "فاصل بين الكالسيوم والكافيين",
                    message = "أخذتِ «${med.name}» منذ ${minsAgo} دقيقة. الكافيين يقلّل الاستفادة من الكالسيوم؛ يُفضّل ترك فاصل ساعة على الأقل.",
                    recommendedGapMinutes = 60,
                    isSevere = false
                )
            }
        }
        return null
    }

    /**
     * Checks whether a newly taken medication interacts with recent meals or another recently taken supplement.
     */
    fun checkAfterMedicationTaken(
        medication: MedicationLog,
        recentNutritionLogs: List<NutritionLog>,
        recentAdherenceLogs: List<MedicationAdherenceLog>,
        allMedications: List<MedicationLog>,
        windowMinutes: Int = 120,
        nowMillis: Long = System.currentTimeMillis()
    ): FoodMedInteractionAlert? {
        val medIsIron = isIronMedication(medication.name)
        val medIsCalcium = isCalciumMedication(medication.name)
        val medIsThyroid = isThyroidMedication(medication.name)
        if (!medIsIron && !medIsCalcium && !medIsThyroid) return null

        val medById = allMedications.associateBy { it.id }

        // 1. Check direct supplement-to-supplement competition (Iron <-> Calcium, Thyroid <-> Iron/Calcium)
        val rivalWindowMs = if (medIsThyroid) 240L * MINUTE_MS else windowMinutes * MINUTE_MS
        val rivalTaken = recentAdherenceLogs
            .filter { it.status == "TAKEN" && it.medicationId != medication.id }
            .mapNotNull { log ->
                val takenAt = log.actualTime ?: log.scheduledTime
                val diffMs = abs(nowMillis - takenAt)
                if (diffMs <= rivalWindowMs) {
                    medById[log.medicationId]?.let { other -> other to (diffMs / MINUTE_MS) }
                } else null
            }
            .sortedBy { it.second }

        for ((other, minsAgo) in rivalTaken) {
            val otherIsIron = isIronMedication(other.name)
            val otherIsCalcium = isCalciumMedication(other.name)
            val otherIsThyroid = isThyroidMedication(other.name)

            if ((medIsIron && otherIsCalcium) || (medIsCalcium && otherIsIron)) {
                return FoodMedInteractionAlert(
                    id = "iron_calcium_clash_${medication.id}_${other.id}",
                    title = "فصل الحديد عن الكالسيوم",
                    message = "تناولتِ «${other.name}» منذ ${minsAgo} دقيقة. الحديد والكالسيوم يتنافسان على الامتصاص؛ الأفضل ترك فاصل ساعتين بينهما.",
                    recommendedGapMinutes = 120,
                    isSevere = true
                )
            }
            if ((medIsThyroid && (otherIsIron || otherIsCalcium)) || (otherIsThyroid && (medIsIron || medIsCalcium))) {
                return FoodMedInteractionAlert(
                    id = "thyroid_mineral_clash_${medication.id}_${other.id}",
                    title = "فاصل مهم مع دواء الغدة",
                    message = "تناولتِ «${other.name}» منذ ${minsAgo} دقيقة. يُنصح بترك فاصل ٤ ساعات بين دواء الغدة ومكملات الحديد أو الكالسيوم.",
                    recommendedGapMinutes = 240,
                    isSevere = true
                )
            }
        }

        // 2. Check recent meals/drinks logged within window
        val mealWindowMs = (if (medIsThyroid) 240L else windowMinutes.toLong()) * MINUTE_MS
        val recentMeals = recentNutritionLogs
            .filter { abs(nowMillis - it.date) <= mealWindowMs }
            .sortedByDescending { it.date }

        for (meal in recentMeals) {
            val minsAgo = abs(nowMillis - meal.date) / MINUTE_MS
            val mealHasCaffeine = hasCaffeine(meal.description)
            val mealHasDairy = hasDairy(meal.description) || meal.calciumMg >= 180.0

            if (medIsThyroid && (mealHasDairy || mealHasCaffeine)) {
                val trigger = if (mealHasDairy) "الألبان" else "القهوة/الشاي"
                return FoodMedInteractionAlert(
                    id = "thyroid_recent_meal_${medication.id}",
                    title = "تنبيه امتصاص «${medication.name}»",
                    message = "سجّلتِ «${meal.description}» منذ ${minsAgo} دقيقة ($trigger). الأفضل تناول دواء الغدة على معدة فارغة وبفاصل مناسب.",
                    recommendedGapMinutes = if (mealHasDairy) 240 else 60,
                    isSevere = true
                )
            }
            if (medIsIron && minsAgo <= windowMinutes && (mealHasCaffeine || mealHasDairy)) {
                val trigger = if (mealHasCaffeine && mealHasDairy) "الشاي/القهوة والألبان" else if (mealHasCaffeine) "الشاي أو القهوة" else "الألبان"
                return FoodMedInteractionAlert(
                    id = "iron_recent_meal_${medication.id}",
                    title = "تنبيه امتصاص الحديد",
                    message = "سجّلتِ «${meal.description}» منذ ${minsAgo} دقيقة ($trigger). يقلّل امتصاص الحديد؛ حاولي ترك فاصل ساعتين في الجرعات القادمة.",
                    recommendedGapMinutes = 120,
                    isSevere = false
                )
            }
            if (medIsCalcium && minsAgo <= windowMinutes && mealHasCaffeine) {
                return FoodMedInteractionAlert(
                    id = "calcium_recent_caffeine_${medication.id}",
                    title = "فاصل بين الكالسيوم والكافيين",
                    message = "سجّلتِ «${meal.description}» منذ ${minsAgo} دقيقة. يُفضّل ترك فاصل ساعة على الأقل بعد الكافيين لأفضل امتصاص للكالسيوم.",
                    recommendedGapMinutes = 60,
                    isSevere = false
                )
            }
        }

        return null
    }
}
