package com.notauyumu.core.kontrol

import com.notauyumu.core.Score
import com.notauyumu.core.dsp.Fft
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * K-076 madde 3(c): referans üstüne kayıtta KALAN sızıntının temizlenmesi ve nota başına "korist / kalıntı" oranı
 * (ön-kayıt docs/olcumler/v5-sizinti-c-onkayit.md, §1 revizyonu). Girdi ham kayıt ya da (a)/(b) ile ön temizlenmiş kayıt;
 * ikisi aynı yoldan geçer.
 *
 * 1. Doğrusal kalan: STFT alt bantlarında çok gecikmeli (−[Ayar.gecikmeOnce]..[Ayar.gecikmeSonra] kare) karmaşık aktarım
 *    işlevi, kaydın TAMAMI üzerinden en küçük kareler (çevrimdışı, iki geçiş serbest: K-076): `Ŷ(k,t) = Σ_τ A(k,τ)·P(k,t−τ)`,
 *    P hizalanmış çalınan referans. Korist referansla ilintisiz (ayrı perde izi/faz) olduğu için kestirim koristin aynı
 *    partiyi söylemesinden sapmaz. `E = X − Ŷ`.
 * 2. Doğrusal olmayan kalıntı (hoparlör doyması, kodek, uzun yankı): kalıntı gücü ≈ ρ(k)·|Ŷ|². ρ, frekansta ± [Ayar.bantYariYs]
 *    yarım sesteki "güçlü sızıntı" hücrelerinde (|Ŷ|² > [Ayar.gucluKat] × gürültü tabanı) |E|²/|Ŷ|² oranının
 *    [Ayar.quantil] niceliği: korist hücrelerin yalnız bir kısmını kaplar (öbür partiler, piyano, vibrato farkı), düşük nicelik
 *    onu dışarıda bırakır.
 * 3. Çıkış: `E · sqrt(max(taban, 1 − β·ρ|Ŷ|²/|E|²))`, ISTFT. [Ayar.fmax] üstü kutulara dokunulmaz.
 * 4. Nota başına oran: pencere [bas, son], ölçülen perdenin ilk [Ayar.oranHarmonik] harmoniğinin yarım ses kutuları:
 *    korist = max(Σ|E|² − Σβρ|Ŷ|² − Σ gürültü, 0), kalıntı = Σβρ|Ŷ|²; oran (dB) < [Ayar.oranEsikDb] → kalıntı baskın, nota gri
 *    (asla yeşil, K-076 §4). Referansta koristin kendi partisi varken susan koristin ölçülen perdesi hocanınkidir: orada
 *    kalıntı büyük, korist ≈ 0; yanlış söyleyen koristin perdesi başka kutularda: oran yüksek.
 *
 * Saf Kotlin (commonMain), ağ yok (R-1). Bellek (3 dk, 22,05 kHz, 8 kHz üst): kayıt ve referans karmaşık STFT'si ~2 × 45 MB.
 */
object KalintiTemizleyici {

    /** Kayıt saniyesi [kayitBas, kayitSon] ↔ referans saniyesi referansBas + (t − kayitBas)·hiz (saat kayması dahil). */
    data class HizaParcasi(val kayitBas: Double, val kayitSon: Double, val referansBas: Double, val hiz: Double = 1.0)

    /**
     * Çalınan referansın kayda hizası ve notadaki yeri: eser (çalınma sırasına açılmış) saniyesi = [eslem] varsa onun
     * eşlemesi, yoksa referans saniyesi − [basBoslukSn]. Üründe motor [ReferansHizalama] (GCC parçaları) +
     * [ReferansNotaEslemesi]'nden kurar ([kur]); ölçüm kâhini ve sentetik testte bilinen hiza.
     */
    data class ReferansHizasi(
        val parcalar: List<HizaParcasi>, val basBoslukSn: Double = 0.0, val eslem: ReferansNotaEslemesi? = null,
        /** Referansın notadaki yeri biliniyor mu (ürün: [ReferansNotaEslemesi] kuruldu). Değilse [kayitSn] anlamsız; R2 dışlaması yapılmaz. */
        val notaYeriBilinir: Boolean = true,
    ) {
        /** Eser saniyesi → kayıttaki bütün çalınışları (geri sarmada birden çok). */
        fun kayitSn(eserSn: Double): List<Double> {
            val r = eslem?.refSn(eserSn) ?: (eserSn + basBoslukSn)
            return parcalar.mapNotNull { p ->
                val t = p.kayitBas + (r - p.referansBas) / p.hiz
                if (t >= p.kayitBas - 1e-6 && t <= p.kayitSon + 1e-6) t else null
            }
        }

        companion object {
            /**
             * Ürün hizası: [ReferansHizalama]'nın dalga biçimi kanıtlı (GCC) parçaları; kroma yedek parçalar örnek düzeyinde
             * hizalı olmadığından (aktarım işlevi kestirimi ±1 kare ister) temizlemeye girmez. Kanıt yoksa null.
             */
            fun kur(h: ReferansHizalama.Sonuc, eslem: ReferansNotaEslemesi?): ReferansHizasi? {
                val p = h.parcalar.filter { !it.kromaYedek }
                if (p.isEmpty()) return null
                return ReferansHizasi(p.map { HizaParcasi(it.kayitBas, it.kayitSon, it.refBas, it.hiz) }, 0.0, eslem, notaYeriBilinir = eslem != null)
            }
        }
    }

