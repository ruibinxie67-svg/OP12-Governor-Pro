package com.op12.governor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

enum class ChartTimeWindow(val label: String, val maxSeconds: Long) {
    M1("1m", 60L),
    M5("5m", 300L),
    M15("15m", 900L),
    H1("1h", 3600L),
    H6("6h", 21600L),
    H24("24h", 86400L)
}

object ChartDownsampler {
    fun downsample(values: List<Float>, maxPoints: Int = 48): List<Float> {
        if (values.size <= maxPoints || maxPoints < 2) return values
        val bucketSize = values.size.toFloat() / maxPoints.toFloat()
        return List(maxPoints) { i ->
            val start = (i * bucketSize).toInt().coerceIn(0, values.lastIndex)
            val end = ((i + 1) * bucketSize).toInt().coerceIn(start + 1, values.size)
            var sum = 0f
            for (j in start until end) sum += values[j]
            sum / (end - start).toFloat()
        }
    }
}

@Composable
fun TimeWindowSelectorRow(
    selected: ChartTimeWindow,
    onSelect: (ChartTimeWindow) -> Unit,
    accent: Color = Color(0xFF22D3EE),
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        ChartTimeWindow.entries.forEach { w ->
            val active = w == selected
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (active) accent.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.06f))
                    .border(0.8.dp, if (active) accent else Color.White.copy(alpha = 0.14f), CircleShape)
                    .clickable { onSelect(w) }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = w.label,
                    fontSize = 11.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    fontFamily = FontFamily.Monospace,
                    color = if (active) accent else Color(0xFF94A3B8)
                )
            }
        }
    }
}

/**
 * 1) Multi-curve waveform chart with scrub crosshair & legend linkage.
 */
