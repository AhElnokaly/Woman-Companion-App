package com.example.data

object OfflineColloquialParser {

    fun normalizeDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
                in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
                '٫' -> sb.append('.')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private val stepsRegex = Regex(
        """(?:مشيت|سرت|اتمشيت|تمشيت|خطوات(?:ي)?|خطوة|خطوه|walked|steps)\s*(?:حوالي|تقريبا|تقريباً)?\s*(\d{2,5})\s*(?:خطوه|خطوة|steps?)?"""
    )
    private val stepsBeforeWordRegex = Regex(
        """(\d{2,5})\s*(?:خطوه|خطوة|steps?)"""
    )

    private val sleepHalfPhraseRegex = Regex(
        """(?:نمت|ساعات?\s*نوم|نوم)\s*(?:حوالي)?\s*(\d{1,2})\s*(?:ساعات|ساعه|ساعة)\s*(?:و\s*(?:نص|نصف))"""
    )
    private val sleepHoursRegex = Regex(
        """(?:نمت|ساعات?\s*نوم|نومي)\s*(?:حوالي|تقريبا|تقريباً)?\s*(\d{1,2}(?:[.,]\d{1,2})?)\s*(?:ساعات|ساعه|ساعة|h|hrs?|hours?)?"""
    )
    private val sleepTwoHoursRegex = Regex("""(?:نمت)\s*(?:ساعتين)(?:\s*و\s*(?:نص|نصف))?""")
    private val sleepOneHourRegex = Regex("""(?:نمت)\s*(?:ساعه|ساعة)(?:\s*و\s*(?:نص|نصف))?""")

    private val bpRegex = Regex(
        """(?:ضغط(?:ي|نا)?|قست\s*(?:ال)?ضغط|الضغط|bp)\s*[:=\-]?\s*(\d{2,3})\s*(?:/|على|علي|-|\s)\s*(\d{2,3})"""
    )

    private val waterMlRegex = Regex(
        """(?:شربت|اخدت|أخدت|خدت)\s*(?:حوالي)?\s*(\d{2,4})\s*(?:مل|ملي|ml)"""
    )
    private val waterLiterRegex = Regex(
        """(?:شربت)\s*(?:(\d(?:[.,]\d)?)\s*)?(?:لتر|ازازه|ازازة|زجاجه|زجاجة)\s*(?:مياه|ميه|ماء|الماء)?"""
    )
    private val waterHalfLiterRegex = Regex(
        """(?:شربت)\s*(?:نص|نصف)\s*(?:لتر|ازازه|ازازة|زجاجه|زجاجة)"""
    )
    private val waterCupsRegex = Regex(
        """(?:شربت)\s*(?:(\d{1,2})\s*)?(?:كوبايات|كوبايه|كوباية|اكواب|أكواب|كوب|كاس|كأس)\s*(?:مياه|ميه|ماء|الماء)?"""
    )

    private val medTakenPrefixRegex = Regex(
        """^(?:انا\s+|أنا\s+)?(?:اخدت|أخدت|خدت|اخذت|أخذت|تناولت|بلعت|شربت\s+دوا|شربت\s+دواء)\s+(?:حبه|حبة|قرص|كبسوله|كبسولة|جرعه|جرعة|فيتامين|دواء|دوا|مكمل)?\s*(.+)$"""
    )

    private val nonMedKeywords = listOf(
        "ميه", "مياه", "ماء", "كوبايه", "كوب", "لتر", "قهوه", "شاي", "عصير", "لبن", "حليب",
        "شوربه", "فطار", "غدا", "غداء", "عشا", "عشاء", "اكل", "أكل", "وجبه", "وجبة", "سندوتش",
        "عيش", "سلطه", "فاكهه", "موز", "تفاح", "بيض", "فول", "بسكوت", "شيكولاته", "شوكولاته", "حمام", "دش"
    )