    data class Ayar(
        /** Aktarım işlevi gecikmeleri (kare; 22,05 kHz'de kare 23 ms): negatif taraf kalan hizalama hatası için. */
        val gecikmeOnce: Int = 2,
        val gecikmeSonra: Int = 12,
        /** En küçük karelerde sırt (Gram izinin payı). */
        val sirt: Double = 1e-3,
        /** Kalıntı oranı ρ: güçlü sızıntı hücrelerinde |E|²/|Ŷ|² niceliği. */
        val quantil: Double = 0.25,
        val gucluKat: Double = 30.0,
        val bantYariYs: Double = 2.0,
        /**
         * Revizyon 2 (ön-kayıt §1.R2): ρ kestiriminden koristin YAZILI partisinin harmonik bantları (± [dislaYs] yarım ses,
         * nota penceresi −[dislaOnceSn] / +[dislaSonraSn]: zamanlama payı ve koristin yankı kuyruğu) dışlanır; korist
         * söylerken |E|²'ye giren korist enerjisi ρ'yu şişirmez. Hiza notaya eşlenemiyorsa dışlama yapılamaz (eski kestirim).
         */
        val koristDisla: Boolean = true,
        val dislaYs: Double = 1.0,
        val dislaOnceSn: Double = 0.1,
        val dislaSonraSn: Double = 0.3,
        /** Dışlamadan sonra bantta en az bu kadar güçlü sızıntı hücresi yoksa o kutu en yakın kestirimden doldurulur. */
        val enAzHucre: Int = 20,
        /** Kalıntı fazla kestirim çarpanı ve çıkış kazancı tabanı. */
        val beta: Double = 1.0,
        val taban: Double = 0.1,
        /** Nota gri eşiği: kalıntı oranı (dB) bunun altındaysa nota DEGERLENDIRILEMEDI (ESLIK). Dev'de seçilir. */
        val oranEsikDb: Double = 5.0,
        /** Kayıt düzeyi: kalıntı nedeniyle gri nota oranı bunu aşarsa "eşlik nedeniyle güvenilir değil" (K-076). */
        val kayitGriEsik: Double = 0.10,
        /** İşlenen üst frekans (Hz). */
        val fmax: Double = 8000.0,
        /** Oranın bakıldığı harmonik sayısı. */
        val oranHarmonik: Int = 6,
        /**
         * Tur 3-C (ön-kayıt §7.3): temizlenmiş kayıtta kestirilen genel ton herhangi bir nota zamanında |ton| > bu (cent) ise
         * geçersiz (kalıntı çöpü): ton düzeltmesi yok; [tonTavanBayrak] ise kayıt "güvenilir değil". null kapalı (varsayılan:
         * tur 3 ayrımında seçilmedi, §7.6; aday değeri 100).
         */
        val tonTavanCent: Double? = null,
        val tonTavanBayrak: Boolean = true,
        /**
         * Tur 3 sızıntı sınaması (ön-kayıt §7.1): [Sonuc.disErleGucluDb] bunun altındaysa ve [Sonuc.disRefPay] ≥
         * [sinamaEnAzRefPay] ise kayıtta sızıntı yok sayılır (kulaklık; hiza koristin kendi partisini referans sanmış):
         * motor bayraksız yoldan değerlendirir. null kapalı (varsayılan: dev'de ANA'yı geriletti, YASAKLI Y-65; aday değeri 0,5).
         */
        val sizintiSinamaDb: Double? = null,
        val sinamaEnAzRefPay: Double = 0.05,
        /** Tur 4 (§8.1) sessiz kare penceresi: yazılı notanın kayıttaki çalınışı −önce / +süre+sonra (sn). */
        val sessizOnceSn: Double = 0.2,
        val sessizSonraSn: Double = 0.6,
        /**
         * Tur 4 (§8.1): sızıntı sınaması ([sizintiSinamaDb]) "yok" dese de ham kayıtta K-051 eşlik puanı ≥
         * [SembolikKontrolMotoru.Ayar.eslikEsik] ise (bayraksız yolun kendi algısı duyulur eşlik görüyor) sızıntı VAR sayılır,
         * kalıntı yolu sürer. false → tur 3 kuralı (Y-65).
         */
        val sinamaEslikKosulu: Boolean = false,
        /**
         * Tur 4 (§8.2): [tonTavanCent] yalnız sızıntı kanıtlıyken ([Sonuc.cvAciklamaR] ≥ bu) uygulanır; sızıntısız kayıtta
         * (kulaklık, yanlış hiza) ton sapması kalıntı çöpünden olamaz. Ölçü yoksa (NaN) tavan eskisi gibi uygulanır. null kapalı;
         * aday −0,8 (sızıntısız kayıtta beklenen R = −1; −0,8 ⇔ doğrusal sızıntı gücü kestirim gürültüsünün ~%11'i).
         * [cvOlc] yalnız tanı için ölçer. Bloklar [cvBlokSn]; kutunun iki kümesinden biri referans gücünün < [cvDengeEnAz]'ını taşırsa kutu ölçüye girmez.
         */
        val tonTavanSizintiR: Double? = null,
        /**
         * Tur 4 (§8.3): geri sarmada geçişler birleştirilir (motorun referans yolu; [SembolikKontrolMotoru] sanal yazılı liste).
         * false → son geçiş kazanır (eski).
         */
        val gecisBirlestir: Boolean = false,
        /**
         * Tur 5 (§9.1): kayıt düzeyi "eşlik nedeniyle güvenilir değil" (kalıntı grisi > [kayitGriEsik]) ancak kalıntı grisi nota
         * sayısı bayrak öncesi puanlanan nota sayısından az değilse. false → eski kural (bit bit aynı).
         */
        val kayitPuanKosulu: Boolean = false,
        val cvOlc: Boolean = false,
        val cvBlokSn: Double = 1.0,
        val cvDengeEnAz: Double = 0.25,
        /**
         * Tur 8a (ön-kayıt docs/olcumler/v5-refustu-tur8a-onkayit.md): yeşil kanıtı. Doluyken ρ'nun bu (yüksek) niceliği de
         * kestirilir (aynı histogram, aynı dışlama ve doldurma) ve DOGRU karar ancak ölçülen perdede bu kötümser kalıntıya göre de
         * oran ≥ [oranEsikDb] ise verilir ([Sonuc.yesilKalintiBaskin]); değilse gri (kırmızı kararlar değişmez). null KAPALI
         * (varsayılan; bit bit aynı).
         */
        val yesilQuantil: Double? = null,
    )

    /** Bir yazılı notanın bir çalınışı: kayıt penceresi ve yazılı perdedeki kalıntı oranı (dB). */
    data class NotaOrani(val notaIndeksi: Int, val olcu: Int, val yaziliMidi: Int, val kayitBas: Double, val kayitSon: Double, val yaziliOranDb: Double)

