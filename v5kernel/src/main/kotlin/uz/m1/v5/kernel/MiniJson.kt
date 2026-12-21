package uz.m1.v5.kernel

/**
 * Kichik JSON o'quvchi (Android'siz kernel uchun): obyekt → Map<String, Any?>, massiv → List<Any?>,
 * son → Double, matn → String, true/false → Boolean, null → null. Xato bo'lsa — IllegalArgumentException.
 */
object MiniJson {
    fun parse(s: String): Any? {
        val p = P(s)
        p.ws()
        val v = p.value()
        p.ws()
        require(p.i == s.length) { "JSON oxirida ortiqcha belgi (${p.i})" }
        return v
    }

    private class P(val s: String) {
        var i = 0
        fun ws() { while (i < s.length && s[i].isWhitespace()) i++ }
        fun value(): Any? {
            require(i < s.length) { "JSON tugab qoldi" }
            return when (val c = s[i]) {
                '{' -> obj()
                '[' -> arr()
                '"' -> str()
                't' -> lit("true", true)
                'f' -> lit("false", false)
                'n' -> lit("null", null)
                else -> if (c == '-' || c.isDigit()) num() else throw IllegalArgumentException("Kutilmagan belgi '$c' ($i)")
            }
        }
        fun lit(w: String, v: Any?): Any? { require(s.startsWith(w, i)) { "Kutilgan: $w ($i)" }; i += w.length; return v }
        fun num(): Double {
            val st = i
            if (s[i] == '-') i++
            while (i < s.length && (s[i].isDigit() || s[i] == '.' || s[i] == 'e' || s[i] == 'E' || s[i] == '+' || s[i] == '-')) i++
            return s.substring(st, i).toDouble()
        }
        fun str(): String {
            i++
            val b = StringBuilder()
            while (true) {
                require(i < s.length) { "Matn yopilmadi" }
                val c = s[i++]
                when (c) {
                    '"' -> return b.toString()
                    '\\' -> {
                        when (val e = s[i++]) {
                            '"', '\\', '/' -> b.append(e)
                            'b' -> b.append('\b'); 'f' -> b.append('\u000C'); 'n' -> b.append('\n'); 'r' -> b.append('\r'); 't' -> b.append('\t')
                            'u' -> { b.append(s.substring(i, i + 4).toInt(16).toChar()); i += 4 }
                            else -> throw IllegalArgumentException("Noto'g'ri escape \\$e")
                        }
                    }
                    else -> b.append(c)
                }
            }
        }
        fun arr(): List<Any?> {
            i++; ws()
            val out = ArrayList<Any?>()
            if (s[i] == ']') { i++; return out }
            while (true) {
                ws(); out += value(); ws()
                when (s[i++]) { ',' -> continue; ']' -> return out; else -> throw IllegalArgumentException("Massivda ',' yoki ']' kutilgan (${i - 1})") }
            }
        }
        fun obj(): Map<String, Any?> {
            i++; ws()
            val out = LinkedHashMap<String, Any?>()
            if (s[i] == '}') { i++; return out }
            while (true) {
                ws(); require(s[i] == '"') { "Kalit kutilgan ($i)" }
                val k = str(); ws()
                require(s[i++] == ':') { "':' kutilgan" }
                ws(); out[k] = value(); ws()
                when (s[i++]) { ',' -> continue; '}' -> return out; else -> throw IllegalArgumentException("Obyektda ',' yoki '}' kutilgan (${i - 1})") }
            }
        }
    }

    // Qulay o'qish
    @Suppress("UNCHECKED_CAST") fun obj(v: Any?): Map<String, Any?>? = v as? Map<String, Any?>
    @Suppress("UNCHECKED_CAST") fun arr(v: Any?): List<Any?>? = v as? List<Any?>
    fun num(v: Any?): Double? = (v as? Number)?.toDouble() ?: (v as? String)?.toDoubleOrNull()
    fun str(v: Any?): String? = v as? String
}
