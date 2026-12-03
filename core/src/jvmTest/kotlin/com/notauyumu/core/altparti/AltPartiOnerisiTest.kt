package com.notauyumu.core.altparti

import com.notauyumu.core.AltParti
import com.notauyumu.core.MusicXmlParser
import com.notauyumu.core.align.AltPartiOnerisi
import com.notauyumu.core.transcribe.BasicPitch
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

/**
 * EK3 X3 DoD: alt parti kaydının doğru alt partiye önerilmesi ≥ %95, her parti (Soprano, Alto, Tenor, Bas) için ayrı.
 * Uygulamanın yolu uçtan uca: dört partili eserde hedef parti bölünür, kayıt yalnız bir alt partiyi söyler; parti önce
 * birleşik eserde bulunur (EK2 E2), sonra alt parti önerilir ([AltPartiOnerisi.analiz]).
 *
 * Kayıt: Basic Pitch etkinliği elle kurulur (model gerekmez; 100 kare/sn, [com.notauyumu.core.PartiVarligiTest] ile aynı
 * zarf). Sentetik bozulmalar: kayıt temposu ×0,85–1,20 ve 0–2 sn gecikme, nota başına ±40 ms oynama, %5 yanlış nota
 * (±1 yarım ses), %4 söylenmeyen nota, üst harmonikler (×2, ×3, ×4; başlangıçsız), seyrek gürültü, kayıtların %20'si
 * notadan bir yarım ses kayık, %30'unda öbür alt parti kısık sızıyor. Her partide 30 akorlu ve 10 ses ayrımlı parça; söylenen
 * alt parti sırayla 1 ve 2. "Değerlendirilemedi" (parti bulunamadı ya da öneri yok) doğru sayılmaz; oranı ayrıca yazılır.
 * Ayrıca tek sesli (yol (b)) eserde öneri yoktur: kayıt iki alt partiye de uyar.
 */
class AltPartiOnerisiTest {
    private val kps = 100
    private val zaman: (Int) -> Double = { it / kps.toDouble() }

    private class Yapici(n: Int) {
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

    /** [notalar] (sn, eser zamanı) söylenen alt parti; [sizan] öbür alt parti (kısık) ya da null. */
    private fun kayit(r: Random, notalar: List<AltPartiKulliyati.N>, sizan: List<AltPartiKulliyati.N>?, sure: Double): com.notauyumu.core.transcribe.BasicPitch.Activations {
        val hiz = 0.85 + r.nextDouble() * 0.35
        val gecikme = r.nextDouble() * 2.0
        val kayma = if (r.nextInt(100) < 20) (if (r.nextBoolean()) 1 else -1) else 0
        val y = Yapici(((gecikme + sure * hiz + 1.5) * kps).toInt())
        fun t(sn: Double) = gecikme + sn * hiz
        fun soyle(n: AltPartiKulliyati.N, kat: Float) {
            if (r.nextInt(100) < 4) return
            val yanlis = if (r.nextInt(100) < 5) (if (r.nextBoolean()) 1 else -1) else 0
            val m = n.midi + kayma + yanlis
            val b = t(n.basSn) + (r.nextDouble() - 0.5) * 0.08
            val s = t(n.basSn + n.sureSn) - 0.03 + (r.nextDouble() - 0.5) * 0.04
            val g = (0.6f + r.nextFloat() * 0.35f) * kat
            y.ses(m, b, s, g, true)
            for ((h, k) in listOf(12 to 0.45f + r.nextFloat() * 0.25f, 19 to 0.3f + r.nextFloat() * 0.2f, 24 to 0.25f)) y.ses(m + h, b, s, g * k, false)
        }
        notalar.forEach { soyle(it, 1f) }
        sizan?.forEach { soyle(it, 0.15f + r.nextFloat() * 0.1f) }
        repeat(y.note.size / 40) { val f = r.nextInt(y.note.size); val p = r.nextInt(BasicPitch.N_PITCH); for (k in 0 until 8) if (f + k < y.note.size) y.note[f + k][p] = maxOf(y.note[f + k][p], 0.1f + r.nextFloat() * 0.25f) }
        return y.act()
    }

    private fun olc(aile: Char) {
        val satirlar = ArrayList<String>()
        var dogru = 0; var toplam = 0; var degYok = 0
        val plan = List(30) { AltPartiKulliyati.Yazim.AKOR } + List(10) { AltPartiKulliyati.Yazim.SES }
        plan.forEachIndexed { i, yazim ->
            val p = AltPartiKulliyati.uret(aile, yazim, 1000 + i)
            val eser = AltParti.bol(MusicXmlParser.parse(p.xml.encodeToByteArray()), p.ad)
            val no = 1 + i % 2
            val r = Random(p.tohum * 31 + no)
            val act = kayit(r, if (no == 1) p.t1 else p.t2, if (r.nextInt(100) < 30) (if (no == 1) p.t2 else p.t1) else null, eser.durationSec)
            val s = AltPartiOnerisi.analiz(eser, act, zaman)
            val o = s.oneri
            toplam++
            val bulunan = o?.no
            if (bulunan == null) degYok++ else if (bulunan == no) dogru++
            satirlar += "${p.tohum} $yazim söylenen=$no önerilen=$bulunan lehte=%.2f benzerlik=%s çift=%d parti=%s".format(o?.lehte ?: 0.0, o?.benzerlik?.joinToString("/") { "%.2f".format(it) }, o?.ayirtEden ?: 0, s.ozet?.partiler)
        }
        val oran = dogru.toDouble() / toplam
        val ozet = "ALTPARTI_ONERI ${AltPartiKulliyati.AD[aile]}: doğru %.1f%% ($dogru/$toplam), değerlendirilemedi $degYok/$toplam (%%%.1f)".format(oran * 100, 100.0 * degYok / toplam)
        println(ozet)
        File("build/altparti").apply { mkdirs() }.resolve("oneri-$aile.txt").writeText((listOf(ozet) + satirlar).joinToString("\n") + "\n")
        assertTrue(ozet, oran >= 0.95)
    }

    @Test fun soprano() = olc('S')
    @Test fun alto() = olc('A')
    @Test fun tenor() = olc('T')
    @Test fun bas() = olc('B')

    /** Yol (b): alt partiler aynı notaları söylüyor; ayırt eden nota yok, öneri yok (kayıt ikisine de uyar). */
    @Test
    fun tekSesteOneriYok() {
        for (aile in AltPartiKulliyati.AILELER) {
            val p = AltPartiKulliyati.uret(aile, AltPartiKulliyati.Yazim.TEK, 7)
            val eser = AltParti.bol(MusicXmlParser.parse(p.xml.encodeToByteArray()), p.ad)
            val s = AltPartiOnerisi.analiz(eser, kayit(Random(7), p.t1, null, eser.durationSec), zaman)
            val o = s.oneri
            assertTrue("$aile: ${s.ozet?.partiler}", o != null && o.ayni)
            assertNull(o!!.oneri)
        }
    }
}
