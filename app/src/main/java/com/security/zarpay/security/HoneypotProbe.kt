package com.security.zarpay.security

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody.Companion.toResponseBody

object HoneypotProbe {

    private val REQ = Regex("(?i)^(get|post|put|delete)\\s+(/\\S*)")

    // HoneypotInterceptor pehle, phir dummy backend (legit ko 404)
    private val client = OkHttpClient.Builder()
        .addInterceptor(HoneypotInterceptor())
        .addInterceptor { chain ->
            okhttp3.Response.Builder()
                .code(404).message("Not Found")
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .body("""{"error":"not found"}""".toResponseBody("application/json".toMediaType()))
                .build()
        }
        .build()

    fun looksLikeRequest(msg: String) = REQ.containsMatchIn(msg.trim())

    suspend fun run(msg: String): String = withContext(Dispatchers.IO) {
        val m = REQ.find(msg.trim()) ?: return@withContext "Invalid request"
        val method = m.groupValues[1].uppercase()
        val path = m.groupValues[2]

        try {
            val b = Request.Builder().url("http://api.zarpay.in$path")
            if (msg.contains("sqlmap", ignoreCase = true)) b.header("User-Agent", "sqlmap/1.7")
            if (method == "GET") b.get() else b.method(method, "".toRequestBody())

            client.newCall(b.build()).execute().use { r ->
                "HTTP ${r.code}\n" + (r.body?.string() ?: "").take(600)
            }
        } catch (e: Exception) {
            "Request failed: ${e.message}"
        }
    }
}