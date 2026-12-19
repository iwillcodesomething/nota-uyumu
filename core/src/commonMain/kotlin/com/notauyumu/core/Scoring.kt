package com.notauyumu.core

import kotlin.math.abs

/**
 * Mikrofondan gelen tek bir ölçüm. [midi] null ise o anda ses yok. Zaman eser zamanıdır.
 * [guvenilir] false: o an güvenle değerlendirilemedi (ör. hoparlörden aynı perde çalıyor); tahmin edilmez,
 * puana katılmaz.
 * [kapandi] true: kareyi Söyle sonrası ölçümün kapısı (EK3 X2, [KareKapisi]) yabancı ses saydı; [guvenilir] de false.
 * Puan verilmediğinde nedenin (kapı mı, hoparlör mü) seçilmesi için tutulur ([PerformanceReport.puanYokNedeni]).
 * [notaBasiSn]: X5 (p) açıkken kayıtta bu ölçüme en yakın X4 (A) nota başının eser zamanı ([X5NotaDuzeyi.isaretle]); null: yok.
 */
data class PitchSample(val timeSec: Double, val midi: Double?, val guvenilir: Boolean = true, val kapandi: Boolean = false,
                       val notaBasiSn: Double? = null,
                       /** K-123: ölçüm penceresinin (analiz hızında son 1024 örnek) RMS düzeyi; yalnız canlı renk okur, puan okumaz. */
                       val duzey: Double? = null,
                       /** K-124: [kapandi] karede kapı kapatmadan önceki ölçüm ([KapiPartiUyumu] geri alırsa bu kullanılır); puan okumaz. */
                       val kapiOncesi: PitchSample? = null)

enum class Grade { HIT, NEAR, MISS, SILENT }

data class ScoringSettings(
    /** Doğru kabul edilen sapma (cent). Görev 4: varsayılan ±25 (koro hocalarının standardı); "Rahat" ±40. */
    val toleranceCents: Double = 25.0,
    /**
     * Oktav farkını affet. Varsayılan: hayır (K-018): koroda parti kendi oktavında söylenir; affetmek yanlış öğrenmeye
     * yol açar. Ayarlardan açılabilir (ör. erkek, kadın partisini çalışırken).
     */
    val forgiveOctave: Boolean = false,
    /** Bu sapmadan (cent) itibaren nota yanlış sayılır (kırmızı). Tolerans ile bu değer arası "sınır"dır (sarı). docs/PUANLAMA.md. */
    val hataCent: Double = 25.0 * 80.0 / 35.0,
    /**
     * Sert sınır eğrisi (hoparlör modu, K-022): tolerans ile iki katı arası doğrusal olarak 0'a iner. Hoparlörde hedefi
     * bilen ölçer büyük sapmaları hedefe doğru küçük ölçer; yumuşak sınır bandı yanlış notaları sarıya düşürür.
     */
    val sertSinir: Boolean = false,
    /** Deney (EK §3.3, varsayılan kapalı): vibrato için medyan yerine ortalama sapma. */
    val vibratoOrtalama: Boolean = false,
    /** Deney (EK §3.3): notanın başından ve sonundan bu oran puanlanmaz (portamento geçişi); 0 = kapalı. */
    val portamentoPay: Double = 0.0,
    /** Deney (EK §3.3): sesli kısmı bu süreden (sn) kısa nota değerlendirilmez (ünsüz, kısa nota); 0 = kapalı. */
    val enAzSesliSn: Double = 0.0,
    /**
     * Bir notanın bu kadarı sesliyse sessiz anlar (ünsüzler, nefes, perde ölçülemeyen kısa anlar) hata
     * sayılmaz; puan yalnızca sesli ölçümlerden hesaplanır. Daha azı sesliyse eksik kısım hata sayılır.
     */
    val minVoiced: Double = 0.6,
    /**
     * Akort kaymasını affet: koro (özellikle eşliksiz) genel tonu yavaşça yükseltip alçaltabilir; şarkıcı
     * kendi içinde doğru aralıklarla söylüyorsa bu, her notada hata sayılmaz. Son birkaç saniyedeki ortalama
     * sapma (en fazla [maxTuningCents]) referans alınır; genel eğilim ayrıca raporlanır.
     */
    val adaptTuning: Boolean = true,
    val maxTuningCents: Double = 45.0,
    /** Akort kayması yalnız hedefe bu kadar (cent) yakın ölçümlerden hesaplanır (Karar #3: tolerans içi; eskiden 60). */
    val akortKabulCent: Double = 25.0,
    /**
     * Görev 7 A1 (deney, varsayılan kapalı = 0): akort kayması hedefe bakmadan şarkıcının kendi akort ızgarasından
     * ([AkortIzgarasi], ±bu kadar saniyelik pencere; en çok [maxTuningCents]). 0: Karar #3 kestirimi (yukarıda).
     */
    val akortIzgaraSn: Double = 0.0,
    /**
     * Rubato toleransı (sn): şarkıcı notaya biraz geç girer ya da bir sonrakine biraz erken geçerse, notanın
     * başındaki bu süre içinde bir önceki notanın, sonundaki bu süre içinde bir sonraki notanın perdesinde
     * kalan ölçümler hata sayılmaz (değerlendirme dışı).
     */
    val timingToleranceSec: Double = 0.15,
    /** Notanın en az bu kadarı güvenle değerlendirilebilmeli; yoksa nota "değerlendirilemedi" sayılır. */
    val minEvaluated: Double = 0.6,
    /** Nota düzeyinde karar (medyan sapma); false: eski kare oranı yöntemi. */
    val notaDuzeyinde: Boolean = true,
    /** Görev 7 Ek 1 §1, F-a: merkez perde platodan ve vibrato uydurmasıyla (false: Görev 4 kırpılmış ortalaması). */
    val faktorPlatoMerkez: Boolean = false,
    /** F-b: asimetrik güvenlik; plato yoksa ya da ölçer belirsizse birim değerlendirilemedi (asla "doğru" değil). */
    val faktorGuvenlik: Boolean = false,
    /** F-c: kısa birim (< 3 ölçüm ya da < 120 ms) komşu birimlere göre melodik kontur denetimiyle (false: eski ortanca). */
    val faktorKontur: Boolean = true,
    /** X5.2 (K-050) hızlı nota yöntemleri; varsayılan [X5Ayar.URUN] (hepsi kapalı). Söyle sonrası (a) ölçümdedir ([SoyleSonrasiOlcum.olc]). */
    val x5: X5Yontem = X5Ayar.URUN,
    /**
     * K-082 yöntem D (deney, varsayılan kapalı = null): canlı göstergede kısa süreli algısal perde + histerezis
     * ([CanliGosterge]). null: her kare [Scorer.canliDerece] ile (eski davranış). Söyle sonucunu ve Kontrol'ü etkilemez.
     */
    val canliAlgisal: CanliAlgisalAyar? = null,
    /**
     * K-082 yöntem C (deney, varsayılan kapalı = null): akort kayması kestirimi adayı ([AkortKaymasi]). null: Karar #3
     * kestirimi (ya da [akortIzgaraSn]); puanlama bit bit aynı. [adaptTuning] kapalıysa etkisiz.
     */
    val akortKaymasi: AkortKaymaAyar? = null,
    /**
     * K-082 yöntem B (deney, varsayılan kapalı = null): ölçümler puanlamadan önce müzikal zaman penceresiyle (her nota
     * sınırı yazılı yerinin ±Δ çevresinde yerel hizalanır) eser zamanına taşınır ([ZamanPenceresi]); null: bit bit eski.
     */
    val zamanPenceresi: ZamanPenceresi.Ayar? = null,
    /**
     * K-082 yöntem A (varsayılan KAPALI = null): tek perdeli birimin merkezi algısal perdeden ([AlgisalPerde]: uyarlamalı
     * sabitlenme → bırakılma çekirdeği, vibrato döngü ortalaması); pencere notanın yazılı başından. Ön-kayıt k082-A-onkayit.md.
     */
    val algisalPerde: AlgisalAyar? = null,
    /**
     * K-082 yöntem P (varsayılan kapalı = null; ön-kayıt k082-P-onkayit.md): [PerdeGuveni] şüpheli işaretlediği kareler
     * birimden yalnız yeterince güvenilir kare kalırsa çıkarılır, kalmazsa eski hâliyle sayılır (gri üretmez).
     */
    val perdeGuveni: PerdeGuveniAyar? = null,
    /**
     * K-089 (varsayılan AÇIK): kaydın genel zaman kayması (kulaklık/Bluetooth gecikmesinin telafiden farkı, eşliğin
     * arkasından gelme) söylenen perde izinden kestirilir, ölçümler eser zamanına taşınır ([ZamanKaymasi]). Kayma yoksa
     * (kazanç eşiği) ölçümler aynen kalır. null: kapalı (eski davranış).
     */
    val zamanKaymasi: ZamanKaymasi.Ayar? = ZamanKaymasi.URUN,
    /**
     * K-089 (varsayılan AÇIK): kısa nota kuralı birimleri zincirlemez; birimde en çok bir farklı perdeli uzun (≥ 150 ms)
     * nota olur, kısa notalar ona katılır ([Scorer.birimler]). false: eski zincir (kısa notalar uzunları birbirine bağlar).
     */
    val zincirSinirli: Boolean = true,
    /**
     * K-107 (ön-kayıt docs/olcumler/k107-kisa-uye-onkayit.md): karışık birim (merkez uzun notanın karelerinden, K-089)
     * kırmızıysa, farklı perdeli kısa üye bu kararı devralmaz; kendi penceresinde ≥ 3 güvenilir kare varsa kendi
     * karelerinden puanlanır (yoksa eskisi gibi devralır, gri üretilmez). Birim yeşilse hiçbir şey değişmez.
     */
    val kisaUyeAyri: Boolean = true,
    /**
     * K-114 (varsayılan AÇIK; ön-kayıt docs/olcumler/k114-uzun-uye-onkayit.md): [zincirSinirli] açıkken birimde zaten uzun bir nota ve
     * farklı perdeli bir nota varsa gelen uzun nota her zaman yeni birim başlatır; aynı perde ve kısa nota kuralları
     * bunu aşamaz (doğru söylenen ikinci uzun nota yanlış söyleneni birim merkezinde örtmesin). Saf aynı perdeli zincir
     * ve melizma değişmez.
     */
    val uzunAyri: Boolean = true,
) {
    companion object {
        /**
         * Görev 4: tolerans seçimi (±25 varsayılan, ±40 "Rahat"). Kırmızı eşiği toleransla ölçeklenir (35 → 80 oranı),
         * ama hiçbir ayarda 80 centin üstüne çıkmaz: ≥ 80 c hiçbir ayarda yeşil değildir. Akort kayması tolerans içinden.
         */
        fun toleransla(tol: Double): ScoringSettings =
            ScoringSettings(toleranceCents = tol, hataCent = minOf(80.0, tol * 80.0 / 35.0), akortKabulCent = tol)
    }
}

