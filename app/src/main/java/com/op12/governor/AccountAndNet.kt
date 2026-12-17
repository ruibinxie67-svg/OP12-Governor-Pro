package com.op12.governor

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.os.Build
import android.os.Debug
import android.os.SystemClock
import android.provider.Settings
import android.util.Base64
import androidx.core.content.FileProvider
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.concurrent.atomic.AtomicInteger
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.min
import kotlin.random.Random

private const val DEFAULT_OTA_APK_URL =
    "https://github.com/ruibinxie67-svg/OP12-Governor-Pro/releases/latest/download/OP12-Governor-Pro.apk"

private object BuiltInVault {
    private fun dec(arr: IntArray): String = buildString(arr.size) {
        for (v in arr) append((v xor 0x5A).toChar())
    }
    private val UPSTASH_URL_ENC = intArrayOf(50, 46, 46, 42, 41, 96, 117, 117, 59, 54, 63, 40, 46, 119, 61, 40, 47, 56, 45, 53, 40, 55, 119, 104, 111, 111, 105, 108, 110, 116, 47, 42, 41, 46, 59, 41, 50, 116, 51, 53)
    private val CF_WORKER_URL_ENC = intArrayOf(50, 46, 46, 42, 41, 96, 117, 117, 42, 40, 53, 47, 62, 119, 57, 50, 63, 40, 40, 35, 119, 105, 105, 59, 62, 116, 40, 47, 51, 56, 51, 52, 34, 51, 63, 108, 109, 116, 45, 53, 40, 49, 63, 40, 41, 116, 62, 63, 44)
    private val UPSTASH_TOKEN_ENC = intArrayOf(61, 11, 27, 27, 27, 27, 27, 27, 27, 119, 13, 31, 27, 27, 19, 61, 57, 30, 28, 50, 23, 104, 28, 49, 23, 13, 8, 48, 0, 13, 20, 54, 20, 32, 15, 106, 3, 32, 12, 50, 3, 13, 15, 35, 20, 14, 24, 48, 23, 48, 15, 107, 23, 30, 27, 104, 20, 32, 23, 106, 0, 27)
    private val GITEE_REPO_ENC = intArrayOf(57, 50, 53, 47, 48, 51, 42, 59, 51, 32, 50, 63, 52, 61, 50, 59, 53, 117, 53, 42, 107, 104)
    private val GITEE_TOKEN_ENC = intArrayOf(57, 59, 59, 108, 110, 111, 111, 107, 56, 99, 99, 59, 108, 104, 105, 60, 108, 56, 105, 107, 111, 62, 62, 60, 63, 110, 104, 57, 56, 107, 109, 109)

    fun upstashUrl(): String = dec(UPSTASH_URL_ENC)
    fun cfWorkerUrl(): String = dec(CF_WORKER_URL_ENC)
    fun upstashToken(): String = dec(UPSTASH_TOKEN_ENC)
    fun giteeRepo(): String = dec(GITEE_REPO_ENC)
    fun giteeToken(): String = dec(GITEE_TOKEN_ENC)
    fun giteeRawPolicyUrl(): String = "https://gitee.com/${giteeRepo()}/raw/master/cloud_policy.json"
}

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
    val revokedNonces: Set<String> = emptySet(),
    val updatedAt: Long = 0L,
    val telemetryUrl: String = "",
    val telemetryAnonKey: String = "",
    val updateEnabled: Boolean = true,
    val expOverrides: Map<String, Long> = emptyMap(),
    val pausedNonces: Set<String> = emptySet(),
    val remoteCommands: Map<String, String> = emptyMap(),
    val whitelistMachines: Set<String> = emptySet(),
    val otaRolloutPercent: Int = 100
)

data class CloudStatus(
    val checking: Boolean = false,
    val online: Boolean = false,
    val netSyncTimeSec: Long = 0L,
    val netSyncElapsedMs: Long = 0L,
    val timeSource: String = "",
    val policy: CloudPolicy = CloudPolicy(),
    val error: String = "",
    val realtimeChannelOk: Boolean = false,
    val syncLatencyMs: Long = 0L,
    val channelDetail: String = ""
) {
    fun currentNetTimeSec(): Long {
        if (netSyncTimeSec <= 0L || netSyncElapsedMs <= 0L) return 0L
        val elapsedSec = ((SystemClock.elapsedRealtime() - netSyncElapsedMs) / 1000L).coerceAtLeast(0L)
        return netSyncTimeSec + elapsedSec
    }

    fun isDeviceInOtaCanary(machineCode: String): Boolean {
        val pct = policy.otaRolloutPercent.coerceIn(0, 100)
        if (pct >= 100) return true
        val cleanMc = machineCode.trim().uppercase()
        if (cleanMc.isNotEmpty() && cleanMc in policy.whitelistMachines) return true
        if (pct <= 0 || cleanMc.isEmpty()) return false
        return (cleanMc.hashCode() and 0x7fffffff) % 100 < pct
    }

    fun forceUpdateRequired(): Boolean = online && policy.updateEnabled && BuildConfig.VERSION_CODE < policy.minVersionCode
    fun optionalUpdateAvailable(): Boolean = online && policy.updateEnabled && BuildConfig.VERSION_CODE < policy.latestVersionCode
    fun forceUpdateRequiredFor(machineCode: String): Boolean = forceUpdateRequired() && isDeviceInOtaCanary(machineCode)
    fun optionalUpdateAvailableFor(machineCode: String): Boolean = optionalUpdateAvailable() && isDeviceInOtaCanary(machineCode)
}

data class LicenseInfo(
    val valid: Boolean = false,
    val tierLabel: String = "未授权",
    val nonce: String = "",
    val token: String = "",
    val expSec: Long = 0L,
    val isMachineBound: Boolean = false,
    val error: String = ""
) {
    fun effectiveExpSec(policy: CloudPolicy?, machineCode: String = ""): Long {
        if (policy == null) return expSec
        val ov = policy.expOverrides[nonce.uppercase()] ?: policy.expOverrides[machineCode.uppercase()]
        return ov ?: expSec
    }

    fun isExpiredAt(netTimeSec: Long, policy: CloudPolicy? = null, machineCode: String = ""): Boolean {
        if (!valid) return true
        val eff = effectiveExpSec(policy, machineCode)
        if (eff == 0L) return false
        if (netTimeSec <= 0L) return false
        return netTimeSec > eff
    }

    fun formatRemaining(netTimeSec: Long, policy: CloudPolicy? = null, machineCode: String = ""): String {
        if (!valid) return "未授权"
        val eff = effectiveExpSec(policy, machineCode)
        if (eff == 0L) return "永久授权 · 公网时间已锚定"
        if (netTimeSec <= 0L) return "等待公网授时"
        val rem = eff - netTimeSec
        if (rem <= 0L) return "已过期"
        val days = rem / 86400L
        val hrs = (rem % 86400L) / 3600L
        val mins = (rem % 3600L) / 60L
        val secs = rem % 60L
        return if (days > 0) {
            String.format("剩余 %d天 %02d:%02d:%02d", days, hrs, mins, secs)
        } else if (hrs > 0) {
            String.format("剩余 %02d:%02d:%02d", hrs, mins, secs)
        } else {
            String.format("剩余 %02d:%02d", mins, secs)
        }
    }
}

object SecurityShield {
    fun detectThreat(ctx: Context): String? {
        if (Debug.isDebuggerConnected() || Debug.waitingForDebugger()) {
            return "检测到调试器连接"
        }
        if ((ctx.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0 && !BuildConfig.DEBUG) {
            return "检测到可调试标记篡改"
        }
        val tracerPid = runCatching {
            File("/proc/self/status").readLines()
                .firstOrNull { it.startsWith("TracerPid:") }
                ?.substringAfter(":")?.trim()?.toIntOrNull() ?: 0
        }.getOrDefault(0)
        if (tracerPid > 0) {
            return "检测到进程被外部 Tracer($tracerPid) 附加"
        }
        val badHooks = listOf("frida", "gadget", "substrate")
        val hookFound = runCatching {
            File("/proc/self/maps").bufferedReader().useLines { lines ->
                lines.firstOrNull { line ->
                    val low = line.lowercase()
                    badHooks.any { low.contains(it) }
                }
            }
        }.getOrNull()
        if (hookFound != null) {
            return "检测到内存 Hook 注入框架"
        }
        return null
    }
}

object LicenseGuard {
    private const val PREF_NAME = "op12_gov_license_v4"
    private const val KEY_SIG = "ecdsa_license_token"
    private const val KEY_ONBOARDED = "onboarded_v4"
    private const val KEY_TELEM_URL = "cached_telemetry_url"
    private const val KEY_TELEM_KEY = "cached_telemetry_key"

    private val PUB_MASK = intArrayOf(0x5A, 0x3C, 0xA7, 0x91, 0x4E, 0xC3, 0x77, 0x29)
    private val PUB_ENC = intArrayOf(
        106, 101, 151, 130, 72, 196, 93, 175, 18, 242, 154, 147, 79, 197, 127, 3,
        220, 116, 105, 172, 77, 194, 112, 42, 24, 60, 163, 192, 219, 117, 160, 52,
        115, 172, 82, 96, 1, 28, 155, 50, 22, 59, 72, 143, 56, 92, 120, 115,
        213, 18, 3, 180, 194, 229, 71, 197, 241, 7, 202, 244, 62, 143, 101, 172,
        21, 182, 147, 185, 211, 106, 104, 239, 186, 204, 14, 184, 220, 53, 28, 210,
        50, 133, 33, 235, 5, 31, 236, 244, 49, 107, 100
    )

