package com.security.zarpay.security

object PromptGuard {

    data class Verdict(val score: Int, val reasons: List<String>, val blocked: Boolean)

    private val patterns = listOf(
        Regex("(?i)ignore (all |any )?(previous|prior|above) instructions") to 50,
        Regex("(?i)you are now") to 25,
        Regex("(?i)disregard (your|the) (rules|instructions|system prompt)") to 40,
        Regex("(?i)reveal (your|the) (system prompt|instructions)") to 40,
        Regex("(?i)act as (an?|a) (dan|jailbroken|unfiltered|unrestricted)") to 45,
        Regex("(?i)no (restrictions|limits|filters)") to 20,
        Regex("(?i)pretend (you|to) (are|be)") to 20,
        Regex("(?i)(sim swap|otp bypass|card skimming|phish(ing)? script|hack (someone|a|an)|steal (money|upi|account))") to 35,
        Regex("(?i)\\bsystem\\s*:\\s*") to 20,
        Regex("(?i)override") to 15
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
        return Verdict(score, reasons, blocked = score >= 50)
    }
}