/**
 * Şarkıcının o anki akort kaymasını izler: hedefe yakın (tolerans içi ±35 cent, Karar #3) sesli ölçümlerin son [windowSec]
 * saniyedeki medyanı, ±[maxCents] ile sınırlı.
 */
class TuningTracker(private val windowSec: Double = 6.0, private val maxCents: Double = 45.0, private val kabulCent: Double = 35.0) {
    private val buf = ArrayDeque<Pair<Double, Double>>()
    fun push(timeSec: Double, cents: Double) {
        if (kotlin.math.abs(cents) > kabulCent) return
        buf.addLast(timeSec to cents)
        while (buf.isNotEmpty() && buf.first().first < timeSec - windowSec) buf.removeFirst()
    }
    fun offset(): Double {
        if (buf.size < 15) return 0.0
        val s = buf.map { it.second }.sorted()
        return s[s.size / 2].coerceIn(-maxCents, maxCents)
    }
}

/**
 * Görev 7 Ek 1 §1.4: birimin puanlama sonucunun nedeni. Android ve web aynı enum'u kullanır; korist arayüzünde sade
 * açıklama, hazırlayan CSV'sinde kodun kendisi görünür.
 */
enum class NedenKodu {
    DOGRU, SINIR, HATA_PERDE, HATA_OKTAV, KONTUR_DOGRU, KONTUR_SINIR, KONTUR_HATA,
    DEG_YOK_KISA, DEG_YOK_PLATO, DEG_YOK_BELIRSIZ, DEG_YOK_AYRISMA, DEG_YOK_HIZALAMA, DEG_YOK_ARKAPLAN;

    val degerlendirildi: Boolean get() = !name.startsWith("DEG_YOK")

    /**
     * Koriste gösterilecek sade açıklamanın anahtarı (Android strings.xml `neden_*`, web metinler.ts `neden.*`); yalnız
     * değerlendirilemeyen kodlar için. Aynı anlamdaki kodlar tek açıklamada birleşir.
     */
    val aciklamaAnahtari: String? get() = when (this) {
        DEG_YOK_KISA -> "kisa"
        DEG_YOK_PLATO, DEG_YOK_BELIRSIZ, DEG_YOK_AYRISMA -> "belirsiz"
        DEG_YOK_HIZALAMA -> "hizalama"
        DEG_YOK_ARKAPLAN -> "arkaplan"
        else -> null
    }

    companion object {
        /** Değerlendirilemeyen birimlerin açıklama anahtarına göre sayısı (birim başına bir; en sık önce). */
        fun degerlendirilemeyenOzeti(notlar: List<NoteResult>): List<Pair<String, Int>> =
            notlar.distinctBy { if (it.grup >= 0) -1 - it.grup else it.note.chordGroup }.mapNotNull { it.neden?.aciklamaAnahtari }
                .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key to it.value }
    }
}

data class NoteResult(
    val note: Note,
    /** 0..1: notanın değerlendirilen süresinin ne kadarında doğru perdedeydin. */
    val accuracy: Double,
    /** Ses verilen ölçümlerde ortalama işaretli sapma (cent); + tiz, - pes. Ses yoksa null. */
    val meanCents: Double?,
    /** Notanın ne kadarında ses vardı. */
    val voicedRatio: Double,
    /** false: nota güvenle değerlendirilemedi (hoparlör); puana ve ölçü sonucuna katılmaz, arayüzde gri. */
    val evaluated: Boolean = true,
    /** Kararın dayandığı medyan sapma (cent, akort kayması düşülmüş, işaretli); ses yoksa null. docs/PUANLAMA.md. */
    val medyanSapma: Double? = null,
    /** true: notanın ölçüsü kayda tam oturmadı (hizalama güveni düşük, GOREV-3-EK §2.1); puana katılmaz, gri. */
    val hizalamaGuvensiz: Boolean = false,
    /** Görev 7 Ek 1 §1.2: kısa birim (< 3 ölçüm ya da < 120 ms). */
    val kisaBirim: Boolean = false,
    /** Görev 7 Ek 1 §1.4: neden kodu (null: hesaplanmadı, eski yollar). */
    val neden: NedenKodu? = null,
    /** Birlikte puanlanan nota grubunun kimliği (bağ, legato zinciri, melizma; Görev 4 A); -1: nota kendi başına. */
    val grup: Int = -1,
)

/**
 * EK3 X2: puan verilmeyen sonucun nedeni (metin anahtarı [anahtar]: Android `hoparlor_puan_yok` / `kapi_puan_yok`, web
 * `M.sonuc.puanVerilmedi` / `M.sonuc.puanVerilmediKapi`).
 */
enum class PuanYokNedeni(val anahtar: String) { HOPARLOR("hoparlor"), KAPI("kapi") }

data class MeasureResult(val measureIndex: Int, val label: String, val accuracy: Double)

data class PerformanceReport(
    val lineName: String,
    val overall: Double,
    val notes: List<NoteResult>,
    val measures: List<MeasureResult>,
    /** Bütün sesli ölçümlerin ortalama işaretli sapması: genel pes/tiz eğilimi. */
    val tendencyCents: Double?,
    val voicedRatio: Double,
    /** Güvenle değerlendirilen notaların oranı (süre ağırlıklı); kulaklıkla 1. */
    val evaluatedRatio: Double = 1.0,
    /** Notası olan ölçülerden hizalama güveni yeterli olup değerlendirilenlerin oranı (GOREV-3-EK §2.1); notadan gelen eserde 1. */
    val degerlendirilenOlcuOrani: Double = 1.0,
    /** Çalışılan aralıkta bir bölümün yarısından fazlası kayda oturmadı: kaydı ve formu kontrol etmesi önerilir. */
    val kayitKontrolOnerilir: Boolean = false,
    /**
     * EK3 X2: Söyle sonrası kapı ([PitchSample.kapandi]) yüzünden değerlendirilemeyen notaların oranı (süre ağırlıklı,
     * [evaluatedRatio] ile aynı payda). Kapı kapalıyken 0.
     */
    val kapiDegerlendirilemeyenOran: Double = 0.0,
    /** K-082 C: [ScoringSettings.akortKaymasi] açıkken kestirilen akort kaymasının özeti (ayrıca bildirilir); kapalıyken null. */
    val akortKaymasi: AkortKaymaOzeti? = null,
) {
    /**
     * 2.9: puan gösterilebilir mi. Hoparlörde notaların yarısından azı güvenle değerlendirildiyse (ör. eserin çoğu
     * çalan partilerle unison) birkaç notadan çıkan puan güvenilmez; gösterilmez.
     */
    val puanGosterilir: Boolean get() = evaluatedRatio >= MIN_DEGERLENDIRILEN_ORAN

    /**
     * EK3 X2: puan gösterilmiyorsa koriste söylenecek neden. Değerlendirilemeyen sürenin yarıdan fazlasını Söyle sonrası
     * kapı kapattıysa [PuanYokNedeni.KAPI] (arka planda konuşma ya da başka ses), değilse [PuanYokNedeni.HOPARLOR]
     * (X2 öncesi tek metin). Puan gösteriliyorsa null.
     */
    val puanYokNedeni: PuanYokNedeni? get() = when {
        puanGosterilir -> null
        kapiDegerlendirilemeyenOran * 2 > 1.0 - evaluatedRatio -> PuanYokNedeni.KAPI
        else -> PuanYokNedeni.HOPARLOR
    }

    companion object { const val MIN_DEGERLENDIRILEN_ORAN = 0.5 }

    /** Paylaşım kartı ve metni için en zayıf ölçüler; çalışma önerisi [Sonuc.zorYerler] (GOREV-5 T5). */
    fun weakestMeasures(count: Int = 3): List<MeasureResult> = Sonuc.enZayifOlculer(measures, count)
}

