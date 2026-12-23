package com.aleph.pointage

import android.content.Context
import android.icu.util.HebrewCalendar
import android.icu.util.ULocale
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Un mois du calendrier hébraïque (du 1er au 29/30). */
data class HebrewMonth(
    val year: Int,
    val month: Int,
    val start: LocalDate,
    val end: LocalDate,
    val days: Int
) {
    fun contains(date: LocalDate): Boolean = !date.isBefore(start) && !date.isAfter(end)
}

/**
 * Conversions grégorien ↔ hébreu via ICU (présent depuis Android 8).
 * Les semaines commencent le dimanche. Chaque mois va du 1er (א) au 29 ou 30.
 */
object HebrewDates {

    private fun cal(): HebrewCalendar =
        HebrewCalendar(android.icu.util.TimeZone.getDefault(), ULocale("he_IL"))

    private fun millisNoon(date: LocalDate): Long =
        date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun monthOf(year: Int, month: Int): HebrewMonth {
        val c = cal()
        c.clear()
        c.set(HebrewCalendar.YEAR, year)
        c.set(HebrewCalendar.MONTH, month)
        c.set(HebrewCalendar.DAY_OF_MONTH, 1)
        c.set(HebrewCalendar.HOUR_OF_DAY, 12)
        c.set(HebrewCalendar.MINUTE, 0)
        c.set(HebrewCalendar.SECOND, 0)
        c.set(HebrewCalendar.MILLISECOND, 0)
        val start = java.time.Instant.ofEpochMilli(c.timeInMillis).atZone(ZoneId.systemDefault()).toLocalDate()
        val days = c.getActualMaximum(HebrewCalendar.DAY_OF_MONTH)
        return HebrewMonth(c.get(HebrewCalendar.YEAR), c.get(HebrewCalendar.MONTH), start, start.plusDays((days - 1).toLong()), days)
    }

    /** Mois hébraïque qui contient cette date. */
    fun monthContaining(date: LocalDate): HebrewMonth {
        val c = cal()
        c.timeInMillis = millisNoon(date)
        return monthOf(c.get(HebrewCalendar.YEAR), c.get(HebrewCalendar.MONTH))
    }

    fun currentMonth(): HebrewMonth = monthContaining(LocalDate.now())

    /** Mois décalé de [delta] mois (gère les années et les mois intercalaires). */
    fun shift(anchor: HebrewMonth, delta: Int): HebrewMonth {
        val c = cal()
        c.clear()
        c.set(HebrewCalendar.YEAR, anchor.year)
        c.set(HebrewCalendar.MONTH, anchor.month)
        c.set(HebrewCalendar.DAY_OF_MONTH, 1)
        c.set(HebrewCalendar.HOUR_OF_DAY, 12)
        c.add(HebrewCalendar.MONTH, delta)
        return monthOf(c.get(HebrewCalendar.YEAR), c.get(HebrewCalendar.MONTH))
    }

    private val NAMES_FR = arrayOf(
        "Tichri", "Hèchvan", "Kislev", "Tévèt", "Chevat", "Adar I",
        "Adar", "Nissan", "Iyar", "Sivan", "Tamouz", "Av", "Eloul"
    )
    private val NAMES_HE = arrayOf(
        "תשרי", "חשוון", "כסלו", "טבת", "שבט", "אדר א׳",
        "אדר", "ניסן", "אייר", "סיון", "תמוז", "אב", "אלול"
    )

    /** Année embolismique (13 mois) : cycle métonique de 19 ans. */
    fun isLeapYear(year: Int): Boolean = (7 * year + 1) % 19 < 7

    /** Nom du mois dans la langue de l'application (כסלו, Kislev…). */
    fun monthName(month: HebrewMonth, locale: java.util.Locale): String {
        val hebrew = locale.language == "he" || locale.language == "iw"
        val leap = isLeapYear(month.year)
        val idx = month.month.coerceIn(0, 12)
        var name = when {
            idx == 5 -> if (hebrew) "אדר א׳" else "Adar I"
            idx == 6 && leap -> if (hebrew) "אדר ב׳" else "Adar II"
            else -> (if (hebrew) NAMES_HE else NAMES_FR)[idx]
        }
        return name.replaceFirstChar { it.uppercase(locale) }
    }

    /** Année hébraïque en lettres (תשפ״ז) pour l'hébreu, sinon l'année en chiffres. */
    fun yearLabel(year: Int, locale: java.util.Locale): String {
        if (locale.language != "he" && locale.language != "iw") return year.toString()
        val short = year % 1000
        return gematria(short)
    }

    /** Numéro du jour : א…ל en hébreu, 1…30 en français. */
    fun dayLabel(day: Int, locale: java.util.Locale): String {
        if (locale.language != "he" && locale.language != "iw") return day.toString()
        return gematria(day)
    }

    private val ONES = arrayOf("", "א", "ב", "ג", "ד", "ה", "ו", "ז", "ח", "ט")
    private val TENS = arrayOf("", "י", "כ", "ל", "מ", "נ", "ס", "ע", "פ", "צ")
    private val HUNDREDS = arrayOf("", "ק", "ר", "ש", "ת")

