package com.glassous.khavit.util

import com.glassous.khavit.data.EmailAddress
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

object Format {
    private val LOCALE = Locale.SIMPLIFIED_CHINESE
    private val TIME_FMT = DateTimeFormatter.ofPattern("HH:mm", LOCALE)
    private val DATE_FMT = DateTimeFormatter.ofPattern("M月d日", LOCALE)
    private val FULL_DATE_FMT = DateTimeFormatter.ofPattern("yyyy/M/d", LOCALE)
    private val QUOTE_FMT = DateTimeFormatter.ofPattern("yyyy年M月d日 HH:mm", LOCALE)
    private val DETAIL_FMT = DateTimeFormatter.ofPattern("yyyy年M月d日 EEEE HH:mm", LOCALE)

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var idx = 0
        while (value >= 1024 && idx < units.lastIndex) {
            value /= 1024
            idx++
        }
        return if (idx == 0) "${bytes} B" else String.format(Locale.US, "%.1f %s", value, units[idx])
    }

    fun formatListTime(iso: String?): String {
        if (iso.isNullOrBlank()) return ""
        return runCatching {
            val instant = Instant.parse(iso)
            val zone = ZoneId.systemDefault()
            val dt = instant.atZone(zone)
            val today = LocalDate.now(zone)
            when {
                dt.toLocalDate() == today -> TIME_FMT.format(dt)
                dt.toLocalDate() == today.minusDays(1) -> "昨天"
                dt.year == today.year -> DATE_FMT.format(dt)
                else -> FULL_DATE_FMT.format(dt)
            }
        }.getOrDefault("")
    }

    fun formatDetailTime(iso: String?): String {
        if (iso.isNullOrBlank()) return ""
        return runCatching {
            val instant = Instant.parse(iso)
            DETAIL_FMT.format(instant.atZone(ZoneId.systemDefault()))
        }.getOrDefault(iso)
    }

    fun formatQuoteTime(iso: String?): String {
        if (iso.isNullOrBlank()) return "未知时间"
        return runCatching {
            val instant = Instant.parse(iso)
            QUOTE_FMT.format(instant.atZone(ZoneId.systemDefault()))
        }.getOrDefault(iso)
    }

    fun formatAddress(addr: EmailAddress): String {
        val name = addr.name?.trim()
        return if (!name.isNullOrBlank()) "$name <${addr.email}>" else addr.email
    }

    fun senderDisplayName(from: List<EmailAddress>): String {
        val first = from.firstOrNull() ?: return "未知发件人"
        return first.name?.takeIf { it.isNotBlank() } ?: first.email.substringBefore("@").ifBlank { first.email }
    }

    fun senderDomain(from: List<EmailAddress>): String {
        val email = from.firstOrNull()?.email ?: return ""
        return email.substringAfter("@", "").trim().lowercase()
    }

    fun avatarInitial(label: String): String {
        val clean = label.trim()
        if (clean.isEmpty()) return "?"
        return clean.substring(0, clean.offsetByCodePoints(0, 1)).uppercase(LOCALE)
    }

    fun avatarColorIndex(seed: String): Int = abs(seed.hashCode()) % 8
}