    class Sonuc internal constructor(
        /** Temizlenmiş kayıt (girdiyle aynı uzunluk ve örnekleme). */
        val ses: FloatArray,
        val ayar: Ayar,
        private val kareSn: Double,
        private val nf: Int,
        /** Kare × yarım ses kutusu: Σ|E|², Σρ|Ŷ|² (β'sız), Σ gürültü tabanı. */
        private val e2: FloatArray,
        private val k2: FloatArray,
        private val g2: FloatArray,
        /** Koristin yazılı notalarının kayıttaki çalınışları (hiza ile) ve kalıntı oranları. */
        val notalar: List<NotaOrani>,
        /** Tanı: hiza parçalarının karelerinde Σ|Ŷ|² / Σ|X|² (doğrusal kestirimin açıkladığı güç payı, ≤ fmax). */
        val aciklananPay: Double = Double.NaN,
        /**
         * Tur 3 sızıntı sınaması: hiza parçalarında, koristin yazılı partisinin dışlama hücreleri ([Ayar.koristDisla]) DIŞINDA
         * 10·log10(Σ|X|² / Σ|E|²) (dB; kalanın kayda göre azalması, ERLE). Sızıntı yoksa (kulaklık) doğrusal kestirim orada bir
         * şey açıklamaz (≈ 0 dB ya da eksi); sızıntı varsa öbür partiler / piyano çıkarılır (artı). Dışlama yoksa bütün hücreler.
         */
        val disErleDb: Double = Double.NaN,
        /** Çalınan referans gücünün aynı hücrelerdeki payı (0..1); küçükse (referansta yalnız koristin partisi) sınama yapılamaz. */
        val disRefPay: Double = Double.NaN,
        /** [disErleDb]'nin kutu başına referans gücü üst %20 hücrelerdeki hâli (sızıntının en belirgin olacağı yer). */
        val disErleGucluDb: Double = Double.NaN,
        /** Tanı: düzey dilimi (|Ŷ|²/taban, 5 dB adım, 15 dB'den) başına dışlama dışı güçlü hücrelerde log10(|E|²/|Ŷ|²) çeyrek ve ortanca, hücre sayısı. */
        val duzeyOran: List<DoubleArray> = emptyList(),
        /**
         * Tur 4 tanısı: [disErleGucluDb]'nin STFT kutusu başına hâli (dB; kutuda dışlama dışı güçlü hücre yoksa NaN) ve
         * kutu genişliği [kutuHz]. Toplam oran, koristin gücünün büyük olduğu kutularca (ör. hoparlörün geçirmediği bas)
         * baskılanabilir; kutu başına dağılım sızıntının hangi bantta olduğunu gösterir.
         */
        val disErleKutuDb: DoubleArray = DoubleArray(0),
        val kutuHz: Double = Double.NaN,
        /**
         * Tur 4 (§8.1): koristin yazılı partisinin hiç çalmadığı parça karelerinde ERLE (dB; bütün hücreler ve kutu başına
         * referans gücü üst %20 hücreler), o karelerin toplam süresi (sn) ve en küçük karelerin aşırı uyum payı
         * −10·log10(1 − gecikme sayısı / parça kare sayısı) (sızıntısız kayıtta beklenen ERLE).
         */
        val sessizErleDb: Double = Double.NaN,
        val sessizErleGucluDb: Double = Double.NaN,
        val sessizSn: Double = 0.0,
        val asiriUyumDb: Double = Double.NaN,
        /** Tur 4 tanısı: dışlama dışı hücrelerde 5 sn'lik kayıt blokları başına ERLE (dB; blokta parça yoksa NaN). */
        val disErleBlokDb: DoubleArray = DoubleArray(0),
        /**
         * Tur 4 (§8.1) çapraz doğrulanmış açıklama oranı, dışlama dışı parça hücrelerinde: R = (Σ|X|² − Σ|X − Ŷcv|²) / Σ|Ŷcv|²,
         * Ŷcv karenin kendi kümesi dışından kestirilmiş aktarımla. X = L + K (K korist, L sızıntı, ilintisiz) ve Ŷcv = L_doğrusal + N
         * (N kestirim gürültüsü) için beklenen R = (|L_d|² − |N|²) / (|L_d|² + |N|²): korist düzeyi paydan düşer; sızıntı yoksa ≈ −1,
         * doğrusal sızıntı kestirim gürültüsünden güçlüyse > 0. Kısa / dar bantlı uyarımlı kayıtta kestirim gürültüsü büyür, R −1'e
         * yaklaşır (yüksek korist düzeyinde sızıntıyı "yok" sayabilir): yalnız muhafazakâr yönde kullanılır (§8.2).
         */
        val cvAciklamaR: Double = Double.NaN,
        /** Tur 8a: [Ayar.yesilQuantil] doluyken kare × kutu Σρ_y|Ŷ|² (β'sız); yoksa null. */
        private val k2y: FloatArray? = null,
        /** Tur 8a tanısı ([Ayar.yesilQuantil] doluyken): kare × kutu Σ|Ŷ|²; STFT kutusu başına ρ ve ρ_y, doldurulmuş mu, hücre sayısı. */
        internal val y2b: FloatArray? = null,
        internal val rhoTani: Array<DoubleArray>? = null,
        internal val kutuHzTani: Double = Double.NaN,
    ) {
        /**
         * Kayıt penceresi [bas, son] içinde, [midi] perdesinin ilk [Ayar.oranHarmonik] harmoniğinde korist / kalıntı (dB).
         * Kalıntı yoksa +60 (korist varsa) ya da 0; perde bilinmiyorsa 0.
         */
        fun oranDb(bas: Double, son: Double, midi: Double): Double {
            if (midi.isNaN()) return 0.0
            val f0 = max(0, (bas / kareSn).roundToInt()); val f1 = min(nf - 1, (son / kareSn).roundToInt())
            if (f1 < f0) return 0.0
            val kutular = (1..ayar.oranHarmonik).mapNotNull { h ->
                ((midi + 12 * ln(h.toDouble()) / ln(2.0)).roundToInt() - ALT).takeIf { it in 0 until NB }
            }.distinct()
            var e = 0.0; var k = 0.0; var g = 0.0
            for (f in f0..f1) for (b in kutular) { val i = f * NB + b; e += e2[i]; k += k2[i]; g += g2[i] }
            k *= ayar.beta
            val kor = max(e - k - g, 0.0)
            if (k <= 1e-30) return if (kor > 0) 60.0 else 0.0
            return (10 * log10((kor + 1e-6 * k) / k)).coerceIn(-60.0, 60.0)
        }

        /** Tur 3 (§7.1): doğrusal kestirim koristin partisi dışında bir şey açıklamıyor → sızıntı yok; kalıntı yolu uygulanmaz. */
        val sizintiYok: Boolean get() {
            val e = ayar.sizintiSinamaDb ?: return false
            return !disErleGucluDb.isNaN() && !disRefPay.isNaN() && disRefPay >= ayar.sinamaEnAzRefPay && disErleGucluDb < e
        }

        /** Tanı: [oranDb] bileşenleri (Σ|E|², Σβρ|Ŷ|², Σ gürültü tabanı). */
        internal fun bilesenler(bas: Double, son: Double, midi: Double): DoubleArray {
            val f0 = max(0, (bas / kareSn).roundToInt()); val f1 = min(nf - 1, (son / kareSn).roundToInt())
            val kutular = (1..ayar.oranHarmonik).mapNotNull { h -> ((midi + 12 * ln(h.toDouble()) / ln(2.0)).roundToInt() - ALT).takeIf { it in 0 until NB } }.distinct()
            var e = 0.0; var k = 0.0; var g = 0.0
            if (f1 >= f0) for (f in f0..f1) for (b in kutular) { val i = f * NB + b; e += e2[i]; k += k2[i]; g += g2[i] }
            return doubleArrayOf(e, k * ayar.beta, g)
        }

        fun kalintiBaskin(bas: Double, son: Double, midi: Double): Boolean = oranDb(bas, son, midi) < ayar.oranEsikDb

        /** Tur 8a: [oranDb], kalıntı ρ yerine kötümser ρ_y ([Ayar.yesilQuantil]) ile; kapalıysa [oranDb]. */
        fun yesilOranDb(bas: Double, son: Double, midi: Double): Double {
            val ky = k2y ?: return oranDb(bas, son, midi)
            if (midi.isNaN()) return 0.0
            val f0 = max(0, (bas / kareSn).roundToInt()); val f1 = min(nf - 1, (son / kareSn).roundToInt())
            if (f1 < f0) return 0.0
            val kutular = (1..ayar.oranHarmonik).mapNotNull { h ->
                ((midi + 12 * ln(h.toDouble()) / ln(2.0)).roundToInt() - ALT).takeIf { it in 0 until NB }
            }.distinct()
            var e = 0.0; var k = 0.0; var g = 0.0
            for (f in f0..f1) for (b in kutular) { val i = f * NB + b; e += e2[i]; k += ky[i]; g += g2[i] }
            k *= ayar.beta
            val kor = max(e - k - g, 0.0)
            if (k <= 1e-30) return if (kor > 0) 60.0 else 0.0
            return (10 * log10((kor + 1e-6 * k) / k)).coerceIn(-60.0, 60.0)
        }

        /** Tur 8a: yeşil için kanıt yetersiz (kötümser kalıntıya göre oran eşik altında). [Ayar.yesilQuantil] null ise hep false. */
        fun yesilKalintiBaskin(bas: Double, son: Double, midi: Double): Boolean =
            k2y != null && ayar.yesilQuantil != null && yesilOranDb(bas, son, midi) < ayar.oranEsikDb

        /** Tanı: pencerede Σ|Ŷ|² (yarım ses kutuları, [oranDb] ile aynı hücreler); [Ayar.yesilQuantil] kapalıysa NaN. */
        internal fun sizintiGucu(bas: Double, son: Double, midi: Double): Double {
            val y = y2b ?: return Double.NaN
            val f0 = max(0, (bas / kareSn).roundToInt()); val f1 = min(nf - 1, (son / kareSn).roundToInt())
            val kutular = (1..ayar.oranHarmonik).mapNotNull { h -> ((midi + 12 * ln(h.toDouble()) / ln(2.0)).roundToInt() - ALT).takeIf { it in 0 until NB } }.distinct()
            var t = 0.0
            if (f1 >= f0) for (f in f0..f1) for (b in kutular) t += y[f * NB + b]
            return t
        }

        /** Aynı hücrelerde Σ|E|² (tanı/test: pencerede hangi perdenin baskın olduğu). */
        fun enerji(bas: Double, son: Double, midi: Double): Double {
            val f0 = max(0, (bas / kareSn).roundToInt()); val f1 = min(nf - 1, (son / kareSn).roundToInt())
            var e = 0.0
            for (h in 1..ayar.oranHarmonik) {
                val b = (midi + 12 * ln(h.toDouble()) / ln(2.0)).roundToInt() - ALT
                if (b in 0 until NB) for (f in f0..f1) e += e2[f * NB + b]
            }
            return e
        }

        /** Aynı temizleme, başka karar ayarı (yalnız [Ayar.oranEsikDb], [Ayar.kayitGriEsik], oranın β'sı; ölçüm ızgarası için). */
        fun kararAyari(a: Ayar): Sonuc = Sonuc(ses, a, kareSn, nf, e2, k2, g2, notalar, aciklananPay, disErleDb, disRefPay, disErleGucluDb, duzeyOran, disErleKutuDb, kutuHz, sessizErleDb, sessizErleGucluDb, sessizSn, asiriUyumDb, disErleBlokDb, cvAciklamaR, k2y, y2b, rhoTani, kutuHzTani)
    }

