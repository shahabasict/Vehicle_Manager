package com.vehiclemanager.domain.logic

object RegNumber {
    private val pattern = Regex("^[A-Z0-9]{4,12}$")

    fun normalize(input: String): String =
        input.uppercase().filterNot { it.isWhitespace() || it == '-' || it == '.' }

    fun isValid(normalized: String): Boolean =
        pattern.matches(normalized) && normalized.any { it.isLetter() } && normalized.any { it.isDigit() }
}
