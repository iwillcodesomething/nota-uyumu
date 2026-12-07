package com.notauyumu.core

import kotlin.math.round

/**
 * K-082 yöntem D (ön-kayıt `docs/olcumler/k082-D-onkayit.md`): canlı göstergede anlık kare yerine kısa süreli algısal
 * perde ve histerezis. Eşikler (tolerans, hataCent) aynen; değişen, eşiğin NEYE uygulandığı.
 *
 * @property pencereSn algısal pencere W: sabitlenmeden beri son W saniyedeki (oktavı katlanmış) sesli karelerin ortancası.
 * @property histerezisSn H: algısal perdenin kırmızı derecesi kesintisiz bu kadar sürünce kırmızı gösterilir (öncesi sarı).
 * @property sabitYayilimCent X: bölütteki son [sabitKare] sesli karenin yayılımı bunu aşmıyorsa nota sabitlenmiş sayılır.
 * @property oktavKarari true: kareler son [oktavSn] saniyenin ortancasına en yakın oktava katlanır (tek kare oktav
 *   sıçraması renge yansımaz; notanın çoğunda süren oktav hatası ortancayı taşır, katlanmaz).
 */
data class CanliAlgisalAyar(
    val pencereSn: Double = 0.2,
    val histerezisSn: Double = 0.2,
    val sabitYayilimCent: Double = 50.0,
    val oktavKarari: Boolean = true,
    val sabitKare: Int = 4,
    val sabitEnCokSn: Double = 0.25,
    val sabitEnCokPay: Double = 0.4,
    val oktavSn: Double = 0.5,
    /**
     * Ön-kayıt EK 2 (G, geçiş payı; 0: kapalı): notanın ilk [gecisSn] saniyesinde algısal perde ÖNCEKİ yazılı notanın
     * (son [gecisSn] saniyesinde SONRAKİ yazılı notanın) kırmızı eşiği içindeyse kırmızı yok (geç/erken giriş perde hatası
     * değildir; komşu nota karesi bu notaya taşınmaz).
     */
    val gecisSn: Double = 0.0,
    /** Ön-kayıt EK 2 (Hokt; 0: [histerezisSn]): sapma tam oktav katıysa (oktav katlanınca eşik içinde) kırmızı bu kadar sürünce. */
    val oktavHisterezisSn: Double = 0.0,
) {
    companion object {
        /**
         * Ön-kayıt EK 3 "ürün adayı" (`SW/W150-X50-O0-H250`; girdi [CanliSwiftGirdi]): eğitimde hata göstermeyi bugünkü
         * ürüne yakın tutan adaylar içinde yanıp sönmesi en az olan. DoD'yi (≤ 1/dk) tutmadı; yalnız deneysel anahtarla.
         */
        val URUN_ADAYI = CanliAlgisalAyar(pencereSn = 0.15, histerezisSn = 0.25, sabitYayilimCent = 50.0, oktavKarari = false)
    }
}

/**
 * Söyle canlı göstergesinin derecesi (Android `SessionView` ve web `WebCore` aynı sınıfı kullanır). [ScoringSettings.canliAlgisal]
 * null ise (varsayılan) her kare [Scorer.canliDerece] ile, bit bit eski davranış. Durumludur: kareler zaman sırasıyla verilir.
 *
 * Algısal perde yalnız ölçülen karelerden kestirilir (Y-1: hedefe bakarak "ses yoksa ölçme" yok); hedef yalnız bölüt sınırı
 * (yazılı nota değişimi) ve son karşılaştırma için kullanılır.
 */
class CanliGosterge(private val ayar: ScoringSettings) {
    private val d = ayar.canliAlgisal
    private val oktavAffiAyari = ayar.copy(forgiveOctave = true)

    private var bolutAnahtar: List<Int>? = null
    private var oncekiHedefler: List<Note> = emptyList()
    private var simdikiHedefler: List<Note> = emptyList()
    private var bolutBas = 0.0
    private var bolutSure = 0.0
    /** Bölütün sesli kareleri (zaman, midi), sabitlenmeden önce de. */
    private val kareT = ArrayList<Double>()
    private val kareM = ArrayList<Double>()
    private var sabitIndeks = -1
    private var kirmiziBas = Double.NaN

    /** Son karenin algısal perdesi (teşhis; bayrak kapalıysa null). */
    var sonAlgisal: Double? = null
        private set

