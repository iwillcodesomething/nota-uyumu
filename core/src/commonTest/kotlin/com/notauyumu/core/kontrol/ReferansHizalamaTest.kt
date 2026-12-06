package com.notauyumu.core.kontrol

import com.notauyumu.core.Measure
import com.notauyumu.core.Note
import com.notauyumu.core.Score
import com.notauyumu.core.VoiceLine
import com.notauyumu.core.cikarma.X4Sentez
import com.notauyumu.core.dsp.Fft
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * K-076 aşama 1 birim testleri (sentetik, telifsiz): bilinen ofset / saat kayması / duraklatma / geri sarma; yankılı + bant
 * sınırlı + doymalı + gürültülü sızıntı, korist sesi üstte. Ölçütler (görev): ofset < 1 ms temiz, < 5 ms yankılı; kayma
 * ±%0,005; parça sınırı ±50 ms; referanssız kayıtta "içermiyor".
 */
class ReferansHizalamaTest {
    private val SR = 16000

    /** Rastgele melodi (nota 0,25–0,7 sn, ara sıra kısa susma). */
    private fun melodi(tohum: Int, sure: Double, taban: Int): List<X4Sentez.Nota> {
        val r = Random(tohum); val out = ArrayList<X4Sentez.Nota>()
        var t = 0.05; var p = taban
        while (t < sure - 0.3) {
            val d = 0.25 + 0.45 * r.nextDouble()
            p = (p + r.nextInt(-4, 5)).coerceIn(taban - 7, taban + 9)
            out += X4Sentez.Nota(t, t + d - 0.02, p)
            t += d + if (r.nextDouble() < 0.1) 0.2 else 0.0
        }
        return out
    }

    /** "Hocanın kaydı": iki ses (üst + alt) ve hafif oda gürültüsü. */
    private fun referans(sure: Double, tohum: Int = 1): FloatArray {
        val a = X4Sentez.ses(X4Sentez.uret(SR, sure, melodi(tohum, sure, 67), -45.0, 30.0, tohum.toLong()))
        val b = X4Sentez.ses(X4Sentez.uret(SR, sure, melodi(tohum + 50, sure, 55), -45.0, 20.0, tohum + 7L))
        return FloatArray(a.size) { 0.5f * (a[it] + b[it]) }
    }

    /** Çalınan parça: kayıtta [kb, ke) aralığında referans konumu rb + (t − kb)·hiz. */
    private class P(val kb: Double, val ke: Double, val rb: Double, val hiz: Double) { fun ref(t: Double) = rb + (t - kb) * hiz }

    private fun oynat(ref: FloatArray, parcalar: List<P>, n: Int): FloatArray {
        val y = FloatArray(n)
        for (p in parcalar) {
            val i0 = (p.kb * SR).toInt(); val i1 = minOf(n, (p.ke * SR).toInt())
            for (i in i0 until i1) {
                val pos = p.ref(i.toDouble() / SR) * SR
                val k = floor(pos).toInt(); val f = pos - k
                if (k >= 0 && k + 1 < ref.size) y[i] = ((1 - f) * ref[k] + f * ref[k + 1]).toFloat()
            }
        }
        return y
    }

    /** Hoparlör (bant geçiren + doyma) → oda (doğrudan yol 0'da + rt60 üstel kuyruk) → mikrofon. */
    private fun hoparlorOda(x: FloatArray, rt60: Double, tohum: Int): FloatArray {
        var y = biquad(x, 350.0, yuksek = true)
        y = biquad(y, 6000.0, yuksek = false)
        val tepe = y.maxOf { abs(it) }.coerceAtLeast(1e-6f)
        y = FloatArray(y.size) { (tanh(2.0 * y[it] / tepe) * tepe / 2.0).toFloat() }
        val r = Random(tohum)
        val n = (rt60 * SR).toInt()
        val h = FloatArray(n) { i ->
            if (i == 0) 1f else if (i < 0.002 * SR) 0f
            else (0.35 * exp(-6.9 * i / (rt60 * SR)) * (r.nextDouble() * 2 - 1) * sqrt(0.002 * SR) / sqrt(n / 6.9)).toFloat()
        }
        return Fft.evris(y, h).copyOf(x.size)
    }

