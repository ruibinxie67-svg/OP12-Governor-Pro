package com.op12.governor

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

val BgObsidian = Color(0xFF04070E)
val TextBright = Color(0xFFF8FAFC)
val TextSub = Color(0xFFCBD5E1)
val TextDim = Color(0xFF94A3B8)
val CyanNeon = Color(0xFF38BDF8)
val VioletNeon = Color(0xFFA78BFA)
val MintNeon = Color(0xFF34D399)
val AmberNeon = Color(0xFFFBBF24)
val RoseNeon = Color(0xFFF87171)
val ClusterPalette = listOf(CyanNeon, VioletNeon, MintNeon, AmberNeon)

@Composable
fun AuroraLiquidBackground() {
    val inf = rememberInfiniteTransition(label = "aurora")
    val drift1 by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "d1"
    )
    val drift2 by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(12000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "d2"
    )
    Box(modifier = Modifier.fillMaxSize().background(BgObsidian)) {
        Box(modifier = Modifier.fillMaxSize().blur(100.dp)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    color = CyanNeon.copy(alpha = 0.28f),
                    radius = size.width * 0.52f,
                    center = Offset(size.width * (0.78f + 0.12f * drift1), size.height * (0.06f + 0.06f * drift2))
                )
                drawCircle(
                    color = VioletNeon.copy(alpha = 0.24f),
                    radius = size.width * 0.55f,
                    center = Offset(size.width * (0.14f - 0.08f * drift2), size.height * (0.36f + 0.08f * drift1))
                )
                drawCircle(
                    color = MintNeon.copy(alpha = 0.18f),
                    radius = size.width * 0.48f,
                    center = Offset(size.width * (0.80f - 0.15f * drift1), size.height * (0.84f - 0.06f * drift2))
                )
            }
        }
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    glowAccent: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val borderBrush = if (glowAccent != null) {
        Brush.linearGradient(listOf(glowAccent.copy(alpha = 0.55f), Color.White.copy(alpha = 0.10f)))
    } else {
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.34f), Color.White.copy(alpha = 0.07f)))
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF131D31).copy(alpha = 0.72f),
                        Color(0xFF0A101D).copy(alpha = 0.62f),
                        Color(0xFF111A2E).copy(alpha = 0.70f)
                    )
                )
            )
            .border(1.dp, borderBrush, RoundedCornerShape(24.dp))
            .padding(16.dp),
        content = content
    )
}

@Composable
fun TopBrandBar(
    snapshot: TelemetrySnapshot,
    licenseCountdown: String,
    expiringSoon: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xFF0E1729).copy(alpha = 0.80f))
            .border(
                1.dp,
                Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.32f), Color.White.copy(alpha = 0.08f))),
                RoundedCornerShape(22.dp)
            )
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(CyanNeon.copy(alpha = 0.35f), VioletNeon.copy(alpha = 0.35f))))
                    .border(1.dp, Color.White.copy(alpha = 0.3f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Bolt, contentDescription = "OP12", tint = TextBright, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("OP12 Governor Pro · ${snapshot.activePreset}", fontSize = 14.5.sp, fontWeight = FontWeight.ExtraBold, color = TextBright, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${snapshot.model} · Android ${snapshot.androidVer} · ${snapshot.selinux}",
                    fontSize = 10.5.sp,
                    color = TextDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val pillCol = when {
                !snapshot.rootGranted -> RoseNeon
                snapshot.safeMode -> AmberNeon
                else -> MintNeon
            }
            val pillTxt = when {
                !snapshot.rootGranted -> "未授权 Root"
                snapshot.safeMode -> "安全模式锁定"
                else -> "Root 直连"
            }
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(pillCol.copy(alpha = 0.16f))
                    .border(1.dp, pillCol.copy(alpha = 0.50f), CircleShape)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(pillCol))
                Spacer(Modifier.width(6.dp))
                Text(pillTxt, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = pillCol)
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "内核 ${snapshot.kernelVer.ifEmpty { "--" }} · 运行 ${snapshot.uptimeStr}",
                fontSize = 10.sp,
                color = TextDim
            )
            Text(
                licenseCountdown,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = if (expiringSoon) AmberNeon else CyanNeon
            )
        }
    }
}

