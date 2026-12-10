package com.security.zarpay.security

object FraudMonitor {

    data class Verdict(val score: Int, val action: String, val reasons: List<String>)

    fun evaluate(
        amount: Double,
        avgAmount: Double,
        recentCount: Int,
        isNewDevice: Boolean,
        hour: Int
    ): Verdict {
        var score = 0
        val reasons = mutableListOf<String>()

        if (avgAmount > 0 && amount > avgAmount * 5) { score += 30; reasons += "Amount average se 5x zyada" }
        if (amount >= 20000) { score += 25; reasons += "Bada amount" }
        if (recentCount >= 3) { score += 25; reasons += "Bahut tez transactions" }
        if (isNewDevice) { score += 20; reasons += "Naya device" }
        if (hour in 0..5) { score += 15; reasons += "Raat ka time" }

        val action = when {
            score >= 70 -> "BLOCK"
            score >= 40 -> "STEP_UP"
            else -> "ALLOW"
        }
        return Verdict(score, action, reasons)
    }
}