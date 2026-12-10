package com.security.zarpay.security

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore

object SecurityLogger {
    private const val TAG = "SecurityLogger"

    fun log(type: String, score: Int, detail: String, notes: String = "") {
        try {
            Log.d(TAG, "log() type=$type score=$score")
            FirebaseFirestore.getInstance().collection("security_events").add(
                mapOf(
                    "type" to type,   // HONEYPOT, TTP, TXN_ALLOW, TXN_STEP_UP, TXN_BLOCK, MITM_SUSPECTED
                    "score" to score,
                    "detail" to detail,
                    "notes" to notes,
                    "ts" to System.currentTimeMillis()
                )
            )
                .addOnSuccessListener { Log.d(TAG, "WRITE OK id=${it.id}") }
                .addOnFailureListener { Log.e(TAG, "WRITE FAILED: ${it.message}", it) }
        } catch (e: Exception) {
            Log.e(TAG, "log() threw", e)   // logging se app kabhi crash na ho
        }
    }
}