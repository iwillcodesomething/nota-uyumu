package com.notauyumu.core.altparti

import com.notauyumu.core.AltParti
import com.notauyumu.core.AltPartiYolu
import com.notauyumu.core.KayittanAltParti
import com.notauyumu.core.MusicXmlParser
import com.notauyumu.core.Note
import com.notauyumu.core.Score
import com.notauyumu.core.align.AltPartiOnerisi
import com.notauyumu.core.align.KayittanAltPartiCikarma
import com.notauyumu.core.transcribe.BasicPitch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.random.Random

/**
 * EK3 X3 (c): notada olmayan bölünme, her parti (Soprano, Alto, Tenor, Bas) için ayrı. Porte tek ses (yol (b),
 * [AltPartiKulliyati.Yazim.TEK]); alt partiler porteden pasaj pasaj ayrılır ([ayir]): 2. alt parti armoniden bir ses
 * aşağı (aralık dışına taşarsa küçük üçlü), 1. alt parti üçlü yukarı, ritim bölünmesi (uzun nota iki sekizlik), susma. Kayıt: Basic Pitch etkinliği elle
 * kurulur ([AltPartiOnerisiTest] ile aynı zarf; model gerekmez): tempo ×0,85–1,20, 0–2 sn gecikme, ±40 ms oynama, üst
 * harmonikler, seyrek gürültü, kayıtların %20'si bir yarım ses kayık. Bu birim testi yöntemin hızlı bekçisidir; asıl
 * ölçüm sentezlenmiş sesle ve gerçek Basic Pitch modeliyle `kulliyat/KulliyatX3cTest`.
 *
 * Ölçüt: doğruluk = doğru nota / max(doğru cevap, önerilen) (perde aynı, başlangıç ±50 ms); çıkarılamayan oranı ayrıca.
 * Öneri (uygulamanın yolu, [AltPartiOnerisi.analiz]): (i) ilk kayıt, grup ortak yolda (porteyle yön; alt parti porteyle
 * aynıysa ayırt edilemez, değerlendirilemedi sayılır); (ii) ikinci kayıt, ilk kaydın çıkarımı kabul edildikten sonra.
 */
class KayittanAltPartiTest {

    /** Doğru cevap (eser zamanı, sn). */
    data class D(val midi: Int, val bas: Double, val sure: Double)

    class Parca(val eser: Score, val aile: Char, val porte: List<D>, val u: List<D>, val l: List<D>)

