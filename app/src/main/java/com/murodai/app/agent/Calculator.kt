package com.murodai.app.agent

import kotlin.math.PI
import kotlin.math.E

/** Xavfsiz matematik ifoda hisoblagich (eval yo'q): + - * / ^ % (), sqrt sin cos tan log ln abs round, pi e. */
object Calculator {
    fun eval(expr: String): Double = Parser(expr.replace(" ", "").replace(",", ".")).parse()

    fun format(v: Double): String = if (v == Math.floor(v) && !v.isInfinite() && kotlin.math.abs(v) < 1e15) v.toLong().toString() else "%.10g".format(v).trimEnd('0').trimEnd('.')

    private class Parser(val s: String) {
        var i = 0
        fun parse(): Double { val v = expr(); require(i == s.length) { "Kutilmagan belgi: '${s.getOrNull(i)}'" }; return v }
        fun expr(): Double {
            var v = term()
            while (i < s.length && (s[i] == '+' || s[i] == '-')) { val op = s[i++]; val r = term(); v = if (op == '+') v + r else v - r }
            return v
        }
        fun term(): Double {
            var v = factor()
            while (i < s.length && (s[i] == '*' || s[i] == '/' || s[i] == '%')) {
                val op = s[i++]; val r = factor()
                v = when (op) { '*' -> v * r; '/' -> { require(r != 0.0) { "Nolga bo'lish" }; v / r }; else -> v % r }
            }
            return v
        }
        fun factor(): Double {
            val base = unary()
            if (i < s.length && s[i] == '^') { i++; return Math.pow(base, factor()) }
            return base
        }
        fun unary(): Double {
            if (i < s.length && s[i] == '-') { i++; return -unary() }
            if (i < s.length && s[i] == '+') { i++; return unary() }
            return primary()
        }
        fun primary(): Double {
            require(i < s.length) { "Ifoda tugallanmagan" }
            if (s[i] == '(') { i++; val v = expr(); require(i < s.length && s[i] == ')') { "')' yetishmaydi" }; i++; return v }
            if (s[i].isDigit() || s[i] == '.') {
                val st = i
                while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
                if (i < s.length && (s[i] == 'e' || s[i] == 'E') && i + 1 < s.length && (s[i + 1].isDigit() || s[i + 1] == '-')) {
                    i += 2; while (i < s.length && s[i].isDigit()) i++
                }
                return s.substring(st, i).toDouble()
            }
            if (s[i].isLetter()) {
                val st = i
                while (i < s.length && s[i].isLetter()) i++
                val name = s.substring(st, i).lowercase()
                if (name == "pi") return PI
                if (name == "e") return E
                require(i < s.length && s[i] == '(') { "Noma'lum: $name" }
                i++; val a = expr(); require(i < s.length && s[i] == ')') { "')' yetishmaydi" }; i++
                return when (name) {
                    "sqrt" -> Math.sqrt(a); "sin" -> Math.sin(a); "cos" -> Math.cos(a); "tan" -> Math.tan(a)
                    "log" -> Math.log10(a); "ln" -> Math.log(a); "abs" -> Math.abs(a); "round" -> Math.round(a).toDouble()
                    else -> throw IllegalArgumentException("Noma'lum funksiya: $name")
                }
            }
            throw IllegalArgumentException("Kutilmagan belgi: '${s[i]}'")
        }
    }
}