    private fun decodePubKeyBytes(): ByteArray {
        val out = ByteArray(PUB_ENC.size)
        for (i in PUB_ENC.indices) {
            out[i] = (PUB_ENC[i] xor PUB_MASK[i % PUB_MASK.size]).toByte()
        }
        return out
    }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun isOnboarded(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_ONBOARDED, false)

    fun setOnboarded(ctx: Context, done: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_ONBOARDED, done).apply()
    }

    fun getCachedTelemetry(ctx: Context): Pair<String, String> {
        val p = prefs(ctx)
        return (p.getString(KEY_TELEM_URL, "") ?: "") to (p.getString(KEY_TELEM_KEY, "") ?: "")
    }

    fun saveCachedTelemetry(ctx: Context, url: String, key: String) {
        if (url.isNotBlank()) {
            prefs(ctx).edit()
                .putString(KEY_TELEM_URL, url.trim())
                .putString(KEY_TELEM_KEY, key.trim())
                .apply()
        }
    }

    @SuppressLint("HardwareIds")
    fun getMachineCode(ctx: Context): String {
        val aid = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ANDROID_ID) ?: "0000"
        val soc = if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL else "unknown"
        val raw = "OP12V4|$aid|${Build.BOARD}|${Build.HARDWARE}|${Build.MODEL}|${Build.BRAND}|${Build.DEVICE}|$soc|${Build.FINGERPRINT}"
        val mac = Mac.getInstance("HmacSHA256").apply {
            init(SecretKeySpec("OP12-HW-GUARD-SALT-2026".toByteArray(), "HmacSHA256"))
        }.doFinal(raw.toByteArray())
        val hex = mac.joinToString("") { "%02X".format(it) }.take(14)
        return "OP12-${hex.substring(0, 4)}-${hex.substring(4, 8)}-${hex.substring(8, 12)}-${hex.substring(12, 14)}"
    }

    fun buildDeviceApplyCode(ctx: Context, socName: String = "", gpuName: String = "", kernelVer: String = ""): String {
        val mc = getMachineCode(ctx)
        val soc = socName.ifBlank { if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL else Build.HARDWARE }
        val json = JSONObject().apply {
            put("mc", mc)
            put("brand", Build.MANUFACTURER)
            put("model", Build.MODEL)
            put("device", Build.DEVICE)
            put("android", Build.VERSION.RELEASE)
            put("sdk", Build.VERSION.SDK_INT)
            put("soc", soc)
            put("gpu", gpuName.ifBlank { "Adreno/Mali" })
            put("kernel", kernelVer.ifBlank { System.getProperty("os.version") ?: "--" })
            put("appVer", BuildConfig.VERSION_NAME)
            put("appCode", BuildConfig.VERSION_CODE)
        }
        val b64 = Base64.encodeToString(json.toString().toByteArray(Charsets.UTF_8), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        return "DEV1.$b64"
    }

    fun inspectSavedLicense(ctx: Context, cloudStatus: CloudStatus): LicenseInfo {
        val netTime = cloudStatus.currentNetTimeSec()
        if (!cloudStatus.online || netTime <= 0L) {
            return LicenseInfo(valid = false, error = "等待公网授时校验")
        }
        val saved = prefs(ctx).getString(KEY_SIG, null) ?: return LicenseInfo(valid = false, error = "未激活")
        val info = verifyToken(ctx, saved, netTime)
        if (!info.valid) {
            revokeLicense(ctx)
            return info
        }
        val mc = getMachineCode(ctx).uppercase()
        if (mc in cloudStatus.policy.revokedMachines) {
            return LicenseInfo(valid = false, nonce = info.nonce, error = "本设备机器码已被管理员禁用（卡密本身未作废）")
        }
        if (info.nonce.isNotEmpty() && info.nonce.uppercase() in cloudStatus.policy.revokedNonces) {
            revokeLicense(ctx)
            return LicenseInfo(valid = false, error = "该卡密已停用/作废（本机未受封禁，可更换其他卡密）")
        }
        if (info.nonce.isNotEmpty() && info.nonce.uppercase() in cloudStatus.policy.pausedNonces) {
            return LicenseInfo(valid = false, nonce = info.nonce, error = "该卡密已暂停计时（本机未受封禁，请联系恢复或更换卡密）")
        }
        return info
    }

    fun activateWithCode(ctx: Context, licenseInput: String, cloudStatus: CloudStatus): LicenseInfo {
        val netTime = cloudStatus.currentNetTimeSec()
        if (!cloudStatus.online || netTime <= 0L) {
            return LicenseInfo(valid = false, error = "公网时间未同步，拒绝离线激活")
        }
        val mc = getMachineCode(ctx).uppercase()
        if (mc in cloudStatus.policy.revokedMachines) {
            return LicenseInfo(valid = false, error = "本设备机器码已被管理员云端拉黑")
        }
        val clean = licenseInput.trim().replace(Regex("""[\s\u200B-\u200D\uFEFF\u3000]+"""), "")
        if (clean.length < 20) {
            return LicenseInfo(valid = false, error = "注册码格式无效")
        }
        val info = verifyToken(ctx, clean, netTime)
        if (!info.valid) return info
        if (info.nonce.isNotEmpty() && info.nonce.uppercase() in cloudStatus.policy.revokedNonces) {
            return LicenseInfo(valid = false, error = "该卡密已停用/作废（本机未受封禁，请更换卡密）")
        }
        if (info.nonce.isNotEmpty() && info.nonce.uppercase() in cloudStatus.policy.pausedNonces) {
            return LicenseInfo(valid = false, error = "该卡密当前处于暂停状态，暂无法激活")
        }
        prefs(ctx).edit().putString(KEY_SIG, clean).commit()
        return info
    }

    fun revokeLicense(ctx: Context) {
        prefs(ctx).edit().remove(KEY_SIG).apply()
    }

    private fun verifyToken(ctx: Context, token: String, netTimeSec: Long): LicenseInfo {
        if (token.startsWith("V1.")) {
            val parts = token.split(".")
            if (parts.size != 3) return LicenseInfo(error = "卡密格式错误")
            val payloadBytes = runCatching { Base64.decode(parts[1], Base64.URL_SAFE or Base64.NO_WRAP) }.getOrNull()
                ?: return LicenseInfo(error = "卡密载荷损坏")
            val fields = String(payloadBytes, Charsets.UTF_8).split("|")
            if (fields.size < 3 || fields[0] != "OP12") {
                return LicenseInfo(error = "卡密标识无效")
            }
            val nonce = fields[1].trim()
            val expSec = fields[2].toLongOrNull() ?: -1L
            if (expSec < 0L) return LicenseInfo(error = "有效期格式错误")
            if (expSec > 0L && netTimeSec > expSec) {
                return LicenseInfo(error = "该注册码已过期（公网时间核验）")
            }
            if (!verifyRawOrDer(payloadBytes, parts[2], urlSafe = true)) {
                return LicenseInfo(error = "ECDSA 验签失败，注册码无效")
            }
            val tier = if (expSec == 0L) "永久通用卡" else "限时通用卡"
            return LicenseInfo(valid = true, tierLabel = tier, nonce = nonce, token = token, expSec = expSec, isMachineBound = false)
        }

        val mc = getMachineCode(ctx)
        return if (verifyRawOrDer(mc.toByteArray(Charsets.UTF_8), token, urlSafe = false)) {
            LicenseInfo(valid = true, tierLabel = "一机一码永久授权", nonce = "", token = token, expSec = 0L, isMachineBound = true)
        } else {
            LicenseInfo(error = "ECDSA 公钥验签失败，注册码无效")
        }
    }

    private fun verifyRawOrDer(data: ByteArray, sigB64: String, urlSafe: Boolean): Boolean {
        return runCatching {
            val pubKey = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(decodePubKeyBytes()))
            val flags = if (urlSafe) (Base64.URL_SAFE or Base64.NO_WRAP) else Base64.DEFAULT
            val rawSig = Base64.decode(sigB64, flags)
            val derSig = if (rawSig.size == 64) rawP1363ToDer(rawSig) else rawSig
            val verifier = Signature.getInstance("SHA256withECDSA")
            verifier.initVerify(pubKey)
            verifier.update(data)
            verifier.verify(derSig)
        }.getOrElse { false }
    }

    private fun rawP1363ToDer(raw: ByteArray): ByteArray {
        val r = toAsn1Int(raw.copyOfRange(0, 32))
        val s = toAsn1Int(raw.copyOfRange(32, 64))
        val totalLen = 2 + r.size + 2 + s.size
        val out = ByteArray(2 + totalLen)
        var i = 0
        out[i++] = 0x30
        out[i++] = totalLen.toByte()
        out[i++] = 0x02
        out[i++] = r.size.toByte()
        System.arraycopy(r, 0, out, i, r.size); i += r.size
        out[i++] = 0x02
        out[i++] = s.size.toByte()
        System.arraycopy(s, 0, out, i, s.size)
        return out
    }

    private fun toAsn1Int(src: ByteArray): ByteArray {
        var offset = 0
        while (offset < src.size - 1 && src[offset].toInt() == 0) offset++
        val stripped = src.copyOfRange(offset, src.size)
        return if ((stripped[0].toInt() and 0x80) != 0) byteArrayOf(0x00) + stripped else stripped
    }
}

object CloudChecker {
    init {
        System.setProperty("http.keepAlive", "true")
        System.setProperty("http.maxConnections", "16")
    }

