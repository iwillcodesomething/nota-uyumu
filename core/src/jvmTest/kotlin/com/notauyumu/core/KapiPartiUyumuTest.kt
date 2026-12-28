package com.notauyumu.core

import com.notauyumu.core.kulliyat.SiniflandiriciKapi
import kotlin.math.sqrt
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * K-124 ([KapiPartiUyumu]): kapının sözlü söyleyişte yanılmasını geri alma, kapının asıl işini (yabancı sesi puanlamamak)
 * bozmadan. Ürünün Söyle sonrası zinciri (SwiftF0 + gerçek mn04 kapısı, [X2Ayar.URUN]) parti uyumu açık ve kapalı koşar.
 * Konuşma vekili `scripts/x2_kulliyat.py` `konusma` ile aynı yapıda: 0,12–0,28 sn heceler, perde tabanın çevresinde
 * (σ 1,6 yarım ses, cümle boyunca 2,5 yarım ses düşüş, ±60 c ızgara dışı), %60 hece başı ünsüz, vibrato yok.
 * Ön-kayıt: docs/olcumler/k124-kapi-sozlu-onkayit.md. Tohum: KAPI_TOHUM_BAS (dev 0, held-out 10), 4 tohum.
 */
class KapiPartiUyumuTest {
    private val sr = InsanSesi.SR
    private val tohumBas = System.getenv("KAPI_TOHUM_BAS")?.toIntOrNull() ?: 0
    init { System.getenv("KABUL_PENCERE")?.let { KapiPartiUyumu.PENCERE_GENIS = it == "1" } } // K-132 karşılaştırması
    private val ayar = ScoringSettings.toleransla(25.0)
    private val acik = X2Ayar.URUN.copy(partiUyumu = true)
    private val kapali = X2Ayar.URUN.copy(partiUyumu = false)
    private class Parti(val ad: String, val enAlt: Int, val enUst: Int, val tini: Double)
    private val partiler = listOf(Parti("Bas", 40, 60, 0.92), Parti("Tenor", 48, 67, 1.0), Parti("Alto", 55, 74, 1.13), Parti("Soprano", 60, 79, 1.22))

    private fun rms(x: FloatArray) = sqrt(x.sumOf { it.toDouble() * it } / x.size)
    private fun olcekle(x: FloatArray, hedef: Double): FloatArray { val g = hedef / rms(x); return FloatArray(x.size) { (x[it] * g).toFloat() } }

    /** Konuşma vekili ([sureSn] boyunca), erkek ya da kadın tabanı. */
    private fun konusma(tohum: Int, sureSn: Double): FloatArray {
        val r = Random(tohum * 977 + 5)
        val kadin = r.nextBoolean()
        val taban = if (kadin) 57 + r.nextDouble() * 7 else 45 + r.nextDouble() * 7
        val notalar = ArrayList<Note>(); val hata = HashMap<Int, Double>()
        var t = r.nextDouble() * 0.8; var g = 0
        while (t < sureSn - 0.3) {
            val cumle = 1.0 + r.nextDouble() * 2.5
            val bas = t; val son = minOf(sureSn - 0.2, t + cumle)
            while (t < son) {
                val d = 0.12 + r.nextDouble() * 0.16
                val m = taban + gauss(r) * 1.6 - 2.5 * (t - bas) / cumle
                val mi = Math.round(m).toInt()
                hata[notalar.size] = (m - mi) * 100 + (r.nextDouble() * 2 - 1) * 60
                notalar += Note(mi, t, d * (0.7 + 0.25 * r.nextDouble()), 1, null, g++)
                t += d
            }
            t += 0.25 + r.nextDouble() * 0.65
        }
        val e = InsanSoyleyici.Eser(VoiceLine("k", "Konuşma", "Konuşma", notalar), listOf(Measure(1, "1", 0.0, sureSn, listOf(0.0))), 120.0)
        return InsanSesi.soyle(e, tohum, InsanSesi.Ayar(vibratoCent = 0.0, kaymaCent = 0.0, soz = 0.6, tini = if (kadin) 1.22 else 1.0, jitterSn = 0.0), hata)
            .copyOf((sureSn * sr).toInt())
    }