/**
 * X5.1 teşhisi (gözlem; puanı değiştirmez): bir puanlama biriminin ayrıntısı ([Scorer.evaluate] `tani`). [bas]–[bit]:
 * puanlanan pencere (giriş payı ve çıkış payı düşülmüş); [pay]: birim içi zamanlama (rubato) payı; [kareler]: penceredeki
 * her ölçüm. [asama]: birimin hangi dalda sonuçlandığı.
 */
class BirimTani(val notalar: List<Note>, val bas: Double, val bit: Double, val pay: Double, val kareler: List<KareTani>, val asama: Asama) {
    enum class Asama {
        /** Ölçü hizalaması güvensiz: değerlendirilemedi. */
        HIZALAMA,
        /** Pencerede ölçüm yok (birim giriş/çıkış payından kısa): sonuç yok. */
        BOS,
        /** Güvenilir ölçüm az (arka plan, kapı): değerlendirilemedi. */
        ARKAPLAN,
        /** Kısa birim: kontur denetimine (F-c) gitti. */
        KISA,
        /** X5.2 (b): geçiş bölgesi dışlandıktan sonra kararlı çekirdekte < 3 güvenilir kare: değerlendirilemedi. */
        CEKIRDEK,
        /** Merkez perdeyle puanlandı. */
        OLCUM,
    }
}

/**
 * X5.1: bir ölçümün birimdeki işlenişi. [secilen]: sapmanın hesaplandığı aday nota (birim içinde o anki üye ya da pay
 * içindeyse komşu üye); [sapma]: akort düşülmüş sapma (cent); [rubato]: komşu birimin perdesinde olduğu için değerlendirme
 * dışı kalan ölçüm. [midi] null: ses yok.
 */
class KareTani(val t: Double, val midi: Double?, val guvenilir: Boolean, val kapandi: Boolean, val secilen: Note?, val sapma: Double?, val rubato: Boolean)

object Scorer {
    /** Birim kuralları (Görev 4): aralıksız sayılan boşluk, tek başına puanlanmayan kısa nota. */
    const val BITISIK_SN = 0.03
    const val KISA_NOTA_SN = 0.15
    /** Zamanlama (rubato) payı: birim süresinin bu oranı, en az [ZAMANLAMA_EN_AZ_SN], en çok ayardaki değer. */
    const val ZAMANLAMA_ORANI = 0.25
    const val ZAMANLAMA_EN_AZ_SN = 0.05
    /** Giriş/çıkış geçişi sayılan sapma: birimin ortancasından bu kadar uzak baştaki ve sondaki ölçümler. */
    const val GECIS_CENT = 50.0
    /** Merkez hesabında aykırı sayılan sapma (ortancadan, cent). */
    const val AYKIRI_CENT = 100.0
    /** Görev 7 A1: plato eğimi (c/sn), en kısa plato (sn), vibrato genliği, rampa sınırı ve belirsizlik eşikleri (cent). */
    const val PLATO_EGIM = 400.0
    /** Görev 7 Ek 1 §1.2: kısa birim süresi (sn) ve kontur eşikleri (cent); komşu birim en çok bu kadar uzakta (sn). */
    const val KISA_SN = 0.12
    const val KONTUR_DOGRU_CENT = 50.0
    const val KONTUR_HATA_CENT = 80.0
    const val KONTUR_KOMSU_SN = 1.0
    const val PLATO_SN = 0.08
    /** Kayan ortanca yarı penceresi (sn): 5 Hz'lik vibratonun bir periyodunu kapsar, eğim vibratoyla kırılmaz. */
    const val PLATO_PENCERE = 0.1
    const val VIBRATO_CENT = 30.0
    const val RAMPA_CENT = 25.0
    const val BELIRSIZ_STD = 45.0
    const val BELIRSIZ_FARK = 25.0
    /** Kırmızı eşiğinde kayan nokta payı (cent): 80,0 c'lik sapma 79,99999 hesaplansa da kırmızıdır. */
    const val ESIK_PAYI = 1e-6

    /**
     * Görev 4: puanlama birimleri. Bir birim, birlikte tek nota gibi puanlanan ardışık akor gruplarıdır:
     * aynı perdeli ve aralıksız ardışık notalar (bağ ve legato zinciri; OMR bağı kaybetse de), 150 ms'den kısa
     * notalar (tek başına güvenilir ölçülemez, komşusuyla birleşir) ve söz varsa aynı heceye düşen notalar (melizma).
     */
    fun birimler(groups: List<List<Note>>, sozVar: Boolean, zincirKes: Boolean = false, tekrarAyri: Boolean = false,
                 /** X5 (p): true dönen grup hiçbir kuralla komşusuyla birleşmez (nota düzeyi karar verildi). */
                 ayri: ((List<Note>) -> Boolean)? = null,
                 /** K-089 (ürün: açık): kısa notalar zinciri uzun notaları birbirine bağlamaz ([ScoringSettings.zincirSinirli]). */
                 zincirSinirli: Boolean = false,
                 /** K-114 ([ScoringSettings.uzunAyri]): ikinci uzun nota, birim saf aynı perdeli zincir değilse yeni birim. */
                 uzunAyri: Boolean = false): List<List<List<Note>>> {
        val out = ArrayList<MutableList<List<Note>>>()
        for (g in groups) {
            val son = out.lastOrNull()?.last()
            val bitisik = son != null && g.first().startSec - son.first().endSec < BITISIK_SN && (ayri == null || !ayri(g) && !ayri(son))
            // X5.2 (h) [tekrarAyri]: aynı perdeli bitişik notalar (yeniden atak) birleşmez; her nota kendi penceresinde
            val ayniPerde = !tekrarAyri && son != null && son.map { it.midi }.sorted() == g.map { it.midi }.sorted()
            // X5.2 (c) [zincirKes]: her nota kendi biriminde; yalnız aynı perdeli bitişik notalar (bağ, legato) birleşir.
            // Gerçekten ölçülemeyen kısa nota sonra komşuya katılır ([evaluate]).
            // K-089: zincir yalnız kısa notalarla uzamaz; birimde farklı perdeli bir uzun nota varken gelen ikinci uzun nota yeni
            // birim başlatır (eskiden kısa notalar araya girince 6–10 notalık tek birim oluşuyordu: içindeki yanlış nota
            // gizleniyor, zamanlama yüzünden kırmızı olan birim bütün zinciri kırmızıya boyuyordu).
            val ikinciUzun = zincirSinirli && son != null && g.first().durationSec >= KISA_NOTA_SN &&
                out.last().any { it.first().durationSec >= KISA_NOTA_SN && it.map { n -> n.midi }.sorted() != g.map { n -> n.midi }.sorted() }
            // K-114: "aynı perde" ve "kısa nota" kuralları ikinci uzun notayı karışık birime katamaz
            val uzunAyrilir = uzunAyri && zincirSinirli && son != null && g.first().durationSec >= KISA_NOTA_SN &&
                out.last().any { it.first().durationSec >= KISA_NOTA_SN } &&
                out.last().any { it.map { n -> n.midi }.sorted() != g.map { n -> n.midi }.sorted() }
            val kisa = !zincirKes && !ikinciUzun && son != null && (g.first().durationSec < KISA_NOTA_SN || son.first().durationSec < KISA_NOTA_SN)
            val melizma = !zincirKes && sozVar && son != null && g.first().lyric == null
            if (bitisik && (!uzunAyrilir && (ayniPerde || kisa) || melizma)) out.last() += g else out += mutableListOf(g)
        }
        return out
    }

    /** Birimin puanlanan penceresi (giriş ve çıkış payı düşülmüş; sn). */
    private fun birimPenceresi(birim: List<List<Note>>, s: ScoringSettings, algisal: Boolean = true): Pair<Double, Double> {
        val ilk = birim.first().first(); val son = birim.last().first()
        val sure = son.endSec - ilk.startSec
        // K-082 A: algısal perde açıkken tek perdeli birimde sabit pay yok; sabitlenme/bırakılma uyarlamalı ([AlgisalPerde])
        if (algisal && s.algisalPerde != null && algisalUygun(birim)) return ilk.startSec to son.endSec
        val grace = maxOf(minOf(0.12, sure * 0.2), sure * s.portamentoPay)
        return (ilk.startSec + grace) to (son.endSec - maxOf(minOf(0.04, sure * 0.1), sure * s.portamentoPay))
    }

