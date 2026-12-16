package com.op12.governor

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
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
    var cloudStatus by remember { mutableStateOf(CloudStatus(checking = true)) }
    var licenseInfo by remember { mutableStateOf(LicenseInfo()) }
    var threatMsg by remember { mutableStateOf(SecurityShield.detectThreat(ctx)) }
    var expiredNotice by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        launch {
            val status = CloudChecker.syncPolicyAndTime(ctx)
            cloudStatus = status
            if (status.online) {
                licenseInfo = LicenseGuard.inspectSavedLicense(ctx, status)
            }
            while (true) {
                val bmPoll = ctx.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
                val pctPoll = runCatching {
                    bmPoll?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 100
                }.getOrDefault(100)
                val waitMs = DualTrackPollScheduler.nextDelayMs(ctx, pctPoll)
                delay(waitMs)
                val next = CloudChecker.syncPolicyAndTime(ctx)
                if (next.online) {
                    cloudStatus = next
                    val checked = LicenseGuard.inspectSavedLicense(ctx, next)
                    if (checked.valid != licenseInfo.valid ||
                        checked.error != licenseInfo.error ||
                        checked.expSec != licenseInfo.expSec
                    ) {
                        expiredNotice = if (checked.valid) "" else checked.error
                        licenseInfo = checked
                    }
                }
            }
        }
        delay(850)
        showSplash = false
    }

    val gateReady = threatMsg == null &&
        cloudStatus.online &&
        !cloudStatus.policy.maintenanceMode &&
        !cloudStatus.forceUpdateRequiredFor(LicenseGuard.getMachineCode(ctx)) &&
        licenseInfo.valid &&
        !licenseInfo.isExpiredAt(
            cloudStatus.currentNetTimeSec(),
            cloudStatus.policy,
            LicenseGuard.getMachineCode(ctx)
        )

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
                licenseInfo = licenseInfo,
                threatMsg = threatMsg,
                initialNotice = expiredNotice,
                onRetryNet = {
                    scope.launch {
                        threatMsg = SecurityShield.detectThreat(ctx)
                        cloudStatus = CloudStatus(checking = true)
                        DualTrackPollScheduler.boostControlTrack(20_000L)
                        val next = CloudChecker.syncPolicyAndTime(ctx)
                        if (next.online) {
                            LocalVaultDao.saveCloudPolicyCache(
                                ctx,
                                "latest",
                                null,
                                next.policy.latestVersionName
                            )
                        }
                        cloudStatus = next
                        if (next.online) {
                            licenseInfo = LicenseGuard.inspectSavedLicense(ctx, next)
                        }
                    }
                },
                onActivated = { info ->
                    expiredNotice = ""
                    licenseInfo = info
                }
            )
            else -> MainCockpitApp(
                cloudStatus = cloudStatus,
                licenseInfo = licenseInfo,
                onRefreshCloud = {
                    scope.launch {
                        val next = CloudChecker.syncPolicyAndTime(ctx)
                        cloudStatus = next
                        if (next.online) {
                            val checked = LicenseGuard.inspectSavedLicense(ctx, next)
                            licenseInfo = checked
                            if (!checked.valid) {
                                expiredNotice = checked.error
                            }
                        }
                    }
                },
                onReplayOnboarding = { showOnboarding = true },
                onLicenseInvalidated = { msg ->
                    LicenseGuard.revokeLicense(ctx)
                    licenseInfo = LicenseInfo(valid = false, error = msg)
                    expiredNotice = msg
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
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.scale(scale)
        ) {
            Box(
                modifier = Modifier
                    .size(86.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(
                                CyanNeon.copy(alpha = 0.35f),
                                VioletNeon.copy(alpha = 0.35f)
                            )
                        )
                    )
                    .border(1.5.dp, CyanNeon.copy(alpha = 0.75f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Op12VectorArt.BrandLogoMark(
                    palette = Op12Tokens.DarkPalette,
                    modifier = Modifier.size(52.dp)
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(
                "OP12 Governor Pro",
                fontSize = 24.sp,
                fontWeight = FontWeight.Black,
                color = TextBright
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Cloud Guard · v${BuildConfig.VERSION_NAME}",
                fontSize = 12.5.sp,
                color = CyanNeon
            )
        }
    }
}

@Composable
private fun SecurityAndNetGateScreen(
    cloudStatus: CloudStatus,
    licenseInfo: LicenseInfo,
    threatMsg: String?,
    initialNotice: String,
    onRetryNet: () -> Unit,
    onActivated: (LicenseInfo) -> Unit
) {
    val ctx = LocalContext.current
    val activity = ctx as? Activity
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val machineCode = remember { LicenseGuard.getMachineCode(ctx) }
    var licenseInput by remember { mutableStateOf("") }
    var errorMsg by remember(initialNotice, licenseInfo.error) {
        mutableStateOf(
            when {
                initialNotice.isNotEmpty() -> initialNotice
                licenseInfo.error.isNotEmpty() && licenseInfo.error != "未激活" -> licenseInfo.error
                else -> ""
            }
        )
    }

    val inMaintenance = cloudStatus.online && cloudStatus.policy.maintenanceMode
    val needUpdate = cloudStatus.forceUpdateRequiredFor(machineCode)
    val countdownActive = threatMsg == null &&
        cloudStatus.online &&
        !inMaintenance &&
        !needUpdate &&
        !licenseInfo.valid
    var otaDownloading by remember { mutableStateOf(false) }
    var otaProgress by remember { mutableIntStateOf(0) }
    val otaScope = rememberCoroutineScope()

    var secondsLeft by remember { mutableIntStateOf(60) }
    val pulseScale = remember { Animatable(0.3f) }
    val pulseAlpha = remember { Animatable(0f) }

    LaunchedEffect(countdownActive) {
        if (countdownActive) {
            secondsLeft = 60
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
                pulseScale.animateTo(
                    2.75f,
                    animationSpec = tween(880, easing = FastOutSlowInEasing)
                )
            }
            launch {
                pulseAlpha.animateTo(
                    0.04f,
                    animationSpec = tween(880, easing = FastOutSlowInEasing)
                )
            }
        }
    }

    val barProgress by animateFloatAsState(
        targetValue = (secondsLeft / 60f).coerceIn(0f, 1f),
        animationSpec = tween(900, easing = FastOutSlowInEasing),
        label = "cdBar"
    )
    val cdColor = when {
        secondsLeft <= 5 -> RoseNeon
        secondsLeft <= 15 -> AmberNeon
        else -> CyanNeon
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AuroraLiquidBackground()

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
            GlassCard(
                glowAccent = if (countdownActive) cdColor
                else if (cloudStatus.online && !needUpdate) CyanNeon
                else RoseNeon
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(
                                    (if (countdownActive) cdColor
                                    else if (cloudStatus.online && !needUpdate) CyanNeon
                                    else RoseNeon).copy(alpha = 0.2f)
                                )
                                .border(
                                    1.dp,
                                    (if (countdownActive) cdColor
                                    else if (cloudStatus.online && !needUpdate) CyanNeon
                                    else RoseNeon).copy(alpha = 0.55f),
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                when {
                                    needUpdate -> Icons.Rounded.SystemUpdate
                                    threatMsg != null || !cloudStatus.online -> Icons.Rounded.CloudOff
                                    else -> Icons.Rounded.Lock
                                },
                                contentDescription = null,
                                tint = TextBright
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                "安全准入与公网授时",
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.Black,
                                color = TextBright
                            )
                            Text(
                                "ECDSA-P256 验签 · 防改时防注入",
                                fontSize = 11.sp,
                                color = TextDim
                            )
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
                            Text(
                                "${secondsLeft}s 自动关闭",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = cdColor
                            )
                        }
                    }
                }

                if (countdownActive) {
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { barProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CircleShape),
                        color = cdColor,
                        trackColor = Color.White.copy(alpha = 0.12f)
                    )
                }

                Spacer(Modifier.height(14.dp))

                when {
                    threatMsg != null -> {
                        Text(
                            "$threatMsg，已阻断运行以保护核心调度代码。",
                            fontSize = 13.sp,
                            color = RoseNeon,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    cloudStatus.checking -> {
                        Text(
                            "正在安全校验，请稍候...",
                            fontSize = 13.sp,
                            color = CyanNeon
                        )
                    }
                    !cloudStatus.online -> {
                        Text(
                            "网络连接失败",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = RoseNeon
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "当前未检测到可用网络，请开启移动数据或 Wi-Fi 后重试。",
                            fontSize = 12.sp,
                            color = TextSub
                        )
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onRetryNet()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CyanNeon,
                                contentColor = Color.Black
                            )
                        ) {
                            Icon(
                                Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("重新联网授时", fontWeight = FontWeight.Bold)
                        }
                    }
                    inMaintenance -> {
                        Text(
                            "系统正在云端维护中",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = AmberNeon
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            cloudStatus.policy.maintenanceMsg.ifEmpty {
                                "管理员已临时开启维护模式，请稍后点击下方按钮重新检测。"
                            },
                            fontSize = 12.sp,
                            color = TextSub
                        )
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onRetryNet()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CyanNeon,
                                contentColor = Color.Black
                            )
                        ) {
                            Icon(
                                Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("重新检测维护状态", fontWeight = FontWeight.Bold)
                        }
                    }
                    needUpdate -> {
                        Text(
                            "发现强制更新版本 v${cloudStatus.policy.latestVersionName}",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = AmberNeon
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            cloudStatus.policy.changelog.ifEmpty {
                                "当前版本（${BuildConfig.VERSION_NAME}）已停用，请下载安装最新版本后继续使用。"
                            },
                            fontSize = 12.sp,
                            color = TextSub
                        )
                        if (otaDownloading) {
                            Spacer(Modifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = {
                                    if (otaProgress >= 0) {
                                        (otaProgress / 100f).coerceIn(0f, 1f)
                                    } else {
                                        0.5f
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape),
                                color = AmberNeon,
                                trackColor = Color.White.copy(alpha = 0.14f)
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                if (otaProgress >= 0) {
                                    "正在应用内下载安装包 $otaProgress%..."
                                } else {
                                    "正在下载安装包..."
                                },
                                fontSize = 11.5.sp,
                                color = AmberNeon
                            )
                        }
                        if (errorMsg.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text(errorMsg, fontSize = 11.5.sp, color = RoseNeon)
                        }
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = {
                                if (!otaDownloading) {
                                    otaDownloading = true
                                    otaProgress = 0
                                    errorMsg = ""
                                    otaScope.launch {
                                        val res = ApkUpdater.downloadAndInstall(
                                            ctx,
                                            cloudStatus.policy.updateUrl
                                        ) { p ->
                                            otaProgress = p
                                        }
                                        otaDownloading = false
                                        res.onFailure { e ->
                                            errorMsg = e.message ?: "下载失败，请尝试浏览器下载"
                                        }
                                    }
                                }
                            },
                            enabled = !otaDownloading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AmberNeon,
                                contentColor = Color.Black
                            )
                        ) {
                            Icon(
                                Icons.Rounded.SystemUpdate,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (otaDownloading) "正在下载..." else "应用内一键下载安装",
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        TextButton(
                            onClick = {
                                runCatching {
                                    ctx.startActivity(
                                        Intent(
                                            Intent.ACTION_VIEW,
                                            Uri.parse(cloudStatus.policy.updateUrl)
                                        )
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("改用浏览器下载", fontSize = 12.sp, color = TextSub)
                        }
                    }
                    else -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.CloudDone,
                                contentDescription = null,
                                tint = MintNeon,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "安全校验已通过 · 请在 60 秒内输入激活码",
                                fontSize = 11.5.sp,
                                color = MintNeon,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.Black.copy(alpha = 0.45f))
                                .border(
                                    1.dp,
                                    CyanNeon.copy(alpha = 0.30f),
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    clipboard.setText(
                                        AnnotatedString(
                                            LicenseGuard.buildDeviceApplyCode(
                                                ctx,
                                                Build.SOC_MODEL,
                                                Build.HARDWARE,
                                                System.getProperty("os.version") ?: ""
                                            )
                                        )
                                    )
                                    CommercialFunnelTracker.track(
                                        ctx,
                                        ClientFunnelEvent.COPY_MACHINE_CODE,
                                        machineCode
                                    )
                                    errorMsg = "已复制设备特征与机器码 (DEV1)"
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "本机多维硬件机器码（通用卡密可不填）",
                                    fontSize = 10.sp,
                                    color = TextDim
                                )
                                Text(
                                    machineCode,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Black,
                                    fontFamily = FontFamily.Monospace,
                                    color = CyanNeon
                                )
                            }
                            Icon(
                                Icons.Rounded.ContentCopy,
                                contentDescription = "复制",
                                tint = TextSub,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = licenseInput,
                            onValueChange = {
                                licenseInput = it
                                errorMsg = ""
                            },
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
                                CommercialFunnelTracker.track(
                                    ctx,
                                    ClientFunnelEvent.ACTIVATE_ATTEMPT,
                                    machineCode
                                )
                                val res = LicenseGuard.activateWithCode(
                                    ctx,
                                    licenseInput,
                                    cloudStatus
                                )
                                if (res.valid) {
                                    CommercialFunnelTracker.track(
                                        ctx,
                                        ClientFunnelEvent.ACTIVATE_SUCCESS,
                                        res.tierLabel
                                    )
                                    val cached = LicenseGuard.getCachedTelemetry(ctx)
                                    val tUrl = cloudStatus.policy.telemetryUrl.ifBlank { cached.first }
                                    val tKey = cloudStatus.policy.telemetryAnonKey.ifBlank { cached.second }
                                    LocalVaultDb.appendLog(
                                        ctx,
                                        "INFO",
                                        "ACTIVATE",
                                        "本地ECDSA验签通过 tier=${res.tierLabel}"
                                    )
                                    errorMsg = ""
                                    onActivated(res)
                                    if (tUrl.isNotBlank()) {
                                        otaScope.launch {
                                            val claimRes = CloudChecker.claimCard(
                                                tUrl,
                                                tKey,
                                                res.nonce,
                                                machineCode
                                            )
                                            if (claimRes.isFailure) {
                                                LicenseGuard.revokeLicense(ctx)
                                                LocalVaultDb.appendLog(
                                                    ctx,
                                                    "WARN",
                                                    "CLAIM",
                                                    claimRes.exceptionOrNull()?.message
                                                        ?: "卡密已被占用"
                                                )
                                            } else {
                                                CloudChecker.reportActivation(
                                                    tUrl,
                                                    tKey,
                                                    res,
                                                    machineCode
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    CommercialFunnelTracker.track(
                                        ctx,
                                        ClientFunnelEvent.ACTIVATE_FAIL,
                                        res.error
                                    )
                                    errorMsg = res.error
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = cdColor,
                                contentColor = Color.Black
                            )
                        ) {
                            Icon(
                                Icons.Rounded.Key,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("验签解锁进入驾驶舱", fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MainCockpitApp(
    cloudStatus: CloudStatus,
    licenseInfo: LicenseInfo,
    onRefreshCloud: () -> Unit,
    onReplayOnboarding: () -> Unit,
    onLicenseInvalidated: (String) -> Unit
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
    var nowNetSec by remember { mutableLongStateOf(cloudStatus.currentNetTimeSec()) }

    val history = remember { mutableStateMapOf<String, List<Float>>() }
    val hiddenClusters = remember { mutableStateMapOf<String, Boolean>() }

    fun toast(msg: String) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(msg)
        }
    }

    LaunchedEffect(
        licenseInfo.valid,
        licenseInfo.nonce,
        cloudStatus.policy.telemetryUrl,
        cloudStatus.policy.telemetryAnonKey
    ) {
        val mc = LicenseGuard.getMachineCode(ctx)
        val cached = LicenseGuard.getCachedTelemetry(ctx)
        val tUrl = cloudStatus.policy.telemetryUrl.ifBlank { cached.first }
        val tKey = cloudStatus.policy.telemetryAnonKey.ifBlank { cached.second }
        val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        while (true) {
            if (tUrl.isNotBlank() && licenseInfo.valid) {
                CloudChecker.reportActivation(tUrl, tKey, licenseInfo, mc)
                if (OfflineSyncQueue.pendingItems(ctx).isNotEmpty()) {
                    OfflineQueueAutoReplay.flushPending(ctx, tUrl, tKey, licenseInfo, mc)
                }
                QuotaBudgetManager.recordRequest(ctx, savedBy304 = false)
                val battPct = runCatching {
                    bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 100
                }.getOrDefault(100)
                delay(QuotaBudgetManager.recommendedHeartbeatMs(ctx, battPct))
            } else {
                delay(2_000L)
            }
        }
    }

    LaunchedEffect(cloudStatus, licenseInfo) {
        while (true) {
            delay(1000L)
            nowNetSec = cloudStatus.currentNetTimeSec()
            val threat = SecurityShield.detectThreat(ctx)
            if (threat != null) {
                onLicenseInvalidated(threat)
                break
            }
            val myMc = LicenseGuard.getMachineCode(ctx)
            if (nowNetSec > 0L &&
                licenseInfo.isExpiredAt(nowNetSec, cloudStatus.policy, myMc)
            ) {
                onLicenseInvalidated("授权已到期（公网时间实时核验），请重新输入注册码")
                break
            }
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
                    val ratio = if (c.hwMaxKhz > 0) {
                        (c.curKhz.toFloat() / c.hwMaxKhz.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    val list = (history[c.name] ?: emptyList()) + ratio
                    history[c.name] = if (list.size > 36) list.drop(list.size - 36) else list
                    LocalVaultDb.recordSample(ctx, c.name, c.curKhz.toInt(), c.hwMaxKhz.toInt(), next.cpuTempC)
                }
            }
        }
    }

    val myMc = remember { LicenseGuard.getMachineCode(ctx) }
    val effExpSec = licenseInfo.effectiveExpSec(cloudStatus.policy, myMc)
    val countdownText = licenseInfo.formatRemaining(nowNetSec, cloudStatus.policy, myMc)
    val expiringSoon = licenseInfo.expSec > 0L && (licenseInfo.expSec - nowNetSec) in 1L..300L
    LaunchedEffect(expiringSoon) {
        if (expiringSoon) {
            CommercialFunnelTracker.track(
                ctx,
                ClientFunnelEvent.RENEW_REMINDER_SHOWN,
                countdownText
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AuroraLiquidBackground()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            TopBrandBar(snapshot, countdownText, expiringSoon)
            FluidSyncPill(
                cloudStatus = cloudStatus,
                onRefresh = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onRefreshCloud()
                }
            )

            var dismissedUpdateVer by remember { mutableIntStateOf(0) }
            var optDialogDownloading by remember { mutableStateOf(false) }
            var optDialogPct by remember { mutableIntStateOf(0) }
            if (cloudStatus.optionalUpdateAvailableFor(myMc) &&
                dismissedUpdateVer != cloudStatus.policy.latestVersionCode
            ) {
                AlertDialog(
                    onDismissRequest = { },
                    properties = DialogProperties(
                        dismissOnClickOutside = false,
                        dismissOnBackPress = false
                    ),
                    containerColor = Color(0xFF0E1729),
                    title = {
                        Text(
                            "发现新版本 v${cloudStatus.policy.latestVersionName}",
                            color = CyanNeon,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (cloudStatus.policy.changelog.isNotBlank()) {
                                Text(
                                    cloudStatus.policy.changelog,
                                    color = TextBright,
                                    fontSize = 13.sp
                                )
                            } else {
                                Text(
                                    "云端已发布新版安装包，建议立即下载更新以获得最新优化。",
                                    color = TextBright,
                                    fontSize = 13.sp
                                )
                            }
                            if (optDialogDownloading) {
                                LinearProgressIndicator(
                                    progress = { optDialogPct / 100f },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp)),
                                    color = CyanNeon,
                                    trackColor = Color(0xFF1E293B)
                                )
                                Text(
                                    "正在下载安装包... $optDialogPct%",
                                    color = CyanNeon,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    },
                    confirmButton = {
                        Button(
                            enabled = !optDialogDownloading,
                            onClick = {
                                optDialogDownloading = true
                                optDialogPct = 0
                                scope.launch {
                                    val res = ApkUpdater.downloadAndInstall(
                                        ctx,
                                        cloudStatus.policy.updateUrl
                                    ) { p ->
                                        optDialogPct = p
                                    }
                                    optDialogDownloading = false
                                    res.onFailure { e ->
                                        toast(e.message ?: "下载失败")
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CyanNeon,
                                contentColor = Color.Black
                            )
                        ) {
                            Text(
                                if (optDialogDownloading) "下载中" else "立即更新",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    },
                    dismissButton = {
                        TextButton(
                            enabled = !optDialogDownloading,
                            onClick = {
                                dismissedUpdateVer = cloudStatus.policy.latestVersionCode
                            }
                        ) {
                            Text("稍后再说", color = TextDim)
                        }
                    }
                )
            }

            if (cloudStatus.policy.announcement.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 2.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(AmberNeon.copy(alpha = 0.16f))
                        .border(1.dp, AmberNeon.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        "公告：${cloudStatus.policy.announcement}",
                        fontSize = 11.sp,
                        color = AmberNeon,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            if (cloudStatus.optionalUpdateAvailableFor(myMc)) {
                var optDownloading by remember { mutableStateOf(false) }
                var optPct by remember { mutableIntStateOf(0) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 2.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(CyanNeon.copy(alpha = 0.16f))
                        .border(1.dp, CyanNeon.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .clickable {
                            if (!optDownloading) {
                                optDownloading = true
                                optPct = 0
                                scope.launch {
                                    val res = ApkUpdater.downloadAndInstall(
                                        ctx,
                                        cloudStatus.policy.updateUrl
                                    ) { p ->
                                        optPct = p
                                    }
                                    optDownloading = false
                                    res.onFailure { e ->
                                        toast(e.message ?: "下载失败")
                                    }
                                }
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (optDownloading) {
                            "正在下载 v${cloudStatus.policy.latestVersionName} ($optPct%)"
                        } else {
                            "发现新版 v${cloudStatus.policy.latestVersionName} 可选更新"
                        },
                        fontSize = 11.sp,
                        color = CyanNeon,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (optDownloading) "下载中" else "一键安装",
                        fontSize = 11.sp,
                        color = TextBright,
                        fontWeight = FontWeight.Bold
                    )
                }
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
                        },
                        onResetPeaks = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            RootEngine.resetPeaks()
                            scope.launch {
                                snapshot = RootEngine.pollTelemetry()
                                toast("本轮温控与功耗峰值已重置")
                            }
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
                        },
                        onSetTcp = { algo ->
                            scope.launch {
                                toast(RootEngine.setTcpCongestion(algo))
                                snapshot = RootEngine.pollTelemetry()
                            }
                        }
                    )
                    3 -> GuardScreen(
                        snapshot = snapshot,
                        machineCode = LicenseGuard.getMachineCode(ctx),
                        cloudStatus = cloudStatus,
                        licenseInfo = licenseInfo,
                        countdownText = countdownText,
                        logText = logText,
                        onRefreshCloud = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onRefreshCloud()
                            toast("正在拉取最新云端策略与公网时间")
                        },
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
                                appendLine("=== OP12 GOVERNOR PRO v${BuildConfig.VERSION_NAME} DIAG ===")
                                appendLine(
                                    "Model: ${snapshot.model} | Android ${snapshot.androidVer} | Kernel ${snapshot.kernelVer} | SELinux: ${snapshot.selinux}"
                                )
                                appendLine(
                                    "Load: ${snapshot.load1m} | RAM: ${snapshot.memUsedMb}/${snapshot.memTotalMb}MB (${snapshot.memPct}%) | TCP: ${snapshot.tcpCc}"
                                )
                                appendLine(
                                    "Temps: CPU=${snapshot.cpuTempC}C GPU=${snapshot.gpuTempC}C Batt=${snapshot.battTempC}C"
                                )
                                appendLine(
                                    "Battery: ${snapshot.battMa}mA ${snapshot.battVoltV}V ${snapshot.battWatts}W SOH=${snapshot.battSoh}%"
                                )
                                appendLine(
                                    "License: ${licenseInfo.tierLabel} | $countdownText | Nonce=${licenseInfo.nonce}"
                                )
                                val (dq, d304) = QuotaBudgetManager.quotaSummary(ctx)
                                appendLine(
                                    "Quota: req=$dq saved304=$d304 | OfflineQueue=${OfflineSyncQueue.pendingItems(ctx).size} | SelfHeal=${CloudFaultSimulator.runSelfHealingCheck()} | Whitelist=${cloudStatus.policy.whitelistMachines.size} | Funnel=${CommercialFunnelTracker.exportFunnelDigest(ctx)}"
                                )
                                snapshot.clusters.forEach {
                                    appendLine(
                                        "${it.name}: cur=${it.curKhz} min=${it.minKhz} max=${it.maxKhz} gov=${it.gov}"
                                    )
                                }
                                appendLine(
                                    "GPU: cur=${snapshot.gpu.curHz} min=${snapshot.gpu.minHz} max=${snapshot.gpu.maxHz} gov=${snapshot.gpu.gov}"
                                )
                                appendLine("--- LOGS ---")
                                appendLine(RootEngine.getLogsText())
                            }
                            clipboard.setText(AnnotatedString(report))
                            toast("完整诊断报告已复制到剪贴板")
                        },
                        onReplayOnboarding = onReplayOnboarding,
                        onRevokeLicense = { onLicenseInvalidated("已手动锁定授权") }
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
                title = {
                    Text(
                        "安全确认",
                        fontWeight = FontWeight.Bold,
                        color = TextBright
                    )
                },
                text = { Text(desc, color = TextSub) },
                confirmButton = {
                    Button(
                        onClick = {
                            confirmAction = null
                            scope.launch { action() }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RoseNeon,
                            contentColor = Color.Black
                        )
                    ) {
                        Text("确认执行", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { confirmAction = null },
                        colors = ButtonDefaults.textButtonColors(contentColor = TextSub)
                    ) {
                        Text("取消")
                    }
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
    onToggleClusterLegend: (String) -> Unit,
    onResetPeaks: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { HeroCockpitCard(snapshot) }

        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "多簇实时频谱示波器",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextBright
                    )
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
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    snapshot.clusters.forEachIndexed { idx, c ->
                        val col = ClusterPalette[idx % ClusterPalette.size]
                        val off = hiddenClusters[c.name] == true
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = if (off) 0.03f else 0.09f))
                                .border(
                                    1.dp,
                                    Color.White.copy(alpha = if (off) 0.08f else 0.22f),
                                    CircleShape
                                )
                                .clickable { onToggleClusterLegend(c.name) }
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(col.copy(alpha = if (off) 0.3f else 1f))
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                c.label,
                                fontSize = 11.sp,
                                color = if (off) TextDim else TextBright
                            )
                        }
                    }
                }
            }
        }

        item { WaferTopologyCard(snapshot) }
        item { ThermalAndPeakCard(snapshot, onResetPeaks) }
        item { MemoryAndKernelCard(snapshot) }
        item { TopProcessesCard(snapshot) }

        item {
            GlassCard {
                Text(
                    "各簇实时主频与调度器",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextBright
                )
                Spacer(Modifier.height(10.dp))
                snapshot.clusters.forEachIndexed { idx, c ->
                    val col = ClusterPalette[idx % ClusterPalette.size]
                    val ratio = if (c.hwMaxKhz > 0) {
                        (c.curKhz.toFloat() / c.hwMaxKhz.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    val animFrac by animateFloatAsState(
                        targetValue = ratio,
                        animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f),
                        label = c.name
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "${c.label} (${c.name})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextSub
                        )
                        Text(
                            String.format("%.2f GHz · %s", c.curKhz / 1_000_000f, c.gov),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = col
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animFrac)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(col)
                        )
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
                Text(
                    "智能场景预设",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextBright
                )
                Spacer(Modifier.height(10.dp))
                val presets = listOf(
                    Triple("eco", "极客省电", "限制高耗频段 · 长效续航"),
                    Triple("balance", "日常均衡", "全频段自适应 · 原厂调校"),
                    Triple("performance", "性能释放", "抬高最低频 · 丝滑高帧"),
                    Triple("lock_max", "全核锁满", "全簇最高频 · 二次确认")
                )
                for (row in 0..1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (col in 0..1) {
                            val (id, name, desc) = presets[row * 2 + col]
                            val accent = listOf(MintNeon, CyanNeon, VioletNeon, AmberNeon)[row * 2 + col]
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White.copy(alpha = 0.06f))
                                    .border(
                                        1.dp,
                                        accent.copy(alpha = 0.35f),
                                        RoundedCornerShape(16.dp)
                                    )
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onApplyPreset(id)
                                    }
                                    .padding(12.dp)
                            ) {
                                Text(
                                    name,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextBright
                                )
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
            var minIdx by remember(c.name) {
                mutableIntStateOf(freqs.indexOf(c.minKhz).coerceAtLeast(0))
            }
            var maxIdx by remember(c.name) {
                mutableIntStateOf(freqs.indexOf(c.maxKhz).coerceAtLeast(freqs.lastIndex))
            }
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
                        Text(
                            "${c.label} · 核心 ${c.cpus.joinToString(" ")}",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextBright
                        )
                        Text(
                            "${c.minKhz / 1000}-${c.maxKhz / 1000} MHz · ${c.gov}",
                            fontSize = 11.sp,
                            color = TextDim
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${c.curKhz / 1000} MHz",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = col
                        )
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
                        Text(
                            "最小频率下限: ${freqs.getOrElse(minIdx) { c.minKhz } / 1000} MHz",
                            fontSize = 11.5.sp,
                            color = TextSub
                        )
                        Slider(
                            value = minIdx.toFloat(),
                            onValueChange = {
                                dirty = true
                                minIdx = it.roundToInt().coerceIn(0, freqs.lastIndex)
                                if (minIdx > maxIdx) maxIdx = minIdx
                            },
                            valueRange = 0f..freqs.lastIndex.coerceAtLeast(1).toFloat(),
                            enabled = freqs.size > 1,
                            colors = SliderDefaults.colors(
                                thumbColor = col,
                                activeTrackColor = col,
                                inactiveTrackColor = Color.White.copy(alpha = 0.16f)
                            )
                        )

                        Text(
                            "最大频率上限: ${freqs.getOrElse(maxIdx) { c.maxKhz } / 1000} MHz",
                            fontSize = 11.5.sp,
                            color = TextSub
                        )
                        Slider(
                            value = maxIdx.toFloat(),
                            onValueChange = {
                                dirty = true
                                maxIdx = it.roundToInt().coerceIn(0, freqs.lastIndex)
                                if (maxIdx < minIdx) minIdx = maxIdx
                            },
                            valueRange = 0f..freqs.lastIndex.coerceAtLeast(1).toFloat(),
                            enabled = freqs.size > 1,
                            colors = SliderDefaults.colors(
                                thumbColor = col,
                                activeTrackColor = col,
                                inactiveTrackColor = Color.White.copy(alpha = 0.16f)
                            )
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            c.availGovs.forEach { g ->
                                val active = g == selGov
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(
                                            if (active) col.copy(alpha = 0.25f)
                                            else Color.White.copy(alpha = 0.06f)
                                        )
                                        .border(
                                            1.dp,
                                            if (active) col else Color.White.copy(alpha = 0.18f),
                                            CircleShape
                                        )
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            dirty = true
                                            selGov = g
                                        }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        g,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (active) TextBright else TextSub
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    dirty = true
                                    minIdx = maxIdx
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White.copy(alpha = 0.12f),
                                    contentColor = TextBright
                                )
                            ) {
                                Text(
                                    "对齐上限锁定",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Button(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    val fMin = freqs.getOrElse(minIdx) { c.minKhz }
                                    val fMax = freqs.getOrElse(maxIdx) { c.maxKhz }
                                    dirty = false
                                    onApplyCluster(c.name, fMin, fMax, selGov)
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (dirty) AmberNeon else CyanNeon,
                                    contentColor = Color.Black
                                )
                            ) {
                                Text(
                                    if (dirty) "应用本簇 *" else "应用本簇",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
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
                var minIdx by remember {
                    mutableIntStateOf(freqs.indexOf(g.minHz).coerceAtLeast(0))
                }
                var maxIdx by remember {
                    mutableIntStateOf(freqs.indexOf(g.maxHz).coerceAtLeast(freqs.lastIndex))
                }
                var selGov by remember { mutableStateOf(g.gov) }

                LaunchedEffect(g.minHz, g.maxHz, g.gov) {
                    if (!dirty) {
                        freqs.indexOf(g.minHz).takeIf { it >= 0 }?.let { minIdx = it }
                        freqs.indexOf(g.maxHz).takeIf { it >= 0 }?.let { maxIdx = it }
                        if (g.gov.isNotEmpty()) selGov = g.gov
                    }
                }

                GlassCard(glowAccent = if (dirty) AmberNeon else null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                "${snapshot.gpuModel.ifEmpty { "GPU" }} 三通道调控",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextBright
                            )
                            Text(
                                "${g.minHz / 1_000_000L}-${g.maxHz / 1_000_000L} MHz · ${g.gov.ifEmpty { "default" }}",
                                fontSize = 11.sp,
                                color = TextDim
                            )
                        }
                        Text(
                            "${g.curHz / 1_000_000L} MHz",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = AmberNeon
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "GPU 最小频率: ${freqs.getOrElse(minIdx) { g.minHz } / 1_000_000L} MHz",
                        fontSize = 11.5.sp,
                        color = TextSub
                    )
                    Slider(
                        value = minIdx.toFloat(),
                        onValueChange = {
                            dirty = true
                            minIdx = it.roundToInt().coerceIn(0, freqs.lastIndex)
                            if (minIdx > maxIdx) maxIdx = minIdx
                        },
                        valueRange = 0f..freqs.lastIndex.coerceAtLeast(1).toFloat(),
                        enabled = freqs.size > 1,
                        colors = SliderDefaults.colors(
                            thumbColor = AmberNeon,
                            activeTrackColor = AmberNeon,
                            inactiveTrackColor = Color.White.copy(alpha = 0.16f)
                        )
                    )
                    Text(
                        "GPU 最大频率: ${freqs.getOrElse(maxIdx) { g.maxHz } / 1_000_000L} MHz",
                        fontSize = 11.5.sp,
                        color = TextSub
                    )
                    Slider(
                        value = maxIdx.toFloat(),
                        onValueChange = {
                            dirty = true
                            maxIdx = it.roundToInt().coerceIn(0, freqs.lastIndex)
                            if (maxIdx < minIdx) minIdx = maxIdx
                        },
                        valueRange = 0f..freqs.lastIndex.coerceAtLeast(1).toFloat(),
                        enabled = freqs.size > 1,
                        colors = SliderDefaults.colors(
                            thumbColor = AmberNeon,
                            activeTrackColor = AmberNeon,
                            inactiveTrackColor = Color.White.copy(alpha = 0.16f)
                        )
                    )
                    if (g.availGovs.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            g.availGovs.forEach { gov ->
                                val active = gov == selGov
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(
                                            if (active) AmberNeon.copy(alpha = 0.25f)
                                            else Color.White.copy(alpha = 0.06f)
                                        )
                                        .border(
                                            1.dp,
                                            if (active) AmberNeon else Color.White.copy(alpha = 0.18f),
                                            CircleShape
                                        )
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            dirty = true
                                            selGov = gov
                                        }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        gov,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (active) TextBright else TextSub
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            dirty = false
                            onApplyGpu(
                                freqs.getOrElse(minIdx) { g.minHz },
                                freqs.getOrElse(maxIdx) { g.maxHz },
                                selGov
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (dirty) AmberNeon else CyanNeon,
                            contentColor = Color.Black
                        )
                    ) {
                        Text(
                            if (dirty) "应用 GPU *" else "应用 GPU",
                            fontWeight = FontWeight.Bold
                        )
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
    onSetIo: (Int) -> Unit,
    onSetTcp: (String) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    LazyColumn(
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "UAG / WALT 响应延迟",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextBright
                    )
                    Text(
                        "${snapshot.rateLimitUs} µs",
                        fontSize = 13.sp,
                        color = CyanNeon,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(500 to "500µs 极速", 1000 to "1000µs 均衡", 4000 to "4000µs 省电")
                        .forEach { (v, txt) ->
                            val active = snapshot.rateLimitUs == v.toString()
                            Button(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSetRateLimit(v)
                                },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (active) {
                                        CyanNeon.copy(alpha = 0.28f)
                                    } else {
                                        Color.White.copy(alpha = 0.10f)
                                    },
                                    contentColor = TextBright
                                )
                            ) {
                                Text(txt, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                }
            }
        }
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "前台 Uclamp 算力保底",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextBright
                    )
                    Text(
                        "${snapshot.uclampMinPct}%",
                        fontSize = 13.sp,
                        color = VioletNeon,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0 to "0% 原厂", 20 to "20% 丝滑", 45 to "45% 游戏")
                        .forEach { (v, txt) ->
                            val active = snapshot.uclampMinPct.startsWith(v.toString())
                            Button(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSetUclamp(v)
                                },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (active) {
                                        VioletNeon.copy(alpha = 0.28f)
                                    } else {
                                        Color.White.copy(alpha = 0.10f)
                                    },
                                    contentColor = TextBright
                                )
                            ) {
                                Text(txt, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                }
            }
        }
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "UFS 闪存预读缓存",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextBright
                    )
                    Text(
                        "${snapshot.ioReadAheadKb} KB",
                        fontSize = 13.sp,
                        color = MintNeon,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(128 to "128 KB", 512 to "512 KB", 1024 to "1024 KB")
                        .forEach { (v, txt) ->
                            val active = snapshot.ioReadAheadKb == v.toString()
                            Button(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSetIo(v)
                                },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (active) {
                                        MintNeon.copy(alpha = 0.28f)
                                    } else {
                                        Color.White.copy(alpha = 0.10f)
                                    },
                                    contentColor = TextBright
                                )
                            ) {
                                Text(txt, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                }
            }
        }
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "TCP 网络拥塞控制算法",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextBright
                    )
                    Text(
                        snapshot.tcpCc,
                        fontSize = 13.sp,
                        color = AmberNeon,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("bbr" to "BBR 极速低延迟", "cubic" to "Cubic 默认稳态")
                        .forEach { (algo, txt) ->
                            val active = snapshot.tcpCc == algo
                            Button(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSetTcp(algo)
                                },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (active) {
                                        AmberNeon.copy(alpha = 0.28f)
                                    } else {
                                        Color.White.copy(alpha = 0.10f)
                                    },
                                    contentColor = TextBright
                                )
                            ) {
                                Text(txt, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                            }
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
    licenseInfo: LicenseInfo,
    countdownText: String,
    logText: String,
    onRefreshCloud: () -> Unit,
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
            GlassCard(glowAccent = MintNeon.copy(alpha = 0.45f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = MintNeon,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "授权状态",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextBright
                        )
                    }
                    Text(
                        licenseInfo.tierLabel,
                        fontSize = 11.5.sp,
                        color = MintNeon,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    countdownText,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                    color = AmberNeon
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "设备码: $machineCode",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = CyanNeon
                )
                Text(
                    "当前版本: v${BuildConfig.VERSION_NAME} · 云端自动同步中",
                    fontSize = 10.5.sp,
                    color = TextDim
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onReplayOnboarding,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White.copy(alpha = 0.12f),
                            contentColor = TextBright
                        )
                    ) {
                        Text("重看引导", fontSize = 11.5.sp)
                    }
                    Button(
                        onClick = onRevokeLicense,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RoseNeon.copy(alpha = 0.22f),
                            contentColor = Color(0xFFFECACA)
                        )
                    ) {
                        Text("锁定授权", fontSize = 11.5.sp)
                    }
                }
            }
        }

        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "ColorOS 守护进程哨兵",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextBright
                    )
                    Text(
                        "${snapshot.daemons.size} 个活跃",
                        fontSize = 11.sp,
                        color = AmberNeon,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    snapshot.daemons.forEach { d ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(AmberNeon.copy(alpha = 0.16f))
                                .border(1.dp, AmberNeon.copy(alpha = 0.40f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 9.dp, vertical = 5.dp)
                        ) {
                            Text(
                                d,
                                fontSize = 11.sp,
                                color = Color(0xFFFDE68A),
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
        item {
            GlassCard {
                Text(
                    "安全兜底保护",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextBright
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onRestoreStock,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RoseNeon.copy(alpha = 0.26f),
                            contentColor = Color(0xFFFECACA)
                        )
                    ) {
                        Text("恢复出厂默认", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = onToggleSafeMode,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AmberNeon.copy(alpha = 0.26f),
                            contentColor = Color(0xFFFDE68A)
                        )
                    ) {
                        Text(
                            if (snapshot.safeMode) "关闭安全模式" else "开启安全模式",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = onCopyDiag,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White.copy(alpha = 0.12f),
                        contentColor = TextBright
                    )
                ) {
                    Text(
                        "复制设备硬件信息",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        item {
            val guardCtx = LocalContext.current
            var useLightCard by remember { mutableStateOf(false) }
            val activePalette = if (useLightCard) Op12Tokens.LightPalette else Op12Tokens.DarkPalette
            val (reqUsed, saved304) = remember(cloudStatus.syncLatencyMs, countdownText) {
                QuotaBudgetManager.quotaSummary(guardCtx)
            }
            val pendingOffline = remember(cloudStatus.online, countdownText) {
                OfflineSyncQueue.pendingItems(guardCtx).size
            }
            val funnelDigest = remember(countdownText) {
                CommercialFunnelTracker.exportFunnelDigest(guardCtx)
            }
            val bm = remember {
                guardCtx.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            }
            val battPct = remember(snapshot.battVoltV) {
                runCatching {
                    bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 100
                }.getOrDefault(100)
            }
            val hbSec = QuotaBudgetManager.recommendedHeartbeatMs(guardCtx, battPct) / 1000L
            val selfHealDiag = remember(cloudStatus.syncLatencyMs) {
                CloudFaultSimulator.runSelfHealingCheck()
            }
            var replayHint by remember { mutableStateOf("") }
            val guardScope = rememberCoroutineScope()

            LiquidGlassCard(
                palette = activePalette,
                glowAccent = activePalette.accentCyan
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Op12VectorArt.BrandLogoMark(
                            palette = activePalette,
                            modifier = Modifier.size(30.dp)
                        )
                        Column {
                            Text(
                                "商业可靠性与额度看板",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = activePalette.textPrimary
                            )
                            Text(
                                "自适应心跳 ${hbSec}s · $selfHealDiag · 漏斗 $funnelDigest",
                                fontSize = 10.5.sp,
                                color = activePalette.textMuted
                            )
                        }
                    }
                    StatusPillBadge(
                        label = if (cloudStatus.online) "在线" else "离线",
                        accent = if (cloudStatus.online) {
                            activePalette.accentMint
                        } else {
                            activePalette.accentRose
                        },
                        palette = activePalette,
                        pulse = cloudStatus.online
                    )
                }
                Spacer(Modifier.height(10.dp))
                AdaptiveTwoPaneLayout(
                    pane1 = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "今日云端请求",
                                fontSize = 12.sp,
                                color = activePalette.textSecondary
                            )
                            Text(
                                "$reqUsed 次 (304 省 $saved304)",
                                style = Op12Tokens.TabularMetricStyle.copy(
                                    fontSize = 12.sp,
                                    color = activePalette.accentCyan
                                )
                            )
                        }
                    },
                    pane2 = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "离线待补发队列",
                                fontSize = 12.sp,
                                color = activePalette.textSecondary
                            )
                            Text(
                                "$pendingOffline 条 · 通道 ${CloudCircuitRegistry.snapshotAll().size}",
                                style = Op12Tokens.TabularMetricStyle.copy(
                                    fontSize = 12.sp,
                                    color = if (pendingOffline == 0) {
                                        activePalette.accentMint
                                    } else {
                                        activePalette.accentAmber
                                    }
                                )
                            )
                        }
                    }
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CommercialActionButton(
                        text = if (useLightCard) "切换深色质感" else "预览浅色质感",
                        palette = activePalette,
                        modifier = Modifier.weight(1f),
                        onClick = { useLightCard = !useLightCard }
                    )
                    CommercialActionButton(
                        text = if (pendingOffline > 0) "补发($pendingOffline)并诊断" else "续费与诊断",
                        palette = activePalette,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            CommercialFunnelTracker.track(
                                guardCtx,
                                ClientFunnelEvent.RENEW_CLICK,
                                countdownText
                            )
                            if (pendingOffline > 0) {
                                guardScope.launch {
                                    val cached = LicenseGuard.getCachedTelemetry(guardCtx)
                                    val tUrl = cloudStatus.policy.telemetryUrl.ifBlank { cached.first }
                                    val tKey = cloudStatus.policy.telemetryAnonKey.ifBlank { cached.second }
                                    val mc = LicenseGuard.getMachineCode(guardCtx)
                                    val flushed = OfflineQueueAutoReplay.flushPending(
                                        guardCtx,
                                        tUrl,
                                        tKey,
                                        licenseInfo,
                                        mc
                                    )
                                    replayHint = "已自动补发 $flushed 条离线记录"
                                }
                            }
                            onCopyDiag()
                        }
                    )
                }
                if (replayHint.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(replayHint, fontSize = 11.sp, color = activePalette.accentMint)
                }
                Spacer(Modifier.height(8.dp))
                CommercialActionButton(
                    text = "复制脱敏诊断包 (OP12-DIAG-V1)",
                    palette = activePalette,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val bundle = DiagnosticBundleBuilder.buildRedactedBundle(
                            ctx = guardCtx,
                            machineCode = machineCode,
                            tierLabel = licenseInfo.tierLabel,
                            countdownText = countdownText,
                            snapshotSummary = "${snapshot.model}/CPU=${snapshot.cpuTempC}C",
                            logsText = logText
                        )
                        val cm = guardCtx.getSystemService(Context.CLIPBOARD_SERVICE)
                            as? android.content.ClipboardManager
                        cm?.setPrimaryClip(
                            android.content.ClipData.newPlainText("op12_diag", bundle)
                        )
                        replayHint = "已复制脱敏诊断包 (可发给客服快速排障)"
                    }
                )
            }
        }
        item {
            val faqPalette = Op12Tokens.DarkPalette
            var faqExpanded by remember { mutableStateOf(false) }
            LiquidGlassCard(palette = faqPalette) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { faqExpanded = !faqExpanded },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "套餐权益与自助知识库 (FAQ)",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = faqPalette.textPrimary
                    )
                    Text(
                        if (faqExpanded) "收起" else "展开",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = faqPalette.accentCyan
                    )
                }
                AnimatedVisibility(visible = faqExpanded) {
                    Column(
                        modifier = Modifier.padding(top = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SupportKnowledgeBase.allItems().forEach { faq ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = 0.05f))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    faq.title,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = faqPalette.accentCyan
                                )
                                Text(
                                    "现象：${faq.symptom}",
                                    fontSize = 10.5.sp,
                                    color = faqPalette.textMuted
                                )
                                Text(
                                    "建议：${faq.fix}",
                                    fontSize = 11.sp,
                                    color = faqPalette.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FluidSyncPill(
    cloudStatus: CloudStatus,
    onRefresh: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val inf = rememberInfiniteTransition(label = "op12Fluid")
    val pulse by inf.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            tween(1400, easing = FastOutSlowInEasing),
            RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val spin by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            tween(1100, easing = LinearEasing),
            RepeatMode.Restart
        ),
        label = "spin"
    )
    val dotColor = when {
        cloudStatus.realtimeChannelOk -> MintNeon
        cloudStatus.online -> CyanNeon
        else -> AmberNeon
    }
    val borderBrush = Brush.linearGradient(
        listOf(dotColor.copy(alpha = 0.48f), Color.White.copy(alpha = 0.08f))
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF0E1729).copy(alpha = 0.82f))
            .border(0.65.dp, borderBrush, RoundedCornerShape(20.dp))
            .clickable { expanded = !expanded }
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(13.dp)) {
                    if (cloudStatus.online) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .scale(pulse)
                                .alpha(0.32f)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(6.5.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                }
                Spacer(Modifier.width(7.dp))
                val srcLabel = cloudStatus.timeSource.ifBlank {
                    if (cloudStatus.online) "多通道并发" else "离线核验"
                }
                val msLabel = if (cloudStatus.syncLatencyMs > 0L) {
                    " · ${cloudStatus.syncLatencyMs}ms"
                } else {
                    ""
                }
                val rtLabel = if (cloudStatus.realtimeChannelOk) " · 实时直连" else ""
                Text(
                    text = "流体云 · $srcLabel$msLabel$rtLabel",
                    color = TextBright,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "刷新云端",
                    tint = CyanNeon,
                    modifier = Modifier
                        .size(15.dp)
                        .rotate(if (cloudStatus.checking) spin else 0f)
                        .clickable { onRefresh() }
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = TextDim,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier.padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "内置四线并发：Upstash 直连 · CF Workers · Gitee 镜像 · GitHub 主库",
                    fontSize = 10.sp,
                    color = TextSub
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (cloudStatus.online) {
                            "状态: 在线竞速已锚定 (${cloudStatus.syncLatencyMs}ms)"
                        } else {
                            "状态: 待重连 (${cloudStatus.error.ifBlank { "离线" }})"
                        },
                        fontSize = 10.sp,
                        color = dotColor,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "极速重连",
                        fontSize = 10.5.sp,
                        color = CyanNeon,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(CyanNeon.copy(alpha = 0.16f))
                            .clickable { onRefresh() }
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}

// ==================== PHASE 1 DESIGN SYSTEM (MERGED) ====================

@Immutable
data class Op12ThemePalette(
    val isDark: Boolean,
    val bgCanvas: Color,
    val bgElevated: Color,
    val glassSurface: Color,
    val glassBorderTop: Color,
    val glassBorderBottom: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accentCyan: Color,
    val accentMint: Color,
    val accentAmber: Color,
    val accentRose: Color,
    val accentViolet: Color,
    val shimmerBase: Color,
    val shimmerHighlight: Color
)

object Op12Tokens {
    val DarkPalette = Op12ThemePalette(
        isDark = true,
        bgCanvas = Color(0xFF060A14),
        bgElevated = Color(0xFF0E1729),
        glassSurface = Color(0xCC111B30),
        glassBorderTop = Color(0x55FFFFFF),
        glassBorderBottom = Color(0x14FFFFFF),
        textPrimary = Color(0xFFF8FAFC),
        textSecondary = Color(0xFFCBD5E1),
        textMuted = Color(0xFF7C8CA3),
        accentCyan = Color(0xFF22D3EE),
        accentMint = Color(0xFF34D399),
        accentAmber = Color(0xFFFBBF24),
        accentRose = Color(0xFFFB7185),
        accentViolet = Color(0xFFA78BFA),
        shimmerBase = Color(0xFF162138),
        shimmerHighlight = Color(0xFF243454)
    )

    val LightPalette = Op12ThemePalette(
        isDark = false,
        bgCanvas = Color(0xFFF2F6FC),
        bgElevated = Color(0xFFFFFFFF),
        glassSurface = Color(0xEBFFFFFF),
        glassBorderTop = Color(0xFFFFFFFF),
        glassBorderBottom = Color(0x220F172A),
        textPrimary = Color(0xFF0F172A),
        textSecondary = Color(0xFF334155),
        textMuted = Color(0xFF64748B),
        accentCyan = Color(0xFF0284C7),
        accentMint = Color(0xFF059669),
        accentAmber = Color(0xFFD97706),
        accentRose = Color(0xFFE11D48),
        accentViolet = Color(0xFF7C3AED),
        shimmerBase = Color(0xFFE2E8F0),
        shimmerHighlight = Color(0xFFF8FAFC)
    )

    val RadiusSm = 10.dp
    val RadiusMd = 16.dp
    val RadiusLg = 22.dp
    val RadiusXl = 28.dp
    val RadiusPill = 999.dp

    val SpaceXs = 4.dp
    val SpaceSm = 8.dp
    val SpaceMd = 14.dp
    val SpaceLg = 20.dp
    val SpaceXl = 28.dp

    val MinTouchTarget = 48.dp

    val TabularMetricStyle = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontFeatureSettings = "tnum",
        fontWeight = FontWeight.Bold
    )
}