    /** Oran kutuları: yarım ses, MIDI [ALT, ALT + NB). */
    private const val ALT = 24
    private const val NB = 96
    /** ρ histogramı: log10 oranı 0,05 adımla [−8, 4). */
    private const val H_ALT = -8.0
    private const val H_ADIM = 0.05
    private const val H_N = 240

    /**
     * [kayit] (ham ya da ön temizlenmiş) ve [referans] (çalınan dosya; [referansSr] farklıysa doğrusal yeniden örneklenir),
     * [hiza] ile. [eser]/[parti]: koristin partisi (nota başına oran listesi).
     */
    fun temizle(
        kayit: FloatArray, sr: Int, referans: FloatArray, referansSr: Int, hiza: ReferansHizasi,
        eser: Score, parti: String, ayar: Ayar = Ayar(), ilerleme: ((Double) -> Unit)? = null,
    ): Sonuc {
        val n = Fft.kuvvet2(max(512, (sr * 0.09).roundToInt()))
        val hop = n / 4
        val df = sr.toDouble() / n
        val kmax = min(n / 2 + 1, (ayar.fmax / df).toInt() + 1)
        val N = kayit.size
        val nf = N / hop + 1
        val fft = Fft(n)
        val pen = DoubleArray(n) { 0.5 - 0.5 * cos(2 * PI * it / n) }
        val re = DoubleArray(n); val im = DoubleArray(n)
        fun kareAl(x: FloatArray, f: Int) {
            val o = f * hop - n / 2
            for (i in 0 until n) { val j = o + i; re[i] = if (j in x.indices) x[j] * pen[i] else 0.0; im[i] = 0.0 }
            fft.transform(re, im)
        }
        /** Kutu başına karmaşık dizi: [k][2t] gerçek, [k][2t+1] sanal. */
        fun stft(x: FloatArray): Array<FloatArray> {
            val s = Array(kmax) { FloatArray(2 * nf) }
            for (f in 0 until nf) { kareAl(x, f); for (k in 0 until kmax) { s[k][2 * f] = re[k].toFloat(); s[k][2 * f + 1] = im[k].toFloat() } }
            return s
        }
        // ---- çalınan sinyal kayıt zaman çizgisinde (hiza; parça dışı sessiz)
        val calan = FloatArray(N)
        for (p in hiza.parcalar) {
            val i0 = max(0, (p.kayitBas * sr).roundToInt()); val i1 = min(N, (p.kayitSon * sr).roundToInt())
            for (i in i0 until i1) {
                val rs = (p.referansBas + (i.toDouble() / sr - p.kayitBas) * p.hiz) * referansSr
                val j = floor(rs).toInt(); val a = rs - j
                if (j < 0 || j + 1 >= referans.size) continue
                calan[i] = ((1 - a) * referans[j] + a * referans[j + 1]).toFloat()
            }
        }
        val X = stft(kayit)
        val Pm = stft(calan)
        ilerleme?.invoke(0.15)

        val midiK = DoubleArray(kmax) { k -> if (k == 0) -100.0 else 69 + 12 * ln(k * df / 440.0) / ln(2.0) }
        val kareSn = hop.toDouble() / sr
        val yazili = SembolikKontrolMotoru.yaziliNotalar(eser, parti)
        // R2: koristin yazılı partisinin harmonik hücreleri (kare × kutu) ρ kestiriminden dışlanır
        val disla: BooleanArray? = if (!ayar.koristDisla || !hiza.notaYeriBilinir) null else BooleanArray(kmax * nf).also { m ->
            val hiz0 = hiza.parcalar.firstOrNull()?.hiz ?: 1.0
            for (y in yazili) for (t in hiza.kayitSn(y.basSn)) {
                val f0 = max(0, floor((t - ayar.dislaOnceSn) / kareSn).toInt())
                val f1 = min(nf - 1, ((t + y.sureSn / hiz0 + ayar.dislaSonraSn) / kareSn).toInt() + 1)
                if (f1 < f0) continue
                var h = 1
                while (true) {
                    val mh = y.midi + 12 * ln(h.toDouble()) / ln(2.0)
                    val fh = 440.0 * 2.0.pow((mh - 69) / 12.0)
                    if (fh > ayar.fmax) break
                    val k0 = max(1, floor(440.0 * 2.0.pow((mh - ayar.dislaYs - 69) / 12.0) / df).toInt())
                    val k1 = min(kmax - 1, (440.0 * 2.0.pow((mh + ayar.dislaYs - 69) / 12.0) / df).toInt() + 1)
                    for (k in k0..k1) if (abs(midiK[k] - mh) <= ayar.dislaYs) for (f in f0..f1) m[k * nf + f] = true
                    h++
                }
            }
        }
        // ---- 1. kutu başına çok gecikmeli karmaşık en küçük kareler; X ← E, y2 = |Ŷ|²
        val tOnce = ayar.gecikmeOnce; val nt = tOnce + ayar.gecikmeSonra + 1
        val y2 = Array(kmax) { FloatArray(nf) }
        val parcaKare = BooleanArray(nf).also { m ->
            for (p in hiza.parcalar) for (f in max(0, (p.kayitBas / (hop.toDouble() / sr)).roundToInt())..min(nf - 1, (p.kayitSon / (hop.toDouble() / sr)).roundToInt())) m[f] = true
        }
        var topY = 0.0; var topX = 0.0
        // tur 3 (sızıntı sınaması): koristin yazılı partisi DIŞINDAKİ hücrelerde kayıt / kalan gücü (ERLE) ve referansın oradaki payı
        var dX = 0.0; var dE = 0.0; var dP = 0.0; var tP = 0.0
        var gX = 0.0; var gE = 0.0
        val kgX = DoubleArray(kmax); val kgE = DoubleArray(kmax)
        // tur 4 (§8.1): koristin yazılı partisinin HİÇBİR notasının çalmadığı parça kareleri (giriş öncesi, aralar, sonrası);
        // pencere −[Ayar.sessizOnceSn] / +[Ayar.sessizSonraSn] (zamanlama payı + yankı kuyruğu). Orada korist yok: ERLE korist
        // düzeyinden bağımsız sızıntı kanıtı.
        val sessizKare: BooleanArray? = if (!hiza.notaYeriBilinir) null else BooleanArray(nf) { parcaKare[it] }.also { m ->
            val hiz0 = hiza.parcalar.firstOrNull()?.hiz ?: 1.0
            for (y in yazili) for (t in hiza.kayitSn(y.basSn)) {
                val f0 = max(0, floor((t - ayar.sessizOnceSn) / kareSn).toInt())
                val f1 = min(nf - 1, ((t + y.sureSn / hiz0 + ayar.sessizSonraSn) / kareSn).toInt() + 1)
                for (f in f0..f1) m[f] = false
            }
        }
        val nSessiz = sessizKare?.count { it } ?: 0
        val nParca = parcaKare.count { it }
        var sX = 0.0; var sE = 0.0; var sgX = 0.0; var sgE = 0.0
        val blokKare = max(1, (5.0 / kareSn).roundToInt())
        val bX = DoubleArray(nf / blokKare + 1); val bE = DoubleArray(nf / blokKare + 1)
        val ppTam = FloatArray(nf)
        val gr = DoubleArray(nt * nt); val gi = DoubleArray(nt * nt); val br = DoubleArray(nt); val bi = DoubleArray(nt)
        val ar = DoubleArray(nt); val ai = DoubleArray(nt)
        // tur 4 (§8.1) çapraz doğrulama: kareler [Ayar.cvBlokSn]'lik bloklarla iki kümeye (tek/çift); her kümenin aktarımı öbüründen
        // kestirilir. Tam kestirim (çıkış) eskisiyle aynı toplamlardan; çift küme kısmi toplamları ayrıca, tek = tam − çift.
        val cv = ayar.cvOlc || ayar.tonTavanSizintiR != null
        val cift = BooleanArray(nf) { ((it * kareSn) / ayar.cvBlokSn).toInt() % 2 == 0 }
        val gr0 = DoubleArray(nt * nt); val gi0 = DoubleArray(nt * nt); val br0 = DoubleArray(nt); val bi0 = DoubleArray(nt)
        val gr1 = DoubleArray(nt * nt); val gi1 = DoubleArray(nt * nt); val br1 = DoubleArray(nt); val bi1 = DoubleArray(nt)
        val ar0 = DoubleArray(nt); val ai0 = DoubleArray(nt); val ar1 = DoubleArray(nt); val ai1 = DoubleArray(nt)
        var cvX = 0.0; var cvE = 0.0; var cvY = 0.0
        for (k in 0 until kmax) {
            val p = Pm[k]; val x = X[k]
            gr.fill(0.0); gi.fill(0.0); br.fill(0.0); bi.fill(0.0)
            if (cv) { gr0.fill(0.0); gi0.fill(0.0); br0.fill(0.0); bi0.fill(0.0) }
            // Gram: G[a][b] = Σ_t conj(P(t−τa))·P(t−τb); b[a] = Σ_t conj(P(t−τa))·X(t)
            for (a in 0 until nt) {
                val ta = a - tOnce
                for (b in a until nt) {
                    val tb = b - tOnce
                    var sr0 = 0.0; var si0 = 0.0; var cr0 = 0.0; var ci0 = 0.0
                    val lo = max(0, max(ta, tb)); val hi = min(nf, min(nf + ta, nf + tb))
                    for (t in lo until hi) {
                        val ia = 2 * (t - ta); val ib = 2 * (t - tb)
                        val pr = p[ia].toDouble(); val pi = -p[ia + 1].toDouble(); val qr = p[ib].toDouble(); val qi = p[ib + 1].toDouble()
                        sr0 += pr * qr - pi * qi; si0 += pr * qi + pi * qr
                        if (cv && cift[t]) { cr0 += pr * qr - pi * qi; ci0 += pr * qi + pi * qr }
                    }
                    gr[a * nt + b] = sr0; gi[a * nt + b] = si0; gr[b * nt + a] = sr0; gi[b * nt + a] = -si0
                    if (cv) {
                        gr0[a * nt + b] = cr0; gi0[a * nt + b] = ci0; gr0[b * nt + a] = cr0; gi0[b * nt + a] = -ci0
                        gr1[a * nt + b] = sr0 - cr0; gi1[a * nt + b] = si0 - ci0; gr1[b * nt + a] = sr0 - cr0; gi1[b * nt + a] = -(si0 - ci0)
                    }
                }
                var sr0 = 0.0; var si0 = 0.0; var cr0 = 0.0; var ci0 = 0.0
                for (t in max(0, ta) until min(nf, nf + ta)) {
                    val ia = 2 * (t - ta)
                    val pr = p[ia].toDouble(); val pi = -p[ia + 1].toDouble(); val xr = x[2 * t].toDouble(); val xi = x[2 * t + 1].toDouble()
                    sr0 += pr * xr - pi * xi; si0 += pr * xi + pi * xr
                    if (cv && cift[t]) { cr0 += pr * xr - pi * xi; ci0 += pr * xi + pi * xr }
                }
                br[a] = sr0; bi[a] = si0
                if (cv) { br0[a] = cr0; bi0[a] = ci0; br1[a] = sr0 - cr0; bi1[a] = si0 - ci0 }
            }
            var iz = 0.0; for (a in 0 until nt) iz += gr[a * nt + a]
            if (iz <= 1e-24) continue
            val s = ayar.sirt * iz / nt
            for (a in 0 until nt) gr[a * nt + a] += s
            karmasikCoz(gr, gi, br, bi, nt, ar, ai)
            // çapraz doğrulama aktarımları: çift kümeden (ar0) ve tek kümeden (ar1); kümede referans gücü yoksa sıfır
            var cvTamam = false
            if (cv) {
                var iz0 = 0.0; var iz1 = 0.0; for (a in 0 until nt) { iz0 += gr0[a * nt + a]; iz1 += gr1[a * nt + a] }
                // kutu dar bantlı: uyarım birkaç notada toplanabilir; iki küme de referans gücünün ≥ [Ayar.cvDengeEnAz] payını
                // taşımıyorsa (bir küme uyarımsız: aktarım gürültüden) kutu ölçüye girmez
                if (iz0 > 1e-24 && iz1 > 1e-24 && min(iz0, iz1) >= ayar.cvDengeEnAz * (iz0 + iz1)) {
                    for (a in 0 until nt) { gr0[a * nt + a] += ayar.sirt * iz0 / nt; gr1[a * nt + a] += ayar.sirt * iz1 / nt }
                    karmasikCoz(gr0, gi0, br0, bi0, nt, ar0, ai0); karmasikCoz(gr1, gi1, br1, bi1, nt, ar1, ai1)
                    cvTamam = true
                }
            }

            val yk = y2[k]
            // güçlü referans hücreleri: bu kutuda, parça kareleri ve dışlama dışı |P|² dağılımının üst %20'si
            var nPP = 0
            for (t in 0 until nf) if (parcaKare[t] && (disla == null || !disla[k * nf + t])) { ppTam[nPP++] = p[2 * t] * p[2 * t] + p[2 * t + 1] * p[2 * t + 1] }
            val ppEsik = if (nPP == 0) Double.POSITIVE_INFINITY else { val c = ppTam.copyOf(nPP); c.sort(); max(1e-20, c[((nPP - 1) * 0.8).roundToInt()].toDouble()) }
            var nPS = 0
            if (sessizKare != null) for (t in 0 until nf) if (sessizKare[t]) { ppTam[nPS++] = p[2 * t] * p[2 * t] + p[2 * t + 1] * p[2 * t + 1] }
            val ppEsikS = if (nPS == 0) Double.POSITIVE_INFINITY else { val c = ppTam.copyOf(nPS); c.sort(); max(1e-20, c[((nPS - 1) * 0.8).roundToInt()].toDouble()) }
            for (t in 0 until nf) {
                var yr = 0.0; var yi = 0.0
                for (a in 0 until nt) {
                    val u = t - (a - tOnce); if (u < 0 || u >= nf) continue
                    val pr = p[2 * u].toDouble(); val pi = p[2 * u + 1].toDouble()
                    yr += ar[a] * pr - ai[a] * pi; yi += ar[a] * pi + ai[a] * pr
                }
                if (parcaKare[t]) {
                    val xx = x[2 * t].toDouble() * x[2 * t] + x[2 * t + 1].toDouble() * x[2 * t + 1]
                    val pp = p[2 * t].toDouble() * p[2 * t] + p[2 * t + 1].toDouble() * p[2 * t + 1]
                    if (cvTamam && (disla == null || !disla[k * nf + t])) {
                        // bu karenin kümesi DIŞINDAN kestirilmiş aktarımla öngörü
                        val cr = if (cift[t]) ar1 else ar0; val ci = if (cift[t]) ai1 else ai0
                        var vr = 0.0; var vi = 0.0
                        for (a in 0 until nt) {
                            val u = t - (a - tOnce); if (u < 0 || u >= nf) continue
                            val pr = p[2 * u].toDouble(); val pi = p[2 * u + 1].toDouble()
                            vr += cr[a] * pr - ci[a] * pi; vi += cr[a] * pi + ci[a] * pr
                        }
                        val er = x[2 * t] - vr; val ei = x[2 * t + 1] - vi
                        cvX += xx; cvE += er * er + ei * ei; cvY += vr * vr + vi * vi
                    }
                    topY += yr * yr + yi * yi; topX += xx; tP += pp
                    if (disla == null || !disla[k * nf + t]) {
                        val er = x[2 * t] - yr; val ei = x[2 * t + 1] - yi
                        dX += xx; dE += er * er + ei * ei; dP += pp
                        bX[t / blokKare] += xx; bE[t / blokKare] += er * er + ei * ei
                        if (pp >= ppEsik) { gX += xx; gE += er * er + ei * ei; kgX[k] += xx; kgE[k] += er * er + ei * ei }
                    }
                    if (sessizKare != null && sessizKare[t]) {
                        val er = x[2 * t] - yr; val ei = x[2 * t + 1] - yi
                        sX += xx; sE += er * er + ei * ei
                        if (pp >= ppEsikS) { sgX += xx; sgE += er * er + ei * ei }
                    }
                }
                x[2 * t] = (x[2 * t] - yr).toFloat(); x[2 * t + 1] = (x[2 * t + 1] - yi).toFloat()
                yk[t] = (yr * yr + yi * yi).toFloat()
            }
            Pm[k] = FloatArray(0)
            if (k % 64 == 0) ilerleme?.invoke(0.15 + 0.6 * k / kmax)
        }

        // ---- 2. gürültü tabanı ve ρ(k)
        val e2 = Array(kmax) { k -> FloatArray(nf) { t -> val a = X[k][2 * t]; val b = X[k][2 * t + 1]; a * a + b * b } }
        val gur = DoubleArray(kmax) { k -> nicelik(e2[k].copyOf(), 0.10) }
        val hist = Array(kmax) { IntArray(H_N) }
        for (k in 0 until kmax) {
            val esik = ayar.gucluKat * max(gur[k], 1e-30)
            for (t in 0 until nf) {
                val y = y2[k][t].toDouble(); if (y <= esik) continue
                if (disla != null && disla[k * nf + t]) continue
                val h = ((log10(max(e2[k][t].toDouble(), 1e-30) / y) - H_ALT) / H_ADIM).toInt().coerceIn(0, H_N - 1)
                hist[k][h]++
            }
        }
        val dHist = Array(8) { IntArray(H_N) }
        for (k in 1 until kmax) {
            val gk = max(gur[k], 1e-30)
            for (t in 0 until nf) {
                val y = y2[k][t].toDouble(); if (y <= ayar.gucluKat * gk) continue
                if (disla != null && disla[k * nf + t]) continue
                val j = ((10 * log10(y / gk) - 15.0) / 5.0).toInt().coerceIn(0, 7)
                dHist[j][((log10(max(e2[k][t].toDouble(), 1e-30) / y) - H_ALT) / H_ADIM).toInt().coerceIn(0, H_N - 1)]++
            }
        }
        val duzeyOran = dHist.map { h ->
            val say = h.sum()
            fun q(x: Double): Double { if (say == 0) return Double.NaN; var c = 0; var i = 0; while (i < H_N - 1 && c + h[i] < x * say) { c += h[i]; i++ }; return H_ALT + (i + 0.5) * H_ADIM }
            doubleArrayOf(q(0.25), q(0.5), say.toDouble())
        }
        val rho = DoubleArray(kmax) { Double.NaN }
        // tur 8a: kötümser nicelik (yalnız [Ayar.yesilQuantil] doluyken)
        val rhoY: DoubleArray? = ayar.yesilQuantil?.let { DoubleArray(kmax) { Double.NaN } }
        val hucre = IntArray(kmax)
        val top = IntArray(H_N)
        for (k in 1 until kmax) {
            top.fill(0)
            var say = 0
            for (j in 1 until kmax) if (abs(midiK[j] - midiK[k]) <= ayar.bantYariYs) { val h = hist[j]; for (i in 0 until H_N) { top[i] += h[i]; say += h[i] } }
            hucre[k] = say
            if (say < ayar.enAzHucre) continue
            val hedef = ayar.quantil * say
            var c = 0; var i = 0
            while (i < H_N - 1 && c + top[i] < hedef) { c += top[i]; i++ }
            rho[k] = 10.0.pow(H_ALT + (i + 0.5) * H_ADIM)
            if (rhoY != null) {
                val hy = ayar.yesilQuantil!! * say
                var cy = 0; var iy = 0
                while (iy < H_N - 1 && cy + top[iy] < hy) { cy += top[iy]; iy++ }
                rhoY[k] = 10.0.pow(H_ALT + (iy + 0.5) * H_ADIM)
            }
        }
        // boşlukları en yakın kestirimle doldur; hiç yoksa 1 (temkinli: kalıntı = sızıntının kendisi)
        val dolu = rho.indices.filter { !rho[it].isNaN() }
        val doldurulan = BooleanArray(kmax) { rho[it].isNaN() }
        for (k in 0 until kmax) if (rho[k].isNaN()) rho[k] = if (dolu.isEmpty()) 1.0 else rho[dolu.minBy { abs(it - k) }]
        if (rhoY != null) for (k in 0 until kmax) if (rhoY[k].isNaN()) rhoY[k] = if (dolu.isEmpty()) 1.0 else rhoY[dolu.minBy { abs(it - k) }]
        ilerleme?.invoke(0.8)

        // ---- 3. çıkış ve oran kutuları
        val kutuMidi = IntArray(kmax) { k -> if (k == 0) -1 else (midiK[k].roundToInt() - ALT).takeIf { it in 0 until NB } ?: -1 }
        val oe = FloatArray(nf * NB); val ok = FloatArray(nf * NB); val og = FloatArray(nf * NB)
        val oky = rhoY?.let { FloatArray(nf * NB) }; val oy = rhoY?.let { FloatArray(nf * NB) }
        val cikis = DoubleArray(N + 2 * n); val ws = DoubleArray(N + 2 * n)
        val mr = DoubleArray(n); val mi = DoubleArray(n)
        for (f in 0 until nf) {
            kareAl(kayit, f)
            for (k in 0..n / 2) {
                if (k < kmax) {
                    val e = e2[k][f].toDouble(); val kal = rho[k] * y2[k][f]
                    val g = if (e > 1e-30) max(ayar.taban, 1 - ayar.beta * kal / e) else ayar.taban
                    val sg = sqrt(g)
                    mr[k] = X[k][2 * f] * sg; mi[k] = X[k][2 * f + 1] * sg
                    val b = kutuMidi[k]
                    if (b >= 0) { val i = f * NB + b; oe[i] += e.toFloat(); ok[i] += kal.toFloat(); og[i] += gur[k].toFloat() }
                    if (b >= 0 && oky != null) { val i = f * NB + b; oky[i] += (rhoY!![k] * y2[k][f]).toFloat(); oy!![i] += y2[k][f] }
                } else { mr[k] = re[k]; mi[k] = im[k] }
                if (k in 1 until n / 2) { mr[n - k] = mr[k]; mi[n - k] = -mi[k] }
            }
            fft.transform(mr, mi, ters = true)
            val bas = f * hop
            for (i in 0 until n) { val j = bas + i; cikis[j] += mr[i] * pen[i]; ws[j] += pen[i] * pen[i] }
        }
        val ses = FloatArray(N) { i -> val j = i + n / 2; if (ws[j] > 1e-8) (cikis[j] / ws[j]).toFloat() else 0f }
        val tmp = Sonuc(ses, ayar, kareSn, nf, oe, ok, og, emptyList())
        val oranlar = ArrayList<NotaOrani>()
        if (hiza.notaYeriBilinir) for (y in yazili) for (t in hiza.kayitSn(y.basSn)) {
            val s = t + y.sureSn / (hiza.parcalar.firstOrNull()?.hiz ?: 1.0)
            oranlar += NotaOrani(y.indeks, y.olcu, y.midi, t, s, tmp.oranDb(t, s, y.midi.toDouble()))
        }
        ilerleme?.invoke(1.0)
        return Sonuc(ses, ayar, kareSn, nf, oe, ok, og, oranlar.sortedBy { it.kayitBas }, if (topX > 0) topY / topX else Double.NaN,
            if (dX > 0 && dE > 0) 10 * log10(dX / dE) else Double.NaN, if (tP > 0) dP / tP else Double.NaN,
            if (gX > 0 && gE > 0) 10 * log10(gX / gE) else Double.NaN, duzeyOran,
            DoubleArray(kmax) { k -> if (kgX[k] > 0 && kgE[k] > 0) 10 * log10(kgX[k] / kgE[k]) else Double.NaN }, df,
            if (sX > 0 && sE > 0) 10 * log10(sX / sE) else Double.NaN, if (sgX > 0 && sgE > 0) 10 * log10(sgX / sgE) else Double.NaN,
            nSessiz * kareSn, if (nParca > 0) -10 * log10(max(1e-3, 1 - nt.toDouble() / nParca)) else Double.NaN,
            DoubleArray(bX.size) { i -> if (bX[i] > 0 && bE[i] > 0) 10 * log10(bX[i] / bE[i]) else Double.NaN },
            if (cvY > 0) (cvX - cvE) / cvY else Double.NaN, oky, oy,
            rhoY?.let { ry -> Array(kmax) { k -> doubleArrayOf(rho[k], ry[k], if (doldurulan[k]) 1.0 else 0.0, hucre[k].toDouble()) } }, df)
    }

