package com.notauyumu.core

import com.notauyumu.core.align.PartiVarligi
import com.notauyumu.core.transcribe.BasicPitch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * EK2 E2: harmonik farkındalıklı parti varlığı, elle kurulmuş Basic Pitch etkinlikleriyle (model gerekmez; 100 kare/sn).
 * Bas her notayı onset'le söyler; üst harmonikleri (×2, ×3, ×4) onset'siz ve basın zarfıyla duyulur.
 */
class PartiVarligiTest {
    private val kps = 100
    private val zaman: (Int) -> Double = { it / kps.toDouble() }

    private fun nota(midi: Int, bas: Double, sure: Double, i: Int) = Note(midi, bas, sure, i + 1, chordGroup = i)

    /** Bas: G2 C3 D3 E3 ... (her biri 1 sn); tenor: aynı anlarda, kimi bas harmoniğinde (oktav), kimi özgü. */
    private val basNotalar = listOf(43, 48, 50, 52, 45, 47, 43, 48).mapIndexed { i, m -> nota(m, i * 1.0, 0.9, i) }
    private val tenorNotalar = listOf(55, 55, 57, 59, 57, 59, 55, 60).mapIndexed { i, m -> nota(m, i * 1.0, 0.9, i) }
    private val eser = Score("t", null, listOf(VoiceLine("t", "Tenor", "Tenor", tenorNotalar), VoiceLine("b", "Bas", "Bas", basNotalar)),
        (0 until 8).map { Measure(it + 1, "${it + 1}", it * 1.0, it + 1.0, listOf(it * 1.0)) }, 60.0)

    private class Yapici(n: Int) {
        val note = Array(n) { FloatArray(BasicPitch.N_PITCH) }
        val onset = Array(n) { FloatArray(BasicPitch.N_PITCH) }
        /** [midi] notası [bas]–[son] arası; zarf: yükselen ve sönen; [onsetVar] ise başta onset. */
        fun ses(midi: Int, bas: Double, son: Double, g: Float, onsetVar: Boolean, kps: Int = 100) {
            val p = midi - BasicPitch.MIDI_OFFSET
            val f0 = (bas * kps).toInt(); val f1 = (son * kps).toInt()
            for (f in f0 until minOf(f1, note.size)) {
                val t = (f - f0).toFloat() / (f1 - f0)
                note[f][p] = maxOf(note[f][p], g * minOf(1f, t * 8f) * (1f - 0.6f * t))
            }
            if (onsetVar) for (f in f0 until minOf(f0 + 3, note.size)) onset[f][p] = 0.9f
        }
        fun act() = BasicPitch.Activations(note.size, note, onset)
    }

    private fun basSesi(y: Yapici, harmonik: Boolean) {
        for (n in basNotalar) {
            y.ses(n.midi, n.startSec, n.endSec, 0.95f, true)
            if (harmonik) for ((h, g) in listOf(12 to 0.8f, 19 to 0.6f, 24 to 0.5f)) y.ses(n.midi + h, n.startSec, n.endSec, g, false)
        }
    }

    @Test
    fun yalnizBasHarmonikleriylaTekParti() {
        val y = Yapici(900); basSesi(y, harmonik = true)
        val s = PartiVarligi.olc(eser, y.act(), zaman)
        assertEquals(PartiVarligi.Karar.TEK_PARTI, s.karar)
        assertEquals(listOf("b"), s.partiler)
        assertTrue(s.baskinPay >= 0.9)
        assertEquals(0, s.kanitlar.getValue("t").bulunan)
    }

    /** Kayıtta alçak bir ses (notada yok) var; tenorun özgü notası onun ×3'ünde, onset'siz ve zarfını izliyor: harmonik. */
    @Test
    fun kayittakiAlcakSesinHarmonigiVarlikSayilmaz() {
        val y = Yapici(900); basSesi(y, harmonik = false)
        // 2. ölçüde tenor A3 (57) yazılı: kayıtta D2 (38) ve ×3'ü A3 onset'siz
        y.ses(38, 2.0, 2.9, 0.9f, true); y.ses(57, 2.0, 2.9, 0.6f, false)
        val s = PartiVarligi.olc(eser, y.act(), zaman)
        val t = s.kanitlar.getValue("t")
        assertEquals(1, t.harmonik)
        assertEquals(0, t.bulunan)
        assertEquals(PartiVarligi.Karar.TEK_PARTI, s.karar)
    }

    @Test
    fun ikiPartiBagimsizSoyleyinceCokPartili() {
        val y = Yapici(900); basSesi(y, harmonik = true)
        for (n in tenorNotalar) y.ses(n.midi, n.startSec + 0.02, n.endSec, 0.9f, true)
        val s = PartiVarligi.olc(eser, y.act(), zaman)
        assertEquals(PartiVarligi.Karar.COK_PARTILI, s.karar)
        assertEquals(setOf("t", "b"), s.partiler.toSet())
    }

