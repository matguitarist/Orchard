package io.github.matguitarist.orchard.data

import java.text.NumberFormat
import java.util.Locale

/**
 * Search's calculator: arithmetic typed in the field, as the Pixel's and iOS's searches answer it.
 * + − × ÷ ^, parentheses, and % (15% of 80, 80 + 15%). A comma is a decimal point when there's no dot,
 * as French writes 1,5. A plain number isn't a sum: it gives nothing.
 */
object Calc {
    fun evaluate(query: String): Double? {
        val text = normalize(query)
        if (text.isEmpty() || text.none { it in OPERATORS }) return null
        return runCatching { Parser(text).parse() }.getOrNull()?.takeIf { it.isFinite() }
    }

    /** [value] as this language writes numbers, with up to 10 decimals. */
    fun format(value: Double, locale: Locale): String = NumberFormat.getInstance(locale).apply {
        maximumFractionDigits = 10
        isGroupingUsed = true
    }.format(if (value == -0.0) 0.0 else value)

    private const val OPERATORS = "+-*/^%"

    internal fun normalize(query: String): String {
        var t = query.lowercase().replace(Regex("[\\s  ]+"), " ").trim()
        t = t.replace(Regex("\\b(of|de|du|des)\\b"), "*")
        t = t.replace('×', '*').replace('÷', '/').replace('−', '-').replace('–', '-')
        // An x between numbers multiplies: 3x4, 3 x 4.
        t = t.replace(Regex("(?<=[\\d)%]) ?x ?(?=[\\d(])"), "*")
        if ('.' !in t) t = t.replace(Regex("(?<=\\d),(?=\\d)"), ".")
        t = t.replace(" ", "")
        return if (t.all { it.isDigit() || it == '.' || it in OPERATORS || it == '(' || it == ')' }) t else ""
    }

    /** expr = term (± term)*; term = power (×÷ power)*; power = unary (^ power)?; unary = −unary | number %? | (expr) %? */
    private class Parser(val s: String) {
        var i = 0

        fun parse(): Double {
            val v = expr()
            require(i == s.length)
            return v
        }

        private fun expr(): Double {
            var v = term().value
            while (i < s.length && (s[i] == '+' || s[i] == '-')) {
                val op = s[i++]
                val t = term()
                // 80 + 15% is 80 plus 15% of 80, as calculators read it.
                val rhs = if (t.percent) v * t.value else t.value
                v = if (op == '+') v + rhs else v - rhs
            }
            return v
        }

        private class Term(val value: Double, val percent: Boolean)

        private fun term(): Term {
            var p = power()
            var percent = p.percent
            var v = p.value
            while (i < s.length && (s[i] == '*' || s[i] == '/')) {
                val op = s[i++]
                p = power()
                v = if (op == '*') v * p.value else v / p.value
                percent = false
            }
            return Term(v, percent)
        }

        private fun power(): Term {
            val base = unary()
            if (i < s.length && s[i] == '^') {
                i++
                return Term(Math.pow(base.value, power().value), false)
            }
            return base
        }

        private fun unary(): Term {
            if (i < s.length && s[i] == '-') { i++; return unary().let { Term(-it.value, it.percent) } }
            if (i < s.length && s[i] == '+') { i++; return unary() }
            var v = if (i < s.length && s[i] == '(') {
                i++
                expr().also { require(i < s.length && s[i] == ')'); i++ }
            } else number()
            var percent = false
            if (i < s.length && s[i] == '%') { i++; v /= 100; percent = true }
            return Term(v, percent)
        }

        private fun number(): Double {
            val start = i
            while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
            require(i > start)
            return s.substring(start, i).toDouble()
        }
    }
}
