package com.op12.governor

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val BgDeep = Color(0xFF03060C)
private val CyanGlow = Color(0xFF38BDF8)
private val VioletGlow = Color(0xFFA78BFA)
private val MintGlow = Color(0xFF34D399)
private val AmberGlow = Color(0xFFFBBF24)
private val RoseGlow = Color(0xFFF87171)
private val ClusterColors = listOf(CyanGlow, VioletGlow, MintGlow, AmberGlow)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = BgDeep,
                    surface = Color(0xFF0D1422),
                    primary = CyanGlow
                )
            ) {
                OP12GovernorApp()
            }
        }
    }
}

@Composable
fun OP12GovernorApp() {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val clipboard = LocalClipboardManager.current
    val snackbar = remember { SnackbarHostState() }

    var selectedTab by remember { mutableIntStateOf(0) }
    var snapshot by remember { mutableStateOf(TelemetrySnapshot()) }
    var paused by remember { mutableStateOf(false) }
    var pollIntervalMs by remember { mutableIntStateOf(1500) }
    var logText by remember { mutableStateOf("正在初始化长驻 Root 通道...") }
    var confirmAction by remember { mutableStateOf<Pair<String, suspend () -> Unit>?>(null) }

    val history = remember { mutableStateMapOf<String, List<Float>>() }
    val hiddenClusters = remember { mutableStateMapOf<String, Boolean>() }

    fun toast(msg: String) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(msg)
        }
    }

    LaunchedEffect(Unit) {
        snapshot = RootEngine.discoverTopology()
        logText = RootEngine.getLogsText()
        while (true) {
            delay(pollIntervalMs.toLong())
            if (!paused) {
                val next = RootEngine.pollTelemetry()
                snapshot = next
                next.clusters.forEach { c ->
                    val ratio = if (c.hwMaxKhz > 0) (c.curKhz.toFloat() / c.hwMaxKhz.toFloat()).coerceIn(0f, 1f) else 0f
                    val list = (history[c.name] ?: emptyList()) + ratio
                    history[c.name] = if (list.size > 36) list.drop(list.size - 36) else list
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(BgDeep)) {
        // Native RenderEffect Ambient Light Orbs (120Hz hardware-accelerated blur)
        Box(modifier = Modifier.fillMaxSize().blur(95.dp)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    color = CyanGlow.copy(alpha = 0.24f),
                    radius = size.width * 0.48f,
                    center = Offset(size.width * 0.88f, size.height * 0.08f)
                )
                drawCircle(
                    color = VioletGlow.copy(alpha = 0.20f),
                    radius = size.width * 0.52f,
                    center = Offset(size.width * 0.12f, size.height * 0.34f)
                )
                drawCircle(
                    color = MintGlow.copy(alpha = 0.14f),
                    radius = size.width * 0.45f,
                    center = Offset(size.width * 0.78f, size.height * 0.82f)
                )
            }
        }

        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            TopLiquidHeader(snapshot)

            Box(modifier = Modifier.weight(1f)) {
                when (selectedTab) {
                    0 -> MonitorScreen(
                        snapshot = snapshot,
                        history = history,
                        hiddenClusters = hiddenClusters,
                        paused = paused,
                        pollIntervalMs = pollIntervalMs,
                        onToggleRate = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            when {
                                !paused && pollIntervalMs == 1500 -> pollIntervalMs = 3000
                                !paused && pollIntervalMs == 3000 -> paused = true
                                else -> {
                                    paused = false
                                    pollIntervalMs = 1500
                                }
                            }
                        },
                        onToggleClusterLegend = { name ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            hiddenClusters[name] = !(hiddenClusters[name] ?: false)
                        }
                    )
                    1 -> TuningScreen(
                        snapshot = snapshot,
                        onApplyPreset = { mode ->
                            if (mode == "lock_max") {
                                confirmAction = "确认开启全核锁满？所有 CPU 簇将锁定最高频，功耗和发热将显著上升。" to {
                                    toast(RootEngine.applyPreset(mode))
                                    snapshot = RootEngine.pollTelemetry()
                                }
                            } else {
                                scope.launch {
                                    toast(RootEngine.applyPreset(mode))
                                    snapshot = RootEngine.pollTelemetry()
                                }
                            }
                        },
                        onApplyCluster = { policy, minF, maxF, gov ->
                            scope.launch {
                                toast(RootEngine.applyCpuCluster(policy, minF, maxF, gov))
                                snapshot = RootEngine.pollTelemetry()
                            }
                        },
                        onApplyGpu = { minHz, maxHz, gov ->
                            scope.launch {
                                toast(RootEngine.applyGpu(minHz, maxHz, gov))
                                snapshot = RootEngine.pollTelemetry()
                            }
                        }
                    )
                    2 -> KernelScreen(
                        snapshot = snapshot,
                        onSetRateLimit = { us ->
                            scope.launch {
                                toast(RootEngine.setRateLimitUs(us))
                                snapshot = RootEngine.pollTelemetry()
                            }
                        },
                        onSetUclamp = { pct ->
                            scope.launch {
                                toast(RootEngine.setUclampMin(pct))
                                snapshot = RootEngine.pollTelemetry()
                            }
                        },
                        onSetIo = { kb ->
                            scope.launch {
                                toast(RootEngine.setIoReadAhead(kb))
                                snapshot = RootEngine.pollTelemetry()
                            }
                        }
                    )
                    3 -> GuardScreen(
                        snapshot = snapshot,
                        logText = logText,
                        onRefreshLogs = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            logText = RootEngine.getLogsText()
                            toast("日志已刷新")
                        },
                        onToggleSafeMode = {
                            val next = !snapshot.safeMode
                            if (next) {
                                confirmAction = "开启安全模式将立即恢复出厂默认并锁定全部写入操作，确定继续？" to {
                                    toast(RootEngine.setSafeMode(true))
                                    snapshot = RootEngine.pollTelemetry()
                                    logText = RootEngine.getLogsText()
                                }
                            } else {
                                scope.launch {
                                    toast(RootEngine.setSafeMode(false))
                                    snapshot = RootEngine.pollTelemetry()
                                    logText = RootEngine.getLogsText()
                                }
                            }
                        },
                        onRestoreStock = {
                            confirmAction = "确认恢复出厂默认？将还原 CPU/GPU 频率、调度器、Uclamp 与 I/O 到初始状态。" to {
                                toast(RootEngine.restoreStock())
                                snapshot = RootEngine.pollTelemetry()
                                logText = RootEngine.getLogsText()
                            }
                        },
                        onCopyDiag = {
                            val report = buildString {
                                appendLine("=== OP12 GOVERNOR PRO v3.0 DIAG ===")
                                appendLine("Model: ${snapshot.model} | Android ${snapshot.androidVer} | SELinux: ${snapshot.selinux}")
                                appendLine("Load: ${snapshot.load1m} | Mem: ${snapshot.memPct}%")
                                appendLine("Temps: CPU=${snapshot.cpuTempC}C GPU=${snapshot.gpuTempC}C Batt=${snapshot.battTempC}C")
                                appendLine("Battery: ${snapshot.battMa}mA ${snapshot.battVoltV}V ${snapshot.battWatts}W SOH=${snapshot.battSoh}%")
                                snapshot.clusters.forEach {
                                    appendLine("${it.name}: cur=${it.curKhz} min=${it.minKhz} max=${it.maxKhz} gov=${it.gov}")
                                }
                                appendLine("GPU: cur=${snapshot.gpu.curHz} min=${snapshot.gpu.minHz} max=${snapshot.gpu.maxHz} gov=${snapshot.gpu.gov}")
                                appendLine("--- LOGS ---")
                                appendLine(RootEngine.getLogsText())
                            }
                            clipboard.setText(AnnotatedString(report))
                            toast("完整诊断报告已复制到剪贴板")
                        }
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 86.dp, start = 20.dp, end = 20.dp)
        )

        FloatingLiquidDock(
            selectedTab = selectedTab,
            onSelect = { idx ->
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                selectedTab = idx
                if (idx == 3) logText = RootEngine.getLogsText()
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        )

        confirmAction?.let { (desc, action) ->
            AlertDialog(
                onDismissRequest = { confirmAction = null },
                containerColor = Color(0xFF101827),
                title = { Text("安全确认", fontWeight = FontWeight.Bold) },
                text = { Text(desc, color = Color(0xFFCBD5E1)) },
                confirmButton = {
                    Button(
                        onClick = {
                            confirmAction = null
                            scope.launch { action() }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = RoseGlow)
                    ) { Text("确认执行", color = Color.Black, fontWeight = FontWeight.Bold) }
                },
                dismissButton = {
                    TextButton(onClick = { confirmAction = null }) { Text("取消") }
                }
            )
        }
    }
}