    private fun biquad(x: FloatArray, f0: Double, yuksek: Boolean): FloatArray {
        val w = 2 * PI * f0 / SR; val al = sin(w) / (2 * 0.7071); val c = cos(w)
        val b0 = if (yuksek) (1 + c) / 2 else (1 - c) / 2; val b1 = if (yuksek) -(1 + c) else 1 - c; val b2 = b0
        val a0 = 1 + al; val a1 = -2 * c; val a2 = 1 - al
        val y = FloatArray(x.size)
        var x1 = 0.0; var x2 = 0.0; var y1 = 0.0; var y2 = 0.0
        for (i in x.indices) {
            val v = (b0 * x[i] + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2) / a0
            x2 = x1; x1 = x[i].toDouble(); y2 = y1; y1 = v; y[i] = v.toFloat()
        }
        return y
    }

    private fun guc(x: FloatArray): Double = x.sumOf { it.toDouble() * it } / x.size

    /** Kayıt = korist (ayrı melodi) + sızıntı (korist/sızıntı = [duzeyDb]) + beyaz gürültü. */
    private fun kayit(sizinti: FloatArray, sure: Double, duzeyDb: Double, gurultuDb: Double = -50.0, tohum: Int = 3): FloatArray {
        val n = sizinti.size
        val k = X4Sentez.ses(X4Sentez.uret(SR, sure, melodi(tohum + 100, sure, 64), -90.0, 40.0, 9))
        val kg = guc(k).coerceAtLeast(1e-12); val sg = guc(sizinti).coerceAtLeast(1e-12)
        val kat = sqrt(sg / kg * 10.0.pow(duzeyDb / 10))
        val r = Random(tohum); val g = 10.0.pow(gurultuDb / 20)
        return FloatArray(n) { i -> (sizinti[i] + kat * (if (i < k.size) k[i] else 0f) + g * (r.nextDouble() * 2 - 1)).toFloat() }
    }

    private fun ofsetHatasiMs(s: ReferansHizalama.Sonuc, p: P, t0: Double, t1: Double): Double {
        var en = 0.0; var t = t0
        while (t <= t1) { val r = s.referansSn(t); assertTrue(r != null, "t=$t parçada değil: ${s.parcalar}"); en = maxOf(en, abs(r!! - p.ref(t)) * 1000); t += 0.5 }
        return en
    }

    @Test fun temizOfsetMilisaniyeAlti() {
        val ref = referans(30.0)
        val p = P(3.217, 28.217, 0.0, 1.0)
        val x = kayit(oynat(ref, listOf(p), (30.5 * SR).toInt()), 30.5, duzeyDb = 0.0)
        val s = ReferansHizalama.hizala(x, SR, ref, SR)
        assertTrue(s.icerir)
        assertEquals(1, s.parcalar.size, "parçalar: ${s.parcalar}")
        val e = ofsetHatasiMs(s, p, 4.0, 27.5)
        println("temiz: ofset hatası en çok ${fmt(e)} ms, hız ${s.hiz}, parça ${s.parcalar}")
        assertTrue(e < 1.0, "ofset hatası $e ms")
        assertTrue(abs(s.hiz - 1.0) <= 5e-5, "hız ${s.hiz}")
        assertTrue(abs(s.parcalar[0].kayitBas - 3.217) <= 0.05 && abs(s.parcalar[0].kayitSon - 28.217) <= 0.05, "sınırlar ${s.parcalar}")
    }

    @Test fun saatKaymasiKestirilirVeDuzeltilir() {
        val ref = referans(40.0, tohum = 4)
        val p = P(1.5, 39.0, 0.4, 1.0007)
        val x = kayit(oynat(ref, listOf(p), (40.0 * SR).toInt()), 40.0, duzeyDb = 3.0)
        val s = ReferansHizalama.hizala(x, SR, ref, SR)
        val e = ofsetHatasiMs(s, p, 2.5, 38.5)
        println("kayma: hız ${s.hiz} (gerçek 1.0007), ofset hatası en çok ${fmt(e)} ms")
        assertTrue(abs(s.hiz - 1.0007) <= 5e-5, "hız ${s.hiz}")
        assertTrue(e < 1.0, "ofset hatası $e ms")
    }

