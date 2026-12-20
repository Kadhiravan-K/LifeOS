package com.example.domain.calculator

import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.Period
import java.time.temporal.ChronoUnit
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Pure offline standard & scientific expression calculator.
 * Supports +, -, *, /, %, ^, parentheses, pi, e, sin, cos, tan, asin, acos, atan, sqrt, abs, log, ln, exp.
 */
object CalculatorEngine {

    sealed class CalcResult {
        data class Success(val value: Double, val formatted: String) : CalcResult()
        data class Error(val message: String) : CalcResult()
    }

    fun evaluate(rawExpression: String, useDegrees: Boolean = true): CalcResult {
        val expr = rawExpression.trim()
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace("π", "pi")
        if (expr.isBlank()) return CalcResult.Error("Empty expression")
        return try {
            val parser = ExpressionParser(expr, useDegrees)
            val result = parser.parse()
            if (result.isNaN() || result.isInfinite()) {
                CalcResult.Error("Math error")
            } else {
                CalcResult.Success(result, formatNumber(result))
            }
        } catch (e: Exception) {
            CalcResult.Error(e.message ?: "Invalid expression")
        }
    }

    fun formatNumber(value: Double): String {
        if (abs(value) < 1e-12) return "0"
        val roundedLong = value.toLong()
        return if (abs(value - roundedLong.toDouble()) < 1e-10 && abs(value) < 1e15) {
            roundedLong.toString()
        } else {
            String.format(java.util.Locale.US, "%.8f", value).trimEnd('0').trimEnd('.')
        }
    }

    private class ExpressionParser(private val input: String, private val useDegrees: Boolean) {
        private var pos = -1
        private var ch = -1

        private fun nextChar() {
            ch = if (++pos < input.length) input[pos].code else -1
        }

        private fun eat(charToEat: Int): Boolean {
            while (ch == ' '.code) nextChar()
            if (ch == charToEat) {
                nextChar()
                return true
            }
            return false
        }

        fun parse(): Double {
            nextChar()
            val x = parseExpression()
            if (pos < input.length) throw IllegalArgumentException("Unexpected '${ch.toChar()}'")
            return x
        }

        private fun parseExpression(): Double {
            var x = parseTerm()
            while (true) {
                when {
                    eat('+'.code) -> x += parseTerm()
                    eat('-'.code) -> x -= parseTerm()
                    else -> return x
                }
            }
        }

        private fun parseTerm(): Double {
            var x = parseFactor()
            while (true) {
                when {
                    eat('*'.code) -> x *= parseFactor()
                    eat('/'.code) -> {
                        val d = parseFactor()
                        if (abs(d) < 1e-15) throw IllegalArgumentException("Division by zero")
                        x /= d
                    }
                    eat('%'.code) -> x *= (parseFactor() / 100.0)
                    else -> return x
                }
            }
        }

        private fun parseFactor(): Double {
            if (eat('+'.code)) return parseFactor()
            if (eat('-'.code)) return -parseFactor()

            var x: Double
            val startPos = pos
            when {
                eat('('.code) -> {
                    x = parseExpression()
                    if (!eat(')'.code)) throw IllegalArgumentException("Missing ')'")
                }
                (ch in '0'.code..'9'.code) || ch == '.'.code -> {
                    while ((ch in '0'.code..'9'.code) || ch == '.'.code) nextChar()
                    x = input.substring(startPos, pos).toDouble()
                }
                ch in 'a'.code..'z'.code || ch in 'A'.code..'Z'.code -> {
                    while (ch in 'a'.code..'z'.code || ch in 'A'.code..'Z'.code) nextChar()
                    val name = input.substring(startPos, pos).lowercase()
                    x = when (name) {
                        "pi" -> PI
                        "e" -> Math.E
                        else -> {
                            val arg = parseFactor()
                            val rad = if (useDegrees) Math.toRadians(arg) else arg
                            when (name) {
                                "sqrt" -> {
                                    if (arg < 0) throw IllegalArgumentException("Negative sqrt")
                                    sqrt(arg)
                                }
                                "sin" -> sin(rad)
                                "cos" -> cos(rad)
                                "tan" -> tan(rad)
                                "asin" -> if (useDegrees) Math.toDegrees(asin(arg)) else asin(arg)
                                "acos" -> if (useDegrees) Math.toDegrees(acos(arg)) else acos(arg)
                                "atan" -> if (useDegrees) Math.toDegrees(atan(arg)) else atan(arg)
                                "log" -> {
                                    if (arg <= 0) throw IllegalArgumentException("Invalid log")
                                    log10(arg)
                                }
                                "ln" -> {
                                    if (arg <= 0) throw IllegalArgumentException("Invalid ln")
                                    ln(arg)
                                }
                                "exp" -> exp(arg)
                                "abs" -> abs(arg)
                                else -> throw IllegalArgumentException("Unknown function: $name")
                            }
                        }
                    }
                }
                else -> throw IllegalArgumentException("Unexpected character")
            }

            if (eat('^'.code)) x = x.pow(parseFactor())
            if (eat('%'.code)) x /= 100.0
            return x
        }
    }
}

