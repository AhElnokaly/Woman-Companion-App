package com.example.data

import android.content.Context
import com.example.viewmodel.WomanCompanionCalculators
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

data class JouriMemoryProfile(
    val learningGeneration: Int = 0,
    val lastAnalyzedAtMillis: Long = 0L,
    val totalAnalyzedRecords: Int = 0,
    val avgWaterMl7d: Int = 0,
    val hydrationCompliancePct: Int = 0,
    val avgSleepHours7d: Double = 0.0,
    val medAdherencePct: Int = 0,
    val avgSteps7d: Int = 0,
    val dominantSymptoms: List<String> = emptyList(),
    val discoveredPatterns: List<String> = emptyList(),
    val nextFocusTip: String = "سجّلي شرب الماء والنوم والأعراض لتتعلّم جوري نمطكِ الصحي يومياً 🌸",
    val cloudAdaptiveAdvice: String? = null,
    val lastCloudSynthesisAtMillis: Long = 0L,
    val suggestedNotificationTuning: String? = null,
    val shouldBoostWaterReminders: Boolean = false,
    val doctorVisitPrepBullets: List<String> = emptyList()
) {
    fun toPersonalizedPromptContext(): String {
        if (totalAnalyzedRecords == 0 && discoveredPatterns.isEmpty()) {
            return "لا توجد سجلات تاريخية كافية بعد؛ ركّزي على تشجيعها بلطف على تسجيل شرب الماء والأعراض."
        }
        return buildString {
            appendLine("ذاكرة جوري التطورية (الجيل التطوري #$learningGeneration، حلّلت $totalAnalyzedRecords سجل):")
            if (avgWaterMl7d > 0) appendLine("- متوسط شرب الماء آخر 7 أيام: $avgWaterMl7d مل يومياً ($hydrationCompliancePct% من الهدف).")
            if (avgSleepHours7d > 0.0) appendLine("- متوسط النوم آخر 7 أيام: ${String.format(java.util.Locale.US, "%.1f", avgSleepHours7d)} ساعة.")
            if (medAdherencePct > 0) appendLine("- نسبة الالتزام بالأدوية والفيتامينات: $medAdherencePct%.")
            if (avgSteps7d > 0) appendLine("- متوسط الخطوات اليومية: $avgSteps7d خطوة.")
            if (dominantSymptoms.isNotEmpty()) appendLine("- أبرز الأعراض المتكررة مؤخراً: ${dominantSymptoms.joinToString("، ")}.")
            if (discoveredPatterns.isNotEmpty()) {
                appendLine("- الأنماط المكتشفة من بياناتها:")
                discoveredPatterns.take(4).forEach { appendLine("  • $it") }
            }
            if (!suggestedNotificationTuning.isNullOrBlank()) {
                appendLine("- توصية التنبيهات المقترحة: $suggestedNotificationTuning")
            }
            if (!cloudAdaptiveAdvice.isNullOrBlank()) {
                appendLine("- خلاصة التوصية المتطورة: $cloudAdaptiveAdvice")
            }
        }.trim()
    }

    fun toJson(): String {
        val obj = JSONObject().apply {
            put("learningGeneration", learningGeneration)
            put("lastAnalyzedAtMillis", lastAnalyzedAtMillis)
            put("totalAnalyzedRecords", totalAnalyzedRecords)
            put("avgWaterMl7d", avgWaterMl7d)
            put("hydrationCompliancePct", hydrationCompliancePct)
            put("avgSleepHours7d", avgSleepHours7d)
            put("medAdherencePct", medAdherencePct)
            put("avgSteps7d", avgSteps7d)
            put("dominantSymptoms", JSONArray(dominantSymptoms))
            put("discoveredPatterns", JSONArray(discoveredPatterns))
            put("nextFocusTip", nextFocusTip)
            if (cloudAdaptiveAdvice != null) put("cloudAdaptiveAdvice", cloudAdaptiveAdvice)
            put("lastCloudSynthesisAtMillis", lastCloudSynthesisAtMillis)
            if (suggestedNotificationTuning != null) put("suggestedNotificationTuning", suggestedNotificationTuning)
            put("shouldBoostWaterReminders", shouldBoostWaterReminders)
            put("doctorVisitPrepBullets", JSONArray(doctorVisitPrepBullets))
        }
        return obj.toString()
    }

    companion object {
        fun fromJson(raw: String?): JouriMemoryProfile {
            if (raw.isNullOrBlank()) return JouriMemoryProfile()
            return try {
                val obj = JSONObject(raw)
                val symptoms = mutableListOf<String>()
                obj.optJSONArray("dominantSymptoms")?.let { arr ->
                    for (i in 0 until arr.length()) symptoms.add(arr.optString(i))
                }
                val patterns = mutableListOf<String>()
                obj.optJSONArray("discoveredPatterns")?.let { arr ->
                    for (i in 0 until arr.length()) patterns.add(arr.optString(i))
                }
                val prepBullets = mutableListOf<String>()
                obj.optJSONArray("doctorVisitPrepBullets")?.let { arr ->
                    for (i in 0 until arr.length()) prepBullets.add(arr.optString(i))
                }
                JouriMemoryProfile(
                    learningGeneration = obj.optInt("learningGeneration", 0),
                    lastAnalyzedAtMillis = obj.optLong("lastAnalyzedAtMillis", 0L),
                    totalAnalyzedRecords = obj.optInt("totalAnalyzedRecords", 0),
                    avgWaterMl7d = obj.optInt("avgWaterMl7d", 0),
                    hydrationCompliancePct = obj.optInt("hydrationCompliancePct", 0),
                    avgSleepHours7d = obj.optDouble("avgSleepHours7d", 0.0),
                    medAdherencePct = obj.optInt("medAdherencePct", 0),
                    avgSteps7d = obj.optInt("avgSteps7d", 0),
                    dominantSymptoms = symptoms.filter { it.isNotBlank() },
                    discoveredPatterns = patterns.filter { it.isNotBlank() },
                    nextFocusTip = obj.optString(
                        "nextFocusTip",
                        "سجّلي شرب الماء والنوم والأعراض لتتعلّم جوري نمطكِ الصحي يومياً 🌸"
                    ),
                    cloudAdaptiveAdvice = obj.optString("cloudAdaptiveAdvice").takeIf { it.isNotBlank() },
                    lastCloudSynthesisAtMillis = obj.optLong("lastCloudSynthesisAtMillis", 0L),
                    suggestedNotificationTuning = obj.optString("suggestedNotificationTuning").takeIf { it.isNotBlank() },
                    shouldBoostWaterReminders = obj.optBoolean("shouldBoostWaterReminders", false),
                    doctorVisitPrepBullets = prepBullets.filter { it.isNotBlank() }
                )
            } catch (_: Exception) {
                JouriMemoryProfile()
            }
        }
    }
}

