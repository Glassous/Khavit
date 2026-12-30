package com.glassous.khavit.data

import android.util.Base64
import com.glassous.khavit.util.I18n
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

const val JMAP_CORE = "urn:ietf:params:jmap:core"
const val JMAP_MAIL = "urn:ietf:params:jmap:mail"
const val JMAP_SUBMISSION = "urn:ietf:params:jmap:submission"
const val JMAP_QUOTA = "urn:ietf:params:jmap:quota"
const val JMAP_SIEVE = "urn:ietf:params:jmap:sieve"
const val JMAP_VACATION = "urn:ietf:params:jmap:vacationresponse"
const val JMAP_CONTACTS = "urn:ietf:params:jmap:contacts"
const val JMAP_CALENDARS = "urn:ietf:params:jmap:calendars"
const val JMAP_FILENODE = "urn:ietf:params:jmap:filenode"
const val JMAP_METADATA = "urn:ietf:params:jmap:metadata"
const val JMAP_BLOB = "urn:ietf:params:jmap:blob"
const val JMAP_STALWART = "urn:stalwart:jmap"

const val DEFAULT_SERVER_URL = "https://khavit.kamisato.top"

class JmapException(
    val type: String,
    override val message: String,
    val status: Int = 0,
    val detail: String? = null,
    val properties: List<String> = emptyList(),
) : Exception(message) {
    val isAuth: Boolean get() = type == "unauthorized" || status == 401
    val isForbidden: Boolean get() = type == "forbidden" || status == 403
}

/**
 * 直连 Stalwart JMAP 的轻量客户端。
 * 关键取舍（与 Web 端一致）：不使用 session.apiUrl（反代端口不同会连错），
 * 统一走配置的 serverUrl + /jmap/。
 */
class JmapClient(private val prefs: SecurePrefs) {

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    internal val eventStreamHttp: OkHttpClient by lazy {
        http.newBuilder()
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .build()
    }

    private var serverUrl: String = normalizeServerUrl(prefs.getServerUrl())
    private var user: String = ""
    private var pass: String = ""

    @Volatile
    private var sessionCache: JmapSession? = null

    init {
        prefs.readSession()?.let { (u, p) ->
            user = u
            pass = p
        }
    }

    val authenticated: Boolean get() = user.isNotBlank() && pass.isNotBlank()
    val username: String get() = user
    val currentServerUrl: String get() = serverUrl

    fun setCredentials(server: String, email: String, password: String) {
        serverUrl = normalizeServerUrl(server)
        user = email.trim()
        pass = password
        sessionCache = null
        prefs.saveServerUrl(serverUrl)
        prefs.saveSession(user, pass)
    }

    fun logout() {
        user = ""
        pass = ""
        sessionCache = null
        prefs.clearSession()
    }

    internal fun authHeader(): String {
        if (!authenticated) throw JmapException("unauthorized", "尚未登录")
        val raw = "$user:$pass".toByteArray(StandardCharsets.UTF_8)
        val encoded = Base64.encodeToString(raw, Base64.NO_WRAP)
        return "Basic $encoded"
    }

    internal fun joinUrl(path: String): String {
        if (path.startsWith("http://", ignoreCase = true) ||
            path.startsWith("https://", ignoreCase = true)
        ) {
            return path
        }
        return "${serverUrl.trimEnd('/')}/${path.trimStart('/')}"
    }

    suspend fun discover(force: Boolean = false): JmapSession = withContext(Dispatchers.IO) {
        sessionCache?.takeIf { !force }?.let { return@withContext it }

        val urls = listOf(joinUrl("/.well-known/jmap"), joinUrl("/jmap/session"))
        var lastError: JmapException? = null

        for (url in urls) {
            val req = Request.Builder()
                .url(url)
                .get()
                .header("Authorization", authHeader())
                .header("Accept", "application/json")
                .build()

            try {
                http.newCall(req).execute().use { res ->
                    if (res.code == 401 || res.code == 403) {
                        throw JmapException("unauthorized", "邮箱地址或密码不正确", res.code)
                    }
                    if (res.code == 404) {
                        lastError = JmapException("http", "未找到 JMAP 入口（HTTP 404）", 404)
                        return@use
                    }
                    if (!res.isSuccessful) {
                        throw JmapException("http", "无法连接邮件服务（HTTP ${res.code}）", res.code)
                    }
                    val body = res.body?.string().orEmpty()
                    val parsed = parseSession(JSONObject(body))
                    sessionCache = parsed
                    return@withContext parsed
                }
            } catch (e: JmapException) {
                if (e.isAuth) throw e
                lastError = e
            } catch (e: IOException) {
                lastError = JmapException("network", "网络连接失败，请检查服务器地址", detail = e.message)
            } catch (e: Exception) {
                lastError = JmapException("unknown", "解析会话信息失败", detail = e.message)
            }
        }

        throw lastError ?: JmapException("network", "无法连接邮件服务")
    }