    companion object {
        const val kps = 100
        val zaman: (Int) -> Double = { it / kps.toDouble() }

        /**
         * Porteden iki alt parti: notalar 2–5'lik pasajlara bölünür; pasajların ~%45'i ayrılır. Ayrılan pasajda tür
         * (tohumla): 2. alt parti aşağıda (3–9 yarım ses), 1. alt parti yukarıda (3–4), 2. alt parti ritmi böler (iki
         * yarım süreli nota, ikincisi bir ton aşağı), 2. alt parti susar. Perdeler partinin aralığında tutulur.
         */
        fun ayir(porte: List<D>, aile: Char, r: Random): Pair<List<D>, List<D>> {
            val ar = AltPartiKulliyati.ARALIK.getValue(aile)
            val u = ArrayList<D>(); val l = ArrayList<D>()
            var i = 0
            while (i < porte.size) {
                val n = 2 + r.nextInt(4)
                val pasaj = porte.subList(i, minOf(porte.size, i + n))
                val z = r.nextInt(100)
                when {
                    z < 55 -> { u += pasaj; l += pasaj }
                    z < 75 -> { u += pasaj; val a = 3 + r.nextInt(7); l += pasaj.map { it.copy(midi = if (it.midi - a >= ar.first - 2) it.midi - a else it.midi - 3) } }
                    z < 87 -> { val a = 3 + r.nextInt(2); u += pasaj.map { it.copy(midi = if (it.midi + a <= ar.last + 2) it.midi + a else it.midi + 3) }; l += pasaj }
                    z < 95 -> {
                        u += pasaj
                        for (d in pasaj) if (d.sure >= 0.99) { val h = d.sure / 2; l += d.copy(sure = h); l += D(d.midi - 2, d.bas + h, h) } else l += d
                    }
                    else -> u += pasaj // 2. alt parti susar
                }
                i += n
            }
            return u to l
        }

        fun uret(aile: Char, tohum: Int): Parca {
            val p = AltPartiKulliyati.uret(aile, AltPartiKulliyati.Yazim.TEK, tohum)
            val eser = AltParti.bol(MusicXmlParser.parse(p.xml.encodeToByteArray()), p.ad, AltPartiYolu.ORTAK)
            val porte = p.t1.map { D(it.midi, it.basSn, it.sureSn) }
            val (u, l) = ayir(porte, aile, Random(tohum * 17 + aile.code))
            return Parca(eser, aile, porte, u, l)
        }

        class Yapici(n: Int) {
            val note = Array(n) { FloatArray(BasicPitch.N_PITCH) }
            val onset = Array(n) { FloatArray(BasicPitch.N_PITCH) }
            fun ses(midi: Int, bas: Double, son: Double, g: Float, onsetVar: Boolean) {
                val p = midi - BasicPitch.MIDI_OFFSET
                if (p !in 0 until BasicPitch.N_PITCH) return
                val f0 = (bas * 100).toInt().coerceAtLeast(0); val f1 = (son * 100).toInt()
                for (f in f0 until minOf(f1, note.size)) {
                    val t = (f - f0).toFloat() / (f1 - f0).coerceAtLeast(1)
                    note[f][p] = maxOf(note[f][p], g * minOf(1f, t * 8f) * (1f - 0.4f * t))
                }
                if (onsetVar) for (f in f0 until minOf(f0 + 3, note.size)) onset[f][p] = 0.9f
            }
            fun act() = BasicPitch.Activations(note.size, note, onset)
        }

        fun kayit(r: Random, notalar: List<D>, sure: Double): BasicPitch.Activations {
            val hiz = 0.85 + r.nextDouble() * 0.35
            val gecikme = r.nextDouble() * 2.0
            val kayma = if (r.nextInt(100) < 20) (if (r.nextBoolean()) 1 else -1) else 0
            val y = Yapici(((gecikme + sure * hiz + 1.5) * kps).toInt())
            fun t(sn: Double) = gecikme + sn * hiz
            for (n in notalar) {
                val m = n.midi + kayma
                val b = t(n.bas) + (r.nextDouble() - 0.5) * 0.08
                val s = t(n.bas + n.sure) - 0.03 + (r.nextDouble() - 0.5) * 0.04
                val g = 0.6f + r.nextFloat() * 0.35f
                y.ses(m, b, s, g, true)
                for ((h, k) in listOf(12 to 0.45f + r.nextFloat() * 0.25f, 19 to 0.3f + r.nextFloat() * 0.2f, 24 to 0.25f)) y.ses(m + h, b, s, g * k, false)
            }
            repeat(y.note.size / 40) { val f = r.nextInt(y.note.size); val p = r.nextInt(BasicPitch.N_PITCH); for (k in 0 until 8) if (f + k < y.note.size) y.note[f + k][p] = maxOf(y.note[f + k][p], 0.1f + r.nextFloat() * 0.25f) }
            return y.act()
        }

        /** Kısa eserde Tenor 2'nin kayıtta söylediği notalar (1. ve 3. ölçüde C4 C4 D4 D4; 2. ve 4. ölçü portedeki F4). */
        val KISA_ALT = listOf(60, 60, 62, 62, 65, 65, 65, 65, 60, 60, 62, 62, 65, 65, 65, 65)

        /** Soprano ve tek sesli Tenor, 4 ölçü (E4 E4 G4 G4, F4 ×4); bölünme notada yok. Android testiyle aynı. */
        fun kisaEser(): String {
            fun nota(adim: String, oktav: Int, akor: Boolean = false) =
                "<note>${if (akor) "<chord/>" else ""}<pitch><step>$adim</step><octave>$oktav</octave></pitch><duration>1</duration><voice>1</voice><type>quarter</type></note>"
            val bas = "<attributes><divisions>1</divisions><time><beats>4</beats><beat-type>4</beat-type></time></attributes>"
            fun sop(n: Int) = "<measure number=\"$n\">${if (n == 1) bas else ""}${(1..4).joinToString("") { nota(if (n % 2 == 1) "C" else "D", 5) }}</measure>"
            fun ten(n: Int) = "<measure number=\"$n\">${if (n == 1) bas else ""}" + (if (n % 2 == 1)
                (1..2).joinToString("") { nota("E", 4) } + (1..2).joinToString("") { nota("G", 4) }
            else (1..4).joinToString("") { nota("F", 4) }) + "</measure>"
            return """<?xml version="1.0"?><score-partwise version="3.1"><work><work-title>Divisi denemesi</work-title></work>
                <part-list><score-part id="P1"><part-name>Soprano</part-name></score-part><score-part id="P2"><part-name>Tenor</part-name></score-part></part-list>
                <part id="P1">${(1..4).joinToString("") { sop(it) }}</part><part id="P2">${(1..4).joinToString("") { ten(it) }}</part></score-partwise>"""
        }

        /** Kısa eserin kaydı: notalar 0,5 sn gecikmeyle ×1,1 yavaş, Basic Pitch kare zamanında (nota 0,9; başta onset). */
        fun kisaKayit(notalar: List<Note>): BasicPitch.Activations {
            val son = notalar.maxOf { it.endSec } * 1.1 + 1.5
            val n = generateSequence(0) { it + 1 }.first { BasicPitch.frameToTime(it) > son }
            val note = Array(n) { FloatArray(BasicPitch.N_PITCH) }; val onset = Array(n) { FloatArray(BasicPitch.N_PITCH) }
            for (x in notalar) {
                val p = x.midi - BasicPitch.MIDI_OFFSET
                val a = 0.5 + x.startSec * 1.1; val b = 0.5 + x.endSec * 1.1 - 0.05
                var ilk = true
                for (f in 0 until n) { val t = BasicPitch.frameToTime(f); if (t >= a && t < b) { note[f][p] = 0.9f; if (ilk) { onset[f][p] = 0.9f; ilk = false } } }
            }
            return BasicPitch.Activations(n, note, onset)
        }

        /** Doğru nota sayısı (birebir, başlangıç sırasıyla; perde aynı, başlangıç ±50 ms). */
        fun dogru(d: List<D>, o: List<Note>): Int {
            val kul = BooleanArray(o.size)
            var n = 0
            for (x in d) {
                val j = o.indices.firstOrNull { !kul[it] && o[it].midi == x.midi && abs(o[it].startSec - x.bas) <= 0.05 } ?: continue
                kul[j] = true; n++
            }
            return n
        }
    }

