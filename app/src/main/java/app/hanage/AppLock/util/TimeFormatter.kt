package app.hanage.AppLock.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object TimeFormatter {

    fun formatRemaining(millis: Long): String {
        if (millis <= 0L) return "0秒"
        // 秒単位で切り上げ表示することで 1秒 -> 0秒 のもたつきを防ぐ
        val totalSeconds = (millis + 999L) / 1000L
        val days = totalSeconds / 86_400L
        val hours = (totalSeconds % 86_400L) / 3_600L
        val minutes = (totalSeconds % 3_600L) / 60L
        val seconds = totalSeconds % 60L
        return when {
            days > 0L -> "${days}日 ${hours}時間 ${minutes}分"
            hours > 0L -> "${hours}時間 ${minutes}分 ${seconds}秒"
            minutes > 0L -> "${minutes}分 ${seconds}秒"
            else -> "${seconds}秒"
        }
    }

    fun formatDurationMinutes(totalMinutes: Long): String {
        if (totalMinutes <= 0L) return "0分"
        val days = totalMinutes / (60L * 24L)
        val hours = (totalMinutes % (60L * 24L)) / 60L
        val minutes = totalMinutes % 60L
        return buildString {
            if (days > 0L) append("${days}日")
            if (hours > 0L) {
                if (isNotEmpty()) append(" ")
                append("${hours}時間")
            }
            if (minutes > 0L || isEmpty()) {
                if (isNotEmpty()) append(" ")
                append("${minutes}分")
            }
        }
    }

    fun formatDateTime(millis: Long): String {
        val formatter = SimpleDateFormat("MM/dd HH:mm", Locale.JAPAN)
        return formatter.format(Date(millis))
    }

    fun formatDateOnly(millis: Long): String {
        val formatter = SimpleDateFormat("yyyy/MM/dd", Locale.JAPAN)
        return formatter.format(Date(millis))
    }

    fun formatTimeOnly(millis: Long): String {
        val formatter = SimpleDateFormat("HH:mm", Locale.JAPAN)
        return formatter.format(Date(millis))
    }
}
