package com.notauyumu.core

import com.notauyumu.core.align.HizalamaGuveni
import com.notauyumu.core.align.KayitAnalizi
import com.notauyumu.core.align.ParcaKaydi
import com.notauyumu.core.align.ScoreAligner
import com.notauyumu.core.paket.Json
import com.notauyumu.core.paket.ScoreCodec
import com.notauyumu.core.transcribe.BasicPitch
import org.junit.After
import org.junit.Test
import java.io.File
import kotlin.math.abs

/**
 * Görev 4 B (DoD 5): Ekrem'in akışı (PDF → Eser hazırla → kayıt ekle → Dinle) uygulamanın kullandığı çekirdek
 * fonksiyonlarıyla yeniden üretilir; kaydın süresi ile uygulamanın %100 çalma süresi karşılaştırılır. Yerel;
 * GERCEK_SES=1 ve GercekSesTest'in önbellekleri (skor, etkinlik) gerekir. Çıktı: testdata-ozel/cikti/kayit-hizi.json
 * (yalnız sayılar).
 *
 * İki yol ölçülür:
 *  - Kayıtla eşleştir (Eser hazırla 2. adım): eser kaydın zamanına taşınır, kayıt 1:1 çalar.
 *  - Parti kaydı ekle: kayıt ölçü ölçü eserin zaman eksenine gerilir. "Önce": eksen notanın temposu (OMR'de
 *    varsayılan 90); "sonra": ilk parti kaydı ekseni kaydın temposuna taşır ([ParcaKaydi.kayitTemposunaUydur]).
 */
class KayitHiziGercekTest {
    @After fun yerelHizalamaSifirla() { com.notauyumu.core.align.ScoreAligner.yerelHizalama = true }
    private val ornekler = listOf(
        Triple("k_z_lc_klar_oldu_mu_1", "K_z_lc_klar_Bass_F_rat.mp3", "k_z_lc_klar_oldu_mu_1.pdf"),
        Triple("Bisiklet_SSATB", "Bisiklet_Bass_yeni.wav", "Bisiklet_SSATB.pdf"),
    )

    @Test
    fun kayitSuresiIleCalmaSuresiEslesir() {
        if (System.getenv("GERCEK_SES") != "1") return
        System.getenv("YEREL")?.let { com.notauyumu.core.align.ScoreAligner.yerelHizalama = it != "0" }
        val ozel = listOf(File("../testdata-ozel"), File("testdata-ozel")).firstOrNull { it.isDirectory } ?: return
        val dizin = System.getenv("SKOR_DIZIN") ?: "skor-g3j"
        val hatalar = ArrayList<String>()
        val sonuc = ArrayList<Map<String, Any?>>()
        for ((eserAd, kayitAd, pdfAd) in ornekler) {
            val kayit = File(ozel, "ses/$kayitAd")
            val skorDosyasi = File(ozel, "cikti/$dizin/$eserAd.json")
            if (!kayit.exists() || !skorDosyasi.exists()) continue
            val sr = BasicPitch.SAMPLE_RATE
            val ses = GercekSesTest.coz(kayit)
            val act = GercekSesTest.etkinlikler(ozel, kayit)
            val pdfTempo = File(ozel, pdfAd).takeIf { it.exists() }?.let { PdfTempo.oku(it.readBytes())?.bpm }
            val raw = ScoreCodec.decode(skorDosyasi.readText())
            val bas = KayitHizi.sarkiBasi(ses, sr)
            val h = KayitHizi.hizali(raw, act, ses.size.toDouble() / sr, pdfTempo, bas)
            // Önce: v2.4.211'de OMR eseri formsuz saklanıyordu (importScanned) ve parti kaydı notanın temposuna geriliyordu
            val hOnce = KayitHizi.hizali(raw.copy(form = null), act, ses.size.toDouble() / sr, pdfTempo, bas)
            val once = KayitHizi.parti(raw.copy(form = null), act, ses, sr, pdfTempo, kayitTemposunaUy = false)
            val sonra = KayitHizi.parti(raw, act, ses, sr, pdfTempo, kayitTemposunaUy = true)
            println("HIZ $eserAd / $kayitAd pdfTempo=$pdfTempo\n  kayıtla eşleştir önce: $hOnce\n  kayıtla eşleştir: $h\n  parti kaydı önce: $once\n  parti kaydı sonra: $sonra")
            sonuc += linkedMapOf("eser" to eserAd, "kayit" to kayitAd, "pdfTempo" to pdfTempo, "hizaliOnce" to hOnce.harita(), "hizali" to h.harita(), "partiOnce" to once.harita(), "partiSonra" to sonra.harita())
            // Görev 5: ölçüt kaydın şarkı kısmına göre (ön sayım tıkırtıları ve kayıt bittikten sonra notadaki son ölçünün
            // kalanı sayılmaz); eşik aynı (±%1). Dosyanın tamamına göre oran raporda kalır.
            if (abs(h.sarkiOrani - 1) > 0.01) hatalar += "$eserAd kayıtla eşleştir: şarkı oranı %.4f".format(h.sarkiOrani)
            if (abs(sonra.sarkiOrani - 1) > 0.01) hatalar += "$eserAd parti kaydı: şarkı oranı %.4f".format(sonra.sarkiOrani)
        }
        File(GercekSesTest.cikti(ozel), "kayit-hizi.json").writeText(Json.write(mapOf("olcumler" to sonuc)))
        if (hatalar.isNotEmpty()) throw AssertionError("Kayıt ile %100 çalma süresi ±%1 dışında: $hatalar")
    }
}

