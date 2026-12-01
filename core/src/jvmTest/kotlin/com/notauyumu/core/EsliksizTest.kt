package com.notauyumu.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** K-024: Eşliksiz söyle. Başlangıç notasından sonra çıkış sessiz; puanlama kulaklıklı yolla aynı. */
class EsliksizTest {
    private val sr = 22050
    private fun demo(): Score = MusicXmlParser.parse(listOf("../app/src/main/assets/isinma-korali.musicxml", "app/src/main/assets/isinma-korali.musicxml").map(::File).first { it.exists() }.readBytes())

    private fun cal(arr: Arrangement): FloatArray {
        val r = SynthRenderer(sr, arr, Esliksiz.MIX)
        val out = ArrayList<Float>(); val buf = FloatArray(1024)
        while (true) { val devam = r.render(buf); buf.forEach { out += it }; if (!devam) break }
        return out.toFloatArray()
    }

    @Test
    fun yalnizBaslangicNotasiVarSonraSessiz() {
        val s = demo(); val parti = s.lines[0]
        val from = s.measures[1].startSec; val until = s.measures[4].endSec
        val arr = Esliksiz.duzen(s, parti.id, from, until, akor = false)
        assertEquals("yalnız başlangıç notası", listOf(SoundKind.CUE), arr.events.map { it.kind })
        val ilk = parti.notes.first { it.endSec > from + 1e-6 }
        assertEquals(ilk.midi, arr.events[0].midi)
        // Uzunluk ve ön sayım normal düzenlemeyle aynı (motor saati eserin sonuna kadar işler)
        val normal = ArrangementBuilder.build(s, parti.id, MixSettings(), from, until)
        assertEquals(normal.lengthSec, arr.lengthSec, 1e-9)
        assertEquals(normal.countInSec, arr.countInSec, 1e-9)
        assertEquals(normal.scoreOffsetSec, arr.scoreOffsetSec, 1e-9)

        val ses = cal(arr)
        assertTrue("eser sonuna kadar çalar", ses.size >= (arr.lengthSec * sr).toInt())
        val sessiz = Esliksiz.sessizlikBaslangici(arr)
        assertTrue("başlangıç notası ön sayımda biter ($sessiz ≥ ${arr.countInSec})", sessiz < arr.countInSec)
        val k = (sessiz * sr).toInt()
        val once = ses.copyOfRange(0, k).maxOf { abs(it) }
        val sonra = ses.copyOfRange(k, ses.size).maxOf { abs(it) }
        assertTrue("başlangıç notası duyulur ($once)", once > 0.05f)
        assertEquals("başlangıç notasından sonra hiç ses yok", 0f, sonra, 0f)
    }

    @Test
    fun akorIstenirseOburPartilerinAyniAndakiNotalari() {
        val s = demo(); val parti = s.lines[0]
        val from = s.measures[0].startSec; val until = s.measures[3].endSec
        val arr = Esliksiz.duzen(s, parti.id, from, until, akor = true)
        val beklenen = s.voices.mapNotNull { l -> l.notes.firstOrNull { it.startSec <= from + 1e-6 && it.endSec > from + 1e-6 }?.midi }.sorted()
        assertEquals(s.voices.size, arr.events.size)
        assertEquals(beklenen, arr.events.map { it.midi }.sorted())
        assertTrue(arr.events.all { it.kind == SoundKind.CUE || it.kind == SoundKind.OTHER })
        assertEquals(1, arr.events.count { it.kind == SoundKind.CUE })
        val ses = cal(arr)
        val k = (Esliksiz.sessizlikBaslangici(arr) * sr).toInt()
        assertTrue(k < arr.countInSec * sr)
        assertEquals("akordan sonra hiç ses yok", 0f, ses.copyOfRange(k, ses.size).maxOf { abs(it) }, 0f)
    }

