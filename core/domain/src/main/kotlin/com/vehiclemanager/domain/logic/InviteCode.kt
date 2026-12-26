package com.vehiclemanager.domain.logic

import java.security.SecureRandom
import kotlin.random.Random
import kotlin.random.asKotlinRandom

object InviteCode {
    /** No I, O, 0 or 1, so codes can't be misread. */
    const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    const val LENGTH = 6

    fun generate(random: Random = SecureRandom().asKotlinRandom()): String =
        buildString { repeat(LENGTH) { append(ALPHABET[random.nextInt(ALPHABET.length)]) } }

    fun normalize(input: String): String = input.uppercase().filterNot { it.isWhitespace() || it == '-' }

    fun isValid(code: String): Boolean = code.length == LENGTH && code.all { it in ALPHABET }
}
