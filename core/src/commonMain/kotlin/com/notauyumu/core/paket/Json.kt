package com.notauyumu.core.paket

/**
 * Küçük, bağımlılıksız JSON okuyucu/yazıcı. Platformdan bağımsızdır (JVM ve JS'te aynı kod çalışır).
 * Değerler: null, Boolean, Double, String, List<Any?>, Map<String, Any?>.
 */
object Json {

    fun write(value: Any?): String = StringBuilder().also { write(value, it) }.toString()

    private fun write(v: Any?, sb: StringBuilder) {
        when (v) {
            null -> sb.append("null")
            is Boolean -> sb.append(if (v) "true" else "false")
            is Int -> sb.append(v)
            is Long -> sb.append(v)
            is Number -> num(v.toDouble(), sb)
            is String -> str(v, sb)
            is Map<*, *> -> {
                sb.append('{')
                var first = true
                for ((k, x) in v) {
                    if (!first) sb.append(',')
                    first = false
                    str(k.toString(), sb); sb.append(':'); write(x, sb)
                }
                sb.append('}')
            }
            is Iterable<*> -> {
                sb.append('[')
                var first = true
                for (x in v) { if (!first) sb.append(','); first = false; write(x, sb) }
                sb.append(']')
            }
            is DoubleArray -> write(v.toList(), sb)
            is IntArray -> write(v.toList(), sb)
            else -> throw IllegalArgumentException("JSON'a yazılamayan değer: ${v::class.simpleName}")
        }
    }

    private fun num(d: Double, sb: StringBuilder) {
        require(!d.isNaN() && !d.isInfinite()) { "JSON sayısı sonlu olmalı" }
        val l = d.toLong()
        if (l.toDouble() == d && kotlin.math.abs(d) < 1e15) sb.append(l)
        else {
            // 6 ondalık hane: mikrosaniye çözünürlüğü yeterli, dosya küçük kalır, platformlar arası aynı çıktı.
            val r = kotlin.math.round(d * 1e6) / 1e6
            val rl = r.toLong()
            if (rl.toDouble() == r) sb.append(rl) else sb.append(r.toString())
        }
    }

    private fun str(s: String, sb: StringBuilder) {
        sb.append('"')
        for (c in s) when (c) {
            '"' -> sb.append("\\\"")
            '\\' -> sb.append("\\\\")
            '\n' -> sb.append("\\n")
            '\r' -> sb.append("\\r")
            '\t' -> sb.append("\\t")
            else -> if (c < ' ') { sb.append("\\u"); sb.append(c.code.toString(16).padStart(4, '0')) } else sb.append(c)
        }
        sb.append('"')
    }

    fun parse(text: String): Any? {
        val p = Parser(text)
        p.ws()
        val v = p.value()
        p.ws()
        if (p.i != text.length) p.fail("fazladan karakter")
        return v
    }

    /** İç içe dizi/nesne sınırı: derin girdi yığını taşırmasın (EK2 E1; uygulamanın dosyalarında derinlik 6'yı geçmez). */
    const val EN_FAZLA_DERINLIK = 64

    private class Parser(val s: String) {
        var i = 0
        var derinlik = 0
        fun fail(msg: String): Nothing = throw IllegalArgumentException("Geçersiz JSON ($msg, konum $i)")
        fun ws() { while (i < s.length && s[i].isWhitespace()) i++ }
        fun value(): Any? {
            if (i >= s.length) fail("beklenmeyen son")
            return when (val c = s[i]) {
                '{', '[' -> {
                    if (++derinlik > EN_FAZLA_DERINLIK) fail("çok derin iç içe yapı")
                    (if (c == '{') obj() else arr()).also { derinlik-- }
                }
                '"' -> string()
                't' -> lit("true", true)
                'f' -> lit("false", false)
                'n' -> lit("null", null)
                else -> if (c == '-' || c.isDigit()) number() else fail("beklenmeyen '$c'")
            }
        }
        fun lit(w: String, v: Any?): Any? { if (!s.startsWith(w, i)) fail("beklenen $w"); i += w.length; return v }
        fun number(): Double {
            val st = i
            if (s[i] == '-') i++
            while (i < s.length && (s[i].isDigit() || s[i] in ".eE+-")) i++
            return s.substring(st, i).toDoubleOrNull() ?: fail("sayı")
        }
        fun string(): String {
            i++
            val sb = StringBuilder()
            while (true) {
                if (i >= s.length) fail("bitmemiş metin")
                val c = s[i++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (i >= s.length) fail("kaçış")
                        when (val e = s[i++]) {
                            '"' -> sb.append('"'); '\\' -> sb.append('\\'); '/' -> sb.append('/')
                            'b' -> sb.append('\b'); 'f' -> sb.append('\u000C'); 'n' -> sb.append('\n')
                            'r' -> sb.append('\r'); 't' -> sb.append('\t')
                            'u' -> { if (i + 4 > s.length) fail("\\u"); sb.append((s.substring(i, i + 4).toIntOrNull(16) ?: fail("\\u")).toChar()); i += 4 }
                            else -> fail("kaçış \\$e")
                        }
                    }
                    else -> sb.append(c)
                }
            }
        }
        fun arr(): List<Any?> {
            i++; ws()
            val out = ArrayList<Any?>()
            if (i < s.length && s[i] == ']') { i++; return out }
            while (true) {
                ws(); out += value(); ws()
                if (i >= s.length) fail("bitmemiş dizi")
                when (s[i++]) { ',' -> continue; ']' -> return out; else -> fail("dizi") }
            }
        }
        fun obj(): Map<String, Any?> {
            i++; ws()
            val out = LinkedHashMap<String, Any?>()
            if (i < s.length && s[i] == '}') { i++; return out }
            while (true) {
                ws(); if (i >= s.length || s[i] != '"') fail("anahtar")
                val k = string(); ws()
                if (i >= s.length || s[i++] != ':') fail("':' bekleniyordu")
                ws(); out[k] = value(); ws()
                if (i >= s.length) fail("bitmemiş nesne")
                when (s[i++]) { ',' -> continue; '}' -> return out; else -> fail("nesne") }
            }
        }
    }
}

/** JSON nesnelerinden güvenli okuma yardımcıları. */
@Suppress("UNCHECKED_CAST")
internal fun Map<String, Any?>.obj(k: String): Map<String, Any?>? = this[k] as? Map<String, Any?>
@Suppress("UNCHECKED_CAST")
internal fun Map<String, Any?>.list(k: String): List<Any?> = (this[k] as? List<Any?>) ?: emptyList()
internal fun Map<String, Any?>.str(k: String): String? = this[k] as? String
internal fun Map<String, Any?>.num(k: String): Double? = (this[k] as? Number)?.toDouble()
internal fun Map<String, Any?>.bool(k: String): Boolean? = this[k] as? Boolean
internal fun Map<String, Any?>.req(k: String): String = str(k) ?: throw PaketException("'$k' alanı eksik")