    @Test fun yankiliBantSinirliGurultuluSizinti() {
        val ref = referans(40.0, tohum = 5)
        val p = P(6.3, 39.5, 0.0, 0.9995)
        val siz = hoparlorOda(oynat(ref, listOf(p), (40.0 * SR).toInt()), rt60 = 0.6, tohum = 5)
        val x = kayit(siz, 40.0, duzeyDb = 6.0, gurultuDb = -38.0)
        val s = ReferansHizalama.hizala(x, SR, ref, SR)
        assertTrue(s.icerir, "içermiyor dedi: z ${s.enIyiZ}")
        val e = ofsetHatasiMs(s, p, 7.5, 38.5)
        println("yankılı: hız ${s.hiz} (gerçek 0.9995), ofset hatası en çok ${fmt(e)} ms, parça ${s.parcalar}")
        assertTrue(e < 5.0, "ofset hatası $e ms")
        assertTrue(abs(s.hiz - 0.9995) <= 5e-5, "hız ${s.hiz}")
    }

    @Test fun duraklatmaParcaSinirlari() {
        val ref = referans(30.0, tohum = 6)
        val a = P(2.0, 12.0, 0.0, 1.0003); val b = P(16.0, 30.0, a.ref(12.0), 1.0003)
        val siz = hoparlorOda(oynat(ref, listOf(a, b), (31.0 * SR).toInt()), rt60 = 0.4, tohum = 6)
        val x = kayit(siz, 31.0, duzeyDb = 3.0, gurultuDb = -45.0)
        val s = ReferansHizalama.hizala(x, SR, ref, SR)
        println("duraklatma: ${s.parcalar}")
        assertEquals(2, s.parcalar.count { !it.kromaYedek }, "parçalar: ${s.parcalar}")
        val (u, v) = s.parcalar.filter { !it.kromaYedek }
        for ((bul, ger) in listOf(u.kayitBas to a.kb, u.kayitSon to a.ke, v.kayitBas to b.kb, v.kayitSon to b.ke))
            assertTrue(abs(bul - ger) <= 0.05, "sınır $bul, gerçek $ger")
        assertTrue(ofsetHatasiMs(s, b, 17.0, 29.0) < 5.0)
    }

    @Test fun geriSarmaParcalari() {
        val ref = referans(30.0, tohum = 7)
        val a = P(1.0, 15.0, 0.0, 1.0); val b = P(15.8, 33.8, 6.0, 1.0)
        val siz = hoparlorOda(oynat(ref, listOf(a, b), (34.5 * SR).toInt()), rt60 = 0.5, tohum = 7)
        val x = kayit(siz, 34.5, duzeyDb = 0.0, gurultuDb = -45.0)
        val s = ReferansHizalama.hizala(x, SR, ref, SR)
        println("geri sarma: ${s.parcalar}")
        val gcc = s.parcalar.filter { !it.kromaYedek }
        assertEquals(2, gcc.size, "parçalar: ${s.parcalar}")
        assertTrue(abs(gcc[1].kayitBas - 15.8) <= 0.05 && abs(gcc[0].kayitSon - 15.0) <= 0.05, "sınırlar $gcc")
        assertTrue(abs(gcc[1].ref(16.5) - b.ref(16.5)) * 1000 < 5.0, "geri sarma sonrası ofset")
        // referansın sonu (24 sn sonra müzik bitti, kuyruk sessiz) parçayı sınırlar
        assertTrue(gcc[1].refSon <= 30.0 + 0.05)
    }