@Composable
fun HeroCockpitCard(snapshot: TelemetrySnapshot) {
    val animCpu by animateFloatAsState(
        targetValue = (snapshot.totalCpuPct / 100f).coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 320f),
        label = "heroCpu"
    )
    val smoothCpuPct by animateIntAsState(
        targetValue = snapshot.totalCpuPct,
        animationSpec = tween(420),
        label = "smoothCpu"
    )
    val tempAccent = when {
        snapshot.cpuTempC > 68f -> RoseNeon
        snapshot.cpuTempC > 52f -> AmberNeon
        else -> CyanNeon
    }
    GlassCard(glowAccent = tempAccent.copy(alpha = 0.6f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(modifier = Modifier.size(126.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
                    val stroke = 10.dp.toPx()
                    drawArc(
                        color = Color.White.copy(alpha = 0.10f),
                        startAngle = 150f,
                        sweepAngle = 240f,
                        useCenter = false,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                    drawArc(
                        brush = Brush.sweepGradient(listOf(CyanNeon, VioletNeon, tempAccent, CyanNeon)),
                        startAngle = 150f,
                        sweepAngle = 240f * animCpu,
                        useCenter = false,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$smoothCpuPct%", fontSize = 26.sp, fontWeight = FontWeight.Black, color = TextBright)
                    Text("CPU 总算力", fontSize = 10.5.sp, color = TextDim)
                    Spacer(Modifier.height(2.dp))
                    Text("1m 负载 ${snapshot.load1m}", fontSize = 10.sp, color = CyanNeon, fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiniStatPill(
                        modifier = Modifier.weight(1f),
                        label = "SoC 温度",
                        value = if (snapshot.cpuTempC > 0f) String.format("%.1f°C", snapshot.cpuTempC) else "--°C",
                        color = tempAccent
                    )
                    MiniStatPill(
                        modifier = Modifier.weight(1f),
                        label = "电池功耗",
                        value = if (snapshot.battWatts > 0f) String.format("%.2fW", snapshot.battWatts) else "--W",
                        color = MintNeon
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiniStatPill(
                        modifier = Modifier.weight(1f),
                        label = snapshot.gpuModel.ifEmpty { "GPU" },
                        value = if (snapshot.gpu.curHz > 0L) "${snapshot.gpu.curHz / 1_000_000L}M" else "--M",
                        color = AmberNeon
                    )
                    MiniStatPill(
                        modifier = Modifier.weight(1f),
                        label = "内存占用",
                        value = "${snapshot.memPct}%",
                        color = VioletNeon
                    )
                }
                Text(
                    "电池 ${snapshot.battCap}% (${snapshot.battMa} mA) · GPU 负载 ${snapshot.gpu.busyPct}%${if (snapshot.battSoh.isNotEmpty()) " · SOH ${snapshot.battSoh}%" else ""}",
                    fontSize = 10.5.sp,
                    color = TextSub,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun MiniStatPill(modifier: Modifier = Modifier, label: String, value: String, color: Color) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, color.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
            .padding(horizontal = 9.dp, vertical = 7.dp)
    ) {
        Text(label, fontSize = 10.sp, color = TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = TextBright, maxLines = 1)
    }
}

@Composable
fun ThermalAndPeakCard(snapshot: TelemetrySnapshot, onResetPeaks: () -> Unit) {
    GlassCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("三路温控与本轮峰值", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextBright)
            Text(
                "重置峰值",
                fontSize = 11.sp,
                color = CyanNeon,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(CyanNeon.copy(alpha = 0.14f))
                    .clickable(onClick = onResetPeaks)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
        ThermalBarRow("CPU 核心温度", snapshot.cpuTempC, snapshot.peakCpuTempC, 90f, CyanNeon)
        Spacer(Modifier.height(7.dp))
        ThermalBarRow("GPU 图形核心", snapshot.gpuTempC, snapshot.peakGpuTempC, 90f, AmberNeon)
        Spacer(Modifier.height(7.dp))
        ThermalBarRow("电池 / 机身温度", snapshot.battTempC, snapshot.battTempC, 55f, MintNeon)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MiniStatPill(Modifier.weight(1f), "峰值算力", "${snapshot.peakCpuPct}%", VioletNeon)
            MiniStatPill(Modifier.weight(1f), "峰值功耗", String.format("%.2fW", snapshot.peakWatts), RoseNeon)
            MiniStatPill(Modifier.weight(1f), "电池电压", String.format("%.2fV", snapshot.battVoltV), MintNeon)
        }
    }
}

@Composable
private fun ThermalBarRow(label: String, cur: Float, peak: Float, maxScale: Float, accent: Color) {
    val frac = (cur / maxScale).coerceIn(0f, 1f)
    val barCol = when {
        cur > maxScale * 0.8f -> RoseNeon
        cur > maxScale * 0.65f -> AmberNeon
        else -> accent
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 11.5.sp, color = TextSub)
        Text(
            if (cur > 0f) String.format("%.1f°C (峰值 %.1f°C)", cur, peak) else "--°C",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = barCol
        )
    }
    Spacer(Modifier.height(4.dp))
    Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.10f))) {
        Box(Modifier.fillMaxWidth(frac).height(5.dp).clip(CircleShape).background(barCol))
    }
}

@Composable
fun MemoryAndKernelCard(snapshot: TelemetrySnapshot) {
    val ramFrac = if (snapshot.memTotalMb > 0) (snapshot.memUsedMb.toFloat() / snapshot.memTotalMb.toFloat()).coerceIn(0f, 1f) else 0f
    val swapFrac = if (snapshot.swapTotalMb > 0) (snapshot.swapUsedMb.toFloat() / snapshot.swapTotalMb.toFloat()).coerceIn(0f, 1f) else 0f
    GlassCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("内存 / ZRAM 与网络栈", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextBright)
            Text("TCP: ${snapshot.tcpCc}", fontSize = 11.sp, color = MintNeon, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("物理内存 RAM", fontSize = 11.5.sp, color = TextSub)
            Text("${snapshot.memUsedMb} / ${snapshot.memTotalMb} MB (${snapshot.memPct}%)", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = VioletNeon)
        }
        Spacer(Modifier.height(4.dp))
        Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.10f))) {
            Box(Modifier.fillMaxWidth(ramFrac).height(6.dp).clip(CircleShape).background(VioletNeon))
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("ZRAM / Swap 交换区", fontSize = 11.5.sp, color = TextSub)
            Text("${snapshot.swapUsedMb} / ${snapshot.swapTotalMb} MB", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = CyanNeon)
        }
        Spacer(Modifier.height(4.dp))
        Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.10f))) {
            Box(Modifier.fillMaxWidth(swapFrac).height(6.dp).clip(CircleShape).background(CyanNeon))
        }
    }
}