    private fun gauss(r: Random): Double { var u = 0.0; while (u == 0.0) u = r.nextDouble(); return sqrt(-2 * kotlin.math.ln(u)) * kotlin.math.cos(2 * Math.PI * r.nextDouble()) }

    private fun olc(e: InsanSoyleyici.Eser, x: FloatArray, a: X2Ayarlari) = SoyleSonrasiOlcum.olc(x, sr, e.line, emptyList(), siniflandirici = SiniflandiriciKapi.siniflandirici, ayar = a)
    private fun puan(e: InsanSoyleyici.Eser, k: List<PitchSample>) = SoyleSonrasiOlcum.puanla(e.line, e.measures, k, ayar, 0.0, e.measures.last().endSec)
    private fun kirmizi(r: NoteResult) = r.evaluated && r.accuracy < 0.5

    @Test
    fun susarkenKonusmaGeriGelmez() {
        val sb = StringBuilder(); var kalanAcik = 0; var kalanKapali = 0; var olculen = 0; var puanAcik = 0; var puanKapali = 0; var kayit = 0
        for (p in partiler) for (t in tohumBas until tohumBas + 4) {
            val e = InsanSoyleyici.melodi(t * 101 + p.enAlt, if (t % 2 == 0) 120.0 else 150.0, olcuSayisi = 8, kisaOran = 0.75, enAlt = p.enAlt, enUst = p.enUst)
            val sure = e.measures.last().endSec + 0.5
            val x = olcekle(konusma(t * 13 + p.enAlt, sure), 0.07)
            val a = olc(e, x, acik); val k = olc(e, x, kapali)
            val o = k.count { it.midi != null || it.kapiOncesi?.midi != null }
            val ka = a.count { it.midi != null }; val kk = k.count { it.midi != null }
            olculen += o; kalanAcik += ka; kalanKapali += kk; kayit++
            if (puan(e, a).puanGosterilir) puanAcik++
            if (puan(e, k).puanGosterilir) puanKapali++
            sb.append("K124 sus-konuşma ${p.ad} t=$t: ölçülen $o, kapıdan geçen kapalı $kk, açık $ka\n")
        }
        sb.append("K124 sus-konuşma toplam: ölçülen $olculen kare; kapıdan geçen uyum kapalı $kalanKapali, açık $kalanAcik; puan verilen kayıt kapalı $puanKapali/$kayit, açık $puanAcik/$kayit\n")
        println(sb)
        assertTrue((kalanAcik - kalanKapali) * 100 <= olculen, "parti uyumu susarken konuşmanın %1'den fazlasını geri getirdi\n$sb")
        assertEquals(puanKapali, puanAcik, "susarken konuşmada puan verilen kayıt değişti\n$sb")
    }