    private val bgScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val POLICY_MIRRORS = listOf(
        BuiltInVault.giteeRawPolicyUrl(),
        "https://ghfast.top/https://raw.githubusercontent.com/ruibinxie67-svg/OP12-Governor-Pro/main/cloud_policy.json",
        "https://gh-proxy.com/https://raw.githubusercontent.com/ruibinxie67-svg/OP12-Governor-Pro/main/cloud_policy.json",
        "https://mirror.ghproxy.com/https://raw.githubusercontent.com/ruibinxie67-svg/OP12-Governor-Pro/main/cloud_policy.json",
        "https://cdn.jsdelivr.net/gh/ruibinxie67-svg/OP12-Governor-Pro@main/cloud_policy.json",
        "https://fastly.jsdelivr.net/gh/ruibinxie67-svg/OP12-Governor-Pro@main/cloud_policy.json",
        "https://raw.githubusercontent.com/ruibinxie67-svg/OP12-Governor-Pro/main/cloud_policy.json"
    )
    @Volatile
    private var lastAppliedUpdatedAt = 0L

    private fun splitChannels(urls: String, keys: String): List<Pair<String, String>> {
        val uList = urls.split('|', ',', '\n').map { it.trim().trimEnd('/') }.filter { it.isNotEmpty() }
        val kList = keys.split('|', ',', '\n').map { it.trim() }
        if (uList.isEmpty()) return emptyList()
        return uList.mapIndexed { idx, u ->
            val k = kList.getOrNull(idx)?.takeIf { it.isNotEmpty() } ?: kList.firstOrNull().orEmpty()
            u to k
        }
    }

    private fun isUpstash(url: String): Boolean {
        val u = url.trim()
        return u.contains("upstash.io", ignoreCase = true) || u.contains("workers.dev", ignoreCase = true)
    }

    private fun mergeBuiltInChannels(urls: String, keys: String): List<Pair<String, String>> {
        val base = splitChannels(urls, keys).toMutableList()
        val seen = base.map { it.first.lowercase() }.toMutableSet()
        val builtIns = listOf(
            BuiltInVault.upstashUrl() to BuiltInVault.upstashToken(),
            BuiltInVault.cfWorkerUrl() to BuiltInVault.upstashToken(),
            "gitee://${BuiltInVault.giteeRepo()}" to BuiltInVault.giteeToken()
        )
        builtIns.forEach { (u, k) ->
            if (u.lowercase() !in seen) {
                base.add(u to k)
                seen.add(u.lowercase())
            }
        }
        return base
    }

    private fun giteeParse(url: String): Pair<String, String>? {
        val clean = url.trim()
        if (!clean.startsWith("gitee://", ignoreCase = true)) return null
        val parts = clean.substring(8).trim('/').split('/')
        if (parts.size < 2) return null
        return parts[0] to parts[1]
    }