object Op12Motion {
    val SnappySpring = spring<Float>(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMedium
    )
    val FluidSpring = spring<Float>(
        dampingRatio = 0.78f,
        stiffness = 320f
    )
}

fun Modifier.bouncyPress(
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.965f else 1f,
        animationSpec = Op12Motion.SnappySpring,
        label = "bouncyPress"
    )
    this
        .scale(scale)
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            role = Role.Button
        ) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        }
}

enum class VectorIconType {
    ONLINE, OFFLINE, WEAK_NET, BANNED, EXPIRED, SUCCESS, WARNING, EMPTY_RADAR
}

object Op12VectorArt {
    @Composable
    fun BrandLogoMark(
        palette: Op12ThemePalette,
        modifier: Modifier = Modifier.size(44.dp)
    ) {
        Canvas(modifier = modifier.semantics { contentDescription = "OP12 Governor Pro Logo" }) {
            val w = size.width
            val h = size.height
            val stroke = w * 0.085f
            drawCircle(
                brush = Brush.linearGradient(listOf(palette.accentCyan, palette.accentViolet)),
                radius = w * 0.44f,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            val bolt = Path().apply {
                moveTo(w * 0.56f, h * 0.18f)
                lineTo(w * 0.34f, h * 0.53f)
                lineTo(w * 0.51f, h * 0.53f)
                lineTo(w * 0.44f, h * 0.82f)
                lineTo(w * 0.68f, h * 0.45f)
                lineTo(w * 0.51f, h * 0.45f)
                close()
            }
            drawPath(
                bolt,
                brush = Brush.verticalGradient(
                    listOf(palette.accentCyan, palette.accentMint)
                )
            )
        }
    }

    @Composable
    fun StatusVectorIcon(
        type: VectorIconType,
        palette: Op12ThemePalette,
        modifier: Modifier = Modifier.size(24.dp)
    ) {
        val tint = when (type) {
            VectorIconType.ONLINE, VectorIconType.SUCCESS -> palette.accentMint
            VectorIconType.WEAK_NET, VectorIconType.WARNING -> palette.accentAmber
            VectorIconType.OFFLINE, VectorIconType.BANNED, VectorIconType.EXPIRED -> palette.accentRose
            VectorIconType.EMPTY_RADAR -> palette.accentCyan
        }
        Canvas(modifier = modifier.semantics { contentDescription = type.name }) {
            val w = size.width
            val h = size.height
            val sw = w * 0.09f
            drawCircle(color = tint.copy(alpha = 0.16f), radius = w * 0.46f)
            when (type) {
                VectorIconType.ONLINE, VectorIconType.SUCCESS -> {
                    val p = Path().apply {
                        moveTo(w * 0.28f, h * 0.52f)
                        lineTo(w * 0.44f, h * 0.68f)
                        lineTo(w * 0.74f, h * 0.34f)
                    }
                    drawPath(
                        p,
                        color = tint,
                        style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
                VectorIconType.WARNING, VectorIconType.WEAK_NET -> {
                    drawLine(
                        tint,
                        Offset(w * 0.5f, h * 0.28f),
                        Offset(w * 0.5f, h * 0.56f),
                        sw,
                        StrokeCap.Round
                    )
                    drawCircle(tint, radius = sw * 0.65f, center = Offset(w * 0.5f, h * 0.72f))
                }
                VectorIconType.OFFLINE, VectorIconType.BANNED, VectorIconType.EXPIRED -> {
                    drawLine(
                        tint,
                        Offset(w * 0.33f, h * 0.33f),
                        Offset(w * 0.67f, h * 0.67f),
                        sw,
                        StrokeCap.Round
                    )
                    drawLine(
                        tint,
                        Offset(w * 0.67f, h * 0.33f),
                        Offset(w * 0.33f, h * 0.67f),
                        sw,
                        StrokeCap.Round
                    )
                }
                VectorIconType.EMPTY_RADAR -> {
                    drawCircle(tint, radius = w * 0.28f, style = Stroke(sw * 0.85f))
                    drawCircle(tint, radius = w * 0.10f)
                }
            }
        }
    }

    @Composable
    fun EmptyStateIllustration(
        palette: Op12ThemePalette,
        modifier: Modifier = Modifier.size(84.dp)
    ) {
        Canvas(modifier = modifier.semantics { contentDescription = "Empty State Illustration" }) {
            val w = size.width
            val h = size.height
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(palette.accentCyan.copy(alpha = 0.22f), Color.Transparent)
                ),
                radius = w * 0.48f
            )
            drawCircle(
                color = palette.accentCyan.copy(alpha = 0.35f),
                radius = w * 0.36f,
                style = Stroke(width = 2.dp.toPx())
            )
            drawCircle(
                color = palette.accentViolet.copy(alpha = 0.45f),
                radius = w * 0.22f,
                style = Stroke(width = 1.5.dp.toPx())
            )
            drawRoundRect(
                color = palette.accentCyan,
                topLeft = Offset(w * 0.46f, h * 0.16f),
                size = Size(w * 0.08f, h * 0.34f),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )
            drawCircle(color = palette.accentMint, radius = w * 0.07f)
        }
    }
}

@Composable
fun LiquidGlassCard(
    palette: Op12ThemePalette,
    modifier: Modifier = Modifier,
    glowAccent: Color? = null,
    cornerRadius: Dp = Op12Tokens.RadiusLg,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val borderBrush = Brush.verticalGradient(
        listOf(
            glowAccent?.copy(alpha = 0.65f) ?: palette.glassBorderTop,
            glowAccent?.copy(alpha = 0.15f) ?: palette.glassBorderBottom
        )
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.glassSurface)
            .border(width = 0.85.dp, brush = borderBrush, shape = shape)
            .padding(contentPadding),
        content = content
    )
}

