package app.workshopmanager.ui.components

import app.workshopmanager.i18n.AppLanguage
import app.workshopmanager.i18n.I18n
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatBytes(bytes: Long): String = when {
    bytes >= 1L shl 30 -> "%.2f GB".format(bytes / (1L shl 30).toDouble())
    bytes >= 1L shl 20 -> "%.1f MB".format(bytes / (1L shl 20).toDouble())
    bytes >= 1L shl 10 -> "%.0f KB".format(bytes / 1024.0)
    else -> "$bytes B"
}

fun formatCount(value: Int): String = when {
    value >= 1_000_000 -> "%.1fM".format(value / 1_000_000.0)
    value >= 10_000 -> {
        val chinese = I18n.resolved.run {
            this == AppLanguage.SIMPLIFIED_CHINESE || this == AppLanguage.TRADITIONAL_CHINESE
        }
        if (chinese) "%.1f万".format(value / 10_000.0) else "%.1fK".format(value / 1_000.0)
    }
    else -> value.toString()
}

fun formatDate(epochSeconds: Long): String =
    if (epochSeconds <= 0) "-" else SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(epochSeconds * 1000))
