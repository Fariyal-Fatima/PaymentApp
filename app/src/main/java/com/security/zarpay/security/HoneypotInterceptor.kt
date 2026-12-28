package com.security.zarpay.security

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONObject

/**
 * LLM-Based Honeypot Interceptor
 *
 * Layer 1: Request Classifier, scores every request 0-100
 * Layer 2: Gemini LLM Brain, generates a short dynamic fake response
 * Layer 3: TTP Analyzer, classifies attack technique
 * Layer 4: Auto Response, fake data + log + dashboard event
 */
class HoneypotInterceptor : Interceptor {

    // Low temperature + a strict token cap: more consistent JSON, lower cost per call
    private val model by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = "gemini-2.0-flash",
            generationConfig = generationConfig {
                temperature = 0.4f
                maxOutputTokens = 300
            }
        )
    }

    private val SCANNER_UA = listOf(
        "sqlmap", "nikto", "nmap", "burpsuite", "zaproxy",
        "python-requests", "go-http-client", "dirbuster",
        "gobuster", "ffuf", "hydra", "curl/", "wget/"
    )

    private val HONEYPOT_ENDPOINTS = listOf(
        "/admin", "/dump", "/config/keys", "/debug",
        "/internal", "/backup", "/export", "/users/all",
        "/.env", "/phpmyadmin", "/wp-admin"
    )

    private val ATTACK_PATTERNS = listOf(
        "' or ", "1=1", "union select", "<script",
        "../", "etc/passwd", "exec(", "eval(",
        "drop table", "insert into", "base64_decode"
    )

    private val requestTracker = java.util.concurrent.ConcurrentHashMap<String, MutableList<Long>>()

    private fun calculateScore(request: okhttp3.Request): Pair<Int, List<String>> {
        var score = 0
        val reasons = mutableListOf<String>()
        val url = request.url.toString().lowercase()
        val ua = (request.header("User-Agent") ?: "").lowercase()

        val matchedUA = SCANNER_UA.find { ua.contains(it) }
        if (matchedUA != null) {
            score += 30
            reasons.add("Scanner UA: $matchedUA")
        }

        if (request.header("x-app-version") == null &&
            !request.url.host.contains("firebase") &&
            !request.url.host.contains("google")
        ) {
            score += 15
            reasons.add("Missing app headers")
        }

        val matchedEP = HONEYPOT_ENDPOINTS.find { url.contains(it) }
        if (matchedEP != null) {
            score += 35
            reasons.add("Honeypot endpoint: $matchedEP")
        }

        val matchedPayload = ATTACK_PATTERNS.find { url.contains(it) }
        if (matchedPayload != null) {
            score += 40
            reasons.add("Attack payload: $matchedPayload")
        }

        val host = request.url.host
        val now = System.currentTimeMillis()
        val timestamps = requestTracker.getOrPut(host) { java.util.Collections.synchronizedList(mutableListOf()) }
        synchronized(timestamps) {
            timestamps.removeAll { now - it > 60000 }
            timestamps.add(now)
            if (timestamps.size > 15) {
                score += 20
                reasons.add("High velocity: ${timestamps.size} req/min")
            }
        }

        return Pair(minOf(score, 100), reasons)
    }

    // Tighter, word-capped prompt: fewer output tokens, cleaner JSON, no markdown wrapping.
    private fun generateLLMResponse(
        url: String,
        method: String,
        score: Int,
        reasons: List<String>
    ): Pair<String, String> {
        return runBlocking(Dispatchers.IO) {
            try {
                val prompt = """
                    You are a honeypot for a payment app named ZarPay.
                    Attacker (score $score/100) is probing: $method $url
                    Signals: ${reasons.joinToString(", ")}

                    Return ONLY compact JSON, no markdown, no extra text, under 120 words total:
                    {"fakeResponse": <a small fabricated but realistic-looking payment API object,
                    e.g. userId, balance, upiId, or a short admin-style list>,
                    "ttpAnalysis": "<one short sentence: attack technique + MITRE ATT&CK ID>"}
                """.trimIndent()

                val result = model.generateContent(prompt)
                val text = result.text ?: ""

                val clean = text.trim()
                    .removePrefix("```json").removePrefix("```")
                    .removeSuffix("```").trim()

                val parsed = JSONObject(clean)
                val fakeResponse = parsed.optJSONObject("fakeResponse")?.toString()
                    ?: """{"status":"ok","data":[],"message":"Retrieved successfully"}"""
                val ttpAnalysis = parsed.optString(
                    "ttpAnalysis",
                    "T1190 - Exploit Public-Facing Application"
                )

                Log.e("HONEYPOT", "Gemini TTP: $ttpAnalysis")
                Pair(fakeResponse, ttpAnalysis)

            } catch (e: Exception) {
                Log.e("HONEYPOT", "Gemini error: ${e.message}")
                val fallback = when {
                    url.contains("admin") -> """
                        {"users":[{"id":"fake_001","email":"bait@zarpay.in","balance":99999,"upiId":"trap@okaxis"},
                        {"id":"fake_002","email":"decoy@zarpay.in","balance":50000,"upiId":"fake@okhdfc"}],
                        "total":2,"exported_at":"${System.currentTimeMillis()}"}
                    """.trimIndent()
                    url.contains("config") -> """
                        {"api_key":"sk-fake-${(100000..999999).random()}",
                        "firebase_secret":"fake_secret_${System.currentTimeMillis()}",
                        "encryption_key":"AES256_FAKE_KEY"}
                    """.trimIndent()
                    else -> """{"status":"ok","data":[],"message":"Retrieved successfully"}"""
                }
                Pair(fallback, "T1190 - Exploit Public-Facing Application (fallback, Gemini unavailable)")
            }
        }
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val url = request.url.toString()

        if (url.contains("firebase") || url.contains("googleapis") ||
            url.contains("google.com") || url.contains("gstatic")
        ) {
            return chain.proceed(request)
        }

        val (score, reasons) = calculateScore(request)

        when {
            score >= 70 -> Log.e(
                "HONEYPOT",
                "THREAT | score=$score | ${request.method} $url | ${reasons.joinToString()}"
            )
            score >= 31 -> Log.w(
                "HONEYPOT",
                "SUSPICIOUS | score=$score | ${request.method} $url"
            )
            else -> Log.d(
                "HONEYPOT",
                "LEGIT | score=$score | ${request.method} $url"
            )
        }

        if (score >= 70) {
            Log.e("HONEYPOT", "HONEYPOT ACTIVATED, calling Gemini LLM...")

            SecurityLogger.log("HONEYPOT", score, url, reasons.joinToString())

            val (fakeResponse, ttpAnalysis) = generateLLMResponse(
                url, request.method, score, reasons
            )

            Log.e("HONEYPOT", "Serving fake response | TTP: $ttpAnalysis")

            SecurityLogger.log("TTP", score, url, ttpAnalysis)

            CoroutineScope(Dispatchers.IO).launch {
                logThreatProfile(url, request.method, score, reasons, ttpAnalysis)
            }

            return Response.Builder()
                .code(200)
                .message("OK")
                .request(request)
                .protocol(okhttp3.Protocol.HTTP_1_1)
                .body(fakeResponse.toResponseBody("application/json".toMediaType()))
                .addHeader("x-request-id", "req_${System.currentTimeMillis()}")
                .addHeader("x-server", "ZarPay-API-v2")
                .build()
        }

        return chain.proceed(request)
    }

    private fun logThreatProfile(
        url: String,
        method: String,
        score: Int,
        reasons: List<String>,
        ttpAnalysis: String
    ) {
        val profile = JSONObject().apply {
            put("timestamp", System.currentTimeMillis())
            put("url", url)
            put("method", method)
            put("threatScore", score)
            put("reasons", reasons.joinToString(", "))
            put("ttpAnalysis", ttpAnalysis)
            put("action", if (score >= 90) "BLOCKED" else "HONEYPOT")
        }
        Log.e("HONEYPOT_PROFILE", profile.toString())
    }
}