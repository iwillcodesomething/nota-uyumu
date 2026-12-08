package com.notauyumu.core.kontrol

import com.notauyumu.core.Pitch
import com.notauyumu.core.Score
import com.notauyumu.core.cikarma.CikanNota
import com.notauyumu.core.cikarma.SestenNotaCikarma
import com.notauyumu.core.dsp.YenidenOrnekleyici
import com.notauyumu.core.formaGoreAc
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign

/**
 * Kayıttan çıkarılan ara bilgi: SwiftF0 kareleri (zaman sn, perde MIDI — sessiz karede NaN) ve X4 (A) notaları.
 * Motor yalnız bunu görür; külliyat testi çıkarımı önbelleğe alabilir (sonuç aynı, yalnız hız).
 */
class Cikarim(
    val kareSn: DoubleArray, val kareMidi: DoubleArray, val notalar: List<CikanNota>,
    /** K-051 eşlik algısı puanı ([EslikAlgisi]); hesaplanmadıysa NaN (eşlik kararı verilmez). */
    val eslikPuani: Double = Double.NaN,
) {
    val kareAdim: Double = if (kareSn.size >= 2) kareSn[1] - kareSn[0] else 0.016

    companion object {
        /**
         * [ilerleme] (0..1, artan): SwiftF0 pencereleri, bölütleme ve eşlik taraması boyunca. Çıktı geri çağrıdan bağımsız
         * (bit bit aynı; `KontrolUctanUcaTest`). Geri çağrı iptal noktasıdır: fırlatırsa çıkarım orada durur.
         */
        fun sesten(ses: FloatArray, sr: Int, ilerleme: ((Double) -> Unit)? = null): Cikarim {
            if (ses.isEmpty()) return Cikarim(DoubleArray(0), DoubleArray(0), emptyList())
            val a = SestenNotaCikarma.ayrintili(ses, sr, ilerleme?.let { f -> { o: Double -> f(PAY_NOTA * o) } })
            val p = a.perde
            val midi = DoubleArray(p.size) { i -> if (p.sesli(i) && p.hz[i] > 0) Pitch.freqToMidi(p.hz[i]) else Double.NaN }
            val eslik = EslikAlgisi.puan(ses, sr, p.zamanSn, midi, ilerleme?.let { f -> { o: Double -> f(PAY_NOTA + (1 - PAY_NOTA) * o) } })
            return Cikarim(p.zamanSn.copyOf(), midi, a.notalar, eslik)
        }

        /** İlerlemede nota çıkarmanın payı (kalanı eşlik algısı); yalnız gösterim. */
        private const val PAY_NOTA = 0.85
    }
}

/**
 * v5 F2 gerçek Kontrol çekirdeği (F0 §7 S2 yolu; ön-kayıt docs/olcumler/v5-f2-onkayit.md):
 * çıkarım ([Cikarim]: X4 A notaları + SwiftF0 kareleri) → yer ([SembolikHizalama.bul]; kullanıcı başlangıç ölçüsü verdiyse
 * o ölçüden) → bulunan bölgede yazılı ↔ kayıt notaları DP hizalaması → nota başına kararlı çekirdek perdesi (hedefe bakmadan,
 * Y-1) → genel ton ([TonKestirimi], bir-dışarıda) → sınıflama (OKTAV > PERDE > EKSIK_NOTA; FAZLA_NOTA kayıt
 * bölütünden) → ardışık aynı tür/yön birleşimi → K-072 bölüm ritim uyarısı ([BolumRitim]; ERKEN/GEC çok notalı hata, notalar
 * rengini perdeden alır; eski tek nota ERKEN/GEC yalnız [Ayar.notaRitim] ile). R-3: ölçülemeyen nota DEGERLENDIRILEMEDI, asla HATALI değil.
 *
 * Sözleşme ([KontrolSonucu]) değişmez. Ölçü numaraları çalınma sırasına açılmış ölçüdür ([formaGoreAc]; 1 tabanlı), nota
 * indeksi partinin yazılı nota sırasıdır (tekrarlı formda aynı indeks farklı ölçülerde yinelenir).
 */
