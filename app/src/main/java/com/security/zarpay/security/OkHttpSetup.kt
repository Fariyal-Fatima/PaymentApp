package com.security.zarpay.security

import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

object SecureHttpClient {

    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor(HoneypotInterceptor())                          // 1️⃣ pehle honeypot
            .addInterceptor(HmacSigningInterceptor { SessionStore.secret }) // 2️⃣ phir signing
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }
}