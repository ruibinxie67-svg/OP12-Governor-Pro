package com.op12.governor

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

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
                    background = BgObsidian,
                    surface = Color(0xFF0E1729),
                    primary = CyanNeon,
                    onBackground = TextBright,
                    onSurface = TextBright,
                    onPrimary = Color.Black
                )
            ) {
                CompositionLocalProvider(LocalContentColor provides TextBright) {
                    OP12GovernorRoot()
                }
            }
        }
    }
}

@Composable
fun OP12GovernorRoot() {
    val ctx = LocalContext.current
    var showSplash by remember { mutableStateOf(true) }
    var showOnboarding by remember { mutableStateOf(!AccountManager.isOnboarded(ctx)) }

    LaunchedEffect(Unit) {
        delay(850)
        showSplash = false
    }

    AnimatedContent(
        targetState = when {
            showSplash -> 0
            showOnboarding -> 1
            else -> 2
        },
        transitionSpec = { fadeIn(tween(360)) togetherWith fadeOut(tween(260)) },
        label = "rootStage"
    ) { stage ->
        when (stage) {
            0 -> SplashStage()
            1 -> OnboardingOverlay {
                AccountManager.setOnboarded(ctx, true)
                showOnboarding = false
            }
            else -> MainCockpitApp(onReplayOnboarding = { showOnboarding = true })
        }
    }
}

@Composable
private fun SplashStage() {
    var boom by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { boom = true }
    val scale by animateFloatAsState(
        targetValue = if (boom) 1f else 0.72f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 260f),
        label = "splashScale"
    )
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        AuroraLiquidBackground()
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.scale(scale)) {
            Box(
                modifier = Modifier
                    .size(86.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(CyanNeon.copy(alpha = 0.35f), VioletNeon.copy(alpha = 0.35f))))
                    .border(1.5.dp, CyanNeon.copy(alpha = 0.75f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Bolt, contentDescription = null, tint = TextBright, modifier = Modifier.size(44.dp))
            }
            Spacer(Modifier.height(18.dp))
            Text("OP12 Governor Pro", fontSize = 24.sp, fontWeight = FontWeight.Black, color = TextBright)
            Spacer(Modifier.height(6.dp))
            Text("Flagship Native Telemetry · v3.1", fontSize = 12.5.sp, color = CyanNeon)
        }
    }
}