    private fun olc(aile: Char) {
        var dogruN = 0; var payda = 0; var cik = 0; var oneriN = 0
        var oneri1 = 0; var oneri1Yok = 0; var oneri2 = 0; var oneri2Yok = 0; var oneriSay = 0
        val satirlar = ArrayList<String>()
        for (i in 0 until 12) {
            val p = uret(aile, 3000 + i)
            val hatlar = p.eser.lines.filter { it.altParti != null }.sortedBy { it.altParti!!.no }
            val r = Random(i * 13 + aile.code)
            val act = listOf(kayit(r, p.u, p.eser.durationSec), kayit(r, p.l, p.eser.durationSec))
            for (no in 1..2) {
                val s = KayittanAltPartiCikarma.cikar(p.eser, hatlar[no - 1].id, act[no - 1], zaman)
                val dogruCevap = if (no == 1) p.u else p.l
                val o = s?.oneri?.yeniNotalar.orEmpty()
                val d = dogru(dogruCevap, o)
                dogruN += d; payda += maxOf(dogruCevap.size, o.size); cik += s?.oneri?.cikarilamayan ?: 0; oneriN += o.size
                // (i) ilk kayıt: uygulamanın olağan önerisi, grup ortak yolda (porteyle yön)
                val ilk = AltPartiOnerisi.analiz(p.eser, act[no - 1], zaman).oneri?.no
                oneriSay++
                if (ilk == null) oneri1Yok++ else if (ilk == no) oneri1++
                // (ii) ikinci kayıt: ilk kaydın çıkarımı kabul edildi, öbür kayıt olağan öneriyle
                val kabul = KayittanAltParti.kabulEt(p.eser, hatlar[no - 1].id, o)
                val ob = 3 - no
                val ikinci = AltPartiOnerisi.analiz(kabul, act[ob - 1], zaman).oneri?.no
                if (ikinci == null) oneri2Yok++ else if (ikinci == ob) oneri2++
                satirlar += "${3000 + i} no=$no doğru=$d/${dogruCevap.size} önerilen=${o.size} çıkarılamayan=${s?.oneri?.cikarilamayan} yön=%.2f ilk=$ilk ikinci=$ikinci".format(s?.yon ?: 0.0)
            }
        }
        val oran = dogruN.toDouble() / payda
        val ozet = "X3C_BIRIM ${AltPartiKulliyati.AD[aile]}: doğruluk %.1f%% ($dogruN/$payda), çıkarılamayan %.1f%% ($cik/$oneriN); öneri ilk kayıt %d/%d (değ. yok %d), ikinci kayıt %d/%d (değ. yok %d)"
            .format(oran * 100, 100.0 * cik / maxOf(1, oneriN), oneri1, oneriSay, oneri1Yok, oneri2, oneriSay, oneri2Yok)
        println(ozet)
        File("build/altparti").apply { mkdirs() }.resolve("kayittan-$aile.txt").writeText((listOf(ozet) + satirlar).joinToString("\n") + "\n")
        assertTrue(ozet, oran >= 0.95)
        assertTrue(ozet, oneri2.toDouble() / oneriSay >= 0.95)
        assertTrue(ozet, oneri1 + oneri1Yok == oneriSay) // ilk kayıtta yanlış öneri yok (ayırt edilemeyen sorulur)
    }

