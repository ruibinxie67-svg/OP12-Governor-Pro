package com.op12.governor

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Build
import android.os.Debug
import android.os.SystemClock
import android.provider.Settings
import android.util.Base64
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

private const val DEFAULT_OTA_APK_URL =
    "https://github.com/ruibinxie67-svg/OP12-Governor-Pro/releases/latest/download/OP12-Governor-Pro.apk"

data class CloudPolicy(
    val minVersionCode: Int = 400,
    val latestVersionCode: Int = 400,
    val latestVersionName: String = "4.0.0",
    val updateUrl: String = DEFAULT_OTA_APK_URL,
    val changelog: String = "",
    val announcement: String = "",
    val maintenanceMode: Boolean = false,
    val maintenanceMsg: String = "",
    val revokedMachines: Set<String> = emptySet(),
    val revokedNonces: Set<String> = emptySet()
)

data class CloudStatus(
    val checking: Boolean = false,
    val online: Boolean = false,
    val netSyncTimeSec: Long = 0L,
    val netSyncElapsedMs: Long = 0L,
    val timeSource: String = "",
    val policy: CloudPolicy = CloudPolicy(),
    val error: String = ""
) {
    fun currentNetTimeSec(): Long {
        if (!online || netSyncTimeSec <= 0L) return 0L
        val deltaSec = ((SystemClock.elapsedRealtime() - netSyncElapsedMs).coerceAtLeast(0L)) / 1000L
        return netSyncTimeSec + deltaSec
    }

    fun forceUpdateRequired(): Boolean = online && BuildConfig.VERSION_CODE < policy.minVersionCode
    fun optionalUpdateAvailable(): Boolean = online && BuildConfig.VERSION_CODE < policy.latestVersionCode
}

data class LicenseInfo(
    val valid: Boolean = false,
    val permanent: Boolean = false,
    val expiresAtSec: Long = 0L,
    val nonce: String = "",
    val tierLabel: String = "",
    val error: String = ""
) {
    fun isExpiredAt(nowSec: Long): Boolean {
        if (!valid || permanent) return false
        return nowSec <= 0L || nowSec >= expiresAtSec
    }
}

object SecurityShield {
    private val HOOK_MARKERS = listOf("frida", "xposed", "lsposed", "edxposed", "substrate", "gadget")

    fun detectThreat(ctx: Context): String? {
        if ((ctx.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            return "检测到异常调试环境，安全保护已拦截"
        }
        if (Debug.isDebuggerConnected() || Debug.waitingForDebugger()) {
            return "检测到附加调试器，安全保护已拦截"
        }
        runCatching {
            val status = File("/proc/self/status").readText()
            val tracerLine = status.lineSequence().firstOrNull { it.startsWith("TracerPid:") }
            val pid = tracerLine?.substringAfter(":")?.trim()?.toIntOrNull() ?: 0
            if (pid != 0) return "检测到进程追踪注入 (TracerPid=$pid)"
        }
        runCatching {
            val maps = File("/proc/self/maps").readText().lowercase()
            val hit = HOOK_MARKERS.firstOrNull { it in maps }
            if (hit != null) return "检测到内存 Hook 框架 ($hit)"
        }
        return null
    }
}

object LicenseGuard {
    private const val PREF_NAME = "op12_gov_vault_v4"
    private const val KEY_LICENSE = "license_token"
    private const val KEY_ONBOARDED = "onboarded_v4"