    /** [sonrakiler]: bir sonraki yazılı nota(lar) (yalnız [CanliAlgisalAyar.gecisSn] > 0 iken, erken giriş payı için; boş olabilir). */
    fun derece(t: Double, midi: Double?, hedefler: List<Note>, akortCent: Double, sonrakiler: List<Note> = emptyList()): Grade {
        if (d == null) return Scorer.canliDerece(midi, hedefler, ayar, akortCent)
        val anahtar = hedefler.map { it.midi }.sorted()
        if (anahtar != bolutAnahtar) {
            if (simdikiHedefler.isNotEmpty()) oncekiHedefler = simdikiHedefler
            simdikiHedefler = hedefler
            bolutAnahtar = anahtar
            bolutBas = t
            bolutSure = hedefler.maxOfOrNull { it.endSec - t } ?: 0.0
            kareT.clear(); kareM.clear(); sabitIndeks = -1; kirmiziBas = Double.NaN
        }
        sonAlgisal = null
        if (midi == null || hedefler.isEmpty()) return Scorer.canliDerece(midi, hedefler, ayar, akortCent)
        kareT += t; kareM += midi
        if (sabitIndeks < 0) {
            val n = kareM.size
            val sinir = minOf(d.sabitEnCokSn, d.sabitEnCokPay * bolutSure)
            if (n >= d.sabitKare) {
                val son = kareM.subList(n - d.sabitKare, n)
                val r = son.last()
                val k = son.map { katla(it, r) }
                if ((k.max() - k.min()) * 100 <= d.sabitYayilimCent) sabitIndeks = n - d.sabitKare
            }
            if (sabitIndeks < 0 && t - bolutBas >= sinir) sabitIndeks = n - 1
            if (sabitIndeks < 0) {
                // Sabitlenme öncesi (kayarak giriş, geçiş): kırmızı yok
                val g = Scorer.canliDerece(midi, hedefler, ayar, akortCent)
                return if (g == Grade.MISS) Grade.NEAR else g
            }
        }
        // Sabitlenmeden beri, oktav referansı ve algısal pencere
        var a = kareT.size - 1
        while (a > sabitIndeks && kareT[a - 1] > t - d.oktavSn - 1e-9) a--
        val ref = if (d.oktavKarari) ortanca(kareM.subList(a, kareM.size)) else null
        var b = kareT.size - 1
        while (b > sabitIndeks && kareT[b - 1] > t - d.pencereSn - 1e-9) b--
        val p = ortanca(kareM.subList(b, kareM.size).map { if (ref == null) it else katla(it, ref) })
        sonAlgisal = p
        val g = Scorer.canliDerece(p, hedefler, ayar, akortCent)
        if (g != Grade.MISS) { kirmiziBas = Double.NaN; return g }
        if (d.gecisSn > 0) {
            // Geç giriş: hâlâ önceki notanın perdesinde; erken giriş: sonraki notanın perdesine geçmiş. Perde hatası değil.
            val gec = t - bolutBas < d.gecisSn && oncekiHedefler.isNotEmpty() && Scorer.canliDerece(p, oncekiHedefler, ayar, akortCent) != Grade.MISS
            val bitis = hedefler.maxOfOrNull { it.endSec } ?: Double.POSITIVE_INFINITY
            val erken = bitis - t < d.gecisSn && sonrakiler.isNotEmpty() && Scorer.canliDerece(p, sonrakiler, ayar, akortCent) != Grade.MISS
            if (gec || erken) { kirmiziBas = Double.NaN; return Grade.NEAR }
        }
        if (kirmiziBas.isNaN()) kirmiziBas = t
        // Tam oktav sapması: oktav katlanınca eşik içinde (kestiricinin oktav sıçraması da buraya düşer)
        val oktavSapmasi = d.oktavHisterezisSn > 0 && Scorer.grade(p, hedefler.map { it.midi }, oktavAffiAyari, akortCent) != Grade.MISS
        val h = if (oktavSapmasi) d.oktavHisterezisSn else d.histerezisSn
        return if (t - kirmiziBas >= h - 1e-9) Grade.MISS else Grade.NEAR
    }

    private fun katla(m: Double, ref: Double): Double = m - 12.0 * round((m - ref) / 12.0)

    private fun ortanca(v: List<Double>): Double {
        val s = v.sorted()
        val n = s.size
        return if (n % 2 == 1) s[n / 2] else (s[n / 2 - 1] + s[n / 2]) / 2
    }
}