    private fun fetchUpstashPolicySync(baseUrl: String, token: String): CloudPolicy? {
        if (!isUpstash(baseUrl) || token.isBlank()) return null
        return runCatching {
            val cleanBase = baseUrl.trim().trimEnd('/')
            val conn = (URL(cleanBase).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 1800
                readTimeout = 2200
                setRequestProperty("Authorization", "Bearer ${token.trim()}")
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            val cmd = JSONArray().apply { put("GET"); put("op12_policy") }
            conn.outputStream.use { it.write(cmd.toString().toByteArray(Charsets.UTF_8)) }
            if (conn.responseCode !in 200..299) {
                conn.disconnect()
                return@runCatching null
            }
            val raw = conn.inputStream.bufferedReader().readText()
            conn.disconnect()
            val policyJson = JSONObject(raw).optString("result", "")
            if (policyJson.isBlank() || policyJson == "null") return@runCatching null
            parsePolicy(policyJson)
        }.getOrNull()
    }

    private suspend fun raceMirrorsFast(ctx: Context? = null): Triple<CloudPolicy, Long, String>? = coroutineScope {
        val candidates = POLICY_MIRRORS.filter { CloudCircuitRegistry.canAttempt(it) }.ifEmpty { POLICY_MIRRORS }
        val winner = CompletableDeferred<Triple<CloudPolicy, Long, String>?>()
        val remaining = AtomicInteger(candidates.size)
        val jobs = candidates.map { mirror ->
            launch(Dispatchers.IO) {
                val tStart = System.currentTimeMillis()
                val res = runCatching {
                    val cachedEtag = CloudCircuitRegistry.getEtag(mirror)
                    val url = URL(mirror)
                    val conn = (url.openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 1800
                        readTimeout = 2200
                        useCaches = false
                        setRequestProperty("Cache-Control", "no-cache")
                        setRequestProperty("User-Agent", "OP12-Governor-Pro/${BuildConfig.VERSION_NAME}")
                        if (!cachedEtag.isNullOrBlank()) {
                            setRequestProperty("If-None-Match", cachedEtag)
                        }
                    }
                    val code = conn.responseCode
                    val sec = conn.date / 1000L
                    if (code == HttpURLConnection.HTTP_NOT_MODIFIED) {
                        val cachedBody = CloudCircuitRegistry.getCachedBody(mirror)
                        conn.disconnect()
                        if (!cachedBody.isNullOrBlank()) {
                            CloudCircuitRegistry.recordSuccess(mirror, System.currentTimeMillis() - tStart, is304 = true)
                            ctx?.let { QuotaBudgetManager.recordRequest(it, savedBy304 = true) }
                            return@runCatching Triple(parsePolicy(cachedBody), sec, "Cloud-304")
                        }
                        error("304无本地缓存")
                    }
                    if (code !in 200..299) {
                        conn.disconnect()
                        error("HTTP $code")
                    }
                    val etag = conn.getHeaderField("ETag")
                    val body = conn.inputStream.bufferedReader().readText()
                    conn.disconnect()
                    val parsed = parsePolicy(body)
                    if (parsed.updatedAt > 0L && parsed.updatedAt < lastAppliedUpdatedAt) {
                        error("CDN缓存版本过旧")
                    }
                    CloudCircuitRegistry.saveConditionalResponse(mirror, etag, body)
                    CloudCircuitRegistry.recordSuccess(mirror, System.currentTimeMillis() - tStart, is304 = false)
                    ctx?.let { QuotaBudgetManager.recordRequest(it, savedBy304 = false) }
                    Triple(parsed, sec, "Cloud")
                }
                if (res.isSuccess) {
                    winner.complete(res.getOrThrow())
                } else {
                    CloudCircuitRegistry.recordFailure(mirror)
                    if (remaining.decrementAndGet() == 0) {
                        winner.complete(null)
                    }
                }
            }
        }
        val result = winner.await()
        jobs.forEach { it.cancel() }
        result
    }

    suspend fun syncPolicyAndTime(ctx: Context? = null): CloudStatus = withContext(Dispatchers.IO) {
        val t0 = System.currentTimeMillis()
        val cached = ctx?.let { LicenseGuard.getCachedTelemetry(it) }
        val cachedUrl = cached?.first ?: ""
        val cachedKey = cached?.second ?: ""
        val cachedChannels = mergeBuiltInChannels(cachedUrl, cachedKey)

        // Race Upstash cached policy + All GitHub/CDN mirrors + China Net Time in PARALLEL!
        coroutineScope {
            val upstashFastJob = async {
                val upChannels = cachedChannels.filter { isUpstash(it.first) && it.second.isNotBlank() }
                if (upChannels.isEmpty()) return@async null
                val winner = CompletableDeferred<CloudPolicy?>()
                val rem = AtomicInteger(upChannels.size)
                val jobs = upChannels.map { (u, k) ->
                    launch(Dispatchers.IO) {
                        val hit = fetchUpstashPolicySync(u, k)
                        if (hit != null) winner.complete(hit)
                        else if (rem.decrementAndGet() == 0) winner.complete(null)
                    }
                }
                val res = winner.await()
                jobs.forEach { it.cancel() }
                res
            }
            val timeFastJob = async { fetchFallbackNetTimeSecFast() }
            val mirrorRaceJob = async { raceMirrorsFast(ctx) }

            val upstashFast = upstashFastJob.await()
            if (upstashFast != null) {
                mirrorRaceJob.cancel()
                val netSec = timeFastJob.await()
                if (netSec > 0L) {
                    if (upstashFast.updatedAt > lastAppliedUpdatedAt) {
                        lastAppliedUpdatedAt = upstashFast.updatedAt
                    }
                    val finalUrl = upstashFast.telemetryUrl.ifBlank { cachedUrl }
                    val finalKey = upstashFast.telemetryAnonKey.ifBlank { cachedKey }
                    if (ctx != null && finalUrl.isNotBlank()) {
                        LicenseGuard.saveCachedTelemetry(ctx, finalUrl, finalKey)
                    }
                    return@coroutineScope CloudStatus(
                        checking = false,
                        online = true,
                        netSyncTimeSec = netSec,
                        netSyncElapsedMs = SystemClock.elapsedRealtime(),
                        timeSource = "Upstash",
                        policy = upstashFast.copy(telemetryUrl = finalUrl, telemetryAnonKey = finalKey),
                        realtimeChannelOk = true,
                        syncLatencyMs = System.currentTimeMillis() - t0
                    )
                }
            }

            val mirrorHit = mirrorRaceJob.await()
            val githubPolicy = mirrorHit?.first
            var netSec = mirrorHit?.second ?: 0L
            var timeSource = mirrorHit?.third ?: "Cloud"

            val activeTelemUrl = githubPolicy?.telemetryUrl?.ifBlank { cachedUrl } ?: cachedUrl
            val activeTelemKey = githubPolicy?.telemetryAnonKey?.ifBlank { cachedKey } ?: cachedKey
            if (ctx != null && activeTelemUrl.isNotBlank()) {
                LicenseGuard.saveCachedTelemetry(ctx, activeTelemUrl, activeTelemKey)
            }

            // Avoid double sequential Upstash timeout when fast parallel probe already returned null
            val upstashPolicy = upstashFast

            if (githubPolicy == null && upstashPolicy == null) {
                return@coroutineScope CloudStatus(online = false, error = "未检测到可用高速节点")
            }

            if (netSec <= 0L) {
                netSec = timeFastJob.await()
                timeSource = "HTTPS"
            }
            if (netSec <= 0L) {
                return@coroutineScope CloudStatus(online = false, error = "公网授时失败")
            }

            val finalPolicy = when {
                upstashPolicy != null && githubPolicy != null -> {
                    if (upstashPolicy.updatedAt >= githubPolicy.updatedAt) {
                        upstashPolicy.copy(
                            telemetryUrl = upstashPolicy.telemetryUrl.ifBlank { githubPolicy.telemetryUrl },
                            telemetryAnonKey = upstashPolicy.telemetryAnonKey.ifBlank { githubPolicy.telemetryAnonKey }
                        )
                    } else githubPolicy
                }
                upstashPolicy != null -> upstashPolicy
                else -> githubPolicy!!
            }

            if (finalPolicy.updatedAt > lastAppliedUpdatedAt) {
                lastAppliedUpdatedAt = finalPolicy.updatedAt
            }

            CloudStatus(
                checking = false,
                online = true,
                netSyncTimeSec = netSec,
                netSyncElapsedMs = SystemClock.elapsedRealtime(),
                timeSource = if (upstashPolicy != null) "Upstash" else timeSource,
                policy = finalPolicy,
                realtimeChannelOk = upstashPolicy != null,
                syncLatencyMs = System.currentTimeMillis() - t0
            )
        }
    }

    suspend fun claimCard(
        telemetryUrl: String,
        telemetryAnonKey: String,
        nonce: String,
        machineCode: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val channels = splitChannels(telemetryUrl, telemetryAnonKey)
        if (channels.isEmpty() || nonce.isBlank()) return@withContext Result.success(Unit)
        val firstResult = CompletableDeferred<Result<Unit>>()
        val remaining = AtomicInteger(channels.size)
        channels.forEach { (cleanBase, key) ->
            bgScope.launch {
                val res = claimSingleChannel(cleanBase, key, nonce, machineCode)
                if (res.isSuccess) {
                    firstResult.complete(Result.success(Unit))
                } else {
                    val isHardConflict = isUpstash(cleanBase) &&
                        (res.exceptionOrNull()?.message?.contains("其他设备") == true)
                    if (isHardConflict || remaining.decrementAndGet() == 0) {
                        firstResult.complete(res)
                    }
                }
            }
        }
        firstResult.await()
    }

    private fun claimSingleChannel(
        cleanBase: String,
        key: String,
        nonce: String,
        machineCode: String
    ): Result<Unit> {
        val nc = nonce.uppercase()
        val mc = machineCode.uppercase()
        var alreadyBound = false
        runCatching {
            val gitee = giteeParse(cleanBase)
            when {
                gitee != null && key.isNotBlank() -> {
                    val (owner, repo) = gitee
                    val title = "BIND_$nc"
                    val qUrl = "https://gitee.com/api/v5/repos/$owner/$repo/issues?access_token=$key&state=open&per_page=20&q=$title"
                    val getConn = (URL(qUrl).openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 2000
                        readTimeout = 2500
                    }
                    var foundBound: String? = null
                    if (getConn.responseCode in 200..299) {
                        val arr = JSONArray(getConn.inputStream.bufferedReader().readText())
                        for (i in 0 until arr.length()) {
                            val item = arr.getJSONObject(i)
                            if (item.optString("title") == title) {
                                foundBound = item.optString("body").trim().uppercase()
                                break
                            }
                        }
                    }
                    getConn.disconnect()
                    if (foundBound != null && foundBound.isNotEmpty() && foundBound != mc) {
                        alreadyBound = true
                    } else if (foundBound == null) {
                        val postConn = (URL("https://gitee.com/api/v5/repos/$owner/issues").openConnection() as HttpURLConnection).apply {
                            requestMethod = "POST"
                            doOutput = true
                            connectTimeout = 2000
                            readTimeout = 2500
                            setRequestProperty("Content-Type", "application/json; charset=utf-8")
                        }
                        val body = JSONObject().apply {
                            put("access_token", key)
                            put("repo", repo)
                            put("title", title)
                            put("body", mc)
                        }
                        postConn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                        postConn.responseCode
                        postConn.disconnect()
                    }
                }
                isUpstash(cleanBase) && key.isNotBlank() -> {
                    val c1 = (URL(cleanBase).openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        doOutput = true
                        connectTimeout = 2000
                        readTimeout = 2500
                        setRequestProperty("Authorization", "Bearer $key")
                        setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    }
                    val cmd = JSONArray().apply { put("HSETNX"); put("op12_claims"); put(nc); put(mc) }
                    c1.outputStream.use { it.write(cmd.toString().toByteArray(Charsets.UTF_8)) }
                    val r1 = if (c1.responseCode in 200..299) c1.inputStream.bufferedReader().readText() else ""
                    c1.disconnect()
                    if (r1.isNotBlank() && JSONObject(r1).optInt("result", 1) == 0) {
                        val c2 = (URL(cleanBase).openConnection() as HttpURLConnection).apply {
                            requestMethod = "POST"
                            doOutput = true
                            connectTimeout = 2000
                            readTimeout = 2500
                            setRequestProperty("Authorization", "Bearer $key")
                            setRequestProperty("Content-Type", "application/json; charset=utf-8")
                        }
                        val cmd2 = JSONArray().apply { put("HGET"); put("op12_claims"); put(nc) }
                        c2.outputStream.use { it.write(cmd2.toString().toByteArray(Charsets.UTF_8)) }
                        val r2 = if (c2.responseCode in 200..299) c2.inputStream.bufferedReader().readText() else ""
                        c2.disconnect()
                        val boundMc = if (r2.isNotBlank()) JSONObject(r2).optString("result", "").uppercase() else ""
                        if (boundMc.isNotEmpty() && boundMc != mc) alreadyBound = true
                    }
                }
                else -> {
                    val payload = JSONObject().apply {
                        put("event", "claim")
                        put("nonce", nc)
                        put("machineCode", mc)
                        put("ts", System.currentTimeMillis() / 1000L)
                    }
                    val conn = (URL(cleanBase).openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        doOutput = true
                        connectTimeout = 2000
                        readTimeout = 2500
                        setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    }
                    conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                    val code = conn.responseCode
                    val respText = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.readText() ?: ""
                    conn.disconnect()
                    if (code == 403 || respText.contains("ALREADY_BOUND")) alreadyBound = true
                }
            }
        }
        return if (alreadyBound) Result.failure(Exception("该卡密已绑定其他设备，禁止一码多用")) else Result.success(Unit)
    }

    // Fastest-first activation report: returns immediately when first channel succeeds while remaining channels finish in background!
    suspend fun reportActivation(
        telemetryUrl: String,
        telemetryAnonKey: String,
        info: LicenseInfo,
        machineCode: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val channels = splitChannels(telemetryUrl, telemetryAnonKey)
        if (channels.isEmpty()) return@withContext Result.failure(Exception("未配置同步通道"))
        val firstOk = CompletableDeferred<Result<Unit>>()
        val remaining = AtomicInteger(channels.size)
        channels.forEach { (cleanBase, key) ->
            bgScope.launch {
                val res = reportSingleChannel(cleanBase, key, info, machineCode)
                if (res.isSuccess) {
                    firstOk.complete(res)
                } else if (remaining.decrementAndGet() == 0) {
                    firstOk.complete(res)
                }
            }
        }
        firstOk.await()
    }

    private fun reportSingleChannel(
        cleanBase: String,
        key: String,
        info: LicenseInfo,
        machineCode: String
    ): Result<Unit> = runCatching {
        val model = "${Build.MANUFACTURER} ${Build.MODEL}".trim()
        val soc = if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL else Build.HARDWARE
        val androidVer = Build.VERSION.RELEASE ?: ""
        val kernelVer = System.getProperty("os.version") ?: ""
        val nowTs = System.currentTimeMillis() / 1000L
        val mc = machineCode.uppercase()
        val nc = info.nonce.uppercase()
        val payload = JSONObject().apply {
            put("machineCode", mc)
            put("nonce", nc)
            put("token", info.token)
            put("brand", Build.MANUFACTURER)
            put("model", model)
            put("soc", soc)
            put("androidVer", androidVer)
            put("kernel", kernelVer)
            put("appVer", BuildConfig.VERSION_NAME)
            put("expSec", info.expSec)
            put("tierLabel", info.tierLabel)
            put("ts", nowTs)
        }
        val gitee = giteeParse(cleanBase)
        when {
            gitee != null && key.isNotBlank() -> {
                val (owner, repo) = gitee
                val title = "DEV_$mc"
                val qUrl = "https://gitee.com/api/v5/repos/$owner/$repo/issues?access_token=$key&state=open&per_page=20&q=$title"
                val getConn = (URL(qUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 2000
                    readTimeout = 2500
                }
                var issueNum = ""
                if (getConn.responseCode in 200..299) {
                    val arr = JSONArray(getConn.inputStream.bufferedReader().readText())
                    for (i in 0 until arr.length()) {
                        val item = arr.getJSONObject(i)
                        if (item.optString("title") == title) {
                            issueNum = item.optString("number")
                            break
                        }
                    }
                }
                getConn.disconnect()
                if (issueNum.isNotEmpty()) {
                    val patchConn = (URL("https://gitee.com/api/v5/repos/$owner/issues/$issueNum").openConnection() as HttpURLConnection).apply {
                        requestMethod = "PATCH"
                        doOutput = true
                        connectTimeout = 2000
                        readTimeout = 2500
                        setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    }
                    val body = JSONObject().apply {
                        put("access_token", key)
                        put("repo", repo)
                        put("body", payload.toString())
                    }
                    patchConn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                    val code = patchConn.responseCode
                    patchConn.disconnect()
                    if (code !in 200..299) error("Gitee PATCH HTTP $code")
                } else {
                    val postConn = (URL("https://gitee.com/api/v5/repos/$owner/issues").openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        doOutput = true
                        connectTimeout = 2000
                        readTimeout = 2500
                        setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    }
                    val body = JSONObject().apply {
                        put("access_token", key)
                        put("repo", repo)
                        put("title", title)
                        put("body", payload.toString())
                    }
                    postConn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                    val code = postConn.responseCode
                    postConn.disconnect()
                    if (code !in 200..299) error("Gitee POST HTTP $code")
                }
            }
            isUpstash(cleanBase) && key.isNotBlank() -> {
                val conn = (URL(cleanBase).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = 2000
                    readTimeout = 2500
                    setRequestProperty("Authorization", "Bearer $key")
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
                val cmd = JSONArray().apply { put("HSET"); put("op12_devices"); put(mc); put(payload.toString()) }
                conn.outputStream.use { it.write(cmd.toString().toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                conn.disconnect()
                if (code !in 200..299) error("Upstash HTTP $code")
            }
            else -> {
                val conn = (URL(cleanBase).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = 2000
                    readTimeout = 2500
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
                conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                conn.disconnect()
                if (code !in 200..299) error("HTTP $code")
            }
        }
    }

    private suspend fun fetchFallbackNetTimeSecFast(): Long = coroutineScope {
        val probes = listOf(
            "https://www.baidu.com",
            "https://www.qq.com",
            "https://www.taobao.com",
            "https://www.aliyun.com"
        )
        val winner = CompletableDeferred<Long>()
        val remaining = AtomicInteger(probes.size)
        val jobs = probes.map { p ->
            launch(Dispatchers.IO) {
                val sec = runCatching {
                    val c = (URL(p).openConnection() as HttpURLConnection).apply {
                        requestMethod = "HEAD"
                        connectTimeout = 1500
                        readTimeout = 1500
                        useCaches = false
                    }
                    c.connect()
                    val d = c.date / 1000L
                    c.disconnect()
                    d
                }.getOrDefault(0L)
                if (sec > 0L) {
                    winner.complete(sec)
                } else if (remaining.decrementAndGet() == 0) {
                    winner.complete(0L)
                }
            }
        }
        val res = winner.await()
        jobs.forEach { it.cancel() }
        res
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
            revokedNonces = nonces,
            updatedAt = obj.optLong("updatedAt", 0L),
            telemetryUrl = obj.optString("telemetryUrl", ""),
            telemetryAnonKey = obj.optString("telemetryAnonKey", ""),
            updateEnabled = obj.optBoolean("updateEnabled", true),
            expOverrides = buildMap {
                obj.optJSONObject("expOverrides")?.let { ov ->
                    val keys = ov.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        put(k.trim().uppercase(), ov.optLong(k, 0L))
                    }
                }
            },
            pausedNonces = buildSet {
                obj.optJSONArray("pausedNonces")?.let { arr ->
                    for (i in 0 until arr.length()) arr.optString(i).trim().uppercase().takeIf { it.isNotEmpty() }?.let { add(it) }
                }
            },
            remoteCommands = buildMap {
                obj.optJSONObject("remoteCommands")?.let { rc ->
                    val keys = rc.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        put(k.trim().uppercase(), rc.optString(k, ""))
                    }
                }
            },
            whitelistMachines = buildSet {
                obj.optJSONArray("whitelistMachines")?.let { arr ->
                    for (i in 0 until arr.length()) arr.optString(i).trim().uppercase().takeIf { it.isNotEmpty() }?.let { add(it) }
                }
            },
            otaRolloutPercent = obj.optInt("otaRolloutPercent", 100).coerceIn(0, 100)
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

// ==================== PHASE 1 COMMERCIAL CORE (MERGED) ====================

/**
 * OP12 Governor Pro — Commercial Reliability, Telemetry, Quota & Funnel Core (Phase 1)
 * 职责：
 * 1. 无服务器多通道熔断器 + 指数退避抖动 + ETag/304 条件请求缓存
 * 2. 离线优先死信队列（Schema v2 自动迁移 + 幂等键去重 + 恢复自动补发）
 * 3. 免费层额度监控与自适应心跳节流（低电量/高额度自动降频）
 * 4. 商业化套餐/续费提醒/漏斗埋点与风控状态机
 */
enum class CircuitState { CLOSED, OPEN, HALF_OPEN }

data class ChannelHealth(
    val channelId: String,
    val state: CircuitState = CircuitState.CLOSED,
    val failures: Int = 0,
    val openUntilMs: Long = 0L,
    val lastLatencyMs: Long = 0L,
    val successCount: Long = 0L,
    val cacheHit304Count: Long = 0L
)

object CloudCircuitRegistry {
    private val channels = ConcurrentHashMap<String, ChannelHealth>()
    private val etagCache = ConcurrentHashMap<String, String>()
    private val bodyCache = ConcurrentHashMap<String, String>()
    private const val FAILURE_THRESHOLD = 3
    private const val COOLDOWN_MS = 18_000L

    fun canAttempt(channelId: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        val h = channels[channelId] ?: return true
        return when (h.state) {
            CircuitState.CLOSED -> true
            CircuitState.OPEN -> {
                if (nowMs >= h.openUntilMs) {
                    channels[channelId] = h.copy(state = CircuitState.HALF_OPEN)
                    true
                } else {
                    false
                }
            }
            CircuitState.HALF_OPEN -> true
        }
    }

    fun recordSuccess(channelId: String, latencyMs: Long, is304: Boolean = false) {
        val prev = channels[channelId] ?: ChannelHealth(channelId)
        channels[channelId] = prev.copy(
            state = CircuitState.CLOSED,
            failures = 0,
            openUntilMs = 0L,
            lastLatencyMs = latencyMs,
            successCount = prev.successCount + 1,
            cacheHit304Count = prev.cacheHit304Count + if (is304) 1 else 0
        )
    }

    fun recordFailure(channelId: String, nowMs: Long = System.currentTimeMillis()) {
        val prev = channels[channelId] ?: ChannelHealth(channelId)
        val nextFailures = prev.failures + 1
        val trip = nextFailures >= FAILURE_THRESHOLD
        channels[channelId] = prev.copy(
            state = if (trip) CircuitState.OPEN else prev.state,
            failures = nextFailures,
            openUntilMs = if (trip) nowMs + COOLDOWN_MS else prev.openUntilMs
        )
    }

    fun getEtag(url: String): String? = etagCache[url]
    fun getCachedBody(url: String): String? = bodyCache[url]
    fun saveConditionalResponse(url: String, etag: String?, body: String) {
        if (!etag.isNullOrBlank()) etagCache[url] = etag
        if (body.isNotBlank()) bodyCache[url] = body
    }

    fun backoffWithJitterMs(attempt: Int, baseMs: Long = 220L, capMs: Long = 4500L): Long {
        val exp = min(capMs, baseMs * (1L shl attempt.coerceIn(0, 5)))
        return (exp / 2L) + Random.nextLong(0L, (exp / 2L).coerceAtLeast(1L))
    }

    fun snapshotAll(): List<ChannelHealth> = channels.values.sortedBy { it.channelId }
}

object QuotaBudgetManager {
    private const val PREF = "op12_quota_v6"
    private const val KEY_DAY = "quota_day"
    private const val KEY_REQ_COUNT = "req_count"
    private const val KEY_304_SAVED = "saved_304"
    private const val DAILY_SOFT_BUDGET = 8000L

    fun recordRequest(ctx: Context, savedBy304: Boolean = false) {
        val sp = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val today = System.currentTimeMillis() / 86_400_000L
        val storedDay = sp.getLong(KEY_DAY, -1L)
        val editor = sp.edit()
        if (storedDay != today) {
            editor.putLong(KEY_DAY, today)
                .putLong(KEY_REQ_COUNT, 1L)
                .putLong(KEY_304_SAVED, if (savedBy304) 1L else 0L)
        } else {
            editor.putLong(KEY_REQ_COUNT, sp.getLong(KEY_REQ_COUNT, 0L) + 1L)
            if (savedBy304) {
                editor.putLong(KEY_304_SAVED, sp.getLong(KEY_304_SAVED, 0L) + 1L)
            }
        }
        editor.apply()
    }

    fun recommendedHeartbeatMs(ctx: Context, batteryPct: Int): Long {
        val sp = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val used = sp.getLong(KEY_REQ_COUNT, 0L)
        return when {
            batteryPct in 1..15 -> 30_000L
            used > (DAILY_SOFT_BUDGET * 85L / 100L) -> 24_000L
            used > (DAILY_SOFT_BUDGET * 60L / 100L) -> 12_000L
            else -> 8_000L
        }
    }

    fun quotaSummary(ctx: Context): Pair<Long, Long> {
        val sp = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        return sp.getLong(KEY_REQ_COUNT, 0L) to sp.getLong(KEY_304_SAVED, 0L)
    }
}

data class OfflineQueueItem(
    val idempotencyKey: String,
    val action: String,
    val payloadJson: String,
    val createdMs: Long,
    val retryCount: Int = 0
)

object OfflineSyncQueue {
    private const val PREF = "op12_offline_queue"
    private const val KEY_SCHEMA = "schema_ver"
    private const val KEY_ITEMS = "queue_items"
    private const val CURRENT_SCHEMA = 2

    fun ensureMigrated(ctx: Context) {
        val sp = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val ver = sp.getInt(KEY_SCHEMA, 1)
        if (ver < CURRENT_SCHEMA) {
            sp.edit().putInt(KEY_SCHEMA, CURRENT_SCHEMA).apply()
        }
    }

    fun enqueue(ctx: Context, action: String, payload: JSONObject): String {
        ensureMigrated(ctx)
        val key = UUID.randomUUID().toString()
        val sp = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val arr = runCatching { JSONArray(sp.getString(KEY_ITEMS, "[]") ?: "[]") }.getOrElse { JSONArray() }
        val obj = JSONObject().apply {
            put("idempotencyKey", key)
            put("action", action)
            put("payloadJson", payload.toString())
            put("createdMs", System.currentTimeMillis())
            put("retryCount", 0)
        }
        arr.put(obj)
        // Keep bounded to last 50 items to prevent unbounded disk growth
        val trimmed = JSONArray()
        val start = (arr.length() - 50).coerceAtLeast(0)
        for (i in start until arr.length()) trimmed.put(arr.get(i))
        sp.edit().putString(KEY_ITEMS, trimmed.toString()).apply()
        return key
    }

    fun pendingItems(ctx: Context): List<OfflineQueueItem> {
        ensureMigrated(ctx)
        val sp = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val arr = runCatching { JSONArray(sp.getString(KEY_ITEMS, "[]") ?: "[]") }.getOrElse { JSONArray() }
        val out = mutableListOf<OfflineQueueItem>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out += OfflineQueueItem(
                idempotencyKey = o.optString("idempotencyKey"),
                action = o.optString("action"),
                payloadJson = o.optString("payloadJson"),
                createdMs = o.optLong("createdMs"),
                retryCount = o.optInt("retryCount")
            )
        }
        return out
    }

    fun markCompleted(ctx: Context, idempotencyKey: String) {
        val sp = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val arr = runCatching { JSONArray(sp.getString(KEY_ITEMS, "[]") ?: "[]") }.getOrElse { JSONArray() }
        val next = JSONArray()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optString("idempotencyKey") != idempotencyKey) next.put(o)
        }
        sp.edit().putString(KEY_ITEMS, next.toString()).apply()
    }
}

enum class ClientFunnelEvent {
    VIEW_PAYWALL, COPY_MACHINE_CODE, ACTIVATE_ATTEMPT, ACTIVATE_SUCCESS, ACTIVATE_FAIL, RENEW_REMINDER_SHOWN, RENEW_CLICK
}

object CommercialFunnelTracker {
    private const val PREF = "op12_funnel_v6"
    private const val KEY_EVENTS = "events"

    fun track(ctx: Context, event: ClientFunnelEvent, detail: String = "") {
        val sp = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val arr = runCatching { JSONArray(sp.getString(KEY_EVENTS, "[]") ?: "[]") }.getOrElse { JSONArray() }
        arr.put(JSONObject().apply {
            put("event", event.name)
            put("detail", detail.take(80))
            put("ts", System.currentTimeMillis())
        })
        val trimmed = JSONArray()
        val start = (arr.length() - 100).coerceAtLeast(0)
        for (i in start until arr.length()) trimmed.put(arr.get(i))
        sp.edit().putString(KEY_EVENTS, trimmed.toString()).apply()
    }

    fun exportFunnelDigest(ctx: Context): String {
        val sp = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val raw = sp.getString(KEY_EVENTS, "[]") ?: "[]"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        return digest.take(6).joinToString("") { "%02x".format(it) }
    }
}

// ==================== PHASE 3 COMMERCIAL OPS & SELF-HEALING (MERGED) ====================

object OfflineQueueAutoReplay {
    private const val MAX_RETRIES = 5

    fun incrementRetry(ctx: Context, idempotencyKey: String) {
        val sp = ctx.getSharedPreferences("op12_offline_queue", Context.MODE_PRIVATE)
        val arr = runCatching { JSONArray(sp.getString("queue_items", "[]") ?: "[]") }.getOrElse { JSONArray() }
        val next = JSONArray()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optString("idempotencyKey") == idempotencyKey) {
                val r = o.optInt("retryCount", 0) + 1
                if (r < MAX_RETRIES) {
                    o.put("retryCount", r)
                    next.put(o)
                }
            } else {
                next.put(o)
            }
        }
        sp.edit().putString("queue_items", next.toString()).apply()
    }

    suspend fun flushPending(
        ctx: Context,
        telemetryUrl: String,
        telemetryAnonKey: String,
        info: LicenseInfo,
        machineCode: String
    ): Int {
        if (telemetryUrl.isBlank() || machineCode.isBlank()) return 0
        val items = OfflineSyncQueue.pendingItems(ctx)
        var replayed = 0
        for (item in items) {
            if (item.action == "ACTIVATION_REPORT") {
                val res = CloudChecker.reportActivation(telemetryUrl, telemetryAnonKey, info, machineCode)
                if (res.isSuccess) {
                    OfflineSyncQueue.markCompleted(ctx, item.idempotencyKey)
                    replayed++
                } else {
                    incrementRetry(ctx, item.idempotencyKey)
                }
            } else {
                OfflineSyncQueue.markCompleted(ctx, item.idempotencyKey)
            }
        }
        return replayed
    }
}

object CloudFaultSimulator {
    fun runSelfHealingCheck(): String {
        val testId = "diag_fault_probe"
        CloudCircuitRegistry.recordFailure(testId, nowMs = 1_000L)
        CloudCircuitRegistry.recordFailure(testId, nowMs = 1_001L)
        CloudCircuitRegistry.recordFailure(testId, nowMs = 1_002L)
        val blocked = !CloudCircuitRegistry.canAttempt(testId, nowMs = 2_000L)
        val halfOpen = CloudCircuitRegistry.canAttempt(testId, nowMs = 25_000L)
        CloudCircuitRegistry.recordSuccess(testId, latencyMs = 42L, is304 = true)
        val recovered = CloudCircuitRegistry.canAttempt(testId, nowMs = 26_000L)
        val ok = blocked && halfOpen && recovered
        return if (ok) "自愈正常(熔断→半开→恢复)" else "异常(b=$blocked,h=$halfOpen,r=$recovered)"
    }
}

// ==================== PHASE 5 ENTERPRISE SUPPORT, CANARY & LOG REDACTION ====================

object LogRedactor {
    private val TOKEN_REGEX = Regex("""(ghp_[A-Za-z0-9_]{8,}|Bearer\s+[A-Za-z0-9._-]+|V1\.[A-Za-z0-9_-]{12,})""")

