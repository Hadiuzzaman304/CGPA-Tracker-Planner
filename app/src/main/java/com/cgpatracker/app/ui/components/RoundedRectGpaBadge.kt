package com.cgpatracker.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cgpatracker.app.domain.logic.CgpaCalculator

@Composable
fun RoundedRectGpaBadge(
    label: String,
    gpaValue: Double,
    containerColor: Color,
    trackColor: Color,
    progressColor: Color,
    contentColor: Color,
    labelColor: Color = contentColor.copy(alpha = 0.85f),
    horizontalPadding: Dp = 16.dp,
    verticalPadding: Dp = 10.dp,
    modifier: Modifier = Modifier
) {
    val fraction by animateFloatAsState(
        targetValue = (gpaValue / 4.0).toFloat().coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 450),
        label = "gpaPerimeterProgress"
    )

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = containerColor
        ) {
            Column(
                modifier = Modifier.padding(horizontal = horizontalPadding, vertical = verticalPadding),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = labelColor
                )
                Text(
                    text = CgpaCalculator.formatGpa(gpaValue),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = contentColor
                )
            }
        }

        Canvas(modifier = Modifier.matchParentSize()) {
            val strokePx = 4.dp.toPx()
            val inset = strokePx / 2f
            val w = size.width - strokePx
            val h = size.height - strokePx
            val r = 16.dp.toPx().coerceAtMost(minOf(w, h) / 2f)

            val perimeterPath = Path().apply {
                moveTo(inset + w / 2f, inset)
                lineTo(inset + w - r, inset)
                arcTo(
                    rect = Rect(inset + w - 2 * r, inset, inset + w, inset + 2 * r),
                    startAngleDegrees = -90f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false
                )
                lineTo(inset + w, inset + h - r)
                arcTo(
                    rect = Rect(inset + w - 2 * r, inset + h - 2 * r, inset + w, inset + h),
                    startAngleDegrees = 0f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false
                )
                lineTo(inset + r, inset + h)
                arcTo(
                    rect = Rect(inset, inset + h - 2 * r, inset + 2 * r, inset + h),
                    startAngleDegrees = 90f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false
                )
                lineTo(inset, inset + r)
                arcTo(
                    rect = Rect(inset, inset, inset + 2 * r, inset + 2 * r),
                    startAngleDegrees = 180f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false
                )
                close()
            }

            drawPath(
                path = perimeterPath,
                color = trackColor,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            if (fraction > 0f) {
                val pathMeasure = PathMeasure()
                pathMeasure.setPath(perimeterPath, false)
                val progressPath = Path()
                pathMeasure.getSegment(
                    0f,
                    pathMeasure.length * fraction,
                    progressPath,
                    true
                )
                drawPath(
                    path = progressPath,
                    color = progressColor,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
    }
}