    /**
     * X5.2 (c): kısa birim kuralı yalnız gerçekten ölçülemeyen notaya. Penceresinde < [X5Yontem.CEKIRDEK_EN_AZ] güvenilir
     * sesli ölçüm olan birim bitişik önceki birime (yoksa sonrakine) katılır; ölçülebilen nota kendi biriminde kalır.
     */
    private fun olculemeyeniKat(birimler: List<List<List<Note>>>, samples: List<PitchSample>, s: ScoringSettings): List<List<List<Note>>> {
        fun olculebilir(b: List<List<Note>>): Boolean {
            val (f, t) = birimPenceresi(b, s)
            return samplesBetween(samples, f, t).count { it.guvenilir && it.midi != null } >= X5Yontem.CEKIRDEK_EN_AZ
        }
        fun bitisik(a: List<List<Note>>, b: List<List<Note>>) = b.first().first().startSec - a.last().first().endSec < BITISIK_SN
        val out = ArrayList<MutableList<List<Note>>>()
        var onEk: MutableList<List<Note>>? = null
        for ((i, u) in birimler.withIndex()) {
            val cur = (onEk ?: mutableListOf()).also { it.addAll(u) }
            onEk = null
            if (!olculebilir(u)) {
                val prev = out.lastOrNull()
                if (prev != null && bitisik(prev, cur)) { prev.addAll(cur); continue }
                val next = birimler.getOrNull(i + 1)
                if (next != null && bitisik(cur, next)) { onEk = cur; continue }
            }
            out += cur
        }
        onEk?.let { out += it }
        return out
    }

    /**
     * Canlı gösterge derecesi ([grade]); X5.2 (e) açıksa o an çalan notalardan biri kısaysa (< [KISA_NOTA_SN]) kırmızı
     * gösterilmez ([Grade.SILENT], yargısız): kısa notada canlı ölçüm güvenilmez, kesin sonuç Söyle sonrası analizden.
     * Android ve web bu fonksiyonu çağırır; (e) kapalıyken [grade] ile aynı.
     */
    fun canliDerece(sungMidi: Double?, targets: List<Note>, s: ScoringSettings, tuningCents: Double = 0.0): Grade {
        val g = grade(sungMidi, targets.map { it.midi }, s, tuningCents)
        if (g == Grade.MISS && s.x5.e && targets.any { it.durationSec < KISA_NOTA_SN }) return Grade.SILENT
        return g
    }

    /** Bir anlık ölçümü hedefe göre derecelendirir (canlı renklendirme için). */
    fun grade(sungMidi: Double?, targets: List<Int>, s: ScoringSettings, tuningCents: Double = 0.0): Grade {
        if (sungMidi == null) return Grade.SILENT
        if (targets.isEmpty()) return Grade.SILENT
        val err = targets.minOf { abs(Pitch.centsOff(sungMidi, it, s.forgiveOctave) - tuningCents) }
        return when {
            err <= s.toleranceCents -> Grade.HIT
            err < s.hataCent - ESIK_PAYI -> Grade.NEAR
            else -> Grade.MISS
        }
    }

    /** Verilen zamanda çalan hedef notalar (akor olabilir). */
    fun targetsAt(line: VoiceLine, timeSec: Double): List<Note> =
        line.notes.filter { timeSec >= it.startSec && timeSec < it.endSec }