    suspend fun primaryAccountId(): String {
        val session = discover()
        return session.primaryAccounts[JMAP_MAIL] ?: session.accounts.keys.firstOrNull().orEmpty()
    }

    suspend fun accountCapabilities(): Set<String> {
        val session = discover()
        val id = session.primaryAccounts[JMAP_MAIL] ?: session.accounts.keys.firstOrNull()
        return id?.let { session.accounts[it]?.accountCapabilities }.orEmpty()
    }

    suspend fun isAdmin(): Boolean = accountCapabilities().contains(JMAP_STALWART)

    suspend fun call(
        methodCalls: List<MethodCall>,
        using: List<String> = listOf(JMAP_CORE, JMAP_MAIL),
    ): JmapResponse = withContext(Dispatchers.IO) {
        val url = joinUrl("/jmap/")
        val payload = JSONObject().apply {
            put("using", JSONArray(using))
            put("methodCalls", JSONArray().apply { methodCalls.forEach { put(it.toJsonArray()) } })
        }.toString()

        val bodyMediaType = "application/json; charset=utf-8".toMediaType()
        var lastError: Throwable? = null

        for (attempt in 0..2) {
            val req = Request.Builder()
                .url(url)
                .post(payload.toRequestBody(bodyMediaType))
                .header("Authorization", authHeader())
                .header("Accept", "application/json")
                .build()

            try {
                http.newCall(req).execute().use { res ->
                    when {
                        res.code == 401 -> throw JmapException("unauthorized", "登录状态已失效，请重新登录", 401)
                        res.code >= 500 -> {
                            lastError = IOException("HTTP ${res.code}")
                            if (attempt == 2) {
                                throw JmapException("server", "服务端错误（HTTP ${res.code}）", res.code)
                            }
                        }
                        !res.isSuccessful -> {
                            val text = res.body?.string().orEmpty().take(300)
                            throw JmapException("http", "请求被拒绝（HTTP ${res.code}）", res.code, text)
                        }
                        else -> {
                            val json = JSONObject(res.body?.string().orEmpty())
                            return@withContext parseJmapResponse(json)
                        }
                    }
                }
            } catch (e: JmapException) {
                throw e
            } catch (e: IOException) {
                lastError = e
                if (attempt == 2) {
                    throw JmapException("network", "网络请求失败，请检查服务器连接", detail = e.message)
                }
            }

            delay(300L * (attempt + 1) * (attempt + 1))
        }

        throw JmapException("network", "网络请求失败", detail = lastError?.message)
    }

    suspend fun callOne(
        name: String,
        args: JSONObject,
        using: List<String> = listOf(JMAP_CORE, JMAP_MAIL),
    ): JSONObject {
        val res = call(listOf(MethodCall(name, args, "r1")), using)
        val first = res.methodResponses.firstOrNull()
            ?: throw JmapException("empty", "服务端未返回结果")
        throwIfError(first)
        return first.args
    }

    suspend fun callMany(
        methodCalls: List<MethodCall>,
        using: List<String> = listOf(JMAP_CORE, JMAP_MAIL),
    ): Map<String, JSONObject> {
        val res = call(methodCalls, using)
        return res.methodResponses.associate { it.callId to it.args }
    }

    suspend fun upload(
        bytes: ByteArray,
        mimeType: String,
    ): UploadResult = withContext(Dispatchers.IO) {
        val session = discover()
        val accountId = primaryAccountId()
        val raw = session.uploadUrl.ifBlank { "/jmap/upload/{accountId}/" }
            .replace("{accountId}", accountId)
        val url = joinUrl(raw)

        val mediaType = mimeType.ifBlank { "application/octet-stream" }.toMediaType()
        val req = Request.Builder()
            .url(url)
            .post(bytes.toRequestBody(mediaType))
            .header("Authorization", authHeader())
            .build()

        try {
            http.newCall(req).execute().use { res ->
                if (!res.isSuccessful) {
                    throw JmapException("upload", "附件上传失败（HTTP ${res.code}）", res.code)
                }
                val json = JSONObject(res.body?.string().orEmpty())
                UploadResult(
                    accountId = json.optString("accountId"),
                    blobId = json.optString("blobId"),
                    type = json.optString("type", mimeType),
                    size = json.optLong("size", bytes.size.toLong()),
                )
            }
        } catch (e: JmapException) {
            throw e
        } catch (e: IOException) {
            throw JmapException("upload", "附件上传失败，请检查网络连接", detail = e.message)
        }
    }