    /** Gématrie hébraïque avec guillemets (ט״ו, תשפ״ז). */
    fun gematria(value: Int): String {
        if (value <= 0) return value.toString()
        var n = value
        val sb = StringBuilder()
        while (n >= 400) {
            sb.append('ת')
            n -= 400
        }
        if (n >= 100) {
            sb.append(HUNDREDS[n / 100])
            n %= 100
        }
        when (n) {
            15 -> sb.append("טו")
            16 -> sb.append("טז")
            else -> {
                if (n >= 10) {
                    sb.append(TENS[n / 10])
                    n %= 10
                }
                if (n > 0) sb.append(ONES[n])
            }
        }
        val s = sb.toString()
        return if (s.length <= 1) s else s.substring(0, s.length - 1) + "״" + s.last()
    }

    /** « 1 déc. – 30 déc. 2026 » (bornes grégoriennes du mois hébraïque). */
    fun gregorianRange(month: HebrewMonth, locale: java.util.Locale): String {
        val fmt = DateTimeFormatter.ofPattern("d MMM", locale)
        val fmtYear = DateTimeFormatter.ofPattern("d MMM yyyy", locale)
        return if (month.start.year == month.end.year) {
            "${month.start.format(fmt)} – ${month.end.format(fmtYear)}"
        } else {
            "${month.start.format(fmtYear)} – ${month.end.format(fmtYear)}"
        }
    }

    fun hebrewMonthName(month: HebrewMonth): String = monthName(month, java.util.Locale("he", "IL"))

    /**
     * Période comptable du mois hébraïque : du 1er du mois au 1er du mois suivant.
     * Ex. « du 1 Tichri au 1 Hèchvan 5787 » / « מ־א׳ תשרי עד א׳ חשוון תשפ״ז ».
     */
    fun periodLabel(context: Context, month: HebrewMonth): String {
        val locale = DataStore.uiLocale(context)
        val next = shift(month, 1)
        val hebrew = locale.language == "he" || locale.language == "iw"
        return if (hebrew) {
            val n1 = prefixBet(monthName(month, locale))
            val n2 = prefixBet(monthName(next, locale))
            if (next.year == month.year) {
                context.getString(R.string.hebrew_period_same, n1, n2, yearLabel(month.year, locale))
            } else {
                context.getString(
                    R.string.hebrew_period_next,
                    n1, yearLabel(month.year, locale),
                    n2, yearLabel(next.year, locale)
                )
            }
        } else {
            if (next.year == month.year) {
                context.getString(R.string.hebrew_period_same, monthName(month, locale), monthName(next, locale), yearLabel(month.year, locale))
            } else {
                context.getString(
                    R.string.hebrew_period_next,
                    monthName(month, locale), yearLabel(month.year, locale),
                    monthName(next, locale), yearLabel(next.year, locale)
                )
            }
        }
    }

    /** « תשרי » → « בתשרי » (le 1er du mois en hébreu). */
    private fun prefixBet(name: String): String = "ב$name"

    /** Bornes grégoriennes d'un mois grégorien : « 1 déc. – 31 déc. 2026 ». */
    fun gregorianMonthRange(ym: java.time.YearMonth, locale: java.util.Locale): String {
        val start = ym.atDay(1)
        val end = ym.atEndOfMonth()
        val fmt = DateTimeFormatter.ofPattern("d MMM", locale)
        val fmtYear = DateTimeFormatter.ofPattern("d MMM yyyy", locale)
        return "${start.format(fmt)} – ${end.format(fmtYear)}"
    }

    /** Titre d'un mois grégorien : « Décembre 2026 » / « דצמבר 2026 ». */
    fun gregorianMonthTitle(ym: java.time.YearMonth, locale: java.util.Locale): String {
        val fmt = DateTimeFormatter.ofPattern("MMMM yyyy", locale)
        return ym.atDay(1).format(fmt).replaceFirstChar { it.uppercase(locale) }
    }

    /** Nom d'un mois grégorien dans la langue de l'application, ex. « décembre » / « דצמבר ». */
    fun gregorianMonthName(ym: java.time.YearMonth, locale: java.util.Locale): String {
        val fmt = DateTimeFormatter.ofPattern("MMMM", locale)
        return ym.atDay(1).format(fmt).lowercase(locale)
    }

    /** Date hébraïque complète d'un jour : « 13 Tévèt 5787 » ou « י״ג טבת תשפ״ז ». */
    fun fullLabel(date: LocalDate, locale: java.util.Locale): String {
        val m = monthContaining(date)
        val day = java.time.temporal.ChronoUnit.DAYS.between(m.start, date).toInt() + 1
        return "${dayLabel(day, locale)} ${monthName(m, locale)} ${yearLabel(m.year, locale)}"
    }

    fun label(context: Context, month: HebrewMonth): String {
        val locale = DataStore.uiLocale(context)
        return "${monthName(month, locale)} ${yearLabel(month.year, locale)}"
    }
}
