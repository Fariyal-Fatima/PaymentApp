package com.security.zarpay.security

object CardValidator {

    fun isValidNumber(raw: String): Boolean {
        val digits = raw.filter { it.isDigit() }
        if (digits.length !in 13..19) return false
        var sum = 0
        var alt = false
        for (i in digits.length - 1 downTo 0) {
            var n = digits[i].digitToInt()
            if (alt) { n *= 2; if (n > 9) n -= 9 }
            sum += n
            alt = !alt
        }
        return sum % 10 == 0
    }

    fun brand(raw: String): String {
        val d = raw.filter { it.isDigit() }
        return when {
            d.startsWith("4") -> "VISA"
            d.take(2).toIntOrNull() in 51..55 -> "MASTERCARD"
            d.startsWith("34") || d.startsWith("37") -> "AMEX"
            d.startsWith("60") || d.startsWith("65") || d.startsWith("81") -> "RUPAY"
            else -> "CARD"
        }
    }

    fun isValidExpiry(mmYy: String): Boolean {
        val p = mmYy.split("/")
        if (p.size != 2) return false
        val m = p[0].toIntOrNull() ?: return false
        val y = p[1].toIntOrNull()?.plus(2000) ?: return false
        if (m !in 1..12) return false
        val cal = java.util.Calendar.getInstance()
        val nowY = cal.get(java.util.Calendar.YEAR)
        val nowM = cal.get(java.util.Calendar.MONTH) + 1
        return y > nowY || (y == nowY && m >= nowM)
    }

    fun isValidCvv(cvv: String) = cvv.length in 3..4 && cvv.all { it.isDigit() }
}