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

    /** Arithmetic or offline unit conversion (e.g. "72 f to c", "5 mi en km"), formatted for [locale]. */
    fun answer(query: String, locale: Locale): String? {
        evaluate(query)?.let { return format(it, locale) }
        return convert(query, locale)
    }

    /** Offline unit conversions: temperature, length, mass, volume, speed, and data. */
    fun convert(query: String, locale: Locale): String? {
        val m = CONVERT_REGEX.matchEntire(query.trim().lowercase()) ?: return null
        val raw = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
        val from = unitOf(m.groupValues[2]) ?: return null
        val to = unitOf(m.groupValues[3]) ?: return null
        if (from.kind != to.kind || from == to) return null
        val result = when (from.kind) {
            UnitKind.Temp -> fromCelsius(toCelsius(raw, from.symbol), to.symbol)
            else -> raw * from.factor / to.factor
        }
        if (!result.isFinite()) return null
        val formatted = NumberFormat.getInstance(locale).apply {
            maximumFractionDigits = 2
            isGroupingUsed = true
        }.format(if (result == -0.0) 0.0 else result)
        return "$formatted ${to.symbol}"
    }

    private enum class UnitKind { Temp, Length, Mass, Volume, Speed, Data }
    private data class UnitDef(val kind: UnitKind, val symbol: String, val factor: Double = 1.0)

    private fun toCelsius(v: Double, sym: String): Double = when (sym) {
        "°F" -> (v - 32.0) * 5.0 / 9.0
        "K" -> v - 273.15
        else -> v
    }

    private fun fromCelsius(c: Double, sym: String): Double = when (sym) {
        "°F" -> c * 9.0 / 5.0 + 32.0
        "K" -> c + 273.15
        else -> c
    }

    private fun unitOf(raw: String): UnitDef? = when (raw.removePrefix("°")) {
        "c", "celsius" -> UnitDef(UnitKind.Temp, "°C")
        "f", "fahrenheit" -> UnitDef(UnitKind.Temp, "°F")
        "k", "kelvin" -> UnitDef(UnitKind.Temp, "K")
        // Length (base: meter)
        "mm" -> UnitDef(UnitKind.Length, "mm", 0.001)
        "cm" -> UnitDef(UnitKind.Length, "cm", 0.01)
        "m", "meter", "meters", "metre", "metres", "mètre", "mètres" -> UnitDef(UnitKind.Length, "m", 1.0)
        "km" -> UnitDef(UnitKind.Length, "km", 1000.0)
        "in", "inch", "inches", "po", "pouce", "pouces" -> UnitDef(UnitKind.Length, "in", 0.0254)
        "ft", "foot", "feet", "pi", "pied", "pieds" -> UnitDef(UnitKind.Length, "ft", 0.3048)
        "yd", "yard", "yards", "verge", "verges" -> UnitDef(UnitKind.Length, "yd", 0.9144)
        "mi", "mile", "miles", "mille", "milles" -> UnitDef(UnitKind.Length, "mi", 1609.344)
        // Mass (base: gram)
        "mg" -> UnitDef(UnitKind.Mass, "mg", 0.001)
        "g", "gram", "grams", "gramme", "grammes" -> UnitDef(UnitKind.Mass, "g", 1.0)
        "kg", "kilo", "kilos" -> UnitDef(UnitKind.Mass, "kg", 1000.0)
        "oz", "ounce", "ounces", "once", "onces" -> UnitDef(UnitKind.Mass, "oz", 28.349523125)
        "lb", "lbs", "pound", "pounds", "livre", "livres" -> UnitDef(UnitKind.Mass, "lb", 453.59237)
        // Volume (base: liter)
        "ml" -> UnitDef(UnitKind.Volume, "mL", 0.001)
        "cl" -> UnitDef(UnitKind.Volume, "cL", 0.01)
        "l", "liter", "liters", "litre", "litres" -> UnitDef(UnitKind.Volume, "L", 1.0)
        "floz" -> UnitDef(UnitKind.Volume, "fl oz", 0.0295735295625)
        "cup", "cups", "tasse", "tasses" -> UnitDef(UnitKind.Volume, "cup", 0.2365882365)
        "pt", "pint", "pints", "pinte", "pintes" -> UnitDef(UnitKind.Volume, "pt", 0.473176473)
        "qt", "quart", "quarts" -> UnitDef(UnitKind.Volume, "qt", 0.946352946)
        "gal", "gallon", "gallons" -> UnitDef(UnitKind.Volume, "gal", 3.785411784)
        // Speed (base: m/s)
        "m/s", "mps" -> UnitDef(UnitKind.Speed, "m/s", 1.0)
        "km/h", "kmh", "kph" -> UnitDef(UnitKind.Speed, "km/h", 1.0 / 3.6)
        "mph" -> UnitDef(UnitKind.Speed, "mph", 0.44704)
        "kt", "knot", "knots", "noeud", "noeuds", "nœud", "nœuds" -> UnitDef(UnitKind.Speed, "kt", 0.5144444444)
        // Data (base: byte, decimal SI)
        "b" -> UnitDef(UnitKind.Data, "B", 1.0)
        "kb", "ko" -> UnitDef(UnitKind.Data, "KB", 1_000.0)
        "mb", "mo" -> UnitDef(UnitKind.Data, "MB", 1_000_000.0)
        "gb", "go" -> UnitDef(UnitKind.Data, "GB", 1_000_000_000.0)
        "tb", "to" -> UnitDef(UnitKind.Data, "TB", 1_000_000_000_000.0)
        else -> null
    }

    private val CONVERT_REGEX = Regex("""^(-?\d+(?:[.,]\d+)?)\s*(°?[a-zà-ÿ/]+)\s+(?:to|in|en|vers|->|=)\s+(°?[a-zà-ÿ/]+)$""")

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
