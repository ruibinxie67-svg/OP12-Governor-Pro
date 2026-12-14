package com.op12.governor

import android.graphics.Color as AndroidColor
import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.alpha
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
import androidx.compose.ui.text.style.TextAlign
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
    val scope = rememberCoroutineScope()
    var showSplash by remember { mutableStateOf(true) }
    var showOnboarding by remember { mutableStateOf(!LicenseGuard.isOnboarded(ctx)) }
    var licensed by remember { mutableStateOf(LicenseGuard.isLicensed(ctx)) }
    var cloudStatus by remember { mutableStateOf(CloudStatus(checking = true)) }

    LaunchedEffect(Unit) {
        launch { cloudStatus = CloudChecker.fetchRepoStatus() }
        delay(850)
        showSplash = false
    }

    val gateReady = !LicenseGuard.isDebuggerAttached() && cloudStatus.online && licensed

    AnimatedContent(
        targetState = when {
            showSplash -> 0
            showOnboarding -> 1
            !gateReady -> 2
            else -> 3
        },
        transitionSpec = { fadeIn(tween(340)) togetherWith fadeOut(tween(240)) },
        label = "rootStage"
    ) { stage ->
        when (stage) {
            0 -> SplashStage()
            1 -> OnboardingOverlay {
                LicenseGuard.setOnboarded(ctx, true)
                showOnboarding = false
            }
            2 -> SecurityAndNetGateScreen(
                cloudStatus = cloudStatus,
                licensed = licensed,
                onRetryNet = {
                    scope.launch {
                        cloudStatus = CloudStatus(checking = true)
                        cloudStatus = CloudChecker.fetchRepoStatus()
                    }
                },
                onActivated = { licensed = true }
            )
            else -> MainCockpitApp(
                cloudStatus = cloudStatus,
                onReplayOnboarding = { showOnboarding = true },
                onRevokeLicense = {
                    LicenseGuard.revokeLicense(ctx)
                    licensed = false
                }
            )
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
            Text("ECDSA Hardware Guard · v3.2", fontSize = 12.5.sp, color = CyanNeon)
        }
    }
}

