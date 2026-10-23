package com.servicescout.app.ui.util

import java.text.NumberFormat
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Display formatting from CLAUDE_CODE_UI_HANDOFF.md §7.
 * Uses java.text (not java.time) because minSdk is 24 and core library desugaring is not enabled.
 */
object Formatters {
    private val indonesian = Locale("in", "ID")

    /** "Rp 157.500" */
    fun rupiah(amount: Double): String {
        val nf = NumberFormat.getNumberInstance(indonesian).apply { maximumFractionDigits = 0 }
        return "Rp " + nf.format(amount.roundToLong())
    }

    /** "150k", "1.2M" — the number part shown inside spheres (unit "Rp" rendered separately). */
    fun compactNumber(amount: Double): String = when {
        amount >= 1_000_000 -> trimDecimal(amount / 1_000_000) + "M"
        amount >= 1_000 -> trimDecimal(amount / 1_000) + "k"
        else -> amount.roundToLong().toString()
    }

    /** "+15%", "−10%", "0%" for pricing rules (whole numbers drop the decimals). */
    fun percent(value: Double): String {
        val number = if (value % 1.0 == 0.0) abs(value).roundToLong().toString() else String.format(Locale.US, "%.1f", abs(value))
        return when {
            value > 0 -> "+$number%"
            value < 0 -> "−$number%"
            else -> "0%"
        }
    }

    /** "5%", "7.5%" for labels (no sign). */
    fun percentPlain(value: Double): String =
        (if (value % 1.0 == 0.0) value.roundToLong().toString() else String.format(Locale.US, "%.1f", value)) + "%"

    /** "Rp150k" for meta chips. */
    fun rupiahCompact(amount: Double): String = "Rp" + compactNumber(amount)

    /** "4.8" */
    fun rating(value: Double): String = String.format(Locale.US, "%.1f", value)

    /** "2.1 km" */
    fun distance(km: Double): String = String.format(Locale.US, "%.1f km", km)

    private fun trimDecimal(value: Double): String {
        val rounded = (value * 10).roundToLong() / 10.0
        return if (rounded % 1.0 == 0.0) rounded.roundToLong().toString()
        else String.format(Locale.US, "%.1f", rounded)
    }

    private val isoPatterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
    )

    /** Parses the backend's ISO-8601 timestamps (UTC "Z" or with an offset). */
    fun parseIso(iso: String?): Date? {
        if (iso.isNullOrBlank()) return null
        for (pattern in isoPatterns) {
            try {
                val format = SimpleDateFormat(pattern, Locale.US)
                if (pattern.endsWith("'Z'")) format.timeZone = TimeZone.getTimeZone("UTC")
                format.isLenient = false
                return format.parse(iso)
            } catch (_: ParseException) {
            } catch (_: IllegalArgumentException) {
            }
        }
        return null
    }

    /** ISO-8601 in UTC for request bodies, e.g. "2026-10-03T03:00:00.000Z". */
    fun toIsoUtc(date: Date): String =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
            .apply { timeZone = TimeZone.getTimeZone("UTC") }
            .format(date)

    private fun format(date: Date, pattern: String) = SimpleDateFormat(pattern, Locale.ENGLISH).format(date)

    /** "Thu, 3 Oct" */
    fun date(iso: String?): String = parseIso(iso)?.let { format(it, "EEE, d MMM") } ?: "–"

    /** "Thu" */
    fun weekday(iso: String?): String = parseIso(iso)?.let { format(it, "EEE") } ?: ""

    /** "10:00" */
    fun time(iso: String?): String = parseIso(iso)?.let { format(it, "HH:mm") } ?: "–"

    /** "Thu, 3 Oct · 10:00" */
    fun dateTime(iso: String?): String = parseIso(iso)?.let { format(it, "EEE, d MMM · HH:mm") } ?: "–"

    fun date(date: Date): String = format(date, "EEE, d MMM")
    fun time(date: Date): String = format(date, "HH:mm")
    fun dateTime(date: Date): String = format(date, "EEE, d MMM · HH:mm")

    /** True when [iso] falls on today's local date. */
    fun isToday(iso: String?): Boolean {
        val date = parseIso(iso) ?: return false
        val a = Calendar.getInstance().apply { time = date }
        val b = Calendar.getInstance()
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    }

    /** How long ago something happened. The words ("5 hours ago") come from strings.xml, see [relativeAgo]. */
    sealed interface Ago {
        data object JustNow : Ago
        data class Hours(val count: Int) : Ago
        data class Days(val count: Int) : Ago
        /** A week or more: shown as the date, "29 Sep 2026". */
        data class OnDate(val date: String) : Ago
    }

    fun ago(iso: String?): Ago? {
        val date = parseIso(iso) ?: return null
        val minutes = (System.currentTimeMillis() - date.time) / 60_000
        return when {
            minutes < 60 -> Ago.JustNow
            minutes < 24 * 60 -> Ago.Hours((minutes / 60).toInt())
            minutes < 7 * 24 * 60 -> Ago.Days((minutes / (24 * 60)).toInt())
            else -> Ago.OnDate(fullDate(date))
        }
    }

    /** "29 Sep 2026" */
    fun fullDate(date: Date): String = format(date, "d MMM yyyy")

    fun fullDate(iso: String?): String = parseIso(iso)?.let { fullDate(it) } ?: "–"

    /** "Sep 2026" */
    fun monthYear(iso: String?): String = parseIso(iso)?.let { format(it, "MMM yyyy") } ?: "–"

    /** Two-letter initials for avatar spheres ("Budi Santoso" → "BS"). */
    fun initials(name: String): String =
        name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2)
            .joinToString("") { it.first().uppercase() }.ifEmpty { "?" }
}