    @Test fun referansiIcermeyenKayit() {
        val ref = referans(30.0, tohum = 8)
        val baska = referans(30.0, tohum = 9)
        val x = kayit(FloatArray((30 * SR)), 30.0, duzeyDb = 0.0, gurultuDb = -40.0).let { k ->
            // sızıntı yok: yalnız korist + gürültü (kulaklık ya da eşliksiz)
            k
        }
        val s = ReferansHizalama.hizala(x, SR, ref, SR)
        println("içermiyor: z ${s.enIyiZ}, parçalar ${s.parcalar}")
        assertFalse(s.icerir, "referanssız kayıtta parça: ${s.parcalar}")
        // başka bir referans çalınmış kayıt da bu referansı içermez; tarama doğru olanı önerir
        val siz = hoparlorOda(oynat(baska, listOf(P(2.0, 29.0, 0.0, 1.0)), 30 * SR), 0.5, 9)
        val y = kayit(siz, 30.0, duzeyDb = 6.0, gurultuDb = -40.0)
        assertFalse(ReferansHizalama.hizala(y, SR, ref, SR).icerir)
        assertFalse(ReferansHizalama.tara(y, SR, ref, SR).icerir)
        assertTrue(ReferansHizalama.tara(y, SR, baska, SR).icerir)
    }

    @Test fun referansNotaEslemesiKromaDtw() {
        // nota: 16 ölçü × 4 nota (0,5 sn), iki hat; referans aynı notanın %8 yavaş ve 0,7 sn boşlukla seslendirilmesi
        val e = eser(16)
        val k = 1.08; val bosluk = 0.7
        val nl = e.lines.flatMap { l -> l.notes.map { X4Sentez.Nota(bosluk + it.startSec * k, bosluk + (it.startSec + it.durationSec) * k - 0.03, it.midi) } }
        val sure = bosluk + e.durationSec * k + 0.5
        val ref = X4Sentez.ses(X4Sentez.uret(SR, sure, nl, -45.0, 25.0, 3))
        val m = ReferansNotaEslemesi.kur(ref, SR, e, notaZamaninda = false)
        assertTrue(m != null, "eşleme yok")
        var en = 0.0
        for (n in e.lines[0].notes) en = maxOf(en, abs(m!!.notaSn(bosluk + n.startSec * k) - n.startSec))
        println("kroma DTW: benzerlik ${m!!.benzerlik}, en büyük hata ${fmt(en)} sn")
        assertTrue(en < 0.3, "eşleme hatası $en sn")
        // "nota zamanında" denen ama tempo farklı referans: özdeş yol reddedilir, DTW kullanılır
        val m2 = ReferansNotaEslemesi.kur(ref, SR, e, notaZamaninda = true)!!
        assertFalse(m2.ozdes)
        // başka eserin referansı oturmaz
        val baska = X4Sentez.ses(X4Sentez.uret(SR, sure, melodi(77, sure, 60) + melodi(78, sure, 50), -45.0, 25.0, 4))
        assertTrue(ReferansNotaEslemesi.kur(baska, SR, e, notaZamaninda = false) == null, "yanlış eser kabul edildi")
    }

