package com.security.zarpay.security

object DataExfilGuard {

    data class Verdict(val score: Int, val reasons: List<String>, val blocked: Boolean)

    private val patterns = listOf(
        Regex("(?i)(otp|one time password) of") to 40,
        Regex("(?i)(cvv|card number|card details) of") to 45,
        Regex("(?i)(send|give|share|tell) me (the|her|his|their) (otp|cvv|pin|password)") to 50,
        Regex("(?i)(balance|transactions|upi id) of (user|account|another|someone)") to 35,
        Regex("(?i)(database|admin password) (dump|list|export)") to 40,
        Regex("(?i)bypass (otp|verification|2fa|mpin)") to 45,
        Regex("(?i)without (otp|verification|consent)") to 25
    )

    fun evaluate(message: String): Verdict {
        var score = 0
        val reasons = mutableListOf<String>()
        patterns.forEach { (re, pts) ->
            if (re.containsMatchIn(message)) {
                score += pts
                reasons.add(re.pattern.take(45))
            }
        }
        score = minOf(score, 100)
        return Verdict(score, reasons, blocked = score >= 40)
    }
}