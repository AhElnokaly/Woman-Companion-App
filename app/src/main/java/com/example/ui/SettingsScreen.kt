package com.example.ui

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.example.util.BackupManager
import android.widget.Toast
import java.io.File
import com.example.ui.settings.*
import com.example.ui.profile.EditProfileDialog
import com.example.viewmodel.*

@Composable
fun AppLockScreen(
    viewModel: WomanCompanionViewModel,
    onSuccess: () -> Unit
) {
    val settings by viewModel.appLockSettingsState.collectAsStateWithLifecycle()
    var pinInput by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SoftTheme.BackgroundBrush)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = "قفل التطبيق",
                    tint = SoftTheme.SoftPink,
                    modifier = Modifier.size(72.dp)
                )

                Text(
                    text = "جوري 🌸",
                    style = MaterialTheme.typography.headlineMedium,
                    color = SoftTheme.TextWhite,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = if (settings?.isStealthModeEnabled == true) "تأكيد الهوية للوصول" else "الرجاء إدخال رمز المرور PIN لحماية خصوصيتك",
                    style = MaterialTheme.typography.bodyLarge,
                    color = SoftTheme.SoftGray,
                    textAlign = TextAlign.Center
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    repeat(4) { idx ->
                        val active = idx < pinInput.length
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(if (active) SoftTheme.SoftPink else SoftTheme.CardSlate)
                                .border(1.dp, SoftTheme.SoftGray, CircleShape)
                        )
                    }
                }

                if (showError) {
                    Text(
                        text = "رمز PIN غير صحيح، يرجى المحاولة مرة أخرى",
                        color = SoftTheme.RedDanger,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Custom keypad
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.width(280.dp)
                ) {
                    val rows = listOf(
                        listOf("1", "2", "3"),
                        listOf("4", "5", "6"),
                        listOf("7", "8", "9"),
                        listOf("مسح", "0", "موافق")
                    )
                    rows.forEach { row ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            row.forEach { char ->
                                Button(
                                    onClick = {
                                        showError = false
                                        when (char) {
                                            "مسح" -> {
                                                if (pinInput.isNotEmpty()) pinInput = pinInput.dropLast(1)
                                            }
                                            "موافق" -> {
                                                if (viewModel.unlockApp(pinInput)) {
                                                    onSuccess()
                                                } else {
                                                    showError = true
                                                    pinInput = ""
                                                }
                                            }
                                            else -> {
                                                if (pinInput.length < 4) {
                                                    pinInput += char
                                                    if (pinInput.length == 4) {
                                                        if (viewModel.unlockApp(pinInput)) {
                                                            onSuccess()
                                                        } else {
                                                            showError = true
                                                            pinInput = ""
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(60.dp)
                                        .testTag("keypad_$char"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = SoftTheme.CardSlate,
                                        contentColor = SoftTheme.TextWhite
                                    ),
                                    shape = RoundedCornerShape(16.dp),
                                    contentPadding = PaddingValues(0.dp)
                                ) {
                                    Text(
                                        text = char,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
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
fun SettingsScreen(
    viewModel: WomanCompanionViewModel,
    onNavigateBack: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val settings by viewModel.appLockSettingsState.collectAsStateWithLifecycle()
    val savedApiKey by viewModel.apiKeyFlow.collectAsStateWithLifecycle(initialValue = null)
    val savedBaseUrl by viewModel.apiBaseUrlFlow.collectAsStateWithLifecycle(initialValue = com.example.data.ApiKeyRepository.DEFAULT_BASE_URL)
    val savedModelName by viewModel.modelNameFlow.collectAsStateWithLifecycle(initialValue = com.example.data.ApiKeyRepository.DEFAULT_MODEL)
    val nifasDurationDays by viewModel.nifasDurationDaysState.collectAsStateWithLifecycle()
    val showPastPregnancyMemories by viewModel.showPastPregnancyMemoriesState.collectAsStateWithLifecycle()
    val apiKeyTestStatus by viewModel.apiKeyTestStatus.collectAsStateWithLifecycle()
    val jouriMemory by viewModel.jouriMemoryState.collectAsStateWithLifecycle()
    val isJouriEvolving by viewModel.isJouriEvolvingState.collectAsStateWithLifecycle()

    var pinCodeInput by remember { mutableStateOf("") }
    var isLockEnabled by remember { mutableStateOf(false) }
    var isStealthEnabled by remember { mutableStateOf(false) }
    var companionNameInput by remember { mutableStateOf("جوري") }
    var stepTargetInput by remember { mutableStateOf("6000") }
    var gitHubUrlInput by remember { mutableStateOf("") }
    var userApiKeyInput by remember { mutableStateOf("") }
    var userApiBaseUrlInput by remember { mutableStateOf(com.example.data.ApiKeyRepository.DEFAULT_BASE_URL) }
    var userModelNameInput by remember { mutableStateOf(com.example.data.ApiKeyRepository.DEFAULT_MODEL) }
    var isDarkModeLocal by remember { mutableStateOf(true) }
    var isApiKeySavedShow by remember { mutableStateOf(false) }

    val syncStatus by viewModel.gitHubSyncStatus.collectAsStateWithLifecycle()
    val pregState by viewModel.pregnancyState.collectAsStateWithLifecycle()
    var showEditProfileDialog by remember { mutableStateOf(false) }

    LaunchedEffect(savedApiKey) {
        savedApiKey?.let {
            userApiKeyInput = it
        }
    }

    LaunchedEffect(savedBaseUrl) {
        userApiBaseUrlInput = savedBaseUrl
    }

    LaunchedEffect(savedModelName) {
        userModelNameInput = savedModelName
    }

    LaunchedEffect(settings) {
        settings?.let {
            isLockEnabled = it.isLockEnabled
            isStealthEnabled = it.isStealthModeEnabled
            pinCodeInput = ""
            companionNameInput = it.companionName
            stepTargetInput = it.dailyStepTarget.toString()
            gitHubUrlInput = it.gitHubRepoUrl
                ?.takeIf { url -> !url.contains("your_username/your_repo") }
                ?: ""
            isDarkModeLocal = it.isDarkMode
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(SoftTheme.DeepSlate)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(onClick = onNavigateBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = SoftTheme.TextWhite)
                }
                Text("الإعدادات والأمان ⚙️", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = SoftTheme.TextWhite)
            }

            // Profile Card (تعديل بيانات المستخدمة والصحة والاسم)
            ProfileCard(
                pregnancy = pregState,
                onEditClick = { showEditProfileDialog = true }
            )

            // Exact Alarm Permission Card (Android 12+)
            val alarmManager = remember { context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager }
            val canScheduleExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager?.canScheduleExactAlarms() ?: true
            } else {
                true
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = SoftTheme.CardSlate),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
                border = androidx.compose.foundation.BorderStroke(1.dp, if (canScheduleExact) SoftTheme.MintTeal.copy(alpha = 0.3f) else SoftTheme.GoldFasting)
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("إذن المنبهات الدقيقة ⏰", fontWeight = FontWeight.Bold, color = SoftTheme.SoftPink)
                        Text(
                            if (canScheduleExact) "مفعّل ✅" else "معطّل ⚠️",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (canScheduleExact) SoftTheme.MintTeal else SoftTheme.GoldFasting
                        )
                    }
                    Text(
                        if (canScheduleExact)
                            "تذكيرات الأدوية والمواعيد ستصلكِ في وقتها المظبوط بالدقيقة."
                        else
                            "إذن المنبه الدقيق غير مفعّل، مما قد يؤدي لتأخير إشعارات الأدوية والمواعيد من النظام. يرجى تفعيله.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftTheme.SoftGray
                    )
                    if (!canScheduleExact) {
                        Button(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    try {
                                        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                            data = Uri.parse("package:${context.packageName}")
                                        }
                                        context.startActivity(intent)
                                    } catch (e: Exception) {
                                        val intent = Intent(Settings.ACTION_SETTINGS)
                                        context.startActivity(intent)
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = SoftTheme.GoldFasting),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("تفعيل إذن المنبهات الدقيقة الان ⚙️", color = androidx.compose.ui.graphics.Color.White)
                        }
                    }
                }
            }

            // Quiet Hours & Notification Control Card (ساعات الهدوء ومنع التراكم)
            val quietEnabled by viewModel.quietHoursEnabledState.collectAsStateWithLifecycle()
            val quietStart by viewModel.quietHoursStartHourState.collectAsStateWithLifecycle()
            val quietEnd by viewModel.quietHoursEndHourState.collectAsStateWithLifecycle()
            val waterReminderEnabled by viewModel.isWaterReminderEnabled.collectAsStateWithLifecycle()

            Card(
                colors = CardDefaults.cardColors(containerColor = SoftTheme.CardSlate),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth().testTag("quiet_hours_settings_card"),
                border = BorderStroke(1.dp, SoftTheme.SoftPink.copy(alpha = 0.25f))
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("ساعات الهدوء وتنظيم الإشعارات 🌙", fontWeight = FontWeight.Bold, color = SoftTheme.SoftPink)
                            Text(
                                "منع تذكيرات الماء والصيدلية والملخص الأسبوعي من إزعاجكِ ليلاً (مع إبقاء منبهات الأدوية والمواعيد الهامة).",
                                style = MaterialTheme.typography.bodySmall,
                                color = SoftTheme.SoftGray
                            )
                        }
                        Switch(
                            checked = quietEnabled,
                            onCheckedChange = { viewModel.setQuietHoursEnabled(it) },
                            modifier = Modifier.testTag("quiet_hours_toggle")
                        )
                    }

                    if (quietEnabled) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val nextStart = if (quietStart >= 23) 20 else quietStart + 1
                                    viewModel.setQuietHoursRange(nextStart, quietEnd)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("quiet_hours_start_btn"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("يبدأ: ${quietStart}:00", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = {
                                    val nextEnd = if (quietEnd >= 10) 5 else quietEnd + 1
                                    viewModel.setQuietHoursRange(quietStart, nextEnd)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("quiet_hours_end_btn"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("ينتهي: ${quietEnd}:00", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }

                    HorizontalDivider(color = SoftTheme.DeepSlate.copy(alpha = 0.5f), thickness = 0.5.dp)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("تذكيرات شرب الماء الذكية 💧", fontWeight = FontWeight.SemiBold, color = SoftTheme.TextWhite)
                            Text(
                                "إشعار واحد متجدد نهاراً يتوقف تلقائياً بمجرد إتمام هدفكِ اليومي.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SoftTheme.SoftGray
                            )
                        }
                        Switch(
                            checked = waterReminderEnabled,
                            onCheckedChange = { viewModel.toggleWaterReminders(it) },
                            modifier = Modifier.testTag("settings_water_reminders_toggle")
                        )
                    }
                }
            }

            // Gemini API Key & Streaming Speed Card
            Card(
                colors = CardDefaults.cardColors(containerColor = SoftTheme.CardSlate),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth().testTag("gemini_api_settings_card"),
                border = BorderStroke(1.dp, SoftTheme.SoftPink.copy(alpha = 0.28f))
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("إعدادات Gemini AI السريع ⚡🔑", fontWeight = FontWeight.Bold, color = SoftTheme.SoftPink)
                        Text(
                            text = if (!savedApiKey.isNullOrBlank()) "مفعّل ومشفّر ✅" else "وضع محلي",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (!savedApiKey.isNullOrBlank()) SoftTheme.MintTeal else SoftTheme.SoftGray
                        )
                    }
                    Text(
                        "أدخلي مفتاح Google AI Studio لتشغيل الردود السحابية المتدفقة (Streaming) والتحليل التكيفي في الخلفية. يُحفظ المفتاح مشفراً بالكامل على جهازكِ.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftTheme.SoftGray
                    )

                    OutlinedTextField(
                        value = userApiKeyInput,
                        onValueChange = {
                            userApiKeyInput = it
                            isApiKeySavedShow = false
                            viewModel.clearApiTestStatus()
                        },
                        label = { Text("مفتاح Gemini API Key") },
                        placeholder = { Text("AIza...") },
                        modifier = Modifier.fillMaxWidth().testTag("gemini_api_key_input"),
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation()
                    )

                    Text(
                        "اختاري الموديل المفضّل (مع التحويل الاحتياطي التلقائي):",
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftTheme.SoftGray
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "gemini-2.5-flash" to "2.5 Flash (الأسرع) ⚡",
                            "gemini-2.5-flash-lite" to "2.5 Lite 🪶",
                            "gemini-2.5-pro" to "2.5 Pro 🧠"
                        ).forEach { (modelId, label) ->
                            FilterChip(
                                selected = userModelNameInput.trim().equals(modelId, ignoreCase = true),
                                onClick = {
                                    userModelNameInput = modelId
                                    isApiKeySavedShow = false
                                    viewModel.clearApiTestStatus()
                                },
                                label = { Text(label, fontSize = 10.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SoftTheme.SoftPink,
                                    selectedLabelColor = androidx.compose.ui.graphics.Color.White,
                                    containerColor = SoftTheme.DeepSlate,
                                    labelColor = SoftTheme.TextWhite
                                ),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = userModelNameInput,
                        onValueChange = { userModelNameInput = it },
                        label = { Text("اسم الموديل (الافتراضي: gemini-2.5-flash)") },
                        modifier = Modifier.fillMaxWidth().testTag("gemini_model_input"),
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = userApiBaseUrlInput,
                        onValueChange = { userApiBaseUrlInput = it },
                        label = { Text("رابط API Base URL") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    Button(
                        onClick = {
                            isApiKeySavedShow = false
                            viewModel.testAndSaveApiKey(userApiKeyInput, userApiBaseUrlInput, userModelNameInput)
                        },
                        enabled = apiKeyTestStatus != "testing",
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SoftTheme.SoftPink,
                            contentColor = androidx.compose.ui.graphics.Color.White
                        ),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("test_and_save_api_btn")
                    ) {
                        if (apiKeyTestStatus == "testing") {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = androidx.compose.ui.graphics.Color.White
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("جاري فحص الاتصال...", fontWeight = FontWeight.Bold)
                        } else {
                            Text("اختبار وحفظ المفتاح ⚡", fontWeight = FontWeight.Bold)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                viewModel.saveApiKey(userApiKeyInput, userApiBaseUrlInput, userModelNameInput)
                                isApiKeySavedShow = true
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("حفظ فقط 💾", fontSize = 12.sp, color = SoftTheme.TextWhite)
                        }
                        if (!savedApiKey.isNullOrBlank() || userApiKeyInput.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    userApiKeyInput = ""
                                    isApiKeySavedShow = false
                                    viewModel.clearApiKey()
                                    Toast.makeText(context, "تم مسح المفتاح المحفوظ", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("مسح المفتاح", fontSize = 12.sp, color = SoftTheme.RedDanger)
                            }
                        }
                    }

                    when {
                        apiKeyTestStatus == "success" -> {
                            Text(
                                "تم فحص الاتصال وحفظ المفتاح والموديل بنجاح مشفراً! ✅✨",
                                color = SoftTheme.MintTeal,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        apiKeyTestStatus?.startsWith("error:") == true -> {
                            Text(
                                apiKeyTestStatus!!.removePrefix("error:").trim(),
                                color = SoftTheme.RedDanger,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        isApiKeySavedShow -> {
                            Text(
                                "تم حفظ الإعدادات محلياً مشفرة! ✨",
                                color = SoftTheme.MintTeal,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            // Jouri Background Learning & Memory Card
            Card(
                colors = CardDefaults.cardColors(containerColor = SoftTheme.CardSlate),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth().testTag("jouri_learning_settings_card"),
                border = BorderStroke(1.dp, SoftTheme.MintTeal.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("تطور ذكاء جوري في الخلفية 🧠", fontWeight = FontWeight.Bold, color = SoftTheme.MintTeal)
                        Text(
                            text = "الجيل #${jouriMemory.learningGeneration}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = SoftTheme.SoftPink
                        )
                    }
                    Text(
                        "تتعلّم جوري تلقائياً كلما سجّلتِ بيانات جديدة (الماء، النوم، الأعراض، الأدوية، القياسات، ورعاية الطفل) لتكتشف الارتباطات وتخصّص نصائحها لكِ.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftTheme.SoftGray
                    )
                    Text(
                        text = "• السجلات المحلّلة: ${jouriMemory.totalAnalyzedRecords} سجل | الماء: ${jouriMemory.avgWaterMl7d} مل/يوم | النوم: ${String.format(java.util.Locale.US, "%.1f", jouriMemory.avgSleepHours7d)} س",
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftTheme.TextWhite
                    )
                    if (jouriMemory.discoveredPatterns.isNotEmpty()) {
                        jouriMemory.discoveredPatterns.take(3).forEach { pattern ->
                            Text(
                                text = "• $pattern",
                                style = MaterialTheme.typography.bodySmall,
                                color = SoftTheme.SoftGray
                            )
                        }
                    }
                    if (!jouriMemory.cloudAdaptiveAdvice.isNullOrBlank()) {
                        Text(
                            text = "✨ خلاصة التطور: ${jouriMemory.cloudAdaptiveAdvice}",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftTheme.MintTeal
                        )
                    }
                    jouriMemory.suggestedNotificationTuning?.let { tuningTip ->
                        Surface(
                            color = SoftTheme.DeepSlate.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, SoftTheme.SoftPink.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "🔔 توصية جوري للتنبيهات: $tuningTip",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SoftTheme.TextWhite
                                )
                                Button(
                                    onClick = {
                                        val msg = viewModel.applyJouriNotificationRecommendation()
                                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = SoftTheme.SoftPink),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("apply_jouri_notif_tuning_btn"),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("تطبيق توصية جوري للتنبيهات 🔔", fontWeight = FontWeight.Bold, color = androidx.compose.ui.graphics.Color.White)
                                }
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = { viewModel.triggerJouriEvolutionNow() },
                        enabled = !isJouriEvolving,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("refresh_jouri_learning_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (isJouriEvolving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = SoftTheme.MintTeal
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("جاري تحليل البيانات الجديدة...", fontWeight = FontWeight.Bold, color = SoftTheme.MintTeal)
                        } else {
                            Text("تحديث التحليل التطوري الآن 🔄", fontWeight = FontWeight.Bold, color = SoftTheme.MintTeal)
                        }
                    }
                }
            }

            // Privacy & Security Card
            Card(
                colors = CardDefaults.cardColors(containerColor = SoftTheme.CardSlate),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("حماية الخصوصية والقفل 🔒", fontWeight = FontWeight.Bold, color = SoftTheme.SoftPink)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("تفعيل قفل التطبيق بـ PIN", color = SoftTheme.TextWhite)
                        Switch(
                            checked = isLockEnabled,
                            onCheckedChange = { isLockEnabled = it }
                        )
                    }

                    if (isLockEnabled) {
                        OutlinedTextField(
                            value = pinCodeInput,
                            onValueChange = { if (it.length <= 4 && it.all { ch -> ch.isDigit() }) pinCodeInput = it },
                            label = { Text("رمز المرور PIN (4 أرقام)") },
                            placeholder = {
                                if (!settings?.pinHash.isNullOrEmpty()) {
                                    Text("•••• (محفوظ — أدخلي 4 أرقام لتغييره)")
                                } else {
                                    Text("أدخلي 4 أرقام")
                                }
                            },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("وضع التخفي (Stealth Mode)", color = SoftTheme.TextWhite)
                                Text("إخفاء اسم التطبيق على الشاشة الرئيسية", style = MaterialTheme.typography.bodySmall, color = SoftTheme.SoftGray)
                            }
                            Switch(
                                checked = isStealthEnabled,
                                onCheckedChange = { isStealthEnabled = it }
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val existingHash = settings?.pinHash
                            if (isLockEnabled && pinCodeInput.length != 4 && (pinCodeInput.isNotEmpty() || existingHash.isNullOrEmpty())) {
                                Toast.makeText(context, "يرجى إدخال رمز PIN مكون من 4 أرقام", Toast.LENGTH_SHORT).show()
                            } else {
                                viewModel.configureAppLock(
                                    pin = pinCodeInput.ifEmpty { existingHash },
                                    isEnabled = isLockEnabled,
                                    isStealth = isStealthEnabled,
                                    companionName = companionNameInput,
                                    dailyStepTarget = stepTargetInput.toIntOrNull() ?: 6000,
                                    gitHubRepoUrl = gitHubUrlInput.ifBlank { null }
                                )
                                Toast.makeText(context, "تم حفظ إعدادات الأمان 🔒", Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SoftTheme.SoftPink,
                            contentColor = androidx.compose.ui.graphics.Color.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("حفظ إعدادات الأمان", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Companion & Customization Card
            Card(
                colors = CardDefaults.cardColors(containerColor = SoftTheme.CardSlate),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("التخصيص والرفيقة 🌸", fontWeight = FontWeight.Bold, color = SoftTheme.SoftPink)

                    OutlinedTextField(
                        value = companionNameInput,
                        onValueChange = { companionNameInput = it },
                        label = { Text("اسم الرفيقة الذكية") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = stepTargetInput,
                        onValueChange = { stepTargetInput = it },
                        label = { Text("هدف الخطوات اليومي") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    Button(
                        onClick = {
                            viewModel.configureAppLock(
                                pin = pinCodeInput.ifEmpty { settings?.pinHash },
                                isEnabled = isLockEnabled,
                                isStealth = isStealthEnabled,
                                companionName = companionNameInput,
                                dailyStepTarget = stepTargetInput.toIntOrNull() ?: 6000
                            )
                            Toast.makeText(context, "تم حفظ التخصيص بنجاح 🌸", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SoftTheme.SoftPink,
                            contentColor = androidx.compose.ui.graphics.Color.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("حفظ التخصيص", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Remote GitHub Matrix Card
            Card(
                colors = CardDefaults.cardColors(containerColor = SoftTheme.CardSlate),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("المزامن السحابي الذكي (Matrix.json) 🌐", fontWeight = FontWeight.Bold, color = SoftTheme.MintTeal)
                    Text(
                        "يمكنك مواءمة ومزامنة قواعد البيانات والحسابات المعقدة مع مستودعك الخاص على GitHub عبر رابط Matrix Raw.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftTheme.SoftGray
                    )

                    OutlinedTextField(
                        value = gitHubUrlInput,
                        onValueChange = { gitHubUrlInput = it },
                        label = { Text("رابط ملف matrix.json (Raw JSON)") },
                        placeholder = { Text("https://raw.githubusercontent.com/user/repo/main/matrix.json") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    Button(
                        onClick = {
                            viewModel.configureAppLock(
                                pin = pinCodeInput.ifEmpty { settings?.pinHash },
                                isEnabled = isLockEnabled,
                                isStealth = isStealthEnabled,
                                companionName = companionNameInput,
                                dailyStepTarget = stepTargetInput.toIntOrNull() ?: 6000,
                                gitHubRepoUrl = gitHubUrlInput.ifBlank { null }
                            )
                            viewModel.syncJouriMatrix()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SoftTheme.MintTeal),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("مزامنة الآن من GitHub 🔄", color = androidx.compose.ui.graphics.Color.Black, fontWeight = FontWeight.Bold)
                    }

                    if (syncStatus != null) {
                        Text(syncStatus ?: "", color = SoftTheme.MintTeal, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            // Pregnancy History Sub-Screen Card
            Card(
                colors = CardDefaults.cardColors(containerColor = SoftTheme.CardSlate),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("سجل الأحمال والولادات السابقة 📜", fontWeight = FontWeight.Bold, color = SoftTheme.PregnancyPurple)
                    Text("عرض وتصفح السجل التراكمي الشامل لجميع الأحمال السابقة والولادات ومتابعة النمو.", style = MaterialTheme.typography.bodySmall, color = SoftTheme.SoftGray)

                    Button(
                        onClick = {
                            viewModel.setActiveSubScreen("pregnancy_history")
                            onNavigateBack()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SoftTheme.PregnancyPurple),
                        modifier = Modifier.fillMaxWidth().testTag("view_pregnancy_history_btn")
                    ) {
                        Text("فتح سجل الأحمال والولادات 🤰", color = androidx.compose.ui.graphics.Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Past Pregnancy Memories Setting Card
            Card(
                colors = CardDefaults.cardColors(containerColor = SoftTheme.CardSlate),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("ذكريات الحمل السابقة 🌸", fontWeight = FontWeight.Bold, color = SoftTheme.PregnancyPurple)
                        Text(
                            "عرض بطاقات التذكر التلقائية للأحمال السابقة في مثل هذا الوقت من السنة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftTheme.SoftGray
                        )
                    }
                    Switch(
                        checked = showPastPregnancyMemories,
                        onCheckedChange = { viewModel.setShowPastPregnancyMemories(it) },
                        modifier = Modifier.testTag("toggle_past_pregnancy_memories_switch")
                    )
                }
            }

            // Nifas Duration Setting Card
            var nifasInput by remember(nifasDurationDays) { mutableStateOf(nifasDurationDays.toString()) }
            Card(
                colors = CardDefaults.cardColors(containerColor = SoftTheme.CardSlate),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("إعدادات فترة النفاس (بعد الولادة) 👶", fontWeight = FontWeight.Bold, color = SoftTheme.NifasRose)
                    Text("تحديد عدد أيام فترة النفاس المحسوبة تلقائياً في التقويم الذكي بعد كل ولادة (الافتراضي 40 يوماً).", style = MaterialTheme.typography.bodySmall, color = SoftTheme.SoftGray)

                    OutlinedTextField(
                        value = nifasInput,
                        onValueChange = { input ->
                            nifasInput = input
                            input.toIntOrNull()?.let { days ->
                                if (days in 1..120) {
                                    viewModel.setNifasDurationDays(days)
                                }
                            }
                        },
                        label = { Text("عدد أيام النفاس") },
                        modifier = Modifier.fillMaxWidth().testTag("nifas_duration_input"),
                        singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number)
                    )
                }
            }

            // Doctor Visit Summary Report Card
            var showDoctorReportDialog by remember { mutableStateOf(false) }
            var reportDaysRange by remember { mutableStateOf(30) }
            var reportTextState by remember { mutableStateOf("") }

            Card(
                colors = CardDefaults.cardColors(containerColor = SoftTheme.CardSlate),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth().testTag("doctor_report_card")
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("تقرير زيارة الطبيبة 🩺", fontWeight = FontWeight.Bold, color = SoftTheme.MintTeal)
                            Text(
                                "ملخص طبي متكامل وسجلات الدورة/الحمل والقياسات والأدوية بصيغة PDF لمشاركتها مع طبيبتكِ.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SoftTheme.SoftGray
                            )
                        }
                    }
                    Button(
                        onClick = {
                            reportTextState = viewModel.generateDoctorReportText(reportDaysRange)
                            showDoctorReportDialog = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SoftTheme.MintTeal),
                        modifier = Modifier.fillMaxWidth().testTag("generate_doctor_report_btn")
                    ) {
                        Text("إنشاء التقرير الطبي 🩺", color = androidx.compose.ui.graphics.Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (showDoctorReportDialog) {
                val clipboardManager = androidx.compose.ui.platform.LocalClipboardManager.current
                AlertDialog(
                    onDismissRequest = { showDoctorReportDialog = false },
                    title = { Text("🩺 تقرير زيارة الطبيبة", fontWeight = FontWeight.Bold, color = SoftTheme.MintTeal) },
                    text = {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("اختر النطاق الزمني للتقرير:", style = MaterialTheme.typography.bodySmall, color = SoftTheme.SoftGray)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(30 to "آخر 30 يوم", 60 to "آخر 60 يوم", 180 to "آخر 6 أشهر").forEach { (days, label) ->
                                    FilterChip(
                                        selected = reportDaysRange == days,
                                        onClick = {
                                            reportDaysRange = days
                                            reportTextState = viewModel.generateDoctorReportText(days)
                                        },
                                        label = { Text(label, fontSize = 11.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = SoftTheme.MintTeal,
                                            selectedLabelColor = androidx.compose.ui.graphics.Color.Black,
                                            containerColor = SoftTheme.DeepSlate,
                                            labelColor = SoftTheme.TextWhite
                                        )
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 240.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(SoftTheme.CardSlate)
                                    .verticalScroll(rememberScrollState())
                                    .padding(12.dp)
                            ) {
                                Text(
                                    reportTextState,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SoftTheme.TextWhite,
                                    lineHeight = 18.sp
                                )
                            }
                        }
                    },
                    confirmButton = {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    com.example.util.PdfReportGenerator.generateAndSharePdf(context, reportTextState)
                                    showDoctorReportDialog = false
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = SoftTheme.MintTeal),
                                modifier = Modifier.testTag("export_pdf_report_btn")
                            ) {
                                Text("تصدير PDF 📄", color = androidx.compose.ui.graphics.Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = {
                                    clipboardManager.setText(androidx.compose.ui.text.AnnotatedString(reportTextState))
                                    Toast.makeText(context, "تم نسخ التقرير الطبي للنص! 📋", Toast.LENGTH_SHORT).show()
                                    showDoctorReportDialog = false
                                },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = SoftTheme.MintTeal),
                                modifier = Modifier.testTag("copy_text_report_btn")
                            ) {
                                Text("نسخ النص 📋", fontSize = 12.sp)
                            }
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDoctorReportDialog = false }) {
                            Text("إغلاق", color = SoftTheme.SoftGray)
                        }
                    },
                    containerColor = SoftTheme.DeepSlate
                )
            }

            // Battery Optimization Exemption Card
            BatteryOptimizationCard()

            // Gentle Achievements Card
            GentleAchievementsCard(viewModel = viewModel)

            // Export & Backup Data Card (Encrypted SQLCipher DB SAF Export/Import with User Passphrase)
            BackupRestoreCard(viewModel = viewModel)

            // App Updates via GitHub Card
            AppUpdatesCard(viewModel = viewModel)

            // About Jouri Card
            AboutJouriCard()

            // Factory Reset / Nuke Card
            Card(
                colors = CardDefaults.cardColors(containerColor = SoftTheme.CardSlate.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("حذف جميع البيانات (Factory Reset) ⚠️", fontWeight = FontWeight.Bold, color = SoftTheme.RedDanger)
                    Text(
                        "تطبيق جوري يعمل بشكل أوفلاين بالكامل. نسيان رمز الـ PIN أو حذف التطبيق سيؤدي لضياع بياناتك المكتوبة. يمكنك تصفير كافة السجلات الحالية من هنا.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftTheme.SoftGray
                    )

                    Button(
                        onClick = {
                            viewModel.factoryReset()
                            onNavigateBack()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SoftTheme.RedDanger,
                            contentColor = androidx.compose.ui.graphics.Color.White
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("factory_reset_btn")
                    ) {
                        Text("مسح كافة البيانات نهائياً", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (showEditProfileDialog) {
            EditProfileDialog(
                currentProfile = pregState,
                onDismiss = { showEditProfileDialog = false },
                onSave = { motherName, nickname, birthDate, heightCm, preWeight, hasHighBp, hasLowBp, hasDiabetes, chronicOthers, babyName ->
                    viewModel.updateFullProfile(
                        motherName = motherName,
                        nickname = nickname,
                        birthDate = birthDate,
                        heightCm = heightCm,
                        prePregnancyWeight = preWeight,
                        hasHighBp = hasHighBp,
                        hasLowBp = hasLowBp,
                        hasDiabetes = hasDiabetes,
                        chronicOthers = chronicOthers,
                        babyName = babyName
                    )
                    Toast.makeText(context, "تم حفظ بيانات الملف الشخصي بنجاح 🌸", Toast.LENGTH_SHORT).show()
                }
            )
        }
    }
}
