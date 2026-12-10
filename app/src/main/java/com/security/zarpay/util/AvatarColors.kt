package com.security.zarpay.util

import androidx.compose.ui.graphics.Color

private val avatarColors = listOf(
    Color(0xFF6C63FF), Color(0xFF00D9A3), Color(0xFFFF5C5C),
    Color(0xFFFFA726), Color(0xFF00BCD4)
)

fun avatarColorFor(name: String): Color =
    avatarColors[(name.hashCode() and 0x7fffffff) % avatarColors.size]

fun initialsOf(name: String): String =
    name.trim().split(" ").filter { it.isNotEmpty() }
        .take(2).joinToString("") { it.first().uppercase() }
        .ifEmpty { "?" }