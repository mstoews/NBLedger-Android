package com.nobleledger.mobile.ui.budget

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.nobleledger.mobile.domain.BudgetCategory
import com.nobleledger.mobile.domain.BudgetMonthPoint
import com.nobleledger.mobile.domain.BudgetReport
import com.nobleledger.mobile.ui.common.NobleCard
import com.nobleledger.mobile.ui.common.SectionLabel
import com.nobleledger.mobile.ui.theme.NobleAmber
import com.nobleledger.mobile.ui.theme.NobleBlue
import com.nobleledger.mobile.ui.theme.NobleEmerald
import com.nobleledger.mobile.ui.theme.NobleEmeraldHighlight
import com.nobleledger.mobile.ui.theme.NobleEmeraldOnDark
import com.nobleledger.mobile.ui.theme.NoblePurple
import com.nobleledger.mobile.ui.theme.NobleSlate
import com.nobleledger.mobile.ui.theme.NobleWarn
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The budget charts, drawn on a Canvas.
 *
 * Swift Charts has no Compose equivalent in this project's dependency set, and
 * three simple marks — grouped bars, an actual/budget line pair and a donut —
 * are less code here than a charting library would be configuration.
 */

/** Category palette drawn from the brand tokens. */
val BudgetPalette = listOf(
    NobleEmerald, NobleBlue, NoblePurple, NobleAmber,
    NobleEmeraldOnDark, NobleWarn, NobleSlate, NobleEmeraldHighlight,
    Color(0xFF0D9488),
)

/** Quarterly ticks keep a twelve-point axis readable on a phone. */
private val AXIS_MONTHS = setOf(0, 3, 6, 9)

@Composable
fun ChartCard(
    title: String,
    modifier: Modifier = Modifier,
    legend: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    NobleCard(modifier = modifier, padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel(title, Modifier.weight(1f))
            legend()
        }
        Column(Modifier.padding(top = 12.dp), content = content)
    }
}

@Composable
fun LegendSwatch(color: Color, label: String, dashed: Boolean = false) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            Modifier
                .size(width = 14.dp, height = if (dashed) 2.dp else 8.dp)
                .clip(RoundedCornerShape(1.dp))
                .background(if (dashed) color.copy(alpha = 0.5f) else color)
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Two series of twelve monthly bars, side by side. */
@Composable
fun GroupedMonthlyBarChart(
    first: List<BudgetMonthPoint>,
    second: List<BudgetMonthPoint>,
    firstColor: Color,
    secondColor: Color,
    modifier: Modifier = Modifier,
    firstValue: (BudgetMonthPoint) -> Double = { it.actual },
    secondValue: (BudgetMonthPoint) -> Double = { it.actual },
    height: androidx.compose.ui.unit.Dp = 200.dp,
) {
    val firstValues = first.map(firstValue)
    val secondValues = second.map(secondValue)
    val peak = (firstValues + secondValues).maxOfOrNull { abs(it) } ?: 0.0

    Column(modifier) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(height)
        ) {
            drawZeroLine()
            if (peak <= 0) return@Canvas

            val slot = size.width / 12f
            val barWidth = slot * 0.32f
            first.indices.forEach { index ->
                val left = slot * index + slot / 2f - barWidth
                drawValueBar(firstValues.getOrElse(index) { 0.0 }, peak, left, barWidth, firstColor)
                drawValueBar(
                    secondValues.getOrElse(index) { 0.0 },
                    peak,
                    left + barWidth + 2f,
                    barWidth,
                    secondColor,
                )
            }
        }
        MonthAxisLabels()
    }
}