    /** Baskın partinin kendi kanıtı zayıf (kayıt notaya oturmamış gibi): tek parti kesinleşmez, sorulur (reddedilmez). */
    @Test
    fun baskinKanitZayifsaSorulur() {
        val y = Yapici(900)
        val n = basNotalar[3]; y.ses(n.midi, n.startSec, n.endSec, 0.95f, true)
        val s = PartiVarligi.olc(eser, y.act(), zaman)
        assertEquals(PartiVarligi.Karar.SOR, s.karar)
        assertEquals(listOf("b"), s.partiler)
    }

    // ------------------------------------------------------------------ EK3 X4 (C): nota bilgili ayırma enerjisi

    /** Tenor her bas notasının küçük onuncusunda (+15: harmonik değil, hepsi özgü); bas yalnız. */
    private val basX4 = listOf(43, 45, 47, 48, 50, 48, 47, 45).mapIndexed { i, m -> nota(m, i * 1.0, 0.9, i) }
    private val tenorX4 = basX4.mapIndexed { i, n -> nota(n.midi + 15, n.startSec, n.durationSec, i) }
    private val eserX4 = Score("t", null, listOf(VoiceLine("t", "Tenor", "Tenor", tenorX4), VoiceLine("b", "Bas", "Bas", basX4)),
        (0 until 8).map { Measure(it + 1, "${it + 1}", it * 1.0, it + 1.0, listOf(it * 1.0)) }, 60.0)
    private val sr = 22050

    /** Harmonik tınılı, vibratolu ses (NmfAyirmaAyirTest gibi). */
    private fun sentez(notalar: List<Note>, faz: Double, sure: Double = 8.5): FloatArray {
        val x = FloatArray((sure * sr).toInt())
        for (n in notalar) {
            val f0 = 440.0 * Math.pow(2.0, (n.midi - 69) / 12.0)
            val a = (n.startSec * sr).toInt(); val b = minOf(x.size, (n.endSec * sr).toInt())
            var ph = 0.0
            for (i in a until b) {
                val t = (i - a).toDouble() / sr
                ph += 2 * Math.PI * f0 * Math.pow(2.0, 30.0 / 1200 * Math.sin(2 * Math.PI * 5.5 * t + faz)) / sr
                val zarf = minOf(1.0, t / 0.03) * minOf(1.0, (b - i).toDouble() / sr / 0.05)
                var s = 0.0
                for (h in 1..10) s += Math.sin(h * ph) / h
                x[i] += (0.1 * zarf * s).toFloat()
            }
        }
        return x
    }

    /** Basic Pitch basın hepsini, tenorun 8 notasından yalnız birini görüyor (karışımda kaçırma). */
    private fun etkinlikX4(): BasicPitch.Activations {
        val y = Yapici(900)
        for (n in basX4) y.ses(n.midi, n.startSec, n.endSec, 0.95f, true)
        val t = tenorX4[2]; y.ses(t.midi, t.startSec, t.endSec, 0.7f, true)
        return y.act()
    }

    @Test
    fun ayirmaEnerjisiKacirilanPartiyiBulur() {
        val bp = PartiVarligi.olc(eserX4, etkinlikX4(), zaman)
        assertEquals(1, bp.kanitlar.getValue("t").bulunan)
        assertTrue(!bp.kanitlar.getValue("t").var_)
        assertTrue(PartiVarligi.nmfGerekli(bp))
        val b = sentez(basX4, 0.0); val t = sentez(tenorX4, 1.3)
        val s = PartiVarligi.olc(eserX4, etkinlikX4(), zaman, ses = FloatArray(b.size) { b[it] + t[it] }, sr = sr)
        assertTrue("tenor payı ${s.kanitlar.getValue("t").nmf}", s.kanitlar.getValue("t").nmfVar)
        assertEquals(PartiVarligi.Karar.COK_PARTILI, s.karar)
        assertEquals(setOf("t", "b"), s.partiler.toSet())
    }

    /** Kayıtta yalnız bas var; Basic Pitch'in tek "tenor" notası ayırmada enerji almaz: çok partili denmez. */
    @Test
    fun ayirmaYalnizBasdaTenoruVarSaymaz() {
        val s = PartiVarligi.olc(eserX4, etkinlikX4(), zaman, ses = sentez(basX4, 0.0), sr = sr)
        val t = s.kanitlar.getValue("t")
        assertTrue("tenor payı ${t.nmf}", t.nmf != null && !t.nmfVar)
        assertTrue(s.karar != PartiVarligi.Karar.COK_PARTILI)
        assertEquals(listOf("b"), s.partiler)
    }

    /** Hiç bulunmamış parti ayırma payı yüksek olsa da var sayılmaz (ayırma komşu perdeye ve harmoniklere sızar). */
    @Test
    fun hicBulunmayanPartiAyirmaylaVarSayilmaz() {
        val k = PartiVarligi.karar(mapOf(
            "t" to PartiVarligi.Kanit("t", 9, 0, 0, 0, 0.0, 0.0, nmf = 0.4),
            "b" to PartiVarligi.Kanit("b", 20, 18, 16, 0, 0.6, 0.1, nmf = 0.5)))
        assertEquals(PartiVarligi.Karar.TEK_PARTI, k.karar)
        assertEquals(listOf("b"), k.partiler)
    }