/** Uygulamanın akışları (Library + AppViewModel.openPiece/beginSession) çekirdek düzeyinde, %100 tempoda. */
object KayitHizi {
    data class Olcum(
        val notaTempo: Double, val calmaTempo: Double, val calma: Double, val kayit: Double, val kayitHizi: Double,
        /** Kayıtta ilk ölçünün başladığı an (eser zamanı = kayıt zamanı yollarında) ve son ölçünün bittiği an. */
        val ilkOlcu: Double? = null, val sonOlcu: Double? = null,
        /** Kayıtta şarkının başladığı an, sesten bağımsız ölçülür ([sarkiBasi]; ön sayım tıkırtıları sayılmaz). */
        val sarkiBasi: Double = 0.0,
    ) {
        /** Uygulamanın çaldığı süre / kaydın karşılığı (dosyanın tamamı; ön sayımlı kayıtta yanıltır, yalnız rapor). */
        val oran get() = calma / kayit
        /**
         * Görev 5: uygulamanın ölçü 1'den çaldığı süre (kaydın bittiği yerden sonra son ölçünün kalan kısmı hariç) /
         * kayıtta şarkının başından dosya sonuna kadar geçen süre. İlk ölçü ön sayımın üstüne gerilirse ya da tempo
         * yanlışsa tutmaz.
         */
        val sarkiOrani get() = (calma - maxOf(0.0, (sonOlcu ?: kayit) - kayit)) / (kayit - sarkiBasi)
        override fun toString() = "nota ♩=%.1f, çalınan ♩=%.1f, çalma %.2f sn, kayıt %.2f sn, oran %.4f, kaydın çalma hızı ×%.3f"
            .format(notaTempo, calmaTempo, calma, kayit, oran, kayitHizi) + ", şarkı %.2f sn'de başlıyor, şarkı oranı %.4f".format(sarkiBasi, sarkiOrani)
        fun harita() = linkedMapOf("notaTempo" to notaTempo, "calmaTempo" to calmaTempo, "calmaSn" to calma, "kayitSn" to kayit, "oran" to oran, "kayitHizi" to kayitHizi, "ilkOlcuSn" to ilkOlcu, "sonOlcuSn" to sonOlcu, "sarkiBasiSn" to sarkiBasi, "sarkiOrani" to sarkiOrani)
    }

    /** importScanned: PDF'in metin katmanında tempo varsa eserin tempo ayarı olur; openPiece/analyzeRecording uygular. */
    private fun tempolu(raw: Score, pdfTempo: Double?) = if (pdfTempo != null && raw.tempoBpm > 0) raw.scaled(pdfTempo / raw.tempoBpm) else raw

    /** Uygulamanın gerçek çalma süresi: SynthRenderer'ın ürettiği kare sayısı (ön sayım ve 0,3 sn kuyruk hariç). */
    private fun calmaSuresi(s: Score, from: Double, until: Double): Double {
        val arr = ArrangementBuilder.build(s, s.lines.first().id, MixSettings(backingGain = 0.7f, metronome = false), from, until)
        val sr = 8000
        val r = SynthRenderer(sr, arr, MixSettings(ownGain = 0f, othersGain = 0f, accompanimentGain = 0f, metronome = false, countIn = false))
        val buf = FloatArray(400); var kare = 0L
        do { kare += buf.size } while (r.render(buf))
        return kare.toDouble() / sr - arr.countInSec - 0.3
    }