@Composable
private fun TopLiquidHeader(s: TelemetrySnapshot) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF0E1626).copy(alpha = 0.72f))
            .border(
                1.dp,
                Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.26f), Color.White.copy(alpha = 0.06f))),
                RoundedCornerShape(20.dp)
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("OP12 Governor Pro", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
            Text(
                "${s.model} · Android ${s.androidVer} · ${s.selinux}",
                fontSize = 11.sp,
                color = Color(0xFF94A3B8),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        val pillCol = when {
            !s.rootGranted -> RoseGlow
            s.safeMode -> AmberGlow
            else -> MintGlow
        }
        val pillTxt = when {
            !s.rootGranted -> "未授权 Root"
            s.safeMode -> "安全模式锁定"
            else -> "Root 长驻直连"
        }
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(pillCol.copy(alpha = 0.16f))
                .border(1.dp, pillCol.copy(alpha = 0.42f), CircleShape)
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(pillCol))
            Spacer(Modifier.width(6.dp))
            Text(pillTxt, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = pillCol)
        }
    }
}

@Composable
private fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.092f),
                        Color.White.copy(alpha = 0.028f),
                        Color.White.copy(alpha = 0.052f)
                    )
                )
            )
            .border(
                1.dp,
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.05f))
                ),
                RoundedCornerShape(22.dp)
            )
            .padding(14.dp),
        content = content
    )
}