@Composable
fun TopProcessesCard(snapshot: TelemetrySnapshot) {
    if (snapshot.topProcs.isEmpty()) return
    GlassCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Top 5 高耗能进程实时追踪", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextBright)
            Text("PID / CPU%", fontSize = 11.sp, color = TextDim)
        }
        Spacer(Modifier.height(10.dp))
        snapshot.topProcs.forEachIndexed { idx, proc ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "${proc.pid} · ${proc.name}",
                    fontSize = 11.5.sp,
                    color = TextSub,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "${proc.cpuPct}%",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = if (idx == 0) AmberNeon else CyanNeon
                )
            }
        }
    }
}

@Composable
fun SpectrumWaveCanvas(
    clusters: List<CpuClusterInfo>,
    history: Map<String, List<Float>>,
    hiddenClusters: Map<String, Boolean>
) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(155.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF040812).copy(alpha = 0.78f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
    ) {
        for (i in 1..3) {
            val y = size.height * i / 4f
            drawLine(Color.White.copy(alpha = 0.07f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
        }
        clusters.forEachIndexed { idx, c ->
            if (hiddenClusters[c.name] == true) return@forEachIndexed
            val pts = history[c.name] ?: return@forEachIndexed
            if (pts.size < 2) return@forEachIndexed
            val col = ClusterPalette[idx % ClusterPalette.size]
            val pad = 10.dp.toPx()
            val usableH = size.height - pad * 2f

            val strokePath = Path()
            val fillPath = Path()
            var lastX = 0f
            var lastY = size.height - pad

            pts.forEachIndexed { i, r ->
                val x = (i / 35f) * size.width
                val y = size.height - pad - r * usableH
                if (i == 0) {
                    strokePath.moveTo(x, y)
                    fillPath.moveTo(x, size.height)
                    fillPath.lineTo(x, y)
                } else {
                    val px = ((i - 1) / 35f) * size.width
                    val py = size.height - pad - pts[i - 1] * usableH
                    val cx = (px + x) / 2f
                    strokePath.cubicTo(cx, py, cx, y, x, y)
                    fillPath.cubicTo(cx, py, cx, y, x, y)
                }
                lastX = x
                lastY = y
            }
            fillPath.lineTo(lastX, size.height)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(listOf(col.copy(alpha = 0.22f), Color.Transparent))
            )
            drawPath(
                path = strokePath,
                color = col,
                style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
            )
            drawCircle(color = col.copy(alpha = 0.35f), radius = 6.dp.toPx(), center = Offset(lastX, lastY))
            drawCircle(color = TextBright, radius = 2.6.dp.toPx(), center = Offset(lastX, lastY))
        }
    }
}