    @Test
    fun gorselVuruslarOnSayimVeOlcuVuruslari() {
        val s = demo()
        val from = s.measures[1].startSec; val until = s.measures[2].endSec
        val arr = Esliksiz.duzen(s, s.lines[0].id, from, until, akor = false)
        val v = Esliksiz.vuruslar(s, from, until, arr.countInSec)
        val n = s.measures[1].beats.size
        val onSayim = v.filter { it.onSayim }
        assertEquals(n, onSayim.size)
        assertEquals(from - arr.countInSec, onSayim.first().t, 1e-9)
        assertTrue(onSayim.first().guclu)
        assertEquals(s.measures[1].beats + s.measures[2].beats, v.filter { !it.onSayim }.map { it.t })
        assertEquals((1..n).toList() + (1..s.measures[2].beats.size).toList(), v.filter { !it.onSayim }.map { it.sira })
        assertTrue(v.zipWithNext().all { (a, b) -> b.t > a.t })
        assertEquals(-1, Esliksiz.simdikiVurus(v, from - arr.countInSec - 0.01))
        assertEquals(n, Esliksiz.simdikiVurus(v, from + 0.01))
        assertEquals(v.size - 1, Esliksiz.simdikiVurus(v, until + 5))
    }

    @Test
    fun kulaklikAlgilama() {
        assertEquals(KulaklikDurumu.TAKILI, KulaklikAlgilama.durum(listOf(CikisAygiti.DAHILI, CikisAygiti.KABLOLU_KULAKLIK)))
        assertEquals(KulaklikDurumu.TAKILI, KulaklikAlgilama.durum(listOf(CikisAygiti.DAHILI, CikisAygiti.BLUETOOTH_KULAKLIK, CikisAygiti.DIGER)))
        assertEquals(KulaklikDurumu.TAKILI, KulaklikAlgilama.durum(listOf(CikisAygiti.USB_KULAKLIK)))
        assertEquals(KulaklikDurumu.YOK, KulaklikAlgilama.durum(listOf(CikisAygiti.DAHILI)))
        assertEquals(KulaklikDurumu.YOK, KulaklikAlgilama.durum(listOf(CikisAygiti.DAHILI, CikisAygiti.DIS_HOPARLOR)))
        assertEquals(KulaklikDurumu.BELIRSIZ, KulaklikAlgilama.durum(listOf(CikisAygiti.DAHILI, CikisAygiti.DIGER)))
        assertEquals(KulaklikDurumu.BELIRSIZ, KulaklikAlgilama.durum(emptyList()))
    }

    /**
     * Uçtan uca (sahte söyleyiş): mikrofon, odada çalan sesi (başlangıç notası, sonra sessizlik) ve koristin
     * harmonikli sesini duyar. Perde bulucu ve puanlama kulaklıklı yoldakiyle aynıdır (varsayılan ayarlar).
     */
    @Test
    fun esliksizOturumNormalPuanlanir() {
        val s = demo(); val parti = s.lines[3]
        val from = s.measures[0].startSec; val until = s.measures[3].endSec
        val arr = Esliksiz.duzen(s, parti.id, from, until, akor = true)
        val oda = cal(arr)
        fun soyle(kayma: Double): PerformanceReport {
            val mik = FloatArray(oda.size)
            var faz = 0.0
            for (i in mik.indices) {
                val eser = i.toDouble() / sr + arr.scoreOffsetSec
                val n = parti.notes.firstOrNull { eser >= it.startSec + 0.02 && eser < it.endSec - 0.03 }
                var v = 0.3f * oda[i] // hoparlörden mikrofona sızan (yalnız ön sayımda ses var)
                if (n != null) {
                    faz += 2 * PI * Pitch.midiToFreq(n.midi + kayma) / sr
                    v += (0.25 * (sin(faz) + 0.5 * sin(2 * faz) + 0.25 * sin(3 * faz))).toFloat()
                }
                mik[i] = v
            }
            val iz = PitchTracker(sr)
            val ornek = ArrayList<PitchSample>()
            var i = 0
            while (i < mik.size) {
                val e = minOf(mik.size, i + 512)
                val o = iz.push(mik.copyOfRange(i, e))
                for (j in 0 until o.size / 2) {
                    val t = o[2 * j] / sr + arr.scoreOffsetSec - iz.windowSec / 2
                    ornek += PitchSample(t, o[2 * j + 1].takeIf { !it.isNaN() })
                }
                i = e
            }
            return Scorer.evaluate(parti, s.measures, ornek, ScoringSettings(), from, until)
        }
        val dogru = soyle(0.0)
        assertTrue("doğru söyleyen puan alır: ${dogru.overall}", dogru.puanGosterilir && dogru.overall > 0.9)
        val yanlis = soyle(1.0)
        println("ESLIKSIZ_PUAN dogru=%.3f yanlis=%.3f".format(dogru.overall, yanlis.overall))
        assertTrue("yarım ses kayan düşük puan alır: ${yanlis.overall}", yanlis.overall < 0.2)
    }
}
