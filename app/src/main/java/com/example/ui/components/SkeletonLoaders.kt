package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.ui.SoftTheme
import kotlinx.coroutines.delay

@Composable
fun rememberShimmerBrush(): Brush {
    val baseColor = if (SoftTheme.isDark) Color(0xFF1F2837) else Color(0xFFE4EFEA)
    val highlightColor = if (SoftTheme.isDark) Color(0xFF2D394F) else Color(0xFFF6FAF8)

    val transition = rememberInfiniteTransition(label = "shimmer_transition")
    val translateAnim by transition.animateFloat(
        initialValue = 0f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1150, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_offset"
    )

    return Brush.linearGradient(
        colors = listOf(baseColor, highlightColor, baseColor),
        start = Offset(x = translateAnim - 300f, y = 0f),
        end = Offset(x = translateAnim, y = 260f)
    )
}

@Composable
fun SkeletonBox(
    modifier: Modifier = Modifier,
    height: Dp = 16.dp,
    shape: Shape = RoundedCornerShape(10.dp),
    brush: Brush = rememberShimmerBrush()
) {
    Box(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(brush)
    )
}

/**
 * Staged entrance animation so content sections appear smoothly in sequence rather than snapping.
 */
@Composable
fun StaggeredSection(
    delayMillis: Int = 0,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    var appeared by remember { mutableStateOf(delayMillis == 0) }
    LaunchedEffect(delayMillis) {
        if (delayMillis > 0) {
            delay(delayMillis.toLong())
            appeared = true
        }
    }
    val alpha by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "stagger_alpha"
    )
    val offsetY by animateFloatAsState(
        targetValue = if (appeared) 0f else 18f,
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "stagger_offset"
    )

    Box(
        modifier = modifier.graphicsLayer {
            this.alpha = alpha
            this.translationY = offsetY
        }
    ) {
        content()
    }
}

/**
 * Staged Dashboard skeleton displayed during cold DB decryption/load instead of a full-screen blocker spinner.
 */
@Composable
fun DashboardSkeletonLoader(
    modifier: Modifier = Modifier
) {
    val brush = rememberShimmerBrush()
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(SoftTheme.BackgroundBrush)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .testTag("dashboard_skeleton_loader"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Stage 1: Header greeting & action icons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SkeletonBox(modifier = Modifier.width(44.dp), height = 44.dp, shape = CircleShape, brush = brush)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SkeletonBox(modifier = Modifier.width(140.dp), height = 16.dp, brush = brush)
                        SkeletonBox(modifier = Modifier.width(96.dp), height = 12.dp, brush = brush)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkeletonBox(modifier = Modifier.width(40.dp), height = 40.dp, shape = CircleShape, brush = brush)
                    SkeletonBox(modifier = Modifier.width(40.dp), height = 40.dp, shape = CircleShape, brush = brush)
                }
            }

            // Stage 2: Hero Card
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = SoftTheme.CardBg),
                border = BorderStroke(1.dp, SoftTheme.CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                            SkeletonBox(modifier = Modifier.fillMaxWidth(0.65f), height = 18.dp, brush = brush)
                            SkeletonBox(modifier = Modifier.fillMaxWidth(0.45f), height = 13.dp, brush = brush)
                        }
                        SkeletonBox(modifier = Modifier.width(64.dp), height = 64.dp, shape = CircleShape, brush = brush)
                    }
                    SkeletonBox(modifier = Modifier.fillMaxWidth(), height = 10.dp, shape = RoundedCornerShape(8.dp), brush = brush)
                    SkeletonBox(modifier = Modifier.fillMaxWidth(0.8f), height = 13.dp, brush = brush)
                }
            }

            // Stage 3: Quick Daily Metrics 2x2 Grid
            repeat(2) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    repeat(2) {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = SoftTheme.CardBg),
                            border = BorderStroke(1.dp, SoftTheme.CardBorder),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                SkeletonBox(modifier = Modifier.width(34.dp), height = 34.dp, shape = CircleShape, brush = brush)
                                SkeletonBox(modifier = Modifier.fillMaxWidth(0.6f), height = 14.dp, brush = brush)
                                SkeletonBox(modifier = Modifier.fillMaxWidth(0.85f), height = 12.dp, brush = brush)
                            }
                        }
                    }
                }
            }

            // Stage 4: Secondary insight card
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = SoftTheme.CardBg),
                border = BorderStroke(1.dp, SoftTheme.CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SkeletonBox(modifier = Modifier.fillMaxWidth(0.55f), height = 16.dp, brush = brush)
                    SkeletonBox(modifier = Modifier.fillMaxWidth(), height = 12.dp, brush = brush)
                    SkeletonBox(modifier = Modifier.fillMaxWidth(0.75f), height = 12.dp, brush = brush)
                }
            }
        }
    }
}

/**
 * Staged skeleton for the Baby Care screen while Room loads baby profiles and schedules.
 */