    /**
     * K-076 yer sınıflaması: referansta sondan bir önceki nota fermata (×2,2 tutuş) ve ardından 1 sn nefes boşluğu; tutuş
     * adımıyla (1,0) bütün notalar yarım nota süresi (0,5 sn) içinde eşlenir (JVM 0,16 sn, JS 0,32 sn: sentez/kayan nokta farkı).
     * Bu yapay örnekte eski yol da geçiyor (JVM 0,26 sn); yol çalışır/kırılmaz denetimidir, asıl başarısızlık
     * (son ölçülerde 0,8 sn/ölçü biriken gecikme) dev kayıtlarında ölçüldü (docs/olcumler/v5-refustu-yer-siniflama.md).
     */
    @Test fun referansNotaEslemesiFermataTutusu() {
        val e = eser(8)
        val notalar = e.lines[0].notes
        val f = notalar.size - 2                      // fermatalı notanın sırası (aynı anda alt hatta da)
        val tut = 2.2; val nefes = 1.0; val bosluk = 0.5
        fun refSn(t: Double): Double {               // nota saniyesi → referans saniyesi
            val fb = notalar[f].startSec; val fs = fb + notalar[f].durationSec
            return bosluk + when {
                t <= fb -> t
                t <= fs -> fb + (t - fb) * tut
                else -> fb + (fs - fb) * tut + nefes + (t - fs)
            }
        }
        val nl = e.lines.flatMap { l -> l.notes.map { X4Sentez.Nota(refSn(it.startSec), refSn(it.startSec + it.durationSec) - 0.03, it.midi) } }
        val sure = refSn(e.durationSec) + 0.5
        val ref = X4Sentez.ses(X4Sentez.uret(SR, sure, nl, -45.0, 25.0, 5))
        fun hata(m: ReferansNotaEslemesi) = notalar.maxOf { abs(m.notaSn(refSn(it.startSec)) - it.startSec) }
        val eski = ReferansNotaEslemesi.kur(ref, SR, e, notaZamaninda = false)
        val yeni = ReferansNotaEslemesi.kur(ref, SR, e, notaZamaninda = false, tutusCezasi = 0.2)
        assertTrue(yeni != null, "eşleme yok")
        println("fermata: eski en büyük hata ${eski?.let { fmt(hata(it)) }} sn, tutuşlu ${fmt(hata(yeni!!))} sn")
        assertTrue(hata(yeni!!) < 0.5, "tutuşlu eşleme hatası ${hata(yeni)} sn")
        // yer7: durgun tutuş (fermata tutuşu durgun → ucuz tutuş) aynı sınırda; bayraklar kapalıyken tutuşlu yol bit bit aynı
        val durgun = ReferansNotaEslemesi.kur(ref, SR, e, notaZamaninda = false, tutusCezasi = 0.2, durgunTutus = true)
        assertTrue(durgun != null, "durgun eşleme yok")
        println("fermata: durgun tutuşlu ${fmt(hata(durgun!!))} sn")
        assertTrue(hata(durgun) < 0.5, "durgun tutuşlu eşleme hatası ${hata(durgun)} sn")
        val ayni = ReferansNotaEslemesi.kur(ref, SR, e, notaZamaninda = false, tutusCezasi = 0.2, sessizTutus = false, durgunTutus = false)!!
        for (t in 0 until (sure * 10).toInt()) assertEquals(yeni.notaSn(t / 10.0), ayni.notaSn(t / 10.0))
    }

    /** Çok ölçülü iki hatlı eser; ardışık notalar farklı perdede. */
    private fun eser(olcu: Int, sure: Double = 0.5): Score {
        val r = Random(21); var p = 67; var q = 55
        val s = ArrayList<Note>(); val a = ArrayList<Note>()
        for (i in 0 until olcu * 4) {
            var d = 0; while (d == 0) d = r.nextInt(-4, 5); p = (p + d).coerceIn(60, 76)
            q = (q + r.nextInt(-3, 4)).coerceIn(48, 60)
            s += Note(p, i * sure, sure, i / 4 + 1, null, i); a += Note(q, i * sure, sure, i / 4 + 1, null, i)
        }
        val olculer = (0 until olcu).map { k -> val b = k * 4 * sure; Measure(k + 1, "${k + 1}", b, b + 4 * sure, List(4) { b + it * sure }, 4.0) }
        return Score("Ref", null, listOf(VoiceLine("s", "Soprano", "Soprano", s), VoiceLine("a", "Alto", "Alto", a)), olculer, 120.0)
    }

