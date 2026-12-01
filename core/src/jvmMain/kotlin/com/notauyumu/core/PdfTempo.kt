package com.notauyumu.core

import java.io.ByteArrayOutputStream
import java.util.zip.Inflater

/**
 * PDF'in metin katmanından ilk sayfadaki tempo işaretini okur (UYUM #186): "♩ = 112", "q = 138" (Maestro yazı
 * tipinde q = çeyrek), "Andante". Taranmış (yalnız görüntü olan) PDF'te metin yoktur; o zaman null döner ve tempo
 * elle ya da tap tempo ile verilir (telefonda görüntüden yazı okuma yapılmaz, K-019).
 *
 * Bağımlılıksız, dar bir okuyucu: dolaylı nesneler, nesne akışları (/ObjStm), Flate sıkıştırma, ToUnicode tabloları
 * (Identity-H ve tek baytlı yazı tipleri), Tj/TJ/'/" metin işleçleri. Bulamadığı her durumda null döner; hata atmaz.
 */
object PdfTempo {
    /** Bulunan işaret: çeyrek nota cinsinden tempo ve sayfadaki metin parçası (tanı için). */
    data class Sonuc(val bpm: Double, val metin: String)

    /** İlk sayfanın metni (tanı için); okunamazsa null. */
    fun ilkSayfaMetni(pdf: ByteArray): String? = try { Okuyucu(pdf).ilkSayfaMetni() } catch (e: Exception) { null }

    fun oku(pdf: ByteArray): Sonuc? = try { Okuyucu(pdf).ilkSayfaMetni()?.let(::tempoBul) } catch (e: Exception) { null } catch (e: StackOverflowError) { null }

    /** Sayfa metninde tempo işareti. Sayılı işaret sözlü olandan önce gelir. */
    fun tempoBul(metin: String): Sonuc? {
        // Harf harf konumlanan metinde rakamlar arasında tek boşluk olabilir ("1 1 2")
        val m = Regex("(\\S?)\\s?(\\S?)\\s*=\\s*(\\d(?: ?\\d){1,2})(?! ?\\d)").findAll(metin).firstOrNull { it.groupValues[3].replace(" ", "").toInt() in 30..250 }
        if (m != null) {
            val once = (m.groupValues[1] + m.groupValues[2]).trim()
            // Vuruş birimi: SMuFL (U+E1D2 tam, U+E1D3 yarım, U+E1D5 çeyrek, U+E1D7 sekizlik), Maestro/Petrucci harfleri (w, h, q, e)
            val birim = when {
                once.contains('') || once.endsWith("h") -> 2.0
                once.contains('') || once.endsWith("e") || once.contains('♪') -> 0.5
                else -> 1.0
            } * (if (once.contains('') || once.endsWith(".")) 1.5 else 1.0)
            return Sonuc(m.groupValues[3].replace(" ", "").toDouble() * birim, m.value.trim())
        }
        val alt = metin.lowercase()
        return TempoIsaretleri.sozluTempo(alt)?.let { Sonuc(it, metin.take(40)) }
    }

    private class Okuyucu(pdf: ByteArray) {
        private val s = String(pdf, Charsets.ISO_8859_1)
        private val nesneler = HashMap<Int, String>()

        init {
            Regex("(?<![0-9])(\\d+)\\s+\\d+\\s+obj\\b").findAll(s).forEach { m ->
                val bas = m.range.last + 1
                val son = s.indexOf("endobj", bas).let { if (it < 0) s.length else it }
                nesneler[m.groupValues[1].toInt()] = s.substring(bas, son)
            }
            // Nesne akışları: içlerindeki nesneler (yazı tipi sözlükleri çoğu zaman buradadır)
            for (govde in nesneler.values.toList()) {
                if (!govde.contains("/ObjStm")) continue
                val ac = akis(govde) ?: continue
                val n = sayi(govde, "/N") ?: continue
                val ilk = sayi(govde, "/First") ?: continue
                val bas = ac.substring(0, minOf(ilk, ac.length)).trim().split(Regex("\\s+")).mapNotNull { it.toIntOrNull() }
                for (i in 0 until minOf(n, bas.size / 2)) {
                    val no = bas[2 * i]; val ofs = ilk + bas[2 * i + 1]
                    val sonOfs = if (i + 1 < bas.size / 2) ilk + bas[2 * i + 3] else ac.length
                    if (ofs in 0..ac.length && sonOfs in ofs..ac.length) nesneler.putIfAbsent(no, ac.substring(ofs, sonOfs))
                }
            }
        }