    private val PUB_MASK = intArrayOf(0x5A, 0x3C, 0xA7, 0x91, 0x4E, 0xC3, 0x77, 0x29)
    private val PUB_OBF = intArrayOf(
        0x17, 0x7A, 0xCC, 0xE6, 0x0B, 0xB4, 0x3E, 0x62, 0x31, 0x57, 0xCD, 0xFA, 0x0F, 0xAE, 0x34, 0x19,
        0x1B, 0x7D, 0xE6, 0xC8, 0x17, 0x8A, 0x3E, 0x62, 0x31, 0x57, 0xCD, 0xFA, 0x0F, 0x82, 0x36, 0x4A,
        0x1E, 0x7B, 0xE2, 0xC4, 0x1B, 0x99, 0x2D, 0x7E, 0x6B, 0x44, 0x96, 0xE1, 0x25, 0xAB, 0x0F, 0x6C,
        0x02, 0x08, 0xCE, 0xBA, 0x20, 0xF3, 0x47, 0x61, 0x12, 0x49, 0x9D, 0xFF, 0x04, 0xB4, 0x0E, 0x66,
        0x3C, 0x5A, 0xF6, 0xDC, 0x7D, 0xF6, 0x38, 0x5A, 0x36, 0x5D, 0xD2, 0xC5, 0x0F, 0x9D, 0x22, 0x7B,
        0x11, 0x5F, 0xCE, 0xCF, 0x0F, 0x9E, 0x0E, 0x4A, 0x2D, 0x01, 0x9A
    )

    private val HMAC_SECRET = "OP12#Gov!2026_ECDSA_Vault".toByteArray(Charsets.UTF_8)

    private fun decodePubKeyB64(): String {
        val out = CharArray(PUB_OBF.size)
        for (i in PUB_OBF.indices) {
            out[i] = (PUB_OBF[i] xor PUB_MASK[i % PUB_MASK.size]).toChar()
        }
        return String(out)
    }

    fun isOnboarded(ctx: Context): Boolean =
        ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getBoolean(KEY_ONBOARDED, false)

    fun setOnboarded(ctx: Context, done: Boolean) {
        ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit().putBoolean(KEY_ONBOARDED, done).apply()
    }

    fun getMachineCode(ctx: Context): String {
        val androidId = runCatching {
            Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull().orEmpty()
        val fp = listOf(
            androidId,
            Build.BRAND,
            Build.MODEL,
            Build.DEVICE,
            Build.BOARD,
            Build.HARDWARE,
            Build.FINGERPRINT
        ).joinToString("|")
        val sha = MessageDigest.getInstance("SHA-256").digest(fp.toByteArray(Charsets.UTF_8))
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(HMAC_SECRET, "HmacSHA256"))
        val digest = mac.doFinal(sha)
        val hex = digest.joinToString("") { "%02X".format(it) }.take(12)
        val chk = "%02X".format((digest[15].toInt() and 0xFF) xor (digest[31].toInt() and 0xFF))
        return "OP12-${hex.substring(0, 4)}-${hex.substring(4, 8)}-${hex.substring(8, 12)}-$chk"
    }

    fun buildDeviceApplyCode(
        ctx: Context,
        socModel: String,
        gpuModel: String,
        kernelVer: String
    ): String {
        val obj = JSONObject().apply {
            put("mc", getMachineCode(ctx))
            put("brand", Build.BRAND)
            put("model", Build.MODEL)
            put("android", Build.VERSION.RELEASE)
            put("soc", socModel)
            put("gpu", gpuModel)
            put("kernel", kernelVer.take(64))
            put("appVer", BuildConfig.VERSION_NAME)
        }
        val b64 = Base64.encodeToString(
            obj.toString().toByteArray(Charsets.UTF_8),
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )
        return "DEV1.$b64"
    }

    fun formatCountdown(info: LicenseInfo, nowSec: Long): String {
        if (!info.valid) return "未激活"
        if (info.permanent) return "永久授权 · 终身有效"
        if (nowSec <= 0L) return "正在同步时间..."
        val rem = info.expiresAtSec - nowSec
        if (rem <= 0L) return "已到期"
        val days = rem / 86400L
        val hrs = (rem % 86400L) / 3600L
        val mins = (rem % 3600L) / 60L
        val secs = rem % 60L
        return if (days > 0L) {
            String.format("剩余 %d天 %02d:%02d:%02d", days, hrs, mins, secs)
        } else if (hrs > 0L) {
            String.format("剩余 %02d:%02d:%02d", hrs, mins, secs)
        } else {
            String.format("剩余 %02d:%02d", mins, secs)
        }
    }