    @Test
    fun soyleyipSusunca_konusmaKirmiziOlmaz() {
        val sb = StringBuilder(); var kirAcik = 0; var kirKapali = 0; var nota = 0; var geriSus = 0; var olcSus = 0
        for (p in partiler) for (t in tohumBas until tohumBas + 4) {
            val e = InsanSoyleyici.melodi(t * 101 + p.enAlt, if (t % 2 == 0) 120.0 else 150.0, olcuSayisi = 8, kisaOran = 0.75, enAlt = p.enAlt, enUst = p.enUst)
            val sure = e.measures.last().endSec + 0.5
            val yari = e.measures[e.measures.size / 2].startSec
            val s = InsanSesi.soyle(e, t * 101 + p.enAlt, InsanSesi.Ayar(tini = p.tini, soz = 1.0)).copyOf((sure * sr).toInt())
            val kn = olcekle(konusma(t * 13 + p.enAlt, sure), rms(s))
            val x = FloatArray(s.size) { i -> if (i < yari * sr) s[i] else kn[i] }
            val ikinci = e.line.notes.filter { it.startSec >= yari + 0.1 }
            val oa = olc(e, x, acik); val ok = olc(e, x, kapali)
            // Mekanizma: korist susarken (ikinci yarı) kapıdan geri gelen kare sayısı
            val bolge = oa.indices.filter { oa[it].timeSec >= yari + 0.1 }
            geriSus += bolge.count { ok[it].kapandi && !oa[it].kapandi }; olcSus += bolge.count { (ok[it].midi ?: ok[it].kapiOncesi?.midi) != null }
            val ra = puan(e, oa).notes.filter { it.note in ikinci }
            val rk = puan(e, ok).notes.filter { it.note in ikinci }
            val ka = ra.count { kirmizi(it) }; val kk = rk.count { kirmizi(it) }
            kirAcik += ka; kirKapali += kk; nota += ikinci.size
            sb.append("K124 söyle-sus-konuşma ${p.ad} t=$t: korist susarken ${ikinci.size} notadan kırmızı kapalı $kk, açık $ka\n")
        }
        sb.append("K124 söyle-sus-konuşma toplam: $nota nota; kırmızı uyum kapalı $kirKapali, açık $kirAcik; korist susarken geri gelen kare $geriSus / $olcSus\n")
        println(sb)
        assertTrue(geriSus * 100 <= olcSus, "parti uyumu korist susarken konuşma karelerini geri getirdi\n$sb")
        assertTrue(kirAcik * 100 <= nota + kirKapali * 100, "parti uyumu korist susarken konuşmayı kırmızıya çevirdi\n$sb")
    }

    @Test
    fun soylerkenKonusmaHaksizKirmiziyiArtirmaz() {
        val sb = StringBuilder(); var kirAcik = 0; var kirKapali = 0; var nota = 0; var dogruAcik = 0; var dogruKapali = 0
        for (p in partiler) for (t in tohumBas until tohumBas + 4) {
            val e = InsanSoyleyici.melodi(t * 101 + p.enAlt, if (t % 2 == 0) 120.0 else 150.0, olcuSayisi = 8, kisaOran = 0.75, enAlt = p.enAlt, enUst = p.enUst)
            val sure = e.measures.last().endSec + 0.5
            val s = InsanSesi.soyle(e, t * 101 + p.enAlt, InsanSesi.Ayar(tini = p.tini, soz = 1.0)).copyOf((sure * sr).toInt())
            val kn = olcekle(konusma(t * 13 + p.enAlt, sure), rms(s) * 0.562) // 5 dB altında (külliyat konusma_5)
            val x = FloatArray(s.size) { s[it] + kn[it] }
            val ra = puan(e, olc(e, x, acik)).notes; val rk = puan(e, olc(e, x, kapali)).notes
            val ka = ra.count { kirmizi(it) }; val kk = rk.count { kirmizi(it) }
            kirAcik += ka; kirKapali += kk; nota += e.line.notes.size
            dogruAcik += ra.count { it.evaluated && !kirmizi(it) }; dogruKapali += rk.count { it.evaluated && !kirmizi(it) }
            sb.append("K124 söyleyiş+konuşma5 ${p.ad} t=$t: ${e.line.notes.size} nota; haksız kırmızı kapalı $kk, açık $ka; doğru kapalı ${rk.count { it.evaluated && !kirmizi(it) }}, açık ${ra.count { it.evaluated && !kirmizi(it) }}\n")
        }
        sb.append("K124 söyleyiş+konuşma5 toplam: $nota nota; haksız kırmızı kapalı $kirKapali, açık $kirAcik; doğru sayılan kapalı $dogruKapali, açık $dogruAcik\n")
        println(sb)
        assertTrue(kirAcik * 100 <= nota + kirKapali * 100, "parti uyumu konuşma altında haksız kırmızıyı %1'den fazla artırdı\n$sb")
    }
}