enum class CommercialButtonState {
    DEFAULT, LOADING, DISABLED, DANGER
}

@Composable
fun CommercialActionButton(
    text: String,
    palette: Op12ThemePalette,
    modifier: Modifier = Modifier,
    state: CommercialButtonState = CommercialButtonState.DEFAULT,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val enabled = state == CommercialButtonState.DEFAULT || state == CommercialButtonState.DANGER
    val bgColor = when (state) {
        CommercialButtonState.DANGER -> palette.accentRose
        CommercialButtonState.DISABLED -> palette.textMuted.copy(alpha = 0.25f)
        else -> palette.accentCyan
    }
    val fgColor = if (state == CommercialButtonState.DISABLED) palette.textMuted else Color.Black
    Button(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        enabled = enabled,
        shape = RoundedCornerShape(Op12Tokens.RadiusMd),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = bgColor,
            contentColor = fgColor,
            disabledContainerColor = palette.textMuted.copy(alpha = 0.20f),
            disabledContentColor = palette.textMuted
        ),
        modifier = modifier
            .heightIn(min = Op12Tokens.MinTouchTarget)
            .semantics { contentDescription = text }
    ) {
        if (state == CommercialButtonState.LOADING) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = palette.accentCyan
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun StatusPillBadge(
    label: String,
    accent: Color,
    palette: Op12ThemePalette,
    pulse: Boolean = false,
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "pillPulse")
    val dotScale by inf.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            tween(1100, easing = FastOutSlowInEasing),
            RepeatMode.Reverse
        ),
        label = "dotScale"
    )
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(Op12Tokens.RadiusPill))
            .background(accent.copy(alpha = if (palette.isDark) 0.18f else 0.12f))
            .border(
                0.75.dp,
                accent.copy(alpha = 0.45f),
                RoundedCornerShape(Op12Tokens.RadiusPill)
            )
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .scale(if (pulse) dotScale else 1f)
                .clip(CircleShape)
                .background(accent)
        )
        Text(
            text = label,
            style = Op12Tokens.TabularMetricStyle.copy(fontSize = 11.sp, color = accent),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SkeletonShimmerBox(
    palette: Op12ThemePalette,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = Op12Tokens.RadiusMd
) {
    val inf = rememberInfiniteTransition(label = "shimmer")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(1200, easing = LinearEasing),
            RepeatMode.Restart
        ),
        label = "shimmerPhase"
    )
    val brush = Brush.linearGradient(
        colors = listOf(
            palette.shimmerBase,
            palette.shimmerHighlight,
            palette.shimmerBase
        ),
        start = Offset(phase * 400f - 200f, 0f),
        end = Offset(phase * 400f + 200f, 200f)
    )
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(brush)
    )
}