@Composable
fun WaferTopologyCard(snapshot: TelemetrySnapshot) {
    GlassCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${snapshot.socModel.ifEmpty { "SoC" }} 晶圆拓扑矩阵",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = TextBright,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                snapshot.topologyLabel.ifEmpty { "${snapshot.clusters.sumOf { it.cpus.size }} 核心" },
                fontSize = 11.sp,
                color = CyanNeon
            )
        }
        Spacer(Modifier.height(12.dp))
        val revClusters = snapshot.clusters.reversed()
        revClusters.forEachIndexed { rIdx, cluster ->
            val origIdx = snapshot.clusters.lastIndex - rIdx
            val col = ClusterPalette[origIdx.coerceAtLeast(0) % ClusterPalette.size]
            val chunks = cluster.cpus.chunked(4)
            chunks.forEachIndexed { cIdx, rowCpus ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowCpus.forEach { cpuId ->
                        CoreRingTile(
                            modifier = Modifier.weight(1f),
                            coreId = cpuId,
                            tag = cluster.label,
                            pct = snapshot.corePcts[cpuId] ?: 0,
                            color = col
                        )
                    }
                }
                if (cIdx < chunks.lastIndex || rIdx < revClusters.lastIndex) {
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
private fun CoreRingTile(modifier: Modifier, coreId: Int, tag: String, pct: Int, color: Color) {
    val animPct by animateFloatAsState(
        targetValue = (pct / 100f).coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 380f),
        label = "c$coreId"
    )
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, color.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
            .padding(horizontal = 9.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(30.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawArc(Color.White.copy(alpha = 0.10f), -90f, 360f, false, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                drawArc(color, -90f, 360f * animPct, false, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
            }
            Text("C$coreId", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = TextBright)
        }
        Spacer(Modifier.width(7.dp))
        Column {
            Text("$pct%", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = TextBright)
            Text(tag, fontSize = 9.5.sp, color = TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun FloatingLiquidDock(
    selectedTab: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val items = listOf(
        Triple(0, "驾驶舱", Icons.Rounded.Speed),
        Triple(1, "调频台", Icons.Rounded.Tune),
        Triple(2, "内核", Icons.Rounded.Memory),
        Triple(3, "守护", Icons.Rounded.Shield)
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(Color(0xFF0C1426).copy(alpha = 0.84f))
            .border(
                1.dp,
                Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.32f), Color.White.copy(alpha = 0.08f))),
                RoundedCornerShape(26.dp)
            )
            .padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        items.forEach { (idx, label, icon) ->
            val active = idx == selectedTab
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            val scale by animateFloatAsState(
                targetValue = if (pressed) 0.91f else 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 520f),
                label = "dock$idx"
            )
            val bgCol by animateColorAsState(
                targetValue = if (active) CyanNeon.copy(alpha = 0.24f) else Color.Transparent,
                label = "dockBg$idx"
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .scale(scale)
                    .clip(RoundedCornerShape(20.dp))
                    .background(bgCol)
                    .border(1.dp, if (active) CyanNeon.copy(alpha = 0.55f) else Color.Transparent, RoundedCornerShape(20.dp))
                    .clickable(interactionSource = interaction, indication = null) { onSelect(idx) }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(icon, contentDescription = label, tint = if (active) TextBright else TextDim, modifier = Modifier.size(18.dp))
                Spacer(Modifier.height(2.dp))
                Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (active) TextBright else TextDim)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OnboardingOverlay(onFinish: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(pageCount = { 3 })

    val pages = listOf(
        Triple(Icons.Rounded.Bolt, "原生长驻 Root 引擎", "单条长驻管道直连内核，毫秒级响应，120Hz 丝滑零卡顿，新增内存、ZRAM 与 Top 进程实时追踪。"),
        Triple(Icons.Rounded.Tune, "全栈硬件调度引擎", "自动适配当前设备多簇拓扑、GPU 三通道调频、UAG/WALT 延迟、TCP BBR 与 UFS 闪存预读。"),
        Triple(Icons.Rounded.VerifiedUser, "公网授时与云端护航", "ECDSA-P256 非对称验签叠加公网服务器授时，防改系统时间破解，支持云端吊销拉黑与强制更新。")
    )

    Box(modifier = Modifier.fillMaxSize()) {
        AuroraLiquidBackground()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onFinish()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = TextSub)
                ) { Text("跳过引导", fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
            }

            HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { page ->
                val (icon, title, desc) = pages[page]
                val accent = listOf(CyanNeon, VioletNeon, MintNeon)[page]
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(110.dp)
                            .clip(CircleShape)
                            .background(Brush.radialGradient(listOf(accent.copy(alpha = 0.35f), Color.Transparent)))
                            .border(1.5.dp, accent.copy(alpha = 0.65f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, contentDescription = null, tint = TextBright, modifier = Modifier.size(50.dp))
                    }
                    Spacer(Modifier.height(28.dp))
                    Text(title, fontSize = 24.sp, fontWeight = FontWeight.Black, color = TextBright, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(14.dp))
                    Text(desc, fontSize = 14.5.sp, color = TextSub, textAlign = TextAlign.Center, lineHeight = 22.sp)
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(3) { i ->
                        val active = pagerState.currentPage == i
                        Box(
                            modifier = Modifier
                                .height(8.dp)
                                .width(if (active) 24.dp else 8.dp)
                                .clip(CircleShape)
                                .background(if (active) CyanNeon else Color.White.copy(alpha = 0.24f))
                        )
                    }
                }
                Spacer(Modifier.height(22.dp))
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (pagerState.currentPage < 2) {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                        } else {
                            onFinish()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CyanNeon, contentColor = Color.Black)
                ) {
                    Icon(Icons.Rounded.RocketLaunch, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (pagerState.currentPage < 2) "下一步" else "立即开启驾驶舱", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}