        private fun sayi(d: String, ad: String): Int? = Regex(Regex.escape(ad) + "\\s+(\\d+)").find(d)?.groupValues?.get(1)?.toIntOrNull()
        private fun ref(d: String, ad: String): Int? = Regex(Regex.escape(ad) + "\\s+(\\d+)\\s+\\d+\\s+R").find(d)?.groupValues?.get(1)?.toIntOrNull()

        /** Akış içeriği (Flate açılmış). */
        private fun akis(govde: String): String? {
            val i = govde.indexOf("stream").takeIf { it >= 0 } ?: return null
            var bas = i + 6
            if (govde.getOrNull(bas) == '\r') bas++
            if (govde.getOrNull(bas) == '\n') bas++
            val son = govde.lastIndexOf("endstream").takeIf { it > bas } ?: govde.length
            val ham = govde.substring(bas, son).toByteArray(Charsets.ISO_8859_1)
            val sozluk = govde.substring(0, i)
            if (!sozluk.contains("/FlateDecode")) return String(ham, Charsets.ISO_8859_1)
            val inf = Inflater(); inf.setInput(ham)
            val out = ByteArrayOutputStream(); val buf = ByteArray(8192)
            var guvenlik = 0
            while (!inf.finished() && guvenlik++ < 4096) {
                val n = try { inf.inflate(buf) } catch (e: Exception) { break }
                if (n == 0 && (inf.needsInput() || inf.needsDictionary())) break
                out.write(buf, 0, n)
                if (out.size() > 32 shl 20) break
            }
            inf.end()
            return String(out.toByteArray(), Charsets.ISO_8859_1)
        }

        /** Sözlük değeri: satır içi << … >> ya da dolaylı nesne. */
        private fun sozluk(d: String, ad: String): String? {
            ref(d, ad)?.let { return nesneler[it] }
            val i = Regex(Regex.escape(ad) + "\\s*<<").find(d)?.range?.last ?: return null
            var derinlik = 1; var j = i + 1
            while (j < d.length && derinlik > 0) {
                if (d.startsWith("<<", j)) { derinlik++; j += 2; continue }
                if (d.startsWith(">>", j)) { derinlik--; j += 2; continue }
                j++
            }
            return d.substring(i + 1, maxOf(i + 1, j - 2))
        }

        fun ilkSayfaMetni(): String? {
            // İlk sayfa: kök /Pages ağacında ilk /Page; bulunamazsa nesne sırasında ilk /Page
            val sayfalar = nesneler.entries.filter { Regex("/Type\\s*/Page(?![s\\w])").containsMatchIn(it.value) }.sortedBy { it.key }
            val kok = nesneler.values.firstOrNull { Regex("/Type\\s*/Catalog").containsMatchIn(it) }?.let { ref(it, "/Pages") }
            fun ilkYaprak(no: Int?, derinlik: Int = 0): String? {
                val d = nesneler[no ?: return null] ?: return null
                if (Regex("/Type\\s*/Page(?![s\\w])").containsMatchIn(d)) return d
                if (derinlik > 20) return null
                val kids = Regex("/Kids\\s*\\[\\s*(\\d+)\\s+\\d+\\s+R").find(d)?.groupValues?.get(1)?.toIntOrNull()
                return ilkYaprak(kids, derinlik + 1)
            }
            val sayfa = ilkYaprak(kok) ?: sayfalar.firstOrNull()?.value ?: return null
            // Kaynaklar: sayfada yoksa üst /Pages düğümünden miras
            var kaynak: String? = sozluk(sayfa, "/Resources")
            var ust = ref(sayfa, "/Parent"); var k = 0
            while (kaynak == null && ust != null && k++ < 20) { val p = nesneler[ust] ?: break; kaynak = sozluk(p, "/Resources"); ust = ref(p, "/Parent") }
            val icerik = Regex("/Contents\\s*(\\[[^\\]]*\\]|\\d+\\s+\\d+\\s+R)").find(sayfa)?.groupValues?.get(1) ?: return null
            val akislar = Regex("(\\d+)\\s+\\d+\\s+R").findAll(icerik).mapNotNull { nesneler[it.groupValues[1].toInt()]?.let(::akis) }.joinToString("\n")
            return metin(akislar, kaynak, 0)
        }

