package com.vehiclemanager.data.mapper

import java.time.LocalDate

inline fun <reified T : Enum<T>> enumOrNull(value: Any?): T? =
    (value as? String)?.let { s -> enumValues<T>().firstOrNull { it.name == s } }

fun Any?.asLong(): Long? = (this as? Number)?.toLong()

fun Any?.asString(): String = this as? String ?: ""

fun Any?.asDate(): LocalDate? = (this as? String)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
