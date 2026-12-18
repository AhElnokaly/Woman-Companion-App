package com.example.data

import java.util.Calendar
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * محرك رعاية الطفل المصري:
 * 1) جدول التطعيمات الإجبارية لوزارة الصحة المصرية + التطعيمات الإضافية (المصل واللقاح)
 * 2) حساب عمر الطفل وتقييم النمو (الوزن، الطول، محيط الرأس) مقارنة بمعايير منظمة الصحة العالمية (WHO)
 * 3) نصائح لبس الأم والطفل حسب حالة الطقس وفرق الحرارة بين النهار والليل
 */
enum class VaccineStatus {
    TAKEN,
    DUE_NOW,
    UPCOMING_SOON,
    OVERDUE,
    SCHEDULED
}

data class EgyptianVaccineDef(
    val code: String,
    val titleAr: String,
    val stageGroupAr: String,
    val targetAgeDays: Int,
    val windowEndDays: Int,
    val routeAr: String,
    val isCompulsory: Boolean,
    val descriptionAr: String,
    val afterCareTipsAr: String
)

data class ComputedBabyVaccine(
    val def: EgyptianVaccineDef,
    val dueDateMillis: Long,
    val windowEndMillis: Long,
    val record: BabyVaccinationRecord?,
    val status: VaccineStatus,
    val daysUntilDue: Int
)

data class BabyAgeInfo(
    val totalDays: Int,
    val totalWeeks: Int,
    val completedMonths: Int,
    val remainingDaysInMonth: Int,
    val displayAr: String
)

data class GrowthMetricStatus(
    val labelAr: String,
    val valueText: String,
    val expectedRangeText: String,
    val isWithinNormal: Boolean,
    val statusText: String
)

data class MomAndBabyClothingAdvice(
    val tempDisplay: String,
    val feelsLikeDisplay: String,
    val conditionBadge: String,
    val babyLayersSummary: String,
    val babyOutfitDetails: String,
    val babySleepSafetyTip: String,
    val momOutfitDetails: String,
    val weatherAlertTip: String?
)

data class EgyptianBabyRecipe(
    val titleAr: String,
    val ingredientsAr: String,
    val preparationAr: String
)

data class BabyFoodStage(
    val stageId: String,
    val minMonth: Int,
    val maxMonth: Int,
    val titleAr: String,
    val textureAndFrequencyAr: String,
    val recipes: List<EgyptianBabyRecipe>
)

data class WhoGrowthBand(
    val low: Double,
    val median: Double,
    val high: Double
)

object BabyCareEngine {

    private const val DAY_MS = 24L * 60L * 60L * 1000L