@Composable
private fun RingKpiTile(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    sub: String,
    progress: Float,
    ringText: String,
    color: Color
) {
    val animProg by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 360f),
        label = "ring"
    )
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(16.dp))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(42.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawArc(
                    color = Color.White.copy(alpha = 0.09f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = 360f * animProg,
                    useCenter = false,
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                )
            }
            Text(ringText, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
        }
        Spacer(Modifier.width(9.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(label, fontSize = 10.5.sp, color = Color(0xFF94A3B8), maxLines = 1)
            Text(value, fontSize = 15.5.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 1)
            Text(sub, fontSize = 10.sp, color = Color(0xFF94A3B8), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MonitorScreen(
    snapshot: TelemetrySnapshot,
    history: Map<String, List<Float>>,
    hiddenClusters: Map<String, Boolean>,
    paused: Boolean,
    pollIntervalMs: Int,
    onToggleRate: () -> Unit,
    onToggleClusterLegend: (String) -> Unit
) {
    val coreColorMap = remember(snapshot.clusters) {
        buildMap {
            snapshot.clusters.forEachIndexed { idx, c ->
                val col = ClusterColors[idx % ClusterColors.size]
                c.cpus.forEach { put(it, col) }
            }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LiquidGlassCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("实时硬件遥测", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text("1m 负载 ${snapshot.load1m}", fontSize = 11.sp, color = Color(0xFF94A3B8))
                }
                Spacer(Modifier.height(10.dp))
                val tempCol = when {
                    snapshot.cpuTempC > 68f -> RoseGlow
                    snapshot.cpuTempC > 50f -> AmberGlow
                    else -> MintGlow
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RingKpiTile(
                        modifier = Modifier.weight(1f),
                        label = "SoC 峰值温度",
                        value = if (snapshot.cpuTempC > 0f) String.format("%.1f °C", snapshot.cpuTempC) else "-- °C",
                        sub = "GPU ${if (snapshot.gpuTempC > 0f) snapshot.gpuTempC.roundToInt().toString() else "--"}° · 电池 ${if (snapshot.battTempC > 0f) String.format("%.1f", snapshot.battTempC) else "--"}°",
                        progress = snapshot.cpuTempC / 95f,
                        ringText = if (snapshot.cpuTempC > 0f) "${snapshot.cpuTempC.roundToInt()}°" else "--",
                        color = tempCol
                    )
                    RingKpiTile(
                        modifier = Modifier.weight(1f),
                        label = "电池实时功耗",
                        value = if (snapshot.battWatts > 0f) String.format("%.2f W", snapshot.battWatts) else "-- W",
                        sub = "${snapshot.battMa} mA · ${snapshot.battCap}%",
                        progress = snapshot.battWatts / 15f,
                        ringText = if (snapshot.battWatts > 0f) String.format("%.1fW", snapshot.battWatts) else "--",
                        color = CyanGlow
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RingKpiTile(
                        modifier = Modifier.weight(1f),
                        label = "CPU 总算力负载",
                        value = "${snapshot.totalCpuPct}%",
                        sub = "内存占用 ${snapshot.memPct}%",
                        progress = snapshot.totalCpuPct / 100f,
                        ringText = "${snapshot.totalCpuPct}%",
                        color = VioletGlow
                    )
                    RingKpiTile(
                        modifier = Modifier.weight(1f),
                        label = "Adreno 750 GPU",
                        value = if (snapshot.gpu.curHz > 0L) "${snapshot.gpu.curHz / 1_000_000L} MHz" else "-- MHz",
                        sub = "渲染 ${snapshot.gpu.busyPct}%${if (snapshot.battSoh.isNotEmpty()) " · SOH ${snapshot.battSoh}%" else ""}",
                        progress = snapshot.gpu.busyPct / 100f,
                        ringText = "${snapshot.gpu.busyPct}%",
                        color = AmberGlow
                    )
                }
            }
        }

        item {
            LiquidGlassCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("多簇实时频谱", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                            .clickable(onClick = onToggleRate)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            when {
                                paused -> "已暂停"
                                pollIntervalMs == 3000 -> "3.0s 省电"
                                else -> "1.5s 采样"
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(145.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF04070D).copy(alpha = 0.65f))
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                ) {
                    for (i in 1..3) {
                        val y = size.height * i / 4f
                        drawLine(Color.White.copy(alpha = 0.06f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                    }
                    snapshot.clusters.forEachIndexed { idx, c ->
                        if (hiddenClusters[c.name] == true) return@forEachIndexed
                        val pts = history[c.name] ?: return@forEachIndexed
                        if (pts.size < 2) return@forEachIndexed
                        val col = ClusterColors[idx % ClusterColors.size]
                        val pad = 8.dp.toPx()
                        val usableH = size.height - pad * 2f
                        val path = Path()
                        pts.forEachIndexed { i, r ->
                            val x = (i / 35f) * size.width
                            val y = size.height - pad - r * usableH
                            if (i == 0) path.moveTo(x, y)
                            else {
                                val px = ((i - 1) / 35f) * size.width
                                val py = size.height - pad - pts[i - 1] * usableH
                                val cx = (px + x) / 2f
                                path.cubicTo(cx, py, cx, y, x, y)
                            }
                        }
                        drawPath(path, color = col, style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round))
                    }
                }
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    snapshot.clusters.forEachIndexed { idx, c ->
                        val col = ClusterColors[idx % ClusterColors.size]
                        val off = hiddenClusters[c.name] == true
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = if (off) 0.02f else 0.07f))
                                .border(1.dp, Color.White.copy(alpha = if (off) 0.06f else 0.14f), CircleShape)
                                .clickable { onToggleClusterLegend(c.name) }
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.size(8.dp).clip(RoundedCornerShape(3.dp)).background(col.copy(alpha = if (off) 0.3f else 1f)))
                            Spacer(Modifier.width(5.dp))
                            Text(c.label, fontSize = 11.sp, color = Color.White.copy(alpha = if (off) 0.4f else 1f))
                        }
                    }
                }
            }
        }

        item {
            LiquidGlassCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("8 核心动态算力矩阵", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text("/proc/stat 精确差值", fontSize = 11.sp, color = Color(0xFF94A3B8))
                }
                Spacer(Modifier.height(10.dp))
                for (rowIdx in 0..1) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (colIdx in 0..3) {
                            val coreId = rowIdx * 4 + colIdx
                            val pct = snapshot.corePcts[coreId] ?: 0
                            val col = coreColorMap[coreId] ?: CyanGlow
                            val animFrac by animateFloatAsState(
                                targetValue = pct / 100f,
                                animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f),
                                label = "core$coreId"
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = 0.04f))
                                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                                    .padding(8.dp)
                            ) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("C$coreId", fontSize = 10.sp, color = Color(0xFF94A3B8))
                                    Text("$pct%", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                                Spacer(Modifier.height(5.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.08f))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(animFrac.coerceIn(0f, 1f))
                                            .height(5.dp)
                                            .clip(CircleShape)
                                            .background(col)
                                    )
                                }
                            }
                        }
                    }
                    if (rowIdx == 0) Spacer(Modifier.height(8.dp))
                }
            }
        }

        item {
            LiquidGlassCard {
                Text("各簇实时主频", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                snapshot.clusters.forEachIndexed { idx, c ->
                    val col = ClusterColors[idx % ClusterColors.size]
                    val ratio = if (c.hwMaxKhz > 0) (c.curKhz.toFloat() / c.hwMaxKhz.toFloat()).coerceIn(0f, 1f) else 0f
                    val animFrac by animateFloatAsState(
                        targetValue = ratio,
                        animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f),
                        label = c.name
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${c.label} (${c.name})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text(String.format("%.2f GHz · %s", c.curKhz / 1_000_000f, c.gov), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = col)
                    }
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.08f))) {
                        Box(Modifier.fillMaxWidth(animFrac).height(5.dp).clip(CircleShape).background(col))
                    }
                    if (idx < snapshot.clusters.lastIndex) Spacer(Modifier.height(10.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TuningScreen(
    snapshot: TelemetrySnapshot,
    onApplyPreset: (String) -> Unit,
    onApplyCluster: (String, Long, Long, String) -> Unit,
    onApplyGpu: (Long, Long, String) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    LazyColumn(
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LiquidGlassCard {
                Text("智能场景预设", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                val presets = listOf(
                    Triple("eco", "极客省电", "限制高耗频段 · 长效续航"),
                    Triple("balance", "日常均衡", "全频段自适应 · 原厂调校"),
                    Triple("performance", "性能释放", "抬高最低频 · 丝滑高帧"),
                    Triple("lock_max", "全核锁满", "全簇最高频 · 二次确认")
                )
                for (row in 0..1) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (col in 0..1) {
                            val (id, name, desc) = presets[row * 2 + col]
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(15.dp))
                                    .background(Color.White.copy(alpha = 0.05f))
                                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(15.dp))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onApplyPreset(id)
                                    }
                                    .padding(12.dp)
                            ) {
                                Text(name, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(2.dp))
                                Text(desc, fontSize = 10.5.sp, color = Color(0xFF94A3B8))
                            }
                        }
                    }
                    if (row == 0) Spacer(Modifier.height(8.dp))
                }
            }
        }

        items(snapshot.clusters.size, key = { snapshot.clusters[it].name }) { idx ->
            val c = snapshot.clusters[idx]
            val col = ClusterColors[idx % ClusterColors.size]
            val freqs = c.availFreqsKhz
            if (freqs.isEmpty()) return@items

            var dirty by remember(c.name) { mutableStateOf(false) }
            var minIdx by remember(c.name) { mutableIntStateOf(freqs.indexOf(c.minKhz).coerceAtLeast(0)) }
            var maxIdx by remember(c.name) { mutableIntStateOf(freqs.indexOf(c.maxKhz).coerceAtLeast(freqs.lastIndex)) }
            var selGov by remember(c.name) { mutableStateOf(c.gov) }

            LaunchedEffect(c.minKhz, c.maxKhz, c.gov) {
                if (!dirty) {
                    freqs.indexOf(c.minKhz).takeIf { it >= 0 }?.let { minIdx = it }
                    freqs.indexOf(c.maxKhz).takeIf { it >= 0 }?.let { maxIdx = it }
                    if (c.gov.isNotEmpty()) selGov = c.gov
                }
            }

            LiquidGlassCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${c.label} · 核心 ${c.cpus.joinToString(" ")}", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text("${c.curKhz / 1000} MHz", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = col)
                }
                Spacer(Modifier.height(8.dp))

                Text("最小频率下限: ${freqs.getOrElse(minIdx) { c.minKhz } / 1000} MHz", fontSize = 11.sp, color = Color(0xFF94A3B8))
                Slider(
                    value = minIdx.toFloat(),
                    onValueChange = {
                        dirty = true
                        minIdx = it.roundToInt().coerceIn(0, freqs.lastIndex)
                        if (minIdx > maxIdx) maxIdx = minIdx
                    },
                    valueRange = 0f..freqs.lastIndex.coerceAtLeast(1).toFloat(),
                    enabled = freqs.size > 1,
                    colors = SliderDefaults.colors(thumbColor = col, activeTrackColor = col)
                )

                Text("最大频率上限: ${freqs.getOrElse(maxIdx) { c.maxKhz } / 1000} MHz", fontSize = 11.sp, color = Color(0xFF94A3B8))
                Slider(
                    value = maxIdx.toFloat(),
                    onValueChange = {
                        dirty = true
                        maxIdx = it.roundToInt().coerceIn(0, freqs.lastIndex)
                        if (maxIdx < minIdx) minIdx = maxIdx
                    },
                    valueRange = 0f..freqs.lastIndex.coerceAtLeast(1).toFloat(),
                    enabled = freqs.size > 1,
                    colors = SliderDefaults.colors(thumbColor = col, activeTrackColor = col)
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    c.availGovs.forEach { g ->
                        val active = g == selGov
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (active) col.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f))
                                .border(1.dp, if (active) col else Color.White.copy(alpha = 0.12f), CircleShape)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    dirty = true
                                    selGov = g
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(g, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = if (active) Color.White else Color(0xFF94A3B8))
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            dirty = true
                            minIdx = maxIdx
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.09f))
                    ) { Text("对齐上限锁定", fontSize = 12.sp) }

                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val fMin = freqs.getOrElse(minIdx) { c.minKhz }
                            val fMax = freqs.getOrElse(maxIdx) { c.maxKhz }
                            dirty = false
                            onApplyCluster(c.name, fMin, fMax, selGov)
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = if (dirty) AmberGlow else CyanGlow)
                    ) {
                        Text(if (dirty) "应用本簇 *" else "应用本簇", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (snapshot.gpu.supported && snapshot.gpu.availFreqsHz.isNotEmpty()) {
            item {
                val g = snapshot.gpu
                val freqs = g.availFreqsHz
                var dirty by remember { mutableStateOf(false) }
                var minIdx by remember { mutableIntStateOf(freqs.indexOf(g.minHz).coerceAtLeast(0)) }
                var maxIdx by remember { mutableIntStateOf(freqs.indexOf(g.maxHz).coerceAtLeast(freqs.lastIndex)) }
                var selGov by remember { mutableStateOf(g.gov) }

                LaunchedEffect(g.minHz, g.maxHz, g.gov) {
                    if (!dirty) {
                        freqs.indexOf(g.minHz).takeIf { it >= 0 }?.let { minIdx = it }
                        freqs.indexOf(g.maxHz).takeIf { it >= 0 }?.let { maxIdx = it }
                        if (g.gov.isNotEmpty()) selGov = g.gov
                    }
                }

                LiquidGlassCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Adreno 750 三通道调控", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text("${g.curHz / 1_000_000L} MHz", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = AmberGlow)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("GPU 最小频率: ${freqs.getOrElse(minIdx) { g.minHz } / 1_000_000L} MHz", fontSize = 11.sp, color = Color(0xFF94A3B8))
                    Slider(
                        value = minIdx.toFloat(),
                        onValueChange = {
                            dirty = true
                            minIdx = it.roundToInt().coerceIn(0, freqs.lastIndex)
                            if (minIdx > maxIdx) maxIdx = minIdx
                        },
                        valueRange = 0f..freqs.lastIndex.coerceAtLeast(1).toFloat(),
                        enabled = freqs.size > 1,
                        colors = SliderDefaults.colors(thumbColor = AmberGlow, activeTrackColor = AmberGlow)
                    )
                    Text("GPU 最大频率: ${freqs.getOrElse(maxIdx) { g.maxHz } / 1_000_000L} MHz", fontSize = 11.sp, color = Color(0xFF94A3B8))
                    Slider(
                        value = maxIdx.toFloat(),
                        onValueChange = {
                            dirty = true
                            maxIdx = it.roundToInt().coerceIn(0, freqs.lastIndex)
                            if (maxIdx < minIdx) minIdx = maxIdx
                        },
                        valueRange = 0f..freqs.lastIndex.coerceAtLeast(1).toFloat(),
                        enabled = freqs.size > 1,
                        colors = SliderDefaults.colors(thumbColor = AmberGlow, activeTrackColor = AmberGlow)
                    )
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            dirty = false
                            onApplyGpu(freqs.getOrElse(minIdx) { g.minHz }, freqs.getOrElse(maxIdx) { g.maxHz }, selGov)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = if (dirty) AmberGlow else CyanGlow)
                    ) {
                        Text(if (dirty) "应用 GPU *" else "应用 GPU", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun KernelScreen(
    snapshot: TelemetrySnapshot,
    onSetRateLimit: (Int) -> Unit,
    onSetUclamp: (Int) -> Unit,
    onSetIo: (Int) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    LazyColumn(
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LiquidGlassCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("UAG / WALT 响应延迟", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text("${snapshot.rateLimitUs} µs", fontSize = 12.sp, color = CyanGlow, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(500 to "500µs 极速", 1000 to "1000µs 均衡", 4000 to "4000µs 省电").forEach { (v, txt) ->
                        Button(
                            onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onSetRateLimit(v) },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.08f))
                        ) { Text(txt, fontSize = 11.sp) }
                    }
                }
            }
        }
        item {
            LiquidGlassCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("前台 Uclamp 算力保底", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text("${snapshot.uclampMinPct}%", fontSize = 12.sp, color = VioletGlow, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "0% 原厂", 20 to "20% 丝滑", 45 to "45% 游戏").forEach { (v, txt) ->
                        Button(
                            onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onSetUclamp(v) },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.08f))
                        ) { Text(txt, fontSize = 11.sp) }
                    }
                }
            }
        }
        item {
            LiquidGlassCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("UFS 闪存预读缓存", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text("${snapshot.ioReadAheadKb} KB", fontSize = 12.sp, color = MintGlow, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(128 to "128 KB", 512 to "512 KB", 1024 to "1024 KB").forEach { (v, txt) ->
                        Button(
                            onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onSetIo(v) },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.08f))
                        ) { Text(txt, fontSize = 11.sp) }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GuardScreen(
    snapshot: TelemetrySnapshot,
    logText: String,
    onRefreshLogs: () -> Unit,
    onToggleSafeMode: () -> Unit,
    onRestoreStock: () -> Unit,
    onCopyDiag: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LiquidGlassCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("ColorOS 守护进程哨兵", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text("${snapshot.daemons.size} 个活跃", fontSize = 11.sp, color = AmberGlow)
                }
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    snapshot.daemons.forEach { d ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(AmberGlow.copy(alpha = 0.14f))
                                .border(1.dp, AmberGlow.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(d, fontSize = 11.sp, color = Color(0xFFFDE68A))
                        }
                    }
                }
            }
        }
        item {
            LiquidGlassCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("安全兜底与黑盒日志", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    TextButton(onClick = onRefreshLogs) { Text("刷新日志", fontSize = 12.sp) }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onRestoreStock,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = RoseGlow.copy(alpha = 0.22f))
                    ) { Text("恢复出厂默认", color = Color(0xFFFECACA), fontSize = 12.sp) }
                    Button(
                        onClick = onToggleSafeMode,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = AmberGlow.copy(alpha = 0.22f))
                    ) { Text(if (snapshot.safeMode) "关闭安全模式" else "开启安全模式", color = Color(0xFFFDE68A), fontSize = 12.sp) }
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = onCopyDiag,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.08f))
                ) { Text("复制完整诊断报告", fontSize = 12.sp) }
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black.copy(alpha = 0.45f))
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                        .padding(10.dp)
                ) {
                    Text(logText, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace, color = Color(0xFFCBD5E1))
                }
            }
        }
    }
}

@Composable
private fun FloatingLiquidDock(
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
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFF0C1424).copy(alpha = 0.78f))
            .border(
                1.dp,
                Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.07f))),
                RoundedCornerShape(24.dp)
            )
            .padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        items.forEach { (idx, label, icon) ->
            val active = idx == selectedTab
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            val scale by animateFloatAsState(
                targetValue = if (pressed) 0.93f else 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 500f),
                label = "dock$idx"
            )
            val bgCol by animateColorAsState(
                targetValue = if (active) CyanGlow.copy(alpha = 0.22f) else Color.Transparent,
                label = "dockBg$idx"
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .scale(scale)
                    .clip(RoundedCornerShape(18.dp))
                    .background(bgCol)
                    .border(1.dp, if (active) CyanGlow.copy(alpha = 0.45f) else Color.Transparent, RoundedCornerShape(18.dp))
                    .clickable(interactionSource = interaction, indication = null) { onSelect(idx) }
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(icon, contentDescription = label, tint = if (active) Color.White else Color(0xFF94A3B8), modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = if (active) Color.White else Color(0xFF94A3B8))
            }
        }
    }
}
