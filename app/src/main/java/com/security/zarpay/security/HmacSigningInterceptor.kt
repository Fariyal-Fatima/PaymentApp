package com.security.zarpay.security

import okhttp3.Interceptor
import okhttp3.Response
import java.util.UUID
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

class HmacSigningInterceptor(
    private val secretProvider: () -> String
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val req = chain.request()

        // 1. Timestamp + nonce: replay attack se bachne ke liye
        val timestamp = System.currentTimeMillis().toString()
        val nonce = UUID.randomUUID().toString()

        // 2. Request body ko text mein badlo
        val body = req.body?.let {
            val buf = okio.Buffer()
            it.writeTo(buf)
            buf.readUtf8()
        }.orEmpty()

        // 3. Jo cheez sign karni hai
        val payload = "$timestamp.$nonce.${req.method}.${req.url.encodedPath}.$body"

        // 4. HMAC-SHA256 banao (secret ke saath)
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secretProvider().toByteArray(), "HmacSHA256"))
        val signature = mac.doFinal(payload.toByteArray())
            .joinToString("") { "%02x".format(it) }

        // 5. Headers mein muhar laga ke aage bhejo
        val signed = req.newBuilder()
            .header("X-Timestamp", timestamp)
            .header("X-Nonce", nonce)
            .header("X-Signature", signature)
            .build()

        return chain.proceed(signed)
    }
}