        /** Kaynak sözlüğündeki bir alt sözlüğün (/Font, /XObject) adlarını nesne numaralarına eşler. */
        private fun adlar(kaynak: String?, tur: String): Map<String, Int> {
            val d = kaynak?.let { sozluk(it, tur) } ?: return emptyMap()
            return Regex("/([^\\s/<>\\[\\]()]+)\\s+(\\d+)\\s+\\d+\\s+R").findAll(d).associate { it.groupValues[1] to it.groupValues[2].toInt() }
        }

        private class YaziTipi(val ikiBayt: Boolean, val harita: Map<Int, String>)

        private fun yaziTipi(d: String): YaziTipi {
            val ikiBayt = d.contains("/Type0") || d.contains("Identity-H")
            val harita = HashMap<Int, String>()
            ref(d, "/ToUnicode")?.let { nesneler[it] }?.let(::akis)?.let { c ->
                for (blok in Regex("beginbfchar(.*?)endbfchar", RegexOption.DOT_MATCHES_ALL).findAll(c))
                    Regex("<([0-9A-Fa-f]+)>\\s*<([0-9A-Fa-f]+)>").findAll(blok.groupValues[1]).forEach { m -> harita[m.groupValues[1].toInt(16)] = utf16(m.groupValues[2]) }
                for (blok in Regex("beginbfrange(.*?)endbfrange", RegexOption.DOT_MATCHES_ALL).findAll(c))
                    Regex("<([0-9A-Fa-f]+)>\\s*<([0-9A-Fa-f]+)>\\s*(<([0-9A-Fa-f]+)>|\\[([^\\]]*)\\])").findAll(blok.groupValues[1]).forEach { m ->
                        val a = m.groupValues[1].toInt(16); val b = minOf(m.groupValues[2].toInt(16), a + 4096)
                        if (m.groupValues[4].isNotEmpty()) {
                            val h = m.groupValues[4]
                            val taban = h.takeLast(4).toInt(16); val bas = utf16(h.dropLast(4))
                            for (c2 in a..b) harita[c2] = bas + String(Character.toChars(taban + c2 - a))
                        } else Regex("<([0-9A-Fa-f]+)>").findAll(m.groupValues[5]).forEachIndexed { i, x -> harita[a + i] = utf16(x.groupValues[1]) }
                    }
            }
            return YaziTipi(ikiBayt, harita)
        }

        private fun utf16(h: String): String {
            val sb = StringBuilder()
            var i = 0
            while (i + 4 <= h.length) { sb.append(h.substring(i, i + 4).toInt(16).toChar()); i += 4 }
            if (h.length in 1..2) sb.append(h.toInt(16).toChar())
            return sb.toString()
        }

        private fun coz(b: String, yt: YaziTipi?): String {
            if (yt == null) return b
            val sb = StringBuilder()
            if (yt.ikiBayt) { var i = 0; while (i + 1 < b.length) { val c = (b[i].code shl 8) or b[i + 1].code; sb.append(yt.harita[c] ?: ""); i += 2 } }
            else for (ch in b) sb.append(yt.harita[ch.code] ?: ch.toString())
            return sb.toString()
        }