@Composable
private fun MainCockpitApp(onReplayOnboarding: () -> Unit) {
    val ctx = LocalContext.current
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

    var user by remember { mutableStateOf(AccountManager.currentUser(ctx)) }
    var cloudStatus by remember { mutableStateOf(CloudStatus(checking = true)) }

    val history = remember { mutableStateMapOf<String, List<Float>>() }
    val hiddenClusters = remember { mutableStateMapOf<String, Boolean>() }

    fun toast(msg: String) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(msg)
        }
    }

    fun recordTune() {
        AccountManager.incrementTuneCount(ctx)?.let { user = it }
    }

    LaunchedEffect(Unit) {
        launch { cloudStatus = CloudChecker.fetchRepoStatus() }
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

    Box(modifier = Modifier.fillMaxSize()) {
        AuroraLiquidBackground()

        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            TopBrandBar(snapshot, user) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                selectedTab = 4
            }

            AnimatedContent(
                targetState = selectedTab,
                modifier = Modifier.weight(1f),
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
                label = "tabSwitch"
            ) { tab ->
                when (tab) {
                    0 -> CockpitScreen(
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
                                    recordTune()
                                    snapshot = RootEngine.pollTelemetry()
                                }
                            } else {
                                scope.launch {
                                    toast(RootEngine.applyPreset(mode))
                                    recordTune()
                                    snapshot = RootEngine.pollTelemetry()
                                }
                            }
                        },
                        onApplyCluster = { policy, minF, maxF, gov ->
                            scope.launch {
                                toast(RootEngine.applyCpuCluster(policy, minF, maxF, gov))
                                recordTune()
                                snapshot = RootEngine.pollTelemetry()
                            }
                        },
                        onApplyGpu = { minHz, maxHz, gov ->
                            scope.launch {
                                toast(RootEngine.applyGpu(minHz, maxHz, gov))
                                recordTune()
                                snapshot = RootEngine.pollTelemetry()
                            }
                        }
                    )
                    2 -> KernelScreen(
                        snapshot = snapshot,
                        onSetRateLimit = { us ->
                            scope.launch {
                                toast(RootEngine.setRateLimitUs(us))
                                recordTune()
                                snapshot = RootEngine.pollTelemetry()
                            }
                        },
                        onSetUclamp = { pct ->
                            scope.launch {
                                toast(RootEngine.setUclampMin(pct))
                                recordTune()
                                snapshot = RootEngine.pollTelemetry()
                            }
                        },
                        onSetIo = { kb ->
                            scope.launch {
                                toast(RootEngine.setIoReadAhead(kb))
                                recordTune()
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
                                appendLine("=== OP12 GOVERNOR PRO v3.1 DIAG ===")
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
                    4 -> AccountScreen(
                        user = user,
                        snapshot = snapshot,
                        cloudStatus = cloudStatus,
                        onLogin = { u, p ->
                            AccountManager.login(ctx, u, p).fold(
                                onSuccess = {
                                    user = it
                                    toast("欢迎回来，${it.nickname}")
                                },
                                onFailure = { toast(it.message ?: "登录失败") }
                            )
                        },
                        onRegister = { u, p, nick ->
                            AccountManager.register(ctx, u, p, nick).fold(
                                onSuccess = {
                                    user = it
                                    toast("注册成功，已自动登录")
                                },
                                onFailure = { toast(it.message ?: "注册失败") }
                            )
                        },
                        onLogout = {
                            AccountManager.logout(ctx)
                            user = null
                            toast("已退出登录")
                        },
                        onRefreshCloud = {
                            scope.launch {
                                cloudStatus = cloudStatus.copy(checking = true)
                                cloudStatus = CloudChecker.fetchRepoStatus()
                            }
                        },
                        onReplayOnboarding = onReplayOnboarding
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
                .padding(horizontal = 12.dp, vertical = 10.dp)
        )

        confirmAction?.let { (desc, action) ->
            AlertDialog(
                onDismissRequest = { confirmAction = null },
                containerColor = Color(0xFF101827),
                title = { Text("安全确认", fontWeight = FontWeight.Bold, color = TextBright) },
                text = { Text(desc, color = TextSub) },
                confirmButton = {
                    Button(
                        onClick = {
                            confirmAction = null
                            scope.launch { action() }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = RoseNeon, contentColor = Color.Black)
                    ) { Text("确认执行", fontWeight = FontWeight.Bold) }
                },
                dismissButton = {
                    TextButton(
                        onClick = { confirmAction = null },
                        colors = ButtonDefaults.textButtonColors(contentColor = TextSub)
                    ) { Text("取消") }
                }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CockpitScreen(
    snapshot: TelemetrySnapshot,
    history: Map<String, List<Float>>,
    hiddenClusters: Map<String, Boolean>,
    paused: Boolean,
    pollIntervalMs: Int,
    onToggleRate: () -> Unit,
    onToggleClusterLegend: (String) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { HeroCockpitCard(snapshot) }

        item {
            GlassCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("多簇实时频谱示波器", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextBright)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.10f))
                            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(10.dp))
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
                            fontWeight = FontWeight.SemiBold,
                            color = TextBright
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                SpectrumWaveCanvas(snapshot.clusters, history, hiddenClusters)
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    snapshot.clusters.forEachIndexed { idx, c ->
                        val col = ClusterPalette[idx % ClusterPalette.size]
                        val off = hiddenClusters[c.name] == true
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = if (off) 0.03f else 0.09f))
                                .border(1.dp, Color.White.copy(alpha = if (off) 0.08f else 0.22f), CircleShape)
                                .clickable { onToggleClusterLegend(c.name) }
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.size(8.dp).clip(RoundedCornerShape(3.dp)).background(col.copy(alpha = if (off) 0.3f else 1f)))
                            Spacer(Modifier.width(5.dp))
                            Text(c.label, fontSize = 11.sp, color = if (off) TextDim else TextBright)
                        }
                    }
                }
            }
        }

        item { WaferTopologyCard(snapshot) }

        item {
            GlassCard {
                Text("各簇实时主频与调度器", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextBright)
                Spacer(Modifier.height(10.dp))
                snapshot.clusters.forEachIndexed { idx, c ->
                    val col = ClusterPalette[idx % ClusterPalette.size]
                    val ratio = if (c.hwMaxKhz > 0) (c.curKhz.toFloat() / c.hwMaxKhz.toFloat()).coerceIn(0f, 1f) else 0f
                    val animFrac by animateFloatAsState(
                        targetValue = ratio,
                        animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f),
                        label = c.name
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${c.label} (${c.name})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextSub)
                        Text(String.format("%.2f GHz · %s", c.curKhz / 1_000_000f, c.gov), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = col)
                    }
                    Spacer(Modifier.height(5.dp))
                    Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.10f))) {
                        Box(Modifier.fillMaxWidth(animFrac).height(6.dp).clip(CircleShape).background(col))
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
    val expandedState = remember { mutableStateMapOf<String, Boolean>() }

    LazyColumn(
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard {
                Text("智能场景预设", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextBright)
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
                            val accent = listOf(MintNeon, CyanNeon, VioletNeon, AmberNeon)[row * 2 + col]
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White.copy(alpha = 0.06f))
                                    .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onApplyPreset(id)
                                    }
                                    .padding(12.dp)
                            ) {
                                Text(name, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = TextBright)
                                Spacer(Modifier.height(3.dp))
                                Text(desc, fontSize = 10.5.sp, color = TextDim)
                            }
                        }
                    }
                    if (row == 0) Spacer(Modifier.height(8.dp))
                }
            }
        }

        items(snapshot.clusters.size, key = { snapshot.clusters[it].name }) { idx ->
            val c = snapshot.clusters[idx]
            val col = ClusterPalette[idx % ClusterPalette.size]
            val freqs = c.availFreqsKhz
            if (freqs.isEmpty()) return@items

            val expanded = expandedState[c.name] ?: (idx == 0)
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

            GlassCard(glowAccent = if (dirty) AmberNeon else null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            expandedState[c.name] = !expanded
                        },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("${c.label} · 核心 ${c.cpus.joinToString(" ")}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextBright)
                        Text("${c.minKhz / 1000}-${c.maxKhz / 1000} MHz · ${c.gov}", fontSize = 11.sp, color = TextDim)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${c.curKhz / 1000} MHz", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = col)
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = TextSub
                        )
                    }
                }

                AnimatedVisibility(visible = expanded) {
                    Column {
                        Spacer(Modifier.height(10.dp))
                        Text("最小频率下限: ${freqs.getOrElse(minIdx) { c.minKhz } / 1000} MHz", fontSize = 11.5.sp, color = TextSub)
                        Slider(
                            value = minIdx.toFloat(),
                            onValueChange = {
                                dirty = true
                                minIdx = it.roundToInt().coerceIn(0, freqs.lastIndex)
                                if (minIdx > maxIdx) maxIdx = minIdx
                            },
                            valueRange = 0f..freqs.lastIndex.coerceAtLeast(1).toFloat(),
                            enabled = freqs.size > 1,
                            colors = SliderDefaults.colors(thumbColor = col, activeTrackColor = col, inactiveTrackColor = Color.White.copy(alpha = 0.16f))
                        )

                        Text("最大频率上限: ${freqs.getOrElse(maxIdx) { c.maxKhz } / 1000} MHz", fontSize = 11.5.sp, color = TextSub)
                        Slider(
                            value = maxIdx.toFloat(),
                            onValueChange = {
                                dirty = true
                                maxIdx = it.roundToInt().coerceIn(0, freqs.lastIndex)
                                if (maxIdx < minIdx) minIdx = maxIdx
                            },
                            valueRange = 0f..freqs.lastIndex.coerceAtLeast(1).toFloat(),
                            enabled = freqs.size > 1,
                            colors = SliderDefaults.colors(thumbColor = col, activeTrackColor = col, inactiveTrackColor = Color.White.copy(alpha = 0.16f))
                        )

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            c.availGovs.forEach { g ->
                                val active = g == selGov
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (active) col.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.06f))
                                        .border(1.dp, if (active) col else Color.White.copy(alpha = 0.18f), CircleShape)
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            dirty = true
                                            selGov = g
                                        }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(g, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = if (active) TextBright else TextSub)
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
                                colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.12f), contentColor = TextBright)
                            ) { Text("对齐上限锁定", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }

                            Button(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    val fMin = freqs.getOrElse(minIdx) { c.minKhz }
                                    val fMax = freqs.getOrElse(maxIdx) { c.maxKhz }
                                    dirty = false
                                    onApplyCluster(c.name, fMin, fMax, selGov)
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = if (dirty) AmberNeon else CyanNeon, contentColor = Color.Black)
                            ) {
                                Text(if (dirty) "应用本簇 *" else "应用本簇", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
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

                GlassCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Adreno 750 三通道调控", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextBright)
                        Text("${g.curHz / 1_000_000L} MHz", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = AmberNeon)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("GPU 最小频率: ${freqs.getOrElse(minIdx) { g.minHz } / 1_000_000L} MHz", fontSize = 11.5.sp, color = TextSub)
                    Slider(
                        value = minIdx.toFloat(),
                        onValueChange = {
                            dirty = true
                            minIdx = it.roundToInt().coerceIn(0, freqs.lastIndex)
                            if (minIdx > maxIdx) maxIdx = minIdx
                        },
                        valueRange = 0f..freqs.lastIndex.coerceAtLeast(1).toFloat(),
                        enabled = freqs.size > 1,
                        colors = SliderDefaults.colors(thumbColor = AmberNeon, activeTrackColor = AmberNeon, inactiveTrackColor = Color.White.copy(alpha = 0.16f))
                    )
                    Text("GPU 最大频率: ${freqs.getOrElse(maxIdx) { g.maxHz } / 1_000_000L} MHz", fontSize = 11.5.sp, color = TextSub)
                    Slider(
                        value = maxIdx.toFloat(),
                        onValueChange = {
                            dirty = true
                            maxIdx = it.roundToInt().coerceIn(0, freqs.lastIndex)
                            if (maxIdx < minIdx) minIdx = maxIdx
                        },
                        valueRange = 0f..freqs.lastIndex.coerceAtLeast(1).toFloat(),
                        enabled = freqs.size > 1,
                        colors = SliderDefaults.colors(thumbColor = AmberNeon, activeTrackColor = AmberNeon, inactiveTrackColor = Color.White.copy(alpha = 0.16f))
                    )
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            dirty = false
                            onApplyGpu(freqs.getOrElse(minIdx) { g.minHz }, freqs.getOrElse(maxIdx) { g.maxHz }, selGov)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = if (dirty) AmberNeon else CyanNeon, contentColor = Color.Black)
                    ) {
                        Text(if (dirty) "应用 GPU *" else "应用 GPU", fontWeight = FontWeight.Bold)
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
            GlassCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("UAG / WALT 响应延迟", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextBright)
                    Text("${snapshot.rateLimitUs} µs", fontSize = 13.sp, color = CyanNeon, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(500 to "500µs 极速", 1000 to "1000µs 均衡", 4000 to "4000µs 省电").forEach { (v, txt) ->
                        val active = snapshot.rateLimitUs == v.toString()
                        Button(
                            onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onSetRateLimit(v) },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (active) CyanNeon.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.10f),
                                contentColor = TextBright
                            )
                        ) { Text(txt, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }
            }
        }
        item {
            GlassCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("前台 Uclamp 算力保底", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextBright)
                    Text("${snapshot.uclampMinPct}%", fontSize = 13.sp, color = VioletNeon, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "0% 原厂", 20 to "20% 丝滑", 45 to "45% 游戏").forEach { (v, txt) ->
                        val active = snapshot.uclampMinPct.startsWith(v.toString())
                        Button(
                            onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onSetUclamp(v) },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (active) VioletNeon.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.10f),
                                contentColor = TextBright
                            )
                        ) { Text(txt, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }
            }
        }
        item {
            GlassCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("UFS 闪存预读缓存", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextBright)
                    Text("${snapshot.ioReadAheadKb} KB", fontSize = 13.sp, color = MintNeon, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(128 to "128 KB", 512 to "512 KB", 1024 to "1024 KB").forEach { (v, txt) ->
                        val active = snapshot.ioReadAheadKb == v.toString()
                        Button(
                            onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onSetIo(v) },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (active) MintNeon.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.10f),
                                contentColor = TextBright
                            )
                        ) { Text(txt, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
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
            GlassCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("ColorOS 守护进程哨兵", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextBright)
                    Text("${snapshot.daemons.size} 个活跃", fontSize = 11.sp, color = AmberNeon, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    snapshot.daemons.forEach { d ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(AmberNeon.copy(alpha = 0.16f))
                                .border(1.dp, AmberNeon.copy(alpha = 0.40f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 9.dp, vertical = 5.dp)
                        ) {
                            Text(d, fontSize = 11.sp, color = Color(0xFFFDE68A), fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
        item {
            GlassCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("安全兜底与黑盒日志", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextBright)
                    TextButton(
                        onClick = onRefreshLogs,
                        colors = ButtonDefaults.textButtonColors(contentColor = CyanNeon)
                    ) { Text("刷新日志", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onRestoreStock,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = RoseNeon.copy(alpha = 0.26f), contentColor = Color(0xFFFECACA))
                    ) { Text("恢复出厂默认", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    Button(
                        onClick = onToggleSafeMode,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = AmberNeon.copy(alpha = 0.26f), contentColor = Color(0xFFFDE68A))
                    ) { Text(if (snapshot.safeMode) "关闭安全模式" else "开启安全模式", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = onCopyDiag,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.12f), contentColor = TextBright)
                ) { Text("复制完整诊断报告", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                        .padding(10.dp)
                ) {
                    Text(logText, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace, color = TextSub)
                }
            }
        }
    }
}

@Composable
private fun AccountScreen(
    user: UserProfile?,
    snapshot: TelemetrySnapshot,
    cloudStatus: CloudStatus,
    onLogin: (String, String) -> Unit,
    onRegister: (String, String, String) -> Unit,
    onLogout: () -> Unit,
    onRefreshCloud: () -> Unit,
    onReplayOnboarding: () -> Unit
) {
    var isRegisterMode by remember { mutableStateOf(true) }
    var username by remember { mutableStateOf("") }
    var nickname by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = TextBright,
        unfocusedTextColor = TextBright,
        focusedBorderColor = CyanNeon,
        unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
        focusedLabelColor = CyanNeon,
        unfocusedLabelColor = TextDim,
        cursorColor = CyanNeon
    )

    LazyColumn(
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(glowAccent = CyanNeon.copy(alpha = 0.4f)) {
                if (user == null) {
                    Text(
                        if (isRegisterMode) "注册极客档案" else "登录极客档案",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black,
                        color = TextBright
                    )
                    Spacer(Modifier.height(4.dp))
                    Text("本地 SHA-256 加盐加密存储 · 永久记录调校次数与设备配置", fontSize = 11.sp, color = TextDim)
                    Spacer(Modifier.height(12.dp))

                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("账号（至少 3 位字符）") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (isRegisterMode) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = nickname,
                            onValueChange = { nickname = it },
                            label = { Text("展示昵称（可选）") },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("密码（至少 6 位）") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            if (isRegisterMode) onRegister(username, password, nickname)
                            else onLogin(username, password)
                        },
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CyanNeon, contentColor = Color.Black)
                    ) {
                        Text(if (isRegisterMode) "立即注册并登录" else "立即登录", fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(6.dp))
                    TextButton(
                        onClick = { isRegisterMode = !isRegisterMode },
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                        colors = ButtonDefaults.textButtonColors(contentColor = CyanNeon)
                    ) {
                        Text(if (isRegisterMode) "已有账号？点此登录" else "没有账号？点此注册")
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(CyanNeon, VioletNeon))),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(user.nickname.take(1).uppercase(), fontSize = 20.sp, fontWeight = FontWeight.Black, color = Color.Black)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(user.nickname, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = TextBright)
                                Text("@${user.username} · 绑定设备 ${snapshot.model}", fontSize = 11.5.sp, color = TextDim)
                            }
                        }
                        TextButton(
                            onClick = onLogout,
                            colors = ButtonDefaults.textButtonColors(contentColor = RoseNeon)
                        ) {
                            Icon(Icons.Rounded.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("退出", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.06f))
                                .padding(10.dp)
                        ) {
                            Text("累计调校次数", fontSize = 10.5.sp, color = TextDim)
                            Text("${user.tuneCount} 次", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = CyanNeon)
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.06f))
                                .padding(10.dp)
                        ) {
                            Text("当前架构", fontSize = 10.5.sp, color = TextDim)
                            Text("SM8650", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = MintNeon)
                        }
                    }
                }
            }
        }

        item {
            GlassCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = MintNeon, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("GitHub 真实联网版本检测", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextBright)
                    }
                    TextButton(
                        onClick = onRefreshCloud,
                        colors = ButtonDefaults.textButtonColors(contentColor = CyanNeon)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("刷新", fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(6.dp))
                when {
                    cloudStatus.checking -> Text("正在连接 api.github.com 检测仓库最新提交...", fontSize = 12.sp, color = TextSub)
                    cloudStatus.online -> {
                        Text("联网状态: 在线直连 GitHub 仓库", fontSize = 12.sp, color = MintNeon, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text("最新提交: ${cloudStatus.latestCommitSha} (${cloudStatus.latestTime})", fontSize = 12.sp, color = TextBright)
                        Text(cloudStatus.latestCommitMsg, fontSize = 11.5.sp, color = TextDim, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    else -> Text("联网检测失败: ${cloudStatus.error}", fontSize = 12.sp, color = RoseNeon)
                }
            }
        }

        item {
            GlassCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("新手引导与视觉演示", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextBright)
                        Text("重新体验 3 步开屏引导动画", fontSize = 11.sp, color = TextDim)
                    }
                    Button(
                        onClick = onReplayOnboarding,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.12f), contentColor = TextBright)
                    ) { Text("重看引导", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                }
            }
        }
    }
}