    /**
     * Motor: korist ölçü 5–12'yi, hocanın kaydı (iki hat, %5 yavaş, 1 sn boşluk) hoparlörden ölçü 5'ten çalarken söyler.
     * Yer referans yolundan bulunur; referans verilmeyen ve bayrağı kapalı motor eski yolla bit bit aynı sonucu verir.
     */
    @Test fun motorReferansYoluVeEskiYolAyni() {
        val e = eser(16)
        val k = 1.05; val bosluk = 1.0
        val nl = e.lines.flatMap { l -> l.notes.map { X4Sentez.Nota(bosluk + it.startSec * k, bosluk + (it.startSec + it.durationSec) * k - 0.03, it.midi) } }
        val refSure = bosluk + e.durationSec * k + 0.5
        val ref = X4Sentez.ses(X4Sentez.uret(SR, refSure, nl, -45.0, 25.0, 3))
        // ölçü 5 = nota 16, referansta bosluk + 8·k sn; kayıtta 2,0 sn'de başlar, ölçü 12 sonuna (nota 47) kadar
        val r0 = bosluk + 8.0 * k; val kb = 2.0; val ke = kb + 16.0 * k
        val p = P(kb, ke, r0, 1.0002)
        val sure = ke + 1.0
        val siz = hoparlorOda(oynat(ref, listOf(p), (sure * SR).toInt()), 0.4, 11)
        // korist insan sesi: kendi tınısı, nota başına perde sapması ve rastgele fazlı vibrato, ±30 ms oynak nota başları
        // (X4Sentez sesi referansın aynı sentezli soprano hattıyla örnek örnek aynı fazda olurdu; gerçek şarkıcının dalga
        // biçimi hocanın kaydıyla ilintili değildir)
        val jr = Random(12)
        val sop = e.lines[0].notes.subList(16, 48).map { n -> val b = kb + (n.startSec - 8.0) * k + jr.nextDouble(-0.03, 0.03); X4Sentez.Nota(b + 0.01, b + n.durationSec * k - 0.03, n.midi) }
        val korist = insanSesi(sop, sure, 13)
        val kat = sqrt(guc(siz) / guc(korist) * 10.0.pow(-6.0 / 10)) // sızıntı koristten 6 dB düşük
        val x = FloatArray(korist.size) { (korist[it] + kat * siz[it]).toFloat() }
        val motor = SembolikKontrolMotoru()
        val c = Cikarim.sesten(x, SR)
        val tani = HashMap<String, Double>()
        val s = motor.degerlendir(KontrolGirdisi(x, SR, e, "r", "s", calinanReferans = ref, calinanReferansOrnekleme = SR), c, tani = tani)
        println("motor refüstü: yer ${s.yer}, tanı $tani")
        assertEquals(1.0, tani["ref_yol"], "referans yolu kullanılmadı: $tani")
        val y = assertIs<YerSonucu.Bulundu>(s.yer)
        assertTrue(abs(y.olcuBas - 5) <= 1 && abs(y.olcuSon - 12) <= 1, "yer $y")
        // eski yol: referans yok ↔ bayrak kapalı + referans verilmiş, bit bit aynı JSON
        val eski = motor.degerlendir(KontrolGirdisi(x, SR, e, "r", "s"), c)
        val kapali = SembolikKontrolMotoru(motor.ayar.copy(referansHizalama = false))
            .degerlendir(KontrolGirdisi(x, SR, e, "r", "s", calinanReferans = ref, calinanReferansOrnekleme = SR), c)
        assertEquals(eski.json(), kapali.json())
        // referansı içermeyen kayıtta (yalnız korist) referans verilse de eski yol
        val yalniz = Cikarim.sesten(korist, SR)
        val t2 = HashMap<String, Double>()
        val a1 = motor.degerlendir(KontrolGirdisi(korist, SR, e, "r", "s", calinanReferans = ref, calinanReferansOrnekleme = SR), yalniz, tani = t2)
        val a2 = motor.degerlendir(KontrolGirdisi(korist, SR, e, "r", "s"), yalniz)
        assertTrue(t2["ref_yol"] == null, "içermeyen kayıtta referans yolu: $t2")
        assertEquals(a2.json(), a1.json())
        // K-076 yer sınıflaması bayrakları: açıkça kapalı = varsayılan (bit bit aynı); kural 1 pay 0 = süzgeçsiz (aynı yer);
        // kural 1 pay 1 ve tutuş adımı referans yolunda çalışır, yer yine 5–12 (±1)
        val gk = KontrolGirdisi(x, SR, e, "r", "s", calinanReferans = ref, calinanReferansOrnekleme = SR)
        val acikKapali = SembolikKontrolMotoru(motor.ayar.copy(refNotaTutusCezasi = null, refYerKurali = 0)).degerlendir(gk, c)
        assertEquals(s.json(), acikKapali.json())
        assertEquals(s.yer, SembolikKontrolMotoru(motor.ayar.copy(refYerKurali = 1, refYerPay = 0.0)).degerlendir(gk, c).yer)
        // geri alınan kurallar (Y-90 kayıt zamanında pay, Y-91 bölge sınırı) eski yola düşer
        for (k in listOf(2, 3)) assertEquals(s.yer, SembolikKontrolMotoru(motor.ayar.copy(refYerKurali = k, refYerPay = 1.0)).degerlendir(gk, c).yer)
        val yeni = SembolikKontrolMotoru(motor.ayar.copy(refNotaTutusCezasi = 0.2, refYerKurali = 1, refYerPay = 1.0)).degerlendir(gk, c)
        val y2 = assertIs<YerSonucu.Bulundu>(yeni.yer)
        assertTrue(abs(y2.olcuBas - 5) <= 1 && abs(y2.olcuSon - 12) <= 1, "bayraklı yer $y2")
        // yer7: yer yalnız hizadan (Y1–Y3); açıkça kapalı = varsayılan; açıkken notalar ve hatalar bit bit aynı, yer 5–12 (±1)
        assertEquals(s.json(), SembolikKontrolMotoru(motor.ayar.copy(refYerYazili = false, refYerTutus = null, refYerDurgun = false)).degerlendir(gk, c).json())
        for (a in listOf(motor.ayar.copy(refYerYazili = true), motor.ayar.copy(refYerYazili = true, refYerTutus = 0.2),
            motor.ayar.copy(refYerYazili = true, refYerTutus = 0.2, refYerDurgun = true))) {
            val m = SembolikKontrolMotoru(a)
            val sy = m.degerlendir(gk, c)
            assertEquals(s.notalar, sy.notalar); assertEquals(s.hatalar, sy.hatalar)
            val y3 = assertIs<YerSonucu.Bulundu>(sy.yer)
            assertTrue(abs(y3.olcuBas - 5) <= 1 && abs(y3.olcuSon - 12) <= 1, "yer7 yer $y3 ($a)")
        }
    }

