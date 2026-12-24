package com.snowykte0426.util

import java.util.Locale

internal const val UNKNOWN = "—"
internal fun number(value: Double?): String = value?.let { "%.1f".format(Locale.ROOT, it) } ?: UNKNOWN
internal fun percent(value: Double?): String = value?.let { "${number(it)}%" } ?: UNKNOWN
internal fun ratio(used: Long, total: Long): Double? =
    if (total > 0) (used * 100.0 / total).coerceIn(0.0, 100.0) else null

internal fun frequency(hz: Long?): String =
    hz?.takeIf { it > 0 }?.let { "%.2f GHz".format(Locale.ROOT, it / 1e9) } ?: UNKNOWN

internal fun size(bytes: Long?): String {
    if (bytes == null || bytes < 0) return UNKNOWN
    if (bytes < 1024) return "$bytes B"
    var value = bytes.toDouble()
    for (unit in listOf("KiB", "MiB", "GiB", "TiB", "PiB")) {
        value /= 1024
        if (value < 1024 || unit == "PiB") return "${number(value)} $unit"
    }
    return UNKNOWN
}

internal fun speed(bytes: Double?): String = bytes?.let { "${size(it.toLong())}/s" } ?: UNKNOWN

internal fun uptime(seconds: Long): String = buildString {
    if (seconds >= 86400) append("${seconds / 86400}일 ")
    if (seconds >= 3600) append("${seconds / 3600 % 24}시간 ")
    append("${seconds / 60 % 60}분")
}