    /** Library.analyzeRecording + commitAligned → openPiece → beginSession (tüm ölçüler). */
    fun hizali(raw: Score, act: BasicPitch.Activations, kayitSure: Double, pdfTempo: Double?, sarkiBasi: Double = 0.0): Olcum {
        val score = tempolu(raw, pdfTempo)
        val o = KayitAnalizi.analiz(score, act) ?: error("eşleşmedi")
        val (duz, _) = ScoreAligner.correct(o.eser, act)
        val fixed = HizalamaGuveni.kayitIcin(score, o, act, duz)
        val acilan = ScoreCodec.decode(ScoreCodec.encode(fixed.copy(tempoBpm = o.tempo))).formaGoreAc()
        val from = acilan.measures.first().startSec
        val until = acilan.measures.last().endSec
        // Kayıt [from, until) aralığında eser zamanıyla 1:1 okunur (SynthRenderer: örnek = eser zamanı × sr); çalma
        // süresi uygulamanın tüm eseri çaldığı süre, kayıt süresi dosyanın tamamı
        return Olcum(raw.tempoBpm, acilan.tempoBpm, calmaSuresi(acilan, from, until), kayitSure, 1.0, from, until, sarkiBasi)
    }

    /**
     * Library.addPartRecording (ilk parti kaydı) → openPiece (calinacak) → beginSession.
     *  - Önce (v2.4.211): kayıt notanın temposundaki eksene gerilir ([ParcaKaydi.ger]); gerilmiş ses gerçekten üretilir,
     *    çalma süresi onun duyulan kısmı, kayıt süresi asıl kaydın duyulan kısmı.
     *  - Sonra: eksen kaydın zamanı ([ParcaKaydi.eksenKur], [ParcaKaydi.zamanla]); kayıt olduğu gibi çalar, çalma süresi
     *    uygulamanın tüm eseri çaldığı süre (SynthRenderer), kayıt süresi dosyanın tamamı.
     */
    fun parti(raw: Score, act: BasicPitch.Activations, ses: FloatArray, sr: Int, pdfTempo: Double?, kayitTemposunaUy: Boolean): Olcum {
        val score = tempolu(raw, pdfTempo)
        if (!kayitTemposunaUy) {
            val e = ParcaKaydi.esle(score.formaGoreAc(), score, act, null)!!
            val gerilmis = ParcaKaydi.ger(ses, sr, e)
            val hiz = e.kayit.sumOf { it.second - it.first } / e.ana.sumOf { it.second - it.first }
            return Olcum(raw.tempoBpm, score.tempoBpm, duyulanSure(gerilmis, sr), duyulanSure(ses, sr), hiz)
        }
        val eksen = ParcaKaydi.eksenKur(score, act, null, ses.size.toDouble() / sr)!!
        val acik = score.copy(form = eksen.form).formaGoreAc()
        val calinan = ParcaKaydi.zamanla(acik, eksen.capalar)
        // Kaydın kapsadığı ölçüler (ör. Bisiklet bas kaydı 102 ölçünün 75'ini söylüyor; kalanını uygulama sentezle çalar)
        val eslesen = acik.measures.indices.filter { i -> eksen.esleme.ana.any { abs(it.first - acik.measures[i].startSec) < 1e-6 } }
        val from = calinan.measures[eslesen.first()].startSec; val until = calinan.measures[eslesen.last()].endSec
        if (System.getenv("HIZ_AYRINTI") == "1") println("  eksen: ${calinan.measures.size} ölçü, kayıtta ${eslesen.size}, %.2f–%.2f sn, dönüşte tekrar ${eksen.form?.donusteTekrar}".format(from, until))
        return Olcum(raw.tempoBpm, calinan.tempoBpm, calmaSuresi(calinan, from, until), ses.size.toDouble() / sr, 1.0, from, until, sarkiBasi(ses, sr))
    }

    /**
     * Şarkının başladığı an: 50 ms pencere tepesi en yüksek tepenin %15'ini en az 0,3 sn aralıksız aştığı ilk yer
     * (ön sayım tıkırtıları tek pencerelik tepelerdir, sayılmaz).
     */
    fun sarkiBasi(x: FloatArray, sr: Int): Double {
        val p = sr / 20
        val tepe = FloatArray(x.size / p) { i -> var m = 0f; for (j in i * p until (i + 1) * p) m = maxOf(m, abs(x[j])); m }
        val esik = (tepe.maxOrNull() ?: 0f) * 0.15f
        var dizi = 0
        for (i in tepe.indices) { if (tepe[i] > esik) { dizi++; if (dizi >= 6) return (i - 5).toDouble() * p / sr } else dizi = 0 }
        return 0.0
    }

    /** İlk ve son duyulan an arası (50 ms pencerede tepe, en yüksek tepenin %3'ü eşik). */
    fun duyulanSure(x: FloatArray, sr: Int): Double {
        val p = sr / 20
        val tepe = FloatArray(x.size / p) { i -> var m = 0f; for (j in i * p until (i + 1) * p) m = maxOf(m, abs(x[j])); m }
        val esik = (tepe.maxOrNull() ?: 0f) * 0.03f
        val ilk = tepe.indexOfFirst { it > esik }; val son = tepe.indexOfLast { it > esik }
        return if (ilk < 0) 0.0 else (son - ilk + 1).toDouble() * p / sr
    }
}