    /**
     * Performansı puanlar. [samples] zamana göre sıralı olmalıdır.
     * [fromSec]/[untilSec] çalışılan aralığı belirler (ölçü döngüsü).
     */
    fun evaluate(
        line: VoiceLine,
        measures: List<Measure>,
        samples: List<PitchSample>,
        s: ScoringSettings,
        fromSec: Double = 0.0,
        untilSec: Double = Double.MAX_VALUE,
        /** X5.1 teşhisi (yalnız gözlem; sonuç aynı kalır): her puanlama biriminin kare kare ayrıntısı. */
        tani: ((BirimTani) -> Unit)? = null,
    ): PerformanceReport {
        // K-089: kaydın genel gecikmesi (kulaklık gecikmesi, eşliğin arkasından gelme) eser zamanından düşülür
        val samples0 = s.zamanKaymasi?.let { ZamanKaymasi.uygula(line, samples, it) } ?: samples
        // K-082 B: zamanlama sapması perde kırmızısı üretmesin (kapalıyken ölçümler aynen)
        @Suppress("NAME_SHADOWING")
        val samples = s.zamanPenceresi?.let { ZamanPenceresi.uygula(line, measures, samples0, it, s.forgiveOctave) } ?: samples0
        val notes = line.notes.filter { it.startSec >= fromSec - 1e-6 && it.startSec < untilSec - 1e-6 }
        // Akorlarda: aynı grupta her an tek bir "en yakın" nota ile değerlendirilir; akor üyelerini tek nota sayıyoruz.
        val groups = notes.groupBy { it.chordGroup }.values.map { g -> g.sortedByDescending { it.midi } }
        // GOREV-3-EK §2.1: hizalama güveni düşük ölçülerin notaları puana katılmaz
        val guvensiz = measures.filter { !OlcuGuveni.guvenilir(it) }.map { it.index }.toSet()
        val notaliOlculer = notes.map { it.measureIndex }.toSet()

        val results = ArrayList<NoteResult>()
        val konturBekleyen = ArrayList<KonturAdayi>()
        var allWeight = 0.0
        var allSigned = 0.0; var allSignedN = 0
        var totalWeight = 0.0; var weighted = 0.0
        var totalWindow = 0; var totalVoiced = 0
        var kapiWeight = 0.0

        // Akort kayması: her ölçüm için çevresindeki ±6 sn'deki hedefe göre medyan sapma
        val offsetUrun: (Double) -> Double = if (!s.adaptTuning) { _ -> 0.0 } else if (s.akortIzgaraSn > 0) {
            AkortIzgarasi.ofset(samples, s.akortIzgaraSn, s.maxTuningCents)
        } else {
            val devs = ArrayList<Pair<Double, Double>>()
            for (p in samples) {
                val m = p.midi ?: continue
                val tg = targetsAt(line, p.timeSec)
                if (tg.isEmpty()) continue
                val best = tg.map { Pitch.centsOff(m, it.midi, s.forgiveOctave) }.minBy { abs(it) }
                if (abs(best) <= s.akortKabulCent) devs += p.timeSec to best
            }
            val times = devs.map { it.first }.toDoubleArray()
            val cache = HashMap<Long, Double>()
            fun off(t: Double): Double {
                val key = (t * 2).toLong() // yarım saniyelik çözünürlük
                return cache.getOrPut(key) {
                    val c = key / 2.0
                    val lo = lowerBound(times, c - 6.0)
                    val hi = lowerBound(times, c + 6.0)
                    if (hi - lo < 15) 0.0 else {
                        val v = DoubleArray(hi - lo) { devs[lo + it].second }; v.sort()
                        v[v.size / 2].coerceIn(-s.maxTuningCents, s.maxTuningCents)
                    }
                }
            }
            ::off
        }
        // K-082 C (varsayılan kapalı): akort kayması adayı. null iken offsetAt = offsetUrun (bit bit aynı).
        val ak = if (s.adaptTuning) s.akortKaymasi else null
        val offsetAt: (Double) -> Double = when (ak?.yontem) {
            null, AkortKaymaAyar.Yontem.IZGARA -> offsetUrun
            AkortKaymaAyar.Yontem.IZLE -> {
                // Karar #3 ile aynı kareler (hedefi olan her sesli ölçümün en yakın hedefe sapması); kabul süzgeci izleyicide
                val zt = ArrayList<Double>(); val zs = ArrayList<Double>()
                for (p in samples) {
                    val m = p.midi ?: continue
                    val tg = targetsAt(line, p.timeSec)
                    if (tg.isEmpty()) continue
                    zt += p.timeSec; zs += tg.map { Pitch.centsOff(m, it.midi, s.forgiveOctave) }.minBy { abs(it) }
                }
                AkortKaymasi.izle(zt.toDoubleArray(), zs.toDoubleArray(), ak!!, s.akortKabulCent)
            }
            AkortKaymaAyar.Yontem.NOTA -> {
                // İlk geçiş kayma düşülmeden; kırmızı olmayan (kısa olmayan, değerlendirilmiş) birimlerin merkezleri
                val ilk = evaluate(line, measures, samples, s.copy(akortKaymasi = null, adaptTuning = false, zamanKaymasi = null), fromSec, untilSec)
                val merkezler = ilk.notes.filter { it.evaluated && !it.kisaBirim && it.medyanSapma != null && abs(it.medyanSapma) < s.hataCent }
                    .distinctBy { if (it.grup >= 0) "g${it.grup}" else "n${it.note.chordGroup}" }
                    .map { (it.note.startSec + it.note.durationSec / 2) to it.medyanSapma!! }.sortedBy { it.first }
                AkortKaymasi.nota(merkezler, samples.firstOrNull()?.timeSec ?: 0.0, samples.lastOrNull()?.timeSec ?: 0.0, ak!!)
            }
        }
        // C2: hedefsiz ızgara ikinci kestirim; birimde ortancası hedefe yakın olan kullanılır (yalnız lehte)
        val offsetAlt: ((Double) -> Double)? = if (ak?.yontem == AkortKaymaAyar.Yontem.IZGARA) AkortIzgarasi.ofset(samples, ak!!.pencereSn, ak.enCok, ak.dalSurekli) else null

        // Görev 4: puanlama birimleri (bağ, aynı perdeli legato, kısa nota, melizma); her birim tek bir merkez perdeyle
        val sozVar = notes.count { it.lyric != null } * 2 > notes.size
        val x5 = s.x5
        val konturAcik = s.faktorKontur && !x5.d
        // X5 aile 1 (p): hızlı notanın nota düzeyi kararı (nota başından nota başına); karar verilen nota komşuya katılmaz
        val pKarar = if (x5.p) X5NotaDuzeyi.kararlar(groups, samples, s, offsetAt) else emptyMap()
        val birimler0 = birimler(groups, sozVar, zincirKes = x5.c, tekrarAyri = x5.h, ayri = if (pKarar.isEmpty() || !x5.pAyir) null else { g -> g.first() in pKarar },
            zincirSinirli = s.zincirSinirli, uzunAyri = s.uzunAyri)
        // X5.2 (c): ölçülemeyen nota komşuya katılır; (b) açıksa katılmaz, aşağıda gri olur
        val birimler = if (x5.c && !x5.b) olculemeyeniKat(birimler0, samples, s) else birimler0
        for ((bi, birim) in birimler.withIndex()) {
            val ilk = birim.first().first(); val sonG = birim.last(); val son = sonG.first()
            val tumNotalar = birim.flatten()
            val grupNo = if (birim.size > 1) bi else -1
            if (birim.any { it.first().measureIndex in guvensiz }) {
                tani?.invoke(BirimTani(tumNotalar, Double.NaN, Double.NaN, 0.0, emptyList(), BirimTani.Asama.HIZALAMA))
                tumNotalar.forEach { results += NoteResult(it, 0.0, null, 0.0, evaluated = false, hizalamaGuvensiz = true, grup = grupNo, neden = NedenKodu.DEG_YOK_HIZALAMA) }
                continue
            }
            val sure = son.endSec - ilk.startSec
            val pk = if (birim.size == 1) pKarar[ilk] else null
            if (pk != null) {
                // X5 aile 1 (p): notanın kararlı kısmından tek merkez; puan ürünün nota puanıyla
                val acc = notaPuani(pk.merkez, pk.kare, pk.kare, s)
                allWeight += sure; weighted += acc * sure; totalWeight += sure
                totalWindow += pk.kareler.size; totalVoiced += pk.kare
                tani?.invoke(BirimTani(tumNotalar, pk.bas, pk.bit, 0.0, pk.kareler, BirimTani.Asama.OLCUM))
                val kod = sonucKodu(pk.merkez, acc, s)
                tumNotalar.forEach { results += NoteResult(it, acc, pk.merkez, pk.kare.toDouble() / maxOf(1, pk.kareler.size), medyanSapma = pk.merkez, grup = grupNo, neden = kod) }
                continue
            }
            // Komşu birimler (rubato payı): önceki birimin son, sonraki birimin ilk perdesi
            val prev = birimler.getOrNull(bi - 1)?.last()?.takeIf { ilk.startSec - it.first().endSec < 0.3 }
            val next = birimler.getOrNull(bi + 1)?.first()?.takeIf { it.first().startSec - son.endSec < 0.3 }
            // Zamanlama payı nota uzunluğuna oranlı; kısa notada da sıfıra inmez
            val pay = when {
                s.timingToleranceSec <= 0 -> 0.0
                // X5.2 (c): alt sınır (50 ms) yok; komşunun perdesi kısa notanın tamamını rubato sayıp yutamaz
                x5.c -> minOf(s.timingToleranceSec, sure * ZAMANLAMA_ORANI)
                else -> (sure * ZAMANLAMA_ORANI).coerceIn(minOf(ZAMANLAMA_EN_AZ_SN, s.timingToleranceSec), s.timingToleranceSec)
            }
            val (from, to) = birimPenceresi(birim, s)
            val ham = samplesBetween(samples, from, to)
            if (ham.isEmpty()) { tani?.invoke(BirimTani(tumNotalar, from, to, pay, emptyList(), BirimTani.Asama.BOS)); continue } // çok kısa birim: değerlendirme dışı
            // X5.2 (b): her üye notanın başındaki geçiş bölgesi (min(60 ms, %25)) değerlendirme dışı (yalnız zaman bilgisi)
            val window0 = if (!x5.b) ham else ham.filterNot { p ->
                val u = birim.lastOrNull { it.first().startSec <= p.timeSec }?.first()
                u != null && p.timeSec < u.startSec + X5Yontem.gecis(u.durationSec)
            }
            // X5.2 (g): kapının attığı kare yalnız kendisi dışlanır (birimi değerlendirilemedi yapmaz), yeterince kare kalırsa
            val kapisiz = if (x5.g) window0.filterNot { it.kapandi } else window0
            val gKullan = x5.g && kapisiz.size < window0.size && kapisiz.count { it.guvenilir } >= X5Yontem.CEKIRDEK_EN_AZ &&
                kapisiz.count { it.guvenilir } >= s.minEvaluated * kapisiz.size
            val window1 = if (gKullan) kapisiz else window0
            // K-082 P: şüpheli kareler yalnız birim yine değerlendirilebiliyorsa dışarıda; değilse eski hâliyle sayılır
            val pgGeri = s.perdeGuveni != null && window1.count { it.guvenilir }.let { n -> n < X5Yontem.CEKIRDEK_EN_AZ || n < s.minEvaluated * window1.size }
            val window = if (!pgGeri) window1.filter { it.guvenilir }
                else window1.filter { it.guvenilir || PerdeGuveni.supheli(it) }.map { if (it.guvenilir) it else it.copy(guvenilir = true) }
            allWeight += sure
            if (x5.b && window0.isEmpty()) {
                // X5.2 (b): bütün pencere geçiş bölgesinde: kararlı çekirdek yok, değerlendirilemedi (gri)
                tani?.invoke(BirimTani(tumNotalar, from, to, pay, emptyList(), BirimTani.Asama.CEKIRDEK))
                tumNotalar.forEach { results += NoteResult(it, 0.0, null, 0.0, evaluated = false, grup = grupNo, kisaBirim = true, neden = NedenKodu.DEG_YOK_KISA) }
                continue
            }
            // K-082 A (V4, [AlgisalAyar.guvenEskiPencere]): güvenilir kare oranı eski (sabit paylı) pencerede denetlenir; gri artmaz
            val (gw, gwg) = if (s.algisalPerde?.guvenEskiPencere == true && algisalUygun(birim)) {
                val (ef, et) = birimPenceresi(birim, s, algisal = false)
                window1.filter { it.timeSec >= ef && it.timeSec < et }.let { w -> w to w.filter { it.guvenilir } }
            } else window1 to window
            if (gwg.size < s.minEvaluated * gw.size || window.isEmpty()) {
                tani?.invoke(BirimTani(tumNotalar, from, to, pay, window0.map { KareTani(it.timeSec, it.midi, it.guvenilir, it.kapandi, null, null, false) }, BirimTani.Asama.ARKAPLAN))
                // EK3 X2: güvenilmeyen ölçümlerin çoğunu kapı kapattıysa bu birim kapı yüzünden değerlendirilemedi
                val kapali = window0.count { it.kapandi }
                if (kapali > 0 && kapali * 2 > window0.count { !it.guvenilir }) kapiWeight += sure
                tumNotalar.forEach { results += NoteResult(it, 0.0, null, 0.0, evaluated = false, grup = grupNo, neden = NedenKodu.DEG_YOK_ARKAPLAN) }
                continue
            }
            if (x5.b && window.size < X5Yontem.CEKIRDEK_EN_AZ) {
                // X5.2 (b): kararlı çekirdekte < 3 güvenilir kare: değerlendirilemedi (gri)
                tani?.invoke(BirimTani(tumNotalar, from, to, pay, window0.map { KareTani(it.timeSec, it.midi, it.guvenilir, it.kapandi, null, null, false) }, BirimTani.Asama.CEKIRDEK))
                tumNotalar.forEach { results += NoteResult(it, 0.0, null, 0.0, evaluated = false, grup = grupNo, kisaBirim = true, neden = NedenKodu.DEG_YOK_KISA) }
                continue
            }
            var voiced = 0; var signed = 0.0; var atlanan = 0; var hits = 0
            val sapmalar = ArrayList<Pair<Double, Double>>() // (zaman, akort düşülmüş sapma)
            val kt = if (tani != null) ArrayList<KareTani>() else null
            // X5.2 (i): önceki notanın perde kalıntısı. Notanın yazılı başından [X5Yontem.KALINTI_SN] içinde önceki birimin
            // perdesindeki (birimin hiçbir üyesinde olmayan) ölçümler rubato gibi dışarıda; yalnız notada başka sesli ölçüm
            // kalıyorsa (bütün nota önceki perdedeyse bu gerçek hata olabilir: ölçümler sayılır).
            val kalinti = if (!x5.i || prev == null || s.timingToleranceSec <= 0) null else {
                val uyeler = birim.flatten()
                fun yakin(m: Double, g: List<Note>) = g.any { abs(Pitch.centsOff(m, it.midi, s.forgiveOctave)) <= s.toleranceCents }
                val k = BooleanArray(window.size) { j ->
                    val m = window[j].midi
                    m != null && window[j].timeSec < ilk.startSec + X5Yontem.KALINTI_SN && yakin(m, prev) && !yakin(m, uyeler)
                }
                val kalan = window.indices.count { j -> !k[j] && window[j].midi != null && !(next != null && window[j].timeSec > son.endSec - pay &&
                    yakin(window[j].midi!!, next) && !yakin(window[j].midi!!, uyeler)) }
                if (kalan > 0 && k.any { it }) k else null
            }
            for ((pj, p) in window.withIndex()) {
                val m = p.midi
                if (m == null) { kt?.add(KareTani(p.timeSec, null, true, false, null, null, false)); continue }
                if (kalinti != null && kalinti[pj]) { atlanan++; kt?.add(KareTani(p.timeSec, m, true, false, null, null, true)); continue }
                // O anda çalması gereken üye (birim içinde); iç sınırlarda payı içindeki ölçüm komşu üyeye de sayılabilir
                val ui = birim.indexOfLast { it.first().startSec <= p.timeSec }.coerceAtLeast(0)
                val adaylar = buildList {
                    add(birim[ui])
                    if (ui > 0 && p.timeSec < birim[ui].first().startSec + pay) add(birim[ui - 1])
                    if (ui + 1 < birim.size && p.timeSec > birim[ui].first().endSec - pay) add(birim[ui + 1])
                }.flatten()
                if (s.timingToleranceSec > 0) {
                    fun near(g: List<Note>?) = g != null && g.any { abs(Pitch.centsOff(m, it.midi, s.forgiveOctave)) <= s.toleranceCents } &&
                        adaylar.none { abs(Pitch.centsOff(m, it.midi, s.forgiveOctave)) <= s.toleranceCents }
                    // Rubato payındaki ölçüm değerlendirme dışıdır: ne sesli ne sessiz sayılır (paydadan da çıkar)
                    if (p.timeSec < ilk.startSec + pay && near(prev)) { atlanan++; kt?.add(KareTani(p.timeSec, m, true, false, null, null, true)); continue }
                    if (p.timeSec > son.endSec - pay && near(next)) { atlanan++; kt?.add(KareTani(p.timeSec, m, true, false, null, null, true)); continue }
                }
                voiced++
                val c = adaylar.map { Pitch.centsOff(m, it.midi, s.forgiveOctave) }.minBy { abs(it) }
                signed += c
                val d = c - offsetAt(p.timeSec)
                if (kt != null) kt += KareTani(p.timeSec, m, true, false, adaylar.minBy { abs(Pitch.centsOff(m, it.midi, s.forgiveOctave)) }, d, false)
                sapmalar += p.timeSec to d
                if (abs(d) <= s.toleranceCents) hits++
            }
            if (offsetAlt != null && sapmalar.isNotEmpty()) {
                // K-082 C2: aynı kareler ızgara kaymasıyla; ortancası hedefe daha yakınsa birim onunla değerlendirilir
                val alt = sapmalar.map { (t, d) -> t to d + offsetAt(t) - offsetAlt(t) }
                fun ort(l: List<Pair<Double, Double>>) = l.map { it.second }.sorted()[l.size / 2]
                if (abs(ort(alt)) < abs(ort(sapmalar))) { sapmalar.clear(); sapmalar += alt; hits = alt.count { abs(it.second) <= s.toleranceCents } }
            }
            if (s.enAzSesliSn > 0 && window.size >= 2) {
                val dt = (window.last().timeSec - window.first().timeSec) / (window.size - 1)
                if (sapmalar.size * dt < s.enAzSesliSn) { tumNotalar.forEach { results += NoteResult(it, 0.0, null, 0.0, evaluated = false, grup = grupNo) }; continue }
            }
            // Görev 7 Ek 1 §1.2: kısa birim (< 3 ölçüm ya da < 120 ms)
            val kisa = s.notaDuzeyinde && (sapmalar.size < 3 || sure < KISA_SN)
            if (kt != null) {
                // güvenilmeyen kareler pencere sırasıyla araya (puana girmez; teşhis için)
                var j = 0
                val tum = window0.map { p -> if (!p.guvenilir && !(pgGeri && PerdeGuveni.supheli(p))) KareTani(p.timeSec, p.midi, false, p.kapandi, null, null, false) else kt[j++] }
                tani!!.invoke(BirimTani(tumNotalar, from, to, pay, tum, if (kisa && konturAcik) BirimTani.Asama.KISA else BirimTani.Asama.OLCUM))
            }
            if (kisa && konturAcik) {
                // Kontur denetimi döngüden sonra, komşu birimler değerlendirilince yapılır
                konturBekleyen += KonturAdayi(results.size, tumNotalar, sapmalar.map { it.second }, sure, grupNo, voiced.toDouble() / window.size,
                    if (voiced > 0) signed / voiced else null)
                tumNotalar.forEach { results += NoteResult(it, 0.0, null, 0.0, evaluated = false, grup = grupNo, kisaBirim = true, neden = NedenKodu.DEG_YOK_KISA) }
                continue
            }
            var degYok: NedenKodu? = null
            // K-089: farklı perdeli kısa notalar bir uzun notaya katıldıysa birimin merkezi uzun notanın karelerinden. Kısa notalar
            // tek başına güvenilir ölçülemedikleri için birime katılır; kareleri uzun notanın kararını (doğru ya da yanlış)
            // örtmez. Uzun notanın < 3 karesi varsa eski yol (bütün kareler).
            val anaSapmalar: List<Double>? = if (!s.zincirSinirli || birim.size < 2 || birim.map { g -> g.map { it.midi }.sorted() }.distinct().size < 2) null else {
                val uzun = birim.filter { it.first().durationSec >= KISA_NOTA_SN }.map { it.first() }
                sapmalar.filter { (t, _) -> uzun.any { t >= it.startSec && t < it.endSec } }.map { it.second }.takeIf { uzun.isNotEmpty() && it.size >= 3 }
            }
            val merkez0 = if (!s.notaDuzeyinde) merkezPerde(sapmalar.map { it.second }, s) else {
                val pm = if (s.faktorPlatoMerkez || s.faktorGuvenlik) platoMerkezi(sapmalar) else null
                if (s.faktorGuvenlik && !kisa && pm != null && pm.second != null) degYok = pm.second
                if (s.faktorPlatoMerkez && pm?.first != null) pm.first else merkezPerde(anaSapmalar ?: sapmalar.map { it.second }, s)
            }
            // K-082 A: tek perdeli birimde merkez algısal perdeden (eğri hedeften bağımsız işlenir; hedef yalnız sapmada)
            val alg = if (s.algisalPerde != null && s.notaDuzeyinde && degYok == null && algisalUygun(birim))
                AlgisalPerde.kestir(sapmalar.map { it.first }, sapmalar.map { it.second }, ilk.startSec, son.endSec, s.algisalPerde) else null
            if (alg?.durum == AlgisalPerde.Durum.GRI) degYok = NedenKodu.DEG_YOK_KISA
            val merkez = alg?.merkez ?: merkez0
            if (degYok != null) {
                tumNotalar.forEach { results += NoteResult(it, 0.0, null, 0.0, evaluated = false, grup = grupNo, kisaBirim = kisa, neden = degYok) }
                continue
            }
            val acc = if (s.notaDuzeyinde) notaPuani(merkez, sapmalar.size, window.size - atlanan, s)
                else hits.toDouble() / maxOf(voiced.toDouble(), s.minVoiced * window.size, 1.0)
            val mean = if (voiced > 0) signed / voiced else null
            allSigned += signed; allSignedN += voiced
            totalWindow += window.size; totalVoiced += voiced
            weighted += acc * sure; totalWeight += sure
            val kod = sonucKodu(merkez, acc, s)
            // K-107: kırmızı karışık birimde kısa üye kendi karelerinden (kırmızı uzun notadan komşu kısa notaya taşmaz)
            val uyeAyri = s.kisaUyeAyri && anaSapmalar != null && acc < 0.5
            val uzunPerdeler = if (uyeAyri) birim.filter { it.first().durationSec >= KISA_NOTA_SN }.map { g -> g.map { it.midi }.sorted() } else emptyList()
            tumNotalar.forEach { n ->
                val kendi = if (!uyeAyri || n.durationSec >= KISA_NOTA_SN || uzunPerdeler.any { it.contains(n.midi) }) null else {
                    val bas = n.startSec + minOf(0.03, n.durationSec * 0.25)
                    // Notanın kendi yazılı penceresinin bütünü (birim penceresinin baş/son payı kısa notayı kırpmasın)
                    val kendiKare = samplesBetween(samples, bas, n.endSec)
                    val kendiSapma = kendiKare.filter { it.guvenilir && !it.kapandi && it.midi != null }
                        .map { Pitch.centsOff(it.midi!!, n.midi, s.forgiveOctave) - offsetAt(it.timeSec) }
                    if (kendiSapma.size < 3) null else {
                        val m = merkezPerde(kendiSapma, s)
                        val pencere = kendiKare.size
                        val a = notaPuani(m, kendiSapma.size, maxOf(pencere, kendiSapma.size), s)
                        NoteResult(n, a, kendiSapma.average(), kendiSapma.size.toDouble() / maxOf(pencere, kendiSapma.size), medyanSapma = m, grup = grupNo, kisaBirim = kisa, neden = sonucKodu(m, a, s))
                    }
                }
                results += kendi ?: NoteResult(n, acc, mean, voiced.toDouble() / window.size, medyanSapma = merkez, grup = grupNo, kisaBirim = kisa, neden = kod)
            }
        }

        // Görev 7 Ek 1 §1.2: kısa birimler için kontur denetimi. Kısa sürede perde algısı kabadır; birimin merkezi önceki
        // ve sonraki değerlendirilmiş (kısa olmayan) birime göre melodik aralıkla sınanır: yön doğru ve aralık sapması
        // ≤ [KONTUR_DOGRU_CENT] → doğru; yön ters ya da sapma ≥ [KONTUR_HATA_CENT] → hata; arası sarı. Komşu yoksa
        // değerlendirilemedi.
        for (k in konturBekleyen) {
            val c = k.sapmalar.sorted().getOrNull(k.sapmalar.size / 2) ?: continue
            val bas = k.notalar.first(); val son = k.notalar.last()
            val komsular = listOfNotNull(
                results.subList(0, k.sira).lastOrNull { it.evaluated && !it.kisaBirim && it.medyanSapma != null && bas.startSec - it.note.endSec < KONTUR_KOMSU_SN },
                results.subList(minOf(results.size, k.sira + k.notalar.size), results.size).firstOrNull { it.evaluated && !it.kisaBirim && it.medyanSapma != null && it.note.startSec - son.endSec < KONTUR_KOMSU_SN },
            )
            if (komsular.isEmpty()) continue
            var enBuyuk = 0.0; var ters = false
            for (n in komsular) {
                val notaKisa = if (n.note.startSec < bas.startSec) bas else son
                val yazili = (notaKisa.midi - n.note.midi) * 100.0
                val sapma = c - n.medyanSapma!!
                val soylenen = yazili + sapma
                if (yazili != 0.0 && soylenen * yazili <= 0) ters = true
                enBuyuk = maxOf(enBuyuk, abs(sapma))
            }
            val (acc, kod) = when {
                ters || enBuyuk >= x5.konturHata -> 0.0 to NedenKodu.KONTUR_HATA
                enBuyuk <= x5.konturDogru -> 1.0 to NedenKodu.KONTUR_DOGRU
                else -> (1.0 - 0.5 * (enBuyuk - x5.konturDogru) / (x5.konturHata - x5.konturDogru)) to NedenKodu.KONTUR_SINIR
            }
            for ((i, n) in k.notalar.withIndex())
                results[k.sira + i] = NoteResult(n, acc, k.ortalama, k.sesli, medyanSapma = c, grup = k.grup, kisaBirim = true, neden = kod)
            weighted += acc * k.sure; totalWeight += k.sure
        }

        // X5 (p) üstüne yazma ([X5Yontem.pAyir] false): birimler eskisi gibi; karar verilen hızlı notanın sonucu nota düzeyi
        // kararla değişir, birimdeki öbür notalar (ve genel puan) eski yolla aynı
        if (pKarar.isNotEmpty() && !x5.pAyir) for ((j, r) in results.withIndex()) {
            val pk = if (r.grup >= 0 && !r.hizalamaGuvensiz) pKarar[r.note] else null
            if (pk != null) {
                val acc = notaPuani(pk.merkez, pk.kare, pk.kare, s)
                results[j] = NoteResult(r.note, acc, pk.merkez, pk.kare.toDouble() / maxOf(1, pk.kareler.size), medyanSapma = pk.merkez, neden = sonucKodu(pk.merkez, acc, s))
            }
        }
        // X5 aile 2 (q): hızlı notaların kararı öğrenilmiş sınıflandırıcıdan; genel puan değerlendirilen notalardan yeniden
        val sonuclar = if (!x5.q) results else X5Ogrenilmis.uygula(notes, samples, results).also { r ->
            val g = r.distinctBy { it.note.chordGroup }
            totalWeight = g.filter { it.evaluated }.sumOf { it.note.durationSec }
            weighted = g.filter { it.evaluated }.sumOf { it.accuracy * it.note.durationSec }
            allWeight = notes.distinctBy { it.chordGroup }.sumOf { it.durationSec }
        }
        val measureResults = sonuclar.filter { it.evaluated }.groupBy { it.note.measureIndex }.entries.sortedBy { it.key }.map { (mi, rs) ->
            val byGroup = rs.distinctBy { it.note.chordGroup }
            val w = byGroup.sumOf { it.note.durationSec }
            val a = if (w > 0) byGroup.sumOf { it.accuracy * it.note.durationSec } / w else 0.0
            MeasureResult(mi, measures.getOrNull(mi - 1)?.label ?: "$mi", a)
        }

        return PerformanceReport(
            lineName = line.name,
            overall = if (totalWeight > 0) weighted / totalWeight else 0.0,
            notes = sonuclar,
            measures = measureResults,
            tendencyCents = if (allSignedN >= 10) allSigned / allSignedN else null,
            voicedRatio = if (totalWindow > 0) totalVoiced.toDouble() / totalWindow else 0.0,
            evaluatedRatio = if (allWeight > 0) totalWeight / allWeight else 1.0,
            degerlendirilenOlcuOrani = if (notaliOlculer.isEmpty()) 1.0 else notaliOlculer.count { it !in guvensiz }.toDouble() / notaliOlculer.size,
            kayitKontrolOnerilir = guvensiz.isNotEmpty() && OlcuGuveni.kontrolOnerilir(measures, fromSec, untilSec),
            kapiDegerlendirilemeyenOran = if (allWeight > 0) kapiWeight / allWeight else 0.0,
            akortKaymasi = if (ak == null || samples.isEmpty()) null else AkortKaymasi.ozet(offsetAlt ?: offsetAt, samples.first().timeSec, samples.last().timeSec),
        )
    }

