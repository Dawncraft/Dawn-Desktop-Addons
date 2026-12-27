package io.github.dawncraft.desktopaddons.util

import java.math.RoundingMode

fun Number.formatFileSize(): String {
    val bytes = toDouble()
    val kb = bytes / 1024
    if (kb < 1) return "${bytes}B"
    val mb = kb / 1024
    if (mb < 1) return "${kb.formatSizeValue()}KB"
    val gb = mb / 1024
    if (gb < 1) return "${mb.formatSizeValue()}MB"
    val tb = gb / 1024
    if (tb < 1) return "${gb.formatSizeValue()}GB"
    return "${tb.formatSizeValue()}TB"
}

private fun Double.formatSizeValue(): String =
    toBigDecimal().setScale(2, RoundingMode.HALF_UP).toPlainString()