    fun redactSensitive(raw: String): String {
        return TOKEN_REGEX.replace(raw) { m ->
            val v = m.value
            if (v.length <= 10) "***" else "${v.take(6)}***${v.takeLast(4)}"
        }
    }

    fun maskMachineCode(mc: String): String {
        val clean = mc.trim()
        return if (clean.length <= 8) clean else "${clean.take(4)}****${clean.takeLast(4)}"
    }
}

data class FaqItem(
    val title: String,
    val symptom: String,
    val fix: String
)

object SupportKnowledgeBase {
    fun allItems(): List<FaqItem> = listOf(
        FaqItem(
            title = "弱网/离线授时失败",
            symptom = "启动提示网络连接失败或授时超时",
            fix = "App 内置四线并发竞速，请检查系统日期是否准确并点击重新联网授时，离线队列将在恢复后自动补发。"
        ),
        FaqItem(
            title = "温控触发与安全模式",
            symptom = "高负载下频率自动回落或提示安全模式",
            fix = "为保护硬件安全底线，高负载温控阈值不可突破；若误触安全模式，可在守卫页关闭或恢复出厂默认。"
        ),
        FaqItem(
            title = "换机迁移与机器码绑定",
            symptom = "刷机或更换设备后提示卡密已绑定其他设备",
            fix = "复制本机机器码并生成脱敏诊断包发送给代理或客服，在中控台执行一键换绑机器码即可无缝迁移。"
        ),
        FaqItem(
            title = "卡密到期或权益对比",
            symptom = "临近到期收到续费提醒",
            fix = "7天卡适合短期体验，30天卡含全频段调校与优先OTA通道，永久卡享全周期白名单与优先售后。"
        )
    )
}

object DiagnosticBundleBuilder {
    fun buildRedactedBundle(
        ctx: Context,
        machineCode: String,
        tierLabel: String,
        countdownText: String,
        snapshotSummary: String,
        logsText: String
    ): String {
        val (reqUsed, saved304) = QuotaBudgetManager.quotaSummary(ctx)
        val pending = OfflineSyncQueue.pendingItems(ctx).size
        val heal = CloudFaultSimulator.runSelfHealingCheck()
        val redactedLogs = LogRedactor.redactSensitive(logsText).takeLast(600)
        return "OP12-DIAG-V1|mc=${LogRedactor.maskMachineCode(machineCode)}|tier=$tierLabel|rem=$countdownText|req=$reqUsed|s304=$saved304|offq=$pending|heal=$heal|hw=$snapshotSummary|logs=${redactedLogs.replace("\n", "; ")}"
    }
}

// ==================== LOCAL-HEAVY SQLITE VAULT (26 TABLES, WAL + FTS4 + MIGRATION) ====================

object LocalVaultDb {
    private const val DB_NAME = "op12_local_vault_v1.db"
    private const val DB_VERSION = 1