    fun inspectSavedLicense(ctx: Context, cloudStatus: CloudStatus): LicenseInfo {
        val netTime = cloudStatus.currentNetTimeSec()
        if (!cloudStatus.online || netTime <= 0L) {
            return LicenseInfo(valid = false, error = "需要联网后方可校对授权")
        }
        val saved = ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LICENSE, "")
            ?.trim()
            .orEmpty()
        if (saved.isEmpty()) {
            return LicenseInfo(valid = false, error = "未激活")
        }
        val mc = getMachineCode(ctx).uppercase()
        if (mc in cloudStatus.policy.revokedMachines) {
            return LicenseInfo(valid = false, error = "该设备已被管理员停用")
        }
        val info = verifyToken(saved, mc, netTime)
        if (info.nonce.isNotEmpty() && info.nonce.uppercase() in cloudStatus.policy.revokedNonces) {
            return LicenseInfo(valid = false, error = "该卡密已被管理员作废")
        }
        return info
    }

    fun activateWithCode(ctx: Context, licenseInput: String, cloudStatus: CloudStatus): LicenseInfo {
        val netTime = cloudStatus.currentNetTimeSec()
        if (!cloudStatus.online || netTime <= 0L) {
            return LicenseInfo(valid = false, error = "未检测到可用网络，无法验证注册码")
        }
        val mc = getMachineCode(ctx).uppercase()
        if (mc in cloudStatus.policy.revokedMachines) {
            return LicenseInfo(valid = false, error = "该设备已被管理员封禁，无法激活")
        }
        val clean = licenseInput.trim()
        if (clean.isEmpty()) {
            return LicenseInfo(valid = false, error = "请先输入或粘贴注册码")
        }
        val info = verifyToken(clean, mc, netTime)
        if (info.nonce.isNotEmpty() && info.nonce.uppercase() in cloudStatus.policy.revokedNonces) {
            return LicenseInfo(valid = false, error = "该卡密已被管理员吊销，禁止激活")
        }
        if (info.valid) {
            ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_LICENSE, clean)
                .apply()
        }
        return info
    }

    fun revokeLicense(ctx: Context) {
        ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_LICENSE)
            .apply()
    }

    private fun verifyToken(token: String, machineCode: String, nowNetSec: Long): LicenseInfo {
        if (token.startsWith("V1.")) {
            return runCatching {
                val parts = token.split(".")
                if (parts.size != 3) return LicenseInfo(valid = false, error = "卡密格式错误")
                val payloadBytes = Base64.decode(parts[1], Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
                val sigBytes = Base64.decode(parts[2], Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
                if (!verifyEcdsa(payloadBytes, sigBytes)) {
                    return LicenseInfo(valid = false, error = "卡密数字签名无效")
                }
                val fields = String(payloadBytes, Charsets.UTF_8).split("|")
                if (fields.size != 3 || fields[0] != "OP12") {
                    return LicenseInfo(valid = false, error = "卡密载荷非法")
                }
                val nonce = fields[1].trim()
                val expSec = fields[2].trim().toLongOrNull()
                    ?: return LicenseInfo(valid = false, error = "卡密时间参数损坏")
                if (expSec == 0L) {
                    return LicenseInfo(
                        valid = true,
                        permanent = true,
                        expiresAtSec = 0L,
                        nonce = nonce,
                        tierLabel = "永久授权卡"
                    )
                }
                if (nowNetSec >= expSec) {
                    return LicenseInfo(valid = false, error = "该卡密已过期，请联系管理员续费")
                }
                LicenseInfo(
                    valid = true,
                    permanent = false,
                    expiresAtSec = expSec,
                    nonce = nonce,
                    tierLabel = "计时授权卡"
                )
            }.getOrElse { LicenseInfo(valid = false, error = "卡密解析失败") }
        }

        val sigOk = runCatching {
            val sigBytes = Base64.decode(token, Base64.DEFAULT)
            verifyEcdsa(machineCode.toByteArray(Charsets.UTF_8), sigBytes)
        }.getOrDefault(false)

        return if (sigOk) {
            LicenseInfo(valid = true, permanent = true, expiresAtSec = 0L, tierLabel = "一机一码永久授权")
        } else {
            LicenseInfo(valid = false, error = "注册码无效或与本机机器码不匹配")
        }
    }

    private fun verifyEcdsa(data: ByteArray, rawOrDerSig: ByteArray): Boolean {
        val pubBytes = Base64.decode(decodePubKeyB64(), Base64.DEFAULT)
        val pubKey = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(pubBytes))
        val derSig = if (rawOrDerSig.size == 64 && rawOrDerSig[0] != 0x30.toByte()) {
            raw64ToDer(rawOrDerSig)
        } else {
            rawOrDerSig
        }
        val verifier = Signature.getInstance("SHA256withECDSA")
        verifier.initVerify(pubKey)
        verifier.update(data)
        return verifier.verify(derSig)
    }

    private fun raw64ToDer(raw: ByteArray): ByteArray {
        val r = toAsn1Int(raw.copyOfRange(0, 32))
        val s = toAsn1Int(raw.copyOfRange(32, 64))
        val totalLen = 2 + r.size + 2 + s.size
        return byteArrayOf(0x30.toByte(), totalLen.toByte(), 0x02.toByte(), r.size.toByte()) +
            r + byteArrayOf(0x02.toByte(), s.size.toByte()) + s
    }

    private fun toAsn1Int(src: ByteArray): ByteArray {
        var offset = 0
        while (offset < src.size - 1 && src[offset].toInt() == 0) offset++
        val stripped = src.copyOfRange(offset, src.size)
        return if ((stripped[0].toInt() and 0x80) != 0) byteArrayOf(0x00) + stripped else stripped
    }
}

