package com.example.ui.fetal

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import com.example.data.FetalGrowthLog

@Composable
fun FetalGrowthChart(
    logs: List<FetalGrowthLog>,
    currentWeek: Int? = null
) {
    val sortedLogs = remember(logs) { logs.sortedBy { it.pregnancyWeek } }

    val minWeek = 4f
    val maxWeek = 42f

    val maxWeight = remember(sortedLogs) {
        val maxLogWeight = sortedLogs.maxOfOrNull { it.weightGrams } ?: 0.0
        val maxP90Weight = FetalStandardData.getWeightRangeForWeek(42).second
        maxOf(maxLogWeight, maxP90Weight).toFloat().coerceAtLeast(4000f)
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp)
    ) {
        val width = size.width
        val height = size.height
        val paddingLeft = 66f
        val paddingRight = 24f
        val paddingTop = 20f
        val paddingBottom = 46f

        val chartWidth = (width - paddingLeft - paddingRight).coerceAtLeast(1f)
        val chartHeight = (height - paddingTop - paddingBottom).coerceAtLeast(1f)

        val labelPaint = Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.argb(180, 220, 214, 230)
            textSize = 24f
        }

        fun getCoordinates(week: Float, weight: Float): Offset {
            val xRatio = ((week - minWeek) / (maxWeek - minWeek)).coerceIn(0f, 1f)
            val yRatio = (weight / maxWeight).coerceIn(0f, 1f)
            val x = paddingLeft + (xRatio * chartWidth)
            val y = (height - paddingBottom) - (yRatio * chartHeight)
            return Offset(x, y)
        }

        // Axes
        drawLine(
            color = Color.White.copy(alpha = 0.16f),
            start = Offset(paddingLeft, paddingTop),
            end = Offset(paddingLeft, height - paddingBottom),
            strokeWidth = 2f
        )
        drawLine(
            color = Color.White.copy(alpha = 0.16f),
            start = Offset(paddingLeft, height - paddingBottom),
            end = Offset(width - paddingRight, height - paddingBottom),
            strokeWidth = 2f
        )

        // Y-axis guidelines & kg labels
        val weightStep = 1000f
        var currentW = 1000f
        while (currentW <= maxWeight) {
            val pt = getCoordinates(minWeek, currentW)
            drawLine(
                color = Color.White.copy(alpha = 0.08f),
                start = Offset(paddingLeft, pt.y),
                end = Offset(width - paddingRight, pt.y),
                strokeWidth = 1f
            )
            labelPaint.textAlign = Paint.Align.RIGHT
            drawContext.canvas.nativeCanvas.drawText(
                "${(currentW / 1000f).toInt()} كج",
                paddingLeft - 10f,
                pt.y + 8f,
                labelPaint
            )
            currentW += weightStep
        }

        // X-axis guidelines & week labels
        val markerWeeks = listOf(12f, 20f, 28f, 36f, 40f)
        markerWeeks.forEach { mw ->
            val pt = getCoordinates(mw, 0f)
            drawLine(
                color = Color.White.copy(alpha = 0.08f),
                start = Offset(pt.x, paddingTop),
                end = Offset(pt.x, height - paddingBottom),
                strokeWidth = 1f
            )
            labelPaint.textAlign = Paint.Align.CENTER
            drawContext.canvas.nativeCanvas.drawText(
                "${mw.toInt()}أ",
                pt.x,
                height - 14f,
                labelPaint
            )
        }

        // 1. Shaded Normal Band (P10–P90)
        val bandPath = Path()
        for (w in 4..42) {
            val p90 = FetalStandardData.getWeightRangeForWeek(w).second.toFloat()
            val pt = getCoordinates(w.toFloat(), p90)
            if (w == 4) bandPath.moveTo(pt.x, pt.y) else bandPath.lineTo(pt.x, pt.y)
        }
        for (w in 42 downTo 4) {
            val p10 = FetalStandardData.getWeightRangeForWeek(w).first.toFloat()
            val pt = getCoordinates(w.toFloat(), p10)
            bandPath.lineTo(pt.x, pt.y)
        }
        bandPath.close()
        drawPath(
            path = bandPath,
            color = Color(0xFF4FD1C5).copy(alpha = 0.16f)
        )

        // 2. Expected P50 standard curve (dashed SoftPink)
        val pathStd = Path()
        for (w in 4..42) {
            val stdWeight = FetalStandardData.getStandardForWeek(w).weightGrams.toFloat()
            val pt = getCoordinates(w.toFloat(), stdWeight)
            if (w == 4) pathStd.moveTo(pt.x, pt.y) else pathStd.lineTo(pt.x, pt.y)
        }
        drawPath(
            path = pathStd,
            color = Color(0xFFFFB6C1).copy(alpha = 0.85f),
            style = Stroke(
                width = 3f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            )
        )

        // 3. Current week vertical highlight line
        if (currentWeek != null && currentWeek in 4..42) {
            val cwPt = getCoordinates(currentWeek.toFloat(), 0f)
            drawLine(
                color = Color(0xFFFF85AC).copy(alpha = 0.55f),
                start = Offset(cwPt.x, paddingTop),
                end = Offset(cwPt.x, height - paddingBottom),
                strokeWidth = 2.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
            )
        }

        // 4. Actual user ultrasound logs
        if (sortedLogs.isNotEmpty()) {
            val pathActual = Path()
            sortedLogs.forEachIndexed { idx, log ->
                val pt = getCoordinates(log.pregnancyWeek.toFloat(), log.weightGrams.toFloat())
                if (idx == 0) pathActual.moveTo(pt.x, pt.y) else pathActual.lineTo(pt.x, pt.y)
            }
            if (sortedLogs.size >= 2) {
                drawPath(
                    path = pathActual,
                    color = Color.White,
                    style = Stroke(width = 4f)
                )
            }
            sortedLogs.forEach { log ->
                val pt = getCoordinates(log.pregnancyWeek.toFloat(), log.weightGrams.toFloat())
                val assessment = FetalStandardData.assessFromWeight(log.pregnancyWeek, log.weightGrams)
                val dotColor = if (assessment.percentileBand.isWithinNormal) Color(0xFF4FD1C5) else Color(0xFFFFB74D)
                drawCircle(color = Color.White, radius = 9f, center = pt)
                drawCircle(color = dotColor, radius = 5f, center = pt)
            }
        }
    }
}