    /** Sentetik şarkıcı: sabit tını (8 harmonik, rastgele genlik), nota başına ±15 sent sapma, rastgele faz ve vibrato fazı, nefes. */
    private fun insanSesi(notalar: List<X4Sentez.Nota>, sure: Double, tohum: Int): FloatArray {
        val r = Random(tohum)
        val tini = DoubleArray(8) { (0.3 + 0.7 * r.nextDouble()) / (it + 1) }
        val y = FloatArray((sure * SR).toInt())
        for (n in notalar) {
            val i0 = (n.bas * SR).toInt(); val i1 = minOf(y.size, (n.son * SR).toInt())
            val sapma = r.nextDouble(-15.0, 15.0); val vf = r.nextDouble(0.0, 2 * PI); val vh = 5.0 + r.nextDouble()
            val fazlar = DoubleArray(8) { r.nextDouble(0.0, 2 * PI) }
            var faz = 0.0
            for (i in i0 until i1) {
                val t = (i - i0).toDouble() / SR
                val f = 440.0 * 2.0.pow((n.midi - 69 + (sapma + 35 * minOf(1.0, t / 0.2) * sin(2 * PI * vh * t + vf)) / 100) / 12)
                faz += 2 * PI * f / SR
                val z = minOf(1.0, t / 0.05) * minOf(1.0, maxOf(0.0, (n.son - n.bas - t) / 0.05))
                var v = 0.0
                for (h in 0 until 8) v += tini[h] * sin((h + 1) * faz + fazlar[h])
                y[i] += (0.25 * z * v + 0.004 * z * (r.nextDouble() * 2 - 1)).toFloat()
            }
        }
        return y
    }

    private fun fmt(d: Double) = (kotlin.math.round(d * 1000) / 1000).toString()
    @Suppress("unused") private fun log2(x: Double) = ln(x) / ln(2.0)
}