object CloudChecker {
    private val POLICY_MIRRORS = listOf(
        "https://raw.githubusercontent.com/ruibinxie67-svg/OP12-Governor-Pro/main/cloud_policy.json",
        "https://cdn.jsdelivr.net/gh/ruibinxie67-svg/OP12-Governor-Pro@main/cloud_policy.json",
        "https://fastly.jsdelivr.net/gh/ruibinxie67-svg/OP12-Governor-Pro@main/cloud_policy.json"
    )
    @Volatile
    private var preferredMirrorIdx = 0

    suspend fun syncPolicyAndTime(): CloudStatus = withContext(Dispatchers.IO) {
        var lastErr = "未检测到可用网络"
        val startIdx = preferredMirrorIdx
        val ordered = (0 until POLICY_MIRRORS.size).map { (startIdx + it) % POLICY_MIRRORS.size }
        for (idx in ordered) {
            val mirror = POLICY_MIRRORS[idx]
            val attempt = runCatching {
                val url = URL("$mirror?t=${SystemClock.elapsedRealtime()}")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 3500
                    readTimeout = 4500
                    useCaches = false
                    setRequestProperty("Cache-Control", "no-cache")
                    setRequestProperty("User-Agent", "OP12-Governor-Pro/${BuildConfig.VERSION_NAME}")
                }
                val code = conn.responseCode
                if (code !in 200..299) {
                    conn.disconnect()
                    error("HTTP $code")
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                var netSec = conn.date / 1000L
                conn.disconnect()
                var timeSource = "Cloud"
                if (netSec <= 0L) {
                    netSec = fetchFallbackNetTimeSec()
                    timeSource = "HTTPS"
                }
                if (netSec <= 0L) {
                    error("时间校验失败")
                }
                val policy = parsePolicy(body)
                CloudStatus(
                    checking = false,
                    online = true,
                    netSyncTimeSec = netSec,
                    netSyncElapsedMs = SystemClock.elapsedRealtime(),
                    timeSource = timeSource,
                    policy = policy
                )
            }
            if (attempt.isSuccess) {
                preferredMirrorIdx = idx
                return@withContext attempt.getOrThrow()
            }
            lastErr = attempt.exceptionOrNull()?.message ?: lastErr
        }
        CloudStatus(online = false, error = lastErr)
    }

    private fun fetchFallbackNetTimeSec(): Long {
        val probes = listOf(
            "https://www.baidu.com",
            "https://www.qq.com",
            "https://www.taobao.com",
            "https://cdn.jsdelivr.net",
            "https://api.github.com"
        )
        for (p in probes) {
            val sec = runCatching {
                val c = (URL(p).openConnection() as HttpURLConnection).apply {
                    requestMethod = "HEAD"
                    connectTimeout = 2500
                    readTimeout = 2500
                    useCaches = false
                }
                c.connect()
                val d = c.date / 1000L
                c.disconnect()
                d
            }.getOrDefault(0L)
            if (sec > 0L) return sec
        }
        return 0L
    }

