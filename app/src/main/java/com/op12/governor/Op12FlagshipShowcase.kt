package com.op12.governor

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * OP12 Governor Pro — Flagship Visual & Telemetry Hub.
 * Directly wires Op12AssetCatalog (manifest, vector icons, illustrations, textures,
 * component/font/motion JSON specs) and all 8 native Compose Canvas charts from
 * Op12ChartsEngine into real rendered UI surfaces.
 */
@Composable
fun Op12FlagshipHubScreen(
    cpuLoadSeries: List<Float>,
    gpuLoadSeries: List<Float>,
    tempSeriesC: List<Float>,
    voltageSeries: List<Float>,
    currentSeries: List<Float>,
    coreCells: List<CoreCellUi>,
    onCoreSelected: (CoreCellUi) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    var selectedWindow by remember { mutableStateOf(ChartTimeWindow.M5) }
    var scrubbedIndex by remember { mutableStateOf(-1) }

    val manifestSummary = remember { Op12AssetCatalog.loadManifestSummary(ctx) }
    val compCount = remember {
        Op12AssetCatalog.readJsonAsset(ctx, Op12AssetCatalog.COMPONENT_REGISTRY_PATH)
            ?.optInt("count", 0) ?: 0
    }
    val fontWeightCount = remember {
        Op12AssetCatalog.readJsonAsset(ctx, Op12AssetCatalog.FONT_METRICS_PATH)
            ?.optJSONArray("weights")?.length() ?: 0
    }
    val motionHz = remember {
        Op12AssetCatalog.readJsonAsset(ctx, Op12AssetCatalog.MOTION_PRESETS_PATH)
            ?.optInt("target_hz", 120) ?: 120
    }

    val heroBitmap: Bitmap? = remember {
        val firstIllus = Op12AssetCatalog.ILLUSTRATIONS.firstOrNull()
        if (firstIllus != null) Op12AssetCatalog.loadAssetBitmap(ctx, firstIllus, maxDimPx = 512) else null
    }
    val texBitmap: Bitmap? = remember {
        val firstTex = Op12AssetCatalog.TEXTURES.firstOrNull()
        if (firstTex != null) Op12AssetCatalog.loadAssetBitmap(ctx, firstTex, maxDimPx = 256) else null
    }
    val sampleIcons = remember {
        Op12AssetCatalog.ICON_NAMES.take(12).mapNotNull { name ->
            val resId = Op12AssetCatalog.resolveIconResId(ctx, name)
            if (resId != 0) name to resId else null
        }
    }

    val safeCpu = if (cpuLoadSeries.isNotEmpty()) cpuLoadSeries else listOf(0.28f, 0.34f, 0.42f, 0.39f, 0.46f, 0.41f)
    val safeGpu = if (gpuLoadSeries.isNotEmpty()) gpuLoadSeries else listOf(0.18f, 0.25f, 0.31f, 0.27f, 0.33f, 0.29f)
    val safeTemps = if (tempSeriesC.isNotEmpty()) tempSeriesC else listOf(42f, 44f, 47f, 49f, 46f, 45f)
    val safeVolt = if (voltageSeries.isNotEmpty()) voltageSeries else listOf(4.12f, 4.14f, 4.15f, 4.13f, 4.16f, 4.17f)
    val safeCurr = if (currentSeries.isNotEmpty()) currentSeries else listOf(1.2f, 1.8f, 2.1f, 1.6f, 1.9f, 1.5f)
    val safeCores = if (coreCells.isNotEmpty()) coreCells else (0 until 8).map { idx ->
        CoreCellUi(coreIndex = idx, freqMhz = 1400 + idx * 180, loadPct = 0.22f + idx * 0.06f, online = true)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1) Hero glass banner with live procedural illustration & real asset stats
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .border(1.dp, Color(0x5522D3EE), RoundedCornerShape(20.dp))
                .background(Color(0xFF0F172A))
        ) {
            if (heroBitmap != null) {
                Image(
                    bitmap = heroBitmap.asImageBitmap(),
                    contentDescription = "OP12 旗舰视觉插画",
                    contentScale = ContentScale.Crop,
                    alpha = 0.42f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp)
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0x440F172A), Color(0xEE0B1120))
                        )
                    )
                    .padding(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "OP12 旗舰视觉资产与遥测中枢",
                        color = Color(0xFFF8FAFC),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = manifestSummary,
                        color = Color(0xFF7DD3FC),
                        fontSize = 12.sp
                    )
                    Text(
                        text = "组件规范=$compCount · 字重规范=$fontWeightCount · 目标刷新=${motionHz}Hz",
                        color = Color(0xFFCBD5E1),
                        fontSize = 11.sp
                    )
                }
            }
        }

        // 2) Live vector icon strip & refraction texture preview
        if (sampleIcons.isNotEmpty() || texBitmap != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF111827))
                    .padding(10.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (texBitmap != null) {
                    Image(
                        bitmap = texBitmap.asImageBitmap(),
                        contentDescription = "液态玻璃纹理",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, Color(0x5534D399), RoundedCornerShape(8.dp))
                    )
                }
                sampleIcons.forEach { (iconName, resId) ->
                    Image(
                        painter = painterResource(id = resId),
                        contentDescription = iconName,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
        }

        // 3) Historical time window selector (1m/5m/15m/1h/6h/24h)
        TimeWindowSelectorRow(
            selected = selectedWindow,
            onSelect = { selectedWindow = it },
            accent = Color(0xFF22D3EE)
        )

        // 4) Chart 1: Multi-curve wave chart (CPU & GPU)
        MultiCurveWaveChart(
            series = mapOf("CPU" to safeCpu, "GPU" to safeGpu),
            colors = listOf(Color(0xFF22D3EE), Color(0xFF34D399)),
            onScrubIndex = { scrubbedIndex = it }
        )
        if (scrubbedIndex >= 0) {
            Text(
                text = "当前窗口 ${selectedWindow.label} · 游标采样点 #$scrubbedIndex",
                color = Color(0xFF94A3B8),
                fontSize = 11.sp
            )
        }

        // 5) Chart 2: Ring gauges row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            RingGaugeMeter(
                label = "CPU 负载",
                valueText = "${(safeCpu.last() * 100f).toInt()}%",
                fraction = safeCpu.last().coerceIn(0f, 1f),
                accent = Color(0xFF22D3EE)
            )
            RingGaugeMeter(
                label = "GPU 负载",
                valueText = "${(safeGpu.last() * 100f).toInt()}%",
                fraction = safeGpu.last().coerceIn(0f, 1f),
                accent = Color(0xFF34D399)
            )
            RingGaugeMeter(
                label = "核心温度",
                valueText = "${safeTemps.last().toInt()}°C",
                fraction = (safeTemps.last() / 100f).coerceIn(0f, 1f),
                accent = Color(0xFFFBBF24)
            )
        }

        // 6) Chart 3: Core topology grid
        CoreTopologyGrid(cores = safeCores, onCoreClick = onCoreSelected)

        // 7) Chart 4: Telemetry radar chart
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            TelemetryRadarChart(
                axes = listOf(
                    "性能" to safeCpu.last().coerceIn(0.1f, 1f),
                    "图形" to safeGpu.last().coerceIn(0.1f, 1f),
                    "温控" to (1f - (safeTemps.last() / 100f)).coerceIn(0.1f, 1f),
                    "续航" to 0.78f,
                    "稳定" to 0.92f
                ),
                accent = Color(0xFF22D3EE)
            )
        }

        // 8) Chart 5: Thermal heatmap strip
        ThermalHeatmapStrip(tempsC = safeTemps, triggerC = 72f, recoverC = 58f)

        // 9) Chart 6: Stacked cluster bar chart
        StackedClusterBarChart(
            bars = listOf(
                "小核" to listOf(0.32f, 0.24f, 0.14f),
                "大核" to listOf(0.41f, 0.28f, 0.18f),
                "超大核" to listOf(0.29f, 0.35f, 0.22f)
            ),
            segmentColors = listOf(Color(0xFF22D3EE), Color(0xFF34D399), Color(0xFFFBBF24))
        )

        // 10) Chart 7: Battery charge curve
        BatteryChargeCurveChart(voltageSeries = safeVolt, currentSeries = safeCurr)

        // 11) Chart 8: Live scrolling scope chart
        LiveScrollingScopeChart(values = safeCpu, accent = Color(0xFF38BDF8))
        Spacer(modifier = Modifier.width(1.dp))
    }
}