    // ------------------------------------------------------------------ EK3 X4 (C) tur 2: tepe belirginliği

    /** Notalar arasında 0,4 sn boşluk (tepe ölçüsü komşu bas notasının harmoniklerini de dışlar); tenor yine +15. */
    private val basT = listOf(43, 45, 47, 48, 50, 48, 47, 45).mapIndexed { i, m -> nota(m, i * 1.2, 0.8, i) }
    private val tenorT = basT.mapIndexed { i, n -> nota(n.midi + 15, n.startSec, n.durationSec, i) }
    private val eserT = Score("t", null, listOf(VoiceLine("t", "Tenor", "Tenor", tenorT), VoiceLine("b", "Bas", "Bas", basT)),
        (0 until 8).map { Measure(it + 1, "${it + 1}", it * 1.2, it * 1.2 + 1.2, listOf(it * 1.2)) }, 50.0)

    /** Basic Pitch yalnız bası görüyor (tenorun bulunan notası 0: ayırma yolu kapalı). */
    private fun yalnizBasEtkinligi(): BasicPitch.Activations {
        val y = Yapici(1000)
        for (n in basT) y.ses(n.midi, n.startSec, n.endSec, 0.95f, true)
        return y.act()
    }

    /** K-054: tepe kanıtı ürün varsayılanında kapalı; bu testler tepe yolunun kendisini sınar (beklentiler aynı). */
    private fun <T> tepeAcik(f: () -> T): T { val eski = PartiVarligi.TEPE_ACIK; PartiVarligi.TEPE_ACIK = true; try { return f() } finally { PartiVarligi.TEPE_ACIK = eski } }

    @Test
    fun tepeKanitiUrunVarsayilanindaKapali() {
        assertTrue(!PartiVarligi.TEPE_ACIK)
        val b = sentez(basT, 0.0, 10.0); val t = sentez(tenorT, 1.3, 10.0)
        val s = PartiVarligi.olc(eserT, yalnizBasEtkinligi(), zaman, ses = FloatArray(b.size) { b[it] + t[it] }, sr = sr)
        assertEquals(null, s.kanitlar.getValue("t").tepe)
    }

    @Test
    fun tepeBelirginligiHicBulunmayanPartiyiBulur() = tepeAcik {
        val b = sentez(basT, 0.0, 10.0); val t = sentez(tenorT, 1.3, 10.0)
        val s = PartiVarligi.olc(eserT, yalnizBasEtkinligi(), zaman, ses = FloatArray(b.size) { b[it] + t[it] }, sr = sr)
        val k = s.kanitlar.getValue("t")
        assertEquals(0, k.bulunan)
        assertTrue("tenor tepe ${k.tepe} / ${k.tepeNota} nota", k.tepeVar)
        assertEquals(PartiVarligi.Karar.COK_PARTILI, s.karar)
        assertEquals(setOf("t", "b"), s.partiler.toSet())
    }

    @Test
    fun tepeBelirginligiYalnizBasdaTenoruVarSaymaz() = tepeAcik {
        val s = PartiVarligi.olc(eserT, yalnizBasEtkinligi(), zaman, ses = sentez(basT, 0.0, 10.0), sr = sr)
        val k = s.kanitlar.getValue("t")
        assertTrue("tenor tepe ${k.tepe} / ${k.tepeNota} nota", k.tepe != null && k.tepeNota >= PartiVarligi.TEPE_EN_AZ_NOTA && !k.tepeVar)
        assertEquals(PartiVarligi.Karar.TEK_PARTI, s.karar)
        assertEquals(listOf("b"), s.partiler)
    }

    /**
     * EK3 X4 (C) tur 3: tepe göreli. Gerçek tek parti kaydında (Kızılcıklar Bas) söylenmeyen alto 10,3 dB tepe veriyordu,
     * söylenen bas 26,3 dB; başvurudan [PartiVarligi.TEPE_BAGIL_DB]'den çok aşağıdaki ya da başvurusuz tepe kanıt değildir.
     */
    @Test
    fun tepeKanitiBasvurudanUzaksaYaDaBasvuruYoksaVarSaymaz() {
        val bas = PartiVarligi.Kanit("b", 20, 18, 15, 0, 0.5, 0.0, tepe = 26.3, tepeNota = 50)
        fun alto(basvuru: Double?) = PartiVarligi.Kanit("a", 20, 0, 0, 0, 0.0, 0.0, tepe = 10.3, tepeNota = 5, tepeBasvuru = basvuru)
        assertTrue(!alto(26.3).tepeVar)
        assertTrue(!alto(null).tepeVar)
        assertTrue(alto(26.3 - PartiVarligi.TEPE_BAGIL_DB + 5).tepeVar)
        val s = PartiVarligi.karar(mapOf("a" to alto(26.3), "b" to bas.copy(tepeBasvuru = 26.3)))
        assertEquals(PartiVarligi.Karar.TEK_PARTI, s.karar)
        assertEquals(listOf("b"), s.partiler)
        assertEquals(PartiVarligi.Karar.COK_PARTILI, PartiVarligi.karar(mapOf("a" to alto(19.0), "b" to bas)).karar)
    }
}
