package com.op12.governor

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.security.SecureRandom

data class UserProfile(
    val username: String,
    val nickname: String,
    val createdAt: Long,
    val tuneCount: Int
)

data class CloudStatus(
    val checking: Boolean = false,
    val online: Boolean = false,
    val latestCommitSha: String = "",
    val latestCommitMsg: String = "",
    val latestTime: String = "",
    val error: String = ""
)

object AccountManager {
    private const val PREF_NAME = "op12_gov_accounts"
    private const val KEY_USERS = "users_json"
    private const val KEY_CURRENT = "current_user"
    private const val KEY_ONBOARDED = "onboarded_v3"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun isOnboarded(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_ONBOARDED, false)

    fun setOnboarded(ctx: Context, done: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_ONBOARDED, done).apply()
    }

    private fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun loadUsersMap(ctx: Context): JSONObject {
        val raw = prefs(ctx).getString(KEY_USERS, "{}") ?: "{}"
        return runCatching { JSONObject(raw) }.getOrElse { JSONObject() }
    }

    fun currentUser(ctx: Context): UserProfile? {
        val uname = prefs(ctx).getString(KEY_CURRENT, null) ?: return null
        val users = loadUsersMap(ctx)
        val obj = users.optJSONObject(uname) ?: return null
        return UserProfile(
            username = uname,
            nickname = obj.optString("nickname", uname),
            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
            tuneCount = obj.optInt("tuneCount", 0)
        )
    }

    fun register(ctx: Context, username: String, password: String, nickname: String): Result<UserProfile> {
        val u = username.trim().lowercase()
        val nick = nickname.trim().ifEmpty { username.trim() }
        if (u.length < 3) return Result.failure(IllegalArgumentException("账号至少需要 3 个字符"))
        if (password.length < 6) return Result.failure(IllegalArgumentException("密码至少需要 6 位"))
        val users = loadUsersMap(ctx)
        if (users.has(u)) return Result.failure(IllegalArgumentException("该账号已存在，请直接登录"))

        val saltBytes = ByteArray(8)
        SecureRandom().nextBytes(saltBytes)
        val salt = saltBytes.joinToString("") { "%02x".format(it) }
        val hash = sha256("$salt:$password")
        val now = System.currentTimeMillis()

        val obj = JSONObject().apply {
            put("salt", salt)
            put("hash", hash)
            put("nickname", nick)
            put("createdAt", now)
            put("tuneCount", 0)
        }
        users.put(u, obj)
        prefs(ctx).edit()
            .putString(KEY_USERS, users.toString())
            .putString(KEY_CURRENT, u)
            .apply()
        return Result.success(UserProfile(u, nick, now, 0))
    }

    fun login(ctx: Context, username: String, password: String): Result<UserProfile> {
        val u = username.trim().lowercase()
        val users = loadUsersMap(ctx)
        val obj = users.optJSONObject(u)
            ?: return Result.failure(IllegalArgumentException("账号不存在，请先注册"))
        val salt = obj.optString("salt", "")
        val expected = obj.optString("hash", "")
        if (sha256("$salt:$password") != expected) {
            return Result.failure(IllegalArgumentException("密码错误"))
        }
        prefs(ctx).edit().putString(KEY_CURRENT, u).apply()
        return Result.success(
            UserProfile(
                username = u,
                nickname = obj.optString("nickname", u),
                createdAt = obj.optLong("createdAt", 0L),
                tuneCount = obj.optInt("tuneCount", 0)
            )
        )
    }

    fun logout(ctx: Context) {
        prefs(ctx).edit().remove(KEY_CURRENT).apply()
    }

    fun incrementTuneCount(ctx: Context): UserProfile? {
        val uname = prefs(ctx).getString(KEY_CURRENT, null) ?: return null
        val users = loadUsersMap(ctx)
        val obj = users.optJSONObject(uname) ?: return null
        val nextCount = obj.optInt("tuneCount", 0) + 1
        obj.put("tuneCount", nextCount)
        users.put(uname, obj)
        prefs(ctx).edit().putString(KEY_USERS, users.toString()).apply()
        return currentUser(ctx)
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
                setRequestProperty("User-Agent", "OP12-Governor-Pro/3.1")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                return@runCatching CloudStatus(online = false, error = "HTTP $code")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val arr = JSONArray(body)
            if (arr.length() == 0) {
                return@runCatching CloudStatus(online = true, latestCommitMsg = "暂无提交记录")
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
            CloudStatus(online = false, error = e.message ?: "网络连接失败")
        }
    }
}