    private fun parsePolicy(jsonText: String): CloudPolicy {
        val obj = JSONObject(jsonText)
        val machines = mutableSetOf<String>()
        obj.optJSONArray("revokedMachines")?.let { arr ->
            for (i in 0 until arr.length()) {
                arr.optString(i).trim().uppercase().takeIf { it.isNotEmpty() }?.let { machines.add(it) }
            }
        }
        val nonces = mutableSetOf<String>()
        obj.optJSONArray("revokedNonces")?.let { arr ->
            for (i in 0 until arr.length()) {
                arr.optString(i).trim().uppercase().takeIf { it.isNotEmpty() }?.let { nonces.add(it) }
            }
        }
        return CloudPolicy(
            minVersionCode = obj.optInt("minVersionCode", 400),
            latestVersionCode = obj.optInt("latestVersionCode", 400),
            latestVersionName = obj.optString("latestVersionName", "4.0.0"),
            updateUrl = obj.optString("updateUrl", DEFAULT_OTA_APK_URL).ifBlank { DEFAULT_OTA_APK_URL },
            changelog = obj.optString("changelog", ""),
            announcement = obj.optString("announcement", ""),
            maintenanceMode = obj.optBoolean("maintenanceMode", false),
            maintenanceMsg = obj.optString("maintenanceMsg", ""),
            revokedMachines = machines,
            revokedNonces = nonces
        )
    }
}

object ApkUpdater {
    suspend fun downloadAndInstall(
        ctx: Context,
        downloadUrl: String,
        onProgress: (Int) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val otaDir = File(ctx.cacheDir, "ota").apply { mkdirs() }
            val apkFile = File(otaDir, "OP12-Governor-Pro-update.apk")
            if (apkFile.exists()) apkFile.delete()

            val baseUrl = downloadUrl.ifBlank { DEFAULT_OTA_APK_URL }
            val candidates = if (baseUrl.startsWith("https://github.com/")) {
                listOf(baseUrl, "https://gh-proxy.com/$baseUrl", "https://ghfast.top/$baseUrl")
            } else {
                listOf(baseUrl)
            }
            var activeConn: HttpURLConnection? = null
            for (cand in candidates) {
                val attempt = runCatching {
                    var currentUrl = cand
                    var conn: HttpURLConnection? = null
                    for (hop in 0..5) {
                        val c = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                            instanceFollowRedirects = false
                            connectTimeout = 6000
                            readTimeout = 15000
                            setRequestProperty("User-Agent", "OP12-Governor-Pro/${BuildConfig.VERSION_NAME}")
                        }
                        val code = c.responseCode
                        if (code in 300..399) {
                            val loc = c.getHeaderField("Location") ?: error("重定向地址为空")
                            c.disconnect()
                            currentUrl = loc
                            continue
                        }
                        conn = c
                        break
                    }
                    val c = conn ?: error("重定向次数过多")
                    if (c.responseCode !in 200..299) {
                        val errCode = c.responseCode
                        c.disconnect()
                        error("HTTP $errCode")
                    }
                    c
                }
                if (attempt.isSuccess) {
                    activeConn = attempt.getOrThrow()
                    break
                }
            }
            if (activeConn == null) error("安装包下载失败，请检查网络")

            val total = activeConn.contentLengthLong
            var downloaded = 0L
            activeConn.inputStream.use { input ->
                FileOutputStream(apkFile).use { output ->
                    val buf = ByteArray(8192)
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        output.write(buf, 0, read)
                        downloaded += read
                        if (total > 0L) {
                            onProgress(((downloaded * 100L) / total).toInt().coerceIn(0, 100))
                        } else {
                            onProgress(-1)
                        }
                    }
                }
            }
            activeConn.disconnect()
            onProgress(100)

            val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", apkFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            withContext(Dispatchers.Main) {
                ctx.startActivity(intent)
            }
        }
    }
}
