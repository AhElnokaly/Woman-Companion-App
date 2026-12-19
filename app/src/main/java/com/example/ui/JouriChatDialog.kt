package com.example.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.data.*
import com.example.ui.chat.ArabicVirtualKeyboard
import com.example.ui.chat.CloudAiConsentDialog
import com.example.ui.chat.JouriAvatar
import com.example.ui.chat.JouriChatMessageList
import com.example.ui.chat.JouriChatSkeletonResponse
import com.example.ui.chat.JouriConsultationCatalog
import com.example.ui.chat.JouriExpressionState
import com.example.viewmodel.WomanCompanionViewModel
import java.text.SimpleDateFormat
import java.util.*
import kotlinx.coroutines.launch

// --- Jouri Smart Companion Chat Dialog ---
@Composable
fun JouriChatDialog(
    viewModel: WomanCompanionViewModel,
    onDismiss: () -> Unit,
    onNavigateToTab: (Int) -> Unit = {},
    onOpenSettings: () -> Unit = {}
) {
    val context = LocalContext.current
    val pregState by viewModel.pregnancyState.collectAsStateWithLifecycle()
    val settingsState by viewModel.appLockSettingsState.collectAsStateWithLifecycle()
    val todayStepsState by viewModel.todayStepLogState.collectAsStateWithLifecycle()
    val weatherState by viewModel.weatherState.collectAsStateWithLifecycle()
    val savedApiKey by viewModel.apiKeyFlow.collectAsStateWithLifecycle(initialValue = null)
    val savedModelName by viewModel.modelNameFlow.collectAsStateWithLifecycle(initialValue = ApiKeyRepository.DEFAULT_MODEL)
    val isNetworkAvailable by viewModel.isNetworkAvailable.collectAsStateWithLifecycle()
    val jouriMemory by viewModel.jouriMemoryState.collectAsStateWithLifecycle()
    val persistedHistory by viewModel.jouriChatHistoryState.collectAsStateWithLifecycle()
    val ttsAutoRead by viewModel.jouriTtsAutoReadState.collectAsStateWithLifecycle()
    val speechManager = com.example.util.rememberJouriSpeechManager()

    val companionName = settingsState?.companionName ?: "جوري"

    var inputMessage by remember { mutableStateOf("") }
    var showVirtualKeyboard by remember { mutableStateOf(false) }
    val messages = remember { mutableStateListOf<Pair<String, Boolean>>() } // text, isUser
    var hasInitializedHistory by remember { mutableStateOf(false) }
    var isTyping by remember { mutableStateOf(false) }
    var isStreaming by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val keyboardController = LocalSoftwareKeyboardController.current

    // Smart direct shortcut state
    var activeSuggestedAction by remember { mutableStateOf<String?>(null) }
    val lastMessageText = messages.lastOrNull { !it.second }?.first ?: ""
    LaunchedEffect(lastMessageText) {
        val text = lastMessageText.lowercase()
        activeSuggestedAction = when {
            text.contains("ركلات") || text.contains("ركلة") || text.contains("حركة الجنين") || text.contains("حركه الجنين") || text.contains("بيتحرك") -> "fetal_kicks"
            text.contains("انقباض") || text.contains("طلق") || text.contains("5-1-1") || text.contains("تقلص") -> "contractions"
            text.contains("صيام") || text.contains("قضاء") || text.contains("صوم") -> "qada"
            text.contains("مذكرات") || text.contains("يوميات") || text.contains("فضفضة") || text.contains("فضفضه") || text.contains("كتابة") -> "journal"
            text.contains("دواء") || text.contains("أدوية") || text.contains("ادويه") || text.contains("مكمل") || text.contains("فيتامين") -> "meds"
            text.contains("ماء") || text.contains("شربت كوب") -> "water"
            text.contains("غذائ") || text.contains("أكل") || text.contains("طعام") || text.contains("وصفة") || text.contains("ملوخية") || text.contains("كشري") || text.contains("فول") -> "nutrition"
            text.contains("وحم") || text.contains("الوحم") || text.contains("اشته") || text.contains("أشته") || text.contains("توحمت") -> "craving"
            text.contains("نوم") || text.contains("الأرق") || text.contains("ارق") || text.contains("مراقب النوم") -> "sleep"
            text.contains("شريك") || text.contains("الزوج") || text.contains("زوج") || text.contains("عائل") -> "partner"
            text.contains("صيدلية") || text.contains("الصيدلية") || text.contains("مخزون") -> "pharmacy"
            text.contains("تمارين") || text.contains("لياقة") || text.contains("الحركة") || text.contains("رياضة") -> "fitness"
            text.contains("معونتي") || text.contains("المخزون") || text.contains("مشتريات") || text.contains("المقادير") -> "maonaty"
            text.contains("موعد") || text.contains("عيادة") || text.contains("حجز") || text.contains("زيارة") || text.contains("دكتورة") -> "appointments"
            text.contains("حاسبة الحمل") || text.contains("حاسبة الخصوبة") || text.contains("حاسبه") || text.contains("التبويض") -> "smart_conception"
            text.contains("منع الحمل") || text.contains("وسيلة منع") || text.contains("حبوب منع") || text.contains("لولب") || text.contains("حقنة منع") -> "contraceptive"
            text.contains("علامات الخطر") || text.contains("أعراض الطوارئ") || text.contains("خطر") || text.contains("طوارئ") || text.contains("نزيف") -> "danger"
            else -> null
        }
    }

    // Offline / Cloud mode state
    val cloudAiConsent by viewModel.cloudAiConsentState.collectAsStateWithLifecycle()
    var showConsentDialog by remember { mutableStateOf(false) }
    var showMissingKeyDialog by remember { mutableStateOf(false) }
    var manualOfflineOverride by remember { mutableStateOf(false) }

    val isApiKeyMissing = (BuildConfig.GEMINI_API_KEY == "MY_GEMINI_API_KEY" || BuildConfig.GEMINI_API_KEY.isEmpty()) && savedApiKey.isNullOrBlank()
    val isCloudReady = isNetworkAvailable && !isApiKeyMissing && cloudAiConsent && !manualOfflineOverride
    val isOfflineMode = !isCloudReady

    fun buildWelcomeMessage(): String {
        val motherName = pregState?.motherName
        return if (motherName.isNullOrEmpty()) {
            "أهلاً بكِ يا صديقتي الغالية! 🌸 أنا $companionName، رفيقتكِ وصديقتكِ الذكية في هذه الرحلة الجميلة. يسعدني جداً التعرف عليكِ! ما هو اسمكِ الكريم؟ وكيف تودين تتبع صحتكِ معي اليوم؟ (هل نتابع الدورة والخصوبة، أم نتابع رحلة الحمل المباركة؟) 🥰"
        } else {
            val tipSnippet = if (jouriMemory.learningGeneration > 0 && jouriMemory.discoveredPatterns.isNotEmpty()) {
                "\n\n🧠 ملاحظة من متابعتي لبياناتكِ: ${jouriMemory.nextFocusTip}"
            } else ""
            "أهلاً بعودتكِ يا صديقتي الغالية $motherName! 🌸 كيف حالكِ اليوم وكيف تشعرين؟ أنا $companionName هنا لأسمعكِ وأقدم لكِ الدعم خطوة بخطوة.$tipSnippet 🥰"
        }
    }

    val quickReplies = remember {
        listOf(
            "تحليل بياناتي وتطوري اليوم 🧠" to "ملخصي وتطور بياناتي اليوم وارتباط أعراضي بناءً على سجلاتي 🧠",
            "أسئلة لزيارة الطبيبة 🩺" to "جهّزي لي أهم النقاط والأسئلة لزيارة الطبيبة من بياناتي 🩺",
            "شربت كوب ماء 💧" to "سجّلي كوب ماء 💧",
            "أشعر بمغص/ألم 🥺" to "أشعر ببعض المغص والألم في بطني 🥺",
            "أشعر بصداع/تعب 😢" to "أشعر بصداع وتعب شديد 😢",
            "أشعر بتقلب مزاجي 💔" to "أشعر بتقلبات مزاجية وضيق 💔",
            "نصيحة الغذاء اليومية 🥑" to "أريد نصيحة غذائية مناسبة لمرحلتي 🥑",
            "ما هي مرحلتي الحالية؟ 🌸" to "ما هي مرحلتي الحالية وتفاصيلها؟ 🌸",
            "أنا بخير والحمد لله! 🥰" to "الحمد لله، أنا بخير وبصحة ممتازة اليوم! 🥰"
        )
    }

    var selectedCatalogCategory by remember { mutableStateOf("أعراض 🩺") }
    val catalogCategories = remember { listOf("أعراض 🩺", "أوجاع ⚡", "ضغط الدم ❤️", "التغذية 🥑", "نوم واسترخاء 🌙", "تحليلات وتقارير 📈", "أسئلة ❓") }
    val catalogSubItems = remember {
        mapOf(
            "أعراض 🩺" to listOf(
                "غثيان وترجيع 🤢" to "أشعر بغثيان وترجيع نفسي غامة",
                "إرهاق وخمول 😴" to "أشعر بتعب وإرهاق وخمول تام",
                "صداع ودوخة 😢" to "أشعر بصداع مستمر ودوخة شديدة",
                "تقلب مزاجي 💔" to "أشعر بتقلبات مزاجية وضيق حاد",
                "إمساك وعسر هضم 🥦" to "أعاني من إمساك وصعوبة هضم شديدة"
            ),
            "أوجاع ⚡" to listOf(
                "مغص وتقلصات 🥺" to "أشعر بتقلصات ومغص في الرحم وألم بطن",
                "ألم أسفل الظهر 🤰" to "أشعر بألم أسفل الظهر مزعج",
                "تورم القدمين 🦵" to "أعاني من تورم في القدمين واحتباس سوائل",
                "ألم المفاصل 🦴" to "أشعر بوجع وألم شديد في المفاصل والحوض"
            ),
            "ضغط الدم ❤️" to listOf(
                "الضغط العالي ⚠️" to "ما هي تفاصيل الضغط العالي والوقاية منه وأكلاته المناسبة؟",
                "الضغط الواطي 📉" to "ما هي تفاصيل الضغط الواطي وهبوط الدم والمشروبات المناسبة؟"
            ),
            "التغذية 🥑" to listOf(
                "أكلات للحديد 🩸" to "أريد أكلات مصرية غنية بالحديد لعلاج الأنيميا",
                "أغذية للكالسيوم 🥛" to "أريد أغذية مصرية غنية بالكالسيوم لتقوية العظام",
                "مصادر بروتين 💪" to "أريد وجبات مصرية غنية بالبروتين للغذاء والقوة",
                "خضروات ورقية 🥦" to "انصحيني بخضار وخضروات طازجة وفوائدها",
                "فاكهة مصرية 🍉" to "انصحيني بفاكهة وفواكه مصرية مفيدة ومكوناتها",
                "أعشاب مهدئة 🍵" to "انصحيني بمشروب وأعشاب دافئة مهدئة وفوائدها"
            ),
            "نوم واسترخاء 🌙" to listOf(
                "أرق وصعوبة نوم 🥱" to "أعاني من أرق وصعوبة في النوم ومحتاجة نصائح للراحة",
                "تمارين التنفس 🌸" to "كيف أمارس تمرين التنفس المهدئ لتقليل التوتر؟",
                "وضعية النوم الآمنة 🤰" to "ما هي وضعيات النوم الصحية والآمنة أثناء الحمل والنفاس؟"
            ),
            "تحليلات وتقارير 📈" to listOf(
                "ارتباط الماء بالأعراض 💧" to "كيف يرتبط شرب الماء بنوبات الصداع والإرهاق والإمساك؟",
                "النشاط وجودة النوم 🌙" to "ما هو ارتباط المشي والنشاط البدني بجودة النوم وعمقه؟",
                "التقرير الطبي الشامل 📋" to "كيف أستخرج تقريراً صحياً شاملاً لمشاركته مع طبيبتي؟"
            ),
            "أسئلة ❓" to listOf(
                "المشي والحركة 🚶‍♀️" to "هل المشي والحركة مفيدان في حالتي؟",
                "عداد ركلات الجنين 👶" to "كيف أحسب ركلات الجنين وتتبع حركته؟",
                "قاعدة الولادة 5-1-1 ⏱️" to "ما هي قاعدة 5-1-1 لحساب الانقباضات والولادة؟",
                "وسائل منع الحمل 🛡️" to "ما هي أنواع وسائل منع الحمل المتاحة وما يناسب فترة الرضاعة أو بعد التعافي؟",
                "رخصة الصيام والعبادة 🌙" to "ما هي تفاصيل قضاء الصيام والعبادات ورخصة الإفطار؟"
            )
        )
    }

    LaunchedEffect(persistedHistory) {
        if (!hasInitializedHistory) {
            hasInitializedHistory = true
            if (persistedHistory.isNotEmpty()) {
                messages.clear()
                messages.addAll(persistedHistory)
            } else {
                messages.add(Pair(buildWelcomeMessage(), false))
            }
        }
    }

    LaunchedEffect(messages.size, isTyping, isStreaming) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    // Helper to handle message response (caller already added user message bubble)
    suspend fun handleMessageResponse(text: String) {
        val normalizedText = text.trim().lowercase()
        val isThemeRequest = normalizedText.contains("لون") ||
                             normalizedText.contains("ألوان") ||
                             normalizedText.contains("الوان") ||
                             normalizedText.contains("الوضع الفاتح") ||
                             normalizedText.contains("الوضع الداكن") ||
                             normalizedText.contains("فاتح") ||
                             normalizedText.contains("داكن") ||
                             normalizedText.contains("مظلم") ||
                             normalizedText.contains("مضيء") ||
                             normalizedText.contains("ثيم") ||
                             normalizedText.contains("مظهر")

        if (isThemeRequest) {
            val switchToDark = normalizedText.contains("داكن") ||
                               normalizedText.contains("غامق") ||
                               normalizedText.contains("مظلم") ||
                               normalizedText.contains("ليل") ||
                               normalizedText.contains("أسود") ||
                               normalizedText.contains("اسود")

            val switchToLight = normalizedText.contains("فاتح") ||
                                normalizedText.contains("مضيء") ||
                                normalizedText.contains("نهار") ||
                                normalizedText.contains("أبيض") ||
                                normalizedText.contains("ابيض")

            val reply = when {
                switchToDark -> {
                    viewModel.setThemeMode(true)
                    "من عيوني يا غالية! 🌸✨ تم تغيير مظهر التطبيق إلى الوضع الداكن المريح للعينين في الليل. أتمنى لكِ تصفحاً مريحاً ورعاية صحية هادئة لقلبكِ الرقيق 💕🌃"
                }
                switchToLight -> {
                    viewModel.setThemeMode(false)
                    "أبشري يا روحي! 🌸✨ تم تحويل ألوان التطبيق إلى الوضع الفاتح واللطيف ليكون مشرقاً مثل عينيكِ الجميلتين ☀️ أتمنى لكِ يوماً سعيداً ومليئاً بالنشاط والحيوية 🥰💛"
                }
                else -> {
                    val currentDark = settingsState?.isDarkMode ?: true
                    viewModel.setThemeMode(!currentDark)
                    if (currentDark) {
                        "أبشري يا روحي! 🌸✨ تم تحويل ألوان التطبيق إلى الوضع الفاتح واللطيف ليكون مشرقاً مثل عينيكِ الجميلتين ☀️ أتمنى لكِ يوماً سعيداً ومليئاً بالنشاط والحيوية 🥰"
                    } else {
                        "من عيوني يا غالية! 🌸✨ تم تغيير مظهر التطبيق إلى الوضع الداكن المريح للعينين في الليل. أتمنى لكِ تصفحاً مريحاً ورعاية صحية هادئة لقلبكِ الرقيق 💕🌃"
                    }
                }
            }
            messages.add(Pair(reply, false))
            isTyping = false
            viewModel.saveJouriChatHistory(messages.toList())
            return
        }

        // Urgent symptoms safety triage first
        val urgentAlert = com.example.data.SymptomTriage.checkUrgentSymptoms(text, isPregnant = pregState?.isPregnant == true)
        if (urgentAlert != null) {
            messages.add(Pair("${urgentAlert.title}\n\n${urgentAlert.message}", false))
            isTyping = false
            viewModel.saveJouriChatHistory(messages.toList())
            return
        }

        // Build recent conversation history excluding the current pending user turn
        val priorMessages = if (messages.isNotEmpty() && messages.last().second) messages.dropLast(1) else messages.toList()
        val historyPairs = mutableListOf<Pair<String, String>>()
        var histIdx = priorMessages.size - 1
        while (histIdx >= 1 && historyPairs.size < 4) {
            val uMsg = priorMessages.getOrNull(histIdx - 1)
            val bMsg = priorMessages.getOrNull(histIdx)
            if (uMsg != null && bMsg != null && uMsg.second && !bMsg.second) {
                historyPairs.add(0, Pair(uMsg.first, bMsg.first.trim()))
                histIdx -= 2
            } else {
                histIdx--
            }
        }

        // Query static SQL cache (dynamic health questions automatically bypass cache)
        val cachedAnswer = viewModel.getCachedAnswer(text)
        if (cachedAnswer != null) {
            messages.add(Pair(cachedAnswer, false))
            isTyping = false
            viewModel.saveJouriChatHistory(messages.toList())
            return
        }

        // Local engine check + live context + evolved background memory
        val phaseInfo = viewModel.getCurrentCyclePhase()
        val waterLog = viewModel.todayWaterLogState.value?.amountMl ?: 0
        val steps = todayStepsState?.steps ?: 0
        val target = settingsState?.dailyStepTarget ?: 6000
        val liveContextSummary = viewModel.buildJouriLivePromptContext()
        val offlineResponse = OfflineJouriEngine.getResponse(
            userInput = text,
            motherName = pregState?.motherName,
            phaseInfo = phaseInfo,
            pregnancyState = pregState,
            todayWaterLogged = waterLog,
            companionName = companionName,
            weatherInfo = weatherState,
            todaySteps = steps,
            targetSteps = target,
            memoryProfile = jouriMemory,
            liveSummary = liveContextSummary
        )

        // Execute local database actions if matched
        fun executeOfflineAction(actionType: String?, actionValue: Any?) {
            actionType?.let { action ->
                when (action) {
                    "water" -> {
                        val amt = actionValue as? Int ?: 250
                        viewModel.addWater(amt)
                    }
                    "steps" -> {
                        val stepsCount = actionValue as? Int ?: 0
                        if (stepsCount > 0) viewModel.addSteps(stepsCount)
                    }
                    "sleep" -> {
                        val hrs = actionValue as? Double ?: 0.0
                        if (hrs >= 0.5) {
                            val end = System.currentTimeMillis()
                            val start = end - (hrs * 3600_000.0).toLong()
                            val quality = when {
                                hrs in 7.0..9.0 -> 88
                                hrs in 6.0..7.0 -> 74
                                hrs >= 9.0 -> 80
                                else -> 58
                            }
                            viewModel.addSleepLog(
                                startTime = start,
                                endTime = end,
                                qualityScore = quality,
                                notes = "مسجّل تلقائياً عبر $companionName 🌙"
                            )
                        }
                    }
                    "bp" -> {
                        val pair = actionValue as? Pair<*, *>
                        val sys = pair?.first as? Int
                        val dia = pair?.second as? Int
                        if (sys != null && dia != null) {
                            viewModel.addBloodPressureLog(sys, dia, null, "مسجّل تلقائياً عبر $companionName 🩺")
                        }
                    }
                    "med_taken" -> {
                        val medName = actionValue as? String ?: ""
                        if (medName.isNotBlank()) {
                            viewModel.markMedicationTakenByName(medName)
                        }
                    }
                    "symptom" -> {
                        val pair = actionValue as? Pair<*, *>
                        val symName = pair?.first as? String ?: "مغص وألم"
                        val severity = pair?.second as? Int ?: 5
                        viewModel.addSymptom(symName, severity, "مسجّل تلقائياً بواسطة رفيقتكِ $companionName 🌸")
                    }
                    "profile" -> {
                        val newName = actionValue as? String ?: ""
                        if (newName.isNotEmpty()) {
                            viewModel.setMotherProfile(
                                motherName = newName,
                                babyName = null,
                                userPhase = null,
                                lastPeriodDate = null,
                                preWeight = null,
                                height = null
                            )
                        }
                    }
                    "birthdate" -> {
                        val bday = actionValue as? Long
                        if (bday != null) {
                            viewModel.updateUserBirthDate(bday)
                        }
                    }
                    "food_list" -> {
                        val list = (actionValue as? List<*>)?.filterIsInstance<com.example.data.EgyptianFoodEntity>()
                        list?.forEach { food ->
                            val mealType = if (food.category == "drink") "مشروب" else "وجبة"
                            viewModel.addNutritionMeal(
                                mealType = mealType,
                                description = food.name,
                                calories = food.calories,
                                iron = food.protein * 0.1,
                                folate = food.carbs * 0.2,
                                calcium = food.fat * 0.5,
                                omega3 = food.protein * 0.01
                            )
                        }
                    }
                    "craving_save" -> {
                        val foodName = actionValue as? String ?: ""
                        if (foodName.isNotEmpty()) {
                            val type = when {
                                foodName.contains("شوكو") || foodName.contains("شيكو") || foodName.contains("كاكاو") || foodName.contains("كيك") || foodName.contains("حلو") -> "Chocolate"
                                foodName.contains("ليمون") || foodName.contains("برتقال") || foodName.contains("موالح") || foodName.contains("حامض") -> "Sour"
                                foodName.contains("مخلل") || foodName.contains("فسيخ") || foodName.contains("رنجة") || foodName.contains("ملح") || foodName.contains("حادق") -> "Salty"
                                foodName.contains("فلفل") || foodName.contains("شطة") || foodName.contains("حار") -> "Spicy"
                                else -> "Sweet"
                            }
                            viewModel.addCravingLog(
                                cravingItem = foodName,
                                cravingType = type,
                                intensity = 7,
                                notes = "تم التسجيل تلقائياً عبر محادثتكِ الودية والدافئة مع رفيقتكِ جوري 🌸"
                            )
                        }
                    }
                }
            }
        }

        val systemPrompt = """
            أنتِ "$companionName"، رفيقة صحية ذكية ودافئة وحنونة للمرأة العربية والأم. تتحدثين بعربية واضحة وودودة وعملية مع لمسة دافئة غير مبالغ فيها.
            التزمي بتقديم إجابات مركّزة ومفيدة وسهلة القراءة بنقاط قصيرة عند الحاجة، دون تشخيص طبي قاطع مع التوجيه للطبيبة عند وجود مؤشرات خطر.

            السياق الحي للمستخدمة وذاكرتكِ التطورية من بياناتها الفعلية:
            $liveContextSummary

            تعليمات الأفعال الذكية التلقائية:
            إذا أخبرتكِ المستخدمة في رسالتها أنها شربت ماءً، مشت خطوات، نامت ساعات محددة، تناولت دواءً، قاست ضغط الدم، تناولت وجبة، شعرت بعرض جديد، أرضعت طفلها، أو تريد تحديد موعد طبي؛ يمكنكِ إلحاق سطر واحد فقط في نهاية الرد بصيغة:
            [ACTION:{"type":"water","ml":250}] أو [ACTION:{"type":"steps","steps":3000}] أو [ACTION:{"type":"sleep","hours":7.5}] أو [ACTION:{"type":"med_taken","name":"الحديد"}] أو [ACTION:{"type":"bp","systolic":120,"diastolic":80}] أو [ACTION:{"type":"symptom","name":"صداع","severity":5}] أو [ACTION:{"type":"meal","mealType":"غداء","description":"سلطة وعدس","calories":320,"iron":5.0,"calcium":90.0}] أو [ACTION:{"type":"appointment","title":"متابعة طبيبة","daysFromNow":2}] أو [ACTION:{"type":"baby_feed","feedType":"رضاعة طبيعية","durationMinutes":15}]
            ألحقي [ACTION:...] فقط عند وجود بيانات فعلية واضحة للتسجيل.
        """.trimIndent()

        // Execute local database action immediately whenever detected
        if (offlineResponse.isSpecificMatch && offlineResponse.actionType != null) {
            executeOfflineAction(offlineResponse.actionType, offlineResponse.actionValue)
        }

        if (isOfflineMode) {
            if (!offlineResponse.isSpecificMatch) {
                kotlinx.coroutines.delay(180)
            }
            messages.add(Pair(offlineResponse.replyText, false))
            viewModel.saveCachedAnswer(text, offlineResponse.replyText)
            isTyping = false
            viewModel.saveJouriChatHistory(messages.toList())
            if (ttsAutoRead) speechManager.speak(offlineResponse.replyText)
            return
        }

        // Online Cloud SSE Streaming Mode
        if (offlineResponse.isSpecificMatch && offlineResponse.actionType != null) {
            // Confirm local DB write immediately, then smoothly stream a short contextual follow-up
            val baseConfirm = offlineResponse.replyText
            messages.add(Pair(baseConfirm, false))
            val targetIdx = messages.size - 1
            isTyping = false
            isStreaming = true

            val enrichmentPrompt = "قامت المستخدمة للتو بـ: «$text»، وتم حفظ التسجيل بنجاح في قاعدة بياناتها. قدّمي تعليقاً أو نصيحة تكميلية قصيرة ومخصصة (سطرين أو ثلاثة فقط) مرتبطة ببياناتها وذاكرتها التطورية."
            var streamedExtra = ""
            GeminiService.streamGenerateContent(enrichmentPrompt, systemPrompt, historyPairs).collect { event ->
                when (event) {
                    is GeminiStreamEvent.Chunk -> {
                        streamedExtra += event.delta
                        val preview = JouriActionParser.sanitizeStreamingPreview(streamedExtra)
                        if (targetIdx < messages.size && preview.isNotBlank()) {
                            messages[targetIdx] = Pair("$baseConfirm\n\n✨ ${preview.trimStart()}", false)
                        }
                    }
                    is GeminiStreamEvent.Completed -> {
                        val parsed = JouriActionParser.extractAndStrip(event.fullText)
                        val actionNotice = viewModel.executeJouriActions(parsed.actions)
                        val finalExtra = buildString {
                            if (parsed.displayText.isNotBlank()) append(parsed.displayText)
                            if (actionNotice != null) {
                                if (isNotEmpty()) append("\n\n")
                                append(actionNotice)
                            }
                        }.trim()
                        val finalBubble = if (finalExtra.isNotBlank()) "$baseConfirm\n\n✨ $finalExtra" else baseConfirm
                        if (targetIdx < messages.size) {
                            messages[targetIdx] = Pair(finalBubble, false)
                        }
                        isStreaming = false
                        viewModel.saveJouriChatHistory(messages.toList())
                        if (ttsAutoRead) speechManager.speak(finalBubble)
                    }
                    is GeminiStreamEvent.Error -> {
                        isStreaming = false
                        viewModel.saveJouriChatHistory(messages.toList())
                        if (ttsAutoRead) speechManager.speak(baseConfirm)
                    }
                }
            }
        } else {
            // Full live streaming response
            var streamMsgIdx = -1
            val accumulated = StringBuilder()
            isStreaming = true
            GeminiService.streamGenerateContent(text, systemPrompt, historyPairs).collect { event ->
                when (event) {
                    is GeminiStreamEvent.Chunk -> {
                        accumulated.append(event.delta)
                        val cleanPreview = JouriActionParser.sanitizeStreamingPreview(accumulated.toString())
                        if (streamMsgIdx == -1) {
                            isTyping = false
                            messages.add(Pair(cleanPreview.ifBlank { "..." }, false))
                            streamMsgIdx = messages.size - 1
                        } else if (streamMsgIdx < messages.size && cleanPreview.isNotBlank()) {
                            messages[streamMsgIdx] = Pair(cleanPreview, false)
                        }
                    }
                    is GeminiStreamEvent.Completed -> {
                        isTyping = false
                        isStreaming = false
                        val parsed = JouriActionParser.extractAndStrip(event.fullText)
                        val actionNotice = viewModel.executeJouriActions(parsed.actions)
                        val finalText = buildString {
                            append(parsed.displayText)
                            if (actionNotice != null) {
                                append("\n\n")
                                append(actionNotice)
                            }
                        }.trim()
                        if (streamMsgIdx >= 0 && streamMsgIdx < messages.size) {
                            messages[streamMsgIdx] = Pair(finalText, false)
                        } else {
                            messages.add(Pair(finalText, false))
                        }
                        if (actionNotice == null) {
                            viewModel.saveCachedAnswer(text, parsed.displayText)
                        }
                        viewModel.saveJouriChatHistory(messages.toList())
                        if (ttsAutoRead && parsed.displayText.isNotBlank()) {
                            speechManager.speak(parsed.displayText)
                        }
                    }
                    is GeminiStreamEvent.Error -> {
                        isTyping = false
                        isStreaming = false
                        val fallbackReply = "${offlineResponse.replyText}\n\n⚠️ تعذر الاتصال بالسحابة حالياً (${event.arabicReason})"
                        if (streamMsgIdx >= 0 && streamMsgIdx < messages.size) {
                            messages[streamMsgIdx] = Pair(fallbackReply, false)
                        } else {
                            messages.add(Pair(fallbackReply, false))
                        }
                        viewModel.saveJouriChatHistory(messages.toList())
                        if (ttsAutoRead) speechManager.speak(offlineResponse.replyText)
                    }
                }
            }
        }
    }

    fun submitUserMessage(rawText: String) {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty() || isTyping || isStreaming) return
        keyboardController?.hide()
        speechManager.stop()
        messages.add(Pair(trimmed, true))
        isTyping = true
        coroutineScope.launch {
            handleMessageResponse(trimmed)
        }
    }

    // Voice input launcher (Arabic SpeechRecognizer Intent)
    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()?.trim().orEmpty()
            if (spoken.isNotBlank()) {
                submitUserMessage(spoken)
            }
        }
    }

    // Zero-permission Photo Picker for Gemini Vision analysis (Food plate or Vitamin/Medicine label)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null || isTyping || isStreaming) return@rememberLauncherForActivityResult
        when {
            isApiKeyMissing -> {
                showMissingKeyDialog = true
                return@rememberLauncherForActivityResult
            }
            !isNetworkAvailable -> {
                Toast.makeText(context, "تحليل الصور بالذكاء الاصطناعي يتطلب اتصالاً بالإنترنت 🌐", Toast.LENGTH_SHORT).show()
                return@rememberLauncherForActivityResult
            }
            !cloudAiConsent -> {
                showConsentDialog = true
                return@rememberLauncherForActivityResult
            }
        }

        keyboardController?.hide()
        speechManager.stop()
        messages.add(Pair("📸 أرسلتُ صورة لتحليل الوجبة أو الفيتامين/الدواء", true))
        isTyping = true
        isStreaming = true

        coroutineScope.launch {
            val base64 = GeminiService.compressImageUriToBase64(context, uri)
            if (base64.isNullOrBlank()) {
                isTyping = false
                isStreaming = false
                messages.add(Pair("⚠️ تعذر قراءة الصورة المختارة، جربي صورة أخرى أوضح.", false))
                return@launch
            }
            val liveCtx = viewModel.buildJouriLivePromptContext()
            val visionSystem = """
                أنتِ "$companionName"، رفيقة صحية ذكية للمرأة العربية والأم.
                حلّلي الصورة المرفقة بدقة وبالعربية الواضحة:
                1) إذا كانت وجبة أو مشروباً: اذكري المكونات التقديرية والسعرات والفوائد الغذائية للمرأة/الحامل/المرضع، وألحقي [ACTION:{"type":"meal","mealType":"وجبة","description":"اسم الوجبة المختصر","calories":350,"iron":3.0,"calcium":80.0}] في نهاية الرد.
                2) إذا كانت علبة دواء أو فيتامين أو تحليل: اقرئي الاسم والجرعة الموضحة وقدّمي إرشادات السلامة العامة مع التوصية بمراجعة الطبيبة قبل تغيير الجرعات، ولا تكتبي تشخيصاً قطعياً.
                بياناتها الحالية:
                $liveCtx
            """.trimIndent()
            val visionPrompt = "حلّلي هذه الصورة من فضلكِ وقدّمي الخلاصة العملية المناسبة لحالتي."

            var streamMsgIdx = -1
            val accumulated = StringBuilder()
            GeminiService.streamGenerateContentWithImage(
                prompt = visionPrompt,
                imageBase64 = base64,
                systemInstruction = visionSystem
            ).collect { event ->
                when (event) {
                    is GeminiStreamEvent.Chunk -> {
                        accumulated.append(event.delta)
                        val cleanPreview = JouriActionParser.sanitizeStreamingPreview(accumulated.toString())
                        if (streamMsgIdx == -1) {
                            isTyping = false
                            messages.add(Pair(cleanPreview.ifBlank { "..." }, false))
                            streamMsgIdx = messages.size - 1
                        } else if (streamMsgIdx < messages.size && cleanPreview.isNotBlank()) {
                            messages[streamMsgIdx] = Pair(cleanPreview, false)
                        }
                    }
                    is GeminiStreamEvent.Completed -> {
                        isTyping = false
                        isStreaming = false
                        val parsed = JouriActionParser.extractAndStrip(event.fullText)
                        val actionNotice = viewModel.executeJouriActions(parsed.actions)
                        val finalText = buildString {
                            append(parsed.displayText)
                            if (actionNotice != null) {
                                append("\n\n")
                                append(actionNotice)
                            }
                        }.trim()
                        if (streamMsgIdx >= 0 && streamMsgIdx < messages.size) {
                            messages[streamMsgIdx] = Pair(finalText, false)
                        } else {
                            messages.add(Pair(finalText, false))
                        }
                        viewModel.saveJouriChatHistory(messages.toList())
                        if (ttsAutoRead && parsed.displayText.isNotBlank()) {
                            speechManager.speak(parsed.displayText)
                        }
                    }
                    is GeminiStreamEvent.Error -> {
                        isTyping = false
                        isStreaming = false
                        val errReply = "⚠️ تعذر تحليل الصورة سحابياً حالياً: ${event.arabicReason}"
                        if (streamMsgIdx >= 0 && streamMsgIdx < messages.size) {
                            messages[streamMsgIdx] = Pair(errReply, false)
                        } else {
                            messages.add(Pair(errReply, false))
                        }
                        viewModel.saveJouriChatHistory(messages.toList())
                    }
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Card(
                colors = CardDefaults.cardColors(containerColor = SoftTheme.CardSlate),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth(0.95f)
                    .widthIn(max = 560.dp)
                    .fillMaxHeight(0.88f)
                    .padding(vertical = 8.dp)
            ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp)
            ) {
                // Header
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
                        val currentJouriExpression = remember(isTyping, isStreaming, activeSuggestedAction, lastMessageText) {
                            when {
                                isTyping || isStreaming -> JouriExpressionState.ATTENTIVE_LISTENING
                                activeSuggestedAction == "danger" || lastMessageText.contains("خطر") || lastMessageText.contains("طوارئ") || lastMessageText.contains("نزيف") || lastMessageText.contains("ألم") -> JouriExpressionState.REASSURING
                                lastMessageText.contains("مبروك") || lastMessageText.contains("إنجاز") || lastMessageText.contains("ممتاز") || lastMessageText.contains("احتفال") || lastMessageText.contains("رائع") -> JouriExpressionState.CELEBRATORY
                                else -> JouriExpressionState.WARM_HAPPY
                            }
                        }
                        JouriAvatar(expression = currentJouriExpression, size = 40.dp)
                        Column {
                            Text(
                                text = "$companionName صديقتكِ الذكية",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = SoftTheme.TextWhite
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .background(if (isOfflineMode) SoftTheme.MintTeal else Color(0xFF4CAF50), CircleShape)
                                )
                                Text(
                                    text = if (isOfflineMode) {
                                        if (isApiKeyMissing) "محلي • أضيفي مفتاح API ⚡" else "الوضع المحلي (أوفلاين) 📴"
                                    } else {
                                        "متصل ($savedModelName) ⚡"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SoftTheme.SoftGray,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Auto-read TTS toggle (48.dp touch target)
                        IconButton(
                            onClick = {
                                val next = !ttsAutoRead
                                viewModel.setJouriTtsAutoRead(next)
                                if (!next) speechManager.stop()
                                Toast.makeText(
                                    context,
                                    if (next) "تم تفعيل القراءة الصوتية التلقائية 🔊" else "تم إيقاف القراءة التلقائية 🔇",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            modifier = Modifier.testTag("jouri_tts_toggle_btn")
                        ) {
                            Icon(
                                imageVector = if (ttsAutoRead) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                                contentDescription = "القراءة الصوتية التلقائية",
                                tint = if (ttsAutoRead) SoftTheme.MintTeal else SoftTheme.SoftGray,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        // Cloud/Offline Mode Switcher (48.dp touch target)
                        IconButton(
                            onClick = {
                                when {
                                    isApiKeyMissing -> showMissingKeyDialog = true
                                    !isNetworkAvailable -> Toast.makeText(
                                        context,
                                        "لا يوجد اتصال بالإنترنت حالياً — تعمل جوري بالوضع المحلي 🌸",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    !cloudAiConsent -> showConsentDialog = true
                                    else -> manualOfflineOverride = !manualOfflineOverride
                                }
                            },
                            modifier = Modifier.testTag("jouri_mode_toggle_btn")
                        ) {
                            Icon(
                                imageVector = when {
                                    isApiKeyMissing -> Icons.Default.VpnKey
                                    isOfflineMode -> Icons.Default.Lock
                                    else -> Icons.Default.AutoAwesome
                                },
                                contentDescription = "تبديل وضع الذكاء الاصطناعي",
                                tint = if (isOfflineMode) SoftTheme.SoftPink else SoftTheme.MintTeal,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        // Clear chat history button (48.dp touch target)
                        IconButton(
                            onClick = {
                                speechManager.stop()
                                viewModel.clearJouriChatHistory()
                                messages.clear()
                                messages.add(Pair(buildWelcomeMessage(), false))
                                Toast.makeText(context, "تم مسح سجل المحادثة 🧹", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.testTag("jouri_clear_chat_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = "مسح المحادثة",
                                tint = SoftTheme.SoftGray,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(onClick = {
                            speechManager.stop()
                            onDismiss()
                        }) {
                            Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = SoftTheme.SoftGray)
                        }
                    }
                }

                // Background Learning Insight Strip (1-tap analysis)
                Surface(
                    onClick = {
                        submitUserMessage("ملخصي وتطور بياناتي اليوم وارتباط أعراضي بناءً على سجلاتي 🧠")
                    },
                    color = SoftTheme.DeepSlate.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, SoftTheme.MintTeal.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 4.dp)
                        .testTag("jouri_memory_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("🧠", fontSize = 16.sp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "تطور جوري (الجيل #${jouriMemory.learningGeneration} • ${jouriMemory.totalAnalyzedRecords} سجل)",
                                style = MaterialTheme.typography.labelSmall,
                                color = SoftTheme.MintTeal,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = jouriMemory.nextFocusTip,
                                style = MaterialTheme.typography.bodySmall,
                                color = SoftTheme.TextWhite,
                                fontSize = 11.sp,
                                maxLines = 2
                            )
                        }
                        Text(
                            text = "تحليل",
                            style = MaterialTheme.typography.labelSmall,
                            color = SoftTheme.SoftPink,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp),
                    color = SoftTheme.DeepSlate.copy(alpha = 0.5f)
                )

                // Message List
                JouriChatMessageList(
                    messages = messages,
                    isTyping = isTyping,
                    companionName = companionName,
                    listState = listState,
                    modifier = Modifier.weight(1f),
                    onSpeakMessage = { textToSpeak -> speechManager.speak(textToSpeak) },
                    isSpeaking = speechManager.isSpeaking.value
                )

                // Smart Direct-Link Suggested Tool Button
                activeSuggestedAction?.let { action ->
                    val target = when (action) {
                        "fetal_kicks" -> ToolTarget("فتح عداد ركلات الجنين 👶", Icons.Default.Favorite, 4, "fetal_kicks")
                        "contractions" -> ToolTarget("فتح عداد انقباضات الرحم ⏱️", Icons.Default.PlayArrow, 4, "contractions")
                        "qada" -> ToolTarget("تتبع قضاء الصيام والعبادات 🌙", Icons.Default.Star, 4, "qada")
                        "journal" -> ToolTarget("فتح المذكرات واليوميات السرية 📝", Icons.Default.Edit, 4, "journal")
                        "meds" -> ToolTarget("تسجيل أدويتي وفيتاميناتي 💊", Icons.Default.Add, 3, null)
                        "water" -> ToolTarget("تسجيل شرب مياه 💧", Icons.Default.Info, 2, null)
                        "nutrition" -> ToolTarget("دليل الأغذية والوجبات المصرية 🍲", Icons.Default.Check, 2, null)
                        "craving" -> ToolTarget("فتح سجل الوحم والاشتهاء 🍉🍓", Icons.Default.FavoriteBorder, 4, "craving")
                        "sleep" -> ToolTarget("فتح محلل ومراقب النوم الذكي 🌙💤", Icons.Default.Notifications, 4, "sleep_analyzer")
                        "partner" -> ToolTarget("فتح رابط الرفيق ومشاركة الشريك 🔗❤️", Icons.Default.Share, 4, "partner_sync")
                        "pharmacy" -> ToolTarget("فتح الصيدلية المنزلية المتقدمة 💊📦", Icons.AutoMirrored.Filled.List, 4, "home_pharmacy")
                        "fitness" -> ToolTarget("فتح تمارين لياقة الحمل والنفاس 🧘‍♀️💪", Icons.Default.Star, 4, "fitness")
                        "maonaty" -> ToolTarget("فتح نظام معونتي المنزلي 📦🛒", Icons.Default.Home, 4, "maonaty")
                        "appointments" -> ToolTarget("تسجيل وحفظ مواعيد الأطباء 📅", Icons.Default.DateRange, 4, "appointments")
                        "smart_conception" -> ToolTarget("فتح حاسبة الحمل والخصوبة الذكية 🧠", Icons.Default.Info, 4, "smart_conception")
                        "contraceptive" -> ToolTarget("فتح سجل وسيلة منع الحمل 🛡️", Icons.Default.CheckCircle, 4, "contraceptive")
                        "danger" -> ToolTarget("فتح دليل علامات الخطر والطوارئ 🚨", Icons.Default.Warning, 4, "danger")
                        else -> ToolTarget("", Icons.Default.Build, 4, null)
                    }

                    if (target.buttonText.isNotEmpty()) {
                        Button(
                            onClick = {
                                if (target.subscreen != null) {
                                    viewModel.setActiveSubScreen(target.subscreen)
                                }
                                onNavigateToTab(target.targetPage)
                                onDismiss()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = SoftTheme.MintTeal),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(target.icon, contentDescription = null, tint = SoftTheme.DeepSlate)
                                Text(
                                    text = target.buttonText,
                                    color = SoftTheme.DeepSlate,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text("⚡", fontSize = 16.sp)
                            }
                        }
                    }
                }

                // Quick Prompts Row (1-tap popular queries including data evolution)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    items(quickReplies) { (label, fullPrompt) ->
                        FilterChip(
                            selected = false,
                            onClick = { submitUserMessage(fullPrompt) },
                            label = { Text(label, fontSize = 11.sp, color = SoftTheme.TextWhite) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = SoftTheme.DeepSlate,
                                labelColor = SoftTheme.TextWhite
                            ),
                            border = BorderStroke(1.dp, SoftTheme.SoftPink.copy(alpha = 0.3f)),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                // Interactive Multi-Category Ready-To-Use Catalog
                JouriConsultationCatalog(
                    categories = catalogCategories,
                    subItems = catalogSubItems,
                    selectedCategory = selectedCatalogCategory,
                    onSelectCategory = { selectedCatalogCategory = it },
                    onSelectOption = { fullText -> submitUserMessage(fullText) }
                )

                // Input Bar (Photo Vision + Voice Input + Text Field + Send)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            if (!isTyping && !isStreaming) {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        },
                        enabled = !isTyping && !isStreaming,
                        modifier = Modifier
                            .size(48.dp)
                            .background(SoftTheme.DeepSlate, CircleShape)
                            .testTag("jouri_photo_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhotoCamera,
                            contentDescription = "تحليل صورة وجبة أو دواء",
                            tint = SoftTheme.MintTeal,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            if (!isTyping && !isStreaming) {
                                try {
                                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-EG")
                                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ar")
                                        putExtra(RecognizerIntent.EXTRA_PROMPT, "تحدثي مع $companionName الآن...")
                                    }
                                    speechLauncher.launch(intent)
                                } catch (_: ActivityNotFoundException) {
                                    Toast.makeText(context, "خدمة الإدخال الصوتي غير متوفرة على هذا الجهاز", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        enabled = !isTyping && !isStreaming,
                        modifier = Modifier
                            .size(48.dp)
                            .background(SoftTheme.DeepSlate, CircleShape)
                            .testTag("jouri_voice_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = "إدخال صوتي بالعربية",
                            tint = SoftTheme.SoftPink,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    OutlinedTextField(
                        value = inputMessage,
                        onValueChange = { inputMessage = it },
                        placeholder = { Text("اكتبي أو تحدثي مع $companionName...", color = SoftTheme.SoftGray, fontSize = 12.sp) },
                        trailingIcon = {
                            IconButton(onClick = { showVirtualKeyboard = !showVirtualKeyboard }) {
                                Text(if (showVirtualKeyboard) "💬" else "⌨️", fontSize = 18.sp)
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = SoftTheme.TextWhite,
                            unfocusedTextColor = SoftTheme.TextWhite,
                            focusedBorderColor = SoftTheme.SoftPink,
                            unfocusedBorderColor = SoftTheme.DeepSlate,
                            focusedContainerColor = SoftTheme.DeepSlate,
                            unfocusedContainerColor = SoftTheme.DeepSlate
                        ),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("jouri_input"),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Send
                        ),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                val userMsg = inputMessage.trim()
                                if (userMsg.isNotEmpty() && !isTyping && !isStreaming) {
                                    inputMessage = ""
                                    submitUserMessage(userMsg)
                                }
                            }
                        ),
                        maxLines = 3
                    )

                    IconButton(
                        onClick = {
                            val userMsg = inputMessage.trim()
                            if (userMsg.isNotEmpty() && !isTyping && !isStreaming) {
                                inputMessage = ""
                                submitUserMessage(userMsg)
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .background(SoftTheme.SoftPink, CircleShape)
                            .testTag("jouri_send_btn"),
                        enabled = inputMessage.trim().isNotEmpty() && !isTyping && !isStreaming
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "إرسال",
                            tint = SoftTheme.TextWhite,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Arabic Virtual Keyboard
                if (showVirtualKeyboard) {
                    ArabicVirtualKeyboard(
                        onCharClick = { inputMessage += it },
                        onSpaceClick = { inputMessage += " " },
                        onBackspaceClick = {
                            if (inputMessage.isNotEmpty()) {
                                inputMessage = inputMessage.dropLast(1)
                            }
                        },
                        onClearClick = { inputMessage = "" }
                    )
                }
            }
        }
        }
    }

    if (showConsentDialog) {
        CloudAiConsentDialog(
            onDismiss = { showConsentDialog = false },
            onKeepOffline = {
                viewModel.setCloudAiConsent(false)
                showConsentDialog = false
                manualOfflineOverride = true
            },
            onAcceptCloud = {
                viewModel.setCloudAiConsent(true)
                showConsentDialog = false
                manualOfflineOverride = false
            }
        )
    }

    if (showMissingKeyDialog) {
        AlertDialog(
            onDismissRequest = { showMissingKeyDialog = false },
            title = {
                Text(
                    "⚡ تفعيل الذكاء السحابي السريع",
                    fontWeight = FontWeight.Bold,
                    color = SoftTheme.SoftPink
                )
            },
            text = {
                Text(
                    "تعمل جوري الآن بالوضع المحلي المجاني بالكامل. لتفعيل الردود السحابية التفاعلية عبر Gemini (Streaming)، أضيفي مفتاح Google AI Studio في الإعدادات بخطوة واحدة.",
                    color = SoftTheme.TextWhite,
                    style = MaterialTheme.typography.bodySmall,
                    lineHeight = 20.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showMissingKeyDialog = false
                        onOpenSettings()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SoftTheme.SoftPink)
                ) {
                    Text("فتح إعدادات المفتاح ⚡", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showMissingKeyDialog = false }) {
                    Text("لاحقاً", color = SoftTheme.SoftGray)
                }
            },
            containerColor = SoftTheme.CardSlate
        )
    }
}