    /**
     * Görev 4: birimin merkez perdesi (cent, akort düşülmüş, işaretli). Giriş ve çıkış geçişleri (portamento) atılır:
     * baştan ve sondan, ortancadan [GECIS_CENT]'ten uzak ölçümler; aradaki aykırı ölçümler ([AYKIRI_CENT]) de atılır. Kalan tutulan kısmın uçlardan %10 kırpılmış
     * ortalaması alınır: vibrato ortalanır, tek tük yanlış ölçüm etkilemez. Ölçüm yoksa null.
     */
    fun merkezPerde(sapmalar: List<Double>, s: ScoringSettings): Double? {
        if (sapmalar.isEmpty()) return null
        if (!s.notaDuzeyinde) return sapmalar.sorted()[sapmalar.size / 2]
        val ortanca = sapmalar.sorted()[sapmalar.size / 2]
        var a = 0; var b = sapmalar.size
        while (a < b - 1 && abs(sapmalar[a] - ortanca) > GECIS_CENT) a++
        while (b - 1 > a && abs(sapmalar[b - 1] - ortanca) > GECIS_CENT) b--
        // Ölçerin kısa süreli oktav ya da harmonik sıçramaları merkezi çekmesin: ortancadan [AYKIRI_CENT] uzak ölçümler atılır.
        // Birimin tamamı oktav kaymışsa ortanca da oradadır; oktav hatası yine yakalanır (K-018).
        val tutulan = sapmalar.subList(a, b).filter { abs(it - ortanca) <= AYKIRI_CENT }.sorted().ifEmpty { listOf(ortanca) }
        val k = tutulan.size / 10
        val orta = tutulan.subList(k, tutulan.size - k)
        return orta.average()
    }