    val egyptianVaccines: List<EgyptianVaccineDef> = listOf(
        // --- عند الولادة ---
        EgyptianVaccineDef(
            code = "EG_BIRTH_HEPB",
            titleAr = "الالتهاب الكبدي بي (الجرعة الصفرية)",
            stageGroupAr = "عند الولادة (خلال 24 ساعة)",
            targetAgeDays = 0,
            windowEndDays = 1,
            routeAr = "حقن عضل بالفخذ",
            isCompulsory = true,
            descriptionAr = "يُعطى للمولود خلال أول 24 ساعة من الولادة في المستشفى أو مكتب الصحة.",
            afterCareTipsAr = "راقبي مكان الحقن دون تدليك؛ لا يتسبب عادةً في ارتفاع ملحوظ للحرارة."
        ),
        EgyptianVaccineDef(
            code = "EG_BIRTH_OPV0",
            titleAr = "شلل الأطفال (الجرعة الصفرية)",
            stageGroupAr = "عند الولادة (أول أسبوع)",
            targetAgeDays = 0,
            windowEndDays = 7,
            routeAr = "نقط بالفم",
            isCompulsory = true,
            descriptionAr = "نقطتان بالفم لتعزيز المناعة المبكرة ضد شلل الأطفال.",
            afterCareTipsAr = "لا مانع من الرضاعة الطبيعية بعد النقط مباشرة أو بعد 15 دقيقة حسب إرشاد الوحدة."
        ),
        EgyptianVaccineDef(
            code = "EG_BIRTH_THYROID_SCREEN",
            titleAr = "فحص الغدة الدرقية (عينة الكعب)",
            stageGroupAr = "اليوم 3 إلى 7 بعد الولادة",
            targetAgeDays = 3,
            windowEndDays = 7,
            routeAr = "عينة دم بسيطة من الكعب",
            isCompulsory = true,
            descriptionAr = "تحليل إجباري بمكتب الصحة للكشف المبكر عن قصور الغدة الدرقية والأمراض الوراثية.",
            afterCareTipsAr = "احتفظي بكارت المتابعة، واضغطي برفق بقطنة نظيفة على كعب الطفل لدقائق."
        ),
        EgyptianVaccineDef(
            code = "EG_BIRTH_BCG",
            titleAr = "تطعيم الدرن (BCG)",
            stageGroupAr = "خلال أول 40 يوم من الولادة",
            targetAgeDays = 7,
            windowEndDays = 40,
            routeAr = "حقن أعلى الذراع الأيسر",
            isCompulsory = true,
            descriptionAr = "حماية ضد مرض الدرن، ويُعطى بالوحدة الصحية خلال الشهر الأول.",
            afterCareTipsAr = "من الطبيعي ظهور بثرة أو قشرة صغيرة مكان الحقن بعد 3-6 أسابيع وتلتئم تلقائياً؛ لا تضعي عليها كريمات أو تفتحيها."
        ),

        // --- عمر شهرين ---
        EgyptianVaccineDef(
            code = "EG_2M_PENTA",
            titleAr = "التطعيم الخماسي (الجرعة الأولى)",
            stageGroupAr = "عمر شهرين",
            targetAgeDays = 60,
            windowEndDays = 75,
            routeAr = "حقن عضل بالفخذ",
            isCompulsory = true,
            descriptionAr = "يحمي من 5 أمراض: الدفتيريا، التيتانوس، السعال الديكي، الكبدي بي، والإنفلونزا البكتيرية.",
            afterCareTipsAr = "ضعي كمادات مياه فاترة (أو جل كمادات) على الفخذ، ويمكن استشارة الطبيب في خافض حرارة مناسب لعمر شهرين لو ارتفعت الحرارة."
        ),
        EgyptianVaccineDef(
            code = "EG_2M_OPV",
            titleAr = "شلل الأطفال الفموي (الجرعة الأولى)",
            stageGroupAr = "عمر شهرين",
            targetAgeDays = 60,
            windowEndDays = 75,
            routeAr = "نقط بالفم",
            isCompulsory = true,
            descriptionAr = "الجرعة الأولى من شلل الأطفال ضمن جدول الشهرين.",
            afterCareTipsAr = "احرصي على إرضاع الطفل ليرتاح، ولا تسبب النقط عادةً أي سخونية."
        ),
        EgyptianVaccineDef(
            code = "EG_2M_IPV",
            titleAr = "شلل الأطفال بالحقن سولك IPV (الجرعة الأولى)",
            stageGroupAr = "عمر شهرين",
            targetAgeDays = 60,
            windowEndDays = 75,
            routeAr = "حقن عضل",
            isCompulsory = true,
            descriptionAr = "جرعة الحقن المعززة للمناعة ضد شلل الأطفال حسب الجدول المصري المحدث.",
            afterCareTipsAr = "كمادات باردة/فاترة مكان الحقن عند وجود احمرار بسيط."
        ),

        // --- عمر 4 شهور ---
        EgyptianVaccineDef(
            code = "EG_4M_PENTA",
            titleAr = "التطعيم الخماسي (الجرعة الثانية)",
            stageGroupAr = "عمر 4 شهور",
            targetAgeDays = 120,
            windowEndDays = 135,
            routeAr = "حقن عضل بالفخذ",
            isCompulsory = true,
            descriptionAr = "الجرعة الثانية من الطعم الخماسي لتثبيت المناعة.",
            afterCareTipsAr = "كمادات فاترة على موضع الحقنة في أول 24 ساعة وزيادة الرضاعة."
        ),
        EgyptianVaccineDef(
            code = "EG_4M_OPV",
            titleAr = "شلل الأطفال الفموي (الجرعة الثانية)",
            stageGroupAr = "عمر 4 شهور",
            targetAgeDays = 120,
            windowEndDays = 135,
            routeAr = "نقط بالفم",
            isCompulsory = true,
            descriptionAr = "الجرعة الثانية الفموية ضد شلل الأطفال.",
            afterCareTipsAr = "خفيفة وبدون ألم؛ فقط راقبي راحة الطفل."
        ),
        EgyptianVaccineDef(
            code = "EG_4M_IPV",
            titleAr = "شلل الأطفال بالحقن سولك IPV (الجرعة الثانية)",
            stageGroupAr = "عمر 4 شهور",
            targetAgeDays = 120,
            windowEndDays = 135,
            routeAr = "حقن عضل",
            isCompulsory = true,
            descriptionAr = "الجرعة الثانية بالحقن لتعزيز الحماية ضد فيروس شلل الأطفال.",
            afterCareTipsAr = "كمادات مياه فاترة مكان الحقنة."
        ),

        // --- عمر 6 شهور ---
        EgyptianVaccineDef(
            code = "EG_6M_PENTA",
            titleAr = "التطعيم الخماسي (الجرعة الثالثة)",
            stageGroupAr = "عمر 6 شهور",
            targetAgeDays = 180,
            windowEndDays = 195,
            routeAr = "حقن عضل بالفخذ",
            isCompulsory = true,
            descriptionAr = "الجرعة الأساسية الثالثة من التطعيم الخماسي.",
            afterCareTipsAr = "كمادات فاترة، ارتداء ملابس قطنية خفيفة لتفادي ارتفاع الحرارة، واستشارة الطبيب عند اللزوم."
        ),
        EgyptianVaccineDef(
            code = "EG_6M_OPV",
            titleAr = "شلل الأطفال الفموي (الجرعة الثالثة)",
            stageGroupAr = "عمر 6 شهور",
            targetAgeDays = 180,
            windowEndDays = 195,
            routeAr = "نقط بالفم",
            isCompulsory = true,
            descriptionAr = "الجرعة الثالثة الفموية من تطعيم شلل الأطفال.",
            afterCareTipsAr = "حافظي على ترطيب الطفل بالرضاعة والماء (بدءاً من الشهر السادس)."
        ),
        EgyptianVaccineDef(
            code = "EG_6M_IPV",
            titleAr = "شلل الأطفال بالحقن سولك IPV (الجرعة الثالثة)",
            stageGroupAr = "عمر 6 شهور",
            targetAgeDays = 180,
            windowEndDays = 195,
            routeAr = "حقن عضل",
            isCompulsory = true,
            descriptionAr = "الجرعة الثالثة بالحقن ضمن جدول الستة أشهر.",
            afterCareTipsAr = "كمادات فاترة على مكان الحقنة إذا شعر الطفل بألم."
        ),

        // --- عمر 9 شهور ---
        EgyptianVaccineDef(
            code = "EG_9M_OPV",
            titleAr = "شلل الأطفال الفموي (الجرعة الرابعة)",
            stageGroupAr = "عمر 9 شهور",
            targetAgeDays = 270,
            windowEndDays = 285,
            routeAr = "نقط بالفم",
            isCompulsory = true,
            descriptionAr = "جرعة شلل الأطفال في عمر 9 شهور.",
            afterCareTipsAr = "لا يسبب ارتفاعاً بالحرارة في الغالب."
        ),
        EgyptianVaccineDef(
            code = "EG_9M_VITA",
            titleAr = "كبسولة فيتامين أ (100 ألف وحدة)",
            stageGroupAr = "عمر 9 شهور",
            targetAgeDays = 270,
            windowEndDays = 285,
            routeAr = "نقط بالفم",
            isCompulsory = true,
            descriptionAr = "جرعة فيتامين أ الوقائية لدعم المناعة وصحة النظر والنمو.",
            afterCareTipsAr = "آمنة وسريعة جداً في مكتب الصحة."
        ),

        // --- عمر سنة (12 شهر) ---
        EgyptianVaccineDef(
            code = "EG_12M_MMR",
            titleAr = "الثلاثي الفيروسي MMR (الجرعة الأولى)",
            stageGroupAr = "عمر سنة (12 شهر)",
            targetAgeDays = 365,
            windowEndDays = 385,
            routeAr = "حقن تحت الجلد (بالذراع)",
            isCompulsory = true,
            descriptionAr = "الوقاية من الحصبة والنكاف والحصبة الألمانية.",
            afterCareTipsAr = "قد تظهر سخونية خفيفة أو طفح جلدي بسيط بعد 5 إلى 12 يوم من التطعيم؛ تابعي الحرارة واستشيري الطبيب لو ارتفعت."
        ),
        EgyptianVaccineDef(
            code = "EG_12M_OPV",
            titleAr = "شلل الأطفال الفموي (الجرعة الخامسة)",
            stageGroupAr = "عمر سنة (12 شهر)",
            targetAgeDays = 365,
            windowEndDays = 385,
            routeAr = "نقط بالفم",
            isCompulsory = true,
            descriptionAr = "الجرعة الخامسة ضد شلل الأطفال مع تطعيم السنة.",
            afterCareTipsAr = "احرصي على شرب الطفل سوائل دافئة أو مياه بانتظام."
        ),

        // --- عمر سنة ونصف (18 شهر) ---
        EgyptianVaccineDef(
            code = "EG_18M_DTP",
            titleAr = "الثلاثي البكتيري DTP (جرعة منشطة)",
            stageGroupAr = "عمر سنة ونصف (18 شهر)",
            targetAgeDays = 547,
            windowEndDays = 570,
            routeAr = "حقن عضل",
            isCompulsory = true,
            descriptionAr = "جرعة منشطة ضد الدفتيريا والتيتانوس والسعال الديكي.",
            afterCareTipsAr = "كمادات فاترة وتخفيف المجهود الجسدي للطفل يوم التطعيم؛ يُعطى خافض حرارة عند اللزوم بعد استشارة الطبيب."
        ),
        EgyptianVaccineDef(
            code = "EG_18M_MMR2",
            titleAr = "الثلاثي الفيروسي MMR (الجرعة الثانية)",
            stageGroupAr = "عمر سنة ونصف (18 شهر)",
            targetAgeDays = 547,
            windowEndDays = 570,
            routeAr = "حقن تحت الجلد",
            isCompulsory = true,
            descriptionAr = "الجرعة المنشطة الثانية ضد الحصبة والنكاف والحصبة الألمانية.",
            afterCareTipsAr = "كمادات لطيفة إذا تورم الذراع ومراقبة الحرارة."
        ),
        EgyptianVaccineDef(
            code = "EG_18M_OPV",
            titleAr = "شلل الأطفال الفموي (جرعة منشطة)",
            stageGroupAr = "عمر سنة ونصف (18 شهر)",
            targetAgeDays = 547,
            windowEndDays = 570,
            routeAr = "نقط بالفم",
            isCompulsory = true,
            descriptionAr = "جرعة منشطة لتثبيت المناعة ضد شلل الأطفال.",
            afterCareTipsAr = "خفيفة وبدون أعراض مزعجة."
        ),
        EgyptianVaccineDef(
            code = "EG_18M_VITA",
            titleAr = "كبسولة فيتامين أ (200 ألف وحدة)",
            stageGroupAr = "عمر سنة ونصف (18 شهر)",
            targetAgeDays = 547,
            windowEndDays = 570,
            routeAr = "نقط بالفم",
            isCompulsory = true,
            descriptionAr = "الجرعة الثانية من فيتامين أ لدعم المناعة والبصر.",
            afterCareTipsAr = "لا تحتاج لأي إجراءات إضافية بعد أخذها."
        ),

        // --- تطعيمات إضافية اختيارية (المصل واللقاح / العيادات) ---
        EgyptianVaccineDef(
            code = "EG_OPT_ROTA_1",
            titleAr = "تطعيم الروتا (الجرعة الأولى - اختياري)",
            stageGroupAr = "تطعيمات إضافية (شهرين)",
            targetAgeDays = 60,
            windowEndDays = 90,
            routeAr = "نقط بالفم (المصل واللقاح)",
            isCompulsory = false,
            descriptionAr = "يحمي من النزلات المعوية الشديدة الناتجة عن فيروس الروتا (يؤخذ في المصل واللقاح أو عند طبيب الأطفال).",
            afterCareTipsAr = "تابعي نشاط الطفل وتجنبي إعطاءه بعد 15 أسبوع للجرعة الأولى."
        ),
        EgyptianVaccineDef(
            code = "EG_OPT_ROTA_2",
            titleAr = "تطعيم الروتا (الجرعة الثانية - اختياري)",
            stageGroupAr = "تطعيمات إضافية (4 شهور)",
            targetAgeDays = 120,
            windowEndDays = 165,
            routeAr = "نقط بالفم (المصل واللقاح)",
            isCompulsory = false,
            descriptionAr = "استكمال الحماية ضد فيروس الروتا المسبب للنزلات المعوية.",
            afterCareTipsAr = "نفس تعليمات الجرعة الأولى ومراقبة البراز المعتاد."
        ),
        EgyptianVaccineDef(
            code = "EG_OPT_PCV_1",
            titleAr = "المكورات الرئوية PCV (الجرعة الأولى - اختياري)",
            stageGroupAr = "تطعيمات إضافية (شهرين)",
            targetAgeDays = 60,
            windowEndDays = 90,
            routeAr = "حقن عضل (المصل واللقاح)",
            isCompulsory = false,
            descriptionAr = "يحمي من الالتهاب الرئوي والتهابات الأذن الوسطى.",
            afterCareTipsAr = "كمادات فاترة موضع الحقنة."
        ),
        EgyptianVaccineDef(
            code = "EG_OPT_PCV_2",
            titleAr = "المكورات الرئوية PCV (الجرعة الثانية - اختياري)",
            stageGroupAr = "تطعيمات إضافية (4 شهور)",
            targetAgeDays = 120,
            windowEndDays = 150,
            routeAr = "حقن عضل (المصل واللقاح)",
            isCompulsory = false,
            descriptionAr = "الجرعة الثانية ضد بكتيريا المكورات الرئوية.",
            afterCareTipsAr = "كمادات فاترة موضع الحقنة."
        ),
        EgyptianVaccineDef(
            code = "EG_OPT_HEPA_1",
            titleAr = "الالتهاب الكبدي أ (الجرعة الأولى - اختياري)",
            stageGroupAr = "تطعيمات إضافية (سنة)",
            targetAgeDays = 365,
            windowEndDays = 420,
            routeAr = "حقن عضل (المصل واللقاح)",
            isCompulsory = false,
            descriptionAr = "يحمي من فيروس التهاب الكبد أ المنتقل عبر الطعام أو المياه.",
            afterCareTipsAr = "تذكري حجز الجرعة الثانية بعد 6 أشهر."
        ),
        EgyptianVaccineDef(
            code = "EG_OPT_VARICELLA",
            titleAr = "الجديري المائي (اختياري)",
            stageGroupAr = "تطعيمات إضافية (سنة)",
            targetAgeDays = 365,
            windowEndDays = 420,
            routeAr = "حقن تحت الجلد (المصل واللقاح)",
            isCompulsory = false,
            descriptionAr = "الوقاية من عدوى الجديري المائي ومضاعفاتها.",
            afterCareTipsAr = "مراقبة موضع الحقن وتهدئة الطفل بالكمادات عند الحاجة."
        )
    )