@Composable
fun EmptyOrErrorStateCard(
    title: String,
    subtitle: String,
    iconType: VectorIconType,
    palette: Op12ThemePalette,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    LiquidGlassCard(palette = palette, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (iconType == VectorIconType.EMPTY_RADAR) {
                Op12VectorArt.EmptyStateIllustration(palette = palette)
            } else {
                Op12VectorArt.StatusVectorIcon(
                    type = iconType,
                    palette = palette,
                    modifier = Modifier.size(44.dp)
                )
            }
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
            Text(subtitle, fontSize = 12.5.sp, color = palette.textSecondary)
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(4.dp))
                CommercialActionButton(
                    text = actionLabel,
                    palette = palette,
                    onClick = onAction
                )
            }
        }
    }
}

@Composable
fun StaggeredEntrance(
    index: Int,
    content: @Composable () -> Unit
) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    AnimatedVisibility(
        visible = shown,
        enter = fadeIn(
            tween(240, delayMillis = (index.coerceAtMost(8)) * 35)
        ) + slideInVertically(
            tween(260, delayMillis = (index.coerceAtMost(8)) * 35)
        ) { it / 6 }
    ) {
        content()
    }
}

@Composable
fun AdaptiveTwoPaneLayout(
    modifier: Modifier = Modifier,
    pane1: @Composable () -> Unit,
    pane2: @Composable () -> Unit
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val isExpanded = maxWidth >= 680.dp
        if (isExpanded) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) { pane1() }
                Box(modifier = Modifier.weight(1f)) { pane2() }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                pane1()
                pane2()
            }
        }
    }
}

object LocaleUnitFormatter {
    fun formatTimestamp(epochSec: Long, isEnglish: Boolean = false): String {
        if (epochSec <= 0L) return if (isEnglish) "Permanent" else "永久"
        val pattern = if (isEnglish) "yyyy-MM-dd HH:mm" else "MM月dd日 HH:mm"
        val sdf = SimpleDateFormat(pattern, Locale.getDefault())
        sdf.timeZone = TimeZone.getDefault()
        return sdf.format(Date(epochSec * 1000L))
    }

    fun formatTemp(celsius: Float, useFahrenheit: Boolean = false): String {
        return if (useFahrenheit) {
            String.format(Locale.US, "%.1f°F", celsius * 9f / 5f + 32f)
        } else {
            String.format(Locale.US, "%.1f°C", celsius)
        }
    }

    fun formatFreq(khz: Long): String {
        return if (khz >= 1_000_000L) {
            String.format(Locale.US, "%.2f GHz", khz / 1_000_000f)
        } else {
            "${khz / 1000L} MHz"
        }
    }
}
