package io.github.dawncraft.desktopaddons.util

import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

fun Date.formatDateTime(): String = DateFormat.getDateTimeInstance().format(this)

fun String.formatUtcDateTime(): String {
    val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.ROOT).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    return runCatching { parser.parse(this)?.formatDateTime() }.getOrNull() ?: this
}