    fun computeScheduleForBaby(
        birthDateMillis: Long,
        records: List<BabyVaccinationRecord>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<ComputedBabyVaccine> {
        val recordMap = records.associateBy { it.vaccineCode }
        val startOfToday = startOfDay(nowMillis)
        val startOfBirth = startOfDay(birthDateMillis)

        return egyptianVaccines.map { def ->
            val dueMillis = startOfBirth + def.targetAgeDays * DAY_MS
            val windowEndMillis = startOfBirth + def.windowEndDays * DAY_MS
            val rec = recordMap[def.code]
            val daysUntilDue = TimeUnit.MILLISECONDS.toDays(dueMillis - startOfToday).toInt()

            val status = when {
                rec?.isTaken == true -> VaccineStatus.TAKEN
                startOfToday > windowEndMillis -> VaccineStatus.OVERDUE
                startOfToday in dueMillis..windowEndMillis -> VaccineStatus.DUE_NOW
                daysUntilDue in 1..14 -> VaccineStatus.UPCOMING_SOON
                else -> VaccineStatus.SCHEDULED
            }

            ComputedBabyVaccine(
                def = def,
                dueDateMillis = dueMillis,
                windowEndMillis = windowEndMillis,
                record = rec,
                status = status,
                daysUntilDue = daysUntilDue
            )
        }
    }

    fun calculateBabyAge(
        birthDateMillis: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): BabyAgeInfo {
        val safeDiffMs = (nowMillis - birthDateMillis).coerceAtLeast(0L)
        val totalDays = TimeUnit.MILLISECONDS.toDays(safeDiffMs).toInt()
        val totalWeeks = totalDays / 7
        val months = totalDays / 30
        val remDays = totalDays % 30

        val display = when {
            totalDays == 0 -> "مولود اليوم ✨"
            totalDays < 7 -> "$totalDays ${if (totalDays == 1) "يوم" else if (totalDays == 2) "يومان" else "أيام"}"
            months == 0 -> "$totalWeeks ${if (totalWeeks == 1) "أسبوع" else if (totalWeeks == 2) "أسبوعان" else "أسابيع"} و $totalDays يوم"
            months == 1 && remDays == 0 -> "شهر واحد"
            months == 1 -> "شهر و $remDays يوم"
            months == 2 && remDays == 0 -> "شهران"
            months == 2 -> "شهران و $remDays يوم"
            months < 11 -> if (remDays > 0) "$months شهور و $remDays يوم" else "$months شهور"
            else -> if (remDays > 0) "$months شهر و $remDays يوم" else "$months شهر"
        }

        return BabyAgeInfo(
            totalDays = totalDays,
            totalWeeks = totalWeeks,
            completedMonths = months,
            remainingDaysInMonth = remDays,
            displayAr = display
        )
    }

    /**
     * تقييم قياسات الطفل (الوزن، الطول، محيط الرأس) استناداً لنطاقات منظمة الصحة العالمية (WHO 3rd–97th)
     */
    fun evaluateBabyGrowth(
        ageMonths: Int,
        gender: String,
        weightKg: Double?,
        lengthCm: Double?,
        headCm: Double?
    ): List<GrowthMetricStatus> {
        val clampedMonth = ageMonths.coerceIn(0, 24)
        val isBoy = gender == "ولد"
        val results = mutableListOf<GrowthMetricStatus>()

        // Reference medians & ±spread (approx WHO 3rd..97th percentiles) for 0..24m
        val weightMedian = interpolateWhoWeight(clampedMonth, isBoy)
        val weightLow = (weightMedian * 0.78).coerceAtLeast(2.1)
        val weightHigh = weightMedian * 1.24

        val lengthMedian = interpolateWhoLength(clampedMonth, isBoy)
        val lengthLow = lengthMedian - 4.2
        val lengthHigh = lengthMedian + 4.4

        val headMedian = interpolateWhoHead(clampedMonth, isBoy)
        val headLow = headMedian - 2.3
        val headHigh = headMedian + 2.3

        if (weightKg != null && weightKg > 0) {
            val status = when {
                weightKg < weightLow -> "أقل من المعدل — يُنصح بالمتابعة مع الطبيب ⚠️"
                weightKg > weightHigh -> "أعلى من المعدل المتوسط ℹ️"
                else -> "في المعدل الطبيعي ✅"
            }
            results.add(
                GrowthMetricStatus(
                    labelAr = "الوزن",
                    valueText = String.format(java.util.Locale.US, "%.2f كجم", weightKg),
                    expectedRangeText = String.format(java.util.Locale.US, "%.1f – %.1f كجم", weightLow, weightHigh),
                    isWithinNormal = weightKg in weightLow..weightHigh,
                    statusText = status
                )
            )
        }

        if (lengthCm != null && lengthCm > 0) {
            val status = when {
                lengthCm < lengthLow -> "أقل من المعدل — يُنصح بالمتابعة ⚠️"
                lengthCm > lengthHigh -> "أطول من المتوسط ما شاء الله ✨"
                else -> "في المعدل الطبيعي ✅"
            }
            results.add(
                GrowthMetricStatus(
                    labelAr = "الطول",
                    valueText = String.format(java.util.Locale.US, "%.1f سم", lengthCm),
                    expectedRangeText = String.format(java.util.Locale.US, "%.1f – %.1f سم", lengthLow, lengthHigh),
                    isWithinNormal = lengthCm in lengthLow..lengthHigh,
                    statusText = status
                )
            )
        }

        if (headCm != null && headCm > 0) {
            val status = when {
                headCm < headLow -> "أقل من المعدل — راجعي الطبيب ⚠️"
                headCm > headHigh -> "أكبر من المعدل — راجعي الطبيب ℹ️"
                else -> "في المعدل الطبيعي ✅"
            }
            results.add(
                GrowthMetricStatus(
                    labelAr = "محيط الرأس",
                    valueText = String.format(java.util.Locale.US, "%.1f سم", headCm),
                    expectedRangeText = String.format(java.util.Locale.US, "%.1f – %.1f سم", headLow, headHigh),
                    isWithinNormal = headCm in headLow..headHigh,
                    statusText = status
                )
            )
        }

        return results
    }

    fun getWhoGrowthBand(
        ageMonths: Int,
        gender: String,
        isWeight: Boolean
    ): WhoGrowthBand {
        val clampedMonth = ageMonths.coerceIn(0, 24)
        val isBoy = gender == "ولد"
        return if (isWeight) {
            val median = interpolateWhoWeight(clampedMonth, isBoy)
            WhoGrowthBand(
                low = (median * 0.78).coerceAtLeast(2.1),
                median = median,
                high = median * 1.24
            )
        } else {
            val median = interpolateWhoLength(clampedMonth, isBoy)
            WhoGrowthBand(
                low = median - 4.2,
                median = median,
                high = median + 4.4
            )
        }
    }

    private fun interpolateWhoWeight(month: Int, isBoy: Boolean): Double {
        val anchors = if (isBoy) {
            listOf(0 to 3.3, 1 to 4.5, 2 to 5.6, 3 to 6.4, 4 to 7.0, 6 to 7.9, 9 to 8.9, 12 to 9.6, 18 to 10.9, 24 to 12.2)
        } else {
            listOf(0 to 3.2, 1 to 4.2, 2 to 5.1, 3 to 5.8, 4 to 6.4, 6 to 7.3, 9 to 8.2, 12 to 8.9, 18 to 10.2, 24 to 11.5)
        }
        return interpolateAnchors(month, anchors)
    }

    private fun interpolateWhoLength(month: Int, isBoy: Boolean): Double {
        val anchors = if (isBoy) {
            listOf(0 to 49.9, 1 to 54.7, 2 to 58.4, 3 to 61.4, 4 to 63.9, 6 to 67.6, 9 to 72.0, 12 to 75.7, 18 to 82.3, 24 to 87.8)
        } else {
            listOf(0 to 49.1, 1 to 53.7, 2 to 57.1, 3 to 59.8, 4 to 62.1, 6 to 65.7, 9 to 70.1, 12 to 74.0, 18 to 80.7, 24 to 86.4)
        }
        return interpolateAnchors(month, anchors)
    }

    private fun interpolateWhoHead(month: Int, isBoy: Boolean): Double {
        val anchors = if (isBoy) {
            listOf(0 to 34.5, 1 to 37.3, 2 to 39.1, 3 to 40.5, 4 to 41.6, 6 to 43.3, 9 to 45.0, 12 to 46.1, 18 to 47.4, 24 to 48.3)
        } else {
            listOf(0 to 33.9, 1 to 36.5, 2 to 38.3, 3 to 39.5, 4 to 40.6, 6 to 42.2, 9 to 43.8, 12 to 44.9, 18 to 46.2, 24 to 47.2)
        }
        return interpolateAnchors(month, anchors)
    }

    private fun interpolateAnchors(month: Int, anchors: List<Pair<Int, Double>>): Double {
        for (i in 0 until anchors.size - 1) {
            val (m1, v1) = anchors[i]
            val (m2, v2) = anchors[i + 1]
            if (month in m1..m2) {
                if (m2 == m1) return v1
                val fraction = (month - m1).toDouble() / (m2 - m1).toDouble()
                return v1 + fraction * (v2 - v1)
            }
        }
        return anchors.last().second
    }

    /**
     * مستشار اللبس للأم والطفل حسب الطقس الفعلي وعمر الطفل
     */
    fun getMomAndBabyClothingAdvice(
        weather: WeatherInfo?,
        babyAgeMonths: Int
    ): MomAndBabyClothingAdvice {
        val temp = weather?.temperature ?: 24.0
        val feelsLike = weather?.apparentTemperature ?: temp
        val wind = weather?.windSpeedKmh ?: 10.0
        val humidity = weather?.humidity ?: 50
        val dayNightDrop = ((weather?.dailyMaxTemp ?: temp) - (weather?.dailyMinTemp ?: temp - 5.0)).coerceAtLeast(0.0)
        val isNewborn = babyAgeMonths < 3

        val effectiveTemp = feelsLike - if (wind >= 25.0) 2.0 else 0.0

        val (badge, layersSummary, babyOutfit, babySleep, momOutfit) = when {
            effectiveTemp >= 32.0 -> listOf(
                "حر شديد ☀️",
                if (isNewborn) "طبقة قطنية واحدة خفيفة (+ كوفرتة شاش رقيقة بالخارج)" else "طبقة واحدة قطن 100%",
                if (isNewborn) {
                    "فانلة داخلية قطنية بنصف كم + سالوبيت قطن خفيف جداً بأكمام أو نصف كم حسب التهوية، بدون شراب أو طاقية داخل المنزل."
                } else {
                    "تيشيرت أو سالوبيت قطني خفيف فاتح اللون يسمح بتهوية الجسم، مع قبعة شمسية خفيفة عند الخروج."
                },
                "اكتفي بملابس قطنية خفيفة جداً وتجنبي الكوفرتات الثقيلة؛ تأكدي أن درجة حرارة الغرفة مريحة (24–26°م) بعيداً عن تيار التكييف المباشر.",
                "ملابس قطنية واسعة فاتحة اللون ومريحة للرضاعة، مع زيادة شرب الماء (+${weather?.extraWaterMl ?: 500} مل) لتعويض السوائل أثناء الرضاعة."
            )
            effectiveTemp >= 25.0 -> listOf(
                "دافئ ومشمس 🌤️",
                if (isNewborn) "طبقتان خفيفتان (فانلة + سالوبيت قطن)" else "طبقة قطنية مريحة",
                if (isNewborn) {
                    "فانلة قطن بنصف كم + سالوبيت قطن بكم خفيف وشراب قطني رقيق في المساء."
                } else {
                    "طقم قطني بكم خفيف أو نصف كم مع قطعة خارجية رقيقة في حقيبة الخروج."
                },
                "بيجاما قطن خفيفة بكم، ولا حاجة لطاقية الرأس أثناء النوم داخل الغرفة.",
                "قطن خفيف بفتحة مريحة للرضاعة، وتجنبي التعرض المباشر للهواء البارد بعد الاستحمام أو الرضاعة."
            )
            effectiveTemp >= 18.0 -> listOf(
                "معتدل ولطيف 🍃",
                if (isNewborn) "3 طبقات قطنية (داخلية + سالوبيت + جاكيت خفيف)" else "طبقتان قطن متوازنتان",
                if (isNewborn) {
                    "فانلة قطن داخلية بكم + بنطلون/سالوبيت قطن + جاكيت قطن أو كوفرتة خفيفة عند الخروج، مع شراب قطني."
                } else {
                    "تيشيرت قطني داخلي + سويتر/طقم قطن متوسط السُمك، وخذي جاكيت خفيف لو خارجين بعد المغرب."
                },
                "بيجاما قطن بكم + كيس نوم خفيف (Sleeping Bag) أو تغطية للصدر للأسفل بأمان بدون تغطية الوجه.",
                "ملابس قطنية متوسطة بكم مع شال أو كارديجان خفيف يسهل خلعه أو ارتداؤه عند الانتقال بين البيت والشارع."
            )
            else -> listOf(
                "بارد ❄️",
                if (isNewborn) "3–4 طبقات (لبسك + طبقة واحدة دافئة إضافية)" else "3 طبقات متدرجة",
                if (isNewborn) {
                    "فانلة قطن بكم + طقم قطن داخلي (بنطلون وبلوزة) + سالوبيت قطيفة/صوف مبطن قطن + شراب، وطاقية قطن في الخروج فقط."
                } else {
                    "طبقة داخلية قطنية + بلوفر صوف/قطن ثقيل + جاكيت مبطن بالخارج مع شراب وطاقية عند الهوا."
                },
                "اكتفي بملابس نوم دافئة ومريحة بدون مبالغة في البطاطين أو وضع طاقية على الرأس وقت النوم (تأكدي من دفء ظهر الطفل ورقبته وليس أطراف يديه).",
                "طبقة قطنية ملامسة للجسم + بلوفر أو كارديجان مفتوح لسهولة الرضاعة، مع تدفئة القدمين والمشروبات الدافئة (ينسون/شمر/حلبة)."
            )
        }

        val alerts = mutableListOf<String>()
        if (dayNightDrop >= 7.0) {
            alerts.add("فرق الحرارة بين النهار والليل حوالي ${dayNightDrop.toInt()}°م؛ خدي قطعة دافئة احتياطي لو راجعين بالليل.")
        }
        if (wind >= 25.0) {
            alerts.add("في نشاط هواء (${wind.toInt()} كم/س)؛ يفضل تغطية أذن الطفل بطاقية قطن وتقليل الخروج في الأماكن المفتوحة.")
        }
        if (humidity >= 75 && effectiveTemp >= 26.0) {
            alerts.add("الرطوبة عالية ($humidity%)؛ اختاري قطن 100% وتجنبي الألياف الصناعية لمنع حمو النيل.")
        }

        return MomAndBabyClothingAdvice(
            tempDisplay = "${temp.toInt()}°م",
            feelsLikeDisplay = "المحسوسة ${feelsLike.toInt()}°م",
            conditionBadge = badge,
            babyLayersSummary = layersSummary,
            babyOutfitDetails = babyOutfit,
            babySleepSafetyTip = babySleep,
            momOutfitDetails = momOutfit,
            weatherAlertTip = if (alerts.isEmpty()) null else alerts.joinToString("\n• ", prefix = "• ")
        )
    }

    private fun startOfDay(timeMillis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = timeMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    val forbiddenFoodsBeforeOneYear: List<Pair<String, String>> = listOf(
        "العسل الأبيض أو الأسود 🍯" to "ممنوع تماماً قبل إتمام السنة لتجنب خطر التسمم الوشيقي (Botulism).",
        "الملح والسكر المضاف 🧂" to "كلى الرضيع غير مهيأة للملح الزائد، والسكر يضعف الشهية للأكل الصحي ويؤذي الأسنان.",
        "اللبن البقري كمشروب أساسي 🥛" to "يُمنع قبل عمر سنة لصعوبة هضمه وضعف محتواه من الحديد؛ يُكتفى بحليب الأم أو الصناعي.",
        "المكسرات الكاملة والفشار والعنب الكامل 🥜" to "خطر الاختناق؛ يجب طحن المكسرات ناعماً جداً بعد الشهر السابع وتقطيع الفاكهة طولياً لاحقاً."
    )

    val babyFeedingStages: List<BabyFoodStage> = listOf(
        BabyFoodStage(
            stageId = "STAGE_6_7",
            minMonth = 6,
            maxMonth = 7,
            titleAr = "بداية الطعام (6 – 7 شهور) 🥣",
            textureAndFrequencyAr = "قوام ناعم جداً ومهروس (بيوريه) • 1 إلى 2 وجبة صغيرة يومياً (2–3 ملاعق)",
            recipes = listOf(
                EgyptianBabyRecipe(
                    titleAr = "مهروس الكوسة والبطاطس 🥔",
                    ingredientsAr = "ثمرة كوسة صغيرة + نصف بطاطساية مقشرة",
                    preparationAr = "تُسلق على البخار أو في قليل من الماء حتى تنضج تماماً، وتُهرس بالشوكة مع ملعقة من ماء السلق أو حليب الأم بدون ملح."
                ),
                EgyptianBabyRecipe(
                    titleAr = "بيوريه الجزر أو قرع العسل 🥕",
                    ingredientsAr = "جزرة متوسطة أو قطعة قرع عسل",
                    preparationAr = "يُسلق جيداً ويُهرس ناعماً؛ غني بفيتامين أ لدعم المناعة والنظر."
                ),
                EgyptianBabyRecipe(
                    titleAr = "سيريلاك شوفان أو أرز بيتي 🌾",
                    ingredientsAr = "ملعقتان شوفان مطحون أو أرز مصري مطحون + ماء",
                    preparationAr = "يُطهى على نار هادئة 5 دقائق حتى يلين، ويمكن إضافة مهروس تفاح مسلوق أو نصف موزة."
                )
            )
        ),
        BabyFoodStage(
            stageId = "STAGE_8_9",
            minMonth = 8,
            maxMonth = 9,
            titleAr = "تنويع البروتين والقوام (8 – 9 شهور) 🍗",
            textureAndFrequencyAr = "قوام مهروس خشن قليلاً • 2 إلى 3 وجبات يومياً + رشفات ماء بالكوب",
            recipes = listOf(
                EgyptianBabyRecipe(
                    titleAr = "شوربة خضار بالفراخ المفرومة 🍲",
                    ingredientsAr = "قطعة صدر دجاج مسلوقة + كوسة + جزر + بطاطس",
                    preparationAr = "تُسلق المكونات جيداً وتُفرم بالهاند بلندر أو شوكة مع الاحتفاظ بقوام خفيف يشجع المضغ."
                ),
                EgyptianBabyRecipe(
                    titleAr = "عدس أصفر بالخضار 🥣",
                    ingredientsAr = "ملعقة كبيرة عدس أصفر مغسول + جزرة + رشة كمون خفيفة",
                    preparationAr = "يُسلق العدس مع الجزر حتى يذوب تماماً ويُهرس؛ مصدر ممتاز للحديد والبروتين النباتي."
                ),
                EgyptianBabyRecipe(
                    titleAr = "زبادي طبيعي بالموز أو التمر الطري 🍌",
                    ingredientsAr = "نصف علبة زبادي طبيعي (بعد 7-8 شهور) + نصف موزة مهروسة",
                    preparationAr = "يُخلط جيداً ويُقدّم طازجاً دون إضافة سكر."
                )
            )
        ),
        BabyFoodStage(
            stageId = "STAGE_10_12",
            minMonth = 10,
            maxMonth = 24,
            titleAr = "طعام الأصابع وأكل البيت (10 – 12+ شهر) 🍽️",
            textureAndFrequencyAr = "قطع طرية يمسكها بيده أو مهروس بالشوكة • 3 وجبات رئيسية + سناك",
            recipes = listOf(
                EgyptianBabyRecipe(
                    titleAr = "كفتة بطاطس بالفراخ أو السمك المخلي 🐟",
                    ingredientsAr = "بطاطس مسلوقة + سمك فيليه أو فراخ مفرومة ناعم",
                    preparationAr = "تُشكّل أصابع طرية وتُسوى في الفرن أو على البخار بدون قلي وتُقدّم ليمسكها الطفل بنفسه."
                ),
                EgyptianBabyRecipe(
                    titleAr = "فول مقشور مهروس بالزيت الحار أو الزيتون 🫒",
                    ingredientsAr = "ملعقتان فول مدمس منزوع القشر + نقطتان زيت زيتون + عصر ليمون خفيف",
                    preparationAr = "يُهرس جيداً بدون ملح حاد ويُقدّم مع لبابة خبز طرية."
                ),
                EgyptianBabyRecipe(
                    titleAr = "صفار/بيضة كاملة أومليت طرية 🍳",
                    ingredientsAr = "بيضة مخفوقة + ملعقة ماء + رشة خضار ناعم",
                    preparationAr = "تُطهى جيداً في طاسة غير لاصقة مع نقطتين زيت زيتون وتُقطع شرائح رفيعة."
                )
            )
        )
    )
}