@Composable
fun MultiCurveWaveChart(
    series: Map<String, List<Float>>,
    colors: List<Color>,
    hiddenKeys: Set<String> = emptySet(),
    height: Dp = 148.dp,
    onScrubIndex: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var crosshairIdx by remember { mutableIntStateOf(-1) }
    val maxLen = series.values.maxOfOrNull { it.size } ?: 0
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF070C18))
            .border(0.6.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
            .pointerInput(maxLen) {
                detectHorizontalDragGestures(
                    onDragEnd = { crosshairIdx = -1 },
                    onDragCancel = { crosshairIdx = -1 }
                ) { change, _ ->
                    if (maxLen > 1) {
                        val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        val idx = (frac * (maxLen - 1)).roundToInt()
                        crosshairIdx = idx
                        onScrubIndex?.invoke(idx)
                    }
                }
            }
            .semantics { contentDescription = "Multi-curve telemetry waveform" }
    ) {
        val w = size.width
        val h = size.height
        val pad = 10.dp.toPx()
        val usableH = h - pad * 2f
        val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
        for (i in 0..3) {
            val y = pad + usableH * (i / 3f)
            drawLine(
                color = Color.White.copy(alpha = 0.07f),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1f,
                pathEffect = dash
            )
        }
        series.entries.forEachIndexed { idx, (key, rawVals) ->
            if (key in hiddenKeys) return@forEachIndexed
            val vals = ChartDownsampler.downsample(rawVals, 48)
            if (vals.size < 2) return@forEachIndexed
            val col = colors[idx % colors.size]
            val path = Path()
            vals.forEachIndexed { i, v ->
                val x = w * (i.toFloat() / (vals.size - 1).toFloat())
                val y = pad + usableH * (1f - v.coerceIn(0f, 1f))
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = col,
                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
        if (crosshairIdx >= 0 && maxLen > 1) {
            val x = w * (crosshairIdx.toFloat() / (maxLen - 1).toFloat())
            drawLine(
                color = Color.White.copy(alpha = 0.45f),
                start = Offset(x, 0f),
                end = Offset(x, h),
                strokeWidth = 1.2.dp.toPx()
            )
        }
    }
}

/**
 * 2) Ring gauge meter for CPU/GPU load, temperature, RAM, or battery health.
 */
@Composable
fun RingGaugeMeter(
    label: String,
    valueText: String,
    fraction: Float,
    accent: Color,
    sizeDp: Dp = 88.dp,
    modifier: Modifier = Modifier
) {
    val clamped = fraction.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .size(sizeDp)
            .semantics { contentDescription = "$label $valueText" },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val sw = 7.dp.toPx()
            val inset = sw / 2f + 2.dp.toPx()
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
            drawArc(
                color = Color.White.copy(alpha = 0.10f),
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(sw, cap = StrokeCap.Round)
            )
            drawArc(
                brush = Brush.sweepGradient(listOf(accent.copy(alpha = 0.55f), accent)),
                startAngle = 135f,
                sweepAngle = 270f * clamped,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(sw, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = valueText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace,
                color = accent,
                maxLines = 1
            )
            Text(
                text = label,
                fontSize = 9.5.sp,
                color = Color(0xFF94A3B8),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

data class CoreCellUi(val coreIndex: Int, val freqMhz: Int, val loadPct: Float, val online: Boolean)

/**
 * 3) Interactive core topology matrix.
 */
@Composable
fun CoreTopologyGrid(
    cores: List<CoreCellUi>,
    onCoreClick: (CoreCellUi) -> Unit,
    modifier: Modifier = Modifier
) {
    val rows = cores.chunked(4)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        rows.forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { core ->
                    val ratio = core.loadPct.coerceIn(0f, 1f)
                    val col = when {
                        !core.online -> Color(0xFF475569)
                        ratio > 0.80f -> Color(0xFFFB7185)
                        ratio > 0.50f -> Color(0xFFFBBF24)
                        else -> Color(0xFF34D399)
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(col.copy(alpha = if (core.online) 0.16f else 0.06f))
                            .border(0.8.dp, col.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                            .clickable { onCoreClick(core) }
                            .padding(vertical = 7.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("C${core.coreIndex}", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = col)
                        Text(
                            text = if (core.online) "${core.freqMhz}" else "OFF",
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFFF8FAFC)
                        )
                    }
                }
            }
        }
    }
}

/**
 * 4) 6-axis performance radar chart.
 */
@Composable
fun TelemetryRadarChart(
    axes: List<Pair<String, Float>>,
    accent: Color = Color(0xFF22D3EE),
    sizeDp: Dp = 180.dp,
    modifier: Modifier = Modifier
) {
    if (axes.size < 3) return
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(sizeDp)) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val rMax = min(cx, cy) * 0.82f
            val count = axes.size
            for (ring in 1..3) {
                val rr = rMax * (ring / 3f)
                val gridPath = Path()
                for (i in 0 until count) {
                    val ang = -PI / 2.0 + 2.0 * PI * i / count
                    val x = cx + (rr * cos(ang)).toFloat()
                    val y = cy + (rr * sin(ang)).toFloat()
                    if (i == 0) gridPath.moveTo(x, y) else gridPath.lineTo(x, y)
                }
                gridPath.close()
                drawPath(gridPath, Color.White.copy(alpha = 0.12f), style = Stroke(1.dp.toPx()))
            }
            val valPath = Path()
            axes.forEachIndexed { i, (_, v) ->
                val ang = -PI / 2.0 + 2.0 * PI * i / count
                val rr = rMax * v.coerceIn(0.08f, 1f)
                val x = cx + (rr * cos(ang)).toFloat()
                val y = cy + (rr * sin(ang)).toFloat()
                if (i == 0) valPath.moveTo(x, y) else valPath.lineTo(x, y)
                drawLine(Color.White.copy(alpha = 0.10f), Offset(cx, cy), Offset(cx + (rMax * cos(ang)).toFloat(), cy + (rMax * sin(ang)).toFloat()), 1f)
            }
            valPath.close()
            drawPath(valPath, accent.copy(alpha = 0.25f))
            drawPath(valPath, accent, style = Stroke(2.dp.toPx(), join = StrokeJoin.Round))
        }
    }
}