@Composable
private fun SecurityAndNetGateScreen(
    cloudStatus: CloudStatus,
    licensed: Boolean,
    onRetryNet: () -> Unit,
    onActivated: () -> Unit
) {
    val ctx = LocalContext.current
    val activity = ctx as? Activity
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val machineCode = remember { LicenseGuard.getMachineCode(ctx) }
    var licenseInput by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf("") }
    val debugger = LicenseGuard.isDebuggerAttached()

    var secondsLeft by remember { mutableIntStateOf(10) }
    val pulseScale = remember { Animatable(0.3f) }
    val pulseAlpha = remember { Animatable(0f) }

    val countdownActive = !debugger && cloudStatus.online && !licensed

    LaunchedEffect(countdownActive) {
        if (countdownActive) {
            secondsLeft = 10
            while (secondsLeft > 0) {
                delay(1000L)
                secondsLeft -= 1
                if (secondsLeft in 1..3) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                }
            }
            delay(280L)
            activity?.finishAffinity()
        }
    }

    LaunchedEffect(secondsLeft, countdownActive) {
        if (countdownActive && secondsLeft in 1..3) {
            pulseScale.snapTo(0.28f)
            pulseAlpha.snapTo(0.92f)
            launch {
                pulseScale.animateTo(2.75f, animationSpec = tween(880, easing = FastOutSlowInEasing))
            }
            launch {
                pulseAlpha.animateTo(0.04f, animationSpec = tween(880, easing = FastOutSlowInEasing))
            }
        }
    }

    val barProgress by animateFloatAsState(
        targetValue = (secondsLeft / 10f).coerceIn(0f, 1f),
        animationSpec = tween(900, easing = FastOutSlowInEasing),
        label = "cdBar"
    )
    val cdColor = when {
        secondsLeft <= 3 -> RoseNeon
        secondsLeft <= 6 -> AmberNeon
        else -> CyanNeon
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AuroraLiquidBackground()

        // Fullscreen 3-2-1 Shockwave Expanding Countdown Overlay
        if (countdownActive && secondsLeft in 1..3) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(RoseNeon.copy(alpha = pulseAlpha.value * 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "$secondsLeft",
                    fontSize = 180.sp,
                    fontWeight = FontWeight.Black,
                    color = RoseNeon,
                    modifier = Modifier
                        .scale(pulseScale.value)
                        .alpha(pulseAlpha.value)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            GlassCard(glowAccent = if (countdownActive) cdColor else if (cloudStatus.online) CyanNeon else RoseNeon) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background((if (countdownActive) cdColor else if (cloudStatus.online) CyanNeon else RoseNeon).copy(alpha = 0.2f))
                                .border(1.dp, (if (countdownActive) cdColor else if (cloudStatus.online) CyanNeon else RoseNeon).copy(alpha = 0.55f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (debugger || !cloudStatus.online) Icons.Rounded.CloudOff else Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = TextBright
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("安全准入与卡密授权", fontSize = 16.5.sp, fontWeight = FontWeight.Black, color = TextBright)
                            Text("ECDSA-P256 验签 · 强制联网校验", fontSize = 11.sp, color = TextDim)
                        }
                    }
                    if (countdownActive) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(cdColor.copy(alpha = 0.20f))
                                .border(1.dp, cdColor.copy(alpha = 0.65f), CircleShape)
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text("${secondsLeft}s 自动关闭", fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, color = cdColor)
                        }
                    }
                }

                if (countdownActive) {
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { barProgress },
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                        color = cdColor,
                        trackColor = Color.White.copy(alpha = 0.12f)
                    )
                }

                Spacer(Modifier.height(14.dp))

                if (debugger) {
                    Text(
                        "检测到调试器挂载，已阻断进入以保护核心调频逻辑。",
                        fontSize = 13.sp,
                        color = RoseNeon,
                        fontWeight = FontWeight.Bold
                    )
                } else if (cloudStatus.checking) {
                    Text("正在校验实时网络连通性，请稍候...", fontSize = 13.sp, color = CyanNeon)
                } else if (!cloudStatus.online) {
                    Text("未检测到可用网络连接", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = RoseNeon)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "本软件已开启无网络禁止进入保护（${cloudStatus.error}）。请开启 Wi-Fi 或移动数据后重试。",
                        fontSize = 12.sp,
                        color = TextSub
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onRetryNet()
                        },
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CyanNeon, contentColor = Color.Black)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("重新检测网络", fontWeight = FontWeight.Bold)
                    }
                } else if (!licensed) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = MintNeon, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("网络校验通过 · 请在 10 秒内输入注册码", fontSize = 12.sp, color = MintNeon, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.Black.copy(alpha = 0.45f))
                            .border(1.dp, CyanNeon.copy(alpha = 0.30f), RoundedCornerShape(14.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                clipboard.setText(AnnotatedString(machineCode))
                                errorMsg = "本机机器码已复制"
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("本机机器码（通用卡密可不填此项）", fontSize = 10.sp, color = TextDim)
                            Text(machineCode, fontSize = 13.5.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, color = CyanNeon)
                        }
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "复制", tint = TextSub, modifier = Modifier.size(17.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = licenseInput,
                        onValueChange = { licenseInput = it; errorMsg = "" },
                        label = { Text("粘贴 V1 卡密或签名注册码") },
                        singleLine = false,
                        maxLines = 3,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextBright,
                            unfocusedTextColor = TextBright,
                            focusedBorderColor = cdColor,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
                            focusedLabelColor = cdColor,
                            unfocusedLabelColor = TextDim,
                            cursorColor = cdColor
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (errorMsg.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            errorMsg,
                            fontSize = 12.sp,
                            color = if (errorMsg.contains("复制")) MintNeon else RoseNeon,
                            textAlign = TextAlign.Start
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            LicenseGuard.activateWithCode(ctx, licenseInput).fold(
                                onSuccess = { onActivated() },
                                onFailure = { errorMsg = it.message ?: "验签失败" }
                            )
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = cdColor, contentColor = Color.Black)
                    ) {
                        Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("验签解锁进入驾驶舱", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun MainCockpitApp(
    cloudStatus: CloudStatus,
    onReplayOnboarding: () -> Unit,
    onRevokeLicense: () -> Unit
) {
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

    Box(modifier = Modifier.fillMaxSize()) {
        AuroraLiquidBackground()

        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            TopBrandBar(snapshot)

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
                        machineCode = LicenseGuard.getMachineCode(ctx),
                        cloudStatus = cloudStatus,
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
                                appendLine("=== OP12 GOVERNOR PRO v3.2 DIAG ===")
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
                        },
                        onReplayOnboarding = onReplayOnboarding,
                        onRevokeLicense = onRevokeLicense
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
    machineCode: String,
    cloudStatus: CloudStatus,
    logText: String,
    onRefreshLogs: () -> Unit,
    onToggleSafeMode: () -> Unit,
    onRestoreStock: () -> Unit,
    onCopyDiag: () -> Unit,
    onReplayOnboarding: () -> Unit,
    onRevokeLicense: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(glowAccent = MintNeon.copy(alpha = 0.4f)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = MintNeon, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("ECDSA 一机一码授权状态", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextBright)
                    }
                    Text("已激活", fontSize = 11.5.sp, color = MintNeon, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(6.dp))
                Text("机器码: $machineCode", fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = CyanNeon)
                Text("云端版本校验: ${cloudStatus.latestCommitSha} (${cloudStatus.latestTime})", fontSize = 11.sp, color = TextDim)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onReplayOnboarding,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.12f), contentColor = TextBright)
                    ) { Text("重看引导", fontSize = 12.sp) }
                    Button(
                        onClick = onRevokeLicense,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = RoseNeon.copy(alpha = 0.22f), contentColor = Color(0xFFFECACA))
                    ) { Text("锁定授权", fontSize = 12.sp) }
                }
            }
        }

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
