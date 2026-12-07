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
)

/**
 * Söyle canlı göstergesinin derecesi (Android `SessionView` ve web `WebCore` aynı sınıfı kullanır). [ScoringSettings.canliAlgisal]
 * null ise (varsayılan) her kare [Scorer.canliDerece] ile, bit bit eski davranış. Durumludur: kareler zaman sırasıyla verilir.
 *
 * Algısal perde yalnız ölçülen karelerden kestirilir (Y-1: hedefe bakarak "ses yoksa ölçme" yok); hedef yalnız bölüt sınırı
 * (yazılı nota değişimi) ve son karşılaştırma için kullanılır.
 */
class CanliGosterge(private val ayar: ScoringSettings) {
    private val d = ayar.canliAlgisal

    private var bolutAnahtar: List<Int>? = null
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

    fun derece(t: Double, midi: Double?, hedefler: List<Note>, akortCent: Double): Grade {
        if (d == null) return Scorer.canliDerece(midi, hedefler, ayar, akortCent)
        val anahtar = hedefler.map { it.midi }.sorted()
        if (anahtar != bolutAnahtar) {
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
        if (kirmiziBas.isNaN()) kirmiziBas = t
        return if (t - kirmiziBas >= d.histerezisSn - 1e-9) Grade.MISS else Grade.NEAR
    }

    private fun katla(m: Double, ref: Double): Double = m - 12.0 * round((m - ref) / 12.0)

    private fun ortanca(v: List<Double>): Double {
        val s = v.sorted()
        val n = s.size
        return if (n % 2 == 1) s[n / 2] else (s[n / 2 - 1] + s[n / 2]) / 2
    }
}