    @Test fun soprano() = olc('S')
    @Test fun alto() = olc('A')
    @Test fun tenor() = olc('T')
    @Test fun bas() = olc('B')

    /**
     * Uygulama testindeki kısa eser (Android `AltPartiAndroidTest`, aynı nota): tek sesli Tenor ortak yolla bölünür (iki alt
     * parti portenin notalarını alır); Tenor 2 kayıtta 1. ve 3. ölçüde üçlü aşağı söyler. Çıkarma alt notaları portenin ritmiyle verir.
     */
    @Test
    fun kisaEserdeAltPartiNotalariKayittanGelir() {
        val eser = AltParti.bol(MusicXmlParser.parse(kisaEser().encodeToByteArray()), "Tenor", AltPartiYolu.ORTAK)
        val t2 = eser.lines.first { it.name == "Tenor 2" }
        val alt = KISA_ALT
        val notalar = t2.notes.mapIndexed { i, n -> n.copy(midi = alt[i]) }
        val s = KayittanAltPartiCikarma.cikar(eser, t2.id, kisaKayit(notalar), BasicPitch::frameToTime)!!
        assertEquals(alt, s.oneri.yeniNotalar.map { it.midi })
        assertEquals(t2.notes.map { it.startSec }, s.oneri.yeniNotalar.map { it.startSec })
        assertEquals(8, s.oneri.farkSayisi)
    }

    /** Kabul: yalnız seçilen alt partinin notaları değişir, grubun iki hattı KAYIT yolunda; dogrula grubu bozmaz. */
    @Test
    fun kabulGrubuTutarliTutar() {
        val p = uret('T', 5)
        val h = p.eser.lines.filter { it.altParti != null }.sortedBy { it.altParti!!.no }
        val yeni = listOf(Note(60, 0.0, 1.0, 1, null, 1))
        val k = KayittanAltParti.kabulEt(p.eser, h[1].id, yeni)
        assertEquals(yeni, k.lines.first { it.id == h[1].id }.notes)
        assertEquals(h[0].notes, k.lines.first { it.id == h[0].id }.notes)
        assertTrue(k.lines.filter { it.altParti != null }.all { it.altParti!!.yol == AltPartiYolu.KAYIT })
        assertEquals(k.lines, AltParti.dogrula(k.lines))
        assertTrue(AltParti.gruplar(k).single().farkli)
    }
}
