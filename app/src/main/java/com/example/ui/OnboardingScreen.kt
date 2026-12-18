package com.example.ui

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.onboarding.StepChronicDiseases
import com.example.ui.onboarding.StepCyclePregnancy
import com.example.ui.onboarding.StepPersonalInfo
import com.example.ui.onboarding.StepSummaryAndSave
import com.example.viewmodel.WomanCompanionViewModel

@Composable
fun OnboardingScreen(
    viewModel: WomanCompanionViewModel
) {
    var currentStep by remember { mutableStateOf(1) }

    // Form States
    var name by remember { mutableStateOf("") }
    var nickname by remember { mutableStateOf("") }
    var birthDateMs by remember { mutableStateOf<Long?>(null) }

    var hasHighBp by remember { mutableStateOf(false) }
    var hasLowBp by remember { mutableStateOf(false) }
    var hasDiabetes by remember { mutableStateOf(false) }
    var chronicOthers by remember { mutableStateOf("") }

    var isPregnant by remember { mutableStateOf(false) }
    var lastPeriodDateMs by remember { mutableStateOf<Long?>(null) }
    var lastPeriodEndDateMs by remember { mutableStateOf<Long?>(null) }

    val context = LocalContext.current
    val backgroundBrush = SoftTheme.BackgroundBrush

    val stepAccent = when (currentStep) {
        1 -> Color(0xFF2196F3)
        2 -> Color(0xFFFFB300)
        3 -> Color(0xFF00C0A5)
        else -> SoftTheme.SoftPink
    }

    val finishOnboarding: () -> Unit = {
        if (name.trim().isEmpty()) {
            Toast.makeText(context, "الرجاء إدخال اسمكِ لمتابعة الرحلة! 🌸", Toast.LENGTH_SHORT).show()
            currentStep = 1
        } else {
            viewModel.saveOnboardingProfile(
                name = name,
                nickname = nickname.ifEmpty { name },
                birthDate = birthDateMs,
                hasHighBp = hasHighBp,
                hasLowBp = hasLowBp,
                hasDiabetes = hasDiabetes,
                chronicOthers = chronicOthers,
                lastPeriodDate = lastPeriodDateMs,
                lastPeriodEndDate = lastPeriodEndDateMs,
                isPregnant = isPregnant
            )
            Toast.makeText(context, "أهلاً بكِ في عائلتنا! تم تفعيل جوري بنجاح! 🎉🌸", Toast.LENGTH_LONG).show()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .testTag("onboarding_screen_container"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Compact Header Logo + Stepper
            val infiniteTransition = rememberInfiniteTransition(label = "pulse")
            val pulseScale by infiniteTransition.animateFloat(
                initialValue = 0.985f,
                targetValue = 1.015f,
                animationSpec = infiniteRepeatable(
                    animation = tween(1200, easing = EaseInOutSine),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "pulseScale"
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "🌸 جوري",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = stepAccent,
                        modifier = Modifier.graphicsLayer(scaleX = pulseScale, scaleY = pulseScale)
                    )
                    Text(
                        text = "رفيقتكِ المخلصة لرحلة صحية آمنة",
                        color = SoftTheme.SoftGray,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    color = stepAccent.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, stepAccent.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = "الخطوة $currentStep من 4",
                        color = stepAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Sleek Stepper Progress Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(SoftTheme.CardSlate.copy(alpha = 0.5f))
            ) {
                val animatedProgress by animateFloatAsState(
                    targetValue = currentStep / 4f,
                    animationSpec = spring(stiffness = Spring.StiffnessLow),
                    label = "stepper_progress"
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedProgress)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                colors = when (currentStep) {
                                    1 -> listOf(Color(0xFF90CAF9), Color(0xFF2196F3))
                                    2 -> listOf(Color(0xFFFFE082), Color(0xFFFFB300))
                                    3 -> listOf(Color(0xFF80E0D2), Color(0xFF00C0A5))
                                    else -> listOf(SoftTheme.LightPink, SoftTheme.SoftPink)
                                }
                            )
                        )
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Middle flexible viewport: fits inside screen cleanly, with scroll safety fallback for tiny/zoomed screens
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = currentStep,
                    transitionSpec = {
                        if (targetState > initialState) {
                            (slideInHorizontally { width -> width } + fadeIn(animationSpec = tween(250)))
                                .togetherWith(slideOutHorizontally { width -> -width } + fadeOut(animationSpec = tween(250)))
                        } else {
                            (slideInHorizontally { width -> -width } + fadeIn(animationSpec = tween(250)))
                                .togetherWith(slideOutHorizontally { width -> width } + fadeOut(animationSpec = tween(250)))
                        }
                    },
                    label = "step_transition",
                    modifier = Modifier.fillMaxWidth()
                ) { step ->
                    when (step) {
                        1 -> StepPersonalInfo(
                            name = name,
                            onNameChange = { name = it },
                            nickname = nickname,
                            onNicknameChange = { nickname = it },
                            birthDateMs = birthDateMs,
                            onBirthDateChange = { birthDateMs = it }
                        )
                        2 -> StepChronicDiseases(
                            hasHighBp = hasHighBp,
                            onHighBpChange = { hasHighBp = it },
                            hasLowBp = hasLowBp,
                            onLowBpChange = { hasLowBp = it },
                            hasDiabetes = hasDiabetes,
                            onDiabetesChange = { hasDiabetes = it },
                            chronicOthers = chronicOthers,
                            onChronicOthersChange = { chronicOthers = it }
                        )
                        3 -> StepCyclePregnancy(
                            isPregnant = isPregnant,
                            onPregnantChange = { isPregnant = it },
                            lastPeriodDateMs = lastPeriodDateMs,
                            onLastPeriodDateChange = { lastPeriodDateMs = it },
                            lastPeriodEndDateMs = lastPeriodEndDateMs,
                            onLastPeriodEndDateChange = { lastPeriodEndDateMs = it }
                        )
                        4 -> StepSummaryAndSave(
                            name = name,
                            nickname = nickname,
                            birthDateMs = birthDateMs,
                            hasHighBp = hasHighBp,
                            hasLowBp = hasLowBp,
                            hasDiabetes = hasDiabetes,
                            chronicOthers = chronicOthers,
                            isPregnant = isPregnant,
                            lastPeriodDateMs = lastPeriodDateMs,
                            lastPeriodEndDateMs = lastPeriodEndDateMs
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Pinned Bottom Controls: always visible within viewport without scrolling
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (currentStep > 1) {
                    Button(
                        onClick = { currentStep-- },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SoftTheme.CardSlate,
                            contentColor = when (currentStep) {
                                2 -> Color(0xFF2196F3)
                                3 -> Color(0xFFFFB300)
                                else -> Color(0xFF00C0A5)
                            }
                        ),
                        border = BorderStroke(
                            1.dp,
                            (when (currentStep) {
                                2 -> Color(0xFF2196F3)
                                3 -> Color(0xFFFFB300)
                                else -> Color(0xFF00C0A5)
                            }).copy(alpha = 0.35f)
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .widthIn(min = 104.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "السابق", modifier = Modifier.size(18.dp))
                            Text("السابق", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                    }
                }

                if (currentStep < 4) {
                    Button(
                        onClick = {
                            if (currentStep == 1 && name.trim().isEmpty()) {
                                Toast.makeText(context, "الرجاء إدخال اسمكِ للبدء! 💕", Toast.LENGTH_SHORT).show()
                            } else {
                                currentStep++
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = stepAccent,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("التالي", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "التالي", modifier = Modifier.size(18.dp))
                        }
                    }
                } else {
                    Button(
                        onClick = finishOnboarding,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SoftTheme.SoftPink,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("onboarding_finish_button"),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
                    ) {
                        Text(
                            text = "ابدئي رحلتكِ مع جوري ✨🌸",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Compact Quick-Skip Action (48dp touch height)
            TextButton(
                onClick = {
                    val defaultName = "جميلة"
                    val defaultNickname = "جميلة"
                    val defaultBirthDate = System.currentTimeMillis() - 25L * 365 * 24 * 60 * 60 * 1000
                    val defaultLastPeriod = System.currentTimeMillis() - 12L * 7 * 24 * 60 * 60 * 1000
                    val defaultLastPeriodEnd = defaultLastPeriod + 5L * 24 * 60 * 60 * 1000

                    viewModel.saveOnboardingProfile(
                        name = defaultName,
                        nickname = defaultNickname,
                        birthDate = defaultBirthDate,
                        hasHighBp = false,
                        hasLowBp = false,
                        hasDiabetes = false,
                        chronicOthers = "",
                        lastPeriodDate = defaultLastPeriod,
                        lastPeriodEndDate = defaultLastPeriodEnd,
                        isPregnant = true
                    )
                    Toast.makeText(context, "تم تفعيل جوري فوراً بالملف الافتراضي السريع! 🎉🌸", Toast.LENGTH_LONG).show()
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("quick_skip_onboarding_button"),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "⚡ تخطي سريع والدخول بالملف الافتراضي",
                    color = SoftTheme.SoftPink,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
