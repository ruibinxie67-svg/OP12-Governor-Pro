package com.op12.governor

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.os.Debug
import android.provider.Settings
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.X509EncodedKeySpec

data class CloudStatus(
    val checking: Boolean = false,
    val online: Boolean = false,
    val latestCommitSha: String = "",
    val latestCommitMsg: String = "",
    val latestTime: String = "",
    val error: String = ""
)

object LicenseGuard {
    private const val PREF_NAME = "op12_gov_license"
    private const val KEY_SIG = "ecdsa_license_b64"
    private const val KEY_ONBOARDED = "onboarded_v3"

    // ECDSA P-256 Public Key (SPKI DER Base64) - Private key is NEVER in the APK
    private const val PUB_KEY_B64 =
        "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEUZW21x0pkPXxT9/sG0wH7x52nw9ajy6kJYwmMOyrO21lcEwShU+KNCidqR/G4PCpKZL2a/touYZ6S9yb3WtXww=="

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun isOnboarded(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_ONBOARDED, false)

    fun setOnboarded(ctx: Context, done: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_ONBOARDED, done).apply()
    }

    fun isDebuggerAttached(): Boolean = Debug.isDebuggerConnected() || Debug.waitingForDebugger()

    @SuppressLint("HardwareIds")
    fun getMachineCode(ctx: Context): String {
        val aid = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ANDROID_ID) ?: "0000"
        val raw = "OP12|$aid|${Build.BOARD}|${Build.HARDWARE}|${Build.MODEL}"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        val hex = digest.joinToString("") { "%02X".format(it) }.take(12)
        return "OP12-${hex.substring(0, 4)}-${hex.substring(4, 8)}-${hex.substring(8, 12)}"
    }

    fun isLicensed(ctx: Context): Boolean {
        val saved = prefs(ctx).getString(KEY_SIG, null) ?: return false
        return verifyToken(ctx, saved).isSuccess
    }

    fun activateWithCode(ctx: Context, licenseInput: String): Result<Unit> {
        val clean = licenseInput.trim().replace("\n", "").replace(" ", "")
        if (clean.length < 20) return Result.failure(IllegalArgumentException("注册码格式无效"))
        return verifyToken(ctx, clean).onSuccess {
            prefs(ctx).edit().putString(KEY_SIG, clean).apply()
        }
    }

    fun revokeLicense(ctx: Context) {
        prefs(ctx).edit().remove(KEY_SIG).apply()
    }

    private fun verifyToken(ctx: Context, token: String): Result<Unit> {
        if (token.startsWith("V1.")) {
            val parts = token.split(".")
            if (parts.size != 3) return Result.failure(IllegalArgumentException("卡密格式错误"))
            val payloadBytes = runCatching { Base64.decode(parts[1], Base64.URL_SAFE or Base64.NO_WRAP) }.getOrNull()
                ?: return Result.failure(IllegalArgumentException("卡密载荷损坏"))
            val payloadStr = String(payloadBytes, Charsets.UTF_8)
            val fields = payloadStr.split("|")
            if (fields.size < 3 || fields[0] != "OP12") {
                return Result.failure(IllegalArgumentException("卡密标识无效"))
            }
            val expSec = fields[2].toLongOrNull() ?: -1L
            if (expSec < 0L) return Result.failure(IllegalArgumentException("有效期格式错误"))
            if (expSec > 0L && (System.currentTimeMillis() / 1000L) > expSec) {
                return Result.failure(IllegalArgumentException("该注册码已过期"))
            }
            return if (verifyRawOrDer(payloadBytes, parts[2], urlSafe = true)) {
                Result.success(Unit)
            } else {
                Result.failure(IllegalArgumentException("ECDSA 验签失败，注册码无效"))
            }
        }

        return if (verifyRawOrDer(getMachineCode(ctx).toByteArray(Charsets.UTF_8), token, urlSafe = false)) {
            Result.success(Unit)
        } else {
            Result.failure(IllegalArgumentException("ECDSA 公钥验签失败，注册码无效"))
        }
    }

    private fun verifyRawOrDer(data: ByteArray, sigB64: String, urlSafe: Boolean): Boolean {
        return runCatching {
            val pubBytes = Base64.decode(PUB_KEY_B64, Base64.DEFAULT)
            val pubKey = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(pubBytes))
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
    suspend fun fetchRepoStatus(): CloudStatus = withContext(Dispatchers.IO) {
        runCatching {
            val url = URL("https://api.github.com/repos/ruibinxie67-svg/OP12-Governor-Pro/commits?per_page=1")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6000
                readTimeout = 6000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "OP12-Governor-Pro/3.2")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                return@runCatching CloudStatus(online = false, error = "HTTP $code")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val arr = JSONArray(body)
            if (arr.length() == 0) {
                return@runCatching CloudStatus(online = true, latestCommitMsg = "在线就绪")
            }
            val first = arr.getJSONObject(0)
            val sha = first.optString("sha", "").take(7)
            val commit = first.getJSONObject("commit")
            val msg = commit.optString("message", "").lineSequence().firstOrNull() ?: ""
            val date = commit.optJSONObject("author")?.optString("date", "")?.take(10) ?: ""
            CloudStatus(
                online = true,
                latestCommitSha = sha,
                latestCommitMsg = msg,
                latestTime = date
            )
        }.getOrElse { e ->
            CloudStatus(online = false, error = e.message ?: "未检测到可用网络")
        }
    }
}