@Composable
fun BabyCareSkeletonLoader(
    modifier: Modifier = Modifier
) {
    val brush = rememberShimmerBrush()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("baby_care_skeleton_loader"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SkeletonBox(modifier = Modifier.width(96.dp), height = 40.dp, shape = RoundedCornerShape(14.dp), brush = brush)
            SkeletonBox(modifier = Modifier.width(96.dp), height = 40.dp, shape = RoundedCornerShape(14.dp), brush = brush)
        }

        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = SoftTheme.CardBg),
            border = BorderStroke(1.dp, SoftTheme.CardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SkeletonBox(modifier = Modifier.width(54.dp), height = 54.dp, shape = CircleShape, brush = brush)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    SkeletonBox(modifier = Modifier.fillMaxWidth(0.5f), height = 16.dp, brush = brush)
                    SkeletonBox(modifier = Modifier.fillMaxWidth(0.7f), height = 12.dp, brush = brush)
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            repeat(4) {
                SkeletonBox(modifier = Modifier.weight(1f), height = 44.dp, shape = RoundedCornerShape(12.dp), brush = brush)
            }
        }

        repeat(3) {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = SoftTheme.CardBg),
                border = BorderStroke(1.dp, SoftTheme.CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SkeletonBox(modifier = Modifier.fillMaxWidth(0.6f), height = 15.dp, brush = brush)
                    SkeletonBox(modifier = Modifier.fillMaxWidth(0.9f), height = 12.dp, brush = brush)
                }
            }
        }
    }
}

@Composable
fun PeriodTrackerSkeletonLoader(
    modifier: Modifier = Modifier
) {
    val brush = rememberShimmerBrush()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("period_skeleton_loader"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = SoftTheme.CardBg),
            border = BorderStroke(1.dp, SoftTheme.CardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SkeletonBox(modifier = Modifier.width(120.dp), height = 120.dp, shape = CircleShape, brush = brush)
                SkeletonBox(modifier = Modifier.fillMaxWidth(0.55f), height = 18.dp, brush = brush)
                SkeletonBox(modifier = Modifier.fillMaxWidth(0.75f), height = 12.dp, brush = brush)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            repeat(3) {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = SoftTheme.CardBg),
                    border = BorderStroke(1.dp, SoftTheme.CardBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SkeletonBox(modifier = Modifier.fillMaxWidth(0.5f), height = 12.dp, brush = brush)
                        SkeletonBox(modifier = Modifier.fillMaxWidth(0.8f), height = 16.dp, brush = brush)
                    }
                }
            }
        }

        repeat(2) {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = SoftTheme.CardBg),
                border = BorderStroke(1.dp, SoftTheme.CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkeletonBox(modifier = Modifier.fillMaxWidth(0.45f), height = 15.dp, brush = brush)
                    SkeletonBox(modifier = Modifier.fillMaxWidth(0.85f), height = 12.dp, brush = brush)
                }
            }
        }
    }
}

@Composable
fun NutritionSkeletonLoader(
    modifier: Modifier = Modifier
) {
    val brush = rememberShimmerBrush()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("nutrition_skeleton_loader"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SkeletonBox(modifier = Modifier.fillMaxWidth(0.5f), height = 22.dp, brush = brush)
        SkeletonBox(modifier = Modifier.fillMaxWidth(0.75f), height = 13.dp, brush = brush)
        repeat(3) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = SoftTheme.CardBg),
                border = BorderStroke(1.dp, SoftTheme.CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SkeletonBox(modifier = Modifier.fillMaxWidth(0.45f), height = 16.dp, brush = brush)
                        SkeletonBox(modifier = Modifier.width(56.dp), height = 28.dp, shape = RoundedCornerShape(10.dp), brush = brush)
                    }
                    SkeletonBox(modifier = Modifier.fillMaxWidth(), height = 10.dp, shape = RoundedCornerShape(8.dp), brush = brush)
                    SkeletonBox(modifier = Modifier.fillMaxWidth(0.7f), height = 12.dp, brush = brush)
                }
            }
        }
    }
}

@Composable
fun SymptomsSkeletonLoader(
    modifier: Modifier = Modifier
) {
    val brush = rememberShimmerBrush()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("symptoms_skeleton_loader"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                SkeletonBox(modifier = Modifier.fillMaxWidth(0.55f), height = 20.dp, brush = brush)
                SkeletonBox(modifier = Modifier.fillMaxWidth(0.8f), height = 12.dp, brush = brush)
            }
            SkeletonBox(modifier = Modifier.width(96.dp), height = 40.dp, shape = RoundedCornerShape(12.dp), brush = brush)
        }
        repeat(3) {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = SoftTheme.CardBg),
                border = BorderStroke(1.dp, SoftTheme.CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SkeletonBox(modifier = Modifier.width(42.dp), height = 42.dp, shape = CircleShape, brush = brush)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        SkeletonBox(modifier = Modifier.fillMaxWidth(0.5f), height = 15.dp, brush = brush)
                        SkeletonBox(modifier = Modifier.fillMaxWidth(0.8f), height = 12.dp, brush = brush)
                    }
                }
            }
        }
    }
}

@Composable
fun ToolsSkeletonLoader(
    modifier: Modifier = Modifier
) {
    val brush = rememberShimmerBrush()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("tools_skeleton_loader"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SkeletonBox(modifier = Modifier.fillMaxWidth(0.5f), height = 22.dp, brush = brush)
        repeat(5) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = SoftTheme.CardBg),
                border = BorderStroke(1.dp, SoftTheme.CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        SkeletonBox(modifier = Modifier.fillMaxWidth(0.6f), height = 15.dp, brush = brush)
                        SkeletonBox(modifier = Modifier.fillMaxWidth(0.85f), height = 12.dp, brush = brush)
                    }
                    SkeletonBox(modifier = Modifier.width(24.dp), height = 24.dp, shape = CircleShape, brush = brush)
                }
            }
        }
    }
}