    fun parseColloquialCommand(rawInput: String): JouriStructuredAction? {
        val withAsciiDigits = normalizeDigits(rawInput.trim())
        val normalized = EgyptianFoodRepository.normalizeText(withAsciiDigits).lowercase()

        // Skip questions so asking "هل لو مشيت 3000 خطوة كويس؟" stays a question
        val isQuestion = rawInput.contains('؟') ||
            rawInput.contains('?') ||
            normalized.startsWith("هل ") ||
            normalized.startsWith("هو ") ||
            normalized.startsWith("لو ") ||
            normalized.startsWith("كم ") ||
            normalized.startsWith("كام ") ||
            normalized.startsWith("ازاي ") ||
            normalized.startsWith("كيف ") ||
            normalized.startsWith("ما هو ") ||
            normalized.startsWith("ليه ") ||
            normalized.startsWith("امتى ") ||
            normalized.contains("ينفع") ||
            normalized.contains("مسموح")

        if (isQuestion) return null

        // 1. Blood pressure reading: "قست الضغط 120/80" / "ضغطي 130 على 85"
        bpRegex.find(normalized)?.let { match ->
            val sys = match.groupValues[1].toIntOrNull()
            val dia = match.groupValues[2].toIntOrNull()
            if (sys != null && dia != null && sys in 60..260 && dia in 35..160 && sys > dia) {
                return JouriStructuredAction.AddBloodPressure(systolic = sys, diastolic = dia)
            }
        }

        // 2. Steps: "مشيت 3000 خطوة" / "سرت ١٥٠٠ خطوة"
        val stepsMatch = if (normalized.contains("خطو") || normalized.contains("مشيت") || normalized.contains("سرت") || normalized.contains("steps")) {
            stepsRegex.find(normalized) ?: stepsBeforeWordRegex.find(normalized)
        } else null
        stepsMatch?.let { match ->
            val steps = match.groupValues[1].toIntOrNull()
            if (steps != null && steps in 10..50000) {
                return JouriStructuredAction.AddSteps(steps)
            }
        }

        // 3. Sleep: "نمت 7 ساعات" / "نمت 6 ساعات ونص" / "نمت ساعتين"
        if (normalized.contains("نمت") || normalized.contains("ساعات نوم") || normalized.contains("ساعه نوم")) {
            sleepHalfPhraseRegex.find(normalized)?.let { match ->
                val hrs = match.groupValues[1].toDoubleOrNull()
                if (hrs != null && hrs in 0.5..18.0) {
                    return JouriStructuredAction.AddSleep((hrs + 0.5).coerceIn(0.5, 18.0))
                }
            }
            sleepTwoHoursRegex.find(normalized)?.let { match ->
                val extra = if (match.value.contains("نص") || match.value.contains("نصف")) 0.5 else 0.0
                return JouriStructuredAction.AddSleep(2.0 + extra)
            }
            sleepOneHourRegex.find(normalized)?.let { match ->
                val extra = if (match.value.contains("نص") || match.value.contains("نصف")) 0.5 else 0.0
                return JouriStructuredAction.AddSleep(1.0 + extra)
            }
            sleepHoursRegex.find(normalized)?.let { match ->
                val hrs = match.groupValues[1].replace(',', '.').toDoubleOrNull()
                if (hrs != null && hrs in 0.5..18.0) {
                    return JouriStructuredAction.AddSleep(hrs)
                }
            }
        }

        // 4. Water: "شربت 300 مل" / "شربت نص لتر" / "شربت 2 كوباية مية"
        waterMlRegex.find(normalized)?.let { match ->
            val ml = match.groupValues[1].toIntOrNull()
            if (ml != null && ml in 50..2000) {
                return JouriStructuredAction.AddWater(ml)
            }
        }
        if (waterHalfLiterRegex.containsMatchIn(normalized)) {
            return JouriStructuredAction.AddWater(500)
        }
        waterLiterRegex.find(normalized)?.let { match ->
            val liters = match.groupValues[1].replace(',', '.').toDoubleOrNull() ?: 1.0
            val ml = (liters * 1000).toInt().coerceIn(50, 2000)
            return JouriStructuredAction.AddWater(ml)
        }
        waterCupsRegex.find(normalized)?.let { match ->
            val rawCupWord = match.value
            val isWaterMentioned = rawCupWord.contains("مي") || rawCupWord.contains("ماء") || !normalized.contains("شاي") && !normalized.contains("قهو") && !normalized.contains("عصير")
            if (isWaterMentioned && (rawCupWord.contains("مي") || rawCupWord.contains("ماء"))) {
                val cups = match.groupValues[1].toIntOrNull() ?: 1
                return JouriStructuredAction.AddWater((cups * 250).coerceIn(50, 2000))
            }
        }

        // 5. Medication taken: "أخدت فيتامين الحديد" / "خدت الفوليك"
        medTakenPrefixRegex.find(normalized)?.let { match ->
            val rawTail = match.groupValues[1]
                .replace(Regex("[.!،,]+$"), "")
                .replace(Regex("^(?:ال)?"), "")
                .trim()
            val originalNormalized = EgyptianFoodRepository.normalizeText(rawInput.trim()).lowercase()
            val isMedicationHint = originalNormalized.contains("فيتامين") ||
                originalNormalized.contains("دوا") ||
                originalNormalized.contains("مكمل") ||
                originalNormalized.contains("حب") ||
                originalNormalized.contains("قرص") ||
                originalNormalized.contains("كبسول") ||
                originalNormalized.contains("حديد") ||
                originalNormalized.contains("فوليك") ||
                originalNormalized.contains("كالسيوم") ||
                originalNormalized.contains("اوميجا") ||
                originalNormalized.contains("ماغنسيوم") ||
                originalNormalized.contains("مغنيسيوم") ||
                originalNormalized.contains("زنك") ||
                originalNormalized.contains("برشام") ||
                originalNormalized.contains("جرعه") ||
                originalNormalized.contains("جرعة")
            val isBlockedFood = nonMedKeywords.any { rawTail == it || rawTail.startsWith("$it ") }
            if (rawTail.length >= 2 && (isMedicationHint || !isBlockedFood)) {
                val displayName = extractCleanMedicationLabel(withAsciiDigits)
                return JouriStructuredAction.MarkMedicationTaken(displayName.ifBlank { rawTail })
            }
        }

        return null
    }

    private fun extractCleanMedicationLabel(original: String): String {
        return original
            .replace(Regex("^(?:أنا|انا)\\s+"), "")
            .replace(Regex("^(?:أخدت|اخدت|خدت|أخذت|اخذت|تناولت|بلعت)\\s+"), "")
            .replace(Regex("^(?:حبة|حبه|قرص|كبسولة|كبسوله|جرعة|جرعه|دواء|دوا|برشام)\\s+"), "")
            .replace(Regex("[.!،,؟?]+$"), "")
            .trim()
    }
}
