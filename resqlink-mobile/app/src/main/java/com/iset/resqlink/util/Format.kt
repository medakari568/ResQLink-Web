package com.iset.resqlink.util

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dayFormat = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
private val dateTimeFormat = DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.ENGLISH)

/** "2026-11-30" -> "30 Nov 2026" */
fun formatDay(iso: String?): String =
    iso?.let { runCatching { LocalDate.parse(it.take(10)).format(dayFormat) }.getOrNull() } ?: (iso ?: "")

/** "2026-11-30T14:05:12.123" -> "30 Nov, 14:05" */
fun formatDateTime(iso: String?): String =
    iso?.let { runCatching { LocalDateTime.parse(it.take(19)).format(dateTimeFormat) }.getOrNull() } ?: (iso ?: "")

/** "IN_PROGRESS" -> "In progress" */
fun prettyEnum(value: String?): String =
    value?.lowercase()?.replace('_', ' ')?.replaceFirstChar { it.uppercase() } ?: ""