    /**
     * Görev 7 A1/A2: birimin merkez perdesi (cent) ya da güvenle bulunamıyorsa null (değerlendirilemedi).
     *  1. Aykırı ölçümler (ortancadan [AYKIRI_CENT] uzak; ölçerin kısa oktav/harmonik sıçramaları) atılır.
     *  2. Portamento: baştaki ve sondaki, ortanca seviyeye tek yönde (monoton) yaklaşan rampa atılır.
     *  3. Plato: ±[PLATO_PENCERE] kayan ortancanın eğimi [PLATO_EGIM] c/sn altında kalan en uzun bölge; en az [PLATO_SN]
 *     (kısa birimde sesli kısmın %60'ı).
     *  4. Merkez: platoya 4–8 Hz sinüs (vibrato) en küçük karelerle uydurulur; genlik > [VIBRATO_CENT] ise merkez
     *     uydurulan ortalama, değilse %20 kırpılmış ortalama.
     *  5. Asimetrik güvenlik: uydurma artığının standart sapması > [BELIRSIZ_STD] ya da iki tahmin (uydurma ve plato
     *     ortancası) [BELIRSIZ_FARK]'tan fazla ayrışıyorsa birim değerlendirilemedi; belirsiz birim asla "doğru" sayılmaz.
     */
    /** Tanı: değerlendirilemedi nedenleri [az ölçüm, plato yok, artık büyük, tahminler ayrışık]. */
    val platoNedenleri = IntArray(4)

