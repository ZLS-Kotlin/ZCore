package org.zephy.zcore

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

object FormatUtils {
    private val SI_SYMBOLS = arrayOf("", "k", "M", "B", "T", "P", "E")
    private val SHORT_MONTHS = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    private val COMMAS_REGEX = Regex("\\B(?=(\\d{3})+(?!\\d))")
    private val ROMAN_VALUES = linkedMapOf(
        "I" to 1,
        "V" to 5,
        "X" to 10,
        "L" to 50,
        "C" to 100,
        "D" to 500,
        "M" to 1000,
    )
    private val ROMAN_DESCENDING = listOf(
        "M" to 1000,
        "CM" to 900,
        "D" to 500,
        "CD" to 400,
        "C" to 100,
        "XC" to 90,
        "L" to 50,
        "XL" to 40,
        "X" to 10,
        "IX" to 9,
        "V" to 5,
        "IV" to 4,
        "I" to 1,
    )

    @JvmStatic
    @JvmOverloads
    fun prettyNumber(number: Double, doFloor: Boolean = false, decimalPlaces: Int = 0): String {
        if (!number.isFinite()) return number.toString()
        val value = if (doFloor) floor(number) else number
        val places = if (doFloor) 0 else decimalPlaces.coerceAtLeast(0)
        val rounded = BigDecimal.valueOf(value).setScale(places, RoundingMode.HALF_UP).toPlainString()
        val dot = rounded.indexOf('.')
        return if (dot >= 0) {
            rounded.substring(0, dot).replace(COMMAS_REGEX, ",") + rounded.substring(dot)
        } else {
            rounded.replace(COMMAS_REGEX, ",")
        }
    }

    @JvmStatic
    fun compactNumber(number: Double): String {
        if (!number.isFinite()) return number.toString()
        val absVal = abs(number)
        if (absVal < 1000.0) {
            return if (number % 1.0 == 0.0) number.toLong().toString() else number.toString()
        }
        val tier = (log10(absVal) / 3.0).toInt().coerceAtMost(SI_SYMBOLS.lastIndex)
        if (tier <= 0) {
            return if (number % 1.0 == 0.0) number.toLong().toString() else number.toString()
        }
        val suffix = SI_SYMBOLS[tier]
        val scaled = number / 10.0.pow(tier * 3)
        var decimals = 2
        var formatted = BigDecimal.valueOf(scaled).setScale(decimals, RoundingMode.HALF_UP).toPlainString()
        while (decimals > 0 && formatted.endsWith("0")) {
            decimals--
            formatted = BigDecimal.valueOf(scaled).setScale(decimals, RoundingMode.HALF_UP).toPlainString()
        }
        return formatted + suffix
    }

    @JvmStatic
    fun uncompactNumber(abbrNumber: String): Double {
        if (abbrNumber.isEmpty()) return Double.NaN
        val multiplier = when (abbrNumber.last().lowercaseChar()) {
            'k' -> 1_000.0
            'm' -> 1_000_000.0
            'b' -> 1_000_000_000.0
            't' -> 1_000_000_000_000.0
            else -> 1.0
        }
        return if (multiplier == 1.0) {
            abbrNumber.toDoubleOrNull() ?: Double.NaN
        } else {
            (abbrNumber.dropLast(1).toDoubleOrNull() ?: Double.NaN) * multiplier
        }
    }

    @JvmStatic
    fun titleCase(text: String): String {
        if (text.isEmpty()) return text
        return text.split(" ").joinToString(" ") { part ->
            if (part.isEmpty()) "" else part[0].uppercaseChar() + part.substring(1)
        }
    }

    @JvmStatic
    fun romanToDecimal(s: String): Int {
        val upper = s.uppercase()
        var value = 0
        for (i in upper.indices) {
            val curr = ROMAN_VALUES[upper[i].toString()] ?: continue
            val next = if (i + 1 < upper.length) ROMAN_VALUES[upper[i + 1].toString()] ?: 0 else 0
            if (curr < next) value -= curr else value += curr
        }
        return value
    }

    @JvmStatic
    fun decimalToRoman(num: Int): String {
        var remaining = num
        val sb = StringBuilder()
        for ((letter, value) in ROMAN_DESCENDING) {
            if (remaining <= 0) break
            val count = remaining / value
            repeat(count) { sb.append(letter) }
            remaining %= value
        }
        return sb.toString()
    }

    @JvmStatic
    fun formatDate(epochMillis: Long): String {
        val dt = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault())
        val hour24 = dt.hour
        val isPM = hour24 >= 12
        val hours = (hour24 % 12).let { if (it == 0) 12 else it }
        val month = SHORT_MONTHS[dt.monthValue - 1]
        val minutes = dt.minute.toString().padStart(2, '0')
        return "$month. ${dt.dayOfMonth}, ${dt.year}, $hours:$minutes ${if (isPM) "PM" else "AM"}"
    }
}
