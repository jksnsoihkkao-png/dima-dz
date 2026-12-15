package com.example.payment

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.Inet4Address
import java.net.InetAddress
import java.util.Locale
import java.util.concurrent.TimeUnit

data class EdahabiaCheckoutSession(
    val checkoutId: String,
    val checkoutUrl: String
)

data class EdahabiaVerificationResult(
    val status: String, // paid | pending | failed | cancelled
    val gatewayReference: String,
    val message: String
)

/**
 * Real HTTP client communicating with the merchant's verified HTTPS payment gateway backend
 * (e.g. Chargily Pay V2 / SATIM webhook server).
 *
 * Security invariants:
 * - Never collects, transmits, or stores Edahabia card numbers, CVV, PIN, or OTP inside the app.
 * - Requires HTTPS and rejects loopback/private/link-local hosts to prevent SSRF/tampering.
 * - Never fabricates payment success: if the backend is unconfigured or unreachable, returns an explicit failure.
 */
object EdahabiaGatewayService {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }

    fun normalizeBaseUrl(rawUrl: String): String = rawUrl.trim().trimEnd('/')

    fun isValidGatewayBaseUrl(rawUrl: String): Boolean {
        val clean = normalizeBaseUrl(rawUrl)
        if (clean.isBlank()) return false
        val parsed = clean.toHttpUrlOrNull() ?: return false
        if (!parsed.scheme.equals("https", ignoreCase = true)) return false
        val host = parsed.host.lowercase(Locale.US)
        if (host.isBlank() || host == "localhost" || host.endsWith(".local") || host.endsWith(".internal")) {
            return false
        }
        if (isPrivateOrLoopbackHost(host)) return false
        return host.contains('.')
    }

    private fun isPrivateOrLoopbackHost(host: String): Boolean {
        val clean = host.trim().removePrefix("[").removeSuffix("]")
        if (clean == "::1" || clean == "0:0:0:0:0:0:0:1") return true
        // Fast pure-literal check without DNS lookup for unit tests & offline checks
        val ipv4Match = Regex("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$").matchEntire(clean)
        if (ipv4Match != null) {
            val parts = ipv4Match.groupValues.drop(1).mapNotNull { it.toIntOrNull() }
            if (parts.size != 4 || parts.any { it !in 0..255 }) return true
            val (a, b, _, _) = parts
            if (a == 127 || a == 10 || a == 0) return true
            if (a == 169 && b == 254) return true
            if (a == 192 && b == 168) return true
            if (a == 172 && b in 16..31) return true
            if (a == 100 && b in 64..127) return true
            return false
        }
        return runCatching {
            val addr = InetAddress.getByName(clean)
            addr.isLoopbackAddress ||
                addr.isSiteLocalAddress ||
                addr.isLinkLocalAddress ||
                addr.isAnyLocalAddress ||
                (addr is Inet4Address && addr.address[0].toInt() == 127)
        }.getOrDefault(false)
    }

    suspend fun createCheckoutSession(
        gatewayBaseUrl: String,
        firebaseIdToken: String,
        requestId: String,
        requestNumber: String,
        dramaId: String,
        packageId: String,
        amountDzd: Long,
        yuanAmount: Long,
        returnUri: String = "dramaai://payment/callback?requestId=$requestId"
    ): Result<EdahabiaCheckoutSession> = withContext(Dispatchers.IO) {
        val cleanBase = normalizeBaseUrl(gatewayBaseUrl)
        if (!isValidGatewayBaseUrl(cleanBase)) {
            return@withContext Result.failure(
                IllegalStateException("بوابة الدفع الرسمية للبطاقة الذهبية غير مهيأة أو رابطها غير آمن (HTTPS).")
            )
        }
        if (firebaseIdToken.isBlank()) {
            return@withContext Result.failure(IllegalStateException("تعذر التحقق من جلسة المستخدم."))
        }

        val payload = JSONObject().apply {
            put("requestId", requestId)
            put("requestNumber", requestNumber)
            put("dramaId", dramaId)
            put("packageId", packageId)
            put("amountDzd", amountDzd)
            put("yuanAmount", yuanAmount)
            put("paymentMethod", "edahabia")
            put("redirectUrl", returnUri)
        }

        val endpoint = "$cleanBase/api/edahabia/checkout"
        val req = Request.Builder()
            .url(endpoint)
            .addHeader("Authorization", "Bearer $firebaseIdToken")
            .addHeader("Accept", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        runCatching {
            client.newCall(req).execute().use { resp ->
                val rawBody = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val serverMsg = parseErrorMessage(rawBody)
                    throw IllegalStateException(
                        serverMsg.ifBlank { "رفضت بوابة الدفع إنشاء الجلسة (رمز ${resp.code})." }
                    )
                }
                val json = JSONObject(rawBody)
                val checkoutUrl = json.optString("checkoutUrl").ifBlank { json.optString("checkout_url") }
                val checkoutId = json.optString("checkoutId").ifBlank { json.optString("id") }
                if (!isValidGatewayBaseUrl(checkoutUrl)) {
                    throw IllegalStateException("استلم التطبيق رابط دفع غير صالح أو غير مشفر من الخادم.")
                }
                if (checkoutId.isBlank()) {
                    throw IllegalStateException("لم يرجع الخادم معرّف جلسة الدفع.")
                }
                EdahabiaCheckoutSession(checkoutId = checkoutId, checkoutUrl = checkoutUrl)
            }
        }
    }

    suspend fun verifyCheckoutSession(
        gatewayBaseUrl: String,
        firebaseIdToken: String,
        requestId: String,
        checkoutId: String
    ): Result<EdahabiaVerificationResult> = withContext(Dispatchers.IO) {
        val cleanBase = normalizeBaseUrl(gatewayBaseUrl)
        if (!isValidGatewayBaseUrl(cleanBase)) {
            return@withContext Result.failure(
                IllegalStateException("بوابة الدفع الرسمية للبطاقة الذهبية غير مهيأة.")
            )
        }
        val baseHttp = cleanBase.toHttpUrlOrNull()
            ?: return@withContext Result.failure(IllegalArgumentException("رابط بوابة الدفع غير صالح."))
        val verifyUrl = baseHttp.newBuilder()
            .addPathSegments("api/edahabia/verify")
            .addQueryParameter("requestId", requestId)
            .apply {
                if (checkoutId.isNotBlank()) addQueryParameter("checkoutId", checkoutId)
            }
            .build()

        val req = Request.Builder()
            .url(verifyUrl)
            .addHeader("Authorization", "Bearer $firebaseIdToken")
            .addHeader("Accept", "application/json")
            .get()
            .build()

        runCatching {
            client.newCall(req).execute().use { resp ->
                val rawBody = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val serverMsg = parseErrorMessage(rawBody)
                    throw IllegalStateException(
                        serverMsg.ifBlank { "تعذر التحقق من حالة الدفع من الخادم (رمز ${resp.code})." }
                    )
                }
                val json = JSONObject(rawBody)
                val status = json.optString("status", "pending").lowercase(Locale.US)
                val gatewayRef = json.optString("gatewayReference", "")
                val message = json.optString("message", "")
                EdahabiaVerificationResult(
                    status = status,
                    gatewayReference = gatewayRef,
                    message = message
                )
            }
        }
    }

    private fun parseErrorMessage(rawBody: String): String {
        if (rawBody.isBlank()) return ""
        return runCatching {
            val obj = JSONObject(rawBody)
            obj.optString("error").ifBlank { obj.optString("message") }
        }.getOrDefault("")
    }
}