object JouriLearningEngine {
    const val PREF_KEY_MEMORY_PROFILE = "jouri_memory_profile_v1"
    const val PREF_KEY_LAST_DEBOUNCE_AT = "jouri_learning_last_enqueue_at"
    private const val DAY_MS = 24L * 3600 * 1000L

    fun loadProfile(context: Context): JouriMemoryProfile {
        return AppPreferencesRepository.getInstance(context).snapshotBlocking().jouriMemory
    }

    suspend fun loadProfileAsync(context: Context): JouriMemoryProfile {
        return AppPreferencesRepository.getInstance(context).snapshot().jouriMemory
    }

    suspend fun saveProfileAsync(context: Context, profile: JouriMemoryProfile) {
        AppPreferencesRepository.getInstance(context).saveJouriMemory(profile)
    }

    @Deprecated(
        message = "Use saveProfileAsync inside a coroutine to avoid blocking the caller thread.",
        replaceWith = ReplaceWith("saveProfileAsync(context, profile)")
    )
    fun saveProfile(context: Context, profile: JouriMemoryProfile) {
        kotlinx.coroutines.runBlocking {
            saveProfileAsync(context, profile)
        }
    }

    fun analyzeAndEvolve(
        previous: JouriMemoryProfile,
        pregnancy: PregnancyEntity?,
        waterLogs: List<WaterLog>,
        symptomLogs: List<SymptomLog>,
        sleepLogs: List<SleepLog>,
        nutritionLogs: List<NutritionLog>,
        medAdherenceLogs: List<MedicationAdherenceLog>,
        bpLogs: List<BloodPressureLog>,
        stepLogs: List<StepLog>,
        babyProfiles: List<BabyProfileEntity>,
        babyVaccinations: List<BabyVaccinationRecord>,
        babyGrowthLogs: List<BabyGrowthLog>,
        cravingLogs: List<CravingLog>,
        extraWaterFromWeatherMl: Int = 0,
        nowMillis: Long = System.currentTimeMillis()
    ): JouriMemoryProfile {
        val sevenDaysAgo = nowMillis - (7 * DAY_MS)
        val fourteenDaysAgo = nowMillis - (14 * DAY_MS)
        val waterTarget = WomanCompanionCalculators.getWaterTarget(
            isPregnant = pregnancy?.isPregnant == true,
            extraWaterMl = extraWaterFromWeatherMl
        ).coerceAtLeast(1500)

        val recentWater = waterLogs.filter { it.date >= sevenDaysAgo }
        val avgWater7d = if (recentWater.isNotEmpty()) {
            recentWater.map { it.amountMl }.average().roundToInt()
        } else 0
        val hydrationPct = if (avgWater7d > 0) {
            ((avgWater7d.toDouble() / waterTarget.toDouble()) * 100.0).roundToInt().coerceIn(0, 150)
        } else 0

        val recentSleep = sleepLogs.filter { it.startTime >= sevenDaysAgo }
        val avgSleepHours = if (recentSleep.isNotEmpty()) {
            recentSleep.map { ((it.endTime - it.startTime).coerceAtLeast(0L) / 3600000.0) }.average()
        } else 0.0

        val recentAdherence = medAdherenceLogs.filter { it.scheduledTime >= sevenDaysAgo }
        val medAdherencePct = if (recentAdherence.isNotEmpty()) {
            val takenCount = recentAdherence.count { it.status == "TAKEN" }
            ((takenCount.toDouble() / recentAdherence.size) * 100.0).roundToInt().coerceIn(0, 100)
        } else 0

        val recentSteps = stepLogs.filter { it.date >= sevenDaysAgo }
        val avgSteps7d = if (recentSteps.isNotEmpty()) {
            recentSteps.map { it.steps }.average().roundToInt()
        } else 0

        val recentSymptoms = symptomLogs.filter { it.date >= fourteenDaysAgo }
        val symptomFrequency = recentSymptoms
            .groupingBy { it.symptom.trim() }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
        val dominantSymptoms = symptomFrequency.take(3).map { it.key }

        val patterns = mutableListOf<String>()

        // 1. Water <-> headache/fatigue correlation
        val waterByDay = waterLogs.associateBy { it.date / DAY_MS }
        val dehydrationSymptomHits = recentSymptoms.count { sym ->
            val nameNorm = EgyptianFoodRepository.normalizeText(sym.symptom)
            val isHydrationLinked = nameNorm.contains("صداع") || nameNorm.contains("ارهاق") || nameNorm.contains("دوخ") || nameNorm.contains("امساك")
            val dayLog = waterByDay[sym.date / DAY_MS]
            isHydrationLinked && (dayLog == null || dayLog.amountMl < (waterTarget * 0.6))
        }
        if (dehydrationSymptomHits >= 2) {
            patterns.add("لاحظت جوري تكرر الصداع أو الإرهاق في $dehydrationSymptomHits أيام قلّ فيها شرب الماء عن 60% من هدفكِ 💧")
        } else if (hydrationPct >= 85 && recentWater.size >= 3) {
            patterns.add("انتظامكِ في شرب الماء ممتاز ($hydrationPct% من الهدف خلال الأسبوع) — استمري لحماية نشاطكِ 💧✨")
        } else if (recentWater.isNotEmpty() && hydrationPct < 60) {
            patterns.add("متوسط ترطيبكِ هذا الأسبوع $avgWater7d مل من أصل $waterTarget مل؛ كوب إضافي صباحاً وعصراً سيصنع فارقاً 🥤")
        }

        // 2. Sleep insight
        if (recentSleep.size >= 2) {
            if (avgSleepHours < 6.5) {
                patterns.add("متوسط نومكِ مؤخراً ${String.format(java.util.Locale.US, "%.1f", avgSleepHours)} ساعات — أقل من المعدل المريح؛ جربي التنفس العميق قبل النوم 🌙")
            } else {
                patterns.add("جودة واستمرارية نومكِ جيدة بمعدل ${String.format(java.util.Locale.US, "%.1f", avgSleepHours)} ساعات يومياً 😴💚")
            }
        }

        // 3. Medication adherence insight
        if (recentAdherence.size >= 3) {
            if (medAdherencePct >= 85) {
                patterns.add("التزامكِ بمواعيد الأدوية والفيتامينات رائع ($medAdherencePct%) هذا الأسبوع 💊🌟")
            } else {
                patterns.add("نسبة الالتزام بالأدوية $medAdherencePct% مؤخراً؛ تفعيل غفوة التنبيه أو ربط الجرعة بوجبة ثابتة سيساعدكِ 💊")
            }
        }

        // 4. Nutrition iron/calcium check
        val recentNutrition = nutritionLogs.filter { it.date >= sevenDaysAgo }
        if (recentNutrition.size >= 3) {
            val activeDays = recentNutrition.map { it.date / DAY_MS }.distinct().size.coerceAtLeast(1)
            val dailyIronAvg = recentNutrition.sumOf { it.ironMg } / activeDays
            val ironTarget = if (pregnancy?.isPregnant == true) 27.0 else 18.0
            if (dailyIronAvg < ironTarget * 0.55) {
                patterns.add("مخزون الحديد الغذائي اليومي من وجباتكِ المسجلة منخفض نسبياً؛ أضيفي العدس، السبانخ، أو التمر مع عصير غني بفيتامين C 🥬🩸")
            }
        }

        // 5. Blood pressure safety check
        val latestBp = bpLogs.maxByOrNull { it.date }
        if (latestBp != null && (latestBp.systolic >= 140 || latestBp.diastolic >= 90)) {
            patterns.add("آخر قياس ضغط مسجّل (${latestBp.systolic}/${latestBp.diastolic}) مرتفع — يرجى المتابعة مع طبيبتكِ والراحة وتقليل الملح 🩺⚠️")
        }

        // 6. Active baby compulsory vaccination awareness
        val activeBaby = babyProfiles.firstOrNull { it.isActive } ?: babyProfiles.firstOrNull()
        if (activeBaby != null) {
            val recs = babyVaccinations.filter { it.babyId == activeBaby.id }
            val due = BabyCareEngine.computeScheduleForBaby(activeBaby.birthDateMillis, recs)
                .filter { it.def.isCompulsory && (it.status == VaccineStatus.OVERDUE || it.status == VaccineStatus.DUE_NOW) }
            if (due.isNotEmpty()) {
                patterns.add("لطفلكِ ${activeBaby.name}: يوجد ${due.size} تطعيم إجباري مستحق الآن (${due.first().def.titleAr}) 💉")
            }
        }

        val boostWater = recentWater.isNotEmpty() && hydrationPct < 65
        val notificationTuning = when {
            boostWater && recentAdherence.size >= 3 && medAdherencePct < 75 ->
                "يُنصح بتفعيل تذكير الماء النهاري وربط جرعات الأدوية بموعد وجبة ثابتة (الالتزام الحالي $medAdherencePct%)."
            boostWater ->
                "توصي جوري بتفعيل منبّه شرب الماء النهاري الذكي لرفع متوسطكِ من $avgWater7d مل إلى $waterTarget مل 💧"
            recentAdherence.size >= 3 && medAdherencePct < 75 ->
                "نسبة الالتزام بالأدوية $medAdherencePct% — جربي ضبط تذكير الدواء لوقت أكثر ثباتاً أو تفعيل الغفوة الذكية 💊"
            else -> null
        }

        val visitPrep = mutableListOf<String>()
        if (dominantSymptoms.isNotEmpty()) {
            visitPrep.add("مناقشة الأعراض الأكثر تكراراً خلال الأسبوعين الماضيين: ${dominantSymptoms.joinToString("، ")}.")
        }
        if (latestBp != null) {
            val bpLabel = if (latestBp.systolic >= 140 || latestBp.diastolic >= 90) "مرتفع يحتاج مراجعة" else "ضمن المتابعة"
            visitPrep.add("مراجعة آخر قياس لضغط الدم (${latestBp.systolic}/${latestBp.diastolic} — $bpLabel).")
        }
        if (recentNutrition.size >= 3) {
            val activeDays = recentNutrition.map { it.date / DAY_MS }.distinct().size.coerceAtLeast(1)
            val dailyIronAvg = recentNutrition.sumOf { it.ironMg } / activeDays
            val ironTarget = if (pregnancy?.isPregnant == true) 27.0 else 18.0
            if (dailyIronAvg < ironTarget * 0.55) {
                visitPrep.add("سؤال الطبيبة عن الحاجة لدعم مكملات الحديد نظراً لانخفاض التغطية الغذائية للحديد مؤخراً.")
            }
        }
        if (recentAdherence.size >= 3 && medAdherencePct < 80) {
            visitPrep.add("التنسيق مع الطبيبة حول أنسب توقيت للفيتامينات لتقليل النسيان (نسبة الالتزام الحالية $medAdherencePct%).")
        }
        if (recentSleep.size >= 2 && avgSleepHours < 6.5) {
            visitPrep.add("الاستفسار عن حلول آمنة لتحسين جودة النوم (متوسط النوم الحالي ${String.format(java.util.Locale.US, "%.1f", avgSleepHours)} ساعات).")
        }
        if (activeBaby != null) {
            val recs = babyVaccinations.filter { it.babyId == activeBaby.id }
            val nextVax = BabyCareEngine.computeScheduleForBaby(activeBaby.birthDateMillis, recs)
                .firstOrNull { it.def.isCompulsory && !it.record?.isTaken.let { taken -> taken == true } }
            if (nextVax != null) {
                visitPrep.add("التحقق من تطعيم طفلكِ ${activeBaby.name} القادم: ${nextVax.def.titleAr} 💉")
            }
        }
        if (visitPrep.isEmpty()) {
            visitPrep.add("متابعة القياسات الروتينية والتأكد من الجرعات المناسبة لمرحلتي الحالية 🌸")
        }

        val currentTotalRecords = waterLogs.size +
            symptomLogs.size +
            sleepLogs.size +
            nutritionLogs.size +
            medAdherenceLogs.size +
            bpLogs.size +
            stepLogs.size +
            babyGrowthLogs.size +
            cravingLogs.size +
            babyVaccinations.count { it.isTaken }

        val hasNewData = currentTotalRecords != previous.totalAnalyzedRecords || previous.learningGeneration == 0
        val nextGeneration = if (hasNewData) previous.learningGeneration + 1 else previous.learningGeneration

        val focusTip = patterns.firstOrNull()
            ?: if (pregnancy?.isPregnant == true) {
                "تابعي تسجيل الماء والفيتامينات وحركة الجنين يومياً لتبني جوري لكِ تحليلات أدق 🌸"
            } else {
                "استمري في تسجيل يومياتكِ الصحية لترصد جوري نمط دورتكِ ونشاطكِ بدقة أكبر ✨"
            }

        return JouriMemoryProfile(
            learningGeneration = nextGeneration,
            lastAnalyzedAtMillis = nowMillis,
            totalAnalyzedRecords = currentTotalRecords,
            avgWaterMl7d = avgWater7d,
            hydrationCompliancePct = hydrationPct,
            avgSleepHours7d = avgSleepHours,
            medAdherencePct = medAdherencePct,
            avgSteps7d = avgSteps7d,
            dominantSymptoms = dominantSymptoms,
            discoveredPatterns = patterns,
            nextFocusTip = focusTip,
            cloudAdaptiveAdvice = previous.cloudAdaptiveAdvice,
            lastCloudSynthesisAtMillis = previous.lastCloudSynthesisAtMillis,
            suggestedNotificationTuning = notificationTuning,
            shouldBoostWaterReminders = boostWater,
            doctorVisitPrepBullets = visitPrep.take(5)
        )
    }

    fun shouldRunCloudDistillation(
        previous: JouriMemoryProfile,
        evolved: JouriMemoryProfile,
        hasUsableApiKey: Boolean,
        hasCloudConsent: Boolean,
        isNetworkAvailable: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (!hasUsableApiKey || !hasCloudConsent || !isNetworkAvailable) return false
        if (evolved.discoveredPatterns.isEmpty()) return false
        val newRecordsDelta = (evolved.totalAnalyzedRecords - previous.totalAnalyzedRecords)
        val hoursSinceLastCloud = nowMillis - previous.lastCloudSynthesisAtMillis
        val twelveHoursMs = 12L * 3600 * 1000L
        return previous.cloudAdaptiveAdvice.isNullOrBlank() ||
            (newRecordsDelta >= 3 && hoursSinceLastCloud >= twelveHoursMs)
    }
}
