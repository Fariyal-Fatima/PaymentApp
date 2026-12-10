package com.security.zarpay.repository

import android.util.Log
import com.security.zarpay.security.FraudMonitor
import com.security.zarpay.security.SecurityLogger
import java.util.Calendar

sealed class SendResult {
    data class Done(val txId: String, val verdict: FraudMonitor.Verdict) : SendResult()
    data class NeedsBiometric(val verdict: FraudMonitor.Verdict) : SendResult()
    data class Blocked(val verdict: FraudMonitor.Verdict) : SendResult()
    data class Failed(val message: String) : SendResult()
}

class SendFlow(private val repo: TransferRepository = TransferRepository()) {

    suspend fun attempt(
        fromUid: String,
        toUid: String,
        amount: Double,
        isNewDevice: Boolean = false,
        biometricPassed: Boolean = false
    ): SendResult {
        val (avg, recent) = repo.getStats(fromUid)
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)

        val verdict = FraudMonitor.evaluate(amount, avg, recent, isNewDevice, hour)
        Log.i("Monitor", "score=${verdict.score} action=${verdict.action} reasons=${verdict.reasons}")

        // Dashboard ke liye
        SecurityLogger.log(
            "TXN_${verdict.action}", verdict.score,
            "$fromUid -> $toUid ₹$amount", verdict.reasons.joinToString()
        )

        return when {
            verdict.action == "BLOCK" -> {
                Log.w("Honeypot", "🚨 Transaction blocked: ${verdict.reasons}")
                SendResult.Blocked(verdict)
            }
            verdict.action == "STEP_UP" && !biometricPassed -> SendResult.NeedsBiometric(verdict)
            else -> repo.send(fromUid, toUid, amount, verdict.score, verdict.reasons).fold(
                onSuccess = { SendResult.Done(it, verdict) },
                onFailure = { SendResult.Failed(it.message ?: "Error") }
            )
        }
    }
}