    suspend fun downloadBlob(
        blobId: String,
        name: String,
        mimeType: String = "application/octet-stream",
    ): ByteArray = withContext(Dispatchers.IO) {
        val session = discover()
        val accountId = primaryAccountId()
        val encodedName = URLEncoder.encode(name.ifBlank { "download" }, "UTF-8").replace("+", "%20")
        val encodedType = URLEncoder.encode(mimeType.ifBlank { "application/octet-stream" }, "UTF-8")
        val raw = session.downloadUrl
            .ifBlank { "/jmap/download/{accountId}/{blobId}/{name}?accept={type}" }
            .replace("{accountId}", accountId)
            .replace("{blobId}", blobId)
            .replace("{name}", encodedName)
            .replace("{type}", encodedType)
        val url = joinUrl(raw)

        val req = Request.Builder()
            .url(url)
            .get()
            .header("Authorization", authHeader())
            .build()

        try {
            http.newCall(req).execute().use { res ->
                if (!res.isSuccessful) {
                    throw JmapException("download", "附件下载失败（HTTP ${res.code}）", res.code)
                }
                res.body?.bytes() ?: ByteArray(0)
            }
        } catch (e: JmapException) {
            throw e
        } catch (e: IOException) {
            throw JmapException("download", "附件下载失败，请检查网络连接", detail = e.message)
        }
    }

    private fun parseSession(json: JSONObject): JmapSession {
        val accountsObj = json.optJSONObject("accounts") ?: JSONObject()
        val accounts = mutableMapOf<String, JmapAccount>()
        accountsObj.keys().forEach { id ->
            val obj = accountsObj.getJSONObject(id)
            val capsObj = obj.optJSONObject("accountCapabilities") ?: JSONObject()
            val caps = mutableSetOf<String>()
            capsObj.keys().forEach { caps.add(it) }
            accounts[id] = JmapAccount(
                id = id,
                name = obj.optString("name"),
                isPersonal = obj.optBoolean("isPersonal", true),
                isReadOnly = obj.optBoolean("isReadOnly", false),
                accountCapabilities = caps,
            )
        }

        val primaryObj = json.optJSONObject("primaryAccounts") ?: JSONObject()
        val primary = mutableMapOf<String, String>()
        primaryObj.keys().forEach { k -> primary[k] = primaryObj.optString(k) }

        val capsObj = json.optJSONObject("capabilities") ?: JSONObject()
        val caps = mutableSetOf<String>()
        capsObj.keys().forEach { caps.add(it) }

        return JmapSession(
            apiUrl = json.optString("apiUrl"),
            uploadUrl = json.optString("uploadUrl"),
            downloadUrl = json.optString("downloadUrl"),
            username = json.optString("username"),
            accounts = accounts,
            primaryAccounts = primary,
            capabilities = caps,
            state = json.optString("state").takeIf { it.isNotBlank() },
            eventSourceUrl = json.optString("eventSourceUrl").takeIf { it.isNotBlank() && it != "null" },
        )
    }

    private fun parseJmapResponse(json: JSONObject): JmapResponse {
        val arr = json.optJSONArray("methodResponses") ?: JSONArray()
        val list = List(arr.length()) { i ->
            val item = arr.getJSONArray(i)
            MethodResponse(
                name = item.optString(0),
                args = item.optJSONObject(1) ?: JSONObject(),
                callId = item.optString(2),
            )
        }
        return JmapResponse(
            methodResponses = list,
            sessionState = json.optString("sessionState").takeIf { it.isNotBlank() },
        )
    }

    companion object {
        fun normalizeServerUrl(raw: String): String {
            val trimmed = raw.trim().trimEnd('/')
            if (trimmed.isBlank()) return DEFAULT_SERVER_URL
            return if (trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            ) {
                trimmed
            } else {
                "https://$trimmed"
            }
        }

        fun throwIfError(response: MethodResponse) {
            val args = response.args
            if (response.name == "error" || (args.has("type") && args.opt("type") is String && !args.has("list"))) {
                val type = args.optString("type", "unknown")
                val desc = args.optString("description").takeIf { it.isNotBlank() && it != "null" }
                val props = args.optJSONArray("properties")?.let { arr ->
                    List(arr.length()) { arr.optString(it) }
                }.orEmpty()
                throw JmapException(
                    type = type,
                    message = I18n.translateFailure(type, desc),
                    detail = desc,
                    properties = props,
                )
            }
        }
    }
}