        /**
         * İçerik akışındaki metni sırayla çıkarır; metin blokları (BT…ET) boşlukla ayrılır. Form nesneleri (Do)
         * kendi kaynaklarıyla açılır (en çok 4 düzey).
         */
        private fun metin(c: String, kaynak: String?, derinlik: Int): String {
            val yt = adlar(kaynak, "/Font").mapNotNull { (ad, no) -> nesneler[no]?.let { ad to yaziTipi(it) } }.toMap()
            val xo = adlar(kaynak, "/XObject")
            val sb = StringBuilder()
            var yazi: YaziTipi? = null
            var i = 0
            val n = c.length
            val bekleyen = ArrayList<String>()
            var sonAd: String? = null
            while (i < n) {
                val ch = c[i]
                when {
                    ch == '(' -> { val (str, j) = literal(c, i); bekleyen += str; i = j }
                    ch == '<' && i + 1 < n && c[i + 1] != '<' -> {
                        val j = c.indexOf('>', i).let { if (it < 0) n else it }
                        val h = c.substring(i + 1, j).filter { it.isLetterOrDigit() }.let { if (it.length % 2 == 1) it + "0" else it }
                        bekleyen += h.chunked(2).map { it.toInt(16).toChar() }.joinToString(""); i = j + 1
                    }
                    ch == '/' -> { var j = i + 1; while (j < n && !c[j].isWhitespace() && c[j] !in "/[]()<>") j++; sonAd = c.substring(i + 1, j); i = j }
                    ch.isLetter() || ch == '\'' || ch == '"' -> {
                        var j = i; while (j < n && (c[j].isLetter() || c[j] == '*' || c[j] == '\'' || c[j] == '"')) j++
                        when (c.substring(i, j)) {
                            "Tf" -> yazi = sonAd?.let { yt[it] }
                            "Do" -> if (derinlik < 4) sonAd?.let { xo[it] }?.let { nesneler[it] }?.takeIf { it.contains("/Form") }?.let { f ->
                                akis(f)?.let { sb.append(' ').append(metin(it, sozluk(f.substring(0, f.indexOf("stream").coerceAtLeast(0)), "/Resources") ?: kaynak, derinlik + 1)).append(' ') }
                            }
                            "Tj", "TJ", "'", "\"" -> { bekleyen.forEach { sb.append(coz(it, yazi)) } }
                            "ET" -> sb.append(' ')
                            "Td", "TD", "T*", "Tm" -> sb.append(' ')
                        }
                        bekleyen.clear(); i = j
                    }
                    else -> i++
                }
            }
            return sb.toString().replace(Regex("\\s+"), " ")
        }

        private fun literal(c: String, bas: Int): Pair<String, Int> {
            val sb = StringBuilder(); var i = bas + 1; var derinlik = 1
            while (i < c.length) {
                val ch = c[i]
                when {
                    ch == '\\' && i + 1 < c.length -> {
                        val d = c[i + 1]
                        when {
                            d in '0'..'7' -> { var j = i + 1; var v = 0; while (j < c.length && j < i + 4 && c[j] in '0'..'7') { v = v * 8 + (c[j] - '0'); j++ }; sb.append(v.toChar()); i = j; continue }
                            d == 'n' -> sb.append('\n'); d == 'r' -> sb.append('\r'); d == 't' -> sb.append('\t')
                            d == '\n' || d == '\r' -> {}
                            else -> sb.append(d)
                        }
                        i += 2; continue
                    }
                    ch == '(' -> derinlik++
                    ch == ')' -> { derinlik--; if (derinlik == 0) return sb.toString() to i + 1 }
                }
                sb.append(ch); i++
            }
            return sb.toString() to i
        }
    }
}