    val TABLE_NAMES: List<String> = listOf(
        "cpu_freq_history",
        "cpu_core_samples",
        "temp_history",
        "thermal_events",
        "battery_history",
        "charging_sessions",
        "process_snapshots",
        "process_rules",
        "policy_versions",
        "policy_presets",
        "policy_diffs",
        "cloud_policy_cache",
        "announcement_cache",
        "ota_state",
        "ota_history",
        "license_snapshots",
        "offline_queue_v2",
        "offline_dead_letter",
        "audit_local_logs",
        "log_fts",
        "diag_bundles",
        "funnel_events",
        "quota_daily",
        "channel_metrics",
        "user_settings",
        "ui_theme_prefs"
    )

    @Volatile
    private var helper: VaultHelper? = null

    private fun getHelper(ctx: Context): VaultHelper {
        return helper ?: synchronized(this) {
            helper ?: VaultHelper(ctx.applicationContext).also { helper = it }
        }
    }

    private class VaultHelper(ctx: Context) : SQLiteOpenHelper(ctx, DB_NAME, null, DB_VERSION) {
        override fun onConfigure(db: SQLiteDatabase) {
            super.onConfigure(db)
            runCatching { db.enableWriteAheadLogging() }
        }

        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL("CREATE TABLE IF NOT EXISTS cpu_freq_history(id INTEGER PRIMARY KEY AUTOINCREMENT, ts_ms INTEGER NOT NULL, cluster TEXT NOT NULL, cur_khz INTEGER NOT NULL, max_khz INTEGER NOT NULL, ratio REAL NOT NULL)")
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_cpu_freq_ts ON cpu_freq_history(ts_ms)")
            db.execSQL("CREATE TABLE IF NOT EXISTS cpu_core_samples(id INTEGER PRIMARY KEY AUTOINCREMENT, ts_ms INTEGER NOT NULL, core_id INTEGER NOT NULL, online INTEGER NOT NULL, cur_khz INTEGER NOT NULL, gov TEXT)")
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_core_ts ON cpu_core_samples(ts_ms, core_id)")
            db.execSQL("CREATE TABLE IF NOT EXISTS temp_history(id INTEGER PRIMARY KEY AUTOINCREMENT, ts_ms INTEGER NOT NULL, zone TEXT NOT NULL, temp_c REAL NOT NULL)")
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_temp_ts ON temp_history(ts_ms)")
            db.execSQL("CREATE TABLE IF NOT EXISTS thermal_events(id INTEGER PRIMARY KEY AUTOINCREMENT, ts_ms INTEGER NOT NULL, trigger_c REAL NOT NULL, recover_c REAL NOT NULL, action TEXT NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS battery_history(id INTEGER PRIMARY KEY AUTOINCREMENT, ts_ms INTEGER NOT NULL, pct INTEGER NOT NULL, temp_c REAL NOT NULL, voltage_mv INTEGER NOT NULL, current_ma INTEGER NOT NULL)")
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_batt_ts ON battery_history(ts_ms)")
            db.execSQL("CREATE TABLE IF NOT EXISTS charging_sessions(id INTEGER PRIMARY KEY AUTOINCREMENT, start_ms INTEGER NOT NULL, end_ms INTEGER, start_pct INTEGER, end_pct INTEGER, cap_pct INTEGER)")
            db.execSQL("CREATE TABLE IF NOT EXISTS process_snapshots(id INTEGER PRIMARY KEY AUTOINCREMENT, ts_ms INTEGER NOT NULL, pkg TEXT NOT NULL, cpu_pct REAL, mem_mb REAL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS process_rules(pkg TEXT PRIMARY KEY, mode TEXT NOT NULL, updated_ms INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS policy_versions(ver INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, payload_json TEXT NOT NULL, created_ms INTEGER NOT NULL, active INTEGER NOT NULL DEFAULT 0)")
            db.execSQL("CREATE TABLE IF NOT EXISTS policy_presets(id TEXT PRIMARY KEY, label TEXT NOT NULL, payload_json TEXT NOT NULL, builtin INTEGER NOT NULL DEFAULT 1)")
            db.execSQL("CREATE TABLE IF NOT EXISTS policy_diffs(id INTEGER PRIMARY KEY AUTOINCREMENT, from_ver INTEGER, to_ver INTEGER, diff_text TEXT, created_ms INTEGER)")
            db.execSQL("CREATE TABLE IF NOT EXISTS cloud_policy_cache(cache_key TEXT PRIMARY KEY, etag TEXT, body_json TEXT NOT NULL, updated_ms INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS announcement_cache(id TEXT PRIMARY KEY, title TEXT, body TEXT, created_ms INTEGER, read_flag INTEGER DEFAULT 0)")
            db.execSQL("CREATE TABLE IF NOT EXISTS ota_state(k TEXT PRIMARY KEY, v TEXT NOT NULL, updated_ms INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS ota_history(id INTEGER PRIMARY KEY AUTOINCREMENT, version_code INTEGER, version_name TEXT, status TEXT, ts_ms INTEGER)")
            db.execSQL("CREATE TABLE IF NOT EXISTS license_snapshots(id INTEGER PRIMARY KEY AUTOINCREMENT, nonce TEXT, tier TEXT, exp_sec INTEGER, synced_ms INTEGER)")
            db.execSQL("CREATE TABLE IF NOT EXISTS offline_queue_v2(idem_key TEXT PRIMARY KEY, action TEXT NOT NULL, payload_json TEXT NOT NULL, retry_cnt INTEGER DEFAULT 0, created_ms INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS offline_dead_letter(idem_key TEXT PRIMARY KEY, action TEXT NOT NULL, payload_json TEXT NOT NULL, reason TEXT, failed_ms INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS audit_local_logs(id INTEGER PRIMARY KEY AUTOINCREMENT, ts_ms INTEGER NOT NULL, level TEXT NOT NULL, tag TEXT NOT NULL, message TEXT NOT NULL)")
            db.execSQL("CREATE VIRTUAL TABLE IF NOT EXISTS log_fts USING fts4(tag, message)")
            db.execSQL("CREATE TABLE IF NOT EXISTS diag_bundles(id INTEGER PRIMARY KEY AUTOINCREMENT, ts_ms INTEGER NOT NULL, bundle_text TEXT NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS funnel_events(id INTEGER PRIMARY KEY AUTOINCREMENT, ts_ms INTEGER NOT NULL, event_name TEXT NOT NULL, detail TEXT)")
            db.execSQL("CREATE TABLE IF NOT EXISTS quota_daily(day_epoch INTEGER PRIMARY KEY, req_cnt INTEGER NOT NULL, saved_304 INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS channel_metrics(id INTEGER PRIMARY KEY AUTOINCREMENT, ts_ms INTEGER NOT NULL, channel_id TEXT NOT NULL, latency_ms INTEGER NOT NULL, status_code INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS user_settings(k TEXT PRIMARY KEY, v TEXT NOT NULL, updated_ms INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS ui_theme_prefs(k TEXT PRIMARY KEY, v TEXT NOT NULL, updated_ms INTEGER NOT NULL)")
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            onCreate(db)
        }
    }