    /** [x] sıralanır (yerinde); [q] niceliği. */
    private fun nicelik(x: FloatArray, q: Double): Double {
        if (x.isEmpty()) return 0.0
        x.sort()
        return x[((x.size - 1) * q).roundToInt()].toDouble()
    }

    /** Karmaşık doğrusal sistem (Gauss, kısmi pivot): (gr + i·gi)·a = br + i·bi. Girdiler bozulur. */
    private fun karmasikCoz(gr: DoubleArray, gi: DoubleArray, br: DoubleArray, bi: DoubleArray, n: Int, ar: DoubleArray, ai: DoubleArray) {
        for (c in 0 until n) {
            var p = c; var pm = -1.0
            for (r in c until n) { val m = gr[r * n + c] * gr[r * n + c] + gi[r * n + c] * gi[r * n + c]; if (m > pm) { pm = m; p = r } }
            if (pm <= 1e-300) continue
            if (p != c) {
                for (j in 0 until n) {
                    var t = gr[c * n + j]; gr[c * n + j] = gr[p * n + j]; gr[p * n + j] = t
                    t = gi[c * n + j]; gi[c * n + j] = gi[p * n + j]; gi[p * n + j] = t
                }
                var t = br[c]; br[c] = br[p]; br[p] = t; t = bi[c]; bi[c] = bi[p]; bi[p] = t
            }
            val dr = gr[c * n + c]; val di = gi[c * n + c]; val dd = dr * dr + di * di
            for (r in c + 1 until n) {
                val nr = gr[r * n + c]; val ni = gi[r * n + c]
                val fr = (nr * dr + ni * di) / dd; val fi = (ni * dr - nr * di) / dd
                if (fr == 0.0 && fi == 0.0) continue
                for (j in c until n) {
                    val cr = gr[c * n + j]; val ci = gi[c * n + j]
                    gr[r * n + j] -= fr * cr - fi * ci; gi[r * n + j] -= fr * ci + fi * cr
                }
                val cr = br[c]; val ci = bi[c]
                br[r] -= fr * cr - fi * ci; bi[r] -= fr * ci + fi * cr
            }
        }
        for (c in n - 1 downTo 0) {
            var sr0 = br[c]; var si0 = bi[c]
            for (j in c + 1 until n) { val gR = gr[c * n + j]; val gI = gi[c * n + j]; sr0 -= gR * ar[j] - gI * ai[j]; si0 -= gR * ai[j] + gI * ar[j] }
            val dr = gr[c * n + c]; val di = gi[c * n + c]; val dd = dr * dr + di * di
            if (dd <= 1e-300) { ar[c] = 0.0; ai[c] = 0.0; continue }
            ar[c] = (sr0 * dr + si0 * di) / dd; ai[c] = (si0 * dr - sr0 * di) / dd
        }
    }
}
