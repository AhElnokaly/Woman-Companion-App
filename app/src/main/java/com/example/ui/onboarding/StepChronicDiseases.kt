package com.example.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.GlassmorphicCard
import com.example.ui.SoftTheme

@Composable
fun StepChronicDiseases(
    hasHighBp: Boolean,
    onHighBpChange: (Boolean) -> Unit,
    hasLowBp: Boolean,
    onLowBpChange: (Boolean) -> Unit,
    hasDiabetes: Boolean,
    onDiabetesChange: (Boolean) -> Unit,
    chronicOthers: String,
    onChronicOthersChange: (String) -> Unit
) {
    GlassmorphicCard(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(2.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(SoftTheme.MintTeal.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("🩺", fontSize = 18.sp)
                }
                Column {
                    Text(
                        text = "الوضع الصحي والوقائي",
                        fontWeight = FontWeight.Bold,
                        color = SoftTheme.TextWhite,
                        fontSize = 16.sp
                    )
                    Text(
                        text = "لتخصيص الأغذية والتنبيهات بما يناسب صحتكِ",
                        color = SoftTheme.SoftGray,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(color = Color(0xFFFFB300).copy(alpha = 0.22f), thickness = 1.dp)

            CompactConditionToggleRow(
                checked = hasHighBp,
                onCheckedChange = onHighBpChange,
                title = "ضغط دم مرتفع (عالي) 📈",
                subtitle = "التنبيه من الموالح والصوديوم ودعم المشروبات المهدئة."
            )

            CompactConditionToggleRow(
                checked = hasLowBp,
                onCheckedChange = onLowBpChange,
                title = "ضغط دم منخفض (واطي) 📉",
                subtitle = "التذكير بالسوائل الداعمة وتجنب الإجهاد والدوار."
            )

            CompactConditionToggleRow(
                checked = hasDiabetes,
                onCheckedChange = onDiabetesChange,
                title = "مرض السكري 🩸",
                subtitle = "مراقبة النشويات والسكريات لتوازن الطاقة."
            )

            // Chronic Others Input
            OutlinedTextField(
                value = chronicOthers,
                onValueChange = onChronicOthersChange,
                label = { Text("حالات أو حساسية أخرى (اختياري)", fontSize = 13.sp) },
                placeholder = { Text("مثال: أنيميا، حساسية لاكتوز، فيتامين د...", fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_chronic_others"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = SoftTheme.DeepSlate.copy(alpha = 0.5f),
                    unfocusedContainerColor = SoftTheme.DeepSlate.copy(alpha = 0.3f),
                    focusedBorderColor = Color(0xFFFFB300),
                    unfocusedBorderColor = SoftTheme.SoftGray.copy(alpha = 0.3f),
                    focusedTextColor = SoftTheme.TextWhite,
                    unfocusedTextColor = SoftTheme.TextWhite,
                    focusedLabelColor = Color(0xFFFFB300),
                    unfocusedLabelColor = SoftTheme.SoftGray,
                    focusedPlaceholderColor = SoftTheme.SoftGray.copy(alpha = 0.7f),
                    unfocusedPlaceholderColor = SoftTheme.SoftGray.copy(alpha = 0.5f)
                ),
                shape = RoundedCornerShape(14.dp)
            )
        }
    }
}

@Composable
private fun CompactConditionToggleRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (checked) Color(0xFFFFB300).copy(alpha = 0.1f) else SoftTheme.DeepSlate.copy(alpha = 0.3f))
            .border(1.dp, if (checked) Color(0xFFFFB300).copy(alpha = 0.5f) else Color.Transparent, RoundedCornerShape(14.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(
                checkedColor = Color(0xFFFFB300),
                checkmarkColor = Color.Black
            )
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = SoftTheme.TextWhite,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = SoftTheme.SoftGray,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