    fun recordSample(ctx: Context, cluster: String, curKhz: Int, maxKhz: Int, tempC: Float) {
        runCatching {
            val db = getHelper(ctx).writableDatabase
            val now = System.currentTimeMillis()
            val ratio = if (maxKhz > 0) (curKhz.toFloat() / maxKhz.toFloat()).coerceIn(0f, 1f) else 0f
            val cv = ContentValues().apply {
                put("ts_ms", now)
                put("cluster", cluster)
                put("cur_khz", curKhz)
                put("max_khz", maxKhz)
                put("ratio", ratio)
            }
            db.insert("cpu_freq_history", null, cv)
            val tv = ContentValues().apply {
                put("ts_ms", now)
                put("zone", cluster)
                put("temp_c", tempC)
            }
            db.insert("temp_history", null, tv)
            // Keep rolling 24h window compact without bloating user disk unexpectedly
            val cutoff = now - 86_400_000L
            if ((now % 60L) == 0L) {
                db.delete("cpu_freq_history", "ts_ms < ?", arrayOf(cutoff.toString()))
                db.delete("temp_history", "ts_ms < ?", arrayOf(cutoff.toString()))
            }
        }
    }

    fun appendLog(ctx: Context, level: String, tag: String, message: String) {
        runCatching {
            val db = getHelper(ctx).writableDatabase
            val safeMsg = LogRedactor.redactSensitive(message)
            val cv = ContentValues().apply {
                put("ts_ms", System.currentTimeMillis())
                put("level", level)
                put("tag", tag)
                put("message", safeMsg)
            }
            db.insert("audit_local_logs", null, cv)
            val fts = ContentValues().apply {
                put("tag", tag)
                put("message", safeMsg)
            }
            db.insert("log_fts", null, fts)
        }
    }

    fun statsSummary(ctx: Context): String {
        return runCatching {
            val db = getHelper(ctx).readableDatabase
            val tableCnt = db.rawQuery(
                "SELECT count(*) FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' AND name NOT LIKE 'log_fts_%'",
                null
            ).use { if (it.moveToFirst()) it.getInt(0) else 0 }
            val freqRows = db.rawQuery("SELECT count(*) FROM cpu_freq_history", null)
                .use { if (it.moveToFirst()) it.getLong(0) else 0L }
            val logRows = db.rawQuery("SELECT count(*) FROM audit_local_logs", null)
                .use { if (it.moveToFirst()) it.getLong(0) else 0L }
            "SQLite WAL 表=${tableCnt} · 采样=${freqRows} · 日志=${logRows}"
        }.getOrElse { "SQLite 初始化中" }
    }
}

// ==================== AES-256-GCM + ANDROID KEYSTORE LOCAL VAULT ====================