data class AgeResult(
    val years: Int,
    val months: Int,
    val days: Int,
    val totalDays: Long,
    val totalWeeks: Long,
    val daysUntilNextBirthday: Long,
    val nextBirthdayDate: LocalDate
)

data class DateDiffResult(
    val totalDays: Long,
    val businessDays: Long,
    val weeks: Long,
    val remainderDays: Long
)

object DateTimeCalculatorEngine {

    fun calculateAge(birthDate: LocalDate, asOfDate: LocalDate = LocalDate.now()): AgeResult {
        require(!birthDate.isAfter(asOfDate)) { "Birth date cannot be in the future" }
        val period = Period.between(birthDate, asOfDate)
        val totalDays = ChronoUnit.DAYS.between(birthDate, asOfDate)
        var nextBirthday = birthDate.withYear(asOfDate.year)
        if (birthDate.monthValue == 2 && birthDate.dayOfMonth == 29 && !nextBirthday.isLeapYear) {
            nextBirthday = LocalDate.of(asOfDate.year, 2, 28)
        }
        if (!nextBirthday.isAfter(asOfDate)) {
            val nextYear = asOfDate.year + 1
            nextBirthday = if (birthDate.monthValue == 2 && birthDate.dayOfMonth == 29 && !LocalDate.of(nextYear, 1, 1).isLeapYear) {
                LocalDate.of(nextYear, 2, 28)
            } else {
                birthDate.withYear(nextYear)
            }
        }
        return AgeResult(
            years = period.years,
            months = period.months,
            days = period.days,
            totalDays = totalDays,
            totalWeeks = totalDays / 7L,
            daysUntilNextBirthday = ChronoUnit.DAYS.between(asOfDate, nextBirthday),
            nextBirthdayDate = nextBirthday
        )
    }

    fun calculateDateDifference(
        start: LocalDate,
        end: LocalDate,
        inclusiveEnd: Boolean = false
    ): DateDiffResult {
        val (s, e) = if (start.isAfter(end)) end to start else start to end
        val rawDays = ChronoUnit.DAYS.between(s, e)
        val totalDays = if (inclusiveEnd) rawDays + 1 else rawDays

        var businessDays = 0L
        var cur = s
        val last = if (inclusiveEnd) e else e.minusDays(1)
        while (!cur.isAfter(last)) {
            if (cur.dayOfWeek != DayOfWeek.SATURDAY && cur.dayOfWeek != DayOfWeek.SUNDAY) {
                businessDays++
            }
            cur = cur.plusDays(1)
        }
        return DateDiffResult(
            totalDays = totalDays,
            businessDays = businessDays,
            weeks = totalDays / 7L,
            remainderDays = totalDays % 7L
        )
    }

    fun addToDate(base: LocalDate, days: Long = 0, weeks: Long = 0, months: Long = 0): LocalDate {
        return base.plusMonths(months).plusWeeks(weeks).plusDays(days)
    }

    /**
     * Computes duration between [start] and [end], treating [end] <= [start] as an overnight shift.
     */
    fun calculateTimeDurationMinutes(start: LocalTime, end: LocalTime, allowOvernight: Boolean = true): Long {
        val diff = Duration.between(start, end).toMinutes()
        return if (diff < 0 && allowOvernight) diff + 24 * 60 else diff
    }

    /**
     * Chains multiple signed durations (in minutes) e.g. [+120, -30, +45] = 135 minutes.
     */
    fun chainDurationsMinutes(signedDurationsMinutes: List<Long>): Long =
        signedDurationsMinutes.sum()

    fun formatDurationMinutes(totalMinutes: Long): String {
        val sign = if (totalMinutes < 0) "-" else ""
        val absMins = abs(totalMinutes)
        return "${sign}${absMins / 60}h ${absMins % 60}m"
    }
}