/**
 * 5) Thermal heatmap strip with hysteresis trigger/recovery markers.
 */
@Composable
fun ThermalHeatmapStrip(
    tempsC: List<Float>,
    triggerC: Float = 72f,
    recoverC: Float = 58f,
    height: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val samples = ChartDownsampler.downsample(tempsC, 36)
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF0A1020))
            .border(0.6.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
    ) {
        if (samples.isEmpty()) return@Canvas
        val cellW = size.width / samples.size.toFloat()
        samples.forEachIndexed { idx, t ->
            val col = when {
                t >= triggerC -> Color(0xFFFB7185)
                t >= recoverC -> Color(0xFFFBBF24)
                else -> Color(0xFF34D399)
            }
            val barFrac = ((t - 25f) / 65f).coerceIn(0.15f, 1f)
            val bh = size.height * barFrac
            drawRoundRect(
                color = col.copy(alpha = 0.82f),
                topLeft = Offset(idx * cellW + 1f, size.height - bh),
                size = Size(max(1f, cellW - 2f), bh),
                cornerRadius = CornerRadius(3f, 3f)
            )
        }
    }
}

/**
 * 6) Stacked bar chart for cluster load or power share breakdown.
 */
@Composable
fun StackedClusterBarChart(
    bars: List<Pair<String, List<Float>>>,
    segmentColors: List<Color>,
    height: Dp = 112.dp,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF070C18))
            .padding(10.dp)
    ) {
        if (bars.isEmpty()) return@Canvas
        val slotW = size.width / bars.size.toFloat()
        val barW = slotW * 0.54f
        bars.forEachIndexed { idx, (_, segs) ->
            val total = segs.sum().coerceAtLeast(0.001f)
            var yCursor = size.height
            segs.forEachIndexed { sIdx, v ->
                val segH = (v / total) * size.height * 0.92f
                yCursor -= segH
                drawRoundRect(
                    color = segmentColors[sIdx % segmentColors.size],
                    topLeft = Offset(idx * slotW + (slotW - barW) / 2f, yCursor),
                    size = Size(barW, max(2f, segH - 1.5f)),
                    cornerRadius = CornerRadius(4f, 4f)
                )
            }
        }
    }
}

/**
 * 7) Dual-line battery charge/discharge curve (voltage & current/temp normalized).
 */
@Composable
fun BatteryChargeCurveChart(
    voltageSeries: List<Float>,
    currentSeries: List<Float>,
    height: Dp = 116.dp,
    modifier: Modifier = Modifier
) {
    MultiCurveWaveChart(
        series = mapOf("Voltage" to voltageSeries, "Current" to currentSeries),
        colors = listOf(Color(0xFF34D399), Color(0xFFFBBF24)),
        height = height,
        modifier = modifier
    )
}

/**
 * 8) Live high-frequency scrolling oscilloscope with peak envelope fill.
 */
@Composable
fun LiveScrollingScopeChart(
    values: List<Float>,
    accent: Color = Color(0xFF22D3EE),
    height: Dp = 96.dp,
    modifier: Modifier = Modifier
) {
    val pts = ChartDownsampler.downsample(values, 48)
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF060B16))
            .border(0.6.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
    ) {
        if (pts.size < 2) return@Canvas
        val linePath = Path()
        val fillPath = Path()
        pts.forEachIndexed { i, v ->
            val x = size.width * (i.toFloat() / (pts.size - 1).toFloat())
            val y = size.height * (1f - v.coerceIn(0.05f, 0.96f))
            if (i == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(size.width, size.height)
        fillPath.close()
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(listOf(accent.copy(alpha = 0.30f), Color.Transparent))
        )
        drawPath(
            path = linePath,
            color = accent,
            style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}