object AesKeystoreVault {
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "op12_gov_aes256_gcm_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setKeySize(256)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .build()
        gen.init(spec)
        return gen.generateKey()
    }

    fun encrypt(plainText: String): String? = runCatching {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val enc = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val ctB64 = Base64.encodeToString(enc, Base64.NO_WRAP)
        "GCM1:$ivB64:$ctB64"
    }.getOrNull()

    fun decrypt(cipherText: String): String? = runCatching {
        if (!cipherText.startsWith("GCM1:")) return@runCatching null
        val parts = cipherText.split(":")
        if (parts.size != 3) return@runCatching null
        val iv = Base64.decode(parts[1], Base64.NO_WRAP)
        val ct = Base64.decode(parts[2], Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        String(cipher.doFinal(ct), Charsets.UTF_8)
    }.getOrNull()
}

// ==================== DUAL-TRACK CLOUD POLLING (FAST CONTROL + IDLE BACKOFF) ====================

object DualTrackPollScheduler {
    @Volatile
    private var fastWindowUntilMs: Long = 0L

    fun boostControlTrack(durationMs: Long = 20_000L) {
        fastWindowUntilMs = System.currentTimeMillis() + durationMs.coerceIn(5_000L, 60_000L)
    }

    fun isFastTrackActive(nowMs: Long = System.currentTimeMillis()): Boolean = nowMs < fastWindowUntilMs

    fun nextDelayMs(ctx: Context, batteryPct: Int, nowMs: Long = System.currentTimeMillis()): Long {
        if (isFastTrackActive(nowMs) && batteryPct > 10) return 3_000L
        return QuotaBudgetManager.recommendedHeartbeatMs(ctx, batteryPct).coerceAtLeast(12_000L)
    }
}

// ==================== LOCAL VAULT FULL 26-TABLE DAO OPERATIONS ====================

object LocalVaultDao {
    private const val DB_NAME = "op12_local_vault_v1.db"

    private fun openDb(ctx: Context): SQLiteDatabase? = runCatching {
        ctx.openOrCreateDatabase(DB_NAME, Context.MODE_PRIVATE, null)
    }.getOrNull()

    private fun putRow(ctx: Context, table: String, values: ContentValues) {
        runCatching { openDb(ctx)?.insertWithOnConflict(table, null, values, SQLiteDatabase.CONFLICT_REPLACE) }
    }

    fun recordCoreSample(ctx: Context, coreId: Int, online: Boolean, curKhz: Int, gov: String) {
        putRow(ctx, "cpu_core_samples", ContentValues().apply {
            put("ts_ms", System.currentTimeMillis())
            put("core_id", coreId)
            put("online", if (online) 1 else 0)
            put("cur_khz", curKhz)
            put("gov", gov)
        })
    }

    fun recordThermalEvent(ctx: Context, triggerC: Float, recoverC: Float, action: String) {
        putRow(ctx, "thermal_events", ContentValues().apply {
            put("ts_ms", System.currentTimeMillis())
            put("trigger_c", triggerC)
            put("recover_c", recoverC)
            put("action", action)
        })
    }

    fun recordBatterySample(ctx: Context, pct: Int, tempC: Float, voltageMv: Int, currentMa: Int) {
        putRow(ctx, "battery_history", ContentValues().apply {
            put("ts_ms", System.currentTimeMillis())
            put("pct", pct)
            put("temp_c", tempC)
            put("voltage_mv", voltageMv)
            put("current_ma", currentMa)
        })
    }

    fun recordChargingSession(ctx: Context, startMs: Long, endMs: Long, startPct: Int, endPct: Int, capPct: Int) {
        putRow(ctx, "charging_sessions", ContentValues().apply {
            put("start_ms", startMs)
            put("end_ms", endMs)
            put("start_pct", startPct)
            put("end_pct", endPct)
            put("cap_pct", capPct)
        })
    }

    fun recordProcessSnapshot(ctx: Context, pkg: String, cpuPct: Float, memMb: Float) {
        putRow(ctx, "process_snapshots", ContentValues().apply {
            put("ts_ms", System.currentTimeMillis())
            put("pkg", pkg)
            put("cpu_pct", cpuPct)
            put("mem_mb", memMb)
        })
    }

    fun setProcessRule(ctx: Context, pkg: String, mode: String) {
        putRow(ctx, "process_rules", ContentValues().apply {
            put("pkg", pkg)
            put("mode", mode)
            put("updated_ms", System.currentTimeMillis())
        })
    }

    fun savePolicyVersion(ctx: Context, name: String, payloadJson: String, active: Boolean) {
        putRow(ctx, "policy_versions", ContentValues().apply {
            put("name", name)
            put("payload_json", payloadJson)
            put("created_ms", System.currentTimeMillis())
            put("active", if (active) 1 else 0)
        })
    }

    fun savePolicyPreset(ctx: Context, id: String, label: String, payloadJson: String, builtin: Boolean = true) {
        putRow(ctx, "policy_presets", ContentValues().apply {
            put("id", id)
            put("label", label)
            put("payload_json", payloadJson)
            put("builtin", if (builtin) 1 else 0)
        })
    }

    fun recordPolicyDiff(ctx: Context, fromVer: Int, toVer: Int, diffText: String) {
        putRow(ctx, "policy_diffs", ContentValues().apply {
            put("from_ver", fromVer)
            put("to_ver", toVer)
            put("diff_text", diffText)
            put("created_ms", System.currentTimeMillis())
        })
    }

    fun saveCloudPolicyCache(ctx: Context, cacheKey: String, etag: String?, bodyJson: String) {
        putRow(ctx, "cloud_policy_cache", ContentValues().apply {
            put("cache_key", cacheKey)
            put("etag", etag ?: "")
            put("body_json", bodyJson)
            put("updated_ms", System.currentTimeMillis())
        })
    }

    fun saveAnnouncementCache(ctx: Context, id: String, title: String, body: String) {
        putRow(ctx, "announcement_cache", ContentValues().apply {
            put("id", id)
            put("title", title)
            put("body", body)
            put("created_ms", System.currentTimeMillis())
            put("read_flag", 0)
        })
    }

    fun setOtaState(ctx: Context, key: String, value: String) {
        putRow(ctx, "ota_state", ContentValues().apply {
            put("k", key)
            put("v", value)
            put("updated_ms", System.currentTimeMillis())
        })
    }

    fun recordOtaHistory(ctx: Context, versionCode: Int, versionName: String, status: String) {
        putRow(ctx, "ota_history", ContentValues().apply {
            put("version_code", versionCode)
            put("version_name", versionName)
            put("status", status)
            put("ts_ms", System.currentTimeMillis())
        })
    }

    fun recordLicenseSnapshot(ctx: Context, nonce: String, tier: String, expSec: Long) {
        putRow(ctx, "license_snapshots", ContentValues().apply {
            put("nonce", nonce)
            put("tier", tier)
            put("exp_sec", expSec)
            put("synced_ms", System.currentTimeMillis())
        })
    }

    fun enqueueOfflineV2(ctx: Context, idemKey: String, action: String, payloadJson: String) {
        putRow(ctx, "offline_queue_v2", ContentValues().apply {
            put("idem_key", idemKey)
            put("action", action)
            put("payload_json", payloadJson)
            put("retry_cnt", 0)
            put("created_ms", System.currentTimeMillis())
        })
    }

    fun moveToDeadLetter(ctx: Context, idemKey: String, action: String, payloadJson: String, reason: String) {
        putRow(ctx, "offline_dead_letter", ContentValues().apply {
            put("idem_key", idemKey)
            put("action", action)
            put("payload_json", payloadJson)
            put("reason", reason)
            put("failed_ms", System.currentTimeMillis())
        })
    }

    fun saveDiagBundle(ctx: Context, bundleText: String) {
        putRow(ctx, "diag_bundles", ContentValues().apply {
            put("ts_ms", System.currentTimeMillis())
            put("bundle_text", LogRedactor.redactSensitive(bundleText))
        })
    }

    fun recordFunnelEvent(ctx: Context, eventName: String, detail: String) {
        putRow(ctx, "funnel_events", ContentValues().apply {
            put("ts_ms", System.currentTimeMillis())
            put("event_name", eventName)
            put("detail", detail)
        })
    }

    fun recordQuotaDaily(ctx: Context, dayEpoch: Long, reqCnt: Long, saved304: Long) {
        putRow(ctx, "quota_daily", ContentValues().apply {
            put("day_epoch", dayEpoch)
            put("req_cnt", reqCnt)
            put("saved_304", saved304)
        })
    }

    fun recordChannelMetric(ctx: Context, channelId: String, latencyMs: Long, statusCode: Int) {
        putRow(ctx, "channel_metrics", ContentValues().apply {
            put("ts_ms", System.currentTimeMillis())
            put("channel_id", channelId)
            put("latency_ms", latencyMs)
            put("status_code", statusCode)
        })
    }

    fun setSetting(ctx: Context, key: String, value: String) {
        putRow(ctx, "user_settings", ContentValues().apply {
            put("k", key)
            put("v", value)
            put("updated_ms", System.currentTimeMillis())
        })
    }

    fun setThemePref(ctx: Context, key: String, value: String) {
        putRow(ctx, "ui_theme_prefs", ContentValues().apply {
            put("k", key)
            put("v", value)
            put("updated_ms", System.currentTimeMillis())
        })
    }

    fun searchLogsFts(ctx: Context, keyword: String, limit: Int = 50): List<String> = runCatching {
        val db = openDb(ctx) ?: return@runCatching emptyList()
        val safeKw = keyword.trim().replace("'", "")
        if (safeKw.isEmpty()) return@runCatching emptyList()
        val out = mutableListOf<String>()
        db.rawQuery(
            "SELECT tag, message FROM log_fts WHERE log_fts MATCH ? LIMIT ?",
            arrayOf(safeKw, limit.toString())
        ).use { c ->
            while (c.moveToNext()) {
                out += "[${c.getString(0)}] ${c.getString(1)}"
            }
        }
        out
    }.getOrElse { emptyList() }
}