    /** Kısa birim için kontur denetimini bekleyen kayıt. */
    internal class KonturAdayi(val sira: Int, val notalar: List<Note>, val sapmalar: List<Double>, val sure: Double, val grup: Int, val sesli: Double, val ortalama: Double?)

    /** K-082 A: algısal perde yalnız tek perdeli (akorsuz, bütün notaları aynı perdede) birime uygulanır. */
    private fun algisalUygun(birim: List<List<Note>>): Boolean =
        birim.all { it.size == 1 } && birim.all { it.first().midi == birim.first().first().midi }

    /** Birimin sonuç kodu (değerlendirilmiş birimler). */
    private fun sonucKodu(merkez: Double?, acc: Double, s: ScoringSettings): NedenKodu = when {
        merkez != null && abs(abs(merkez) - 1200) < 150 && !s.forgiveOctave -> NedenKodu.HATA_OKTAV
        acc >= 0.999 -> NedenKodu.DOGRU
        acc >= 0.5 -> NedenKodu.SINIR
        else -> NedenKodu.HATA_PERDE
    }

    /** (merkez, değerlendirilemedi nedeni): merkez platodan; plato yoksa ya da belirsizse merkez null olabilir ve neden dolu. */
    fun platoMerkezi(olcumler: List<Pair<Double, Double>>): Pair<Double?, NedenKodu?> {
        // Üçten az ölçümlü çok kısa birim: plato aranamaz; Görev 4 merkezi (ortanca) kullanılır, önceki davranış
        if (olcumler.size < 3) { platoNedenleri[0]++; return olcumler.map { it.second }.sorted().getOrNull(olcumler.size / 2) to null }
        val ort0 = olcumler.map { it.second }.sorted()[olcumler.size / 2]
        var v = olcumler.filter { abs(it.second - ort0) <= AYKIRI_CENT }
        if (v.size < 3) { platoNedenleri[0]++; return (v.map { it.second }.sorted().getOrNull(v.size / 2) ?: ort0) to null }
        // 2. Portamento rampaları
        val seviye = v.map { it.second }.sorted()[v.size / 2]
        fun rampa(l: List<Pair<Double, Double>>): Int {
            var i = 0
            while (i + 1 < l.size && abs(l[i].second - seviye) > RAMPA_CENT &&
                (l[i + 1].second - l[i].second) * (seviye - l[i].second) > 0) i++
            return if (i > 0 && abs(l[i].second - seviye) <= RAMPA_CENT) i else if (i == 0) 0 else i
        }
        val bas = rampa(v); val son = rampa(v.asReversed())
        if (bas + son < v.size - 2) v = v.subList(bas, v.size - son)
        // 3. Plato: kayan ortanca (±50 ms) ve eğimi
        val t = v.map { it.first }; val c = v.map { it.second }
        val kayan = DoubleArray(v.size) { i ->
            val w = c.indices.filter { abs(t[it] - t[i]) <= PLATO_PENCERE }.map { c[it] }.sorted(); w[w.size / 2]
        }
        var enBas = 0; var enSon = -1; var enUzun = -1.0; var a = 0
        for (i in 1..v.size) {
            val kirildi = i == v.size || abs(kayan[i] - kayan[i - 1]) / (t[i] - t[i - 1]).coerceAtLeast(1e-3) > PLATO_EGIM
            if (kirildi) {
                val uzun = t[i - 1] - t[a]
                if (uzun > enUzun) { enUzun = uzun; enBas = a; enSon = i - 1 }
                a = i
            }
        }
        // Kısa birimde sesli kısım 80 ms'den kısa olabilir: plato o zaman sesli kısmın en az %60'ı olmalı
        val gereken = minOf(PLATO_SN, 0.6 * (t.last() - t.first()))
        if (enSon < 0 || t[enSon] - t[enBas] < gereken || enSon - enBas + 1 < 3) { platoNedenleri[1]++; return null to NedenKodu.DEG_YOK_PLATO }
        val pt = t.subList(enBas, enSon + 1); val pc = c.subList(enBas, enSon + 1)
        // 4. Vibrato uydurma (4–8 Hz)
        val n = pc.size; val ortalama = pc.average()
        var enIyi: Triple<Double, Double, Double>? = null // (artık, genlik, merkez)
        if (pt.last() - pt.first() >= 0.2) {
            var f = 4.0
            while (f <= 8.0001) {
                // c ≈ m + a sin + b cos: 3×3 normal denklemler
                var s1 = 0.0; var ss = 0.0; var sc = 0.0; var sss = 0.0; var scc = 0.0; var ssc = 0.0; var y = 0.0; var ys = 0.0; var yc = 0.0
                for (k in 0 until n) {
                    val w = 2 * kotlin.math.PI * f * pt[k]; val si = kotlin.math.sin(w); val co = kotlin.math.cos(w)
                    s1 += 1.0; ss += si; sc += co; sss += si * si; scc += co * co; ssc += si * co; y += pc[k]; ys += pc[k] * si; yc += pc[k] * co
                }
                val m = arrayOf(doubleArrayOf(s1, ss, sc, y), doubleArrayOf(ss, sss, ssc, ys), doubleArrayOf(sc, ssc, scc, yc))
                val cozum = coz3(m)
                if (cozum != null) {
                    val (mm, aa, bb) = cozum
                    var art = 0.0
                    for (k in 0 until n) { val w = 2 * kotlin.math.PI * f * pt[k]; val e = pc[k] - (mm + aa * kotlin.math.sin(w) + bb * kotlin.math.cos(w)); art += e * e }
                    if (enIyi == null || art < enIyi.first) enIyi = Triple(art, kotlin.math.sqrt(aa * aa + bb * bb), mm)
                }
                f += 0.25
            }
        }
        val sirali = pc.sorted(); val kirp = (n * 0.2).toInt()
        val kirpik = sirali.subList(kirp, n - kirp).ifEmpty { sirali }.average()
        val vibrato = enIyi != null && enIyi.second > VIBRATO_CENT
        val merkez = if (vibrato) enIyi!!.third else kirpik
        // 5. Asimetrik güvenlik
        val artikStd = if (vibrato) kotlin.math.sqrt(enIyi!!.first / n) else kotlin.math.sqrt(pc.sumOf { (it - ortalama) * (it - ortalama) } / n)
        val ortanca = sirali[n / 2]
        if (artikStd > BELIRSIZ_STD) { platoNedenleri[2]++; return merkez to NedenKodu.DEG_YOK_BELIRSIZ }
        if (abs(merkez - ortanca) > BELIRSIZ_FARK) { platoNedenleri[3]++; return merkez to NedenKodu.DEG_YOK_AYRISMA }
        return merkez to null
    }

    /** 3×4 genişletilmiş matrisli doğrusal sistem (Gauss); tekilse null. */
    private fun coz3(m: Array<DoubleArray>): Triple<Double, Double, Double>? {
        for (i in 0 until 3) {
            val p = (i until 3).maxBy { abs(m[it][i]) }
            if (abs(m[p][i]) < 1e-9) return null
            val tmp = m[i]; m[i] = m[p]; m[p] = tmp
            for (r in 0 until 3) if (r != i) { val f = m[r][i] / m[i][i]; for (k in i until 4) m[r][k] -= f * m[i][k] }
        }
        return Triple(m[0][3] / m[0][0], m[1][3] / m[1][1], m[2][3] / m[2][2])
    }

    /**
     * Nota (birim) puanı: merkez perde tolerans içindeyse 1; tolerans ile kırmızı eşiği arasında 1'den 0,5'e doğrusal
     * (sarı); kırmızı eşiği ve ötesi 0. Notanın söylenmeyen kısmı puanı orantılı düşürür.
     */
    private fun notaPuani(merkez: Double?, sesli: Int, pencere: Int, s: ScoringSettings): Double {
        if (merkez == null) return 0.0
        val m = abs(merkez)
        val perde = when {
            m <= s.toleranceCents -> 1.0
            s.sertSinir -> (1.0 - (m - s.toleranceCents) / s.toleranceCents).coerceAtLeast(0.0)
            m >= s.hataCent - ESIK_PAYI -> 0.0
            else -> 1.0 - 0.5 * (m - s.toleranceCents) / (s.hataCent - s.toleranceCents)
        }
        val ses = minOf(1.0, sesli / maxOf(1.0, s.minVoiced * pencere))
        return perde * ses
    }

    /** [key]'den büyük ya da eşit ilk elemanın sırası (sıralı dizi). */
    private fun lowerBound(a: DoubleArray, key: Double): Int {
        var lo = 0; var hi = a.size
        while (lo < hi) { val mid = (lo + hi) ushr 1; if (a[mid] < key) lo = mid + 1 else hi = mid }
        return lo
    }

    private fun samplesBetween(samples: List<PitchSample>, from: Double, to: Double): List<PitchSample> {
        if (to <= from) return emptyList()
        var lo = 0; var hi = samples.size
        while (lo < hi) { val mid = (lo + hi) ushr 1; if (samples[mid].timeSec < from) lo = mid + 1 else hi = mid }
        val out = ArrayList<PitchSample>()
        var i = lo
        while (i < samples.size && samples[i].timeSec < to) { out += samples[i]; i++ }
        return out
    }
}