class SembolikKontrolMotoru(
    val ayar: Ayar = Ayar(),
    /** Ses → çıkarım; üçüncü argüman çıkarım içi ilerleme (0..1) ve iptal noktası. */
    private val cikarici: (FloatArray, Int, (Double) -> Unit) -> Cikarim = { ses, sr, ilerleme -> Cikarim.sesten(ses, sr, ilerleme) },
) : KontrolMotoru {

    data class Ayar(
        /** |sapma| ≥ bu → PERDE (cent; ton düzeltmesinden sonra). Dev'de seçilir (ön-kayıt §3). */
        val perdeEsikCent: Double = 30.0,
        /** İki komşudan beklenen başlangıca göre aynı işaretli sapmanın küçüğü ≥ bu (+ bant) → ERKEN/GEC (ms). Dev'de seçildi (tur 2: 120). */
        val ritimEsikMs: Double = 120.0,
        /** Oktav: |s − 1200k| < bu (k ≠ 0). */
        val oktavPayCent: Double = 150.0,
        /** Kararlı çekirdek: baştan ve sondan min(bu, süre × [gecisOrani]) dışarıda (X5 b). */
        val gecisEnCokSn: Double = 0.06,
        val gecisOrani: Double = 0.25,
        /** Çekirdekte en az bu kadar güvenilir kare; azsa gri. */
        val cekirdekEnAzKare: Int = 3,
        /** Kısa bölütte (< [KISA_SN]) çekirdekte en az bu kadar kare; azsa gri (KISA_NOTA). */
        val kisaCekirdekEnAzKare: Int = 5,
        /** Eşleşmeyen notanın penceresinde sesli kare oranı bunun altındaysa (ve komşular sesliyse) EKSIK_NOTA. */
        val eksikSesliOran: Double = 0.25,
        /** Fazladan nota: eşleşmeyen kayıt bölütü en az bu süre ve komşu yazılı notalardan en az bu uzak. */
        val fazlaEnAzSn: Double = 0.15,
        val fazlaUzakCent: Double = 150.0,
        /** K-051: eşlik puanı ([EslikAlgisi], çok perdeli kare payı) ≥ bu → "eşlik nedeniyle güvenilmez", notalar gri (ESLIK), hata yok. Dev'de seçildi (tur 3: 0,08). */
        val eslikEsik: Double = 0.08,
        /** "Mutlak değerlendirme": ton düzeltmesi yok (ton yine raporlanır). */
        val mutlak: Boolean = false,
        // ---- tur 2 (ön-kayıt docs/olcumler/v5-f2-tur2-onkayit.md; değerler dev'de seçildi)
        /** Ritim eşiği kaydın kendi zamanlama yayılımına göre: max([ritimEsikMs], bu × σ̂); σ̂ = 1,4826 × ortanca|sapma|. 0 → kapalı. */
        val ritimSigmaKat: Double = 2.5,
        /** Ritim belirsizlik bandı (ms): |sapma| eşiğin ± bu kadar yakınındaysa gri (R-3); eşik + bant üstü ERKEN/GEC. 0 → bant yok. */
        val ritimBantMs: Double = 20.0,
        /** |ritim sapması| ≥ bu → başlangıç/hizalama belirsiz, gri (ölçülen başlangıç başka notanınki olabilir). */
        val ritimTavanMs: Double = Double.POSITIVE_INFINITY,
        /** Oktavdan büyük ve oktav bandı dışındaki sapma (|s| ≥ 1200 + [oktavPayCent]) çıkarım hatasıdır: gri. */
        val oktavOtesiGri: Boolean = true,
        /** Yer aramasında partinin yazılı perde aralığının ± bu kadar yarım ses dışındaki kayıt bölütleri yok sayılır (eşlik); < 0 kapalı. */
        val yerPerdeBandi: Int = -1,
        /** İkinci (örtüşmeyen, başka yazılı ölçülerdeki) eşleşmenin puanı birincinin bu katı ya da üstündeyse Bulunamadi (özdeş bölüm). > 1 kapalı. */
        val ozdesOran: Double = 0.80,
        /** Tur 4: özdeş bölüm denetimi mutlak perde yolundan bulunan yerde de (kısa kayıt; aralık yolu bulamamıştı). */
        val ozdesMutlak: Boolean = true,
        /** Yer kararı için en az kayıt bölütü (kısa kayıtta bulamadım tercih edilir); başlangıç ölçüsü verildiyse uygulanmaz. */
        val yerEnAzNota: Int = 0,
        /** Bölgenin son notasının bölütü kaydın son bu kadar saniyesine uzanıyorsa nota kesiktir: yer aralığına girmez. 0 kapalı. */
        val kesikSonSn: Double = 0.08,
        /** Bükme ikinci geçişte iyi eşleşmelerin BİTİŞ çapalarını da kullanır (fermata/uzun nota sonrası notalar kaymasın). */
        val bitisCapasi: Boolean = true,
        // ---- K-072 (ön-kayıt docs/olcumler/v5-bolum-ritim-onkayit.md)
        /**
         * Tek notanın ERKEN/GEC kararı nota rengine girer (eski davranış, yalnız karşılaştırma). false (K-072): ritim nota
         * rengine ve griye girmez; [bolumRitim] bölüm uyarısı verir. Perde kararı değişmez.
         */
        val notaRitim: Boolean = false,
        /**
         * Bölüm düzeyi ritim uyarısı ([BolumRitim]); null kapalı. Uyarı ERKEN/GEC türünde çok notalı [KontrolHatasi]'dır.
         * Dev ölçümünde ön-kayıt hedefleri tutmadı (YASAKLI Y-54: gerçek kayıtta haksız blok %8,6, sentetik büyük boy
         * yakalama %1,8 / c = 3,0 ile %15,8): varsayılan KAPALI; açmak Ekrem kararı.
         */
        val bolumRitim: BolumRitim.Ayar? = null,
        /**
         * K-075 (a) giriş uyarısı ([GirisRitim]): yalnız sus / nefes sonrası girişte erken / geç; null kapalı. Uyarı ERKEN/GEC
         * türünde ≤ 3 notalık [KontrolHatasi] (giriş grubu). Ön-kayıt docs/olcumler/v5-ritim-iki-onkayit.md: dev'de TUTMADI
         * (yakalama büyük boy %0, r2 temizde haksız 1/6; YASAKLI Y-55): varsayılan KAPALI.
         */
        val girisRitim: GirisRitim.Ayar? = null,
        // ---- K-075 (b) (ön-kayıt docs/olcumler/v5-ritim-egilim-onkayit.md)
        /**
         * Bölüm boyunca tempo eğilimi uyarısı ([RitimEgilim]: acele / sürükleme); null kapalı. Uyarı ERKEN (acele) / GEC
         * (sürükleme) türünde çok notalı [KontrolHatasi]'dır; nota rengi değişmez. Dev ölçümü (c 3,5): haksız blok r2 temiz %0,
         * gerçek %1,4 ama yakalama α 0,20 %20,8 (hedef ≥ %80; YASAKLI Y-57). Varsayılan KAPALI; açmak ana oturum kararı.
         */
        val ritimEgilim: RitimEgilim.Ayar? = null,
        // ---- K-076 aşama 1 (ön-kayıt docs/olcumler/v5-refustu-onkayit.md §3)
        /**
         * [KontrolGirdisi.calinanReferans] doluyken yer kayıt ↔ çalınan referans hizalamasından ([ReferansHizalama]) ve referansın
         * notadaki yerinden ([ReferansNotaEslemesi]) bulunur; kayıt referansı içermiyorsa ya da referans notaya oturmazsa eski yol.
         * Referans yokken (null) hiçbir şey değişmez (eski yol bit bit aynı).
         */
        val referansHizalama: Boolean = true,
        val referansAyar: ReferansHizalama.Ayar = ReferansHizalama.Ayar(),
        // ---- K-076 3(c) (ön-kayıt docs/olcumler/v5-sizinti-c-onkayit.md)
        /**
         * Nota bilgili kalıntı temizleme ([KalintiTemizleyici]); null KAPALI (varsayılan; davranış bit bit aynı). Açıkken ve
         * girdide çalınan referans + hiza varsa: çıkarım temizlenmiş sesten; kalıntı oranı eşik altındaki nota gri (ESLIK);
         * kayıt düzeyi eşlik kapısı yerine kalıntı gri oranı > [KalintiTemizleyici.Ayar.kayitGriEsik].
         */
        val kalinti: KalintiTemizleyici.Ayar? = null,
        // ---- K-076 kaçan/haksız teşhisi (ön-kayıt docs/olcumler/v5-refustu-kacan.md §4)
        /**
         * Eşleşmeyen yazılı notanın penceresi sesli ve ses KOMŞU notanın bölütündense (perdesi bu notaya uzak) eski kural EKSİK
         * der. Notanın kayıttaki süresi bundan kısaysa (legato/melisma kısa nota komşunun bölütüne karışmış: söylenmedi mi,
         * kaydı mı belirsiz) gri (KISA_NOTA). 0 KAPALI (varsayılan; davranış bit bit aynı). Ön-kayıt adayı 0,30 sn.
         */
        val eksikKomsuKisaSn: Double = 0.0,
        /**
         * Ön-kayıt v5-refustu-kacan §10: |k| ≥ 2 oktavlık sapma (s ≈ ±2400 c) OKTAV hatası değil, çıkarım hatası (oktav ötesi) → gri.
         * false (varsayılan): eski kural (her k ≠ 0 OKTAV), bit bit aynı.
         */
        val oktavYalnizBir: Boolean = false,
        /**
         * Ek ön-kayıt v5-dod-yakalama §2.3 (A1E/A2E): [eksikKomsuKisaSn] ve [oktavYalnizBir] yalnız çalınan referans VERİLMEMİŞ
         * kayıtta (eşliksiz) uygulanır; referans verildiyse ikisi de kapalı sayılır. false (varsayılan): eski davranış, bit bit aynı.
         */
        val ayrimYalnizEsliksiz: Boolean = false,
        // ---- K-076 yer sınıflaması (docs/olcumler/v5-refustu-yer-siniflama.md); ikisi de varsayılan KAPALI (bit bit eski yol)
        /**
         * Referans → nota kroma DTW'sinde "tutuş" adımı (referans ilerler, nota durur) ve cezası ([ReferansNotaEslemesi.dtw]);
         * null kapalı. Eğim sınırı 0,5–2 fermata tutuşunu (×1,6–2,2) ve ardındaki nefes boşluğunu izleyemiyor: yol fermatadan
         * birkaç ölçü önce yavaşlayıp eserin son ölçülerinde 0,8 sn/ölçü gecikme biriktiriyor.
         */
        val refNotaTutusCezasi: Double? = null,
        /**
         * Referans yolunda yer aralığının kenar kuralı. 0 (eski): bölgenin kayda ([0, L]) düşen notaları. 1: ayrıca notanın en az
         * [refYerPay]'ı referansın çaldığı yazılı aralıkta (külliyat yer kuralıyla aynı; kayıt referanstan önce başlayıp sonra
         * bittiği için yarısı çalınmadan kalan kenar notası yere girmesin). Başka değerler 0 gibi (2 ve 3 denendi, geri alındı:
         * YASAKLI Y-90, Y-91).
         */
        val refYerKurali: Int = 0,
        val refYerPay: Double = 0.5,
        // ---- v5 DoD yakalama (ön-kayıt docs/olcumler/v5-dod-yakalama-onkayit.md); varsayılan KAPALI (bit bit eski yol)
        /**
         * Yöntem H, kulaklık hizası: çalınan referans verildiyse ve dalga biçimi hizası yoksa (referans kayda sızmadı: kulaklık;
         * ya da [referansHizalama] kapalı) kayıt ↔ referans hizası koristin perde izinden ([KulaklikHizalama]); yer, bükme ve bölge
         * referans yolundan (son geçiş kazanır, K-079). Hiza kabul edilmezse eski yol. Kalıntı temizleme yolunu değiştirmez.
         */
        val kulaklikHiza: Boolean = false,
        /** H3 (ek ön-kayıt §2.1): [KulaklikHizalama] ötelemeyi artıran sıçrama cezası; varsayılan simetrik (H1/H2). */
        val kulaklikYukariCeza: Double = KulaklikHizalama.ATLAMA_CEZA,
        /**
         * H4 (ek ön-kayıt §2.1): [KulaklikHizalama] hizası yalnız KABA bilgi olarak: geri sarmada önceki geçişin kayıt aralığı
         * düşer (son geçiş kazanır, K-079) ve yer araması hizanın yazılı aralığıyla (± [KABA_PAY_SN]) sınırlanır; yer, bükme ve
         * nota eşlemesi eski sembolik yoldan (referans → nota eşlemesinin hatası ince hizaya girmez). [kulaklikHiza] ile
         * birlikte açılmaz (o önceliklidir). false: bit bit eski yol.
         */
        val kulaklikKaba: Boolean = false,
        /**
         * H5/H6 (ek ön-kayıt §2.2): [kulaklikKaba] gibi kaba yol, ama hiza referans → nota eşlemesi KULLANMADAN koristin perdesi ↔
         * referans sesinin kroması ([KulaklikHizalama.hizalaKroma]); önceki geçiş referans zamanında örtüşmeyle düşer. Yer araması
         * tam yazılıda (H5, [kulaklikKromaPay] null) ya da eşlemenin verdiği yazılı aralık ± pay sn içinde (H6). [kulaklikHiza] ve
         * [kulaklikKaba] öncelikli. false: bit bit eski yol.
         */
        val kulaklikKroma: Boolean = false,
        val kulaklikKromaPay: Double? = null,
        /**
         * K-082 yöntem A (varsayılan KAPALI = null): bölütün perdesi Söyle ile AYNI çekirdekten ([com.notauyumu.core.AlgisalPerde]:
         * uyarlamalı sabitlenme → bırakılma, vibrato döngü ortalaması); sabit geçiş payı ([gecisOrani]) kullanılmaz. null: bit bit eski yol.
         */
        val algisalPerde: com.notauyumu.core.AlgisalAyar? = null,
    )

    /** Yazılı nota (çalınma sırasına açılmış). [indeks] partinin yazılı nota sırası. */
    class YNota(val indeks: Int, val olcu: Int, val midi: Int, val basSn: Double, val sureSn: Double, val yaziliOlcu: Int = olcu)

    /** Kayıt bölütü: X4 A notası + karelerden ortanca perde (kesirli MIDI; ölçülemezse NaN). */
    private class RNota(val bas: Double, val son: Double, val midi: Double, val tamMidi: Int) {
        val sure get() = son - bas
    }

    override fun kontrolEt(girdi: KontrolGirdisi, ilerleme: (adim: String, oran: Double) -> Unit): KontrolSonucu {
        ilerleme("notalar", 0.05)
        // çıkarım uzun adımdır (SwiftF0 + bölütleme + eşlik): 0,05 → 0,4 arası ara ilerleme; Android'de iptal de buradan işler
        val ka = ayar.kalinti; val ref = girdi.calinanReferans
        if (ka != null && ref != null && girdi.calinanReferansOrnekleme > 0) {
            // K-076 3(c): hiza tek kaynaktan — ham kayıt ↔ çalınan referans ([ReferansHizalama]); yer de aynı hizayı kullanır.
            // girdi.calinanHiza yalnız ölçüm kâhini (KONTROL_KALINTI_KAHIN). Temizleme 0,05 → 0,2; çıkarım 0,2 → 0,4.
            val on = referansOnHizala(girdi)
            val hiza = girdi.calinanHiza ?: girdi.kahin?.hiza ?: on?.kalintiHizasi
            if (hiza != null) {
                val t = KalintiTemizleyici.temizle(girdi.ses, girdi.ornekleme, ref, girdi.calinanReferansOrnekleme, hiza, girdi.eser, girdi.parti, ka) { o ->
                    ilerleme("notalar", 0.05 + 0.15 * o.coerceIn(0.0, 1.0))
                }
                // tur 3 (§7.1): sızıntı yoksa (kulaklık) bayraksız yol: ham sesten çıkarım, kalıntı grisi yok
                if (t.sizintiYok) {
                    val cHam = cikarici(girdi.ses, girdi.ornekleme) { o -> ilerleme("notalar", 0.2 + 0.2 * o.coerceIn(0.0, 1.0)) }
                    // tur 4 (§8.1): ham seste eşlik duyuluyorsa (K-051 kapısı) "sızıntı yok" kararı geçersiz: kalıntı yolu sürer
                    if (!(ka.sinamaEslikKosulu && !cHam.eslikPuani.isNaN() && cHam.eslikPuani >= ayar.eslikEsik))
                        return degerlendir(girdi, cHam, ilerleme, kalinti = null, onHiza = on)
                }
                val c = cikarici(t.ses, girdi.ornekleme) { o -> ilerleme("notalar", 0.2 + 0.2 * o.coerceIn(0.0, 1.0)) }
                return degerlendir(girdi, c, ilerleme, kalinti = t, onHiza = on)
            }
            val c = cikarici(girdi.ses, girdi.ornekleme) { o -> ilerleme("notalar", 0.05 + 0.35 * o.coerceIn(0.0, 1.0)) }
            return degerlendir(girdi, c, ilerleme, onHiza = on)
        }
        val c = cikarici(girdi.ses, girdi.ornekleme) { o -> ilerleme("notalar", 0.05 + 0.35 * o.coerceIn(0.0, 1.0)) }
        return degerlendir(girdi, c, ilerleme)
    }

    /**
     * Çıkarım elde iken zincirin kalanı (test ve önbellek için). K-079: çıktı [KontrolSonucu.tekillestir]'den geçer (bir nota
     * konumu hata listesinde en fazla bir kez; FAZLA bölütü önceki notaya bağlandığından o notanın kendi hatası ya da ikinci
     * bir fazla bölüt aynı konuma düşerdi → arayüzde yinelenen satır). Yinelenme yoksa bit bit aynı.
     */
    fun degerlendir(
        girdi: KontrolGirdisi, c: Cikarim, ilerleme: (adim: String, oran: Double) -> Unit = { _, _ -> },
        /** Tanı (ölçüm/test): bölge eşleşme oranı "q", sahipsiz kayıt bölütü oranı "u". */
        tani: MutableMap<String, Double>? = null,
        /** K-076 3(c): [c] bu temizlenmiş sesten çıkarıldıysa sonucu (nota başına kalıntı oranı); null → eski yol, bit bit aynı. */
        kalinti: KalintiTemizleyici.Sonuc? = null,
        /** K-076: önceden hesaplanmış referans hizası ([referansOnHizala]; temizleme ile yer aynı hizayı kullansın diye). */
        onHiza: ReferansOnHizasi? = null,
    ): KontrolSonucu = degerlendirHam(girdi, c, ilerleme, tani, kalinti, onHiza).tekillestir()

    /** [degerlendir] tekilleştirmeden önce (yalnız değişmez testleri: birleştirme öncesi/sonrası tür kümesi). */
    internal fun degerlendirHam(
        girdi: KontrolGirdisi, c: Cikarim, ilerleme: (adim: String, oran: Double) -> Unit = { _, _ -> },
        tani: MutableMap<String, Double>? = null,
        kalinti: KalintiTemizleyici.Sonuc? = null,
        onHiza: ReferansOnHizasi? = null,
    ): KontrolSonucu {
        if (ayar.ayrimYalnizEsliksiz && girdi.calinanReferans != null)
            return SembolikKontrolMotoru(ayar.copy(eksikKomsuKisaSn = 0.0, oktavYalnizBir = false, ayrimYalnizEsliksiz = false), cikarici)
                .degerlendirHam(girdi, c, ilerleme, tani, kalinti, onHiza)
        // K-051: eşlik kaydın özelliği; yer bulunamasa da işaretlenir (tur 3, varsayım: kullanıcı başlangıç ölçüsünü seçse de uyarı gelir)
        // K-076 3(c): kalıntı temizlendiyse kayıt düzeyi karar eşlik puanından değil, kalıntı gri oranından (aşağıda)
        var eslikVar = kalinti == null && !c.eslikPuani.isNaN() && c.eslikPuani >= ayar.eslikEsik
        tani?.put("eslikPuani", c.eslikPuani)
        // ölçüm kâhini (KontrolKahini.yer): yer verilmişse sonuç yeri o (bulamadım yok); null → eski yol, bit bit aynı
        val kahinYer = girdi.kahin?.yer
        val bos = { neden: String -> KontrolSonucu(girdi.eserId, girdi.parti, girdi.kaynak,
            kahinYer?.let { YerSonucu.Bulundu(it.first, it.last, 0.0) } ?: YerSonucu.Bulunamadi(neden), emptyList(), emptyList(), null, eslikNedeniyleGuvenilmez = eslikVar) }
        val L = if (girdi.ornekleme > 0) girdi.ses.size.toDouble() / girdi.ornekleme else c.kareSn.lastOrNull() ?: 0.0
        val yazili0 = yaziliNotalar(girdi.eser, girdi.parti)
        if (yazili0.size < 4) return bos("notada yeterli nota yok")
        val R0 = c.notalar.sortedBy { it.basSn }.map { RNota(it.basSn, it.sonSn, kareOrtanca(c, it.basSn, it.sonSn, 0.0), it.midi) }
        // K-076 3(c): kalıntı temizlendiyse yer referans hizasından gelir, koristin söyleyip söylemediğinden bağımsızdır (korist
        // susarken temizlenmiş seste bölüt az ya da yok; notalar puanlama yolunda SESSIZ/ESLIK gri olur). Temizleme yoksa eski kural.
        val refBagimsiz = kalinti != null && ayar.referansHizalama && girdi.calinanReferans != null
        if (R0.size < 4 && !refBagimsiz) return bos("kayıtta yeterli nota yok")
        // K-076: çalınan referans verildiyse yer hizalamadan (kayıt referansı içermiyorsa null: eski yol)
        val ry = (if (ayar.referansHizalama && girdi.calinanReferans != null) referansYolu(girdi, onHiza ?: referansOnHizala(girdi), R0, yazili0, L, tani, refBagimsiz,
            gecisBirlestir = kalinti?.ayar?.gecisBirlestir == true) else null)
            ?: if (ayar.kulaklikHiza && kalinti == null && girdi.calinanReferans != null && girdi.kahin?.hiza == null)
                kulaklikOnHiza(girdi, c, L, yazili0, tani)?.let { referansYolu(girdi, it, R0, yazili0, L, tani) } else null
        if (R0.size < 4 && ry == null) return bos("kayıtta yeterli nota yok")
        // H4: kulaklık hizası kaba bilgi (önceki geçiş düşer, yer aralığı); referans yolu yoksa
        val h4 = if (ry == null && (ayar.kulaklikKaba || ayar.kulaklikKroma) && kalinti == null && girdi.calinanReferans != null && girdi.kahin == null &&
            girdi.baslangicOlcusu == null) (if (ayar.kulaklikKaba) kulaklikKaba(girdi, c, L, yazili0, R0, tani) else kulaklikKromaYol(girdi, c, L, yazili0, R0, tani)) else null
        val R = ry?.R ?: h4?.R ?: R0
        // K-076 tur 4 (§8.3): geri sarmada geçişler birleştirildiyse yazılı notalar çalınma sırasına (geçiş geçiş) açılmış sanal listedir
        val yazili = ry?.yaziliSanal ?: yazili0
        val sanal = ry?.yaziliSanal != null

        // ---------- 1. yer
        ilerleme("yer", 0.4)
        // tur 2 (eşlik): yer aramasına yalnız partinin yazılı perde aralığına (± bant) düşen bölütler girer; ölçüm değişmez
        val yerR = if (ayar.yerPerdeBandi < 0) R.indices.toList() else {
            val lo = yazili.minOf { it.midi } - ayar.yerPerdeBandi; val hi = yazili.maxOf { it.midi } + ayar.yerPerdeBandi
            R.indices.filter { R[it].tamMidi in lo..hi }.takeIf { it.size >= 4 } ?: R.indices.toList()
        }
        val kayitSw = yerR.map { R[it].let { r -> SembolikHizalama.KayitNotasi(r.tamMidi.toDouble(), r.bas, r.sure) } }
        val swYazili = { ys: List<YNota> -> ys.mapIndexed { i, n -> SembolikHizalama.YaziliNota(i, n.olcu, n.midi, n.sureSn) } }
        val capalar: List<Pair<Int, Int>>   // (yazili indeksi [listede], kayıt indeksi)
        val yer: YerSonucu
        val bo = girdi.baslangicOlcusu
        val h4s = h4?.let { k -> SembolikHizalama.bul(kayitSw, swYazili(yazili.subList(k.ilk, k.son + 1))).takeIf { it.yer is YerSonucu.Bulundu && it.eslesmeler.isNotEmpty() } }
        if (ry != null) {
            capalar = ry.capalar
            yer = ry.yer
        } else if (kahinYer != null) {
            // ölçüm kâhini, referans yolu yok (eşliksiz): yer araması bilinen ölçü aralığında; oturmazsa ilk notadan (başlangıç ölçüsü gibi)
            val ilk = yazili.indexOfFirst { it.olcu >= kahinYer.first }.takeIf { it >= 0 } ?: return bos("kâhin yeri notada yok")
            val son = yazili.indexOfLast { it.olcu <= kahinYer.last }.takeIf { it >= ilk } ?: return bos("kâhin yeri notada yok")
            val s = SembolikHizalama.bul(kayitSw, swYazili(yazili.subList(ilk, son + 1)))
            capalar = if (s.yer is YerSonucu.Bulundu) s.eslesmeler.map { (ilk + it.yazili) to yerR[it.kayit] } else listOf(ilk to 0)
            yer = YerSonucu.Bulundu(kahinYer.first, kahinYer.last, R[capalar.first().second].bas)
        } else if (h4 != null && h4s != null) {
            // H4: yer araması hizanın yazılı aralığında; sonuç yeri aşağıda bölgeden (eski yol gibi)
            capalar = h4s.eslesmeler.map { (h4.ilk + it.yazili) to yerR[it.kayit] }
            yer = YerSonucu.Bulundu(yazili[capalar.first().first].olcu, yazili[capalar.last().first].olcu, R[capalar.first().second].bas)
            tani?.put("h4", 1.0)
        } else if (bo != null) {
            val ilk = yazili.indexOfFirst { it.olcu >= bo }.takeIf { it >= 0 } ?: return bos("başlangıç ölçüsü notada yok")
            val alt = yazili.subList(ilk, yazili.size)
            val s = SembolikHizalama.bul(kayitSw, swYazili(alt))
            capalar = if (s.yer is YerSonucu.Bulundu) s.eslesmeler.map { (ilk + it.yazili) to yerR[it.kayit] } else listOf(ilk to 0)
            yer = YerSonucu.Bulundu(bo, bo, R[capalar.first().second].bas) // olcuSon aşağıda düzeltilir
        } else {
            tani?.put("r", R.size.toDouble())
            if (kayitSw.size < ayar.yerEnAzNota) return bos("kayıt yer bulmak için kısa")
            val s = SembolikHizalama.bul(kayitSw, swYazili(yazili))
            tani?.apply { put("mutlak", if (s.mutlakYol) 1.0 else 0.0); put("z", s.z); put("kapsama", s.kapsama); put("puan", s.puan); put("ikinci", s.ikinciPuan) }
            if (s.yer !is YerSonucu.Bulundu) return KontrolSonucu(girdi.eserId, girdi.parti, girdi.kaynak, s.yer, emptyList(), emptyList(), null, eslikNedeniyleGuvenilmez = eslikVar)
            // özdeş bölüm: ikinci eşleşme puanca yakın ve BAŞKA yazılı ölçülerde (tekrarla aynı ölçüler değil) → bulamadım
            if ((ayar.ozdesMutlak || !s.mutlakYol) && s.puan > 0 && s.ikinciPuan >= ayar.ozdesOran * s.puan && s.ikinciYol.size >= 4) {
                // aynı yer = başı ve sonu aynı yazılı ölçüde (±1; tekrarlı formda aynı müziğin öbür geçişi aynı yerdir)
                fun uclar(y: List<SembolikHizalama.Eslesme>) = yazili[y.first().yazili].yaziliOlcu to yazili[y.last().yazili].yaziliOlcu
                val (b1, s1) = uclar(s.eslesmeler); val (b2, s2) = uclar(s.ikinciYol)
                val ayni = abs(b1 - b2) <= 1 && abs(s1 - s2) <= 1
                tani?.put("ozdes", if (ayni) 0.0 else 1.0)
                if (!ayni) return bos("aynı müzik eserde birden çok yerde")
            }
            capalar = s.eslesmeler.map { it.yazili to yerR[it.kayit] }
            yer = s.yer
        }

        // ---------- 2. zaman bükmesi + bölge
        ilerleme("hizala", 0.55)
        var bukme = ry?.bukme ?: Bukme.kur(capalar.map { yazili[it.first].basSn to R[it.second].bas }, ortancaTempo(yazili, R))
        val ton0 = TonKestirimi.ortanca(capalar.mapNotNull { (j, i) -> R[i].midi.takeIf { !it.isNaN() }?.let { (it - yazili[j].midi) * 100 } })
        fun bolgeOf(bk: Bukme) = yazili.indices.filter { j ->
            val y = yazili[j]; val b = bk.kayit(y.basSn); val s = bk.kayit(y.basSn + y.sureSn)
            b >= -0.25 && s <= L + 0.25
        }
        var bolge = bolgeOf(bukme)
        if (bolge.isEmpty()) return bos("kayıt esere güvenle oturmadı")
        var W0 = bolge.map { yazili[it] }
        var esle0 = dp(W0, R, bukme, ton0)
        if (ayar.bitisCapasi) {
            // tur 2: ikinci geçiş. İyi eşleşmelerin başlangıçları + (ardından bitişik ve farklı perdeli nota gelen) bitişleri çapa:
            // fermata / uzun tutulan notadan sonra dış kestirim kaymaz (kd-0135 türü: sonraki yazılı notalar uzun notanın içine düşüyordu)
            fun iyiMi(j: Int, i: Int) = !R[i].midi.isNaN() && abs((R[i].midi - W0[j].midi) * 100 - ton0) < 100
            val bas = esle0.entries.filter { (j, i) -> iyiMi(j, i) }.map { (j, i) -> W0[j].basSn to R[i].bas }
            val bit = esle0.entries.filter { (j, i) ->
                iyiMi(j, i) && j + 1 < W0.size && W0[j + 1].midi != W0[j].midi && W0[j + 1].basSn - (W0[j].basSn + W0[j].sureSn) < 0.05
            }.map { (j, i) -> (W0[j].basSn + W0[j].sureSn - 1e-3) to R[i].son }
            if (bas.size >= 2) {
                val bk2 = Bukme.kur(bas, bukme.tempo, bit)
                val b2 = bolgeOf(bk2)
                if (b2.isNotEmpty()) { bukme = bk2; bolge = b2; W0 = bolge.map { yazili[it] }; esle0 = dp(W0, R, bukme, ton0) }
            }
        }
        // bölge kenarı: baştaki ve sondaki eşleşmeyen yazılı notalar kayda düşmüyor (bükmenin dış kestirimi taşar);
        // bunlar eksik nota sayılmaz, bölgeden çıkar
        // K-076 3(c) (referans hizasından yer): kenar kırpması yalnız KORİSTİN bölütleriyle (kalıntı baskın olmayan eşleşmeler);
        // hiç yoksa (korist susuyor) bölge referansın çaldığı yazılı aralık (bükme hizadan, dış kestirim yok)
        val kirpE = if (refBagimsiz && ry != null) esle0.filter { (_, i) ->
            !R[i].midi.isNaN() && R[i].sure >= KISA_SN && !kalinti!!.kalintiBaskin(R[i].bas, R[i].son, R[i].midi)
        } else esle0
        val icR = if (refBagimsiz && ry != null) W0.indices.filter { W0[it].basSn >= ry.yaziliBas - 0.05 && W0[it].basSn <= ry.yaziliSon } else emptyList()
        val j0 = kirpE.keys.minOrNull() ?: icR.firstOrNull() ?: return bos("kayıt esere güvenle oturmadı")
        val j1 = kirpE.keys.maxOrNull() ?: icR.last()
        val W = W0.subList(j0, j1 + 1)
        val esle = esle0.mapKeys { it.key - j0 }

        // eşleşmelerle (perdesi yakın olanlar) bükme yenilenir
        val iyi = W.indices.mapNotNull { j -> esle[j]?.let { i -> if (!R[i].midi.isNaN() && abs((R[i].midi - W[j].midi) * 100 - ton0) < 100) W[j].basSn to R[i].bas else null } }
        val iyiBit = if (!ayar.bitisCapasi) emptyList() else W.indices.mapNotNull { j ->
            esle[j]?.let { i ->
                if (!R[i].midi.isNaN() && abs((R[i].midi - W[j].midi) * 100 - ton0) < 100 && j + 1 < W.size && W[j + 1].midi != W[j].midi &&
                    W[j + 1].basSn - (W[j].basSn + W[j].sureSn) < 0.05) (W[j].basSn + W[j].sureSn - 1e-3) to R[i].son else null
            }
        }
        if (iyi.size >= 2) bukme = Bukme.kur(iyi, bukme.tempo, iyiBit)

        // ---------- 3. nota başına ölçüm (hedefe bakmadan)
        ilerleme("degerlendir", 0.7)
        val kullanilanR = HashSet<Int>().apply { esle.values.forEach { add(it) } }
        class Olcum(val bas: Double?, val son: Double?, val midi: Double, val kapsanan: Boolean, var eksik: Boolean = false, var griNeden: GriNeden? = null)
        val olcumler = ArrayList<Olcum>()
        for (j in W.indices) {
            val y = W[j]
            val pb = bukme.kayit(y.basSn); val ps = bukme.kayit(y.basSn + y.sureSn)
            val i = esle[j]
            if (i != null) {
                val r = R[i]
                // bölütün sonu bir sonraki notanın başını geçmesin (birleşmiş tekrar)
                val sonraki = esle[j + 1]?.let { R[it].bas } ?: Double.POSITIVE_INFINITY
                val son = min(r.son, max(r.bas + 0.05, min(sonraki, ps + 0.3)))
                val kisa = son - r.bas < KISA_SN
                val m = kareOrtanca(c, r.bas, son, cekirdekPay(son - r.bas), if (kisa) ayar.kisaCekirdekEnAzKare else ayar.cekirdekEnAzKare)
                olcumler += Olcum(r.bas, son, m, false, griNeden = if (m.isNaN()) (if (kisa) GriNeden.KISA_NOTA else GriNeden.OLCULEMEDI) else null)
                continue
            }
            // eşleşmeyen yazılı nota: pencere bükmeden
            val a = max(0.0, pb); val b = min(L, ps)
            if (b - a < 0.05) { olcumler += Olcum(pb, ps, Double.NaN, false, griNeden = GriNeden.OLCULEMEDI); continue }
            val pay = cekirdekPay(b - a)
            val oran = sesliOran(c, a + pay, b - pay)
            // penceredeki sesin sahibi: eşleşmemiş bir kayıt bölütü mü (bu notanın kendisi), komşu notanın bölütü mü
            val ortusen = R.indices.filter { R[it].son > a + pay && R[it].bas < b - pay }
            val sahipsiz = ortusen.filter { it !in kullanilanR }.maxByOrNull { min(R[it].son, b) - max(R[it].bas, a) }
            when {
                sahipsiz != null && !R[sahipsiz].midi.isNaN() -> {
                    val r = R[sahipsiz]; kullanilanR += sahipsiz
                    olcumler += Olcum(r.bas, r.son, kareOrtanca(c, r.bas, r.son, cekirdekPay(r.sure)), false)
                }
                oran < ayar.eksikSesliOran && ps - pb < KISA_SN -> olcumler += Olcum(pb, ps, Double.NaN, false, griNeden = GriNeden.KISA_NOTA)
                oran < ayar.eksikSesliOran -> olcumler += Olcum(pb, ps, Double.NaN, false, eksik = true)
                else -> {
                    // ses komşunun bölütünden: perdesi bu notaya yakınsa kapsanan (bağ / birleşmiş tekrar), değilse söylenmedi
                    val m = kareOrtanca(c, a, b, pay)
                    val komsu = ortusen.firstOrNull { it in kullanilanR }
                    val yakin = !m.isNaN() && abs((m - y.midi) * 100 - ton0) < 100
                    if (yakin) olcumler += Olcum(pb, ps, m, true)
                    else if (komsu != null && ayar.eksikKomsuKisaSn > 0 && ps - pb < ayar.eksikKomsuKisaSn)
                        olcumler += Olcum(pb, ps, Double.NaN, false, griNeden = GriNeden.KISA_NOTA)
                    else if (komsu != null) olcumler += Olcum(pb, ps, Double.NaN, false, eksik = true)
                    else olcumler += Olcum(pb, ps, m, true, griNeden = if (m.isNaN()) GriNeden.OLCULEMEDI else null)
                }
            }
        }
        // K-076 3(c): ölçülen perdede kalıntı baskınsa (ölçülen ses koristin değil sızıntının olabilir) gri, asla yeşil
        if (kalinti != null) for (o in olcumler) {
            if (o.eksik || o.midi.isNaN() || o.griNeden != null || o.bas == null || o.son == null) continue
            if (kalinti.kalintiBaskin(o.bas, o.son, o.midi)) o.griNeden = GriNeden.ESLIK
        }
        // eksik notada komşuların en az biri sesli olmalı (bölüm hiç söylenmediyse hata değil, gri)
        for (j in W.indices) if (olcumler[j].eksik) {
            val komsuSesli = listOf(j - 1, j + 1).any { k ->
                k in W.indices && !olcumler[k].eksik && !olcumler[k].midi.isNaN() && (kalinti == null || olcumler[k].griNeden != GriNeden.ESLIK &&
                    // K-076 3(c): oktav ötesi sapan ölçüm (sonra gri olur; sızıntı kalıntısının harmoniği olabilir) komşuyu sesli yapmaz
                    !(ayar.oktavOtesiGri && abs((olcumler[k].midi - W[k].midi) * 100 - ton0) >= 1200 + ayar.oktavPayCent))
            }
            if (!komsuSesli) { olcumler[j].eksik = false; olcumler[j].griNeden = GriNeden.SESSIZ }
        }

        // ---------- 4. genel ton (bir-dışarıda)
        val tonIdx = W.indices.filter { !olcumler[it].midi.isNaN() && olcumler[it].griNeden == null }
        val tonT = DoubleArray(tonIdx.size) { k -> olcumler[tonIdx[k]].let { o -> ((o.bas ?: 0.0) + (o.son ?: 0.0)) / 2 } }
        val tonD = DoubleArray(tonIdx.size) { k -> (olcumler[tonIdx[k]].midi - W[tonIdx[k]].midi) * 100 }
        val tonHam = if (tonIdx.isEmpty()) null else TonKestirimi.kestir(tonT, tonD)
        // K-076 tur 3-C (ön-kayıt §7.3): referans üstünde korist çalanla birlikte söyler, genel ton ≈ 0; tavanı aşan ton
        // kalıntı çöpünden kestirilmiştir: ton düzeltmesi yok (mutlak), raporda ton yok
        val tonTavan = kalinti?.ayar?.tonTavanCent
        // tur 4 (§8.2): tavan yalnız sızıntı kanıtlıyken (çapraz doğrulanmış açıklama oranı ≥ eşik; ölçü yoksa eskisi gibi)
        val sizintiKanitli = kalinti?.ayar?.tonTavanSizintiR?.let { r -> kalinti.cvAciklamaR.isNaN() || kalinti.cvAciklamaR >= r } ?: true
        val tonGecersiz = tonTavan != null && tonHam != null && sizintiKanitli && tonT.any { abs(tonHam.deger(it)) > tonTavan }
        tani?.put("ton_gecersiz", if (tonGecersiz) 1.0 else 0.0)
        if (tani != null && tonHam != null) { tani["ton_ham_a"] = tonHam.tam[0]; tani["ton_ham_b"] = tonHam.tam[1]; tani["ton_ham_en_buyuk"] = tonT.maxOfOrNull { abs(tonHam.deger(it)) } ?: 0.0; tani["ton_n"] = tonT.size.toDouble() }
        val ton = if (tonGecersiz) null else tonHam
        val tonLoo = HashMap<Int, Double>().apply { tonIdx.forEachIndexed { k, j -> put(j, if (ayar.mutlak || ton == null) 0.0 else ton.loo(k)) } }

        // ---------- 5. ritim: iki komşudan beklenen başlangıç (yerel tempo, bir-dışarıda)
        // aynı perdeli önceki notanın bölütüne bitişik (ara < 15 ms) ya da önceki eşleşmemişse başlangıç anı güvenilmez: ritim ölçülmez (R-3)
        val baslar = W.indices.map { j ->
            val i = esle[j]
            if (i == null || olcumler[j].kapsanan) null
            else if (AYNI_PERDE_RITIM_YOK && j > 0 && W[j - 1].midi == W[j].midi && esle[j - 1]?.let { p -> R[i].bas - R[p].son < 0.015 } != false) null
            else olcumler[j].bas
        }
        fun yerelTempo(j: Int): Double {
            val ornek = ArrayList<Double>()
            var onceki: Int? = null
            for (k in max(0, j - 6)..min(W.size - 1, j + 6)) {
                if (k == j || baslar[k] == null) continue
                onceki?.let { p -> val dw = W[k].basSn - W[p].basSn; if (dw > 1e-3) ornek += (baslar[k]!! - baslar[p]!!) / dw }
                onceki = k
            }
            return if (ornek.isEmpty()) bukme.tempo else TonKestirimi.ortanca(ornek)
        }
        fun ritimMs(j: Int): Double? {
            val b = baslar[j] ?: return null
            if (j == 0 || j == W.size - 1) return null
            val p = baslar[j - 1] ?: return null
            val n = baslar[j + 1] ?: return null
            val tp = yerelTempo(j)
            val d1 = b - (p + (W[j].basSn - W[j - 1].basSn) * tp)
            val d2 = b - (n - (W[j + 1].basSn - W[j].basSn) * tp)
            return if (sign(d1) == sign(d2)) sign(d1) * min(abs(d1), abs(d2)) * 1000 else 0.0
        }

        // ---------- 6. sınıflama
        ilerleme("siniflandir", 0.85)
        val zmsOf = W.indices.map { j -> val o = olcumler[j]; if (o.eksik || o.midi.isNaN() || o.griNeden != null || o.kapsanan) null else ritimMs(j) }
        // tur 2: kaydın kendi zamanlama yayılımı (hedefe bakmaz; bütün ölçülen notaların iki-komşu sapmasından)
        val sigmaMs = zmsOf.filterNotNull().let { z -> if (z.size >= 4) 1.4826 * TonKestirimi.ortanca(z.map { abs(it) }) else 0.0 }
        val ritimEsik = max(ayar.ritimEsikMs, ayar.ritimSigmaKat * sigmaMs)
        tani?.put("ritim_sigma_ms", sigmaMs)
        class Karar(val tur: HataTuru?, val yon: Int, val cent: Double?, val ms: Double?)
        val notalar = ArrayList<KontrolNotasi>(); val kararlar = ArrayList<Karar?>()
        for (j in W.indices) {
            val y = W[j]; val o = olcumler[j]
            if (o.eksik) {
                notalar += KontrolNotasi(y.indeks, y.olcu, y.midi, o.bas, o.son, NotaDurumu.HATALI)
                kararlar += Karar(HataTuru.EKSIK_NOTA, 0, null, null); continue
            }
            if (o.midi.isNaN() || o.griNeden != null) {
                notalar += KontrolNotasi(y.indeks, y.olcu, y.midi, o.bas, o.son, NotaDurumu.DEGERLENDIRILEMEDI, griNeden = o.griNeden ?: GriNeden.OLCULEMEDI)
                kararlar += null; continue
            }
            val s = (o.midi - y.midi) * 100 - (tonLoo[j] ?: 0.0)
            val zms = zmsOf[j]
            val k = (s / 1200).roundToInt()
            val oktav = k != 0 && abs(s - 1200 * k) < ayar.oktavPayCent && !(ayar.oktavYalnizBir && abs(k) >= 2)
            // R-3: belirsiz → gri. Oktav ötesi sapma çıkarım hatası; ritimde tavan üstü (başlangıç başka notanın olabilir) ve eşik bandı
            val gri = when {
                oktav -> false
                ayar.oktavOtesiGri && abs(s) >= 1200 + ayar.oktavPayCent -> true
                abs(s) >= ayar.perdeEsikCent -> false
                zms == null || !ayar.notaRitim -> false
                abs(zms) >= ayar.ritimTavanMs -> true
                ayar.ritimBantMs > 0 && abs(zms) >= ritimEsik - ayar.ritimBantMs && abs(zms) < ritimEsik + ayar.ritimBantMs -> true
                else -> false
            }
            if (gri) {
                notalar += KontrolNotasi(y.indeks, y.olcu, y.midi, o.bas, o.son, NotaDurumu.DEGERLENDIRILEMEDI, s, zms, GriNeden.OLCULEMEDI)
                kararlar += null; continue
            }
            val karar = when {
                oktav -> Karar(HataTuru.OKTAV, sign(s).toInt(), s, null)
                abs(s) >= ayar.perdeEsikCent -> Karar(HataTuru.PERDE, sign(s).toInt(), s, null)
                ayar.notaRitim && zms != null && abs(zms) >= ritimEsik + ayar.ritimBantMs -> Karar(if (zms < 0) HataTuru.ERKEN else HataTuru.GEC, sign(zms).toInt(), null, zms)
                else -> null
            }
            notalar += KontrolNotasi(y.indeks, y.olcu, y.midi, o.bas, o.son, if (karar == null) NotaDurumu.DOGRU else NotaDurumu.HATALI, s, zms)
            kararlar += karar
        }

        // ---------- 7. hatalar: ardışık aynı tür + yön birleşir; fazladan notalar kayıt bölütlerinden
        val hatalar = ArrayList<KontrolHatasi>()
        var j = 0
        while (j < W.size) {
            val k = kararlar[j]
            if (k?.tur == null) { j++; continue }
            var e = j
            while (e + 1 < W.size && kararlar[e + 1]?.let { it.tur == k.tur && it.yon == k.yon } == true) e++
            val grup = (j..e)
            val c1 = grup.mapNotNull { kararlar[it]?.cent }; val m1 = grup.mapNotNull { kararlar[it]?.ms }
            hatalar += KontrolHatasi(k.tur, W[j].olcu, W[e].olcu, grup.map { W[it].indeks }, k.yon,
                c1.takeIf { it.isNotEmpty() }?.average(), m1.takeIf { it.isNotEmpty() }?.average(),
                notalar[j].kayitBasSn ?: 0.0, notalar[e].kayitSonSn ?: notalar[j].kayitBasSn ?: 0.0)
            j = e + 1
        }
        // K-072: bölüm düzeyi ritim uyarısı (tek notanın zamanlaması nota rengine girmez)
        ayar.bolumRitim?.let { ba ->
            val noktalar = W.indices.mapNotNull { k ->
                val b = baslar[k] ?: return@mapNotNull null
                if (notalar[k].durum == NotaDurumu.DEGERLENDIRILEMEDI || olcumler[k].eksik) null else BolumRitim.Nokta(W[k].basSn, b, k)
            }
            // σ̂ iki komşulu sapmadan: tek nota başı σ = σ_z / √1,5 (z = e_j − (e_{j−1} + e_{j+1}) / 2)
            val uyarilar = BolumRitim.uyarilar(noktalar, sigmaMs / kotlin.math.sqrt(1.5), bukme.tempo, ba)
            tani?.put("bolum_ritim_uyari", uyarilar.size.toDouble())
            for (u in uyarilar) {
                val jb = noktalar[u.bas].j; val je = noktalar[u.son].j
                hatalar += KontrolHatasi(if (u.yon < 0) HataTuru.ERKEN else HataTuru.GEC, W[jb].olcu, W[je].olcu, (jb..je).map { W[it].indeks }, u.yon,
                    null, u.ms, notalar[jb].kayitBasSn ?: 0.0, notalar[je].kayitSonSn ?: notalar[je].kayitBasSn ?: 0.0)
            }
        }
        // K-075 (a): sus / nefes sonrası giriş uyarısı
        ayar.girisRitim?.let { ga ->
            val idx = W.indices.filter { k -> baslar[k] != null && notalar[k].durum != NotaDurumu.DEGERLENDIRILEMEDI && !olcumler[k].eksik }
            val olculer = girdi.eser.measures
            fun spq(k: Int): Double = olculer.getOrNull(W[k].yaziliOlcu - 1)?.let { m -> if (m.quarters > 0) (m.endSec - m.startSec) / m.quarters else Double.NaN } ?: Double.NaN
            val onceSon = DoubleArray(W.size); var en = Double.NEGATIVE_INFINITY
            for (k in W.indices) { onceSon[k] = en; en = max(en, W[k].basSn + W[k].sureSn) }
            val noktalar = idx.mapIndexed { n, k ->
                val q = spq(k)
                val yaziliSus = k > 0 && !q.isNaN() && W[k].basSn - onceSon[k] >= ga.susEnAzDortluk * q - 1e-6
                val onceki = if (n > 0 && idx[n - 1] == k - 1) k - 1 else null
                val nefes = onceki != null && olcumler[onceki].son != null && baslar[k]!! - olcumler[onceki].son!! >= ga.nefesSn
                val serbest = k > 0 && olcumler[k - 1].bas != null && olcumler[k - 1].son != null &&
                    (olcumler[k - 1].son!! - olcumler[k - 1].bas!!) - W[k - 1].sureSn * bukme.tempo >= ga.serbestSn
                val sinir = n > 0 && !q.isNaN() && !spq(idx[n - 1]).isNaN() && abs(q / spq(idx[n - 1]) - 1) > 0.02
                GirisRitim.Nokta(W[k].basSn, baslar[k]!!, k, yaziliSus || nefes, serbest, sinir)
            }
            val olcumlerG = GirisRitim.olc(noktalar, sigmaMs / kotlin.math.sqrt(1.5), bukme.tempo, ga)
            tani?.put("giris_degerlendirilen", olcumlerG.size.toDouble())
            for (o in olcumlerG) {
                val jb = noktalar[o.bas].j; val je = noktalar[o.son].j
                // tanı (ölçüm): her değerlendirilen giriş, eşik ızgarası çevrimdışı taranır (yazılı nota sırası : kayıt sn)
                tani?.put("giris_z:${W[jb].indeks}:${notalar[jb].kayitBasSn}", o.z)
                tani?.put("giris_ms:${W[jb].indeks}:${notalar[jb].kayitBasSn}", o.ms)
                if (!o.uyari) continue
                hatalar += KontrolHatasi(if (o.yon < 0) HataTuru.ERKEN else HataTuru.GEC, W[jb].olcu, W[je].olcu, (jb..je).map { W[it].indeks }, o.yon,
                    null, o.ms, notalar[jb].kayitBasSn ?: 0.0, notalar[je].kayitSonSn ?: notalar[je].kayitBasSn ?: 0.0)
            }
        }
        // K-075 (b): bölüm boyunca tempo eğilimi (acele / sürükleme)
        ayar.ritimEgilim?.let { ea ->
            val isaretli = RitimEgilim.isaretliOlculer(girdi.eser, ea.tempoFarki) + ea.isaretliOlculer
            val noktalar = ArrayList<RitimEgilim.Nokta>()
            var sinir = false
            for (k in W.indices) {
                if (W[k].yaziliOlcu in isaretli) { sinir = true; continue }
                val b = baslar[k] ?: continue
                if (notalar[k].durum == NotaDurumu.DEGERLENDIRILEMEDI || olcumler[k].eksik) continue
                val sus = k > 0 && W[k].basSn - (W[k - 1].basSn + W[k - 1].sureSn) >= ea.susSn
                noktalar += RitimEgilim.Nokta(W[k].basSn, b, k, (W[k].olcu - 1) / ea.blokOlcu, sus, sinir)
                sinir = false
            }
            val sonuc = RitimEgilim.uyarilar(noktalar, sigmaMs / kotlin.math.sqrt(1.5), bukme.tempo, ea)
            tani?.apply { put("egilim_uyari", sonuc.uyarilar.size.toDouble()); put("egilim_parca", sonuc.parca.toDouble()); put("egilim_sinanan", sonuc.sinanan.toDouble()) }
            val sirali = noktalar.sortedBy { it.w }
            for (u in sonuc.uyarilar) {
                val jb = sirali[u.bas].j; val je = sirali[u.son].j
                hatalar += KontrolHatasi(if (u.yon < 0) HataTuru.ERKEN else HataTuru.GEC, W[jb].olcu, W[je].olcu, (jb..je).map { W[it].indeks }, u.yon,
                    null, u.ms, notalar[jb].kayitBasSn ?: 0.0, notalar[je].kayitSonSn ?: notalar[je].kayitBasSn ?: 0.0)
            }
        }
        val bolgeBas = notalar.firstNotNullOfOrNull { it.kayitBasSn } ?: 0.0
        val bolgeSon = notalar.lastOrNull()?.kayitSonSn ?: L
        for ((ri, r) in R.withIndex()) {
            if (ri in kullanilanR || r.midi.isNaN() || r.sure < ayar.fazlaEnAzSn || r.bas < bolgeBas || r.son > bolgeSon + 0.2) continue
            if (kalinti != null && kalinti.kalintiBaskin(r.bas, r.son, r.midi)) continue
            // içinde bulunduğu ya da önceki yazılı nota ve sonraki nota
            val onceki = W.indices.lastOrNull { (notalar[it].kayitBasSn ?: Double.MAX_VALUE) <= r.bas } ?: continue
            val komsular = listOfNotNull(onceki, (onceki + 1).takeIf { it < W.size })
            val tonR = ton?.deger((r.bas + r.son) / 2)?.takeIf { !ayar.mutlak } ?: 0.0
            val uzak = komsular.all { abs((r.midi - W[it].midi) * 100 - tonR) >= ayar.fazlaUzakCent }
            if (!uzak) continue
            hatalar += KontrolHatasi(HataTuru.FAZLA_NOTA, W[onceki].olcu, W[onceki].olcu, listOf(W[onceki].indeks), 0, kayitBasSn = r.bas, kayitSonSn = r.son)
        }
        hatalar.sortBy { it.kayitBasSn }
        if (tani != null) {
            tani["q"] = W.indices.count { j -> esle[j]?.let { i -> !R[i].midi.isNaN() && abs((R[i].midi - W[j].midi) * 100 - ton0) < 100 } == true }.toDouble() / W.size
            val bolgeR = R.indices.filter { R[it].bas >= bolgeBas && R[it].son <= bolgeSon + 0.2 }
            tani["u"] = if (bolgeR.isEmpty()) 0.0 else bolgeR.count { it !in kullanilanR && R[it].sure >= ayar.fazlaEnAzSn }.toDouble() / bolgeR.size
        }

        if (kalinti != null) {
            val kGri = notalar.count { it.griNeden == GriNeden.ESLIK }
            tani?.put("kalinti_gri", if (notalar.isEmpty()) 0.0 else kGri.toDouble() / notalar.size)
            // M-RU.2 tanısı: kayıt düzeyi bayraktan önce nota düzeyi karar (susar kaydında da puanlama yolu ölçülsün)
            tani?.put("puanlanan_bayrak_oncesi", notalar.count { it.durum != NotaDurumu.DEGERLENDIRILEMEDI }.toDouble())
            tani?.put("yesil_bayrak_oncesi", notalar.count { it.durum == NotaDurumu.DOGRU }.toDouble())
            // tur 5 (§9.1): kalıntı grisi eşiği aşsa da puanlanan nota kalıntı grisinden çoksa (korist açıkça duyuluyor) kayıt
            // bayraklanmaz; yalnız kalıntı baskın notalar gri kalır (susar benzeri kayıtta puanlanan az: bayrak sürer)
            val puanlanan = notalar.count { it.durum != NotaDurumu.DEGERLENDIRILEMEDI }
            val griBayrak = kGri > kalinti.ayar.kayitGriEsik * notalar.size && (!kalinti.ayar.kayitPuanKosulu || kGri >= puanlanan)
            eslikVar = notalar.isNotEmpty() && (griBayrak || tonGecersiz && kalinti.ayar.tonTavanBayrak)
        }
        // K-051: eşlik algılandıysa puan yok; yer ve ton bilgi olarak kalır, notalar gri, hata listesi boş (R-3)
        if (eslikVar) {
            for (k in notalar.indices) notalar[k] = notalar[k].copy(durum = NotaDurumu.DEGERLENDIRILEMEDI, griNeden = GriNeden.ESLIK)
            hatalar.clear()
        }
        val yerSon0 = when (yer) {
            // yer, SW'nin yerel eşleşme aralığı değil bölgenin tamamı (bükmeyle kayda düşen yazılı notalar)
            // ölçü aralığı yalnız kayda tamamı düşen notalardan (kenarda yarım kalan nota aralığı uzatmaz)
            is YerSonucu.Bulundu -> {
                // tur 2: bölütü kaydın sonuna dayanan son nota kesiktir (kayıt notanın içinde bitti): aralığa girmez
                val kesik = ayar.kesikSonSn > 0 && W.isNotEmpty() && esle[W.size - 1]?.let { R[it].son >= L - ayar.kesikSonSn } == true
                val tam0 = W.indices.filter { bukme.kayit(W[it].basSn) >= -0.1 && bukme.kayit(W[it].basSn + W[it].sureSn) <= L + 0.1 && !(kesik && it == W.size - 1) }
                // K-076 yer sınıflaması: referansın çaldığı yazılı aralıkta payı [Ayar.refYerPay]'dan az kalan kenar notası yere girmez
                fun pay(y: YNota): Double {
                    val a = ry!!.yaziliBas; val b = ry.yaziliSon
                    if (y.sureSn <= 1e-9) return if (y.basSn >= a && y.basSn <= b) 1.0 else 0.0
                    return max(0.0, min(y.basSn + y.sureSn, b) - max(y.basSn, a)) / y.sureSn
                }
                val tam = if (ry != null && ayar.refYerKurali == 1) tam0.filter { pay(W[it]) >= ayar.refYerPay - 1e-9 }.ifEmpty { tam0 }.ifEmpty { W.indices.toList() }
                    else tam0.ifEmpty { W.indices.toList() }
                if (sanal) YerSonucu.Bulundu(tam.minOf { W[it].olcu }, tam.maxOf { W[it].olcu }, max(0.0, notalar.firstNotNullOfOrNull { it.kayitBasSn } ?: yer.kayitBasSn))
                else YerSonucu.Bulundu(W[tam.first()].olcu, W[tam.last()].olcu, max(0.0, notalar.firstNotNullOfOrNull { it.kayitBasSn } ?: yer.kayitBasSn))
            }
            else -> yer
        }
        val yerSon = if (kahinYer == null) yerSon0
            else YerSonucu.Bulundu(kahinYer.first, kahinYer.last, (yerSon0 as? YerSonucu.Bulundu)?.kayitBasSn ?: 0.0)
        ilerleme("bitti", 1.0)
        return KontrolSonucu(girdi.eserId, girdi.parti, girdi.kaynak, yerSon, notalar, hatalar,
            ton?.let { GenelTon(it.tam[0], it.tam[1] * 60) }, eslikNedeniyleGuvenilmez = eslikVar)
    }

    /**
     * K-076: ham kayıt ↔ çalınan referans hizası ([ReferansHizalama]) ve referansın notadaki yeri ([ReferansNotaEslemesi]; kayıt
     * referansı içermiyorsa ya da referans notaya oturmazsa null). Yer ve kalıntı temizleme bu tek hizayı kullanır.
     */
    class ReferansOnHizasi(val hizalama: ReferansHizalama.Sonuc, val eslem: ReferansNotaEslemesi?) {
        /** Temizleme hizası (GCC parçaları + nota eşlemesi); kayıt referansı içermiyorsa null. */
        val kalintiHizasi: KalintiTemizleyici.ReferansHizasi? by lazy { if (hizalama.icerir) KalintiTemizleyici.ReferansHizasi.kur(hizalama, eslem) else null }
    }

    /** [KontrolGirdisi.calinanReferans]'ı ham kayda hizalar; referans yoksa, kısa ise ya da [Ayar.referansHizalama] kapalıysa null. */
    fun referansOnHizala(girdi: KontrolGirdisi): ReferansOnHizasi? {
        if (!ayar.referansHizalama) return null
        val ref = girdi.calinanReferans ?: return null
        // ölçüm kâhini (KontrolKahini.hiza): hizalama ve nota eşlemesi verilen hizadan (yer, bölge ve temizleme aynı hizayı kullanır)
        girdi.kahin?.hiza?.takeIf { it.eslem != null && it.parcalar.isNotEmpty() }?.let { k ->
            val p = k.parcalar.map { ReferansHizalama.Parca(it.kayitBas, it.kayitSon, it.referansBas, it.hiz, 1.0) }
            return ReferansOnHizasi(ReferansHizalama.Sonuc(p, k.parcalar.first().hiz, KAHIN_Z), k.eslem)
        }
        val srR = girdi.calinanReferansOrnekleme.takeIf { it > 0 } ?: girdi.ornekleme
        if (ref.size < srR) return null
        val h = ReferansHizalama.hizala(girdi.ses, girdi.ornekleme, ref, srR, ayar.referansAyar)
        val e = if (h.icerir) ReferansNotaEslemesi.kur(ref, srR, girdi.eser, girdi.calinanReferansNotaZamaninda, ayar.refNotaTutusCezasi) else null
        return ReferansOnHizasi(h, e)
    }

    /**
     * Yöntem H ([Ayar.kulaklikHiza]): kayıt ↔ çalınan referans hizası koristin perde izinden ([KulaklikHizalama]) ve referansın
     * notadaki yeri ([ReferansNotaEslemesi]); kabul edilmezse null.
     */
    private fun kulaklikOnHiza(girdi: KontrolGirdisi, c: Cikarim, L: Double, yazili: List<YNota>, tani: MutableMap<String, Double>?): ReferansOnHizasi? {
        val ref = girdi.calinanReferans ?: return null
        val srR = girdi.calinanReferansOrnekleme.takeIf { it > 0 } ?: girdi.ornekleme
        if (ref.size < srR) return null
        val e = ReferansNotaEslemesi.kur(ref, srR, girdi.eser, girdi.calinanReferansNotaZamaninda, ayar.refNotaTutusCezasi) ?: return null
        val h = KulaklikHizalama.hizala(c.kareSn, c.kareMidi, L, ref.size.toDouble() / srR, e, yazili, ayar.kulaklikYukariCeza)
        tani?.apply { put("kh_uyum", h?.uyum ?: -1.0); put("kh_sesli_sn", h?.sesliSn ?: 0.0); put("kh_parca", h?.hizalama?.parcalar?.size?.toDouble() ?: 0.0) }
        return h?.let { ReferansOnHizasi(it.hizalama, e) }
    }

    private class KabaYol(val R: List<RNota>, val ilk: Int, val son: Int)

    /**
     * H4 ([Ayar.kulaklikKaba]): [KulaklikHizalama] parçaları kayıt sırasının tersinden; yazılı aralığının yarıdan çoğu daha
     * sonraki (tutulan) parçalarca kaplanan parça önceki geçiştir, onun kayıt aralığındaki bölütler düşer. Yazılı arama aralığı
     * tutulan parçaların birleşimi ± [KABA_PAY_SN]. Hiza kabul edilmezse ya da az bölüt kalırsa null (eski yol).
     */
    private fun kulaklikKaba(girdi: KontrolGirdisi, c: Cikarim, L: Double, yazili: List<YNota>, R0: List<RNota>, tani: MutableMap<String, Double>?): KabaYol? {
        val on = kulaklikOnHiza(girdi, c, L, yazili, tani) ?: return null
        val e = on.eslem ?: return null
        val tut = ArrayList<Pair<Double, Double>>()
        val kalan = ArrayList<ReferansHizalama.Parca>(); val dusen = ArrayList<ReferansHizalama.Parca>()
        for (p in on.hizalama.parcalar.sortedByDescending { it.kayitBas }) {
            val w0 = e.notaSn(p.ref(p.kayitBas)); val w1 = e.notaSn(p.ref(p.kayitSon))
            val uz = max(1e-6, w1 - w0)
            val ortusen = tut.sumOf { (a, b) -> max(0.0, min(b, w1) - max(a, w0)) }
            if (ortusen > 0.5 * uz) dusen += p else { kalan += p; tut += w0 to w1 }
        }
        if (kalan.isEmpty()) return null
        val R = R0.filter { r ->
            val m = (r.bas + r.son) / 2
            kalan.any { m >= it.kayitBas && m <= it.kayitSon } || dusen.none { m >= it.kayitBas - 0.2 && m <= it.kayitSon + 0.2 }
        }
        if (R.size < 4) return null
        val wmin = tut.minOf { it.first } - KABA_PAY_SN; val wmax = tut.maxOf { it.second } + KABA_PAY_SN
        val ilk = yazili.indexOfFirst { it.basSn >= wmin }; val son = yazili.indexOfLast { it.basSn <= wmax }
        if (ilk < 0 || son - ilk < 3) return null
        tani?.apply { put("h4_dusen", dusen.size.toDouble()); put("h4_kalan", kalan.size.toDouble()) }
        return KabaYol(R, ilk, son)
    }

    /**
     * H5/H6 ([Ayar.kulaklikKroma]): [KulaklikHizalama.hizalaKroma] parçaları kayıt sırasının tersinden; referans zamanı aralığının
     * yarıdan çoğu daha sonraki parçalarca kaplanan parça önceki geçiştir, onun bölütleri düşer. Yazılı arama aralığı H5'te tam,
     * H6'da eşlemeyle (± pay). Hiza kabul edilmezse ya da az bölüt kalırsa null (eski yol).
     */
    private fun kulaklikKromaYol(girdi: KontrolGirdisi, c: Cikarim, L: Double, yazili: List<YNota>, R0: List<RNota>, tani: MutableMap<String, Double>?): KabaYol? {
        val ref = girdi.calinanReferans ?: return null
        val srR = girdi.calinanReferansOrnekleme.takeIf { it > 0 } ?: girdi.ornekleme
        if (ref.size < srR || yazili.isEmpty()) return null
        val x = YenidenOrnekleyici.donustur(ref, srR, ReferansHizalama.FS)
        val kr = Kroma.sesten(x, ReferansHizalama.FS, KulaklikHizalama.ADIM)
        val h = KulaklikHizalama.hizalaKroma(c.kareSn, c.kareMidi, L, kr, ref.size.toDouble() / srR, ayar.kulaklikYukariCeza)
        tani?.apply { put("kh_uyum", h?.uyum ?: -1.0); put("kh_sesli_sn", h?.sesliSn ?: 0.0); put("kh_parca", h?.hizalama?.parcalar?.size?.toDouble() ?: 0.0) }
        if (h == null) return null
        val tut = ArrayList<Pair<Double, Double>>()
        val kalan = ArrayList<ReferansHizalama.Parca>(); val dusen = ArrayList<ReferansHizalama.Parca>()
        for (p in h.hizalama.parcalar.sortedByDescending { it.kayitBas }) {
            val w0 = p.ref(p.kayitBas); val w1 = p.ref(p.kayitSon)
            val uz = max(1e-6, w1 - w0)
            val ortusen = tut.sumOf { (a, b) -> max(0.0, min(b, w1) - max(a, w0)) }
            if (ortusen > 0.5 * uz) dusen += p else { kalan += p; tut += w0 to w1 }
        }
        if (kalan.isEmpty()) return null
        val R = R0.filter { r ->
            val m = (r.bas + r.son) / 2
            kalan.any { m >= it.kayitBas && m <= it.kayitSon } || dusen.none { m >= it.kayitBas - 0.2 && m <= it.kayitSon + 0.2 }
        }
        if (R.size < 4) return null
        tani?.apply { put("h4_dusen", dusen.size.toDouble()); put("h4_kalan", kalan.size.toDouble()) }
        val pay = ayar.kulaklikKromaPay ?: return KabaYol(R, 0, yazili.size - 1)
        val e = ReferansNotaEslemesi.kur(ref, srR, girdi.eser, girdi.calinanReferansNotaZamaninda, ayar.refNotaTutusCezasi) ?: return KabaYol(R, 0, yazili.size - 1)
        val ws = tut.flatMap { (a, b) -> listOf(e.notaSn(a), e.notaSn(b)) }
        val ilk = yazili.indexOfFirst { it.basSn >= ws.min() - pay }; val son = yazili.indexOfLast { it.basSn <= ws.max() + pay }
        if (ilk < 0 || son - ilk < 3) return KabaYol(R, 0, yazili.size - 1)
        return KabaYol(R, ilk, son)
    }

    /** K-076 referans yolu: hizalanmış kayıt bölütleri, bükme (yazılı sn → kayıt sn), ton çapaları ve yer. */
    private class RefYol(
        val R: List<RNota>, val bukme: Bukme, val capalar: List<Pair<Int, Int>>, val yer: YerSonucu.Bulundu,
        /** Referansın kayıtta çaldığı yazılı aralık (sn). */
        val yaziliBas: Double, val yaziliSon: Double,
        /** Tur 4 (§8.3): geçişler birleştirildiyse sanal yazılı liste (geçiş başına kaydırılmış basSn); yoksa null. */
        val yaziliSanal: List<YNota>? = null,
    )

    /**
     * Kayıt → referans parçaları ([ReferansHizalama]) ∘ referans → nota ([ReferansNotaEslemesi]). Geri sarmada aynı yazılı
     * bölüm iki kez söylenir; sözleşme tek geçiş taşıdığı için SON geçiş kazanır (varsayım: korist yeniden söylediği hâlini
     * kontrol ettirmek ister), kalan noktalar kayıt zamanında tekdüze en uzun zincire indirgenir. Kullanılmayan kayıt
     * aralıklarının bölütleri (bırakılan geçiş, duraklatma, referans öncesi) yok sayılır.
     */
    private fun referansYolu(
        girdi: KontrolGirdisi, on: ReferansOnHizasi?, R0: List<RNota>, yazili: List<YNota>, L: Double, tani: MutableMap<String, Double>?,
        /** K-076 3(c): korist bölütü az/yok olsa da (susar) yer hizadan; çapa gerekmez. Yalnız kalıntı temizlendiyse. */
        bolutsuz: Boolean = false,
        /**
         * Tur 4 (§8.3): geri sarmada son geçiş kazanmaz; geçişler (yazılıda geriye gidilen her parça yeni geçiş) sanal bir yazılı
         * zaman çizgisinde ardışık dizilir (geçiş başına kaydırma), yazılı notalar geçiş geçiş açılır: her geçişin notaları
         * kendi kayıt zamanında değerlendirilir. Geri sarma yoksa eski yol, bit bit aynı.
         */
        gecisBirlestir: Boolean = false,
    ): RefYol? {
        val h = on?.hizalama ?: return null
        tani?.apply { put("ref_z", h.enIyiZ); put("ref_parca", h.parcalar.size.toDouble()); put("ref_hiz", h.hiz) }
        if (!h.icerir) return null
        val e = on.eslem ?: return null
        tani?.put("ref_nota_benzerlik", e.benzerlik)
        if (gecisBirlestir) gecisliYol(h, e, R0, yazili, L, bolutsuz)?.let { tani?.put("ref_gecis", it.yaziliSanal?.let { 1.0 } ?: 0.0); return it }
        // örnek noktalar (kayıt sn, yazılı sn); son geçiş kazanır
        val adim = 0.1
        val kapali = ArrayList<Pair<Double, Double>>()
        val noktalar = ArrayList<Pair<Double, Double>>()
        for (p in h.parcalar.sortedByDescending { it.kayitBas }) {
            val bu = ArrayList<Pair<Double, Double>>()
            var t = p.kayitBas
            while (t <= p.kayitSon + 1e-9) { bu += t to e.notaSn(p.ref(t)); t += adim }
            noktalar += bu.filter { (_, w) -> kapali.none { w >= it.first && w <= it.second } }
            if (bu.isNotEmpty()) kapali += bu.minOf { it.second } to bu.maxOf { it.second }
        }
        // yazılıya göre sıralı, kayıtta en uzun artan zincir (sabır sıralaması)
        val s = noktalar.sortedWith(compareBy({ it.second }, { it.first }))
        if (s.size < 4) return null
        val uc = ArrayList<Int>(); val onceki = IntArray(s.size) { -1 }
        for (i in s.indices) {
            var lo = 0; var hi = uc.size
            while (lo < hi) { val m = (lo + hi) / 2; if (s[uc[m]].first < s[i].first) lo = m + 1 else hi = m }
            if (lo > 0) onceki[i] = uc[lo - 1]
            if (lo == uc.size) uc += i else uc[lo] = i
        }
        val zincir = ArrayList<Pair<Double, Double>>()
        var k = uc.last()
        while (k >= 0) { zincir += s[k]; k = onceki[k] }
        zincir.reverse()
        val ws = ArrayList<Double>(); val rs = ArrayList<Double>()
        for ((t, w) in zincir) if (ws.isEmpty() || (w > ws.last() + 1e-4 && t > rs.last() + 1e-4)) { ws += w; rs += t }
        if (ws.size < 2) return null
        // kullanılan kayıt aralıkları (zincirde ardışık noktalar ≤ 0,15 sn)
        val araliklar = ArrayList<DoubleArray>()
        for (t in rs) { val a = araliklar.lastOrNull(); if (a != null && t - a[1] <= 0.15 + 1e-9) a[1] = t else araliklar += doubleArrayOf(t, t) }
        val R = R0.filter { r -> val m = (r.bas + r.son) / 2; araliklar.any { m >= it[0] - 0.2 && m <= it[1] + 0.2 } }
        if (R.size < 4 && !bolutsuz) return null
        val egim = TonKestirimi.ortanca((1 until ws.size).map { (rs[it] - rs[it - 1]) / (ws[it] - ws[it - 1]) }).coerceIn(0.2, 5.0)
        val bukme = Bukme(ws.toDoubleArray(), rs.toDoubleArray(), egim)
        val icerde = yazili.indices.filter { j -> yazili[j].basSn >= ws.first() - 0.05 && yazili[j].basSn <= ws.last() }
        if (icerde.size < 4) return null
        val capalar = icerde.mapNotNull { j ->
            val pk = bukme.kayit(yazili[j].basSn)
            R.indices.minByOrNull { abs(R[it].bas - pk) }?.takeIf { abs(R[it].bas - pk) <= 0.25 }?.let { j to it }
        }
        if (capalar.isEmpty() && !bolutsuz) return null
        tani?.put("ref_yol", 1.0)
        val ilk = yazili[icerde.first()]
        return RefYol(R, bukme, capalar, YerSonucu.Bulundu(ilk.olcu, yazili[icerde.last()].olcu, max(0.0, min(L, bukme.kayit(ilk.basSn)))), ws.first(), ws.last())
    }

    /**
     * Tur 4 (§8.3) geçiş birleştirme: parçalar kayıt sırasıyla; bir parçanın yazılı başı o ana dek çalınan yazılı en büyük
     * zamandan [GERI_SARMA_PAYI_SN]'den fazla gerideyse yeni geçiş. Geçiş k'nin noktaları w + o_k (o_k = o_{k−1} + w_max(k−1) −
     * w_min(k) + [GECIS_ARASI_SN]); yazılı notalar geçiş geçiş kopyalanır (ilk geçiş baştan, son geçiş sona açık). Tek geçişte null
     * (çağıran eski yolu sürdürür).
     */
    private fun gecisliYol(h: ReferansHizalama.Sonuc, e: ReferansNotaEslemesi, R0: List<RNota>, yazili: List<YNota>, L: Double, bolutsuz: Boolean): RefYol? {
        val adim = 0.1
        class Gecis(val noktalar: ArrayList<Pair<Double, Double>> = ArrayList(), var wMin: Double = Double.POSITIVE_INFINITY, var wMax: Double = Double.NEGATIVE_INFINITY)
        val gecisler = ArrayList<Gecis>()
        var enBuyukW = Double.NEGATIVE_INFINITY
        for (p in h.parcalar.sortedBy { it.kayitBas }) {
            val bu = ArrayList<Pair<Double, Double>>()
            var t = p.kayitBas
            while (t <= p.kayitSon + 1e-9) { bu += t to e.notaSn(p.ref(t)); t += adim }
            if (bu.isEmpty()) continue
            val w0 = bu.minOf { it.second }
            if (gecisler.isEmpty() || w0 < enBuyukW - GERI_SARMA_PAYI_SN) gecisler += Gecis()
            val g = gecisler.last()
            g.noktalar += bu; g.wMin = min(g.wMin, w0); g.wMax = max(g.wMax, bu.maxOf { it.second })
            enBuyukW = max(enBuyukW, g.wMax)
        }
        if (gecisler.size < 2) return null
        val ofset = DoubleArray(gecisler.size)
        for (k in 1 until gecisler.size) ofset[k] = ofset[k - 1] + gecisler[k - 1].wMax - gecisler[k].wMin + GECIS_ARASI_SN
        val noktalar = gecisler.flatMapIndexed { k, g -> g.noktalar.map { (t, w) -> t to w + ofset[k] } }
        val sanal = ArrayList<YNota>()
        for ((k, g) in gecisler.withIndex()) {
            val alt = if (k == 0) Double.NEGATIVE_INFINITY else g.wMin - 0.05
            val ust = if (k == gecisler.size - 1) Double.POSITIVE_INFINITY else g.wMax
            for (y in yazili) if (y.basSn >= alt && y.basSn <= ust) sanal += YNota(y.indeks, y.olcu, y.midi, y.basSn + ofset[k], y.sureSn, y.yaziliOlcu)
        }
        val s = noktalar.sortedWith(compareBy({ it.second }, { it.first }))
        if (s.size < 4) return null
        val uc = ArrayList<Int>(); val onceki = IntArray(s.size) { -1 }
        for (i in s.indices) {
            var lo = 0; var hi = uc.size
            while (lo < hi) { val m = (lo + hi) / 2; if (s[uc[m]].first < s[i].first) lo = m + 1 else hi = m }
            if (lo > 0) onceki[i] = uc[lo - 1]
            if (lo == uc.size) uc += i else uc[lo] = i
        }
        val zincir = ArrayList<Pair<Double, Double>>()
        var k = uc.last()
        while (k >= 0) { zincir += s[k]; k = onceki[k] }
        zincir.reverse()
        val ws = ArrayList<Double>(); val rs = ArrayList<Double>()
        for ((t, w) in zincir) if (ws.isEmpty() || (w > ws.last() + 1e-4 && t > rs.last() + 1e-4)) { ws += w; rs += t }
        if (ws.size < 2) return null
        val araliklar = ArrayList<DoubleArray>()
        for (t in rs) { val a = araliklar.lastOrNull(); if (a != null && t - a[1] <= 0.15 + 1e-9) a[1] = t else araliklar += doubleArrayOf(t, t) }
        val R = R0.filter { r -> val m = (r.bas + r.son) / 2; araliklar.any { m >= it[0] - 0.2 && m <= it[1] + 0.2 } }
        if (R.size < 4 && !bolutsuz) return null
        // eğim yalnız geçiş içi ardışık noktalardan (geçiş arası sanal boşluk tempoyu bozmasın)
        val egim = TonKestirimi.ortanca((1 until ws.size).filter { ws[it] - ws[it - 1] < GECIS_ARASI_SN / 2 }
            .map { (rs[it] - rs[it - 1]) / (ws[it] - ws[it - 1]) }.ifEmpty { listOf(1.0) }).coerceIn(0.2, 5.0)
        val bukme = Bukme(ws.toDoubleArray(), rs.toDoubleArray(), egim)
        val icerde = sanal.indices.filter { j -> sanal[j].basSn >= ws.first() - 0.05 && sanal[j].basSn <= ws.last() }
        if (icerde.size < 4) return null
        val capalar = icerde.mapNotNull { j ->
            val pk = bukme.kayit(sanal[j].basSn)
            R.indices.minByOrNull { abs(R[it].bas - pk) }?.takeIf { abs(R[it].bas - pk) <= 0.25 }?.let { j to it }
        }
        if (capalar.isEmpty() && !bolutsuz) return null
        val ilk = sanal[icerde.first()]
        return RefYol(R, bukme, capalar, YerSonucu.Bulundu(icerde.minOf { sanal[it].olcu }, icerde.maxOf { sanal[it].olcu },
            max(0.0, min(L, bukme.kayit(ilk.basSn)))), ws.first(), ws.last(), sanal)
    }

    private fun cekirdekPay(sure: Double) = min(ayar.gecisEnCokSn, sure * ayar.gecisOrani)

    /** [a+pay, b−pay] içindeki sesli karelerin ortanca MIDI'si; < [Ayar.cekirdekEnAzKare] kare → NaN. */
    private fun kareOrtanca(c: Cikarim, a: Double, b: Double, pay: Double, enAz: Int = ayar.cekirdekEnAzKare): Double {
        ayar.algisalPerde?.let { alg ->
            // K-082 A: Söyle ile aynı çekirdek; bölütün tamamından, hedefe bakmadan (MIDI×100)
            val tt = ArrayList<Double>(); val cc = ArrayList<Double>()
            var j = ilkKare(c, a)
            while (j < c.kareSn.size && c.kareSn[j] < b) { val m = c.kareMidi[j]; if (!m.isNaN()) { tt += c.kareSn[j]; cc += m * 100 }; j++ }
            if (tt.size < enAz) return Double.NaN
            val r = com.notauyumu.core.AlgisalPerde.kestir(tt, cc, a, b, alg)
            when (r.durum) {
                com.notauyumu.core.AlgisalPerde.Durum.OLCULDU -> return r.merkez!! / 100
                com.notauyumu.core.AlgisalPerde.Durum.GRI -> return Double.NaN
                com.notauyumu.core.AlgisalPerde.Durum.YETERSIZ -> Unit // eski yol
            }
        }
        val x = ArrayList<Double>()
        val lo = a + pay; val hi = b - pay
        if (hi <= lo) return Double.NaN
        var i = ilkKare(c, lo)
        while (i < c.kareSn.size && c.kareSn[i] < hi) { val m = c.kareMidi[i]; if (!m.isNaN()) x += m; i++ }
        return if (x.size < enAz) Double.NaN else TonKestirimi.ortanca(x)
    }

    private fun sesliOran(c: Cikarim, a: Double, b: Double): Double {
        if (b <= a) return 0.0
        var n = 0; var s = 0
        var i = ilkKare(c, a)
        while (i < c.kareSn.size && c.kareSn[i] < b) { n++; if (!c.kareMidi[i].isNaN()) s++; i++ }
        return if (n == 0) 0.0 else s.toDouble() / n
    }

    private fun ilkKare(c: Cikarim, t: Double): Int {
        var lo = 0; var hi = c.kareSn.size
        while (lo < hi) { val m = (lo + hi) / 2; if (c.kareSn[m] < t) lo = m + 1 else hi = m }
        return lo
    }

    /** Yazılı sn → kayıt sn, çapalar arasında parça parça doğrusal, dışında [tempo] eğimiyle. */
    private class Bukme(val w: DoubleArray, val r: DoubleArray, val tempo: Double) {
        fun kayit(t: Double): Double {
            if (w.isEmpty()) return t * tempo
            if (t <= w[0]) return r[0] + (t - w[0]) * tempo
            if (t >= w[w.size - 1]) return r[r.size - 1] + (t - w[w.size - 1]) * tempo
            var lo = 0; var hi = w.size - 1
            while (hi - lo > 1) { val m = (lo + hi) / 2; if (w[m] <= t) lo = m else hi = m }
            val f = (t - w[lo]) / (w[hi] - w[lo])
            return r[lo] + f * (r[hi] - r[lo])
        }

        companion object {
            /** Çapalar (yazılı sn, kayıt sn): tekdüze olmayanlar ve yerel aykırılar (kayan ortancadan > 0,3 sn) atılır. */
            fun kur(ham: List<Pair<Double, Double>>, tempo0: Double, ek: List<Pair<Double, Double>> = emptyList()): Bukme {
                val s = ham.sortedBy { it.first }
                val tek = ArrayList<Pair<Double, Double>>()
                for (p in s) if (tek.isEmpty() || (p.first > tek.last().first + 1e-6 && p.second > tek.last().second + 1e-3)) tek += p
                val egimler = (1 until tek.size).map { (tek[it].second - tek[it - 1].second) / (tek[it].first - tek[it - 1].first) }
                val tempo = if (egimler.isEmpty()) tempo0 else TonKestirimi.ortanca(egimler).coerceIn(0.2, 5.0)
                val e = tek.map { it.second - tempo * it.first }
                var temiz: List<Pair<Double, Double>> = tek.filterIndexed { k, _ ->
                    val kom = e.subList(max(0, k - 3), min(e.size, k + 4))
                    abs(e[k] - TonKestirimi.ortanca(kom)) <= 0.3
                }.ifEmpty { tek }
                if (ek.isNotEmpty()) {
                    // ek (bitiş) çapaları aykırı süzgecine girmez (uzun notanın bitişi tek başına bir sıçramadır); tekdüzelik korunur
                    val hepsi = (temiz + ek).sortedBy { it.first }
                    val t2 = ArrayList<Pair<Double, Double>>()
                    for (p in hepsi) if (t2.isEmpty() || (p.first > t2.last().first + 1e-6 && p.second > t2.last().second + 1e-3)) t2 += p
                    temiz = t2
                }
                return Bukme(DoubleArray(temiz.size) { temiz[it].first }, DoubleArray(temiz.size) { temiz[it].second }, tempo)
            }
        }
    }

    private fun ortancaTempo(y: List<YNota>, r: List<RNota>): Double {
        val a = TonKestirimi.ortanca(r.map { it.sure }); val b = TonKestirimi.ortanca(y.map { it.sureSn }.filter { it > 0 })
        return if (a > 0 && b > 0) (a / b).coerceIn(0.2, 5.0) else 1.0
    }

    /**
     * Yazılı (bölge) ↔ kayıt notaları tek yönlü hizalama. Eşleşme maliyeti: perde farkı (oktav eşdeğeri biraz pahalı; tavan
     * 2,5) + başlangıç farkı (beklenen sürenin %35'i ölçekli; tavan 3). Atlama: yazılı 2,0 (eksik), kayıt 0,4 + kısa
     * bölütte ucuz (parça, geçiş). Dönüş: yazılı indeks → kayıt indeksi.
     */
    private fun dp(W: List<YNota>, R: List<RNota>, bk: Bukme, ton0: Double): Map<Int, Int> {
        val n = W.size; val m = R.size
        val atlaW = 2.0
        val atlaR0 = DoubleArray(m) { 0.4 + 1.2 * min(1.0, R[it].sure / 0.4) }
        val pb = DoubleArray(n) { bk.kayit(W[it].basSn) }
        val pe = DoubleArray(n) { bk.kayit(W[it].basSn + W[it].sureSn) }
        val olcek = DoubleArray(n) { max(0.12, 0.35 * (pe[it] - pb[it])) }
        fun rMidi(i: Int) = if (R[i].midi.isNaN()) R[i].tamMidi.toDouble() else R[i].midi
        /** j yazılı notası eşlendikten sonra i bölütünü atlamak: j'nin penceresinde ve perdesinde ise (bölünmüş uzun nota) ucuz. */
        fun atlaR(j: Int, i: Int): Double {
            if (j >= 0 && R[i].bas >= pb[j] - 0.1 && R[i].bas <= pe[j] + 0.15 && abs((rMidi(i) - W[j].midi) * 100 - ton0) < 100) return 0.1
            return atlaR0[i]
        }
        fun es(j: Int, i: Int): Double {
            val r = R[i]
            val mm = if (r.midi.isNaN()) r.tamMidi.toDouble() else r.midi
            val d = abs((mm - W[j].midi) * 100 - ton0)
            val pc = min(min(d, abs(d - 1200) + 50.0) / 100.0, 2.5)
            val tc = min(abs(r.bas - pb[j]) / olcek[j], 8.0)
            return pc + tc
        }
        val D = Array(n + 1) { DoubleArray(m + 1) }
        val iz = Array(n + 1) { ByteArray(m + 1) }
        for (i in 1..m) { D[0][i] = D[0][i - 1] + atlaR0[i - 1]; iz[0][i] = 2 }
        for (j in 1..n) { D[j][0] = D[j - 1][0] + atlaW; iz[j][0] = 1 }
        for (j in 1..n) for (i in 1..m) {
            val a = D[j - 1][i - 1] + es(j - 1, i - 1)
            val b = D[j - 1][i] + atlaW
            val c = D[j][i - 1] + atlaR(j - 1, i - 1)
            if (a <= b && a <= c) { D[j][i] = a; iz[j][i] = 0 } else if (b <= c) { D[j][i] = b; iz[j][i] = 1 } else { D[j][i] = c; iz[j][i] = 2 }
        }
        val out = HashMap<Int, Int>()
        var j = n; var i = m
        while (j > 0 || i > 0) {
            when (iz[j][i].toInt()) {
                0 -> { out[j - 1] = i - 1; j--; i-- }
                1 -> j--
                else -> i--
            }
        }
        return out
    }

    companion object {
        const val KISA_SN = 0.15
        /** H4: yer arama aralığının hiza aralığına payı (sn, yazılı zaman; referans → nota eşlemesinin hatası için). */
        const val KABA_PAY_SN = 2.0
        /** Tur 4 (§8.3): yazılıda bu kadar (sn) geri gidilirse yeni geçiş; geçişler sanal çizgide bu kadar aralıkla dizilir. */
        const val GERI_SARMA_PAYI_SN = 1.0
        const val GECIS_ARASI_SN = 4.0
        /** Kâhin hizasında [ReferansHizalama.Sonuc.enIyiZ] yerine yazılan işaret (tanı `ref_z`; ölçüm kâhini). */
        const val KAHIN_Z = -1.0
        /** Geliştirme bayrağı: aynı perdeli bitişik notada ritim ölçme (dev'de kapalı/açık karşılaştırıldı). */
        var AYNI_PERDE_RITIM_YOK = false

        /** Partinin yazılı notaları çalınma sırasına açılmış ([formaGoreAc] zamanları), indeks yazılı sıradır. */
        fun yaziliNotalar(eser: Score, parti: String): List<YNota> {
            // Android ve web partiyi hat kimliğiyle verir (VoiceLine.id); külliyat adla. Ad önce (ölçülen yol değişmez).
            val hat = eser.lines.firstOrNull { it.name == parti } ?: eser.lines.firstOrNull { it.partName == parti }
                ?: eser.lines.firstOrNull { it.id == parti } ?: eser.lines.firstOrNull { !it.accompaniment } ?: return emptyList()
            val acik = eser.formaGoreAc()
            val f = eser.form
            val sira = if (f == null || f.bos) (1..eser.measures.size).toList() else f.ac(eser.measures.size, f.donusteTekrar ?: false)
            val olcudeki = hat.notes.withIndex().groupBy { it.value.measureIndex }
            val out = ArrayList<YNota>()
            for ((k, mi) in sira.withIndex()) {
                val kayma = (acik.measures.getOrNull(k)?.startSec ?: continue) - eser.measures[mi - 1].startSec
                for ((idx, n) in olcudeki[mi].orEmpty()) out += YNota(idx, k + 1, n.midi, n.startSec + kayma, n.durationSec, mi)
            }
            return out.sortedBy { it.basSn }
        }
    }
}