/** Actual as a filled area, budget as a dashed line. */
@Composable
fun ActualVsBudgetLineChart(
    points: List<BudgetMonthPoint>,
    modifier: Modifier = Modifier,
    height: androidx.compose.ui.unit.Dp = 200.dp,
) {
    val actuals = points.map { it.actual }
    val budgets = points.map { it.budget }
    val peak = (actuals + budgets).maxOfOrNull { abs(it) } ?: 0.0

    Column(modifier) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(height)
        ) {
            drawZeroLine()
            if (peak <= 0 || points.isEmpty()) return@Canvas

            val step = size.width / max(points.size - 1, 1)
            fun yFor(value: Double) = size.height / 2f - (value / peak * (size.height / 2f - 8f)).toFloat()

            val actualPath = Path().apply {
                actuals.forEachIndexed { index, value ->
                    val x = step * index
                    if (index == 0) moveTo(x, yFor(value)) else lineTo(x, yFor(value))
                }
            }
            val fill = Path().apply {
                addPath(actualPath)
                lineTo(step * (points.size - 1), size.height / 2f)
                lineTo(0f, size.height / 2f)
                close()
            }
            drawPath(
                fill,
                Brush.verticalGradient(
                    listOf(NobleEmerald.copy(alpha = 0.32f), NobleEmerald.copy(alpha = 0.02f))
                ),
            )
            drawPath(actualPath, NobleEmerald, style = Stroke(width = 2.5f))

            val budgetPath = Path().apply {
                budgets.forEachIndexed { index, value ->
                    val x = step * index
                    if (index == 0) moveTo(x, yFor(value)) else lineTo(x, yFor(value))
                }
            }
            drawPath(
                budgetPath,
                NobleSlate,
                style = Stroke(
                    width = 1.5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)),
                ),
            )
        }
        MonthAxisLabels()
    }
}

/** Expense distribution, as a donut with a legend beneath. */
@Composable
fun CategoryDonutChart(
    categories: List<BudgetCategory>,
    modifier: Modifier = Modifier,
    height: androidx.compose.ui.unit.Dp = 180.dp,
) {
    val total = categories.sumOf { it.actual }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(height)
        ) {
            if (total <= 0) return@Canvas
            val diameter = min(size.width, size.height)
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val thickness = diameter * 0.2f

            var startAngle = -90f
            categories.forEachIndexed { index, category ->
                val sweep = (category.actual / total * 360f).toFloat()
                drawArc(
                    color = BudgetPalette[index % BudgetPalette.size],
                    startAngle = startAngle + 0.75f,
                    sweepAngle = (sweep - 1.5f).coerceAtLeast(0f),
                    useCenter = false,
                    topLeft = Offset(topLeft.x + thickness / 2f, topLeft.y + thickness / 2f),
                    size = Size(diameter - thickness, diameter - thickness),
                    style = Stroke(width = thickness),
                )
                startAngle += sweep
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            categories.forEachIndexed { index, category ->
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        Modifier
                            .size(10.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(BudgetPalette[index % BudgetPalette.size])
                    )
                    Text(
                        category.name,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        compactMoney(category.actual),
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthAxisLabels() {
    Row(Modifier.fillMaxWidth()) {
        BudgetReport.MONTH_LABELS.forEachIndexed { index, label ->
            Text(
                if (index in AXIS_MONTHS) label else "",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/**
 * Bars grow from a centre baseline so a negative month reads as negative
 * rather than as a short positive bar.
 */
private fun DrawScope.drawValueBar(
    value: Double,
    peak: Double,
    left: Float,
    width: Float,
    color: Color,
) {
    if (value == 0.0) return
    val half = size.height / 2f
    val magnitude = (abs(value) / peak * (half - 8f)).toFloat()
    val top = if (value >= 0) half - magnitude else half
    drawRect(color = color, topLeft = Offset(left, top), size = Size(width, magnitude))
}

private fun DrawScope.drawZeroLine() {
    drawLine(
        color = Color.Gray.copy(alpha = 0.35f),
        start = Offset(0f, size.height / 2f),
        end = Offset(size.width, size.height / 2f),
        strokeWidth = 1f,
    )
}

/** Compact currency for chart labels ($1.2k / $3M). */
fun compactMoney(value: Double): String {
    val sign = if (value < 0) "-" else ""
    val magnitude = abs(value)
    return when {
        magnitude >= 1_000_000 -> "$sign$${"%.1f".format(magnitude / 1_000_000)}M"
        magnitude >= 1_000 -> "$sign$${"%.1f".format(magnitude / 1_000)}k"
        else -> "$sign$${magnitude.roundToInt()}"
    }
}
